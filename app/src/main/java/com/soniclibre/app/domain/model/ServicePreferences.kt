// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

/** Background service choices kept across restarts. */
data class ServicePreferences(
    /** The user wants the equalizer running; false after they stop it (switch or notification). */
    val runInBackground: Boolean = true,
    /** Start the service when the device finishes booting. Off by default. */
    val startOnBoot: Boolean = false,
) {
    /** Boot start needs both: the option on, and the user not having stopped the equalizer. */
    val shouldStartOnBoot: Boolean get() = startOnBoot && runInBackground
}
