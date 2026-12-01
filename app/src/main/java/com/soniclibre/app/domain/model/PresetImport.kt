// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

/** What to do with an imported preset whose name is already taken (ignoring case). */
enum class ImportConflict { Skip, Overwrite, Rename }

/** One change to the custom preset list, with every ID decided up front so it can be replayed. */
sealed interface ImportAction {
    data class Add(val preset: Preset.Custom) : ImportAction

    /** Replace the curve of the existing preset [presetId], keeping its name and position. */
    data class Replace(val presetId: String, val curve: PresetCurve) : ImportAction
}

data class ImportPlan(val actions: List<ImportAction>, val added: Int, val replaced: Int, val skipped: Int)

/**
 * Plans an import as pure logic (unit tested): conflicts are counted against the existing presets
 * and against earlier presets in the same file, then resolved with one [ImportConflict] choice.
 */
object PresetImport {

    /** Imported names that collide with an existing preset or an earlier one in the file. */
    fun conflictCount(importedNames: List<String>, existing: List<Preset.Custom>): Int {
        val taken = existing.mapTo(mutableSetOf()) { it.name.lowercase() }
        return importedNames.count { !taken.add(it.lowercase()) }
    }

    fun plan(
        imported: List<Pair<String, PresetCurve>>,
        existing: List<Preset.Custom>,
        conflict: ImportConflict,
        newId: () -> String,
    ): ImportPlan {
        val actions = mutableListOf<ImportAction>()
        // Current owner (preset ID) of each lower-cased name, including presets added by this import.
        val owners = existing.associateTo(mutableMapOf()) { it.name.lowercase() to it.id }
        var added = 0
        var replaced = 0
        var skipped = 0
        imported.forEach { (name, curve) ->
            val ownerId = owners[name.lowercase()]
            when {
                ownerId == null -> {
                    val preset = Preset.Custom(newId(), name, curve)
                    actions += ImportAction.Add(preset)
                    owners[name.lowercase()] = preset.id
                    added++
                }
                conflict == ImportConflict.Skip -> skipped++
                conflict == ImportConflict.Overwrite -> {
                    actions += ImportAction.Replace(ownerId, curve)
                    replaced++
                }
                else -> {
                    val unique = uniqueName(name, owners.keys)
                    val preset = Preset.Custom(newId(), unique, curve)
                    actions += ImportAction.Add(preset)
                    owners[unique.lowercase()] = preset.id
                    added++
                }
            }
        }
        return ImportPlan(actions, added, replaced, skipped)
    }

    /** Applies [actions] to [list]; deterministic, so it can run on the in-memory and stored lists. */
    fun apply(list: List<Preset.Custom>, actions: List<ImportAction>): List<Preset.Custom> =
        actions.fold(list) { acc, action ->
            when (action) {
                is ImportAction.Add ->
                    if (acc.any { it.id == action.preset.id }) acc else CustomPresets.add(acc, action.preset)
                is ImportAction.Replace -> CustomPresets.updateCurve(acc, action.presetId, action.curve)
            }
        }

    /**
     * "Name (2)", "Name (3)", ... not in [takenLowercase], shortening the base so the result fits
     * [PresetNameValidator.MAX_LENGTH].
     */
    fun uniqueName(name: String, takenLowercase: Set<String>): String {
        var n = 2
        while (true) {
            val suffix = " ($n)"
            val base = name.take(PresetNameValidator.MAX_LENGTH - suffix.length).trimEnd()
            val candidate = base + suffix
            if (candidate.lowercase() !in takenLowercase) return candidate
            n++
        }
    }
}
