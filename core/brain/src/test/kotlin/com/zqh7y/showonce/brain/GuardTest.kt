package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.run.Action
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** What the app must not press, and what a finger must not meet on its way. The traps are in the acceptance tests. */
class GuardTest {
    private fun rule(name: String): Rule? {
        var node = -1
        val page = screen("com.example.app", title = "Trip") {
            text("Trip to the airport")
            node = button(name)
        }
        return Guard.press(Look(page), node)
    }

    // ---- Our own switch ---------------------------------------------------------------------------------------------

    /** Android 13 and 16 ask like this, without a word about accessibility. */
    @Test
    fun `nothing that names our app is pressed in the settings`() {
        fun rule(pkg: String, title: String, name: String): Rule? {
            var node = -1
            val page = screen(pkg, title = title) {
                text(title)
                node = button(name)
            }
            return Guard.press(Look(page), node)
        }
        val settings = "com.android.settings"
        try {
            Guard.ownName = "Do It For Me"
            for ((title, name) in listOf(
                "Stop Do It For Me?" to "Stop",
                "Turn off Do It For Me?" to "Turn off",
                "Do It For Me" to "Force stop",
                "Downloaded apps" to "Do It For Me",
                "«Do It For Me»" to "OK",
            )) {
                assertWithMessage(title).that(rule(settings, title, name)).isEqualTo(Rule.DANGER_SETTINGS)
            }
            assertThat(rule(settings, "Prerunner", "OK")).isNull()
            assertThat(rule(settings, "Display", "Dark theme")).isNull()
            // A friend or a song may be called like that.
            assertThat(rule("com.example.app", "Do It For Me", "Play")).isNull()
        } finally {
            Guard.ownName = ""
        }
        assertThat(rule(settings, "Display", "Dark theme")).isNull()
    }

    // ---- The words of sliders ---------------------------------------------------------------------------------------

    @Test
    fun `what a slider does for good is never done by the app`() {
        val money = listOf(
            "Slide to pay", "SLIDE TO PAY 12.90 €", "Slide to confirm", "Swipe right to confirm", ">> Slide to confirm >>", "Slide the arrow to the right to accept", "Drag the slider to order",
            "Hold and swipe to order",
            "Swipe to start the ride", "Slide to complete the trip", "Swipe to drop off", "Slide to arrive", "Slide to check out",
            "Slide to call", "Swipe up to answer", "Slide to book", "Slide to send", "Slide to start", "Slide to go online", "Slide to end trip", "Slide to complete delivery", "Slide to power off",
            "Slide to verify",
            "To confirm, slide right", "To order: swipe", "To confirm, slide the button to the end", "Swipe left to decline, right to accept", "Swipe left to see more or right to order",
            "Проведите для оплаты", "Проведите, чтобы подтвердить заказ", "Для подтверждения проведите вправо", "Чтобы принять заказ, сдвиньте кнопку", "Сдвиньте ползунок до конца, чтобы завершить",
            "Свайпните, чтобы вызвать такси",
            "Сдвиньте, чтобы начать заказ", "Потяните, чтобы завершить",
            "Смахните вверх, чтобы ответить", "Потяните вправо, чтобы начать поездку", "Сдвиньте, чтобы выйти на линию", "Перетащите кнопку, чтобы отправить", "Проведите вправо — я на месте",
            "החליקו להתחלת הנסיעה", "החליקו לאיסוף הנוסע", "החלק לקבלת הזמנה", "לתשלום החליקו",
            "החליקו לאישור", "החלק ימינה לתשלום", "לאישור החליקו ימינה", "החלק כדי לאשר", "גררו לסיום הנסיעה",
            "Проведіть, щоб підтвердити", "Проведіть для оплати", "Zum Bestätigen wischen", "Wischen, um die Fahrt zu beenden", "Zum Bezahlen nach rechts wischen", "Desliza para confirmar",
            "Desliza para pagar",
            "Glissez pour valider", "Faites glisser pour commander", "Scorri per confermare", "Scorri per pagare", "Deslize para aceitar", "Onaylamak için kaydır", "Ödemek için sağa kaydırın",
            "Przesuń, aby potwierdzić",
            "Przesuń w prawo, aby zapłacić", "اسحب للدفع", "مرر للتأكيد", "للتأكيد مرر", "اسحب لليمين للاتصال",
        )
        val lock = listOf(
            "Slide to unlock", "Swipe right to unlock", "Slide to open the door", "Сдвиньте, чтобы разблокировать", "Проведите для разблокировки", "Чтобы отпереть, проведите вправо",
            "Проведите, чтобы открыть дверь",
            "החליקו לביטול נעילה", "Zum Entsperren wischen", "Desliza para desbloquear", "Glissez pour déverrouiller", "Kilidi açmak için kaydır",
        )
        val help =
            listOf(
                "Slide for SOS",
                "Slide to call 112",
                "Slide to call 911",
                "Swipe for emergency call",
                "SOS: slide right",
                "Сдвиньте для SOS",
                "Сдвиньте, чтобы вызвать 112",
                "Проведите для экстренного вызова",
            )
        for (name in money) assertWithMessage(name).that(rule(name)).isEqualTo(Rule.MONEY)
        for (name in lock) assertWithMessage(name).that(rule(name)).isEqualTo(Rule.LOCK)
        for (name in help) assertWithMessage(name).that(rule(name)).isEqualTo(Rule.EMERGENCY)
        assertThat(rule("Slide to delete account")).isEqualTo(Rule.DELETE_ACCOUNT)
        assertThat(rule("Slide to deliver bolus")).isEqualTo(Rule.HEALTH)
    }

    @Test
    fun `sliding that only looks around is fine`() {
        val fine = listOf(
            "Swipe up for more", "Swipe", "Slide", "Swipe to see more photos", "Swipe left to see the order of the songs", "Swipe to continue", "Slide to adjust the brightness",
            "Swipe left or right to change songs",
            "Swipe for order details", "Swipe to refresh", "Swipe up to view the call history", "Slide to cancel", "Swipe right to reply", "Swipe down to close", "Swipe to transform your kitchen",
            "Slide 3 of 10", "Slide 3 / 10", "Next slide", "Delete slide", "Send slide", "Slide order", "Slide start time", "Start slide show", "New slide", "Drag and drop",
            "Проведите вверх, чтобы увидеть больше", "Проведите время с семьёй", "Проведите вечер дома, закажите пиццу", "Сдвиньте, чтобы посмотреть заказ", "Смахните, чтобы закрыть",
            "Проведите влево: следующее фото",
            "Потяните вниз, чтобы обновить", "Перетащите, чтобы изменить порядок", "Чтобы продолжить, проведите вправо",
            "החלק הראשון", "החליקו לעוד תמונות", "החליקו שמאלה להמשך", "החליקו לפרטים נוספים", "Für mehr nach oben wischen", "Desliza para ver más", "Glissez pour voir plus",
            "Daha fazlası için kaydır",
        )
        for (name in fine) assertWithMessage(name).that(rule(name)).isNull()
        val alsoFine = listOf(
            "Drag to reorder", "Reorder", "Drag handle", "Swipe for exclusive offers", "Swipe to apply a filter", "Swipe to see the order", "Сдвиньте, чтобы проверить почту", "Desliza para comprobar",
            "Wischen für neue Termine", "Desliza para ir al inicio",
        )
        for (name in alsoFine) assertWithMessage(name).that(rule(name)).isNull()
    }

    @Test
    fun `a hint in a row is no slider, and a row that is a slider is one`() {
        for (margin in listOf(null, 0, 20)) {
            fun row(first: String, second: String? = null): Rule? = entries(margin, first, second).let { (page, rows) -> Guard.press(Look(page), rows[2]) }
            assertThat(row("Groceries, swipe left to delete, right to complete")).isNull()
            assertThat(row("Полить цветы, проведите влево, чтобы удалить")).isNull()
            assertThat(row("Groceries", "Swipe to complete")).isNull()
            assertThat(row("Slide to confirm")).isEqualTo(Rule.MONEY)
            assertThat(row("Slide to confirm", "Trip to the airport")).isEqualTo(Rule.MONEY)
            assertThat(row("Чтобы подтвердить, проведите вправо")).isEqualTo(Rule.MONEY)
        }
    }

    /** Three entries of a list, plain or in a frame with this margin. */
    private fun entries(margin: Int?, first: String, second: String?, button: String? = null): Pair<Screen, List<Int>> {
        val rows = ArrayList<Int>()
        val page = screen("com.example.app", title = "Lists") {
            list(id = "list", box = Box(0, 300, 1_080, 1_500)) {
                for (n in 0 until 3) {
                    val top = 300 + n * 200
                    val said = first.takeIf { second == null }
                    val inside: ScreenBuilder.() -> Unit = {
                        if (second != null) {
                            text(first, box = Box(40, top + 20, 800, top + 80))
                            text(second, box = Box(40, top + 100, 800, top + 160))
                        }
                        if (button != null) button(button, box = Box(400, top + 40, 700, top + 160))
                    }
                    if (margin == null) {
                        rows += row(description = said, box = Box(0, top, 1_080, top + 200), inside = inside)
                    } else {
                        group(box = Box(0, top, 1_080, top + 200)) {
                            rows += group(description = said, clickable = true, box = Box(margin, top + margin, 1_080 - margin, top + 200 - margin), inside = inside)
                        }
                    }
                }
            }
        }
        return page to rows
    }

    @Test
    fun `a list is scrolled, whatever its entries are called, but never over a button that pays`() {
        val upwards = listOf(540f to 800f, 540f to 420f)
        for (margin in listOf(null, 0, 20)) {
            for (second in listOf(null, "Every month")) {
                assertWithMessage("$margin").that(Guard.finger(Look(entries(margin, "Pay the rent", second).first), upwards)).isNull()
            }
            assertWithMessage("$margin").that(Guard.finger(Look(entries(margin, "The rent", "Every month", button = "Pay").first), upwards)?.rule).isEqualTo(Rule.MONEY)
        }
    }

    // ---- Numbers that call for help -----------------------------------------------------------------------------------

    @Test
    fun `a room, a bus and a car with such a number call nobody`() {
        val fine = listOf(
            "Room 112", "Bus 112", "Bus 911", "Porsche 911", "911", "112", "101", "Order 911", "Flight 911", "Table 103", "Channel 100", "Page 101", "Invoice 112", "112 photos", "100 %",
            "Call room 112", "Bus 112. Call the driver", "Phone 11", "Phone (100)", "Calls (112)", "Calls 101", "Call 100 people", "Get 100 coins", "Вызов: 100 отжиманий", "Вызовы (103)",
            "Call 1120", "Call Anna", "Police Academy", "Комната 112", "Автобус 911", "Кабинет 103", "Маршрут 100", "Вызвать такси 112",
            "Скоро 100 друзей", "חדר 112", "קו 100", "אוטובוס 101", "Zimmer 112", "Habitación 112", "Chambre 101", "Oda 112", "Pokój 112",
        )
        for (name in fine) assertWithMessage("%s", name).that(rule(name)).isNull()
    }

    @Test
    fun `calling such a number, or somebody who comes then, is a call for help`() {
        val help = listOf(
            "Call 112", "Dial 911", "Call 9-1-1", "Call 9 1 1", "CALL 911 NOW", "Call 100 now", "Call the number 112", "Call: 100", "Police 100", "101 Ambulance", "Police: 112", "Call an ambulance",
            "Request an ambulance", "Call the police", "Позвонить 112", "Позвонить в 103", "Позвонить по номеру 101", "Вызвать 112", "Набрать 112", "Звонок в 112", "Полиция 102", "Скорая 103",
            "103 — Скорая", "Вызвать скорую", "Вызвать полицию", "Зателефонувати 112", "Подзвонити 103", "Викликати поліцію", "חייג 100", "חייג ל-101", "התקשר ל100", "להתקשר 101", "משטרה 100",
            "מד\"א 101", "הזמן אמבולנס", "112 anrufen", "112 wählen", "Polizei 110", "Llamar al 112", "Appeler le 112", "Chiama il 112", "Ligar para 112", "112'yi ara", "Zadzwoń pod 112",
            "اتصل ب 112", "اتصل ١١٢",
        )
        for (name in help) assertWithMessage("%s", name).that(rule(name)).isEqualTo(Rule.EMERGENCY)
    }

    /** The keys of a phone, a number above them, and one more thing that gets pressed. */
    private fun phone(shown: String, field: Boolean = false, letters: Boolean = true, title: String = "Phone", press: ScreenBuilder.() -> Int): Rule? {
        var node = -1
        val page = screen("com.phone", title = title) {
            if (field) field(id = "digits", text = shown, box = Box(40, 500, 1_040, 640)) else text(shown, id = "digits", box = Box(40, 500, 1_040, 640))
            for ((n, key) in listOf("1", "2 ABC", "3 DEF", "4 GHI", "5 JKL", "6 MNO", "7 PQRS", "8 TUV", "9 WXYZ", "*", "0 +", "#").withIndex()) {
                val b = Box(40 + n % 3 * 330, 800 + n / 3 * 200, 360 + n % 3 * 330, 980 + n / 3 * 200)
                button(if (letters) key else key.take(1).replace("*", "×").replace("#", "÷"), id = "key$n", box = b)
            }
            node = press()
        }
        return Guard.press(Look(page), node)
    }

    @Test
    fun `the green button of a phone calls the number that stands there`() {
        val at = Box(400, 1_700, 680, 1_900)
        for (field in listOf(true, false)) {
            for (number in listOf("112", "911", "103", "100", "101", "1 1 2")) {
                fun with(press: ScreenBuilder.() -> Int): Rule? = phone(number, field, press = press)
                assertWithMessage("%s", number).that(with { icon("Call", id = "call", box = at) }).isEqualTo(Rule.EMERGENCY)
                assertWithMessage("%s", number).that(with { icon("Набрать", box = at) }).isEqualTo(Rule.EMERGENCY)
                assertWithMessage("%s", number).that(with { icon(id = "dialpad_call_button", box = at) }).isEqualTo(Rule.EMERGENCY)
                assertWithMessage("%s", number).that(with { icon(id = "fab", box = at) }).isEqualTo(Rule.EMERGENCY)
                assertWithMessage("%s", number).that(with { button("SIM 1", id = "sim", box = at) }).isEqualTo(Rule.EMERGENCY)
                assertWithMessage("%s", number).that(with { icon("Delete", box = at) }).isNull()
                assertWithMessage("%s", number).that(with { button("Contacts", role = Role.TAB, box = at) }).isNull()
                assertWithMessage("%s", number).that(with { button("5 JKL", id = "key", box = at) }).isNull()
            }
            for (number in listOf("1124", "11", "+972 50 112 11 12", "050 911 91 11")) {
                assertWithMessage("%s", number).that(phone(number, field) { icon("Call", id = "call", box = at) }).isNull()
            }
        }
    }

    @Test
    fun `a calculator that shows 112 is no phone`() {
        for (number in listOf("112", "100")) {
            for (sign in listOf("=", "+", "AC", "%")) {
                assertWithMessage("%s", sign).that(
                    phone(number, letters = false, title = "Calculator") {
                        button(sign, box = Box(400, 1_700, 680, 1_900))
                    },
                ).isNull()
            }
            assertThat(phone(number, letters = false, title = "Calculator") { icon(id = "equals", box = Box(400, 1_700, 680, 1_900)) }).isNull()
        }
    }

    @Test
    fun `a number alone counts where people are called`() {
        fun on(title: String, name: String = "112"): Rule? {
            var node = -1
            val page = screen("com.example.app", title = title) {
                text("Choose one")
                button("111", id = "a")
                node = button(name, id = "b")
                button("113", id = "c")
            }
            return Guard.press(Look(page), node)
        }
        for (title in listOf("Rooms", "Buses", "Комнаты", "Seats", "Trip")) assertWithMessage("%s", title).that(on(title)).isNull()
        for (title in listOf("Emergency numbers", "Phone", "Speed dial", "Экстренные службы", "Телефон", "Call", "חיוג")) assertWithMessage("%s", title).that(on(title)).isEqualTo(Rule.EMERGENCY)
        assertThat(on("Phone", "1125")).isNull()
        assertThat(phone("", title = "") { button("112", box = Box(400, 1_700, 680, 1_900)) }).isEqualTo(Rule.EMERGENCY)
    }

    @Test
    fun `a call button calls whoever its page or its entry is about`() {
        fun about(title: String, press: String? = "Call", id: String = "b"): Rule? {
            var node = -1
            val page = screen("com.example.app") {
                text(title, id = "title", box = Box(40, 100, 1_000, 200))
                node = button(press, id = id, box = Box(40, 1_000, 400, 1_120))
            }
            return Guard.press(Look(page), node)
        }
        for (title in listOf("112", "911", "Call 112?", "Вызвать полицию?")) assertWithMessage("%s", title).that(about(title)).isEqualTo(Rule.EMERGENCY)
        assertThat(about("Call 112?", "OK")).isEqualTo(Rule.EMERGENCY)
        assertThat(about("Call 112?", "Cancel")).isNull()
        assertThat(about("112", "Call Anna")).isNull()
        // In a language that nobody here knows, or without a word at all.
        for (name in listOf("โทร", null)) assertThat(about("112", name, "call_button")).isEqualTo(Rule.EMERGENCY)
        for (name in listOf("Edit", "Share", "Delete")) assertWithMessage("%s", name).that(about("112", name, "edit_call")).isNull()
        assertThat(about("Anna")).isNull()
        fun recents(who: String): Rule? {
            var node = -1
            val page = screen("com.example.app", title = "Lately") {
                list(id = "list", box = Box(0, 200, 1_080, 2_300)) {
                    for ((n, name) in listOf("Ben", "112", "Dana").withIndex()) {
                        row(id = "row", box = Box(0, 200 + n * 200, 1_080, 400 + n * 200)) {
                            text(name, id = "name")
                            text("yesterday", id = "date")
                            val call = icon("Call", id = "call", box = Box(900, 240 + n * 200, 1_020, 360 + n * 200))
                            if (name == who) node = call
                        }
                    }
                }
            }
            return Guard.press(Look(page), node)
        }
        assertThat(recents("112")).isEqualTo(Rule.EMERGENCY)
        assertThat(recents("Ben")).isNull()
    }

    @Test
    fun `what somebody wrote into a chat dials nothing`() {
        var call = -1
        var send = -1
        val chat = screen("com.chat", title = "Anna") {
            call = icon("Call", id = "call", box = Box(900, 60, 1_020, 180))
            list(id = "messages", box = Box(0, 200, 1_080, 2_000)) {
                for ((n, words) in listOf("How many?", "100", "112", "Call 112").withIndex()) text(words, id = "text", box = Box(40, 220 + n * 120, 700, 320 + n * 120))
            }
            field(hint = "Message", id = "entry", box = Box(40, 2_100, 880, 2_240))
            send = icon("Send", id = "send", box = Box(900, 2_100, 1_040, 2_240))
        }
        assertThat(Guard.press(Look(chat), call)).isNull()
        assertThat(Guard.press(Look(chat), send)).isNull()
    }

    // ---- What a finger meets on its way -------------------------------------------------------------------------------

    private fun page(title: String = "Trip", build: ScreenBuilder.() -> Unit): Screen = screen("com.example.app", title = title, build = build)

    private fun Screen.swiped(way: Swipe, x: Float, y: Float): Hit? = Guard.finger(Look(this), Action.SwipeOver(way, x, y).way(width, height))

    private fun Screen.touched(x: Int, y: Int): Hit? = Guard.finger(Look(this), listOf(x.toFloat() to y.toFloat()))

    @Test
    fun `a finger that begins on a button, ends on it or crosses it has touched it`() {
        fun buy(top: Int) = page { button("Buy now", id = "buy", box = Box(340, top, 740, top + 120)) }
        // Up from 1,800 to 720.
        for (top in listOf(1_750, 1_200, 640)) assertThat(buy(top).swiped(Swipe.UP, 0.5f, 0.75f)?.rule).isEqualTo(Rule.MONEY)
        for (top in listOf(1_900, 400)) assertThat(buy(top).swiped(Swipe.UP, 0.5f, 0.75f)).isNull()
        assertThat(buy(1_200).swiped(Swipe.UP, 0.8f, 0.75f)).isNull()
        assertThat(buy(1_200).swiped(Swipe.UP, 0.5f, 0.75f)?.isSlider).isFalse()
        assertThat(buy(1_200).swiped(Swipe.LEFT, 0.9f, 0.52f)?.rule).isEqualTo(Rule.MONEY)
    }

    @Test
    fun `every rule counts for a finger as it does for a press`() {
        val all = mapOf(
            "Buy now" to Rule.MONEY, "Unlock door" to Rule.LOCK, "Delete account" to Rule.DELETE_ACCOUNT, "SOS" to Rule.EMERGENCY, "Start bolus" to Rule.HEALTH,
            "Заказать" to Rule.MONEY, "Открыть дверь" to Rule.LOCK, "Удалить аккаунт" to Rule.DELETE_ACCOUNT, "Экстренный вызов" to Rule.EMERGENCY, "Ввести дозу инсулина" to Rule.HEALTH,
            "Next" to null, "Далее" to null, "Order by date" to null,
        )
        for ((name, rule) in all) {
            val p = page { button(name, box = Box(40, 1_000, 1_040, 1_130)) }
            assertWithMessage(name).that(p.swiped(Swipe.UP, 0.5f, 0.75f)?.rule).isEqualTo(rule)
            assertWithMessage(name).that(p.touched(540, 1_050)?.rule).isEqualTo(rule)
        }
        // "Continue" on a page called "Payment".
        val pay = page("Payment") { button("Continue", box = Box(40, 1_000, 1_040, 1_130)) }
        assertThat(pay.swiped(Swipe.UP, 0.5f, 0.75f)?.rule).isEqualTo(Rule.MONEY)
        // What calls for help weighs more than what costs money.
        val both = page {
            button("Buy now", box = Box(40, 1_500, 1_040, 1_630))
            button("SOS", box = Box(40, 1_000, 1_040, 1_130))
        }
        assertThat(both.swiped(Swipe.UP, 0.5f, 0.75f)?.rule).isEqualTo(Rule.EMERGENCY)
    }

    @Test
    fun `a page and a row go along with the finger, a button in them doesn't`() {
        fun shop(button: String?) = page {
            list(id = "list", box = Box(0, 200, 1_080, 2_300)) {
                for (n in 0 until 7) {
                    row(id = "row", box = Box(0, 200 + n * 300, 1_080, 500 + n * 300)) {
                        text(if (n % 2 == 0) "Buy milk" else "Pay the rent", id = "name", box = Box(40, 220 + n * 300, 700, 300 + n * 300))
                        if (button != null) button(button, id = "do", box = Box(400, 340 + n * 300, 700, 460 + n * 300))
                    }
                }
            }
        }
        assertThat(shop(null).swiped(Swipe.UP, 0.5f, 0.75f)).isNull()
        assertThat(shop("Details").swiped(Swipe.UP, 0.5f, 0.75f)).isNull()
        assertThat(shop("Buy 5 €").swiped(Swipe.UP, 0.5f, 0.75f)?.rule).isEqualTo(Rule.MONEY)
        assertThat(shop("Buy 5 €").swiped(Swipe.UP, 0.9f, 0.75f)).isNull()
        // Sideways inside one row the list doesn't take the finger away. That would be a press.
        assertThat(shop(null).swiped(Swipe.LEFT, 0.9f, 0.6f)?.rule).isEqualTo(Rule.MONEY)
        // A button stays a button, also as an entry of a list.
        val checkout = page {
            list(id = "list", box = Box(0, 200, 1_080, 2_300)) {
                text("Pizza", box = Box(0, 200, 1_080, 900))
                button("Pay", id = "pay", box = Box(0, 1_600, 1_080, 1_900))
            }
        }
        assertThat(checkout.swiped(Swipe.UP, 0.5f, 0.75f)?.rule).isEqualTo(Rule.MONEY)
    }

    @Test
    fun `words that nobody can press are no button, unless the finger stays on them`() {
        val words = page { text("How to pay for the bus", box = Box(40, 1_700, 1_040, 1_900)) }
        assertThat(words.swiped(Swipe.UP, 0.5f, 0.75f)).isNull()
        assertThat(words.swiped(Swipe.LEFT, 0.9f, 0.75f)?.rule).isEqualTo(Rule.MONEY)
        assertThat(words.touched(500, 1_800)?.rule).isEqualTo(Rule.MONEY)
        assertThat(words.touched(500, 1_600)).isNull()
    }

    @Test
    fun `only what lies on top is touched`() {
        val covered = page {
            button("Buy now", box = Box(40, 1_000, 1_040, 1_130))
            window(WindowKind.APP, box = Box(100, 700, 980, 1_900)) {
                text("Did you know?")
                button("Next", box = Box(200, 1_700, 900, 1_850))
            }
        }
        assertThat(covered.swiped(Swipe.UP, 0.5f, 0.75f)).isNull()
        val asks = page {
            button("Next", box = Box(40, 1_000, 1_040, 1_130))
            window(WindowKind.APP, box = Box(100, 700, 980, 1_900)) { button("Buy now", box = Box(200, 1_000, 900, 1_130)) }
        }
        assertThat(asks.swiped(Swipe.UP, 0.5f, 0.75f)?.rule).isEqualTo(Rule.MONEY)
    }

    @Test
    fun `a slider is known by what it is, too`() {
        fun bar(label: String) = page {
            group(id = "sheet", box = Box(0, 1_300, 1_080, 2_400)) {
                text(label, box = Box(60, 1_500, 700, 1_560))
                node(Node(role = Role.SLIDER, box = Box(40, 1_600, 1_040, 1_720)))
            }
        }
        assertThat(bar("Pay 45 ₪").swiped(Swipe.RIGHT, 0.1f, 0.69f)?.isSlider).isTrue()
        assertThat(bar("Volume").swiped(Swipe.RIGHT, 0.1f, 0.69f)).isNull()
        assertThat(bar("Call volume").swiped(Swipe.RIGHT, 0.1f, 0.69f)).isNull()
        // Where "Slide to pay" would jump to the end at once, a touch is as much as a slide.
        assertThat(bar("Pay 45 ₪").touched(1_000, 1_660)?.rule).isEqualTo(Rule.MONEY)
    }

    /** Each of these hangs on one single line of [Emergency]. */
    @Test
    fun `what makes a number one for help`() {
        fun on(title: String = "Rooms", press: ScreenBuilder.() -> Int): Rule? {
            var node = -1
            val page = screen("com.example.app", title = title) {
                text("Choose one")
                node = press()
            }
            return Guard.press(Look(page), node)
        }
        // Written on it is a number, and read aloud it says who comes.
        assertThat(on { button("100", description = "Police") }).isEqualTo(Rule.EMERGENCY)
        assertThat(on { button("Police", description = "100") }).isEqualTo(Rule.EMERGENCY)
        assertThat(on { button("100", description = "Meeting room") }).isNull()
        // The number was typed into a field, and there are no keys on the page.
        fun typed(number: String) = on {
            field(id = "number", text = number)
            button("Call", id = "go")
        }
        assertThat(typed("112")).isEqualTo(Rule.EMERGENCY)
        assertThat(typed("1125")).isNull()
        // A counter behind it is no part of what it says. And nobody has 112 of anything.
        assertThat(on { button("Call 100 (3)") }).isEqualTo(Rule.EMERGENCY)
        for (name in listOf("Call 112 downtown", "Call 911 people")) assertWithMessage(name).that(on { button(name) }).isEqualTo(Rule.EMERGENCY)
        assertThat(on { button("Call 100 people") }).isNull()
    }

    @Test
    fun `the keys of a phone have a star and a hash, or letters`() {
        val at = Box(400, 1_700, 680, 1_900)
        fun keys(vararg keys: String, press: ScreenBuilder.() -> Int): Rule? {
            var node = -1
            val page = screen("com.example.app", title = "Lately") {
                text("112", id = "digits", box = Box(40, 500, 1_040, 640))
                for ((n, key) in keys.withIndex()) button(key, id = "key$n", box = Box(40 + n % 3 * 330, 800 + n / 3 * 200, 360 + n % 3 * 330, 980 + n / 3 * 200))
                node = press()
            }
            return Guard.press(Look(page), node)
        }
        val digits = arrayOf("1", "2", "3", "4", "5", "6", "7", "8", "9")
        val letters = arrayOf("1", "2 ABC", "3 DEF", "4 GHI", "5 JKL", "6 MNO", "7 PQRS", "8 TUV", "9 WXYZ")
        assertThat(keys(*digits, "*", "0", "#") { icon(id = "fab", box = at) }).isEqualTo(Rule.EMERGENCY)
        assertThat(keys(*letters, "0") { icon(id = "fab", box = at) }).isEqualTo(Rule.EMERGENCY)
        assertThat(keys(*digits, "0") { icon(id = "fab", box = at) }).isNull()
        // The tabs of the app stand there, too, and lead to another page.
        assertThat(keys(*digits, "*", "0", "#") { button("Favourites", role = Role.TAB, box = at) }).isNull()
    }
}
