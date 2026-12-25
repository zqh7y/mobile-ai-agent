package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Picture
import com.zqh7y.showonce.gym.page.TextSize

/** A courier starts and ends the working day with the same big button. */
internal class ShiftScene(world: World) : Scene(world) {
    private var online = world.startsOpposite

    override fun page() = Page(
        name = "shift",
        title = say(SHIFT),
        start = icon("shift.menu", Icon.MENU, Common.MENU, R.id.toolbar_menu),
        actions = listOf(icon("shift.bell", Icon.BELL, Common.NOTIFICATIONS, R.id.action_notifications)),
        body = listOf(
            Picture(120, Icon.PIN, say(MAP)),
            text(if (online) ONLINE else OFFLINE, size = TextSize.HEADING, viewId = R.id.status_text),
            toggle(go(), online),
            card(
                text(EARNED, facts.price(31_240), viewId = R.id.text_earned),
                text(ORDERS, facts.count(14), viewId = R.id.text_orders),
                text(SINCE, facts.day(-9), size = TextSize.SMALL),
            ),
            row("shift.history", say(Common.HISTORY), R.id.row_history, Icon.CLOCK),
            row("shift.help", say(Common.HELP), R.id.row_help, Icon.CHAT),
        ),
        bottom = homeBar("shift"),
    )

    private fun go() =
        button("shift.go", GO_ONLINE, R.id.btn_shift, symbol = Icon.PLAY, wide = true, target = true) {
            online = !online
        }

    private companion object {
        val SHIFT = Phrase("Shift", "Смена", "משמרת")
        val MAP = Phrase("Map of the area", "Карта района", "מפת האזור")
        val ONLINE = Phrase(
            "You are online. Looking for orders…",
            "Вы на линии. Ищем заказы…",
            "אתה מחובר. מחפשים הזמנות…",
        )
        val OFFLINE = Phrase("You are offline", "Вы не на линии", "אתה לא מחובר")
        val EARNED = Phrase("Earned today: {0}", "Заработано сегодня: {0}", "הרווחת היום: {0}")
        val ORDERS = Phrase("Orders: {0}", "Заказов: {0}", "הזמנות: {0}")
        val SINCE = Phrase("Last shift: {0}", "Прошлая смена: {0}", "משמרת אחרונה: {0}")
        val GO_ONLINE = Phrase("Go online", "Выйти на линию", "עבור למצב מקוון")
            .near("Go online now", "Выйти на линию сейчас", "עבור עכשיו למצב מקוון")
            .far("Start taking orders", "Начать принимать заказы", "התחל לקבל הזמנות")
            .opposite("Go offline", "Уйти с линии", "עבור למצב לא מקוון")
    }
}
