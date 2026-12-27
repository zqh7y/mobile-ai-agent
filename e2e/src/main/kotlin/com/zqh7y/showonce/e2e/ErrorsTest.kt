package com.zqh7y.showonce.e2e

import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityWindowInfo
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.App
import com.zqh7y.showonce.model.Language
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import com.zqh7y.showonce.service.Doing
import com.zqh7y.showonce.service.Host
import com.zqh7y.showonce.service.Link
import com.zqh7y.showonce.tokens.TokenState
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import java.io.File

/**
 * Every text about something that went wrong. Each one is brought up for real: the phone is
 * locked, somebody calls, the app is gone. Then there is a picture of it in English and one in Russian.
 *
 * What this phone can't do, or what nothing in the app ever says, stands in the list as well, with the reason. Our app works by
 * itself here, with its own chat. What only Google Play could bring is played by the shop of the debug build.
 *
 * `-e only split,locked` plays only these, `-e without too_long` leaves out the long one: 81 presses of a finger. The app has to
 * run alone, without another test class before it in the same call.
 */
class ErrorsTest {
    private val out = File(Phone.results, "errors.jsonl")
    private val app = Phone.context.applicationContext as App
    private val store get() = app.graph.store
    private val own: Host = checkNotNull(Link.host)
    private val door = File(Phone.context.filesDir, "door").apply { mkdirs() }
    private val spoke = store.settings.value.language
    private val users = listOf(User("en") to Language.ENGLISH, User("ru") to Language.RUSSIAN)

    /** Something this phone can't do, so nobody can say whether the text is right. */
    private class CantBe(why: String) : Exception(why)

    /**
     * @property name of the text in the resources. @property n for a text that changes with a number.
     * @property after puts the phone back, whatever happened.
     */
    private class Wrong(val name: String, val n: Int? = null, val after: () -> Unit = {}, val bring: () -> Unit)

    @After
    fun tidy() {
        speaks(spoke)
        change { forget(TASK) }
        Link.host = own
    }

    @Test
    fun everyText() {
        check(own !== OurApp) { "another test ran before in the same process" }
        val had = store.tokens.value
        val task = learns()
        val only = Phone.args.getString("only")?.split(',')
        val without = Phone.args.getString("without")?.split(',').orEmpty()
        val missing = ArrayList<String>()
        for (w in all(task).filter { (only == null || it.name in only) && it.name !in without }) {
            val line = JSONObject().put("text", w.name)
            try {
                fresh(task)
                w.bring()
                for ((user, language) in users) {
                    speaks(language)
                    val said = user.seesText(w.name, w.n, PATIENT)
                    // The page may still be sliding.
                    SystemClock.sleep(1_500)
                    user.picture("error-${w.name}")
                    line.put(language.name.lowercase(), said.text)
                }
                line.put("seen", true)
            } catch (e: CantBe) {
                line.put("seen", false).put("why", e.message)
            } catch (e: IllegalStateException) {
                Phone.picture("error-${w.name}-missing")
                line.put("seen", false).put("why", e.message?.take(600))
                missing += w.name
            } finally {
                w.after()
            }
            say(line)
        }
        change { tokens { had } }
        assertWithMessage("texts that should have come and didn't").that(missing).isEmpty()
    }

    private fun all(task: Task) = listOf(
        Wrong("out") {
            // Everything was used a moment ago.
            change { tokens { TokenState(used = 1_000, since = System.currentTimeMillis()) } }
            runs()
        },
        Wrong("not_enough", n = task.steps.size) {
            check(task.steps.size > 1) { "one token is enough for this task" }
            change { tokens { TokenState(used = FREE - 1, since = System.currentTimeMillis()) } }
            runs()
        },
        Wrong("pending", after = ::noShop) { door("shop", "how" to "pending") },
        Wrong("store_off", after = ::noShop) {
            // As long as nothing is sold, nobody hears a word about it.
            door("shop", "how" to "none")
            door("shop", "how" to "off", "ask" to "restore")
        },
        Wrong("switched_off", after = ::turnOn) { turnOff() },
        Wrong("protected_phone", after = ::noProtection) { protects() },
        Wrong("not_installed", after = { Phone.shell("pm enable $GYM") }) {
            Phone.shell("pm disable-user --user 0 $GYM")
            check(Phone.until(20_000) { Phone.context.packageManager.getLaunchIntentForPackage(GYM) == null }) { "the gym is still there" }
            runs()
        },
        Wrong("locked", after = { Phone.light(true) }) {
            Phone.light(false)
            SystemClock.sleep(1_500)
            runs()
            SystemClock.sleep(3_000)
            Phone.light(true)
        },
        Wrong("in_call", after = { call(false) }) {
            call(true)
            runs()
        },
        Wrong("split", after = ::noSplit) {
            splits()
            runs()
        },
        Wrong("too_long", after = ::forgetsLongOne) { showsTooMuch() },
        Wrong("load_password_wrong", after = ::leavesPage) {
            door("save", "file" to "errors.bin", "password" to "right enough")
            check(Phone.until(90_000) { File(door, "errors.bin").length() > 0 }) { "nothing is saved" }
            loads("errors.bin")
        },
        Wrong("load_broken", after = ::leavesPage) {
            File(door, "errors.bin").writeText("This is not a file of ours, only a few words that somebody wrote down. ".repeat(20))
            loads("errors.bin")
        },
        Wrong("file_password") { throw CantBe("nothing in the app says it. A wrong password is told on the page itself: load_password_wrong") },
        Wrong("file_broken") {
            throw CantBe(
                "the chat only says it when a file opens and has no task in it that can be used, and we never write such a file. A broken file is told on the page itself: load_broken",
            )
        },
    )

    // ---- Bringing it up -----------------------------------------------------------------------------------------------

    private fun learns(): Task {
        Gym.open("go_online")
        Gym.quietPage()
        OurApp.show()
        Hand.press(Hand.TARGET)
        val t = OurApp.done("Go online for a test")
        Link.host = own
        return t.copy(id = TASK, hasRun = true, state = TaskState.WORKS)
    }

    /** The task is there, nothing is going on, and our chat is in front. */
    private fun fresh(task: Task) {
        Phone.light(true)
        if (Link.service.value == null) turnOn()
        main { Link.service.value?.stop() }
        check(Phone.until(20_000) { Link.doing.value == Doing.NOTHING }) { "something from before is still going on" }
        change {
            keep(task)
            settings { if (it.agreedAt > 0) it else it.copy(agreedAt = System.currentTimeMillis()) }
            tokens { TokenState() }
        }
        speaks(Language.ENGLISH)
        front()
    }

    private fun front() {
        users.first().first.opensTheApp()
        check(Phone.until(60_000) { Phone.isInFront(Phone.context.packageName) }) { "our app doesn't come to the front" }
        SystemClock.sleep(2_000)
    }

    /** The task is pressed in the chat. */
    private fun runs() = door("tell", "what" to "run", "text" to TASK)

    private fun door(action: String, vararg extras: Pair<String, String>) {
        val words = extras.joinToString(" ") { (k, v) -> "--es $k ${v.replace(" ", "_")}" }
        val said = Phone.shell("am broadcast -n ${Phone.context.packageName}/.TestDoor -a $action $words")
        check("Broadcast completed" in said) { "the door doesn't open: $said" }
    }

    private fun turnOn() {
        OurApp.service
        Link.host = own
    }

    private fun turnOff() {
        Phone.shell("settings delete secure enabled_accessibility_services")
        check(Phone.until(30_000) { Link.service.value == null }) { "the service is still there" }
    }

    private fun noShop() = door("shop", "how" to "none")

    /** Only exists since Android 16. */
    private fun protects() {
        if (Build.VERSION.SDK_INT <
            Build.VERSION_CODES.BAKLAVA
        ) {
            throw CantBe("Advanced Protection came with Android 16, this is Android ${Build.VERSION.RELEASE}")
        }
        turnOff()
        val said = Phone.shell("cmd advanced_protection set-protection-enabled true")
        SystemClock.sleep(3_000)
        front()
        val user = users.first().first
        user.presses(user.text("turn_on"))
        if (!Phone.until(20_000) { user.count(user.text("protected_phone")) > 0 }) throw CantBe("this phone can't be protected from outside: ${said.take(200)}")
    }

    private fun noProtection() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return
        Phone.shell("cmd advanced_protection set-protection-enabled false")
        turnOn()
    }

    /** As messengers do it. */
    private fun call(on: Boolean) {
        val audio = Phone.context.getSystemService(AudioManager::class.java)
        val want = if (on) AudioManager.MODE_IN_COMMUNICATION else AudioManager.MODE_NORMAL
        Phone.shell("am start-foreground-service -n $GYM/.CallService --ez on $on")
        check(Phone.until(20_000) { audio.mode == want }) { "the gym can't make a call" }
    }

    private fun isSplit() = Link.service.value?.windows.orEmpty().any { it.type == AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER }

    /** Our app and the gym next to each other. Not every phone has the same way to get there. */
    private fun splits() {
        Phone.split()
        if (Phone.until(10_000, ::isSplit)) return
        // Windowing modes 3 and 4 are the two halves, up to Android 11.
        Phone.shell("am start --windowingMode 3 -n $GYM/.GymActivity --es screen go_online")
        Phone.shell("am start --windowingMode 4 -n ${Phone.context.packageName}/.MainActivity")
        if (!Phone.until(20_000, ::isSplit)) throw CantBe("this phone doesn't split its screen")
    }

    private fun noSplit() {
        if (!isSplit()) return
        Phone.split()
        if (!Phone.until(10_000) { !isSplit() }) Phone.shell("am start --windowingMode 1 -n ${Phone.context.packageName}/.MainActivity")
        Phone.home()
    }

    private var before = emptySet<String>()

    /** One step more than a task may have, each of them a real press. */
    private fun showsTooMuch() {
        before = store.tasks.value.mapTo(HashSet()) { it.id }
        door("tell", "what" to "show")
        check(Phone.until(60_000) { Link.doing.value == Doing.WATCHING }) { "the show doesn't begin" }
        Gym.open("tabs", alone = true)
        val page = Gym.quietPage()
        val tabs = listOf("tabs.week", "tabs.saved", "tabs.today").map { checkNotNull(page[it]).box }
        var presses = 0
        while (Link.doing.value == Doing.WATCHING && presses < MOST_PRESSES) {
            val box = tabs[presses % tabs.size]
            val heard = Gym.truth().count { it.kind == "press" }
            Phone.tap(box.centerX(), box.centerY())
            check(Phone.until(20_000) { Gym.truth().count { it.kind == "press" } > heard }) { "the gym didn't notice the finger" }
            // Nobody presses faster than he can look.
            SystemClock.sleep(600)
            presses++
        }
        check(Phone.until(30_000) { Link.doing.value == Doing.NOTHING }) { "it is still watching after $presses presses" }
        front()
    }

    private fun forgetsLongOne() {
        main { Link.service.value?.stop() }
        store.tasks.value.map { it.id }.filter { it !in before }.forEach { change { forget(it) } }
    }

    /** The user has picked this file and types a password that doesn't fit. */
    private fun loads(file: String) {
        door("tell", "what" to "page", "text" to "LOAD")
        SystemClock.sleep(2_000)
        door("load", "file" to file)
        val user = users.first().first
        user.sees(user.text("load_password_ask"))
        user.writes("wrong one", button = "load_open")
    }

    private fun leavesPage() {
        door("tell", "what" to "page", "text" to "CHAT")
        File(door, "errors.bin").delete()
    }

    // ---- Small things --------------------------------------------------------------------------------------------------

    private fun speaks(language: Language) = change { settings { it.copy(language = language) } }

    private fun change(how: com.zqh7y.showonce.data.Changes.() -> Unit) = runBlocking { check(store.change(how)) { "the phone doesn't save" } }

    private fun main(what: () -> Unit) = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync(what)

    private fun say(line: JSONObject) {
        println("ERRORS $line")
        out.appendText("$line\n")
    }

    private companion object {
        const val GYM = "com.zqh7y.showonce.gym"
        const val TASK = "t950"
        const val PATIENT = 90_000L

        /** Every five hours. */
        const val FREE = 100

        /** Some may be missed by the watcher, and then it takes a few more. */
        const val MOST_PRESSES = 110
    }
}
