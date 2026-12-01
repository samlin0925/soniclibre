// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

// Top-level build file. Plugins are declared here and applied in modules.
// Declaring the Kotlin compose/serialization plugins also aligns the Kotlin Gradle Plugin
// used by AGP's built-in Kotlin support to the same version.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.license.report) apply false
}
