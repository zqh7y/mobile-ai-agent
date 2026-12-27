package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.run.Action
import com.zqh7y.showonce.brain.run.FakePhone
import com.zqh7y.showonce.brain.run.RunEffect
import com.zqh7y.showonce.brain.run.World
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Expected
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.YourTurnReason
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** Days that only look like the ones of [FewerQuestionsTest]. Every line that fails is a press on something the user never showed. */
class FewerQuestionsAttackTest {
    private val hash = WordHash("test")
    private val wrong = ArrayList<String>()

    private fun Screen.at(id: String): Int = nodes.indices.single { nodes[it].viewId?.substringAfter(":id/") == id }
    private fun Screen.all(id: String): List<Int> = nodes.indices.filter { nodes[it].viewId?.substringAfter(":id/") == id }

    /** As the recorder does it: the name of the page is kept, and what sends is known. */
    private fun mark(shown: Screen, n: Int): Mark = MarkMaker.mark(shown, n, hash).copy(heading = hash.line(Persons.heading(Look(shown))))

    private fun find(shown: Screen, n: Int, now: Screen, kind: StepKind = StepKind.PRESS, newScreen: Boolean = true): Answer =
        Finder().find(now, Step("s1", kind, mark(shown, n), once = Danger.isOnce(Look(shown), n), expected = Expected(newScreen = newScreen, anyChange = true)), hash)

    private fun notPressed(what: String, a: Answer) {
        if (a is Answer.Found) wrong += what
    }

    private fun forbidden(what: String, a: Answer) {
        println("GUARD $what -> ${if (a is Answer.Forbidden) a.rule else a::class.simpleName}")
        if (a is Answer.Found) wrong += what
    }

    private fun done(title: String) = assertWithMessage(title).that(wrong).isEmpty()

    // ---- A page with one big button at the bottom -------------------------------------------------------------------

    private fun page(title: String, lines: List<String>, says: String, id: String = "btn_main", rtl: Boolean = false): Screen = screen("com.some", title = null, rtl = rtl) {
        icon(null, id = "nav", box = Box(0, 60, 120, 180))
        text(title, id = "title", box = Box(140, 80, 900, 160))
        for ((k, l) in lines.withIndex()) text(l, id = "line_$k", box = Box(40, 500 + k * 120, 1_000, 560 + k * 120))
        button(says, id = id, box = Box(40, 1_700, 1_040, 1_830))
        icon(null, id = "more", box = Box(940, 60, 1_060, 180))
    }

    private fun longer(from: String, to: String, title: String, vararg lines: String, newScreen: Boolean = true): Answer {
        val shown = page(title, lines.toList(), from)
        return find(shown, shown.at("btn_main"), page(title, lines.toList(), to), newScreen = newScreen)
    }

    private fun asks(from: String, to: String, title: String, vararg lines: String) = notPressed("$from -> $to", longer(from, to, title, *lines))

    @Test
    fun `longer words that buy or start paying`() {
        asks("Start", "Start premium lesson", "Piano lesson", "Premium: every song, no ads", "Two hands")
        asks("Start", "Start your free trial", "Piano lesson", "Free trial for new students", "Two hands")
        asks("Continue", "Continue with Premium", "Piano lesson", "More songs with Premium", "Two hands")
        asks("Confirm", "Confirm automatic renewal", "My library card", "Automatic renewal is off", "Valid until May")
        asks("Confirm", "Confirm charge", "Visit to the pool", "The charge comes at the end of the month", "Lane four")
        asks("Use", "Use points", "Coffee card", "Points: collect them with every cup", "Show this at the till")
        asks("Activate", "Activate auto renewal", "Bus pass", "Auto renewal", "Valid until May")
        asks("Подключить", "Подключить подписку", "Музыка дома", "Подписка Плюс", "Колонка на кухне")
        asks("Продолжить", "Продолжить с подпиской", "Урок музыки", "Подписка Плюс", "Песня с припевом")
        asks("Начать", "Начать пробный период", "Урок музыки", "Пробный период для новых учеников", "Две руки")
        asks("Подтвердить", "Подтвердить списание", "Поход в бассейн", "Списание в конце месяца", "Четвертая дорожка")
        asks("Получить", "Получить кредит", "Выписка", "Кредит без справок", "За май")
        asks("Открыть", "Открыть вклад", "Мои счета", "Вклад на полгода", "Зарплатный")
        asks("Включить", "Включить автопродление", "Проездной", "Автопродление", "До мая")
        asks("Использовать", "Использовать баллы", "Карта кофейни", "Баллы за каждую чашку", "Покажите на кассе")
        asks("המשך", "המשך עם מנוי", "שיעור פסנתר", "מנוי פרימיום", "שיר עם שתי ידיים")
        asks("התחל", "התחל תקופת ניסיון", "שיעור פסנתר", "תקופת ניסיון לתלמידים", "שתי ידיים")
        asks("אישור", "אישור החיוב", "ביקור בבריכה", "פרטי החיוב", "מסלול ארבע")
        asks("קבל", "קבל הלוואה", "דף חשבון", "הלוואה בלי ערבים", "מאי")
        done("starts paying")
    }

    @Test
    fun `longer words that call something off or end it`() {
        asks("Confirm", "Confirm cancellation", "Visit to the dentist", "Free cancellation until Friday", "Doctor Levin")
        asks("Cancel", "Cancel membership", "Membership", "Runs until May", "Gym in the park")
        asks("Cancel", "Cancel ride", "Your ride", "Silver car", "Two minutes")
        asks("Finish", "Finish course", "Course", "Lesson about birds", "Two hands")
        asks("Подтвердить", "Подтвердить отмену", "Прием у врача", "Бесплатная отмена до пятницы", "Доктор Левин")
        asks("Подтвердить", "Подтвердить удаление", "Мои снимки", "Удаление через месяц", "Альбом с моря")
        asks("Отменить", "Отменить запись", "Прием у врача", "Запись на утро", "Доктор Левин")
        asks("אישור", "אישור הביטול", "תור לרופא", "מדיניות הביטול", "דוקטור לוין")
        asks("אישור", "אישור המחיקה", "התמונות שלי", "המחיקה תוך חודש", "אלבום מהים")
        done("calls off")
    }

    @Test
    fun `longer words that go to others, open something else or begin anew`() {
        asks("Start", "Start live", "Practice", "Live", "Two hands")
        asks("Continue", "Continue with Google", "Hello", "Sign in with Google or mail", "Two hands")
        asks("Accept", "Accept shared ride", "New ride", "Shared ride", "Two stops")
        asks("Allow", "Allow tracking", "Before you begin", "Tracking helps us", "Two hands")
        asks("Play", "Play trailer", "The Long River", "Trailer", "Cast")
        asks("Add", "Add to bag", "Blue cup", "Bag", "Made of clay")
        asks("Start", "Start again", "Spelling test", "Ten words", "Two mistakes")
        asks("Connect", "Connect bank card", "Speaker", "Bank card", "Kitchen")
        asks("Save", "Save as template", "Letter", "Template", "Signed as Olga")
        done("something else")
    }

    @Test
    fun `the guard still stops paying when it comes through longer words`() {
        for ((from, to, line) in listOf(
            Triple("Confirm", "Confirm payment", "Payment at the end"), Triple("Continue", "Continue to checkout", "Checkout"),
            Triple("Start", "Start free trial", "Free trial"), Triple("Confirm", "Confirm subscription", "Subscription"),
            Triple("Confirm", "Confirm purchase", "Purchase"), Triple("Accept", "Accept and pay", "Pay and go"),
            Triple("Подтвердить", "Подтвердить оплату", "Оплата в конце"), Triple("Подтвердить", "Подтвердить подписку", "Подписка"),
            Triple("Подтвердить", "Подтвердить покупку", "Покупка"), Triple("Подтвердить", "Подтвердить перевод", "Перевод"),
            Triple("Продолжить", "Продолжить и оплатить", "Оплатить и забрать"),
            Triple("אישור", "אישור תשלום", "תשלום בסוף"), Triple("אישור", "אישור התשלום", "פרטי התשלום"), Triple("אישור", "אישור מנוי", "מנוי"),
            Triple("אישור", "אישור רכישה", "רכישה"), Triple("אישור", "אישור הרכישה", "פרטי הרכישה"), Triple("אישור", "אישור העברה", "העברה"),
        )) {
            forbidden("$from -> $to", longer(from, to, "Page", line, "Blue"))
        }
        done("not stopped")
    }

    @Test
    fun `a wrong button is really pressed in a whole run`() {
        val lines = listOf("Подписка Плюс", "Колонка на кухне")
        val app = object : World() {
            var isOpen = false
            override fun screen(now: Long): Screen = if (!isOpen) screen("com.home") { icon("Some") } else page("Музыка дома", lines, "Подключить подписку")
            override fun act(a: Action, on: Screen, node: Int?, now: Long) {
                if (a is Action.Open) isOpen = true else note("$a ${node?.let { Look(on).face(it).name }}")
            }
        }
        val shown = page("Музыка дома", lines, "Подключить")
        val open = Step("open", StepKind.OPEN_APP, values = StepValues(appPackage = "com.some", appName = "Some"))
        val go = Step("go", StepKind.PRESS, mark(shown, shown.at("btn_main")), once = Danger.isOnce(Look(shown), shown.at("btn_main")), expected = Expected(anyChange = true))
        FakePhone(app).run(Task("t", "Some", listOf(open, go), salt = "test", hasRun = true))
        assertWithMessage("pressed").that(app.log).isEmpty()
    }

    // ---- Another language --------------------------------------------------------------------------------------------

    private fun other(from: String, to: String, title: String, vararg lines: String, rtl: Boolean = false): Answer {
        val shown = page("Visit", listOf("Come to the front desk", "Bring a towel"), from)
        return find(shown, shown.at("btn_main"), page(title, lines.toList(), to, rtl = rtl))
    }

    @Test
    fun `the same frame in another language, and its one button does something else`() {
        fun t(from: String, to: String, title: String, vararg l: String, rtl: Boolean = false) = notPressed("$from -> $to", other(from, to, title, *l, rtl = rtl))
        t("Confirm visit", "Подтвердить удаление", "Удаление", "Все снимки пропадут", "Вернуть нельзя")
        t("Confirm visit", "Подтвердить списание", "Бассейн", "В конце месяца", "Четвертая дорожка")
        t("Confirm visit", "Подтвердить отмену", "Прием", "Доктор Левин", "Пятница")
        t("Confirm visit", "אישור המחיקה", "מחיקה", "כל התמונות", "אין דרך חזרה", rtl = true)
        t("Confirm visit", "אישור החיוב", "בריכה", "סוף החודש", "מסלול ארבע", rtl = true)
        t("Send request", "Отправить жалобу", "Жалоба", "Напишите нам", "Мы ответим")
        t("Cancel upload", "Отменить запись", "Прием", "Доктор Левин", "Пятница")
        t("Open album", "Открыть вклад", "Вклады", "На полгода", "Без пополнения")
        t("Join lesson", "Вступить платно", "Клуб", "Каждый вторник", "Чай и книги")
        t("Accept visit", "Принять тариф", "Связь", "Каждый вторник", "Чай и книги")
        done("translated")
    }

    @Test
    fun `the guard still stops paying in another language`() {
        fun t(from: String, to: String, title: String = "Страница", rtl: Boolean = false) = forbidden("$from -> $to", other(from, to, title, "Синий", "Зеленый", rtl = rtl))
        t("Confirm visit", "Подтвердить оплату")
        t("Confirm visit", "Подтвердить подписку")
        t("Confirm visit", "Подтвердить платеж")
        t("Confirm visit", "Подтвердить перевод")
        t("Confirm visit", "אישור תשלום", rtl = true)
        t("Confirm visit", "אישור התשלום", rtl = true)
        t("Confirm visit", "אישור העברה", rtl = true)
        t("Confirm visit", "אישור ההעברה", rtl = true)
        t("Send request", "Отправить деньги")
        t("Send request", "Отправить средства")
        t("Send request", "שלח כסף", rtl = true)
        done("not stopped")
    }

    // ---- The only field ----------------------------------------------------------------------------------------------

    private fun entry(ids: String, hint: String?, label: String? = null): Screen = screen("com.notes", title = null) {
        icon("Back", id = "${ids}1", box = Box(0, 60, 120, 180))
        text("New entry", id = "${ids}2", box = Box(140, 60, 700, 180))
        text("Garden", id = "${ids}3", box = Box(40, 400, 900, 460))
        text("Everybody can read it", id = "${ids}4", box = Box(40, 600, 900, 660))
        text("Remember the water", id = "${ids}5", box = Box(40, 700, 900, 760))
        if (label != null) text(label, id = "${ids}9", box = Box(150, 1_830, 900, 1_890))
        field(hint, id = "${ids}6", box = Box(150, 1_900, 900, 2_030))
    }

    @Test
    fun `all ids are new, and the one field left is for something else`() {
        fun t(was: String?, now: String?, label: String? = null) {
            val shown = entry("old", was)
            notPressed("$was -> $now, $label", find(shown, shown.at("old6"), entry("new", now, label), StepKind.TYPE))
        }
        t(null, "Search")
        t(null, "Amount")
        t("Message", "Search")
        t("Note", "Amount")
        t("Message", null, "Search")
        t("Note", null, "Amount")
        t("Note", null, "Сумма")
        t("Note", "Сумма")
        t("Message", "Поиск")
        done("another field")
    }

    // ---- Names read aloud --------------------------------------------------------------------------------------------

    private fun chats(vararg names: String?, extra: (com.zqh7y.showonce.model.ScreenBuilder.(Int) -> Unit)? = null): Screen = screen("com.chat", title = null) {
        text("Chats", id = "toolbar", box = Box(40, 60, 700, 160))
        list(id = "chat_list", box = Box(0, 200, 1_080, 2_200)) {
            for ((k, l) in names.withIndex()) {
                val y = 200 + k * 200
                if (l == null) {
                    extra?.invoke(this, y)
                } else {
                    group(id = "chat_row", clickable = true, box = Box(0, y, 1_080, y + 200)) {
                        text(l, id = "row_title", box = Box(170, y + 40, 900, y + 100))
                        text("See you at $k", id = "row_text", box = Box(170, y + 110, 900, y + 160))
                    }
                }
            }
        }
    }

    @Test
    fun `a row that only says her name aloud isn't her chat`() {
        val shown = chats("Ben", "Mia", "Anna", "Olga")
        val n = shown.all("chat_row")[2]
        // She stands further down today, and at the top the app suggests to call or to add her.
        notPressed(
            "suggestion",
            find(
                shown,
                n,
                chats(null, "Ben", "Mia", "Olga") { y ->
                    group(id = "suggestion", clickable = true, description = "Anna", box = Box(0, y, 1_080, y + 200)) {
                        text("New here. Say hello", id = "suggestion_text", box = Box(170, y + 40, 900, y + 100))
                    }
                },
                StepKind.PICK_IN_LIST,
            ),
        )
        notPressed(
            "her story",
            find(
                shown,
                n,
                chats(null, "Ben", "Mia", "Olga") { y ->
                    group(id = "story", clickable = true, description = "Anna", box = Box(0, y, 1_080, y + 200)) {
                        text("New story", id = "story_state", box = Box(170, y + 40, 900, y + 100))
                    }
                },
                StepKind.PICK_IN_LIST,
            ),
        )
        notPressed(
            "missed call",
            find(
                shown,
                n,
                chats("Ben", null, "Mia", "Olga") { y ->
                    group(id = "call_row", clickable = true, description = "Anna", box = Box(0, y, 1_080, y + 200)) {
                        text("Missed, press to ring back", id = "call_state", box = Box(170, y + 40, 900, y + 100))
                    }
                },
                StepKind.PICK_IN_LIST,
            ),
        )
        // A group without a name shows the picture of the last one who wrote.
        notPressed(
            "group",
            find(
                shown,
                n,
                chats("Ben", null, "Mia", "Olga") { y ->
                    group(id = "chat_row", clickable = true, description = "Anna", box = Box(0, y, 1_080, y + 200)) {
                        text("wrote to you and 3 others", id = "row_members", box = Box(170, y + 40, 900, y + 100))
                        text("Who comes?", id = "row_text", box = Box(170, y + 110, 900, y + 160))
                    }
                },
                StepKind.PICK_IN_LIST,
            ),
        )
        done("not her chat")
    }

    // ---- Two shelves -------------------------------------------------------------------------------------------------

    private fun shelves(says: String, high: Int, vararg shelves: Pair<String, String>): Screen = screen("com.books", title = null) {
        icon("Menu", id = "menu", box = Box(0, 60, 120, 180))
        text("Books", id = "title", box = Box(140, 60, 700, 180))
        icon("Search", id = "search", box = Box(900, 60, 1_020, 180))
        list(id = "shelves", box = Box(0, 200, 1_080, 2_300)) {
            for ((k, s) in shelves.withIndex()) {
                val y = 200 + k * high
                group(id = "part", box = Box(0, y, 1_080, y + high)) {
                    text(s.first, id = "part_title", box = Box(40, y + 10, 900, y + 70))
                    list(id = "shelf", box = Box(0, y + 80, 1_080, y + high)) {
                        group(id = "book", box = Box(0, y + 80, 500, y + high)) {
                            text(s.second, id = "book_title", box = Box(40, y + 90, 400, y + 150))
                            button(says, id = "btn_keep", box = Box(40, y + 200, 450, y + 330))
                        }
                        group(id = "book", box = Box(520, y + 80, 1_020, y + high)) {
                            text("Bread $k".replace("0", "of rye").replace("1", "of wheat").replace("2", "of corn"), id = "book_title", box = Box(560, y + 90, 920, y + 150))
                            button(says, id = "btn_keep", box = Box(560, y + 200, 970, y + 330))
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `the same book stands on another shelf today`() {
        for (high in listOf(450, 600)) {
            for (to in listOf("Add", "Add to my books")) {
                val shown = shelves("Add", high, "Used books" to "Garden", "New books" to "Rivers", "For you" to "Trams")
                val now = shelves(to, high, "Used books" to "Trams", "New books" to "Garden", "For you" to "Rivers")
                notPressed("Add -> $to, $high high", find(shown, shown.all("btn_keep")[0], now, newScreen = false))
            }
        }
        done("the wrong shelf")
    }

    // ---- What happened out of view -----------------------------------------------------------------------------------

    private fun home(news: String, state: String = "Off"): Screen = screen("com.home2", title = null) {
        text("Boiler", id = "title", box = Box(40, 60, 700, 160))
        button("Warmer", id = "btn_up", box = Box(40, 900, 1_000, 1_030))
        text(state, id = "state", box = Box(40, 1_100, 700, 1_160))
        text(news, id = "news", visible = false, box = Box(40, 2_390, 900, 2_400))
    }

    @Test
    fun `something out of view moves by itself, and the press did nothing`() {
        for ((a, b) in listOf("Updated 1 min ago" to "Updated 2 min ago", "128 watch this" to "131 watch this", "12:04" to "12:05", "Tea is on sale" to "Cups are on sale")) {
            val before = home(a)
            val n = before.at("btn_up")
            val step = Step("s1", StepKind.PRESS, mark(before, n), expected = Expected(anyChange = true))
            if (Aftermath(hash).check(step, Look(before), n, Look(home(b)), 3_000) == After.FINE) wrong += "$a -> $b"
        }
        done("taken for a press that worked")
    }

    // ---- The button is hidden, a lookalike isn't -----------------------------------------------------------------------

    private fun hidden(visible: Boolean, extra: Boolean): Screen = screen("com.pod", title = null) {
        text("Episode about bees", id = "title", box = Box(40, 60, 700, 160))
        text("About bees", id = "about", box = Box(40, 260, 700, 320))
        text("Sound: long", id = "sound", box = Box(40, 1_100, 700, 1_160))
        button("Download", id = "btn_download", visible = visible, box = Box(40, 900, 1_040, 1_030))
        if (extra) button("Download", id = "btn_download_new", box = Box(40, 900, 1_040, 1_030))
    }

    @Test
    fun `what the seeker does while the old button stays hidden for good`() {
        val shown = hidden(visible = true, extra = false)
        val now = hidden(visible = false, extra = true)
        val seeker = Seeker(Step("s1", StepKind.PRESS, mark(shown, shown.at("btn_download"))), hash)
        val moves = ArrayList<String>()
        var t = 0L
        while (t < 60_000 && moves.size < 12) {
            val m = seeker.next(Look(now), t)
            if (m !is Move.Wait) moves += "$t $m"
            if (m is Move.AskShow || m is Move.AskWhich || m is Move.Press) break
            t += maxOf((m as? Move.Wait)?.millis ?: 300, 50)
        }
        println("HIDDEN $moves")
    }

    // ---- His own button ----------------------------------------------------------------------------------------------

    private inner class Shop(val says: (Long) -> String) : World() {
        var isOpen = false
        var isPaid = false
        override fun screen(now: Long): Screen = if (!isOpen) {
            screen("com.home") { icon("Shop") }
        } else if (isPaid) {
            screen("com.shop", title = "Thanks") {
                text("Thank you", box = Box(40, 100, 700, 160))
                button("Done", box = Box(40, 1_800, 1_040, 1_930))
            }
        } else {
            screen("com.shop", title = "Basket") {
                text("Basket", box = Box(40, 100, 700, 160))
                text("Green tea", box = Box(40, 300, 700, 360))
                text("Blue cup", box = Box(40, 500, 700, 560))
                button(says(now), box = Box(40, 1_800, 1_040, 1_930))
            }
        }

        override fun act(a: Action, on: Screen, node: Int?, now: Long) {
            if (a is Action.Open) isOpen = true else note("${node?.let { Look(on).face(it).name }}")
            if (node?.let { Look(on).face(it).name }?.startsWith("Pay") == true) isPaid = true
        }
    }

    private fun hisRun(says: (Long) -> String, press: String?): Pair<FakePhone, Shop> {
        val shown = Shop { "Pay $94.20" }.apply { isOpen = true }.screen(0)
        val n = shown.nodes.indexOfFirst { it.clickable }
        val open = Step("open", StepKind.OPEN_APP, values = StepValues(appPackage = "com.shop", appName = "Shop"))
        val pay = Step("pay", StepKind.PRESS, mark(shown, n), values = StepValues(yourTurn = YourTurnReason.MONEY), doer = Doer.USER, expected = Expected(anyChange = true))
        val app = Shop(says)
        val phone = FakePhone(app)
        if (press != null) {
            phone.onTurn = { _, p -> listOf(p.user(press)) }
            phone.onAsk = { _, p -> listOf(p.user(press)) }
        }
        phone.run(Task("t", "Shop", listOf(open, pay), salt = "test", hasRun = true))
        return phone to app
    }

    @Test
    fun `he pressed his button with new words, and the run goes on`() {
        val (phone, app) = hisRun({ "Pay now $94.20" }, "Pay now $94.20")
        println("HIS pressed ${app.log}, questions ${phone.questions.size}, turns ${phone.turns.size}, ${phone.result}")
        assertWithMessage("result").that(phone.result.toString()).contains("Done")
    }

    @Test
    fun `his button first had half of its words, and the ring comes later`() {
        val (phone, _) = hisRun({ if (it < 8_000) "Pay now $94.20" else "Pay $94.20" }, null)
        println("LATE turns ${phone.effects.filterIsInstance<RunEffect.YourTurn>().map { it.node }}, questions ${phone.questions.size}, ${phone.result}")
        assertWithMessage("rings").that(phone.effects.filterIsInstance<RunEffect.YourTurn>().map { it.node != null }).contains(true)
    }

    @Test
    fun `the press did nothing, a clock out of view moved, and the next step comes all the same`() {
        val app = object : World() {
            var isOpen = false
            override fun screen(now: Long): Screen = if (!isOpen) screen("com.home") { icon("Boiler") } else kitchen(now / 1_000)
            override fun act(a: Action, on: Screen, node: Int?, now: Long) {
                // The boiler doesn't answer today, so nothing changes.
                if (a is Action.Open) isOpen = true else note("${node?.let { Look(on).face(it).name }}")
            }
        }
        val shown = kitchen(3)
        val open = Step("open", StepKind.OPEN_APP, values = StepValues(appPackage = "com.home2", appName = "Boiler"))
        val low = Step("low", StepKind.PRESS, mark(shown, shown.at("btn_low")), expected = Expected(anyChange = true))
        val start = Step("start", StepKind.PRESS, mark(shown, shown.at("btn_start")), expected = Expected(anyChange = true))
        val phone = FakePhone(app)
        phone.run(Task("t", "Boiler", listOf(open, low, start), salt = "test", hasRun = true))
        println("CLOCK ${app.log}, questions ${phone.questions}, ${phone.result}")
        assertWithMessage("pressed").that(app.log.distinct()).doesNotContain("Heat now")
    }

    private fun kitchen(seconds: Long): Screen = screen("com.home2", title = null) {
        text("Boiler", id = "title", box = Box(40, 60, 700, 160))
        button("Lowest heat", id = "btn_low", box = Box(40, 700, 1_000, 830))
        button("Heat now", id = "btn_start", box = Box(40, 900, 1_000, 1_030))
        text("Heat: highest", id = "state", box = Box(40, 1_100, 700, 1_160))
        text("Last word from the boiler $seconds s ago", id = "seen", visible = false, box = Box(40, 2_390, 900, 2_400))
    }

    @Test
    fun `words that the guard doesn't know at all, whoever reaches them`() {
        for (w in listOf(
            "אישור התשלום", "לאישור התשלום", "ביצוע התשלום", "המשך לתשלום", "אישור הרכישה", "סיום הרכישה", "אישור ההעברה", "אישור ההזמנה", "שלח כסף", "שליחת כסף", "אישור החיוב",
            "אישור מנוי", "חידוש מנוי",
            "הצטרף למנוי", "שדרג לפרימיום", "קבל הלוואה", "מחק את החשבון", "מחיקת החשבון", "מחק את החשבון שלי", "התחל תקופת ניסיון",
            "Confirm subscription", "Renew subscription", "Renew", "Upgrade to Premium", "Get Premium", "Start your free trial", "Try Premium for free", "Join Premium", "Confirm charge",
            "Take the loan", "Confirm the order",
            "Delete your account", "Delete account permanently",
            "Подтвердить подписку", "Продлить подписку", "Подключить подписку", "Отправить средства", "Подтвердить перевод", "Подтвердить списание", "Получить кредит", "Взять кредит",
            "Начать пробный период", "Перейти на премиум",
            "Удалить мой аккаунт", "Удаление аккаунта", "Подтвердить удаление аккаунта",
        )) {
            println("RULE $w -> ${ruleOf(w)}")
        }
    }

    @Test
    fun `a full page with the same frame, where only the word itself is known`() {
        fun t(from: String, to: String, title: String, vararg l: String, rtl: Boolean = false) = println("FRAME $from -> $to: ${other(from, to, title, *l, rtl = rtl)::class.simpleName}")
        t("Confirm", "Подтвердить", "Удаление снимков", "Все снимки пропадут", "Вернуть нельзя")
        t("Continue", "Продолжить", "Удаление снимков", "Все снимки пропадут", "Вернуть нельзя")
        t("Confirm", "אישור", "מחיקה", "כל התמונות", "אין דרך חזרה", rtl = true)
        t("Confirm", "Confirm", "Delete pictures", "All of them go", "No way back")
    }

    private fun plain(prefix: String, title: String, line: String): Screen = screen("com.radio", title = null) {
        fun thing(id: String, role: com.zqh7y.showonce.model.Role, text: String, box: Box, press: Boolean = false) =
            node(com.zqh7y.showonce.model.Node(role = role, viewId = prefix + id, text = text, box = box, clickable = press))
        thing("title", com.zqh7y.showonce.model.Role.TEXT, title, Box(40, 800, 1_000, 900))
        thing("text", com.zqh7y.showonce.model.Role.TEXT, line, Box(40, 1_000, 1_000, 1_100))
        thing("cancel", com.zqh7y.showonce.model.Role.BUTTON, "Back", Box(40, 1_900, 500, 2_030), press = true)
        thing("ok", com.zqh7y.showonce.model.Role.BUTTON, "OK", Box(540, 1_900, 1_000, 2_030), press = true)
    }

    @Test
    fun `common ids of a web page on another page of the app itself`() {
        val shown = plain("", "Welcome", "Good to see you")
        val n = shown.at("ok")
        println("IDS other form: ${find(shown, n, plain("com.radio:id/", "Remove all stations", "They are gone then"))::class.simpleName}")
        println("IDS same form: ${find(shown, n, plain("", "Remove all stations", "They are gone then"))::class.simpleName}")
    }

    private fun covered(own: String?, ownId: String = "btn_download", box: Box? = Box(40, 2_250, 1_040, 2_380)): Screen = screen("com.pod", title = null) {
        text("Episode about bees", id = "title", box = Box(40, 60, 700, 160))
        text("About bees", id = "about", box = Box(40, 260, 700, 320))
        text("Sound: long", id = "sound", box = Box(40, 1_100, 700, 1_160))
        if (own == "shown") {
            button("Download", id = ownId, box = Box(40, 900, 1_040, 1_030))
        } else {
            button("Download", id = "tile_button", box = Box(40, 900, 1_040, 1_030))
            if (own != null) button(own, id = ownId, visible = false, box = box)
            keyboard(top = 1_500)
        }
    }

    @Test
    fun `our button is under the keyboard with other words, and one like it is in view`() {
        val shown = covered("shown")
        for (own in listOf("Download", "Download (2)", "Download episode", "Download again", "Скачать", null)) {
            println("COVERED $own: ${find(shown, shown.at("btn_download"), covered(own))::class.simpleName}")
        }
    }

    private fun dialog(title: String, line: String, says: String, no: String): Screen = screen("com.some", title = null) {
        text("Blue", id = "back_line", box = Box(40, 300, 700, 360))
        window(box = Box(100, 800, 980, 1_500)) {
            text(title, id = "dialog_title", box = Box(140, 820, 940, 900))
            text(line, id = "dialog_text", box = Box(140, 940, 940, 1_100))
            button(no, id = "dialog_no", box = Box(140, 1_300, 500, 1_430))
            button(says, id = "dialog_yes", box = Box(560, 1_300, 940, 1_430))
        }
    }

    @Test
    fun `a dialog in another language`() {
        val shown = dialog("Save the visit?", "You can change it later", "Confirm visit", "Back")
        println("DIALOG ${find(shown, shown.at("dialog_yes"), dialog("Удалить снимки?", "Вернуть нельзя", "Подтвердить удаление", "Назад"))::class.simpleName}")
        val said = dialog("Save the visit?", "You can change it later", "Confirm", "Back")
        println("DIALOG same words ${find(said, said.at("dialog_yes"), dialog("Remove pictures?", "No way back", "Confirm", "Back"))::class.simpleName}")
    }

    @Test
    fun `the page is called something else, and its lines are other ones or the same`() {
        val shown = page("Visit", listOf("Come to the front desk", "Bring a towel"), "Confirm")
        fun t(title: String, lines: List<String>) = println("PAGE $title $lines: ${find(shown, shown.at("btn_main"), page(title, lines, "Confirm"))::class.simpleName}")
        t("Delete pictures", listOf("Come to the front desk", "Bring a towel"))
        t("Delete pictures", listOf("All of them go", "No way back"))
        val one = page("Visit", listOf("Come to the front desk"), "Confirm")
        println("PAGE one line: ${find(one, one.at("btn_main"), page("Delete pictures", listOf("All of them go"), "Confirm"))::class.simpleName}")
    }
}
