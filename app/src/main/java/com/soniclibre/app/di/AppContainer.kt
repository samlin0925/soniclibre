package com.soniclibre.app.di

import com.soniclibre.app.data.InMemoryPresetRepository
import com.soniclibre.app.data.InMemorySettingsRepository
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import com.soniclibre.app.domain.repository.PlayerRepository
import com.soniclibre.app.domain.repository.PresetRepository
import com.soniclibre.app.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual dependency-injection container, created once by [com.soniclibre.app.SonicLibreApplication].
 * Audio and player implementations depend on the build type (see `VariantRepositories.kt`
 * in the debug and release source sets), so debug preview data can never ship in a release build.
 */
class AppContainer {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val settingsRepository: SettingsRepository = InMemorySettingsRepository()
    val presetRepository: PresetRepository = InMemoryPresetRepository()
    val audioEffectsRepository: AudioEffectsRepository = createAudioEffectsRepository()
    val playerRepository: PlayerRepository = createPlayerRepository(appScope)
}
