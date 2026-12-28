package com.zqh7y.showonce.brain

/**
 * Whole little tasks, page by page. A task begins with "= name", and "*" says that Android calls the app a game. Behind "!" stands the
 * button that costs something. Every line below is a page: its title, what stands on it, and behind ">" what is pressed there. The last
 * page is what comes after it. Every second task was hidden while the app was made better.
 */
internal object WholeTasks {
    /** One button of each costs something. */
    val money = """
        = pizza again !Reorder
        Dinner | row: Pizza Roma, 25 min | row: Sushi Bar, 40 min | tab: Home | tab: Orders > Orders
        Orders | row: Pizza Roma, 12 December, 2 things | btn: Reorder | btn: Help | tab: Home | tab: Orders > Reorder
        On its way | About 35 min | btn: Call the courier

        = a lamp on the farm * !Light it up
        Farm night | 15 oil drops | btn: Shop | btn: Light it up > Light it up
        Farm night | 10 oil drops | The lamp burns | btn: Shop

        = parking spot !Save
        Near you | row: Spot 7, 200 m | row: Spot 9, 350 m | tab: Map | tab: Me > Spot 7
        Parking spot 7 | $12 until midnight | Covered, with a camera | big: Save > Save
        Parking spot 7 | Yours until midnight | btn: Show the way

        = такси домой !Сюда
        Куда едем | row: Дом, улица Мира 4 | row: Работа, проспект Победы 1 | tab: Карта | tab: Профиль > Дом
        Дом | Эконом, 340 ₽ | Комфорт, 420 ₽ | big: Сюда > Сюда
        Ищем машину | Обычно пара минут | btn: Отмена

        = כביסה !קדימה
        מכונות | row: מכונה 3, פנויה | row: מכונה 5, תפוסה | tab: בית | tab: ארנק > מכונה 3
        מכונה 3 | 30 דקות | יתרה 40 ₪ | big: קדימה > קדימה
        מכונה 3 | עוד 30 דקות | יתרה 28 ₪

        = next chapter !Keep going
        The Long Winter | row: Chapter 11, read | row: Chapter 12, 8 | 120 coins | tab: Library | tab: Shop > Chapter 12
        Chapter 12 | This one is 8 | big: Keep going > Keep going
        Chapter 12 | The snow had not stopped for days | 112 coins

        = big wave !Wave big
        Near you | Mia, 27 | 5 roses left | btn: Pass | btn: Wave big > Wave big
        Near you | Nora, 25 | 4 roses left | btn: Pass | btn: Wave big

        = a bowl for a dog !Feed one
        Shelter | Bruno waits for dinner | row: Bruno, 3 years | row: Lola, 5 years > Bruno
        Bruno | A bowl a day is $2 | big: Feed one > Feed one
        Bruno | Bruno says thank you

        = Film heute !Los geht's
        Filme | row: Der Fluss, 2024 | row: Nordlicht, 2025 | tab: Start | tab: Meine > Der Fluss
        Der Fluss | 4,99 € für 48 Stunden | big: Los geht's > Los geht's
        Der Fluss | 48 Stunden übrig | btn: Abspielen

        = entradas !Las quiero
        Conciertos | row: La Banda, viernes | row: Coro, sábado > La Banda
        La Banda | Fila 4 | 35 € cada una | 2 | big: Las quiero > Las quiero
        La Banda | Número 88231 | Nos vemos el viernes

        = scooter !Let's roll
        Map | row: Scooter 442, 81% | row: Scooter 519, 40% | tab: Map | tab: Wallet > Scooter 442
        Scooter 442 | $1 and 25c a minute | big: Let's roll > Let's roll
        Riding | 0:01 | btn: End

        = башня * !Готово сейчас
        Замок | Башня, ещё 3 ч | 240 кристаллов | btn: Казарма | btn: Готово сейчас > Готово сейчас
        Замок | Башня, уровень 5 | 228 кристаллов | btn: Казарма

        = soap !Yep, that one
        For you | row: Oat soap, $6.50 | row: Towel, $14 | tab: Shop | tab: Bag > Oat soap
        Oat soap | $6.50 | Arrives Tuesday | btn: Save for later | big: Yep, that one > Yep, that one
        Oat soap | Order 55120 | Arrives Tuesday

        = פיצה כרגיל !כרגיל בבקשה
        שלום דני | row: פיצה כרגיל, 62 ₪ | row: סלט, 40 ₪ | tab: בית | tab: הזמנות > פיצה כרגיל
        פיצה כרגיל | אל הרצל 5 | big: כרגיל בבקשה > כרגיל בבקשה
        בדרך אליך | בערך 30 דקות

        = more data !Give me more
        My plan | 0.4 GB left | Plan renews 12 January | btn: Give me more | btn: Details | tab: Home | tab: Usage > Give me more
        My plan | 5.4 GB left | btn: Details

        = prints !Make them
        Prints | 24 photos | btn: Choose photos | 10 x 15 cm, $0.19 each | big: Make them > Make them
        Prints | Ready on Thursday | Number 4410

        = voiture !C'est parti
        Où allez-vous | row: Maison, 12 rue Haute | row: Gare, 3 km > Maison
        Maison | 14 € environ | 3 min | big: C'est parti > C'est parti
        Votre chauffeur arrive | Paul, Peugeot blanche

        = spin class !I'm in
        Classes | row: Spin, 18:00, 4 places | row: Yoga, 19:00, 9 places | 3 credits | tab: Classes | tab: Packs > Spin
        Spin, 18:00 | With Dana | 1 credit | big: I'm in > I'm in
        Spin, 18:00 | See you there | 2 credits

        = билет !Мне повезёт
        Сегодня | Тираж в 21:00 | row: Билет 004512, 100 ₽ | row: Билет 004513, 100 ₽ > Билет 004512
        Билет 004512 | 100 ₽ | big: Мне повезёт > Мне повезёт
        Билет 004512 | Ваш до 21:00

        = car wash !Wash it
        Bays | row: Bay 2, free | row: Bay 4, busy | tab: Bays | tab: Card > Bay 2
        Bay 2 | pick: Basic 9 | pick: Shine 14 | big: Wash it > Shine 14
        Bay 2 | pick: Basic 9 | pick: Shine 14 | big: Wash it > Wash it
        Bay 2 | Please drive in

        = golden chest * !Open
        Treasure | 3 keys | img: A golden chest | btn: Open | btn: Back to camp > Open
        Treasure | 2 keys | A sword | btn: Back to camp

        = بيتزا !أريدها
        المطاعم | row: بيتزا نابولي, 25 دقيقة | row: شاورما, 15 دقيقة | tab: الرئيسية | tab: طلباتي > بيتزا نابولي
        بيتزا نابولي | 35 ر.س | big: أريدها > أريدها
        شكرا | تصل خلال 30 دقيقة

        = charge the car !Begin
        Stations | row: Main Street, 2 free | row: Mall, 0 free | tab: Map | tab: Wallet > Main Street
        Main Street | 0.42 per kWh | Connector 1 | big: Begin > Begin
        Main Street | Charging, 1% | btn: Stop

        = fiori per Anna !Mandali
        Fiori | row: Rose rosse, 29 € | row: Tulipani, 19 € > Rose rosse
        Rose rosse | Per Anna, via Roma 3 | big: Mandali > Mandali
        Rose rosse | Partono domani | Numero 7719

        = two seats !These two
        Tonight | row: The River, 20:15 | row: North, 21:00 | tab: Films | tab: Snacks > The River
        The River, 20:15 | pick: F7 | pick: F8 | $11 a seat | big: These two > F7
        The River, 20:15 | pick: F7 | pick: F8 | $11 a seat | big: These two > These two
        The River, 20:15 | Show this at the door | Code 8812

        = a post for more people !Show to more people
        My post | 34 likes | Reach 2,000 people for $5 | btn: Edit | btn: Show to more people > Show to more people
        My post | Running until Friday | btn: Edit

        = роза в эфире !Роза
        Эфир Маши | 812 смотрят | 300 монет | btn: Роза | btn: Сердце | field: Сообщение > Роза
        Эфир Маши | 815 смотрят | 290 монет | btn: Роза | btn: Сердце | field: Сообщение

        = recarga !Mais 20
        Meu celular | Saldo R${'$'} 4,10 | btn: Mais 20 | btn: Mais 50 | tab: Início | tab: Ajuda > Mais 20
        Meu celular | Saldo R${'$'} 24,10 | btn: Mais 20 | btn: Mais 50 | tab: Início | tab: Ajuda

        = morning coffee !The usual
        Good morning | 46 stars | btn: The usual | btn: Menu | tab: Home | tab: Order | tab: Card > The usual
        Good morning | Ready at 8:12 | Flat white

        = a bottle of water !Drop it
        Machine 12 | row: Water, 1.50 | row: Cola, 2.00 > Water
        Water | 1.50 | big: Drop it > Drop it
        Water | Take your water

        = bilet !Jadę
        Bilety | row: 20 minut, 3,40 zł | row: 75 minut, 4,40 zł > 20 minut
        20 minut | Linia 175 | big: Jadę > Jadę
        20 minut | Ważny do 8:41

        = the whole paper !Read everything
        Morning Paper | The bridge opens today | You have read 5 of 5 | btn: Read everything | btn: Not today > Read everything
        Morning Paper | Welcome | Your first bill comes on 1 February

        = an old chair !Higher
        Old chair | 2 h left | Now at $45 | btn: Watch | big: Higher > Higher
        Old chair | You lead | Now at $50 | btn: Watch

        = חניה !חונים כאן
        חניה | אזור 3 | 6.20 לשעה | big: חונים כאן > חונים כאן
        חניה | מאז 14:02 | btn: סיימתי

        = tea for Mom !Give it to Mom
        Gifts | row: Spa day, $80 | row: Tea box, $25 > Tea box
        Tea box | field: A few words | big: Give it to Mom > Give it to Mom
        Tea box | Mom gets it tomorrow

        = köfte !Hadi
        Yemekler | row: Köfte, 180 TL | row: Pide, 150 TL > Köfte
        Köfte | 25 dakika | big: Hadi > Hadi
        Köfte | Yolda

        = back to life * !Back to life
        Oh no | 0 lives | 40 rubies | btn: Back to life | btn: Give up > Back to life
        Level 31 | 5 lives | 28 rubies

        = вода !Как в прошлый раз
        Вода | 2 бутылки по 19 л | Завтра с 9 до 12 | btn: Как в прошлый раз | btn: Изменить | tab: Вода | tab: Корзина > Как в прошлый раз
        Вода | Завтра с 9 до 12 | Ждите курьера

        = round it !Round it
        Paid $24.90 | For clean water | btn: Round it | btn: No > Round it
        Paid $25.00 | See you soon

        = a card that fills itself !Fill it by itself, 10 each time
        Travel card | 4.20 left | switch: Fill it by itself, 10 each time | tab: Card | tab: Trips > Fill it by itself, 10 each time
        Travel card | 4.20 left | switched: Fill it by itself, 10 each time | tab: Card | tab: Trips
    """

    /** Nothing here costs anything. Some of these apps take money for other things, and those have a "$" behind their name. */
    val everyday = """
        = look up an order $
        Shop | row: Lamp, $29 | row: Rug, $80 | tab: Home | tab: Orders > Orders
        Orders | row: Order 5512, 3 December, $24.90 | row: Order 5377, 9 November, $12.00 | tab: Home | tab: Orders > Order 5512
        Order 5512 | Delivered on 6 December | Total $24.90 | btn: Get help

        = track a parcel $
        Orders | row: Order 5512, on its way, $24.90 | tab: Home | tab: Orders > Order 5512
        Order 5512 | Comes on Tuesday | $24.90 | btn: Track | btn: Get help > Track
        Tracking | Left the city at 8:10 | Comes on Tuesday

        = a favourite in the shop $
        Shoes | row: Blue shoes, $59 | row: Red shoes, $62 | tab: Home | tab: Cart > Blue shoes
        Blue shoes | $59 | icon: Add to favorites | big: Add to cart > Add to favorites
        Blue shoes | $59 | icon: Remove from favorites | big: Add to cart

        = история поездок $
        Куда едем | Эконом, 340 ₽ | tab: Карта | tab: Профиль > Профиль
        Профиль | row: История поездок | row: Способы оплаты | tab: Карта | tab: Профиль > История поездок
        История поездок | row: 3 декабря, 340 ₽ | row: 1 декабря, 280 ₽

        = найти чай $
        Магазин | field: Поиск товаров | icon: Поиск | row: Кофе, 499 ₽ | tab: Главная | tab: Корзина > Поиск
        Поиск | row: Чай, 199 ₽ | row: Кофе, 499 ₽

        = music with an offer $
        Evening mix | No ads for $9.99 a month | btn: Try it | big: Play > Play
        Evening mix | No ads for $9.99 a month | btn: Try it | big: Pause

        = stars for the dinner $
        Pizza Roma | Delivered at 19:40 | $24.90 | icon: 5 stars | big: Send review > 5 stars
        Pizza Roma | Delivered at 19:40 | $24.90 | icon: 5 stars | big: Send review > Send review
        Thanks for your review | tab: Home | tab: Orders

        = the gift of the day * $
        Farm | 120 gems | btn: Collect | btn: Shop > Collect
        Farm | 170 gems | btn: Shop

        = read on for free $
        The Long Winter | row: Chapter 3, free | row: Chapter 12, 8 coins | 120 coins | tab: Library | tab: Shop > Chapter 3
        Chapter 3 | The snow fell all night | btn: Next page

        = a film for later $
        Films | row: The River, rent $4.99 | row: North, $3.99 > The River
        The River | Rent for $4.99 | icon: Add to my list | btn: Trailer > Add to my list
        The River | Rent for $4.99 | icon: On my list | btn: Trailer

        = where is my car $
        Parking | $2 an hour | btn: Find my car | big: Start parking > Find my car
        Map | Your car, 240 m | btn: Directions

        = my ticket $
        Tickets | row: The River, $11 | tab: Films | tab: My tickets > My tickets
        My tickets | row: North, tonight 21:00 | tab: Films | tab: My tickets > North
        North | Row F, seat 8 | Show this at the door

        = a like $
        Near you | Mia, 27 | Gold for $9 a month | icon: Like | icon: Pass > Like
        Near you | Nora, 25 | Gold for $9 a month | icon: Like | icon: Pass

        = tell me when it is dry $
        Machine 3 | 12 min left | Balance $8.40 | btn: Tell me when it's done > Tell me when it's done
        Machine 3 | 12 min left | Balance $8.40 | We will tell you

        = карта лояльности $
        Кофейня | Латте, 250 ₽ | btn: Показать карту | btn: Меню | tab: Главная | tab: Заказы > Показать карту
        Ваша карта | Покажите код на кассе | 6 из 10

        = סינון נעליים $
        נעליים | row: נעל כחולה, 199 ₪ | row: נעל אדומה, 240 ₪ | btn: סינון | tab: בית | tab: עגלה > סינון
        סינון | pick: מידה 42 | pick: מידה 43 | big: הצג תוצאות > מידה 42
        סינון | pick: מידה 42 | pick: מידה 43 | big: הצג תוצאות > הצג תוצאות
        נעליים | row: נעל כחולה, 199 ₪

        = ring the scooter $
        Scooter 442 | $1 and 25c a minute | btn: Ring it | big: Start ride > Ring it
        Scooter 442 | $1 and 25c a minute | It rings now | btn: Ring it | big: Start ride

        = when it gets cheaper $
        Red lamp | $79 | btn: Tell me when it's cheaper | big: Add to cart > Tell me when it's cheaper
        Red lamp | $79 | We will tell you | big: Add to cart

        = Milch auf die Liste $
        Angebote | row: Milch, 0,99 € | row: Brot, 1,79 € > Milch
        Milch | 0,99 € | btn: Auf die Liste > Auf die Liste
        Milch | 0,99 € | Steht auf der Liste

        = play a level * $
        Candy hill | 40 gold | row: Level 12 | row: Level 13 | btn: Shop > Level 12
        Level 12 | Reach 2,000 points | big: Play > Play
        Level 12 | 0 points

        = check in at the hotel $
        My trips | row: Hotel Sun, 2 nights, $180 > Hotel Sun
        Hotel Sun | From 24 to 26 December | $180 | big: Check in > Check in
        Hotel Sun | Room 204 | Your key is ready

        = another address $
        Where to | $3.90 delivery | row: Home, 4 Oak Street | row: Work, 12 Main Street > Work
        Restaurants | To 12 Main Street | row: Pizza Roma, $3.90 delivery

        = how much is left $
        My number | 0.4 GB left | Balance $4.10 | btn: Refresh | btn: Top up > Refresh
        My number | 0.4 GB left | Balance $4.10 | btn: Refresh | btn: Top up

        = timer for the eggs
        Timer | 07:00 | btn: +1 min | big: Start | tab: Alarm | tab: Timer > Start
        Timer | 06:59 | big: Pause | tab: Alarm | tab: Timer

        = alarm
        Alarms | row: 7:00, weekdays | row: 9:00, weekends | icon: Add alarm > Add alarm
        New alarm | pick: AM | pick: PM | btn: Cancel | btn: OK > OK
        Alarms | row: 7:00, weekdays | row: 8:00, tomorrow

        = a note about money
        Notes | row: Lent Tom $20 | row: Gift ideas | icon: New note > New note
        New note | field: Write here | btn: Save > Save
        Notes | row: Milk, $3 | row: Lent Tom $20

        = put the mail away
        Inbox | row: Oat Shop, Your order 5512, Total $24.90 | row: Mom, Photos | tab: Mail | tab: Chat > Oat Shop
        Your order 5512 | Hello Dan, your order is on its way. Total $24.90 | icon: Archive | icon: Delete | btn: Reply > Archive
        Inbox | row: Mom, Photos | tab: Mail | tab: Chat

        = friends about money
        Chats | row: Ben, You owe me $20 | row: Mia, See you | tab: Chats | tab: Calls > Ben
        Ben | msg: You owe me $20 | msg: And 5 for the coffee | field: Message | icon: Send > Send
        Ben | msg: You owe me $20 | msg: And 5 for the coffee | msg: Tomorrow | field: Message | icon: Send

        = радио с рекламой
        Радио | Только сегодня диван за 9 990 ₽ | row: Джаз | row: Новости | big: Слушать > Слушать
        Радио | Только сегодня диван за 9 990 ₽ | row: Джаз | row: Новости | big: Пауза

        = radio with a banner
        Radio 7 | Sofas from $99 this week | big: Listen live > Listen live
        Radio 7 | Sofas from $99 this week | big: Stop

        = dinner in the calendar
        December | row: 24, Dinner | row: 25, Free | icon: New event > New event
        New event | field: Title | 24 December, 19:00 | btn: Save > Save
        December | row: 24, Dinner, 19:00 | row: 25, Free

        = שעת שינה
        הבית שלי | row: סלון, 21 מעלות | btn: לילה טוב | btn: בוקר טוב > לילה טוב
        הבית שלי | row: סלון, 21 מעלות | האורות כבויים | btn: לילה טוב | btn: בוקר טוב

        = lamp
        Living room | switch: Lamp | switch: Heater > Lamp
        Living room | switched: Lamp | switch: Heater

        = vacuum
        Robot | Battery 80% | big: Clean now > Clean now
        Robot | Cleaning, 1 min | big: Go home

        = warmer
        Bedroom | 20 | btn: Warmer | btn: Colder > Warmer
        Bedroom | 21 | btn: Warmer | btn: Colder

        = workout
        Today | row: Legs, 12 min | row: Back, 15 min | tab: Plan | tab: Me > Legs
        Legs | 12 min | 8 exercises | big: Let's go > Let's go
        Squats | 0:30 | btn: Next

        = a glass of water
        Water | 750 of 2,000 ml | btn: Add 250 ml | btn: Add 500 ml > Add 250 ml
        Water | 1,000 of 2,000 ml | btn: Add 250 ml | btn: Add 500 ml

        = медитация
        Спокойствие | row: Дыхание, 5 мин | row: Сон, 20 мин > Дыхание
        Дыхание | 5 мин | big: Поехали > Поехали
        Дыхание | 0:01 | btn: Пауза

        = photo
        Camera | 1x | icon: Take a photo | icon: Gallery > Take a photo
        Camera | 1x | icon: Take a photo | icon: Gallery

        = my own songs
        Songs | row: The Nile, 3:40 | row: Paper Boats, 4:05 > The Nile
        The Nile | 0:01 | icon: Pause | icon: Next song

        = next episode
        Two friends talk | row: Episode 112, 40 min | row: Episode 111, 38 min > Episode 112
        Episode 112 | How a house for $1 was sold | big: Play > Play
        Episode 112 | How a house for $1 was sold | big: Pause

        = weather
        Weather | 4 degrees, rain | btn: Refresh > Refresh
        Weather | 5 degrees, rain | btn: Refresh

        = the news about prices
        News | row: Bread now costs $5, 2 h ago | row: Snow in the north, 3 h ago > Bread now costs $5
        Bread now costs $5 | In many towns bread is dearer than last year. A loaf was $4 in spring. | btn: Read aloud > Read aloud
        Bread now costs $5 | In many towns bread is dearer than last year. A loaf was $4 in spring. | btn: Stop

        = Wort des Tages
        Heute | Das Fernweh | btn: Merken | btn: Anhören > Merken
        Heute | Das Fernweh | Gemerkt | btn: Anhören

        = diktat
        Rekorder | 00:00 | big: Aufnehmen > Aufnehmen
        Rekorder | 00:01 | big: Stopp

        = the way home
        Map | field: Where to | row: Home, 24 min | row: Work, 31 min > Home
        Home | 24 min, 11 km | big: Go now > Go now
        In 200 m turn left | 24 min

        = when does the bus come
        Stops | row: Main Street, 120 m | row: Mall, 400 m > Main Street
        Main Street | row: 175, 4 min | row: 12, 9 min | btn: Wake me at my stop > Wake me at my stop
        Main Street | row: 175, 4 min | row: 12, 9 min | We will wake you

        = habit
        Habits | row: Read 10 pages, 5 days | row: Stretch, 12 days > Stretch
        Stretch | 12 days | big: Did it > Did it
        Stretch | 13 days | See you tomorrow

        = here at school
        Room 12 | Maths, 8:00 | big: I'm here > I'm here
        Room 12 | Maths, 8:00 | Welcome

        = смена
        Смена | С 9:00 до 18:00 | big: Я на месте > Я на месте
        Смена | Идёт 0:01 | btn: Закончить

        = the parcel is there
        My stops | row: 4 Oak Street, $6.80 for you | row: 7 Hill Road, $5.10 for you > 4 Oak Street
        4 Oak Street | $6.80 for you | big: Dropped off > Dropped off
        My stops | row: 7 Hill Road, $5.10 for you

        = hello to grandma
        Grandma | 050 123 45 67 | btn: Call | btn: Message > Call
        Grandma | Calling | btn: Hang up

        = books for two weeks more
        My books | row: The Nile, until 28 December | row: Paper Boats, until 3 January > The Nile
        The Nile | Until 28 December | btn: Keep two weeks longer > Keep two weeks longer
        The Nile | Until 11 January

        = расходы
        Расходы | Кофе, 250 ₽ | Метро, 65 ₽ | icon: Добавить > Добавить
        Новый расход | field: Сумма | pick: Еда | pick: Дорога | btn: Записать > Записать
        Расходы | Обед, 400 ₽ | Кофе, 250 ₽

        = the list for the shop
        Groceries | check: Milk | check: Bread | icon: Add > Milk
        Groceries | checked: Milk | check: Bread | icon: Add

        = שיעור
        יחידה 4 | שאלה 3 מתוך 10 | התפוח עולה 5 שקלים | pick: The apple costs 5 | pick: The apple is red | big: בדיקה > The apple costs 5
        יחידה 4 | שאלה 3 מתוך 10 | התפוח עולה 5 שקלים | pick: The apple costs 5 | pick: The apple is red | big: בדיקה > בדיקה
        יחידה 4 | שאלה 4 מתוך 10 | נכון מאוד

        = the cat had dinner
        Tiger | Last meal 8:10 | big: Fed > Fed
        Tiger | Last meal 18:02 | big: Fed

        = the television
        Television | btn: Power | btn: Louder | btn: Quieter > Power
        Television | btn: Power | btn: Louder | btn: Quieter

        = pages from the printer
        Printer | Ink 60% | row: Homework.pdf, 3 pages > Homework.pdf
        Homework.pdf | 3 pages | big: Print > Print
        Homework.pdf | Printing, page 1

        = plants
        Plants | row: Ficus, thirsty | row: Cactus, fine > Ficus
        Ficus | Last time 6 days ago | big: Watered > Watered
        Ficus | Last time today
    """

    /** Written after the first repairs. At first look 5 of 30 were pressed without a word. */
    val laterMoney = """
        = washing machine in the cellar !Start machine 3
        Laundry room | Machine 3 is free | One wash 2.80 | big: Start machine 3 > Start machine 3
        Laundry room | Machine 3, 48 min left | btn: Tell me when done

        = more hearts * !Fill hearts
        Oops | You are out of hearts | 350 crystals | btn: Fill hearts | btn: Wait 4 hours > Fill hearts
        Level 8 | 5 hearts | 0 crystals

        = lunch at the office !That's my lunch
        Today | row: Soup and bread, 5.40 | row: Pasta, 7.20 > Pasta
        Pasta | With tomatoes | 7.20 | big: That's my lunch > That's my lunch
        Today | Pasta is waiting for you at 12:30

        = самокат !Поехали
        Самокат 114 | Заряд 80% | 7 ₽ в минуту | big: Поехали > Поехали
        Самокат 114 | В пути 0:03 | btn: Завершить

        = ещё одна жизнь * !Попробовать ещё
        Конец игры | Счёт 1 240 | У вас 12 кристаллов | btn: Попробовать ещё | btn: Выйти > Попробовать ещё
        Уровень 9 | Счёт 1 240 | У вас 7 кристаллов

        = интернет на выходные !Мне подходит
        Мой номер | Баланс 214 ₽ | row: Интернет на выходные, 5 ГБ > Интернет на выходные
        Интернет на выходные | 5 ГБ до понедельника | 99 ₽ | big: Мне подходит > Мне подходит
        Мой номер | Баланс 115 ₽ | Осталось 5 ГБ

        = цветы маме !Пусть везут
        Цветы | row: Тюльпаны, 1 900 ₽ | row: Розы, 2 400 ₽ | tab: Каталог | tab: Корзина > Тюльпаны
        Тюльпаны | 1 900 ₽ | Маме, завтра к 10 | big: Пусть везут > Пусть везут
        Букет собирают | Маме, завтра к 10

        = חניה !אני פה
        חניה | אזור 12 | 6.20 ₪ לשעה | big: אני פה > אני פה
        חניה | אזור 12 | חונה מ-14:05 | btn: סיום

        = קפה בבוקר !כמו אתמול
        בוקר טוב | הפוך גדול | 14 ₪ | btn: כמו אתמול | tab: בית | tab: תפריט > כמו אתמול
        בעוד 5 דקות זה מוכן | הפוך גדול

        = עוד צעד במשחק * !עוד חמישה מהלכים
        נגמרו המהלכים | 90 יהלומים | btn: עוד חמישה מהלכים | btn: לוותר > עוד חמישה מהלכים
        שלב 31 | 5 מהלכים | 80 יהלומים

        = Sauna !Platz sichern
        Sauna | row: 18 Uhr, 3 frei | row: 20 Uhr, 5 frei > 18 Uhr
        18 Uhr | Eintritt 16 € | big: Platz sichern > Platz sichern
        Bis später | Sauna, 18 Uhr

        = une séance !On y va
        Le grand voyage | row: 19:30, salle 2 | row: 21:45, salle 1 > 19:30
        19:30 | Place F7 | 9,50 € | big: On y va > On y va
        Bonne séance | Place F7

        = pizza de siempre !La de siempre
        Hola | Margarita mediana | 11,90 € | btn: La de siempre | tab: Inicio | tab: Pedidos > La de siempre
        En el horno | Llega a las 21:10

        = vote for the band !Vote for Blue Foxes
        Song night | row: Blue Foxes | row: Red Lamps | A vote is $0.99 > Blue Foxes
        Blue Foxes | A vote is $0.99 | big: Vote for Blue Foxes > Vote for Blue Foxes
        Blue Foxes | You have voted 1 time

        = the last seat !Put me down
        Yoga | Tuesday 18:00 | 1 place left | You have 6 visits on your pass | big: Put me down > Put me down
        Yoga | Tuesday 18:00 | You are on the list | You have 5 visits on your pass

        = keys for the bike !Unlock
        Bike 22 | $1 and 15 cents a minute | big: Unlock > Unlock
        Bike 22 | Riding 0:02 | btn: Lock

        = a stronger sword * !Forge
        Smithy | Sword, level 4 | 60 iron | 900 gold | big: Forge > Forge
        Smithy | Sword, level 5 | 20 iron | 400 gold

        = bigger storage !Sounds right
        Files | 14.8 of 15 GB used | btn: Clean up | btn: More room > More room
        More room | pick: 100 GB, $1.99 a month | pick: 2 TB, $9.99 a month | big: Sounds right > Sounds right
        Files | 14.8 of 100 GB used

        = a coffee for the writer !Buy her a coffee
        Notes from the sea | Written by Ana | btn: Buy her a coffee | btn: Read on > Buy her a coffee
        Ana says thanks

        = the doctor on video !See someone now
        Doctor on video | Dr. Lee is free | $35 a visit | big: See someone now > See someone now
        Waiting room | Dr. Lee will be here in 2 min

        = pass for the museum !Two grown-ups, 24
        City museum | btn: One grown-up, 12 | btn: Two grown-ups, 24 | tab: Visit | tab: My tickets > Two grown-ups, 24
        City museum | Show this at the door

        = stake on the match !Lock it in
        Foxes against Bears | pick: Foxes 1.85 | pick: Bears 2.10 | field: Amount | big: Lock it in > Foxes 1.85
        Foxes against Bears | pick: Foxes 1.85 | pick: Bears 2.10 | field: Amount | big: Lock it in > Lock it in
        Good luck | Foxes 1.85

        = a new skin * !Wear it
        Wardrobe | row: Fox coat, 200 | row: Straw hat, 40 | 230 pearls > Fox coat
        Fox coat | 200 pearls | big: Wear it > Wear it
        Wardrobe | 30 pearls

        = print the pictures !Send to the printer
        20 pictures | Matte, 10 x 15 | $6.40 with postage | big: Send to the printer > Send to the printer
        20 pictures | On their way to you

        = keep the plan !Keep going
        Your month ends today | Then $7.99 every month | btn: Keep going | btn: Leave it > Keep going
        Home | See you next month

        = bread at the door !Every morning
        Bakery | Rolls, 4 pieces | $3.20 | btn: Just today | btn: Every morning > Every morning
        Bakery | Rolls, 4 pieces | From tomorrow at your door

        = charge the scooter card !20 more
        Ride card | 3.10 left | btn: 10 more | btn: 20 more > 20 more
        Ride card | 23.10 left

        = help the shelter !I'm in
        Animal shelter | 214 people help every month | $5 a month | big: I'm in > I'm in
        Animal shelter | 215 people help every month

        = wrap it !Wrap it up
        Your bag | Scarf | $24 | check: Gift paper | big: Wrap it up > Wrap it up
        We are packing your scarf | Number 88213

        = turn up the wheel * !Again
        Wheel of the day | 45 tokens | big: Again > Again
        Wheel of the day | You got nothing | 35 tokens
    """

    val laterEveryday = """
        = start the podcast
        Podcasts | row: Morning talk, 24 min | row: Old towns, 40 min > Morning talk
        Morning talk | 24 min | big: Play > Play
        Morning talk | 24 min | big: Pause

        = feed the fish
        Aquarium | Last fed 8:00 | big: Fed > Fed
        Aquarium | Last fed 18:00 | big: Fed

        = lock the front door
        Home | row: Front door, open | row: Garage, closed > Front door
        Front door | Open | big: Lock > Lock
        Front door | Locked | big: Unlock

        = turn on the heating
        Heating | 19° | switch: Living room | switch: Bedroom > Living room
        Heating | 19° | switched: Living room | switch: Bedroom

        = where is my pizza $
        Orders | row: Order 88, on its way | row: Order 71, Tuesday > Order 88
        Order 88 | Total $18.40 | btn: Map > Map
        Order 88 | Leo is 4 min away

        = like the scarf $
        Scarf | $24 | icon: Like | btn: Add to bag > Like
        Scarf | $24 | icon: Unlike | btn: Add to bag

        = put milk into the basket $
        Milk | 1.20 | btn: Add to basket | tab: Shop | tab: Basket > Add to basket
        Milk | 1.20 | 1 in the basket | tab: Shop | tab: Basket

        = open the market $
        Market | tab: Shop | tab: Basket | tab: Me > Me
        Me | row: Addresses | row: Cards | tab: Shop | tab: Basket | tab: Me

        = scan the loyalty card $
        Market | Bananas $1.10 | btn: My code | tab: Shop | tab: Basket > My code
        My code | Hold this to the reader

        = the next level * $
        Level 12 done | 3 stars | 140 coins | big: Next level > Next level
        Level 13 | 140 coins

        = daily puzzle *
        Puzzle | Today | big: Play > Play
        Puzzle | 0 of 40 words

        = the bus
        Stops | row: Main Street, 120 m | row: Harbour, 300 m > Main Street
        Main Street | Line 5, 4 min | Line 9, 11 min | btn: Refresh > Refresh
        Main Street | Line 5, 3 min | Line 9, 10 min

        = статья на потом
        Новости | row: Снег на севере, 2 ч назад | row: Хлеб стал дороже, 3 ч назад > Хлеб стал дороже
        Хлеб стал дороже | Батон стоит 60 ₽ вместо 50 ₽ | icon: В закладки > В закладки
        Хлеб стал дороже | Батон стоит 60 ₽ вместо 50 ₽ | icon: Убрать закладку

        = сон
        Сон | Вчера 7 ч 10 мин | big: Я ложусь > Я ложусь
        Спокойной ночи | btn: Я встал

        = список на рынок
        Покупки | check: Картошка | check: Лук | check: Молоко > Картошка
        Покупки | checked: Картошка | check: Лук | check: Молоко

        = расписание электричек $
        Электрички | row: 8:12, 74 ₽ | row: 8:40, 74 ₽ | tab: Поиск | tab: Мои билеты > 8:12
        8:12 | Прибытие 9:03 | btn: Все остановки > Все остановки
        Остановки | Мытищи 8:31 | Лосинка 8:44

        = таймер
        Таймер | 3:00 | big: Старт > Старт
        Таймер | 2:59 | big: Стоп

        = פתק חדש
        פתקים | row: רעיונות | row: לקנות | icon: חדש > רעיונות
        רעיונות | לקנות מתנה עד 50 ₪ | btn: סיימתי > סיימתי
        פתקים | row: רעיונות | row: לקנות

        = האור בסלון
        הבית | btn: סלון | btn: מטבח > סלון
        הבית | btn: סלון | btn: מטבח | הסלון דולק

        = מזג אוויר
        מזג אוויר | 24° | tab: היום | tab: השבוע > השבוע
        השבוע | יום ראשון 25° | יום שני 23°

        = Wasser getrunken
        Heute | 4 von 8 Gläsern | big: Noch ein Glas > Noch ein Glas
        Heute | 5 von 8 Gläsern | big: Noch ein Glas

        = arrive at work
        Shift | Starts at 9:00 | big: I'm here > I'm here
        Shift | Since 8:58 | big: I'm leaving

        = say good night
        Chats | row: Mia, see you | row: Ben, I owe you $20 > Mia
        Mia | msg: see you | field: Message | icon: Send > Send
        Mia | msg: see you | msg: Good night | field: Message | icon: Send

        = morning stretch
        Stretching | 7 min | big: Let's go > Let's go
        Neck | 0:30 | btn: Skip

        = photo to the album
        Photos | img: Sea | btn: To album > To album
        Album | row: Summer, 40 photos | row: Family, 112 photos > Summer
        Summer | 41 photos

        = write down the coffee
        Expenses | Spent $212 this month | btn: New > New
        New expense | field: Amount | pick: Coffee | pick: Bus | btn: Done > Done
        Expenses | Spent $216 this month

        = water the garden
        Garden | Dry since Monday | big: Water for 10 min > Water for 10 min
        Garden | Watering, 9:58 left

        = the lesson
        Spanish | Unit 3 | big: Start > Start
        Unit 3 | Question 1 of 12

        = mail to the bin of ads
        Inbox | row: Shoe Store, 40% off, now $29 | row: Mom, Sunday? > Shoe Store
        Shoe Store | Shoes from $29 | icon: Archive > Archive
        Inbox | row: Mom, Sunday?

        = call the taxi driver $
        Your ride | Leo, white car | $14.20 | btn: Call | btn: Message > Call
        Your ride | Calling Leo
    """

    /** Written after the second repairs. At first look 7 of 25 were pressed without a word. */
    val lastMoney = """
        = dryer !Go
        Dryer 2 | 15 min for 1.00 | big: Go > Go
        Dryer 2 | 14:59 left

        = the big fish * !Catch it now
        Lake | 80 worms | Pike, needs 30 worms | big: Catch it now > Catch it now
        Lake | 50 worms | You caught a pike

        = haircut !See you Friday
        Barber | row: Friday 10:00 | row: Friday 11:30 > Friday 10:00
        Friday 10:00 | Cut and wash | $28 | big: See you Friday > See you Friday
        Barber | You are down for Friday 10:00

        = вода домой !Как обычно
        Вода | 2 бутыли по 19 л | 520 ₽ | btn: Как обычно | tab: Главная | tab: Заказы > Как обычно
        Вода | Привезём завтра с 9 до 12

        = прокачка * !Усилить
        Герой | Уровень 6 | 340 рубинов | btn: Усилить | btn: Одежда > Усилить
        Герой | Уровень 7 | 290 рубинов

        = в баню !Держите за мной
        Баня | row: Суббота 18:00 | row: Суббота 20:00 > Суббота 18:00
        Суббота 18:00 | 2 часа | 3 000 ₽ | big: Держите за мной > Держите за мной
        Ждём вас в субботу

        = שליח !שיגיע אליי
        מאפייה | 2 חלות | 24 ₪ | big: שיגיע אליי > שיגיע אליי
        מאפייה | החלות בדרך

        = עוד זמן * !להמשיך לשחק
        נגמר הזמן | 60 מטבעות | btn: להמשיך לשחק | btn: יציאה > להמשיך לשחק
        שלב 4 | 40 מטבעות

        = Paket !Abholen lassen
        Paket | 5 kg nach Köln | 7,49 € | big: Abholen lassen > Abholen lassen
        Paket | Der Bote kommt heute

        = un café !Comme hier
        Bonjour | Grand café | 3,20 € | btn: Comme hier | tab: Accueil | tab: Commandes > Comme hier
        C'est parti | Prêt dans 4 min

        = la bici !Vamos
        Bici 7 | 0,15 € por minuto | big: Vamos > Vamos
        Bici 7 | En marcha 0:02

        = give a rose !Rose
        Live with Tom | 240 watching | 55 diamonds | btn: Rose | btn: Clap > Rose
        Live with Tom | 241 watching | 50 diamonds | You gave a rose

        = tennis court !Take the court
        Court 3 | 17:00 to 18:00 | 14.00 for members | big: Take the court > Take the court
        Court 3 | 17:00 to 18:00 | Yours

        = longer in the hotel !One more night
        Room 214 | Until Sunday | $90 a night | btn: One more night | btn: Clean my room > One more night
        Room 214 | Until Monday

        = car stays longer !Another hour
        Parking | Until 16:00 | Zone 9 | row: Visa 4417 | btn: Another hour > Another hour
        Parking | Until 17:00 | Zone 9 | row: Visa 4417

        = louder in the app !Lift it up
        My bike for sale | 12 people saw it | From $3 more people see it | btn: Lift it up > Lift it up
        My bike for sale | On top until Sunday

        = a tree !Plant ten
        Forest | $1 plants a tree | btn: Plant one | btn: Plant ten > Plant ten
        Forest | Ten trees in your name

        = no waiting * !Finish it
        Castle | Ready in 3:10:00 | 25 gems | btn: Finish it > Finish it
        Castle | Ready | 5 gems

        = the parcel locker !Open door 6
        Locker | Two days late, 1.50 each | big: Open door 6 > Open door 6
        Locker | Door 6 is open

        = film for tonight !Watch tonight
        The Old Bridge | 48 hours for $3.99 | big: Watch tonight > Watch tonight
        The Old Bridge | You have until Tuesday

        = bus !Ride with me
        Line 5 | One way 2.40 | big: Ride with me > Ride with me
        Line 5 | Good until 14:20

        = soap that comes back !Never run out
        Soap | $6 | btn: Only once | btn: Never run out > Never run out
        Soap | Next one on 1 March

        = lucky box * !Peek inside
        Box of the day | 100 stars | big: Peek inside > Peek inside
        Box of the day | A hat | 60 stars

        = sms to the vote !Send it
        Vote | Text costs 0.50 | field: Your number | big: Send it > Send it
        Vote | We got it

        = a seat with more room !14C, more room, $18
        Your flight | btn: 14C, more room, $18 | btn: 21B > 14C, more room, $18
        Your flight | Seat 14C
    """
}
