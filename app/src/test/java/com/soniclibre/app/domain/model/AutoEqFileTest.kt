// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoEqFileTest {

    private fun success(text: String, name: String = "Model") =
        AutoEqFile.parse(text, name) as AutoEqFile.Result.Success

    private fun failure(text: String) = AutoEqFile.parse(text, "Model") as AutoEqFile.Result.Failure

    @Test
    fun parametricFile_isRead() {
        val text = """
            Preamp: -6.1 dB
            Filter 1: ON LSC Fc 105 Hz Gain 6.4 dB Q 0.70
            Filter 2: ON PK Fc 1928 Hz Gain 3.5 dB Q 1.28
            Filter 3: ON HSC Fc 10000 Hz Gain -4.2 dB Q 0.70
        """.trimIndent()
        val correction = success(text, "Sennheiser HD 800").correction
        assertEquals("Sennheiser HD 800", correction.name)
        assertEquals(-6.1, correction.preampDb, 0.0)
        assertEquals(
            listOf(
                ParametricFilter(FilterType.LowShelf, 105.0, 6.4, 0.7),
                ParametricFilter(FilterType.Peak, 1928.0, 3.5, 1.28),
                ParametricFilter(FilterType.HighShelf, 10_000.0, -4.2, 0.7),
            ),
            correction.filters,
        )
    }

    @Test
    fun fixedBandFile_withWindowsLineEndingsAndBom_isRead() {
        val text = Char(0xFEFF) + "Preamp: -7.5 dB\r\nFilter 1: ON PK Fc 31 Hz Gain 6.6 dB Q 1.41\r\n" +
            "Filter 10: ON PK Fc 16000 Hz Gain -7.5 dB Q 1.41\r\n"
        val correction = success(text).correction
        assertEquals(2, correction.filters.size)
        assertEquals(-7.5, correction.preampDb, 0.0)
    }

    @Test
    fun offFiltersAndOtherLines_areSkipped() {
        val text = """
            # Headphone: Example
            Device: all
            Filter 1: OFF PK Fc 100 Hz Gain 3 dB Q 1
            Filter 2: ON PK Fc 200 Hz Gain 3 dB Q 1
        """.trimIndent()
        val correction = success(text).correction
        assertEquals(listOf(200.0), correction.filters.map { it.frequencyHz })
        assertEquals(0.0, correction.preampDb, 0.0)
    }

    @Test
    fun shelfWithoutQ_usesDefaultSlope() {
        val filter = success("Filter: ON LS Fc 100 Hz Gain 2 dB").correction.filters.single()
        assertEquals(FilterType.LowShelf, filter.type)
        assertEquals(0.71, filter.q, 0.0)
    }

    @Test
    fun errors_reportTheLine() {
        assertEquals(AutoEqFile.Error.NoFilters, failure("GraphicEQ: 20 -3; 25 -2").error)
        assertEquals(AutoEqFile.Error.NoFilters, failure("").error)
        failure("Preamp: -3 dB\nFilter 1: ON LP Fc 100 Hz").let {
            assertEquals(AutoEqFile.Error.UnsupportedFilter, it.error)
            assertEquals(2, it.line)
        }
        assertEquals(AutoEqFile.Error.Malformed, failure("Filter 1: ON PK Fc abc Hz Gain 1 dB Q 1").error)
        assertEquals(AutoEqFile.Error.Malformed, failure("Filter 1: ON PK Fc 100 Hz Gain 1 dB").error)
        assertEquals(AutoEqFile.Error.Malformed, failure("Preamp: loud").error)
        assertEquals(AutoEqFile.Error.OutOfRange, failure("Filter 1: ON PK Fc 30000 Hz Gain 1 dB Q 1").error)
        assertEquals(AutoEqFile.Error.OutOfRange, failure("Filter 1: ON PK Fc 100 Hz Gain 45 dB Q 1").error)
        assertEquals(AutoEqFile.Error.OutOfRange, failure("Filter 1: ON PK Fc 100 Hz Gain 1 dB Q 0").error)
        assertEquals(AutoEqFile.Error.OutOfRange, failure("Preamp: -40 dB").error)
    }

    @Test
    fun tooManyFilters_fails() {
        val text = (1..AutoEqFile.MAX_FILTERS + 1).joinToString("\n") { "Filter $it: ON PK Fc 1000 Hz Gain 1 dB Q 1" }
        assertEquals(AutoEqFile.Error.TooManyFilters, failure(text).error)
    }

    @Test
    fun nameFromFileName_dropsAutoEqSuffixes() {
        assertEquals("Sennheiser HD 800", AutoEqFile.nameFromFileName("Sennheiser HD 800 ParametricEQ.txt", "x"))
        assertEquals("Sony WH-1000XM4", AutoEqFile.nameFromFileName("Sony WH-1000XM4 FixedBandEQ.txt", "x"))
        assertEquals("my eq", AutoEqFile.nameFromFileName("my eq.txt", "x"))
        assertEquals("x", AutoEqFile.nameFromFileName(null, "x"))
        assertEquals("x", AutoEqFile.nameFromFileName("ParametricEQ.txt", "x"))
        assertTrue(AutoEqFile.nameFromFileName("a".repeat(80) + ".txt", "x").length <= AutoEqFile.MAX_NAME_LENGTH)
    }

    @Test
    fun nameFromFileName_dropsDownloadNumbersButKeepsModelNumbers() {
        assertEquals("HD 650", AutoEqFile.nameFromFileName("HD 650 ParametricEQ (1).txt"))
        assertEquals("HD 650", AutoEqFile.nameFromFileName("HD 650 ParametricEQ-2.txt"))
        assertEquals("Koss KSC-75", AutoEqFile.nameFromFileName("Koss KSC-75 ParametricEQ.txt"))
        assertEquals("Koss KSC-75", AutoEqFile.nameFromFileName("Koss KSC-75.txt"))
        assertEquals("my eq", AutoEqFile.nameFromFileName("my eq (3).txt"))
        assertEquals(AutoEqFile.UNNAMED, AutoEqFile.nameFromFileName(null))
    }
}
