// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app

import android.app.Application
import android.content.res.Configuration
import com.soniclibre.app.di.AppContainer

class SonicLibreApplication : Application() {
    /** App-wide dependencies (manual DI). */
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        // Home widgets follow state changes for as long as the process lives.
        container.homeWidgetUpdater.start()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        container.appLocales.onConfigurationChanged(newConfig)
    }
}
