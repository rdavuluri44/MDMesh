package com.mdmesh.core.action

import android.app.NotificationChannel
import android.app.PendingIntent
import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.mdmesh.core.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Shows an admin alert to the device user. */
fun interface AlertSink {
    /** False when the device can't show it, so the command fails instead of a silent done. */
    fun show(title: String, body: String): Boolean
}

/** Posts an admin alert as a high-priority heads-up notification. */
@Singleton
class AlertNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permission: NotificationPermissionAccess,
) : AlertSink {

    override fun show(title: String, body: String): Boolean = post(title, body, null, ALERT_ID)

    /**
     * Asks the person to set a screen lock that meets the configuration ([requirement] `pin6` or `password`): opens
     * Android's own screen for it. Android doesn't ask by itself when a Device Owner raises the requirement.
     */
    fun promptScreenLock(requirement: String): Boolean {
        val what = if (requirement == "pin6") "a PIN of at least 6 digits" else "a password of at least 8 characters"
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(DevicePolicyManager.ACTION_SET_NEW_PASSWORD).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val body = "Your organisation requires $what on this phone. Tap to set it."
        return post("Set a screen lock", body, open, LOCK_ID)
    }

    private fun post(title: String, body: String, open: PendingIntent?, id: Int): Boolean {
        permission.ensure()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Creating an existing channel only updates its name; its importance stays whatever it has (or the user
            // set), so the id and IMPORTANCE_HIGH here must not change.
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL,
                    context.getString(R.string.alert_notification_channel),
                    NotificationManager.IMPORTANCE_HIGH,
                ),
            )
        }
        // Without POST_NOTIFICATIONS (Android 13+), or with notifications or this channel turned off, notify() is
        // dropped without an error.
        val channelImportance =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) nm.getNotificationChannel(CHANNEL)?.importance else null
        if (!alertVisible(NotificationManagerCompat.from(context).areNotificationsEnabled(), channelImportance)) {
            return false
        }
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_alert)
            .setColor(ContextCompat.getColor(context, R.color.mdm_notification_alert))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .apply { if (open != null) setContentIntent(open) }
            .build()
        nm.notify(id, n)
        return true
    }

    private companion object {
        const val CHANNEL = "mdm_alert"
        const val ALERT_ID = 0x4D44 // 'MD'
        const val LOCK_ID = 0x4D4C // 'ML'
    }
}

/** App notifications on and the alert channel not blocked; null importance means no channels (below Android 8). */
internal fun alertVisible(appEnabled: Boolean, channelImportance: Int?): Boolean =
    appEnabled && channelImportance != NotificationManager.IMPORTANCE_NONE
