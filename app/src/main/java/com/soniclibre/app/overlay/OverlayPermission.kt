// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.overlay

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * "Display over other apps" permission. Android has no callback when the user changes it, so
 * [refresh] is called whenever the app comes back to the foreground.
 */
class OverlayPermission(private val context: Context) {

    private val _granted = MutableStateFlow(check())
    val granted: StateFlow<Boolean> = _granted.asStateFlow()

    fun refresh() {
        _granted.value = check()
    }

    /**
     * Opens the system screen for this permission. Returns false when the device has no such
     * screen (some car head units and custom ROMs), so the UI can explain instead.
     */
    fun openSettings(): Boolean {
        val packageUri = Uri.fromParts("package", context.packageName, null)
        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, packageUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    private fun check(): Boolean = Settings.canDrawOverlays(context)
}
