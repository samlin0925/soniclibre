// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.equalizer

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soniclibre.app.data.PresetFiles
import com.soniclibre.app.domain.model.AudioEffectsState
import com.soniclibre.app.domain.model.AutoEqFile
import com.soniclibre.app.domain.model.CorrectionComparison
import com.soniclibre.app.domain.model.CorrectionSource
import com.soniclibre.app.domain.model.HeadphoneCorrection
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import com.soniclibre.app.ui.common.containerViewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Outcome of the last import, shown in the headphone correction card until dismissed. */
sealed interface CorrectionMessage {
    /** A first correction. */
    data class Imported(val name: String) : CorrectionMessage

    /** A newer file for the same headphones replaced the curve. */
    data class Updated(val name: String, val change: CorrectionComparison.Updated) : CorrectionMessage

    /** A file for other headphones replaced [previousName]. */
    data class Replaced(val previousName: String, val name: String) : CorrectionMessage

    /** The file holds the curve already in use: nothing changed, only the check time was recorded. */
    data class NoUpdate(val name: String) : CorrectionMessage

    data class Invalid(val error: AutoEqFile.Error, val line: Int?) : CorrectionMessage

    data object TooLarge : CorrectionMessage

    data object ReadFailed : CorrectionMessage

    val isError: Boolean get() = this is Invalid || this == TooLarge || this == ReadFailed
}

/**
 * A file another app opened or shared with SonicLibre. Never applied until the user confirms, so
 * another app cannot change the sound on its own.
 */
sealed interface IncomingCorrection {
    /**
     * [comparison] tells what importing would change ([CorrectionComparison.Same] needs no import);
     * [turnsFeatureOn] when Settings → Headphone correction is off and importing turns it on.
     */
    data class Ready(
        val correction: HeadphoneCorrection,
        val comparison: CorrectionComparison,
        val turnsFeatureOn: Boolean,
    ) : IncomingCorrection

    /** [message] is always an error. */
    data class Failed(val message: CorrectionMessage) : IncomingCorrection
}

/**
 * Imports AutoEq files into the headphone correction; the effect itself is owned by the repository.
 * Every import is compared with the current correction, so downloading the file again tells the
 * user whether AutoEq updated it (the app has no network access to check by itself).
 */
class CorrectionViewModel(
    private val effects: AudioEffectsRepository,
    private val files: PresetFiles?,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    val effectsState: StateFlow<AudioEffectsState> = effects.state

    private val _message = MutableStateFlow<CorrectionMessage?>(null)
    val message: StateFlow<CorrectionMessage?> = _message.asStateFlow()

    private val _incoming = MutableStateFlow<IncomingCorrection?>(null)
    val incoming: StateFlow<IncomingCorrection?> = _incoming.asStateFlow()

    /** Imports a file the user picked in the card; applied at once unless it is unchanged. */
    fun import(uri: Uri) {
        viewModelScope.launch { readFile(uri).let(::applyParsed) }
    }

    /** Parses [text] (from a file named [fileName], modified at [fileModifiedAtMillis]) and applies it when valid. */
    fun importText(text: String, fileName: String?, fileModifiedAtMillis: Long? = null) =
        applyParsed(parse(text, fileName, fileModifiedAtMillis))

    /** A file opened or shared from another app: read and checked, then waits for [confirmIncoming]. */
    fun receive(uri: Uri) {
        viewModelScope.launch { readFile(uri).let(::holdParsed) }
    }

    /** Text shared from another app (the file's content rather than the file itself). */
    fun receiveText(text: String) = holdParsed(
        if (text.encodeToByteArray().size > AutoEqFile.MAX_FILE_BYTES) {
            Parsed.Error(CorrectionMessage.TooLarge)
        } else {
            parse(text, null, null)
        },
    )

    fun confirmIncoming() {
        val ready = _incoming.value as? IncomingCorrection.Ready ?: return
        _incoming.value = null
        apply(ready.correction, ready.comparison)
    }

    fun dismissIncoming() {
        _incoming.value = null
    }

    private sealed interface Parsed {
        data class Valid(val correction: HeadphoneCorrection) : Parsed
        data class Error(val message: CorrectionMessage) : Parsed
    }

    private suspend fun readFile(uri: Uri): Parsed {
        val files = files ?: return Parsed.Error(CorrectionMessage.ReadFailed)
        val fileName = files.displayName(uri)
        return when (val read = files.read(uri, AutoEqFile.MAX_FILE_BYTES)) {
            is PresetFiles.ReadResult.Text -> parse(read.text, fileName, files.lastModified(uri))
            PresetFiles.ReadResult.TooLarge -> Parsed.Error(CorrectionMessage.TooLarge)
            PresetFiles.ReadResult.Failed -> Parsed.Error(CorrectionMessage.ReadFailed)
        }
    }

    private fun parse(text: String, fileName: String?, fileModifiedAtMillis: Long?): Parsed {
        val name = AutoEqFile.nameFromFileName(fileName)
        return when (val result = AutoEqFile.parse(text, name)) {
            is AutoEqFile.Result.Success -> Parsed.Valid(
                result.correction.copy(source = CorrectionSource(fileName, now(), fileModifiedAtMillis)),
            )
            is AutoEqFile.Result.Failure -> Parsed.Error(CorrectionMessage.Invalid(result.error, result.line))
        }
    }

    private fun applyParsed(parsed: Parsed) {
        when (parsed) {
            is Parsed.Valid -> apply(parsed.correction, compare(parsed.correction))
            is Parsed.Error -> _message.value = parsed.message
        }
    }

    private fun holdParsed(parsed: Parsed) {
        _incoming.value = when (parsed) {
            is Parsed.Valid -> {
                val comparison = compare(parsed.correction)
                // Nothing to confirm: only the check time is recorded, the sound stays the same.
                if (comparison == CorrectionComparison.Same) recordCheck(parsed.correction)
                IncomingCorrection.Ready(
                    parsed.correction,
                    comparison,
                    turnsFeatureOn = !effects.state.value.correctionFeatureEnabled,
                )
            }
            is Parsed.Error -> IncomingCorrection.Failed(parsed.message)
        }
    }

    private fun compare(incoming: HeadphoneCorrection) = CorrectionComparison.of(effects.state.value.correction, incoming)

    private fun apply(correction: HeadphoneCorrection, comparison: CorrectionComparison) {
        val current = effects.state.value.correction
        _message.value = when (comparison) {
            CorrectionComparison.Same -> {
                recordCheck(correction)
                // Re-importing an unchanged file still counts as turning the feature on.
                if (!effects.state.value.correctionFeatureEnabled) effects.setCorrectionFeatureEnabled(true)
                CorrectionMessage.NoUpdate(current?.name ?: correction.name)
            }
            CorrectionComparison.New -> CorrectionMessage.Imported(correction.name).also { effects.setHeadphoneCorrection(correction) }
            is CorrectionComparison.Updated -> {
                // A shared text has no name: keep the headphones' name.
                val named = if (correction.name == AutoEqFile.UNNAMED && current != null) correction.copy(name = current.name) else correction
                effects.setHeadphoneCorrection(named)
                CorrectionMessage.Updated(named.name, comparison)
            }
            is CorrectionComparison.OtherHeadphones -> {
                effects.setHeadphoneCorrection(correction)
                CorrectionMessage.Replaced(comparison.currentName, correction.name)
            }
        }
    }

    /** The current curve was imported again unchanged: remember when, and the newest file date. */
    private fun recordCheck(incoming: HeadphoneCorrection) {
        val current = effects.state.value.correction ?: return
        val checked = incoming.source ?: return
        val source = current.source?.let {
            it.copy(
                checkedAtMillis = checked.importedAtMillis,
                fileModifiedAtMillis = checked.fileModifiedAtMillis ?: it.fileModifiedAtMillis,
            )
        } ?: checked
        effects.setCorrectionSource(source)
    }

    fun setEnabled(enabled: Boolean) = effects.setCorrectionEnabled(enabled)

    fun remove() {
        _message.value = null
        effects.setHeadphoneCorrection(null)
    }

    fun dismissMessage() {
        _message.value = null
    }

    companion object {
        val Factory = containerViewModelFactory { CorrectionViewModel(it.audioEffectsRepository, it.presetFiles) }
    }
}
