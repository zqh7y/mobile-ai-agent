package com.zqh7y.showonce.gym

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack

/** "Somebody is on the phone", as messengers tell it to Android. With `on` it begins, without it ends. */
class CallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val calls = intent.getBooleanExtra("on", false)
        line?.release()
        line = if (calls) silence().apply { play() } else null
        context.getSystemService(AudioManager::class.java).mode = if (calls) AudioManager.MODE_IN_COMMUNICATION else AudioManager.MODE_NORMAL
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
        var line: AudioTrack? = null
    }
}
