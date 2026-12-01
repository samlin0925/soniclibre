// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.service

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import com.soniclibre.app.domain.model.VendorAutostart

/**
 * Battery optimization status and the system / vendor screens where the user lets SonicLibre keep
 * running. SonicLibre only opens those screens; it never asks Android to exempt it directly
 * (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` has store policy restrictions).
 */
class PowerSettings(private val context: Context) {

    private val powerManager = context.getSystemService(PowerManager::class.java)

    /** True when Android does not apply battery optimization (Doze / app standby) to SonicLibre. */
    fun isIgnoringBatteryOptimizations(): Boolean =
        runCatching { powerManager.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(false)

    /** True when this device's vendor is known to have an auto-start screen. */
    val hasVendorAutostart: Boolean get() = VendorAutostart.candidatesFor(Build.MANUFACTURER).isNotEmpty()

    /**
     * Opens the system list where battery optimization is turned off per app, or the app details
     * screen when the device has no such list. Returns false when neither exists.
     */
    fun openBatteryOptimizationSettings(): Boolean =
        open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) || openAppDetails()

    /**
     * Opens the vendor auto-start screen (trying each known location), or the app details screen,
     * where most vendors put the same switches. Returns false when nothing could be opened.
     */
    fun openAutostartSettings(): Boolean =
        VendorAutostart.candidatesFor(Build.MANUFACTURER).any { candidate ->
            open(Intent().setComponent(ComponentName(candidate.packageName, candidate.className)))
        } || openAppDetails()

    private fun openAppDetails(): Boolean = open(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
    )

    private fun open(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        // Vendor screens can be present but not exported to other apps.
        Log.w(TAG, "Not allowed to open ${intent.component ?: intent.action}", e)
        false
    }

    private companion object {
        const val TAG = "SonicLibre"
    }
}
