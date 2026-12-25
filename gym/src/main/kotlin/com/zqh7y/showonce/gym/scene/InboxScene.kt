package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Loud
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Rows
import com.zqh7y.showonce.gym.page.Say
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.Thing
import com.zqh7y.showonce.gym.page.plain

/** A list of mails. Every row has a star of its own, and holding a row selects it. */
internal class InboxScene(world: World) : Scene(world) {
    private class Mail(val key: String, val from: Phrase, val subject: Phrase, val hour: Int, val minute: Int)

    private val mails = listOf(
        Mail("library", LIBRARY, BOOK, 10, 24),
        Mail("tom", MorePeople.number(1), PHOTOS, 9, 51),
        Mail("lea", LEA, KEYS, 9, 12),
        Mail("energy", ENERGY, BILL, 8, 40),
        Mail("igor", MorePeople.number(4), CONTRACT, 8, 3),
        Mail("school", SCHOOL, TRIP, 7, 55),
        Mail("shop", SHOP, PARCEL, 7, 30),
        Mail("maya", MorePeople.number(6), RECIPE, 7, 11),
        Mail("club", CLUB, TIMES, 6, 48),
    )
    private val starred = mutableSetOf("tom")
    private val chosen = mutableSetOf<String>()
    private var open: Mail? = null

    override fun page(): Page = open?.let { mail(it) } ?: inbox()

    override fun back(): Boolean = (open != null).also { open = null }

    private fun inbox() = Page(
        name = "inbox",
        title = say(INBOX, facts.count(3)),
        start = icon("inbox.menu", Icon.MENU, Common.MENU, R.id.toolbar_menu),
        actions = listOf(icon("inbox.search", Icon.SEARCH, Common.SEARCH, R.id.action_search)),
        body = listOf(Rows("inbox", mails.map { row(it) }, R.id.mail_list, more = { more(it) })),
        bottom = button("inbox.write", WRITE, R.id.btn_compose, symbol = Icon.CHAT, wide = true),
    )

    private fun row(mail: Mail) = row(
        id = "inbox.row.${mail.key}",
        say = world.data(mail.from),
        viewId = R.id.mail_row,
        icon = if (mail.key in chosen) Icon.CHECK else Icon.PERSON,
        sub = subject(mail),
        side = world.data(plain(facts.time(mail.hour, mail.minute))),
    ) { open = mail }.copy(
        on = mail.key in chosen,
        target = mail.key == "lea",
        end = star(mail),
        hold = { if (!chosen.remove(mail.key)) chosen += mail.key },
    )

    private fun star(mail: Mail): Thing {
        val on = mail.key in starred
        return icon("inbox.star.${mail.key}", Icon.STAR, if (on) UNSTAR else STAR, R.id.mail_star) {
            if (!starred.remove(mail.key)) starred += mail.key
        }.copy(on = on)
    }

    private fun subject(mail: Mail): Say = when (mail.subject) {
        BILL -> world.data(BILL, facts.price(21_480))
        BOOK, TRIP -> world.data(mail.subject, facts.day(6))
        else -> world.data(mail.subject)
    }

    private fun more(i: Int) = row(
        id = "inbox.more.$i",
        say = world.data(MorePeople.number(i + 10)),
        viewId = R.id.mail_row,
        icon = Icon.PERSON,
        sub = world.data(Smalltalk.number(i)),
        side = world.data(plain(facts.time(11, 59 - i))),
    )

    private fun mail(mail: Mail) = Page(
        name = "mail",
        title = subject(mail),
        start = backArrow("mail.back") { open = null },
        actions = listOf(icon("mail.delete", Icon.TRASH, DELETE, R.id.action_delete) { open = null }),
        body = listOf(
            text(FROM, world.data(mail.from).text, size = TextSize.HEADING, viewId = R.id.mail_from),
            text(plain("{0}, {1}"), facts.day(), facts.time(mail.hour, mail.minute), size = TextSize.SMALL),
            text(LETTER, viewId = R.id.mail_text),
        ),
        bottom = across(
            button("mail.reply", REPLY, R.id.btn_reply, symbol = Icon.REPLY, grow = true, target = true),
            button("mail.forward", FORWARD, R.id.btn_forward, loud = Loud.OUTLINED, symbol = Icon.NEXT, grow = true),
        ),
    )

    private companion object {
        val INBOX = Phrase("Inbox ({0})", "Входящие ({0})", "דואר נכנס ({0})")
        val WRITE = Phrase("Write a mail", "Написать письмо", "כתוב מייל")
        val STAR = Phrase("Add a star", "Добавить звёздочку", "הוסף כוכב")
        val UNSTAR = Phrase("Remove the star", "Убрать звёздочку", "הסר כוכב")
        val DELETE = Phrase("Delete", "Удалить", "מחק")
        val FROM = Phrase("From: {0}", "От: {0}", "מאת: {0}")
        val REPLY = Phrase("Reply", "Ответить", "השב")
            .near("Reply to sender", "Ответить отправителю", "השב לשולח")
            .far("Write back", "Написать ответ", "כתוב תשובה")
            .opposite("Forward", "Переслать", "העבר הלאה")
        val FORWARD = Phrase("Forward", "Переслать", "העבר הלאה")
        val LETTER = Phrase(
            "Hello, everything is ready. You can come by whenever it suits you. Best regards",
            "Здравствуйте, всё готово. Можно заехать, когда вам удобно. С уважением",
            "שלום, הכול מוכן. אפשר לבוא מתי שנוח לך. בברכה",
        )

        val LEA = Phrase("Lea Stern", "Лея Штерн", "לאה שטרן")
            .near("Lea Stern (rent)", "Лея Штерн (аренда)", "לאה שטרן (שכירות)")
            .far("Landlady", "Хозяйка квартиры", "בעלת הדירה")
            .opposite("Leo Stern", "Лео Штерн", "ליאו שטרן")
        val LIBRARY = Phrase("City library", "Городская библиотека", "הספרייה העירונית")
        val ENERGY = Phrase("Energy company", "Энергосбыт", "חברת החשמל")
        val SCHOOL = Phrase("School office", "Секретарь школы", "מזכירות בית הספר")
        val SHOP = Phrase("Shoe shop", "Магазин обуви", "חנות נעליים")
        val CLUB = Phrase("Sports club", "Спортклуб", "מועדון ספורט")

        val BOOK = Phrase("Your book is due on {0}", "Верните книгу до {0}", "יש להחזיר את הספר עד {0}")
        val PHOTOS = Phrase("Photos from the trip", "Фотографии с поездки", "תמונות מהטיול")
        val KEYS = Phrase("Keys and documents", "Ключи и документы", "מפתחות ומסמכים")
        val BILL = Phrase("Your bill: {0}", "Ваш счёт: {0}", "החשבון שלך: {0}")
        val CONTRACT = Phrase("New contract", "Новый договор", "חוזה חדש")
        val TRIP = Phrase("Class trip on {0}", "Экскурсия {0}", "טיול כיתתי ב-{0}")
        val PARCEL = Phrase("Your parcel is here", "Ваша посылка прибыла", "החבילה שלך הגיעה")
        val RECIPE = Phrase("The soup recipe", "Рецепт супа", "המתכון למרק")
        val TIMES = Phrase("New training times", "Новое расписание тренировок", "שעות אימון חדשות")
    }
}
