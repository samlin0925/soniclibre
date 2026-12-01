// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import java.util.Locale

/**
 * Languages SonicLibre is translated into, in the order the language picker lists them.
 * [tag] is the BCP 47 tag used for the per-app language setting and `locales_config.xml`.
 * English (`values/`) is also the fallback for every other system language.
 */
enum class AppLanguage(val tag: String) {
    English("en"),
    TraditionalChinese("zh-TW"),
    SimplifiedChinese("zh-CN"),
    Japanese("ja"),
    Korean("ko"),
    Spanish("es"),
    French("fr"),
    German("de"),
    BrazilianPortuguese("pt-BR"),
    ;

    companion object {
        /**
         * The supported language for a stored or system-provided tag; null when there is none
         * (follow the system). Chinese is matched by script, so "zh-Hant-HK" is Traditional and
         * "zh-SG" Simplified, the same way Android picks `values-zh-rTW` / `values-zh-rCN`.
         */
        fun fromTag(tag: String?): AppLanguage? {
            if (tag.isNullOrBlank()) return null
            val locale = Locale.forLanguageTag(tag)
            return when (locale.language) {
                "en" -> English
                "zh" -> if (isTraditionalChinese(locale)) TraditionalChinese else SimplifiedChinese
                "ja" -> Japanese
                "ko" -> Korean
                "es" -> Spanish
                "fr" -> French
                "de" -> German
                "pt" -> BrazilianPortuguese
                else -> null
            }
        }

        private fun isTraditionalChinese(locale: Locale): Boolean = when (locale.script) {
            "Hant" -> true
            "Hans" -> false
            else -> locale.country in setOf("TW", "HK", "MO")
        }
    }
}
