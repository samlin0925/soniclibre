// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class OutputDevicesTest {

    private val speaker = OutputDevice(OutputKind.Speaker, "Phone")
    private val buds = OutputDevice(OutputKind.Bluetooth, "Buds")
    private val car = OutputDevice(OutputKind.Bluetooth, "Car")
    private val wired = OutputDevice(OutputKind.Wired, null)

    private val base = EffectSettings(
        bandFrequenciesHz = listOf(62, 250, 1_000, 4_000, 16_000),
        bandLevels = listOf(0, 0, 0, 0, 0),
    )
    private val correction = HeadphoneCorrection("Buds", -3.0, listOf(ParametricFilter(FilterType.Peak, 1_000.0, 3.0, 1.0)))
    private val budsSettings = base.copy(
        bandLevels = listOf(300, 0, 0, 0, -200),
        preampMillibel = -200,
        selectedPresetId = BuiltInPreset.Rock.id,
        bassBoostEnabled = true,
        bassBoostStrength = 500,
        correction = correction,
        bassMillibel = 600,
        trebleMillibel = -150,
        balance = 30,
    )

    @Test
    fun selectActiveOutput_prefersExternalDevices() {
        assertEquals(buds, selectActiveOutput(listOf(speaker, wired, buds)))
        assertEquals(wired, selectActiveOutput(listOf(speaker, wired)))
        assertEquals(speaker, selectActiveOutput(listOf(speaker)))
        assertNull(selectActiveOutput(emptyList()))
    }

    @Test
    fun keys_nameOnlyDevicesThatHaveOne() {
        assertEquals("speaker", speaker.key)
        assertEquals("wired", OutputDevice(OutputKind.Wired, "Something").key)
        assertEquals("bluetooth:Buds", buds.key)
        assertNull(speaker.displayName)
        assertEquals("Buds", buds.displayName)
        assertNull(OutputDevice(OutputKind.Usb, " ").displayName)
    }

    @Test
    fun cleanOutputName_removesSystemMarkersAndBlanks() {
        assertEquals("ApplePie Rocket-3636", cleanOutputName("dontapplycevolumeApplePie Rocket-3636"))
        assertEquals("Buds", cleanOutputName("  DontApplyCeVolume Buds "))
        assertEquals("Buds", cleanOutputName(" Buds "))
        assertEquals("dontapply", cleanOutputName("dontapply"))
        assertNull(cleanOutputName("dontapplycevolume"))
        assertNull(cleanOutputName("  "))
        assertNull(cleanOutputName(null))
    }

    @Test
    fun disabled_onlyFollowsTheDevice() {
        val change = OutputProfiles().onOutputChanged(buds, budsSettings)
        assertSame(budsSettings, change.settings)
        assertEquals(buds, change.profiles.current)
        assertTrue(change.profiles.saved.isEmpty())
    }

    @Test
    fun enabled_eachDeviceKeepsItsOwnEq() {
        // Turned on while on the speaker with flat settings.
        var profiles = OutputProfiles(current = speaker).withEnabled(true, base)
        // Buds connect: a new device starts from the current settings.
        var change = profiles.onOutputChanged(buds, base)
        assertSame(base, change.settings)
        profiles = change.profiles
        // The user tunes the buds, then they disconnect: the speaker gets its flat EQ back.
        change = profiles.onOutputChanged(speaker, budsSettings)
        assertEquals(base.deviceEq(), change.settings.deviceEq())
        profiles = change.profiles
        // The buds come back with their own EQ and correction.
        change = profiles.onOutputChanged(buds, change.settings)
        assertEquals(budsSettings.deviceEq(), change.settings.deviceEq())
        assertEquals(correction, change.settings.correction)
        assertEquals(600, change.settings.bassMillibel)
        assertEquals(30, change.settings.balance)
        assertEquals(1, change.profiles.otherSavedCount)
    }

    @Test
    fun globalSettings_areNotSwapped() {
        val profiles = OutputProfiles(current = speaker).withEnabled(true, base)
            .onOutputChanged(buds, base).profiles
        val tuned = budsSettings.copy(equalizerEnabled = false, limiterEnabled = false, dynamicsBandCount = 5)
        val back = profiles.onOutputChanged(speaker, tuned).settings
        assertEquals(false, back.equalizerEnabled)
        assertEquals(false, back.limiterEnabled)
        assertEquals(5, back.dynamicsBandCount)
    }

    @Test
    fun sameDevice_changesNothing() {
        val profiles = OutputProfiles(current = buds).withEnabled(true, budsSettings)
        val change = profiles.onOutputChanged(buds, budsSettings)
        assertSame(profiles, change.profiles)
        assertSame(budsSettings, change.settings)
        assertSame(profiles, profiles.onOutputChanged(null, budsSettings).profiles)
    }

    @Test
    fun forgetOthers_keepsTheCurrentDevice() {
        var profiles = OutputProfiles(current = speaker).withEnabled(true, base)
        profiles = profiles.onOutputChanged(car, base).profiles
        profiles = profiles.onOutputChanged(buds, base).profiles
        assertEquals(2, profiles.otherSavedCount)
        profiles = profiles.forgetOthers(budsSettings)
        assertEquals(0, profiles.otherSavedCount)
        // Leaving the buds still saves them, and the forgotten speaker starts from their settings.
        val change = profiles.onOutputChanged(speaker, budsSettings)
        assertEquals(budsSettings.deviceEq(), change.settings.deviceEq())
        assertEquals(budsSettings.deviceEq(), change.profiles.saved.getValue(buds.key).eq)
    }
}
