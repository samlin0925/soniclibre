// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.presets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.soniclibre.app.R
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.ui.adaptive.LocalWindowSize
import com.soniclibre.app.ui.adaptive.SizeClass
import com.soniclibre.app.ui.common.PresetNameDialog
import com.soniclibre.app.ui.common.SharePresetFile
import com.soniclibre.app.ui.common.presetName
import kotlinx.coroutines.launch

@Composable
fun PresetsScreen(
    modifier: Modifier = Modifier,
    viewModel: PresetsViewModel = viewModel(factory = PresetsViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showSaveDialog by rememberSaveable { mutableStateOf(false) }
    var renameTargetId by rememberSaveable { mutableStateOf<String?>(null) }
    val customNames = state.custom.map { it.name }
    val deletedMessageTemplate = stringResource(R.string.preset_deleted)
    val undoLabel = stringResource(R.string.action_undo)
    val share by viewModel.share.collectAsStateWithLifecycle()
    val shareFailedMessage = stringResource(R.string.backup_share_failed)

    SharePresetFile((share as? PresetShareState.Ready)?.uri, onHandled = viewModel::shareHandled)
    LaunchedEffect(share) {
        if (share == PresetShareState.Failed) {
            snackbarHostState.showSnackbar(shareFailedMessage)
            viewModel.shareHandled()
        }
    }

    Scaffold(
        modifier = modifier,
        // The app-level Scaffold already handles system insets.
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (state.canSave) {
                ExtendedFloatingActionButton(
                    onClick = { showSaveDialog = true },
                    icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                    text = { Text(stringResource(R.string.preset_save_current)) },
                )
            }
        },
    ) { padding ->
        // Expanded width: presets in a grid; headers and the empty hint span the full row.
        val columns = if (LocalWindowSize.current.width == SizeClass.Expanded) {
            GridCells.Adaptive(minSize = 280.dp)
        } else {
            GridCells.Fixed(1)
        }
        val fullRow: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
        LazyVerticalGrid(
            columns = columns,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 88.dp),
        ) {
            item(span = fullRow) { SectionHeader(stringResource(R.string.presets_built_in)) }
            items(state.builtIn, key = { it.id }) { preset ->
                PresetRow(
                    name = presetName(preset),
                    selected = preset.id == state.selectedPresetId,
                    onClick = { viewModel.select(preset.id) },
                )
            }
            item(span = fullRow) { SectionHeader(stringResource(R.string.presets_custom)) }
            if (state.custom.isEmpty()) {
                item(span = fullRow) {
                    Text(
                        stringResource(R.string.presets_custom_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
            items(state.custom, key = { it.id }) { preset ->
                PresetRow(
                    name = preset.name,
                    selected = preset.id == state.selectedPresetId,
                    onClick = { viewModel.select(preset.id) },
                    onRename = { renameTargetId = preset.id },
                    onUpdate = { viewModel.updateWithCurrent(preset.id) },
                    onShare = { viewModel.share(preset.id) },
                    onDelete = {
                        val deleted = viewModel.delete(preset.id) ?: return@PresetRow
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            val result = snackbarHostState.showSnackbar(
                                message = deletedMessageTemplate.format(deleted.preset.name),
                                actionLabel = undoLabel,
                                duration = SnackbarDuration.Long,
                            )
                            if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete(deleted)
                        }
                    },
                )
            }
        }
    }

    if (showSaveDialog) {
        PresetNameDialog(
            titleRes = R.string.preset_save_title,
            initialName = "",
            existingNames = customNames,
            onConfirm = {
                viewModel.saveCurrentAs(it)
                showSaveDialog = false
            },
            onDismiss = { showSaveDialog = false },
        )
    }

    val renameTarget = state.custom.firstOrNull { it.id == renameTargetId }
    if (renameTarget != null) {
        PresetNameDialog(
            titleRes = R.string.preset_rename_title,
            initialName = renameTarget.name,
            existingNames = customNames,
            onConfirm = {
                viewModel.rename(renameTarget.id, it)
                renameTargetId = null
            },
            onDismiss = { renameTargetId = null },
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp)
            .semantics { heading() },
    )
}

@Composable
private fun PresetRow(
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    onRename: (() -> Unit)? = null,
    onUpdate: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    ListItem(
        selected = selected,
        onClick = onClick,
        leadingContent = {
            // Fixed-size slot so names stay aligned whether or not the check is shown.
            Box(modifier = Modifier.size(24.dp)) {
                if (selected) {
                    Icon(
                        painterResource(R.drawable.ic_check),
                        contentDescription = stringResource(R.string.cd_selected),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        trailingContent = if (onRename != null && onUpdate != null && onShare != null && onDelete != null) {
            { PresetMenu(name, onRename = onRename, onUpdate = onUpdate, onShare = onShare, onDelete = onDelete) }
        } else {
            null
        },
    ) {
        Text(name)
    }
}

@Composable
private fun PresetMenu(
    presetName: String,
    onRename: () -> Unit,
    onUpdate: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.cd_preset_options, presetName))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_rename)) },
                onClick = {
                    expanded = false
                    onRename()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.preset_update_current)) },
                onClick = {
                    expanded = false
                    onUpdate()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_share)) },
                onClick = {
                    expanded = false
                    onShare()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_delete)) },
                onClick = {
                    expanded = false
                    onDelete()
                },
            )
        }
    }
}
