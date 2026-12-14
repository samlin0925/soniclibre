// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.audio

import android.media.audiofx.Equalizer
import com.soniclibre.app.domain.model.EffectSettings
import com.soniclibre.app.domain.model.EqEngineType
import com.soniclibre.app.domain.model.EqualizerCapabilities
import com.soniclibre.app.domain.model.PostEq

/**
 * Fallback engine on the legacy [Equalizer] effect (API 26-27, or when `DynamicsProcessing` is
 * unavailable). Band count, center frequencies and gain range come entirely from the device.
 * No preamp, limiter or balance. The headphone correction and the bass / treble shelves are folded
 * into the device bands (sampled at their centers, shifted by the correction preamp), which follows
 * them only roughly with few bands.
 */
internal class EqualizerEngine(private val newAudioSessionId: () -> Int) : EqEngine {
    override val type = EqEngineType.Equalizer

    private var probed = false
    private var cached: EqualizerCapabilities? = null

    override fun probe(bandCount: Int): EqualizerCapabilities? {
        if (probed) return cached
        probed = true
        // Read the band layout from a throwaway equalizer on a fresh, silent session.
        val probe = Equalizer(PRIORITY, newAudioSessionId())
        try {
            cached = readCapabilities(probe)
        } finally {
            probe.release()
        }
        return cached
    }

    override fun create(audioSessionId: Int, capabilities: EqualizerCapabilities): EqEffect =
        EqualizerEffect(Equalizer(PRIORITY, audioSessionId))

    private class EqualizerEffect(private val eq: Equalizer) : AudioEffectEqEffect(eq) {
        override val capabilities: EqualizerCapabilities = try {
            readCapabilities(eq)
        } catch (e: RuntimeException) {
            eq.release()
            throw e
        }

        /** User levels as last set; the effect holds them plus [offsets]. */
        private val levels = IntArray(capabilities.bandCount)

        /** Correction and tone per band (millibels, preamp included); null when there is none. */
        private var offsets: List<Int>? = null

        override fun applyAll(settings: EffectSettings) {
            offsets = postEqOffsets(settings.postEq)
            settings.bandLevels.forEachIndexed { band, level -> setBandLevel(band, level) }
            eq.enabled = settings.equalizerEnabled
        }

        override fun setBandLevel(index: Int, levelMillibel: Int) {
            if (index !in levels.indices) return
            levels[index] = levelMillibel
            val applied = (levelMillibel + (offsets?.get(index) ?: 0))
                .coerceIn(capabilities.minLevelMillibel, capabilities.maxLevelMillibel)
            eq.setBandLevel(index.toShort(), applied.toShort())
        }

        // Some devices round to their own step (the Xiaomi 14T Pro stores whole dB). With a
        // correction or tone the effect holds the sum, so the user's levels are shown as set.
        override fun readBandLevels(): List<Int>? = if (offsets != null) {
            null
        } else {
            (0 until capabilities.bandCount).map { eq.getBandLevel(it.toShort()).toInt() }
        }

        override fun setPostEq(postEq: PostEq) {
            offsets = postEqOffsets(postEq)
            levels.forEachIndexed { band, level -> setBandLevel(band, level) }
        }

        private fun postEqOffsets(postEq: PostEq): List<Int>? = if (postEq.isFlat) {
            null
        } else {
            postEq.levelsMillibel(capabilities.centerFrequenciesHz).map { it + postEq.preampMillibel }
        }

        // One gain for all channels only.
        override val supportsBalance = false

        override fun setBalance(balance: Int) = Unit

        override fun setPreamp(millibel: Int) = Unit

        override fun setLimiterEnabled(enabled: Boolean) = Unit
    }

    private companion object {
        const val PRIORITY = 0

        fun readCapabilities(eq: Equalizer): EqualizerCapabilities {
            val bands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            return EqualizerCapabilities(
                centerFrequenciesHz = (0 until bands).map {
                    EqualizerCapabilities.milliHertzToHertz(eq.getCenterFreq(it.toShort()))
                },
                minLevelMillibel = range[0].toInt(),
                maxLevelMillibel = range[1].toInt(),
                engine = EqEngineType.Equalizer,
            )
        }
    }
}
