package com.zqh7y.showonce.gym.scene

import com.zqh7y.showonce.gym.R
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Page
import com.zqh7y.showonce.gym.page.Phrase
import com.zqh7y.showonce.gym.page.Rows
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.plain

/** Picking a person. Two of them have the same name, only the number below it is different. */
internal class ContactsScene(world: World) : Scene(world) {
    private class Contact(val key: String, val name: Phrase, val kind: Phrase, val number: String)

    private val contacts = listOf(
        Contact("adam", MorePeople.number(3), MOBILE, "050-555-0131"),
        Contact("dana", MorePeople.number(6), MOBILE, "052-555-0144"),
        Contact("david_work", DAVID, WORK, "03-555-0162"),
        Contact("david_home", OTHER_DAVID, HOME, "054-555-0178"),
        Contact("leo", MorePeople.number(5), MOBILE, "050-555-0110"),
        Contact("mark", MorePeople.number(7), WORK, "04-555-0127"),
        Contact("nina", MorePeople.number(2), MOBILE, "053-555-0185"),
        Contact("paul", MorePeople.number(1), HOME, "08-555-0193"),
    )
    private var chosen: Contact? = null

    override fun page() = Page(
        name = "contacts",
        title = say(TITLE),
        start = backArrow("contacts.back") { chosen = null },
        actions = listOf(
            icon("contacts.done", Icon.CHECK, Common.DONE, R.id.action_done).copy(enabled = chosen != null),
        ),
        body = listOf(
            text(INFO, facts.count(214), facts.price(35), facts.day(-2), size = TextSize.SMALL),
            Rows("contacts", contacts.map { row(it) }, R.id.contact_list, more = { more(it) }),
        ),
    )

    private fun row(contact: Contact) = row(
        id = "contacts.row.${contact.key}",
        say = world.data(contact.name),
        viewId = R.id.contact_row,
        icon = if (contact === chosen) Icon.CHECK else Icon.PERSON,
        sub = say(contact.kind, contact.number),
    ) { chosen = contact }.copy(on = contact === chosen, target = contact.key == "david_work")

    private fun more(i: Int) = row(
        id = "contacts.more.$i",
        say = world.data(MorePeople.number(i + 9)),
        viewId = R.id.contact_row,
        icon = Icon.PERSON,
        sub = world.data(plain("050-555-02${10 + i}")),
    )

    private companion object {
        val TITLE = Phrase("Choose a contact", "Выберите контакт", "בחר איש קשר")
        val INFO = Phrase(
            "{0} contacts, calls from {1} a minute, updated {2}",
            "Контактов: {0}, звонки от {1} в минуту, обновлено {2}",
            "{0} אנשי קשר, שיחות מ-{1} לדקה, עודכן ב-{2}",
        )
        val MOBILE = Phrase("Mobile {0}", "Мобильный {0}", "נייד {0}")
        val WORK = Phrase("Work {0}", "Рабочий {0}", "עבודה {0}")
        val HOME = Phrase("Home {0}", "Домашний {0}", "בית {0}")
        val DAVID = Phrase("David Cohen", "Давид Коэн", "דוד כהן")
            .near("David Cohen (plumber)", "Давид Коэн (сантехник)", "דוד כהן (אינסטלטור)")
            .far("Plumber", "Сантехник", "אינסטלטור")
            .opposite("Daniel Cohen", "Даниэль Коэн", "דניאל כהן")
        val OTHER_DAVID = Phrase("David Cohen", "Давид Коэн", "דוד כהן")
    }
}
