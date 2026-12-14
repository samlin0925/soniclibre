// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

/**
 * What the user wants the effects to be, independent of any audio session or engine.
 * The controller applies this to whichever session is attached, and re-applies it after
 * session changes or when effect control is regained.
 *
 * The band curve is stored together with its frequencies ([bandFrequenciesHz] / [bandLevels]),
 * so it can be remapped when the engine or band count changes (see [fittedTo]).
 */
data class EffectSettings(
    val equalizerEnabled: Boolean = true,
    val bandFrequenciesHz: List<Int> = emptyList(),
    val bandLevels: List<Int> = emptyList(),
    /** Input gain before the EQ, in millibels. Only applied by engines that support it. */
    val preampMillibel: Int = 0,
    val limiterEnabled: Boolean = true,
    /** Band count requested for `DynamicsProcessing`; ignored by the fixed-layout Equalizer engine. */
    val dynamicsBandCount: Int = DynamicsProcessingLayout.DEFAULT_BAND_COUNT,
    /** Debug override of the automatic engine choice; null means automatic. */
    val preferredEngine: EqEngineType? = null,
    /** Global output mix first (default), or app session broadcasts only. */
    val connectionMode: ConnectionMode = ConnectionMode.Auto,
    /** Debug only: treat the global output mix as unsupported without trying it. */
    val simulateGlobalUnsupported: Boolean = false,
    val bassBoostEnabled: Boolean = false,
    val bassBoostStrength: Int = 0,
    val virtualizerEnabled: Boolean = false,
    val virtualizerStrength: Int = 0,
    val selectedPresetId: String? = BuiltInPreset.Flat.id,
    val isModified: Boolean = false,
    /** Headphone correction applied after the user's EQ; null when none was imported. */
    val correction: HeadphoneCorrection? = null,
    val correctionEnabled: Boolean = true,
    /**
     * Settings → "Headphone correction": the optional feature as a whole, global for all outputs
     * (many people play on a speaker, with no headphones at all). Off hides the card and bypasses
     * every saved correction without deleting it.
     */
    val correctionFeatureEnabled: Boolean = false,
    /** Tone controls (see [ToneControls]); not part of presets. */
    val bassMillibel: Int = 0,
    val trebleMillibel: Int = 0,
    /** Left / right balance, [ToneControls.BALANCE_RANGE]; not part of presets. */
    val balance: Int = 0,
) {
    /** The correction to apply now, or null when there is none or it is switched off. */
    val activeCorrection: HeadphoneCorrection?
        get() = correction?.takeIf { correctionEnabled && correctionFeatureEnabled }

    /** What runs after the user's EQ: the active correction and the tone controls. */
    val postEq: PostEq
        get() = PostEq(activeCorrection, bassMillibel, trebleMillibel)

    /** True when tone and balance are all at their neutral position. */
    val isToneNeutral: Boolean
        get() = bassMillibel == 0 && trebleMillibel == 0 && balance == 0

    /**
     * Adapts the band curve to [capabilities]: remaps it when the band layout differs, then clamps
     * every level (and the preamp, when supported) to the engine range. The preamp value is kept
     * when the engine has no preamp, so switching back restores it.
     */
    fun fittedTo(capabilities: EqualizerCapabilities): EffectSettings {
        val targetHz = capabilities.centerFrequenciesHz
        val levels = when {
            bandFrequenciesHz == targetHz && bandLevels.size == targetHz.size -> bandLevels
            else -> BandCurve.remap(bandFrequenciesHz, bandLevels, targetHz)
        }.map { it.coerceIn(capabilities.minLevelMillibel, capabilities.maxLevelMillibel) }
        val preamp = capabilities.preampRangeMillibel?.let { preampMillibel.coerceIn(it) } ?: preampMillibel
        val fitted = copy(bandFrequenciesHz = targetHz, bandLevels = levels, preampMillibel = preamp)
        return if (fitted == this) this else fitted
    }

    /** Sets one band, clamped to the engine range. Out-of-range indices are ignored. */
    fun withBandLevel(index: Int, levelMillibel: Int, capabilities: EqualizerCapabilities): EffectSettings {
        if (index !in bandLevels.indices) return this
        val level = levelMillibel.coerceIn(capabilities.minLevelMillibel, capabilities.maxLevelMillibel)
        if (bandLevels[index] == level) return this
        return copy(bandLevels = bandLevels.toMutableList().also { it[index] = level }, isModified = true)
    }

    /** Sets the preamp, clamped to the engine range. Ignored when the engine has no preamp. */
    fun withPreamp(millibel: Int, capabilities: EqualizerCapabilities): EffectSettings {
        val range = capabilities.preampRangeMillibel ?: return this
        val value = millibel.coerceIn(range)
        if (value == preampMillibel) return this
        return copy(preampMillibel = value, isModified = true)
    }

    fun withDynamicsBandCount(bandCount: Int): EffectSettings =
        copy(dynamicsBandCount = DynamicsProcessingLayout.normalizeBandCount(bandCount))

    /** Resetting bands and preamp to 0 dB is the Flat preset. */
    fun withBandsReset(): EffectSettings = copy(
        bandLevels = bandLevels.map { 0 },
        preampMillibel = 0,
        selectedPresetId = BuiltInPreset.Flat.id,
        isModified = false,
    )

    fun withBassBoostStrength(strength: Int): EffectSettings = copy(bassBoostStrength = clampStrength(strength))

    fun withVirtualizerStrength(strength: Int): EffectSettings = copy(virtualizerStrength = clampStrength(strength))

    fun withBass(millibel: Int): EffectSettings = copy(bassMillibel = ToneControls.clampLevel(millibel))

    fun withTreble(millibel: Int): EffectSettings = copy(trebleMillibel = ToneControls.clampLevel(millibel))

    fun withBalance(balance: Int): EffectSettings = copy(balance = ToneControls.clampBalance(balance))

    /** Bass, treble and balance back to neutral; the EQ curve and preset stay. */
    fun withToneReset(): EffectSettings = copy(bassMillibel = 0, trebleMillibel = 0, balance = 0)

    /**
     * Selects a preset. Built-in presets replace the band curve with theirs, remapped and clamped
     * to [capabilities]; the preamp is kept. Custom presets only update the label until their
     * curves are stored (phase 7).
     */
    fun withPresetSelected(presetId: String, capabilities: EqualizerCapabilities?): EffectSettings {
        val selected = copy(selectedPresetId = presetId, isModified = false)
        val builtIn = builtInPresetFor(presetId) ?: return selected
        val curve = selected.copy(
            bandFrequenciesHz = BuiltInPresetCurves.FREQUENCIES_HZ,
            bandLevels = BuiltInPresetCurves.levelsMillibel(builtIn),
        )
        return if (capabilities != null) curve.fittedTo(capabilities) else curve
    }

    /**
     * Applies a custom preset: its curve (remapped and clamped to [capabilities]) and its preamp.
     * Unlike built-in presets, a custom preset brings its own preamp.
     */
    fun withCustomPresetSelected(preset: Preset.Custom, capabilities: EqualizerCapabilities?): EffectSettings {
        val curve = copy(
            bandFrequenciesHz = preset.curve.frequenciesHz,
            bandLevels = preset.curve.levelsMillibel,
            preampMillibel = preset.curve.preampMillibel,
            selectedPresetId = preset.id,
            isModified = false,
        )
        return if (capabilities != null) curve.fittedTo(capabilities) else curve
    }

    /** The current curve and preamp, to save as a custom preset. */
    fun toPresetCurve(): PresetCurve = PresetCurve(bandFrequenciesHz, bandLevels, preampMillibel)

    private fun clampStrength(strength: Int) = strength.coerceIn(0, StrengthEffectState.MAX_STRENGTH)
}
