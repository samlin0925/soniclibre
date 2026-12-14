// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

/**
 * The listening test that confirms the global output mix really changes what is heard.
 *
 * While the user plays music, the EQ alternates between a strong bass boost and flat a few times;
 * then the user says whether the sound changed. Only the effects change; the user's settings are
 * restored afterwards.
 */
object ListeningTest {
    /** Number of alternations (boosted, flat, boosted, ...). */
    const val PHASE_COUNT = 8

    const val PHASE_DURATION_MS = 1_500L

    /** Bands at or below this frequency get the boost. */
    const val BOOST_MAX_HZ = 250

    const val BOOST_MILLIBEL = 1_200

    /** Headroom for the boost, on engines that have a preamp. */
    const val BOOST_PREAMP_MILLIBEL = -600

    /** Whether phase [index] (0-based) plays the boosted curve. Starts boosted. */
    fun isBoosted(index: Int): Boolean = index % 2 == 0

    /**
     * Effect settings for one phase, based on [base] fitted to [capabilities]. Both phases enable
     * the EQ and the limiter and turn Bass Boost / Virtualizer, the headphone correction and the tone
     * controls off and center the balance, so only the EQ curve differs.
     * The boosted phase raises the low bands (at least the lowest band, if every band is above
     * [BOOST_MAX_HZ]); the flat phase is 0 dB everywhere.
     */
    fun phaseSettings(base: EffectSettings, capabilities: EqualizerCapabilities, boosted: Boolean): EffectSettings {
        val frequencies = capabilities.centerFrequenciesHz
        val lowest = frequencies.indices.minByOrNull { frequencies[it] }
        val levels = frequencies.mapIndexed { index, hz ->
            val boostThis = boosted && (hz <= BOOST_MAX_HZ || index == lowest)
            (if (boostThis) BOOST_MILLIBEL else 0).coerceIn(capabilities.minLevelMillibel, capabilities.maxLevelMillibel)
        }
        val preamp = capabilities.preampRangeMillibel
            ?.let { (if (boosted) BOOST_PREAMP_MILLIBEL else 0).coerceIn(it) }
            ?: base.preampMillibel
        return base.copy(
            equalizerEnabled = true,
            bandFrequenciesHz = frequencies,
            bandLevels = levels,
            preampMillibel = preamp,
            limiterEnabled = true,
            bassBoostEnabled = false,
            virtualizerEnabled = false,
            correctionEnabled = false,
            bassMillibel = 0,
            trebleMillibel = 0,
            balance = 0,
        )
    }
}

/** The user's listening test answer, tied to the device and system build it was given on. */
data class GlobalVerdict(val deviceFingerprint: String, val heard: Boolean)

/**
 * The answer for the current build; null when there is none or it was given on another device
 * or before a system update (restored from a backup, or the vendor changed the audio stack).
 */
fun GlobalVerdict?.heardOn(deviceFingerprint: String): Boolean? =
    this?.takeIf { it.deviceFingerprint == deviceFingerprint }?.heard

/** Audio choices kept across restarts. */
data class AudioPreferences(
    val connectionMode: ConnectionMode = ConnectionMode.Auto,
    val globalVerdict: GlobalVerdict? = null,
)
