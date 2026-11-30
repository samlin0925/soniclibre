package com.soniclibre.app.ui.common

import androidx.annotation.StringRes
import com.soniclibre.app.R
import com.soniclibre.app.domain.model.GlobalSupport
import com.soniclibre.app.domain.model.ScopeNotice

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
