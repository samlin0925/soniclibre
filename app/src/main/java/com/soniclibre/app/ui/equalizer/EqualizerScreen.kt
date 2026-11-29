package com.soniclibre.app.ui.equalizer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.soniclibre.app.R
import com.soniclibre.app.domain.model.EffectStatus
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.StrengthEffectState
import com.soniclibre.app.ui.common.BannerTone
import com.soniclibre.app.ui.common.PresetNameDialog
import com.soniclibre.app.ui.common.StatusBanner
import com.soniclibre.app.ui.common.ToggleRow
import com.soniclibre.app.ui.common.presetName
import com.soniclibre.app.ui.common.rememberControlledSliderState
import com.soniclibre.app.ui.format.AudioFormat

@Composable
fun EqualizerScreen(
    modifier: Modifier = Modifier,
    viewModel: EqualizerViewModel = viewModel(factory = EqualizerViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showSaveDialog by rememberSaveable { mutableStateOf(false) }
    val effects = state.effects

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)

        EffectStatusBanner(effects.status)

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ToggleRow(
                    title = stringResource(R.string.eq_enable),
                    checked = effects.equalizerEnabled,
                    onCheckedChange = viewModel::setEqualizerEnabled,
                    enabled = state.canAdjust,
                )
                PresetSelector(
                    presets = state.presets,
                    selected = state.selectedPreset,
                    isModified = effects.isModified,
                    onSelect = viewModel::selectPreset,
                    onSaveAs = { showSaveDialog = true },
                    enabled = state.canAdjust,
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (effects.bands.isEmpty()) {
                    Text(
                        stringResource(R.string.eq_no_bands),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val bandsEnabled = state.canAdjust && effects.equalizerEnabled
                    EqualizerCurve(
                        levels = state.displayedLevels,
                        minLevel = effects.minLevelMillibel,
                        maxLevel = effects.maxLevelMillibel,
                        enabled = bandsEnabled,
                    )
                    BandSliders(
                        bands = effects.bands,
                        levels = state.displayedLevels,
                        minLevel = effects.minLevelMillibel,
                        maxLevel = effects.maxLevelMillibel,
                        enabled = bandsEnabled,
                        onLevelChange = viewModel::onBandLevelChange,
                        onLevelChangeFinished = viewModel::onBandLevelChangeFinished,
                    )
                    TextButton(
                        onClick = viewModel::resetBands,
                        enabled = bandsEnabled,
                        modifier = Modifier.align(Alignment.End),
                    ) { Text(stringResource(R.string.eq_reset)) }
                }
            }
        }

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

    if (showSaveDialog) {
        PresetNameDialog(
            titleRes = R.string.preset_save_title,
            initialName = "",
            existingNames = state.presets.filterIsInstance<Preset.Custom>().map { it.name },
            onConfirm = {
                viewModel.saveCurrentAsPreset(it)
                showSaveDialog = false
            },
            onDismiss = { showSaveDialog = false },
        )
    }
}

@Composable
private fun EffectStatusBanner(status: EffectStatus) {
    val (messageRes, tone) = when (status) {
        EffectStatus.Active -> return
        EffectStatus.Preview -> R.string.status_preview to BannerTone.Info
        EffectStatus.NotConnected -> R.string.status_not_connected to BannerTone.Info
        EffectStatus.Unsupported -> R.string.status_unsupported to BannerTone.Error
        EffectStatus.NoControl -> R.string.status_no_control to BannerTone.Warning
        EffectStatus.Error -> R.string.status_error to BannerTone.Error
    }
    StatusBanner(message = stringResource(messageRes), tone = tone)
}

@Composable
private fun PresetSelector(
    presets: List<Preset>,
    selected: Preset?,
    isModified: Boolean,
    onSelect: (String) -> Unit,
    onSaveAs: () -> Unit,
    enabled: Boolean,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = selected?.let { presetName(it) } ?: stringResource(R.string.preset_none)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.preset_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                OutlinedButton(
                    onClick = { expanded = true },
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (isModified) stringResource(R.string.preset_modified_suffix, selectedName) else selectedName,
                        maxLines = 1,
                    )
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    presets.forEach { preset ->
                        DropdownMenuItem(
                            text = { Text(presetName(preset)) },
                            onClick = {
                                onSelect(preset.id)
                                expanded = false
                            },
                            trailingIcon = if (preset.id == selected?.id) {
                                { Icon(painterResource(R.drawable.ic_check), contentDescription = stringResource(R.string.cd_selected)) }
                            } else {
                                null
                            },
                        )
                    }
                }
            }
            TextButton(onClick = onSaveAs, enabled = enabled) { Text(stringResource(R.string.preset_save_as)) }
        }
    }
}

@Composable
private fun StrengthEffectCard(
    title: String,
    unsupportedText: String,
    hint: String?,
    effect: StrengthEffectState,
    controllable: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onStrengthChange: (Int) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val available = controllable && effect.supported
            ToggleRow(
                title = title,
                checked = effect.enabled,
                onCheckedChange = onEnabledChange,
                enabled = available,
                supportingText = when {
                    controllable && !effect.supported -> unsupportedText
                    else -> hint
                },
            )
            if (available) {
                // Shown while dragging; written to the effect only when the drag ends.
                var dragValue by remember { mutableFloatStateOf(Float.NaN) }
                val shown = if (dragValue.isNaN()) effect.strength.toFloat() else dragValue
                val percent = stringResource(R.string.unit_percent, AudioFormat.strengthPercent(shown.toInt()))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Slider(
                        state = rememberControlledSliderState(shown, 0f..StrengthEffectState.MAX_STRENGTH.toFloat()),
                        onValueChange = { dragValue = it },
                        onValueChangeFinished = {
                            if (!dragValue.isNaN()) onStrengthChange(dragValue.toInt())
                            dragValue = Float.NaN
                        },
                        enabled = effect.enabled,
                        modifier = Modifier
                            .weight(1f)
                            .semantics(mergeDescendants = true) {
                                contentDescription = title
                                stateDescription = percent
                            },
                    )
                    Text(percent, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
