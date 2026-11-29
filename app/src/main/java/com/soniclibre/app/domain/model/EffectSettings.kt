package com.soniclibre.app.domain.model

/** Capabilities reported by the device equalizer. Levels in millibels, frequencies in Hz. */
data class EqualizerCapabilities(
    val centerFrequenciesHz: List<Int>,
    val minLevelMillibel: Int,
    val maxLevelMillibel: Int,
) {
    val bandCount: Int get() = centerFrequenciesHz.size

    companion object {
        /** Android reports center frequencies in milliHertz. */
        fun milliHertzToHertz(milliHertz: Int): Int = (milliHertz + 500) / 1_000
    }
}

/**
 * What the user wants the effects to be, independent of any audio session.
 * The controller applies this to whichever session is attached, and re-applies it after
 * session changes or when effect control is regained.
 */
data class EffectSettings(
    val equalizerEnabled: Boolean = true,
    val bandLevels: List<Int> = emptyList(),
    val bassBoostEnabled: Boolean = false,
    val bassBoostStrength: Int = 0,
    val virtualizerEnabled: Boolean = false,
    val virtualizerStrength: Int = 0,
    val selectedPresetId: String? = BuiltInPreset.Flat.id,
    val isModified: Boolean = false,
) {
    /** Resizes [bandLevels] to the device band count, keeping existing values and padding with 0 dB. */
    fun fittedTo(bandCount: Int): EffectSettings =
        if (bandLevels.size == bandCount) this else copy(bandLevels = List(bandCount) { bandLevels.getOrElse(it) { 0 } })

    /** Sets one band, clamped to the device range. Out-of-range indices are ignored. */
    fun withBandLevel(index: Int, levelMillibel: Int, capabilities: EqualizerCapabilities): EffectSettings {
        if (index !in bandLevels.indices) return this
        val level = levelMillibel.coerceIn(capabilities.minLevelMillibel, capabilities.maxLevelMillibel)
        if (bandLevels[index] == level) return this
        return copy(bandLevels = bandLevels.toMutableList().also { it[index] = level }, isModified = true)
    }

    /** Resetting to 0 dB is the Flat preset. */
    fun withBandsReset(): EffectSettings =
        copy(bandLevels = bandLevels.map { 0 }, selectedPresetId = BuiltInPreset.Flat.id, isModified = false)

    fun withBassBoostStrength(strength: Int): EffectSettings = copy(bassBoostStrength = clampStrength(strength))

    fun withVirtualizerStrength(strength: Int): EffectSettings = copy(virtualizerStrength = clampStrength(strength))

    // Preset curves are applied in phase 6; for now selection updates the label only.
    fun withPresetSelected(presetId: String): EffectSettings = copy(selectedPresetId = presetId, isModified = false)

    private fun clampStrength(strength: Int) = strength.coerceIn(0, StrengthEffectState.MAX_STRENGTH)
}
