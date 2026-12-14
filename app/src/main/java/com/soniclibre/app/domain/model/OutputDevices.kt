// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

/** Kinds of audio outputs that can get their own EQ. Calls, earpiece and remote outputs are not included. */
enum class OutputKind { Speaker, Wired, Usb, Bluetooth, Hdmi }

/**
 * An audio output as far as Android tells apps: its kind and product name. Bluetooth MAC addresses
 * are hidden from apps on newer Android, so the product name identifies a device. Wired headphones
 * have no reliable name, so all of them share one entry, as do built-in speakers.
 */
data class OutputDevice(val kind: OutputKind, val name: String?) {
    val key: String
        get() = when (kind) {
            OutputKind.Speaker, OutputKind.Wired -> kind.name.lowercase()
            else -> kind.name.lowercase() + ":" + name.orEmpty().trim()
        }

    /** The name worth showing; null for kinds named by type only, or when unknown. */
    val displayName: String?
        get() = when (kind) {
            OutputKind.Speaker, OutputKind.Wired -> null
            else -> name?.trim()?.takeIf { it.isNotEmpty() }
        }
}

/**
 * The product name as worth keeping: trimmed, without markers some systems put in front of it
 * (HyperOS reports a Bluetooth device "Name" as "dontapplycevolumeName"), and null when empty.
 * Applied to stored names too, so devices saved before the marker was removed keep their EQ.
 */
fun cleanOutputName(raw: String?): String? {
    var name = raw?.trim() ?: return null
    for (marker in NAME_MARKERS) {
        if (name.startsWith(marker, ignoreCase = true)) name = name.substring(marker.length).trim()
    }
    return name.takeIf { it.isNotEmpty() }
}

private val NAME_MARKERS = listOf("dontapplycevolume")

/**
 * The output media most likely plays on, from the outputs currently connected. Android routes media
 * to an external device over the built-in speaker; when several are connected, Bluetooth and USB
 * are the ones a user connected most deliberately. Null when no supported output is present.
 */
fun selectActiveOutput(devices: List<OutputDevice>): OutputDevice? =
    OUTPUT_PRIORITY.firstNotNullOfOrNull { kind -> devices.lastOrNull { it.kind == kind } }

private val OUTPUT_PRIORITY = listOf(
    OutputKind.Bluetooth,
    OutputKind.Usb,
    OutputKind.Wired,
    OutputKind.Hdmi,
    OutputKind.Speaker,
)

/**
 * The part of [EffectSettings] each output device keeps for itself: the curve, preamp, preset,
 * Bass Boost / Virtualizer, headphone correction, tone controls and balance. The EQ switch, limiter, band count, engine and
 * connection mode stay global.
 */
data class DeviceEq(
    val bandFrequenciesHz: List<Int>,
    val bandLevels: List<Int>,
    val preampMillibel: Int,
    val selectedPresetId: String?,
    val isModified: Boolean,
    val bassBoostEnabled: Boolean,
    val bassBoostStrength: Int,
    val virtualizerEnabled: Boolean,
    val virtualizerStrength: Int,
    val correction: HeadphoneCorrection?,
    val correctionEnabled: Boolean,
    val bassMillibel: Int = 0,
    val trebleMillibel: Int = 0,
    val balance: Int = 0,
)

fun EffectSettings.deviceEq() = DeviceEq(
    bandFrequenciesHz = bandFrequenciesHz,
    bandLevels = bandLevels,
    preampMillibel = preampMillibel,
    selectedPresetId = selectedPresetId,
    isModified = isModified,
    bassBoostEnabled = bassBoostEnabled,
    bassBoostStrength = bassBoostStrength,
    virtualizerEnabled = virtualizerEnabled,
    virtualizerStrength = virtualizerStrength,
    correction = correction,
    correctionEnabled = correctionEnabled,
    bassMillibel = bassMillibel,
    trebleMillibel = trebleMillibel,
    balance = balance,
)

/** Takes over [eq]; the caller fits the curve to the active engine. */
fun EffectSettings.withDeviceEq(eq: DeviceEq): EffectSettings = copy(
    bandFrequenciesHz = eq.bandFrequenciesHz,
    bandLevels = eq.bandLevels,
    preampMillibel = eq.preampMillibel,
    selectedPresetId = eq.selectedPresetId,
    isModified = eq.isModified,
    bassBoostEnabled = eq.bassBoostEnabled,
    virtualizerEnabled = eq.virtualizerEnabled,
    correction = eq.correction,
    correctionEnabled = eq.correctionEnabled,
).withBassBoostStrength(eq.bassBoostStrength).withVirtualizerStrength(eq.virtualizerStrength)
    .withBass(eq.bassMillibel).withTreble(eq.trebleMillibel).withBalance(eq.balance)

data class SavedOutput(val device: OutputDevice, val eq: DeviceEq)

/**
 * "Remember the EQ for each output device" (off by default).
 *
 * The live [EffectSettings] always belong to [current]; [saved] holds the other devices'
 * settings, and the current device's as of the last switch. When the output changes, the live
 * settings are saved for the device being left and the new device's are loaded; a device seen for
 * the first time starts from the current settings.
 */
data class OutputProfiles(
    val enabled: Boolean = false,
    /** The device the live settings belong to; null before any supported output was seen. */
    val current: OutputDevice? = null,
    val saved: Map<String, SavedOutput> = emptyMap(),
) {
    /** Result of a change: what to keep, and the settings to use (same instance when unchanged). */
    data class Change(val profiles: OutputProfiles, val settings: EffectSettings)

    /** The active output became [device] (null: no supported output, nothing changes). */
    fun onOutputChanged(device: OutputDevice?, settings: EffectSettings): Change {
        if (device == null || device == current) return Change(this, settings)
        // Same key, new name spelling (e.g. trailing spaces): just follow it.
        if (device.key == current?.key || !enabled) return Change(copy(current = device), settings)
        val withLeft = saveCurrent(settings)
        val next = withLeft.saved[device.key]
        val nextSettings = next?.let { settings.withDeviceEq(it.eq) } ?: settings
        val saved = withLeft.saved + (device.key to SavedOutput(device, nextSettings.deviceEq()))
        return Change(withLeft.copy(current = device, saved = saved), nextSettings)
    }

    /** Turning it on keeps the current settings for the current device. */
    fun withEnabled(enabled: Boolean, settings: EffectSettings): OutputProfiles {
        if (enabled == this.enabled) return this
        val switched = copy(enabled = enabled)
        return if (enabled) switched.saveCurrent(settings) else switched
    }

    /** Forgets every other device; the current one keeps the live settings. */
    fun forgetOthers(settings: EffectSettings): OutputProfiles = copy(saved = emptyMap()).saveCurrent(settings)

    /** Saved devices other than the current one. */
    val otherSavedCount: Int get() = saved.keys.count { it != current?.key }

    private fun saveCurrent(settings: EffectSettings): OutputProfiles {
        val device = current ?: return this
        return copy(saved = saved + (device.key to SavedOutput(device, settings.deviceEq())))
    }
}
