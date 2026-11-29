// Virtualizer is deprecated since API 35 in favor of android.media.Spatializer, which is a
// system-level spatial-audio switch rather than an adjustable effect. Virtualizer is part of the
// first-release scope and still works on devices that provide it, so it is used only when the
// device reports it (see probeEffects) and reported as unsupported otherwise.
@file:Suppress("DEPRECATION")

package com.soniclibre.app.audio

import android.content.Context
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Virtualizer
import android.os.Build
import android.util.Log
import com.soniclibre.app.BuildConfig
import com.soniclibre.app.domain.model.AudioEffectsState
import com.soniclibre.app.domain.model.ConnectedSession
import com.soniclibre.app.domain.model.EffectSettings
import com.soniclibre.app.domain.model.EffectStatus
import com.soniclibre.app.domain.model.EqEngineType
import com.soniclibre.app.domain.model.EqualizerBand
import com.soniclibre.app.domain.model.EqualizerCapabilities
import com.soniclibre.app.domain.model.SessionRegistry
import com.soniclibre.app.domain.model.SessionStatus
import com.soniclibre.app.domain.model.StrengthEffectState
import com.soniclibre.app.domain.model.aggregateSessionStatus
import com.soniclibre.app.domain.model.selectEqEngine
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import com.soniclibre.app.domain.repository.AudioSessionBinder
import com.soniclibre.app.domain.repository.EffectEngineLifecycle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.Executors

/**
 * Owns the EQ engine effect, BassBoost and Virtualizer for every attached audio session.
 *
 * - Several sessions (from different apps) can be attached at once, up to
 *   [SessionRegistry.MAX_SESSIONS]; each gets its own set of effects and its own control state.
 *   Every settings change is applied to all of them.
 * - Compatibility mode instead puts one set of effects on the global output mix (session 0) and
 *   leaves app sessions untouched (still tracked for the UI). The two never run together, so no
 *   audio is processed twice.
 * - The EQ is reached only through [EqEngine]: `DynamicsProcessing` when available, otherwise the
 *   legacy `Equalizer`. If `DynamicsProcessing` cannot be created, the controller falls back to
 *   `Equalizer` for all sessions.
 * - The user's desired [EffectSettings] are kept independently of any session and engine, and
 *   re-applied whenever a session is attached, the engine changes or effect control is regained.
 * - Every AudioEffect call runs on a single dedicated thread, so there are no races between UI
 *   changes, session changes and control callbacks.
 *
 * Created once in the app container (not tied to an Activity). Effects exist only while the
 * owner (the foreground service) keeps the controller active via [activate] / [deactivate];
 * settings can be changed at any time and are applied on activation. Session sources call
 * [attachSession] / [detachSession].
 *
 * @param appLabel resolves a package name to a user-visible app name, or null if unknown.
 */
class AudioEffectController(
    context: Context,
    private val appLabel: (packageName: String) -> String?,
) : AudioEffectsRepository, AudioSessionBinder, EffectEngineLifecycle {

    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val effectThread = Executors.newSingleThreadExecutor { r -> Thread(r, "SonicLibre-Effects") }
    private val scope = CoroutineScope(SupervisorJob() + effectThread.asCoroutineDispatcher())

    private val _state = MutableStateFlow(AudioEffectsState.Disconnected)
    override val state: StateFlow<AudioEffectsState> = _state.asStateFlow()

    // ---- State below is only touched on the effect thread. ----
    private val engines: Map<EqEngineType, EqEngine> = buildMap {
        val newSession = { audioManager.generateAudioSessionId() }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            put(EqEngineType.DynamicsProcessing, DynamicsProcessingEngine(newSession))
        }
        put(EqEngineType.Equalizer, EqualizerEngine(newSession))
    }

    private var settings = EffectSettings()

    /** Engines listed by the device and not (yet) found unusable. */
    private val availableEngines = mutableSetOf<EqEngineType>()
    private var anyEqListed = false
    private var engine: EqEngine? = null
    private var capabilities: EqualizerCapabilities? = null
    private var bassBoostAvailable = false
    private var virtualizerAvailable = false

    private val registry = SessionRegistry()

    /** Effects per attached session, in the same (opening) order as [registry]. */
    private val sessions = LinkedHashMap<Int, SessionEffects>()

    /** Effects on the global output mix; non-null only while active in compatibility mode. */
    private var globalMix: SessionEffects? = null

    /** True while the owner (foreground service) runs; no effects exist otherwise. */
    private var active = false

    /** The effects attached to one audio session. */
    private class SessionEffects(val sessionId: Int, val packageName: String?, val appLabel: String?) {
        var eq: EqEffect? = null
        var bassBoost: BassBoost? = null
        var virtualizer: Virtualizer? = null
        var hasControl = false
        var failed = false

        val status: SessionStatus
            get() = when {
                eq == null || failed -> SessionStatus.Error
                !hasControl -> SessionStatus.NoControl
                else -> SessionStatus.Active
            }
    }

    init {
        scope.launch {
            probeEffects()
            selectEngine()
            publish()
        }
    }

    // ---- EffectEngineLifecycle ----

    override fun activate() {
        scope.launch {
            if (active) return@launch
            active = true
            logDebug("Activated")
            if (settings.compatibilityMode) {
                globalMix = SessionEffects(GLOBAL_MIX_SESSION, packageName = null, appLabel = null)
            }
            effectTargets().forEach { target ->
                createEffects(target)
                applyAll(target)
            }
            publish()
        }
    }

    override fun deactivate() {
        scope.launch {
            if (!active) return@launch
            effectTargets().forEach(::releaseEffects)
            globalMix = null
            sessions.clear()
            registry.clear()
            active = false
            logDebug("Deactivated; all effects released")
            publish()
        }
    }

    // ---- AudioSessionBinder ----

    override fun attachSession(audioSessionId: Int, packageName: String?) {
        scope.launch {
            if (!active) {
                logDebug("Ignoring session $audioSessionId: not running")
                return@launch
            }
            when (val result = registry.open(audioSessionId, packageName)) {
                SessionRegistry.OpenResult.Invalid -> logWarn("Ignoring invalid audio session $audioSessionId")
                SessionRegistry.OpenResult.AlreadyOpen -> return@launch
                is SessionRegistry.OpenResult.Opened -> {
                    result.evicted?.let {
                        logWarn("Session limit reached; dropping oldest session ${it.sessionId}")
                        sessions.remove(it.sessionId)?.let(::releaseEffects)
                    }
                    val label = packageName?.let { runCatching { appLabel(it) }.getOrNull() }
                    val session = SessionEffects(audioSessionId, packageName, label)
                    sessions[audioSessionId] = session
                    // In compatibility mode the global mix already processes this app's audio.
                    if (!settings.compatibilityMode) {
                        createEffects(session)
                        applyAll(session)
                    }
                }
            }
            publish()
        }
    }

    override fun detachSession(audioSessionId: Int) {
        scope.launch {
            registry.close(audioSessionId) ?: return@launch
            sessions.remove(audioSessionId)?.let(::releaseEffects)
            publish()
        }
    }

    // ---- AudioEffectsRepository ----

    override fun setEqualizerEnabled(enabled: Boolean) = update({ copy(equalizerEnabled = enabled) }) {
        it.eq?.setEnabled(settings.equalizerEnabled)
    }

    override fun setBandLevel(bandIndex: Int, levelMillibel: Int) {
        scope.launch {
            val caps = capabilities ?: return@launch
            val updated = settings.withBandLevel(bandIndex, levelMillibel, caps)
            if (updated === settings) return@launch
            settings = updated
            forEachSession("setBandLevel") { it.eq?.setBandLevel(bandIndex, settings.bandLevels[bandIndex]) }
            publish()
        }
    }

    override fun resetBands() = update({ withBandsReset() }) {
        it.eq?.applyAll(settings)
    }

    override fun setPreamp(millibel: Int) {
        scope.launch {
            val caps = capabilities ?: return@launch
            val updated = settings.withPreamp(millibel, caps)
            if (updated === settings) return@launch
            settings = updated
            forEachSession("setPreamp") { it.eq?.setPreamp(settings.preampMillibel) }
            publish()
        }
    }

    override fun setLimiterEnabled(enabled: Boolean) = update({ copy(limiterEnabled = enabled) }) {
        it.eq?.setLimiterEnabled(settings.limiterEnabled)
    }

    override fun setBandCount(bandCount: Int) {
        scope.launch {
            settings = settings.withDynamicsBandCount(bandCount)
            val usesDynamics = engine?.type == EqEngineType.DynamicsProcessing
            if (usesDynamics && capabilities?.bandCount != settings.dynamicsBandCount) reconfigure()
            publish()
        }
    }

    override fun setPreferredEngine(engine: EqEngineType?) {
        scope.launch {
            settings = settings.copy(preferredEngine = engine)
            if (selectEqEngine(availableEngines, engine) != this@AudioEffectController.engine?.type) reconfigure()
            publish()
        }
    }

    override fun setCompatibilityMode(enabled: Boolean) {
        scope.launch {
            if (settings.compatibilityMode == enabled) return@launch
            // Release the current targets before the flag flips, then attach the new ones.
            effectTargets().forEach(::releaseEffects)
            globalMix = null
            settings = settings.copy(compatibilityMode = enabled)
            if (enabled && active) globalMix = SessionEffects(GLOBAL_MIX_SESSION, packageName = null, appLabel = null)
            logDebug("Compatibility mode ${if (enabled) "on" else "off"}")
            effectTargets().forEach { target ->
                createEffects(target)
                applyAll(target)
            }
            publish()
        }
    }

    override fun setBassBoostEnabled(enabled: Boolean) = update({ copy(bassBoostEnabled = enabled) }) {
        it.bassBoost?.enabled = settings.bassBoostEnabled
    }

    override fun setBassBoostStrength(strength: Int) = update({ withBassBoostStrength(strength) }) {
        it.bassBoost?.setStrength(settings.bassBoostStrength.toShort())
    }

    override fun setVirtualizerEnabled(enabled: Boolean) = update({ copy(virtualizerEnabled = enabled) }) {
        it.virtualizer?.enabled = settings.virtualizerEnabled
    }

    override fun setVirtualizerStrength(strength: Int) = update({ withVirtualizerStrength(strength) }) {
        it.virtualizer?.setStrength(settings.virtualizerStrength.toShort())
    }

    override fun selectPreset(presetId: String) = update({ withPresetSelected(presetId, capabilities) }) {
        it.eq?.applyAll(settings)
    }

    // ---- Internals (effect thread) ----

    /** Updates desired settings, applies the change to every session and publishes state. */
    private fun update(change: EffectSettings.() -> EffectSettings, apply: (SessionEffects) -> Unit) {
        scope.launch {
            settings = settings.change()
            forEachSession("update", apply)
            publish()
        }
    }

    /** What currently carries effects: the global mix in compatibility mode, otherwise app sessions. */
    private fun effectTargets(): List<SessionEffects> =
        if (settings.compatibilityMode) listOfNotNull(globalMix) else sessions.values.toList()

    private fun forEachSession(what: String, block: (SessionEffects) -> Unit) {
        effectTargets().forEach { session -> runEffectCall(session, what) { block(session) } }
    }

    private fun probeEffects() {
        val descriptors = runCatching { AudioEffect.queryEffects() }
            .onFailure { logWarn("queryEffects failed", it) }
            .getOrNull()
            .orEmpty()
        fun listed(type: UUID) = descriptors.any { it.type == type }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && listed(AudioEffect.EFFECT_TYPE_DYNAMICS_PROCESSING)) {
            availableEngines += EqEngineType.DynamicsProcessing
        }
        if (listed(AudioEffect.EFFECT_TYPE_EQUALIZER)) availableEngines += EqEngineType.Equalizer
        anyEqListed = availableEngines.isNotEmpty()
        bassBoostAvailable = listed(AudioEffect.EFFECT_TYPE_BASS_BOOST)
        virtualizerAvailable = listed(AudioEffect.EFFECT_TYPE_VIRTUALIZER)
        logDebug("Effects available: engines=$availableEngines bass=$bassBoostAvailable virt=$virtualizerAvailable")
    }

    /**
     * Chooses the engine from [availableEngines] and the debug preference, and probes its
     * capabilities. An engine whose probe fails is dropped and the next one is tried.
     */
    private fun selectEngine() {
        while (true) {
            val type = selectEqEngine(availableEngines, settings.preferredEngine)
            val candidate = type?.let { engines[it] }
            if (candidate == null) {
                engine = null
                capabilities = null
                return
            }
            val caps = runCatching { candidate.probe(settings.dynamicsBandCount) }
                .onFailure { logWarn("Probing $type failed", it) }
                .getOrNull()
            if (caps != null) {
                engine = candidate
                setCapabilities(caps)
                logDebug("Using engine $type")
                return
            }
            availableEngines -= candidate.type
        }
    }

    /** Re-creates the effects of every target after an engine or band-count change. */
    private fun reconfigure() {
        effectTargets().forEach(::releaseEffects)
        selectEngine()
        effectTargets().forEach { session ->
            createEffects(session)
            applyAll(session)
        }
    }

    private fun createEffects(session: SessionEffects) {
        val id = session.sessionId
        session.failed = false
        val eq = createEqEffect(session) ?: run {
            session.failed = true
            return
        }
        session.eq = eq
        setCapabilities(eq.capabilities)
        session.hasControl = runCatching { eq.hasControl() }.getOrDefault(false)
        eq.setControlStatusListener { controlGranted ->
            scope.launch {
                // Ignore callbacks from effects that were released or replaced meanwhile.
                if (effectTargets().none { it === session } || session.eq !== eq) return@launch
                logDebug("Session $id: effect control ${if (controlGranted) "granted" else "lost"}")
                session.hasControl = controlGranted
                if (controlGranted) applyAll(session)
                publish()
            }
        }

        if (bassBoostAvailable) {
            session.bassBoost = runCatching { BassBoost(0, id) }
                .onFailure { logWarn("BassBoost creation failed for session $id", it) }
                .getOrNull()
                ?.takeIf { it.strengthSupported || it.releaseAndFalse() }
        }
        if (virtualizerAvailable) {
            session.virtualizer = runCatching { Virtualizer(0, id) }
                .onFailure { logWarn("Virtualizer creation failed for session $id", it) }
                .getOrNull()
                ?.takeIf { it.strengthSupported || it.releaseAndFalse() }
        }
        logDebug(
            "Attached session $id (${session.packageName ?: "global mix"}): engine=${engine?.type} " +
                "control=${session.hasControl} bass=${session.bassBoost != null} " +
                "virt=${session.virtualizer != null} sessions=${sessions.size}",
        )
    }

    /**
     * Creates the EQ effect for [session] with the current engine.
     *
     * A failure can be caused by the session itself (for example an ID the audio server does not
     * accept) rather than the engine, so a failed `DynamicsProcessing` creation is re-checked on a
     * fresh session first. Only if that also fails is the engine marked unusable and every session
     * moved to the fallback engine; otherwise just this session is reported as failed.
     */
    private fun createEqEffect(session: SessionEffects): EqEffect? {
        val current = engine ?: return null
        val caps = capabilities ?: return null
        return try {
            current.create(session.sessionId, caps)
        } catch (e: RuntimeException) {
            logWarn("${current.type} creation failed for session ${session.sessionId}", e)
            if (current.type != EqEngineType.DynamicsProcessing || engineWorksOnFreshSession(current, caps)) {
                return null
            }
            logWarn("${current.type} also fails on a fresh session; falling back")
            availableEngines -= current.type
            // Other targets still hold DynamicsProcessing effects; move all of them over.
            effectTargets().filter { it !== session }.forEach(::releaseEffects)
            selectEngine()
            val fallback = engine ?: return null
            val fallbackCaps = capabilities ?: return null
            effectTargets().filter { it !== session }.forEach { other ->
                createEffects(other)
                applyAll(other)
            }
            runCatching { fallback.create(session.sessionId, fallbackCaps) }
                .onFailure { logWarn("${fallback.type} creation failed for session ${session.sessionId}", it) }
                .getOrNull()
        }
    }

    private fun engineWorksOnFreshSession(engine: EqEngine, caps: EqualizerCapabilities): Boolean =
        runCatching { engine.create(audioManager.generateAudioSessionId(), caps).release() }.isSuccess

    private fun applyAll(session: SessionEffects) {
        runEffectCall(session, "applyAll") {
            session.eq?.applyAll(settings)
            session.bassBoost?.let {
                it.setStrength(settings.bassBoostStrength.toShort())
                it.enabled = settings.bassBoostEnabled
            }
            session.virtualizer?.let {
                it.setStrength(settings.virtualizerStrength.toShort())
                it.enabled = settings.virtualizerEnabled
            }
        }
    }

    /**
     * Runs an AudioEffect call for one session. Calls fail with UnsupportedOperationException /
     * IllegalStateException when another app holds control or the effect was released; that must
     * never crash the app or affect other sessions.
     */
    private fun runEffectCall(session: SessionEffects, what: String, block: () -> Unit) {
        try {
            block()
        } catch (e: RuntimeException) {
            if (session.eq != null && !session.hasControl) {
                logDebug("$what skipped for session ${session.sessionId}: no effect control")
            } else {
                logWarn("$what failed for session ${session.sessionId}", e)
                session.failed = true
            }
        }
    }

    private fun releaseEffects(session: SessionEffects) {
        val hadEffects = session.eq != null
        session.eq?.let { runCatching { it.release() } }
        session.bassBoost?.let { runCatching { it.release() } }
        session.virtualizer?.let { runCatching { it.release() } }
        session.eq = null
        session.bassBoost = null
        session.virtualizer = null
        session.hasControl = false
        session.failed = false
        if (hadEffects) logDebug("Released effects for session ${session.sessionId}")
    }

    private fun setCapabilities(caps: EqualizerCapabilities) {
        if (caps != capabilities) logDebug("Equalizer capabilities: $caps")
        capabilities = caps
        settings = settings.fittedTo(caps)
    }

    private fun publish() {
        val caps = capabilities
        val compatibility = settings.compatibilityMode
        val connected = sessions.values.map {
            val status = if (compatibility) SessionStatus.Bypassed else it.status
            ConnectedSession(it.sessionId, it.packageName, it.appLabel, status)
        }
        val targets = effectTargets()
        val attached = targets.isNotEmpty()
        val globalStatus = if (compatibility && active) globalMix?.status ?: SessionStatus.Error else null
        val status = when {
            !anyEqListed -> EffectStatus.Unsupported
            caps == null -> EffectStatus.Error
            !active -> EffectStatus.Stopped
            globalStatus != null -> aggregateSessionStatus(listOf(globalStatus)) ?: EffectStatus.Error
            else -> aggregateSessionStatus(connected.map { it.status }) ?: EffectStatus.NotConnected
        }
        _state.value = AudioEffectsState(
            status = status,
            equalizerEnabled = settings.equalizerEnabled,
            bands = caps?.centerFrequenciesHz?.mapIndexed { i, hz ->
                EqualizerBand(hz, settings.bandLevels.getOrElse(i) { 0 })
            }.orEmpty(),
            minLevelMillibel = caps?.minLevelMillibel ?: 0,
            maxLevelMillibel = caps?.maxLevelMillibel ?: 0,
            // Before a session exists, support is based on the device effect list.
            bassBoost = StrengthEffectState(
                supported = if (attached) targets.any { it.bassBoost != null } else bassBoostAvailable,
                enabled = settings.bassBoostEnabled,
                strength = settings.bassBoostStrength,
            ),
            virtualizer = StrengthEffectState(
                supported = if (attached) targets.any { it.virtualizer != null } else virtualizerAvailable,
                enabled = settings.virtualizerEnabled,
                strength = settings.virtualizerStrength,
            ),
            selectedPresetId = settings.selectedPresetId,
            isModified = settings.isModified,
            engine = caps?.engine,
            availableEngines = EqEngineType.entries.filter { it in availableEngines },
            preferredEngine = settings.preferredEngine,
            bandCountOptions = caps?.bandCountOptions.orEmpty(),
            preampMillibel = settings.preampMillibel,
            preampRangeMillibel = caps?.preampRangeMillibel,
            limiterSupported = caps?.supportsLimiter == true,
            limiterEnabled = settings.limiterEnabled,
            sessions = connected,
            compatibilityMode = compatibility,
            globalStatus = globalStatus,
            serviceRunning = active,
        )
    }

    private fun AudioEffect.releaseAndFalse(): Boolean {
        runCatching { release() }
        return false
    }

    private fun logDebug(message: String) {
        if (BuildConfig.DEBUG) Log.d(TAG, message)
    }

    private fun logWarn(message: String, error: Throwable? = null) {
        Log.w(TAG, message, error)
    }

    private companion object {
        const val TAG = "SonicLibre"

        /** The global output mix. Deprecated by Android and unreliable on some devices; opt-in only. */
        const val GLOBAL_MIX_SESSION = 0
    }
}
