// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.soniclibre.app.R
import kotlinx.serialization.Serializable

@Serializable
data object EqualizerRoute

@Serializable
data object PresetsRoute

@Serializable
data object SettingsRoute

/** Connected apps and compatibility notes; a child of Settings. */
@Serializable
data object ConnectionInfoRoute

/** Version, author, contact and license; a child of Settings. */
@Serializable
data object AboutRoute

/** Destinations shown in the bottom navigation bar, in display order. */
enum class TopLevelDestination(
    val route: Any,
    @param:StringRes val labelRes: Int,
    @param:DrawableRes val iconRes: Int,
) {
    Equalizer(EqualizerRoute, R.string.nav_equalizer, R.drawable.ic_nav_equalizer),
    Presets(PresetsRoute, R.string.nav_presets, R.drawable.ic_nav_presets),
    Settings(SettingsRoute, R.string.nav_settings, R.drawable.ic_nav_settings),
}
