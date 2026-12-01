// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PresetNameValidatorTest {

    @Test
    fun validName_isTrimmed() {
        assertEquals(PresetNameResult.Valid("My EQ"), PresetNameValidator.validate("  My EQ  ", emptyList()))
    }

    @Test
    fun blankName_isRejected() {
        assertEquals(PresetNameResult.Blank, PresetNameValidator.validate("", emptyList()))
        assertEquals(PresetNameResult.Blank, PresetNameValidator.validate("   ", emptyList()))
    }

    @Test
    fun maxLength_isAllowed_andLongerIsRejected() {
        val max = "a".repeat(PresetNameValidator.MAX_LENGTH)
        assertEquals(PresetNameResult.Valid(max), PresetNameValidator.validate(max, emptyList()))
        assertEquals(PresetNameResult.TooLong, PresetNameValidator.validate(max + "b", emptyList()))
    }

    @Test
    fun lengthIsCheckedAfterTrimming() {
        val max = "a".repeat(PresetNameValidator.MAX_LENGTH)
        assertEquals(PresetNameResult.Valid(max), PresetNameValidator.validate("  $max  ", emptyList()))
    }

    @Test
    fun duplicate_isCaseInsensitiveAndIgnoresSurroundingSpaces() {
        val existing = listOf("Night Mode", " Car ")
        assertEquals(PresetNameResult.Duplicate, PresetNameValidator.validate("night mode", existing))
        assertEquals(PresetNameResult.Duplicate, PresetNameValidator.validate("CAR", existing))
        assertEquals(PresetNameResult.Valid("Car 2"), PresetNameValidator.validate("Car 2", existing))
    }
}
