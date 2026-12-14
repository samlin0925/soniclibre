// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.repository

import com.soniclibre.app.domain.model.AppSettings
import com.soniclibre.app.domain.model.AudioEffectsState
import com.soniclibre.app.domain.model.AudioPreferences
import com.soniclibre.app.domain.model.ConnectionMode
import com.soniclibre.app.domain.model.FloatingButtonPosition
import com.soniclibre.app.domain.model.CorrectionSource
import com.soniclibre.app.domain.model.HeadphoneCorrection
import com.soniclibre.app.domain.model.ImportAction
import com.soniclibre.app.domain.model.OutputProfiles
import com.soniclibre.app.domain.model.EqEngineType
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.PresetCurve
import com.soniclibre.app.domain.model.ServicePreferences
import com.soniclibre.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Hands custom presets to the system share sheet as a preset file. */
interface PresetSharer {
    /** Writes [presets] to a temporary file and returns its content URI, or null when that failed. */
    suspend fun prepare(presets: List<Preset.Custom>): String?
}

/** Single entry point for UI code to read and change audio effects. UI never touches AudioEffect directly. */
interface AudioEffectsRepository {
    val state: StateFlow<AudioEffectsState>

    fun setEqualizerEnabled(enabled: Boolean)

    /** [levelMillibel] is clamped to the device range by the implementation. */
    fun setBandLevel(bandIndex: Int, levelMillibel: Int)

    /**
     * Undo of a band change: sets the level like [setBandLevel] and puts back whether the curve
     * counted as modified, so undoing the only change shows the preset as unmodified again.
     */
    fun restoreBandLevel(bandIndex: Int, levelMillibel: Int, isModified: Boolean)

    fun resetBands()

    /** [millibel] is clamped to the engine range; ignored when the engine has no preamp. */
    fun setPreamp(millibel: Int)

    fun setLimiterEnabled(enabled: Boolean)

    /** Band count for `DynamicsProcessing`; the current curve is remapped to the new bands. */
    fun setBandCount(bandCount: Int)

    /** Debug override of the automatic engine choice; null returns to automatic. */
    fun setPreferredEngine(engine: EqEngineType?)

    /**
     * [ConnectionMode.Auto] puts the effects on the global output mix (session 0) and falls back to
     * app sessions when the device does not support it; [ConnectionMode.AppSessionsOnly] never
     * touches the global mix. Audio is never processed by both.
     */
    fun setConnectionMode(mode: ConnectionMode)

    /** Debug only: pretend the global output mix is unsupported, to test the fallback and its UI. */
    fun setSimulateGlobalUnsupported(simulate: Boolean)

    /**
     * Listening test: puts the boosted ([boosted] = true) or flat test curve on the global output
     * mix without changing the user's settings; null restores them. Ignored unless the global mix
     * is in use. See ListeningTest.
     */
    fun setListeningTestPhase(boosted: Boolean?)

    /**
     * Records whether the user heard the listening test (saved for this device build). False
     * stops using the global mix; null forgets the answer and tries the global mix again, so it
     * can be tested again.
     */
    fun setGlobalListeningResult(heard: Boolean?)

    fun setBassBoostEnabled(enabled: Boolean)

    fun setBassBoostStrength(strength: Int)

    fun setVirtualizerEnabled(enabled: Boolean)

    fun setVirtualizerStrength(strength: Int)

    /**
     * Applies [preset]: a built-in curve keeps the current preamp; a custom preset brings its own
     * curve and preamp. Both are remapped to the active bands.
     */
    fun selectPreset(preset: Preset)

    /** Sets the headphone correction and switches it on; null removes it. Presets never change it. */
    fun setHeadphoneCorrection(correction: HeadphoneCorrection?)

    fun setCorrectionEnabled(enabled: Boolean)

    /** Turns the optional headphone correction feature on or off (all outputs). Saved corrections are kept. */
    fun setCorrectionFeatureEnabled(enabled: Boolean)

    /** Replaces only the current correction's [CorrectionSource] (e.g. a re-import found no change); the sound is untouched. */
    fun setCorrectionSource(source: CorrectionSource)

    /** Bass / treble shelf levels, clamped to [com.soniclibre.app.domain.model.ToneControls.LEVEL_RANGE_MILLIBEL]. */
    fun setBass(millibel: Int)

    fun setTreble(millibel: Int)

    /** Left / right balance, clamped to [com.soniclibre.app.domain.model.ToneControls.BALANCE_RANGE]. */
    fun setBalance(balance: Int)

    /** Bass, treble and balance back to neutral. */
    fun resetToneAndBalance()

    /** "Remember the EQ for each output device"; see OutputProfiles. */
    fun setOutputProfilesEnabled(enabled: Boolean)

    /** Forgets the EQ saved for every output device except the current one. */
    fun forgetOtherOutputs()
}

/** Keeps [OutputProfiles] across restarts. Failures read as defaults (off, nothing saved). */
interface OutputProfilesStore {
    suspend fun load(): OutputProfiles

    suspend fun save(profiles: OutputProfiles)
}

/**
 * Keeps the user's [com.soniclibre.app.domain.model.EffectSettings] (EQ curve, preamp, limiter,
 * band count, engine choice, Bass Boost / Virtualizer, selected preset) across restarts.
 * The connection mode is kept by [AudioPreferencesStore]. Failures read as null (defaults).
 */
interface EffectSettingsStore {
    suspend fun load(): com.soniclibre.app.domain.model.EffectSettings?

    suspend fun save(settings: com.soniclibre.app.domain.model.EffectSettings)
}

/**
 * Implemented by the audio effect engine. Session sources (the session broadcast receiver, or the
 * debug test-signal source) attach sessions here and detach them when they end. Several sessions
 * from different apps can be attached at once.
 */
interface AudioSessionBinder {
    /** [packageName] is the app that owns the session, when known. IDs ≤ 0 are ignored. */
    fun attachSession(audioSessionId: Int, packageName: String?)

    /** Unknown session IDs are ignored. */
    fun detachSession(audioSessionId: Int)
}

/**
 * Effects exist only while their owner (the foreground service) is running. The owner activates
 * the engine when it starts and deactivates it when it stops, which releases every effect.
 */
interface EffectEngineLifecycle {
    fun activate()

    fun deactivate()
}

/** Keeps [AudioPreferences] across restarts. Implementations never throw; failures read as defaults. */
interface AudioPreferencesStore {
    suspend fun load(): AudioPreferences

    suspend fun save(preferences: AudioPreferences)
}

/** Keeps [ServicePreferences] across restarts and device reboots. Failures read as defaults. */
interface ServicePreferencesStore {
    val preferences: Flow<ServicePreferences>

    suspend fun load(): ServicePreferences

    suspend fun setRunInBackground(run: Boolean)

    suspend fun setStartOnBoot(start: Boolean)
}

interface PresetRepository {
    /** Built-in presets first, then custom presets in creation order. */
    val presets: StateFlow<List<Preset>>

    /** [name] must already be validated with PresetNameValidator. */
    fun createCustom(name: String, curve: PresetCurve): Preset.Custom

    fun rename(presetId: String, newName: String)

    /** Replaces a custom preset's curve (for "update with the current EQ"). */
    fun updateCurve(presetId: String, curve: PresetCurve)

    /** Applies a planned import (see PresetImport) in one change. */
    fun applyImport(actions: List<ImportAction>)

    /** Returns the deleted preset and its position so it can be restored (undo). */
    fun delete(presetId: String): DeletedPreset?

    fun restore(deleted: DeletedPreset)
}

data class DeletedPreset(val preset: Preset.Custom, val index: Int)

/** Debug-only signals for checking the equalizer by ear; the app container has none in release builds. */
enum class TestSignal { PinkNoise, Tone60Hz, Tone1kHz, Tone10kHz }

/**
 * Debug-only player for [TestSignal]s. It plays through its own audio session and attaches it to
 * the effect engine, so the EQ can be heard without a streaming app.
 */
interface TestSignalPlayer {
    /** The signal playing now; null when stopped. */
    val playing: StateFlow<TestSignal?>

    fun play(signal: TestSignal)

    fun stop()
}

interface SettingsRepository {
    val settings: StateFlow<AppSettings>

    fun setThemeMode(mode: ThemeMode)

    fun setDynamicColor(enabled: Boolean)

    fun setFloatingPanelEnabled(enabled: Boolean)

    fun setFloatingButtonPosition(position: FloatingButtonPosition)

    fun setDeveloperToolsEnabled(enabled: Boolean)
}
