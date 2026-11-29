package com.soniclibre.app.domain.model

/** Built-in presets. Display names come from string resources; curves are in [BuiltInPresetCurves]. */
enum class BuiltInPreset(val id: String) {
    Flat("builtin.flat"),
    Normal("builtin.normal"),
    BassBoost("builtin.bass_boost"),
    TrebleBoost("builtin.treble_boost"),
    Vocal("builtin.vocal"),
    Rock("builtin.rock"),
    Pop("builtin.pop"),
    Classical("builtin.classical"),
    Jazz("builtin.jazz"),
    Dance("builtin.dance"),
    Acoustic("builtin.acoustic"),
    Podcast("builtin.podcast"),
}

sealed interface Preset {
    val id: String

    data class BuiltIn(val preset: BuiltInPreset) : Preset {
        override val id: String get() = preset.id
    }

    data class Custom(override val id: String, val name: String) : Preset
}
