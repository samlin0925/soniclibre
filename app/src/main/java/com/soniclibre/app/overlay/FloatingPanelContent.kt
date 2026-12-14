// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.overlay

import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.soniclibre.app.MainActivity
import com.soniclibre.app.R
import com.soniclibre.app.SonicLibreApplication
import com.soniclibre.app.domain.model.AppliedLevel
import com.soniclibre.app.domain.model.ScopeNotice
import com.soniclibre.app.domain.model.appliedLevel
import com.soniclibre.app.domain.model.scopeNotices
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.ThemeMode
import com.soniclibre.app.ui.common.BannerTone
import com.soniclibre.app.ui.common.ToggleRow
import com.soniclibre.app.ui.common.messageRes
import com.soniclibre.app.ui.common.tone
import com.soniclibre.app.ui.common.presetName
import com.soniclibre.app.ui.equalizer.BandSliders
import com.soniclibre.app.ui.equalizer.EqualizerViewModel
import com.soniclibre.app.ui.equalizer.PreampSlider
import com.soniclibre.app.ui.equalizer.bandEditMessage
import kotlinx.coroutines.delay
import com.soniclibre.app.ui.equalizer.StrengthEffectCard
import com.soniclibre.app.ui.equalizer.ToneBalanceCard
import com.soniclibre.app.ui.theme.SonicLibreTheme

/**
 * Floating panel UI. Shares [EqualizerViewModel] (and so the repository state and write
 * throttling) with the main Equalizer screen, so both always show the same values.
 */
@Composable
internal fun FloatingPanelContent(
    expanded: Boolean,
    screenHeightPx: Int,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (dx: Float, dy: Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val viewModel: EqualizerViewModel = viewModel(factory = EqualizerViewModel.Factory)

    OverlayTheme {
        if (expanded) {
            val maxHeight = with(LocalDensity.current) { (screenHeightPx * 0.85f).toDp() }
            QuickPanel(viewModel = viewModel, maxHeight = maxHeight, onCollapse = onCollapse)
        } else {
            FloatingButton(viewModel, onExpand, onDragStart, onDrag, onDragEnd)
        }
    }
}

/** The app theme as chosen in Settings, for windows shown outside the Activity. */
@Composable
internal fun OverlayTheme(content: @Composable () -> Unit) {
    val container = (LocalContext.current.applicationContext as SonicLibreApplication).container
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle()
    val darkTheme = when (settings.themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    SonicLibreTheme(darkTheme = darkTheme, dynamicColor = settings.dynamicColor, content = content)
}

@Composable
private fun FloatingButton(
    viewModel: EqualizerViewModel,
    onExpand: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (dx: Float, dy: Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val level = state.effects.appliedLevel
    val description = stringResource(
        when (level) {
            AppliedLevel.Confirmed -> R.string.overlay_button_on
            AppliedLevel.Unconfirmed -> R.string.overlay_button_unconfirmed
            AppliedLevel.NotApplied -> R.string.overlay_button_off
        },
    )
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (level) {
        AppliedLevel.Confirmed -> colors.primary to colors.onPrimary
        AppliedLevel.Unconfirmed -> colors.tertiaryContainer to colors.onTertiaryContainer
        AppliedLevel.NotApplied -> colors.surfaceVariant to colors.onSurfaceVariant
    }
    Surface(
        shape = CircleShape,
        color = container,
        contentColor = content,
        shadowElevation = 6.dp,
        modifier = Modifier
            .padding(4.dp)
            .size(56.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { onDragStart() },
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragEnd,
                ) { change, drag ->
                    change.consume()
                    onDrag(drag.x, drag.y)
                }
            }
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.overlay_expand), onClick = onExpand)
            .semantics { contentDescription = description },
    ) {
        Icon(
            painterResource(R.drawable.ic_nav_equalizer),
            contentDescription = null,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun QuickPanel(viewModel: EqualizerViewModel, maxHeight: Dp, onCollapse: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val effects = state.effects
    var advanced by rememberSaveable { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(28.dp),
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        modifier = Modifier
            .padding(16.dp)
            .widthIn(max = if (advanced) 560.dp else 400.dp)
            .heightIn(max = maxHeight),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onCollapse) {
                    Icon(
                        painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.overlay_collapse),
                    )
                }
            }
            // Stopped never shows here: the panel exists only while the service runs.
            val context = LocalContext.current
            scopeNotices(effects).filter { it != ScopeNotice.Stopped }.forEach { notice ->
                // Hints (unconfirmed, not connected) are not errors.
                val color = if (notice.tone == BannerTone.Info) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.error
                }
                Text(stringResource(notice.messageRes), style = MaterialTheme.typography.bodyMedium, color = color)
                if (notice == ScopeNotice.GlobalUnverified) {
                    // The message says "Tap Check". The test is a dialog in the app, so open it there.
                    TextButton(
                        onClick = {
                            onCollapse()
                            context.startActivity(MainActivity.checkAllAudioIntent(context))
                        },
                    ) {
                        Text(stringResource(R.string.action_check))
                    }
                }
            }
            ToggleRow(
                title = stringResource(R.string.eq_enable),
                checked = effects.equalizerEnabled,
                onCheckedChange = viewModel::setEqualizerEnabled,
                enabled = state.canAdjust,
            )
            val controllable = state.canAdjust && effects.equalizerEnabled

            // Quick panel: pick any preset, built-in or custom.
            PresetPicker(
                presets = state.presets,
                selected = state.selectedPreset,
                isModified = effects.isModified,
                enabled = controllable,
                onSelect = viewModel::selectPreset,
            )

            if (advanced) {
                effects.preampRangeMillibel?.let { range ->
                    PreampSlider(effects.preampMillibel, range, controllable, viewModel::setPreamp)
                }
            }
            if (advanced && effects.bands.isNotEmpty()) {
                BandSliders(
                    bands = effects.bands,
                    levels = state.displayedLevels,
                    minLevel = effects.minLevelMillibel,
                    maxLevel = effects.maxLevelMillibel,
                    enabled = controllable,
                    onLevelChange = viewModel::onBandLevelChange,
                    onLevelChangeFinished = viewModel::onBandLevelChangeFinished,
                    sliderHeight = 160.dp,
                )
                // No snackbar in an overlay window: offer the undo inline for a few seconds.
                val lastBandEdit by viewModel.lastBandEdit.collectAsStateWithLifecycle()
                lastBandEdit?.let { edit ->
                    LaunchedEffect(edit) {
                        delay(UNDO_TIMEOUT_MS)
                        viewModel.dismissBandEdit(edit)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            bandEditMessage(edit),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { viewModel.undoBandEdit(edit) }) {
                            Text(stringResource(R.string.action_undo))
                        }
                    }
                }
                TextButton(
                    onClick = viewModel::resetBands,
                    enabled = controllable,
                    modifier = Modifier.align(Alignment.End),
                ) { Text(stringResource(R.string.eq_reset)) }
                ToneBalanceCard(
                    effects = effects,
                    controllable = controllable,
                    onBassChange = viewModel::setBass,
                    onTrebleChange = viewModel::setTreble,
                    onBalanceChange = viewModel::setBalance,
                    onReset = viewModel::resetToneAndBalance,
                )
                StrengthEffectCard(
                    title = stringResource(R.string.effect_bass_boost),
                    unsupportedText = stringResource(R.string.effect_bass_boost_unsupported),
                    hint = null,
                    effect = effects.bassBoost,
                    controllable = state.canAdjust,
                    onEnabledChange = viewModel::setBassBoostEnabled,
                    onStrengthChange = viewModel::setBassBoostStrength,
                )
                StrengthEffectCard(
                    title = stringResource(R.string.effect_virtualizer),
                    unsupportedText = stringResource(R.string.effect_virtualizer_unsupported),
                    hint = stringResource(R.string.effect_virtualizer_hint),
                    effect = effects.virtualizer,
                    controllable = state.canAdjust,
                    onEnabledChange = viewModel::setVirtualizerEnabled,
                    onStrengthChange = viewModel::setVirtualizerStrength,
                )
            }

            // No "hide button" action here: it sat next to this one and a stray tap removed the
            // button. Hiding is a drag onto the dismiss target, the notification or Settings.
            TextButton(
                onClick = { advanced = !advanced },
                modifier = Modifier.align(Alignment.End),
            ) {
                Text(stringResource(if (advanced) R.string.overlay_less else R.string.overlay_advanced))
            }
        }
    }
}

private const val UNDO_TIMEOUT_MS = 5_000L

/**
 * The current preset (with "(modified)" after manual changes) and a list that opens inside
 * the panel. Not a DropdownMenu: its popup would be a second window on top of the overlay.
 */
@Composable
private fun PresetPicker(
    presets: List<Preset>,
    selected: Preset?,
    isModified: Boolean,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    // Closed each time the panel opens, so the current preset is what the user sees first.
    var open by remember { mutableStateOf(false) }
    val selectedName = selected?.let { presetName(it) } ?: stringResource(R.string.preset_none)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.preset_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            onClick = { open = !open },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                if (isModified) stringResource(R.string.preset_modified_suffix, selectedName) else selectedName,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                painterResource(R.drawable.ic_expand_more),
                contentDescription = null,
                modifier = Modifier.rotate(if (open) 180f else 0f),
            )
        }
        // Hidden (not reset) while disabled, e.g. with the equalizer switched off.
        if (open && enabled) {
            // Two rows above the selected one, so it is not mistaken for the start of the list.
            val firstIndex = (presets.indexOfFirst { it.id == selected?.id } - 2).coerceAtLeast(0)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
            ) {
                // Bounded height: a lazy list may not grow without limit inside the scrolling panel.
                LazyColumn(
                    state = rememberLazyListState(initialFirstVisibleItemIndex = firstIndex),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .selectableGroup(),
                ) {
                    items(presets, key = { it.id }) { preset ->
                        PresetPickerRow(
                            name = presetName(preset),
                            selected = preset.id == selected?.id,
                            onClick = {
                                onSelect(preset.id)
                                open = false
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetPickerRow(name: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            name,
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                painterResource(R.drawable.ic_check),
                // selectable() already reports the selected state.
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

