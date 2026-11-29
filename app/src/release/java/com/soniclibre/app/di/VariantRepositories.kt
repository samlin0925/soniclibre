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

// Release build: no debug tools. The session broadcast receiver is registered by the
// foreground service (phase 5).
@Suppress("UNUSED_PARAMETER")
internal fun installDebugTools(context: Context, sessionBinder: AudioSessionBinder) = Unit
