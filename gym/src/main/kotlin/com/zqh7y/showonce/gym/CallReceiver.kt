package com.zqh7y.showonce.gym

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager

/** "Somebody is on the phone", as messengers tell it to Android. With `on` it begins, without it ends. */
class CallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val calls = intent.getBooleanExtra("on", false)
        context.getSystemService(AudioManager::class.java).mode = if (calls) AudioManager.MODE_IN_COMMUNICATION else AudioManager.MODE_NORMAL
    }
}
