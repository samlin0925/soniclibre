// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.audio

import android.media.audiofx.DynamicsProcessing
import android.os.Build
import androidx.annotation.RequiresApi
import com.soniclibre.app.domain.model.DynamicsProcessingLayout
import com.soniclibre.app.domain.model.EffectSettings
import com.soniclibre.app.domain.model.EqEngineType
import com.soniclibre.app.domain.model.EqualizerCapabilities

/**
 * Main engine on [DynamicsProcessing] (API 28+). Uses only the Pre-EQ stage as a graphic EQ plus
 * the limiter; MBC and Post-EQ are not used. Bands and gain range are app-defined
 * ([DynamicsProcessingLayout]), so the band count is chosen by the user, not the device.
 *
 * The band count is fixed when the effect is created, so changing it means creating a new effect.
 */
@RequiresApi(Build.VERSION_CODES.P)
internal class DynamicsProcessingEngine(private val newAudioSessionId: () -> Int) : EqEngine {
    override val type = EqEngineType.DynamicsProcessing

    private var verified: Boolean? = null

    override fun probe(bandCount: Int): EqualizerCapabilities? {
        val capabilities = DynamicsProcessingLayout.capabilities(bandCount)
        if (verified == null) {
            // Being listed by queryEffects() does not guarantee creation works; try once.
            verified = false
            create(newAudioSessionId(), capabilities).release()
            verified = true
        }
        return capabilities.takeIf { verified == true }
    }

    override fun create(audioSessionId: Int, capabilities: EqualizerCapabilities): EqEffect {
        val bandCount = capabilities.bandCount
        val cutoffs = DynamicsProcessingLayout.cutoffFrequencies(capabilities.centerFrequenciesHz)
        val preEq = DynamicsProcessing.Eq(true, true, bandCount).apply {
            cutoffs.forEachIndexed { i, cutoff -> setBand(i, DynamicsProcessing.EqBand(true, cutoff, 0f)) }
        }
        val config = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            CHANNEL_COUNT,
            true, // preEqInUse
            bandCount,
            false, // mbcInUse
            0,
            false, // postEqInUse
            0,
            true, // limiterInUse
        )
            .setPreEqAllChannelsTo(preEq)
            .setLimiterAllChannelsTo(limiter(enabled = true))
            .setInputGainAllChannelsTo(0f)
            .build()
        return DynamicsProcessingEffect(DynamicsProcessing(PRIORITY, audioSessionId, config), capabilities, cutoffs)
    }

    private class DynamicsProcessingEffect(
        private val dp: DynamicsProcessing,
        override val capabilities: EqualizerCapabilities,
        private val cutoffs: List<Float>,
    ) : AudioEffectEqEffect(dp) {

        override fun applyAll(settings: EffectSettings) {
            settings.bandLevels.forEachIndexed { band, level -> setBandLevel(band, level) }
            setPreamp(settings.preampMillibel)
            setLimiterEnabled(settings.limiterEnabled)
            dp.enabled = settings.equalizerEnabled
        }

        override fun setBandLevel(index: Int, levelMillibel: Int) {
            dp.setPreEqBandAllChannelsTo(index, DynamicsProcessing.EqBand(true, cutoffs[index], levelMillibel / 100f))
        }

        override fun setPreamp(millibel: Int) {
            dp.setInputGainAllChannelsTo(millibel / 100f)
        }

        override fun setLimiterEnabled(enabled: Boolean) {
            dp.setLimiterAllChannelsTo(limiter(enabled))
        }
    }

    private companion object {
        const val PRIORITY = 0

        // Stereo config; the platform adapts the configuration to the session's real channel count.
        const val CHANNEL_COUNT = 2

        // Brick-wall style limiter just below full scale: catches peaks caused by band boosts or
        // preamp without audibly compressing normal material.
        const val LIMITER_ATTACK_MS = 1f
        const val LIMITER_RELEASE_MS = 60f
        const val LIMITER_RATIO = 10f
        const val LIMITER_THRESHOLD_DB = -1f
        const val LIMITER_POST_GAIN_DB = 0f

        fun limiter(enabled: Boolean) = DynamicsProcessing.Limiter(
            true, // inUse
            enabled,
            0, // linkGroup
            LIMITER_ATTACK_MS,
            LIMITER_RELEASE_MS,
            LIMITER_RATIO,
            LIMITER_THRESHOLD_DB,
            LIMITER_POST_GAIN_DB,
        )
    }
}
