package com.zqh7y.showonce.gym

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.core.content.ContextCompat
import com.zqh7y.showonce.gym.stage.GymLog

/** The only activity. adb says what it shows, see the README. */
class GymActivity : ComponentActivity() {
    private val orders = Orders(this)
    private val layoutAsked = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = GymScreen.writeLayout()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        newest = this
        onBackPressedDispatcher.addCallback(this) {
            // Like most apps: the first page doesn't close, the app only goes to the background.
            if (!GymScreen.back()) moveTaskToBack(true)
        }
        // Sent by adb, which is another app for Android.
        ContextCompat.registerReceiver(this, layoutAsked, IntentFilter(LAYOUT), ContextCompat.RECEIVER_EXPORTED)
        show(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Started again from the launcher the app comes back as it was. Only a new order changes the screen.
        if (orders.isOrder(intent)) show(intent)
    }

    override fun onDestroy() {
        unregisterReceiver(layoutAsked)
        // Opened at its start, the new one is there before the old one goes. That one must not take the new page along.
        if (newest === this) {
            GymScreen.close()
            newest = null
        }
        super.onDestroy()
    }

    private fun show(intent: Intent) {
        try {
            GymScreen.show(this, orders.read(intent))
        } catch (wrong: IllegalArgumentException) {
            GymLog.error(wrong.message.orEmpty())
        }
    }

    private companion object {
        const val LAYOUT = "com.zqh7y.showonce.gym.LAYOUT"

        @SuppressLint("StaticFieldLeak") // Emptied when it goes.
        private var newest: GymActivity? = null
    }
}
