// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PresetFileNameTest {
    private val date = "20261212"

    @Test
    fun singlePreset_usesItsName() {
        assertEquals("Night drive.json", PresetFileName.forShare(listOf("Night drive"), date))
        assertEquals("搖滾 2.json", PresetFileName.forShare(listOf("搖滾 2"), date))
    }

    @Test
    fun singlePreset_replacesCharactersNotAllowedInFileNames() {
        assertEquals("a_b_c_d_e_f_g_h_i_j.json", PresetFileName.forShare(listOf("a/b\\c:d*e?f\"g<h>i|j"), date))
        assertEquals("_etc.json", PresetFileName.forShare(listOf("../etc"), date))
    }

    @Test
    fun severalOrUnusableNames_useTheDate() {
        val dated = "soniclibre-presets-20261212.json"
        assertEquals(dated, PresetFileName.forShare(listOf("A", "B"), date))
        assertEquals(dated, PresetFileName.forShare(listOf(" .. "), date))
        assertEquals(dated, PresetFileName.forShare(emptyList(), date))
    }
}
