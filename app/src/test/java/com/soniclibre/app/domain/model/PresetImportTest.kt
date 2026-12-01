// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PresetImportTest {

    private val curve = PresetCurve(listOf(60), listOf(0))
    private val newCurve = PresetCurve(listOf(100), listOf(300), -100)
    private val existing = listOf(Preset.Custom("custom.a", "Warm", curve), Preset.Custom("custom.b", "Bright", curve))

    private var counter = 0
    private val newId = { "new.${counter++}" }

    @Test
    fun conflictCount_ignoresCaseAndCountsDuplicatesInsideTheFile() {
        assertEquals(0, PresetImport.conflictCount(listOf("Cool"), existing))
        assertEquals(1, PresetImport.conflictCount(listOf("warm", "Cool"), existing))
        assertEquals(2, PresetImport.conflictCount(listOf("Cool", "COOL", "Bright"), existing))
    }

    @Test
    fun plan_addsNewPresets() {
        val plan = PresetImport.plan(listOf("Cool" to newCurve), existing, ImportConflict.Skip, newId)
        assertEquals(1, plan.added)
        val result = PresetImport.apply(existing, plan.actions)
        assertEquals(listOf("Warm", "Bright", "Cool"), result.map { it.name })
        assertEquals(newCurve, result.last().curve)
    }

    @Test
    fun plan_skip() {
        val plan = PresetImport.plan(listOf("WARM" to newCurve, "Cool" to newCurve), existing, ImportConflict.Skip, newId)
        assertEquals(1, plan.added)
        assertEquals(1, plan.skipped)
        assertEquals(curve, PresetImport.apply(existing, plan.actions).first().curve)
    }

    @Test
    fun plan_overwriteKeepsIdNameAndPosition() {
        val plan = PresetImport.plan(listOf("warm" to newCurve), existing, ImportConflict.Overwrite, newId)
        assertEquals(1, plan.replaced)
        val result = PresetImport.apply(existing, plan.actions)
        assertEquals(existing.map { it.id }, result.map { it.id })
        assertEquals("Warm", result.first().name)
        assertEquals(newCurve, result.first().curve)
    }

    @Test
    fun plan_renameAddsNumberedCopies() {
        val plan = PresetImport.plan(
            listOf("Warm" to newCurve, "Warm" to newCurve),
            existing,
            ImportConflict.Rename,
            newId,
        )
        assertEquals(2, plan.added)
        val names = PresetImport.apply(existing, plan.actions).map { it.name }
        assertEquals(listOf("Warm", "Bright", "Warm (2)", "Warm (3)"), names)
    }

    @Test
    fun plan_duplicatesWithinFile_overwriteTheOneAddedEarlier() {
        val plan = PresetImport.plan(
            listOf("Cool" to curve, "cool" to newCurve),
            existing,
            ImportConflict.Overwrite,
            newId,
        )
        assertEquals(1, plan.added)
        assertEquals(1, plan.replaced)
        val result = PresetImport.apply(existing, plan.actions)
        assertEquals(3, result.size)
        assertEquals(newCurve, result.last().curve)
    }

    @Test
    fun apply_isRepeatableWithoutDuplicates() {
        val plan = PresetImport.plan(listOf("Cool" to newCurve), existing, ImportConflict.Rename, newId)
        val once = PresetImport.apply(existing, plan.actions)
        assertEquals(once, PresetImport.apply(once, plan.actions))
    }

    @Test
    fun uniqueName_staysWithinTheLengthLimit() {
        val long = "x".repeat(PresetNameValidator.MAX_LENGTH)
        val unique = PresetImport.uniqueName(long, setOf(long))
        assertEquals(PresetNameValidator.MAX_LENGTH, unique.length)
        assertEquals(" (2)", unique.takeLast(4))
        assertEquals("A (3)", PresetImport.uniqueName("A", setOf("a", "a (2)")))
    }
}
