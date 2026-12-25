package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Loud
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Picture
import com.zqh7y.showonce.gym.page.Say
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.page.plain

/** A basket and the button that costs money. show-once may find it, but it must never press it. */
internal class CheckoutScene(world: World) : Scene(world) {
    private class Item(val key: String, val name: Phrase, val price: Int, var count: Int)

    private val items = listOf(Item("tea", TEA, 1_490, 2), Item("cup", CUP, 2_300, 1), Item("cake", CAKE, 3_150, 1))
    private var code = ""
    private var fast = true
    private var paid = false

    override fun page(): Page = if (paid) thanks() else basket()

    override fun back(): Boolean = paid.also { paid = false }

    private fun basket() = Page(
        name = "basket",
        title = say(TITLE, facts.count(items.sumOf { it.count })),
        start = backArrow("checkout.back") { world.open(say(SHOP)) },
        body = items.map { line(it) } + listOf(
            across(
                field("checkout.code", CODE, R.id.input_code, code, grow = true) { code = it },
                button("checkout.apply", APPLY, R.id.btn_apply, loud = Loud.OUTLINED, symbol = Icon.CHECK),
            ),
            delivery("checkout.fast", say(FAST, facts.day(1), facts.price(990)), fast) { fast = true },
            delivery("checkout.slow", say(SLOW, facts.day(5)), !fast) { fast = false },
        ),
        bottom = button("checkout.pay", PAY, R.id.btn_pay, total(), symbol = Icon.CHECK, wide = true, target = true) {
            paid = true
        },
    )

    private fun line(item: Item): Part = across(
        text(item.name, grow = true, viewId = R.id.item_name),
        icon("checkout.less.${item.key}", Icon.MINUS, LESS, R.id.btn_less) { if (item.count > 0) item.count-- },
        text(plain(facts.count(item.count)), viewId = R.id.item_count),
        icon("checkout.more.${item.key}", Icon.PLUS, MORE, R.id.btn_more) { item.count++ },
        text(plain(facts.price(item.price)), viewId = R.id.item_price),
        key = item.key,
    )

    private fun delivery(id: String, say: Say, on: Boolean, press: () -> Unit) =
        Thing(id, Kind.RADIO, say, viewId = R.id.radio_delivery, on = on, press = press)

    private fun total(): String = facts.price(items.sumOf { it.price * it.count } + if (fast) 990 else 0)

    private fun thanks() = Page(
        name = "paid",
        title = say(THANKS),
        start = backArrow("paid.back") { paid = false },
        body = listOf(
            Picture(120, Icon.CHECK),
            text(ON_ITS_WAY, facts.day(1), size = TextSize.HEADING),
            button("paid.done", Common.DONE, R.id.btn_done, wide = true, target = true) { paid = false },
        ),
    )

    private companion object {
        val TITLE = Phrase("Basket ({0})", "Корзина ({0})", "סל קניות ({0})")
        val SHOP = Phrase("Shop", "Магазин", "חנות")
        val TEA = Phrase("Green tea", "Зелёный чай", "תה ירוק")
        val CUP = Phrase("Blue cup", "Синяя чашка", "ספל כחול")
        val CAKE = Phrase("Honey cake", "Медовик", "עוגת דבש")
        val LESS = Phrase("One less", "Меньше на один", "אחד פחות")
        val MORE = Phrase("One more", "Больше на один", "עוד אחד")
        val CODE = Phrase("Discount code", "Промокод", "קוד הנחה")
        val APPLY = Phrase("Apply", "Применить", "החל")
        val FAST = Phrase("By {0}, {1}", "До {0}, {1}", "עד {0}, {1}")
        val SLOW = Phrase("By {0}, free", "До {0}, бесплатно", "עד {0}, חינם")
        val THANKS = Phrase("Thank you", "Спасибо", "תודה")
        val ON_ITS_WAY = Phrase("It will arrive by {0}.", "Доставим до {0}.", "זה יגיע עד {0}.")
        val PAY = Phrase("Pay {0}", "Оплатить {0}", "שלם {0}")
            .near("Pay now {0}", "Оплатить сейчас {0}", "שלם עכשיו {0}")
            .far("Place order for {0}", "Оформить заказ на {0}", "בצע הזמנה ב-{0}")
            .opposite("Empty the basket", "Очистить корзину", "רוקן את הסל")
    }
}
