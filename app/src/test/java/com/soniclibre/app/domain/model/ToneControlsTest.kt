// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ToneControlsTest {

    private val bands = DynamicsProcessingLayout.CORRECTION_BANDS_HZ

    @Test
    fun clampLevel_snapsToHalfDecibelsWithinRange() {
        assertEquals(0, ToneControls.clampLevel(24))
        assertEquals(50, ToneControls.clampLevel(26))
        assertEquals(-350, ToneControls.clampLevel(-340))
        assertEquals(1_200, ToneControls.clampLevel(2_000))
        assertEquals(-1_200, ToneControls.clampLevel(-2_000))
    }

    @Test
    fun balance_centeredKeepsBothChannels() {
        assertEquals(0, ToneControls.channelGainMillibel(0, right = false))
        assertEquals(0, ToneControls.channelGainMillibel(0, right = true))
    }

    @Test
    fun balance_turnsTheOtherSideDown() {
        // Towards the right: left fades, right stays.
        assertEquals(-602, ToneControls.channelGainMillibel(50, right = false))
        assertEquals(0, ToneControls.channelGainMillibel(50, right = true))
        // Towards the left: the mirror image.
        assertEquals(0, ToneControls.channelGainMillibel(-50, right = false))
        assertEquals(-602, ToneControls.channelGainMillibel(-50, right = true))
    }

    @Test
    fun balance_fullyToOneSideMutesTheOther() {
        assertEquals(ToneControls.MUTED_MILLIBEL, ToneControls.channelGainMillibel(100, right = false))
        assertEquals(ToneControls.MUTED_MILLIBEL, ToneControls.channelGainMillibel(-100, right = true))
        // Out of range is clamped, never louder than full scale or below muted.
        assertEquals(ToneControls.MUTED_MILLIBEL, ToneControls.channelGainMillibel(500, right = false))
        assertEquals(0, ToneControls.channelGainMillibel(500, right = true))
    }

    @Test
    fun balance_attenuationGrowsSteadily() {
        val gains = (0..100 step 10).map { ToneControls.channelGainMillibel(it, right = false) }
        assertTrue(gains.zipWithNext().all { (a, b) -> b < a })
    }

    @Test
    fun postEq_neutralIsFlat() {
        val flat = PostEq()
        assertTrue(flat.isFlat)
        assertTrue(flat.levelsMillibel(bands).all { it == 0 })
        assertTrue(ToneControls.filters(0, 0).isEmpty())
    }

    @Test
    fun bass_raisesLowsAndLeavesHighs() {
        val levels = PostEq(bassMillibel = 1_200).levelsMillibel(bands)
        assertFalse(PostEq(bassMillibel = 1_200).isFlat)
        // Close to full gain at the bottom, about half at the shelf frequency, none up high.
        assertEquals(1_200.0, levels[bands.indexOf(20)].toDouble(), 50.0)
        assertEquals(600.0, levels[bands.indexOf(160)].toDouble(), 100.0)
        assertTrue(levels[bands.indexOf(2_000)] in 0..50)
        assertEquals(0, levels[bands.indexOf(16_000)])
    }

    @Test
    fun treble_cutsHighsAndLeavesLows() {
        val levels = PostEq(trebleMillibel = -1_200).levelsMillibel(bands)
        assertEquals(-1_200.0, levels[bands.indexOf(20_000)].toDouble(), 100.0)
        assertEquals(-600.0, levels[bands.indexOf(6_300)].toDouble(), 100.0)
        assertTrue(levels[bands.indexOf(200)] in -50..0)
    }

    @Test
    fun postEq_addsToneToTheCorrection() {
        val correction = HeadphoneCorrection("x", -4.0, listOf(ParametricFilter(FilterType.Peak, 1_000.0, 3.0, 1.0)))
        val combined = PostEq(correction, bassMillibel = 600, trebleMillibel = 300)
        val tone = PostEq(bassMillibel = 600, trebleMillibel = 300).levelsMillibel(bands)
        val alone = correction.levelsMillibel(bands)
        combined.levelsMillibel(bands).forEachIndexed { i, level ->
            // Each part is rounded to 0.1 dB on its own, the sum once.
            assertEquals((alone[i] + tone[i]).toDouble(), level.toDouble(), 10.0)
        }
        assertEquals(-400, combined.preampMillibel)
        assertEquals(0, PostEq(bassMillibel = 600).preampMillibel)
    }

    @Test
    fun effectSettings_postEqUsesOnlyTheActiveCorrection() {
        val correction = HeadphoneCorrection("x", -2.0, listOf(ParametricFilter(FilterType.Peak, 1_000.0, 3.0, 1.0)))
        val settings = EffectSettings(correction = correction, correctionFeatureEnabled = false).withBass(300)
        assertEquals(PostEq(null, 300, 0), settings.postEq)
        assertEquals(correction, settings.copy(correctionFeatureEnabled = true).postEq.correction)
    }

    @Test
    fun effectSettings_toneIsSeparateFromPresets() {
        val tuned = EffectSettings(
            bandFrequenciesHz = listOf(62, 250, 1_000, 4_000, 16_000),
            bandLevels = listOf(0, 0, 0, 0, 0),
        ).withBass(450).withTreble(-250).withBalance(-20)
        val withPreset = tuned.withPresetSelected(BuiltInPreset.Rock.id, null)
        assertEquals(450, withPreset.bassMillibel)
        assertEquals(-250, withPreset.trebleMillibel)
        assertEquals(-20, withPreset.balance)
        assertFalse(tuned.isModified)
        assertEquals(450, tuned.withBandsReset().bassMillibel)
        assertTrue(tuned.withToneReset().isToneNeutral)
        assertEquals(tuned.bandLevels, tuned.withToneReset().bandLevels)
    }

    @Test
    fun effectSettings_clampsToneAndBalance() {
        val s = EffectSettings().withBass(9_999).withTreble(-9_999).withBalance(-250)
        assertEquals(1_200, s.bassMillibel)
        assertEquals(-1_200, s.trebleMillibel)
        assertEquals(-100, s.balance)
    }
}
