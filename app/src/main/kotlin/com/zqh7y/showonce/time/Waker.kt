package com.zqh7y.showonce.time

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zqh7y.showonce.App
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Android starts the app through here: after a restart of the phone, after an update of the app, when somebody changed
 * the clock, and at a planned time. All of them mean the same: look what is due and plan anew.
 */
class Waker : BroadcastReceiver() {
    /** Closed to other apps, so only Android itself and our own alarm come here, and all of them mean the same. */
    @SuppressLint("UnsafeProtectedBroadcastReceiver")
    override fun onReceive(context: Context, intent: Intent) {
        val timed = (context.applicationContext as App).graph.timed
        val working = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            // Android gives a receiver ten seconds.
            withTimeoutOrNull(LONGEST_MILLIS) { timed.looked() }
            working.finish()
        }
    }

    private companion object {
        const val LONGEST_MILLIS = 8_000L
    }
}
