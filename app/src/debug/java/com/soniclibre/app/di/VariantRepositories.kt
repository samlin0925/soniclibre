package com.soniclibre.app.di

import com.soniclibre.app.data.preview.PreviewAudioEffectsRepository
import com.soniclibre.app.data.preview.PreviewPlayerRepository
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import com.soniclibre.app.domain.repository.PlayerRepository
import kotlinx.coroutines.CoroutineScope

// Debug build: simulated data so screens can be developed before the audio engine exists.
// The UI labels this data as preview; it is never applied to real audio.
internal fun createAudioEffectsRepository(): AudioEffectsRepository = PreviewAudioEffectsRepository()

internal fun createPlayerRepository(scope: CoroutineScope): PlayerRepository = PreviewPlayerRepository(scope)
