// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.audio

import android.media.audiofx.AudioEffect
import com.soniclibre.app.domain.model.EffectSettings
import com.soniclibre.app.domain.model.EqEngineType
import com.soniclibre.app.domain.model.EqualizerCapabilities
import com.soniclibre.app.domain.model.PostEq

/**
 * An equalizer implementation. [AudioEffectController] only talks to this interface, so it does
 * not depend on `DynamicsProcessing` or `Equalizer` directly.
 *
 * All methods are called on the controller's effect thread.
 */
internal interface EqEngine {
    val type: EqEngineType

    /**
     * Returns what this engine can do with [bandCount] requested bands (engines with a fixed
     * layout ignore it), or null when the engine cannot run on this device. May create and
     * release a throwaway effect on a fresh audio session; results may be cached.
     */
    fun probe(bandCount: Int): EqualizerCapabilities?

    /**
     * Creates the effect on [audioSessionId] with the layout in [capabilities] (from [probe]).
     * Throws [RuntimeException] when the effect cannot be created.
     */
    fun create(audioSessionId: Int, capabilities: EqualizerCapabilities): EqEffect
}

/** A live equalizer effect attached to one audio session. Any call may throw [RuntimeException]. */
internal interface EqEffect {
    /** Layout of this instance. The Equalizer engine re-reads it from the live effect. */
    val capabilities: EqualizerCapabilities

    fun hasControl(): Boolean

    fun setControlStatusListener(listener: ((controlGranted: Boolean) -> Unit)?)

    /** Applies everything in [settings], which must already be fitted to [capabilities]. */
    fun applyAll(settings: EffectSettings)

    fun setEnabled(enabled: Boolean)

    fun isEnabled(): Boolean

    fun setBandLevel(index: Int, levelMillibel: Int)

    /**
     * The band levels the effect actually holds, for engines that may store them at a coarser
     * step than they were set (the legacy Equalizer on some devices keeps whole dB). Null when
     * the engine keeps levels exactly as set.
     */
    fun readBandLevels(): List<Int>? = null

    /** No-op on engines without a preamp. */
    fun setPreamp(millibel: Int)

    /**
     * The stage after the user's EQ (headphone correction with its preamp, bass and treble).
     * Engines without a separate stage fold it into their bands.
     */
    fun setPostEq(postEq: PostEq)

    /**
     * True when this instance can set the left and right levels separately: the engine supports
     * it and the effect has at least two channels.
     */
    val supportsBalance: Boolean

    /** Left / right balance ([com.soniclibre.app.domain.model.ToneControls.BALANCE_RANGE]); no-op when unsupported. */
    fun setBalance(balance: Int)

    /** No-op on engines without a limiter. */
    fun setLimiterEnabled(enabled: Boolean)

    fun release()
}

/** Control, enable and release handling shared by AudioEffect-based engines. */
internal abstract class AudioEffectEqEffect(private val effect: AudioEffect) : EqEffect {
    override fun hasControl(): Boolean = effect.hasControl()

    override fun setControlStatusListener(listener: ((controlGranted: Boolean) -> Unit)?) {
        val wrapped = listener?.let { l -> AudioEffect.OnControlStatusChangeListener { _, granted -> l(granted) } }
        effect.setControlStatusListener(wrapped)
    }

    override fun setEnabled(enabled: Boolean) {
        effect.enabled = enabled
    }

    override fun isEnabled(): Boolean = effect.enabled

    override fun release() {
        runCatching { effect.setControlStatusListener(null) }
        effect.release()
    }
}
