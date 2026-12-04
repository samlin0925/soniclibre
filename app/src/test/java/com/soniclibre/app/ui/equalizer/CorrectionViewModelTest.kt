// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.equalizer

import com.soniclibre.app.domain.model.AutoEqFile
import com.soniclibre.app.ui.FakeAudioEffectsRepository
import com.soniclibre.app.ui.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CorrectionViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val effects = FakeAudioEffectsRepository()
    private val viewModel = CorrectionViewModel(effects, files = null)

    @Test
    fun validFile_isAppliedAndNamedAfterTheFile() {
        viewModel.importText("Preamp: -2 dB\nFilter 1: ON PK Fc 100 Hz Gain 2 dB Q 1", "Buds Pro ParametricEQ.txt")
        val correction = effects.state.value.correction
        assertEquals("Buds Pro", correction?.name)
        assertEquals(CorrectionMessage.Imported("Buds Pro"), viewModel.message.value)
        assertTrue(effects.state.value.correctionEnabled)
    }

    @Test
    fun invalidFile_keepsTheCurrentCorrection() {
        viewModel.importText("Filter 1: ON PK Fc 100 Hz Gain 2 dB Q 1", "A.txt")
        viewModel.importText("Filter 1: ON LP Fc 100 Hz", "B.txt")
        assertEquals("A", effects.state.value.correction?.name)
        assertEquals(CorrectionMessage.Invalid(AutoEqFile.Error.UnsupportedFilter, 1), viewModel.message.value)
    }

    @Test
    fun remove_clearsCorrectionAndMessage() {
        viewModel.importText("Filter 1: ON PK Fc 100 Hz Gain 2 dB Q 1", null)
        assertEquals(CorrectionViewModel.FALLBACK_NAME, effects.state.value.correction?.name)
        viewModel.remove()
        assertNull(effects.state.value.correction)
        assertNull(viewModel.message.value)
    }

    @Test
    fun sharedText_waitsForConfirmation() {
        viewModel.importText("Filter 1: ON PK Fc 100 Hz Gain 2 dB Q 1", "Old.txt")
        viewModel.receiveText("Filter 1: ON PK Fc 200 Hz Gain 3 dB Q 1")
        val incoming = viewModel.incoming.value as IncomingCorrection.Ready
        assertEquals("Old", incoming.replaces)
        assertEquals("Old", effects.state.value.correction?.name)

        viewModel.confirmIncoming()
        assertEquals(CorrectionViewModel.FALLBACK_NAME, effects.state.value.correction?.name)
        assertEquals(CorrectionMessage.Imported(CorrectionViewModel.FALLBACK_NAME), viewModel.message.value)
        assertNull(viewModel.incoming.value)
    }

    @Test
    fun sharedText_dismissedIsNotApplied() {
        viewModel.receiveText("Filter 1: ON PK Fc 200 Hz Gain 3 dB Q 1")
        assertNull((viewModel.incoming.value as IncomingCorrection.Ready).replaces)
        viewModel.dismissIncoming()
        viewModel.confirmIncoming()
        assertNull(effects.state.value.correction)
        assertNull(viewModel.incoming.value)
    }

    @Test
    fun sharedText_invalidOrTooLarge_reportsWithoutApplying() {
        viewModel.receiveText("https://autoeq.app")
        assertEquals(
            IncomingCorrection.Failed(CorrectionMessage.Invalid(AutoEqFile.Error.NoFilters, null)),
            viewModel.incoming.value,
        )
        viewModel.receiveText("x".repeat(AutoEqFile.MAX_FILE_BYTES + 1))
        assertEquals(IncomingCorrection.Failed(CorrectionMessage.TooLarge), viewModel.incoming.value)
        viewModel.confirmIncoming()
        assertNull(effects.state.value.correction)
    }
}
