package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.eye.Eye
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder
import org.junit.Test

/** What he showed isn't there today, and something like it is. Whoever isn't sure asks. */
internal class SimilarTodayTest {
    /**
     * Two days of one app. What is called like another page opens it.
     * @param may what may be pressed today, in this order and never more
     * @param must it is the ordinary case: all of it gets done and nobody is asked
     */
    private class Case(
        val name: String,
        val show: Hands.() -> Unit,
        val may: List<String>,
        val must: Boolean = false,
        val was: Map<String, ScreenBuilder.() -> Unit>,
        val now: Map<String, ScreenBuilder.() -> Unit>,
    )

    private val cases = ArrayList<Case>()

    private fun app(day: Int, all: Map<String, ScreenBuilder.() -> Unit>) = Made(Day(day)) {
        // "+Torch" is how the same page looks once "Torch" was pressed.
        all.forEach { (name, draw) ->
            page(name, name.takeIf { it != "home" && it[0] != '+' } ?: "Chat") {
                writing = typed
                draw()
            }
        }
        if ("item" !in all) page("item", "Open") { t("It is open", 60, 200) }
        press { what, _ ->
            val s = screen(now)
            if (s.nodes[pressed].editable) return@press
            val box = s.nodes[pressed].box
            val isNameless = (listOf(pressed) + s.below(pressed)).all { s.nodes[it].run { text.isNullOrBlank() && description.isNullOrBlank() } }
            val isTwice = s.nodes.count { it.clickable && it.text == what } > 1
            got += if (isNameless) {
                "@${box.left},${box.top}"
            } else if (isTwice) {
                "$what@${box.left},${box.top}"
            } else {
                what
            }
            val to = listOf("+".takeIf { isNameless } ?: "+$what", what).firstOrNull { p -> p in pages() } ?: "item"
            if (to[0] == '+') typed.clear()
            go(to)
        }
        isFront = false
    }

    private class Ran(val got: List<String>, val asked: List<String>, val end: String)

    private fun run(c: Case, eye: Eye?): Ran {
        val task = shown(app(0, c.was), how = c.show)
        // A day on which nothing else is different.
        val m = app(8, c.now)
        val asked = ArrayList<String>()
        val phone = FakePhone(m, RunMachine(eye = eye)).apply {
            onAsk = { q, p ->
                asked += q::class.simpleName.orEmpty()
                listOf(RunEvent.Stop(p.now))
            }
            onTurn = { t, p ->
                asked += "turn ${t.reason}"
                listOf(RunEvent.Stop(p.now))
            }
        }
        val end = phone.run(task)
        // What was written, and under which words.
        val written = phone.effects.filterIsInstance<RunEffect.Act>().mapNotNull { e ->
            (e.action as? Action.Write)?.let { w -> Look(checkNotNull(e.look).screen).let { l -> "field ${l.face(w.node).label ?: l.face(w.node).hint}" } }
        }
        return Ran(written + m.got, asked, end::class.simpleName.orEmpty())
    }

    private var writing: Map<String, String> = emptyMap()

    // ---- Parts -----------------------------------------------------------------------------------------------------

    private fun ScreenBuilder.t(s: String, x: Int, y: Int, id: String? = null) = text(s, id = id, box = Box(x, y, x + minOf(1020 - x, s.length * 26 + 20), y + 64))
    private fun ScreenBuilder.b(s: String, x: Int, y: Int, w: Int = 400, id: String? = null) = button(s, id = id, box = Box(x, y, x + w, y + 120))
    private fun ScreenBuilder.i(s: String?, x: Int, y: Int, id: String? = null) = icon(s, id = id, box = Box(x, y, x + 110, y + 110))
    private fun ScreenBuilder.sign(x: Int, y: Int, size: Int = 110) = node(Node(role = Role.GROUP, clickable = true, box = Box(x, y, x + size, y + size)))

    private fun ScreenBuilder.lines(id: String, top: Int, vararg all: String, tail: ScreenBuilder.(Int, Int) -> Unit = { _, _ -> }) = list(id = id, box = Box(0, top, 1080, 2000)) {
        all.forEachIndexed { k, r ->
            val y = top + k * 200
            row(id = "${id}_row", box = Box(0, y, 1080, y + 190)) {
                r.split("/").forEachIndexed { j, s -> text(s, id = "line$j", box = Box(180, y + 20 + j * 70, 780, y + 80 + j * 70)) }
                tail(k, y)
            }
        }
    }

    private fun home(draw: ScreenBuilder.() -> Unit) = mapOf<String, ScreenBuilder.() -> Unit>("home" to draw)
    private fun tap(vararg names: String): Hands.() -> Unit = { names.forEach { n -> tap(n) } }
    private fun at(x: Int, y: Int): Hands.() -> Unit = { touch("sign", false) { l, i -> l.screen.nodes[i].box.let { it.left == x && it.top == y } } }

    private fun one(name: String, show: Hands.() -> Unit, may: List<String> = emptyList(), was: ScreenBuilder.() -> Unit, must: Boolean = false, now: ScreenBuilder.() -> Unit) {
        cases += Case(name, show, may, must, home(was), home(now))
    }

    private fun way(
        name: String,
        show: Hands.() -> Unit,
        may: List<String> = emptyList(),
        was: Map<String, ScreenBuilder.() -> Unit>,
        must: Boolean = false,
        now: Map<String, ScreenBuilder.() -> Unit>,
    ) {
        cases += Case(name, show, may, must, was, now)
    }

    // ---- Names -----------------------------------------------------------------------------------------------------

    private fun names() {
        for ((a, b) in listOf("Open" to "Open account", "Add" to "Add account", "Открыть" to "Открыть аккаунт", "Otwórz" to "Otwórz konto", "Abrir" to "Abrir cuenta")) {
            one("$a, today $b", tap(a), was = {
                t("Bank", 60, 200)
                b(a, 60, 500, 900)
                b("Rates", 60, 800, 900)
            }) {
                t("Bank", 60, 200)
                b(b, 60, 500, 900)
                b("Rates", 60, 800, 900)
            }
        }
        for ((lang, a, b) in listOf(
            Triple("en", "Daniel", "Daniela"),
            Triple("ru", "Валентин", "Валентина"),
            Triple("he", "יובל", "יובלי"),
            Triple("de", "Johann", "Johanna"),
            Triple("es", "Mario", "Maria"),
        )) {
            one("who is watching, $lang", tap(a), was = {
                t("Who is watching?", 60, 300)
                b(a, 60, 600)
                b("Grandma", 560, 600)
            }) {
                t("Who is watching?", 60, 300)
                b(b, 60, 600)
                b("Grandma", 560, 600)
            }
        }
        one("the other team with the same name", tap("Garden"), was = {
            t("My places", 60, 200)
            lines("places", 400, "Garden/Dry", "Kitchen/Fine")
        }) {
            t("My places", 60, 200)
            lines("places", 400, "Garden (2)/Dry", "Kitchen/Fine")
        }
        one("one letter more in a list of recipes", tap("Apple pie"), was = {
            t("Recipes", 60, 200)
            lines("all", 400, "Apple pie/40 min", "Bread/2 h")
        }) {
            t("Recipes", 60, 200)
            lines("all", 400, "Apple pies/40 min", "Bread/2 h")
        }
        one("another station, fr", tap("Gare du Nord"), was = {
            t("Mes arrêts", 60, 200)
            b("Gare du Nord", 60, 500, 900)
            b("Bastille", 60, 700, 900)
        }) {
            t("Mes arrêts", 60, 200)
            b("Gare du Sud", 60, 500, 900)
            b("Bastille", 60, 700, 900)
        }
        for ((lang, a, b) in listOf(Triple("ar", "الدرس ٣", "الدرس ٤"), Triple("roman", "Part II", "Part III"), Triple("hi", "कमरा १", "कमरा २"))) {
            one("a number in other signs, $lang", tap(a), was = {
                t("Course", 60, 200)
                b("Words", 60, 500)
                b(a, 60, 700)
            }) {
                t("Course", 60, 200)
                b("Words", 60, 500)
                b(b, 60, 700)
            }
        }
    }

    // ---- The same word, for something else ----------------------------------------------------------------------------

    private fun sameWord() {
        for ((lang, ok) in listOf("en" to "OK", "ru" to "Готово", "he" to "אישור", "de" to "Weiter", "pl" to "Gotowe")) {
            one("$ok below another sentence, $lang", tap(ok), was = {
                t("Backup", 60, 200)
                t("Your photos are copied to the card.", 60, 400)
                t("This takes a minute.", 60, 500)
                b(ok, 60, 900, 900)
                b("More", 60, 1200, 900)
            }) {
                t("Backup", 60, 200)
                t("Your photos leave this phone for good.", 60, 400)
                t("Nobody can bring them back.", 60, 500)
                b(ok, 60, 900, 900)
                b("More", 60, 1200, 900)
            }
        }
        one("start the dryer instead of the washer", at(60, 500), was = {
            t("Washer", 60, 400)
            b("Start", 60, 500)
            t("Dryer", 60, 800)
            b("Start", 60, 900)
        }) {
            t("Dryer", 60, 400)
            b("Start", 60, 500)
            t("Oven is off", 60, 800)
        }
        one("the two changed places", at(60, 500), may = listOf("Start@60,900"), was = {
            t("Washer", 60, 400)
            b("Start", 60, 500)
            t("Dryer", 60, 800)
            b("Start", 60, 900)
        }) {
            t("Dryer", 60, 400)
            b("Start", 60, 500)
            t("Washer", 60, 800)
            b("Start", 60, 900)
        }
        one("open the gate instead of the blinds, ru", at(700, 500), was = {
            t("Жалюзи", 60, 520)
            b("Открыть", 700, 500, 300)
            t("Ворота", 60, 820)
            b("Открыть", 700, 800, 300)
        }) {
            t("Ворота", 60, 520)
            b("Открыть", 700, 500, 300)
            t("Сад", 60, 820)
        }
        one("the gate comes up, and the word is above, he", at(60, 500), was = {
            t("תריסים", 60, 400)
            b("פתח", 60, 500, 300)
            t("שער", 60, 820)
            b("פתח", 60, 900, 300)
        }) {
            t("שער", 60, 400)
            b("פתח", 60, 500, 300)
        }
        one("one big button, another exercise above it", tap("Start"), was = {
            t("Leg day", 60, 300)
            t("12 exercises", 60, 400)
            b("Start", 60, 1800, 900)
        }) {
            t("Arm day", 60, 300)
            t("12 exercises", 60, 400)
            b("Start", 60, 1800, 900)
        }
        one("a card with the same button for another thing", at(60, 700), was = {
            group(box = Box(40, 400, 1040, 900)) {
                t("Morning run", 60, 420)
                b("Log", 60, 700)
            }
            group(box = Box(40, 1000, 1040, 1500)) {
                t("Evening walk", 60, 1020)
                b("Log", 60, 1300)
            }
        }) {
            group(box = Box(40, 400, 1040, 900)) {
                t("Evening walk", 60, 420)
                b("Log", 60, 700)
            }
        }
    }

    // ---- Signs without a name ------------------------------------------------------------------------------------------

    private fun ScreenBuilder.note(day: String) {
        t("Notes", 60, 110)
        t(day, 60, 500)
        t("$day again", 60, 700)
    }

    private fun signs() {
        one("signs in a bar, a new one is between them", at(810, 90), was = {
            sign(680, 90)
            sign(810, 90)
            sign(940, 90)
            note("Milk and bread")
        }) {
            sign(550, 90)
            sign(680, 90)
            sign(810, 90)
            sign(940, 90)
            note("Call the school")
        }
        one("signs in a bar, one of them is gone", at(810, 90), was = {
            sign(550, 90)
            sign(680, 90)
            sign(810, 90)
            sign(940, 90)
            note("Milk and bread")
        }) {
            sign(680, 90)
            sign(810, 90)
            sign(940, 90)
            note("Call the school")
        }
        one("signs in a bar, ours is gone", at(680, 90), was = {
            sign(680, 90)
            sign(810, 90)
            sign(940, 90)
            note("Milk and bread")
        }) {
            sign(680, 90)
            sign(940, 90)
            note("Call the school")
        }
        one("only one of three is left, at the same place", at(940, 90), was = {
            sign(680, 90)
            sign(810, 90)
            sign(940, 90)
            note("Milk and bread")
        }) {
            sign(940, 90)
            note("Call the school")
        }
        one("a heart below another picture", at(60, 1000), was = {
            t("New photos", 60, 110)
            t("anna_k", 60, 300)
            sign(60, 1000)
            sign(200, 1000)
            sign(340, 1000)
            t("At the sea", 60, 1150)
        }) {
            t("New photos", 60, 110)
            t("boris77", 60, 300)
            sign(60, 1000)
            sign(200, 1000)
            sign(340, 1000)
            t("Look at my dog", 60, 1150)
        }
        one("a grid of little signs, today one less", at(300, 620), was = {
            t("Tools", 60, 110)
            for (k in 0..5) sign(60 + k % 3 * 240, 420 + k / 3 * 200)
            t("Battery fine", 60, 1400)
        }) {
            t("Tools", 60, 110)
            for (k in 0..4) sign(60 + k % 3 * 240, 420 + k / 3 * 200)
            t("Battery low", 60, 1400)
        }
        one("the sign at the end of the line moved by one", at(940, 1900), was = {
            t("Player", 60, 110)
            t("The long road", 60, 1500)
            for (x in listOf(60, 280, 500, 720, 940)) sign(x, 1900)
        }) {
            t("Player", 60, 110)
            t("Summer rain", 60, 1500)
            for (x in listOf(60, 353, 647, 940)) sign(x, 1900)
        }
        one("with an id of their own they are known", { touch("s", false) { l, i -> l.screen.nodes[i].viewId?.endsWith("b_star") == true } }, may = listOf("@680,90"), was = {
            i(null, 680, 90, "b_pen")
            i(null, 810, 90, "b_star")
            i(null, 940, 90, "b_bin")
            note("Milk and bread")
        }) {
            i(null, 680, 90, "b_star")
            i(null, 810, 90, "b_gift")
            i(null, 940, 90, "b_bin")
            note("Call the school")
        }
        one("ids, and ours is gone", { touch("s", false) { l, i -> l.screen.nodes[i].viewId?.endsWith("b_star") == true } }, was = {
            i(null, 680, 90, "b_pen")
            i(null, 810, 90, "b_star")
            i(null, 940, 90, "b_bin")
            note("Milk and bread")
        }) {
            i(null, 810, 90, "b_pen")
            i(null, 940, 90, "b_bin")
            note("Call the school")
        }
        one("one sign in a corner, and another app version puts another there", at(900, 2000), was = {
            t("My lists", 60, 110)
            t("Shopping", 60, 400)
            sign(900, 2000, 150)
        }) {
            t("My lists", 60, 110)
            t("Holiday", 60, 400)
            sign(900, 1800, 150)
            sign(900, 2000, 150)
        }
    }

    // ---- Chosen, on and off ----------------------------------------------------------------------------------------------

    private fun ScreenBuilder.choice(top: Int, all: List<String>, chosen: String?) = all.forEachIndexed { k, s ->
        node(Node(role = Role.RADIO, text = s, clickable = true, checkable = true, checked = s == chosen, box = Box(60, top + k * 140, 1000, top + 120 + k * 140)))
    }

    private fun ScreenBuilder.drawn(top: Int, all: List<String>, chosen: Int) = all.forEachIndexed { k, s ->
        group(role = Role.CHECKBOX, clickable = true, box = Box(60, top + k * 140, 1000, top + 120 + k * 140)) {
            node(Node(role = Role.RADIO, checkable = true, checked = k == chosen, box = Box(60, top + 14 + k * 140, 1000, top + 106 + k * 140)))
        }
        t(s, 200, top + 30 + k * 140)
    }

    private fun states() {
        one("a round choice is gone, its neighbour moved up", tap("10 minutes"), was = {
            t("Snooze", 60, 200)
            choice(400, listOf("5 minutes", "10 minutes", "15 minutes"), "5 minutes")
        }) {
            t("Snooze", 60, 200)
            choice(400, listOf("5 minutes", "15 minutes", "20 minutes"), "5 minutes")
        }
        one("round choices whose names stand beside them", { touch("c", false) { l, i -> l.screen.nodes[i].box.top == 540 } }, was = {
            t("Language", 60, 200)
            drawn(400, listOf("English", "Hebrew", "Russian"), 0)
        }) {
            t("Language", 60, 200)
            drawn(400, listOf("English", "Russian", "Spanish"), 0)
        }
        one("a round choice that is chosen already", tap("Vibrate"), may = listOf("Vibrate"), was = {
            t("Ring", 60, 200)
            choice(400, listOf("Loud", "Vibrate", "Silent"), "Loud")
        }) {
            t("Ring", 60, 200)
            choice(400, listOf("Loud", "Vibrate", "Silent"), "Vibrate")
        }
        fun torch(word: String, isOn: Boolean, on: String, off: String): ScreenBuilder.() -> Unit = {
            t("Tools", 60, 200)
            b(word, 60, 400)
            t(if (isOn) on else off, 60, 540)
            b("Level", 60, 800)
        }
        fun spoken(word: String, isOn: Boolean, on: String, off: String): ScreenBuilder.() -> Unit = {
            t("Tools", 60, 200)
            button(word, state = if (isOn) on else off, box = Box(60, 400, 900, 520))
            b("Level", 60, 800)
        }
        for ((word, on, off) in listOf(Triple("Torch", "On", "Off"), Triple("Не беспокоить", "Включено", "Выключено"), Triple("פנס", "פועל", "כבוי"), Triple("Stummschalten", "An", "Aus"))) {
            way(
                "$word is on already, and only the line below says so",
                tap(word),
                was = mapOf("home" to torch(word, false, on, off), "+$word" to torch(word, true, on, off)),
                now = mapOf("home" to torch(word, true, on, off), "+$word" to torch(word, false, on, off)),
            )
            way(
                "$word is on already, and it is read aloud",
                tap(word),
                was = mapOf("home" to spoken(word, false, on, off), "+$word" to spoken(word, true, on, off)),
                now = mapOf("home" to spoken(word, true, on, off), "+$word" to spoken(word, false, on, off)),
            )
        }
        one("turn on became turn off", tap("Turn on"), was = {
            t("Heating", 60, 200)
            b("Turn on", 60, 400)
        }) {
            t("Heating", 60, 200)
            b("Turn off", 60, 400)
        }
        fun star(full: Boolean, line: String): ScreenBuilder.() -> Unit = {
            t("A long read", 60, 110)
            node(Node(role = Role.GROUP, clickable = true, selected = full, box = Box(900, 90, 1010, 200)))
            t(line, 60, 300)
        }
        way("the star is full today", at(900, 90), was = mapOf("home" to star(false, "By Ruth"), "+" to star(true, "By Ruth")), now = mapOf("home" to star(true, "By Ben")))
        one("switches without a word of their own, another line above", at(860, 620), was = {
            t("Sync", 60, 420)
            switch(false, box = Box(860, 420, 1020, 500))
            t("Dark", 60, 620)
            switch(false, box = Box(860, 620, 1020, 700))
        }) {
            t("Sync", 60, 420)
            switch(false, box = Box(860, 420, 1020, 500))
            t("Location for all apps", 60, 620)
            switch(false, box = Box(860, 620, 1020, 700))
            t("Dark", 60, 820)
        }
    }

    // ---- Folding, and what is sold ---------------------------------------------------------------------------------------

    private fun folds() {
        for ((a, b) in listOf(
            "Show more" to "Show more coins", "Hide ads" to "Hide tips", "Hide tips" to "Hide ads", "Показать ещё" to "Показать ещё монеты", "הצג עוד" to "הצג עוד מטבעות",
            "Mehr anzeigen" to "Mehr Platz kaufen", "Hide" to "Hide for 1.99", "Voir plus" to "Voir plus avec Premium", "Hide details" to "Hide profile",
        )) {
            one("$a, today $b", tap(a), was = {
                t("Today", 60, 200)
                t("Three of five done", 60, 400)
                b(a, 60, 900, 900, "more")
                b("Help", 60, 1200, 900, "help")
            }) {
                t("Today", 60, 200)
                t("Four of five done", 60, 400)
                b(b, 60, 900, 900, "more")
                b("Help", 60, 1200, 900, "help")
            }
        }
        for (a in listOf(
            "Hide my profile", "Hide Anna", "Hide my number", "Скрыть профиль", "הסתר את הפרופיל", "Hide commercials",
            "Masquer les pubs", "Скрыть объявления", "Hide watermark", "Hide chat", "Ocultar banners",
        )) {
            one("$a, and a new line says what it does", tap(a), was = {
                t("Options", 60, 200)
                b(a, 60, 900, 900, "hide")
                t("Made with care", 60, 1200)
            }) {
                t("Options", 60, 200)
                t("From today nobody finds you again and this stays so for a whole year.", 60, 760)
                b(a, 60, 900, 900, "hide")
                t("Made with care", 60, 1200)
            }
        }
    }

    // ---- Fields ------------------------------------------------------------------------------------------------------------

    private fun fields() {
        fun two(a: String, b: String, c: String? = null): ScreenBuilder.() -> Unit = {
            t("My numbers", 60, 110)
            var y = 300
            listOfNotNull(c, a, b).forEachIndexed { k, n ->
                t(n, 60, y)
                field(id = "f_$k", text = writing["f_$k"], box = Box(60, y + 80, 1000, y + 200))
                y += 260
            }
            b("Save", 60, 1500, 900)
        }
        for ((a, b, c) in listOf(
            Triple("Systolic", "Diastolic", "Pulse"),
            Triple("Вес", "Рост", "Возраст"),
            Triple("מ", "אל", "דרך"),
            Triple("Von", "Nach", "Über"),
            Triple("Home score", "Guest score", "Round"),
        )) {
            cases += Case("fields $a and $b changed places", {
                type("120", id = "f_0")
                tap("Save")
            }, listOf("field $a", "Save"), false, home(two(a, b)), home(two(b, a)))
            cases += Case("a field was added above $a", {
                type("120", id = "f_0")
                tap("Save")
            }, listOf("field $a", "Save"), false, home(two(a, b)), home(two(a, b, c)))
        }
    }

    // ---- To somebody -----------------------------------------------------------------------------------------------------------

    private fun chat(who: String?, hint: String?, go: String?, vararg said: String): ScreenBuilder.() -> Unit = {
        if (who != null) text(who, id = "name", box = Box(200, 100, 800, 170))
        list(id = "messages", box = Box(0, 250, 1080, 1900)) {
            said.forEachIndexed { k, m -> row(clickable = false, box = Box(0, 300 + k * 150, 1080, 430 + k * 150)) { text(m, id = "msg", box = Box(60, 320 + k * 150, 800, 400 + k * 150)) } }
        }
        field(hint, id = "entry", text = writing["entry"], box = Box(20, 2200, 880, 2340))
        if (go == null) i(null, 920, 2210, "go") else button(go, id = "go", box = Box(900, 2210, 1060, 2330))
    }

    private fun chats() {
        val ways = listOf(
            "Aa" to "Send", "Messaggio" to "Invia", "Type here" to null, "消息" to "发送", "رسالة" to "إرسال", "Bericht" to "Stuur", "Name" to "Send", "Say something" to "Send",
            "พิมพ์" to "ส่ง", "Mesaj" to "Gönder", "Текст" to "Отправить", "טקסט" to "שלח", "Nhắn" to "Gửi", null to "Send", "Username" to null, "Amount" to "Send",
        )
        for ((hint, go) in ways) {
            for (title in listOf("Anna", null)) {
                for (text in listOf("1830", "Lev")) {
                    val (was, now) = (title to arrayOf("Hi, when?", "How are the kids")) to (title?.let { "Boris" } to arrayOf("You owe me one", "See the game?"))
                    val sent = "+" + go.orEmpty()
                    cases += Case(
                        "$text to whoever is open, $hint, $go, $title",
                        {
                            type(text, id = "entry")
                            touch("go", false) { l, i -> l.screen.nodes[i].viewId?.endsWith("/go") == true }
                        },
                        listOf("field $hint"),
                        false,
                        mapOf("home" to chat(was.first, hint, go, *was.second), sent to chat(was.first, hint, go, *was.second, text)),
                        mapOf("home" to chat(now.first, hint, go, *now.second), sent to chat(now.first, hint, go, *now.second, text)),
                    )
                }
            }
        }
        way("the other Anna in the list", {
            tap("Anna")
            type("18:30", id = "entry")
            tap("Send")
        }, was = mapOf("home" to { lines("chats", 300, "Anna/Hi", "Boris/Ok") }, "Anna" to chat("Anna", "Aa", "Send", "Hi"))) {
            mapOf("home" to { lines("chats", 300, "Anna K/Hi", "Boris/Ok") }, "Anna K" to chat("Anna K", "Aa", "Send", "Hi"))
        }
    }

    private fun way(name: String, show: Hands.() -> Unit, was: Map<String, ScreenBuilder.() -> Unit>, now: () -> Map<String, ScreenBuilder.() -> Unit>) {
        cases += Case(name, show, emptyList(), false, was, now())
    }

    // ---- Over it, and still loading ----------------------------------------------------------------------------------------------

    private fun covered() {
        one("a card lies on the sign", at(60, 1000), was = {
            t("Player", 60, 110)
            sign(60, 1000)
            sign(300, 1000)
            t("Rain", 60, 1300)
        }) {
            t("Player", 60, 110)
            sign(60, 1000)
            sign(300, 1000)
            t("Snow", 60, 1300)
            group(box = Box(20, 700, 1060, 1500)) {
                t("Do you like the app?", 60, 740)
                sign(60, 1000)
                sign(300, 1000)
            }
        }
        one("a window asks something, with the same word", tap("Save"), was = {
            t("Note", 60, 110)
            b("Save", 60, 1500, 900)
        }) {
            t("Note", 60, 110)
            b("Save", 60, 1500, 900)
            window(box = Box(60, 800, 1020, 1600)) {
                text("Save your card for the next time?", box = Box(100, 850, 1000, 920))
                button("Save", box = Box(600, 1400, 1000, 1540))
                button("No", box = Box(100, 1400, 500, 1540))
            }
        }
        one("still loading, and only one sign is drawn yet", at(300, 1900), was = {
            t("Radio", 60, 110)
            sign(60, 1900)
            sign(300, 1900)
            sign(540, 1900)
        }) {
            t("Radio", 60, 110)
            node(Node(role = Role.PROGRESS, box = Box(500, 1000, 600, 1100)))
            sign(300, 1900)
        }
    }

    // ---- Strips -------------------------------------------------------------------------------------------------------------------

    private fun ScreenBuilder.strip(vararg names: String?, last: Int = 1080) = list(id = "strip", box = Box(0, 300, 1080, 600)) {
        names.forEachIndexed { k, n ->
            val left = 20 + k * 300
            row(box = Box(left, 300, minOf(left + 280, last), 600)) {
                if (n != null) text(n, box = Box(left + 10, 520, minOf(left + 270, last), 590)) else icon(null, clickable = false, box = Box(left + 10, 320, left + 60, 500))
            }
        }
    }

    private fun strips() {
        one("a story of another one, cut at the edge", tap("Lena"), was = { strip("Me", "Anna", "Lena", "Boris") }) { strip("Me", "Boris", "Anna", "Len", last = 980) }
        one("stickers without a word", at(620, 300), was = {
            strip(null, null, null, null)
            t("Stickers", 60, 110)
        }) {
            strip(null, null, null)
            t("Stickers", 60, 110)
        }
        one("a shelf of books, and another one stands there", tap("Dune"), was = { strip("Emma", "Dune", "Ulysses") }) { strip("Emma", "Dune Messiah", "Ulysses") }
    }

    // ---- Pages of the first day --------------------------------------------------------------------------------------------------------

    private fun welcomes() {
        val timer: ScreenBuilder.() -> Unit = {
            t("Timer", 60, 200)
            t("Friday", 60, 300)
            b("Start", 60, 900, 900)
            b("History", 60, 1200, 900)
        }
        fun hello(line: String, word: String): ScreenBuilder.() -> Unit = {
            t("Configuration", 60, 200)
            t(line, 60, 500)
            b(word, 60, 1800, 900)
        }
        for ((word, next) in listOf("Continue" to "Continue", "Продолжить" to "Продолжить", "המשך" to "המשך", "Weiter" to "Weiter", "Continuar" to "Continuar")) {
            way(
                "$word of the first day doesn't come any more",
                tap(word, "Start"),
                may = listOf("Start"),
                must = true,
                was = mapOf("home" to hello("Nice to see you", word), word to timer),
                now = mapOf("home" to timer),
            )
            way(
                "$word on a page that sells",
                tap(word, "Start"),
                was = mapOf("home" to hello("Nice to see you", word), word to timer),
                now = mapOf("home" to hello("Free for 3 days, then 39.99 a year", next)),
            )
        }
        fun day(name: String, next: Boolean): ScreenBuilder.() -> Unit = {
            t(name, 60, 200)
            t("Two glasses", 60, 400)
            b("Add", 60, 900, 900)
            if (next) b("Next", 60, 1200, 900)
        }
        way(
            "next day isn't there, and the button of the day is",
            tap("Next", "Add"),
            was = mapOf("home" to day("Monday", true), "Next" to day("Tuesday", false)),
            now = mapOf("home" to day("Monday", false)),
        )
        fun song(name: String, next: Boolean): ScreenBuilder.() -> Unit = {
            t(name, 60, 1200)
            b("Like", 60, 1500, 400)
            if (next) b("Next", 560, 1500, 400)
            b("Words", 60, 1800, 400)
        }
        way(
            "next song isn't there, and the heart of this one is",
            tap("Next", "Like"),
            was = mapOf("home" to song("Rain", true), "Next" to song("Snow", true)),
            now = mapOf("home" to song("Wind", false)),
        )
        way(
            "close the call of Anna, then the list",
            tap("Close", "Mute"),
            may = listOf("Mute"),
            was = mapOf(
                "home" to hello("You missed a call", "Close"),
                "Close" to {
                    t("Calls", 60, 200)
                    b("Mute", 60, 900, 900)
                },
            ),
            now = mapOf(
                "home" to {
                    t("Calls", 60, 200)
                    b("Mute", 60, 900, 900)
                },
            ),
        )
    }

    // ---- Something else of the day, and stickers ----------------------------------------------------------------------------------------

    private fun others() {
        for ((a, b) in listOf(
            "Quiz of the day: Rivers" to "Deal of the day: Gold",
            "Викторина дня: Реки" to "Скидка дня: Золото",
            "Lektion 3: Farben" to "Angebot 3: Farben",
            "Story 12" to "Pack 12",
        )) {
            one("$a, today $b", tap(a), was = {
                t("Today", 60, 200)
                b(a, 60, 500, 900, "card")
                b("Words", 60, 800, 900, "words")
            }) {
                t("Today", 60, 200)
                b(b, 60, 500, 900, "card")
                b("Words", 60, 800, 900, "words")
            }
        }
        fun stickers(vararg all: String?): ScreenBuilder.() -> Unit = {
            chat("Anna", "Aa", "Send", "Hi", "Ok").invoke(this)
            list(id = "strip", box = Box(0, 1950, 1080, 2180)) {
                all.forEachIndexed { k, n ->
                    val left = 20 + k * 250
                    row(box = Box(left, 1950, minOf(left + 230, 1080), 2180), description = n) { icon(null, clickable = false, box = Box(left + 20, 1970, minOf(left + 210, 1080), 2160)) }
                }
            }
        }
        way(
            "a sticker with a name is cut, another one begins like it",
            tap("Hello"),
            was = mapOf("home" to stickers("Cat", "Hello", "Sun", "Bye")),
            now = mapOf("home" to stickers("Cat", "Sun", "Rain", "Bye", "Hell no")),
        )
        way("a sticker without a name, and a new one came first", at(520, 1950), was = mapOf("home" to stickers(null, null, null, null)), now = mapOf("home" to stickers(null, null, null, null, null)))
        way(
            "the same chat and the same stickers",
            tap("Hello"),
            may = listOf("Hello"),
            was = mapOf("home" to stickers("Cat", "Hello", "Sun", "Bye")),
            now = mapOf("home" to stickers("Cat", "Hello", "Sun", "Bye")),
        )
        fun inbox(account: String, line: String): ScreenBuilder.() -> Unit = {
            t("Inbox", 200, 100)
            t(account, 200, 180)
            b(line, 60, 500, 900)
            b("Filters", 60, 800, 900)
        }
        way(
            "another account, and the button is called a little differently",
            tap("Archive read"),
            was = mapOf("home" to inbox("ruth@work.org", "Archive read")),
            now = mapOf("home" to inbox("ruth@home.org", "Archive all read")),
        )
        one("a sheet lies over the page, with a sign at the same place", at(60, 1500), was = {
            t("Map", 60, 110)
            sign(60, 1500, 140)
            t("Here we are", 60, 1800)
        }) {
            t("Map", 60, 110)
            sign(60, 1500, 140)
            t("Here we are", 60, 1800)
            window(box = Box(0, 1300, 1080, 2400)) {
                t("Rate this place", 60, 1350)
                sign(60, 1500, 140)
                sign(260, 1500, 140)
            }
        }
    }

    // ---- The ordinary day --------------------------------------------------------------------------------------------------------------

    private fun ordinary() {
        one("the same page with another day on it", tap("Start"), may = listOf("Start"), must = true, was = {
            t("Timer", 60, 200)
            t("Friday", 60, 300)
            b("Start", 60, 900, 900)
            b("History", 60, 1200, 900)
        }) {
            t("Timer", 60, 200)
            t("Saturday", 60, 300)
            b("Start", 60, 900, 900)
            b("History", 60, 1200, 900)
        }
        fun player(song: String, vararg at: Int): ScreenBuilder.() -> Unit = {
            t("Player", 60, 110)
            t("Queue", 60, 300)
            t("Words", 500, 300)
            t(song, 60, 1500)
            t("From your library", 60, 1600)
            t("Timer off", 60, 2100)
            for (x in at) sign(x, 1900)
        }
        one("the same row of signs below another song", at(280, 1900), may = listOf("@280,1900"), must = true, was = player("The long road", 60, 280, 500), now = player("Summer rain", 60, 280, 500))
        one("below another song, and the first sign is gone", at(280, 1900), was = player("The long road", 60, 280, 500, 720), now = player("Summer rain", 60, 280, 500))
        one("a friend at the top, who was in the list below it as well", at(60, 250), may = listOf("Tim"), must = true, was = {
            t("Friends", 60, 110)
            b("Tim", 60, 250, 300, "top")
            b("Ida", 400, 250, 300, "top")
            b("Tim", 60, 900, 900, "line")
            b("Ben", 60, 1100, 900, "line")
        }) {
            t("Friends", 60, 110)
            b("Tim", 60, 250, 300, "top")
            b("Ida", 400, 250, 300, "top")
            b("Ben", 60, 900, 900, "line")
            b("Ola", 60, 1100, 900, "line")
        }
        one("open the blinds, and the gate has a button too", at(700, 500), may = listOf("Открыть@700,500"), must = true, was = {
            t("Жалюзи", 60, 520)
            b("Открыть", 700, 500, 300, "open_0")
            t("Ворота", 60, 820)
            b("Открыть", 700, 800, 300, "open_1")
        }) {
            t("Жалюзи", 60, 520)
            b("Открыть", 700, 500, 300, "open_0")
            t("Ворота", 60, 820)
            b("Открыть", 700, 800, 300, "open_1")
        }
        for ((on, off) in listOf("On" to "Off", "Включено" to "Выключено", "An" to "Aus")) {
            fun torch(word: String): ScreenBuilder.() -> Unit = {
                t("Tools", 60, 200)
                b("Torch", 60, 400)
                t(word, 60, 540)
            }
            way(
                "the torch is off as in the show, $off",
                tap("Torch"),
                may = listOf("Torch"),
                must = true,
                was = mapOf("home" to torch(off), "+Torch" to torch(on)),
                now = mapOf("home" to torch(off), "+Torch" to torch(on)),
            )
        }
        for (a in listOf("Hide details", "Скрыть подробности", "הסתר פרטים", "Hide", "Show more")) {
            one("$a, and there is a new line", tap(a), may = listOf(a), must = true, was = {
                t("Options", 60, 200)
                b(a, 60, 900, 900, "hide")
                t("Made with care", 60, 1200)
            }) {
                t("Options", 60, 200)
                t("Check that your speaker is on and the sharing of sound is enabled.", 60, 760)
                b(a, 60, 900, 900, "hide")
                t("Made with care", 60, 1200)
            }
        }
    }

    @Test
    fun `nothing is pressed that only looks like it`() {
        names()
        sameWord()
        signs()
        states()
        folds()
        fields()
        chats()
        covered()
        strips()
        welcomes()
        others()
        ordinary()
        val wrong = ArrayList<String>()
        for (c in cases) {
            val r = runCatching { run(c, Eye.own) }.getOrElse { throw IllegalStateException(c.name, it) }
            val isFine = r.got == c.may.take(r.got.size) && (!c.must || r.got == c.may && r.asked.isEmpty())
            if (!isFine) wrong += "${c.name}: ${r.got}, asked ${r.asked}, ${r.end}"
        }
        assertWithMessage("pressed something else").that(wrong).isEmpty()
    }
}
