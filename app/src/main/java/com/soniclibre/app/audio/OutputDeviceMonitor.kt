// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.audio

import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.soniclibre.app.domain.model.OutputDevice
import com.soniclibre.app.domain.model.OutputKind
import com.soniclibre.app.domain.model.cleanOutputName
import com.soniclibre.app.domain.model.selectActiveOutput

/**
 * Tells [onChanged] which output media most likely plays on (see [selectActiveOutput]) whenever
 * outputs are connected or disconnected, and once right after [start]. Needs no permission: only
 * the device type and product name are read, never addresses.
 */
internal class OutputDeviceMonitor(
    private val audioManager: AudioManager,
    private val onChanged: (OutputDevice?) -> Unit,
) {
    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = report()

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = report()
    }

    private var started = false

    /** Registering reports the current outputs through [callback] right away. */
    fun start() {
        if (started) return
        started = true
        audioManager.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
    }

    private fun report() {
        val devices = runCatching { audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }
            .onFailure { Log.w(TAG, "Reading audio outputs failed", it) }
            .getOrNull() ?: return
        onChanged(selectActiveOutput(devices.mapNotNull(::toOutputDevice)))
    }

    private fun toOutputDevice(info: AudioDeviceInfo): OutputDevice? {
        val kind = outputKind(info.type) ?: return null
        return OutputDevice(kind, cleanOutputName(info.productName?.toString()))
    }

    private fun outputKind(type: Int): OutputKind? = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> OutputKind.Speaker
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_LINE_ANALOG,
        AudioDeviceInfo.TYPE_LINE_DIGITAL,
        AudioDeviceInfo.TYPE_AUX_LINE,
        -> OutputKind.Wired
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_ACCESSORY,
        AudioDeviceInfo.TYPE_DOCK,
        -> OutputKind.Usb
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> OutputKind.Bluetooth
        AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_HDMI_ARC -> OutputKind.Hdmi
        else -> newerOutputKind(type)
    }

    /** Types added after API 26. Calls (SCO, earpiece, telephony) are deliberately not included. */
    private fun newerOutputKind(type: Int): OutputKind? = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && type == AudioDeviceInfo.TYPE_HEARING_AID -> OutputKind.Bluetooth
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER) -> OutputKind.Bluetooth
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && type == AudioDeviceInfo.TYPE_HDMI_EARC -> OutputKind.Hdmi
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && type == AudioDeviceInfo.TYPE_BLE_BROADCAST -> OutputKind.Bluetooth
        else -> null
    }

    private companion object {
        const val TAG = "SonicLibre"
    }
}
