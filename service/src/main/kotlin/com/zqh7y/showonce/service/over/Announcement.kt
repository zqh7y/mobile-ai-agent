package com.zqh7y.showonce.service.over

import android.content.Context
import android.os.Handler
import com.zqh7y.showonce.service.R

/**
 * A planned time has come: a bar that counts down, or a question. Presses nothing and reads nothing.
 * The answer comes once: true to run, false for "Not today", null when it went away before anybody answered.
 */
internal class Announcement(
    private val overlays: Overlays,
    private val words: Context,
    private val main: Handler,
    private val isDark: () -> Boolean,
    private val answered: (Boolean?) -> Unit,
) {
    private var over = false
    private var name = ""
    private var left = SECONDS
    private val next = Runnable(::count)
    private val notToday = Answer(words.getString(R.string.choice_not_today)) { end(false) }

    /** Runs by itself when nobody says anything. */
    fun countDown(name: String) {
        this.name = name
        count()
    }

    private fun count() {
        // Android tells everybody when the light goes out, but a busy phone takes seconds for it.
        if (isDark()) return end(null)
        if (left == 0) return end(true)
        val now = Answer(words.getString(R.string.choice_now)) { end(true) }
        overlays.bar(null, words.getString(R.string.starts_in, name, left), 0f, listOf(now, notToday), aloud = left == SECONDS)
        left--
        main.postDelayed(next, SECOND)
    }

    /** Runs only when the user says so. One question, also for several tasks. */
    fun ask(names: List<String>) {
        val run = Answer(words.getString(R.string.choice_run), acts = true) { end(true) }
        overlays.ask(words.getString(R.string.its_time, names.joinToString(words.getString(R.string.between_names))), listOf(run, notToday), quiet = true)
    }

    fun end(answer: Boolean?) {
        if (over) return
        over = true
        main.removeCallbacks(next)
        overlays.clear()
        answered(answer)
    }

    private companion object {
        const val SECONDS = 10
        const val SECOND = 1_000L
    }
}
