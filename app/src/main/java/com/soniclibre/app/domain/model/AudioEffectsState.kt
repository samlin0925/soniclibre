package com.soniclibre.app.domain.model

/** Connection / health status of the audio effects attached to the player session. */
enum class EffectStatus {
    /** No audio session is available yet (for example, nothing is playing). */
    NotConnected,

    /** Effects are attached to a real audio session and under our control. */
    Active,

    /** The device does not provide the equalizer effect. */
    Unsupported,

    /** Another app currently holds control of the effect. */
    NoControl,

    /** Effect creation or an effect call failed. */
    Error,

    /** Debug-only simulated data; nothing is applied to real audio. */
    Preview,
}

/** One equalizer band as reported by the device. Levels are in millibels (1 dB = 100 mB). */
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
) {
    companion object {
        val Disconnected = AudioEffectsState(
            status = EffectStatus.NotConnected,
            equalizerEnabled = false,
            bands = emptyList(),
            minLevelMillibel = 0,
            maxLevelMillibel = 0,
            bassBoost = StrengthEffectState.Unavailable,
            virtualizer = StrengthEffectState.Unavailable,
            selectedPresetId = null,
            isModified = false,
        )
    }
}
