package com.soniclibre.app.di

import android.content.Context
import com.soniclibre.app.data.IdlePlayerRepository
import com.soniclibre.app.domain.repository.AudioSessionBinder
import com.soniclibre.app.domain.repository.PlayerRepository
import kotlinx.coroutines.CoroutineScope

// Release build: no test signals. The player screen is removed in phase 6.
@Suppress("UNUSED_PARAMETER")
internal fun createPlayerRepository(
    context: Context,
    scope: CoroutineScope,
    sessionBinder: AudioSessionBinder,
): PlayerRepository = IdlePlayerRepository()
