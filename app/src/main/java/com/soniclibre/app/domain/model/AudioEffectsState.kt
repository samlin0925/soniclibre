package com.soniclibre.app.domain.model

/** Overall connection / health status of the audio effects across all attached sessions. */
enum class EffectStatus {
    /** The background service is not running, so no effects exist (settings can still be edited). */
    Stopped,

    /** No audio session is attached (for example, nothing is playing). */
    NotConnected,

    /** Effects are attached to at least one audio session and under our control. */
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
    /** App sessions reported by players, oldest first ([SessionStatus.Bypassed] in compatibility mode). */
    val sessions: List<ConnectedSession>,
    val compatibilityMode: Boolean,
    /** Status of the global output mix effects; null when compatibility mode is off or stopped. */
    val globalStatus: SessionStatus?,
    /** True while the background service owns the effects. */
    val serviceRunning: Boolean,
) {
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
            compatibilityMode = false,
            globalStatus = null,
            serviceRunning = false,
        )
    }
}
