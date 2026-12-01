// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

/** Result of validating a custom preset name. */
sealed interface PresetNameResult {
    data class Valid(val name: String) : PresetNameResult
    data object Blank : PresetNameResult
    data object TooLong : PresetNameResult
    data object Duplicate : PresetNameResult
}

object PresetNameValidator {
    const val MAX_LENGTH = 40

    /**
     * Trims [rawName] and checks it against the rules: not blank, at most [MAX_LENGTH] characters,
     * and not equal (ignoring case) to any name in [existingNames].
     */
    fun validate(rawName: String, existingNames: Collection<String>): PresetNameResult {
        val name = rawName.trim()
        return when {
            name.isEmpty() -> PresetNameResult.Blank
            name.length > MAX_LENGTH -> PresetNameResult.TooLong
            existingNames.any { it.trim().equals(name, ignoreCase = true) } -> PresetNameResult.Duplicate
            else -> PresetNameResult.Valid(name)
        }
    }
}
