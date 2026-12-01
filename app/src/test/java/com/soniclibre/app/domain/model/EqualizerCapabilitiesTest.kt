// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EqualizerCapabilitiesTest {

    private val dp = EqEngineType.DynamicsProcessing
    private val eq = EqEngineType.Equalizer

    @Test
    fun selectEqEngine_prefersDynamicsProcessing() {
        assertEquals(dp, selectEqEngine(setOf(dp, eq), preferred = null))
        assertEquals(eq, selectEqEngine(setOf(eq), preferred = null))
        assertNull(selectEqEngine(emptySet(), preferred = null))
    }

    @Test
    fun selectEqEngine_honorsAvailablePreferenceOnly() {
        assertEquals(eq, selectEqEngine(setOf(dp, eq), preferred = eq))
        assertEquals(eq, selectEqEngine(setOf(eq), preferred = dp))
    }

    @Test
    fun layout_bandCounts() {
        val iso = listOf(31, 62, 125, 250, 500, 1_000, 2_000, 4_000, 8_000, 16_000)
        assertEquals(iso, DynamicsProcessingLayout.centerFrequencies(10))
        assertEquals(listOf(62, 250, 1_000, 4_000, 16_000), DynamicsProcessingLayout.centerFrequencies(5))
        assertEquals(10, DynamicsProcessingLayout.centerFrequencies(3).size)
    }

    @Test
    fun layout_capabilities() {
        val caps = DynamicsProcessingLayout.capabilities(5)
        assertEquals(dp, caps.engine)
        assertEquals(5, caps.bandCount)
        assertEquals(-1_200, caps.minLevelMillibel)
        assertEquals(1_200, caps.maxLevelMillibel)
        assertEquals(-1_200..600, caps.preampRangeMillibel)
        assertTrue(caps.supportsLimiter)
    }

    @Test
    fun cutoffFrequencies_areGeometricMidpoints_endingAtMax() {
        val cutoffs = DynamicsProcessingLayout.cutoffFrequencies(listOf(250, 1_000, 4_000))
        assertEquals(500f, cutoffs[0], 0.01f)
        assertEquals(2_000f, cutoffs[1], 0.01f)
        assertEquals(DynamicsProcessingLayout.MAX_CUTOFF_HZ, cutoffs[2])
    }

    @Test
    fun cutoffFrequencies_increaseAndExceedTheirCenters() {
        val centers = DynamicsProcessingLayout.centerFrequencies(10)
        val cutoffs = DynamicsProcessingLayout.cutoffFrequencies(centers)
        cutoffs.forEachIndexed { i, cutoff ->
            assertTrue(cutoff > centers[i])
            if (i > 0) assertTrue(cutoff > cutoffs[i - 1])
        }
    }

    @Test
    fun remap_sameFrequencies_keepsLevels() {
        val hz = listOf(60, 230, 910)
        assertEquals(listOf(300, -200, 0), BandCurve.remap(hz, listOf(300, -200, 0), hz))
    }

    @Test
    fun remap_interpolatesOnLogFrequency() {
        // 250 Hz is exactly one octave between 125 and 500 Hz on a log axis.
        assertEquals(listOf(300), BandCurve.remap(listOf(125, 500), listOf(0, 600), listOf(250)))
    }

    @Test
    fun remap_holdsEndValuesOutsideRange() {
        assertEquals(listOf(400, -200), BandCurve.remap(listOf(100, 1_000), listOf(400, -200), listOf(31, 16_000)))
    }

    @Test
    fun remap_roundsToTenthOfDecibel() {
        // log-midpoint of 0 and 15 mB is 7.5 mB, rounded to the 10 mB step.
        assertEquals(listOf(10), BandCurve.remap(listOf(100, 400), listOf(0, 15), listOf(200)))
    }

    @Test
    fun remap_emptyOrMalformedSource_isFlat() {
        assertEquals(listOf(0, 0), BandCurve.remap(emptyList(), emptyList(), listOf(60, 230)))
        assertEquals(listOf(0, 0), BandCurve.remap(listOf(60), listOf(1, 2), listOf(60, 230)))
    }

    @Test
    fun remap_unsortedSource_isSortedFirst() {
        assertEquals(listOf(300), BandCurve.remap(listOf(500, 125), listOf(600, 0), listOf(250)))
    }
}
