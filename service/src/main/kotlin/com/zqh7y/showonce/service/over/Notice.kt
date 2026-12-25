package com.zqh7y.showonce.service.over

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Icon
import androidx.core.content.ContextCompat
import com.zqh7y.showonce.service.R

/**
 * The notification that stays while something is watched or done, with a way to stop it. It only comes when
 * the user allowed notifications. The frame is there in any case.
 */
internal class Notice(private val context: Context, private val stopped: () -> Unit) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val name = context.packageName + ".STOP"
    private var listens = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = stopped()
    }

    // The permission is asked for when the first time is set. Without it Android simply shows nothing.
    @SuppressLint("NotificationPermission")
    fun show(words: Context, text: String, stop: String) {
        if (!manager.areNotificationsEnabled()) return
        manager.createNotificationChannel(NotificationChannel(CHANNEL, words.getString(R.string.channel_busy), NotificationManager.IMPORTANCE_LOW))
        if (!listens) {
            ContextCompat.registerReceiver(context, receiver, IntentFilter(name), ContextCompat.RECEIVER_NOT_EXPORTED)
            listens = true
        }
        val press = PendingIntent.getBroadcast(context, 0, Intent(name).setPackage(context.packageName), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.line)
            .setContentTitle(text)
            .setOngoing(true)
            .setShowWhen(false)
            // Names of tasks are nobody else's business: not on the lock screen, not on a watch.
            .setVisibility(Notification.VISIBILITY_SECRET)
            .setLocalOnly(true)
            .setCategory(Notification.CATEGORY_STATUS)
            .addAction(Notification.Action.Builder(Icon.createWithResource(context, R.drawable.line), stop, press).build())
            .build()
        manager.notify(NUMBER, n)
    }

    fun take() {
        manager.cancel(NUMBER)
        if (!listens) return
        listens = false
        context.unregisterReceiver(receiver)
    }

    private companion object {
        const val CHANNEL = "busy"
        const val NUMBER = 1
    }
}
