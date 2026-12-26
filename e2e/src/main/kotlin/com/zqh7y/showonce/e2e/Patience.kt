package com.zqh7y.showonce.e2e

import android.annotation.SuppressLint
import android.os.Binder
import android.os.IBinder
import android.os.Looper
import android.os.Parcel

/**
 * A little program of its own, like [Language]: `CLASSPATH=<apks> nohup app_process / com.zqh7y.showonce.e2e.Patience &`
 *
 * Android starts itself anew when it hears nothing from one of its own parts for a minute. On a virtual phone without a processor
 * of its own that isn't a fault but an everyday thing, and every new start takes ten minutes. As long as this runs, Android asks
 * it first and is told to wait. The same for an app that is busy for more than five seconds: we press "Wait" before the question
 * comes. Every time is written down, with the name of the app, so nothing is hidden.
 */
@SuppressLint("PrivateApi", "DiscouragedPrivateApi", "BlockedPrivateApi")
object Patience {
    /** The questions of `IActivityController`, in the order of Android 8 to 11. */
    private const val CRASHED = IBinder.FIRST_CALL_TRANSACTION + 2
    private const val EARLY = IBinder.FIRST_CALL_TRANSACTION + 3
    private const val APP_HANGS = IBinder.FIRST_CALL_TRANSACTION + 4
    private const val ANDROID_HANGS = IBinder.FIRST_CALL_TRANSACTION + 5

    private class Answers : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            if (code !in IBinder.FIRST_CALL_TRANSACTION..IBinder.LAST_CALL_TRANSACTION) return super.onTransact(code, data, reply, flags)
            if (code in CRASHED..ANDROID_HANGS) {
                data.enforceInterface("android.app.IActivityController")
                val what = listOf("crashed", "is slow", "hangs", "Android hangs")[code - CRASHED]
                println("${java.time.LocalTime.now().withNano(0)} $what: ${data.readString()}")
            }
            reply?.writeNoException()
            // 1 is "yes, go on" and for something that hangs "wait". 0 is "look again later".
            reply?.writeInt(if (code == EARLY) 0 else 1)
            return true
        }
    }

    // Only the phone itself may no longer do this, not a program that has no other way.
    @Suppress("DEPRECATION")
    @JvmStatic
    fun main(args: Array<String>) {
        Looper.prepareMainLooper()
        val type = Class.forName("android.app.IActivityController")
        val answers = Class.forName("android.app.IActivityController\$Stub").getMethod("asInterface", IBinder::class.java).invoke(null, Answers())
        val android = Class.forName("android.app.ActivityManager").getMethod("getService").invoke(null)
        Class.forName("android.app.IActivityManager").getMethod("setActivityController", type, Boolean::class.javaPrimitiveType)
            .invoke(android, answers, false)
        println("patient")
        Looper.loop()
    }
}
