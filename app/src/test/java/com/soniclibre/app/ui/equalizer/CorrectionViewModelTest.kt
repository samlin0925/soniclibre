// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.equalizer

import com.soniclibre.app.domain.model.AutoEqFile
import com.soniclibre.app.domain.model.CorrectionComparison
import com.soniclibre.app.domain.model.CorrectionSource
import com.soniclibre.app.ui.FakeAudioEffectsRepository
import com.soniclibre.app.ui.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CorrectionViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val effects = FakeAudioEffectsRepository()
    private var clock = 1_000L
    private val viewModel = CorrectionViewModel(effects, files = null, now = { clock })

    private val hd650 = "Preamp: -6.2 dB\nFilter 1: ON LSC Fc 105 Hz Gain 6 dB Q 0.7\nFilter 2: ON PK Fc 1000 Hz Gain 3 dB Q 1"
    private val hd650Updated = "Preamp: -6.5 dB\nFilter 1: ON LSC Fc 105 Hz Gain 6 dB Q 0.7\nFilter 2: ON PK Fc 1000 Hz Gain 2.5 dB Q 1"

    @Test
    fun validFile_isAppliedNamedAfterTheFileWithItsSource() {
        viewModel.importText("Preamp: -2 dB\nFilter 1: ON PK Fc 100 Hz Gain 2 dB Q 1", "Buds Pro ParametricEQ.txt", 900L)
        val correction = effects.state.value.correction
        assertEquals("Buds Pro", correction?.name)
        assertEquals(CorrectionSource("Buds Pro ParametricEQ.txt", 1_000L, 900L), correction?.source)
        assertEquals(CorrectionMessage.Imported("Buds Pro"), viewModel.message.value)
        assertTrue(effects.state.value.correctionEnabled)
        assertTrue(effects.state.value.correctionFeatureEnabled)
    }

    @Test
    fun invalidFile_keepsTheCurrentCorrection() {
        viewModel.importText("Filter 1: ON PK Fc 100 Hz Gain 2 dB Q 1", "A.txt")
        viewModel.importText("Filter 1: ON LP Fc 100 Hz", "B.txt")
        assertEquals("A", effects.state.value.correction?.name)
        assertEquals(CorrectionMessage.Invalid(AutoEqFile.Error.UnsupportedFilter, 1), viewModel.message.value)
        assertTrue(viewModel.message.value!!.isError)
    }

    @Test
    fun remove_clearsCorrectionAndMessage() {
        viewModel.importText("Filter 1: ON PK Fc 100 Hz Gain 2 dB Q 1", null)
        assertEquals(AutoEqFile.UNNAMED, effects.state.value.correction?.name)
        viewModel.remove()
        assertNull(effects.state.value.correction)
        assertNull(viewModel.message.value)
    }

    @Test
    fun reimportingTheSameFile_reportsNoUpdateAndRecordsTheCheck() {
        viewModel.importText(hd650, "HD 650 ParametricEQ.txt", 900L)
        viewModel.setEnabled(false)
        clock = 5_000L
        viewModel.importText(hd650, "HD 650 ParametricEQ (1).txt", 4_000L)

        assertEquals(CorrectionMessage.NoUpdate("HD 650"), viewModel.message.value)
        val state = effects.state.value
        assertEquals(CorrectionSource("HD 650 ParametricEQ.txt", 1_000L, 4_000L, 5_000L), state.correction?.source)
        // The user's switch is left alone: nothing about the sound changed.
        assertFalse(state.correctionEnabled)
    }

    @Test
    fun newerFileForTheSameHeadphones_isAppliedAndDescribed() {
        viewModel.importText(hd650, "HD 650 ParametricEQ.txt")
        clock = 5_000L
        viewModel.importText(hd650Updated, "HD 650 ParametricEQ (1).txt")

        assertEquals(
            CorrectionMessage.Updated("HD 650", CorrectionComparison.Updated(-620, -650, 1)),
            viewModel.message.value,
        )
        assertEquals(-650, effects.state.value.correction?.preampMillibel)
        assertEquals(5_000L, effects.state.value.correction?.source?.importedAtMillis)
    }

    @Test
    fun fileForOtherHeadphones_namesTheOneReplaced() {
        viewModel.importText(hd650, "HD 650 ParametricEQ.txt")
        viewModel.importText("Filter 1: ON PK Fc 200 Hz Gain 3 dB Q 1", "Sony WH-1000XM4 ParametricEQ.txt")
        assertEquals(CorrectionMessage.Replaced("HD 650", "Sony WH-1000XM4"), viewModel.message.value)
    }

    @Test
    fun sharedText_waitsForConfirmationAndKeepsTheHeadphonesName() {
        viewModel.importText(hd650, "HD 650 ParametricEQ.txt")
        viewModel.receiveText(hd650Updated)
        val incoming = viewModel.incoming.value as IncomingCorrection.Ready
        assertEquals(CorrectionComparison.Updated(-620, -650, 1), incoming.comparison)
        assertFalse(incoming.turnsFeatureOn)
        assertEquals(-620, effects.state.value.correction?.preampMillibel)

        viewModel.confirmIncoming()
        assertEquals("HD 650", effects.state.value.correction?.name)
        assertEquals(-650, effects.state.value.correction?.preampMillibel)
        assertNull(viewModel.incoming.value)
    }

    @Test
    fun sharedSameFile_needsNoConfirmationAndRecordsTheCheck() {
        viewModel.importText(hd650, "HD 650 ParametricEQ.txt")
        clock = 7_000L
        viewModel.receiveText(hd650)
        assertEquals(CorrectionComparison.Same, (viewModel.incoming.value as IncomingCorrection.Ready).comparison)
        assertEquals(7_000L, effects.state.value.correction?.source?.checkedAtMillis)
    }

    @Test
    fun incomingWhileFeatureOff_saysItTurnsOnAndDoesSo() {
        viewModel.receiveText("Filter 1: ON PK Fc 200 Hz Gain 3 dB Q 1")
        val incoming = viewModel.incoming.value as IncomingCorrection.Ready
        assertEquals(CorrectionComparison.New, incoming.comparison)
        assertTrue(incoming.turnsFeatureOn)
        assertFalse(effects.state.value.correctionFeatureEnabled)

        viewModel.confirmIncoming()
        assertTrue(effects.state.value.correctionFeatureEnabled)
    }

    @Test
    fun sharedText_dismissedIsNotApplied() {
        viewModel.receiveText("Filter 1: ON PK Fc 200 Hz Gain 3 dB Q 1")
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
