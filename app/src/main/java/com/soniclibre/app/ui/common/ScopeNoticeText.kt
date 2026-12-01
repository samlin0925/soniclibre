// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

package com.soniclibre.app.ui.common

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.soniclibre.app.R
import com.soniclibre.app.domain.model.GlobalSupport
import com.soniclibre.app.domain.model.ScopeNotice
import com.soniclibre.app.domain.model.SessionStatus

/** Message for a [ScopeNotice]; shared by the Equalizer screen and the floating panel. */
@get:StringRes
val ScopeNotice.messageRes: Int
    get() = when (this) {
        ScopeNotice.Stopped -> R.string.status_stopped
        ScopeNotice.EqUnsupported -> R.string.status_unsupported
        ScopeNotice.GlobalUnverified -> R.string.status_global_unverified
        ScopeNotice.GlobalUnsupported -> R.string.status_global_unsupported
        ScopeNotice.GlobalUnavailable -> R.string.status_global_unavailable
        ScopeNotice.NotConnected -> R.string.status_not_connected
        ScopeNotice.NoControl -> R.string.status_no_control
        ScopeNotice.Error -> R.string.status_error
    }

val ScopeNotice.tone: BannerTone
    get() = when (this) {
        ScopeNotice.Stopped, ScopeNotice.GlobalUnverified, ScopeNotice.NotConnected -> BannerTone.Info
        ScopeNotice.GlobalUnsupported, ScopeNotice.GlobalUnavailable, ScopeNotice.NoControl -> BannerTone.Warning
        ScopeNotice.EqUnsupported, ScopeNotice.Error -> BannerTone.Error
    }

@get:StringRes
val GlobalSupport.settingsSummaryRes: Int
    get() = when (this) {
        GlobalSupport.Supported -> R.string.connection_global_supported
        GlobalSupport.Unverified -> R.string.connection_global_unverified
        GlobalSupport.Unsupported -> R.string.connection_global_unsupported
        GlobalSupport.Unavailable -> R.string.connection_global_unavailable
    }

@get:StringRes
val SessionStatus.labelRes: Int
    get() = when (this) {
        SessionStatus.Active -> R.string.session_status_active
        SessionStatus.NoControl -> R.string.session_status_no_control
        SessionStatus.Error -> R.string.session_status_error
        SessionStatus.Bypassed -> R.string.session_status_bypassed
    }

@Composable
fun sessionStatusColor(status: SessionStatus): Color = when (status) {
    SessionStatus.Active -> MaterialTheme.colorScheme.primary
    SessionStatus.NoControl, SessionStatus.Bypassed -> MaterialTheme.colorScheme.onSurfaceVariant
    SessionStatus.Error -> MaterialTheme.colorScheme.error
}
