// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.equalizer

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.soniclibre.app.R
import com.soniclibre.app.domain.model.AutoEqFile
import com.soniclibre.app.domain.model.EqEngineType
import com.soniclibre.app.ui.common.ToggleRow
import com.soniclibre.app.ui.common.gainLabel
import com.soniclibre.app.ui.common.outputDeviceName

/**
 * Headphone correction from an AutoEq file the user imports. SonicLibre bundles no AutoEq data,
 * so the card points to autoeq.app (opened in the browser; the app itself has no network access).
 */
@Composable
internal fun HeadphoneCorrectionCard(
    controllable: Boolean,
    viewModel: CorrectionViewModel = viewModel(factory = CorrectionViewModel.Factory),
) {
    val effects by viewModel.effectsState.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::import)
    }
    val openPicker = { importLauncher.launch(arrayOf("text/plain", "text/*", "application/octet-stream")) }
    val correction = effects.correction

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.correction_title), style = MaterialTheme.typography.titleMedium)
            if (correction == null) {
                Text(
                    stringResource(R.string.correction_none_summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.correction_steps),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val details = pluralStringResource(
                    R.plurals.correction_details,
                    correction.filters.size,
                    correction.filters.size,
                    gainLabel(correction.preampMillibel),
                )
                val device = effects.outputDevice?.takeIf { effects.outputProfilesEnabled }
                ToggleRow(
                    title = correction.name,
                    supportingText = listOfNotNull(
                        details,
                        device?.let { stringResource(R.string.correction_for_device, outputDeviceName(it)) },
                        stringResource(R.string.correction_approximate).takeIf { effects.engine == EqEngineType.Equalizer },
                    ).joinToString("\n"),
                    checked = effects.correctionEnabled,
                    onCheckedChange = viewModel::setEnabled,
                    enabled = controllable,
                )
            }
            message?.let { CorrectionMessageText(it) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = openPicker, enabled = controllable) {
                    Text(stringResource(if (correction == null) R.string.correction_import else R.string.correction_replace))
                }
                if (correction != null) {
                    TextButton(onClick = viewModel::remove, enabled = controllable) {
                        Text(stringResource(R.string.correction_remove))
                    }
                }
                TextButton(onClick = { openAutoEq(context) }) { Text(stringResource(R.string.correction_get_files)) }
            }
        }
    }
}

@Composable
private fun CorrectionMessageText(message: CorrectionMessage) {
    val isError = message !is CorrectionMessage.Imported
    Text(
        correctionMessage(message),
        style = MaterialTheme.typography.bodyMedium,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
internal fun correctionMessage(message: CorrectionMessage): String =
    when (message) {
        is CorrectionMessage.Imported -> stringResource(R.string.correction_imported, message.name)
        CorrectionMessage.TooLarge -> stringResource(R.string.correction_error_too_large)
        CorrectionMessage.ReadFailed -> stringResource(R.string.correction_error_read)
        is CorrectionMessage.Invalid -> {
            val line = message.line ?: 0
            when (message.error) {
                AutoEqFile.Error.NoFilters -> stringResource(R.string.correction_error_no_filters)
                AutoEqFile.Error.UnsupportedFilter -> stringResource(R.string.correction_error_unsupported, line)
                AutoEqFile.Error.Malformed -> stringResource(R.string.correction_error_malformed, line)
                AutoEqFile.Error.OutOfRange -> stringResource(R.string.correction_error_out_of_range, line)
                AutoEqFile.Error.TooManyFilters -> stringResource(R.string.correction_error_too_many, AutoEqFile.MAX_FILTERS)
            }
        }
    }

private const val AUTOEQ_URL = "https://autoeq.app"

private fun openAutoEq(context: Context) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, AUTOEQ_URL.toUri()))
    } catch (_: ActivityNotFoundException) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText(AUTOEQ_URL, AUTOEQ_URL))
        Toast.makeText(context, R.string.about_no_browser, Toast.LENGTH_LONG).show()
    }
}
