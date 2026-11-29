package com.soniclibre.app

import android.app.Application
import com.soniclibre.app.di.AppContainer

class SonicLibreApplication : Application() {
    /** App-wide dependencies (manual DI). */
    val container: AppContainer by lazy { AppContainer(this) }
}
