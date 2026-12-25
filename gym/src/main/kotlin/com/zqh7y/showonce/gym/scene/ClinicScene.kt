package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Loud
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.TextSize

/** A Hebrew app: everything goes from right to left, whatever language the test asks for. */
internal class ClinicScene(world: World) : Scene(world) {
    override fun page() = Page(
        name = "clinic",
        title = say(TITLE),
        start = icon("clinic.menu", Icon.MENU, Common.MENU, R.id.toolbar_menu),
        actions = listOf(icon("clinic.bell", Icon.BELL, Common.NOTIFICATIONS, R.id.action_notifications)),
        body = listOf(
            text(HELLO, size = TextSize.HEADING, viewId = R.id.page_heading),
            card(
                text(NEXT, facts.day(4), facts.time(9, 40), viewId = R.id.next_visit),
                text(DOCTOR, viewId = R.id.doctor_name),
                across(
                    button(
                        "clinic.move",
                        MOVE,
                        R.id.btn_move,
                        loud = Loud.OUTLINED,
                        symbol = Icon.CALENDAR,
                        grow = true,
                    ),
                    button("clinic.route", ROUTE, R.id.btn_route, loud = Loud.OUTLINED, symbol = Icon.PIN, grow = true),
                ),
                key = "next",
            ),
            button("clinic.book", BOOK, R.id.btn_book_visit, symbol = Icon.PLUS, wide = true, target = true),
            row("clinic.results", say(RESULTS, facts.count(2)), R.id.clinic_row, Icon.FILE),
            row("clinic.recipes", say(RECIPES), R.id.clinic_row, Icon.CHECK),
            row("clinic.letters", say(LETTERS, facts.count(5)), R.id.clinic_row, Icon.CHAT),
            text(FEE, facts.price(3_800), size = TextSize.SMALL),
        ),
        bottom = homeBar("clinic"),
    )

    private companion object {
        val TITLE = Phrase("My clinic", "Моя клиника", "המרפאה שלי")
        val HELLO = Phrase("Hello, Anna", "Здравствуйте, Анна", "שלום, אנה")
        val NEXT = Phrase("Next visit: {0}, {1}", "Следующий приём: {0}, {1}", "התור הבא: {0}, {1}")
        val DOCTOR = Phrase("Dr. Peretz, family doctor", "Д-р Перец, семейный врач", "ד\"ר פרץ, רופא משפחה")
        val MOVE = Phrase("Move", "Перенести", "שנה מועד")
        val ROUTE = Phrase("Directions", "Маршрут", "הוראות הגעה")
        val RESULTS = Phrase("Test results ({0})", "Анализы ({0})", "תוצאות בדיקות ({0})")
        val RECIPES = Phrase("Prescriptions", "Рецепты", "מרשמים")
        val LETTERS = Phrase("Messages ({0})", "Сообщения ({0})", "הודעות ({0})")
        val FEE = Phrase("Fee per visit: {0}", "Плата за приём: {0}", "השתתפות עצמית: {0}")
        val BOOK = Phrase("Book a visit", "Записаться на приём", "קבע תור")
            .near("Book a new visit", "Записаться на новый приём", "קבע תור חדש")
            .far("See a doctor", "Выбрать врача", "הזמן ביקור")
            .opposite("Cancel the visit", "Отменить приём", "בטל תור")
    }
}
