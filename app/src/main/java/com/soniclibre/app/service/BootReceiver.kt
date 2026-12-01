// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.soniclibre.app.BuildConfig
import com.soniclibre.app.SonicLibreApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Starts the equalizer after the device boots, when the user turned that on (Settings) and did
 * not stop the equalizer. Important for head units, which boot every time the car starts.
 *
 * `BOOT_COMPLETED` arrives after the first unlock (devices without a lock screen get it right
 * away). It is one of the broadcasts allowed to start a foreground service from the background,
 * and the `specialUse` type is not among the types Android 15 forbids starting from it. Some
 * vendors (for example Xiaomi "Autostart") still drop it unless the user allows auto-start.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val container = (context.applicationContext as SonicLibreApplication).container
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                val started = container.serviceLauncher.startOnBootIfWanted()
                if (BuildConfig.DEBUG) Log.d(TAG, "Boot completed; equalizer started: $started")
            } catch (e: RuntimeException) {
                Log.w(TAG, "Starting after boot failed", e)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "SonicLibre"
    }
}
