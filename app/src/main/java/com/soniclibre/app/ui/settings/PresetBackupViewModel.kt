// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soniclibre.app.BuildConfig
import com.soniclibre.app.data.ImportedPreset
import com.soniclibre.app.data.PresetFileResult
import com.soniclibre.app.data.PresetFiles
import com.soniclibre.app.data.PresetJson
import com.soniclibre.app.data.RejectedPreset
import com.soniclibre.app.domain.model.ImportConflict
import com.soniclibre.app.domain.model.Preset
import com.soniclibre.app.domain.model.PresetImport
import com.soniclibre.app.domain.repository.PresetRepository
import com.soniclibre.app.ui.common.containerViewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

/** What the backup dialog shows; null when nothing is shown. */
sealed interface PresetBackupDialog {
    data class Exported(val count: Int) : PresetBackupDialog
    data object ExportFailed : PresetBackupDialog

    /** The file was read; the user confirms before anything is written. */
    data class Review(
        val presets: List<ImportedPreset>,
        val rejected: List<RejectedPreset>,
        val conflicts: Int,
    ) : PresetBackupDialog

    data class Imported(val added: Int, val replaced: Int, val skipped: Int, val rejected: List<RejectedPreset>) : PresetBackupDialog

    /** Nothing could be imported; [reason] is null when the file could not be read at all. */
    data class ImportFailed(val reason: PresetFileResult.Reason?, val rejected: List<RejectedPreset> = emptyList()) :
        PresetBackupDialog
}

/**
 * Exports custom presets to, and imports them from, a JSON file chosen with the system file
 * picker. An import is validated and summarized first and only written after confirmation.
 */
class PresetBackupViewModel(
    private val presetRepository: PresetRepository,
    private val files: PresetFiles,
) : ViewModel() {

    val customCount: StateFlow<Int> = presetRepository.presets
        .map { list -> list.count { it is Preset.Custom } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _dialog = MutableStateFlow<PresetBackupDialog?>(null)
    val dialog: StateFlow<PresetBackupDialog?> = _dialog.asStateFlow()

    /** Suggested file name for the system "create document" screen. */
    fun suggestedFileName(): String = "soniclibre-presets-${LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)}.json"

    fun export(uri: Uri) {
        val presets = presetRepository.presets.value.filterIsInstance<Preset.Custom>()
        viewModelScope.launch {
            val text = PresetJson.encode(presets, BuildConfig.VERSION_NAME, Instant.now().toString())
            _dialog.value = if (files.write(uri, text)) {
                PresetBackupDialog.Exported(presets.size)
            } else {
                PresetBackupDialog.ExportFailed
            }
        }
    }

    fun import(uri: Uri) {
        viewModelScope.launch {
            val text = when (val read = files.read(uri)) {
                is PresetFiles.ReadResult.Text -> read.text
                PresetFiles.ReadResult.TooLarge -> {
                    _dialog.value = PresetBackupDialog.ImportFailed(PresetFileResult.Reason.TooLarge)
                    return@launch
                }
                PresetFiles.ReadResult.Failed -> {
                    _dialog.value = PresetBackupDialog.ImportFailed(null)
                    return@launch
                }
            }
            _dialog.value = when (val result = PresetJson.decode(text)) {
                is PresetFileResult.Failure -> PresetBackupDialog.ImportFailed(result.reason)
                is PresetFileResult.Success ->
                    if (result.presets.isEmpty()) {
                        PresetBackupDialog.ImportFailed(PresetFileResult.Reason.NoPresets, result.rejected)
                    } else {
                        val existing = presetRepository.presets.value.filterIsInstance<Preset.Custom>()
                        PresetBackupDialog.Review(
                            presets = result.presets,
                            rejected = result.rejected,
                            conflicts = PresetImport.conflictCount(result.presets.map { it.name }, existing),
                        )
                    }
            }
        }
    }

    fun confirmImport(conflict: ImportConflict) {
        val review = _dialog.value as? PresetBackupDialog.Review ?: return
        val existing = presetRepository.presets.value.filterIsInstance<Preset.Custom>()
        val plan = PresetImport.plan(
            imported = review.presets.map { it.name to it.curve },
            existing = existing,
            conflict = conflict,
            newId = { "custom." + UUID.randomUUID() },
        )
        presetRepository.applyImport(plan.actions)
        _dialog.value = PresetBackupDialog.Imported(plan.added, plan.replaced, plan.skipped, review.rejected)
    }

    fun dismiss() {
        _dialog.value = null
    }

    companion object {
        val Factory = containerViewModelFactory { PresetBackupViewModel(it.presetRepository, it.presetFiles) }
    }
}
