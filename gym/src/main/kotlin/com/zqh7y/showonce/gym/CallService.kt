package com.zqh7y.showonce.gym

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.IBinder

/**
 * "Somebody is on the phone", as messengers tell it to Android. With `on` it begins, without it ends. It has a notification, because
 * since Android 17 an app that nobody sees makes no sound otherwise, and then the call is over.
 */
class CallService : Service() {
    private var line: AudioTrack? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "Calls", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, Notification.Builder(this, CHANNEL).setSmallIcon(android.R.drawable.sym_action_call).setContentTitle("Call").build())
        hangUp()
        if (intent?.getBooleanExtra("on", false) == true) {
            line = silence().apply { play() }
            getSystemService(AudioManager::class.java).mode = AudioManager.MODE_IN_COMMUNICATION
        } else {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() = hangUp()

    private fun hangUp() {
        line?.release()
        line = null
        getSystemService(AudioManager::class.java).mode = AudioManager.MODE_NORMAL
    }

    /** Since Android 12 a call without any sound is over after six seconds. So nobody says anything, but says it aloud. */
    private fun silence(): AudioTrack {
        val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).build()
        val format = AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
        val second = ShortArray(RATE)
        return AudioTrack.Builder().setAudioAttributes(attributes).setAudioFormat(format).setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(second.size * Short.SIZE_BYTES).build().apply {
                write(second, 0, second.size)
                setLoopPoints(0, second.size, -1)
            }
    }

    private companion object {
        const val RATE = 16_000
        const val CHANNEL = "calls"
    }
}
