package com.soniclibre.app

import android.app.Application
import com.soniclibre.app.di.AppContainer

class SonicLibreApplication : Application() {
    /** App-wide dependencies (manual DI). */
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        // Home widgets follow state changes for as long as the process lives.
        container.homeWidgetUpdater.start()
    }
}
