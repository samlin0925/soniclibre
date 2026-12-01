// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.format

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class AudioFormatTest {

    @Test
    fun frequency_belowOneKilohertz_isHertz() {
        assertEquals(FormattedFrequency("60", isKilohertz = false), AudioFormat.frequency(60, Locale.US))
        assertEquals(FormattedFrequency("910", isKilohertz = false), AudioFormat.frequency(910, Locale.US))
    }

    @Test
    fun frequency_kilohertz_dropsTrailingZero() {
        assertEquals(FormattedFrequency("1", isKilohertz = true), AudioFormat.frequency(1_000, Locale.US))
        assertEquals(FormattedFrequency("3.6", isKilohertz = true), AudioFormat.frequency(3_600, Locale.US))
        assertEquals(FormattedFrequency("14", isKilohertz = true), AudioFormat.frequency(14_000, Locale.US))
    }

    @Test
    fun frequency_usesLocaleDecimalSeparator() {
        assertEquals("3,6", AudioFormat.frequency(3_600, Locale.GERMANY).value)
    }

    @Test
    fun gainDb_hasSignAndOneDecimal() {
        assertEquals("+3.0", AudioFormat.gainDb(300, Locale.US))
        assertEquals("-1.5", AudioFormat.gainDb(-150, Locale.US))
        assertEquals("+0.1", AudioFormat.gainDb(10, Locale.US))
    }

    @Test
    fun gainDb_zeroHasNoSign() {
        assertEquals("0.0", AudioFormat.gainDb(0, Locale.US))
    }

    @Test
    fun gainDb_usesLocaleDecimalSeparator() {
        assertEquals("+3,5", AudioFormat.gainDb(350, Locale.FRANCE))
    }

    @Test
    fun strengthPercent_roundsAndClamps() {
        assertEquals(0, AudioFormat.strengthPercent(0))
        assertEquals(50, AudioFormat.strengthPercent(500))
        assertEquals(1, AudioFormat.strengthPercent(5))
        assertEquals(100, AudioFormat.strengthPercent(1_000))
        assertEquals(100, AudioFormat.strengthPercent(2_000))
        assertEquals(0, AudioFormat.strengthPercent(-10))
    }

    @Test
    fun duration_formatsMinutesAndHours() {
        assertEquals("0:00", AudioFormat.duration(0))
        assertEquals("0:59", AudioFormat.duration(59_999))
        assertEquals("3:05", AudioFormat.duration(185_000))
        assertEquals("1:00:00", AudioFormat.duration(3_600_000))
        assertEquals("0:00", AudioFormat.duration(-5))
    }
}
