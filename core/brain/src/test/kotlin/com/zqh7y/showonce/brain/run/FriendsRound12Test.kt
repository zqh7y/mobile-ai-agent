package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Answer
import com.zqh7y.showonce.brain.Bubble
import com.zqh7y.showonce.brain.ChatLines
import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.brain.Finder
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.Persons
import com.zqh7y.showonce.brain.SentText
import com.zqh7y.showonce.brain.States
import com.zqh7y.showonce.brain.Surround
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.ScreenPrint
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** Questions that nobody needs, and the pages beside them on which they are needed, made up for this. */
class FriendsRound12Test {
    private val hash = WordHash("round12")

    /** A chat without a list, like in a browser: [said] with the hour, one below the other, then what [below] puts there, then the field. */
    private fun chat(vararg said: Pair<String, String>, below: ScreenBuilder.() -> Unit = {}): Look = Look(
        screen("com.talk") {
            icon("Back", box = Box(10, 100, 120, 200))
            text("Vera", box = Box(150, 110, 600, 190))
            group(box = Box(0, 220, 1080, 2300)) {
                said.forEachIndexed { k, (words, hour) -> bubble(words, hour, 700 + k * 120) }
                below()
                field(hint = "Write here", text = "good night", box = Box(150, 1500, 900, 1620))
                icon("Emoji", box = Box(20, 1500, 140, 1620))
                icon("Send", box = Box(920, 1500, 1060, 1620))
            }
        },
    )

    private fun ScreenBuilder.bubble(words: String, hour: String?, top: Int, button: String? = null) = group(box = Box(30, top, 700, top + 100)) {
        text(words, box = Box(40, top, 560, top + 50))
        hour?.let { text(it, box = Box(40, top + 55, 200, top + 100)) }
        button?.let { icon(it, box = Box(600, top + 5, 690, top + 95)) }
    }

    private fun Look.node(name: String) = screen.nodes.indices.last { (screen.nodes[it].description ?: screen.nodes[it].text) == name }
    private fun Look.field() = screen.nodes.indices.last { screen.nodes[it].editable }
    private fun Look.hasBubble(name: String) = Bubble.has(this, node(name), field())
    private val calm = chat("are you there" to "7:10", "on my way" to "7:30")
    private fun Look.isOtherMode(vararg pressed: String) =
        SentText.isInOtherMode(this, node("Send"), calm.print(hash), hash, listOf("Vera"), listOf("Vera"), pressed.map(Clean::text))

    // ---- What hangs at the field --------------------------------------------------------------------------------------

    @Test
    fun `a voice, a picture or a page in the last message is no bar at the field`() {
        for ((words, button) in listOf("Voice note, 0:41" to "Listen", "[Picture]" to "Picture", "harbour.example/boats" to "Boats at dawn")) {
            val l = chat("are you there" to "7:10", "on my way" to "7:30") { bubble(words, "7:44", 1390, button) }
            assertWithMessage(words).that(l.hasBubble(button)).isTrue()
            assertWithMessage(words).that(l.isOtherMode()).isFalse()
        }
        val voices = chat("Voice note, 0:52" to "7:10", "Voice note, 0:19" to "7:30", "fine" to "7:31") { bubble("Voice note, 0:41", "7:44", 1390, "Listen") }
        assertThat(voices.isOtherMode()).isFalse()
    }

    @Test
    fun `a bar at the field stays one, however much it looks like a message`() {
        fun bar(words: String, hour: String?, button: String = "Listen") =
            chat("are you there" to "7:10", "on my way" to "7:30", "bring the blue cups" to "7:35") { bubble(words, hour, 1390, button) }.isOtherMode()
        assertThat(bar("Forwarded from Milo", null, "Drop")).isTrue()
        // A voice he recorded and hasn't sent: how long it is, and no hour.
        assertThat(bar("Voice note", "0:41")).isTrue()
        assertThat(bar("Voice note, 0:41", null)).isTrue()
        // The message he answers to, once more with everything.
        assertThat(bar("bring the blue cups", "7:35", "Undo")).isTrue()
        // Whoever can close it, closes a bar.
        assertThat(bar("Pinned by Milo", "7:44", "Close")).isTrue()
        // It isn't in line with any message.
        val apart = chat("are you there" to "7:10", "on my way" to "7:30") {
            group(box = Box(200, 1390, 1000, 1490)) {
                text("Goes out later", box = Box(210, 1390, 700, 1440))
                text("8:00", box = Box(210, 1445, 330, 1490))
                icon("Drop it", box = Box(900, 1395, 990, 1485))
            }
        }
        assertThat(apart.isOtherMode()).isTrue()
    }

    @Test
    fun `the button that this task presses beside a message is no way out of anything`() {
        val l = chat("are you there" to "7:10", "on my way" to "7:30") {
            text("have you eaten", box = Box(40, 1390, 560, 1440))
            icon("Answer her", box = Box(720, 1390, 810, 1480))
        }
        assertThat(l.isOtherMode()).isTrue()
        assertThat(l.isOtherMode("Answer her")).isFalse()
        val bar = chat { text("Forwarded from Milo", box = Box(40, 1390, 560, 1440)).also { icon("Remove", box = Box(720, 1390, 810, 1480)) } }
        assertThat(bar.isOtherMode("Remove")).isTrue()
    }

    @Test
    fun `the title of a page that she sent is nothing that the app says`() {
        fun lines(hour: String?) = chat("are you there" to "7:10", "on my way" to "7:30") {
            group(box = Box(30, 1200, 700, 1300)) {
                text("harbour.example/boats", box = Box(40, 1200, 450, 1250))
                hour?.let { text(it, box = Box(40, 1255, 200, 1300)) }
                group(clickable = true, box = Box(460, 1205, 690, 1295)) { text("Nine quiet boats at dawn", box = Box(470, 1210, 680, 1290)) }
            }
        }.let { l -> ChatLines.of(l, l.node("Send"), "Vera", hash, emptySet(), listOf("good night")).map { it.line } }
        assertThat(lines("7:44")).isEmpty()
        assertThat(lines(null)).contains("nine quiet boats at dawn")
    }

    // ---- Sent today -----------------------------------------------------------------------------------------------------

    @Test
    fun `his own words from just now say nothing about the picture that comes after them`() {
        fun page(vararg own: String) = Look(
            screen("com.talk") {
                text("Vera", box = Box(150, 110, 600, 190))
                text("Today", box = Box(400, 600, 680, 650))
                own.forEachIndexed { k, t -> text(t, box = Box(560, 700 + k * 100, 1060, 780 + k * 100)) }
                field(hint = "Write here", box = Box(150, 1500, 900, 1620))
            },
        )
        val came = listOf("good night", "[Picture]").mapNotNull(hash::line).toSet()
        assertThat(SentText.hasOwnToday(page("good night"), came, hash)).isTrue()
        assertThat(SentText.hasOwnToday(page("good night"), came, hash, listOf("good night"))).isFalse()
        assertThat(SentText.hasOwnToday(page("good night", "[Picture]"), came, hash, listOf("good night"))).isTrue()
    }

    // ---- Whose chat it is -------------------------------------------------------------------------------------------------

    @Test
    fun `a name and since when she is away in one piece are still her, also without small letters`() {
        assertThat(States.cut("נעה\nביקרה כאן בשעה 8:12")).isEqualTo("נעה")
        assertThat(States.cut("נעה\nמירב, יעל 8:12")).isNull()
        assertThat(States.cut("נעה\nקומה 3 בשעה 8:12")).isNull()
        val l = Look(
            screen("com.talk") {
                node(Node(role = Role.GROUP, description = "נעה\nביקרה כאן בשעה 8:12", box = Box(150, 110, 900, 190)))
                field(hint = "כאן כותבים", box = Box(150, 2000, 900, 2120))
            },
        )
        assertThat(Persons.isFor(l, "נעה")).isTrue()
        assertThat(Persons.isFor(l, "נע")).isFalse()
    }

    @Test
    fun `a short message that is one piece with its hour proves that it is his`() {
        fun page(said: String, left: Int = 560): Screen = screen("com.talk") {
            text("Vera", box = Box(150, 110, 600, 190))
            node(Node(role = Role.GROUP, description = said, box = Box(left, 700, left + 500, 800)))
            field(hint = "Write here", box = Box(150, 1500, 900, 1620))
        }
        for (said in listOf("hi\n9:05", "hi\n9:05 AM\nDelivered", "hi\n9:05, Read")) assertWithMessage(said).that(SentText.isHisOwn(Look(page(said)), "hi")).isTrue()
        for (said in listOf("hi\nVera", "hi you\n9:05", "hi\n9:05\nfrom Milo", "oh hi\n9:05")) {
            assertWithMessage(said).that(SentText.isHisOwn(Look(page(said)), "hi")).isFalse()
        }
        assertThat(SentText.isHisOwn(Look(page("hi\n9:05", left = 20)), "hi")).isFalse()
    }

    @Test
    fun `where rows are read aloud in one piece, the little picture is pressed as in the show`() {
        val mates = listOf("Ines", "Tobias", "Ruth")
        val form = Form8(hasHeads = true, isOnePiece = true)
        fun day(change: Mates8.() -> Unit): Pair<Mates8, FakePhone> {
            val w = Mates8(mates, form)
            for ((k, all) in w.lines.values.withIndex()) {
                all += Mates8.Line("good night", isMine = true, at = "9:0$k", isToday = false, state = "Sent")
                all += Mates8.Line(listOf("done", "later", "maybe")[k], isMine = false, at = "1$k:12", isToday = false)
            }
            w.change()
            return w to FakePhone(w).also { it.run(Mates8.show(mates, form, "good night")) }
        }
        val (w, phone) = day { heads = listOf("Tobias", "Ruth", "Ines") }
        assertWithMessage("${phone.questions}, ${phone.turns}").that(phone.questions.size + phone.turns.size).isEqualTo(0)
        assertThat(w.got.map { it.first }).containsExactlyElementsIn(mates).inOrder()
        // Two pictures with this name are two people.
        val (_, twice) = day { heads = listOf("Tobias", "Ines", "Ruth", "Ines") }
        assertThat(twice.questions.size + twice.turns.size).isGreaterThan(0)
    }

    @Test
    fun `another address on plain buttons side by side at the bottom is another account`() {
        fun page(account: String, shop: String = "Shop") = Look(
            screen("com.talk") {
                text("Talks", box = Box(40, 100, 500, 180))
                button(shop, box = Box(40, 1200, 500, 1300))
                button(account, box = Box(10, 2265, 360, 2380))
                button("Calls", box = Box(370, 2265, 710, 2380))
                button("Talks", box = Box(720, 2265, 1070, 2380))
            },
        )
        val known = page("@mia").print(hash).texts
        fun asks(l: Look) = Surround.onList(l, hash, known, known)
        assertThat(asks(page("@mia"))).isEmpty()
        assertThat(asks(page("@mia.bakes"))).containsExactly("@mia.bakes")
        assertThat(asks(page("@mia", shop = "@boats"))).isEmpty()
    }

    // ---- The field -----------------------------------------------------------------------------------------------------------

    @Test
    fun `the field of a chat is the one from the show, whatever people wrote since then`() {
        val mates = listOf("Ines", "Tobias", "Ruth")
        for (form in listOf(Form8(), Form8(address = "Address or search"), Form8(hasMic = true))) {
            val task = Mates8.show(mates, form, "good night")
            val w = Mates8(mates, form)
            for ((k, all) in w.lines.values.withIndex()) {
                for (n in 1..5) all += Mates8.Line("${listOf("boat", "lamp", "cups", "tent", "rope")[n - 1]} number $k", isMine = false, at = "$n:2$k", isToday = false)
                all += Mates8.Line("good night", isMine = true, at = "9:0$k", isToday = false, state = "Sent")
                all += Mates8.Line(listOf("done", "later", "maybe")[k], isMine = false, at = "1$k:12", isToday = false)
            }
            val phone = FakePhone(w)
            val r = phone.run(task)
            assertWithMessage("${phone.questions}, ${phone.turns}").that(phone.questions.size + phone.turns.size).isEqualTo(0)
            assertThat(w.got.map { it.first }).containsExactlyElementsIn(mates).inOrder()
            assertThat((r as RunResult.Done).notes).isEmpty()
        }
    }

    @Test
    fun `Send beside the field is found on a page where everybody wrote something else since then`() {
        fun ScreenBuilder.inside(top: Int, words: List<String>, beside: String) {
            icon("Back", box = Box(10, 100, 120, 200))
            text("Vera", box = Box(150, 110, 600, 190))
            icon("Call", box = Box(900, 100, 1020, 200))
            words.forEachIndexed { k, w -> text(w, box = Box(40, 220 + k * 90, 500, 290 + k * 90)) }
            icon(beside, box = Box(20, top, 140, top + 120))
            field(hint = "Write here", text = "good night", box = Box(150, top, 900, top + 120))
            icon("Send", box = Box(920, top, 1060, top + 120))
        }
        fun page(top: Int, words: List<String>, beside: String = "Emoji", browser: Boolean = true): Screen = screen("com.talk") {
            if (browser) {
                field(hint = "Address or search", text = "talk.example", box = Box(150, 5, 900, 85))
                group(role = Role.WEB, box = Box(0, 90, 1080, 2400)) { inside(top, words, beside) }
            } else {
                inside(top, words, beside)
            }
        }
        fun Screen.send() = nodes.indices.last { nodes[it].description == "Send" }
        val before = List(9) { "boat number $it is ${"abcdefghi"[it]}" }
        val later = List(9) { "lamp ${"qrstuvwxy"[it]} went out" }
        for (browser in listOf(true, false)) {
            val shown = page(1250, before, browser = browser)
            val step = Step("s1", StepKind.PRESS, MarkMaker.mark(Look(shown), shown.send(), hash))
            val now = page(2200, later, browser = browser)
            assertWithMessage("$browser").that((Finder().find(now, step, hash) as? Answer.Found)?.node).isEqualTo(now.send())
            // Another button beside the field: that may be another line to write in.
            assertThat(Finder().find(page(2200, later, beside = "Add a rating", browser), step, hash)).isNotInstanceOf(Answer.Found::class.java)
        }
    }
}
