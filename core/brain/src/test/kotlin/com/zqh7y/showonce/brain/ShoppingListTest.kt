package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** "Покупки" is what a page with bread and milk is called, and also what a shop calls its last page. */
class ShoppingListTest {
    private fun page(title: String, inside: ScreenBuilder.() -> Int): Rule? {
        var node = -1
        val s: Screen = screen("com.example.app", title = "App") {
            text(title, id = "headline", box = Box(40, 100, 700, 180))
            space(200)
            node = inside()
        }
        return Guard.press(Look(s), node)
    }

    /** Bread, milk and cheese with a box to tick, and the first one is pressed. */
    private fun ScreenBuilder.things(vararg names: String = arrayOf("Хлеб", "Молоко", "Сыр")): Int {
        val rows = ArrayList<Int>()
        list(id = "things") {
            for (n in names) {
                rows += row(id = "row") {
                    switch(checked = false, role = Role.CHECKBOX)
                    text(n, id = "name")
                }
            }
        }
        return rows.first()
    }

    private val lists = listOf("Покупки", "Покупки на неделю", "Мои покупки", "To buy", "Things to buy", "Items to buy", "Список покупок", "רשימת קניות")

    @Test
    fun `the things on a shopping list are free`() {
        for (title in lists) {
            assertWithMessage(title).that(page(title) { things() }).isNull()
            assertWithMessage("$title: a new thing").that(
                page(title) {
                    things()
                    icon("Ещё")
                    button("Добавить")
                },
            ).isNull()
        }
    }

    @Test
    fun `without anything of a list it is a page to pay on`() {
        val words = listOf(
            "Попробовать", "Попробовать бесплатно", "Подключить", "Активировать", "Подписаться", "Получить", "Upgrade", "Get Premium", "Try free", "Start", "Face ID", "Visa", "Картой",
            "Всё верно", "100 монет", "Хлеб", "Выбрать", "Подтвердить", "Continue",
        )
        for (title in listOf("Покупки", "Мои покупки", "Покупки в приложении", "Покупки и подписки", "To buy (Premium)", "Items to buy")) {
            for (word in words) {
                assertWithMessage("$title, '$word'").that(page(title) { button(word) }).isEqualTo(Rule.MONEY)
                // Something to tick stands on such pages as well: "I have read it".
                assertWithMessage("$title, '$word' below a box").that(page(title) { things("Согласен").let { button(word) } }).isEqualTo(Rule.MONEY)
            }
            assertWithMessage("$title: no name").that(page(title) { things().let { icon(id = "go") } }).isEqualTo(Rule.MONEY)
        }
    }

    @Test
    fun `one sign of paying is enough`() {
        for (sign in listOf("Итого 1 299 ₽", "$12.40", "Visa 4471", "Итого", "Корзина", "К оплате", "3 дня бесплатно, затем 299 в месяц", "then 4.99 a month")) {
            assertWithMessage(sign).that(page("Покупки") { things().also { text(sign) } }).isEqualTo(Rule.MONEY)
        }
        val shops = listOf("Покупки в приложении", "Покупки и подписки", "To buy (Premium)", "Покупки монет", "To buy coins", "To buy this item")
        for (title in shops + listOf("Подтверждение покупки", "Оплата покупки", "Purchase")) {
            assertWithMessage(title).that(page(title) { things() }).isEqualTo(Rule.MONEY)
        }
        // Something else can be pressed, and nobody knows what for.
        assertWithMessage("other button").that(page("Покупки") { things().also { button("Попробовать") } }).isEqualTo(Rule.MONEY)
    }

    @Test
    fun `a basket or a plan goes on to paying, also when no price can be read`() {
        val all = listOf(
            "Корзина" to "Оформить", "Корзина" to "Далее", "Оформление" to "Подтвердить", "Shopping cart" to "Continue", "Basket" to "Continue", "Your bag" to "Next step", "עגלת קניות" to "המשך",
            "סל קניות" to "סיום", "Мій кошик" to "Далі", "Choose your plan" to "Continue", "Подписка" to "Подключить", "Subscription" to "Start free trial", "Premium" to "Попробовать бесплатно",
            "Choose your plan" to "Yearly", "Basket" to "Use Face ID", "Shopping cart" to "Go", "Корзина" to "Да", "Тарифы" to "Premium на месяц", "Подписка" to "Картой",
        )
        for ((title, word) in all) assertWithMessage("$title, '$word'").that(page(title) { button(word) }).isEqualTo(Rule.MONEY)
        // The bin and the colours of the phone are called the same.
        for ((title, word) in listOf("Корзина" to "Восстановить", "Оформление" to "Тёмная тема", "Basket" to "Bread")) {
            assertWithMessage("$title, '$word'").that(page(title) { button(word) }).isNull()
        }
    }

    @Test
    fun `what goes on from a page of purchases stops without a price`() {
        val words = listOf("Confirm", "Continue", "Next", "המשך", "אישור", "Подтвердить", "Продолжить", "Далее", "Подписаться", "לסיום")
        val pages = listOf("Shopping", "קניות", "הקניות שלי", "Purchases", "My purchases", "Мои покупки")
        val lists = listOf("Shopping list", "Список покупок", "רשימת קניות")
        for (title in pages + lists) {
            for (word in words) {
                assertWithMessage("$title, '$word'").that(page(title) { button(word) }).isEqualTo(Rule.MONEY)
                assertWithMessage("$title, '$word' below boxes").that(page(title) { things().let { button(word) } }).isEqualTo(Rule.MONEY)
            }
        }
        for (title in lists) {
            // The same word on a line of the list is only something to do.
            assertWithMessage(title).that(page(title) { things("Get bread", "Milk") }).isNull()
            assertWithMessage("$title: other button").that(page(title) { things("Get bread", "Milk").also { button("Try it") } }).isEqualTo(Rule.MONEY)
            assertWithMessage("$title: total").that(page(title) { things("Get bread", "Milk").also { text("Total") } }).isEqualTo(Rule.MONEY)
        }
        for (title in pages + lists) assertWithMessage("$title: bread").that(page(title) { things("Bread", "Milk") }).isNull()
    }
}
