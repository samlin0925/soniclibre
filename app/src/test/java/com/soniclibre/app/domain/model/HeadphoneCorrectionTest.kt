// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class HeadphoneCorrectionTest {

    @Test
    fun peak_hasItsGainAtTheCenterAndNoneFarAway() {
        val peak = ParametricFilter(FilterType.Peak, 1_000.0, 6.0, 1.41)
        assertEquals(6.0, peak.responseDb(1_000.0), 0.01)
        assertEquals(0.0, peak.responseDb(20.0), 0.1)
        assertEquals(0.0, peak.responseDb(16_000.0), 0.2)
    }

    @Test
    fun peak_cutIsTheMirrorOfABoost() {
        val boost = ParametricFilter(FilterType.Peak, 500.0, 4.0, 2.0)
        val cut = boost.copy(gainDb = -4.0)
        listOf(200.0, 500.0, 900.0).forEach { hz ->
            assertEquals(-boost.responseDb(hz), cut.responseDb(hz), 0.01)
        }
    }

    @Test
    fun lowShelf_boostsBelowAndLeavesAbove() {
        val shelf = ParametricFilter(FilterType.LowShelf, 105.0, 6.4, 0.7)
        assertEquals(6.4, shelf.responseDb(20.0), 0.2)
        assertEquals(3.2, shelf.responseDb(105.0), 0.1)
        assertEquals(0.0, shelf.responseDb(5_000.0), 0.05)
    }

    @Test
    fun highShelf_cutsAboveAndLeavesBelow() {
        val shelf = ParametricFilter(FilterType.HighShelf, 10_000.0, -4.2, 0.7)
        assertEquals(-4.2, shelf.responseDb(20_000.0), 0.4)
        assertEquals(0.0, shelf.responseDb(100.0), 0.05)
    }

    @Test
    fun correction_sumsFiltersAndRoundsToTenthOfDb() {
        val correction = HeadphoneCorrection(
            name = "Test",
            preampDb = -6.1,
            filters = listOf(
                ParametricFilter(FilterType.Peak, 1_000.0, 3.0, 1.0),
                ParametricFilter(FilterType.Peak, 1_000.0, 2.0, 1.0),
            ),
        )
        val levels = correction.levelsMillibel(listOf(1_000, 20))
        assertEquals(500, levels[0])
        assertTrue(abs(levels[1]) <= 10)
        assertTrue(levels.all { it % 10 == 0 })
        assertEquals(-610, correction.preampMillibel)
    }
}
