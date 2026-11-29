package com.soniclibre.app.di

import com.soniclibre.app.data.DisconnectedAudioEffectsRepository
import com.soniclibre.app.data.IdlePlayerRepository
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import com.soniclibre.app.domain.repository.PlayerRepository
import kotlinx.coroutines.CoroutineScope

// Release build: never uses preview data.
internal fun createAudioEffectsRepository(): AudioEffectsRepository = DisconnectedAudioEffectsRepository()

@Suppress("UNUSED_PARAMETER")
internal fun createPlayerRepository(scope: CoroutineScope): PlayerRepository = IdlePlayerRepository()
