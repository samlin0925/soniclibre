// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.di

import android.content.Context
import com.soniclibre.app.debug.AudioTrackTestSignalPlayer
import com.soniclibre.app.domain.repository.AudioSessionBinder
import com.soniclibre.app.domain.repository.TestSignalPlayer

// Debug build: generated test signals (pink noise, tones) so the real AudioEffect engine can be
// verified by ear without a streaming app. Offered under Settings > Developer tools.
internal fun createTestSignalPlayer(context: Context, sessionBinder: AudioSessionBinder): TestSignalPlayer? =
    AudioTrackTestSignalPlayer(context, sessionBinder)
