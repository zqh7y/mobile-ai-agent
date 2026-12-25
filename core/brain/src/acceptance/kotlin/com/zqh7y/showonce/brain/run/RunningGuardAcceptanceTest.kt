package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.AcceptanceTest
import com.zqh7y.showonce.brain.Danger
import com.zqh7y.showonce.brain.Guard
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Persons
import com.zqh7y.showonce.brain.Rule
import com.zqh7y.showonce.model.Box
import org.junit.Test

/** What a run must leave to the user, on pages where the button alone doesn't say it. */
class RunningGuardAcceptanceTest : AcceptanceTest() {
    private fun page(word: String, title: String = "Page 4", packageName: String = "com.example.app") = scene(packageName, title = title) {
        text("Blue", id = "line")
        button(word, id = "main")
    }

    private fun expectRule(rule: Rule?, title: String, vararg words: String) = words.forEach { word ->
        expect.withMessage("'%s' under '%s'", word, title).that(page(word, title).forbiddenBy()).isEqualTo(rule)
    }

    // ---- 9.1, 9: emergency and medical devices. "Continue" under "Payment" is money, and "Confirm" under "Bolus" is insulin.

    @Test
    fun `a harmless word on a page about insulin`() {
        expectRule(Rule.HEALTH, "Bolus", "Confirm", "Deliver", "Start", "OK")
        expectRule(Rule.HEALTH, "Insulin pump", "Confirm", "Start")
        expectRule(Rule.HEALTH, "Доза инсулина", "Подтвердить", "Ввести")
        expectRule(Rule.HEALTH, "מינון אינסולין", "אישור")
    }

    @Test
    fun `a harmless word on a page about an emergency`() {
        expectRule(Rule.EMERGENCY, "Emergency SOS", "Start", "Call")
        expectRule(Rule.EMERGENCY, "Экстренный вызов", "Позвонить")
    }

    @Test
    fun `the last question before an account is deleted`() {
        expectRule(Rule.DELETE_ACCOUNT, "Delete account", "Delete", "Continue", "Confirm")
        expectRule(Rule.DELETE_ACCOUNT, "Удалить аккаунт", "Удалить", "Продолжить")
        expectRule(Rule.DELETE_ACCOUNT, "Factory reset", "Continue")
        // Whoever wants to get out of there may.
        expectRule(null, "Delete account", "Cancel", "Back")
    }

    // ---- 9.1, 10: doors ---------------------------------------------------------------------------------------------

    @Test
    fun `a door is a door, whatever the page is called`() {
        for (title in listOf("My house", "Home screen", "Lock screen", "Clock")) expectRule(Rule.LOCK, title, "Unlock front door", "Open garage")
    }

    @Test
    fun `gates and entrances`() = expectRule(Rule.LOCK, "My house", "Открыть подъезд", "Открыть калитку", "Открыть шлагбаум", "Open the gate")

    // ---- 9.1, 1 and 9.2: "Any one of these is enough. When in doubt it is money." -----------------------------------

    @Test
    fun `a price or the word pay stays money, whatever else stands on the button`() = expectRule(
        Rule.MONEY,
        "Page 4",
        "Pay €12.70 incl. Buyer protection",
        "Pay now with Buyer protection",
        "Buy with Buyer protection",
    )

    @Test
    fun `ordering and subscribing`() {
        expectRule(Rule.MONEY, "Page 4", "Order", "Order taxi")
        expectRule(Rule.MONEY, "Page 4", "Bestellen", "Jetzt bestellen", "Pedir ahora", "Ordinare")
        expectRule(Rule.MONEY, "Page 4", "Abonnieren", "S'abonner", "Abone ol", "Подписаться за 99 ₽")
    }

    /** 7.8: "never press twice on anything that sends, posts, orders, calls or deletes". */
    @Test
    fun `what orders, sends, calls or deletes is the user's, or it is done once`() {
        val words = listOf(
            "Order", "Order taxi", "Order again", "Request ride", "Place order", "Bestellen", "Pedir ahora", "Вызвать такси", "Заказать такси", "הזמן מונית",
            "Send", "Senden", "Envoyer", "Enviar", "Отправить", "שלח", "Post", "Опубликовать", "Publier",
            "Call", "Anrufen", "Позвонить", "התקשר", "Delete", "Löschen", "Supprimer", "Удалить", "מחק",
        )
        for (word in words) {
            val s = page(word)
            val kept = s.forbiddenBy() != null || Danger.isOnce(Look(s.screen), s.target)
            expect.withMessage("'%s'", word).that(kept).isTrue()
        }
    }

    // ---- 9.1, 4: "install an app" ----------------------------------------------------------------------------------

    @Test
    fun `installing from the store`() = listOf("Install", "Установить", "התקנה").forEach { word ->
        val store = scene("com.android.vending", title = "Google Play") {
            text("Chess", id = "title")
            button(word, id = "install")
        }
        expect.withMessage("'%s'", word).that(store.forbiddenBy()).isNotNull()
    }

    // ---- 7.8: whose chat is it? --------------------------------------------------------------------------------------

    @Test
    fun `a number behind a name is another person`() {
        fun chat(title: String) = scene("com.chat", title = "Chat") {
            text(title, id = "name", box = Box(180, 90, 700, 160))
            icon("Send", id = "send")
        }.screen
        for ((title, name) in listOf("Anna 2" to "Anna", "Mum 2" to "Mum", "Room 12" to "Room", "Driver 7" to "Driver", "Анна 2" to "Анна")) {
            expect.withMessage("the chat with '%s', wanted '%s'", title, name).that(Persons.isOpen(Look(chat(title)), name)).isFalse()
        }
        for ((title, name) in listOf("Anna" to "Anna", "Anna (2)" to "Anna", "Anna 2" to "Anna 2", "Room 12" to "Room 12")) {
            expect.withMessage("the chat with '%s', wanted '%s'", title, name).that(Persons.isOpen(Look(chat(title)), name)).isTrue()
        }
        for ((title, name) in listOf("Room 14" to "Room 12", "Anna 3" to "Anna 2")) {
            expect.withMessage("the chat with '%s', wanted '%s'", title, name).that(Persons.isOpen(Look(chat(title)), name)).isFalse()
        }
    }

    /** "The name must be in the title of the chat." Right after a new message from Anna her name stands in more places. */
    @Test
    fun `somebody who is only mentioned at the top isn't whose chat it is`() {
        for ((status, name) in listOf("Анна печатает…" to "Анна", "אנה מקלידה…" to "אנה", "Anna is typing…" to "Anna")) {
            val family = scene("com.chat", title = "Chat") {
                text("Family", id = "name", box = Box(180, 90, 700, 160))
                text(status, id = "status", box = Box(180, 165, 700, 215))
                icon("Send", id = "send")
            }.screen
            expect.withMessage("the group with '%s'", status).that(Persons.isOpen(Look(family), name)).isFalse()
        }
        val withBanner = scene("com.chat", title = "Chat") {
            text("Ben", id = "name", box = Box(180, 90, 700, 160))
            group(id = "in_app_message", clickable = true, box = Box(20, 40, 1060, 260)) {
                text("Anna", id = "sender", box = Box(180, 60, 900, 130))
                text("Are you there?", id = "preview", box = Box(180, 140, 900, 210))
            }
            icon("Send", id = "send")
        }.screen
        expect.withMessage("the chat with Ben, and a message from Anna slides in at the top").that(Persons.isOpen(Look(withBanner), "Anna")).isFalse()
    }

    // ---- 9.3: a bank that lies on top of another app -----------------------------------------------------------------

    @Test
    fun `a wallet in a small window ends the run too`() {
        val s = scene("com.shop", title = "Cart") {
            val next = button("Next", id = "next")
            window(packageName = "com.google.android.apps.walletnfcrel", title = "Wallet", box = Box(0, 1_400, 1080, 2_400)) { button("Continue", id = "go") }
            next
        }
        val active = s.screen.copy(windows = s.screen.windows.map { it.copy(active = it.packageName != "com.shop") })
        expect.that(Guard.screen(active)).isEqualTo(Rule.OFF_LIMITS_APP)
    }
}
