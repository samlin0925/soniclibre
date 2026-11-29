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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.soniclibre.app.R
import com.soniclibre.app.domain.model.AudioEffectsState
import com.soniclibre.app.domain.model.ConnectedSession
import com.soniclibre.app.domain.model.EffectStatus
import com.soniclibre.app.domain.model.EqEngineType
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.SessionStatus
import com.soniclibre.app.domain.model.StrengthEffectState
import com.soniclibre.app.ui.common.BannerTone
import com.soniclibre.app.ui.common.PresetNameDialog
import com.soniclibre.app.ui.common.StatusBanner
import com.soniclibre.app.ui.common.ToggleRow
import com.soniclibre.app.ui.common.gainLabel
import com.soniclibre.app.ui.common.presetName
import com.soniclibre.app.ui.common.rememberControlledSliderState
import com.soniclibre.app.ui.format.AudioFormat
import kotlin.math.roundToInt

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

        if (effects.sessions.isNotEmpty()) ConnectedSessionsCard(effects.sessions)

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

        if (effects.engine != null && effects.bands.isNotEmpty()) {
            AdvancedCard(
                effects = effects,
                controllable = state.canAdjust && effects.equalizerEnabled,
                onBandCountChange = viewModel::setBandCount,
                onPreampChange = viewModel::setPreamp,
                onLimiterChange = viewModel::setLimiterEnabled,
            )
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
        EffectStatus.NotConnected -> R.string.status_not_connected to BannerTone.Info
        EffectStatus.Unsupported -> R.string.status_unsupported to BannerTone.Error
        EffectStatus.NoControl -> R.string.status_no_control to BannerTone.Warning
        EffectStatus.Error -> R.string.status_error to BannerTone.Error
    }
    StatusBanner(message = stringResource(messageRes), tone = tone)
}

/** Apps whose audio sessions currently have SonicLibre effects attached, with per-session status. */
@Composable
private fun ConnectedSessionsCard(sessions: List<ConnectedSession>) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.sessions_title), style = MaterialTheme.typography.titleMedium)
            sessions.forEach { session ->
                val statusRes = when (session.status) {
                    SessionStatus.Active -> R.string.session_status_active
                    SessionStatus.NoControl -> R.string.session_status_no_control
                    SessionStatus.Error -> R.string.session_status_error
                }
                val statusColor = when (session.status) {
                    SessionStatus.Active -> MaterialTheme.colorScheme.primary
                    SessionStatus.NoControl -> MaterialTheme.colorScheme.onSurfaceVariant
                    SessionStatus.Error -> MaterialTheme.colorScheme.error
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        session.appLabel ?: session.packageName ?: stringResource(R.string.session_unknown_app),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(stringResource(statusRes), style = MaterialTheme.typography.labelLarge, color = statusColor)
                }
            }
        }
    }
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

/** Engine, band count, preamp and limiter. Controls appear only when the active engine supports them. */
@Composable
private fun AdvancedCard(
    effects: AudioEffectsState,
    controllable: Boolean,
    onBandCountChange: (Int) -> Unit,
    onPreampChange: (Int) -> Unit,
    onLimiterChange: (Boolean) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.eq_advanced), style = MaterialTheme.typography.titleMedium)
            val usesDynamics = effects.engine == EqEngineType.DynamicsProcessing
            Text(
                stringResource(if (usesDynamics) R.string.eq_engine_dynamics else R.string.eq_engine_equalizer),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!usesDynamics) {
                Text(
                    stringResource(R.string.eq_engine_equalizer_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (effects.bandCountOptions.size > 1) {
                Text(stringResource(R.string.eq_band_count), style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    effects.bandCountOptions.forEachIndexed { index, count ->
                        SegmentedButton(
                            selected = count == effects.bands.size,
                            onClick = { onBandCountChange(count) },
                            shape = SegmentedButtonDefaults.itemShape(index, effects.bandCountOptions.size),
                            enabled = controllable,
                        ) {
                            Text(pluralStringResource(R.plurals.eq_band_count_option, count, count), maxLines = 1)
                        }
                    }
                }
            }

            effects.preampRangeMillibel?.let { range ->
                PreampSlider(
                    value = effects.preampMillibel,
                    range = range,
                    enabled = controllable,
                    onValueChange = onPreampChange,
                )
            }

            if (effects.limiterSupported) {
                ToggleRow(
                    title = stringResource(R.string.eq_limiter),
                    supportingText = stringResource(R.string.eq_limiter_hint),
                    checked = effects.limiterEnabled,
                    onCheckedChange = onLimiterChange,
                    enabled = controllable,
                )
            }
        }
    }
}

/** Shown while dragging; written when the drag ends, like the effect strength sliders. */
@Composable
private fun PreampSlider(value: Int, range: IntRange, enabled: Boolean, onValueChange: (Int) -> Unit) {
    var dragValue by remember { mutableFloatStateOf(Float.NaN) }
    val shown = if (dragValue.isNaN()) value else snapMillibel(dragValue)
    val title = stringResource(R.string.eq_preamp)
    val gain = gainLabel(shown)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.eq_preamp_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(gain, style = MaterialTheme.typography.labelLarge)
        }
        Slider(
            state = rememberControlledSliderState(shown.toFloat(), range.first.toFloat()..range.last.toFloat()),
            onValueChange = { dragValue = it },
            onValueChangeFinished = {
                if (!dragValue.isNaN()) onValueChange(snapMillibel(dragValue))
                dragValue = Float.NaN
            },
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {
                    contentDescription = title
                    stateDescription = gain
                },
        )
    }
}

/** Snaps to 0.1 dB (10 mB). */
private fun snapMillibel(value: Float): Int = (value / 10f).roundToInt() * 10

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
