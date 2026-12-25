package com.zqh7y.showonce.e2e

import android.os.LocaleList

/**
 * A little program of its own, not a part of any app: `CLASSPATH=<apks> app_process / com.zqh7y.showonce.e2e.Language ru-RU`.
 * It sets the language of the whole phone, like the page in the settings does. Before version 13 Android has no command for it.
 */
object Language {
    @JvmStatic
    fun main(args: Array<String>) {
        val picker = Class.forName("com.android.internal.app.LocalePicker")
        picker.getMethod("updateLocales", LocaleList::class.java).invoke(null, LocaleList.forLanguageTags(args.single()))
    }
}
