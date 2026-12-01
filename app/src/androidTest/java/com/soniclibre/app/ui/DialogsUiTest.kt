// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.soniclibre.app.R
import com.soniclibre.app.ui.common.PresetNameDialog
import com.soniclibre.app.ui.settings.AboutScreen
import com.soniclibre.app.ui.theme.SonicLibreTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Compose UI checks that need a device: dialogs, validation and the bundled license text. */
@RunWith(AndroidJUnit4::class)
class DialogsUiTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private fun text(id: Int) = context.getString(id)

    @Test
    fun presetNameDialog_blocksDuplicatesAndTrims() {
        var confirmed: String? = null
        compose.setContent {
            SonicLibreTheme(darkTheme = false, dynamicColor = false) {
                PresetNameDialog(
                    titleRes = R.string.preset_save_title,
                    initialName = "",
                    existingNames = listOf("Rock mix"),
                    onConfirm = { confirmed = it },
                    onDismiss = {},
                )
            }
        }
        val save = compose.onNodeWithText(text(R.string.action_save))
        val field = compose.onNodeWithText(text(R.string.preset_name_label))

        save.assertIsNotEnabled() // blank

        field.performTextReplacement("rock MIX")
        compose.onNodeWithText(text(R.string.preset_name_error_duplicate)).assertIsDisplayed()
        save.assertIsNotEnabled()
        save.performClick()
        assertNull(confirmed)

        field.performTextReplacement("  Night drive  ")
        save.assertIsEnabled().performClick()
        assertEquals("Night drive", confirmed)
    }

    @Test
    fun about_showsAuthorAndBundledLicenses() {
        compose.setContent {
            SonicLibreTheme(darkTheme = true, dynamicColor = false) {
                AboutScreen(onBack = {})
            }
        }
        // Required by the Section 7(b) term in NOTICE.
        compose.onNodeWithText("Original author: Sam Lin").assertIsDisplayed()

        // The raw resources are the full license texts, reflowed into paragraphs.
        openLicense(text(R.string.about_license_view), "GNU GENERAL PUBLIC LICENSE Version 3, 29 June 2007")
        openLicense(
            context.getString(R.string.about_third_party_view, text(R.string.about_third_party_license_name)),
            "TERMS AND CONDITIONS FOR USE, REPRODUCTION, AND DISTRIBUTION",
        )
        openLicense(
            context.getString(R.string.about_third_party_view, text(R.string.about_protobuf_license_name)),
            "Copyright 2008 Google Inc.",
        )
    }

    private fun openLicense(button: String, expectedText: String) {
        compose.onNodeWithText(button).performScrollTo().performClick()
        compose.onNodeWithText(text(R.string.about_license_english_note)).assertIsDisplayed()
        compose.onNodeWithText(expectedText, substring = true).assertExists()
        compose.onNodeWithText(text(R.string.action_close)).performClick()
        compose.onNodeWithText(text(R.string.about_license_english_note)).assertDoesNotExist()
    }
}
