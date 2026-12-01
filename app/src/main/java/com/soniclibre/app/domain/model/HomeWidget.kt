// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

/** The selected preset as the home widget names it; display names of built-ins come from resources. */
sealed interface PresetLabel {
    data object None : PresetLabel

    data class BuiltIn(val preset: BuiltInPreset) : PresetLabel

    data class Custom(val name: String) : PresetLabel
}

/**
 * Everything the home widget shows and the targets of its buttons. Compared to skip redundant
 * widget updates, so it holds no band levels: dragging a slider does not redraw the widget.
 */
data class HomeWidgetState(
    /** False when the device provides no equalizer; the controls then only open the app. */
    val supported: Boolean,
    val serviceRunning: Boolean,
    val equalizerEnabled: Boolean,
    val preset: PresetLabel,
    /** True when the bands were changed by hand after selecting [preset]. */
    val presetModified: Boolean,
    /** Preset IDs for the previous / next buttons; null when there is no preset to switch to. */
    val previousPresetId: String?,
    val nextPresetId: String?,
    val scope: EffectScope,
    /** Null when the floating panel cannot be offered (no overlay permission); then the button opens the app. */
    val floatingPanelShown: Boolean?,
)

fun homeWidgetState(
    effects: AudioEffectsState,
    presets: List<Preset>,
    floatingPanelEnabled: Boolean,
    overlayGranted: Boolean,
): HomeWidgetState {
    val selected = presets.firstOrNull { it.id == effects.selectedPresetId }
    val (previous, next) = PresetCycle.neighbors(presets, effects.selectedPresetId)
    return HomeWidgetState(
        supported = effects.status != EffectStatus.Unsupported,
        serviceRunning = effects.serviceRunning,
        equalizerEnabled = effects.equalizerEnabled,
        preset = when (selected) {
            null -> PresetLabel.None
            is Preset.BuiltIn -> PresetLabel.BuiltIn(selected.preset)
            is Preset.Custom -> PresetLabel.Custom(selected.name)
        },
        presetModified = selected != null && effects.isModified,
        previousPresetId = previous?.id,
        nextPresetId = next?.id,
        scope = effects.effectScope(),
        floatingPanelShown = if (overlayGranted) effects.serviceRunning && floatingPanelEnabled else null,
    )
}

/** Previous / next preset in list order, wrapping around at both ends. */
object PresetCycle {
    /**
     * Returns (previous, next) of [selectedId] in [presets]. With no (or an unknown) selection,
     * next is the first preset and previous the last. Both are null when [presets] is empty.
     */
    fun neighbors(presets: List<Preset>, selectedId: String?): Pair<Preset?, Preset?> {
        if (presets.isEmpty()) return null to null
        val index = presets.indexOfFirst { it.id == selectedId }
        if (index < 0) return presets.last() to presets.first()
        return presets[(index - 1 + presets.size) % presets.size] to presets[(index + 1) % presets.size]
    }
}
