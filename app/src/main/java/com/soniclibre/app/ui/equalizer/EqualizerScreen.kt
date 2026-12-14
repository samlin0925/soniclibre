// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.equalizer

import androidx.compose.foundation.clickable
import com.soniclibre.app.ui.adaptive.bandSliderHeightDp
import com.soniclibre.app.ui.adaptive.MAX_SLIDER_DP
import com.soniclibre.app.ui.adaptive.LocalWindowSize
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.soniclibre.app.R
import com.soniclibre.app.domain.model.AudioEffectsState
import com.soniclibre.app.domain.model.EffectTarget
import com.soniclibre.app.domain.model.EqEngineType
import com.soniclibre.app.domain.model.GlobalSupport
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.ScopeNotice
import com.soniclibre.app.domain.model.SessionStatus
import com.soniclibre.app.domain.model.StrengthEffectState
import com.soniclibre.app.domain.model.scopeNotices
import com.soniclibre.app.ui.common.PresetNameDialog
import com.soniclibre.app.ui.common.StatusBanner
import com.soniclibre.app.ui.common.ToggleRow
import com.soniclibre.app.ui.common.gainLabel
import com.soniclibre.app.ui.common.labelRes
import com.soniclibre.app.ui.common.sessionStatusColor
import com.soniclibre.app.ui.common.messageRes
import com.soniclibre.app.ui.common.tone
import com.soniclibre.app.ui.listening.ListeningTestDialog
import com.soniclibre.app.ui.common.outputDeviceName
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
    var showListeningTest by rememberSaveable { mutableStateOf(false) }
    val lastBandEdit by viewModel.lastBandEdit.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val effects = state.effects

    val windowSize = LocalWindowSize.current
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Short windows (landscape phones, head units): size the sliders to the visible height.
        val sliderHeight = if (windowSize.isShort) {
            bandSliderHeightDp(maxHeight.value, reservedDp = SHORT_WINDOW_RESERVED_DP).dp
        } else {
            MAX_SLIDER_DP.dp
        }
        val bands: @Composable () -> Unit = {
            BandsCard(state, viewModel, showCurve = !windowSize.isShort, sliderHeight = sliderHeight)
        }
        val controls: @Composable () -> Unit = {
            ControlsCard(state, viewModel, onSaveAs = { showSaveDialog = true })
        }
        val effectsCards: @Composable () -> Unit = { EffectCards(state, viewModel) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)

            val status: @Composable () -> Unit = {
                ScopeBanners(effects, onStart = viewModel::startService, onCheck = { showListeningTest = true })
                ConnectionSummary(effects)
                OutputDeviceLine(effects)
            }

            if (windowSize.useTwoPanes) {
                // Bands on one side, everything else on the other: no switching between pages.
                // Status goes on the right so the sliders start right below the title on short
                // windows such as head units.
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(modifier = Modifier.weight(1.2f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        bands()
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        status()
                        controls()
                        effectsCards()
                    }
                }
            } else {
                status()
                controls()
                bands()
                effectsCards()
            }
        }

        SnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }

    // After a band drag, offer to undo it: a slip of the finger is easy to take back.
    lastBandEdit?.let { edit ->
        val message = bandEditMessage(edit)
        val undoLabel = stringResource(R.string.action_undo)
        LaunchedEffect(edit) {
            val result = snackbarHostState.showSnackbar(message, actionLabel = undoLabel, duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) viewModel.undoBandEdit(edit) else viewModel.dismissBandEdit(edit)
        }
    }

    if (showListeningTest) {
        ListeningTestDialog(onDismiss = { showListeningTest = false })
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

/** EQ switch and preset choice: the main controls. */
@Composable
private fun ControlsCard(state: EqualizerUiState, viewModel: EqualizerViewModel, onSaveAs: () -> Unit) {
    val effects = state.effects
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
                onSaveAs = onSaveAs,
                enabled = state.canAdjust,
            )
        }
    }
}

/** Curve and band sliders. The curve is hidden on short windows to leave room for the sliders. */
@Composable
private fun BandsCard(state: EqualizerUiState, viewModel: EqualizerViewModel, showCurve: Boolean, sliderHeight: Dp) {
    val effects = state.effects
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
                if (showCurve) {
                    EqualizerCurve(
                        levels = state.displayedLevels,
                        minLevel = effects.minLevelMillibel,
                        maxLevel = effects.maxLevelMillibel,
                        enabled = bandsEnabled,
                    )
                }
                BandSliders(
                    bands = effects.bands,
                    levels = state.displayedLevels,
                    minLevel = effects.minLevelMillibel,
                    maxLevel = effects.maxLevelMillibel,
                    enabled = bandsEnabled,
                    onLevelChange = viewModel::onBandLevelChange,
                    onLevelChangeFinished = viewModel::onBandLevelChangeFinished,
                    sliderHeight = sliderHeight,
                )
                TextButton(
                    onClick = viewModel::resetBands,
                    enabled = bandsEnabled,
                    modifier = Modifier.align(Alignment.End),
                ) { Text(stringResource(R.string.eq_reset)) }
            }
        }
    }
}

/** Advanced values, tone and balance, headphone correction, Bass Boost and Virtualizer. */
@Composable
private fun EffectCards(state: EqualizerUiState, viewModel: EqualizerViewModel) {
    val effects = state.effects
    if (effects.engine != null && effects.bands.isNotEmpty()) {
        AdvancedCard(
            effects = effects,
            controllable = state.canAdjust && effects.equalizerEnabled,
            onBandCountChange = viewModel::setBandCount,
            onPreampChange = viewModel::setPreamp,
            onLimiterChange = viewModel::setLimiterEnabled,
        )
    }
    if (effects.engine != null && effects.bands.isNotEmpty()) {
        ToneBalanceCard(
            effects = effects,
            controllable = state.canAdjust && effects.equalizerEnabled,
            onBassChange = viewModel::setBass,
            onTrebleChange = viewModel::setTreble,
            onBalanceChange = viewModel::setBalance,
            onReset = viewModel::resetToneAndBalance,
        )
    }
    // Optional: only when turned on in Settings (many people play on a speaker, no headphones).
    if (effects.engine != null && effects.correctionFeatureEnabled) HeadphoneCorrectionCard(controllable = state.canAdjust)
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

/** Title, page and card padding, labels and the reset button above and below the sliders. */
private const val SHORT_WINDOW_RESERVED_DP = 190f

/** Where the EQ applies and what is wrong, if anything (see [scopeNotices]); never overstated. */
@Composable
private fun ScopeBanners(effects: AudioEffectsState, onStart: () -> Unit, onCheck: () -> Unit) {
    scopeNotices(effects).forEach { notice ->
        val (actionRes, action) = when (notice) {
            ScopeNotice.Stopped -> R.string.action_start to onStart
            ScopeNotice.GlobalUnverified -> R.string.action_check to onCheck
            else -> null to null
        }
        StatusBanner(
            message = stringResource(notice.messageRes),
            tone = notice.tone,
            actionLabel = actionRes?.let { stringResource(it) },
            onAction = action,
        )
    }
}

/**
 * One short line saying where the equalizer is applied. Not a main feature: on the confirmed
 * global mix it only says "all audio"; with app sessions it names the connected apps and can be
 * expanded to show each app's status, so users can tell whether the app they are listening to is
 * covered. Hidden when nothing is connected or the global mix is unconfirmed (a banner says so).
 */
@Composable
private fun ConnectionSummary(effects: AudioEffectsState) {
    if (effects.effectTarget == EffectTarget.GlobalMix) {
        if (effects.globalSupport == GlobalSupport.Supported) {
            SummaryText(stringResource(R.string.summary_global), MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val sessions = effects.sessions
    if (sessions.isEmpty()) return

    var expanded by rememberSaveable { mutableStateOf(false) }
    val unknownApp = stringResource(R.string.session_unknown_app)
    val names = sessions.map { it.appLabel ?: it.packageName ?: unknownApp }
    val summary = if (names.size == 1) {
        stringResource(R.string.summary_one_app, names.first())
    } else {
        pluralStringResource(R.plurals.summary_more_apps, names.size - 1, names.first(), names.size - 1)
    }
    // Draw attention (without a banner) when some app is not actually processed.
    val hasIssue = sessions.any { it.status != SessionStatus.Active }
    val color = if (hasIssue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(if (expanded) R.string.summary_hide else R.string.summary_details),
                ) { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                summary,
                style = MaterialTheme.typography.bodyMedium,
                color = color,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(if (expanded) R.string.summary_hide else R.string.summary_details),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (expanded) {
            sessions.forEachIndexed { i, session -> SessionRow(names[i], session.status) }
        }
    }
}

/** With per-device EQ on, which output's EQ is shown, so a switch never comes as a surprise. */
@Composable
private fun OutputDeviceLine(effects: AudioEffectsState) {
    val device = effects.outputDevice ?: return
    if (!effects.outputProfilesEnabled) return
    SummaryText(stringResource(R.string.output_now, outputDeviceName(device)), MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SummaryText(text: String, color: Color) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = color,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .wrapContentHeight(Alignment.CenterVertically),
    )
}

@Composable
private fun SessionRow(name: String, status: SessionStatus) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            name,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(stringResource(status.labelRes), style = MaterialTheme.typography.labelLarge, color = sessionStatusColor(status))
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
                        // Two lines: with large fonts a single line wrapped at the space and cut
                        // off "(modified)" without any sign that text was missing.
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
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
internal fun PreampSlider(value: Int, range: IntRange, enabled: Boolean, onValueChange: (Int) -> Unit) {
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
internal fun StrengthEffectCard(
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
