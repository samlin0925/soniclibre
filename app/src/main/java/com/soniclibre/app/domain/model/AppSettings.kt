// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

enum class ThemeMode { System, Light, Dark }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    /** Wallpaper-based colors on Android 12+. Off by default to keep the brand palette. */
    val dynamicColor: Boolean = false,
    /** Show the floating panel over other apps while the service runs (needs the overlay permission). */
    val floatingPanelEnabled: Boolean = false,
    /** Where the floating button was last left; null until the user moves it. */
    val floatingButtonPosition: FloatingButtonPosition? = null,
    /**
     * Developer tools in release builds, toggled by tapping the version in About seven times.
     * Debug builds always show them.
     */
    val developerToolsEnabled: Boolean = false,
)

/**
 * Floating button position, independent of the screen size: the side it snapped to and its
 * vertical position as a fraction (0 = top, 1 = bottom), so it stays sensible after rotation.
 */
data class FloatingButtonPosition(val onRight: Boolean, val yFraction: Float)
