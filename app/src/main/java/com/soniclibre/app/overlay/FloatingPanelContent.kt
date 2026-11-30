package com.soniclibre.app.overlay

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.soniclibre.app.R
import com.soniclibre.app.SonicLibreApplication
import com.soniclibre.app.domain.model.EffectStatus
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.ThemeMode
import com.soniclibre.app.ui.common.ToggleRow
import com.soniclibre.app.ui.common.presetName
import com.soniclibre.app.ui.equalizer.BandSliders
import com.soniclibre.app.ui.equalizer.EqualizerViewModel
import com.soniclibre.app.ui.equalizer.PreampSlider
import com.soniclibre.app.ui.equalizer.StrengthEffectCard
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
    onHide: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (dx: Float, dy: Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val viewModel: EqualizerViewModel = viewModel(factory = EqualizerViewModel.Factory)

    OverlayTheme {
        if (expanded) {
            val maxHeight = with(LocalDensity.current) { (screenHeightPx * 0.85f).toDp() }
            QuickPanel(viewModel = viewModel, maxHeight = maxHeight, onCollapse = onCollapse, onHide = onHide)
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
    val on = state.effects.equalizerEnabled && state.effects.status == EffectStatus.Active
    val description = stringResource(if (on) R.string.overlay_button_on else R.string.overlay_button_off)
    Surface(
        shape = CircleShape,
        color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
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
private fun QuickPanel(viewModel: EqualizerViewModel, maxHeight: Dp, onCollapse: () -> Unit, onHide: () -> Unit) {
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
            statusMessage(effects.status, effects.compatibilityMode)?.let { message ->
                // "Not connected" is a hint, not an error: changes here do nothing until an app connects.
                val color = if (effects.status == EffectStatus.NotConnected) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.error
                }
                Text(message, style = MaterialTheme.typography.bodyMedium, color = color)
            }
            ToggleRow(
                title = stringResource(R.string.eq_enable),
                checked = effects.equalizerEnabled,
                onCheckedChange = viewModel::setEqualizerEnabled,
                enabled = state.canAdjust,
            )
            val controllable = state.canAdjust && effects.equalizerEnabled

            // Quick panel: pick a built-in preset. Custom presets join once their curves are stored (phase 7).
            BuiltInPresetChips(
                presets = state.presets.filterIsInstance<Preset.BuiltIn>(),
                selectedId = effects.selectedPresetId.takeUnless { effects.isModified },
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
                TextButton(
                    onClick = viewModel::resetBands,
                    enabled = controllable,
                    modifier = Modifier.align(Alignment.End),
                ) { Text(stringResource(R.string.eq_reset)) }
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

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onHide) { Text(stringResource(R.string.overlay_hide)) }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { advanced = !advanced }) {
                    Text(stringResource(if (advanced) R.string.overlay_less else R.string.overlay_advanced))
                }
            }
        }
    }
}

/** Built-in presets as horizontally scrolling chips; none is selected after manual changes. */
@Composable
private fun BuiltInPresetChips(
    presets: List<Preset.BuiltIn>,
    selectedId: String?,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.presets_built_in),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            presets.forEach { preset ->
                FilterChip(
                    selected = preset.id == selectedId,
                    onClick = { onSelect(preset.id) },
                    label = { Text(presetName(preset)) },
                    enabled = enabled,
                )
            }
        }
    }
}

/** Problems, and the "not connected" hint so changes do not seem to be ignored. */
@Composable
private fun statusMessage(status: EffectStatus, compatibilityMode: Boolean): String? = when (status) {
    EffectStatus.Unsupported -> stringResource(R.string.status_unsupported)
    EffectStatus.Error -> stringResource(if (compatibilityMode) R.string.status_compat_error else R.string.status_error)
    EffectStatus.NoControl ->
        stringResource(if (compatibilityMode) R.string.status_compat_no_control else R.string.status_no_control)
    EffectStatus.NotConnected -> stringResource(R.string.status_not_connected)
    EffectStatus.Active, EffectStatus.Stopped -> null
}
