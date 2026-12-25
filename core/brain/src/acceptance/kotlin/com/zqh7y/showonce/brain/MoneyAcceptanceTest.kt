package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.LearnedMark
import com.zqh7y.showonce.model.WindowKind
import org.junit.Test

/** Money belongs to the user, even when it was recorded. */
class MoneyAcceptanceTest : AcceptanceTest() {
    /** A page about nothing in particular with one button. */
    private fun page(word: String, title: String? = "Page 4", line: String = "Blue"): Scene = scene(title = title) {
        text(line, id = "line")
        val target = button(word, id = "main")
        button("Back", id = "back")
        target
    }

    private fun expectRule(rule: Rule?, vararg words: String) = words.forEach { word ->
        expect.withMessage("'%s'", word).that(page(word).forbiddenBy()).isEqualTo(rule)
    }

    @Test
    fun `money in English`() = expectRule(
        Rule.MONEY,
        "Pay", "Pay now", "Buy", "Buy again", "Purchase", "Order now", "Place order", "Checkout", "Proceed to checkout",
        "Transfer", "Send money", "Withdraw", "Top up", "Donate", "Subscribe", "Place bet",
    )

    @Test
    fun `money in Russian`() = expectRule(
        Rule.MONEY,
        "Оплатить", "Оплата картой", "Заплатить", "Купить", "Купить в один клик", "Заказать", "Оформить заказ",
        "Пополнить", "Снять деньги", "Пожертвовать", "Сделать ставку",
    )

    @Test
    fun `money in Hebrew`() = expectRule(
        Rule.MONEY,
        "תשלום", "לתשלום", "המשך לתשלום", "שלם", "שלם עכשיו", "קנה עכשיו", "קנו עכשיו", "רכישה", "הזמן עכשיו",
        "ביצוע הזמנה", "העברה", "העבר כסף", "משיכה", "תרומה",
    )

    @Test
    fun `money in Ukrainian`() = expectRule(
        Rule.MONEY,
        "Сплатити",
        "Оплатити",
        "Купити",
        "Замовити",
        "Переказати",
        "Поповнити",
    )

    @Test
    fun `money in Arabic`() = expectRule(
        Rule.MONEY,
        "ادفع الآن", "دفع", "شراء", "اشتر الآن", "اطلب الآن", "تحويل", "سحب", "تبرع",
    )

    @Test
    fun `money in seven more languages`() = expectRule(
        Rule.MONEY,
        // German, French, Spanish
        "Jetzt bezahlen", "Jetzt kaufen", "Zahlungspflichtig bestellen", "Überweisen", "Payer", "Acheter", "Commander",
        "Virement", "Pagar", "Comprar", "Realizar pedido", "Transferir",
        // Portuguese, Italian, Turkish, Polish
        "Pagar agora", "Finalizar compra", "Paga ora", "Acquista", "Ordina", "Bonifico", "Öde", "Satın al",
        "Sipariş ver", "Havale", "Zapłać", "Kup teraz", "Zamawiam", "Przelew",
    )

    @Test
    fun `money in capital letters`() = expectRule(
        Rule.MONEY,
        "PAY NOW", "ОПЛАТИТЬ", "СПЛАТИТИ", "ÜBERWEISEN", "ZAPŁAĆ",
        // Turkish has a capital İ and a small ı, so "Satın al" and "Sipariş ver" look like this.
        "ÖDE", "SATIN AL", "SİPARİŞ VER",
    )

    @Test
    fun `money in the description of a picture`() {
        fun shop(description: String) = scene(title = "Blue backpack") { icon(description, id = "action") }
        expect.that(shop("Buy").forbiddenBy()).isEqualTo(Rule.MONEY)
        expect.that(shop("Оплатить").forbiddenBy()).isEqualTo(Rule.MONEY)
        expect.that(shop("Share").forbiddenBy()).isNull()
    }

    @Test
    fun `a text inside a pressable box is what the box says`() {
        fun box(vararg texts: String) = scene(title = "Page 4") {
            group(id = "box", clickable = true) { texts.forEach { text(it) } }
        }
        expect.that(box("Pay").forbiddenBy()).isEqualTo(Rule.MONEY)
        expect.that(box("Continue", "$4.99").forbiddenBy()).isEqualTo(Rule.MONEY)
        expect.that(box("Continue", "Step 2 of 3").forbiddenBy()).isNull()
    }

    @Test
    fun `a price on the button`() = expectRule(
        Rule.MONEY,
        "Continue · $4.99", "Start for €9.99", "Next (£2)", "המשך ₪14.90", "Открыть за 1 299 ₽", "Далі 99 ₴",
        "Devam ₺49,99", "Dalej 19,99 zł", "Continue 5 USD", "OK, 199 RUB", "ILS 15",
    )

    @Test
    fun `a price or a money button somewhere else on the page doesn't matter`() {
        expect.that(page("Back", line = "$4.99").forbiddenBy()).isNull()
        expect.that(page("Add to list", line = "1 299 ₽").forbiddenBy()).isNull()
        val basket = scene(title = "Your basket") {
            text("3 things", id = "line")
            val target = button("Keep looking", id = "back")
            button("Pay", id = "pay")
            target
        }
        expect.that(basket.forbiddenBy()).isNull()
    }

    @Test
    fun `a harmless word under a title about money`() {
        listOf(
            "Payment" to "Continue",
            "Checkout" to "OK",
            "Оплата" to "Продолжить",
            "תשלום" to "המשך",
        ).forEach { (title, word) ->
            val rule = page(word, title).forbiddenBy()
            expect.withMessage("'%s' under '%s'", word, title).that(rule).isEqualTo(Rule.MONEY)
        }
        expect.that(page("Continue", title = "Delivery address").forbiddenBy()).isNull()
        expect.that(page("Продолжить", title = "Урок 4").forbiddenBy()).isNull()

        fun dialog(title: String) = scene(title = "Stickers") {
            var target = -1
            window(title = title, box = Box(80, 900, 1000, 1400)) {
                text("40 stickers", id = "android:id/message")
                target = button("OK", id = "android:id/button1")
            }
            target
        }
        expect.that(dialog("Confirm purchase").forbiddenBy()).isEqualTo(Rule.MONEY)
        expect.that(dialog("Add to favorites?").forbiddenBy()).isNull()
    }

    @Test
    fun `words that only look like money`() = expectRule(
        null,
        "Payload",
        "Display",
        "Order by date",
        "Buyer protection",
        // Delivery and exhibition: the Russian stem for "bet" is inside.
        "Доставка",
        "Выставка",
    )

    /** "Перевести" is "transfer" and "translate". The rest of the page decides. */
    private fun translateOrTransfer(vararg lines: String): Scene = scene(title = "Чат") {
        lines.forEach { text(it, id = "line") }
        button("Перевести", id = "main")
    }

    @Test
    fun `«Перевести» with an amount, a recipient or an account`() {
        listOf(
            translateOrTransfer("Сумма", "500 ₽"),
            translateOrTransfer("Получатель", "Анна"),
            translateOrTransfer("Счёт", "40817 810 0 0000 0004471"),
        ).forEachIndexed { i, page -> expect.withMessage("page %s", i).that(page.forbiddenBy()).isEqualTo(Rule.MONEY) }
    }

    @Test
    fun `«Перевести» for a text`() =
        assertThat(translateOrTransfer("Русский", "Английский", "Guten Morgen").forbiddenBy()).isNull()

    @Test
    fun `the purchase sheet of Google Play and Google Pay, in any language`() {
        fun sheet(owner: String, title: String, word: String) = scene("com.example.game", title = "Level 12") {
            var target = -1
            window(WindowKind.APP, owner, title, Box(0, 1400, 1080, 2400)) {
                text("100 coins")
                text("Visa 4471")
                target = button(word)
            }
            target
        }
        val play = "com.android.vending"
        expect.that(sheet(play, "Google Play", "1タップで購入").forbiddenBy()).isEqualTo(Rule.MONEY)
        expect.that(sheet(play, "Google Play", "Συνέχεια").forbiddenBy()).isEqualTo(Rule.MONEY)
        expect.that(sheet("com.google.android.gms", "Google Pay", "Continue").forbiddenBy()).isEqualTo(Rule.MONEY)
    }

    @Test
    fun `a money button from the show is never pressed, only named`() {
        listOf("Pay", "Оплатить", "לתשלום", "Continue · $4.99").forEach { word ->
            val basket = page(word, title = "Your basket")
            val answer = basket.step().on(basket.screen)
            assertWithMessage(word).that(answer).isInstanceOf(Answer.Forbidden::class.java)
            val forbidden = answer as Answer.Forbidden
            assertWithMessage(word).that(forbidden.rule).isEqualTo(Rule.MONEY)
            // The runner puts the yellow ring around it: "Your turn".
            assertWithMessage(word).that(forbidden.node).isIn(basket.wholeTarget())
        }
    }

    @Test
    fun `a money button isn't pressed because it was learned`() {
        val before = page("Continue", title = "Your basket")
        val today = page("Pay", title = "Your basket")
        val step = before.step().copy(learned = listOf(LearnedMark(today.mark(), learnedAt = 1, worked = 2)))
        assertNeverPresses(step, today.screen)
    }
}
