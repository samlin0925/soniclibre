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
import com.soniclibre.app.domain.model.EffectSettings
import com.soniclibre.app.domain.model.EffectStatus
import com.soniclibre.app.domain.model.EqEngineType
import com.soniclibre.app.domain.model.EqualizerBand
import com.soniclibre.app.domain.model.EqualizerCapabilities
import com.soniclibre.app.domain.model.StrengthEffectState
import com.soniclibre.app.domain.model.selectEqEngine
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import com.soniclibre.app.domain.repository.AudioSessionBinder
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
 * Owns the EQ engine effect, BassBoost and Virtualizer for one audio session at a time.
 *
 * - The EQ is reached only through [EqEngine]: `DynamicsProcessing` when available, otherwise the
 *   legacy `Equalizer`. If `DynamicsProcessing` cannot be created, the controller falls back to
 *   `Equalizer` automatically.
 * - The user's desired [EffectSettings] are kept independently of any session and engine, and
 *   re-applied whenever a session is attached, the engine changes or effect control is regained.
 * - Every AudioEffect call runs on a single dedicated thread, so there are no races between UI
 *   changes, session changes and control callbacks.
 * - Engine capabilities are probed once at startup so the UI can show the real bands even
 *   before any audio plays.
 *
 * Created once in the app container (not tied to an Activity). The audio session owner calls
 * [attachSession] / [detachSession].
 */
class AudioEffectController(context: Context) : AudioEffectsRepository, AudioSessionBinder {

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

    private var sessionId: Int? = null
    private var eqEffect: EqEffect? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var hasControl = false
    private var sessionFailed = false

    init {
        scope.launch {
            probeEffects()
            selectEngine()
            publish()
        }
    }

    // ---- AudioSessionBinder ----

    override fun attachSession(audioSessionId: Int) {
        scope.launch {
            if (audioSessionId == sessionId) return@launch
            releaseSessionEffects()
            sessionId = null
            if (audioSessionId <= 0) {
                // 0 is the deprecated global mix and negative means "unset"; never attach to them.
                logWarn("Ignoring invalid audio session $audioSessionId")
            } else {
                sessionId = audioSessionId
                createSessionEffects(audioSessionId)
                applyAll()
            }
            publish()
        }
    }

    override fun detachSession(audioSessionId: Int) {
        scope.launch {
            if (audioSessionId != sessionId) return@launch
            releaseSessionEffects()
            sessionId = null
            publish()
        }
    }

    // ---- AudioEffectsRepository ----

    override fun setEqualizerEnabled(enabled: Boolean) = update({ copy(equalizerEnabled = enabled) }) {
        eqEffect?.setEnabled(settings.equalizerEnabled)
    }

    override fun setBandLevel(bandIndex: Int, levelMillibel: Int) {
        scope.launch {
            val caps = capabilities ?: return@launch
            val updated = settings.withBandLevel(bandIndex, levelMillibel, caps)
            if (updated === settings) return@launch
            settings = updated
            runEffectCall("setBandLevel") { eqEffect?.setBandLevel(bandIndex, settings.bandLevels[bandIndex]) }
            publish()
        }
    }

    override fun resetBands() = update({ withBandsReset() }) {
        eqEffect?.applyAll(settings)
    }

    override fun setPreamp(millibel: Int) {
        scope.launch {
            val caps = capabilities ?: return@launch
            val updated = settings.withPreamp(millibel, caps)
            if (updated === settings) return@launch
            settings = updated
            runEffectCall("setPreamp") { eqEffect?.setPreamp(settings.preampMillibel) }
            publish()
        }
    }

    override fun setLimiterEnabled(enabled: Boolean) = update({ copy(limiterEnabled = enabled) }) {
        eqEffect?.setLimiterEnabled(settings.limiterEnabled)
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

    override fun setBassBoostEnabled(enabled: Boolean) = update({ copy(bassBoostEnabled = enabled) }) {
        bassBoost?.enabled = settings.bassBoostEnabled
    }

    override fun setBassBoostStrength(strength: Int) = update({ withBassBoostStrength(strength) }) {
        bassBoost?.setStrength(settings.bassBoostStrength.toShort())
    }

    override fun setVirtualizerEnabled(enabled: Boolean) = update({ copy(virtualizerEnabled = enabled) }) {
        virtualizer?.enabled = settings.virtualizerEnabled
    }

    override fun setVirtualizerStrength(strength: Int) = update({ withVirtualizerStrength(strength) }) {
        virtualizer?.setStrength(settings.virtualizerStrength.toShort())
    }

    override fun selectPreset(presetId: String) = update({ withPresetSelected(presetId) }) { }

    // ---- Internals (effect thread) ----

    /** Updates desired settings, applies the change to the live effect (if any) and publishes state. */
    private fun update(change: EffectSettings.() -> EffectSettings, apply: () -> Unit) {
        scope.launch {
            settings = settings.change()
            runEffectCall("update", apply)
            publish()
        }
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

    /** Re-creates the session effects after an engine or band-count change. */
    private fun reconfigure() {
        val id = sessionId
        releaseSessionEffects()
        selectEngine()
        if (id != null) {
            createSessionEffects(id)
            applyAll()
        }
    }

    private fun createSessionEffects(id: Int) {
        sessionFailed = false
        val eq = createEqEffect(id)
        if (eq == null) {
            sessionFailed = true
            return
        }
        eqEffect = eq
        setCapabilities(eq.capabilities)
        hasControl = runCatching { eq.hasControl() }.getOrDefault(false)
        eq.setControlStatusListener { controlGranted ->
            scope.launch {
                logDebug("Effect control ${if (controlGranted) "granted" else "lost"}")
                hasControl = controlGranted
                if (controlGranted) applyAll()
                publish()
            }
        }

        if (bassBoostAvailable) {
            bassBoost = runCatching { BassBoost(0, id) }
                .onFailure { logWarn("BassBoost creation failed", it) }
                .getOrNull()
                ?.takeIf { it.strengthSupported || it.releaseAndFalse() }
        }
        if (virtualizerAvailable) {
            virtualizer = runCatching { Virtualizer(0, id) }
                .onFailure { logWarn("Virtualizer creation failed", it) }
                .getOrNull()
                ?.takeIf { it.strengthSupported || it.releaseAndFalse() }
        }
        logDebug(
            "Attached session $id: engine=${engine?.type} control=$hasControl " +
                "bass=${bassBoost != null} virt=${virtualizer != null}",
        )
    }

    /**
     * Creates the EQ effect with the current engine. If `DynamicsProcessing` fails, it is marked
     * unusable and creation is retried once with the fallback engine.
     */
    private fun createEqEffect(id: Int): EqEffect? {
        repeat(2) {
            val current = engine ?: return null
            val caps = capabilities ?: return null
            try {
                return current.create(id, caps)
            } catch (e: RuntimeException) {
                logWarn("${current.type} creation failed for session $id", e)
                if (current.type != EqEngineType.DynamicsProcessing) return null
                availableEngines -= current.type
                selectEngine()
            }
        }
        return null
    }

    private fun applyAll() {
        runEffectCall("applyAll") {
            eqEffect?.applyAll(settings)
            bassBoost?.let {
                it.setStrength(settings.bassBoostStrength.toShort())
                it.enabled = settings.bassBoostEnabled
            }
            virtualizer?.let {
                it.setStrength(settings.virtualizerStrength.toShort())
                it.enabled = settings.virtualizerEnabled
            }
        }
    }

    /**
     * Runs an AudioEffect call. Calls fail with UnsupportedOperationException / IllegalStateException
     * when another app holds control or the effect was released; that must never crash the app.
     */
    private fun runEffectCall(what: String, block: () -> Unit) {
        try {
            block()
        } catch (e: RuntimeException) {
            if (eqEffect != null && !hasControl) {
                logDebug("$what skipped: no effect control")
            } else {
                logWarn("$what failed", e)
                sessionFailed = true
            }
        }
    }

    /** Releases the effects of the current session; [sessionId] is left to the caller. */
    private fun releaseSessionEffects() {
        eqEffect?.let { runCatching { it.release() } }
        bassBoost?.let { runCatching { it.release() } }
        virtualizer?.let { runCatching { it.release() } }
        if (eqEffect != null) logDebug("Released effects for session $sessionId")
        eqEffect = null
        bassBoost = null
        virtualizer = null
        hasControl = false
        sessionFailed = false
    }

    private fun setCapabilities(caps: EqualizerCapabilities) {
        if (caps != capabilities) logDebug("Equalizer capabilities: $caps")
        capabilities = caps
        settings = settings.fittedTo(caps)
    }

    private fun publish() {
        val caps = capabilities
        val attached = sessionId != null
        val status = when {
            !anyEqListed -> EffectStatus.Unsupported
            caps == null -> EffectStatus.Error
            !attached -> EffectStatus.NotConnected
            eqEffect == null || sessionFailed -> EffectStatus.Error
            !hasControl -> EffectStatus.NoControl
            else -> EffectStatus.Active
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
                supported = if (attached) bassBoost != null else bassBoostAvailable,
                enabled = settings.bassBoostEnabled,
                strength = settings.bassBoostStrength,
            ),
            virtualizer = StrengthEffectState(
                supported = if (attached) virtualizer != null else virtualizerAvailable,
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
    }
}
