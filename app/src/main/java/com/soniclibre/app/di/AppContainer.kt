package com.soniclibre.app.di

import android.content.Context
import android.os.Build
import com.soniclibre.app.audio.AppLabelResolver
import com.soniclibre.app.audio.AudioEffectController
import com.soniclibre.app.data.DataStoreAudioPreferencesStore
import com.soniclibre.app.data.DataStoreServicePreferencesStore
import com.soniclibre.app.data.InMemoryPresetRepository
import com.soniclibre.app.data.InMemorySettingsRepository
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import com.soniclibre.app.domain.repository.AudioSessionBinder
import com.soniclibre.app.domain.repository.EffectEngineLifecycle
import com.soniclibre.app.domain.repository.PlayerRepository
import com.soniclibre.app.domain.repository.PresetRepository
import com.soniclibre.app.domain.repository.ServicePreferencesStore
import com.soniclibre.app.domain.repository.SettingsRepository
import com.soniclibre.app.overlay.OverlayPermission
import com.soniclibre.app.service.EqualizerServiceLauncher
import com.soniclibre.app.service.PowerSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual dependency-injection container, created once by [com.soniclibre.app.SonicLibreApplication].
 * The audio effect engine is app-scoped (never tied to an Activity); its effects are owned by
 * [com.soniclibre.app.service.EqualizerService]. The player implementation depends on the build
 * type (see `VariantRepositories.kt` in the debug and release source sets).
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioEffectController = AudioEffectController(
        context = appContext,
        appLabel = AppLabelResolver(appContext),
        preferences = DataStoreAudioPreferencesStore(appContext),
        deviceFingerprint = Build.FINGERPRINT,
    )

    val settingsRepository: SettingsRepository = InMemorySettingsRepository()
    val presetRepository: PresetRepository = InMemoryPresetRepository()
    val audioEffectsRepository: AudioEffectsRepository = audioEffectController
    val audioSessionBinder: AudioSessionBinder = audioEffectController
    val effectEngineLifecycle: EffectEngineLifecycle = audioEffectController
    val servicePreferences: ServicePreferencesStore = DataStoreServicePreferencesStore(appContext)
    val serviceLauncher = EqualizerServiceLauncher(appContext, servicePreferences, appScope)
    val overlayPermission = OverlayPermission(appContext)
    val powerSettings = PowerSettings(appContext)
    val playerRepository: PlayerRepository = createPlayerRepository(appContext, appScope, audioEffectController)
}
