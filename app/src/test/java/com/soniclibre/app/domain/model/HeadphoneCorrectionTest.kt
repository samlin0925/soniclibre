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

    private val peak = ParametricFilter(FilterType.Peak, 1_000.0, 3.0, 1.0)
    private val shelf = ParametricFilter(FilterType.LowShelf, 105.0, 6.0, 0.7)
    private val hd650 = HeadphoneCorrection("HD 650", -6.2, listOf(shelf, peak))

    @Test
    fun compare_noCurrent_isNew() {
        assertEquals(CorrectionComparison.New, CorrectionComparison.of(null, hd650))
    }

    @Test
    fun compare_sameCurve_isSameWhateverTheNameOrSource() {
        val again = hd650.copy(name = "hd 650", source = CorrectionSource("HD 650 ParametricEQ.txt", 5L))
        assertEquals(CorrectionComparison.Same, CorrectionComparison.of(hd650, again))
        // Within the two decimals AutoEq writes.
        val rounded = hd650.copy(preampDb = -6.201, filters = listOf(shelf, peak.copy(q = 1.001)))
        assertEquals(CorrectionComparison.Same, CorrectionComparison.of(hd650, rounded))
    }

    @Test
    fun compare_sameHeadphonesNewCurve_isUpdatedWithWhatChanged() {
        val updated = hd650.copy(name = "HD 650", preampDb = -6.5, filters = listOf(shelf, peak.copy(gainDb = 2.5), peak))
        assertEquals(
            CorrectionComparison.Updated(preampBeforeMillibel = -620, preampAfterMillibel = -650, changedFilters = 2),
            CorrectionComparison.of(hd650, updated),
        )
        val sameFilters = hd650.copy(preampDb = -6.0)
        val change = CorrectionComparison.of(hd650, sameFilters) as CorrectionComparison.Updated
        assertTrue(change.preampChanged)
        assertEquals(0, change.changedFilters)
    }

    @Test
    fun compare_unnamedText_countsAsTheSameHeadphones() {
        val shared = hd650.copy(name = AutoEqFile.UNNAMED, preampDb = -7.0)
        assertTrue(CorrectionComparison.of(hd650, shared) is CorrectionComparison.Updated)
    }

    @Test
    fun compare_otherHeadphones_namesTheOneReplaced() {
        val other = HeadphoneCorrection("Sony WH-1000XM4", -4.0, listOf(peak))
        assertEquals(CorrectionComparison.OtherHeadphones("HD 650"), CorrectionComparison.of(hd650, other))
    }

    @Test
    fun activeCorrection_needsTheOptionalFeatureOn() {
        val settings = EffectSettings(correction = hd650)
        assertEquals(null, settings.activeCorrection)
        assertEquals(hd650, settings.copy(correctionFeatureEnabled = true).activeCorrection)
        assertEquals(null, settings.copy(correctionFeatureEnabled = true, correctionEnabled = false).activeCorrection)
    }
}
