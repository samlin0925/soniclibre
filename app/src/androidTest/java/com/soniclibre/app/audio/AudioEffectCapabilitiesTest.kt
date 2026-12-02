// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.audio

import android.content.Context
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.os.Build
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.soniclibre.app.domain.model.DynamicsProcessingLayout
import com.soniclibre.app.domain.model.EffectSettings
import com.soniclibre.app.domain.model.EqEngineType
import com.soniclibre.app.domain.model.EqualizerCapabilities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Capability queries against the device's real AudioEffect implementation. Every effect is
 * created on a fresh, silent audio session and released at the end, so nothing the user hears
 * changes. Effects the device does not list are skipped (assumption), not failed: support differs
 * between devices. What the device reports is logged under [TAG] for the test report.
 */
@RunWith(AndroidJUnit4::class)
class AudioEffectCapabilitiesTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val newSession = { audioManager.generateAudioSessionId() }
    private val descriptors: Array<AudioEffect.Descriptor> = AudioEffect.queryEffects() ?: emptyArray()

    private fun listed(type: UUID) = descriptors.any { it.type == type }

    @Test
    fun queryEffects_listsAnEqualizerEngine() {
        val equalizer = listed(AudioEffect.EFFECT_TYPE_EQUALIZER)
        val dynamics = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            listed(AudioEffect.EFFECT_TYPE_DYNAMICS_PROCESSING)
        Log.i(
            TAG,
            "Device ${Build.MANUFACTURER} ${Build.MODEL}, API ${Build.VERSION.SDK_INT}: " +
                "Equalizer=$equalizer DynamicsProcessing=$dynamics " +
                "BassBoost=${listed(AudioEffect.EFFECT_TYPE_BASS_BOOST)} " +
                "Virtualizer=${listed(AudioEffect.EFFECT_TYPE_VIRTUALIZER)}",
        )
        assertTrue("No equalizer effect listed by queryEffects()", equalizer || dynamics)
    }

    @Test
    fun equalizerEngine_reportsAUsableLayout() {
        assumeTrue(listed(AudioEffect.EFFECT_TYPE_EQUALIZER))
        val engine = EqualizerEngine(newSession)

        val caps = engine.probe(bandCount = 10)
        assertNotNull(caps)
        caps!!
        Log.i(TAG, "Equalizer: ${caps.bandCount} bands ${caps.centerFrequenciesHz} Hz, " +
            "${caps.minLevelMillibel}..${caps.maxLevelMillibel} mB")

        assertEquals(EqEngineType.Equalizer, caps.engine)
        assertTrue("No bands", caps.bandCount > 0)
        assertTrue("Center frequencies not increasing", caps.centerFrequenciesHz.zipWithNext().all { (a, b) -> a < b })
        assertTrue("Center frequency outside 10 Hz..24 kHz", caps.centerFrequenciesHz.all { it in 10..24_000 })
        assertTrue("Gain range must cut and boost", caps.minLevelMillibel < 0 && caps.maxLevelMillibel > 0)
        // The fixed-layout engine ignores the requested band count and caches the probe.
        assertSame(caps, engine.probe(bandCount = 5))

        val effect = engine.create(newSession(), caps)
        try {
            assertEquals(caps, effect.capabilities)
            assertTrue("No control on a fresh session", effect.hasControl())
            exercise(effect, caps)
        } finally {
            effect.release()
        }
    }

    @Test
    fun equalizer_bandLevelReadsBackWithinOneDb() {
        assumeTrue(listed(AudioEffect.EFFECT_TYPE_EQUALIZER))
        // The platform effect itself. Devices may round to their own step (the Xiaomi 14T Pro
        // stores whole dB: 750 mB reads back as 800 mB), so allow up to 1 dB and log what it did.
        val eq = Equalizer(0, newSession())
        try {
            val max = eq.bandLevelRange[1]
            val target = (max / 2).toShort()
            eq.setBandLevel(0, target)
            val actual = eq.getBandLevel(0)
            Log.i(TAG, "Equalizer: set $target mB, reads back $actual mB")
            assertTrue("Set $target mB, read back $actual mB", kotlin.math.abs(actual - target) <= 100)
        } finally {
            eq.release()
        }
    }

    @Test
    fun equalizerEngine_readsBackTheLevelsItHolds() {
        assumeTrue(listed(AudioEffect.EFFECT_TYPE_EQUALIZER))
        val engine = EqualizerEngine(newSession)
        val caps = engine.probe(bandCount = 10)!!
        val effect = engine.create(newSession(), caps)
        try {
            val target = caps.maxLevelMillibel / 2
            effect.setBandLevel(0, target)
            val levels = effect.readBandLevels()
            assertNotNull(levels)
            levels!!
            Log.i(TAG, "EqualizerEngine: set $target mB on band 0, reads back $levels")
            assertEquals(caps.bandCount, levels.size)
            assertTrue("Band 0 read back ${levels[0]} mB", kotlin.math.abs(levels[0] - target) <= 100)
        } finally {
            effect.release()
        }
    }

    @Test
    fun dynamicsProcessingEngine_createsBothBandLayouts() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
        assumeTrue(listed(AudioEffect.EFFECT_TYPE_DYNAMICS_PROCESSING))
        val engine = DynamicsProcessingEngine(newSession)

        DynamicsProcessingLayout.BAND_COUNT_OPTIONS.forEach { bandCount ->
            val caps = engine.probe(bandCount)
            assertNotNull("DynamicsProcessing could not be created", caps)
            caps!!
            assertEquals(EqEngineType.DynamicsProcessing, caps.engine)
            assertEquals(bandCount, caps.bandCount)
            assertNotNull("No preamp", caps.preampRangeMillibel)
            assertTrue("No limiter", caps.supportsLimiter)

            val effect = engine.create(newSession(), caps)
            try {
                assertTrue("No control on a fresh session", effect.hasControl())
                exercise(effect, caps)
                effect.setPreamp(-300)
                effect.setLimiterEnabled(false)
                effect.setLimiterEnabled(true)
            } finally {
                effect.release()
            }
        }
        Log.i(TAG, "DynamicsProcessing: 5 and 10 bands created")
    }

    @Test
    fun bassBoost_reportsStrengthSupport() {
        assumeTrue(listed(AudioEffect.EFFECT_TYPE_BASS_BOOST))
        val bassBoost = BassBoost(0, newSession())
        try {
            Log.i(TAG, "BassBoost: strengthSupported=${bassBoost.strengthSupported}")
            if (bassBoost.strengthSupported) {
                bassBoost.setStrength(500)
                assertEquals(500.toShort(), bassBoost.roundedStrength)
            }
        } finally {
            bassBoost.release()
        }
    }

    @Test
    fun virtualizer_reportsStrengthSupport() {
        assumeTrue(listed(AudioEffect.EFFECT_TYPE_VIRTUALIZER))
        @Suppress("DEPRECATION") // Deprecated since API 35 but still offered; see AudioEffectController.
        val virtualizer = Virtualizer(0, newSession())
        try {
            Log.i(TAG, "Virtualizer: strengthSupported=${virtualizer.strengthSupported}")
            // Devices may round the strength, so only check that it is accepted.
            if (virtualizer.strengthSupported) virtualizer.setStrength(500)
        } finally {
            virtualizer.release()
        }
    }

    /** Applies a curve with one boosted band and toggles the effect, as the controller does. */
    private fun exercise(effect: EqEffect, caps: EqualizerCapabilities) {
        val settings = EffectSettings(equalizerEnabled = true).fittedTo(caps)
            .withBandLevel(0, caps.maxLevelMillibel / 2, caps)
        effect.applyAll(settings)
        assertTrue("Effect not enabled after applyAll", effect.isEnabled())
        effect.setBandLevel(caps.bandCount - 1, caps.minLevelMillibel / 2)
        effect.setEnabled(false)
        assertTrue("Effect still enabled", !effect.isEnabled())
        effect.setEnabled(true)
        assertTrue("Effect not enabled", effect.isEnabled())
    }

    private companion object {
        const val TAG = "SonicLibreCaps"
    }
}
