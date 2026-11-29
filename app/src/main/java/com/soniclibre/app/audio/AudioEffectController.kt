// Virtualizer is deprecated since API 35 in favor of android.media.Spatializer, which is a
// system-level spatial-audio switch rather than an adjustable effect. Virtualizer is part of the
// first-release scope and still works on devices that provide it, so it is used only when the
// device reports it (see probeCapabilities) and reported as unsupported otherwise.
@file:Suppress("DEPRECATION")

package com.soniclibre.app.audio

import android.content.Context
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.util.Log
import com.soniclibre.app.BuildConfig
import com.soniclibre.app.domain.model.AudioEffectsState
import com.soniclibre.app.domain.model.EffectSettings
import com.soniclibre.app.domain.model.EffectStatus
import com.soniclibre.app.domain.model.EqualizerBand
import com.soniclibre.app.domain.model.EqualizerCapabilities
import com.soniclibre.app.domain.model.StrengthEffectState
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import com.soniclibre.app.domain.repository.AudioSessionBinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

/**
 * Owns the Android Equalizer, BassBoost and Virtualizer for one audio session at a time.
 *
 * - The user's desired [EffectSettings] are kept independently of any session and re-applied
 *   whenever a session is attached or effect control is regained.
 * - Every AudioEffect call runs on a single dedicated thread, so there are no races between UI
 *   changes, session changes and control callbacks.
 * - Device capabilities are probed once at startup so the UI can show the real bands even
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
    private var settings = EffectSettings()
    private var capabilities: EqualizerCapabilities? = null
    private var equalizerAvailable = false
    private var bassBoostAvailable = false
    private var virtualizerAvailable = false
    private var probeFailed = false

    private var sessionId: Int? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var hasControl = false
    private var sessionFailed = false

    init {
        scope.launch {
            probeCapabilities()
            publish()
        }
    }

    // ---- AudioSessionBinder ----

    override fun attachSession(audioSessionId: Int) {
        scope.launch {
            if (audioSessionId == sessionId) return@launch
            releaseEffects()
            if (audioSessionId <= 0) {
                // 0 is the deprecated global mix and negative means "unset"; never attach to them.
                logWarn("Ignoring invalid audio session $audioSessionId")
            } else {
                sessionId = audioSessionId
                createEffects(audioSessionId)
                applyAll()
            }
            publish()
        }
    }

    override fun detachSession(audioSessionId: Int) {
        scope.launch {
            if (audioSessionId != sessionId) return@launch
            releaseEffects()
            publish()
        }
    }

    // ---- AudioEffectsRepository ----

    override fun setEqualizerEnabled(enabled: Boolean) = update({ copy(equalizerEnabled = enabled) }) {
        equalizer?.enabled = settings.equalizerEnabled
    }

    override fun setBandLevel(bandIndex: Int, levelMillibel: Int) {
        scope.launch {
            val caps = capabilities ?: return@launch
            val updated = settings.withBandLevel(bandIndex, levelMillibel, caps)
            if (updated === settings) return@launch
            settings = updated
            runEffectCall("setBandLevel") {
                equalizer?.setBandLevel(bandIndex.toShort(), settings.bandLevels[bandIndex].toShort())
            }
            publish()
        }
    }

    override fun resetBands() = update({ withBandsReset() }) { applyBandLevels() }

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

    private fun probeCapabilities() {
        val descriptors = runCatching { AudioEffect.queryEffects() }
            .onFailure { logWarn("queryEffects failed", it) }
            .getOrNull()
            .orEmpty()
        equalizerAvailable = descriptors.any { it.type == AudioEffect.EFFECT_TYPE_EQUALIZER }
        bassBoostAvailable = descriptors.any { it.type == AudioEffect.EFFECT_TYPE_BASS_BOOST }
        virtualizerAvailable = descriptors.any { it.type == AudioEffect.EFFECT_TYPE_VIRTUALIZER }
        logDebug("Effects available: eq=$equalizerAvailable bass=$bassBoostAvailable virt=$virtualizerAvailable")
        if (!equalizerAvailable) return

        // Read band layout from a throwaway equalizer on a fresh, silent session.
        val probe = runCatching { Equalizer(0, audioManager.generateAudioSessionId()) }
            .onFailure { logWarn("Equalizer probe failed", it) }
            .getOrNull()
        if (probe == null) {
            probeFailed = true
            return
        }
        try {
            setCapabilities(readCapabilities(probe))
        } catch (e: RuntimeException) {
            probeFailed = true
            logWarn("Reading equalizer capabilities failed", e)
        } finally {
            probe.release()
        }
    }

    private fun createEffects(id: Int) {
        sessionFailed = false
        val eq = runCatching { Equalizer(0, id) }
            .onFailure { logWarn("Equalizer creation failed for session $id", it) }
            .getOrNull()
        if (eq == null) {
            sessionFailed = true
            return
        }
        equalizer = eq
        runCatching { setCapabilities(readCapabilities(eq)) }.onFailure { logWarn("Reading capabilities failed", it) }
        hasControl = eq.hasControl()
        eq.setControlStatusListener { _, controlGranted ->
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
        logDebug("Attached session $id: control=$hasControl bass=${bassBoost != null} virt=${virtualizer != null}")
    }

    private fun applyAll() {
        runEffectCall("applyAll") {
            applyBandLevels()
            equalizer?.enabled = settings.equalizerEnabled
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

    private fun applyBandLevels() {
        val eq = equalizer ?: return
        settings.bandLevels.forEachIndexed { band, level -> eq.setBandLevel(band.toShort(), level.toShort()) }
    }

    /**
     * Runs an AudioEffect call. Calls fail with UnsupportedOperationException / IllegalStateException
     * when another app holds control or the effect was released; that must never crash the app.
     */
    private fun runEffectCall(what: String, block: () -> Unit) {
        try {
            block()
        } catch (e: RuntimeException) {
            if (equalizer != null && !hasControl) {
                logDebug("$what skipped: no effect control")
            } else {
                logWarn("$what failed", e)
                sessionFailed = true
            }
        }
    }

    private fun releaseEffects() {
        equalizer?.let { eq ->
            runCatching { eq.setControlStatusListener(null) }
            runCatching { eq.release() }
        }
        bassBoost?.let { runCatching { it.release() } }
        virtualizer?.let { runCatching { it.release() } }
        if (sessionId != null) logDebug("Released effects for session $sessionId")
        equalizer = null
        bassBoost = null
        virtualizer = null
        sessionId = null
        hasControl = false
        sessionFailed = false
    }

    private fun readCapabilities(eq: Equalizer): EqualizerCapabilities {
        val bands = eq.numberOfBands.toInt()
        val range = eq.bandLevelRange
        return EqualizerCapabilities(
            centerFrequenciesHz = (0 until bands).map {
                EqualizerCapabilities.milliHertzToHertz(eq.getCenterFreq(it.toShort()))
            },
            minLevelMillibel = range[0].toInt(),
            maxLevelMillibel = range[1].toInt(),
        )
    }

    private fun setCapabilities(caps: EqualizerCapabilities) {
        if (caps != capabilities) logDebug("Equalizer capabilities: $caps")
        capabilities = caps
        settings = settings.fittedTo(caps.bandCount)
    }

    private fun publish() {
        val caps = capabilities
        val attached = sessionId != null
        val status = when {
            !equalizerAvailable -> EffectStatus.Unsupported
            caps == null || probeFailed && !attached -> EffectStatus.Error
            !attached -> EffectStatus.NotConnected
            equalizer == null || sessionFailed -> EffectStatus.Error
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
