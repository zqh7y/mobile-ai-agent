package com.zqh7y.showonce.time

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.zqh7y.showonce.MainActivity
import com.zqh7y.showonce.R
import com.zqh7y.showonce.service.R as ServiceR

/**
 * "It's time for ...", when the phone was busy for so long that nothing could start. It makes no sound.
 * Pressing it opens the app, and there the question comes again with its two answers.
 */
class TimeNotice(private val app: Context) {
    private val manager = app.getSystemService(NotificationManager::class.java)

    // The permission is asked for when the first time is set. Without it the question comes after the next unlock.
    @SuppressLint("NotificationPermission")
    fun show(words: Context, names: List<String>) {
        if (!manager.areNotificationsEnabled()) return
        manager.createNotificationChannel(NotificationChannel(CHANNEL, words.getString(R.string.channel_times), NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(
            app,
            0,
            Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val n = Notification.Builder(app, CHANNEL)
            .setSmallIcon(ServiceR.drawable.line)
            .setContentTitle(words.getString(ServiceR.string.its_time, names.joinToString(words.getString(ServiceR.string.between_names))))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            // Names of tasks are nobody else's business: not on the lock screen, not on a watch.
            .setVisibility(Notification.VISIBILITY_SECRET)
            .setLocalOnly(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .build()
        manager.notify(NUMBER, n)
    }

    val isThere: Boolean get() = manager.activeNotifications.any { it.id == NUMBER }

    fun take() = manager.cancel(NUMBER)

    private companion object {
        const val CHANNEL = "times"
        const val NUMBER = 2
    }
}
