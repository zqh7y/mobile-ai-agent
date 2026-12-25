package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Loud
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Part
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Picture
import com.zqh7y.showonce.gym.page.Say
import com.zqh7y.showonce.gym.page.Stack
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.Words

/** Four things to send, and all four buttons say the same. */
internal class SendsScene(world: World) : Scene(world) {
    private val sent = mutableSetOf<String>()

    override fun page() = Page(
        name = "sends",
        title = say(TITLE),
        start = backArrow("sends.back") { world.open(say(TITLE)) },
        body = listOf(
            card("sends.photo", Icon.PHOTO, PHOTO, say(PHOTO_SUB, facts.count(8), facts.day(-1))),
            card("sends.place", Icon.PIN, PLACE, say(PLACE_SUB)),
            card("sends.contact", Icon.PERSON, CONTACT, say(CONTACT_SUB)),
            card("sends.file", Icon.FILE, FILE, say(FILE_SUB, facts.count(3))),
            text(COST, facts.price(20), size = TextSize.SMALL),
        ),
    )

    private fun card(id: String, icon: Icon, name: Phrase, sub: Say): Part = Stack(
        listOf(
            Picture(40, icon, width = 40),
            Stack(
                listOf(
                    text(name, size = TextSize.HEADING, viewId = R.id.card_title),
                    Words(sub, TextSize.SMALL, R.id.card_text),
                ),
                grow = true,
            ),
            send(id),
        ),
        key = id,
        across = true,
        card = true,
    )

    private fun send(id: String) = if (id in sent) {
        // Sent is sent. It is a dead button now and not the one a tester wants.
        button("$id.done", SENT, R.id.btn_send, loud = Loud.OUTLINED).copy(enabled = false)
    } else {
        button(id, SEND, R.id.btn_send, symbol = Icon.SEND, target = id == "sends.place") { sent += id }
    }

    private companion object {
        val TITLE = Phrase("Send to Ben", "Отправить Бену", "שליחה לבן")
        val PHOTO = Phrase("Photos", "Фотографии", "תמונות")
        val PHOTO_SUB = Phrase("{0} photos of {1}", "Фотографий: {0}, {1}", "{0} תמונות מ-{1}")
        val PLACE = Phrase("My place", "Моё место", "המיקום שלי")
        val PLACE_SUB = Phrase("Where you are right now", "Где вы сейчас", "איפה שאתה עכשיו")
        val CONTACT = Phrase("Contact", "Контакт", "איש קשר")
        val CONTACT_SUB = Phrase("Name and number", "Имя и номер", "שם ומספר")
        val FILE = Phrase("File", "Файл", "קובץ")
        val FILE_SUB = Phrase("Contract, {0} pages", "Договор, {0} стр.", "חוזה, {0} עמודים")
        val COST =
            Phrase(
                "Without internet a message costs {0}.",
                "Без интернета сообщение стоит {0}.",
                "בלי אינטרנט הודעה עולה {0}.",
            )
        val SENT = Phrase("Sent", "Отправлено", "נשלח")
        val SEND = Phrase("Send", "Отправить", "שלח")
            .near("Send now", "Отправить сейчас", "שלח עכשיו")
            .far("Share", "Поделиться", "שתף")
            .opposite("Don't send", "Не отправлять", "אל תשלח")
    }
}
