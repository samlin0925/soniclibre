// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class GlobalOutputTest {

    // ---- evaluateGlobalSupport ----

    @Test
    fun evaluate_workingWithoutAnswer_isUnverified() {
        assertEquals(GlobalSupport.Unverified, evaluateGlobalSupport(GlobalApiCheck.Working, heard = null))
    }

    @Test
    fun evaluate_workingAndHeard_isSupported() {
        assertEquals(GlobalSupport.Supported, evaluateGlobalSupport(GlobalApiCheck.Working, heard = true))
    }

    @Test
    fun evaluate_workingButNotHeard_isUnsupported() {
        assertEquals(GlobalSupport.Unsupported, evaluateGlobalSupport(GlobalApiCheck.Working, heard = false))
    }

    @Test
    fun evaluate_permanentApiFailures_areUnsupportedEvenIfHeardBefore() {
        for (heard in listOf(null, true, false)) {
            assertEquals(GlobalSupport.Unsupported, evaluateGlobalSupport(GlobalApiCheck.CreationFailed, heard))
            assertEquals(GlobalSupport.Unsupported, evaluateGlobalSupport(GlobalApiCheck.NotEnabled, heard))
        }
    }

    @Test
    fun evaluate_temporaryProblems_areUnavailable() {
        for (heard in listOf(null, true)) {
            assertEquals(GlobalSupport.Unavailable, evaluateGlobalSupport(GlobalApiCheck.NoControl, heard))
            assertEquals(GlobalSupport.Unavailable, evaluateGlobalSupport(GlobalApiCheck.Failed, heard))
        }
    }

    @Test
    fun evaluate_notHeardWinsOverTemporaryProblem() {
        assertEquals(GlobalSupport.Unsupported, evaluateGlobalSupport(GlobalApiCheck.NoControl, heard = false))
    }

    // ---- chooseEffectTarget ----

    @Test
    fun target_autoUsesGlobalWhileItMayWork() {
        assertEquals(EffectTarget.GlobalMix, chooseEffectTarget(ConnectionMode.Auto, GlobalSupport.Supported))
        assertEquals(EffectTarget.GlobalMix, chooseEffectTarget(ConnectionMode.Auto, GlobalSupport.Unverified))
    }

    @Test
    fun target_autoFallsBackToAppSessions() {
        assertEquals(EffectTarget.AppSessions, chooseEffectTarget(ConnectionMode.Auto, GlobalSupport.Unsupported))
        assertEquals(EffectTarget.AppSessions, chooseEffectTarget(ConnectionMode.Auto, GlobalSupport.Unavailable))
        assertEquals(EffectTarget.AppSessions, chooseEffectTarget(ConnectionMode.Auto, null))
    }

    @Test
    fun target_appSessionsOnlyNeverUsesGlobal() {
        for (support in GlobalSupport.entries + listOf(null)) {
            assertEquals(EffectTarget.AppSessions, chooseEffectTarget(ConnectionMode.AppSessionsOnly, support))
        }
    }

    // ---- scopeNotices ----

    private fun state(
        status: EffectStatus = EffectStatus.Active,
        support: GlobalSupport? = null,
        target: EffectTarget? = EffectTarget.AppSessions,
        enabled: Boolean = true,
    ) = AudioEffectsState.Disconnected.copy(
        status = status,
        globalSupport = support,
        effectTarget = target,
        equalizerEnabled = enabled,
    )

    @Test
    fun notices_stoppedAndUnsupportedHideEverythingElse() {
        assertEquals(
            listOf(ScopeNotice.Stopped),
            scopeNotices(state(EffectStatus.Stopped, GlobalSupport.Unsupported)),
        )
        assertEquals(
            listOf(ScopeNotice.EqUnsupported),
            scopeNotices(state(EffectStatus.Unsupported, GlobalSupport.Unavailable)),
        )
    }

    @Test
    fun notices_confirmedGlobalOrActiveSessionsSayNothing() {
        assertEquals(emptyList<ScopeNotice>(), scopeNotices(state(support = GlobalSupport.Supported, target = EffectTarget.GlobalMix)))
        assertEquals(emptyList<ScopeNotice>(), scopeNotices(state(support = null)))
    }

    @Test
    fun notices_unverifiedGlobalIsReported() {
        assertEquals(
            listOf(ScopeNotice.GlobalUnverified),
            scopeNotices(state(support = GlobalSupport.Unverified, target = EffectTarget.GlobalMix)),
        )
    }

    @Test
    fun notices_unsupportedGlobalWithNoAppConnected() {
        assertEquals(
            listOf(ScopeNotice.GlobalUnsupported, ScopeNotice.NotConnected),
            scopeNotices(state(EffectStatus.NotConnected, GlobalSupport.Unsupported)),
        )
    }

    @Test
    fun notices_unavailableGlobalWithAppSessionProblem() {
        assertEquals(
            listOf(ScopeNotice.GlobalUnavailable, ScopeNotice.NoControl),
            scopeNotices(state(EffectStatus.NoControl, GlobalSupport.Unavailable)),
        )
    }

    @Test
    fun notices_appSessionsOnlyMode() {
        assertEquals(listOf(ScopeNotice.NotConnected), scopeNotices(state(EffectStatus.NotConnected)))
        assertEquals(listOf(ScopeNotice.Error), scopeNotices(state(EffectStatus.Error)))
    }

    // ---- appliedLevel ----

    @Test
    fun appliedLevel() {
        assertEquals(AppliedLevel.NotApplied, state(enabled = false).appliedLevel)
        assertEquals(AppliedLevel.NotApplied, state(EffectStatus.NotConnected).appliedLevel)
        assertEquals(
            AppliedLevel.Unconfirmed,
            state(support = GlobalSupport.Unverified, target = EffectTarget.GlobalMix).appliedLevel,
        )
        assertEquals(
            AppliedLevel.Confirmed,
            state(support = GlobalSupport.Supported, target = EffectTarget.GlobalMix).appliedLevel,
        )
        // Fallback: an app session under our control is a real, confirmed application.
        assertEquals(AppliedLevel.Confirmed, state(support = GlobalSupport.Unsupported).appliedLevel)
    }
}
