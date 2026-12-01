// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.debug

import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Debug-only waveforms used to hear equalizer changes. */
sealed interface Waveform {
    /** Pink noise has equal energy per octave, so every EQ band is clearly audible. */
    data object PinkNoise : Waveform

    data class Tone(val frequencyHz: Double) : Waveform
}

/**
 * Generates 16-bit mono PCM. Levels stay well below full scale (about -20 dBFS) so EQ boosts of
 * +15 dB still have headroom and do not clip.
 */
class TestSignalGenerator(private val sampleRate: Int, private val random: Random = Random.Default) {
    // Paul Kellet's economy pink-noise filter state.
    private var b0 = 0.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var phase = 0.0

    fun fill(buffer: ShortArray, signal: Waveform) {
        when (signal) {
            Waveform.PinkNoise -> for (i in buffer.indices) {
                val white = random.nextDouble(-1.0, 1.0)
                b0 = 0.99765 * b0 + white * 0.0990460
                b1 = 0.96300 * b1 + white * 0.2965164
                b2 = 0.57000 * b2 + white * 1.0526913
                val pink = b0 + b1 + b2 + white * 0.1848
                buffer[i] = toPcm(pink * PINK_GAIN)
            }
            is Waveform.Tone -> {
                val step = 2 * PI * signal.frequencyHz / sampleRate
                for (i in buffer.indices) {
                    buffer[i] = toPcm(sin(phase) * TONE_GAIN)
                    phase += step
                    if (phase > 2 * PI) phase -= 2 * PI
                }
            }
        }
    }

    private fun toPcm(sample: Double): Short = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()

    private companion object {
        const val PINK_GAIN = 0.05
        const val TONE_GAIN = 0.1
    }
}
