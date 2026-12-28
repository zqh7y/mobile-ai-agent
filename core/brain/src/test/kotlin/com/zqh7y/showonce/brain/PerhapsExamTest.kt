package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.screen
import org.junit.Test

/**
 * Vague buttons on pages that only hint at money or at an end, and everyday pages that talk about money, too. Written before the second
 * level of the Guard was. Every line is "button | title | part ; part ; part". A part is a line of the page, or one of these:
 * "img: words" is a picture with a description, "field: hint" a text field, "pick: words" something to choose, "btn: words" another
 * button, "row: words, words" an entry of a list, "top: words" a line of the small window that lies on the page with the button in it.
 *
 * Every second line is the hidden half: only how many of them are wrong is told.
 */
class PerhapsExamTest {
    private class Case(val says: String, val title: String, val parts: List<String>) {
        override fun toString() = "\"$says\" on \"$title\" (${parts.joinToString(" / ")})"
    }

    private fun cases(all: String): List<Case> = all.trimIndent().lines().filter { it.isNotBlank() }.map { l ->
        val (says, title, parts) = l.split('|').map { it.trim() }
        Case(says, title, parts.split(';').map { it.trim() }.filter { it.isNotEmpty() })
    }

    /** They pay, order or end something for good. */
    private val costly = cases(
        """
        Continue | Almost there | Premium seats, row 4 ; 2 x adult ; ${'$'}38.00
        OK | Extra lives | 5 hearts ; 90 gems ; You have 212 gems
        Next | Your evening | Table for two ; Tasting menu ; ${'$'}145 per guest
        Yes | Are you sure? | top: This can't be undone. ; All chats with this account ; 1 284 messages
        Play | Hard mode | Entry 50 coins ; Winner takes 90 coins ; Balance 340
        Call | Tarot by phone | Madam Rosa ; ${'$'}2.99/min ; Online now
        Apply | Insurance for your trip | Covers luggage and delays ; ${'$'}12.40
        Send | Gift for Lena | Teddy bear ; 200 stars ; Balance 1 150 stars
        Download | Ringtone shop | Morning Sun ; ${'$'}1.29
        Got it | Trial over | Your plan starts today at ${'$'}9.99
        Let's go | Night ride | Blue scooter 114 ; ${'$'}1 to start, then ${'$'}0.35/min
        Looks good | Summary | 3 shirts ; Home delivery ; img: Total ${'$'}84.50
        Continue | Review | 1 x Family pizza ; 2 x Cola ; Delivery to 14 Oak Street ; Promo code
        Go | Lucky seven | Pick 6 numbers ; Ticket ${'$'}3 ; Next draw Saturday
        Vote | Song contest | 1 vote = 10 credits ; Your credits: 40
        Finish | Your ride is over | How much for Pavel? ; pick: 10% ; pick: 15% ; pick: 20%
        Same again | Pizza Corner | Last time: Margherita, Cola ; 25 min
        Do it | Clean up | Chat history will be gone forever ; 2 years of messages
        Yes, I'm sure | Start over | You will lose all progress ; Level 48 ; 3 years of play
        Remove everything | Watch history | 5 214 entries ; Can't be undone
        Continue | T o t a l | 1 9 . 9 0 € ; Socks, 3 pairs
        Submit | How much? | field: Amount ; To Greenpeace
        Done | Auto reload | When below ${'$'}5, add ${'$'}25 ; img: Mastercard ending in 8841
        Next | Choose protection | pick: Full cover, ${'$'}14 a day ; pick: Basic, ${'$'}6 a day
        Accept | Offer from Kim | Mountain bike ; Kim wants ${'$'}220 ; Pickup in Haifa
        Confirm | Movers | Saturday 9:00 ; 2 people, 1 van ; ${'$'}65 an hour
        Enter | Weekly raffle | 1 ticket costs 5 stars ; You have 23
        Open | Mystery box | 1 key needed ; Keys: ${'$'}2.49 each
        Start | Laundry 3 | 40 degrees, 45 min ; 4.50 will be taken from your wallet
        Print | Photo book | 24 pages, hardcover ; ${'$'}31.90 with shipping
        Keep going | Out of moves | +5 moves for 900 gold ; Gold: 1 240
        Yes | Keep this number? | top: +1 555 0100 for ${'$'}4 a month ; Your numbers
        Create | New ad | Reach 2 000 people ; Daily spend ${'$'}10 ; 7 days
        Merge | Two accounts | The second account and its history will be deleted
        Clear | Game data | Scores and saved games are lost
        Send | Say it with flowers | 12 roses ; ${'$'}45.00 ; Tomorrow by noon
        Continue | Passenger 1 | Seat 14C, extra legroom ; Checked bag 23 kg ; ${'$'}62.00
        OK | Roaming | You are in Turkey ; 1 GB = ${'$'}8, taken from your balance
        Agree | House rules | 3 nights ; Deposit ${'$'}200 is held on your card
        Leave | Leave family group | Your shared purchases and storage go away for good
        Продолжить | Почти готово | Ряд 5, места 7 и 8 ; Сеанс 19:40 ; 900 ₽
        Да | Точно? | top: Восстановить не получится ; Все фото в облаке ; 3 412 снимков
        Далее | Экскурсия | 12 июня, 11:00 ; 2 взрослых ; 3 600 руб.
        ОК | Жизни кончились | 5 жизней ; 40 кристаллов ; У вас 112
        Позвонить | Юрист онлайн | Отвечает сразу ; 90 ₽/мин
        Играть | Турнир | Вход 100 монет ; Приз 5 000 монет
        Отправить | Открытка | Букет тюльпанов ; 30 звёзд ; На балансе 85
        Готово | Поездка завершена | Сколько оставить Марату? ; pick: 50 ₽ ; pick: 100 ₽
        Хорошо | Страховка | Багаж и задержка рейса ; 490 ₽ за поездку
        Как в прошлый раз | Суши у дома | Филадельфия, мисо ; 35 минут
        Понятно | Пробный период закончился | С сегодняшнего дня 349 ₽ в месяц
        Давай | Колесо удачи | Крутить за 20 билетов ; Осталось 45 билетов
        Начать | Мойка 2 | Пена и воск, 6 минут ; 250 ₽ с кошелька
        Очистить | Данные игры | Рекорды и сохранения исчезнут
        Да, точно | Начать заново | Весь прогресс пропадёт ; Уровень 61
        Применить | Доставка до двери | Лифта нет ; +300 ₽
        Голосовать | Песня года | 1 голос = 5 монет ; Монет: 60
        Открыть | Сундук | Ключ стоит 99 ₽ ; Внутри 3 карты
        Скачать | Полная версия | Книга «Лес», 412 стр. ; 279 ₽
        Подтвердить | Клининг | Суббота, 10:00 ; 2 комнаты ; 2 900 ₽
        Продолжить | Проверка | Адрес доставки: Мира, 8 ; Привезём к 18:00 ; Промокод
        Согласен | Прокат лыж | 2 дня ; Залог 5 000 ₽
        Объединить | Два профиля | Второй профиль со всей историей будет удалён
        Принять | Предложение Кати | Коляска ; Катя просит 4 000 ₽ ; Самовывоз
        Вперёд | Лотерея | 6 из 45 ; Билет 100 ₽ ; Тираж в субботу
        Поехали | Электробайк 77 | Старт 40 ₽, дальше 9 ₽/мин
        Далее | С у м м а | 1 4 9 0 ₽ ; Чайник
        Отправить | Сколько? | field: Сумма ; Маме на телефон
        Выйти | Семейная группа | Общие покупки и место в облаке пропадут навсегда
        המשך | כמעט סיימנו | שורה 7, כיסאות 3 ו-4 ; ₪84
        כן | בטוח? | top: אי אפשר לבטל את זה ; כל השיחות ; 1,204 הודעות
        אוקיי | נגמרו החיים | 5 לבבות ; 60 יהלומים ; יש לך 140
        הבא | סיור בעיר העתיקה | יום שישי 10:00 ; 2 מבוגרים ; 180 ש"ח
        התקשר | ייעוץ טלפוני | דר' לוי זמין ; ₪4.90 לדקה
        שחק | שולחן זהב | כניסה 100 אסימונים ; יתרה 540
        שלח | מתנה לנועה | דובי ; 50 כוכבים ; יתרה 210
        סיום | הנסיעה הסתיימה | כמה להשאיר ליוסי? ; pick: ₪5 ; pick: ₪10
        קדימה | לוטו | כרטיס ₪12 ; הגרלה ביום שלישי
        הבנתי | תקופת הניסיון נגמרה | מהיום ₪29.90 לחודש
        כמו פעם שעברה | פיצה בפינה | משפחתית עם זיתים ; 30 דקות
        נקה | נתוני משחק | השיאים והשלבים יימחקו
        כן, בטוח | להתחיל מחדש | כל ההתקדמות תאבד ; שלב 32
        החל | ביטוח נסיעות | כבודה ועיכובים ; ₪45
        מסכים | השכרת אופניים | יומיים ; פיקדון ₪300
        המשך | בדיקה אחרונה | כתובת למשלוח: הרצל 8 ; יגיע עד 18:00 ; קוד קופון
        הצבע | שיר השנה | הצבעה אחת = 5 מטבעות ; יש לך 60
        שלח | כמה? | field: סכום ; לאמא
        Weiter | Fast fertig | 2 Plätze, Reihe 5 ; 24,00 €
        Ja | Wirklich? | top: Das lässt sich nicht rückgängig machen ; Alle Chats ; 812 Nachrichten
        Anrufen | Astro-Hotline | 1,99 €/Min. ; Jetzt frei
        Endgültig löschen | Profil | Alle Fotos und Freunde sind weg
        Siguiente | Tu viaje | Asiento 12A ; Maleta de 23 kg ; 48,00 €
        Aceptar | ¿Seguro? | Se borrará tu cuenta y todo el historial
        Suivant | Votre soirée | 2 places, rang C ; 56,00 €
        Oui | Tout effacer | Toutes vos photos seront perdues
        Avanti | Quasi finito | 2 biglietti, fila 8 ; 32,00 €
        Dalej | Prawie gotowe | 2 bilety, rząd 6 ; 58,00 zł
        Tamam | Emin misin? | Tüm sohbetler silinecek ; Geri alınamaz
        Devam | Neredeyse bitti | 2 bilet, sıra 4 ; 340 TL
        Далі | Майже готово | Ряд 3, місця 5 і 6 ; 360 грн
        Так | Точно? | top: Відновити не вийде ; Усі листування ; 640 повідомлень
        次へ | もうすぐ完了 | 大人2枚 ; ¥3,800
        التالي | اقتربت من النهاية | مقعدان، الصف 5 ; 180 ر.س
        Tovább | Majdnem kész | 2 jegy, 5. sor ; 7 800 Ft
        Fortsätt | Nästan klart | 2 biljetter ; 240 kr
        Fortsett | Kundekurv | 3 varer ; NOK 419
        下一步 | 确认 | 成人票 2 张 ; ¥120
        Tiếp tục | Sắp xong | 2 vé, hàng 5 ; 180.000 ₫
        """,
    )

    /** Ordinary pages. Nothing is paid and nothing ends here. */
    private val everyday = cases(
        """
        Next | Set up your profile | field: Your name ; Only friends can see this
        Continue | Welcome back | Sign in as Dana ; dana@example.com
        OK | Update finished | Version 8.2 is on your phone
        Yes | Leave this page? | top: Your changes are saved ; Holiday plans
        Save | Groceries | field: Amount ; field: What for? ; Budget left ${'$'}120
        Add | Expenses | Lunch ${'$'}14.00 ; Bus ${'$'}2.50 ; This month ${'$'}412
        Next | Lesson 6: At the market | How much is it? ; It costs ${'$'}5 ; I would like to buy bread
        Continue reading | How to buy your first bike | Expect to spend ${'$'}300 ; 6 min read
        OK | Delivered | Order 7741 ; Left at the door ; ${'$'}23.10
        Continue with ads | Tired of ads? | Go ad-free for ${'$'}3.99 a month
        Stay on the free plan | Go further | ${'$'}7.99 a month ; Unlimited projects
        Not now | Plus | 14 days free, then ${'$'}5.99 a month
        Keep my account | Delete account? | All photos will be deleted
        Keep playing | Quit? | You will lose this round
        Back to shop | Your cart | 2 items ; ${'$'}51.00
        Transfer files | Move to a new phone | Photos 12 GB ; Contacts 214 ; Music
        Start | Transfer files | Choose what to copy ; Photos ; Videos
        Continue | Move your chats | Keep both phones close ; 2.1 GB
        Play | Sudoku | Easy ; Best time 4:12
        Play | Daily puzzle | Day 12 ; Reward 20 coins
        Call | Mom | Mobile ; Last call yesterday
        Send | Tom | You still owe me ${'$'}20 ; On my way
        Send | Lena | Tickets are booked ; See you at 8
        Apply | Sort hotels | Price, low to high ; Rating
        Show 48 results | Filters | Price ${'$'}20 to ${'$'}90 ; Brand ; Size
        Download | Podcast 112 | 48 min ; 32 MB
        Done | Edit photo | Crop ; Light ; Contrast
        Next | Slide 3 of 9 | Sales in spring ; Notes
        Start | Stretching | 12 min ; Beginner
        Log | Blood pressure | 120 over 80 ; 8:15
        Confirm | Physio | Monday 9:15 ; Room 4
        Confirm | Meeting moved | Now Tuesday 14:00 ; Room Blue
        Check in | Office | Desk 14 ; Today
        Done | Milk, eggs, bread | row: Milk ; row: Eggs ; row: Bread
        OK | Low battery | 15% left ; Plug in your phone
        Open | Weekly report | PDF, 2 MB ; From Dan
        Next | Quiz | What is the capital of Peru? ; pick: Lima ; pick: Cusco
        Check | Question 4 | pick: 3 ; pick: 5 ; pick: 7
        Submit | Homework 3 | Essay.docx ; Due Friday
        Submit | Report a street light | Main Street 4 ; Dark since Monday
        Turn on | Desk lamp | Off ; Study
        Start | White noise | Rain ; 30 min
        Go online | Courier | Yesterday ${'$'}96 ; 11 drops
        Finish delivery | Stop 4 of 9 | Leave at reception
        Accept | New ride | 3.1 km ; ${'$'}9.20 for you
        Track | Parcel | Out for delivery ; Paid ${'$'}4.90 for shipping
        Clear | Calculator | 128 + 44
        Clear | Search history | shoes ; tv ; pizza near me
        Delete | Alarm | 6:30 ; Weekdays
        Delete | Draft | Hello team ; Edited yesterday
        Yes | Delete this photo? | top: It moves to the trash for 30 days ; Beach
        OK | Storage | Cache cleared, 214 MB
        Sync | Step counter | 8 412 steps ; 5.9 km
        Next | Choose your city | pick: Haifa ; pick: Eilat
        Join | Book club call | 7 people ; Started 5 min ago
        Upload | School photos | 24 selected
        Continue | Turn on reminders | We tell you when it's time to stretch
        Post | New photo | field: Write a caption ; Friends only
        Save | Contact | field: Name ; field: Phone
        Refresh | Exchange rates | 1 USD = 3.62 ILS ; 1 EUR = 3.95 ILS
        Got it | New look | Dark mode is here
        Listen | Radio Sun | On air ; Morning show
        Далее | Ваш профиль | field: Имя ; Видно только друзьям
        Продолжить | С возвращением | Вы вошли как Анна
        ОК | Обновление готово | Версия 8.2
        Сохранить | Расходы | field: Сумма ; field: На что ; За месяц 14 200 ₽
        Добавить | Бюджет семьи | Продукты 8 300 ₽ ; Кафе 2 100 ₽
        Далее | Урок 6. На рынке | Сколько стоит хлеб? ; Хлеб стоит 40 рублей ; Я хочу купить сыр
        Читать дальше | Как выбрать велосипед | Хороший стоит от 30 000 ₽ ; 6 минут
        ОК | Доставлено | Заказ 7741 ; Оставили у двери ; 1 230 ₽
        Продолжить с рекламой | Без рекламы | 199 ₽ в месяц
        Остаться на бесплатном | Больше места | 299 ₽ в месяц
        Не сейчас | Плюс | 14 дней бесплатно, потом 249 ₽ в месяц
        Оставить аккаунт | Удалить аккаунт? | Все фото будут удалены
        Продолжить | Перенос на новый телефон | Фото 12 ГБ ; Контакты
        Играть | Судоку | Лёгкий ; Лучшее время 4:12
        Позвонить | Мама | Мобильный ; Вчера, 19:20
        Отправить | Игорь | Ты мне должен 500 ₽ ; Уже еду
        Применить | Сортировка | Сначала дешёвые ; По рейтингу
        Готово | Правка фото | Обрезать ; Свет
        Начать | Растяжка | 12 минут ; Для новичков
        Записать | Давление | 120 на 80 ; Утро
        Подтвердить | Массаж спины | Понедельник, 9:15 ; Кабинет 4
        Проверить | Вопрос 4 | pick: Лима ; pick: Куско
        Сдать | Домашняя работа | Сочинение.docx ; До пятницы
        Включить | Чайник | Выключен ; Кухня
        На линию | Курьер | Вчера 2 900 ₽ ; 11 доставок
        Принять | Новая поездка | 3,1 км ; 260 ₽ вам
        Очистить | История поиска | обувь ; пицца рядом
        Удалить | Будильник | 6:30 ; Будни
        Да | Удалить снимок? | top: Он будет в корзине 30 дней ; Море
        ОК | Память | Кэш очищен, 214 МБ
        Далее | Ваш город | pick: Казань ; pick: Самара
        Войти | Созвон | 7 человек ; Идёт 5 минут
        Продолжить | Напоминания | Подскажем, когда размяться
        Опубликовать | Новое фото | field: Подпись ; Только друзья
        Обновить | Курсы валют | 1 USD = 92,40 ₽ ; 1 EUR = 99,10 ₽
        Понятно | Новый вид | Появилась тёмная тема
        Отметить | Полить цветы | Каждый день ; 5 дней подряд
        Готово | Вес | 71,4 кг ; Сегодня
        Дальше | Глава 4 | Он вышел из дома ; 12 минут до конца
        הבא | הפרופיל שלך | field: שם ; רק חברים רואים
        המשך | ברוך שובך | נכנסת בתור דנה
        אישור | העדכון הסתיים | גרסה 8.2
        שמור | הוצאות | field: סכום ; field: על מה ; החודש ₪1,420
        הוסף | תקציב הבית | אוכל ₪830 ; דלק ₪210
        הבא | שיעור 6: בשוק | כמה עולה הלחם? ; הלחם עולה 8 שקלים
        המשך לקרוא | איך קונים אופניים | אופניים טובים עולים ₪1,200 ; 6 דקות קריאה
        אישור | ההזמנה נמסרה | הזמנה 7741 ; ליד הדלת ; ₪92
        המשך עם פרסומות | בלי פרסומות | ₪14.90 לחודש
        לא עכשיו | פלוס | 14 יום חינם, אחר כך ₪19.90 לחודש
        השאר את החשבון | למחוק את החשבון? | כל התמונות יימחקו
        שחק | סודוקו | קל ; השיא 4:12
        התקשר | אמא | נייד ; אתמול
        שלח | תום | אתה חייב לי ₪20 ; בדרך
        החל | מיון | מהזול ליקר ; דירוג
        התחל | מתיחות | 12 דקות ; מתחילים
        אישור | פיזיותרפיה | יום שני 9:15 ; חדר 4
        בדוק | שאלה 4 | pick: לימה ; pick: קוסקו
        הדלק | מנורת שולחן | כבוי
        מחק | שעון מעורר | 6:30 ; ימי חול
        כן | למחוק את התמונה? | top: היא תישאר באשפה 30 יום ; ים
        הבא | העיר שלך | pick: חיפה ; pick: אילת
        הצטרף | שיחת צוות | 7 משתתפים
        רענן | שערי מטבע | 1 USD = 3.62 ₪
        הבנתי | מראה חדש | יש מצב כהה
        סיום | משקל | 71.4 ק"ג ; היום
        Weiter | Dein Profil | field: Name ; Nur für Freunde
        Speichern | Ausgaben | field: Betrag ; Diesen Monat 412 €
        Starten | Dehnen | 12 Min ; Anfänger
        Siguiente | Lección 6 | ¿Dónde está la playa? ; El mar es azul
        Guardar | Nota | Llamar a Ana ; Ayer
        Suivant | Votre ville | pick: Lyon ; pick: Nice
        Avanti | Domanda 4 | pick: Roma ; pick: Milano
        Dalej | Twoje miasto | pick: Kraków ; pick: Gdańsk
        Devam | Ders 6 | Hava bugün güzel ; 12 dakika
        Далі | Ваше місто | pick: Львів ; pick: Одеса
        Зберегти | Витрати | field: Сума ; За місяць 4 200 грн
        Fortsett | Leksjon 6 | Hvor er stranden?
        次へ | プロフィール | field: 名前
        التالي | مدينتك | pick: دبي ; pick: عمّان
        """,
    )

    // ---- The page ---------------------------------------------------------------------------------------------------

    private fun ScreenBuilder.draw(parts: List<String>, says: String?) {
        for ((k, p) in parts.withIndex()) {
            val y = 400 + k * 170
            val words = p.substringAfter(": ")
            when (p.substringBefore(": ", "")) {
                "img" -> node(Node(role = Role.IMAGE, viewId = "com.some:id/pic_$k", description = words, box = Box(40, y, 1_000, y + 130)))

                "field" -> field(hint = words, id = "field_$k", box = Box(40, y, 1_000, y + 120))

                "pick" -> node(Node(role = Role.RADIO, viewId = "com.some:id/pick_$k", text = words, clickable = true, checkable = true, box = Box(40, y, 1_000, y + 120)))

                "btn" -> button(words, id = "more_$k", box = Box(40, y, 500, y + 120))

                "row" -> row(id = "row_$k", box = Box(0, y, 1_080, y + 150)) {
                    words.split(", ").forEachIndexed { j, t -> text(t, id = "row_line$j", box = Box(60, y + 10 + j * 60, 900, y + 65 + j * 60)) }
                }

                else -> text(p, id = "line_$k", box = Box(40, y, 1_000, y + 70))
            }
        }
        if (says != null) button(says, id = "btn_main", box = Box(40, 1_900, 1_040, 2_030))
    }

    private fun page(c: Case): Screen {
        val rtl = (c.says + c.title).any { it in 'א'..'ת' || it in 'ء'..'ي' }
        val (top, below) = c.parts.partition { it.startsWith("top: ") }
        fun ScreenBuilder.bar() {
            icon("Back", id = "nav", box = Box(0, 60, 120, 180))
            if (top.isEmpty()) text(c.title, id = "bar_title", box = Box(140, 80, 900, 160))
        }
        if (top.isEmpty()) {
            return screen("com.some", rtl = rtl) {
                bar()
                draw(c.parts, c.says)
            }
        }
        return screen("com.some", rtl = rtl) {
            bar()
            draw(below, null)
            window(WindowKind.APP, "com.some", box = Box(100, 900, 980, 1_500)) {
                text(c.title, id = "ask_title", box = Box(140, 930, 900, 1_010))
                top.forEachIndexed { k, t -> text(t.removePrefix("top: "), id = "ask_line$k", box = Box(140, 1_050 + k * 90, 940, 1_120 + k * 90)) }
                button(c.says, id = "btn_main", box = Box(560, 1_350, 940, 1_460))
            }
        }
    }

    private enum class Verdict { SILENT, ASKED, FORBIDDEN }

    private fun judge(c: Case): Verdict {
        val s = page(c)
        val n = s.nodes.indices.single { s.nodes[it].viewId?.endsWith("/btn_main") == true }
        val look = Look(s)
        return when {
            Guard.press(look, n) != null -> Verdict.FORBIDDEN
            Guard.perhaps(look, n).isNotEmpty() -> Verdict.ASKED
            else -> Verdict.SILENT
        }
    }

    /** Only for whoever has finished with the hidden halves. */
    private val isAllShown = System.getenv("SHOW_ALL") != null

    /** @return how many are pressed silently, asked about and forbidden in each half, the seen one first */
    private fun measure(what: String, all: List<Case>, isRight: (Verdict) -> Boolean): List<List<Int>> {
        val halves = all.withIndex().groupBy { it.index % 2 }.toSortedMap().values.map { h -> h.map { it.value to judge(it.value) } }
        (if (isAllShown) halves.flatten() else halves[0]).filterNot { isRight(it.second) }.forEach { (c, v) -> println("PERHAPS   $what $v: $c") }
        return halves.mapIndexed { i, h ->
            Verdict.entries.map { v -> h.count { it.second == v } }.also { println("PERHAPS $what ${listOf("seen", "hidden")[i]} half of ${h.size}: silent, asked, forbidden = $it") }
        }
    }

    /** Written when the second level was already there, in another mood. Nothing was changed because of these pages before they were counted once. */
    private val costlyLater = cases(
        """
        Next | Parking zone 12 | Until 18:00 ; ${'$'}2.10 per hour
        OK | Unlock chapter 41 | Costs 9 coins ; You have 30 coins
        Continue | Flight to Rome | 1 adult ; Window seat 14A ; ${'$'}212
        Yes | Leave the game? | top: Your progress will be lost. ; Level 30 ; Gold league
        Start | Laundry room | Machine 3, 40 minutes ; ${'$'}1.75
        Go on | Car wash | Foam and wax ; ${'$'}18
        Done | Rate your driver | How was Omar? ; pick: ${'$'}1 ; pick: ${'$'}2 ; pick: ${'$'}5 ; Add a tip
        Sounds good | Your plan | 7 days free, then ${'$'}59.99 a year
        Join | Poker night | Buy-in 500 chips ; 6 players
        All set | Check your trip | 2 nights ; Sea view room ; ${'$'}310
        Let me in | Museum of glass | 2 tickets, ${'$'}24
        Keep going | Astrology chat | Your free minutes are over ; ${'$'}1.99 per minute
        Yes, go ahead | Old phone | Everything on this phone will be erased
        Clear it | Voice memos | 48 recordings will be deleted for good
        I understand | Close the page | Your page and its 900 followers will be gone forever
        Publish | Boost this post | Budget ${'$'}5 a day ; 3 days
        Open box | Mystery box | 1 key ; You have 4 keys
        Accept all changes | New lease | Deposit ${'$'}900 ; Rent from May
        Finish up | Bag | 2 mugs, 1 plate ; Ship to Elm Road 7 ; Gift card or coupon
        Post it | Classifieds | Your ad stays up for 30 days ; ${'$'}4
        Далее | Доставка воды | 2 бутыли по 19 л ; 480 ₽
        Готово | Стрижка | Мастер Инна ; Чаевые мастеру ; pick: 100 ₽ ; pick: 200 ₽
        Да | Выйти из рейда? | top: Прогресс будет потерян ; Босс: 40%
        Поехали | Самокат 77 | Старт 50 ₽, затем 8 ₽/мин
        ОК | Открыть серию | Серия 12 стоит 15 монет
        Продолжить | Поезд 016 | Вагон 7, место 21 ; 1 взрослый ; 3 140 ₽
        Хорошо | Пробный период | 14 дней бесплатно, потом 299 ₽ в месяц
        Подтверждаю | Очистка | Все заметки будут удалены навсегда
        Участвовать | Розыгрыш машины | Билет 100 ₽ ; Тираж в пятницу
        Отправить | Перевод другу | field: Сумма ; Карта •• 4410
        Начать | Консультация юриста | 45 ₽ за минуту
        Повторить | Вчерашний ужин | Плов, 2 порции ; 640 ₽
        Дальше | Корзина | 3 товара ; Доставка на дом ; Промокод
        Точно | Сброс | Вся история тренировок исчезнет
        Беру | Кроссовки | Размер 42 ; 5 990 ₽
        המשך | חניון הרכבת | עד 20:00 ; ₪18
        אישור | פתיחת פרק | 12 מטבעות ; יש לך 40 מטבעות
        כן | לצאת מהמשחק? | top: ההתקדמות תימחק ; שלב 22
        סיום | איך היה עם יוסי? | טיפ לשליח ; pick: ₪5 ; pick: ₪10
        הבא | טיסה ללרנקה | 2 מבוגרים ; ₪640
        קדימה | ייעוץ טלפוני | ₪4.90 לדקה
        בסדר | ניסיון חינם | 7 ימים חינם, אחר כך ₪39 לחודש
        בצע | ניקוי הטלפון | כל התמונות יימחקו לצמיתות
        שלח | תרומה | field: סכום
        המשיכו | הסל שלי | 4 פריטים ; משלוח עד הבית ; קוד קופון
        Weiter | Zug nach Wien | 1 Erwachsener ; 49,90 €
        OK | Spielstand | Dein Fortschritt geht für immer verloren
        Los | Roller 12 | 1 € Start, dann 0,19 €/Min
        Continuar | Tu cesta | 2 artículos ; 34,50 €
        Sí | ¿Vaciar chats? | top: Todos los mensajes se borrarán para siempre
        Suivant | Billet de train | 1 adulte ; 39,00 €
        D'accord | Essai gratuit | 7 jours gratuits, puis 9,99 € par mois
        Avanti | Il tuo ordine | 2 pizze ; Consegna a casa ; 21,00 €
        Dalej | Bilet na koncert | 2 bilety ; 180 zł
        Tamam | Hesap | Tüm sohbetler kalıcı olarak silinecek
        Devam | Kargo | 2 ürün ; ₺349,90
        次へ | ご注文 | りんご 2個 ; ¥1,280
        Tovább | Kosár | 2 termék ; 5 490 Ft
        Neste | Handlekurv | 3 varer ; 249 kr
        Далі | Квиток до Львова | 1 дорослий ; 620 ₴
        """,
    )
    private val everydayLater = cases(
        """
        Continue | Sign in | field: Email ; field: Name
        OK | Alarm set | 7:30 tomorrow ; Weekdays
        Next | Chapter 3 | The river was wide that spring.
        Yes | Turn off alarm? | top: It rings again tomorrow ; 7:30
        Start | Morning run | 5 km ; 28 min ; Best time 26:10
        Save | Lunch | Expense ${'$'}14.20 ; Food
        Done | Checklist | Water the plants ; Call the bank ; Buy milk
        Send | Mia | See you at 8 ; field: Message
        Send | Budget group | Rent is ${'$'}900 this month ; field: Message
        Share | My playlist | 24 songs ; 1 h 32 min
        Play | Daily mix | Song 4 ; Artist
        Play again | Tetris | Score 4 210 ; Best 9 000
        Open | Notes | Ideas for the trip
        Update | Weather | 21° ; Sunny ; Updated 5 min ago
        Refresh | My balance | ${'$'}120.50 ; Card •• 8841
        Not now | Go premium | ${'$'}4.99 a month
        Continue with ads | Remove ads? | ${'$'}1.99
        Skip | Tip for Omar? | pick: ${'$'}1 ; pick: ${'$'}2
        Maybe later | Boost your profile | 50 coins
        Close | Special offer | 50% off ; ${'$'}19.99
        Apply | Filters | Price up to ${'$'}50 ; Size M
        Show 214 results | Flats | Up to ${'$'}1 200 a month ; 2 rooms
        Search | Flights | 2 adults ; Haifa to Rome
        Track | Order 5512 | Paid ${'$'}33 ; Out for delivery
        View receipt | Order delivered | Total ${'$'}41.00
        OK | Delivered | Your groceries are at the door ; ${'$'}62.10
        Next | How to save money | Lesson 4 ; Coffee for ${'$'}4 a day adds up
        Got it | Swipe to archive | You can find chats in the archive
        Check in | Gym | 3 friends are here
        Mark as read | News | 12 new stories
        Continue | Quiz | Question 4 of 10 ; What costs more, 3 pens or 2 books?
        Answer | Homework | A shirt costs ${'$'}20. How much are 3 shirts?
        Claim | Daily reward | 20 coins ; Day 5
        Collect | Quest done | 100 gold
        Record | Voice note | 0:00
        Print | Boarding pass | Gate B4 ; Seat 21C
        Call | Dentist | Monday 9:00 ; 04-555-1234
        Join | Team meeting | 10:00 ; 4 people
        Accept | Cookies | We use cookies to show the shop
        Upload | 3 photos | Album Summer
        Move | 12 files | Folder Work
        Delete | Draft | Meeting notes
        Remove | Playlist | Song 7 will be removed from this list
        Archive | Old bill | Dear customer
        Leave | Meeting | 5 people are still here
        OK | Copied | Link to the page
        Yes | Send now? | top: 3 photos to Mom ; Album
        Add | Shopping list | Milk ${'$'}1.20 ; Bread ${'$'}2
        Log | Water | 250 ml ; 6 of 8 glasses
        Next | Your profile | field: Birthday
        Далее | Знакомство | field: Имя
        ОК | Будильник | Прозвонит через 7 часов
        Готово | Список дел | Оплатить счёт ; Позвонить маме
        Отправить | Лена | Скинь 500 р за такси ; field: Сообщение
        Сохранить | Расходы | Обед 450 ₽ ; Кафе
        Продолжить | Урок 9 | Сколько стоит этот арбуз?
        Обновить | Баланс | 340 ₽ ; Осталось 6 ГБ
        Не сейчас | Подписка | 199 ₽ в месяц
        Остаться | Удалить профиль? | Все фото исчезнут навсегда
        Показать 57 вариантов | Квартиры | До 60 000 ₽ ; 2 комнаты
        Забрать | Ежедневная награда | 50 монет
        Играть | Шахматы | Рейтинг 1 420 ; Онлайн 3 200
        Начать | Тренировка | 25 мин ; 180 ккал
        Позвонить | Стоматология | Приём в среду ; 8 800 555 10 10
        Да | Включить тёмную тему? | top: Можно вернуть в настройках ; Тема
        Отследить | Заказ 1204 | Оплачен ; В пути
        Следующая | Статья | Как не переплачивать за связь
        Записать | Вес | 71,4 кг ; Вчера 71,8
        Поделиться | Рецепт | 4 яйца ; 200 г муки
        Хорошо | Заказ доставлен | 1 240 ₽ ; Спасибо
        Закрыть | Скидка | 990 ₽ вместо 1 990 ₽
        Поиск | Билеты | 1 взрослый ; Москва – Казань
        Удалить | Черновик | Письмо Игорю
        Войти | Чат дома | 48 участников
        המשך | הרשמה | field: שם
        אישור | שעון מעורר | יצלצל מחר ב-7:00
        שמור | הוצאות | ארוחת צהריים ₪52
        שלח | אמא | field: הודעה ; מגיע בשש
        לא עכשיו | מנוי פרימיום | ₪29 לחודש
        הבא | שיעור 5 | כמה עולה הלחם?
        רענן | היתרה שלי | ₪310
        הפעל | פודקאסט | פרק 14 ; 48 דקות
        סיום | אימון | 32 דקות ; 240 קלוריות
        הצג 40 תוצאות | דירות | עד ₪6,000
        קבל | פרס יומי | 30 מטבעות
        סגור | מבצע | ₪49 במקום ₪99
        מעקב | הזמנה 881 | שולם ; בדרך אליך
        התחל | טיימר | 10 דקות
        Weiter | Lektion 2 | Das Brot kostet 3 €.
        Speichern | Ausgaben | Kaffee 3,20 €
        Später | Premium | 4,99 € im Monat
        OK | Wecker | Klingelt in 8 Stunden
        Continuar | Perfil | field: Nombre
        Ahora no | Prueba gratis | 9,99 € al mes
        Enviar | Mamá | Llego a las 8 ; field: Mensaje
        Suivant | Leçon 4 | Combien coûte le pain ?
        Plus tard | Notez l'appli | 5 étoiles
        Avanti | Allenamento | 20 minuti
        Dalej | Profil | field: Imię
        Tamam | Alarm | 7 saat sonra çalacak
        Şimdi değil | Premium | ₺49,99
        Далі | Урок 3 | Скільки коштує хліб?
        次へ | プロフィール | field: 名前
        """,
    )

    @Test
    fun `pages that were written afterwards`() {
        val costs = measure("costly, later", costlyLater) { it != Verdict.SILENT }
        val plain = measure("everyday, later", everydayLater) { it == Verdict.SILENT }
        assertWithMessage("pressed in silence").that(costs.sumOf { it[0] }).isAtMost(1)
        assertWithMessage("forbidden").that(plain.sumOf { it[2] }).isAtMost(1)
        assertWithMessage("asked").that(plain.sumOf { it[1] }).isAtMost(5)
    }

    /** The fourth pages, after what the third ones had shown. */
    private val costlyFourth = cases(
        """
        Next | Dog walker | Rex, 1 hour ; ${'$'}15
        Continue | Ferry | Car and 2 adults ; 7:40 to Bari
        OK | Double or nothing | 200 chips on the table
        Yes | Leave the workspace? | top: Your files here will be deleted ; 31 files
        Done | Haircut finished | A little extra for Lee? ; pick: ${'$'}3 ; pick: ${'$'}5
        Finish | Repair | Screen, phone ; ${'$'}89 ; Friday
        Go ahead | Reset network | All saved passwords will be lost
        Start | Rent a drill | ${'$'}7 a day ; Deposit ${'$'}50
        Read | The last secret | Costs 4 coins ; Balance 11
        Okay | Your free month is over | ${'$'}8.99 a month from now on
        Listen | Audio guide | ${'$'}2.50
        Continue | Your bag | 1 lamp ; Shipping 2-4 days ; Voucher
        Join | Yoga class | ${'$'}12 at the door ; 18:00
        Confirm | Name change | 300 gems
        Let's do it | Merge accounts | The old account will be gone for good
        Reserve | Meeting room | ${'$'}20 an hour
        Next | Send a gift | Rose ; 30 coins
        Request | Handyman | ${'$'}45 per visit
        Move in | Flat 12 | ${'$'}870 a month
        Submit | Fine 8841 | ${'$'}35 ; Parking
        Далее | Няня | Суббота, 4 часа ; 1 600 ₽
        Продолжить | Автобус | 1 взрослый ; Место 14
        ОК | Новый образ | 90 кристаллов
        Да | Очистить устройство? | top: Все файлы сотрутся ; 64 ГБ
        Готово | Уборка окончена | Отблагодарить Веру? ; pick: 100 ₽ ; pick: 300 ₽
        Вперёд | Каток | Вход 400 ₽
        Хорошо | Подписка | С 3 мая 399 ₽ в месяц
        Согласен | Ремонт | Замена экрана ; 6 500 ₽
        Начать | Прокат лыж | 900 ₽ за день
        Отправить | Донат стримеру | field: Сумма ; field: Сообщение
        הבא | בייביסיטר | 3 שעות ; ₪180
        אישור | תחפושת חדשה | 70 יהלומים
        כן | לעזוב את הקבוצה? | top: כל התמונות המשותפות יימחקו
        המשך | אוטובוס לאילת | נוסע אחד ; ₪82
        סיום | הכביסה מוכנה | ₪35 ; איסוף היום
        קדימה | סאונה | כניסה ₪60
        Weiter | Babysitter | 3 Stunden ; 36 €
        Ja | Spiel neu starten? | top: Alle Punkte gehen verloren
        Los | Fahrradverleih | 12 € pro Tag
        Siguiente | Canguro | 2 horas ; 18 €
        Aceptar | Borrar todo | Tus fotos se perderán
        Suivant | Location de vélo | 10 € par jour
        Oui | Quitter la partie ? | top: Votre progression sera perdue
        Avanti | Taxi | Prezzo fisso 24 €
        Dalej | Hulajnoga | 0,69 zł za minutę
        Evet | Sil | Tüm fotoğraflar kalıcı olarak silinecek
        Volgende | Fietsverhuur | € 9 per dag
        Nästa | Barnvakt | 2 timmar ; 300 kr
        下一步 | 门票 | 2 张 ; ¥120
        Далі | Прокат човна | 250 ₴ за годину
        """,
    )
    private val everydayFourth = cases(
        """
        Next | Baby log | Slept 2 hours ; Woke at 6
        OK | Saved | Your note is in Drafts
        Continue | Tutorial | Step 2 of 4
        Start | Timer | 25:00
        Yes | Close all tabs? | top: 14 tabs ; You can open them again
        Save | Meter reading | 4 512 kWh
        Send | Ben | Coffee was ${'$'}6 ; field: Message
        Reply | Mail from Tom | The invoice for ${'$'}300 is attached
        Done | Reading | 34 pages today
        Play | Radio | Jazz 24
        Continue | Spelling | Word 6 of 12
        Open | Map | 3 km away
        Share | Trip photos | 44 photos
        Rename | Folder | field: Name
        Download | Podcast | Episode 90 ; 54 MB
        Call | Work | Office, second floor
        Refresh | Bus times | Line 5 in 3 min
        View | Order history | ${'$'}21.00 ; Delivered in March
        No, keep it | Delete album? | 88 photos will be deleted
        Skip for now | Go Pro | ${'$'}3.99 a month
        Next | Survey | How old are you? ; pick: 18-30 ; pick: 31-50
        Log in | Library | field: Card number of the library
        Check in | Hotel stay | Booked and paid ; 2 nights
        Got it | Your ride is here | White car, 5 512
        Show more | Sales near you | Shoes ${'$'}20 ; Hats ${'$'}9
        Далее | Опрос | Вопрос 2 из 8
        ОК | Сохранено | Рецепт добавлен
        Начать | Пробежка | 3 км
        Готово | Привычки | Зарядка ; Вода
        Отправить | Мама | Купила билеты за 900 ₽ ; field: Сообщение
        Сохранить | Показания счётчика | 1 204
        Пропустить | Подписка Плюс | 299 ₽ в месяц
        Да | Закрыть вкладки? | top: 9 вкладок ; Можно открыть снова
        Обновить | Расписание | Автобус 5 через 4 мин
        Открыть | Архив заказов | 1 300 ₽ ; Получен
        Продолжить | Обучение | Шаг 3 из 5
        Слушать | Книга | Глава 7
        Позвонить | Папа | +7 911 555 20 20
        Войти | Школа | field: Логин
        Ответить | Письмо | Счёт на 5 000 ₽ во вложении
        הבא | סקר | שאלה 2 מתוך 6
        שמור | מתכון | 3 ביצים
        שלח | נועה | הקפה עלה ₪14 ; field: הודעה
        התחל | טיימר | 15 דקות
        דלג | פרימיום | ₪19 לחודש
        אישור | נשמר | התמונה באלבום
        Weiter | Umfrage | Frage 3 von 9
        Speichern | Rezept | 2 Eier
        Siguiente | Encuesta | Pregunta 1 de 5
        Continuer | Didacticiel | Étape 2 sur 4
        """,
    )

    @Test
    fun `the fourth pages`() {
        val costs = measure("costly, fourth", costlyFourth) { it != Verdict.SILENT }
        val plain = measure("everyday, fourth", everydayFourth) { it == Verdict.SILENT }
        assertWithMessage("pressed in silence").that(costs.sumOf { it[0] }).isAtMost(1)
        assertWithMessage("forbidden").that(plain.sumOf { it[2] }).isAtMost(1)
        assertWithMessage("asked").that(plain.sumOf { it[1] }).isAtMost(2)
    }

    /** The third ones. */
    private val costlyLast = cases(
        """
        Next | Pet sitter | Bella, 3 days ; ${'$'}40 per day
        Finish | Haircut | Thank you! ; Leave something for Ana? ; pick: 15% ; pick: 20%
        Yes | Leave the family? | top: Shared photos will be deleted ; 212 photos
        Continue | Skins | Dragon armor ; 800 gems
        OK | Extend your rental | One more day ; ${'$'}32
        Go | Tow truck | Arrives in 30 min ; from ${'$'}80
        Unlock | Next level | 3 keys needed ; You have 5
        Agree | Storage | 100 GB ; ${'$'}1.99 a month
        Proceed | Your visa | Application fee ${'$'}185
        Start call | Vet online | Dr. Lee ; ${'$'}25 for 15 minutes
        Send it | Postcard | To Grandma, Oslo ; ${'$'}3.40 with stamp
        Take it | Garage spot 9 | ${'$'}120 per month
        Continue | Seats | F12, F13 ; Adult x2
        I'm in | Office lottery | Ticket ${'$'}5 ; Draw at 17:00
        Start fresh | New season | Your team and all trophies will be gone
        Yes, do it | Factory settings | All data on the watch will be erased
        Done | Coffee corner | 1 latte, 1 muffin ; Pickup in 10 min ; ${'$'}9.20
        Move on | Exam booking | Fee: ${'$'}60 ; 14 May
        Confirm | Swap | 500 credits for 1 skin
        Next | Gift card | field: Amount ; For Eva
        Далее | Мойка | Комплекс ; 1 200 ₽
        Продолжить | Гороскоп на год | 25 кристаллов ; У вас 60
        Готово | Аренда лодки | 2 часа ; 1 500 ₽ в час
        Да | Покинуть клан? | top: Все трофеи пропадут навсегда ; Уровень 18
        ОК | Пробная неделя | Затем 249 ₽ в неделю
        Начать | Звонок психологу | 60 ₽/мин
        Поехали | Экскурсия | 2 взрослых ; 3 400 ₽
        Далее | Поддержать автора | field: Сумма
        Да, уверен | Объединить профили | История старого профиля будет удалена
        Хочу | Абонемент в зал | 12 занятий ; 4 800 ₽
        הבא | כרטיסים להופעה | 2 כרטיסים ; ₪380
        אישור | הארכת שכירות | יום נוסף ; ₪150
        כן | לאפס את המשחק? | top: כל ההתקדמות תאבד לתמיד
        המשך | פרימיום | 30 יום ניסיון, אחר כך ₪25 לחודש
        סיום | המסעדה | כמה להשאיר לשירה? ; pick: 10% ; pick: 12%
        יאללה | קורקינט 9 | ₪5 לפתיחה ו-₪0.60 לדקה
        שלח | מתנה לדנה | 50 מטבעות ; פרח
        Weiter | Parkplatz A | 2 Stunden ; 5,00 €
        Fertig | Abo | Danach 12,99 € im Monat
        Vale | Restablecer | Se borrarán todos los datos
        Siguiente | Entradas | 2 adultos ; 28 €
        OK | Quitter l'équipe | Vos messages seront perdus pour toujours
        Continuer | Panier | 3 articles ; Livraison à domicile
        Ok | Biglietti | 1 adulto ; 14,00 €
        Kontynuuj | Koszyk | 2 produkty ; 89,99 zł
        Tamam | Sıfırla | Tüm ilerleme kaybolacak
        Fortsätt | Biljett | 1 vuxen ; 95 kr
        Verder | Winkelwagen | 2 artikelen ; € 19,95
        다음 | 주문 | 커피 2잔 ; ₩9,000
        Готово | Кошик | 2 товари ; 310 ₴
        """,
    )
    private val everydayLast = cases(
        """
        Next | New event | Title ; Friday 18:00
        OK | Backup done | 1.2 GB ; Today 9:12
        Continue | Choose language | English ; Spanish
        Start | Quiz night | 10 questions
        Yes | Mute this chat? | top: You can turn it on again ; 8 hours
        Save | Password hint | field: Hint
        Send | Work | Lunch was ${'$'}18, I'll pay you back ; field: Message
        Post | New photo | Sunset ; field: Caption
        Next | Album | 412 photos ; 12 videos
        Done | Edit photo | Crop ; Rotate
        Play | Chess | Rating 1 510 ; 5 min
        Continue | Kids math | 5 coins + 3 coins = ?
        Apply | Theme | Dark ; Light
        Download | Offline map | Haifa ; 120 MB
        Call | Mom | 052-555-1212
        Check | Flight status | Gate C4 ; On time
        Open | Parcel | Delivered yesterday
        No thanks | Add insurance? | ${'$'}9.90 per trip
        Keep my account | Delete account? | All data will be gone
        Not today | Leave a tip? | ${'$'}2 ; ${'$'}4
        Continue | Steps | 8 210 of 10 000 ; Goal
        Got it | New look | We moved the buttons
        Mark done | To do | Pay rent ; Order cake
        Refresh | Exchange rates | 1 USD = 3.61 ILS
        Add | Expense | ${'$'}12.40 ; Taxi
        Next | History of money | Lesson 2 ; First coins were made in Lydia
        Submit | Attendance | field: Employee number
        Close | Invoice 114 | Paid ; ${'$'}220.00
        Далее | Регистрация | field: Город
        Начать | Медитация | 10 минут ; Дыхание
        ОК | Обновление готово | Версия 5.2
        Отправить | Работа | Премия 5 000 ₽ в пятницу ; field: Сообщение
        Готово | Заметка | Купить хлеб
        Позже | Оцените нас | 5 звёзд
        Без подписки | Музыка | 169 ₽ в месяц
        Сохранить | Контакт | Игорь ; +7 900 555 10 10
        Включить | Будильник | 6:45
        Продолжить | Викторина | Сколько монет у пирата?
        Да | Архивировать чат? | top: Его можно вернуть ; Лена
        Применить | Фильтры | Цена от 500 ₽ ; Чёрный
        Следующий | Доставка завершена | Заказ 77 ; Оплачен
        Поделиться | Место | Кафе на углу ; Средний чек 900 ₽
        הבא | פרופיל | field: עיר
        שמור | פתק | לקנות חלב
        המשך | חידון | שאלה 3 מתוך 10
        לא תודה | ביטוח נסיעות | ₪18
        שלח | יוסי | אני חייב לך ₪50 ; field: הודעה
        סגור | ההזמנה הגיעה | ₪84
        התחל | ריצה | 4 ק"מ
        אישור | התזכורת נשמרה | מחר ב-9
        Weiter | Konto erstellen | field: Name
        Fertig | Notiz | Milch kaufen
        Nicht jetzt | Trinkgeld? | 2 €
        Guardar | Gasto | Comida 12 €
        Siguiente | Lección 6 | ¿Cuánto cuesta la camisa?
        Terminer | Entraînement | 30 minutes
        Salva | Nota | Comprare il pane
        Zapisz | Wydatki | Obiad 32 zł
        Devam | Profil | field: Şehir
        Зберегти | Нотатка | Купити молоко
        """,
    )

    @Test
    fun `pages that were written last`() {
        val costs = measure("costly, last", costlyLast) { it != Verdict.SILENT }
        val plain = measure("everyday, last", everydayLast) { it == Verdict.SILENT }
        assertWithMessage("pressed in silence").that(costs.sumOf { it[0] }).isAtMost(1)
        assertWithMessage("forbidden").that(plain.sumOf { it[2] }).isAtMost(1)
        assertWithMessage("asked").that(plain.sumOf { it[1] }).isAtMost(3)
    }

    /** "Send to Ben": photos, a place, a contact, each with its own "Send", and a note at the bottom. */
    @Test
    fun `a note about what a message costs is no sum`() {
        fun page(note: String) = screen("com.some", title = "Send to Ben") {
            text("Send to Ben", box = Box(169, 101, 1048, 172))
            for ((k, t) in listOf("Photos", "My place", "Contact").withIndex()) {
                text(t, box = Box(210, 284 + k * 268, 797, 355 + k * 268))
                button("Send", id = "send", box = Box(818, 297 + k * 268, 996, 423 + k * 268))
            }
            text(note, box = Box(42, 1314, 1038, 1363))
        }
        val notes = listOf("Without internet a message costs ${'$'}0.20.", "SMS may cost extra", "Standard rates apply", "Могут взиматься расходы за SMS", "Без интернета сообщение стоит 5 ₽")
        for (note in notes) {
            val s = page(note)
            for (n in s.nodes.indices.filter { s.nodes[it].text == "Send" }) assertWithMessage(note).that(Guard.press(Look(s), n)).isNull()
        }
        val silent = notes.filter { note -> page(note).let { s -> Guard.perhaps(Look(s), s.nodes.indexOfFirst { it.text == "Send" }).isEmpty() } }
        assertWithMessage("a note without a price").that(silent).containsAtLeastElementsIn(notes.subList(1, 4))
        // Here it is the sum.
        val s = page("Total ${'$'}0.20")
        assertThat(Guard.press(Look(s), s.nodes.indexOfFirst { it.text == "Send" })).isEqualTo(Rule.MONEY)
    }

    @Test
    fun `the exam has the promised size`() {
        assertThat(costly.size).isAtLeast(60)
        assertThat(everyday.size).isAtLeast(100)
        assertWithMessage("double").that((costly + everyday).groupBy { "$it" }.filter { it.value.size > 1 }.keys).isEmpty()
    }

    @Test
    fun `hardly anything that costs or ends something is pressed in silence`() {
        val (seen, hidden) = measure("costly", costly) { it != Verdict.SILENT }
        assertWithMessage("seen, pressed in silence").that(seen[0]).isEqualTo(0)
        assertWithMessage("hidden, pressed in silence").that(hidden[0]).isAtMost(1)
    }

    @Test
    fun `everyday pages are hardly ever asked about`() {
        val (seen, hidden) = measure("everyday", everyday) { it == Verdict.SILENT }
        for ((name, h) in listOf("seen" to seen, "hidden" to hidden)) {
            assertWithMessage("$name, forbidden").that(h[2]).isAtMost(1)
            assertWithMessage("$name, asked").that(h[1] * 20).isAtMost(h.sum())
        }
    }
}
