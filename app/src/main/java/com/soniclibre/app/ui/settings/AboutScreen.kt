// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.settings

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel
import com.soniclibre.app.BuildConfig
import com.soniclibre.app.R

/** Version, author, contact, license and privacy. Opened from Settings. */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AboutViewModel = viewModel(factory = AboutViewModel.Factory),
) {
    val context = LocalContext.current
    var shownLicense by rememberSaveable { mutableStateOf<LicenseText?>(null) }
    val author = stringResource(R.string.about_author_name)
    val email = stringResource(R.string.about_contact_email)
    val sourceUrl = stringResource(R.string.about_source_url)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.action_back))
            }
            Text(
                stringResource(R.string.about_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
        }

        Column(
            modifier = Modifier.widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                        // A bare tap detector, not clickable(): no ripple and no "button" for
                        // TalkBack, so the hidden developer tools switch stays hidden.
                        modifier = Modifier.pointerInput(Unit) {
                            detectTapGestures {
                                val enabled = viewModel.onVersionTapped() ?: return@detectTapGestures
                                val message = if (enabled) R.string.dev_tools_on else R.string.dev_tools_off
                                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                            }
                        },
                    )
                    Text(stringResource(R.string.about_original_author, author))
                    Text(
                        stringResource(R.string.about_copyright, author),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            SectionCard(R.string.about_developer_title) {
                AboutRow(title = stringResource(R.string.about_developer), summary = author)
                AboutRow(
                    title = stringResource(R.string.about_contact),
                    summary = email,
                    onClick = { sendFeedbackEmail(context, email) },
                )
            }

            SectionCard(R.string.settings_license) {
                Text(stringResource(R.string.about_license_name), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.about_license_body, author))
                Text(
                    stringResource(R.string.about_no_warranty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // GPLv3 section 6: the source of the distributed program must be available.
                AboutRow(
                    title = stringResource(R.string.about_source_code),
                    summary = sourceUrl.removePrefix("https://"),
                    onClick = { openSourceCode(context, sourceUrl) },
                )
                OutlinedButton(onClick = { shownLicense = LicenseText.Gpl }) {
                    Text(stringResource(R.string.about_license_view))
                }
            }

            SectionCard(R.string.settings_privacy) {
                Text(stringResource(R.string.settings_privacy_summary))
            }

            SectionCard(R.string.settings_third_party) {
                Text(stringResource(R.string.about_third_party_body))
                stringArrayResource(R.array.about_third_party_components).forEach { component ->
                    Text("• $component", style = MaterialTheme.typography.bodyMedium)
                }
                listOf(LicenseText.Apache, LicenseText.Protobuf).forEach { license ->
                    OutlinedButton(onClick = { shownLicense = license }) {
                        Text(stringResource(R.string.about_third_party_view, stringResource(license.titleRes)))
                    }
                }
            }
        }
    }

    shownLicense?.let { license ->
        LicenseDialog(license, onDismiss = { shownLicense = null })
    }
}

@Composable
private fun SectionCard(@StringRes titleRes: Int, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(titleRes),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            content()
        }
    }
}

/** A row inside a card; transparent so it takes the card's color. */
@Composable
private fun AboutRow(title: String, summary: String, onClick: (() -> Unit)? = null) {
    val colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    if (onClick != null) {
        ListItem(onClick = onClick, colors = colors, supportingContent = { Text(summary) }) { Text(title) }
    } else {
        ListItem(colors = colors, supportingContent = { Text(summary) }) { Text(title) }
    }
}

/** A license whose full text is bundled in res/raw. */
private enum class LicenseText(@RawRes val textRes: Int, @StringRes val titleRes: Int) {
    Gpl(R.raw.license_gpl_3_0, R.string.about_license_name),
    Apache(R.raw.license_apache_2_0, R.string.about_third_party_license_name),
    Protobuf(R.raw.license_bsd_3_clause_protobuf, R.string.about_protobuf_license_name),
}

@Composable
private fun LicenseDialog(license: LicenseText, onDismiss: () -> Unit) {
    val resources = LocalResources.current
    val text = remember(resources, license) {
        resources.openRawResource(license.textRes).bufferedReader().use { reflow(it.readText()) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(license.titleRes)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    stringResource(R.string.about_license_english_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                Text(text, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        },
    )
}

/** The license file is hard-wrapped at 80 columns; joins each paragraph so it fits any width. */
private fun reflow(text: String): String =
    text.trim().split(Regex("""\n\s*\n""")).joinToString("\n\n") { it.trim().replace(Regex("""\s+"""), " ") }

/**
 * Opens the user's email app with the address, a subject and basic device details filled in.
 * Nothing is sent unless the user sends it. Without an email app, the address is copied instead.
 */
private fun sendFeedbackEmail(context: Context, email: String) {
    val intent = Intent(Intent.ACTION_SENDTO, "mailto:".toUri())
        .putExtra(Intent.EXTRA_EMAIL, arrayOf(email))
        .putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.about_email_subject, BuildConfig.VERSION_NAME))
        .putExtra(
            Intent.EXTRA_TEXT,
            context.getString(
                R.string.about_email_body,
                BuildConfig.VERSION_NAME,
                Build.VERSION.RELEASE,
                Build.VERSION.SDK_INT,
                "${Build.MANUFACTURER} ${Build.MODEL}",
            ),
        )
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText(email, email))
        Toast.makeText(context, R.string.about_no_email_app, Toast.LENGTH_LONG).show()
    }
}

/**
 * Opens the source repository in the user's browser. The app itself has no network access.
 * Without a browser (some head units), the link is copied instead.
 */
private fun openSourceCode(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText(url, url))
        Toast.makeText(context, R.string.about_no_browser, Toast.LENGTH_LONG).show()
    }
}
