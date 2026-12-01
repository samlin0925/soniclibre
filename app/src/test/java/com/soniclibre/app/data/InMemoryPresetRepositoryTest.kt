// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.data

import com.soniclibre.app.domain.model.BuiltInPreset
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.PresetCurve
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InMemoryPresetRepositoryTest {

    private var counter = 0
    private val repository = InMemoryPresetRepository(newId = { "custom.${counter++}" })

    private val curve = PresetCurve(listOf(60, 1_000), listOf(300, -200), preampMillibel = -100)

    private fun customNames() = repository.presets.value.filterIsInstance<Preset.Custom>().map { it.name }

    @Test
    fun initialList_containsAllBuiltInsInOrder() {
        val ids = repository.presets.value.map { it.id }
        assertEquals(BuiltInPreset.entries.map { it.id }, ids)
    }

    @Test
    fun createCustom_appendsAfterBuiltIns() {
        repository.createCustom("A", curve)
        repository.createCustom("B", curve)
        assertEquals(listOf("A", "B"), customNames())
        assertEquals(BuiltInPreset.entries.size + 2, repository.presets.value.size)
    }

    @Test
    fun rename_changesOnlyTarget() {
        val a = repository.createCustom("A", curve)
        repository.createCustom("B", curve)
        repository.rename(a.id, "Renamed")
        assertEquals(listOf("Renamed", "B"), customNames())
    }

    @Test
    fun delete_thenRestore_returnsToOriginalPosition() {
        repository.createCustom("A", curve)
        val b = repository.createCustom("B", curve)
        repository.createCustom("C", curve)

        val deleted = repository.delete(b.id)!!
        assertEquals(listOf("A", "C"), customNames())
        assertEquals(1, deleted.index)

        repository.restore(deleted)
        assertEquals(listOf("A", "B", "C"), customNames())
    }

    @Test
    fun restore_twice_doesNotDuplicate() {
        val a = repository.createCustom("A", curve)
        val deleted = repository.delete(a.id)!!
        repository.restore(deleted)
        repository.restore(deleted)
        assertEquals(listOf("A"), customNames())
    }

    @Test
    fun delete_unknownOrBuiltIn_returnsNull() {
        assertNull(repository.delete("custom.missing"))
        assertNull(repository.delete(BuiltInPreset.Rock.id))
        assertEquals(BuiltInPreset.entries.size, repository.presets.value.size)
    }

    @Test
    fun createCustom_keepsCurve_andUpdateCurveReplacesIt() {
        val a = repository.createCustom("A", curve)
        assertEquals(curve, a.curve)
        val newCurve = PresetCurve(listOf(100), listOf(600), preampMillibel = -300)
        repository.updateCurve(a.id, newCurve)
        val stored = repository.presets.value.filterIsInstance<Preset.Custom>().single()
        assertEquals(newCurve, stored.curve)
        assertEquals("A", stored.name)
    }
}
