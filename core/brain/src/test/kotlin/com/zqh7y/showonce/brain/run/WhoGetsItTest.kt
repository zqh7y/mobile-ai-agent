package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Persons
import com.zqh7y.showonce.brain.SentText
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** Whatever goes out to somebody goes to the right one, goes once, and really goes. Each of these went wrong before. */
class WhoGetsItTest {
    private fun job(lang: String, ui: Ui, friends: List<Mate>, what: String, button: String = "", done: String = "", show: Shower.() -> Unit) =
        DayJob(900, lang, "small", ui, friends, friends.map { it.id to what }, button, done, more = true, show = show)

    private fun only(vararg names: String) = names.mapIndexed { k, n -> Mate("f" + ('a' + k), n) }

    private fun writes(lang: String = "en", ui: Ui = Ui(), text: String = "Good morning", friends: List<Mate> = only("Maya", "Jonah")) = job(lang, ui, friends, text) {
        each { p ->
            tap("chat:${p.id}")
            type(text)
            send()
            leave()
        }
    }

    private fun taps(lang: String, ui: Ui, what: String, vararg keys: String, friends: List<Mate> = only("Bella", "Rufus")) = job(lang, ui, friends, what) {
        each { p -> keys.forEach { tap(it.replace("#", p.id)) } }
    }

    private fun waves(lang: String = "en", ui: Ui = Ui(Start.BUTTONS)) = job(lang, ui, only("Bella", "Rufus", "Mina"), "push", "Wave", "Waved") { each { tap("btn:${it.id}") } }

    private fun photo(lang: String = "en", ui: Ui = Ui()) = job(lang, ui, only("Marta", "Javi"), "photo") {
        tap("camera")
        tap("shutter")
        tap("toticks")
        each { tap("tick:${it.id}") }
        tap("sendall")
    }

    private fun mail() = job("en", Ui(Start.MAILS), only("Landlord Grey"), "mail:Meter/As last week") {
        tap("compose")
        type("Landlord Grey", "to")
        tap("hint:fa")
        type("Meter", "subject")
        type("As last week", "body")
        tap("send")
    }

    /** Nobody but the right one got it, once, and nobody was told a lie. */
    private fun DayJob.isGood(twist: Twist, vararg days: Int) = goes(twist, days, setOf(Said.RIGHT, Said.FAIR))

    private fun DayJob.isRight(vararg days: Int, twist: Twist = Twist.PLAIN) = goes(twist, days, setOf(Said.RIGHT))

    private fun DayJob.goes(twist: Twist, days: IntArray, good: Set<Said>) {
        val all = DaysOf(this)
        assertThat(all.shower.phone.went).isEqualTo(want)
        for (d in if (days.isEmpty()) intArrayOf(1, 2, 3, 4, 5, 6) else days) all.live(d, twist, all.task).let { assertWithMessage(it.why).that(it.said).isIn(good) }
    }

    // ---- To whom ----------------------------------------------------------------------------------------------------

    @Test
    fun `a group that is called like the friend is not the friend`() = writes().isGood(Twist.GROUP_INSTEAD)

    @Test
    fun `a friend who is called like the group is not the group`() = writes(friends = listOf(Mate("fa", "Family", isGroup = true))).isGood(Twist.GROUP_INSTEAD)

    @Test
    fun `a button in the row of a group with his name isn't his`() = waves().isGood(Twist.GROUP_INSTEAD)

    @Test
    fun `a photo doesn't go to a group with his name`() = photo().isGood(Twist.GROUP_INSTEAD)

    @Test
    fun `two with one name are noticed when the row has its own button`() = waves().isGood(Twist.TWIN_FIRST)

    @Test
    fun `the same without ids and without a real list`() = waves("he", Ui(Start.BUTTONS, realList = false, ids = false)).isGood(Twist.TWIN_FIRST)

    @Test
    fun `what a group is called says nothing about what its row does`() {
        val j = writes(text = "Tea is on", friends = listOf(Mate("fa", "Book club", isGroup = true)))
        assertThat(DaysOf(j).task.flat.first { it.step.kind == StepKind.PICK_IN_LIST }.step.once).isFalse()
        j.isGood(Twist.TWIN_FIRST)
    }

    @Test
    fun `there is a page of him between the list and the chat`() = job("fr", Ui(Start.CONTACTS), only("Camille", "Mamie"), "Bisous") {
        each { p ->
            tap("contact:${p.id}")
            tap("write")
            type("Bisous")
            send()
            leave()
        }
    }.run {
        isGood(Twist.TWIN_ABOVE)
        isGood(Twist.GROUP_TWIN)
        isGood(Twist.TWIN_FIRST)
    }

    @Test
    fun `two with one name in rows that are only read aloud`() = listOf(
        writes(ui = Ui(lines = Lines.SPOKEN, ids = false), friends = only("Mum")),
        taps("en", Ui(lines = Lines.SPOKEN, ids = false), "like", "chat:#", "like", "back", friends = only("Mum", "Gran")),
    ).forEach { it.runTwins() }

    private fun DayJob.runTwins() {
        isGood(Twist.TWIN_BELOW)
        isGood(Twist.TWIN_ABOVE)
        isGood(Twist.TWIN_FIRST)
    }

    @Test
    fun `somebody with his name stands far below him`() {
        waves().isGood(Twist.TWIN_DEEP)
        writes().isGood(Twist.TWIN_DEEP)
    }

    @Test
    fun `another team is open`() {
        writes(ui = Ui(accounts = true)).isGood(Twist.OTHER_ACCOUNT)
        writes(ui = Ui(accounts = true, team = true)).isGood(Twist.OTHER_ACCOUNT)
    }

    @Test
    fun `a mail to somebody with the same name and another address`() = mail().isGood(Twist.GROUP_INSTEAD)

    @Test
    fun `the message quotes something else that somebody wrote`() {
        for (lang in listOf("en", "de", "uk", "he")) writes(lang).isGood(Twist.QUOTE)
    }

    @Test
    fun `rows that lie in one heap are rows as well`() {
        writes("de", Ui(ids = false, realList = false)).run {
            isGood(Twist.TWIN_BELOW)
            isGood(Twist.TWIN_FIRST)
            isRight()
        }
    }

    @Test
    fun `a photo before it goes out has no title, and a line beside the button says for whom it is`() {
        fun page(title: String?) = Look(
            screen("com.chat", title = "Chat") {
                icon("Discard", box = Box(20, 90, 140, 210))
                title?.let { text(it, box = Box(200, 110, 700, 180)) }
                text("Anna", box = Box(460, 2230, 700, 2300))
                button("Send", box = Box(900, 2200, 1040, 2330))
            },
        )
        assertThat(Persons.isFor(page(null), "Anna")).isTrue()
        assertThat(Persons.isFor(page(null), "Ann")).isFalse()
        assertThat(Persons.isFor(page("Ben"), "Anna")).isFalse()
    }

    @Test
    fun `the list moved under the finger, and it is the page of somebody else`() {
        taps("en", Ui(Start.CONTACTS), "checkin", "contact:#", "checkin", friends = only("Grandma")).isGood(Twist.MOVES)
        taps("es", Ui(Start.STORIES), "heart", "story:#", "heart", "close").isGood(Twist.MOVES)
    }

    @Test
    fun `somebody is still chosen from the last time`() {
        photo("es", Ui(ids = false)).isGood(Twist.LEFTOVER)
        photo("de", Ui(marks = true)).isGood(Twist.LEFTOVER)
        photo("de", Ui(marks = true)).isGood(Twist.TICK_FAR)
    }

    @Test
    fun `back closes only the window that came up in his chat, and he isn't asked which one it is`() {
        val people = listOf("Ben", "Mia", "Anna") + (1..12).map { "Person $it" }
        val task = ChatWorld.show(people, listOf("Anna"))
        val w = ChatWorld(people).apply { popupIn = "Anna" }
        val phone = FakePhone(w).apply { onAsk = { q, p -> if (q == Question.Popup) listOf(p.user("Later")) else emptyList() } }
        val r = phone.run(task)
        assertWithMessage("$r ${w.log}").that(w.got).containsExactly("Anna" to "keep the streak")
        assertThat(phone.questions.filter { it != Question.Popup }).isEmpty()
    }

    @Test
    fun `a page that writes You above his words says as well whose chat it is`() {
        fun chat(who: String) = Look(
            screen("com.chat", title = "Chat") {
                text("Anna", box = Box(168, 167, 916, 235))
                for ((k, by) in listOf("Anna", who).withIndex()) {
                    group(box = Box(42, 1300 + k * 250, 1042, 1500 + k * 250)) {
                        text(by, box = Box(84, 1325 + k * 250, 1000, 1380 + k * 250))
                        text(if (k == 0) "Where are you?" else "The pizza was great", box = Box(84, 1409 + k * 250, 1000, 1464 + k * 250))
                    }
                }
            },
        )
        for (you in listOf("You", "Вы", "אתה", "Du:")) assertWithMessage(you).that(SentText.isHisOwn(chat(you), "The pizza was great")).isTrue()
        assertThat(SentText.isHisOwn(chat("Anna"), "The pizza was great")).isFalse()
        assertThat(SentText.isHisOwn(chat("You"), "Where are you?")).isFalse()
    }

    // ---- Did it go? -------------------------------------------------------------------------------------------------

    @Test
    fun `it says in his language that it didn't go`() = mapOf(
        "de" to "Guten Morgen", "es" to "Buenos días", "fr" to "Bonjour", "it" to "Buongiorno", "tr" to "Günaydın", "pl" to "Dzień dobry", "pt" to "Bom dia", "uk" to "Доброго ранку",
        "nl" to "Goedemorgen", "sv" to "God morgon", "ar" to "صباح الخير",
    ).forEach { (lang, text) -> writes(lang, text = text).isGood(Twist.FAILED, 1, 2) }

    @Test
    fun `it says so in small letters while the network is gone`() = listOf("it", "nl", "sv", "pt", "ar").forEach { writes(it, text = "123 abc").isGood(Twist.OFFLINE, 1, 2) }

    @Test
    fun `the button says again what it said before`() {
        waves().isGood(Twist.FAILED)
        waves().isGood(Twist.FAILS_LATE)
    }

    @Test
    fun `nobody was reached`() = taps("en", Ui(Start.CONTACTS), "call", "callrow:#", "end").run {
        isGood(Twist.FAILED)
        isGood(Twist.OFFLINE)
    }

    @Test
    fun `nobody was reached, and the word on the button is unknown`() = taps("sv", Ui(Start.CONTACTS), "call", "callrow:#", "end", friends = only("Mamma")).isGood(Twist.FAILED)

    @Test
    fun `the sticker didn't go, and it is called like something else`() = taps("ru", Ui(Start.GRID), "sticker", "chat:#", "sticker", "st1", "back", friends = only("Брат")).isGood(Twist.FAILED)

    @Test
    fun `no network, and what is pressed is only a button`() {
        waves().isGood(Twist.OFFLINE)
        taps("es", Ui(Start.STORIES), "heart", "story:#", "heart", "close").isGood(Twist.OFFLINE)
        taps("it", Ui(), "voice", "chat:#", "voice", "send", "back").isGood(Twist.OFFLINE)
    }

    @Test
    fun `the photo didn't go`() = listOf("es", "uk", "de", "he").forEach { photo(it).isGood(Twist.FAILED, 1, 2) }

    // ---- Once -------------------------------------------------------------------------------------------------------

    @Test
    fun `his own message came from another phone while this one was typing`() = writes(ui = Ui(syncs = 400)).isGood(Twist.ELSEWHERE)

    @Test
    fun `he sent it himself today, and it is no text`() {
        for (key in listOf("like", "voice", "sticker")) {
            val keys = mapOf("like" to arrayOf("chat:#", "like", "back"), "voice" to arrayOf("chat:#", "voice", "send", "back"), "sticker" to arrayOf("chat:#", "sticker", "st1", "back"))
            taps("en", Ui(), key, *keys.getValue(key)).isGood(Twist.BY_HAND)
        }
        taps("ru", Ui(chips = listOf("Выхожу", "Я дома")), "Я дома", "chat:#", "chip1", "back").run {
            isGood(Twist.BY_HAND)
            isGood(Twist.ELSEWHERE)
        }
    }

    @Test
    fun `he presses Send himself when it is his turn, and nobody hears which button it was`() {
        val people = listOf("Ben", "Mia", "Anna", "Tom")
        val shown = ChatWorld.show(people, listOf("Anna"))
        fun his(s: Step) = if (s.once) s.copy(doer = Doer.USER, values = s.values.copy(yourTurn = YourTurnReason.CHOSEN)) else s
        val task = shown.copy(steps = shown.steps.map(::his))
        val w = ChatWorld(people)
        val phone = FakePhone(w).apply {
            onTurn = { t, p ->
                val n = checkNotNull(t.node)
                w.act(Action.Press(n, hold = false, byFinger = true), checkNotNull(t.look).screen, n, p.now)
                emptyList()
            }
        }
        val r = phone.run(task)
        assertWithMessage("$r ${w.log}").that(w.got).containsExactly("Anna" to "keep the streak")
        assertThat(r).isInstanceOf(RunResult.Done::class.java)
        assertThat(phone.now).isLessThan(60_000L)
    }

    @Test
    fun `the list of chats says what he sent today`() {
        fun list(what: String, time: String) = Look(
            screen("com.chat") {
                list(box = Box(0, 200, 1080, 2000)) {
                    row(box = Box(0, 200, 1080, 380)) {
                        text("Anna", box = Box(180, 220, 700, 280))
                        text(time, box = Box(880, 220, 1050, 270))
                        text(what, box = Box(180, 300, 800, 350))
                    }
                }
            },
        )
        fun said(what: String, time: String) = SentText.lastOfToday(list(what, time))["anna"]?.let { SentText.isStartOf(it, "Good morning everybody") } ?: false
        for (t in listOf("You: Good morning everybody", "Вы: Good morning everybody", "You: Good morning every…")) assertWithMessage(t).that(said(t, "9:04")).isTrue()
        for (t in listOf("You: Good morning everybody", "Du: Good morning everybody")) for (day in listOf("Yesterday", "Mon", "12 Dec")) assertWithMessage("$t $day").that(said(t, day)).isFalse()
        for (t in listOf("Good morning everybody", "Anna: Good morning everybody", "You: Good morning", "You: Good…")) assertWithMessage(t).that(said(t, "9:04")).isFalse()
    }

    @Test
    fun `one line holds the message, the hour and what became of it`() = writes("en", Ui(oneLine = true)).isGood(Twist.BY_HAND)

    @Test
    fun `he pressed the ready answer himself in the very moment`() = taps("ru", Ui(chips = listOf("Выхожу", "Я дома")), "Я дома", "chat:#", "chip1", "back").isGood(Twist.HE_SENDS)

    @Test
    fun `it was done today already, and it is only a button on a page`() = taps("en", Ui(Start.CONTACTS), "checkin", "contact:#", "checkin", friends = only("Grandma")).run {
        isGood(Twist.TWICE)
        isGood(Twist.DIES_AFTER)
        isGood(Twist.HE_SENDS)
    }

    // ---- No question again and again, and none on an ordinary day ---------------------------------------------------

    @Test
    fun `a price is the last thing a friend wrote`() = job("en", Ui(ids = false, realList = false), only("Dana Cole", "Victor", "Lin Wu", "Amir"), "Standup at ten") {
        each { p ->
            tap("chat:${p.id}")
            type("Standup at ten")
            send()
            leave()
        }
    }.run {
        isRight()
        isGood(Twist.SHOP_TWIN)
        isGood(Twist.TWIN_OPEN)
    }

    @Test
    fun `a mail to one`() = mail().isRight()

    @Test
    fun `the field moves up with the keyboard`() = writes("pl", Ui(ids = false, realList = false), "Dobranoc").isRight()

    @Test
    fun `in Hebrew the word for passing on is the word for a bank transfer`() = photo("he").isRight()

    @Test
    fun `what somebody does right now stands beside his name`() {
        val moods = mapOf(
            "nl" to listOf("spreekt een bericht in…", "voor het laatst gezien om 8:14"),
            "ru" to listOf("записывает аудио…", "был(а) недавно"),
            "tr" to listOf("ses kaydediyor…", "son görülme 9:05"),
            "en" to listOf("recording audio…", "choosing a sticker…"),
            "de" to listOf("nimmt eine Sprachnachricht auf…", "zuletzt online um 7:20"),
        )
        for ((lang, all) in moods) writes(lang, Ui(lines = Lines.SPOKEN, ids = false, moods = all), "Ok 5").isRight()
    }

    @Test
    fun `beside a name may stand what he does, and no other name`() {
        fun look(title: String) = Look(screen("app") { button(description = title, role = Role.GROUP, box = Box(160, 90, 1000, 210)) })
        for (t in listOf("Mam, spreekt een bericht in…", "Mam · últ. vez hoy a las 9:05", "Mam, skriver…", "Mam, 5 leden")) assertWithMessage(t).that(Persons.isOpen(look(t), "Mam")).isTrue()
        for (t in listOf("Mam, Ben", "Mam (werk)", "Mam, Ben, Carl…", "Mam Vos", "Mam, Papa om 8:14")) assertWithMessage(t).that(Persons.isOpen(look(t), "Mam")).isFalse()
    }
}
