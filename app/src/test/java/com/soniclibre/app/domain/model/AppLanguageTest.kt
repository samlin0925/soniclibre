// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppLanguageTest {

    @Test
    fun fromTag_roundTripsEveryLanguage() {
        for (language in AppLanguage.entries) {
            assertEquals(language, AppLanguage.fromTag(language.tag))
        }
    }

    @Test
    fun fromTag_emptyOrUnsupported_followsSystem() {
        assertNull(AppLanguage.fromTag(null))
        assertNull(AppLanguage.fromTag(""))
        assertNull(AppLanguage.fromTag("it"))
        assertNull(AppLanguage.fromTag("ar-EG"))
    }

    @Test
    fun fromTag_chineseByScriptAndRegion() {
        assertEquals(AppLanguage.TraditionalChinese, AppLanguage.fromTag("zh-HK"))
        assertEquals(AppLanguage.TraditionalChinese, AppLanguage.fromTag("zh-MO"))
        assertEquals(AppLanguage.TraditionalChinese, AppLanguage.fromTag("zh-Hant"))
        assertEquals(AppLanguage.TraditionalChinese, AppLanguage.fromTag("zh-Hant-HK"))
        assertEquals(AppLanguage.SimplifiedChinese, AppLanguage.fromTag("zh-SG"))
        assertEquals(AppLanguage.SimplifiedChinese, AppLanguage.fromTag("zh-Hans-SG"))
        assertEquals(AppLanguage.SimplifiedChinese, AppLanguage.fromTag("zh"))
    }

    @Test
    fun fromTag_regionalVariantsMapToTheTranslation() {
        assertEquals(AppLanguage.English, AppLanguage.fromTag("en-GB"))
        assertEquals(AppLanguage.Spanish, AppLanguage.fromTag("es-MX"))
        assertEquals(AppLanguage.French, AppLanguage.fromTag("fr-CA"))
        assertEquals(AppLanguage.German, AppLanguage.fromTag("de-AT"))
        assertEquals(AppLanguage.BrazilianPortuguese, AppLanguage.fromTag("pt-PT"))
    }
}
