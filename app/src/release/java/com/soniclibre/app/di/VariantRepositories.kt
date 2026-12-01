// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.di

import android.content.Context
import com.soniclibre.app.domain.repository.AudioSessionBinder
import com.soniclibre.app.domain.repository.TestSignalPlayer

// Release build: no test signals.
@Suppress("UNUSED_PARAMETER")
internal fun createTestSignalPlayer(context: Context, sessionBinder: AudioSessionBinder): TestSignalPlayer? = null
