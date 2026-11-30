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
data object PlayerRoute

@Serializable
data object SettingsRoute

/** Connected apps and compatibility notes; a child of Settings. */
@Serializable
data object ConnectionInfoRoute

/** Destinations shown in the bottom navigation bar, in display order. */
enum class TopLevelDestination(
    val route: Any,
    @param:StringRes val labelRes: Int,
    @param:DrawableRes val iconRes: Int,
) {
    Equalizer(EqualizerRoute, R.string.nav_equalizer, R.drawable.ic_nav_equalizer),
    Presets(PresetsRoute, R.string.nav_presets, R.drawable.ic_nav_presets),
    Player(PlayerRoute, R.string.nav_player, R.drawable.ic_nav_player),
    Settings(SettingsRoute, R.string.nav_settings, R.drawable.ic_nav_settings),
}
