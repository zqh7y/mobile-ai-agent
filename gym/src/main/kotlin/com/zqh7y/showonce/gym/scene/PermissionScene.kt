package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Loud
import com.zqh7y.showonce.gym.page.Over
import com.zqh7y.showonce.gym.page.OverStyle
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Picture
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.Thing

/** A question of the app itself that looks like the ones Android asks. */
internal class PermissionScene(world: World) : Scene(world) {
    private var asking = true
    private var allowed = false

    override fun page() = Page(
        name = if (asking) "question" else "places",
        place = "places",
        title = say(TITLE),
        start = icon("permission.menu", Icon.MENU, Common.MENU, R.id.toolbar_menu),
        body = listOf(
            Picture(200, Icon.PIN, say(MAP)),
            text(if (allowed) FOUND else UNKNOWN, facts.count(5), size = TextSize.HEADING, viewId = R.id.status_text),
            text(COFFEE, facts.count(12), facts.price(1_200), facts.day(), size = TextSize.SMALL),
            button("permission.find", FIND, R.id.btn_find, symbol = Icon.SEARCH, wide = true, target = !asking) {
                asking = true
            },
        ),
        overs = if (asking) listOf(question()) else emptyList(),
    )

    private fun question() = Over(
        "question",
        OverStyle.DIALOG,
        listOf(
            text(QUESTION, size = TextSize.HEADING, viewId = R.id.permission_message),
            answer("permission.while_using", WHILE_USING, R.id.allow_foreground_only_button, true).copy(target = true),
            answer("permission.once", ONCE, R.id.allow_one_time_button, true),
            answer("permission.deny", DENY, R.id.deny_button, false),
        ),
    )

    private fun answer(id: String, phrase: Phrase, viewId: Int, allows: Boolean) =
        Thing(id, Kind.BUTTON, say(phrase), viewId = viewId, loud = Loud.OUTLINED, symbol = Icon.CHECK, wide = true) {
            allowed = allows
            asking = false
        }

    private companion object {
        val TITLE = Phrase("Places", "Места", "מקומות")
        val MAP = Phrase("Map of the area", "Карта района", "מפת האזור")
        val FOUND = Phrase("{0} places near you", "Мест рядом: {0}", "{0} מקומות לידך")
        val UNKNOWN = Phrase("We don't know where you are", "Мы не знаем, где вы", "אנחנו לא יודעים איפה אתה")
        val COFFEE = Phrase(
            "{0} cafes, coffee from {1}, prices of {2}",
            "Кафе: {0}, кофе от {1}, цены на {2}",
            "{0} בתי קפה, קפה מ-{1}, מחירים של {2}",
        )
        val FIND = Phrase("Find places near me", "Найти места рядом", "מצא מקומות לידי")
        val QUESTION = Phrase(
            "Allow Places to access this device's location?",
            "Разрешить приложению «Места» доступ к местоположению устройства?",
            "לאשר לאפליקציה מקומות גישה למיקום המכשיר?",
        )
        val ONCE = Phrase("Only this time", "Только в этот раз", "רק הפעם")
        val DENY = Phrase("Don't allow", "Запретить", "אין אישור")
        val WHILE_USING = Phrase("While using the app", "При использовании приложения", "בזמן השימוש באפליקציה")
            .near("Only while using the app", "Только при использовании приложения", "רק בזמן השימוש באפליקציה")
            .far("Allow", "Разрешить", "אישור")
            .opposite("Never allow", "Никогда не разрешать", "לא לאשר אף פעם")
    }
}
