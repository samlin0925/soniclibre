package com.soniclibre.app.domain.repository

import com.soniclibre.app.domain.model.AppSettings
import com.soniclibre.app.domain.model.AudioEffectsState
import com.soniclibre.app.domain.model.EqEngineType
import com.soniclibre.app.domain.model.PlayerState
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.StateFlow

/** Single entry point for UI code to read and change audio effects. UI never touches AudioEffect directly. */
interface AudioEffectsRepository {
    val state: StateFlow<AudioEffectsState>

    fun setEqualizerEnabled(enabled: Boolean)

    /** [levelMillibel] is clamped to the device range by the implementation. */
    fun setBandLevel(bandIndex: Int, levelMillibel: Int)

    fun resetBands()

    /** [millibel] is clamped to the engine range; ignored when the engine has no preamp. */
    fun setPreamp(millibel: Int)

    fun setLimiterEnabled(enabled: Boolean)

    /** Band count for `DynamicsProcessing`; the current curve is remapped to the new bands. */
    fun setBandCount(bandCount: Int)

    /** Debug override of the automatic engine choice; null returns to automatic. */
    fun setPreferredEngine(engine: EqEngineType?)

    fun setBassBoostEnabled(enabled: Boolean)

    fun setBassBoostStrength(strength: Int)

    fun setVirtualizerEnabled(enabled: Boolean)

    fun setVirtualizerStrength(strength: Int)

    fun selectPreset(presetId: String)
}

/**
 * Implemented by the audio effect engine. Whoever owns an audio session (the foreground service,
 * or the debug test-signal source) attaches it here and detaches it before releasing it.
 */
interface AudioSessionBinder {
    fun attachSession(audioSessionId: Int)

    fun detachSession(audioSessionId: Int)
}

interface PresetRepository {
    /** Built-in presets first, then custom presets in creation order. */
    val presets: StateFlow<List<Preset>>

    /** [name] must already be validated with PresetNameValidator. */
    fun createCustom(name: String): Preset.Custom

    fun rename(presetId: String, newName: String)

    /** Returns the deleted preset and its position so it can be restored (undo). */
    fun delete(presetId: String): DeletedPreset?

    fun restore(deleted: DeletedPreset)
}

data class DeletedPreset(val preset: Preset.Custom, val index: Int)

interface PlayerRepository {
    val state: StateFlow<PlayerState>

    fun play()

    fun pause()

    fun skipToNext()

    fun skipToPrevious()

    fun seekTo(positionMs: Long)

    fun playAt(index: Int)

    fun removeAt(index: Int)

    fun clearQueue()
}

interface SettingsRepository {
    val settings: StateFlow<AppSettings>

    fun setThemeMode(mode: ThemeMode)

    fun setDynamicColor(enabled: Boolean)
}
