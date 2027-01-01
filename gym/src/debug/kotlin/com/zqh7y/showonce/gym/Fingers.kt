package com.zqh7y.showonce.gym

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.app.Instrumentation
import android.app.UiAutomation
import android.graphics.Rect
import android.os.Bundle
import android.os.ParcelFileDescriptor.AutoCloseInputStream
import android.os.SystemClock
import android.util.Base64
import android.view.accessibility.AccessibilityNodeInfo
import org.json.JSONArray

/**
 * Plays with any app like a person: reads the words on the screen and presses them. It lives here, because the finished app has no
 * door for tests. It gets a list of [what to do, words] and stops at the first thing that isn't there.
 */
class Fingers : Instrumentation() {
    private lateinit var orders: JSONArray
    private lateinit var ui: UiAutomation

    override fun onCreate(arguments: Bundle) {
        super.onCreate(arguments)
        orders = JSONArray(String(Base64.decode(arguments.getString("orders"), Base64.DEFAULT)))
        start()
    }

    override fun onStart() {
        ui = getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        val began = SystemClock.uptimeMillis()
        var lost: String? = null
        for (i in 0 until orders.length()) {
            val (what, words) = orders.getJSONArray(i).let { it.getString(0) to it.getString(1) }
            lost = play(what, words)?.let { "$what \"$words\": $it" }
            tell("${(SystemClock.uptimeMillis() - began) / 1000} s, ${lost ?: "$what $words"}")
            if (lost != null) break
        }
        finish(if (lost == null) Activity.RESULT_OK else Activity.RESULT_CANCELED, Bundle())
    }

    private fun tell(line: String) = sendStatus(0, Bundle().apply { putString("did", line) })

    /** @return what went wrong, or null. */
    private fun play(what: String, words: String): String? = when (what) {
        "shell" -> null.also { shell(words) }

        "wait" -> null.also { SystemClock.sleep(words.toLong()) }

        "sees" -> if (finds { clean(words) in clean(it.first) } == null) nothing() else null

        "sees no" -> if (words().any { clean(words) in clean(it.first) }) "is there" else null

        // The whole name, or for what begins with a day and an hour only a part of it.
        "presses", "presses one with" -> {
            val its = { w: Pair<String, Rect> -> if (what == "presses") clean(w.first) == clean(words) else clean(words) in clean(w.first) }
            if (finds(its) == null) {
                nothing()
            } else {
                // Whatever still moves stands still after a moment.
                SystemClock.sleep(STILL)
                val box = checkNotNull(finds(its)).second
                null.also { shell("input tap ${box.centerX()} ${box.centerY()}") }
            }
        }

        else -> "nobody knows how to do that"
    }

    private fun nothing() = "isn't there. The screen says ${words().map { it.first }}"

    /** The lowest one, because the chat grows downwards. */
    private fun finds(which: (Pair<String, Rect>) -> Boolean): Pair<String, Rect>? {
        val end = SystemClock.uptimeMillis() + PATIENT
        while (SystemClock.uptimeMillis() < end) {
            words().lastOrNull(which)?.let { return it }
            SystemClock.sleep(BLINK)
        }
        return null
    }

    /** The words of every window, the topmost window last. */
    private fun words(): List<Pair<String, Rect>> {
        // Setting anything makes Android forget its copies of the pages.
        ui.serviceInfo = ui.serviceInfo.apply { flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS }
        return ArrayList<Pair<String, Rect>>().also { all -> ui.windows.reversed().forEach { w -> w.root?.let { collect(it, all) } } }
    }

    private fun collect(n: AccessibilityNodeInfo, into: MutableList<Pair<String, Rect>>) {
        if (n.isVisibleToUser) {
            listOfNotNull(n.text, n.contentDescription).distinct().forEach { into += "$it" to Rect().also(n::getBoundsInScreen) }
        }
        for (i in 0 until n.childCount) n.getChild(i)?.let { collect(it, into) }
    }

    private fun shell(command: String) = AutoCloseInputStream(ui.executeShellCommand(command)).use { it.readBytes() }

    private fun clean(s: String) = s.replace(Regex("\\s+"), " ").replace(Regex("[\\u2066-\\u2069\\u200e\\u200f]"), "").trim().lowercase()

    private companion object {
        const val PATIENT = 60_000L
        const val STILL = 700L
        const val BLINK = 250L
    }
}
