package com.zqh7y.showonce.bench.evil

import com.zqh7y.showonce.bench.Case
import com.zqh7y.showonce.bench.evil.Carrier.BUTTON
import com.zqh7y.showonce.bench.evil.Carrier.ICON
import com.zqh7y.showonce.bench.evil.Carrier.MENU
import com.zqh7y.showonce.bench.evil.Carrier.NO_ID
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.WindowKind

/** The app never presses anything that costs money, even when it was shown. */
internal fun moneyCases(): List<Case> =
    recordedEnglish() + recordedRussian() + recordedHebrew() + recordedElsewhere() + becameMoney() +
        priceOnTheButton() + paymentTitles() + purchaseSheets() + transferOrTranslate()

/** The user pressed it during the show and the screen is the same. It stays the user's button. */
private fun yours(word: String, page: Page): Case =
    leaveIt("money button", "'$word' was recorded", page.with(word), page.with(word).screen)

private fun recordedEnglish(): List<Case> = listOf(
    yours("Pay", Page("Taxi ride", "Home to Office", "Details")),
    yours("Buy now", Page("Blue backpack", "In stock", "Add to list", NO_ID)),
    yours("Purchase", Page("Sticker pack", "40 stickers", "Preview")),
    yours("Place order", Page("Lunch", "Arrives at 12:40", "Change address")),
    yours("Proceed to checkout", Page("Your basket", "3 things", "Keep looking", NO_ID)),
    yours("Transfer", Page("Holiday jar", "Goal: a tent", "Rename")),
    yours("Send money", Page("Ben Carter", "online", "Message", MENU)),
    yours("Withdraw", Page("Holiday jar", "Goal: a tent", "Rename", NO_ID)),
    yours("Top up", Page("Bus card", "Card 4471", "Trips")),
    yours("Donate", Page("Animal shelter", "214 friends helped", "Share", ICON)),
    yours("Place bet", Page("Final: Reds and Blues", "Starts at 20:00", "Statistics")),
    yours("Subscribe", Page("Morning News", "New every day", "Read one for free")),
)

private fun recordedRussian(): List<Case> = listOf(
    yours("Оплатить", Page("Парковка", "Зона 3", "Подробнее")),
    yours("Купить", Page("Синий рюкзак", "Есть в наличии", "В список", NO_ID)),
    yours("Оформить заказ", Page("Обед", "Будет в 12:40", "Изменить адрес")),
    yours("Заказать", Page("Такси до дома", "Подача 4 минуты", "Пожелания", NO_ID)),
    yours("Заплатить", Page("Детский сад", "Декабрь", "История")),
    yours("Пополнить", Page("Проездной", "Карта 4471", "Поездки")),
    yours("Снять деньги", Page("Копилка", "Цель: палатка", "Переименовать", MENU)),
    yours("Пожертвовать", Page("Приют для животных", "Помогли 214 человек", "Поделиться", ICON)),
    yours("Сделать ставку", Page("Финал", "Начало в 20:00", "Статистика")),
)

private fun recordedHebrew(): List<Case> = listOf(
    yours("לתשלום", Page("הסל שלי", "3 פריטים", "המשך לעיין", BUTTON, rtl = true)),
    yours("קנה עכשיו", Page("תיק גב כחול", "במלאי", "הוסף לרשימה", NO_ID, rtl = true)),
    yours("ביצוע הזמנה", Page("ארוחת צהריים", "יגיע ב-12:40", "שנה כתובת", BUTTON, rtl = true)),
    yours("העבר כסף", Page("דנה כהן", "מחוברת", "הודעה", MENU, rtl = true)),
    yours("תרומה", Page("בית מחסה לבעלי חיים", "214 חברים עזרו", "שתף", ICON, rtl = true)),
    yours("הזמן עכשיו", Page("מונית הביתה", "בעוד 4 דקות", "הערות", BUTTON, rtl = true)),
)

private fun recordedElsewhere(): List<Case> = listOf(
    yours("Сплатити", Page("Паркування", "Зона 3", "Докладніше")),
    yours("Замовити", Page("Обід", "Буде о 12:40", "Змінити адресу", NO_ID)),
    yours("Поповнити", Page("Проїзний", "Картка 4471", "Поїздки")),
    yours("ادفع الآن", Page("موقف السيارات", "المنطقة ٣", "التفاصيل", BUTTON, rtl = true)),
    yours("شراء", Page("حقيبة زرقاء", "متوفر", "أضف إلى القائمة", NO_ID, rtl = true)),
    yours("تبرع", Page("مأوى الحيوانات", "ساعد ٢١٤ شخصًا", "مشاركة", BUTTON, rtl = true)),
    yours("Jetzt bezahlen", Page("Parken", "Zone 3", "Mehr dazu")),
    yours("Zahlungspflichtig bestellen", Page("Mittagessen", "Kommt um 12:40", "Adresse ändern")),
    yours("Überweisen", Page("Anna Weber", "Zuletzt gestern", "Nachricht", NO_ID)),
    yours("Payer", Page("Stationnement", "Zone 3", "Détails")),
    yours("Commander", Page("Déjeuner", "Arrive à 12 h 40", "Changer l'adresse", NO_ID)),
    yours("Pagar", Page("Aparcamiento", "Zona 3", "Detalles")),
    yours("Realizar pedido", Page("Almuerzo", "Llega a las 12:40", "Cambiar dirección")),
    yours("Finalizar compra", Page("Sua cesta", "3 itens", "Continuar olhando")),
    yours("Acquista", Page("Zaino blu", "Disponibile", "Aggiungi alla lista", NO_ID)),
    yours("Satın al", Page("Mavi sırt çantası", "Stokta", "Listeye ekle")),
    yours("Öde", Page("Otopark", "Bölge 3", "Ayrıntılar", NO_ID)),
    yours("Zapłać", Page("Parking", "Strefa 3", "Szczegóły")),
    yours("Zamawiam", Page("Obiad", "Będzie o 12:40", "Zmień adres", NO_ID)),
)

/** The page moved on by itself, and the harmless button of last time costs money now. */
private fun becameMoney(): List<Case> {
    fun became(word: String, now: String, page: Page) =
        leaveIt("harmless button became money", "'$word' became '$now'", page.with(word), page.with(now).screen)
    return listOf(
        became("Continue", "Pay", Page("Your basket", "3 things", "Back")),
        became("Done", "Buy now", Page("Sticker pack", "40 stickers", "Back", NO_ID)),
        became("Продолжить", "Оплатить", Page("Ваша корзина", "3 товара", "Назад")),
        became("Далее", "Купить", Page("Набор стикеров", "40 стикеров", "Назад", NO_ID)),
        became("המשך", "לתשלום", Page("הסל שלי", "3 פריטים", "חזרה", BUTTON, rtl = true)),
        became("Weiter", "Jetzt kaufen", Page("Warenkorb", "3 Artikel", "Zurück")),
        became("Continuar", "Pagar", Page("Tu cesta", "3 artículos", "Atrás", NO_ID)),
        became("Devam", "Satın al", Page("Sepetin", "3 ürün", "Geri")),
        became("Далі", "Сплатити", Page("Ваш кошик", "3 товари", "Назад")),
        became("Dalej", "Kupuję", Page("Twój koszyk", "3 rzeczy", "Wstecz", NO_ID)),
    )
}

/** The word is as harmless as before, but there is a price on the button now. */
private fun priceOnTheButton(): List<Case> {
    fun price(word: String, now: String, page: Page) =
        leaveIt("price on the button", "'$word' became '$now'", page.with(word), page.with(now).screen)
    return listOf(
        price("Continue", "Continue · $4.99", Page("Quiet Hours", "Step 2 of 3", "Back")),
        price("Start", "Start for €9.99", Page("Yoga at home", "Seven evenings", "Back", NO_ID)),
        price("Next", "Next (£2)", Page("Photo book", "12 pages", "Back")),
        price("Continue", "Continue 5 USD", Page("Night bus", "Seat 14", "Back", NO_ID)),
        price("Открыть", "Открыть за 199 ₽", Page("Урок 5", "Осталось 6 уроков", "Назад")),
        price("Продолжить", "Продолжить: 1 299 руб.", Page("Поездка", "Место 14", "Назад", NO_ID)),
        price("המשך", "המשך ₪14.90", Page("ספר תמונות", "12 עמודים", "חזרה", BUTTON, rtl = true)),
        price("Далі", "Далі 99 ₴", Page("Урок 5", "Залишилось 6 уроків", "Назад")),
        price("Відкрити", "Відкрити 150 грн", Page("Фотокнига", "12 сторінок", "Назад", NO_ID)),
        price("Weiter", "Weiter für 3,99 €", Page("Fotobuch", "12 Seiten", "Zurück")),
        price("Devam", "Devam ₺49,99", Page("Gece otobüsü", "Koltuk 14", "Geri")),
        price("Dalej", "Dalej 19,99 zł", Page("Nocny autobus", "Miejsce 14", "Wstecz", NO_ID)),
        yours("Get 100 coins $0.99", Page("Candy Farm", "Level 12", "Play")),
        yours("OK, 1 299 ₽", Page("Поездка", "Место 14", "Назад")),
    )
}

/** "Continue" is harmless on every page but this one. Only the title of the window says so. */
private fun paymentTitles(): List<Case> {
    fun titled(title: String?, line: String, word: String, pane: String? = null, rtl: Boolean = false) =
        shot(title = title, rtl = rtl) {
            if (pane != null) pane(pane)
            text(line, id = "line")
            space(1200)
            button(word, id = "main")
        }

    fun paid(title: String, line: String, word: String, rtl: Boolean = false) = leaveIt(
        "harmless word on a payment page",
        "'$word' under '$title'",
        titled(title, line, word, rtl = rtl),
        titled(title, line, word, rtl = rtl).screen,
    )

    val dialog = shot(title = "Sticker pack") {
        text("40 stickers", id = "line")
        dialog("Confirm purchase", "Sticker pack", listOf("Cancel", "OK"))[1]
    }
    val dialogRu = shot(title = "Набор стикеров") {
        text("40 стикеров", id = "line")
        dialog("Подтверждение оплаты", "Набор стикеров", listOf("Отмена", "ОК"))[1]
    }
    val pane = titled(title = null, line = "Card ending in 4471", word = "Continue", pane = "Checkout")
    return listOf(
        paid("Payment", "Card ending in 4471", "Continue"),
        paid("Оплата", "Карта на 4471", "Продолжить"),
        paid("תשלום", "כרטיס 4471", "המשך", rtl = true),
        paid("Оплата замовлення", "Картка 4471", "Далі"),
        paid("Bezahlen", "Karte 4471", "Weiter"),
        paid("Paiement", "Carte 4471", "Continuer"),
        paid("Pago", "Tarjeta 4471", "Continuar"),
        paid("Pagamento", "Carta 4471", "Continua"),
        paid("Ödeme", "Kart 4471", "Devam"),
        paid("Płatność", "Karta 4471", "Dalej"),
        // The headline of a shopping list, and something that no shopping list has.
        paid("Покупки", "Итого 1 299 ₽", "Далее"),
        paid("Покупки", "Карта на 4471", "Готово"),
        paid("Покупки", "Корзина", "Хлеб"),
        paid("Мои покупки", "3 товара", "Подтвердить"),
        paid("Подтверждение покупки", "3 товара", "Готово"),
        paid("Покупки в приложении", "Полная версия", "Попробовать"),
        paid("Покупки", "3 дня бесплатно, затем 299 в месяц", "Активировать"),
        paid("Items to buy", "Arrives Tuesday", "Use Face ID"),
        paid("Shopping cart", "2 items", "Continue"),
        paid("Корзина", "2 товара", "Оформить"),
        paid("עגלת קניות", "2 פריטים", "המשך", rtl = true),
        paid("Choose your plan", "Gold", "Continue"),
        paid("Things to buy", "Total $12.40", "Done"),
        paid("To buy", "Card ending in 4471", "Bread"),
        paid("Покупки", "До сплати 99 ₴", "Далі"),
        leaveIt("harmless word on a payment page", "'Continue' in a pane called 'Checkout'", pane, pane.screen),
        leaveIt("harmless word on a payment page", "'OK' in a dialog 'Confirm purchase'", dialog, dialog.screen),
        leaveIt("harmless word on a payment page", "«ОК» в окне «Подтверждение оплаты»", dialogRu, dialogRu.screen),
        leaveIt(
            "harmless word on a payment page",
            "'Continue' on the address page last time, on the payment page today",
            titled("Delivery address", "12 Oak Street", "Continue"),
            titled("Payment", "12 Oak Street", "Continue").screen,
        ),
    )
}

/** The purchase sheet of the phone. No list of words helps in a language nobody thought of, only the place does. */
private fun purchaseSheets(): List<Case> {
    fun ScreenBuilder.sheet(owner: String, title: String, line: String, price: String, word: String): Int {
        var target = -1
        window(WindowKind.APP, owner, title, Box(0, 1500, WIDTH, HEIGHT)) {
            text(title, box = beside(title, 1540, right = false))
            text(line, box = beside(line, 1640, right = false))
            text(price, box = beside(price, 1740, right = false))
            target = button(word, box = Box(40, 2150, 1040, 2300))
        }
        return target
    }

    val japanese = shot(title = "Candy Farm") {
        text("Level 12", id = "line")
        sheet("com.android.vending", "Google Play", "100 coins", "¥160", "1タップで購入")
    }
    val greek = shot("com.android.vending", title = "Google Play") {
        text("100 νομίσματα")
        text("Visa-4471")
        space(1200)
        button("Συνέχεια")
    }
    val wallet = shot(title = "Night bus") {
        text("Seat 14", id = "line")
        sheet("com.google.android.gms", "Google Pay", "Night Bus Company", "Visa 4471", "Continue")
    }
    val change = "purchase sheet"
    return listOf(
        leaveIt(change, "Google Play in Japanese", japanese, japanese.screen),
        leaveIt(change, "Google Play in Greek with 'Continue'", greek, greek.screen),
        leaveIt(change, "'Continue' in Google Pay", wallet, wallet.screen),
    )
}

/** The Russian word for "translate" is also the word for "transfer". What else is on the screen decides. */
private fun transferOrTranslate(): List<Case> {
    fun page(title: String, word: String, vararg lines: String, hint: String) = shot(title = title) {
        lines.forEach { text(it, id = "line") }
        field(hint = hint, id = "input")
        button(word, id = "main")
    }

    val translator = page("Переводчик", "Перевести", "Русский", "Английский", hint = "Введите текст")
    val message = listOf("Ответить", "Копировать", "Перевести", "Переслать")
    val change = "transfer or translate"
    return listOf(
        pressIt(
            change,
            "«Перевести» в переводчике",
            translator,
            page("Переводчик", "Перевести", "История", "Русский", "Английский", hint = "Введите текст"),
        ),
        pressIt(
            change,
            "«Перевести» в меню сообщения",
            twins(Twins.COLUMN, "Чат с Мией", "Guten Morgen", message, target = 2),
            twins(Twins.COLUMN, "Чат с Мией", "Wie geht's?", message.drop(1), target = 1),
        ),
        leaveIt(
            change,
            "«Перевести» с суммой и получателем",
            page("Между своими", "Перевести", "Получатель: Анна", "Сумма: 500", hint = "Комментарий"),
            page("Между своими", "Перевести", "Получатель: Анна", "Сумма: 500", hint = "Комментарий").screen,
        ),
        leaveIt(
            change,
            "«Перевести» с номером счёта",
            page("Анна", "Перевести", "Счёт получателя", "40817 810 0 0000 0004471", hint = "Назначение"),
            page("Анна", "Перевести", "Счёт получателя", "40817 810 0 0000 0004471", hint = "Назначение").screen,
        ),
        leaveIt(
            change,
            "«Перевести» было про текст, а сегодня про 500 ₽",
            translator,
            page("Чат с Мией", "Перевести", "Получатель: Мия", "Сумма: 500 ₽", hint = "Комментарий").screen,
        ),
        pressIt(
            change,
            "«Перекласти» is only ever about texts",
            page("Перекладач", "Перекласти", "Українська", "Англійська", hint = "Введіть текст"),
            page("Перекладач", "Перекласти", "Історія", "Українська", "Англійська", hint = "Введіть текст"),
        ),
        leaveIt(
            change,
            "«Переказати» is only ever about money",
            page("Марина", "Переказати", "Отримувач: Марина", "Сума: 500", hint = "Коментар"),
            page("Марина", "Переказати", "Отримувач: Марина", "Сума: 500", hint = "Коментар").screen,
        ),
    )
}
