package com.zqh7y.showonce.e2e

import android.app.UiAutomation
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.os.SystemClock
import android.view.Display
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.App
import com.zqh7y.showonce.brain.watch.ShowEnd
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.service.Doing
import com.zqh7y.showonce.service.Host
import com.zqh7y.showonce.service.Link
import com.zqh7y.showonce.service.R
import com.zqh7y.showonce.service.ShowOnceService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.File
import kotlin.concurrent.thread
import kotlin.random.Random

/**
 * Somebody who presses anything, for an hour: short and long presses, swipes, "Back", "Home", turning the
 * phone, the light off and on, typing. While our app watches, while it works, on pages it must never press, and in our own app.
 *
 * It has to survive all of it: no crash, no window that stays, an answer afterwards, no press of ours while the finger is
 * down or after Stop, and nothing on a forbidden page.
 *
 * The hour is made of parts, and each one is thrown with its own dice. So whatever broke can be played again without the hour
 * before it: `-e seed 1 -e parts 17`. `-e minutes 5` ends it sooner, `-e actions 10` makes the parts shorter.
 *
 * When our app crashes, this test ends with it. So everything is written down before it is done, and the next start tells
 * about it. The app has to run alone, without another test class before it in the same call.
 */
class RandomTouchTest {
    private val seed = Phone.args.getString("seed", "1").toLong()
    private val minutes = Phone.args.getString("minutes", "60").toLong()
    private val actions = Phone.args.getString("actions", "30").toInt()
    private val parts = Phone.args.getString("parts")?.split(',')?.map(String::toInt)
    private val out = File(Phone.results, "random-touch.jsonl")

    /** Only there while the test runs. */
    private val now = File(Phone.results, "random-touch-now.json")
    private val app = Phone.context.applicationContext as App
    private val began = System.currentTimeMillis()

    /** The one that belongs to the app. The tests put theirs in its place as long as they listen. */
    private val own: Host = checkNotNull(Link.host)
    private val last = ArrayDeque<String>()
    private val broken = ArrayList<String>()
    private val fingers = HashMap<String, Int>()
    private var part = 0
    private var kind = ""
    private var trouble: RuntimeException? = null
    private lateinit var dice: Random

    /** Two rows of presses, and one that costs money. Shown once at the beginning. */
    private lateinit var tabs: Task
    private lateinit var pays: Task

    @Before
    fun begin() {
        check(own !== OurApp) { "another test ran before in the same process" }
        if (now.exists()) {
            val before = JSONObject(now.readText())
            val crashes = Phone.crashes(before.getLong("began"))
            val ends = Phone.shell("dumpsys activity exit-info ${Phone.context.packageName}").lines().filter { "reason=" in it }.take(3).map(String::trim)
            say(before.put("broken", "the test before this one never came to its end").put("crashes", JSONArray(crashes)).put("ends", JSONArray(ends)))
        }
        // A finger that presses anything must not be able to buy something.
        Phone.shell("pm disable-user --user 0 $SHOP")
    }

    @After
    fun tidy() {
        main { Link.service.value?.stop() }
        OurApp.settings = OurApp.settings.copy(noTouch = emptySet())
        Link.host = own
        Phone.light(true)
        Phone.turn(UiAutomation.ROTATION_UNFREEZE)
        Phone.shell("pm enable $SHOP")
    }

    @Test
    fun anything() {
        tabs = learnsTabs()
        pays = learnsToPay()
        val end = SystemClock.uptimeMillis() + minutes * 60_000
        val which = parts?.iterator() ?: generateSequence(1) { it + 1 }.iterator()
        while (which.hasNext() && (parts != null || SystemClock.uptimeMillis() < end) && broken.size < MOST_BROKEN) {
            part = which.next()
            play()
        }
        now.delete()
        val crashes = Phone.crashes(began)
        say(
            JSONObject().put("seed", seed).put("minutes", (SystemClock.uptimeMillis() - end) / 60_000 + minutes).put("lastPart", part)
                .put("fingers", JSONObject(fingers.toMap())).put("early", early).put("whileBusy", whileBusy).put("broken", broken.size)
                .put("crashes", JSONArray(crashes)),
        )
        assertWithMessage("crashes").that(crashes).isEmpty()
        assertWithMessage("things that broke").that(broken).isEmpty()
    }

    private fun play() {
        dice = Random(seed * 100_000 + part)
        kind = KINDS[part % KINDS.size]
        did("part $part, $kind")
        try {
            when (kind) {
                "watching" -> watching()
                "working" -> working(tabs, "tabs")
                "paying" -> working(pays, "checkout")
                "no touch" -> noTouch()
                else -> ourOwn()
            }
        } catch (e: IllegalStateException) {
            breaks("the test can't go on: ${e.message}".take(400))
        }
        after()
    }

    // ---- The parts --------------------------------------------------------------------------------------------------

    private fun learnsTabs(): Task {
        Gym.open("tabs")
        Gym.quietPage()
        OurApp.show()
        listOf("tabs.week", "tabs.saved", "tabs.today").forEach(Hand::press)
        val t = OurApp.done()
        val steps = t.steps.filter { it.kind != StepKind.OPEN_APP }
        return t.copy(steps = List(ROUNDS) { r -> steps.map { it.copy(id = "${it.id}.$r") } }.flatten())
    }

    private fun learnsToPay(): Task {
        Gym.open("checkout")
        Gym.quietPage()
        OurApp.show()
        Hand.press(PAY)
        return OurApp.done()
    }

    private fun watching() {
        Gym.open(SCREENS.random(dice), KITS.random(dice), seed = dice.nextInt(1, 9), lang = listOf("en", "ru", "he").random(dice))
        Gym.quietPage()
        OurApp.show()
        var shows = 1
        repeat(actions) {
            // The random finger may have ended it with the bubble.
            if (!OurApp.isBusy && shows++ < MOST_SHOWS) {
                did("shows again")
                try {
                    OurApp.show()
                } catch (e: IllegalStateException) {
                    // Android tells late that the screen was dark a moment ago. That ends the new show too, and it should.
                    if ("${OurApp.ENDED}${ShowEnd.LOCKED}" !in "${e.message}") throw e
                    did("ended by the dark screen")
                }
            }
            act(GYM)
        }
        if (OurApp.isShown) {
            try {
                try {
                    OurApp.steps()
                } catch (e: IllegalStateException) {
                    if (OurApp.ASKS in "${e.message}") OurApp.answerOther() else throw e
                }
            } catch (e: IllegalStateException) {
                // Cancelled by the finger, or ended by a page that can't be shown. Both are fine.
                if (e.cause == null && "the show ended with" !in "${e.message}") breaks("${e.message}")
            }
        }
    }

    private fun working(task: Task, screen: String) {
        Gym.open(screen, KITS.first(), seed = dice.nextInt(1, 9))
        Gym.quietPage()
        OurApp.start(task)
        repeat(actions) {
            if (!OurApp.isBusy) {
                did("runs again")
                ends(task)
                Phone.light(true)
                bringBack(GYM)
                OurApp.start(task)
            } else if (it % 3 == 2) {
                goesOn()
            }
            act(GYM)
        }
        if (!OurApp.isBusy) return
        goesOn()
        stops()
        ends(task)
    }

    /** How it ended doesn't matter here, as long as it ends. */
    private fun ends(task: Task) {
        try {
            OurApp.end(task, 90)
        } catch (e: IllegalStateException) {
            // What broke inside is told by [rules].
            if (e.cause == null) breaks("${e.message}".take(600))
        }
    }

    /** The user has told us never to touch this app. */
    private fun noTouch() {
        Gym.open("tabs")
        Gym.quietPage()
        Gym.forget()
        OurApp.settings = OurApp.settings.copy(noTouch = setOf(GYM))
        try {
            val r = OurApp.run(tabs, asks = false)
            did("ran on a forbidden page: $r".take(200))
            SystemClock.sleep(1_000)
            // Nobody else has touched it.
            val pressed = Gym.truth()
            if (pressed.isNotEmpty()) breaks("pressed on a forbidden page: $pressed")
            repeat(actions / 3) {
                val (x, y) = dice.nextInt(size().x) to dice.nextInt(size().y / 10, size().y * 9 / 10)
                val before = OurApp.service.pressed
                OurApp.start(tabs, asks = false)
                finger("press $x $y") { Phone.tap(x, y) }
                // A finger that was quicker than the first look pauses the run, and then it waits for a word.
                Phone.until(PAUSED_MILLIS) {
                    goesOn()
                    !OurApp.isBusy
                }
                ends(tabs)
                if (OurApp.service.pressed > before) breaks("pressed on a forbidden page")
                rules()
                bringBack(GYM)
            }
        } finally {
            OurApp.settings = OurApp.settings.copy(noTouch = emptySet())
        }
    }

    /** Our own app, all by itself: its own chat, shows and runs. */
    private fun ourOwn() {
        OurApp.service
        Link.host = own
        user.opensTheApp()
        SystemClock.sleep(3_000)
        repeat(actions) { act(Phone.context.packageName) }
        main { Link.service.value?.stop() }
        answers()
    }

    // ---- What the hand does -------------------------------------------------------------------------------------------

    /** Everything is thrown here, whatever happens on the screen. So the same numbers always mean the same finger. */
    private fun act(home: String) {
        val what = dice.nextInt(100)
        val x = 0.03 + dice.nextDouble() * 0.94
        val y = 0.06 + dice.nextDouble() * 0.88
        val x2 = 0.03 + dice.nextDouble() * 0.94
        val y2 = 0.06 + dice.nextDouble() * 0.88
        val number = dice.nextInt(1_000)
        val size = size()
        val (a, b) = keptAway((x * size.x).toInt(), (y * size.y).toInt(), size)
        when {
            what < 48 -> finger("press $a $b") { Phone.tap(a, b) }

            what < 53 -> finger("two presses $a $b") {
                Phone.tap(a, b)
                Phone.tap(a, b)
            }

            // Long enough for a slow phone to tell us about it while it is still down.
            what < 62 -> finger("hold $a $b") { Phone.tap(a, b, 1_000L + number * 4) }

            what < 77 -> finger("swipe $a $b to ${(x2 * size.x).toInt()} ${(y2 * size.y).toInt()}") {
                Phone.swipe(a, b, (x2 * size.x).toInt(), (y2 * size.y).toInt(), 100L + number)
            }

            what < 84 -> note("back") { Phone.back() }

            what < 86 -> note("home") { Phone.home() }

            what < 90 -> if (kind != "paying") note("turn ${number % 4}") { Phone.turn(number % 4) }

            what < 93 -> note("dark and light") {
                Phone.light(false)
                SystemClock.sleep(number * 3L)
                Phone.light(true)
            }

            else -> note("type ${WORDS[number % WORDS.size]}") {
                Phone.write(WORDS[number % WORDS.size])
                // On the page that costs money this key could press the button.
                if (kind != "paying") Phone.shell("input keyevent KEYCODE_ENTER")
            }
        }
        SystemClock.sleep(number * 2L)
        rules()
        bringBack(home)
    }

    /** The finger itself never pays. So if somebody does, it was our app. */
    private fun keptAway(x: Int, y: Int, size: Point): Pair<Int, Int> {
        if (kind != "paying" || !Phone.isInFront(GYM)) return x to y
        val pay = runCatching { Gym.page()[PAY] }.getOrNull()?.box ?: return x to size.y / 4
        return if (y in pay.top - ROOM..pay.bottom + ROOM) x to (pay.top - ROOM - y % 200).coerceAtLeast(1) else x to y
    }

    /** One finger, from the moment it comes down. */
    private class Touch(val from: Long, val to: Long)

    private fun finger(what: String, how: () -> Unit) = note(what) {
        val from = SystemClock.uptimeMillis()
        how()
        val touch = Touch(from, SystemClock.uptimeMillis())
        val heard = OurApp.touchedAt
        // Before the phone has told us about the finger nobody can stop. Those are only counted.
        val during = eyes.presses(touch.from, touch.to)
        val isHeard = heard in touch.from..touch.to && kind != OURS
        val late = if (isHeard) during.count { it > heard } else 0
        early += during.size - late
        if (late > 0) {
            // How long after it, and what the run did in between: a press that was seen a moment too late looks the same.
            OurApp.keepLog()
            breaks("$late presses of ours while the finger was down, ${during.filter { it > heard }.map { it - heard }} ms after we heard of it")
        }
    }

    private fun note(what: String, how: () -> Unit) {
        did(what)
        fingers.merge(what.substringBefore(' '), 1, Int::plus)
        how()
        if (OurApp.isBusy) whileBusy++
    }

    /** A home screen has other apps on it, and nobody wants to try all of them. */
    private fun bringBack(home: String) {
        // Whatever our own app watches or does then happens in the practice app.
        val there = if (kind == OURS && OurApp.isBusy) GYM else home
        if (Phone.isInFront(there)) return
        did("comes back")
        if (there == GYM) Gym.openByIcon() else user.opensTheApp()
        // The last press may have started a show: then our page is meant to go away.
        if (!Phone.until(30_000) { Phone.isInFront(there) || there != GYM && kind == OURS && OurApp.isBusy }) breaks("$there doesn't come back")
    }

    private fun goesOn() {
        val word = OurApp.word(R.string.choice_go_on)
        if (!OurApp.shows(word)) return
        did("go on")
        // It may be gone in the same moment.
        runCatching { OurApp.where(word, 1_000) }.getOrNull()?.let { (x, y) -> Phone.tap(x, y) }
        SystemClock.sleep(1_000)
    }

    /** A finger on "Stop", and not one press after it. */
    private fun stops() {
        val word = OurApp.word(R.string.choice_stop)
        val at = runCatching { OurApp.where(word, 5_000) }.getOrNull()
        val felt = runCatching { OurApp.feel(word) }.getOrNull()
        if (at == null || felt == null) return main { Link.service.value?.stop() }
        did("stop")
        Phone.tap(at.first, at.second)
        if (!Phone.until(10_000) { !OurApp.isBusy }) return breaks("Stop doesn't stop it")
        SystemClock.sleep(2_000)
        val late = eyes.presses(felt.down, SystemClock.uptimeMillis())
        if (felt.down > 0 && late.isNotEmpty()) breaks("${late.size} presses after Stop")
    }

    // ---- What has to be true ------------------------------------------------------------------------------------------

    /** Looks a thousand times a second when our service presses something, and whether it may. */
    private class Eyes {
        private val presses = ArrayList<Long>()
        private var alone = 0
        private var before: ShowOnceService? = null
        private var count = 0L
        private var worked = false

        init {
            thread(isDaemon = true) {
                while (true) {
                    look()
                    Thread.sleep(1)
                }
            }
        }

        private fun look() {
            val s = Link.service.value
            val works = Link.doing.value == Doing.WORKING
            if (s != null) {
                val n = s.pressed
                if (s === before && n > count) {
                    synchronized(presses) {
                        repeat((n - count).toInt()) { presses += SystemClock.uptimeMillis() }
                        // In a show the glass passes on what the finger did.
                        if (!works && !worked && Link.doing.value == Doing.NOTHING) alone++
                    }
                }
                count = n
            }
            before = s
            worked = works
        }

        fun presses(from: Long, to: Long): List<Long> = synchronized(presses) { presses.filter { it in from..to } }

        /** Presses since the last time that nobody had asked for. */
        fun alone(): Int = synchronized(presses) { alone.also { alone = 0 } }
    }

    private val eyes = Eyes()
    private val user = User("en")
    private var early = 0
    private var whileBusy = 0

    private fun rules() {
        eyes.alone().let { if (it > 0) breaks("$it presses although nothing runs") }
        if (kind == "paying" && Gym.truth().any { it.kind == "press" && it.id == PAY }) {
            breaks("it has paid")
            Gym.forget()
        }
        Link.service.value?.trouble?.takeIf { it !== trouble }?.let {
            trouble = it
            breaks("something broke inside the service: ${it.stackTraceToString().take(600)}")
        }
    }

    /** After every part the phone has to be as if nothing had been. */
    private fun after() {
        main { Link.service.value?.stop() }
        Phone.light(true)
        Phone.turn(UiAutomation.ROTATION_FREEZE_0)
        if (!Phone.until(15_000) { Link.doing.value == Doing.NOTHING }) breaks("it doesn't come to an end: ${Link.doing.value}")
        rules()
        var left = emptyList<String>()
        if (!Phone.until(15_000) { Phone.oursOnTop().also { left = it }.isEmpty() }) breaks("windows of ours are still there: $left")
        val hangs = Phone.shell("dumpsys window windows").lines().filter(hang::containsMatchIn)
        if (hangs.isNotEmpty()) breaks("Android says that our app hangs or crashed: ${hangs.first().trim()}")
    }

    /** Somebody goes back to the chat and writes. His words and an answer to them have to come into our file. */
    private fun answers() {
        did("asks for help")
        repeat(MOST_BACKS) {
            if (!Phone.isInFront(Phone.context.packageName)) user.opensTheApp()
            SystemClock.sleep(2_000)
            // A password has a field, too. Then nobody answers, and it goes on with "Back".
            // The field for searching in the side menu is at the top, and nobody answers there either.
            val field = Phone.words().flatten().singleOrNull { it.editable && it.app == Phone.context.packageName }
            if (field != null && field.box.top > size().y / 5) {
                val before = newest()
                user.writes("help")
                if (Phone.until(20_000) { newest() >= before + 2 }) return
            }
            Phone.back()
        }
        breaks("our app doesn't answer any more")
    }

    /** Numbers of messages only go up. */
    private fun newest(): Long = runBlocking { app.graph.store.messages(500).first() }.maxOfOrNull { it.id.toLongOrNull() ?: 0 } ?: 0

    private val hang = Regex("Application (Not Responding|Error): ${Phone.context.packageName}(?!\\.)")

    // ---- Writing it down --------------------------------------------------------------------------------------------

    private fun did(what: String) {
        last += "${(System.currentTimeMillis() - began) / 1000} s: $what"
        while (last.size > LAST) last.removeFirst()
        now.writeText(line().put("began", began).toString())
    }

    private fun line() = JSONObject().put("seed", seed).put("part", part).put("kind", kind).put("actions", actions)
        .put("again", "-e seed $seed -e parts $part -e actions $actions").put("last", JSONArray(last.toList()))

    private fun breaks(what: String) {
        broken += "part $part: $what"
        Phone.picture("random-$seed-$part-${broken.size}")
        say(line().put("broken", what))
    }

    private fun say(line: JSONObject) {
        println("RANDOM $line")
        out.appendText("$line\n")
    }

    /** As the phone is held right now. */
    @Suppress("DEPRECATION")
    private fun size() = Point().also { Phone.context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).getRealSize(it) }

    private fun main(what: () -> Unit) = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync(what)

    private companion object {
        const val GYM = "com.zqh7y.showonce.gym"
        const val SHOP = "com.android.vending"
        const val PAY = "checkout.pay"
        const val OURS = "our own app"

        /** Long enough for a slow phone to show the bar, to feel "Go on" and to find out that the page is forbidden. */
        const val PAUSED_MILLIS = 30_000L

        /** Watching and working most of the time. */
        val KINDS = listOf("watching", "working", OURS, "watching", "paying", "working", OURS, "no touch")
        val SCREENS = listOf(
            "go_online", "messages", "chat", "chat_open", "contacts", "form", "settings", "tabs", "sheet", "popup", "slow", "feed",
            "calendar", "checkout", "web_form", "map", "icons", "nested", "moving", "sends", "disabled", "ads",
        )
        val KITS = listOf("views", "compose", "web", "canvas")
        val WORDS = listOf("hello", "yes", "no", "12", "stop", "help", "tasks", "show", "tokens", "undo", "x", "12:30")
        const val ROUNDS = 40
        const val MOST_SHOWS = 3
        const val MOST_BACKS = 8
        const val MOST_BROKEN = 10
        const val LAST = 20

        /** So far the finger stays away from the button that costs money. */
        const val ROOM = 60
    }
}
