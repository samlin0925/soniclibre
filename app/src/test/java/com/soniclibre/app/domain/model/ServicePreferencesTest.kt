// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServicePreferencesTest {

    @Test
    fun defaults_runInBackgroundButNoBootStart() {
        val defaults = ServicePreferences()
        assertTrue(defaults.runInBackground)
        assertFalse(defaults.startOnBoot)
        assertFalse(defaults.shouldStartOnBoot)
    }

    @Test
    fun bootStart_needsOptionAndNotStoppedByUser() {
        assertTrue(ServicePreferences(runInBackground = true, startOnBoot = true).shouldStartOnBoot)
        assertFalse(ServicePreferences(runInBackground = false, startOnBoot = true).shouldStartOnBoot)
        assertFalse(ServicePreferences(runInBackground = true, startOnBoot = false).shouldStartOnBoot)
    }
}
