// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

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
import com.soniclibre.app.domain.model.AudioPreferences
import com.soniclibre.app.domain.model.ConnectedSession
import com.soniclibre.app.domain.model.ConnectionMode
import com.soniclibre.app.domain.model.EffectSettings
import com.soniclibre.app.domain.model.EffectStatus
import com.soniclibre.app.domain.model.EffectTarget
import com.soniclibre.app.domain.model.EqEngineType
import com.soniclibre.app.domain.model.EqualizerBand
import com.soniclibre.app.domain.model.EqualizerCapabilities
import com.soniclibre.app.domain.model.GlobalApiCheck
import com.soniclibre.app.domain.model.GlobalSupport
import com.soniclibre.app.domain.model.GlobalVerdict
import com.soniclibre.app.domain.model.CorrectionSource
import com.soniclibre.app.domain.model.HeadphoneCorrection
import com.soniclibre.app.domain.model.ListeningTest
import com.soniclibre.app.domain.model.OutputDevice
import com.soniclibre.app.domain.model.OutputProfiles
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.SessionRegistry
import com.soniclibre.app.domain.model.SessionStatus
import com.soniclibre.app.domain.model.StrengthEffectState
import com.soniclibre.app.domain.model.aggregateSessionStatus
import com.soniclibre.app.domain.model.chooseEffectTarget
import com.soniclibre.app.domain.model.evaluateGlobalSupport
import com.soniclibre.app.domain.model.heardOn
import com.soniclibre.app.domain.model.selectEqEngine
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import com.soniclibre.app.domain.repository.AudioPreferencesStore
import com.soniclibre.app.domain.repository.EffectSettingsStore
import com.soniclibre.app.domain.repository.OutputProfilesStore
import com.soniclibre.app.domain.repository.AudioSessionBinder
import com.soniclibre.app.domain.repository.EffectEngineLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.UUID
import java.util.concurrent.Executors

/**
 * Owns the EQ engine effect, BassBoost and Virtualizer for every attached audio session.
 *
 * - Global first ([ConnectionMode.Auto], the default): on activation one set of effects goes on
 *   the global output mix (session 0), so the EQ works without any player cooperation and
 *   without "pause and play again". It is checked at the API level ([GlobalApiCheck]); if the
 *   device rejects it, or it later loses control or fails, the controller falls back to app
 *   sessions, and switches back when control returns.
 * - App sessions (fallback, or [ConnectionMode.AppSessionsOnly]): several sessions announced by
 *   players can be attached at once, up to [SessionRegistry.MAX_SESSIONS]; each gets its own set
 *   of effects and control state. While the global mix is used they are only tracked
 *   ([SessionStatus.Bypassed]). The two never carry effects together, so no audio is processed
 *   twice.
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
 * The connection mode and the listening test answer are kept in [preferences]; the answer only
 * counts for the build it was given on ([deviceFingerprint]). The EQ settings are kept in
 * [settingsStore]: restored before anything else and saved shortly after every change.
 *
 * The active output device is followed through [OutputDeviceMonitor]. With "remember the EQ for
 * each output device" on, switching outputs swaps the per-device part of the settings
 * ([OutputProfiles], kept in [outputProfilesStore]).
 *
 * @param appLabel resolves a package name to a user-visible app name, or null if unknown.
 */
class AudioEffectController(
    context: Context,
    private val appLabel: (packageName: String) -> String?,
    private val preferences: AudioPreferencesStore,
    private val settingsStore: EffectSettingsStore,
    private val outputProfilesStore: OutputProfilesStore,
    private val deviceFingerprint: String,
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

    /**
     * Effects on the global output mix. Kept while working, and also while another app holds
     * control (to be told when it returns); null when not tried, rejected or failed.
     */
    private var globalMix: SessionEffects? = null

    /** API-level result for the global mix; null when not tried (stopped or app sessions only). */
    private var globalCheck: GlobalApiCheck? = null

    /** Listening test answer for this build; null when not asked. False keeps the global mix off. */
    private var globalHeard: Boolean? = null

    /** Listening test phase on the global mix (true = boosted, false = flat); null when not testing. */
    private var testPhase: Boolean? = null

    /** Settings as last written to [settingsStore]; changes are saved after [SAVE_DELAY_MS]. */
    private var savedSettings: EffectSettings? = null
    private var saveJob: Job? = null

    /** True while the owner (foreground service) runs; no effects exist otherwise. */
    private var active = false

    private var outputProfiles = OutputProfiles()

    private val outputMonitor = OutputDeviceMonitor(audioManager) { device ->
        scope.launch { onOutputChanged(device) }
    }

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
            restorePreferences()
            probeEffects()
            selectEngine()
            publish()
            // After the restore, so the first report compares against the saved device.
            outputMonitor.start()
        }
    }

    // ---- EffectEngineLifecycle ----

    override fun activate() {
        scope.launch {
            if (active) return@launch
            active = true
            logDebug("Activated")
            startGlobal()
            attachTargets()
            publish()
        }
    }

    override fun deactivate() {
        scope.launch {
            if (!active) return@launch
            testPhase = null
            sessions.values.forEach(::releaseEffects)
            stopGlobal()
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
                    // While the global mix is used it already processes this app's audio.
                    if (effectTarget() == EffectTarget.AppSessions) {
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

    override fun restoreBandLevel(bandIndex: Int, levelMillibel: Int, isModified: Boolean) {
        scope.launch {
            val caps = capabilities ?: return@launch
            if (bandIndex !in settings.bandLevels.indices) return@launch
            settings = settings.withBandLevel(bandIndex, levelMillibel, caps).copy(isModified = isModified)
            forEachSession("restoreBandLevel") { it.eq?.setBandLevel(bandIndex, settings.bandLevels[bandIndex]) }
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

    override fun setConnectionMode(mode: ConnectionMode) {
        scope.launch {
            if (settings.connectionMode == mode) return@launch
            testPhase = null
            rebuildTargets { settings = settings.copy(connectionMode = mode) }
            logDebug("Connection mode $mode")
            savePreferences()
            publish()
        }
    }

    override fun setSimulateGlobalUnsupported(simulate: Boolean) {
        scope.launch {
            if (settings.simulateGlobalUnsupported == simulate) return@launch
            testPhase = null
            rebuildTargets { settings = settings.copy(simulateGlobalUnsupported = simulate) }
            publish()
        }
    }

    override fun setListeningTestPhase(boosted: Boolean?) {
        scope.launch {
            val global = globalMix
            val caps = capabilities
            if (global == null || caps == null || effectTarget() != EffectTarget.GlobalMix) {
                testPhase = null
                return@launch
            }
            if (testPhase == boosted) return@launch
            testPhase = boosted
            val applied = if (boosted == null) settings else ListeningTest.phaseSettings(settings, caps, boosted)
            applyAll(global, applied)
            logDebug("Listening test phase: ${boosted?.let { if (it) "boosted" else "flat" } ?: "off"}")
            publish()
        }
    }

    override fun setGlobalListeningResult(heard: Boolean?) {
        scope.launch {
            if (globalHeard == heard) return@launch
            testPhase = null
            if (heard == true) {
                globalHeard = true
                globalMix?.let(::applyAll)
            } else {
                // Not heard: drop the global mix. Forgotten: try it again so it can be retested.
                rebuildTargets { globalHeard = heard }
            }
            logDebug("Global listening result: $heard")
            savePreferences()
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

    override fun selectPreset(preset: Preset) = update(
        {
            when (preset) {
                is Preset.BuiltIn -> withPresetSelected(preset.id, capabilities)
                is Preset.Custom -> withCustomPresetSelected(preset, capabilities)
            }
        },
    ) {
        it.eq?.applyAll(settings)
    }

    override fun setHeadphoneCorrection(correction: HeadphoneCorrection?) =
        // Importing a file means the user wants the feature, e.g. a file opened from the browser.
        update({ copy(correction = correction, correctionEnabled = true, correctionFeatureEnabled = correctionFeatureEnabled || correction != null) }) {
            it.eq?.setPostEq(settings.postEq)
        }

    override fun setCorrectionFeatureEnabled(enabled: Boolean) = update({ copy(correctionFeatureEnabled = enabled) }) {
        it.eq?.setPostEq(settings.postEq)
    }

    override fun setCorrectionSource(source: CorrectionSource) =
        update({ copy(correction = correction?.copy(source = source)) }) {}

    override fun setCorrectionEnabled(enabled: Boolean) = update({ copy(correctionEnabled = enabled) }) {
        it.eq?.setPostEq(settings.postEq)
    }

    override fun setBass(millibel: Int) = update({ withBass(millibel) }) {
        it.eq?.setPostEq(settings.postEq)
    }

    override fun setTreble(millibel: Int) = update({ withTreble(millibel) }) {
        it.eq?.setPostEq(settings.postEq)
    }

    override fun setBalance(balance: Int) = update({ withBalance(balance) }) {
        it.eq?.setBalance(settings.balance)
    }

    override fun resetToneAndBalance() = update({ withToneReset() }) {
        it.eq?.setPostEq(settings.postEq)
        it.eq?.setBalance(settings.balance)
    }

    override fun setOutputProfilesEnabled(enabled: Boolean) {
        scope.launch {
            updateOutputProfiles(outputProfiles.withEnabled(enabled, settings))
            publish()
        }
    }

    override fun forgetOtherOutputs() {
        scope.launch {
            updateOutputProfiles(outputProfiles.forgetOthers(settings))
            publish()
        }
    }

    // ---- Internals (effect thread) ----

    /** The output changed: with per-device EQ on, the new device's settings replace the current ones. */
    private fun onOutputChanged(device: OutputDevice?) {
        val change = outputProfiles.onOutputChanged(device, settings)
        updateOutputProfiles(change.profiles)
        if (change.settings !== settings) {
            settings = capabilities?.let { change.settings.fittedTo(it) } ?: change.settings
            logDebug("Output ${device?.kind}: per-device EQ loaded")
            // The listening test keeps its own curve until it ends; it then restores these settings.
            if (testPhase == null) effectTargets().forEach { applyAll(it) }
        }
        publish()
    }

    private fun updateOutputProfiles(profiles: OutputProfiles) {
        if (profiles == outputProfiles) return
        outputProfiles = profiles
        scope.launch {
            runCatching { outputProfilesStore.save(profiles) }
                .onFailure {
                    if (it is CancellationException) throw it
                    logWarn("Saving output profiles failed", it)
                }
        }
    }

    /** Updates desired settings, applies the change to every session and publishes state. */
    private fun update(change: EffectSettings.() -> EffectSettings, apply: (SessionEffects) -> Unit) {
        scope.launch {
            settings = settings.change()
            forEachSession("update", apply)
            publish()
        }
    }

    private fun globalSupport(): GlobalSupport? = when {
        settings.connectionMode != ConnectionMode.Auto -> null
        // The user heard no difference: the global mix is not even tried.
        globalHeard == false -> GlobalSupport.Unsupported
        else -> globalCheck?.let { evaluateGlobalSupport(it, globalHeard) }
    }

    /** Runs on the effect thread before anything else, blocking it so no change races the load. */
    private fun restorePreferences() {
        val saved = runCatching { runBlocking { preferences.load() } }
            .onFailure { logWarn("Restoring audio preferences failed", it) }
            .getOrDefault(AudioPreferences())
        val savedEq = runCatching { runBlocking { settingsStore.load() } }
            .onFailure { logWarn("Restoring EQ settings failed", it) }
            .getOrNull()
        // The curve is fitted to the engine once its capabilities are probed.
        settings = (savedEq ?: settings).copy(connectionMode = saved.connectionMode, simulateGlobalUnsupported = false)
        savedSettings = settings
        globalHeard = saved.globalVerdict.heardOn(deviceFingerprint)
        outputProfiles = runCatching { runBlocking { outputProfilesStore.load() } }
            .onFailure { logWarn("Restoring output profiles failed", it) }
            .getOrDefault(OutputProfiles())
        logDebug("Restored: mode=${saved.connectionMode} heard=$globalHeard")
    }

    private fun savePreferences() {
        val snapshot = AudioPreferences(
            connectionMode = settings.connectionMode,
            globalVerdict = globalHeard?.let { GlobalVerdict(deviceFingerprint, it) },
        )
        scope.launch {
            runCatching { preferences.save(snapshot) }.onFailure { logWarn("Saving audio preferences failed", it) }
        }
    }

    private fun effectTarget(): EffectTarget = chooseEffectTarget(settings.connectionMode, globalSupport())

    /** What currently carries effects: the global mix, or the app sessions. */
    private fun effectTargets(): List<SessionEffects> = when (effectTarget()) {
        EffectTarget.GlobalMix -> listOfNotNull(globalMix)
        EffectTarget.AppSessions -> sessions.values.toList()
    }

    /** True while [session] is still one of ours (not released or replaced). */
    private fun isLive(session: SessionEffects): Boolean =
        session === globalMix || sessions[session.sessionId] === session

    /**
     * Puts effects on the global mix when running in automatic mode, and records the API check.
     * The effect is kept while working or while another app holds control (so we are told when
     * control returns); otherwise it is released and app sessions take over.
     */
    private fun startGlobal() {
        if (!active || settings.connectionMode != ConnectionMode.Auto || globalMix != null) return
        if (globalHeard == false) return
        if (settings.simulateGlobalUnsupported) {
            globalCheck = GlobalApiCheck.CreationFailed
            logDebug("Global mix: simulated as unsupported")
            return
        }
        val global = SessionEffects(GLOBAL_MIX_SESSION, packageName = null, appLabel = null)
        globalMix = global
        createEffects(global)
        val check = checkGlobal(global)
        globalCheck = check
        if (check != GlobalApiCheck.Working && check != GlobalApiCheck.NoControl) {
            releaseEffects(global)
            globalMix = null
        }
        logDebug("Global mix check: $check")
    }

    private fun stopGlobal() {
        globalMix?.let(::releaseEffects)
        globalMix = null
        globalCheck = null
    }

    /**
     * API-level check of a freshly created global mix effect. Some devices accept session 0 but
     * ignore it, which shows as an effect that will not stay enabled. The enabled state is
     * restored from the settings by the following applyAll.
     */
    private fun checkGlobal(global: SessionEffects): GlobalApiCheck {
        val eq = global.eq ?: return GlobalApiCheck.CreationFailed
        if (!global.hasControl) return GlobalApiCheck.NoControl
        return try {
            eq.setEnabled(true)
            if (eq.isEnabled()) GlobalApiCheck.Working else GlobalApiCheck.NotEnabled
        } catch (e: RuntimeException) {
            logWarn("Global mix enable check failed", e)
            GlobalApiCheck.NotEnabled
        }
    }

    /** Creates and applies the effects on whatever [effectTarget] says should carry them. */
    private fun attachTargets() {
        if (!active) return
        when (effectTarget()) {
            EffectTarget.GlobalMix -> globalMix?.let(::applyAll)
            EffectTarget.AppSessions -> sessions.values.forEach { session ->
                createEffects(session)
                applyAll(session)
            }
        }
    }

    /**
     * Releases every effect, runs [change], then tries the global mix again and attaches the new
     * targets. Releasing first means audio is never processed by both for a moment.
     */
    private fun rebuildTargets(change: () -> Unit) {
        sessions.values.forEach(::releaseEffects)
        stopGlobal()
        change()
        startGlobal()
        attachTargets()
    }

    /**
     * Moves the effects after the global mix changed state ([globalCheck] already updated):
     * from the global mix to app sessions or back. Does nothing when the target is unchanged.
     */
    private fun onGlobalChanged(before: EffectTarget) {
        val after = effectTarget()
        if (after == before) return
        logDebug("Effect target $before -> $after")
        when (after) {
            EffectTarget.AppSessions -> sessions.values.forEach { session ->
                createEffects(session)
                applyAll(session)
            }
            EffectTarget.GlobalMix -> {
                sessions.values.forEach(::releaseEffects)
                globalMix?.let(::applyAll)
            }
        }
    }

    /** An effect call on the global mix failed: drop it and fall back to app sessions. */
    private fun onGlobalFailed() {
        val before = effectTarget()
        globalMix?.let(::releaseEffects)
        globalMix = null
        globalCheck = GlobalApiCheck.Failed
        onGlobalChanged(before)
    }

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

    /** Re-creates the effects (and re-checks the global mix) after an engine or band-count change. */
    private fun reconfigure() {
        rebuildTargets { selectEngine() }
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
                if (!isLive(session) || session.eq !== eq) return@launch
                logDebug("Session $id: effect control ${if (controlGranted) "granted" else "lost"}")
                session.hasControl = controlGranted
                if (session === globalMix) {
                    val before = effectTarget()
                    globalCheck = if (controlGranted) GlobalApiCheck.Working else GlobalApiCheck.NoControl
                    onGlobalChanged(before)
                    // Regained without a target change: reapply what other apps may have overwritten.
                    if (controlGranted && before == EffectTarget.GlobalMix) applyAll(session)
                } else if (controlGranted) {
                    applyAll(session)
                }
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
            // Other sessions may still hold DynamicsProcessing effects; move those over.
            val others = (sessions.values + listOfNotNull(globalMix)).filter { it !== session && it.eq != null }
            others.forEach(::releaseEffects)
            selectEngine()
            val fallback = engine ?: return null
            val fallbackCaps = capabilities ?: return null
            others.forEach { other ->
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

    /** Applies [applied] (the user's settings, or a listening test phase) to [session]. */
    private fun applyAll(session: SessionEffects, applied: EffectSettings = settings) {
        runEffectCall(session, "applyAll") {
            session.eq?.applyAll(applied)
            session.bassBoost?.let {
                it.setStrength(applied.bassBoostStrength.toShort())
                it.enabled = applied.bassBoostEnabled
            }
            session.virtualizer?.let {
                it.setStrength(applied.virtualizerStrength.toShort())
                it.enabled = applied.virtualizerEnabled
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
                if (session === globalMix) onGlobalFailed()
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

    /** Saves the settings shortly after the last change, so dragging a slider writes once. */
    private fun scheduleSettingsSave() {
        if (settings == savedSettings) return
        val snapshot = settings
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(SAVE_DELAY_MS)
            // Only a successful save counts, so a failed one is retried on the next change.
            runCatching { settingsStore.save(snapshot) }
                .onSuccess { savedSettings = snapshot }
                .onFailure {
                    // A newer change cancelled this save; that one saves instead.
                    if (it is CancellationException) throw it
                    logWarn("Saving EQ settings failed", it)
                }
        }
    }

    private fun publish() {
        scheduleSettingsSave()
        val caps = capabilities
        val target = if (active) effectTarget() else null
        val connected = sessions.values.map {
            val status = if (target == EffectTarget.GlobalMix) SessionStatus.Bypassed else it.status
            ConnectedSession(it.sessionId, it.packageName, it.appLabel, status)
        }
        val targets = if (active) effectTargets() else emptyList()
        val attached = targets.any { it.eq != null }
        val shownLevels = caps?.let { appliedBandLevels(targets, it) } ?: settings.bandLevels
        val status = when {
            !anyEqListed -> EffectStatus.Unsupported
            caps == null -> EffectStatus.Error
            !active -> EffectStatus.Stopped
            target == EffectTarget.GlobalMix ->
                aggregateSessionStatus(listOfNotNull(globalMix?.status)) ?: EffectStatus.Error
            else -> aggregateSessionStatus(connected.map { it.status }) ?: EffectStatus.NotConnected
        }
        _state.value = AudioEffectsState(
            status = status,
            equalizerEnabled = settings.equalizerEnabled,
            bands = caps?.centerFrequenciesHz?.mapIndexed { i, hz ->
                EqualizerBand(hz, shownLevels.getOrElse(i) { 0 })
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
            bassMillibel = settings.bassMillibel,
            trebleMillibel = settings.trebleMillibel,
            balance = settings.balance,
            // Like Bass Boost: the live effects decide once attached (a mono output has no balance).
            balanceSupported = if (attached) targets.any { it.eq?.supportsBalance == true } else caps?.supportsBalance == true,
            sessions = connected,
            connectionMode = settings.connectionMode,
            effectTarget = target,
            globalSupport = if (active) globalSupport() else null,
            globalHeard = globalHeard,
            listeningTestRunning = testPhase != null,
            simulateGlobalUnsupported = settings.simulateGlobalUnsupported,
            serviceRunning = active,
            correction = settings.correction,
            correctionEnabled = settings.correctionEnabled,
            correctionFeatureEnabled = settings.correctionFeatureEnabled,
            outputDevice = outputProfiles.current,
            outputProfilesEnabled = outputProfiles.enabled,
            otherSavedOutputs = outputProfiles.otherSavedCount,
        )
    }

    /**
     * The band levels to show: what a live effect reports holding, so an engine that stores a
     * coarser step (the legacy Equalizer on some devices) shows what is really applied. The
     * desired [settings] stay as set, so switching to an exact engine keeps the finer values.
     * Falls back to the desired levels when no effect under our control can be read, or during
     * the listening test (the effect then holds the test curve, not the user's).
     */
    private fun appliedBandLevels(targets: List<SessionEffects>, caps: EqualizerCapabilities): List<Int> {
        if (testPhase != null) return settings.bandLevels
        val readable = targets.firstOrNull { it.eq != null && it.hasControl && !it.failed }
        val read = readable?.let { session ->
            runCatching { session.eq?.readBandLevels() }
                .onFailure { logDebug("Reading band levels failed for session ${session.sessionId}: $it") }
                .getOrNull()
        }
        return read?.takeIf { it.size == caps.bandCount } ?: settings.bandLevels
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

        const val SAVE_DELAY_MS = 500L

        /** The global output mix. Deprecated by Android and unreliable on some devices; always checked. */
        const val GLOBAL_MIX_SESSION = 0
    }
}
