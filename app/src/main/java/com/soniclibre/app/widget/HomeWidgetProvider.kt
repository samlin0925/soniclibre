// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import com.soniclibre.app.SonicLibreApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Home widget entry points. The widget owns nothing: the system asks for a redraw after it is
 * placed, after a reboot or app update, and on resize; all other updates come from
 * [HomeWidgetUpdater] when the state changes. Two providers so launchers list both sizes.
 */
abstract class HomeWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        refresh(context, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        refresh(context, intArrayOf(appWidgetId))
    }

    private fun refresh(context: Context, appWidgetIds: IntArray) {
        val updater = (context.applicationContext as SonicLibreApplication).container.homeWidgetUpdater
        // Keep the process alive until the restored state is drawn.
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
            try {
                updater.refresh(this@HomeWidgetProvider.javaClass, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }
}

/** 2×1: power button, preset name and where the EQ applies. */
class SmallHomeWidgetProvider : HomeWidgetProvider()

/** 4×2: adds previous / next preset and the floating panel (or open app) button. */
class MediumHomeWidgetProvider : HomeWidgetProvider()
