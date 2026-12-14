// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningTestTest {

    private val dynamics = EqualizerCapabilities(
        centerFrequenciesHz = listOf(62, 250, 1_000, 4_000, 16_000),
        minLevelMillibel = -1_200,
        maxLevelMillibel = 1_200,
        engine = EqEngineType.DynamicsProcessing,
        preampRangeMillibel = -1_200..600,
        supportsLimiter = true,
    )

    private val deviceEq = EqualizerCapabilities(
        centerFrequenciesHz = listOf(60, 230, 910, 3_600, 14_000),
        minLevelMillibel = -1_500,
        maxLevelMillibel = 1_500,
    )

    private val userSettings = EffectSettings(
        equalizerEnabled = false,
        bandFrequenciesHz = dynamics.centerFrequenciesHz,
        bandLevels = listOf(-300, 0, 200, 400, -100),
        preampMillibel = 300,
        limiterEnabled = false,
        bassBoostEnabled = true,
        bassBoostStrength = 500,
        virtualizerEnabled = true,
        bassMillibel = 600,
        trebleMillibel = -300,
        balance = 50,
    )

    @Test
    fun phases_startBoostedAndAlternate() {
        assertTrue(ListeningTest.isBoosted(0))
        assertFalse(ListeningTest.isBoosted(1))
        assertTrue(ListeningTest.isBoosted(2))
        assertEquals(0, ListeningTest.PHASE_COUNT % 2) // ends on flat
    }

    @Test
    fun boosted_raisesLowBandsWithHeadroom() {
        val s = ListeningTest.phaseSettings(userSettings, dynamics, boosted = true)
        assertEquals(listOf(1_200, 1_200, 0, 0, 0), s.bandLevels)
        assertEquals(-600, s.preampMillibel)
        assertTrue(s.equalizerEnabled)
        assertTrue(s.limiterEnabled)
        assertFalse(s.bassBoostEnabled)
        assertFalse(s.virtualizerEnabled)
        assertTrue(s.isToneNeutral)
    }

    @Test
    fun flat_isZeroEverywhere() {
        val s = ListeningTest.phaseSettings(userSettings, dynamics, boosted = false)
        assertEquals(listOf(0, 0, 0, 0, 0), s.bandLevels)
        assertEquals(0, s.preampMillibel)
        assertTrue(s.equalizerEnabled)
    }

    @Test
    fun deviceEqualizer_keepsPreampAndUsesItsBands() {
        val s = ListeningTest.phaseSettings(userSettings, deviceEq, boosted = true)
        assertEquals(deviceEq.centerFrequenciesHz, s.bandFrequenciesHz)
        assertEquals(listOf(1_200, 1_200, 0, 0, 0), s.bandLevels)
        assertEquals(300, s.preampMillibel) // no preamp on this engine: untouched
    }

    @Test
    fun boost_isClampedToDeviceRange() {
        val narrow = deviceEq.copy(minLevelMillibel = -600, maxLevelMillibel = 600)
        val s = ListeningTest.phaseSettings(userSettings, narrow, boosted = true)
        assertEquals(listOf(600, 600, 0, 0, 0), s.bandLevels)
    }

    @Test
    fun boost_usesLowestBandWhenAllBandsAreHigh() {
        val high = deviceEq.copy(centerFrequenciesHz = listOf(1_000, 400, 8_000))
        val s = ListeningTest.phaseSettings(userSettings, high, boosted = true)
        assertEquals(listOf(0, 1_200, 0), s.bandLevels)
    }

    @Test
    fun userSettingsAreNotChanged() {
        val before = userSettings.copy()
        ListeningTest.phaseSettings(userSettings, dynamics, boosted = true)
        assertEquals(before, userSettings)
    }

    @Test
    fun verdict_onlyCountsForTheSameBuild() {
        val verdict = GlobalVerdict("xiaomi/build/1", heard = true)
        assertEquals(true, verdict.heardOn("xiaomi/build/1"))
        assertNull(verdict.heardOn("xiaomi/build/2"))
        assertNull((null as GlobalVerdict?).heardOn("xiaomi/build/1"))
        assertEquals(false, GlobalVerdict("a", heard = false).heardOn("a"))
    }
}
