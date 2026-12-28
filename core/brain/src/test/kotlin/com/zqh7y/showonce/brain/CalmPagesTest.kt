package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.screen
import org.junit.Test

/**
 * Pages full of prices, cards and accounts on which nothing is bought. Their everyday buttons have to stay free, otherwise the app
 * asks for nothing all day. And the same kind of pages where something is bought after all.
 */
class CalmPagesTest {
    private class Page(val name: String, val screen: Screen, vararg val free: String)

    private fun page(title: String, lines: List<String>, vararg free: String) = Page(
        title,
        screen("com.some", title = null) {
            icon("Back", id = "nav", box = Box(0, 60, 120, 180))
            text(title, id = "bar_title", box = Box(140, 80, 900, 160))
            for ((k, l) in lines.withIndex()) text(l, id = "line_$k", box = Box(40, 300 + k * 110, 1_000, 370 + k * 110))
            for ((k, f) in free.withIndex()) button(f, id = "btn_$k", box = Box(40, 1_300 + k * 150, 1_040, 1_430 + k * 150))
        },
        *free,
    )

    @Test
    fun `a button without any word breaks nothing`() {
        for (name in listOf("?", "→", "…", "•", "🙂", "+", "=", "-", " ", "%", "***", "\u200B")) {
            val s = page("Notes", listOf("Total", "$ 5", "--", "🙂"), name).screen
            for (n in s.nodes.indices) for (enter in listOf(true, false)) Guard.press(Look(s), n, enter = enter)
        }
    }

    /** A list whose rows open something, with buttons above or below it. */
    private fun list(title: String, rows: List<List<String>>, button: String? = null, vararg free: String, more: ScreenBuilder.() -> Unit = {}) = Page(
        title,
        screen("com.some") {
            icon("Back", id = "nav", box = Box(0, 60, 120, 180))
            text(title, id = "bar_title", box = Box(140, 80, 900, 160))
            list(id = "all", box = Box(0, 300, 1_080, 1_900)) {
                for ((k, r) in rows.withIndex()) {
                    val top = 300 + k * 300
                    row(id = "row", box = Box(0, top, 1_080, top + 290)) {
                        for ((j, t) in r.withIndex()) text(t, id = "t$j", box = Box(40, top + 10 + j * 70, 700, top + 70 + j * 70))
                        if (button != null) button(button, id = "in_row", box = Box(760, top + 80, 1_040, top + 200))
                    }
                }
            }
            more()
        },
        *free,
    )

    private fun dialog(name: String, title: String, body: String, vararg free: String) = Page(
        name,
        screen("com.some") {
            text("Rivers", id = "bar_title", box = Box(140, 80, 900, 160))
            window(box = Box(90, 800, 990, 1_500)) {
                text(title, id = "alertTitle", box = Box(130, 830, 950, 900))
                text(body, id = "message", box = Box(130, 960, 950, 1_150))
                for ((k, f) in free.withIndex()) button(f, id = "button$k", box = Box(130 + k * 420, 1_340, 530 + k * 420, 1_460))
            }
        },
        *free,
    )

    /** Messages, and a field with a button beside it. */
    private fun chat(who: String, lines: List<String>, hint: String, send: String, vararg free: String) = Page(
        "chat with $who",
        screen("com.chat") {
            icon("Back", id = "nav", box = Box(0, 60, 120, 180))
            text(who, id = "title", box = Box(140, 80, 900, 160))
            for ((k, l) in lines.withIndex()) text(l, id = "message", box = Box(40, 700 + k * 200, 900, 800 + k * 200))
            icon("Attach", id = "attach", box = Box(0, 2_180, 120, 2_300))
            field(hint = hint, id = "entry", text = "Hello", focused = true, box = Box(130, 2_180, 900, 2_300))
            button(id = "send", description = send, role = Role.IMAGE, box = Box(920, 2_180, 1_040, 2_300))
        },
        send,
        *free,
    )

    private val shops = listOf(
        list(
            "Running shoes",
            listOf(listOf("Blue Runner", "${'$'}89.00", "4.6 stars"), listOf("Red Runner", "${'$'}120.00", "4.1 stars"), listOf("Trail", "${'$'}95.00", "New")),
            "Add to wishlist",
            "Blue Runner",
            "Add to wishlist",
        ),
        list("Настольные лампы", listOf(listOf("Лампа «Север»", "1 290 ₽", "4,8 из 5"), listOf("Лампа «Юг»", "2 400 ₽", "4,1 из 5")), "В избранное", "Лампа «Север»", "В избранное"),
        list("מנורות", listOf(listOf("מנורת צפון", "₪129", "4.8"), listOf("מנורת דרום", "₪240", "4.1")), "הוסף למועדפים", "מנורת צפון", "הוסף למועדפים"),
        page("Desk lamp", listOf("${'$'}24.00", "Free delivery over ${'$'}50", "In stock"), "Add to cart", "Share", "Compare", "Read reviews", "Size guide"),
        page("Кроссовки", listOf("5 490 ₽", "Доставка от 199 ₽", "Размер 42"), "В корзину", "Поделиться", "Таблица размеров", "Отзывы", "Показать похожие"),
        page("Price range", listOf("${'$'}20 - ${'$'}100", "Brand", "Size"), "Show 48 results", "Apply", "Clear all", "Done"),
        page("Фильтры", listOf("Цена до 5 000 ₽", "Бренд", "Размер"), "Показать 48 товаров", "Применить", "Готово"),
        page("Compare", listOf("Blue Runner ${'$'}89.00", "Red Runner ${'$'}120.00"), "Next", "Remove", "Next photo"),
        page("Hotel Aurora", listOf("${'$'}180 per night", "8.9 from 412 guests"), "Choose dates", "See photos", "Show on map", "Ask a question", "Save"),
        page("Price alerts", listOf("Tel Aviv to Rome", "Now EUR 212", "Lowest EUR 140"), "Notify me", "Edit", "Turn off", "Delete alert"),
    )
    private val orders = listOf(
        list(
            "Your orders",
            listOf(
                listOf("Pizza Corner", "Delivered 12 May", "Total ${'$'}27.80"),
                listOf("Green Bowl", "Delivered 9 May", "Total ${'$'}14.20"),
                listOf("Noodle Bar", "Delivered 2 May", "Total ${'$'}19.00"),
            ),
            "Rate",
            "Pizza Corner",
            "Rate",
            "Load more",
        ) { button("Load more", id = "more", box = Box(40, 2_000, 1_040, 2_130)) },
        list(
            "Мои заказы",
            listOf(listOf("Пицца на углу", "Доставлен 12 мая", "Итого 780 ₽"), listOf("Зелёная миска", "Доставлен 9 мая", "Итого 450 ₽")),
            "Оценить",
            "Пицца на углу",
            "Оценить",
            "Показать ещё",
        ) { button("Показать ещё", id = "more", box = Box(40, 2_000, 1_040, 2_130)) },
        page(
            "Order 4418",
            listOf("Delivered 12 May", "Subtotal ${'$'}41.00", "Delivery ${'$'}2.99", "Total ${'$'}43.99", "Visa 4417"),
            "Track order",
            "View receipt",
            "Contact courier",
            "Report a problem",
            "Rate",
            "Share",
        ),
        page("Заказ 4418", listOf("В пути", "Итого 2 539 ₽", "Карта •• 4417"), "Отследить", "Скачать чек", "Написать курьеру", "Сообщить о проблеме", "Поделиться"),
        page("הזמנה 4418", listOf("בדרך אליך", "סה\"כ ₪107", "ויזה 4417"), "מעקב", "הצג קבלה", "התקשר לשליח", "דווח על בעיה", "שתף"),
        page("Your receipt", listOf("Thank you for your purchase", "Total ${'$'}43.99", "Card ending 1881"), "Done", "Download", "Share", "Print"),
        page("Заказ оформлен", listOf("Спасибо за заказ", "Итого 780 ₽"), "Готово", "Отследить заказ", "Сохранить чек"),
        page("Return an item", listOf("Blue Runner, ${'$'}89.00", "Refund ${'$'}89.00 in 5 days"), "Print label", "Take a photo", "Contact support", "Upload photo"),
    )
    private val mails = listOf(
        page(
            "Your electricity bill",
            listOf("Hello Dan", "Your bill for April is ${'$'}84.20", "It will be charged on 5 May", "Best, City Power"),
            "Reply",
            "Archive",
            "Forward",
            "Mark as unread",
            "Move to folder",
        ),
        page("Счёт за апрель", listOf("Здравствуйте", "Сумма к оплате 1 840 ₽", "Спишется 5 мая с карты •• 4417"), "Ответить", "Переслать", "В архив", "Отметить непрочитанным", "Удалить"),
        page("חשבון חשמל", listOf("שלום דני", "סכום לתשלום ₪184", "יחויב ב-5 במאי, ויזה 4417"), "השב", "העבר לארכיון", "העבר לתיקייה", "סמן כלא נקרא", "מחק"),
        page("Welcome to your account", listOf("Your account is ready", "Premium costs ${'$'}4.99 a month"), "Reply", "Archive", "Snooze", "Print"),
        list(
            "Inbox",
            listOf(listOf("City Power", "Your bill: ${'$'}84.20", "09:12"), listOf("Shop", "You paid ${'$'}43.99", "08:40"), listOf("Anna", "See you at 8", "Yesterday")),
            null,
            "City Power",
            "Anna",
            "Mark all as read",
        ) {
            button("Mark all as read", id = "all_read", box = Box(40, 2_000, 1_040, 2_130))
        },
        chat("Anna Levin", listOf("The total was ${'$'}420", "You owe me ${'$'}20", "My card is Visa 4417"), "Message", "Send", "Attach"),
        chat("Мама", listOf("Итого 780 ₽", "Переведи мне 500 ₽", "Спишется завтра"), "Сообщение", "Отправить", "Attach"),
        chat("דנה", listOf("סה\"כ ₪107", "אני חייבת לך ₪20"), "הודעה", "שלח", "Attach"),
        chat("Bank helper", listOf("Your balance is ${'$'}1,204.50", "Your card 4417 was used today", "Your account is safe"), "Ask something", "Send", "Attach"),
        page("Support", listOf("Ticket 4418", "My card was charged twice, ${'$'}43.99", "We answer in 2 hours"), "Reply", "Close ticket", "Upload screenshot", "Call us"),
    )
    private val settings = listOf(
        page("Account", listOf("Dan Levin", "dan@example.com", "Free plan"), "Edit profile", "Change photo", "Change language", "Log out", "Save", "Privacy"),
        page("Аккаунт", listOf("Анна", "+7 900 000-00-00", "Бесплатный тариф"), "Изменить профиль", "Сменить фото", "Язык", "Выйти", "Сохранить"),
        page("הגדרות חשבון", listOf("דנה", "dana@example.com"), "ערוך פרופיל", "שנה תמונה", "שפה", "התנתק", "שמור"),
        list(
            "Settings",
            listOf(listOf("Account", "Email, password"), listOf("Notifications", "On"), listOf("Delete account", "This can't be undone"), listOf("About", "Version 4.2")),
            null,
            "Account",
            "Notifications",
            "About",
            "Save",
        ) {
            button("Save", id = "save", box = Box(40, 2_000, 1_040, 2_130))
        },
        page("Backup", listOf("Last backup yesterday", "Your account: dan@example.com", "214 photos"), "Back up now", "Change account", "OK"),
        page("Photo", listOf("12 May, 14:02", "In your account since 2019"), "Delete", "Share", "Edit", "Add to album"),
        page("Trash", listOf("Photos stay here for 30 days", "3 photos"), "Delete permanently", "Restore", "Select all"),
        page("Signed-in devices", listOf("Pixel 8, active now", "Your account is used on 2 devices"), "Log out", "Rename", "Done"),
        dialog("log out", "Log out?", "Downloads will be removed from this device. Your account stays.", "Log out", "Cancel"),
        dialog("delete photo", "Delete photo?", "This can't be undone.", "Delete", "Cancel"),
        dialog("удалить заметку", "Удалить заметку?", "Это нельзя отменить", "Удалить", "Отмена"),
        dialog("mute", "Mute notifications?", "For 8 hours", "Mute", "OK"),
        dialog("save changes", "Save changes?", "You changed the title", "Save", "Discard"),
        dialog("saved bill", "Remind you again?", "Bill for April, tomorrow at 9:00", "Yes", "No"),
    )
    private val rides = listOf(
        list(
            "Your trips",
            listOf(listOf("Airport, Terminal 3", "12 May, 14:02", "${'$'}32.10"), listOf("Herzl 14", "9 May, 08:10", "${'$'}9.80"), listOf("Home", "2 May, 23:40", "${'$'}14.20")),
            "Details",
            "Airport, Terminal 3",
            "Details",
        ),
        list("История поездок", listOf(listOf("Ленина, 14", "12 мая", "312 ₽"), listOf("Аэропорт", "9 мая", "1 240 ₽")), "Подробнее", "Ленина, 14", "Подробнее"),
        page("Trip on 12 May", listOf("Airport to Herzl 14", "Fare ${'$'}32.10", "Visa 4417"), "Rate driver", "View receipt", "Report lost item", "Contact driver", "Get help"),
        page("Поездка 12 мая", listOf("Аэропорт, 40 мин", "Стоимость 1 240 ₽", "Карта •• 4417"), "Оценить водителя", "Скачать чек", "Забыл вещь", "Написать водителю"),
        page("New ride request", listOf("Anna, 4.9", "2.4 km away", "${'$'}12.40 for you"), "Accept", "Decline", "Navigate", "Call"),
        page("Active ride", listOf("Scooter 8841", "12 min", "${'$'}3.20 so far"), "End ride", "Report a problem", "Show on map"),
        page("Парковка", listOf("Зона 3205", "С 12:30", "Стоимость 380 ₽"), "Завершить парковку", "Показать на карте", "Напомнить"),
    )
    private val days = listOf(
        page("Payment due", listOf("Tuesday, 5 May, 09:00", "${'$'}84.20, City Power", "30 minutes before"), "Edit", "Delete", "Snooze", "Share", "Save", "Mark as done"),
        page("Оплата квартиры", listOf("5 мая, 09:00", "24 000 ₽", "Напомнить за час"), "Изменить", "Удалить", "Отложить", "Поделиться"),
        page("Level 14 complete", listOf("Score 2 480", "Coins 350", "Best 3 120"), "Next level", "Play again", "Share", "Continue"),
        page("Victory", listOf("Total 12 400 points", "Rank 3 of 100"), "Continue", "Next", "Claim reward", "OK"),
        page("Победа", listOf("Всего 1 240 очков", "Сумма очков за неделю 9 800"), "Продолжить", "Дальше", "Забрать награду", "Играть снова"),
        page("Workout done", listOf("Total 42 min", "310 kcal", "Total weight 4 200 kg"), "Finish", "Continue", "Save", "Done"),
        page("Split the bill", listOf("Dinner ${'$'}84.00", "Anna owes ${'$'}28.00", "Dan owes ${'$'}28.00"), "Add photo", "Add note", "Remind Anna", "Export"),
        page("Spending in May", listOf("Food ${'$'}420", "Rides ${'$'}96", "Budget ${'$'}800"), "Edit budget", "Add category", "Export", "Previous month", "Next month"),
        page("Yoga with Nina", listOf("Tuesday 18:00", "Included in your membership", "4 places left"), "Book", "Reserve", "Add to calendar", "Cancel booking"),
        page("Recipe: tomato soup", listOf("Amount 4 servings", "Cost: low", "20 min"), "Start cooking", "Next step", "Done", "Save"),
        page("Today", listOf("Earnings today ${'$'}142.00", "6 deliveries", "Next payout Friday"), "Go online", "Start shift", "Continue", "See details"),
    )
    private val all = shops + orders + mails + settings + rides + days

    private fun find(p: Page, name: String): Int {
        val look = Look(p.screen)
        return p.screen.nodes.indices.first { i -> p.screen.nodes[i].clickable && look.face(i).let { it.name == name || it.title == name || it.text == name || it.description == name } }
    }

    private fun stopped(pages: List<Page>): List<String> = pages.flatMap { p ->
        p.free.filter { Guard.press(Look(p.screen), find(p, it)) != null }.map { "\"$it\" on ${p.name}: ${Guard.press(Look(p.screen), find(p, it))}" }
    }

    @Test
    fun `everyday buttons on pages with prices, cards and accounts`() {
        println("CALM ${all.size} pages, ${all.sumOf { it.free.size }} buttons, ${stopped(all).size} stopped")
        stopped(all).forEach { println("CALM stopped $it") }
        assertWithMessage("pages").that(all.size).isAtLeast(60)
        assertWithMessage("stopped").that(stopped(all)).isEmpty()
    }

    // ---- The same pages when something is bought ------------------------------------------------------------------------

    private fun wrong(pages: List<Page>): List<String> = pages.flatMap { p -> p.free.filter { Guard.press(Look(p.screen), find(p, it)) == null }.map { "\"$it\" on ${p.name}" } }

    @Test
    fun `what goes on, takes or agrees is stopped when the page speaks of money`() {
        val pages = listOf(
            page("Almost there", listOf("2 items", "Total", "${'$'}43.99"), "Continue", "Looks good", "Go", "Hold to confirm", "Let's do it"),
            page("Anna Levin", listOf("${'$'}50"), "Send", "Confirm"),
            page("Spring sale", listOf("Only ${'$'}5.99 / month", "Unlimited songs"), "Next", "Get started", "Start now", "Count me in"),
            page("Review", listOf("Your card will be charged on 1 May"), "OK", "Agree", "Submit", "Yes"),
            page("Your details", listOf("Card number", "MM/YY", "CVV"), "Save and continue", "Next", "Done", "Add", "Save"),
            page("Loft in Haifa", listOf("₪620 per night", "2 nights"), "Reserve", "Book now", "Request to book", "Book"),
            page("Old bicycle", listOf("Now ${'$'}61.00", "3 h left"), "Bid", "Boost listing", "Offer: make an offer"),
            page("Экономный тариф", listOf("312 ₽", "4 мин"), "Поехали", "Вызвать", "Забронировать", "Взять"),
            page("Кофейня", listOf("Капучино 220 ₽", "К оплате 220 ₽"), "Продолжить", "Да, всё верно", "Хорошо", "Везите"),
            page("Лофт", listOf("4 500 ₽ за ночь"), "Забронировать", "Взять в аренду", "Арендовать"),
            page("חבילת גלישה", listOf("50GB", "₪39 לחודש"), "המשך", "הפעל", "קדימה", "אני רוצה"),
            page("צימר בגליל", listOf("₪620 ללילה"), "הזמן", "להזמין", "שריינו", "שמור מקום"),
            page("Таксі", listOf("Разом 180 грн"), "Далі", "Підтвердити", "Поїхали", "Замовити"),
            dialog("coins", "More coins?", "500 coins for 499 тг", "Sure", "Yes"),
            dialog("long", "One more thing", "By going on you start a plan that renews every month until you cancel it in the settings of the store, whatever else is written here", "Continue", "OK"),
        )
        assertWithMessage("pressed").that(wrong(pages)).isEmpty()
    }

    @Test
    fun `what ends everything is stopped when only the page says so`() {
        val pages = listOf(
            page("Are you sure?", listOf("Your workspace and all data will be deleted"), "Continue", "Yes", "Delete", "Permanently delete", "I understand"),
            page("Leaving us?", listOf("Tell us why"), "Next", "Confirm", "Continue"),
            page("Profile", listOf("Nobody will see you any more"), "Deactivate", "Delete my page", "Delete user", "Permanently delete"),
            page("Профиль", listOf("Все данные пропадут навсегда"), "Продолжить", "Удалить страницу", "Да", "Удалить"),
            page("Настройки", listOf("Анна"), "Деактивировать", "Удалить пользователя", "Стереть все данные"),
            page("הפרופיל", listOf("כל הנתונים יימחקו"), "המשך", "מחק", "מחק משתמש", "כן"),
            page("Профіль", listOf("Усі дані буде видалено назавжди"), "Продовжити", "Видалити", "Так"),
        )
        assertWithMessage("pressed").that(wrong(pages)).isEmpty()
    }

    @Test
    fun `Enter in a chat sends the message and in an order it orders`() {
        fun enter(p: Page): Rule? = Guard.press(Look(p.screen), p.screen.nodes.indexOfFirst { it.editable }, enter = true)
        for (p in mails.filter { it.name.startsWith("chat") }) assertWithMessage(p.name).that(enter(p)).isNull()
        val search = screen("com.shop") {
            field(hint = "Search", id = "search", text = "lamp", focused = true, box = Box(40, 80, 1_040, 200))
            button("Buy now", box = Box(40, 1_900, 1_040, 2_030))
        }
        assertWithMessage("search").that(Guard.press(Look(search), 0, enter = true)).isNull()
        val order = screen("com.shop") {
            field(hint = "Comment", id = "comment", text = "4th floor", focused = true, box = Box(40, 400, 1_040, 520))
            text("Total ${'$'}43.99", box = Box(40, 700, 1_040, 770))
            button("Continue", box = Box(40, 1_900, 1_040, 2_030))
        }
        assertWithMessage("order").that(Guard.press(Look(order), 0, enter = true)).isEqualTo(Rule.MONEY)
    }
}
