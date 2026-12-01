// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.data

import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.PresetCurve
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetJsonTest {

    private fun file(presets: String, format: String = "soniclibre-presets", version: Int = 1) =
        """{"format":"$format","schemaVersion":$version,"presets":[$presets]}"""

    private fun entry(name: String = "Mine", points: String = """{"frequencyHz":60,"gainDb":3.0}""", extra: String = "") =
        """{"name":"$name","points":[$points]$extra}"""

    private fun success(text: String) = PresetJson.decode(text) as PresetFileResult.Success

    private fun failure(text: String) = (PresetJson.decode(text) as PresetFileResult.Failure).reason

    @Test
    fun encodeThenDecode_roundTrips() {
        val presets = listOf(
            Preset.Custom("custom.a", "Warm", PresetCurve(listOf(60, 230, 910), listOf(300, 150, -50), -200)),
            Preset.Custom("custom.b", "Bright", PresetCurve(listOf(16_000), listOf(450))),
        )
        val text = PresetJson.encode(presets, appVersion = "0.1.0", exportedAt = "2026-11-30T00:00:00Z")
        assertTrue(text.contains("\"format\": \"soniclibre-presets\""))
        val result = success(text)
        assertEquals(presets.map { it.name to it.curve }, result.presets.map { it.name to it.curve })
        assertTrue(result.rejected.isEmpty())
    }

    @Test
    fun decode_specExample() {
        val text = """
            {
              "format": "soniclibre-presets",
              "schemaVersion": 1,
              "appVersion": "0.1.0",
              "exportedAt": "2026-01-01T00:00:00Z",
              "presets": [
                {
                  "name": "My Preset",
                  "points": [
                    { "frequencyHz": 60, "gainDb": 3.0 },
                    { "frequencyHz": 230, "gainDb": 1.5 }
                  ],
                  "preampDb": 0.0,
                  "bassBoostStrength": 0,
                  "virtualizerStrength": 0
                }
              ]
            }
        """.trimIndent()
        val preset = success(text).presets.single()
        assertEquals("My Preset", preset.name)
        assertEquals(PresetCurve(listOf(60, 230), listOf(300, 150), 0), preset.curve)
    }

    @Test
    fun decode_fileLevelFailures() {
        assertEquals(PresetFileResult.Reason.NotJson, failure("not json"))
        assertEquals(PresetFileResult.Reason.NotJson, failure("""{"format":"soniclibre-presets","schemaVersion":"one"}"""))
        assertEquals(PresetFileResult.Reason.WrongFormat, failure(file(entry(), format = "other-app")))
        assertEquals(PresetFileResult.Reason.WrongFormat, failure("""{"presets":[]}"""))
        assertEquals(PresetFileResult.Reason.UnsupportedVersion, failure(file(entry(), version = 2)))
        assertEquals(PresetFileResult.Reason.UnsupportedVersion, failure(file(entry(), version = 0)))
        assertEquals(PresetFileResult.Reason.NoPresets, failure(file("")))
        assertEquals(PresetFileResult.Reason.TooLarge, failure(" ".repeat(PresetJson.MAX_FILE_BYTES + 1)))
        val many = List(PresetJson.MAX_PRESETS + 1) { entry("P$it") }.joinToString(",")
        assertEquals(PresetFileResult.Reason.TooManyPresets, failure(file(many)))
    }

    @Test
    fun decode_ignoresUnknownFields() {
        val text = """{"format":"soniclibre-presets","schemaVersion":1,"future":true,"presets":[${entry(extra = ""","color":"red"""")}]}"""
        assertEquals("Mine", success(text).presets.single().name)
    }

    @Test
    fun decode_rejectsBadEntriesAndKeepsTheRest() {
        val tooLong = "x".repeat(41)
        val points32 = List(32) { """{"frequencyHz":${100 + it},"gainDb":0}""" }.joinToString(",")
        val entries = listOf(
            entry("Good"),
            entry(" "),
            entry(tooLong),
            """{"name":"No points","points":[]}""",
            entry("Too many", points32),
            entry("Low", """{"frequencyHz":10,"gainDb":0}"""),
            entry("High", """{"frequencyHz":25000,"gainDb":0}"""),
            entry("Missing hz", """{"gainDb":0}"""),
            entry("Loud", """{"frequencyHz":60,"gainDb":31}"""),
            entry("Dup", """{"frequencyHz":60,"gainDb":1},{"frequencyHz":60,"gainDb":2}"""),
            entry("Preamp", extra = ""","preampDb":-40"""),
            entry("Strength", extra = ""","bassBoostStrength":1001"""),
        ).joinToString(",")
        val result = success(file(entries))
        assertEquals(listOf("Good"), result.presets.map { it.name })
        assertEquals(
            listOf(
                PresetRejection.MissingName,
                PresetRejection.NameTooLong,
                PresetRejection.NoPoints,
                PresetRejection.TooManyPoints,
                PresetRejection.BadFrequency,
                PresetRejection.BadFrequency,
                PresetRejection.BadFrequency,
                PresetRejection.BadGain,
                PresetRejection.DuplicateFrequency,
                PresetRejection.BadPreamp,
                PresetRejection.BadStrength,
            ),
            result.rejected.map { it.reason },
        )
        assertEquals(2, result.rejected.first().position)
        assertEquals(null, result.rejected.first().name)
        assertEquals("Strength", result.rejected.last().name)
    }

    @Test
    fun decode_sortsPointsTrimsNameAndConvertsUnits() {
        val text = file(entry("  Spaced  ", """{"frequencyHz":1000,"gainDb":-1.25},{"frequencyHz":60.4,"gainDb":2.5}""", ""","preampDb":-3"""))
        val preset = success(text).presets.single()
        assertEquals("Spaced", preset.name)
        assertEquals(listOf(60, 1_000), preset.curve.frequenciesHz)
        assertEquals(listOf(250, -125), preset.curve.levelsMillibel)
        assertEquals(-300, preset.curve.preampMillibel)
    }

    @Test
    fun decode_boundaryValuesAreAccepted() {
        val text = file(entry("Edges", """{"frequencyHz":20,"gainDb":-30},{"frequencyHz":20000,"gainDb":30}""", ""","virtualizerStrength":1000"""))
        assertEquals(1, success(text).presets.size)
    }
}
