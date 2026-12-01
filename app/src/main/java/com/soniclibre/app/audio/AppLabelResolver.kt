// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.audio

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/**
 * Resolves a package name to its user-visible app name, or null when the app cannot be seen.
 *
 * On Android 11+ other apps are only visible through the manifest `<queries>` (apps with a
 * launcher icon); for anything else this returns null and the UI shows the package name instead.
 */
class AppLabelResolver(context: Context) : (String) -> String? {
    private val packageManager = context.packageManager

    override fun invoke(packageName: String): String? = try {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getApplicationInfo(packageName, 0)
        }
        packageManager.getApplicationLabel(info).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }
}
