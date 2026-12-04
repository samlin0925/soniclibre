// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.equalizer

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soniclibre.app.data.PresetFiles
import com.soniclibre.app.domain.model.AudioEffectsState
import com.soniclibre.app.domain.model.AutoEqFile
import com.soniclibre.app.domain.model.HeadphoneCorrection
import com.soniclibre.app.domain.repository.AudioEffectsRepository
import com.soniclibre.app.ui.common.containerViewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Outcome of the last import, shown in the headphone correction card until dismissed. */
sealed interface CorrectionMessage {
    data class Imported(val name: String) : CorrectionMessage

    data class Invalid(val error: AutoEqFile.Error, val line: Int?) : CorrectionMessage

    data object TooLarge : CorrectionMessage

    data object ReadFailed : CorrectionMessage
}

/**
 * A file another app opened or shared with SonicLibre. Never applied until the user confirms, so
 * another app cannot change the sound on its own.
 */
sealed interface IncomingCorrection {
    /** [replaces] is the name of the correction it would replace, if any. */
    data class Ready(val correction: HeadphoneCorrection, val replaces: String?) : IncomingCorrection

    /** [message] is never [CorrectionMessage.Imported]. */
    data class Failed(val message: CorrectionMessage) : IncomingCorrection
}

/** Imports AutoEq files into the headphone correction; the effect itself is owned by the repository. */
class CorrectionViewModel(
    private val effects: AudioEffectsRepository,
    private val files: PresetFiles?,
) : ViewModel() {

    val effectsState: StateFlow<AudioEffectsState> = effects.state

    private val _message = MutableStateFlow<CorrectionMessage?>(null)
    val message: StateFlow<CorrectionMessage?> = _message.asStateFlow()

    private val _incoming = MutableStateFlow<IncomingCorrection?>(null)
    val incoming: StateFlow<IncomingCorrection?> = _incoming.asStateFlow()

    /** Imports a file the user picked in the card; applied at once. */
    fun import(uri: Uri) {
        viewModelScope.launch { readFile(uri).let(::applyParsed) }
    }

    /** Parses [text] (from a file named [fileName]) and applies it when valid. */
    fun importText(text: String, fileName: String?) = applyParsed(parse(text, fileName))

    /** A file opened or shared from another app: read and checked, then waits for [confirmIncoming]. */
    fun receive(uri: Uri) {
        viewModelScope.launch { readFile(uri).let(::holdParsed) }
    }

    /** Text shared from another app (the file's content rather than the file itself). */
    fun receiveText(text: String) = holdParsed(
        if (text.encodeToByteArray().size > AutoEqFile.MAX_FILE_BYTES) Parsed.Error(CorrectionMessage.TooLarge) else parse(text, null),
    )

    fun confirmIncoming() {
        val ready = _incoming.value as? IncomingCorrection.Ready ?: return
        _incoming.value = null
        effects.setHeadphoneCorrection(ready.correction)
        _message.value = CorrectionMessage.Imported(ready.correction.name)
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
            is PresetFiles.ReadResult.Text -> parse(read.text, fileName)
            PresetFiles.ReadResult.TooLarge -> Parsed.Error(CorrectionMessage.TooLarge)
            PresetFiles.ReadResult.Failed -> Parsed.Error(CorrectionMessage.ReadFailed)
        }
    }

    private fun parse(text: String, fileName: String?): Parsed {
        val name = AutoEqFile.nameFromFileName(fileName, fallback = FALLBACK_NAME)
        return when (val result = AutoEqFile.parse(text, name)) {
            is AutoEqFile.Result.Success -> Parsed.Valid(result.correction)
            is AutoEqFile.Result.Failure -> Parsed.Error(CorrectionMessage.Invalid(result.error, result.line))
        }
    }

    private fun applyParsed(parsed: Parsed) {
        _message.value = when (parsed) {
            is Parsed.Valid -> {
                effects.setHeadphoneCorrection(parsed.correction)
                CorrectionMessage.Imported(parsed.correction.name)
            }
            is Parsed.Error -> parsed.message
        }
    }

    private fun holdParsed(parsed: Parsed) {
        _incoming.value = when (parsed) {
            is Parsed.Valid -> IncomingCorrection.Ready(parsed.correction, replaces = effects.state.value.correction?.name)
            is Parsed.Error -> IncomingCorrection.Failed(parsed.message)
        }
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
        /** Used when the file name tells nothing; AutoEq is a proper name, not translated. */
        const val FALLBACK_NAME = "AutoEq"

        val Factory = containerViewModelFactory { CorrectionViewModel(it.audioEffectsRepository, it.presetFiles) }
    }
}
