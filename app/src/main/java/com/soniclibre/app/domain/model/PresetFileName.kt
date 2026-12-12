// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

/** File names for preset files. */
object PresetFileName {
    private const val MAX_LENGTH = 60

    /** Characters that file systems or receiving apps do not accept in a file name. */
    private val forbidden = Regex("""[\\/:*?"<>|\p{Cntrl}]""")

    /** Name for several presets; [date] is yyyyMMdd. */
    fun dated(date: String): String = "soniclibre-presets-$date.json"

    /** One preset is named after itself, so the receiver can tell what it is. */
    fun forShare(names: List<String>, date: String): String {
        val single = names.singleOrNull()
            ?.replace(forbidden, "_")
            ?.take(MAX_LENGTH)
            // A leading dot would hide the file.
            ?.trim { it.isWhitespace() || it == '.' }
        return if (single.isNullOrEmpty()) dated(date) else "$single.json"
    }
}
