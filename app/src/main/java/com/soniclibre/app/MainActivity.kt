// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app

import android.Manifest
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soniclibre.app.domain.model.ThemeMode
import com.soniclibre.app.locale.AppLocales
import com.soniclibre.app.ui.SonicLibreApp
import com.soniclibre.app.ui.equalizer.CorrectionViewModel
import com.soniclibre.app.ui.theme.SonicLibreTheme

class MainActivity : ComponentActivity() {

    private val container get() = (application as SonicLibreApplication).container

    // The result does not matter: the service works either way, and Settings explains what is
    // missing when notifications are off.
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    // Goes up each time the floating panel asks for the listening test. Not saved: after a
    // configuration change the dialog keeps its own saved visibility, and must not reopen.
    private var listeningTestRequests by mutableIntStateOf(0)

    // Activity-scoped, so the dialog in SonicLibreApp sees the same instance.
    private val correctionViewModel: CorrectionViewModel by viewModels { CorrectionViewModel.Factory }

    /** Android 8–12: apply the in-app language (Android 13+ does it itself). */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocales.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val settingsRepository = container.settingsRepository
        if (savedInstanceState == null) {
            requestNotificationPermissionIfNeeded()
            handleIntent(intent)
        }

        setContent {
            val settings by settingsRepository.settings.collectAsStateWithLifecycle()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.System -> isSystemInDarkTheme()
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }

            // Keep system bar icon colors in sync with the in-app theme, which may differ from the system one.
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { darkTheme },
                )
                onDispose { }
            }

            SonicLibreTheme(darkTheme = darkTheme, dynamicColor = settings.dynamicColor) {
                SonicLibreApp(listeningTestRequests = listeningTestRequests)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // The overlay permission may have changed in system settings while we were away.
        container.overlayPermission.refresh()
        // Opening the app is a user action, so starting the foreground service here is allowed.
        container.serviceLauncher.startIfWanted()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        when (intent?.action) {
            ACTION_CHECK_ALL_AUDIO -> listeningTestRequests++
            // An AutoEq file opened ("Open with") or shared from another app. Nothing is applied
            // until the user confirms in ImportCorrectionDialog.
            Intent.ACTION_VIEW -> intent.data?.let(::receiveCorrectionFile)
            Intent.ACTION_SEND -> {
                val stream = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                when {
                    stream != null -> receiveCorrectionFile(stream)
                    text != null -> correctionViewModel.receiveText(text)
                }
            }
        }
    }

    /** Only content URIs: a file:// URI from another app could point into this app's own storage. */
    private fun receiveCorrectionFile(uri: Uri) {
        if (uri.scheme == ContentResolver.SCHEME_CONTENT) correctionViewModel.receive(uri)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val permission = Manifest.permission.POST_NOTIFICATIONS
        if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(permission)
        }
    }

    companion object {
        private const val ACTION_CHECK_ALL_AUDIO = "com.soniclibre.app.action.CHECK_ALL_AUDIO"

        // Default scrims used by enableEdgeToEdge for 3-button navigation.
        private val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        private val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)

        /** Opens the app with the all-audio listening test shown; usable from a non-activity context. */
        fun checkAllAudioIntent(context: Context): Intent =
            Intent(context, MainActivity::class.java)
                .setAction(ACTION_CHECK_ALL_AUDIO)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}
