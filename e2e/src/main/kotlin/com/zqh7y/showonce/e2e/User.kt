package com.zqh7y.showonce.e2e

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import java.util.Locale

/**
 * Somebody who uses our own app: opens it, reads the words on the screen, presses them with a finger, writes. Knows nothing
 * about what is inside. [lang] is the language of the app.
 */
class User(private val lang: String = Phone.args.getString("lang", "en")) {
    val speaking: Context = Phone.context.createConfigurationContext(
        Configuration(Phone.context.resources.configuration).apply { setLocale(Locale.forLanguageTag(lang)) },
    )
    private var pictures = 0

    /** A text of the app by its name, in the language of the user. */
    fun text(name: String, vararg with: Any): String {
        val id = id(name, "string")
        return if (with.isEmpty()) speaking.getString(id) else speaking.getString(id, *with)
    }

    fun many(name: String, n: Int, vararg with: Any): String = speaking.resources.getQuantityString(id(name, "plurals"), n, *with)

    @Suppress("DiscouragedApi")
    private fun id(name: String, kind: String): Int =
        speaking.resources.getIdentifier(name, kind, Phone.context.packageName).also { check(it != 0) { "there is no text called $name" } }

    fun opensTheApp() {
        val open = checkNotNull(Phone.context.packageManager.getLaunchIntentForPackage(Phone.context.packageName))
        // Between two tests the runner closes the pages of the one before. It must be done with it, or it closes the new page too.
        InstrumentationRegistry.getInstrumentation().runOnMainSync {}
        Phone.context.startActivity(open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Waits until these words are on the screen, alone or in a longer text. */
    fun sees(text: String, millis: Long = PATIENT): Phone.Word = finds(millis, text) { clean(text) in clean(it.text) }

    /** How often these words are on the screen. */
    fun count(text: String): Int = Phone.words().flatten().count { clean(text) in clean(it.text) }

    fun seesNo(text: String): Boolean = Phone.words().flatten().none { clean(text) in clean(it.text) }

    /**
     * Waits until this text of the app is on the screen, whatever stands in its gaps.
     * @param n for a text that changes with a number.
     */
    fun seesText(name: String, n: Int? = null, millis: Long = PATIENT): Phone.Word {
        val whole = if (n == null) text(name) else speaking.resources.getQuantityString(id(name, "plurals"), n)
        val parts = whole.split(gap).map(::clean).filter { it.isNotEmpty() }
        return finds(millis, whole) { w ->
            val said = clean(w.text)
            var from = 0
            parts.all { p -> said.indexOf(p, from).also { from = it + p.length } >= 0 }
        }
    }

    private val gap = Regex("%(\\d+\\$)?[sd]")

    /** Presses these words. When they stand there several times, the lowest ones: the chat grows downwards. */
    fun presses(text: String, millis: Long = PATIENT) {
        val these = { w: Phone.Word -> w.pressable && clean(w.text) == clean(text) }
        var w = finds(millis, text, these)
        // Whatever still moves stands still after a moment.
        SystemClock.sleep(STILL)
        check(
            Phone.until(millis) {
                w = look(these) ?: w
                Phone.isOursAt(w.box.centerX(), w.box.centerY())
            },
        ) { "no finger reaches \"$text\"\n${Phone.reachable()}" }
        Phone.tap(w.box.centerX(), w.box.centerY())
    }

    private fun look(which: (Phone.Word) -> Boolean): Phone.Word? = Phone.words().firstNotNullOfOrNull { it.lastOrNull(which) }

    private fun finds(millis: Long, text: String, which: (Phone.Word) -> Boolean): Phone.Word {
        val end = SystemClock.uptimeMillis() + millis
        while (true) {
            look(which)?.let { return it }
            if (SystemClock.uptimeMillis() > end) break
            SystemClock.sleep(BLINK)
        }
        picture("lost")
        error("\"$text\" isn't there. The screen says: ${Phone.words().map { w -> w.map { it.text } }}")
    }

    /** Writes into the only field on the screen and presses the button next to it. */
    fun writes(text: String, button: String = "page_send") {
        finds(PATIENT, "a field") { it.editable }
        // The page may still be opening, and a finger would land somewhere else.
        SystemClock.sleep(STILL)
        val field = finds(PATIENT, "a field") { it.editable }
        Phone.tap(field.box.centerX(), field.box.centerY())
        Phone.write(text)
        presses(text(button))
    }

    /** Begins a show, wherever its button stands on the page that is open: in the chat, on the main screen or behind the plus. */
    fun records() {
        val inChat = text("show_new")
        val onTheMainScreen = text("home_record")
        Phone.until(PATIENT) { !seesNo(inChat) || !seesNo(onTheMainScreen) || !seesNo(text("prompt_more")) }
        SystemClock.sleep(STILL)
        if (seesNo(inChat) && seesNo(onTheMainScreen)) presses(text("prompt_more"))
        presses(if (seesNo(inChat)) onTheMainScreen else inChat)
    }

    fun picture(name: String) = Phone.picture("$lang-%02d-$name".format(pictures++))

    private fun clean(s: String) = s.replace(Regex("\\s+"), " ").replace(Regex("[\\u2066-\\u2069\\u200e\\u200f]"), "").trim().lowercase(Locale.ROOT)

    private companion object {
        /** The first start takes half a minute on a phone without a processor of its own. */
        const val PATIENT = 90_000L
        const val STILL = 700L
        const val BLINK = 250L
    }
}
