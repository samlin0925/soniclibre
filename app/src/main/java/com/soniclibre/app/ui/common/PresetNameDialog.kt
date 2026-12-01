// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.common

import androidx.annotation.StringRes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.soniclibre.app.R
import com.soniclibre.app.domain.model.PresetNameResult
import com.soniclibre.app.domain.model.PresetNameValidator

/**
 * Dialog for naming a custom preset. Validation runs as the user types; confirm is enabled only
 * for a valid name, and [onConfirm] receives the trimmed name.
 */
@Composable
fun PresetNameDialog(
    @StringRes titleRes: Int,
    initialName: String,
    existingNames: Collection<String>,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initialName) }
    var edited by rememberSaveable { mutableStateOf(false) }
    // Renaming to the same name (or a case change of it) is allowed.
    val others = existingNames.filterNot { it.equals(initialName, ignoreCase = true) }
    val result = PresetNameValidator.validate(text, others)
    val errorText = when (result) {
        PresetNameResult.Blank -> stringResource(R.string.preset_name_error_blank)
        PresetNameResult.TooLong -> pluralStringResource(
            R.plurals.preset_name_error_too_long,
            PresetNameValidator.MAX_LENGTH,
            PresetNameValidator.MAX_LENGTH,
        )
        PresetNameResult.Duplicate -> stringResource(R.string.preset_name_error_duplicate)
        is PresetNameResult.Valid -> null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(titleRes)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = {
                    text = it
                    edited = true
                },
                label = { Text(stringResource(R.string.preset_name_label)) },
                singleLine = true,
                isError = edited && errorText != null,
                supportingText = {
                    if (edited && errorText != null) Text(errorText)
                },
            )
        },
        confirmButton = {
            TextButton(
                onClick = { (result as? PresetNameResult.Valid)?.let { onConfirm(it.name) } },
                enabled = result is PresetNameResult.Valid,
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
