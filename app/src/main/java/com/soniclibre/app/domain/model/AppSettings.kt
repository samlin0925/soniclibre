package com.soniclibre.app.domain.model

enum class ThemeMode { System, Light, Dark }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    /** Wallpaper-based colors on Android 12+. Off by default to keep the brand palette. */
    val dynamicColor: Boolean = false,
    /** Show the floating panel over other apps while the service runs (needs the overlay permission). */
    val floatingPanelEnabled: Boolean = false,
)
