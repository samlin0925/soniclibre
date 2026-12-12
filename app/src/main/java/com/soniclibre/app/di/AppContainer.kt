// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.di

import android.content.Context
import android.os.Build
import com.soniclibre.app.audio.AppLabelResolver
import com.soniclibre.app.audio.AudioEffectController
import com.soniclibre.app.data.DataStoreAudioPreferencesStore
import com.soniclibre.app.data.DataStoreServicePreferencesStore
import com.soniclibre.app.data.DataStoreEffectSettingsStore
import com.soniclibre.app.data.DataStoreOutputProfilesStore
import com.soniclibre.app.data.DataStorePresetRepository
import com.soniclibre.app.data.DataStoreSettingsRepository
import com.soniclibre.app.data.FilePresetSharer
import com.soniclibre.app.data.PresetFiles
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import com.soniclibre.app.domain.repository.AudioSessionBinder
import com.soniclibre.app.domain.repository.EffectEngineLifecycle
import com.soniclibre.app.domain.repository.PresetRepository
import com.soniclibre.app.domain.repository.PresetSharer
import com.soniclibre.app.domain.repository.ServicePreferencesStore
import com.soniclibre.app.domain.repository.TestSignalPlayer
import com.soniclibre.app.domain.repository.SettingsRepository
import com.soniclibre.app.locale.AppLocales
import com.soniclibre.app.overlay.OverlayPermission
import com.soniclibre.app.service.EqualizerServiceLauncher
import com.soniclibre.app.service.PowerSettings
import com.soniclibre.app.widget.HomeWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual dependency-injection container, created once by [com.soniclibre.app.SonicLibreApplication].
 * The audio effect engine is app-scoped (never tied to an Activity); its effects are owned by
 * [com.soniclibre.app.service.EqualizerService]. The debug test signal player exists only in
 * debug builds (see `VariantRepositories.kt` in the debug and release source sets).
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioEffectController = AudioEffectController(
        context = appContext,
        appLabel = AppLabelResolver(appContext),
        preferences = DataStoreAudioPreferencesStore(appContext),
        settingsStore = DataStoreEffectSettingsStore(appContext),
        outputProfilesStore = DataStoreOutputProfilesStore(appContext),
        deviceFingerprint = Build.FINGERPRINT,
    )

    val settingsRepository: SettingsRepository = DataStoreSettingsRepository(appContext, appScope)
    val presetRepository: PresetRepository = DataStorePresetRepository(appContext, appScope)
    val audioEffectsRepository: AudioEffectsRepository = audioEffectController
    val audioSessionBinder: AudioSessionBinder = audioEffectController
    val effectEngineLifecycle: EffectEngineLifecycle = audioEffectController
    val servicePreferences: ServicePreferencesStore = DataStoreServicePreferencesStore(appContext)
    val serviceLauncher = EqualizerServiceLauncher(appContext, servicePreferences, appScope)
    val overlayPermission = OverlayPermission(appContext)
    val powerSettings = PowerSettings(appContext)
    val presetFiles = PresetFiles(appContext)
    val presetSharer: PresetSharer = FilePresetSharer(appContext)
    val appLocales = AppLocales(appContext)
    val homeWidgetUpdater = HomeWidgetUpdater(
        context = appContext,
        effects = audioEffectsRepository,
        presets = presetRepository,
        settings = settingsRepository,
        overlayPermission = overlayPermission,
        appLocales = appLocales,
        scope = appScope,
    )
    /** Debug builds only; null in release (see `VariantRepositories.kt`). */
    val testSignalPlayer: TestSignalPlayer? = createTestSignalPlayer(appContext, audioEffectController)
}
