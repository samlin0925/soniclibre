// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class EffectSettingsTest {

    private val caps = EqualizerCapabilities(listOf(60, 230, 910, 3_600, 14_000), -1_500, 1_500)
    private val dp10 = DynamicsProcessingLayout.capabilities(10)
    private val dp5 = DynamicsProcessingLayout.capabilities(5)

    @Test
    fun milliHertzToHertz_rounds() {
        assertEquals(60, EqualizerCapabilities.milliHertzToHertz(60_000))
        assertEquals(3_600, EqualizerCapabilities.milliHertzToHertz(3_600_000))
        assertEquals(14_000, EqualizerCapabilities.milliHertzToHertz(13_999_600))
    }

    @Test
    fun fittedTo_emptyCurve_isFlatWithEngineFrequencies() {
        val s = EffectSettings().fittedTo(caps)
        assertEquals(caps.centerFrequenciesHz, s.bandFrequenciesHz)
        assertEquals(listOf(0, 0, 0, 0, 0), s.bandLevels)
    }

    @Test
    fun fittedTo_sameLayout_returnsSameInstance() {
        val s = EffectSettings().fittedTo(caps)
        assertSame(s, s.fittedTo(caps))
    }

    @Test
    fun fittedTo_differentLayout_remapsCurve() {
        val tenBand = EffectSettings().fittedTo(dp10).withBandLevel(1, 600, dp10) // 62 Hz
        val fiveBand = tenBand.fittedTo(dp5)
        assertEquals(dp5.centerFrequenciesHz, fiveBand.bandFrequenciesHz)
        assertEquals(listOf(600, 0, 0, 0, 0), fiveBand.bandLevels)
    }

    @Test
    fun fittedTo_clampsLevelsToNewRange() {
        val s = EffectSettings().fittedTo(caps).withBandLevel(0, 1_500, caps).fittedTo(dp10)
        assertTrue(s.bandLevels.all { it in -1_200..1_200 })
        assertEquals(1_200, s.bandLevels[0])
    }

    @Test
    fun fittedTo_keepsPreampWhenEngineHasNone() {
        val s = EffectSettings().fittedTo(dp10).withPreamp(-300, dp10).fittedTo(caps)
        assertEquals(-300, s.preampMillibel)
    }

    @Test
    fun withBandLevel_clampsToEngineRange_andMarksModified() {
        val s = EffectSettings().fittedTo(caps)
        val high = s.withBandLevel(2, 9_999, caps)
        assertEquals(1_500, high.bandLevels[2])
        assertTrue(high.isModified)
        assertEquals(-1_500, s.withBandLevel(0, -9_999, caps).bandLevels[0])
    }

    @Test
    fun withBandLevel_invalidIndexOrSameValue_isNoOp() {
        val s = EffectSettings().fittedTo(caps)
        assertSame(s, s.withBandLevel(7, 300, caps))
        assertSame(s, s.withBandLevel(-1, 300, caps))
        assertSame(s, s.withBandLevel(0, 0, caps))
    }

    @Test
    fun withPreamp_clampsAndMarksModified() {
        val s = EffectSettings().fittedTo(dp10)
        assertEquals(600, s.withPreamp(5_000, dp10).preampMillibel)
        assertEquals(-1_200, s.withPreamp(-5_000, dp10).preampMillibel)
        assertTrue(s.withPreamp(-300, dp10).isModified)
        assertSame(s, s.withPreamp(0, dp10))
    }

    @Test
    fun withPreamp_ignoredWithoutPreampSupport() {
        val s = EffectSettings().fittedTo(caps)
        assertSame(s, s.withPreamp(-300, caps))
    }

    @Test
    fun withDynamicsBandCount_normalizesUnsupportedCounts() {
        assertEquals(5, EffectSettings().withDynamicsBandCount(5).dynamicsBandCount)
        assertEquals(10, EffectSettings().withDynamicsBandCount(7).dynamicsBandCount)
    }

    @Test
    fun withBandsReset_isFlatPresetAndResetsPreamp() {
        val s = EffectSettings(selectedPresetId = BuiltInPreset.Rock.id)
            .fittedTo(dp10)
            .withBandLevel(1, 600, dp10)
            .withPreamp(-400, dp10)
            .withBandsReset()
        assertTrue(s.bandLevels.all { it == 0 })
        assertEquals(0, s.preampMillibel)
        assertEquals(BuiltInPreset.Flat.id, s.selectedPresetId)
        assertFalse(s.isModified)
    }

    @Test
    fun strengths_areClamped() {
        assertEquals(1_000, EffectSettings().withBassBoostStrength(5_000).bassBoostStrength)
        assertEquals(0, EffectSettings().withVirtualizerStrength(-1).virtualizerStrength)
        assertEquals(400, EffectSettings().withVirtualizerStrength(400).virtualizerStrength)
    }

    @Test
    fun withPresetSelected_clearsModified() {
        val s = EffectSettings().fittedTo(caps)
            .withBandLevel(0, 300, caps)
            .withPresetSelected(BuiltInPreset.Jazz.id, caps)
        assertEquals(BuiltInPreset.Jazz.id, s.selectedPresetId)
        assertFalse(s.isModified)
    }

    @Test
    fun withPresetSelected_builtIn_appliesCurveOnTenBands() {
        val s = EffectSettings().fittedTo(dp10).withPresetSelected(BuiltInPreset.BassBoost.id, dp10)
        assertEquals(listOf(600, 500, 400, 200, 0, 0, 0, 0, 0, 0), s.bandLevels)
        assertEquals(dp10.centerFrequenciesHz, s.bandFrequenciesHz)
    }

    @Test
    fun withPresetSelected_builtIn_remapsToDeviceBands() {
        // Device bands 60 / 230 / 910 / 3600 / 14000 Hz, interpolated on the log axis.
        val s = EffectSettings().fittedTo(caps).withPresetSelected(BuiltInPreset.TrebleBoost.id, caps)
        assertEquals(caps.centerFrequenciesHz, s.bandFrequenciesHz)
        assertEquals(0, s.bandLevels[0])
        assertEquals(0, s.bandLevels[1])
        assertTrue(s.bandLevels[3] in 300..400)
        assertTrue(s.bandLevels[4] in 500..600)
    }

    @Test
    fun withPresetSelected_keepsPreamp() {
        val s = EffectSettings().fittedTo(dp10).withPreamp(-300, dp10).withPresetSelected(BuiltInPreset.Rock.id, dp10)
        assertEquals(-300, s.preampMillibel)
    }

    @Test
    fun withCustomPresetSelected_appliesCurveAndPreamp() {
        val tuned = EffectSettings().fittedTo(dp10).withBandLevel(2, 300, dp10).withPreamp(-300, dp10)
        val preset = Preset.Custom("custom.1", "Mine", tuned.toPresetCurve())
        val s = EffectSettings().fittedTo(dp10).withCustomPresetSelected(preset, dp10)
        assertEquals(tuned.bandLevels, s.bandLevels)
        assertEquals(-300, s.preampMillibel)
        assertEquals("custom.1", s.selectedPresetId)
        assertFalse(s.isModified)
    }

    @Test
    fun withCustomPresetSelected_remapsToOtherBandLayouts() {
        // Saved on 10 bands, applied on the 5-band device equalizer.
        val tenBand = EffectSettings().fittedTo(dp10).withPresetSelected(BuiltInPreset.BassBoost.id, dp10)
        val preset = Preset.Custom("custom.1", "Bass", tenBand.toPresetCurve())
        val caps = EqualizerCapabilities(listOf(60, 230, 910, 3_600, 14_000), -1_500, 1_500)
        val s = EffectSettings().fittedTo(caps).withCustomPresetSelected(preset, caps)
        assertEquals(caps.centerFrequenciesHz, s.bandFrequenciesHz)
        assertTrue(s.bandLevels[0] > s.bandLevels[2])
        assertEquals(0, s.bandLevels[4])
    }

    @Test
    fun withCustomPresetSelected_clampsToDeviceRange() {
        val loud = Preset.Custom("custom.1", "Loud", PresetCurve(listOf(60, 16_000), listOf(3_000, -3_000)))
        val caps = EqualizerCapabilities(listOf(60, 16_000), -600, 600)
        val s = EffectSettings().fittedTo(caps).withCustomPresetSelected(loud, caps)
        assertEquals(listOf(600, -600), s.bandLevels)
    }

    @Test
    fun builtInCurves_coverEveryPresetWithinSixDecibels() {
        BuiltInPreset.entries.forEach { preset ->
            val levels = BuiltInPresetCurves.levelsMillibel(preset)
            assertEquals(BuiltInPresetCurves.FREQUENCIES_HZ.size, levels.size)
            assertTrue(levels.all { it in -1_200..600 })
        }
        assertEquals(BuiltInPreset.Normal, builtInPresetFor(BuiltInPreset.Normal.id))
        assertEquals(null, builtInPresetFor("custom.1"))
    }
}
