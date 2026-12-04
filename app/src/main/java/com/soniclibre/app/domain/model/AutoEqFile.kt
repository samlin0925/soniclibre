// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

/**
 * Reads AutoEq result files chosen by the user: `ParametricEQ.txt` and `FixedBandEQ.txt`, which
 * share the Equalizer APO text format:
 *
 * ```
 * Preamp: -6.1 dB
 * Filter 1: ON LSC Fc 105 Hz Gain 6.4 dB Q 0.70
 * Filter 2: ON PK Fc 1928 Hz Gain 3.5 dB Q 1.28
 * ```
 *
 * Other lines are ignored, so headers and comments do no harm; a `Filter` line that cannot be used
 * fails the whole file rather than importing a different curve than the file describes. Filters
 * switched OFF are skipped. SonicLibre bundles no AutoEq data: users import the files they need.
 */
object AutoEqFile {
    /** Real files are well under 2 KB. */
    const val MAX_FILE_BYTES = 64 * 1024
    const val MAX_FILTERS = 31
    const val MAX_NAME_LENGTH = 40
    const val MIN_FREQUENCY_HZ = 20.0
    const val MAX_FREQUENCY_HZ = 20_000.0
    const val MAX_ABS_GAIN_DB = 30.0
    const val MIN_Q = 0.1
    const val MAX_Q = 20.0

    /** Files saved by Windows editors may start with it. */
    private val BYTE_ORDER_MARK = Char(0xFEFF).toString()

    /** Used for LS / HS lines that give no Q (Equalizer APO's default shelf slope). */
    private const val DEFAULT_SHELF_Q = 0.71

    sealed interface Result {
        data class Success(val correction: HeadphoneCorrection) : Result

        /** [line] is 1-based; null when the problem is not on one line. */
        data class Failure(val error: Error, val line: Int? = null) : Result
    }

    enum class Error {
        /** No usable filter, e.g. not an AutoEq file, or a GraphicEQ file. */
        NoFilters,

        /** A filter type SonicLibre cannot apply (only peak and shelf filters are supported). */
        UnsupportedFilter,

        /** A Filter or Preamp line that cannot be read. */
        Malformed,

        /** Frequency, gain, Q or preamp outside the accepted range. */
        OutOfRange,
        TooManyFilters,
    }

    private val preampRegex = Regex("""^preamp\s*:\s*(-?[0-9]+(?:\.[0-9]+)?)\s*db\s*$""", RegexOption.IGNORE_CASE)
    private val filterRegex = Regex(
        """^filter\s*[0-9]*\s*:\s*(on|off)\s+([a-z]+)\s+fc\s+([0-9]+(?:\.[0-9]+)?)\s*hz""" +
            """(?:\s+gain\s+(-?[0-9]+(?:\.[0-9]+)?)\s*db)?(?:\s+q\s+([0-9]+(?:\.[0-9]+)?))?\s*$""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(text: String, name: String): Result {
        var preampDb = 0.0
        val filters = mutableListOf<ParametricFilter>()
        text.lines().forEachIndexed { index, raw ->
            val line = raw.trim().removePrefix(BYTE_ORDER_MARK)
            val lineNumber = index + 1
            when {
                line.startsWith("preamp", ignoreCase = true) -> {
                    val match = preampRegex.matchEntire(line) ?: return Result.Failure(Error.Malformed, lineNumber)
                    preampDb = match.groupValues[1].toDouble()
                    if (kotlin.math.abs(preampDb) > MAX_ABS_GAIN_DB) return Result.Failure(Error.OutOfRange, lineNumber)
                }
                line.startsWith("filter", ignoreCase = true) -> {
                    val match = filterRegex.matchEntire(line) ?: return Result.Failure(Error.Malformed, lineNumber)
                    val (state, typeCode, fc, gain, q) = match.destructured
                    if (state.equals("off", ignoreCase = true)) return@forEachIndexed
                    val type = filterType(typeCode) ?: return Result.Failure(Error.UnsupportedFilter, lineNumber)
                    if (gain.isEmpty()) return Result.Failure(Error.Malformed, lineNumber)
                    val qValue = when {
                        q.isNotEmpty() -> q.toDouble()
                        type != FilterType.Peak -> DEFAULT_SHELF_Q
                        else -> return Result.Failure(Error.Malformed, lineNumber)
                    }
                    val filter = ParametricFilter(type, fc.toDouble(), gain.toDouble(), qValue)
                    if (!inRange(filter)) return Result.Failure(Error.OutOfRange, lineNumber)
                    filters += filter
                    if (filters.size > MAX_FILTERS) return Result.Failure(Error.TooManyFilters, lineNumber)
                }
            }
        }
        if (filters.isEmpty()) return Result.Failure(Error.NoFilters)
        return Result.Success(HeadphoneCorrection(cleanName(name), preampDb, filters))
    }

    /**
     * The headphone name from an AutoEq file name, e.g. "Sennheiser HD 800 ParametricEQ.txt" →
     * "Sennheiser HD 800". Returns [fallback] when nothing is left.
     */
    fun nameFromFileName(fileName: String?, fallback: String = UNNAMED): String {
        val base = fileName.orEmpty().trim().substringBeforeLast('.', missingDelimiterValue = fileName.orEmpty().trim())
        // Browsers number repeated downloads: "HD 650 ParametricEQ (1).txt", "... ParametricEQ-2.txt".
        // "-N" only after an AutoEq suffix, so model names such as "KSC-75" stay whole.
        val unnumbered = base.replace(DOWNLOAD_NUMBER, "").takeIf { name -> SUFFIXES.any { name.endsWith(it) } }
            ?: base.replace(PAREN_NUMBER, "")
        val withoutKind = SUFFIXES.fold(unnumbered) { acc, suffix -> acc.removeSuffix(suffix) }.trim()
        return cleanName(withoutKind).ifEmpty { fallback }
    }

    /** Name used when the file name tells nothing; AutoEq is a proper name, not translated. */
    const val UNNAMED = "AutoEq"

    private val DOWNLOAD_NUMBER = Regex("""\s*(\(\d{1,3}\)|-\d{1,3})$""")
    private val PAREN_NUMBER = Regex("""\s*\(\d{1,3}\)$""")

    private val SUFFIXES = listOf("ParametricEQ", "FixedBandEQ", "GraphicEQ")

    private fun cleanName(name: String): String =
        name.filterNot { it.isISOControl() }.trim().take(MAX_NAME_LENGTH).trim()

    private fun filterType(code: String): FilterType? = when (code.uppercase()) {
        "PK", "PEQ" -> FilterType.Peak
        "LSC", "LS" -> FilterType.LowShelf
        "HSC", "HS" -> FilterType.HighShelf
        else -> null
    }

    private fun inRange(filter: ParametricFilter): Boolean =
        filter.frequencyHz in MIN_FREQUENCY_HZ..MAX_FREQUENCY_HZ &&
            kotlin.math.abs(filter.gainDb) <= MAX_ABS_GAIN_DB &&
            filter.q in MIN_Q..MAX_Q
}
