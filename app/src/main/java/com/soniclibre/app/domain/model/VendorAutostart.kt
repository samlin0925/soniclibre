// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

/** An Activity in another app, by package and class name. */
data class ComponentRef(val packageName: String, val className: String)

/**
 * Vendor screens where the user allows an app to auto-start / run in the background. These
 * vendors stop background apps (including foreground services) or drop BOOT_COMPLETED unless the
 * user allows it there. The screens are not public APIs and move between system versions, so
 * every candidate may be missing; callers try them in order and fall back to the app details.
 *
 * None of the entries has been verified on a device yet (see .ai/TASKS.md).
 */
object VendorAutostart {

    private val xiaomi = listOf(
        ComponentRef("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
    )
    private val huawei = listOf(
        ComponentRef("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        ComponentRef("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
    )
    private val oppo = listOf(
        ComponentRef("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
        ComponentRef("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
        ComponentRef("com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity"),
    )
    private val vivo = listOf(
        ComponentRef("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
        ComponentRef("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
    )
    private val samsung = listOf(
        ComponentRef("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
    )
    private val asus = listOf(
        ComponentRef("com.asus.mobilemanager", "com.asus.mobilemanager.autostart.AutoStartActivity"),
    )

    /** Candidates for `Build.MANUFACTURER` (any case); empty for vendors without such a screen. */
    fun candidatesFor(manufacturer: String): List<ComponentRef> = when (manufacturer.trim().lowercase()) {
        "xiaomi", "redmi", "poco" -> xiaomi
        "huawei", "honor" -> huawei
        "oppo", "realme", "oneplus" -> oppo
        "vivo", "iqoo" -> vivo
        "samsung" -> samsung
        "asus" -> asus
        else -> emptyList()
    }
}
