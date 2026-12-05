// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.locale

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Handler
import android.os.LocaleList
import android.os.Looper
import androidx.annotation.RequiresApi
import androidx.core.content.edit
import com.soniclibre.app.domain.model.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The per-app language, without AndroidX AppCompat.
 *
 * - Android 13+: the platform per-app language ([LocaleManager]). The system stores it, offers it
 *   in system settings (`locales_config.xml`), applies it to every context of the app and
 *   recreates activities.
 * - Android 8–12: the choice is kept in SharedPreferences (read synchronously, before any UI is
 *   created) and applied by [wrap]: activities and the service wrap their base context, and the
 *   notification and home widget wrap theirs on every redraw. The caller recreates the activity.
 *
 * [changes] ticks whenever the effective language may have changed (app choice or system
 * language), so views outside activities (notification, home widget) redraw their text.
 */
class AppLocales(private val context: Context) {

    private val _selected = MutableStateFlow(read())

    /** Null when following the system language. */
    val selected: StateFlow<AppLanguage?> = _selected.asStateFlow()

    private val _changes = MutableStateFlow(0)
    val changes: StateFlow<Int> = _changes.asStateFlow()

    fun select(language: AppLanguage?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setPlatformLocales(language)
        } else {
            // apply() updates the in-memory value at once, so the recreated activity reads it.
            prefs(context).edit { putString(KEY_LANGUAGE, language?.tag) }
        }
        _selected.value = language
        _changes.update { it + 1 }
    }

    private var lastLocales: LocaleList = context.resources.configuration.locales
    private val mainHandler = Handler(Looper.getMainLooper())

    /**
     * From Application.onConfigurationChanged: ticks only when the locales changed (the system
     * language, or the per-app language on Android 13+), not on rotation or theme changes.
     */
    fun onConfigurationChanged(newConfig: Configuration) {
        if (newConfig.locales == lastLocales) return
        lastLocales = newConfig.locales
        refreshSelected()
        // On Android 13+ LocaleManager can still report the previous language while this
        // callback runs, so read it again once the callback has returned.
        mainHandler.post(::refreshSelected)
        _changes.update { it + 1 }
    }

    /** Re-reads the stored choice, which system settings can change behind the app's back. */
    fun refreshSelected() {
        _selected.value = read()
    }

    private fun read(): AppLanguage? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val locales = context.getSystemService(LocaleManager::class.java).applicationLocales
        if (locales.isEmpty) null else AppLanguage.fromTag(locales[0].toLanguageTag())
    } else {
        AppLanguage.fromTag(prefs(context).getString(KEY_LANGUAGE, null))
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun setPlatformLocales(language: AppLanguage?) {
        context.getSystemService(LocaleManager::class.java).applicationLocales =
            language?.let { LocaleList.forLanguageTags(it.tag) } ?: LocaleList.getEmptyLocaleList()
    }

    companion object {
        private const val PREFS = "app_locale"
        private const val KEY_LANGUAGE = "language"

        /**
         * [base] with the chosen language applied on Android 8–12; unchanged on Android 13+
         * (the system already did it) or when following the system language.
         */
        fun wrap(base: Context): Context {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
            val tag = prefs(base).getString(KEY_LANGUAGE, null) ?: return base
            val config = Configuration(base.resources.configuration)
            config.setLocales(LocaleList.forLanguageTags(tag))
            return base.createConfigurationContext(config)
        }

        // Device-protected storage is not needed: nothing is shown before the first unlock.
        private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }
}
