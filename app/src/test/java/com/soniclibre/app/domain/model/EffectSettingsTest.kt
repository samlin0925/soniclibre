package com.soniclibre.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class EffectSettingsTest {

    private val caps = EqualizerCapabilities(listOf(60, 230, 910, 3_600, 14_000), -1_500, 1_500)

    @Test
    fun milliHertzToHertz_rounds() {
        assertEquals(60, EqualizerCapabilities.milliHertzToHertz(60_000))
        assertEquals(3_600, EqualizerCapabilities.milliHertzToHertz(3_600_000))
        assertEquals(14_000, EqualizerCapabilities.milliHertzToHertz(13_999_600))
    }

    @Test
    fun fittedTo_padsWithZeroAndKeepsExisting() {
        val s = EffectSettings(bandLevels = listOf(100, 200)).fittedTo(5)
        assertEquals(listOf(100, 200, 0, 0, 0), s.bandLevels)
    }

    @Test
    fun fittedTo_truncatesExtraBands() {
        val s = EffectSettings(bandLevels = listOf(1, 2, 3, 4, 5, 6)).fittedTo(5)
        assertEquals(listOf(1, 2, 3, 4, 5), s.bandLevels)
    }

    @Test
    fun fittedTo_sameSize_returnsSameInstance() {
        val s = EffectSettings(bandLevels = listOf(0, 0, 0, 0, 0))
        assertSame(s, s.fittedTo(5))
    }

    @Test
    fun withBandLevel_clampsToDeviceRange_andMarksModified() {
        val s = EffectSettings().fittedTo(5)
        val high = s.withBandLevel(2, 9_999, caps)
        assertEquals(1_500, high.bandLevels[2])
        assertTrue(high.isModified)
        assertEquals(-1_500, s.withBandLevel(0, -9_999, caps).bandLevels[0])
    }

    @Test
    fun withBandLevel_invalidIndexOrSameValue_isNoOp() {
        val s = EffectSettings().fittedTo(5)
        assertSame(s, s.withBandLevel(7, 300, caps))
        assertSame(s, s.withBandLevel(-1, 300, caps))
        assertSame(s, s.withBandLevel(0, 0, caps))
    }

    @Test
    fun withBandsReset_isFlatPreset() {
        val s = EffectSettings(selectedPresetId = BuiltInPreset.Rock.id)
            .fittedTo(5)
            .withBandLevel(1, 600, caps)
            .withBandsReset()
        assertEquals(listOf(0, 0, 0, 0, 0), s.bandLevels)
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
        val s = EffectSettings().fittedTo(5).withBandLevel(0, 300, caps).withPresetSelected(BuiltInPreset.Jazz.id)
        assertEquals(BuiltInPreset.Jazz.id, s.selectedPresetId)
        assertFalse(s.isModified)
    }
}
