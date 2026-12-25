package com.zqh7y.showonce.phone

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import android.view.ContextThemeWrapper
import com.zqh7y.showonce.model.Language
import java.util.Locale

private val spoken = setOf("en", "ru")

/**
 * What the app speaks when the user wants [wish]. The region stays the one of the phone: whoever reads English in Haifa
 * still has a week that begins on Sunday.
 * @param phone the languages of the phone, the favourite first.
 */
fun speech(wish: Language, phone: LocaleList = Resources.getSystem().configuration.locales): Locale {
    val all = (0 until phone.size()).map { phone[it] }
    val language = when (wish) {
        Language.ENGLISH -> "en"
        Language.RUSSIAN -> "ru"
        Language.PHONE -> all.firstOrNull { it.language in spoken }?.language ?: "en"
    }
    return all.firstOrNull { it.language == language } ?: Locale.Builder().setLanguage(language).setRegion(all.firstOrNull()?.country.orEmpty()).build()
}

/** The same context, with the texts of another language. */
fun Context.speaking(locale: Locale): Context = createConfigurationContext(Configuration(resources.configuration).apply { setLocale(locale) })

/** The same for an activity. It can still open windows and other apps, which [speaking] can't. */
fun Context.speakingHere(
    locale: Locale,
): Context = ContextThemeWrapper(this, 0).also { it.applyOverrideConfiguration(Configuration().apply { setLocale(locale) }) }
