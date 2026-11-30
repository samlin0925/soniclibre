package com.soniclibre.app.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.soniclibre.app.MainActivity
import com.soniclibre.app.R
import com.soniclibre.app.domain.model.AudioEffectsState
import com.soniclibre.app.domain.model.EffectStatus
import com.soniclibre.app.domain.model.EffectTarget
import com.soniclibre.app.domain.model.GlobalSupport
import com.soniclibre.app.domain.model.SessionStatus

/** Builds and updates the ongoing service notification. All text comes from string resources. */
class EqualizerNotifications(private val context: Context) {

    /**
     * What the notification shows; compared to skip redundant updates (for example while dragging
     * a band). [floatingPanelShown] is null when the panel cannot be offered (no permission).
     */
    data class Content(val equalizerEnabled: Boolean, val text: String, val floatingPanelShown: Boolean?)

    private val manager = NotificationManagerCompat.from(context)

    fun ensureChannel() {
        // Low importance: no sound, no vibration, no heads-up.
        val channel = NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW)
            .setName(context.getString(R.string.notification_channel_name))
            .setDescription(context.getString(R.string.notification_channel_description))
            .setShowBadge(false)
            .build()
        manager.createNotificationChannel(channel)
    }

    fun content(state: AudioEffectsState, floatingPanelShown: Boolean?): Content =
        Content(state.equalizerEnabled, statusText(state), floatingPanelShown)

    fun build(content: Content): Notification = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_nav_equalizer)
        .setContentTitle(context.getString(R.string.app_name))
        .setContentText(content.text)
        .setContentIntent(openAppIntent())
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setShowWhen(false)
        .setSilent(true)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .addAction(
            0,
            context.getString(
                if (content.equalizerEnabled) R.string.notification_action_eq_off else R.string.notification_action_eq_on,
            ),
            serviceIntent(EqualizerService.ACTION_TOGGLE_EQUALIZER, REQUEST_TOGGLE),
        )
        .apply {
            content.floatingPanelShown?.let { shown ->
                addAction(
                    0,
                    context.getString(
                        if (shown) {
                            R.string.notification_action_hide_panel
                        } else {
                            R.string.notification_action_show_panel
                        },
                    ),
                    serviceIntent(EqualizerService.ACTION_TOGGLE_FLOATING_PANEL, REQUEST_PANEL),
                )
            }
        }
        .addAction(
            0,
            context.getString(R.string.notification_action_stop),
            serviceIntent(EqualizerService.ACTION_STOP, REQUEST_STOP),
        )
        .build()

    // Posting can only fail when notifications are disabled, in which case nothing is shown anyway.
    @SuppressLint("MissingPermission")
    fun show(content: Content) {
        if (manager.areNotificationsEnabled()) manager.notify(NOTIFICATION_ID, build(content))
    }

    private fun statusText(state: AudioEffectsState): String {
        val active = state.sessions.filter { it.status == SessionStatus.Active }
        return when {
            state.status == EffectStatus.Unsupported -> context.getString(R.string.status_unsupported)
            !state.equalizerEnabled -> context.getString(R.string.notification_eq_off)
            state.effectTarget == EffectTarget.GlobalMix && state.status == EffectStatus.Active ->
                context.getString(
                    if (state.globalSupport == GlobalSupport.Supported) R.string.summary_global else R.string.summary_global_unverified,
                )
            active.isNotEmpty() -> {
                val first = active.first().let { it.appLabel ?: it.packageName }
                    ?: context.getString(R.string.session_unknown_app)
                if (active.size == 1) {
                    context.getString(R.string.summary_one_app, first)
                } else {
                    val more = active.size - 1
                    context.resources.getQuantityString(R.plurals.summary_more_apps, more, first, more)
                }
            }
            else -> context.getString(R.string.notification_waiting)
        }
    }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        context,
        REQUEST_OPEN,
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun serviceIntent(action: String, requestCode: Int): PendingIntent = PendingIntent.getService(
        context,
        requestCode,
        Intent(context, EqualizerService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        const val NOTIFICATION_ID = 1
        private const val CHANNEL_ID = "equalizer_service"
        private const val REQUEST_OPEN = 0
        private const val REQUEST_TOGGLE = 1
        private const val REQUEST_STOP = 2
        private const val REQUEST_PANEL = 3
    }
}
