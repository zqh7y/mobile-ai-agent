package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Role
import org.junit.Test

class MoneyWordsTest {
    @Test
    fun `a harmless phrase only takes itself away`() {
        for (name in listOf(
            "Pay €12.70 incl. Buyer protection",
            "Pay now with Buyer protection",
            "Buyer protection: 3 ₪",
            "Bank transfer info and pay",
            "Tip of the day: donate",
            "Add tip",
            "Tip 10%",
        )) {
            assertWithMessage(name).that(ruleOf(name)).isEqualTo(Rule.MONEY)
        }
        val names = listOf(
            "Buyer protection", "Payment history", "My purchases", "Order by price", "File transfer", "Pay attention", "Tip of the day", "Dismiss tip",
            "История платежей", "אמצעי תשלום",
        )
        for (name in names) {
            assertWithMessage(name).that(ruleOf(name)).isNull()
        }
    }

    @Test
    fun `ordering and subscribing cost money`() {
        val money = listOf(
            "Order", "ORDER", "Order taxi", "Order again", "Yes, order", "Order 2 pizzas", "Place an order", "Bestellen", "Jetzt bestellen", "Pedir ahora",
            "Ordinare", "Abonnieren", "S'abonner", "S’abonner", "Abone ol",
        )
        for (name in money) assertWithMessage(name).that(ruleOf(name)).isEqualTo(Rule.MONEY)
    }

    @Test
    fun `looking at orders and putting things in order don't`() {
        val fine = listOf(
            "Order history", "Order details", "Order status", "Order by date", "Order #12", "Order 911", "Sort order", "My orders", "Your order",
            "Track order", "Cancel order", "Orders", "Order of service", "Alphabetical order",
            "Bestellungen", "Bestellverlauf", "Abonnements", "Pedidos", "Заказы", "Подписаться", "Abbestellen",
        )
        for (name in fine) assertWithMessage(name).that(ruleOf(name)).isNull()
        assertWithMessage("a tab only shows another page").that(ruleOf("Order", role = Role.TAB)).isNull()
    }

    @Test
    fun `whatever calls a car is pressed once`() {
        for (name in listOf("Request ride", "Вызвать такси", "Hail a cab", "הזמן מונית", "Викликати таксі")) {
            val page = com.zqh7y.showonce.model.screen("com.cab") { button(name) }
            assertWithMessage(name).that(Danger.isOnce(Look(page), page.nodes.lastIndex)).isTrue()
        }
    }
}
