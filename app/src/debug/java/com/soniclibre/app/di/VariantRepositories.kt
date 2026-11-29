package com.soniclibre.app.di

import android.content.Context
import com.soniclibre.app.debug.TestSignalPlayerRepository
import com.soniclibre.app.domain.repository.AudioSessionBinder
import com.soniclibre.app.domain.repository.PlayerRepository
import kotlinx.coroutines.CoroutineScope

// Debug build: generated test signals (pink noise, tones) so the real AudioEffect engine can be
// verified by ear without a streaming app. Labeled as test signals in the UI.
internal fun createPlayerRepository(
    context: Context,
    scope: CoroutineScope,
    sessionBinder: AudioSessionBinder,
): PlayerRepository = TestSignalPlayerRepository(context, scope, sessionBinder)
