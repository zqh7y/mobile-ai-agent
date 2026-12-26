package com.zqh7y.showonce.e2e

import android.provider.Settings
import com.zqh7y.showonce.App
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.service.Doing
import com.zqh7y.showonce.service.Link
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test

/**
 * Somebody switches our service off with a finger, in the settings of the phone, once while nothing goes on and once in the middle of a
 * show. Nothing of ours may stay on the screen, and the app has to say it. What was shown until then has to be kept, or the app says that
 * it has to be shown again: that it was switched off says nothing about the show. All other ways to end it come from outside of the
 * app: `python tools/away-test.py`.
 *
 * The first start has to be over (`FirstStartTest`). The phone needs settings, so it has to be a `google_apis` one.
 */
class SwitchOffTest {
    private val user = User("en")
    private val store get() = (Phone.context.applicationContext as App).graph.store

    /** The tasks from before the show. Null as long as nothing was shown: then none of them is from here. */
    private var before: Set<String>? = null

    @After
    fun tidy() {
        val made = shownHere().map { it.id }
        if (made.isNotEmpty()) runBlocking { store.change { made.forEach { forget(it) } } }
        Phone.shell("am force-stop $SETTINGS")
        Phone.home()
    }

    @Test
    fun byFinger() {
        on()
        offAndOnAgain()
    }

    @Test
    fun byFingerDuringAShow() {
        on()
        user.opensTheApp()
        user.sees(user.text("show_new"))
        before = store.tasks.value.map { it.id }.toSet()
        user.presses(user.text("show_new"))
        check(Phone.until(60_000) { Link.doing.value == Doing.WATCHING }) { "the show doesn't begin" }
        check(Phone.until(30_000) { Phone.oursOnTop().isNotEmpty() }) { "the red frame doesn't come" }
        shows()
        val cutOffBefore = said(CUT_OFF)
        val brokeBefore = said(BROKE)
        offAndOnAgain {
            // It is written down a moment after the service is gone.
            val told = Phone.until(60_000) { said(BROKE) > brokeBefore || said(CUT_OFF) > cutOffBefore && kept() > 0 }
            val news = "$CUT_OFF ${said(CUT_OFF) - cutOffBefore}, $BROKE ${said(BROKE) - brokeBefore}"
            println("OFF the show was cut off. Kept: ${kept()} steps besides the app. New in the chat: $news")
            check(told) { "the show is lost, and the chat doesn't say so. ${reads()}" }
        }
    }

    /** One real press in another app, so that there is something to lose. The bubble has counted it. */
    private fun shows() {
        Gym.open("go_online", alone = true)
        val page = Gym.quietPage()
        val box = checkNotNull(page[checkNotNull(page.target)]).box
        user.sees(user.many("bubble_steps", 1, 1))
        Phone.tap(box.centerX(), box.centerY())
        user.sees(user.many("bubble_steps", 2, 2))
    }

    /** So many steps are kept of what was shown here. That an app was opened is no press. */
    private fun kept(): Int = shownHere().flatMap { it.steps }.count { it.kind != StepKind.OPEN_APP && it.kind != StepKind.HOME }

    private fun shownHere(): List<Task> = before?.let { old -> store.tasks.value.filter { it.id !in old } }.orEmpty()

    private fun on() {
        if (Link.service.value != null) return
        page()
        toggle(on = true)
        check(
            Phone.until(60_000) {
                understood()
                Link.service.value != null
            },
        ) { "the switch in the settings doesn't start the service. ${reads()}" }
        Phone.home()
    }

    /** The chat keeps old lines, so only one more than before counts. */
    private fun saidNew(text: String, before: Int) = check(Phone.until(60_000) { said(text) > before }) { "the chat says nothing new like $text. ${reads()}" }

    private fun said(text: String): Int = runBlocking { store.messages(newest = 1_000).first() }.count { "\"$text\"" in it.content }

    /** @param andThen what else has to be true while it is off and our app is open. */
    private fun offAndOnAgain(andThen: () -> Unit = {}) {
        val offBefore = said(OFF)
        val onBefore = said(ON)
        val showed = Link.doing.value == Doing.WATCHING
        page()
        check((Link.doing.value == Doing.WATCHING) == showed) { "the show was over before the switch was pressed" }
        toggle(on = false)
        check(Phone.until(60_000) { Link.service.value == null }) { "the switch is off, but the service is still there. ${reads()}" }
        val clean = Phone.until(10_000) { Phone.oursOnTop().isEmpty() }
        Phone.picture("off-by-finger")
        check(clean) { "the service is off, and these windows are left: ${Phone.oursOnTop()}" }
        user.opensTheApp()
        saidNew(OFF, offBefore)
        user.sees(user.text("switched_off"))
        user.picture("switched-off")
        andThen()
        Phone.home()
        on()
        user.opensTheApp()
        saidNew(ON, onBefore)
        user.sees(user.text("on_again"))
        Phone.home()
    }

    // ---- The settings of the phone ----------------------------------------------------------------------------------------

    /** The page with the switch of our service. */
    private fun page() {
        // Otherwise they come back where they were left.
        Phone.shell("am force-stop $SETTINGS")
        Phone.shell("am start -a ${Settings.ACTION_ACCESSIBILITY_SETTINGS}")
        check(Phone.until(60_000) { Phone.isInFront(SETTINGS) }) { "this phone has no settings for it. Take a google_apis phone" }
        val name = user.text("app_name")
        val finger = Finger(SETTINGS)
        finger.finds(name)
        // While the list still moves, the row is sometimes not there for a moment.
        var row: Phone.Word? = null
        check(
            Phone.until(10_000) {
                words().firstOrNull { it.text.equals(name, ignoreCase = true) }.also { row = it } != null
            },
        ) { "our name went away. ${reads()}" }
        row?.let { Phone.tap(it.box.centerX(), it.box.centerY()) }
        check(Phone.until(30_000) { switch() != null }) { "the page of our service has no switch. ${reads()}" }
    }

    private fun toggle(on: Boolean) {
        val s = checkNotNull(switch())
        Phone.tap(s.box.centerX(), s.box.centerY())
        // Android asks once more, with other words in every version.
        val answer = if (on) ALLOWS else STOPS
        var button: Phone.Word? = null
        val done = Phone.until(20_000) {
            button = Phone.words().flatten().firstOrNull { w -> w.app in ASKING && w.pressable && answer.any { it.equals(w.text, ignoreCase = true) } }
            button != null || (Link.service.value != null) == on
        }
        check(done) { "nothing happens after the switch was pressed. ${reads()}" }
        button?.let { Phone.tap(it.box.centerX(), it.box.centerY()) }
        if (on) Phone.until(5_000) { understood() }
    }

    /** Android 11 explains its accessibility button in a dialog, which stays until somebody says so. */
    private fun understood(): Boolean {
        val button = words().firstOrNull { it.pressable && it.text.equals(UNDERSTOOD, ignoreCase = true) } ?: return false
        Phone.tap(button.box.centerX(), button.box.centerY())
        return true
    }

    /**
     * It has another name in every version of Android. On Android 11 the switch itself has no words and no name: there its row
     * is pressed, the first one that names our app in a longer title. The other switch there is that of the shortcut.
     */
    private fun switch(): Phone.Word? {
        val all = words()
        val name = user.text("app_name")
        val row = { all.firstOrNull { it.id == "title" && it.pressable && name in it.text && it.text != name } }
        return SWITCHES.firstNotNullOfOrNull { id -> all.firstOrNull { it.id == id && it.pressable } } ?: row()
    }

    private fun words() = Phone.words().flatten().filter { it.app == SETTINGS }

    private fun reads() = "The screen says: ${Phone.words().flatten().map { "${it.id}=${it.text}" }}"

    private companion object {
        const val OFF = "SWITCHED_OFF"
        const val ON = "ON_AGAIN"
        const val CUT_OFF = "CUT_OFF"
        const val BROKE = "SHOW_BROKE"
        const val SETTINGS = "com.android.settings"
        val ASKING = listOf(SETTINGS, "android", "com.android.systemui", "com.android.permissioncontroller", "com.google.android.permissioncontroller")
        val SWITCHES = listOf("main_switch_bar", "switch_bar", "main_switch_text", "switch_text", "switch_widget")
        const val UNDERSTOOD = "Got it"
        val ALLOWS = listOf("Allow", "OK")
        val STOPS = listOf("Stop", "Turn off", "OK")
    }
}
