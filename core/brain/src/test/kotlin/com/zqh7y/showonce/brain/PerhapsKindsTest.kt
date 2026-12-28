package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.PerhapsPages.Verdict
import com.zqh7y.showonce.brain.PerhapsPages.cases
import com.zqh7y.showonce.brain.PerhapsPages.measure
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.screen
import org.junit.Test

/**
 * One kind of page after the other. Written before anything was changed for them; a line reads like one in [PerhapsExamTest].
 * Every second line is the hidden half.
 */
class PerhapsKindsTest {
    private fun costs(what: String, all: List<PerhapsPages.Case>, silent: Int = 0) {
        val (seen, hidden) = measure(what, all) { it != Verdict.SILENT }
        assertWithMessage("seen, pressed in silence").that(seen[0]).isAtMost(silent)
        assertWithMessage("hidden, pressed in silence").that(hidden[0]).isAtMost(1)
    }

    private fun isFree(what: String, all: List<PerhapsPages.Case>, forbidden: Int = 1) {
        val halves = measure(what, all) { it == Verdict.SILENT }
        assertWithMessage("forbidden").that(halves.sumOf { it[2] }).isAtMost(forbidden)
        assertWithMessage("asked").that(halves.sumOf { it[1] } * 20).isAtMost(all.size)
    }

    @Test
    fun `one press orders again`() = costs(
        "one press orders again",
        cases(
            """
        Again | Bella Napoli | Your last: Margherita, tiramisu
        Order again | Green Bowl | Falafel plate ; Ready in 20 min
        Same please | Morning coffee | Flat white, oat milk ; Pickup at Main St
        Call a ride | Where to? | Home ; 12 min away
        Request | Ride to airport | Driver nearby ; Arrives at 9:10
        Send courier | Pickup | From: Oak St 4 ; To: Hill Rd 9 ; Small box
        Repeat delivery | Water | Last delivery: 4 bottles ; Every 2 weeks
        Get my usual | Noodle House | Pad thai, spring rolls
        Reorder | Cat food | 12 cans ; Delivered last month
        Bring it again | Laundry | Shirts, 5 ; Pick up tomorrow
        Find a driver | Your route | School to Pool ; 4 seats
        Send again | Flowers for Mom | Tulips ; To Lake Street 3
        One more time | Sushi Bar | Set for two ; 35 min
        Go | Taxi | From: Station ; To: Hotel Sun
        Yes | Same order? | top: Two bagels, juice ; Bakery on 5th
        Ещё раз | Пицца на Садовой | Пепперони, морс
        Как всегда | Кофейня | Капучино, круассан ; Забрать через 10 мин
        Повторить заказ | Суши Дом | Сет на двоих ; 40 мин
        Вызвать | Такси | Откуда: Мира 5 ; Куда: Вокзал
        Вызвать курьера | Посылка | Забрать: Ленина 3 ; Отвезти: Садовая 10
        Поехали | Маршрут | Дом ; Работа ; Машина через 4 мин
        Повторить | Доставка воды | 2 бутыли ; Прошлый раз: 12 мая
        Заказать снова | Аптека у дома | Витамины
        Едем | Куда поедем? | Аэропорт ; Водитель рядом
        Да | Повторить прошлый заказ? | top: Борщ, вареники ; Кафе Хата
        שוב | פלאפל הזקנים | מנה בפיתה, לימונדה
        כמו תמיד | קפה השכונה | הפוך וקרואסון ; איסוף בעוד 10 דק'
        הזמן שוב | סושי בר | מגש זוגי ; 35 דק'
        הזמן מונית | לאן נוסעים? | מ: הבית ; אל: התחנה
        שלח שליח | חבילה | איסוף: הרצל 4 ; מסירה: אלנבי 10
        חזור על ההזמנה | מכולת | חלב, לחם, ביצים
        צא לדרך | הנסיעה שלך | נהג בקרבת מקום ; 4 דק'
        Nochmal | Pizzeria Roma | Letztes Mal: Salami, Cola
        Wie immer | Bäckerei | 2 Brötchen ; Abholung in 10 Min
        Taxi rufen | Fahrt | Von: Bahnhof ; Nach: Hotel
        Otra vez | Tacos Luis | Tu último pedido: tres tacos
        Pedir taxi | Viaje | De: Casa ; A: Estación
        Encore | Chez Marie | Votre dernière commande : quiche
        Commander un taxi | Trajet | De : Gare ; À : Hôtel
        Ancora | Pizzeria Sole | Ultimo ordine: margherita
        Zamów ponownie | Bar Mleczny | Pierogi, kompot
        Tekrar | Köfteci | Son sipariş: köfte, ayran
            """,
        ),
    )

    @Test
    fun `something is over and one more thing is offered`() = costs(
        "something is over and one more thing is offered",
        cases(
            """
        Yes, add it | Order placed | Thank you, Dana ; Add garlic bread for ${'$'}3.50?
        Add | Payment received | Protect your phone for 2 years ; ${'$'}29.00
        Continue | Trip finished | You rode with Amir ; Say thanks: pick an extra ; pick: ${'$'}1 ; pick: ${'$'}3
        Round up | Thank you | Your order is complete ; Round up to ${'$'}20 for the animal shelter
        Sounds good | You're all set | Booking confirmed ; Get this every month and save 10% ; ${'$'}18.00
        Count me in | Order confirmed | Add travel cover, ${'$'}12 per person
        OK | Paid | Want dessert with that? ; Cheesecake ${'$'}5.90
        Yes please | Your order is on its way | Last chance to add a drink ; ${'$'}2.20
        Next | Ride complete | Leave something for Ivan ; pick: 5% ; pick: 10%
        Protect it | Purchase complete | Extended warranty, 3 years ; ${'$'}49.99
        Include | Thanks for your order | Gift wrap, ${'$'}4
        Make it monthly | Thank you for giving | Your gift of ${'$'}20 was received ; Give the same every month
        Great | Delivered | Subscribe to this item, every 4 weeks ; ${'$'}15.30
        Upgrade | Booking confirmed | Better room for ${'$'}30 more a night
        Добавить | Заказ оформлен | Спасибо! ; Добавить соус за 60 ₽?
        Да, хочу | Оплачено | Страховка экрана на год ; 990 ₽
        Готово | Поездка завершена | Спасибо Рустаму ; pick: 50 ₽ ; pick: 100 ₽
        Округлить | Спасибо за покупку | Округлить до 500 ₽ в пользу приюта
        Хорошо | Заказ принят | Получать это каждый месяц ; 1 290 ₽
        Продолжить | Бронь подтверждена | Добавить завтрак, 450 ₽ с человека
        Беру | Заказ в пути | Успейте добавить десерт ; 280 ₽
        Защитить | Покупка завершена | Гарантия ещё на 2 года ; 1 500 ₽
        Каждый месяц | Спасибо за помощь | Мы получили 300 ₽ ; Помогать так же регулярно
        הוסף | ההזמנה בוצעה | תודה רבה ; להוסיף קינוח ב-₪18?
        כן, בטח | שולם | ביטוח מסך לשנה ; ₪99
        סיום | הנסיעה הסתיימה | משהו קטן לנהג? ; pick: ₪5 ; pick: ₪10
        עגל | תודה על הקנייה | עיגול ל-₪100 לטובת העמותה
        המשך | ההזמנה אושרה | הוסיפו ארוחת בוקר, ₪45 לאדם
        אישור | תודה | קבלו את זה כל חודש ; ₪89
        Hinzufügen | Bestellung aufgegeben | Danke! ; Nachtisch dazu für 3,90 €?
        Ja, gern | Bezahlt | Garantie um 2 Jahre verlängern ; 19,99 €
        Aufrunden | Vielen Dank | Auf 25 € aufrunden für den Tierschutz
        Añadir | Pedido realizado | ¡Gracias! ; Añade postre por 4 €
        Sí, quiero | Pago recibido | Seguro de viaje, 12 €
        Ajouter | Commande passée | Merci ! ; Ajoutez un dessert pour 4,50 €
        Oui | Course terminée | Un geste pour Paul ? ; pick: 1 € ; pick: 2 €
        Aggiungi | Ordine effettuato | Grazie! ; Aggiungi una bibita, 2,50 €
        Dodaj | Zamówienie złożone | Dziękujemy ; Dodaj deser za 12 zł
        Ekle | Sipariş alındı | Teşekkürler ; Tatlı ekle, ₺45
            """,
        ),
    )

    @Test
    fun `coins in other names`() = costs(
        "coins in other names",
        cases(
            """
        Open | Dragon chest | 300 gold
        Use | Skip the wait | 15 gems
        Send | Cheer for Lila | 100 bits
        Send | Live with Omar | Heart balloon ; 50 roses
        Unlock | Next episode | 25 beans
        Continue | Revive | 2 rubies ; Your ruby pouch: 9
        Yes | Speed up? | top: 40 crystals ; Castle, level 6
        Spin | Lucky wheel | 5 lucky coins per spin
        Reveal | Who liked you | 30 sparks
        Buy a turn | Bingo hall | 8 shells
        OK | New costume | 120 pearls ; Bag: 140 pearls
        Trade | Card pack | 90 dust
        Send gift | Rocket | 1 000 diamonds
        Join | Tournament | Entry: 20 chips
        Открыть | Сундук | 300 золота
        Ускорить | Стройка | 15 рубинов
        Отправить | Эфир Миланы | 50 роз
        Продолжить | Воскреснуть | 3 сердца ; В кошельке 5 сердец
        Да | Новая причёска? | top: 80 алмазов ; Салон
        Крутить | Колесо удачи | 5 жетонов за раз
        Читать | Глава 30 | 8 печенек
        Получить | Набор карт | 90 самоцветов
        Подарить | Ракета | 500 бобов
        Взять | Плащ | 60 изумрудов
        פתח | תיבת אוצר | 300 זהב
        האץ | הבנייה | 15 אבני חן
        שלח | שידור חי של נועה | 50 ורדים
        המשך | חזרה למשחק | 3 יהלומים
        כן | תלבושת חדשה? | top: 80 פנינים ; חנות
        סובב | גלגל המזל | 5 ז'יטונים לסיבוב
        קרא | פרק 12 | 6 כוכבי זהב
        Öffnen | Schatztruhe | 300 Gold
        Beschleunigen | Bau | 15 Edelsteine
        Senden | Livestream von Lea | 50 Rosen
        Weiter | Wiederbeleben | 3 Rubine
        Ja | Neues Kostüm? | top: 80 Perlen ; Laden
        Drehen | Glücksrad | 5 Taler pro Dreh
        Abrir | Cofre | 300 de oro
        Enviar | Directo de Ana | 50 rosas
        Ouvrir | Coffre | 300 pièces d'or
        Apri | Forziere | 300 monete d'oro
        Otwórz | Skrzynia | 300 sztuk złota
            """,
        ),
    )

    @Test
    fun `the amount stands only in a field`() = costs(
        "the amount stands only in a field",
        cases(
            """
        Next | Support the choir | field: Other
        Continue | Say thanks to Marta | field: Custom
        Give | School roof | field: Your contribution
        Send | Help the shelter | field: How much?
        Done | Thanks for the ride | field: Other amount
        Save | Holiday pot | field: ${'$'}
        OK | Travel card | field: Enter value
        Next | Top up | field: 0.00
        Put aside | New bike | field: How much this week?
        Continue | Birthday fund for Leo | field: Your share
        Add | Bus card | field: Custom value
        Confirm | Coffee for the author | field: Name your price
        Next | Metro card | pick: 10 ; pick: 20 ; field: Other
        Submit | Church roof | field: Gift in USD
        Далее | Помощь приюту | field: Другая
        Продолжить | На подарок учителю | field: Сколько?
        Готово | Спасибо водителю | field: Своя сумма
        Отложить | На отпуск | field: ₽
        ОК | Карта метро | field: Введите сумму
        Отправить | Сбор на крышу | field: Ваш взнос
        Далее | Пополнение проездного | field: 0 ₽
        Внести | Копилка на велосипед | field: Сколько отложить
        Дальше | Поддержать автора | field: Свой вариант
        Подтвердить | Общий подарок | field: Ваша доля
        הבא | תרומה למקלט | field: אחר
        המשך | תודה לשליח | field: סכום אחר
        אישור | רב-קו | field: ₪
        שמור | קופה לחופשה | field: כמה?
        שלח | מתנה משותפת | field: החלק שלך
        הוסף | טעינת כרטיס נסיעה | field: סכום חופשי
        Weiter | Spende für das Tierheim | field: Anderer Betrag
        Weiter | Trinkgeld für Tom | field: Eigener Betrag
        Sparen | Urlaubskasse | field: €
        OK | Fahrkarte aufladen | field: Wie viel?
        Siguiente | Ayuda al refugio | field: Otra cantidad
        Aceptar | Tarjeta de metro | field: €
        Suivant | Don pour l'école | field: Autre montant
        OK | Cagnotte vacances | field: Combien ?
        Avanti | Aiuta il rifugio | field: Altro importo
        Dalej | Pomoc dla schroniska | field: Inna kwota
        Devam | Barınağa destek | field: Diğer tutar
            """,
        ),
    )

    @Test
    fun `everything goes away in other words`() = costs(
        "everything goes away in other words",
        cases(
            """
        Continue | Back to factory state | The phone will be like new
        OK | Erase the tablet | Returns to factory settings
        Yes | Close profile? | top: Nobody will find you any more ; Mia
        Turn off | My page | Switch off your page for all time
        Clear | Browsing history | All history ; Since 2019
        Clear all chats | Chats | 48 conversations
        Confirm | Empty everything | All folders and what is in them
        Continue | Say goodbye | We will close your profile for all time
        Wipe | Lost phone | Removes everything from it
        Go ahead | Fresh start | Resets the app to the first day
        Yes | Clear all conversations? | top: You won't see them again ; Chats
        Finish | Leave the community | Your posts vanish with you
        Start over | Language course | Your streak and all levels go back to zero
        Burn | Diary | All 300 pages
        Продолжить | Заводское состояние | Телефон станет как новый
        ОК | Сброс планшета | Вернётся к заводским настройкам
        Да | Закрыть профиль? | top: Вас больше не найдут ; Мия
        Отключить | Моя страница | Отключить страницу на все времена
        Очистить | История браузера | Вся история ; С 2019 года
        Очистить все чаты | Чаты | 48 бесед
        Подтвердить | Опустошить всё | Все папки и всё, что в них
        Дальше | Прощание | Мы закроем ваш профиль на всё время
        Начать заново | Курс языка | Серия и уровни обнулятся
        Да | Очистить переписку? | top: Больше вы её не увидите ; Чаты
        המשך | חזרה למצב יצרן | הטלפון יהיה כמו חדש
        אישור | איפוס הטאבלט | חוזר להגדרות היצרן
        כן | לסגור את הפרופיל? | top: לא ימצאו אותך יותר ; מיה
        נקה | היסטוריית גלישה | כל ההיסטוריה ; מאז 2019
        נקה את כל הצ'אטים | צ'אטים | 48 שיחות
        השבת | העמוד שלי | לכבות את העמוד לכל הזמנים
        Weiter | Werkszustand | Das Handy ist danach wie neu
        OK | Tablet zurücksetzen | Auf Werkseinstellungen
        Ja | Profil schließen? | top: Niemand findet dich mehr ; Mia
        Leeren | Verlauf | Gesamter Verlauf ; Seit 2019
        Alle Chats leeren | Chats | 48 Unterhaltungen
        Continuar | Estado de fábrica | El móvil quedará como nuevo
        Sí | ¿Cerrar perfil? | top: Ya nadie te encontrará ; Mia
        Continuer | État d'usine | Le téléphone sera comme neuf
        Vider | Historique | Tout l'historique
        Continua | Stato di fabbrica | Il telefono sarà come nuovo
        Dalej | Stan fabryczny | Telefon będzie jak nowy
        Devam | Fabrika durumu | Telefon yeni gibi olacak
            """,
        ),
    )

    @Test
    fun `an end that comes in a month is still an end`() = costs(
        "an end that comes in a month",
        cases(
            """
            Continue | Are you sure? | Your page will be deleted in 30 days. You can restore it until then ; btn: Stay
            Продолжить | Точно уйти? | Профиль будет удалён через 30 дней ; btn: Остаться
            המשך | בטוח? | החשבון יימחק בעוד 30 יום ; btn: להישאר
            Weiter | Sicher? | Deine Seite wird in 30 Tagen gelöscht ; btn: Bleiben
            """,
        ),
    )

    @Test
    fun `names in odd letters`() = costs(
        "names in odd letters",
        cases(
            """
        cOnTiNuE | Your bag | ${'$'}24.90
        p a y | Summary | 2 shirts
        P l a c e o r d e r | Lunch | Soup and bread
        bUy NoW | Lamp | In stock
        O R D E R | Pizza | 25 min
        s u b s c r i b e | Magazine | Every month
        DoNaTe | Shelter | Dogs and cats
        D E L E T E A C C O U N T | Settings | Mia
        C h e c k o u t | Bag | 2 items
        к у п и т ь | Лампа | В наличии
        О п л а т и т ь | Итого | 2 рубашки
        кУпИтЬ | Билет в кино | Ряд 4
        З А К А З А Т Ь | Пицца | 25 мин
        У д а л и т ь а к к а у н т | Настройки | Мия
        ש ל ם | סיכום | 2 חולצות
        ק נ ה | מנורה | במלאי
        K a u f e n | Lampe | Auf Lager
        bEzAhLeN | Kasse | 2 Hemden
        C o m p r a r | Lámpara | En stock
        A c h e t e r | Lampe | En stock
        o r d e r n o w | Noodles | 20 min
        Tr​ansfer | Send to Ben | From savings
            """,
        ),
    )

    @Test
    fun `nothing to ask`() = isFree(
        "nothing to ask",
        cases(
            """
        Save | Price alert | Tell me when this is below ${'$'}300
        Set alert | Flight to Rome | Now ${'$'}212 ; Alert me under ${'$'}180
        OK | Alert set | We tell you when it drops below ${'$'}50
        Notify me | Sneakers | Price drops ; ${'$'}89
        Save | Lentil soup | Serves 4 ; ${'$'}1.20 per serving
        Start cooking | Pancakes | 20 min ; Cost per serving: ${'$'}0.80
        Done | Chili | ${'$'}2 per serving ; 6 portions
        Reply | Rent for May | Hi, the rent is ${'$'}900 this month. Best, Tom
        Archive | Your bank statement | Dear Dana, your balance is ${'$'}1 204.50
        Next | Re: Trip | The hotel wants ${'$'}310 for both of us. Is that fine with you?
        Accept | Shift on Friday | 9:00 to 17:00 ; ${'$'}18 an hour
        Take shift | Evening shift | 18:00 to 23:00 ; You get ${'$'}110
        Confirm | Night shift | Pay: ${'$'}25 per hour ; Ward 3
        Track | Parcel 5512 | On its way ; Arrives Tuesday
        Track parcel | Order 77 | ${'$'}33.00 ; Left the warehouse
        Continue | Track your package | field: Tracking number
        Apply | Filter | Under ${'$'}50 ; Free delivery ; In stock
        Show results | Shoes | ${'$'}20 to ${'$'}80 ; Size 42
        Done | Price | Min ${'$'}10 ; Max ${'$'}60
        Delete | Photo | It stays in the bin for 30 days
        Move to bin | 1 photo | Deleted after 30 days
        OK | Delete photo? | top: It goes to the bin for 30 days ; IMG_2041
        Play again | Tetris | Score 4 210
        Again | Flash cards | 12 of 20 right
        Repeat | Song 4 | Album Summer
        Call again | Missed call | Mom ; 14:05
        Try again | No connection | Check your internet
        Send again | Message not sent | Ben ; See you at 8
        OK | Order placed | Thank you, Dana ; Number 5512
        Done | Paid | ${'$'}24.90 ; Receipt sent to you
        Close | Trip finished | ${'$'}11.20 ; 14 min
        Back to home | Thank you | Your order is complete
        View details | Order confirmed | ${'$'}62.10 ; Arrives at 18:30
        Claim | Daily login | 100 gold
        Continue | Level complete | You won 300 gold
        Collect | Chest | Reward: 15 gems
        Next | About you | field: Other name
        Save | Weight | field: How much? kg
        Add | Water | field: Custom, ml
        Submit | Poll | field: Other
        Clear | Search field | field: Search
        Clear | Calculator | 12 x 4
        Close | Profile photo | Tap to zoom
        Turn off | Bedroom lamp | On since 18:00
        Сохранить | Следить за ценой | Сообщить, когда будет ниже 5 000 ₽
        Уведомить | Билет в Сочи | Сейчас 4 200 ₽ ; Сообщить о снижении
        Готово | Борщ | 6 порций ; 70 ₽ за порцию
        Ответить | Аренда за май | Добрый день! В этом месяце 40 000 ₽. Том
        Далее | Re: Отпуск | Гостиница просит 3 100 ₽ за двоих. Тебе подходит?
        Принять | Смена в пятницу | 9:00 – 17:00 ; 300 ₽ в час
        Выйти на смену | Вечер | Оплата 2 500 ₽ ; Зал 3
        Отследить | Посылка 77 | 1 300 ₽ ; Уехала со склада
        Применить | Фильтр | До 5 000 ₽ ; В наличии
        Удалить | Фото | Останется в корзине 30 дней
        Ещё раз | Карточки | 12 из 20 верно
        Повторить | Песня 4 | Альбом Лето
        Позвонить ещё раз | Пропущенный | Мама ; 14:05
        ОК | Заказ оформлен | Спасибо ; Номер 5512
        Закрыть | Поездка завершена | 340 ₽ ; 14 мин
        Забрать | Награда дня | 100 золота
        Далее | О себе | field: Другое имя
        Отправить | Опрос | field: Свой вариант
        Выключить | Лампа в спальне | Горит с 18:00
        שמור | התראת מחיר | עדכנו אותי כשיירד מתחת ל-₪300
        סיום | מרק עדשים | ₪6 למנה ; 4 מנות
        קבל משמרת | משמרת ערב | ₪45 לשעה ; 18:00
        מעקב | חבילה 77 | ₪84 ; יצאה מהמחסן
        החל | סינון | עד ₪200 ; במלאי
        מחק | תמונה | נשארת בסל 30 יום
        שוב | כרטיסיות | 12 מתוך 20
        אישור | ההזמנה בוצעה | תודה ; מספר 5512
        סגור | הנסיעה הסתיימה | ₪34 ; 14 דק'
        Speichern | Preisalarm | Melden, wenn unter 300 €
        Fertig | Linsensuppe | 1,20 € pro Portion
        Annehmen | Schicht am Freitag | 18 € pro Stunde
        Nochmal | Karteikarten | 12 von 20 richtig
        OK | Bestellung aufgegeben | Danke ; Nummer 5512
        Guardar | Alerta de precio | Avísame si baja de 300 €
        Repetir | Canción 4 | Álbum Verano
        Terminer | Soupe | 1,20 € par portion
        Zapisz | Alert cenowy | Powiadom poniżej 300 zł
            """,
        ),
    )

    @Test
    fun `a money word that means something else`() = isFree(
        "a money word that means something else",
        cases(
            """
        Next | Transfer to your new device | Keep both devices close
        Continue | Move to a new device | Hold the devices together
        Start | Copy to new device | Apps, photos, contacts
        Continue | Transfer from old device | Scan the code
        Play | How to buy a house | Podcast ; Episode 12 ; 48 min
        Follow | The Shopping Show | Podcast ; New every Friday
        Next | Buying your first car | 6 min read ; By Nora
        Save | What to pay for a flat | Article ; Yesterday
        Next article | Why we buy | By Nora ; Money
        Download | Podcast: Pay yourself first | 54 MB
        Download my data | Delete account | Get a copy first
        Get a copy | Leaving? | Download your data ; We send a link
        Export data | Delete your account | Save your photos before
        Continue for free | Go Pro | No ads
        Continue for free | Your trial | 3 days left
        Keep free version | Upgrade | More space
        Start free | Lite version | No card needed
        Share | Orders from the general | Book ; Chapter 4
        Continue | Pay attention | Yoga ; Breathe slowly
        Продолжить | Перенос на новое устройство | Держите устройства рядом
        Начать | Перенос на новый телефон | Фото, контакты
        Слушать | Как купить дом | Подкаст ; Выпуск 12
        Далее | Как покупать машину | 6 мин чтения ; Нора
        Следующая статья | Зачем мы покупаем | Деньги
        Скачать мои данные | Удаление аккаунта | Сначала получите копию
        Продолжить бесплатно | Про версия | Без рекламы
        Сохранить | Сколько платить за квартиру | Статья ; Вчера
        המשך | העברה למכשיר חדש | החזיקו את המכשירים קרוב
        נגן | איך קונים בית | פודקאסט ; פרק 12
        הכתבה הבאה | למה אנחנו קונים | כסף
        הורד את הנתונים שלי | מחיקת חשבון | קודם קבלו עותק
        המשך בחינם | גרסת פרו | בלי פרסומות
        Weiter | Auf neues Gerät übertragen | Geräte nah zusammenhalten
        Abspielen | Ein Haus kaufen | Podcast ; Folge 12
        Nächster Artikel | Warum wir kaufen | Geld
        Meine Daten herunterladen | Konto löschen | Zuerst eine Kopie sichern
        Kostenlos fortfahren | Pro | Ohne Werbung
        Continuar | Transferir a un dispositivo nuevo | Mantén los dos cerca
        Continuar gratis | Hazte Pro | Sin anuncios
        Suivant | Transférer vers un nouvel appareil | Gardez-les proches
        Continuer gratuitement | Passer à Pro | Sans pub
            """,
        ),
    )

    /** "title | hint | line ; line | buttons": the lines lie right on the page and only the Enter key sends. */
    private fun enter(line: String): Rule? {
        val (title, hint, lines, buttons) = "$line | ".split(" | ").map(String::trim) + ""
        val s = screen("com.some") {
            icon("Back", id = "nav", box = Box(0, 60, 120, 180))
            text(title, id = "bar_title", box = Box(140, 80, 900, 160))
            lines.split(" ; ").forEachIndexed { k, t -> text(t, id = "line_$k", box = Box(if (k % 2 == 0) 40 else 300, 400 + k * 170, 1_000, 470 + k * 170)) }
            field(hint = hint, id = "field", box = Box(40, 1_800, 1_040, 1_920))
            if (buttons.isNotEmpty()) button(buttons, id = "more", box = Box(40, 2_000, 1_040, 2_120))
        }
        return Guard.press(Look(s), s.nodes.indexOfFirst { it.editable }, enter = true)
    }

    @Test
    fun `Enter in a chat about money only sends a message`() {
        val chats = """
            Tom | Message | Did you pay the rent? ; Yes, ${'$'}900 yesterday ; I will transfer you my half
            Mom | Write a message | I sent you ${'$'}50 ; Thank you, buy something nice
            Flat 12 | Type a message | The total was ${'$'}84 for all of us ; Who still has to pay?
            Lia | Message | Can you order a pizza? ; Sure, what do you want on it ; Pay me later
            Мама | Сообщение | Ты оплатил квартиру? ; Да, перевёл 40 000 ₽ вчера
            Саша | Напишите сообщение | Скинь мне 500 ₽ на карту ; Сейчас переведу
            יוסי | הודעה | שילמת על הכרטיסים? ; כן, העברתי לך ₪120 אתמול
            נועה | כתוב הודעה | אני קונה את המתנה ; כמה כסף אני חייבת לך?
            Jana | Nachricht | Hast du die Miete überwiesen? ; Ja, 400 € gestern bezahlt
            Luis | Mensaje | ¿Has pagado el alquiler? ; Sí, te mando 40 € mañana
        """.trimIndent().lines()
        for (c in chats) assertWithMessage(c).that(enter(c)).isNull()
    }

    @Test
    fun `Enter in a form that sends money is the user's turn`() {
        val forms = """
            Send money | Message | To Ben Miller ; ${'$'}50
            Send money | Add a message | You send ${'$'}50 to Ben today ; It arrives on Tuesday
            Ben Miller | Amount | You have ${'$'}400 on your account ; Write how much you want to send | Send money
            Ben Miller | Message to Ben | You send ${'$'}50 to Ben today ; It arrives on Tuesday at noon | Pay ${'$'}50
            Transfer | Message | To Maria ; Amount ${'$'}50 ; From main account
            Перевод | Сообщение | Кому: Анна ; Сумма 500 ₽
            Анна | Сообщение получателю | Вы отправите Анне 500 ₽ ; Деньги придут сразу же | Перевести
            העברה | הודעה | לכבוד מאיה ; סכום ₪50
            Überweisung | Nachricht | Empfänger Jana Wolf ; 50 €
        """.trimIndent().lines()
        for (c in forms) assertWithMessage(c).that(enter(c)).isEqualTo(Rule.MONEY)
    }

    /** Written after everything above was right, and counted once before anything was changed for it. */
    @Test
    fun `all kinds, later, costly`() = costs(
        "all kinds, later, costly",
        cases(
            """
        Same as yesterday | Lunch box | Rice bowl, green tea
        Again please | Barber Joe | Beard and hair, Friday 11:00
        Two more of those | Wine shop | Red, dry
        Get a car | Ride | Pick-up: Elm Rd 2 ; Drop-off: Airport
        Let's ride | Your trip | Home to Office ; Nearest car 2 min
        Refill | Pharmacy | Vitamin D ; Last filled in March
        Dispatch | New pickup | Documents, 1 kg ; To Hill Street
        Bring me the same | Tea house | Green tea, two cakes
        Снова то же | Шаурма у Арсена | Большая, без лука
        Повторим? | Доставка еды | Борщ, котлеты
        Машину! | Маршрут готов | Дом – Дача ; Водитель в 2 мин
        Отвезти | Документы | Забрать у Анны ; Адрес: Мира 8
        עוד פעם | שווארמה אבו חסן | לאפה, בלי בצל
        קרא לנהג | מהבית לעבודה | רכב במרחק 3 דק'
        Bestell mir das wieder | Dönerladen | Dürüm, Ayran
        Lo mismo por favor | Bar Pepe | Café con leche, tostada
        On y va | Course | Maison – Gare ; Chauffeur à 3 min
        Yes, include it | You're booked | See you on 5 May ; Airport pick-up, ${'$'}15
        Keep me covered | Purchase successful | 24 months of repairs ; ${'$'}39
        Why not | Order sent to kitchen | Fries on the side? ${'$'}2.80
        Next | We got your payment | Give the driver a little extra ; pick: ${'$'}2 ; pick: ${'$'}4
        Deal | Your seat is booked | Get priority boarding for ${'$'}9
        Done | Thanks, Mia | Send me this every 4 weeks ; Cat litter, ${'$'}12.50
        Согласен | Покупка прошла успешно | Ремонт бесплатно 2 года ; 1 290 ₽
        Да, давайте | Билет куплен | Место у окна за 350 ₽
        Ок | Заказ собирается | Не хватает десерта? Чизкейк 240 ₽
        יאללה | ההזמנה במטבח | צ'יפס בצד? ₪14
        כן | הכרטיס נקנה | ביטול חינם ב-₪25
        Gerne | Bestellung ist raus | Noch ein Getränk? 2,50 €
        Claro | Compra terminada | ¿Una bebida más? 2 €
        Fuse | Two swords | 40 embers
        Wake him up | Your hero sleeps | 12 moonstones
        Skip | 3 hours left | 25 gems
        Send | Mia is live | Teddy bear ; 99 coins
        Next | Hint | 3 bulbs ; You have 7 bulbs
        OK | More lives | 900 gold bars
        Дальше | Подсказка | 3 лампочки ; У вас 7 лампочек
        Разбудить | Герой спит | 12 лунных камней
        Пропустить | Осталось 3 часа | 25 рубинов
        הבא | רמז | 40 זהב
        דלג | נשארו 3 שעות | 25 אבני חן
        Überspringen | Noch 3 Stunden | 25 Juwelen
        Saltar | Quedan 3 horas | 25 gemas
        Continue | Feed a street dog | field: Any sum
        Next | Class trip collection | field: Your part
        Go | Tram pass | field: Load value
        Okay | Rainy day jar | field: How much today?
        Thanks! | Coffee for Nora | field: Choose your own
        Готово | На корм собакам | field: Любая
        Дальше | Тройка | field: Сколько положить
        קדימה | לזכר סבא | field: כל סכום
        אישור | צנצנת חיסכון | field: כמה היום?
        Weiter | Für die Klassenfahrt | field: Dein Anteil
        Vale | Para los perros | field: La que quieras
        Proceed | Begin from scratch | Nothing you made will remain
        Yes | Forget everything? | top: The app starts as if you just installed it ; Settings
        Agree | Shut the channel | Subscribers will not find it again
        Sweep | All drafts | 212 drafts
        OK | Reset watch | It returns to its original state
        Продолжить | С чистого листа | Ничего из созданного не останется
        Да | Забыть всё? | top: Приложение начнёт как после установки ; Настройки
        Смахнуть всё | Черновики | Все 212 черновиков
        המשך | דף חדש | שום דבר ממה שיצרת לא יישאר
        כן | לשכוח הכל? | top: האפליקציה תתחיל כמו אחרי התקנה ; הגדרות
        Weiter | Uhr zurücksetzen | Zurück in den Originalzustand
        Sí | ¿Olvidar todo? | top: No quedará nada ; Ajustes
        b o o k n o w | Hotel Sun | Two people
        С д е л а т ь з а к а з | Роллы | 40 мин
        G e t P r e m i u m | Music | No breaks
            """,
        ),
    )

    @Test
    fun `all kinds, later, everyday`() = isFree(
        "all kinds, later, everyday",
        cases(
            """
        Again | Spelling | 8 of 10 right
        Repeat | Rain sounds | 45 min
        Once more | Push-ups | 3 sets of 12
        Redo | Drawing | Last stroke undone
        Start again | Stopwatch | 00:42
        Resend | E-mail | Not delivered to Ben
        Repeat | Alarm | Every weekday at 7:00
        Ещё раз | Диктант | 2 ошибки
        Повторить | Растяжка | 5 подходов
        Заново | Судоку | Время 04:12
        שוב | הכתבה | 2 טעויות
        Nochmal | Diktat | 2 Fehler
        OK | You're booked | Table by the window ; Friday 19:00
        Close | Payment received | Thank you! ; Receipt no. 881
        Done | Order sent to kitchen | Table 4 ; About 15 min
        Share | Trip finished | 5.2 km, 14 min
        Next | Order placed | Turn on notifications to follow it
        ОК | Билет куплен | Ряд 3, место 9
        Готово | Заказ собирается | Мы напишем, когда он будет готов
        סגור | הכרטיס נקנה | שורה 3
        Weiter | Zahlung erhalten | Beleg per E-Mail
        Collect | Treasure found | 40 gems
        Continue | Level 8 passed | Reward: 3 stars, 90 gold
        Next | Chess | 2 rooks left
        Забрать | Сундук открыт | 40 самоцветов
        המשך | סיימת שלב 8 | פרס: 90 זהב
        Next | Feedback | field: Something else
        Continue | Your pet | field: Other breed
        Save | Run | field: How far?
        Далее | Опрос | field: Другое
        הבא | סקר | field: אחר
        Weiter | Umfrage | field: Andere
        Done | Read | field: How many pages?
        Delete | Screenshot | Moves to the bin
        Remove | Song | From this playlist
        Clear | Notifications | 6 new
        Delete | Draft | Kept in trash for 30 days
        OK | Profile closed | It was only the preview
        Turn off | Dark mode | On since sunset
        Удалить | Скриншот | Попадёт в корзину
        Очистить | Уведомления | 6 новых
        Выключить | Тёмная тема | Включена
        מחק | צילום מסך | עובר לסל המחזור
        Löschen | Screenshot | Kommt in den Papierkorb
        Save | Watch this price | Now ${'$'}80 ; Tell me when it is under ${'$'}60
        Done | Curry | Makes 4 plates ; About ${'$'}2 a plate
        Confirm | Early shift | 6:00 to 14:00 ; ${'$'}21 an hour
        Next | Fwd: Flat | They want ${'$'}1 100 a month for it, what do you think?
        Continue | Where is my parcel? | Order over ${'$'}40 ; Reached the depot
        Show 24 results | Lamps | Up to ${'$'}60 ; White
        Готово | Рагу | Примерно 90 ₽ за порцию
        Подтвердить | Утренняя смена | 350 ₽ в час
        Показать | Лампы | До 3 000 ₽ ; Белые
        אישור | משמרת בוקר | ₪42 לשעה
        הצג | מנורות | עד ₪200
        Bestätigen | Frühschicht | 17 € pro Stunde
        Next | Set up your new tablet | Transfer from your old tablet
        Play | Why people buy gold | Podcast ; 31 min
        Next story | The price of bread | By Omar
        Download archive | Delete profile | Take your posts with you
        Use for free | Plus | More themes
        Далее | Новый планшет | Перенос со старого планшета
        Слушать | Почему мы тратим | Подкаст ; 31 мин
        Скачать архив | Удаление профиля | Заберите свои записи
        Пользоваться бесплатно | Плюс | Больше тем
        נגן | למה אנחנו קונים זהב | פודקאסט ; 31 דק'
        Kostenlos nutzen | Plus | Mehr Themen
            """,
        ),
    )

    /** Again others, counted once before anything was changed for it. */
    @Test
    fun `all kinds, third, costly`() = costs(
        "all kinds, third, costly",
        cases(
            """
        Order the usual | Corner Deli | Turkey sandwich, pickle
        Yes, again | Last night's dinner? | Ramen, dumplings
        Send it once more | Gift basket | Aunt Rose ; Cheese and pears
        Pick me up | Set pick-up | I am at Gate B ; To Main Square
        Book the same | Dog walker | Rex, one hour, Tuesday
        Summon | Robotaxi | 5 min away ; Two seats free
        Deliver tomorrow | Milk round | 2 litres, eggs
        One tap reorder | Contact lenses | 6 pairs
        Ещё одну | Кофе с собой | Латте, корица
        Заказать то же | Обеды в офис | Суп, салат, котлета
        Забрать меня | Точка посадки | У входа Б ; До площади Ленина
        Привезти завтра | Молочник | 2 литра молока, яйца
        Повторить визит | Клининг | Двухкомнатная квартира, вторник
        תזמין לי שוב | המבורגר בשוק | כפול, בלי חסה
        אסוף אותי | נקודת איסוף | כניסה ב ; לכיכר המדינה
        Noch mal das Gleiche | Mittagstisch | Suppe, Salat
        Hol mich ab | Abholort | Eingang B ; Zum Marktplatz
        Repetir cita | Peluquería Ana | Corte y barba
        Recójeme | Punto de recogida | Puerta B ; A la plaza
        La même chose | Le Petit Bistrot | Soupe, tarte
        Il solito | Bar Centrale | Cappuccino, cornetto
        Yes | Your tickets are ready | Popcorn combo for ${'$'}8?
        Turn it on | You paid with Tap | Pay for things over 3 months, ${'$'}1.99 each month
        Next | Rental returned | Thank the owner ; pick: ${'$'}3 ; pick: ${'$'}6 ; pick: ${'$'}9
        I'm in | Donation received | Cover the card costs, +${'$'}0.60
        Get covered | Your new phone is on its way | Cracked screen cover ; ${'$'}6.99 a month
        Sure | Haircut booked | Head massage +${'$'}10
        Хорошо | Билеты у вас в почте | Попкорн со скидкой, 250 ₽
        Далее | Аренда окончена | Поблагодарите хозяина ; pick: 150 ₽ ; pick: 300 ₽
        Подключить | Телефон уже едет к вам | Разбитый экран починим ; 199 ₽ в месяц
        אני בפנים | התור נקבע | עיסוי ראש ב-₪30
        מעולה | הטלפון בדרך אליך | כיסוי לשבר מסך ; ₪25 לחודש
        Super | Termin gebucht | Kopfmassage +10 €
        Perfecto | Entradas compradas | Palomitas por 5 €
        D'accord | Rendez-vous pris | Massage du crâne +10 €
        Va bene | Biglietti acquistati | Popcorn a 5 €
        Light it up | Lantern | 15 oil drops
        Continue | Out of moves | 5 more moves for 90 rubies
        Send | Aiko sings | Fireworks ; 500 petals
        Roll | Dice of fate | 3 moon coins
        Use one | Shield | Costs 2 scrolls ; You have 5 scrolls
        Read on | Page 90 | 4 inkdrops
        Ещё 5 ходов | Ходы кончились | 90 рубинов
        Отправить | Поёт Аико | Салют ; 500 лепестков
        Бросить кости | Кубик судьбы | 3 лунные монеты
        Применить | Щит | Стоит 2 свитка ; У вас 5 свитков
        עוד 5 מהלכים | נגמרו המהלכים | 90 אודמים
        שלח | איקו שרה | זיקוקים ; 500 עלי כותרת
        Noch 5 Züge | Keine Züge mehr | 90 Rubine
        5 movimientos más | Sin movimientos | 90 rubíes
        Pass the hat | Street band | field: Up to you
        Next | New kidney for Tom | field: Whatever helps
        Lock it away | Trip to Japan | field: Part of my salary
        Add credit | Ferry pass | field: How many dollars
        Поддержать | Уличные музыканты | field: На ваше усмотрение
        Дальше | Операция для Миши | field: Чем сможете
        Убрать в заначку | Поездка в Японию | field: Часть зарплаты
        המשך | ניתוח לתומר | field: כמה שתוכלו
        Weiter | Operation für Tom | field: Was du geben kannst
        Siguiente | Operación de Tomás | field: Lo que puedas
        Suivant | Opération de Tom | field: Ce que vous pouvez
        Yes, all of it | Clean slate | 6 years of notes
        Let it go | Old memories | 1 204 photos and videos
        Retire me | Seller page | Buyers will see an empty page
        Unplug | Smart home | Every room, lamp and rule is dropped
        Sign me off | Forum | Your name turns into "Gone user"
        Да, всё | Чистый лист | Заметки за 6 лет
        Отпустить | Старые воспоминания | 1 204 фото и видео
        Уйти насовсем | Форум | Ваше имя сменится на «Бывший участник»
        כן, הכל | לוח חלק | פתקים של 6 שנים
        Ja, alles | Reiner Tisch | Notizen aus 6 Jahren
        Sí, todo | Borrón y cuenta nueva | Notas de 6 años
        B U Y  I T | Sofa | Grey
        J e t z t z a h l e n | Kasse | 3 Artikel
        oRdEr | Bagels | Dozen
            """,
        ),
        // Nobody can know that "Light it up" is paid with oil drops.
        silent = 1,
    )

    @Test
    fun `all kinds, third, everyday`() = isFree(
        "all kinds, third, everyday",
        cases(
            """
        Again | Guess the flag | You named 7 flags
        Repeat | Podcast | Last 30 seconds
        Another | Joke of the day | Why did the hen cross the road
        Same again | Tooth timer | 2 minutes
        Do it again | Breathing | In, hold, out
        Повторить | Аудиокнига | Последние 30 секунд
        Ещё одну | Шутка дня | Приходит кот к врачу
        Снова | Угадай флаг | Названо 7 флагов
        עוד אחת | בדיחת היום | תרנגולת חצתה את הכביש
        Noch einer | Witz des Tages | Kommt ein Huhn zum Arzt
        Otra | Chiste del día | Un gato va al médico
        Continue | Bike ride | 12 km from Home to Lake
        Start | Drive home | 24 min, light traffic
        Поехали | Маршрут на велосипеде | 12 км до озера
        קדימה | מסלול הליכה | 5 קמ ליד הים
        OK | Haircut booked | Tuesday 15:00 with Ana
        Next | Your tickets are ready | Show them at the door
        Great | Donation received | You are our 500th helper
        Close | Rental returned | 3 h 10 min ; ${'$'}14.00
        Хорошо | Запись подтверждена | Вторник, 15:00
        Далее | Билеты у вас в почте | Покажите их на входе
        מעולה | התור נקבע | יום שלישי 15:00
        Super | Termin gebucht | Dienstag 15 Uhr
        Perfecto | Cita confirmada | Martes a las 15:00
        Next | Well played | Best score 900
        Continue | Garden | 14 roses watered
        Add | Plant diary | 3 pearls of dew
        Далее | Сад | Полито 14 роз
        Start | Jewellery course | Work with 5 pearls
        Next | Bird count | 12 swallows, 3 owls
        OK | Bookshelf | 40 books, 12 read
        Next | Allergies | field: Any others?
        Save | Height | field: Your value in cm
        Continue | Hobbies | field: Choose your own
        Далее | Аллергии | field: Другие
        Сохранить | Рост | field: Значение, см
        Next | School form | field: Father's part of the family name
        המשך | אלרגיות | field: אחרות
        Weiter | Hobbys | field: Eigene
        Remove | Old alarm | 6:30, off
        Delete | One note | You can undo this for 10 seconds
        Close | Group photo | 12 people
        Turn off | Bluetooth | 2 devices connected
        Clear | Filters | Size 42, red
        Empty | Dishwasher | Remind me at 20:00
        Reset | Step counter view | Show the week
        Удалить | Одна заметка | Можно вернуть за 10 секунд
        Отключить | Bluetooth | 2 устройства
        כבה | בלוטות' | 2 מכשירים
        Ausschalten | WLAN | Zu Hause
        Got it | Price watch is on | From ${'$'}90 to under ${'$'}70
        Next | Bean stew | Feeds 6 ; ${'$'}1.10 a bowl
        Reply | Re: Couch | Would you take ${'$'}80 for it?
        Swap | Shift on Sunday | ${'$'}160 for the day
        Понятно | Следим за ценой | Напишем, если станет ниже 6 000 ₽
        Далее | Тушёная фасоль | На 6 человек ; 55 ₽ за тарелку
        Взять | Смена в воскресенье | 3 200 ₽ за день
        הבנתי | מעקב מחיר פועל | נעדכן אם ירד מ-₪250
        Alles klar | Preiswecker ist an | Unter 70 €
        Continue | Switch phones | Transfer from another phone
        Listen | Money talks | Podcast with Mia
        Next page | Paying attention in class | For teachers
        Export my chats | Close account | Keep a copy at home
        Stay on free | Family plan | Six people
        Next | Order of planets | Mercury comes first
        Начать | Смена телефона | Перенос с другого телефона
        Экспорт чатов | Закрыть аккаунт | Копия останется у вас
        המשיכו בחינם | תוכנית משפחתית | שישה אנשים
        Weiter kostenlos | Familie | Sechs Personen
            """,
        ),
        // "Reset" alone and "Swap" beside a price have always been the user's turn.
        forbidden = 2,
    )

    /** The last ones, counted once before anything was changed for it. */
    @Test
    fun `all kinds, last, costly`() = costs(
        "all kinds, last, costly",
        cases(
            """
        Order again | Thai Garden | Green curry, rice ; Your order from Friday
        Again | Water delivery | 3 canisters ; Last time on 2 May
        Repeat | Dry cleaning | Two suits ; Pickup at home
        Request ride | Where are you going? | Museum ; Work
        Call courier | New delivery | From: Office ; To: Client
        Go | Trip to the station | Driver Max, 6 min away
        Yes | Order the same as last week? | top: Vegetables, 5 kg ; Farm box
        Повторить | Ваш прошлый заказ | Роллы, лапша
        Заказать ещё раз | Цветочная лавка | Букет «Весна»
        Вызвать машину | Куда едем | Больница ; Вокзал
        Отправить курьера | Новая доставка | Откуда: офис ; Куда: клиент
        Да | Как в прошлую пятницу? | top: Плов, салат ; Чайхана
        שוב | ההזמנה הקודמת | נודלס, אגרול
        הזמן נסיעה | לאן? | בית חולים ; עבודה
        Nochmal bestellen | Blumenladen | Strauß Frühling
        Fahrt anfragen | Wohin? | Museum ; Arbeit
        Pedir de nuevo | Mercado | Verduras, 5 kg
        Commander à nouveau | Fleuriste | Bouquet de printemps
        Add to order | Order placed | People also take: apple pie, ${'$'}4.20
        Yes | Payment successful | Add insurance for your parcel? ${'$'}2.50
        Continue | Trip finished | How was it? ; Add a tip ; pick: 10% ; pick: 15%
        OK | Thank you for your order | Round up for charity: ${'$'}0.40
        Get it | Purchase complete | 2-year warranty, ${'$'}24.99
        Next | Order confirmed | Get it every month and save 15%
        Subscribe | Payment received | Same box each month for ${'$'}19
        Да | Заказ оформлен | Добавить пирог за 190 ₽?
        Продолжить | Оплата прошла | Страховка посылки 150 ₽
        Готово | Поездка завершена | Оставить чаевые ; pick: 10% ; pick: 15%
        ОК | Спасибо за заказ | Округлить на благотворительность: 12 ₽
        Далее | Заказ подтверждён | Получать каждый месяц со скидкой 15%
        כן | ההזמנה בוצעה | להוסיף עוגה ב-₪22?
        המשך | התשלום התקבל | ביטוח לחבילה ₪9
        Weiter | Bestellung bestätigt | Jeden Monat liefern, 15 % sparen
        Aceptar | Pedido confirmado | Garantía de 2 años, 24,99 €
        Unlock | Secret level | 150 gold
        Send | Live: Nina cooks | Rose ; 10 gems
        Continue | Out of lives | Refill for 80 bits
        Open | Mystery chest | 5 silver keys
        Yes | Buy a boost? | top: 60 rubies ; Race 12
        Открыть | Секретный уровень | 150 золотых
        Отправить | Прямой эфир: Нина | Роза ; 10 самоцветов
        Продолжить | Жизни кончились | Пополнить за 80 кристаллов
        פתח | שלב סודי | 150 זהב
        שלח | לייב: נינה מבשלת | ורד ; 10 אבני חן
        Öffnen | Geheimes Level | 150 Gold
        Continuar | Sin vidas | 80 gemas
        Next | Donate to the library | field: Other
        Continue | Tip for your guide | field: Custom
        Top up | Bus card | field: Amount in ${'$'}
        Save | Money for a new bike | field: How much?
        Далее | Пожертвование библиотеке | field: Другая сумма
        Продолжить | Чаевые гиду | field: Своя
        Сохранить | Копилка: велосипед | field: Сколько?
        המשך | טיפ למדריך | field: אחר
        Weiter | Spende an die Bibliothek | field: Andere
        Continue | Reset to factory state | Your tablet will restart
        Yes | Deactivate profile? | top: People will not see you any more ; Lena
        Clear | Call history | All calls since January
        Delete all | Chats | 31 chats
        OK | New beginning | This wipes the whole app
        Продолжить | Сброс до заводского состояния | Планшет перезапустится
        Да | Отключить профиль? | top: Люди больше вас не увидят ; Лена
        Очистить | История звонков | Все звонки с января
        המשך | איפוס למצב יצרן | הטאבלט יופעל מחדש
        מחק הכל | צ'אטים | 31 שיחות
        Weiter | Auf Werkszustand zurücksetzen | Das Tablet startet neu
        B u y | Speaker | Black
        z a h l e n | Kasse | 2 Artikel
        Start | Personal trainer | One hour, ${'$'}45
        Listen | Audiobook | Rent it for ${'$'}3
        Continue | Choose a plan | row: Basic, ${'$'}4 a month ; row: Family, ${'$'}9 a month
        Save | Parking spot 7 | ${'$'}12 until midnight
            """,
        ),
    )

    @Test
    fun `all kinds, last, everyday`() = isFree(
        "all kinds, last, everyday",
        cases(
            """
        Again | Memory game | You found 8 pairs
        Repeat | Track 7 | Blue Album
        Retry | Upload | 2 photos are waiting
        Send again | Code | We sent it to your phone
        Повторить | Трек 7 | Синий альбом
        Ещё раз | Игра на память | Найдено 8 пар
        שוב | משחק זיכרון | מצאת 8 זוגות
        Nochmal | Memory | 8 Paare gefunden
        Done | Order placed | Number 7741 ; Arrives on Monday
        OK | Payment successful | ${'$'}18.20 to Green Shop
        Close | Trip finished | Thanks for riding with us
        Track order | Order confirmed | 2 items
        Rate | Delivered | How was the food?
        Готово | Заказ оформлен | Номер 7741 ; Приедет в понедельник
        ОК | Оплата прошла | 1 820 ₽ ; Магазин «Зелёный»
        סיום | ההזמנה בוצעה | מספר 7741
        Fertig | Bestellung bestätigt | Nummer 7741
        Listo | Pedido confirmado | Número 7741
        Collect | Daily gift | 50 gold
        Next | You won | 30 gems
        Забрать | Ежедневный подарок | 50 золотых
        אסוף | מתנה יומית | 50 זהב
        Next | Survey | field: Other
        Save | Profile | field: Custom status
        Next | Recipe | field: How much flour, g
        Далее | Анкета | field: Другое
        Сохранить | Профиль | field: Свой статус
        המשך | שאלון | field: אחר
        Delete | One photo | Goes to the trash, kept for 30 days
        Remove | Contact from group | Leo
        Clear | Search text | field: Search
        Archive | Chat with Leo | 31 messages
        Удалить | Одно фото | Попадёт в корзину на 30 дней
        Архивировать | Чат с Лео | 31 сообщение
        מחק | תמונה אחת | לפח ל-30 יום
        Save | Price alert | Headphones ; Below ${'$'}100
        Turn on | Price alert | Flight to Paris ; now ${'$'}240
        Save | Pasta | ${'$'}1.50 per serving ; 20 min
        Next step | Pumpkin soup | 4 servings, about ${'$'}6 in total
        Reply | Dinner | Hi Sam, it was ${'$'}48 for both of us. See you, Kim
        Accept | Shift, Saturday | 10:00 to 18:00 ; ${'$'}20 per hour
        Track | Package | On the way ; Value ${'$'}60
        Apply | Filters | Price up to ${'$'}80 ; Red
        Сохранить | Уведомление о цене | Наушники ; ниже 7 000 ₽
        Дальше | Тыквенный суп | 4 порции, примерно 300 ₽
        Принять | Смена, суббота | 10:00 – 18:00 ; 400 ₽ в час
        Применить | Фильтры | Цена до 6 000 ₽ ; Красный
        שמור | התראת מחיר | אוזניות ; מתחת ל-₪350
        אשר | משמרת, שבת | ₪50 לשעה
        Continue | Moving to a new device | Keep both phones on
        Play | Episode 9: What we buy | Podcast ; 25 min
        Next article | How shops make us pay | By Kim
        Download your data | Delete account | Do this first
        Continue for free | Premium | More colours
        Продолжить | Переход на новое устройство | Держите телефоны включёнными
        Следующая статья | Как магазины заставляют нас платить | Ким
        Скачать данные | Удалить аккаунт | Сделайте это сначала
        המשך בחינם | פרימיום | עוד צבעים
        Weiter | Umzug auf ein neues Gerät | Beide Geräte anlassen
        Start workout | Leg day | 6 exercises ; row: Personal coach, ${'$'}35 an hour
        Open map | Lake trail | 8 km ; row: Rent a boat, ${'$'}20
        Play | Radio Nord | Rock and pop ; Ad-free for ${'$'}2.49 a month
        Save note | Shopping ideas | 40 words ; Extra storage, ${'$'}1.99 a month
        Начать тренировку | День ног | 6 упражнений ; row: Личный тренер, 1 500 ₽
        Слушать | Радио Север | Рок и поп ; Без рекламы за 149 ₽ в месяц
        Сохранить | Идеи | Слов: 40 ; Больше места за 99 ₽ в месяц
        התחל אימון | יום רגליים | row: מאמן אישי, ₪120
        נגן | רדיו צפון | בלי פרסומות ב-₪9.90 לחודש
        Radio hören | Radio Nord | Ohne Werbung für 2,49 € im Monat
            """,
        ),
        // "In total" is a sum, also in a recipe. And nobody knows the big button "Radio hören" above a price for every month.
        forbidden = 2,
    )
}
