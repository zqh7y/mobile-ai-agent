package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.WaitProfile
import com.zqh7y.showonce.model.WindowInfo
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** When the seeker stops scrolling, how long it waits and how often it goes back. */
class SeekerTest {
    private val hash = WordHash("seek")

    private val people = listOf("Anna", "Boris", "Carla", "David", "Elena", "Frank", "Gita", "Hanna")

    private fun chats(names: List<String>): Screen = screen("com.chat", title = "Chats") {
        text("Chats", id = "headline")
        list(id = "chats") { for (n in names) row(id = "row") { text(n, id = "name") } }
        button("New chat", id = "new")
    }

    private fun pick(name: String): Step {
        val s = chats(people.take(4) + name)
        val row = s.nodes.indices.first { Look(s).face(it).name == name && s.nodes[it].clickable }
        return Step("s1", StepKind.PICK_IN_LIST, MarkMaker.mark(s, row, hash))
    }

    /** Asks the seeker until it presses or gives up. Everything else moves the app or the clock. */
    private inner class Play(val seeker: Seeker, val page: (Play) -> Screen) {
        var now = 0L
        var at = 0
        var backs = 0
        var reopened = 0
        val down get() = moves.count { it is Move.Scroll && it.forward }
        val up get() = moves.count { it is Move.Scroll && !it.forward }
        val moves = ArrayList<Move>()

        /** Before the first page, or behind the last one, nothing moves. */
        var first = Int.MIN_VALUE
        var last = Int.MAX_VALUE

        fun play(): Move {
            repeat(5_000) {
                val m = seeker.next(Look(page(this)), now)
                if (m !is Move.Wait) moves += m
                when (m) {
                    is Move.Wait -> now += m.millis

                    is Move.Scroll -> {
                        at = (at + if (m.forward) 1 else -1).coerceIn(first, last)
                        now += 300
                    }

                    Move.Back -> {
                        backs++
                        now += 300
                    }

                    is Move.Reopen -> {
                        reopened++
                        now += 300
                    }

                    else -> return m
                }
            }
            error("the seeker never gives up")
        }
    }

    /** Every page has other people on it. */
    private fun page(k: Int) = chats(List(6) { "Person ${'A' + Math.floorMod(k, 26)}${'a' + Math.floorDiv(k, 26) + 5}${'a' + it}" })

    @Test
    fun `a list without an end is left after fifteen pages, and the user is asked`() {
        val p = Play(Seeker(pick("Zoe"), hash)) { page(it.at) }
        assertThat(p.play()).isEqualTo(Move.AskShow)
        assertThat(p.down).isEqualTo(15)
        // Back through what was seen, and then fifteen pages above the start.
        assertThat(p.up).isEqualTo(30)
        assertThat(p.backs + p.reopened).isEqualTo(0)
    }

    @Test
    fun `a list that begins again from the start is left`() {
        val p = Play(Seeker(pick("Zoe"), hash)) { page(Math.floorMod(it.at, 4)) }
        assertThat(p.play()).isEqualTo(Move.AskShow)
        assertThat(p.down).isEqualTo(4)
        assertThat(p.up).isAtMost(5)
    }

    @Test
    fun `a list that doesn't move any more is at its end`() {
        val p = Play(Seeker(pick("Zoe"), hash)) { page(it.at) }.apply {
            first = 0
            last = 3
        }
        assertThat(p.play()).isEqualTo(Move.AskShow)
        // Three pages, and once more to see that nothing moves. The same on the way up.
        assertThat(p.down).isEqualTo(4)
        assertThat(p.up).isEqualTo(4)
    }

    @Test
    fun `a row above the start is found after turning round`() {
        val zoe = chats(people.take(3) + "Zoe" + people.drop(4).take(2))
        val p = Play(Seeker(pick("Zoe"), hash)) { if (it.at == -2) zoe else page(it.at) }.apply {
            first = -4
            last = 2
        }
        val end = p.play()
        assertThat(end).isInstanceOf(Move.Press::class.java)
        val pressed = (end as Move.Press).node
        assertThat(Look(zoe).face(pressed).name).isEqualTo("Zoe")
        assertThat(p.at).isEqualTo(-2)
        assertThat(p.down).isEqualTo(3)
        assertThat(p.up).isEqualTo(4)
    }

    @Test
    fun `one of several people who isn't in the list is skipped and not asked about`() {
        val p = Play(Seeker(pick("Zoe"), hash, oneOfMany = true)) { page(it.at) }.apply {
            first = 0
            last = 2
        }
        assertThat(p.play()).isEqualTo(Move.NobodyThere)
    }

    /** The list of [chats] without anybody in it, or no list at all. */
    private fun empty(hasList: Boolean): Screen = screen("com.chat", title = "Chats") {
        text("Chats", id = "headline")
        if (hasList) list(id = "chats", box = Box(0, 200, 1_080, 1_900)) {} else text("Nobody has written yet", id = "nobody")
        button("New chat", id = "new")
    }

    /** The app needs [none] until it has a list, and [bare] more until somebody is in it. */
    private fun slowly(oneOfMany: Boolean, none: Long, bare: Long, names: List<String>) =
        Play(Seeker(pick("Zoe").copy(wait = WaitProfile(9_000)), hash, oneOfMany = oneOfMany)) {
            when {
                it.now < none -> empty(hasList = false)
                it.now < none + bare -> empty(hasList = true)
                else -> chats(names)
            }
        }

    @Test
    fun `nobody is left out while the list is still coming`() {
        for ((none, bare) in listOf(10_000L to 4_000L, 10_000L to 0L, 0L to 12_000L)) {
            val p = slowly(oneOfMany = true, none, bare, people.take(3) + "Zoe")
            assertWithMessage("$none ms without a list, $bare ms without a row").that(p.play()).isInstanceOf(Move.Press::class.java)
        }
    }

    @Test
    fun `nobody is asked about while the list is still coming`() {
        for ((none, bare) in listOf(10_000L to 4_000L, 10_000L to 0L, 0L to 12_000L)) {
            val p = slowly(oneOfMany = false, none, bare, people.take(3) + "Zoe")
            assertWithMessage("$none ms without a list, $bare ms without a row").that(p.play()).isInstanceOf(Move.Press::class.java)
        }
    }

    @Test
    fun `a number on a wheel makes room for a number, and words stay`() {
        fun isInUse(there: String, text: String): Boolean {
            val s = screen("com.clock", title = "Interval") {
                text("Seconds", id = "head")
                field("Seconds", id = "wheel", text = there)
            }
            val i = s.nodes.indices.first { s.nodes[it].editable }
            return Seeker.isInUse(Look(s), i, Step("s1", StepKind.TYPE, MarkMaker.mark(s, i, hash), values = StepValues(text = text, intoEmpty = true)), false, emptySet())
        }
        assertThat(isInUse("30", "50")).isFalse()
        assertThat(isInUse("Milk and", "50")).isTrue()
        assertThat(isInUse("30", "See you")).isTrue()
        assertThat(isInUse("0541234", "50")).isTrue()
        // Written behind what was there, so nothing of it is lost.
        assertThat(isInUse("Trips", "Trips of May")).isFalse()
    }

    /** Nothing stands outside of its list, so nothing tells this page from others. */
    @Test
    fun `a page that is one long list is looked through before anything leads back`() {
        fun about(at: Int) = screen("com.cards", title = "About") {
            list(box = Box(0, 100, 1_080, 2_300)) {
                for (k in at * 4 until at * 4 + 4) row(clickable = false, box = Box(0, 200 + k % 4 * 400, 1_080, 560 + k % 4 * 400)) { text("Chapter $k of the story") }
                if (at == 2) row(clickable = false, box = Box(0, 1_850, 1_080, 2_100)) { button("More information", id = null, box = Box(800, 1_900, 1_000, 2_020)) }
            }
            // It goes up with the rest, so in the show nobody saw it below.
            if (at == 0) text("About", id = null, box = Box(40, 20, 500, 90))
        }
        val shown = about(2)
        val more = shown.nodes.indices.first { Look(shown).face(it).name == "More information" && shown.nodes[it].clickable }
        val step = Step("s1", StepKind.PRESS, MarkMaker.mark(shown, more, hash))
        assertThat(step.mark?.screen?.isEmpty).isTrue()
        val p = Play(Seeker(step, hash)) { about(it.at) }.apply {
            first = 0
            last = 3
        }
        assertThat(p.play()).isInstanceOf(Move.Press::class.java)
        assertThat(p.backs).isEqualTo(0)
        assertThat(p.down).isEqualTo(2)
    }

    @Test
    fun `a list that stays empty is asked about in time, and never searched`() {
        for (oneOfMany in listOf(false, true)) {
            val p = slowly(oneOfMany, 2_000, 500_000, emptyList())
            assertThat(p.play()).isEqualTo(Move.AskShow)
            assertThat(p.now).isIn(8_000L..50_000L)
            assertThat(p.moves.filterIsInstance<Move.Scroll>()).isEmpty()
        }
    }

    private fun chat(name: String, written: String? = null): Screen = screen("com.chat", title = "Chat") {
        button("Back", id = "back")
        text(name, id = "person")
        list(id = "letters") { row(id = "letter") { text("Good morning", id = "body") } }
        button("Attach a file", id = "attach")
        field("Write something", id = "input", text = written)
        button("Send", id = "send")
    }

    private fun opensChat(name: String) = pick(name).let { it.copy(expected = Expected(newScreen = true, screen = Look(chat(name)).print(hash))) }

    @Test
    fun `an app that opens in somebody else's chat is brought back to the list`() {
        val p = Play(Seeker(opensChat("Zoe"), hash)) { if (it.backs == 0) chat("Boris") else chats(people.take(4) + "Zoe") }
        assertThat(p.play()).isInstanceOf(Move.Press::class.java)
        assertThat(p.moves.first()).isEqualTo(Move.Back)
        assertThat(p.backs).isEqualTo(1)
    }

    @Test
    fun `a chat that somebody is writing in is never left for the list`() {
        val p = Play(Seeker(opensChat("Zoe"), hash)) { chat("Boris", written = "Dear Boris, about") }
        assertThat(p.play()).isEqualTo(Move.AskShow)
        assertThat(p.moves).containsExactly(Move.AskShow)
    }

    @Test
    fun `the empty window of the page before is no pop-up`() {
        val list = chats(people.take(4) + "Zoe")
        val app = WindowInfo(WindowKind.APP, "com.chat", "Messages", Box(0, 0, list.width, list.height), active = true)
        fun with(top: WindowInfo) = list.copy(windows = listOf(app, top), nodes = list.nodes.map { it.copy(window = 0) })
        val before = WindowInfo(WindowKind.OTHER, title = "Messages", box = app.box, layer = 1)
        assertThat(Play(Seeker(pick("Zoe"), hash)) { with(before) }.play()).isInstanceOf(Move.Press::class.java)
        assertThat(Play(Seeker(pick("Zoe"), hash)) { with(before.copy(title = "News")) }.play()).isInstanceOf(Move.AskPopup::class.java)
    }

    /** Small lists at the top, and the chats below them come later. */
    private fun withStories(names: List<String>?): Screen = screen("com.chat", title = "Chats") {
        text("Chats", id = "headline")
        list(id = "stories", box = Box(0, 200, 1_080, 320)) { for (n in people.take(3)) row(id = "story") { text(n, id = "label") } }
        if (names != null) list(id = "chats", box = Box(0, 340, 1_080, 2_000)) { for (n in names) row(id = "row") { text(n, id = "name") } }
    }

    @Test
    fun `other lists on the page say nothing about who is in ours`() {
        for (empty in listOf(null, emptyList<String>())) {
            val p = Play(Seeker(pick("Zoe"), hash, oneOfMany = true)) { if (it.now < 5_000) withStories(empty) else withStories(listOf("Ben", "Zoe")) }
            assertThat(p.play()).isInstanceOf(Move.Press::class.java)
        }
        val never = Play(Seeker(pick("Zoe"), hash, oneOfMany = true)) { withStories(null) }
        assertThat(never.play()).isEqualTo(Move.AskShow)
    }

    @Test
    fun `a list that isn't finished yet leaves nobody out`() {
        for (first in listOf(listOf("Invite friends"), listOf("Archived"), listOf("Loading…"), people.take(1), people.take(4))) {
            val p = Play(Seeker(pick("Zoe"), hash, oneOfMany = true)) { chats(if (it.now < 5_000) first else people.take(4) + "Zoe") }
            assertWithMessage("$first").that(p.play()).isInstanceOf(Move.Press::class.java)
        }
        // One lonely row, or a page that was only read in part: that is no list to be sure of.
        for (page in listOf(chats(listOf("Invite friends")), chats(people.take(4)).copy(cut = true))) {
            assertThat(Play(Seeker(pick("Zoe"), hash, oneOfMany = true)) { page }.play()).isEqualTo(Move.AskShow)
        }
    }

    @Test
    fun `whoever isn't in a short list is still left out soon`() {
        val p = slowly(oneOfMany = true, 0, 0, people.take(3))
        assertThat(p.play()).isEqualTo(Move.NobodyThere)
        assertThat(p.now).isLessThan(10_000)
    }

    // ---- Patience -------------------------------------------------------------------------------------------------------

    private fun taxi(isReady: Boolean, extra: String = "Help"): Screen = screen("com.taxi", title = "Shift") {
        text("Good morning", id = "hello")
        text("You are free", id = "state")
        button("Go online", id = "go", enabled = isReady)
        button(extra, id = "help")
    }

    private fun go(shownMillis: Long): Step {
        val s = taxi(isReady = true)
        val node = s.nodes.indices.first { s.nodes[it].text == "Go online" }
        return Step("s1", StepKind.PRESS, MarkMaker.mark(s, node, hash), wait = WaitProfile(shownMillis))
    }

    @Test
    fun `it gives up after three times the time of the show, but not before 8 and not after 45 seconds`() {
        // The button is there and stays grey. A look every quarter of a second, so a bit later is fine.
        for ((shown, limit) in listOf(0L to 8_000L, 1_000L to 8_000L, 4_000L to 12_000L, 10_000L to 30_000L, 60_000L to 45_000L)) {
            val p = Play(Seeker(go(shown), hash)) { taxi(isReady = false) }
            assertWithMessage("shown $shown").that(p.play()).isEqualTo(Move.AskShow)
            assertWithMessage("shown $shown").that(p.now).isAtLeast(limit)
            assertWithMessage("shown $shown").that(p.now).isAtMost(limit + 250)
        }
    }

    @Test
    fun `a button that is ready just in time is still pressed`() {
        val p = Play(Seeker(go(4_000), hash)) { taxi(isReady = it.now >= 11_000) }
        assertThat(p.play()).isInstanceOf(Move.Press::class.java)
        assertThat(p.now).isLessThan(12_000)
    }

    @Test
    fun `it looks every tenth of a second at first and every quarter later`() {
        val seeker = Seeker(go(0), hash)
        val grey = Look(taxi(isReady = false))
        fun wait(now: Long) = (seeker.next(grey, now) as Move.Wait).millis
        assertThat(listOf(wait(0), wait(1_900), wait(2_000), wait(7_000))).containsExactly(100L, 100L, 250L, 250L).inOrder()
    }

    /** Another page of the same app, one that nobody showed. */
    private fun news(k: Int) = screen("com.taxi", title = "News") {
        text("Autumn prices, part $k", id = "news_title")
        text("Written yesterday", id = "news_date")
        button("Share", id = "share")
    }

    @Test
    fun `it goes back three times at most, then it starts the app anew once, then it asks`() {
        val p = Play(Seeker(go(0), hash)) { news(it.backs) }
        assertThat(p.play()).isEqualTo(Move.AskShow)
        assertThat(p.moves).containsExactly(Move.Back, Move.Back, Move.Back, Move.Reopen("com.taxi"), Move.AskShow).inOrder()
    }

    private fun letter(text: String?) = screen("com.taxi", title = "Letter") {
        text("To the office", id = "to")
        field("Your letter", id = "letter", text = text)
        button("Attach", id = "attach")
    }

    @Test
    fun `it never leaves a page with a text that somebody wrote`() {
        val p = Play(Seeker(go(0), hash)) { letter("Dear Mrs. Gold, about") }
        assertThat(p.play()).isEqualTo(Move.AskShow)
        assertThat(p.moves).containsExactly(Move.AskShow)
    }

    @Test
    fun `it leaves the same page when the field is empty, only shows its hint, or has a text the app wrote itself`() {
        for (text in listOf(null, "", "Your letter", "On my way")) {
            val p = Play(Seeker(go(0), hash, ownTexts = setOf(Clean.text("On my way")))) { if (it.backs > 0) taxi(isReady = true) else letter(text) }
            assertWithMessage("text $text").that(p.play()).isInstanceOf(Move.Press::class.java)
            assertWithMessage("text $text").that(p.backs).isEqualTo(1)
        }
    }

    /** The same page with a box that opens a list, the way some apps build it: a field with the box in the same place. */
    private fun choice(text: String) = letter(text).let { s ->
        val field = s.nodes.first { it.editable }
        s.copy(nodes = s.nodes + field.copy(role = Role.PICKER, editable = false, text = null, hint = null, viewId = null))
    }

    @Test
    fun `what was chosen from a list is no text that somebody wrote`() {
        val p = Play(Seeker(go(0), hash)) { if (it.backs > 0) taxi(isReady = true) else choice("Auto") }
        assertThat(p.play()).isInstanceOf(Move.Press::class.java)
        assertThat(p.backs).isEqualTo(1)
        // Longer than a choice: it may be written, whatever the box says.
        val q = Play(Seeker(go(0), hash)) { choice("Dear Mrs. Gold, about") }
        assertThat(q.play()).isEqualTo(Move.AskShow)
        assertThat(q.moves).containsExactly(Move.AskShow)
    }

    @Test
    fun `an app that somebody is writing in isn't left after going back led there`() {
        // "Back" led out of the taxi app, into a half-written letter of another one.
        val mail = letter("Dear Mrs. Gold, about").let { s ->
            s.copy(packageName = "com.mail", windows = s.windows.map { it.copy(packageName = "com.mail") })
        }
        val p = Play(Seeker(go(0), hash)) { if (it.backs == 0) news(0) else mail }
        p.play()
        assertThat(p.moves).containsExactly(Move.Back, Move.AskShow).inOrder()
    }

    // ---- Pages that move, are longer than they were, or have something on them ------------------------------------------

    private fun match(now: Long, isDown: Boolean) = screen("com.match", title = "Match") {
        text("Red against blue", id = "teams")
        text("${now / 100}", id = "clock")
        list(id = "all", role = Role.GROUP, box = Box(0, 400, 1080, 2200)) {
            text("Two goals so far", id = "goals")
            if (isDown) button("Join in", id = "join") else text("News of the day", id = "news")
        }
    }

    private fun join(): Step {
        val s = match(0, isDown = true)
        return Step("s1", StepKind.PRESS, MarkMaker.mark(s, s.nodes.indices.first { s.nodes[it].text == "Join in" }, hash))
    }

    @Test
    fun `a page with a running clock is searched as well`() {
        val p = Play(Seeker(join(), hash, justOpened = true)) { match(it.now, isDown = it.at > 0) }
        assertThat(p.play()).isInstanceOf(Move.Press::class.java)
        assertThat(p.backs + p.reopened).isEqualTo(0)
    }

    private fun note(isTold: Boolean) = screen("com.note", title = "Note", width = 1080, height = 2400) {
        text("Shopping", id = "name")
        button("Save", id = "save", box = Box(42, 2190, 1038, 2316))
        if (isTold) {
            group(id = "bar", clickable = true, box = Box(42, 2100, 1038, 2330)) { text("You are offline", id = "message", box = Box(80, 2120, 900, 2300)) }
        }
    }

    @Test
    fun `a message at the bottom gets its time to go away`() {
        val s = note(isTold = false)
        val step = Step("s1", StepKind.PRESS, MarkMaker.mark(s, s.nodes.indices.first { s.nodes[it].text == "Save" }, hash))
        val p = Play(Seeker(step, hash)) { note(isTold = it.now < 5_000) }
        assertThat(p.play()).isInstanceOf(Move.Press::class.java)
        assertThat(p.now).isAtLeast(5_000)
        assertThat(p.moves).hasSize(1)
        // One that stays is asked about.
        assertThat(Play(Seeker(step, hash)) { note(isTold = true) }.play()).isInstanceOf(Move.AskPopup::class.java)
    }

    private fun rating(isTold: Boolean, isAsked: Boolean = true) = screen("com.note", title = "Note", width = 1080, height = 2400) {
        text("Shopping", id = "name")
        button("Save", id = "save", box = Box(42, 2190, 1038, 2316))
        if (isAsked) {
            group(id = "sheet", clickable = true, box = Box(0, 1800, 1080, 2400)) {
                text("Do you like this app?", id = "ask", box = Box(42, 1850, 1038, 1920))
                button("Maybe later", id = "no", box = Box(42, 2090, 529, 2220))
                button("Rate it", id = "yes", box = Box(550, 2090, 1038, 2220))
            }
        }
        if (isTold) {
            group(id = "bar", clickable = true, box = Box(42, 2050, 1038, 2230)) { text("You are offline", id = "message", box = Box(80, 2060, 900, 2200)) }
        }
    }

    /** The app knew "Maybe later" and asked all the same, because a message lay on it for a few seconds. */
    @Test
    fun `a message on the learned button gets its time to go away, too`() {
        val s = rating(isTold = false, isAsked = false)
        val step = Step("s1", StepKind.PRESS, MarkMaker.mark(s, s.nodes.indices.first { s.nodes[it].text == "Save" }, hash))
        val asked = rating(isTold = false)
        val no = Step("p1", StepKind.PRESS, MarkMaker.mark(asked, asked.nodes.indices.first { asked.nodes[it].text == "Maybe later" }, hash), sometimes = true)
        val p = Play(Seeker(step, hash, sometimes = listOf(no))) { rating(isTold = it.now < 5_000) }
        assertThat(p.play()).isInstanceOf(Move.ClosePopup::class.java)
        assertThat(p.now).isAtLeast(5_000)
    }

    /** The button lies half below the edge of its list, and Android doesn't tell the words on it. */
    private fun login(isCut: Boolean) = screen("com.mail", title = "Log in", width = 2400, height = 1080) {
        text("Welcome back", id = "hello", box = Box(100, 40, 900, 120))
        list(id = "all", role = Role.GROUP, box = Box(100, 210, 2300, 1016)) {
            text("You were logged out", id = "why", box = Box(140, 300, 900, 360))
            group(id = "go", clickable = true, box = if (isCut) Box(140, 976, 2260, 1016) else Box(140, 700, 2260, 800)) {
                if (!isCut) text("Log in", box = Box(1100, 720, 1300, 780))
            }
        }
    }

    @Test
    fun `a button cut off by the edge is brought into view before anybody is asked`() {
        val s = login(isCut = false)
        val step = Step("s1", StepKind.PRESS, MarkMaker.mark(s, s.nodes.indices.first { s.nodes[it].clickable }, hash))
        val p = Play(Seeker(step, hash)) { login(isCut = it.at == 0) }
        assertThat(p.play()).isInstanceOf(Move.Press::class.java)
        assertThat(p.moves.first()).isInstanceOf(Move.Scroll::class.java)
        assertThat(Play(Seeker(step, hash)) { login(isCut = true) }.play()).isInstanceOf(Move.AskWhich::class.java)
    }

    @Test
    fun `the bar of the page itself is no window to close, and what lies under it is brought into view`() {
        fun settings(y: Int) = screen("com.notes", title = "Settings") {
            text("Settings", id = "headline")
            list(id = "all", role = Role.GROUP, box = Box(0, 275, 1_080, 2_337)) {
                text("Storage", box = Box(53, y - 400, 600, y - 340))
                button("Archive", box = Box(53, y, 1_028, y + 205))
            }
            listOf("Home", "Tags", "You").forEachIndexed { k, t -> button(t, box = Box(66 + k * 320, 2_106, 380 + k * 320, 2_253)) }
        }
        val s = settings(1_200)
        val step = Step("s1", StepKind.PRESS, MarkMaker.mark(s, s.nodes.indices.first { s.nodes[it].text == "Archive" }, hash))
        val p = Play(Seeker(step, hash)) { settings(if (it.at == 0) 2_080 else 1_300) }
        assertThat(p.play()).isInstanceOf(Move.Press::class.java)
        assertThat(p.moves.first()).isInstanceOf(Move.Scroll::class.java)
        val stays = Play(Seeker(step, hash)) { settings(2_080) }
        assertThat(stays.play()).isNotInstanceOf(Move.Press::class.java)
    }

    /** Books, every one with its own "Keep" below it. [hidden] have their button below the edge. */
    private fun shelf(vararg books: String, hidden: Set<String> = emptySet()): Screen = screen("com.books", title = "Books") {
        text("Books", id = "headline")
        list(id = "shelf", box = Box(0, 200, 1_080, 1_900)) {
            for (n in books) {
                row(id = "book", clickable = false) {
                    text(n, id = "name")
                    text("180 pages", id = "size")
                    if (n !in hidden) button("Keep", id = "keep")
                }
            }
        }
        button("My books", id = "mine")
    }

    private val garden = "The garden"

    private fun keep(): Step {
        val s = shelf("The road", garden, "The river")
        val mark = s.nodes.indices.filter { s.nodes[it].clickable }.map { MarkMaker.mark(s, it, hash) }.single { it.row?.name == garden }
        assertThat(mark.row?.whole).isFalse()
        return Step("s1", StepKind.PRESS, mark)
    }

    @Test
    fun `the same name again further down is asked about when the first one went by without its button`() {
        val pages = listOf(shelf("The road", garden, hidden = setOf(garden)), shelf("The river", "The sea"), shelf("The hill", garden))
        val p = Play(Seeker(keep(), hash)) { pages[it.at] }.apply {
            first = 0
            last = 2
        }
        assertThat(p.play()).isInstanceOf(Move.AskWhich::class.java)
        assertThat(p.at).isEqualTo(2)
    }

    @Test
    fun `the same name still in view after a scroll is the same one`() {
        val pages = listOf(shelf("The road", garden, hidden = setOf(garden)), shelf(garden, "The river"))
        val p = Play(Seeker(keep(), hash)) { pages[it.at] }.apply {
            first = 0
            last = 1
        }
        assertThat(p.play()).isInstanceOf(Move.Press::class.java)
        assertThat(p.at).isEqualTo(1)
    }

    @Test
    fun `on the way back the only one is pressed`() {
        val pages = listOf(shelf("The hill", garden), shelf(garden, "The road", hidden = setOf(garden)), shelf("The river", "The sea"))
        val p = Play(Seeker(keep(), hash)) { pages[it.at] }.apply {
            at = 1
            first = 0
            last = 2
        }
        assertThat(p.play()).isInstanceOf(Move.Press::class.java)
        assertThat(p.at).isEqualTo(0)
    }

    private fun webChats(isFull: Boolean) = screen("com.web", title = "Web") {
        group(role = Role.WEB, box = Box(0, 128, 1080, 2337)) {
            button("Menu", id = "menu", box = Box(7, 135, 139, 267))
            text("Chats", id = "title", box = Box(168, 167, 790, 235))
            group(box = Box(0, 275, 1080, 2337)) {
                if (isFull) for ((k, n) in listOf("Anna", "Ben", "Emil").withIndex()) button(n, id = "row", box = Box(0, 300 + k * 200, 1080, 480 + k * 200))
            }
        }
    }

    @Test
    fun `a web page whose middle never comes is opened anew once`() {
        val s = webChats(isFull = true)
        val step = Step("s1", StepKind.PRESS, MarkMaker.mark(s, s.nodes.indices.first { s.nodes[it].text == "Ben" }, hash))
        val p = Play(Seeker(step, hash, justOpened = true)) { webChats(isFull = it.reopened > 0) }
        assertThat(p.play()).isInstanceOf(Move.Press::class.java)
        assertThat(p.reopened).isEqualTo(1)
        // It doesn't go on like this for ever, and never after something was done in the app.
        val stuck = Play(Seeker(step, hash, justOpened = true)) { webChats(isFull = false) }
        assertThat(stuck.play()).isEqualTo(Move.AskShow)
        assertThat(stuck.reopened).isEqualTo(1)
        val later = Play(Seeker(step, hash)) { webChats(isFull = false) }
        assertThat(later.play()).isEqualTo(Move.AskShow)
        assertThat(later.reopened).isEqualTo(0)
    }

    /** The browser forgot what is in Anna's row and says only the whole of it. */
    @Test
    fun `a game that only paints isn't waited for again and again`() {
        fun play(mayReopen: Boolean) = Play(Seeker(pick("Zoe"), hash, mayReopen = mayReopen)) { screen("com.chat", title = "Chats") { group(box = Box(0, 0, 1080, 2400)) {} } }
        for (mayReopen in listOf(true, false)) {
            val p = play(mayReopen)
            assertThat(p.play()).isInstanceOf(Move.AskShow::class.java)
            assertThat(p.backs).isEqualTo(1)
            assertThat(p.reopened).isEqualTo(if (mayReopen) 1 else 0)
            assertThat(p.now).isLessThan(110_000)
        }
    }

    private fun webList(isWhole: Boolean) = screen("com.web", title = "Web") {
        group(role = Role.WEB, box = Box(0, 128, 1080, 2337)) {
            text("Chats", id = "title", box = Box(168, 167, 790, 235))
            list(id = "chats", box = Box(0, 275, 1080, 2337)) {
                for ((k, n) in listOf("Ben", "Anna", "Emil", "Olga", "Mia").withIndex()) {
                    val y = 300 + k * 200
                    row(id = "chat", description = "$n Hello 12:30", box = Box(0, y, 1080, y + 180)) {
                        if (isWhole || n != "Anna") {
                            text(n, id = "name", box = Box(160, y + 20, 800, y + 80))
                            text("Hello", id = "last", box = Box(160, y + 90, 800, y + 140))
                            text("12:30", id = "time", box = Box(900, y + 20, 1060, y + 80))
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `a web page that lost a name is opened anew, and nobody is left out because of it`() {
        val s = webList(isWhole = true)
        assertThat(s.webIsIncomplete()).isFalse()
        val row = s.nodes.indices.first { s.nodes[it].description?.startsWith("Anna") == true }
        val step = Step("s1", StepKind.PICK_IN_LIST, MarkMaker.mark(s, row, hash))
        val p = Play(Seeker(step, hash, justOpened = true)) { webList(isWhole = it.reopened > 0) }
        assertThat(p.play()).isInstanceOf(Move.Press::class.java)
        assertThat(p.reopened).isEqualTo(1)
        val later = Play(Seeker(step, hash, oneOfMany = true)) { webList(isWhole = false) }
        assertThat(later.play()).isNotEqualTo(Move.NobodyThere)
        assertThat(later.reopened).isEqualTo(0)
    }

    /** A game counts the seconds. That is no page that still moves, and he doesn't wait two minutes for the question. */
    @Test
    fun `a clock that runs on the page doesn't keep it waiting`() {
        fun waited(clock: Boolean): Long {
            val p = Play(Seeker(pick("Anna"), hash)) { p ->
                screen("com.chat", title = "Game") {
                    text("Blocks", id = "title")
                    text(if (clock) "0:%02d".format(p.now / 100 % 60) else "0:00", id = "time")
                    button("Undo", id = "undo")
                }
            }
            p.play()
            return p.now
        }
        assertThat(waited(clock = true)).isAtMost(waited(clock = false) + 1_000)
    }

    /** The bars at the top and at the bottom are the same on every page of the app. It is another page all the same, and waiting won't bring the button. */
    @Test
    fun `an app that was left open on a page with the same bars begins at its start`() {
        fun page(vararg own: String) = screen("com.photos", title = "Photos") {
            for (t in listOf("Photos", "Albums", "Search", "Settings", "Help")) text(t)
            for ((k, t) in own.withIndex()) button(t, id = null, box = Box(40, 900 + k * 200, 500, 1_020 + k * 200))
        }
        val shown = page("Today", "By date")
        val step = Step("s1", StepKind.PRESS, MarkMaker.mark(shown, shown.nodes.indexOfLast { it.clickable }, hash))
        val p = Play(Seeker(step, hash, justOpened = true)) { if (it.reopened > 0) shown else page("New album") }
        assertThat(p.play()).isInstanceOf(Move.Press::class.java)
        assertThat(p.reopened).isEqualTo(1)
        assertThat(p.now).isLessThan(20_000)
        // What was done in the app already would be lost.
        val later = Play(Seeker(step, hash, justOpened = false)) { page("New album") }
        assertThat(later.play()).isEqualTo(Move.AskShow)
        assertThat(later.reopened).isEqualTo(0)
    }
}
