// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.soniclibre.app.R
import com.soniclibre.app.data.PresetFileResult
import com.soniclibre.app.data.PresetRejection
import com.soniclibre.app.data.RejectedPreset
import com.soniclibre.app.domain.model.ImportConflict
import com.soniclibre.app.ui.common.SharePresetFile

/** Settings rows for exporting and importing custom presets, with their dialogs. */
@Composable
internal fun PresetBackupSection(viewModel: PresetBackupViewModel = viewModel(factory = PresetBackupViewModel.Factory)) {
    val customPresets by viewModel.customPresets.collectAsStateWithLifecycle()
    val dialog by viewModel.dialog.collectAsStateWithLifecycle()
    val shareUri by viewModel.shareUri.collectAsStateWithLifecycle()
    val customCount = customPresets.size

    var choosing by rememberSaveable { mutableStateOf(false) }
    // IDs to write once the file picker returns; saved because the activity may be recreated.
    var pendingIds by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { viewModel.export(it, pendingIds.toSet()) }
    }
    SharePresetFile(shareUri, onHandled = viewModel::shareHandled)
    // Many file managers label .json files as text or binary, so those are offered too.
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::import)
    }

    ListItem(
        onClick = { choosing = true },
        enabled = customCount > 0,
        supportingContent = {
            Text(
                if (customCount > 0) {
                    pluralStringResource(R.plurals.backup_export_summary, customCount, customCount)
                } else {
                    stringResource(R.string.backup_export_none)
                },
            )
        },
    ) { Text(stringResource(R.string.settings_export_presets)) }
    ListItem(
        onClick = { importLauncher.launch(arrayOf("application/json", "text/*", "application/octet-stream")) },
        supportingContent = { Text(stringResource(R.string.backup_import_summary)) },
    ) { Text(stringResource(R.string.settings_import_presets)) }

    if (choosing) {
        PresetExportDialog(
            presets = customPresets,
            onSave = { ids ->
                choosing = false
                pendingIds = ids.toList()
                exportLauncher.launch(viewModel.suggestedFileName())
            },
            onShare = { ids ->
                choosing = false
                viewModel.share(ids)
            },
            onDismiss = { choosing = false },
        )
    }

    dialog?.let { current ->
        BackupDialog(current, onConfirmImport = viewModel::confirmImport, onDismiss = viewModel::dismiss)
    }
}

@Composable
private fun BackupDialog(dialog: PresetBackupDialog, onConfirmImport: (ImportConflict) -> Unit, onDismiss: () -> Unit) {
    var conflict by rememberSaveable { mutableStateOf(ImportConflict.Rename) }
    val isReview = dialog is PresetBackupDialog.Review
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    when (dialog) {
                        is PresetBackupDialog.Exported,
                        PresetBackupDialog.ExportFailed,
                        PresetBackupDialog.ShareFailed,
                        -> R.string.backup_export_title
                        else -> R.string.backup_import_title
                    },
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (dialog) {
                    is PresetBackupDialog.Exported ->
                        Text(pluralStringResource(R.plurals.backup_exported, dialog.count, dialog.count))
                    PresetBackupDialog.ExportFailed -> Text(stringResource(R.string.backup_export_failed))
                    PresetBackupDialog.ShareFailed -> Text(stringResource(R.string.backup_share_failed))
                    is PresetBackupDialog.Review -> {
                        Text(pluralStringResource(R.plurals.backup_review_count, dialog.presets.size, dialog.presets.size))
                        if (dialog.conflicts > 0) {
                            Text(pluralStringResource(R.plurals.backup_review_conflicts, dialog.conflicts, dialog.conflicts))
                            ConflictChoice(conflict, onSelect = { conflict = it })
                        }
                        RejectedList(dialog.rejected)
                    }
                    is PresetBackupDialog.Imported -> {
                        Text(stringResource(R.string.backup_imported, dialog.added, dialog.replaced, dialog.skipped))
                        RejectedList(dialog.rejected)
                    }
                    is PresetBackupDialog.ImportFailed -> {
                        Text(stringResource(dialog.reason.messageRes))
                        RejectedList(dialog.rejected)
                    }
                }
            }
        },
        confirmButton = {
            if (isReview) {
                TextButton(onClick = { onConfirmImport(conflict) }) { Text(stringResource(R.string.backup_import_confirm)) }
            } else {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.listening_close)) }
            }
        },
        dismissButton = if (isReview) {
            { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
        } else {
            null
        },
    )
}

@Composable
private fun ConflictChoice(selected: ImportConflict, onSelect: (ImportConflict) -> Unit) {
    Column(modifier = Modifier.selectableGroup()) {
        ImportConflict.entries.forEach { option ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .selectable(selected = option == selected, role = Role.RadioButton, onClick = { onSelect(option) }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = option == selected, onClick = null)
                Text(
                    stringResource(
                        when (option) {
                            ImportConflict.Rename -> R.string.backup_conflict_rename
                            ImportConflict.Skip -> R.string.backup_conflict_skip
                            ImportConflict.Overwrite -> R.string.backup_conflict_overwrite
                        },
                    ),
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        }
    }
}

/** Presets in the file that cannot be imported, each with its position, name and reason. */
@Composable
private fun RejectedList(rejected: List<RejectedPreset>) {
    if (rejected.isEmpty()) return
    Text(
        pluralStringResource(R.plurals.backup_rejected, rejected.size, rejected.size),
        style = MaterialTheme.typography.titleSmall,
    )
    rejected.forEach { item ->
        Text(
            stringResource(
                R.string.backup_rejected_item,
                item.position,
                item.name ?: stringResource(R.string.backup_unnamed),
                stringResource(item.reason.messageRes),
            ),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

private val PresetFileResult.Reason?.messageRes: Int
    get() = when (this) {
        null -> R.string.backup_error_read
        PresetFileResult.Reason.TooLarge -> R.string.backup_error_too_large
        PresetFileResult.Reason.NotJson -> R.string.backup_error_not_json
        PresetFileResult.Reason.WrongFormat -> R.string.backup_error_format
        PresetFileResult.Reason.UnsupportedVersion -> R.string.backup_error_version
        PresetFileResult.Reason.NoPresets -> R.string.backup_error_no_presets
        PresetFileResult.Reason.TooManyPresets -> R.string.backup_error_too_many
    }

private val PresetRejection.messageRes: Int
    get() = when (this) {
        PresetRejection.MissingName -> R.string.backup_reject_name
        PresetRejection.NameTooLong -> R.string.backup_reject_name_long
        PresetRejection.NoPoints -> R.string.backup_reject_no_points
        PresetRejection.TooManyPoints -> R.string.backup_reject_many_points
        PresetRejection.BadFrequency -> R.string.backup_reject_frequency
        PresetRejection.DuplicateFrequency -> R.string.backup_reject_duplicate
        PresetRejection.BadGain -> R.string.backup_reject_gain
        PresetRejection.BadPreamp -> R.string.backup_reject_preamp
        PresetRejection.BadStrength -> R.string.backup_reject_strength
    }
