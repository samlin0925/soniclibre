// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

/** Overall connection / health status of the audio effects across all attached sessions. */
enum class EffectStatus {
    /** The background service is not running, so no effects exist (settings can still be edited). */
    Stopped,

    /** Using app sessions and none is attached (for example, nothing is playing). */
    NotConnected,

    /** Effects run on the global mix or on at least one app session, under our control. */
    Active,

    /** The device does not provide the equalizer effect. */
    Unsupported,

    /** Another app currently holds control of the effect. */
    NoControl,

    /** Effect creation or an effect call failed. */
    Error,
}

/** One equalizer band of the active engine. Levels are in millibels (1 dB = 100 mB). */
data class EqualizerBand(
    val centerFrequencyHz: Int,
    val levelMillibel: Int,
)

/** State of a strength-based effect such as BassBoost or Virtualizer. Strength range is 0..[MAX_STRENGTH]. */
data class StrengthEffectState(
    val supported: Boolean,
    val enabled: Boolean,
    val strength: Int,
) {
    companion object {
        const val MAX_STRENGTH = 1000
        val Unavailable = StrengthEffectState(supported = false, enabled = false, strength = 0)
    }
}

/** The curve and preamp shown now, to save as a custom preset. */
fun AudioEffectsState.toPresetCurve(): PresetCurve = PresetCurve(
    frequenciesHz = bands.map { it.centerFrequencyHz },
    levelsMillibel = bands.map { it.levelMillibel },
    preampMillibel = preampMillibel,
)

data class AudioEffectsState(
    val status: EffectStatus,
    val equalizerEnabled: Boolean,
    /** Empty when the device capabilities are not known (not connected / unsupported). */
    val bands: List<EqualizerBand>,
    val minLevelMillibel: Int,
    val maxLevelMillibel: Int,
    val bassBoost: StrengthEffectState,
    val virtualizer: StrengthEffectState,
    val selectedPresetId: String?,
    /** True when the band levels were changed by hand after selecting a preset. */
    val isModified: Boolean,
    /** Engine processing the audio; null when no engine can run on this device. */
    val engine: EqEngineType?,
    /** Engines usable on this device, for the debug engine override. */
    val availableEngines: List<EqEngineType>,
    /** Debug override of the automatic engine choice; null means automatic. */
    val preferredEngine: EqEngineType?,
    /** Band counts the user can choose between; empty when fixed by the device. */
    val bandCountOptions: List<Int>,
    val preampMillibel: Int,
    /** Null when the active engine has no preamp. */
    val preampRangeMillibel: IntRange?,
    val limiterSupported: Boolean,
    val limiterEnabled: Boolean,
    /** App sessions reported by players, oldest first ([SessionStatus.Bypassed] while the global mix is used). */
    val sessions: List<ConnectedSession>,
    val connectionMode: ConnectionMode,
    /** Where effects run now; null while stopped. */
    val effectTarget: EffectTarget?,
    /** Global output mix support; null while stopped or in [ConnectionMode.AppSessionsOnly]. */
    val globalSupport: GlobalSupport?,
    /** Listening test answer saved for this device build; null when not asked. */
    val globalHeard: Boolean?,
    /** True while the listening test curve is on the global mix instead of the user's settings. */
    val listeningTestRunning: Boolean,
    /** Debug only: pretend the device rejects global effects, to test the fallback. */
    val simulateGlobalUnsupported: Boolean,
    /** True while the background service owns the effects. */
    val serviceRunning: Boolean,
    /** Imported headphone correction; null when none. */
    val correction: HeadphoneCorrection? = null,
    val correctionEnabled: Boolean = true,
    /** Settings → "Headphone correction"; the card is shown only when on. */
    val correctionFeatureEnabled: Boolean = false,
    /** Where media most likely plays now; null when unknown. */
    val outputDevice: OutputDevice? = null,
    /** "Remember the EQ for each output device". */
    val outputProfilesEnabled: Boolean = false,
    /** Output devices with saved EQ, not counting the current one. */
    val otherSavedOutputs: Int = 0,
    /** Tone controls; available whenever the band layout is known (see [ToneControls]). */
    val bassMillibel: Int = 0,
    val trebleMillibel: Int = 0,
    val balance: Int = 0,
    /** False with the legacy Equalizer engine or a mono output. */
    val balanceSupported: Boolean = false,
) {
    val isToneNeutral: Boolean get() = bassMillibel == 0 && trebleMillibel == 0 && balance == 0

    companion object {
        val Disconnected = AudioEffectsState(
            status = EffectStatus.Stopped,
            equalizerEnabled = false,
            bands = emptyList(),
            minLevelMillibel = 0,
            maxLevelMillibel = 0,
            bassBoost = StrengthEffectState.Unavailable,
            virtualizer = StrengthEffectState.Unavailable,
            selectedPresetId = null,
            isModified = false,
            engine = null,
            availableEngines = emptyList(),
            preferredEngine = null,
            bandCountOptions = emptyList(),
            preampMillibel = 0,
            preampRangeMillibel = null,
            limiterSupported = false,
            limiterEnabled = false,
            sessions = emptyList(),
            connectionMode = ConnectionMode.Auto,
            effectTarget = null,
            globalSupport = null,
            globalHeard = null,
            listeningTestRunning = false,
            simulateGlobalUnsupported = false,
            serviceRunning = false,
        )
    }
}
