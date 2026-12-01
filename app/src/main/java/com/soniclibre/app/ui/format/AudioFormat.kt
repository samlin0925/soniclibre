// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.format

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/** A frequency split into a locale-formatted number and its unit, so the unit can come from resources. */
data class FormattedFrequency(val value: String, val isKilohertz: Boolean)

/** Pure number formatting for audio values. Unit symbols are added by the UI from string resources. */
object AudioFormat {

    /** 60 -> "60" Hz, 910 -> "910" Hz, 1000 -> "1" kHz, 3600 -> "3.6" kHz, 14000 -> "14" kHz. */
    fun frequency(hz: Int, locale: Locale): FormattedFrequency =
        if (hz < 1_000) {
            FormattedFrequency(hz.toString(), isKilohertz = false)
        } else {
            FormattedFrequency(decimal("0.#", locale).format(hz / 1_000.0), isKilohertz = true)
        }

    /** Millibels to signed dB with one decimal: 300 -> "+3.0", -150 -> "-1.5", 0 -> "0.0". */
    fun gainDb(millibel: Int, locale: Locale): String {
        val db = millibel / 100.0
        return if (millibel == 0) {
            decimal("0.0", locale).format(0.0)
        } else {
            decimal("+0.0;-0.0", locale).format(db)
        }
    }

    /** Effect strength 0..1000 as a whole percentage: 500 -> 50. */
    fun strengthPercent(strength: Int): Int = (strength.coerceIn(0, 1_000) + 5) / 10

    /** Milliseconds to "m:ss", or "h:mm:ss" for an hour or longer. */
    fun duration(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0) / 1_000)
        val hours = totalSeconds / 3_600
        val minutes = (totalSeconds % 3_600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            "%d:%02d:%02d".format(Locale.ROOT, hours, minutes, seconds)
        } else {
            "%d:%02d".format(Locale.ROOT, minutes, seconds)
        }
    }

    private fun decimal(pattern: String, locale: Locale) = DecimalFormat(pattern, DecimalFormatSymbols.getInstance(locale))
}
