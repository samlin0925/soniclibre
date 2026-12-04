// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.common

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import com.soniclibre.app.R
import com.soniclibre.app.domain.model.BuiltInPreset
import com.soniclibre.app.domain.model.OutputDevice
import com.soniclibre.app.domain.model.OutputKind
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.ui.format.AudioFormat
import java.util.Locale

/** The current UI locale, read observably so labels update when the locale changes. */
@Composable
@ReadOnlyComposable
fun currentLocale(): Locale = LocalLocale.current.platformLocale

@Composable
@ReadOnlyComposable
fun frequencyLabel(hz: Int): String {
    val formatted = AudioFormat.frequency(hz, currentLocale())
    return stringResource(if (formatted.isKilohertz) R.string.unit_khz else R.string.unit_hz, formatted.value)
}

@Composable
@ReadOnlyComposable
fun gainLabel(millibel: Int): String = stringResource(R.string.unit_db, AudioFormat.gainDb(millibel, currentLocale()))

@Composable
@ReadOnlyComposable
fun presetName(preset: Preset): String = when (preset) {
    is Preset.BuiltIn -> stringResource(preset.preset.labelRes)
    is Preset.Custom -> preset.name
}

@get:StringRes
val BuiltInPreset.labelRes: Int
    get() = when (this) {
        BuiltInPreset.Flat -> R.string.preset_flat
        BuiltInPreset.Normal -> R.string.preset_normal
        BuiltInPreset.BassBoost -> R.string.preset_bass_boost
        BuiltInPreset.TrebleBoost -> R.string.preset_treble_boost
        BuiltInPreset.Vocal -> R.string.preset_vocal
        BuiltInPreset.Rock -> R.string.preset_rock
        BuiltInPreset.Pop -> R.string.preset_pop
        BuiltInPreset.Classical -> R.string.preset_classical
        BuiltInPreset.Jazz -> R.string.preset_jazz
        BuiltInPreset.Dance -> R.string.preset_dance
        BuiltInPreset.Acoustic -> R.string.preset_acoustic
        BuiltInPreset.Podcast -> R.string.preset_podcast
    }

/** The output's product name when it has one, otherwise its kind. */
@Composable
@ReadOnlyComposable
fun outputDeviceName(device: OutputDevice): String = device.displayName ?: stringResource(
    when (device.kind) {
        OutputKind.Speaker -> R.string.output_speaker
        OutputKind.Wired -> R.string.output_wired
        OutputKind.Usb -> R.string.output_usb
        OutputKind.Bluetooth -> R.string.output_bluetooth
        OutputKind.Hdmi -> R.string.output_hdmi
    },
)
