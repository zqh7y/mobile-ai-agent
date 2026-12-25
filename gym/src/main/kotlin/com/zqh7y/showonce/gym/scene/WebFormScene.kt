package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.Thing

/** A page that looks like a web page: links on top, a long form, small print. */
internal class WebFormScene(world: World) : Scene(world) {
    private val typed = mutableMapOf<String, String>()
    private var business = false
    private var letters = true
    private var sent = false

    override fun page(): Page = if (sent) answer() else form()

    override fun back(): Boolean = sent.also { sent = false }

    private fun form() = Page(
        name = "request",
        title = say(TITLE),
        start = icon("web_form.menu", Icon.MENU, Common.MENU, R.id.toolbar_menu),
        body = listOf(
            across(
                link("web_form.home", Common.HOME, R.id.link_home),
                link("web_form.prices", PRICES, R.id.link_prices),
                link("web_form.questions", QUESTIONS, R.id.link_questions),
            ),
            text(HEADING, size = TextSize.BIG, viewId = R.id.page_heading),
            text(INFO, facts.count(3), facts.price(4_900), facts.day(2), size = TextSize.SMALL),
            input("web_form.name", Common.NAME, R.id.input_name),
            input("web_form.email", Common.EMAIL, R.id.input_email),
            kind("web_form.private", PRIVATE, !business) { business = false },
            kind("web_form.business", BUSINESS, business) { business = true },
            Thing("web_form.letters", Kind.CHECK, say(LETTERS), viewId = R.id.check_letters, on = letters) {
                letters = !letters
            },
            button("web_form.submit", SUBMIT, R.id.btn_submit, symbol = Icon.SEND, target = true) { sent = true },
            link("web_form.privacy", PRIVACY, R.id.link_privacy),
        ),
    )

    private fun input(id: String, hint: Phrase, viewId: Int) = field(id, hint, viewId, typed[id].orEmpty()) {
        typed[id] =
            it
    }

    private fun kind(id: String, phrase: Phrase, on: Boolean, press: () -> Unit) =
        Thing(id, Kind.RADIO, say(phrase), viewId = R.id.radio_kind, on = on, press = press)

    private fun answer() = Page(
        name = "answer",
        title = say(TITLE),
        start = backArrow("answer.back") { sent = false },
        body = listOf(
            text(THANKS, size = TextSize.HEADING),
            button("answer.again", AGAIN, R.id.btn_again, target = true) { sent = false },
        ),
    )

    private companion object {
        val TITLE = Phrase("Moving company", "Грузоперевозки", "חברת הובלות")
        val PRICES = Phrase("Prices", "Цены", "מחירים")
        val QUESTIONS = Phrase("Questions", "Вопросы", "שאלות")
        val HEADING = Phrase("We carry it for you", "Перевезём всё за вас", "אנחנו סוחבים בשבילך")
        val INFO = Phrase(
            "{0} cars are free, from {1} an hour. Answer by {2}.",
            "Свободных машин: {0}, от {1} в час. Ответим до {2}.",
            "{0} רכבים פנויים, מ-{1} לשעה. תשובה עד {2}.",
        )
        val PRIVATE = Phrase("Private", "Частное лицо", "פרטי")
        val BUSINESS = Phrase("Business", "Компания", "עסקי")
        val LETTERS = Phrase("Send me offers", "Присылать мне предложения", "שלחו לי הצעות")
        val PRIVACY = Phrase("Privacy", "Конфиденциальность", "פרטיות")
        val THANKS = Phrase("Thank you, we will write to you.", "Спасибо, мы вам напишем.", "תודה, נכתוב לך.")
        val AGAIN = Phrase("New request", "Новая заявка", "בקשה חדשה")
        val SUBMIT = Phrase("Send request", "Отправить заявку", "שלח בקשה")
            .near("Send your request now", "Отправить заявку сейчас", "שלח בקשה עכשיו")
            .far("Ask for an offer", "Получить предложение", "קבל הצעת מחיר")
            .opposite("Clear the form", "Очистить форму", "נקה את הטופס")
    }
}
