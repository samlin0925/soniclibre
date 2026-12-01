// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeWidgetTest {

    private val flat = Preset.BuiltIn(BuiltInPreset.Flat)
    private val rock = Preset.BuiltIn(BuiltInPreset.Rock)
    private val mine = Preset.Custom("custom.1", "Mine", PresetCurve(listOf(1000), listOf(0)))
    private val presets = listOf(flat, rock, mine)

    private val running = AudioEffectsState.Disconnected.copy(
        status = EffectStatus.Active,
        equalizerEnabled = true,
        serviceRunning = true,
        connectionMode = ConnectionMode.Auto,
        effectTarget = EffectTarget.GlobalMix,
        globalSupport = GlobalSupport.Supported,
    )

    private fun session(id: Int, label: String?, pkg: String?, status: SessionStatus) =
        ConnectedSession(id, pkg, label, status)

    // ---- effectScope ----

    @Test
    fun scope_unsupportedWinsOverEverything() {
        assertEquals(EffectScope.Unsupported, running.copy(status = EffectStatus.Unsupported).effectScope())
    }

    @Test
    fun scope_stoppedServiceIsStopped_evenWithEqOn() {
        assertEquals(
            EffectScope.Stopped,
            running.copy(status = EffectStatus.Stopped, serviceRunning = false, effectTarget = null).effectScope(),
        )
    }

    @Test
    fun scope_eqOff() {
        assertEquals(EffectScope.EqualizerOff, running.copy(equalizerEnabled = false).effectScope())
    }

    @Test
    fun scope_globalConfirmedOnlyWhenSupported() {
        assertEquals(EffectScope.Global(confirmed = true), running.effectScope())
        assertEquals(
            EffectScope.Global(confirmed = false),
            running.copy(globalSupport = GlobalSupport.Unverified).effectScope(),
        )
    }

    @Test
    fun scope_globalWithoutControl_isNotReportedAsApplied() {
        assertEquals(EffectScope.Waiting, running.copy(status = EffectStatus.NoControl).effectScope())
    }

    @Test
    fun scope_appsCountsOnlyActiveSessions() {
        val state = running.copy(
            effectTarget = EffectTarget.AppSessions,
            globalSupport = GlobalSupport.Unsupported,
            sessions = listOf(
                session(1, null, "com.example.lost", SessionStatus.NoControl),
                session(2, "Player", "com.example.player", SessionStatus.Active),
                session(3, null, "com.example.podcast", SessionStatus.Active),
            ),
        )
        assertEquals(EffectScope.Apps(firstApp = "Player", count = 2), state.effectScope())
    }

    @Test
    fun scope_appsFallsBackToPackageThenNull() {
        val base = running.copy(effectTarget = EffectTarget.AppSessions, globalSupport = null)
        assertEquals(
            EffectScope.Apps("com.example.player", 1),
            base.copy(sessions = listOf(session(1, null, "com.example.player", SessionStatus.Active))).effectScope(),
        )
        assertEquals(
            EffectScope.Apps(null, 1),
            base.copy(sessions = listOf(session(1, null, null, SessionStatus.Active))).effectScope(),
        )
    }

    @Test
    fun scope_appSessionsWithNothingActive_isWaiting() {
        val state = running.copy(status = EffectStatus.NotConnected, effectTarget = EffectTarget.AppSessions)
        assertEquals(EffectScope.Waiting, state.effectScope())
    }

    // ---- PresetCycle ----

    @Test
    fun cycle_wrapsAroundAtBothEnds() {
        assertEquals(mine to rock, PresetCycle.neighbors(presets, flat.id))
        assertEquals(flat to mine, PresetCycle.neighbors(presets, rock.id))
        assertEquals(rock to flat, PresetCycle.neighbors(presets, mine.id))
    }

    @Test
    fun cycle_noOrUnknownSelection_startsAtTheEnds() {
        assertEquals(mine to flat, PresetCycle.neighbors(presets, null))
        assertEquals(mine to flat, PresetCycle.neighbors(presets, "custom.deleted"))
    }

    @Test
    fun cycle_singleAndEmptyLists() {
        assertEquals(flat to flat, PresetCycle.neighbors(listOf(flat), flat.id))
        assertEquals(null to null, PresetCycle.neighbors(emptyList(), null))
    }

    // ---- homeWidgetState ----

    @Test
    fun state_namesSelectedPresets() {
        assertEquals(
            PresetLabel.BuiltIn(BuiltInPreset.Rock),
            homeWidgetState(running.copy(selectedPresetId = rock.id), presets, false, false).preset,
        )
        assertEquals(
            PresetLabel.Custom("Mine"),
            homeWidgetState(running.copy(selectedPresetId = mine.id), presets, false, false).preset,
        )
        assertEquals(PresetLabel.None, homeWidgetState(running, presets, false, false).preset)
    }

    @Test
    fun state_modifiedOnlyWithASelectedPreset() {
        assertTrue(homeWidgetState(running.copy(selectedPresetId = rock.id, isModified = true), presets, false, false).presetModified)
        assertFalse(homeWidgetState(running.copy(selectedPresetId = null, isModified = true), presets, false, false).presetModified)
    }

    @Test
    fun state_buttonTargets() {
        val state = homeWidgetState(running.copy(selectedPresetId = rock.id), presets, false, false)
        assertEquals(flat.id, state.previousPresetId)
        assertEquals(mine.id, state.nextPresetId)
    }

    @Test
    fun state_panelNeedsPermissionAndRunningService() {
        assertNull(homeWidgetState(running, presets, floatingPanelEnabled = true, overlayGranted = false).floatingPanelShown)
        assertEquals(true, homeWidgetState(running, presets, floatingPanelEnabled = true, overlayGranted = true).floatingPanelShown)
        assertEquals(false, homeWidgetState(running, presets, floatingPanelEnabled = false, overlayGranted = true).floatingPanelShown)
        val stopped = running.copy(serviceRunning = false, status = EffectStatus.Stopped)
        assertEquals(false, homeWidgetState(stopped, presets, floatingPanelEnabled = true, overlayGranted = true).floatingPanelShown)
    }

    @Test
    fun state_ignoresBandLevels_soSliderDragsDoNotRedraw() {
        val a = running.copy(bands = listOf(EqualizerBand(1000, 0)))
        val b = running.copy(bands = listOf(EqualizerBand(1000, 300)))
        assertEquals(homeWidgetState(a, presets, false, false), homeWidgetState(b, presets, false, false))
    }

    @Test
    fun state_unsupportedDevice() {
        assertFalse(homeWidgetState(running.copy(status = EffectStatus.Unsupported), presets, false, false).supported)
    }
}
