// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.soniclibre.app.R
import com.soniclibre.app.domain.model.Preset

/** Chooses which custom presets to save or share; all of them are checked at first. */
@Composable
internal fun PresetExportDialog(
    presets: List<Preset.Custom>,
    onSave: (Set<String>) -> Unit,
    onShare: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    // The unchecked ones are kept, so the default is "everything" without waiting for the list.
    var unchecked by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    val checked = presets.map { it.id }.filterNot { it in unchecked }.toSet()
    val all = when (checked.size) {
        0 -> ToggleableState.Off
        presets.size -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_export_title)) },
        text = {
            Column {
                CheckRow(
                    label = stringResource(R.string.backup_select_all),
                    state = all,
                    onClick = {
                        unchecked = if (all == ToggleableState.On) presets.map { it.id } else emptyList()
                    },
                )
                HorizontalDivider()
                LazyColumn {
                    items(presets, key = { it.id }) { preset ->
                        CheckRow(
                            label = preset.name,
                            state = ToggleableState(preset.id in checked),
                            onClick = {
                                unchecked = if (preset.id in checked) unchecked + preset.id else unchecked - preset.id
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onShare(checked) }, enabled = checked.isNotEmpty()) {
                Text(stringResource(R.string.action_share))
            }
            TextButton(onClick = { onSave(checked) }, enabled = checked.isNotEmpty()) {
                Text(stringResource(R.string.backup_save_file))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun CheckRow(label: String, state: ToggleableState, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .triStateToggleable(state = state, role = Role.Checkbox, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TriStateCheckbox(state = state, onClick = null)
        Text(label, modifier = Modifier.padding(start = 16.dp))
    }
}
