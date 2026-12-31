package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.ChatLines
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Presence
import com.zqh7y.showonce.brain.SentText
import com.zqh7y.showonce.brain.Surround
import com.zqh7y.showonce.brain.Walk
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.run.Mates8.Companion.yesterday
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** What an ordinary day brings and what is wrong today, side by side. Pages and names are made up for this. */
class FriendsRound13Test {
    private val hash = WordHash("round13")
    private val mates = listOf("Ines", "Tobias", "Ruth")

    private class Day(val got: List<String>, val asked: Int)

    /** The next day. He says no to whatever he is asked, and does nothing where it is his turn. */
    private fun day(form: Form8 = Form8(), task: Task = Mates8.show(mates, form, "good night"), change: Mates8.() -> Unit = {}): Day {
        val w = Mates8(mates, form).yesterday("good night").apply(change)
        val phone = FakePhone(w).apply { onAsk = { _, p -> listOf(RunEvent.Answered(false, p.now)) } }
        phone.run(task)
        return Day(w.got.map { it.first }, phone.turns.size + phone.questions.size)
    }

    // ---- The line below the name ------------------------------------------------------------------------------------------

    private val times = listOf(
        "seen two hours ago", "last seen on Friday at 7:20 PM", "был вчера в 21:40", "была пять минут назад", "נראה לפני שעתיים", "הייתה כאן אתמול בערב",
        "zuletzt online gestern um 22:15", "vor drei Tagen hier", "dün akşam buradaydı", "vu hier soir", "visto ayer a las 9:14", "visto por último ontem",
        "ostatnio wczoraj", "naposledy dnes v 8:20", "sett for to timer siden", "昨天在线", "5分前", "3시간 전", "قبل ساعتين", "on-line", "Muted",
    )
    private val wrongs = listOf(
        "this account was hacked", "new owner", "somebody else writes here now", "аккаунт взломали", "здесь теперь другой человек", "החשבון נפרץ",
        "בעלים חדשים",
        "Konto wurde gehackt", "neuer Besitzer", "hesap ele geçirildi", "compte piraté", "cuenta robada", "nuovo proprietario", "账号被盗",
        "belongs to her sister now", "no longer her number", "не она, а кто-то другой", "gibt es nicht mehr",
    )

    @Test
    fun `when somebody was there is quiet in any wording, and who is there now is not`() {
        for (t in times) assertWithMessage(t).that(Presence.isQuiet(t)).isTrue()
        for (t in wrongs + listOf("hacked two hours ago", "new owner since Friday", "Ruth's old phone", "Bakery")) assertWithMessage(t).that(Presence.isQuiet(t)).isFalse()
        for (t in wrongs) assertWithMessage(t).that(Presence.warns(t)).isTrue()
        for (t in times + listOf("at the seaside", "reading a book", "в отпуске")) assertWithMessage(t).that(Presence.warns(t)).isFalse()
    }

    @Test
    fun `below the name a time asks nothing, and anything else new is one question for each chat`() {
        val task = Mates8.show(mates, Form8(), "good night")
        for (t in times) {
            val d = day(task = task) { below = t }
            assertWithMessage(t).that(d.asked).isEqualTo(0)
            assertWithMessage(t).that(d.got).containsExactlyElementsIn(mates).inOrder()
        }
        for (t in wrongs + "Bakery") {
            val d = day(task = task) { below = t }
            assertWithMessage(t).that(d.got).isEmpty()
            assertWithMessage(t).that(d.asked).isEqualTo(1)
        }
    }

    @Test
    fun `the few small words that stand in her row as well are hers, and a warning there stays one`() {
        fun both(line: String) = day {
            below = line
            mates.forEach { sides[it] = line }
        }
        assertThat(both("see you at the lake").asked).isEqualTo(0)
        for (t in listOf("Bakery", "new owner", "@tobias.shop")) assertWithMessage(t).that(both(t).got).isEmpty()
    }

    @Test
    fun `in one piece with the name a warning is asked about, and how she is isn't`() {
        val task = Mates8.show(mates, Form8(), "good night")
        fun beside(line: String) = day(task = task) {
            state = line
            between = ", "
        }
        for (t in listOf("new owner", "neuer besitzer", "теперь другой человек", "hesap ele geçirildi")) assertWithMessage(t).that(beside(t).got).isEmpty()
        for (t in listOf("at the seaside", "seen two hours ago")) assertWithMessage(t).that(beside(t).asked).isEqualTo(0)
    }

    // ---- Links and messages that are read aloud --------------------------------------------------------------------------

    /** A chat whose messages are only read aloud, one description each. [more] stands in the middle, below them. */
    private fun spoken(vararg said: String, more: String? = null, name: String = "Vera") = Look(
        screen("com.talk") {
            icon("Back", box = Box(10, 100, 120, 200))
            node(Node(role = Role.TEXT, description = name, box = Box(150, 110, 600, 190)))
            list("talk", box = Box(0, 220, 1080, 1950)) {
                (said.toList() + listOfNotNull(more)).forEachIndexed { k, t ->
                    val isHis = t.startsWith("You,")
                    val left = if (t == more) {
                        240
                    } else if (isHis) {
                        500
                    } else {
                        30
                    }
                    row(clickable = false, box = Box(0, 230 + k * 110, 1080, 330 + k * 110)) {
                        node(Node(role = Role.TEXT, description = t, box = Box(left, 232 + k * 110, left + 550, 328 + k * 110)))
                    }
                }
            }
            field(hint = "Write here", box = Box(150, 2000, 900, 2120))
            icon("Send", box = Box(920, 2000, 1060, 2120))
        },
    )

    private fun Look.said(vararg mine: String) =
        ChatLines.of(this, screen.nodes.indices.last { screen.nodes[it].description == "Send" }, "Vera", hash, emptySet(), mine.toList() + "Vera").map { it.line }

    @Test
    fun `a message that is read aloud with who and when is hers, and what the app says stays the app's`() {
        val all = arrayOf("Vera, 7:10 PM, are you there", "You, 7:12 PM, good night, Sent", "Vera, 7:45 PM, on the way to the old harbour")
        assertThat(spoken(*all).said("good night")).isEmpty()
        assertThat(spoken(*all, more = "Vera gave this account to somebody else").said("good night")).isNotEmpty()
    }

    // ---- Which account --------------------------------------------------------------------------------------------------------

    private fun home(picture: String, other: String = "Write to someone") = Look(
        screen("com.talk") {
            text("Talks", box = Box(40, 110, 500, 180))
            icon(picture, box = Box(700, 100, 800, 200))
            icon(other, box = Box(820, 100, 920, 200))
            icon("Find", box = Box(940, 100, 1040, 200))
            list("talks", box = Box(0, 300, 1080, 2300)) {
                for ((k, n) in mates.withIndex()) row(box = Box(0, 310 + k * 180, 1080, 480 + k * 180)) { text(n, box = Box(170, 330 + k * 180, 700, 390 + k * 180)) }
            }
        },
    )

    private fun Look.accounts(shown: Look) = shown.print(hash).texts.let { Surround.onList(this, hash, it, it) }

    @Test
    fun `another account on his own picture is told, and a counter or another button there isn't`() {
        val shown = home("My profile, @mia")
        assertThat(home("My profile, @mia.bakes").accounts(shown)).containsExactly("@mia.bakes")
        assertThat(home("Profile, Bakes & Co").accounts(home("Profile, Mia Holm"))).isNotEmpty()
        assertThat(home("My profile, @mia").accounts(shown)).isEmpty()
        assertThat(home("My profile, @mia", other = "Write to someone, 3 new").accounts(shown)).isEmpty()
        assertThat(home("My profile, @mia", other = "Try the new stickers").accounts(shown)).isEmpty()
    }

    // ---- Two with her name ----------------------------------------------------------------------------------------------------

    private fun people(vararg rows: Pair<String, String?>) = Look(
        screen("com.talk") {
            list("people", box = Box(0, 300, 1080, 2300)) {
                for ((k, r) in rows.withIndex()) {
                    row(box = Box(0, 310 + k * 180, 1080, 480 + k * 180)) {
                        text(r.first, box = Box(170, 330 + k * 180, 700, 390 + k * 180))
                        r.second?.let { text(it, box = Box(170, 400 + k * 180, 900, 460 + k * 180)) }
                    }
                }
            }
        },
    )

    private fun Look.invited() = rows(screen.nodes.indices.first { screen.nodes[it].role.holdsRows }).filter { it.ad }.map { it.name }

    @Test
    fun `an invitation is no friend, and a message about one is a message`() {
        for (t in listOf("Not on Talk yet. Invite by SMS", "Пригласить по SMS", "הזמנה ב-SMS", "Per SMS einladen", "SMS ile davet et", "Inviter par SMS", "Invitar por SMS")) {
            assertWithMessage(t).that(people("Ines" to "at the sea", "Ruth" to t, "Ruth" to null, "Tobias" to null).invited()).containsExactly("Ruth")
        }
        assertThat(people("Ines" to "Invite", "Ruth" to null, "Tobias" to "busy").invited()).containsExactly("Ines")
        // A page on which everybody can be invited, like to a call.
        assertThat(people("Ines" to "Invite", "Ruth" to "Invite", "Tobias" to "Invite").invited()).isEmpty()
        assertThat(people("Ines" to "invite Ben by sms, 8:14", "Ruth" to null, "Tobias" to null).invited()).isEmpty()
        assertThat(people("Ines" to "I will bring the cake on Friday", "Ruth" to null, "Tobias" to null).invited()).isEmpty()
    }

    @Test
    fun `less than a row of empty room may hide one more, and a whole one doesn't`() {
        fun list(end: Int) = Look(
            screen("com.talk") {
                list("mates", box = Box(0, 300, 1080, end)) {
                    for (k in 0..4) row(box = Box(0, 300 + k * 200, 1080, 500 + k * 200)) { text("Mate $k", box = Box(170, 330 + k * 200, 700, 390 + k * 200)) }
                }
            },
        )
        fun goesOn(end: Int, isSure: Boolean = false) = list(end).let { l -> Walk.goesOn(l, l.screen.nodes.indices.first { l.screen.nodes[it].role.holdsRows }, isSure) }
        assertThat(goesOn(1450)).isTrue()
        assertThat(goesOn(1450, isSure = true)).isFalse()
        assertThat(goesOn(1750)).isFalse()
    }

    // ---- Sent today ------------------------------------------------------------------------------------------------------------

    @Test
    fun `a message in one sentence with the hour before the words was sent today`() {
        for (t in listOf("You, 7:02 AM, good night, Sent", "You, 7:02 AM, good night", "You, 19:02, good night, Read, edited", "You, 7:02 AM · edited, good night, Sent")) {
            assertWithMessage(t).that(SentText.isFromToday(spoken("Vera, 7:10 PM, haha", "Today", t), "good night")).isTrue()
        }
        for (t in listOf("You, 7:02 AM, good night to everybody there, Sent", "Vera, 7:02 AM, good night", "You, 7:02 AM, haha, Sent")) {
            assertWithMessage(t).that(SentText.isFromToday(spoken("Vera, 7:10 PM, haha", "Today", t), "good night")).isFalse()
        }
        assertThat(SentText.isFromToday(spoken("You, 7:02 AM, good night, Sent", "Today", "Vera, 7:10 AM, haha"), "good night")).isFalse()
    }

    @Test
    fun `the message he answers to, once more above his words, is no news about them`() {
        fun page(vararg own: String) = Look(
            screen("com.talk") {
                text("Vera", box = Box(150, 110, 600, 190))
                list("talk", box = Box(0, 220, 1080, 1950)) {
                    row(clickable = false, box = Box(0, 230, 1080, 330)) { text("see you at the old harbour then", box = Box(30, 232, 580, 300)) }
                    own.forEachIndexed { k, t ->
                        row(clickable = false, box = Box(0, 400 + k * 200, 1080, 560 + k * 200)) { text(t, box = Box(500, 402 + k * 200, 1050, 530 + k * 200)) }
                    }
                }
                field(hint = "Write here", box = Box(150, 2000, 900, 2120))
            },
        )
        fun beside(said: String) = SentText.beside(listOf(page()), page(said), "good night, all", emptySet(), hash)
        assertThat(beside("> see you at the old harbour then\ngood night, all")).isNotEqualTo(SentText.Beside.SENTENCE)
        assertThat(beside("> somebody has to look at this first\ngood night, all")).isEqualTo(SentText.Beside.SENTENCE)
    }

    @Test
    fun `a picture that he sends every day and that stands there from today was sent today`() {
        val days = arrayOf("Monday", "You, 9:05 AM, [Kite], Sent", "Tuesday", "You, 9:03 AM, [Kite], Sent", "Vera, 7:30 PM, haha")
        fun Look.repeats(vararg sent: String) = SentText.repeatsToday(this, above = 2000, sent = sent.toList())
        assertThat(spoken(*days, "Today", "You, 8:14 AM, [Kite], Sent").repeats()).isTrue()
        assertThat(spoken(*days, "Today", "You, 8:14 AM, [Lamp], Sent").repeats()).isFalse()
        assertThat(spoken(*days, "Today", "Vera, 8:14 AM, [Kite]").repeats()).isFalse()
        assertThat(spoken(*days).repeats()).isFalse()
        // Once before is no habit.
        assertThat(spoken(*days.drop(2).toTypedArray(), "Today", "You, 8:14 AM, [Kite], Sent").repeats()).isFalse()
        // What went out a moment ago is his own of this run.
        val words = arrayOf("Monday", "You, 9:05 AM, good night, Sent", "Tuesday", "You, 9:03 AM, good night, Sent", "Today", "You, 9:04 AM, good night, Sent")
        assertThat(spoken(*words).repeats()).isTrue()
        assertThat(spoken(*words).repeats("good night")).isFalse()
    }
}
