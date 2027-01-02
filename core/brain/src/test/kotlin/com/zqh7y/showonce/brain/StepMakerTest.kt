package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Key
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawClick
import com.zqh7y.showonce.model.RawKey
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawText
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate

private const val HOME = "com.home"
private const val CHAT = "com.chat"
private const val OWN = "com.zqh7y.showonce"

/** Writes a show down the way it happens: look, press, look. */
private class Show {
    val events = ArrayList<Raw>()
    var isFree = false
    var now = 1_000L

    fun see(s: Screen, after: Long = 400) {
        now += after
        events += RawScreen(now, s)
    }

    /** A finger on the glass, exactly in the middle of a node. */
    fun tap(s: Screen, node: Int, kind: TouchKind = TouchKind.TAP, after: Long = 700) {
        now += after
        val b = s.nodes[node].box
        events += RawTouch(now, kind, b.centerX, b.centerY)
    }

    /** Without the glass: a touch somewhere, then the click event of the app. */
    fun click(node: Int, pkg: String = CHAT, after: Long = 700, finger: Boolean = true, hold: Boolean = false) {
        now += after
        if (finger) events += RawTouch(now, TouchKind.OUTSIDE)
        now += 60
        events += RawClick(now, pkg, node, hold)
    }

    fun type(node: Int, text: String, pkg: String = CHAT) {
        for (n in 1..text.length) {
            now += 60
            // A finger on the keyboard. The place is not told.
            events += RawTouch(now, TouchKind.OUTSIDE)
            now += 30
            events += RawText(now, pkg, node, text.take(n))
        }
    }

    fun touchOutside(after: Long = 300) {
        now += after
        events += RawTouch(now, TouchKind.OUTSIDE)
    }

    fun key(k: Key, after: Long = 500) {
        now += after
        events += RawKey(now, k)
    }

    fun move(x: Int, y: Int, toX: Int, toY: Int, after: Long = 500) {
        now += after
        events += RawTouch(now, TouchKind.MOVE, x, y, toX, toY, 200)
    }

    fun maker(): StepMaker = StepMaker(ShowContext(OWN, setOf(HOME), LocalDate.of(2026, 12, 25), isFree = { isFree }), WordHash("t")).also { m -> events.forEach(m::add) }
    fun steps(): List<Step> = maker().finish()
}

private fun List<Step>.line(): String = joinToString(" ") { s ->
    when (s.kind) {
        StepKind.OPEN_APP -> "open(${s.values.appPackage})"
        StepKind.TYPE -> "type(${s.values.text})"
        StepKind.SET_SWITCH -> "switch(${s.mark?.name}=${s.values.switchOn})"
        StepKind.PICK_IN_LIST -> "pick(${s.mark?.row?.name}#${s.mark?.row?.position})"
        StepKind.YOUR_TURN -> "you(${s.values.yourTurn})"
        StepKind.PICK_DATE -> "date(${s.values.date})"
        StepKind.SWIPE -> "swipe(${s.values.swipe})"
        else -> "${s.kind.name.lowercase()}(${s.mark?.name ?: ""})"
    }
}

class StepMakerTest {
    private val home = screen(HOME) {
        icon("Chat")
        icon("Bank")
    }

    /** Some apps tell what stands in a field again as soon as the cursor comes into it. */
    @Test
    fun `a finger on a field that is already filled types nothing`() {
        var field = -1
        var save = -1
        val page = screen(CHAT, title = "Team") {
            text("Team", id = "toolbar_title")
            field = field(text = "Night riders", hint = "Team name")
            save = button("Save")
        }
        fun steps(told: String) = Show().apply {
            see(home)
            see(page)
            tap(page, field)
            events += RawText(now + 20, CHAT, field, told)
            see(page)
            tap(page, save)
        }.steps().line()
        assertThat(steps("Night riders")).doesNotContain("type(")
        assertThat(steps("Night riders")).contains("press(Save)")
        assertThat(steps("Night riders 2")).contains("type(Night riders 2)")
    }

    /** The keyboard moved the page, and the frame of a list lies over the field. The finger goes through it, and the app says what got it. */
    @Test
    fun `what the app says wins over a frame that nobody can press`() {
        var field = -1
        var frame = -1
        var other = -1
        val page = screen(CHAT, title = "New folder") {
            field = field(hint = "Name", box = Box(100, 600, 900, 760))
            other = button("Create", box = Box(100, 1_200, 900, 1_330))
            frame = group(id = "kinds", box = Box(100, 580, 920, 820)) {
                switch(true, "Folder", role = Role.RADIO, box = Box(100, 590, 400, 690))
                switch(false, "File", role = Role.RADIO, box = Box(100, 710, 400, 810))
            }
        }
        fun steps(told: Int) = Show().apply {
            see(home)
            see(page)
            tap(page, frame)
            events += RawClick(now + 60, CHAT, told)
            type(field, "Trip")
            see(page)
        }.steps().line()
        assertThat(steps(field)).isEqualTo("open($CHAT) type(Trip)")
        // A button somewhere else on the page didn't get this finger.
        assertThat(steps(other)).doesNotContain("Create")
    }

    private class Chats(vararg names: String) {
        val rows = ArrayList<Int>()
        val screen = screen(CHAT, title = "Chats") {
            text("Chats", id = "toolbar_title")
            list(id = "list") {
                for (n in names) {
                    rows += row(id = "row") {
                        text(n, id = "name")
                        text("Hi there", id = "last")
                    }
                }
            }
        }
    }

    private class Chat(name: String, typed: String? = null, keyboard: Boolean = false, sent: String? = null) {
        var field = -1
        var send = -1
        val screen = screen(CHAT, title = "Chat") {
            text(name, id = "title")
            list(id = "messages") { row(id = "bubble", clickable = false) { text(sent ?: "Hi there", id = "body") } }
            field = field(hint = "Message", id = "entry", text = typed, box = Box(40, 1300, 900, 1420))
            send = icon("Send", id = "send", box = Box(920, 1300, 1040, 1420))
            if (keyboard) keyboard(top = 1440)
        }
    }

    @Test
    fun `app from the home screen, a chat, a message, send`() {
        val list = Chats("Anna", "Ben")
        val anna = Chat("Anna")
        val typing = Chat("Anna", typed = "Keep our streak", keyboard = true)
        val sent = Chat("Anna", sent = "Keep our streak", keyboard = true)
        val s = Show().apply {
            see(home)
            tap(home, 1)
            see(list.screen)
            tap(list.screen, list.rows[0])
            see(anna.screen)
            tap(anna.screen, anna.field)
            see(typing.screen)
            type(typing.field, "Keep our streak")
            tap(typing.screen, typing.send)
            events += RawText(now + 20, CHAT, typing.field, "")
            see(sent.screen)
            key(Key.HOME)
            see(home)
        }
        val steps = s.steps()
        assertThat(steps.line()).isEqualTo("open($CHAT) pick(Anna#0) type(Keep our streak) press(Send)")
        assertThat(steps.last().once).isTrue()
        assertThat(steps[2].person).isEqualTo("Anna")
        assertThat(steps[3].person).isEqualTo("Anna")
        assertThat(steps[1].expected.newScreen).isTrue()
    }

    /** A page called [title] with a field and two buttons, filled in like a form. Who is it for? */
    private fun formOf(title: String): String? {
        var field = -1
        var sound = -1
        fun page(name: String?, ring: String) = screen(CHAT, title = "Clock") {
            text(title, id = "title")
            text("What is it for?")
            field = field(hint = "Text", id = "name", text = name, box = Box(40, 1300, 900, 1420))
            sound = button(ring, id = "sound")
        }
        val s = Show().apply {
            see(home)
            click(1, HOME)
            see(page(null, "Bells"))
            type(field, "Milk")
            see(page("Milk", "Bells"))
            click(sound)
            see(page("Milk", "Birds"))
        }
        return s.steps().last { it.kind == StepKind.PRESS }.person
    }

    @Test
    fun `the title of a form is nobody`() {
        for (title in listOf("New alarm", "Edit alarm", "Новый будильник", "Add contact")) assertWithMessage(title).that(formOf(title)).isNull()
        for (name in listOf("Anna", "New York trip", "Family")) assertWithMessage(name).that(formOf(name)).isEqualTo(name)
    }

    private fun writes(then: Show.(Chat, Chat) -> Unit): String {
        val anna = Chat("Anna", keyboard = true)
        val typing = Chat("Anna", typed = "Keep our streak", keyboard = true)
        return Show().apply {
            see(home)
            click(1, HOME)
            see(anna.screen)
            type(anna.field, "Keep our streak")
            see(typing.screen)
            then(typing, Chat("Anna", sent = "Keep our streak", keyboard = true))
        }.steps().line()
    }

    @Test
    fun `an app tells first that the field is empty and then what was pressed`() {
        val line = writes { typing, sent ->
            touchOutside()
            events += RawText(now + 60, CHAT, typing.field, "")
            click(typing.send, after = 90, finger = false)
            see(sent.screen)
        }
        assertThat(line).isEqualTo("open($CHAT) type(Keep our streak) press(Send)")
    }

    @Test
    fun `enter on the keyboard sends`() {
        val line = writes { typing, sent ->
            touchOutside()
            events += RawText(now + 60, CHAT, typing.field, "")
            see(sent.screen)
        }
        assertThat(line).isEqualTo("open($CHAT) type(Keep our streak) enter(Message)")
    }

    @Test
    fun `a text that was taken out again is no step`() {
        val line = writes { typing, _ ->
            touchOutside()
            events += RawText(now + 60, CHAT, typing.field, "")
            see(Chat("Anna", keyboard = true).screen)
            type(typing.field, "Hi")
            see(Chat("Anna", typed = "Hi", keyboard = true).screen)
            touchOutside()
            events += RawText(now + 60, CHAT, typing.field, "")
            see(Chat("Anna", keyboard = true).screen)
        }
        assertThat(line).isEqualTo("open($CHAT)")
    }

    @Test
    fun `without the glass the events are enough, and the same event twice counts once`() {
        val list = Chats("Anna", "Ben")
        val ben = Chat("Ben")
        val s = Show().apply {
            see(home)
            see(list.screen)
            click(list.rows[1])
            events += RawClick(now + 30, CHAT, list.rows[1])
            see(ben.screen)
        }
        assertThat(s.steps().line()).isEqualTo("open($CHAT) pick(Ben#1)")
    }

    @Test
    fun `clicks an app makes by itself are not steps`() {
        val list = Chats("Anna", "Ben")
        val s = Show().apply {
            see(home)
            see(list.screen)
            click(list.rows[1], finger = false, after = 5_000)
        }
        assertThat(s.steps().line()).isEqualTo("open($CHAT)")
    }

    @Test
    fun `with the glass on, the click event only repeats the finger`() {
        val list = Chats("Anna", "Ben")
        val s = Show().apply {
            see(home)
            see(list.screen)
            tap(list.screen, list.rows[0])
            events += RawClick(now + 70, CHAT, list.rows[0])
            see(Chat("Anna").screen)
        }
        assertThat(s.steps().line()).isEqualTo("open($CHAT) pick(Anna#0)")
    }

    @Test
    fun `a switch remembers the position after the press`() {
        var row = -1
        fun page(on: Boolean) = screen("com.set", title = "Sound") {
            switchRow("Vibrate", checked = true)
            row = switchRow("Do not disturb", checked = on)
        }
        val s = Show().apply {
            see(home)
            see(page(false))
            tap(page(false), row)
            see(page(true))
        }
        assertThat(s.steps().line()).isEqualTo("open(com.set) switch(Do not disturb=true)")
    }

    @Test
    fun `a switch that flips slowly is not remembered the wrong way round`() {
        var row = -1
        fun page(on: Boolean) = screen("com.set", title = "Sound") { row = switchRow("Do not disturb", checked = on) }
        val s = Show().apply {
            see(home)
            see(page(false))
            tap(page(false), row)
            // First the old state again, half a second later the new one.
            see(page(false), after = 100)
            see(page(true), after = 500)
        }
        assertThat(s.steps().line()).isEqualTo("open(com.set) switch(Do not disturb=true)")
    }

    @Test
    fun `search on the keyboard becomes enter`() {
        var field = -1
        val before = screen("com.shop", title = "Search") {
            field = field(hint = "Search", id = "q", text = "milk", focused = true, box = Box(40, 100, 1040, 240))
            keyboard()
        }
        val after = screen("com.shop", title = "Results") {
            field(hint = "Search", id = "q", text = "milk", box = Box(40, 100, 1040, 240))
            text("124 results")
            text("Sort by price")
            text("Filters")
            list(id = "results") {
                row { text("Milk 3%") }
                row { text("Milk 1%") }
            }
        }
        val s = Show().apply {
            see(home)
            see(before)
            type(field, "milk")
            touchOutside()
            see(after)
        }
        assertThat(s.steps().line()).isEqualTo("open(com.shop) type(milk) enter(Search)")
    }

    @Test
    fun `scrolling and then a press is only the press`() {
        val list = Chats("Anna", "Ben", "Dana")
        val s = Show().apply {
            see(home)
            see(list.screen)
            move(500, 1500, 500, 600)
            see(list.screen)
            tap(list.screen, list.rows[2])
            see(Chat("Dana").screen)
        }
        assertThat(s.steps().line()).isEqualTo("open($CHAT) pick(Dana#2)")
    }

    @Test
    fun `swipes through a feed are the task when nothing is pressed after them`() {
        fun feed(n: Int) = screen("com.video", title = "Feed") {
            list(id = "pager", role = Role.PAGER, box = Box(0, 0, 1080, 2300)) { row(box = Box(0, 0, 1080, 2300)) { text("Video $n") } }
        }
        val s = Show().apply {
            see(home)
            see(feed(1))
            move(500, 1800, 500, 400)
            see(feed(2))
            move(500, 1800, 500, 400)
            see(feed(3))
        }
        assertThat(s.steps().line()).isEqualTo("open(com.video) swipe(UP) swipe(UP)")
        assertThat(s.steps()[1].values.swipe).isEqualTo(Swipe.UP)
    }

    @Test
    fun `passwords and codes are your turn and are never written down`() {
        var pass = -1
        var code = -1
        var ok = -1
        val login = screen("com.app", title = "Login") {
            pass = field(hint = "Password", id = "pw", password = true)
            code = field(hint = "Code from SMS", id = "sms_code")
            ok = button("Log in", id = "ok")
        }
        val s = Show().apply {
            see(home)
            see(login)
            events += RawText(now + 100, "com.app", pass, "secret1", password = true)
            now += 500
            type(code, "1234", "com.app")
            tap(login, ok, after = 1_500)
        }
        val steps = s.steps()
        assertThat(steps.line()).isEqualTo("open(com.app) you(PASSWORD) you(CODE) press(Log in)")
        assertThat(steps.toString()).doesNotContain("secret1")
        assertThat(steps.toString()).doesNotContain("1234")
        assertThat(steps[1].doer).isEqualTo(Doer.USER)
    }

    @Test
    fun `a password is one step, and a finger that only looked behind its field is none`() {
        var name = -1
        var pass = -1
        var ok = -1
        val login = screen("com.app", title = "Login") {
            name = field(hint = "Server", id = "server", box = Box(40, 300, 1_040, 420))
            pass = field(hint = "Password", id = "pw", password = true, box = Box(40, 500, 1_040, 620))
            ok = button("Log in", id = "ok", box = Box(40, 800, 1_040, 920))
        }
        fun shown(typed: Boolean, pressed: Boolean) = Show().apply {
            see(home)
            see(login)
            type(name, "milk", "com.app")
            tap(login, pass)
            tap(login, pass)
            if (typed) events += RawText(now + 100, "com.app", pass, "secret1", password = true)
            now += 500
            if (pressed) tap(login, ok, after = 1_500)
        }.steps().line()
        assertThat(shown(typed = false, pressed = false)).isEqualTo("open(com.app) type(milk)")
        assertThat(shown(typed = true, pressed = false)).isEqualTo("open(com.app) type(milk) you(PASSWORD)")
        // Who presses "Log in" afterwards may have typed in a field that tells nobody.
        assertThat(shown(typed = false, pressed = true)).isEqualTo("open(com.app) type(milk) you(PASSWORD) press(Log in)")
        assertThat(shown(typed = true, pressed = true)).isEqualTo("open(com.app) type(milk) you(PASSWORD) press(Log in)")
    }

    @Test
    fun `paying is your turn from the start`() {
        var pay = -1
        val cart = screen("com.food", title = "Cart") {
            text("Pizza")
            pay = button("Оплатить 45 ₪", id = "pay")
        }
        val s = Show().apply {
            see(home)
            see(cart)
            tap(cart, pay)
        }
        assertThat(s.steps().last().values.yourTurn).isEqualTo(YourTurnReason.MONEY)
    }

    @Test
    fun `a bank ends the show and leaves nothing of the bank`() {
        val list = Chats("Anna", "Ben")
        val s = Show().apply {
            see(home)
            see(list.screen)
            tap(list.screen, list.rows[0])
            see(Chat("Anna").screen)
            key(Key.HOME)
            see(home)
            see(screen("com.chase.sig.android") { button("Accounts") })
            see(list.screen)
            tap(list.screen, list.rows[1])
        }
        val maker = s.maker()
        assertThat(maker.stop).isEqualTo(WatchStop.OFF_LIMITS)
        assertThat(maker.finish().line()).isEqualTo("open($CHAT) pick(Anna#0)")
    }

    @Test
    fun `back is a step, back that only closes the keyboard is not`() {
        val list = Chats("Anna", "Ben")
        val typing = Chat("Anna", keyboard = true)
        val s = Show().apply {
            see(home)
            see(list.screen)
            tap(list.screen, list.rows[0])
            see(typing.screen)
            type(typing.field, "Hi")
            key(Key.BACK)
            see(Chat("Anna", typed = "Hi").screen)
            key(Key.BACK)
            see(list.screen)
        }
        assertThat(s.steps().line()).isEqualTo("open($CHAT) pick(Anna#0) type(Hi) back()")
    }

    @Test
    fun `two apps, home in between says nothing`() {
        val list = Chats("Anna", "Ben")
        var on = -1
        val taxi = screen("com.taxi", title = "Shift") { on = button("Go online", id = "go") }
        val s = Show().apply {
            see(home)
            see(taxi)
            tap(taxi, on)
            see(screen("com.taxi", title = "Shift") { button("Go offline", id = "go") })
            key(Key.HOME)
            see(home)
            see(list.screen)
        }
        val steps = s.steps()
        assertThat(steps.line()).isEqualTo("open(com.taxi) press(Go online) open($CHAT)")
        assertThat(steps[1].mark?.after?.text).isEqualTo("Go offline")
    }

    @Test
    fun `an app that opens another app doesn't add an open step`() {
        var link = -1
        val s = Show().apply {
            see(home)
            val first = screen("com.first", title = "First") { link = button("Open map", id = "map") }
            see(first)
            tap(first, link)
            see(screen("com.map", title = "Map") { button("Route", id = "route") }, after = 900)
        }
        assertThat(s.steps().line()).isEqualTo("open(com.first) press(Open map)")
    }

    @Test
    fun `something without a name in an empty frame becomes a place`() {
        val game = screen("com.game") { node(com.zqh7y.showonce.model.Node(role = Role.GROUP, box = Box(0, 0, 1080, 2400))) }
        val s = Show().apply {
            see(home)
            see(game)
            now += 500
            events += RawTouch(now, TouchKind.TAP, 540, 1200)
        }
        val last = s.steps().last()
        assertThat(last.kind).isEqualTo(StepKind.PRESS_PLACE)
        assertThat(last.values.x).isWithin(0.01f).of(0.5f)
        assertThat(last.values.y).isWithin(0.01f).of(0.5f)
    }

    @Test
    fun `today in a calendar is a date`() {
        var today = -1
        val page = screen("com.cal", title = "December 2026") {
            text("December 2026")
            list(id = "grid", role = Role.GRID) {
                for (w in 0 until 5) {
                    horizontal {
                        for (d in 1..7) {
                            val day = w * 7 + d
                            if (day <= 31) button("$day").let { if (day == 25) today = it }
                        }
                    }
                }
            }
        }
        val s = Show().apply {
            see(home)
            see(page)
            tap(page, today)
        }
        assertThat(s.steps().line()).isEqualTo("open(com.cal) date(2026-12-25)")
    }

    @Test
    fun `our own bar and the home screen are never steps`() {
        val own = screen(OWN) { button("Done") }
        val s = Show().apply {
            see(home)
            tap(home, 1)
            see(own)
            tap(own, 1)
        }
        assertThat(s.steps()).isEmpty()
    }

    @Test
    fun `pressing a message field without typing is nothing`() {
        val a = Chat("Anna")
        val s = Show().apply {
            see(home)
            see(a.screen)
            tap(a.screen, a.field)
            see(Chat("Anna", keyboard = true).screen)
        }
        assertThat(s.steps().line()).isEqualTo("open($CHAT)")
    }

    @Test
    fun `at most 80 steps`() {
        var plus = -1
        val page = screen("com.count") { plus = button("Plus", id = "plus") }
        val s = Show().apply {
            see(home)
            see(page)
            repeat(120) { tap(page, plus) }
        }
        val maker = s.maker()
        assertThat(maker.stop).isEqualTo(WatchStop.TOO_LONG)
        assertWithMessage("steps").that(maker.finish()).hasSize(Task.MAX_STEPS)
    }

    @Test
    fun `undo removes the last step`() {
        val list = Chats("Anna", "Ben")
        val s = Show().apply {
            see(home)
            see(list.screen)
            tap(list.screen, list.rows[0])
            see(Chat("Anna").screen)
        }
        val maker = s.maker()
        maker.undo()
        assertThat(maker.finish().line()).isEqualTo("open($CHAT)")
    }

    @Test
    fun `a field the app fills by itself after a press is not typing`() {
        var chip = -1
        var field = -1
        fun page(text: String?) = screen("com.map", title = "Search") {
            field = field(hint = "Where to", id = "q", text = text)
            chip = button("Home", id = "chip")
        }
        val s = Show().apply {
            see(home)
            see(page(null))
            tap(page(null), chip)
            events += RawText(now + 80, "com.map", field, "Herzl 5")
            see(page("Herzl 5"))
        }
        assertThat(s.steps().line()).isEqualTo("open(com.map) press(Home)")
    }

    @Test
    fun `a system window is not an app`() {
        val shade = screen("com.android.systemui") {
            button("Wi-Fi")
            window(WindowKind.SYSTEM, "com.android.systemui", null, Box(0, 0, 1080, 80))
        }
        val s = Show().apply {
            see(home)
            see(shade)
            tap(shade, 1)
        }
        assertThat(s.steps()).isEmpty()
    }

    @Test
    fun `answering a permission question is not a step`() {
        var allow = 0
        val ask = screen("com.google.android.permissioncontroller") {
            text("Allow Chat to use the camera?")
            allow = button("While using the app", id = "permission_allow_foreground_only_button")
        }
        var record = 0
        val chat = screen(CHAT, title = "Chat") { record = button("Record", id = "record") }
        val s = Show()
        s.see(chat)
        s.tap(chat, record)
        s.see(ask)
        s.tap(ask, allow)
        s.see(chat)
        assertThat(s.steps().map { it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.PRESS).inOrder()
    }

    private val alarmPage = screen("com.clock", title = "Edit alarm") {
        text("Every weekday")
        text("Snooze ten minutes")
        button("Save")
    }

    /** The row opens a page or turns the alarm on, and the switch in it can be pressed by itself. */
    private fun alarms(on: Boolean): Pair<Screen, Int> {
        var work = -1
        val s = screen("com.clock", title = "Alarms") {
            text("Alarms")
            list(id = "alarms") {
                for ((name, state) in listOf("09:30 Weekend" to true, "07:00 Work" to on)) {
                    work = row(id = "alarm") {
                        text(name, id = "time")
                        switch(checked = state, id = "on")
                    }
                }
            }
        }
        return s to work
    }

    private fun afterAlarm(then: Screen): Step = Show().apply {
        see(home)
        val (page, work) = alarms(on = true)
        see(page)
        tap(page, work)
        see(then)
    }.steps().last()

    @Test
    fun `an alarm that is opened isn't turned off`() {
        assertThat(afterAlarm(alarmPage).let { it.kind to it.mark?.row?.name }).isEqualTo(StepKind.PICK_IN_LIST to "07:00 Work")
        assertThat(afterAlarm(alarmPage).values.switchOn).isNull()
        assertThat(afterAlarm(alarms(on = false).first).let { it.kind to it.values.switchOn }).isEqualTo(StepKind.SET_SWITCH to false)
    }

    /** The arrow in the field calls itself a switch. What it opens is a list, or a question about the switch. */
    private fun afterArrow(over: ScreenBuilder.() -> Unit): Step {
        var arrow = 0
        fun page(inside: ScreenBuilder.() -> Unit = {}) = screen("com.verses", title = "Verse 1") {
            text("The first verse", box = Box(100, 200, 900, 300))
            field("Language", id = "language", text = "English", box = Box(42, 946, 887, 1072))
            arrow = node(Node(role = Role.SWITCH, description = "Show the list", clickable = true, checkable = true, box = Box(761, 946, 887, 1072)))
            inside()
        }
        return Show().apply {
            see(home)
            val p = page()
            see(p)
            tap(p, arrow)
            see(page(over))
        }.steps().last()
    }

    @Test
    fun `the arrow of a drop-down list opens it and turns nothing on`() {
        val box = Box(42, 1074, 887, 1620)
        val menu = afterArrow { window(WindowKind.OTHER, title = "Popup", box = box) { list { listOf("English", "Hindi").forEach { row { text(it) } } } } }
        assertThat(menu.kind to menu.values.switchOn).isEqualTo(StepKind.PRESS to null)
        val question = afterArrow {
            window(WindowKind.OTHER, title = "Popup", box = box) {
                text("Turn it on?")
                button("No")
                button("Yes")
            }
        }
        assertThat(question.kind).isEqualTo(StepKind.SET_SWITCH)
    }

    @Test
    fun `what is done leaves the list, and the next one in its place says nothing about it`() {
        fun list(vararg names: String): Pair<Screen, List<Int>> {
            val texts = ArrayList<Int>()
            val s = screen("com.notes", title = "Notes") {
                list(id = "list") {
                    for (n in names) {
                        row(id = "item") {
                            switch(checked = false, id = "box")
                            texts += text(n, id = "title")
                        }
                    }
                }
            }
            return s to texts
        }
        val step = Show().apply {
            see(home)
            val (page, texts) = list("Bread", "Milk", "Salt")
            see(page)
            tap(page, texts[0])
            see(list("Milk", "Salt").first)
        }.steps().last()
        assertThat(step.kind to step.values.switchOn).isEqualTo(StepKind.SET_SWITCH to true)
    }

    @Test
    fun `what is done moves below the others, and the one in its place now isn't it`() {
        fun list(vararg names: String, done: String? = null) = screen("com.notes", title = "Notes") {
            text("Garden", id = "head")
            for ((i, n) in names.withIndex()) switch(checked = n == done, text = "to-do: $n", role = Role.CHECKBOX, box = Box(0, 200 + i * 140, 120, 330 + i * 140))
        }
        for (looksBetween in listOf(true, false)) {
            val step = Show().apply {
                see(home)
                val page = list("Flowers", "Plumber")
                see(page)
                tap(page, page.nodes.indexOfFirst { it.role == Role.CHECKBOX })
                if (looksBetween) see(list("Flowers", "Plumber", done = "Flowers"))
                see(list("Plumber", "Flowers", done = "Flowers"))
            }.steps().last()
            assertThat(step.kind to step.values.switchOn).isEqualTo(StepKind.SET_SWITCH to true)
        }
    }

    @Test
    fun `an empty line that the app writes itself is no step`() {
        val chat = Chat("Anna", keyboard = true)
        val steps = Show().apply {
            see(home)
            see(chat.screen)
            type(chat.field, "\n")
            tap(chat.screen, chat.field)
            type(chat.field, "Hello")
        }.steps()
        assertThat(steps.filter { it.kind == StepKind.TYPE }.map { it.values.text }).containsExactly("Hello")
    }

    @Test
    fun `a switch that asks first stays a switch`() {
        val question = screen("com.clock", title = "Alarms") {
            text("Alarms")
            window(WindowKind.APP, "com.clock", "Turn it off?", Box(100, 900, 980, 1_500)) {
                text("Turn off this alarm for good?", box = Box(140, 940, 900, 1_000))
                button("Turn off", box = Box(600, 1_300, 900, 1_400))
            }
        }
        assertThat(afterAlarm(question).kind).isEqualTo(StepKind.SET_SWITCH)
    }

    private val allow = screen("com.google.android.permissioncontroller", title = "Permissions") {
        text("Allow Chat to send you notifications?")
        button("Allow")
        button("Don't allow")
    }
    private val call = screen("com.phone", title = "Incoming call") {
        text("Mom")
        button("Answer")
        button("Decline")
    }

    @Test
    fun `a question of the phone is no app that was opened`() {
        val list = Chats("Anna", "Ben")
        for (first in listOf(true, false)) {
            val s = Show().apply {
                see(home)
                if (!first) see(list.screen)
                see(allow, after = 900)
                tap(allow, 2)
                see(list.screen)
                tap(list.screen, list.rows[0])
                see(Chat("Anna").screen)
                // And another one, long after the last press.
                see(allow, after = 6_000)
                key(Key.BACK)
                see(Chat("Anna").screen)
            }
            assertWithMessage("first $first").that(s.steps().line()).isEqualTo("open($CHAT) pick(Anna#0)")
        }
    }

    @Test
    fun `an app that comes up by itself is only opened when something is done there`() {
        val list = Chats("Anna", "Ben")
        fun show(presses: Boolean) = Show().apply {
            see(home)
            see(list.screen)
            tap(list.screen, list.rows[0])
            see(Chat("Anna").screen)
            see(call, after = 20_000)
            if (presses) tap(call, 2)
        }.steps().line()
        assertThat(show(presses = false)).isEqualTo("open($CHAT) pick(Anna#0)")
        assertThat(show(presses = true)).isEqualTo("open($CHAT) pick(Anna#0) open(com.phone) press(Answer)")
    }

    @Test
    fun `an app from the notifications was opened, also right after a press`() {
        val list = Chats("Anna", "Ben")
        val shade = screen("com.android.systemui", title = "Notifications") { button("Taxi: your shift begins") }
        val s = Show().apply {
            see(home)
            see(list.screen)
            tap(list.screen, list.rows[0])
            see(Chat("Anna").screen)
            see(shade)
            tap(shade, 1)
            see(screen("com.taxi", title = "Shift") { button("Go online") })
        }
        assertThat(s.steps().line()).isEqualTo("open($CHAT) pick(Anna#0) open(com.taxi)")
    }

    @Test
    fun `slow phones and the way back don't open an app a second time`() {
        val list = Chats("Anna", "Ben")
        val map = screen("com.map", title = "Map") { text("You are here") }
        val s = Show().apply {
            see(home)
            see(list.screen)
            tap(list.screen, list.rows[0])
            // Nothing for a moment, and then the other app.
            see(screen("com.android.systemui") { text(" ") })
            see(map, after = 9_000)
            key(Key.BACK)
            see(list.screen)
        }
        assertThat(s.steps().line()).isEqualTo("open($CHAT) pick(Anna#0) back()")
    }

    /** A chat above, and [below] it another app in the same picture. */
    private fun split(below: String): Triple<Screen, Int, Int> {
        var hello = -1
        var other = -1
        val s = screen(CHAT, title = "Chat") {
            hello = button("Say hello", id = "hello", box = Box(40, 900, 500, 1_030))
            window(WindowKind.APP, below, "Below", Box(0, 1_210, 1_080, 2_400)) {
                text("Overview", box = Box(40, 1_260, 500, 1_330))
                other = button("Accounts", box = Box(40, 1_700, 500, 1_830))
            }
        }
        return Triple(s.copy(windows = s.windows.mapIndexed { i, w -> if (i == 0) w.copy(box = Box(0, 0, 1_080, 1_190)) else w }), hello, other)
    }

    @Test
    fun `nothing of a bank beside another app is written down`() {
        for ((app, isBank) in listOf("com.example.mybank" to true, "com.music" to false)) {
            val (both, hello, other) = split(app)
            val maker = Show().apply {
                see(home)
                see(both)
                tap(both, hello)
                see(both)
                tap(both, other)
                see(both.copy(packageName = app))
            }.maker()
            assertThat(maker.stop).isEqualTo(if (isBank) WatchStop.OFF_LIMITS else null)
            assertThat("Accounts" in maker.finish().line()).isEqualTo(!isBank)
            assertThat("Say hello" in maker.finish().line()).isTrue()
        }
    }

    @Test
    fun `a press that opens the bank isn't kept`() {
        val list = Chats("Anna", "Ben")
        val s = Show().apply {
            see(home)
            see(list.screen)
            tap(list.screen, list.rows[0])
            see(screen("com.example.mybank", title = "My bank") { text("Your money") })
        }
        assertThat(s.steps().line()).isEqualTo("open($CHAT)")
    }

    @Test
    fun `the search key counts, also when the results take a moment`() {
        var field = -1
        fun shop(keys: Boolean, results: Int) = screen("com.shop", title = "Shop") {
            field = field(hint = "Search the shop", id = "q", text = "milk", box = Box(40, 100, 1_040, 240))
            if (results ==
                0
            ) {
                text("Offers of the week", box = Box(40, 400, 900, 480))
            } else {
                for (name in listOf("Milk of the farm", "Oat drink", "Rice drink", "Almond drink").take(results)) button(name)
            }
            if (keys) keyboard()
        }
        for (comes in listOf(true, false)) {
            val s = Show().apply {
                see(home)
                see(shop(keys = true, results = 0))
                type(field, "milk", "com.shop")
                see(shop(keys = true, results = 0))
                touchOutside()
                see(shop(keys = false, results = 0))
                see(shop(keys = false, results = 0))
                see(shop(keys = false, results = if (comes) 4 else 0))
            }
            assertThat(s.steps().line()).isEqualTo("open(com.shop) type(milk)" + if (comes) " enter(Search the shop)" else "")
        }
    }

    @Test
    fun `a letter that is corrected with a finger in the text is no second text`() {
        val s = Show().apply {
            val typo = Chat("Anna", typed = "Helo", keyboard = true)
            see(home)
            see(Chat("Anna", keyboard = true).screen)
            type(typo.field, "Helo")
            see(typo.screen)
            tap(typo.screen, typo.field)
            see(typo.screen)
            touchOutside()
            events += RawText(now + 30, CHAT, typo.field, "Hello")
            see(Chat("Anna", typed = "Hello", keyboard = true).screen)
        }
        assertThat(s.steps().line()).isEqualTo("open($CHAT) type(Hello)")
    }

    /** On a slow phone there was no window of anybody for a while, only our own. A task that opens "" can never begin. */
    @Test
    fun `a look without any app is no app`() {
        val chats = Chats("Anna")
        val s = Show()
        s.see(home)
        s.tap(home, 1)
        s.see(screen("") {})
        s.see(screen("") {}, after = 600)
        s.see(chats.screen, after = 4_000)
        assertThat(s.steps().line()).isEqualTo("open($CHAT)")
        // In the middle of an app it says nothing, either.
        s.see(screen("") {})
        s.see(chats.screen)
        assertThat(s.steps().line()).isEqualTo("open($CHAT)")
    }

    /** The field says how it stands while he writes, and it moves a little. */
    @Test
    fun `half a word and then the whole one is one text`() {
        fun page(hint: String, top: Int, text: String? = null): Pair<Screen, Int> {
            var field = 0
            val s = screen("com.words", title = "Words") {
                text("Words")
                field = field(hint, text = text, box = Box(40 + top / 10, top, 1_000, top + 150))
            }
            return s to field
        }
        val (empty, at) = page("Look up a word", 300)
        val (half, there) = page("2 words found", 320, "mi")
        val s = Show().apply {
            see(home)
            see(empty)
            tap(empty, at)
            type(at, "mi", "com.words")
            see(half)
            for (t in listOf("milk", "milk 4", "milk 49")) {
                touchOutside()
                events += RawText(now + 30, "com.words", there, t)
            }
        }
        assertThat(s.steps().line()).isEqualTo("open(com.words) type(milk 49)")
    }

    @Test
    fun `a game that is one picture is pressed where the finger was`() {
        var picture = 0
        val s = screen("com.game", title = "Game") {
            picture = node(Node(role = Role.IMAGE, text = "The big game", clickable = true, box = Box(0, 60, 1_080, 2_300)))
        }
        val steps = Show().apply {
            see(home)
            see(s)
            now += 700
            events += RawTouch(now, TouchKind.TAP, 200, 500)
            see(s)
        }.steps()
        assertThat(steps.map { it.kind }).containsExactly(StepKind.OPEN_APP, StepKind.PRESS_PLACE).inOrder()
        assertThat(steps.last().doer).isEqualTo(Doer.APP)
        assertThat(steps.last().values.y).isWithin(0.02f).of(500f / s.height)
    }

    @Test
    fun `a row that can be folded open is called by its name`() {
        val rows = ArrayList<Int>()
        val s = screen("com.todo", title = "Todo") {
            list {
                for (n in listOf("Calendar", "Letters", "Ideas")) {
                    group(description = "Collapsed") { rows += group(clickable = true, description = "$n\n0 items, Collapsed") { icon(null, clickable = false) } }
                }
            }
        }
        val steps = Show().apply {
            see(home)
            see(s)
            tap(s, rows[1])
            see(s)
        }.steps()
        assertThat(steps.last().mark?.row?.name).startsWith("Letters")
    }

    @Test
    fun `he scrolled after the press, and that is no work of the press`() {
        fun page(top: Int) = screen("com.some", title = "Some") {
            text("Some")
            button("Copy", box = Box(40, 300, 400, 420))
            text("Far away", box = Box(40, top, 400, top + 60))
        }
        fun anyChange(scrolls: Boolean): Boolean = Show().apply {
            see(home)
            see(page(1_900))
            tap(page(1_900), 2)
            see(page(1_900))
            if (scrolls) {
                now += 500
                events += RawTouch(now, TouchKind.MOVE, 500, 1_800, 500, 1_000)
            }
            see(page(1_100))
        }.steps().last { it.kind == StepKind.PRESS }.expected.anyChange
        assertThat(anyChange(scrolls = true)).isFalse()
        assertThat(anyChange(scrolls = false)).isTrue()
    }

    @Test
    fun `a switch that never tells that it was moved`() {
        fun page(on: Boolean) = screen("com.some", title = "Some") {
            text("Some")
            switchRow("Sound", checked = on)
        }
        fun silent(after: Boolean, soon: Boolean = false): Boolean = Show().apply {
            see(home)
            see(page(true))
            tap(page(true), page(true).nodes.indexOfFirst { it.checkable })
            see(page(after))
            if (!soon) now += 2_000
            see(page(after))
        }.steps().last { it.kind == StepKind.SET_SWITCH }.expected.silent
        assertThat(silent(after = true)).isTrue()
        assertThat(silent(after = false)).isFalse()
        // The app may only be slow.
        assertThat(silent(after = true, soon = true)).isFalse()
    }

    @Test
    fun `a press on a button that was off and stayed off is no step`() {
        fun page(on: Boolean) = screen("com.some", title = "Some") {
            text("Some")
            button("Search", enabled = on)
            button("More")
        }
        fun pressed(before: Boolean, after: Boolean, soon: Boolean = false): Int = Show().apply {
            see(home)
            see(page(before))
            tap(page(before), page(before).nodes.indexOfFirst { it.text == "Search" })
            see(page(after))
            if (!soon) now += 2_000
            see(page(after))
        }.steps().count { it.kind == StepKind.PRESS }
        assertThat(pressed(before = false, after = false)).isEqualTo(0)
        // It came on a moment later, or it was on: then the press may have done something that can't be seen.
        assertThat(pressed(before = false, after = true)).isEqualTo(1)
        assertThat(pressed(before = true, after = true)).isEqualTo(1)
        assertThat(pressed(before = true, after = false)).isEqualTo(1)
        assertThat(pressed(before = false, after = false, soon = true)).isEqualTo(1)
    }

    @Test
    fun `how long he thought about a page is no waiting for the app`() {
        fun page(title: String, button: String) = screen("com.some", title = title) {
            text(title)
            button(button)
        }
        val step = Show().apply {
            see(home)
            see(page("One", "Go on"))
            tap(page("One", "Go on"), page("One", "Go on").nodes.indexOfFirst { it.clickable })
            now += 1_000
            see(page("Two", "Finish"))
            now += 30_000
            see(page("Two", "Finish"))
            tap(page("Two", "Finish"), page("Two", "Finish").nodes.indexOfFirst { it.clickable })
        }.steps().last { it.kind == StepKind.PRESS }
        assertThat(step.mark?.name).isEqualTo("Finish")
        assertThat(step.wait.shownMillis).isIn(com.google.common.collect.Range.closed(1_000L, 4_000L))
    }

    @Test
    fun `a text that stays in the app, and a number for it, go to nobody`() {
        fun last(text: String, isFree: Boolean): Step {
            var field = -1
            var ok = -1
            fun page(written: String) = screen("com.units") {
                field = field(hint = "Amount", text = written.ifEmpty { null }, id = "amount")
                ok = button("Submit", id = "ok", box = Box(40, 1_500, 400, 1_620))
            }

            return Show().apply {
                this.isFree = isFree
                see(home)
                see(page(""))
                type(field, text, "com.units")
                see(page(text))
                tap(page(text), ok)
                see(page(""))
                see(page(""), after = 2_000)
            }.steps().last()
        }
        assertThat(last("see you at 5", isFree = false).doer).isEqualTo(Doer.USER)
        assertThat(last("see you at 5", isFree = true).doer).isEqualTo(Doer.APP)
        assertThat(last("72.5", isFree = false).doer).isEqualTo(Doer.APP)
    }

    @Test
    fun `a recipe is saved without anybody who gets it, a mail and an invitation aren't`() {
        fun last(hints: List<String>, button: String?, id: String = "fab"): Step {
            var field = -1
            var ok = -1
            fun page(written: String) = screen("com.cook") {
                hints.forEachIndexed { i, h ->
                    val isMine = i == hints.lastIndex
                    val f = field(hint = h, text = written.takeIf { isMine && it.isNotEmpty() }, id = "f$i", box = Box(40, 300 + i * 200, 1_000, 450 + i * 200))
                    if (isMine) field = f
                }
                ok = button(button, id = id, box = Box(800, 1_900, 1_000, 2_020))
            }
            return Show().apply {
                isFree = false
                see(home)
                see(page(""))
                type(field, "warm soup", "com.cook")
                see(page("warm soup"))
                tap(page("warm soup"), ok)
                see(page(""))
                see(page(""), after = 2_000)
            }.steps().last()
        }
        val forms = listOf(
            listOf("Title", "Description", "Category"),
            listOf("Название", "Описание", "Категория"),
            listOf("שם", "תיאור", "קטגוריה"),
            listOf("Titel", "Beschreibung", "Zutaten"),
            listOf("Enter a name", "Your notes", "Something else"),
        )
        for (f in forms) for (b in listOf("Save", "Done", null)) assertWithMessage("$f $b").that(last(f, b).doer).isEqualTo(Doer.APP)
        val others = listOf(
            listOf("To", "Subject", "Notes"),
            listOf("Title", "Location", "Guests"),
            listOf("Название", "Место", "Кому"),
            listOf("Title", "Category", "Message"),
            listOf("Title", "Description"),
            listOf("件名", "宛先", "本文"),
        )
        for (f in others) assertWithMessage("$f").that(last(f, "Save").doer).isEqualTo(Doer.USER)
        for (b in listOf("Post", "Send", "Share", "Отправить")) assertWithMessage(b).that(last(forms[0], b).doer).isEqualTo(Doer.USER)
        assertThat(last(forms[0], null, id = "btn_send").doer).isEqualTo(Doer.USER)
    }

    @Test
    fun `a finger between two entries is no step, unless something came of it`() {
        fun kinds(more: Boolean, names: Int = 4): List<StepKind> {
            fun page(opened: Boolean) = screen("com.cards") {
                list("cards", box = Box(0, 300, 1_080, 2_200)) {
                    for (i in 0 until names) row("card", box = Box(40, 320 + i * 260, 1_040, 560 + i * 260)) { text("Card $i") }
                }
                if (opened) text("Nothing is chosen any more", box = Box(40, 2_220, 1_000, 2_300))
            }
            return Show().apply {
                see(home)
                see(page(false))
                now += 700
                events += RawTouch(now, TouchKind.TAP, 540, 570, 540, 570)
                see(page(more))
            }.steps().map { it.kind }
        }
        assertThat(kinds(more = false)).containsExactly(StepKind.OPEN_APP)
        assertThat(kinds(more = true)).containsExactly(StepKind.OPEN_APP, StepKind.PRESS_PLACE).inOrder()
        assertThat(kinds(more = false, names = 1)).containsExactly(StepKind.OPEN_APP, StepKind.PRESS_PLACE).inOrder()
    }

    /** The engine was chosen in a list, and above its page stands the bar with the address and "GO". That is nobody's name. */
    @Test
    fun `what is looked for in a browser goes to nobody`() {
        for (go in listOf("GO", "Los", "Перейти")) {
            for (hint in listOf("No Tracking. Just Search...", "Search the web", "Поиск")) {
                var field = -1
                var button = -1
                val engines = screen("com.web", title = "Web") {
                    text("Choose your search engine", box = Box(105, 233, 975, 300))
                    list("engines", box = Box(0, 320, 1_080, 900)) {
                        for (n in 0..3) row("engine", box = Box(40, 340 + n * 130, 1_040, 450 + n * 130)) { text("Engine $n") }
                    }
                }
                fun page(written: String?) = screen("com.web", title = "Web") {
                    field(text = "https://www.engine.com/", id = "address", box = Box(168, 149, 786, 275))
                    button = button(go, id = "go_button", box = Box(807, 149, 933, 275))
                    button("⋮", id = "more", box = Box(933, 149, 1_059, 275))
                    group(role = Role.WEB, box = Box(0, 296, 1_080, 2_337)) {
                        text("Engine 2", box = Box(76, 345, 517, 500))
                        field = field(hint = hint, text = written, box = Box(131, 847, 766, 950))
                        text("Another way to look for things", box = Box(105, 1_220, 895, 1_300))
                    }
                }
                val empty = page(null)
                val steps = Show().apply {
                    see(home)
                    see(engines)
                    tap(engines, engines.nodes.indices.last { engines.nodes[it].clickable } - 2)
                    see(empty)
                    see(empty, after = 1_000)
                    tap(empty, field)
                    see(empty)
                    type(field, "milk 69", "com.web")
                    see(page("milk 69"))
                    tap(page("milk 69"), button)
                    see(page(null), after = 900)
                }.steps()
                assertWithMessage("$go $hint ${steps.line()}").that(steps.filter { it.kind == StepKind.TYPE }).hasSize(1)
                assertWithMessage("$go $hint ${steps.line()}").that(steps.mapNotNull { it.person }).isEmpty()
            }
        }
    }
}
