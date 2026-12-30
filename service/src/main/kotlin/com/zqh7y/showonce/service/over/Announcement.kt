package com.zqh7y.showonce.service.over

import android.content.Context
import android.os.Handler
import com.zqh7y.showonce.service.R

/** What came out when a planned time was announced. */
enum class TimeAnswer {
    /** Somebody pressed it. */
    RUN,

    /** Nobody said anything until the count was over. */
    RAN_OUT,
    NOT_TODAY,
}

/**
 * A planned time has come: a bubble that counts down, or a question. Presses nothing and reads nothing.
 * The answer comes once, null when it went away before anybody answered.
 */
internal class Announcement(
    private val overlays: Overlays,
    private val words: Context,
    private val main: Handler,
    private val isDark: () -> Boolean,
    /** Does the user write, speak on the phone, drive by a map? The answer comes on the main thread. */
    private val isBusy: ((Boolean) -> Unit) -> Unit = { it(false) },
    /** So long the user wants for something that should take this long. */
    private val time: (Long) -> Long = { it },
    private val answered: (TimeAnswer?) -> Unit,
) {
    private var over = false
    private var name = ""
    private val seconds by lazy { maxOf(SECONDS, (time(SECONDS * SECOND) / SECOND).toInt()) }
    private var left = SECONDS
    private val next = Runnable(::count)
    private val notToday = Answer(words.getString(R.string.choice_not_today)) { end(TimeAnswer.NOT_TODAY) }

    /** Runs by itself when nobody says anything. */
    fun countDown(name: String) {
        this.name = name
        left = seconds
        count()
    }

    /** Every second and once more at zero. Whoever began to do something meanwhile is asked later. */
    private fun count() {
        // Android tells everybody when the light goes out, but a busy phone takes seconds for it.
        if (isDark()) return end(null)
        isBusy { busy ->
            when {
                over -> Unit
                busy -> end(null)
                else -> countOn()
            }
        }
    }

    private fun countOn() {
        // Whoever has a finger on it, or has it read aloud, is just answering, so the time stands still.
        if (overlays.isHeld || overlays.isRead) {
            main.postDelayed(next, HELD)
            return
        }
        if (left == 0) return end(TimeAnswer.RAN_OUT)
        val now = Answer(words.getString(R.string.choice_now)) { end(TimeAnswer.RUN) }
        overlays.bar(words.getString(R.string.starts_in, name, left), listOf(now, notToday), works = false, aloud = left == seconds, stop = notToday.pressed)
        left--
        main.postDelayed(next, SECOND)
    }

    /** Runs only when the user says so. One question, also for several tasks. */
    fun ask(names: List<String>) {
        val run = Answer(words.getString(R.string.choice_run), acts = true) { end(TimeAnswer.RUN) }
        overlays.ask(words.getString(R.string.its_time, names.joinToString(words.getString(R.string.between_names))), listOf(run, notToday), quiet = true)
    }

    fun end(answer: TimeAnswer?) {
        if (over) return
        over = true
        main.removeCallbacks(next)
        overlays.clear()
        answered(answer)
    }

    private companion object {
        const val SECONDS = 10
        const val SECOND = 1_000L
        const val HELD = 200L
    }
}
