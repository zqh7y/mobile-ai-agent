package com.zqh7y.showonce.service

import android.os.Handler
import android.view.accessibility.AccessibilityEvent
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.service.over.Overlays
import com.zqh7y.showonce.service.press.Press
import com.zqh7y.showonce.service.read.AppKinds
import com.zqh7y.showonce.service.read.Eyes
import com.zqh7y.showonce.service.read.Snapshot
import com.zqh7y.showonce.service.words.StepWords

/** Only for tests: this look at the page counted. */
data class Took(val at: Long)

/**
 * What the phone did that isn't clear from the pages alone, in plain English for whoever looks for a mistake. Never a word from the
 * screen. Nobody hears it in the finished app.
 */
class Told(val what: String)

/** A show is over. [how] says why, and [steps] is what came of it. */
class ShowOver(val how: String, val steps: List<Step>)

/** Everything a show or a run needs to see, press and draw. Made fresh for each one, with the settings of that moment. */
internal class Body(
    val main: Handler,
    val worker: Worker,
    val clock: Clock,
    val phone: Phone,
    val kinds: AppKinds,
    /** Reads the screen, now. */
    val read: () -> Snapshot,
    val press: Press,
    val overlays: Overlays,
    val words: StepWords,
    val buzz: Buzz,
    val settings: ServiceSettings,
    /** Which events Android sends us. Zero means asleep. */
    val listen: (Int) -> Unit,
    /** Only for tests: hears what the watcher notices and what the runner is told. Null in the finished app. */
    val listener: ((Any) -> Unit)? = null,
    val aloud: Aloud = Aloud(words.context),
) {
    val eyes = Eyes(read, clock::running).also { it.note = ::note }

    fun note(what: String) {
        listener?.invoke(Told(what))
    }
}

object Events {
    const val NONE = 0

    /** Enough to know when a page changed, and to keep Android's own memory of the page fresh. */
    const val PAGE = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
        AccessibilityEvent.TYPE_WINDOWS_CHANGED or AccessibilityEvent.TYPE_VIEW_SCROLLED or AccessibilityEvent.TYPE_VIEW_FOCUSED or
        AccessibilityEvent.TYPE_VIEW_SELECTED or AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED

    /** And what the finger presses. */
    const val ALL = PAGE or AccessibilityEvent.TYPE_VIEW_CLICKED or AccessibilityEvent.TYPE_VIEW_LONG_CLICKED
}
