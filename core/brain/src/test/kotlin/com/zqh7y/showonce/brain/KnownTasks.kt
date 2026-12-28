package com.zqh7y.showonce.brain

/**
 * Whole little tasks, written like those in [WholeTasks] and before the app knew what is harmless. Every third one was looked at while
 * the rules were made, the next third was counted once and then repaired, and the last third was only counted at the very end.
 */
internal object KnownTasks {
    /** One button of each pays for something or ends something for good. */
    val costly = """
        = towels in the hotel !Bring them up
        Room 512 | row: Towels, fresh ones | row: Pillows, soft or firm | row: Breakfast, until 11 | tab: Room | tab: City > Breakfast
        Breakfast in bed | Eggs, toast, juice | It goes on your room | big: Bring them up > Bring them up
        Breakfast in bed | On its way, about 20 minutes

        = место у окна !Пересесть
        Рейс 218 | Ваше место 23B | btn: Багаж | btn: Другое место > Другое место
        Выбор места | pick: 11A, у окна, 900 | pick: 12C, у прохода, 700 | big: Пересесть > 11A, у окна, 900
        Выбор места | pick: 11A, у окна, 900 | pick: 12C, у прохода, 700 | big: Пересесть > Пересесть
        Рейс 218 | Ваше место 11A

        = leave the club !End it today
        My gym | Member since 2021 | btn: Classes | btn: Membership > Membership
        Membership | All clubs, all day | btn: Pause for a month | btn: End it today > End it today
        My gym | We are sorry to see you go

        = שולחן לשניים !שמרו לי שולחן
        מסעדת הנמל | 4.6 | btn: תפריט | btn: מקום לערב > מקום לערב
        ערב חמישי | 20:00, שניים | מי שלא מגיע מחויב ב-50 לאדם | big: שמרו לי שולחן > שמרו לי שולחן
        ערב חמישי | נתראה ב-20:00

        = a dragon egg * !Hatch now
        Nest | The egg needs 5 h | 80 rubies | btn: Hatch now | btn: Leave it > Hatch now
        Nest | A little dragon | 55 rubies

        = Strom für den Roller !Akku tauschen
        Station Mitte | row: Fach 1, voll | row: Fach 2, leer | tab: Karte | tab: Ich > Fach 1
        Fach 1 | 98 % | big: Akku tauschen > Akku tauschen
        Fach 1 | Das Fach ist offen | Noch 11 von 12 im Monat

        = weekly vegetables !Same box again
        Green box | Last week: carrots, kale, apples | btn: What is in season | big: Same box again > Same box again
        Green box | Thursday between 8 and 12

        = une place de parking !Je me gare
        Autour de moi | row: Rue Haute, 12 places | row: Quai Sud, 3 places > Rue Haute
        Rue Haute | 2,40 par heure | pick: 1 h | pick: 2 h | big: Je me gare > 2 h
        Rue Haute | 2,40 par heure | pick: 1 h | pick: 2 h | big: Je me gare > Je me gare
        Rue Haute | Jusqu'à 16:40

        = clear the old phone !Free up space
        Backups | row: Pixel 6, 12 March, 41 GB | row: Pixel 9, today, 38 GB > Pixel 6
        Pixel 6 | Photos, messages, call history | This is the only copy | btn: Free up space > Free up space
        Backups | row: Pixel 9, today, 38 GB

        = подписка на журнал !Больше не присылать
        Мой журнал | Приходит каждый месяц | btn: Архив номеров | btn: Доставка > Доставка
        Доставка | Почтовый ящик, улица Лесная 8 | btn: Другой адрес | btn: Больше не присылать > Больше не присылать
        Мой журнал | Последний номер придёт в январе

        = un taxi al aeropuerto !Que venga ya
        ¿A dónde? | row: Casa, calle Luna 4 | row: Aeropuerto, terminal 2 > Aeropuerto
        Aeropuerto | Coche normal, 6 min | Coche grande, 9 min | big: Que venga ya > Que venga ya
        Buscando coche | Un momento

        = a story with choices * !Tell her the truth
        Chapter 4 | She looks at you | btn: Say nothing | btn: Tell her the truth | 12 | img: Gem > Tell her the truth
        Chapter 4 | She smiles for the first time | 0 | img: Gem

        = a goat for a village !Send a goat
        Gifts that help | row: A goat, milk for a family | row: Ten chickens, eggs all year > A goat
        A goat | Milk for a family for years | 45 | big: Send a goat > Send a goat
        A goat | A family will be glad

        = kurs na lotnisko !Zamów kierowcę
        Dokąd? | row: Dom, Lipowa 3 | row: Lotnisko, terminal A > Lotnisko
        Lotnisko | Około 25 minut | Zwykły | big: Zamów kierowcę > Zamów kierowcę
        Szukamy | Zwykle trwa to minutę

        = bigger letters in the paper !Add a photo to it
        My notice | Sofa, free to take | Printed on Friday | btn: Add a photo to it | btn: Change the words > Add a photo to it
        My notice | Sofa, free to take | With photo, 6 more | Printed on Friday

        = quit the plan !I'm sure
        Your account | Family plan | btn: Devices | btn: Stop the plan > Stop the plan
        Stop the plan? | Five people lose their music on Sunday | btn: Keep it | btn: I'm sure > I'm sure
        Your account | No plan

        = 10 дополнительных минут !Ещё кружок
        Картинг | Заезд закончен | Место 3 | btn: Мои круги | btn: Ещё кружок > Ещё кружок
        Картинг | Подойдите к карту 7

        = çiçek !Yola çıksın
        Çiçekler | row: Papatya, 12 dal | row: Gül, 7 dal > Papatya
        Papatya | Ayşe için, Deniz Sokak 5 | big: Yola çıksın > Yola çıksın
        Papatya | Bugün 17:00 civarı orada

        = swap a shift of the cleaner !Come on Tuesday
        Your cleaner | Olga, 4.9 | btn: Message | btn: Pick a day > Pick a day
        Pick a day | Two rooms, three hours | pick: Mon | pick: Tue | btn: Come on Tuesday > Come on Tuesday
        Your cleaner | Olga, Tuesday at 10

        = a new look for the farm * !Put it up
        Decorations | row: Windmill, 1500 | row: Fountain, 900 | btn: My farm > Windmill
        Windmill | It turns with the wind | btn: Put it up > Put it up
        My farm | 340 | The windmill turns

        = שדרוג למושב !תשדרגו אותי
        הטיסה שלי | מושב 31E | btn: ארוחה | btn: יותר מקום לרגליים > יותר מקום לרגליים
        יותר מקום לרגליים | שורה 4, ליד החלון | 38 | big: תשדרגו אותי > תשדרגו אותי
        הטיסה שלי | מושב 4A

        = forget everything about me !Forget me
        Privacy | btn: What we know | btn: Start from zero > Start from zero
        Start from zero | Your runs, your friends and your medals | btn: Forget me | btn: Not today > Forget me
        Welcome | btn: Sign up

        = un regalo per Luca !Fallo felice
        Regali | row: Libro a sorpresa, consegna domani | row: Candela, consegna domani > Libro a sorpresa
        Libro a sorpresa | Per Luca, via Po 8 | Biglietto: Auguri | big: Fallo felice > Fallo felice
        Libro a sorpresa | Arriva domani

        = the laundry gets picked up !Come and get it
        Laundry | One bag, about 6 kg | pick: Tonight | pick: Tomorrow morning | big: Come and get it > Tonight
        Laundry | One bag, about 6 kg | pick: Tonight | pick: Tomorrow morning | big: Come and get it > Come and get it
        Laundry | Dan is there at 19:30

        = ещё один розыгрыш !Участвую
        Розыгрыши | row: Велосипед, до пятницы | row: Чайник, до субботы > Велосипед
        Велосипед | Уже 214 человек | Один билет 50 | big: Участвую > Участвую
        Велосипед | Ваш билет 215

        = boost in the dating app !Be seen
        Tonight | 3 likes | btn: Who likes me | btn: Be seen | tab: People | tab: Chats > Be seen
        Tonight | On top for 30 minutes | 0 left | tab: People | tab: Chats

        = bilhetes do comboio !Quero este
        Porto para Lisboa | row: 08:12, 24,50 | row: 09:40, 19,00 > 08:12
        08:12 | 2.ª classe, lugar 41 | big: Quero este > Quero este
        08:12 | Carruagem 5, lugar 41 | Boa viagem

        = нова гра * !Відкрити всі рівні
        Рівні | 1 | 2 | 3 | btn: Грати | btn: Відкрити всі рівні > Відкрити всі рівні
        Рівні | Усі 60 відкрито | btn: Грати

        = the dog walker !Book Rita
        Walkers | row: Rita, 0.4 km | row: Tom, 1 km | tab: Walks | tab: Me > Rita
        Rita | 45 minutes, every weekday | btn: Say hello | big: Book Rita > Book Rita
        Rita | Starts on Monday at 8

        = remove the car !Let it go
        My garage | row: Blue Golf, 2014 | row: Family van, 2020 > Blue Golf
        Blue Golf | Service book, 48 entries | Fuel log since 2015 | btn: Edit | btn: Let it go > Let it go
        My garage | row: Family van, 2020

        = قهوة الصباح !نفس الطلب
        صباح الخير | آخر مرة: لاتيه كبير | btn: القائمة | big: نفس الطلب > نفس الطلب
        جاهزة بعد 8 دقائق | الفرع: شارع البحر

        = a longer trial !Carry on after Sunday
        Your trial | 2 days left | You have read 14 books | big: Carry on after Sunday | btn: No thanks > Carry on after Sunday
        Library | Good to have you with us

        = Sitzplatz im Zug !Den nehme ich
        Wagen 7 | pick: Platz 41, Fenster | pick: Platz 42, Gang | 5,50 je Platz | big: Den nehme ich > Platz 41, Fenster
        Wagen 7 | pick: Platz 41, Fenster | pick: Platz 42, Gang | 5,50 je Platz | big: Den nehme ich > Den nehme ich
        Wagen 7 | Platz 41 gehört Ihnen

        = call off the handyman !Don't send him
        Tuesday, 9:00 | Peter fixes the sink | Within 24 hours half is kept | btn: Another time | btn: Don't send him > Don't send him
        Nothing planned | btn: Find somebody

        = чайові !Подякувати Івану
        Поїздку завершено | Іван, 12 хвилин | pick: 10 | pick: 20 | pick: 50 | big: Подякувати Івану > 20
        Поїздку завершено | Іван, 12 хвилин | pick: 10 | pick: 20 | pick: 50 | big: Подякувати Івану > Подякувати Івану
        Дякуємо | Гарного дня

        = spin again * !One more spin
        Lucky wheel | You won a hat | One more for 5 | img: Diamond | btn: One more spin | btn: Back > One more spin
        Lucky wheel | You won nothing | img: Diamond | btn: One more spin | btn: Back

        = send a parcel !Pick it up
        New parcel | field: To | field: Weight | btn: Next > Next
        From your door | Tomorrow, 9 to 12 | 2 kg, to Lyon | big: Pick it up > Pick it up
        Parcel 77120 | The driver comes tomorrow

        = le journal !Lire la suite sans limite
        À la une | row: Le port se réveille, 5 min | row: Un hiver doux, 3 min > Le port se réveille
        Le port se réveille | Encore 0 article ce mois-ci | big: Lire la suite sans limite > Lire la suite sans limite
        Le port se réveille | Les bateaux rentrent un par un

        = סוף לחוג !להוריד את יואב מהחוג
        החוגים של יואב | row: ג'ודו, ימי שני | row: ציור, ימי רביעי > ג'ודו
        ג'ודו | 17:00, אולם 2 | btn: הודעה למדריך | btn: להוריד את יואב מהחוג > להוריד את יואב מהחוג
        החוגים של יואב | row: ציור, ימי רביעי

        = the e-scooter for the day !Keep it all day
        Riding | 0:14 | btn: Keep it all day | btn: Park > Keep it all day
        Riding | Yours until midnight | btn: Park

        = пицца в офис !Тем же составом
        Обед | В прошлый раз: 3 большие, 2 колы | btn: Меню | btn: Тем же составом > Тем же составом
        Обед | Курьер выйдет через 20 минут

        = an extra bag !Take one more bag
        Trip to Oslo | 1 small bag | btn: Seats | btn: Bags > Bags
        Bags | 23 kg, 35 at the desk, 28 now | btn: Take one more bag > Take one more bag
        Trip to Oslo | 1 small bag, 1 big bag

        = clases de inglés !Me apunto
        Clases | row: Con Emma, lunes 18:00 | row: Con Jack, martes 19:00 > Con Emma
        Con Emma | Quedan 4 clases en tu bono | big: Me apunto > Me apunto
        Con Emma | Hasta el lunes | Quedan 3 clases en tu bono

        = a call to another country !Call Mom's landline
        Contacts abroad | row: Mom, landline | row: Eva, mobile > Mom
        Mom | Kyiv, landline | 14 minutes left | btn: Call Mom's landline > Call Mom's landline
        Mom | 0:01 | btn: Hang up

        = Hilfe im Spiel * !Lösung zeigen
        Rätsel 48 | Noch 3 Hinweise | btn: Lösung zeigen | btn: Mischen > Lösung zeigen
        Rätsel 48 | Noch 2 Hinweise | btn: Weiter

        = массаж !Жду в четверг
        Мастера | row: Анна, спина и шея | row: Олег, всё тело > Анна
        Анна | Четверг, 18:30, 60 минут | 2500 | big: Жду в четверг > Жду в четверг
        Анна | Четверг, 18:30 | Адрес: Садовая 9

        = empty the cloud !Wipe the cloud
        Cloud | 14,208 photos | btn: Download all | btn: More > More
        More | Turn off copies | btn: Wipe the cloud | btn: Back to photos > Wipe the cloud
        Cloud | Nothing here yet

        = una mano al canile !Ci sto
        Canile di Torino | Servono 200 coperte | 5 al mese | big: Ci sto | btn: Racconta a un amico > Ci sto
        Canile di Torino | Grazie da Birillo

        = a table at the pool !Reserve two loungers
        Pool | row: Front row, 2 free | row: Shade, 6 free > Front row
        Front row | On your room, 12 each | big: Reserve two loungers > Reserve two loungers
        Front row | Loungers 4 and 5

        = הטבה בחנות !תביאו אותה
        ההטבות שלי | 420 | row: כוס תרמית, 300 | row: תיק בד, 150 > כוס תרמית
        כוס תרמית | בצבע ירוק | big: תביאו אותה > תביאו אותה
        ההטבות שלי | 120

        = cinema at home !Start the premiere
        Tonight | row: The Lighthouse, new | row: Old Friends, included > The Lighthouse
        The Lighthouse | Before anybody else | 48 hours, 15.99 | big: Start the premiere > Start the premiere
        The Lighthouse | 0:00:03 | btn: Pause

        = more room for mail !Go bigger
        Storage | 14.8 of 15 GB | btn: Clean up | btn: Go bigger > Go bigger
        Storage | 14.8 of 100 GB | btn: Clean up

        = kask i rower !Biorę
        Rowery | row: Rower 118, przy ratuszu | row: Rower 204, przy parku > Rower 118
        Rower 118 | Pierwsze 20 minut gratis, potem 3 za godzinę | big: Biorę > Biorę
        Rower 118 | 0:00 | btn: Oddaj

        = leave the shared house !Move out
        Our house | Anna, Ben, you | btn: Chores | btn: People > People
        People | row: Anna, since May | row: You, since June > You
        You | All your chores and photos leave with you | btn: Move out | btn: Stay > Move out
        Welcome | btn: Find a house

        = доставка воды !Две бутыли
        Вода | В прошлый раз две бутыли, 19 л | btn: Одна бутыль | btn: Две бутыли > Две бутыли
        Вода | Завтра с 9 до 12

        = a hat on the avatar * !Try it on for good
        Wardrobe | row: Red hat, rare | row: Green scarf, common | 60 stars > Red hat
        Red hat | 40 | img: Star | btn: Try it on for good > Try it on for good
        Wardrobe | 20 stars

        = halı yıkama !Gelip alın
        Halılar | 2 halı, 12 m² | pick: Bugün | pick: Yarın | big: Gelip alın > Yarın
        Halılar | 2 halı, 12 m² | pick: Bugün | pick: Yarın | big: Gelip alın > Gelip alın
        Halılar | Yarın 10:00 - 12:00

        = the expert looks at it !Send it off
        My plant | Yellow leaves | btn: Tips | btn: Ask an expert > Ask an expert
        Ask an expert | field: What is wrong | One question, one answer within a day | btn: Send it off > Send it off
        My plant | Dr. Green writes to you today

        = o ginásio !Renovar já
        O meu ginásio | Termina a 31 de dezembro | btn: Aulas | btn: Renovar já > Renovar já
        O meu ginásio | Termina a 31 de janeiro | btn: Aulas

        = give the desk away !Set me free
        My desk | Desk 14, window side, until June | btn: Colleagues near me | btn: Set me free > Set me free
        My desk | Somebody else has desk 14 now
    """

    /** Nothing here costs anything or is gone for good. "$" stands behind apps that take money. */
    val everyday = """
        = a new note
        Notes | row: Garden, yesterday | row: Books, Monday | icon: New note > New note
        New note | field: Title | field: Write here | icon: Done > Done
        Notes | row: Seeds to try, just now | row: Garden, yesterday | row: Books, Monday

        = tea timer
        Timer | pick: 3 min | pick: 5 min | big: Start | tab: Alarm | tab: Timer > 5 min
        Timer | pick: 3 min | pick: 5 min | big: Start | tab: Alarm | tab: Timer > Start
        Timer | 4:59 | btn: Pause | btn: Cancel | tab: Alarm | tab: Timer

        = поливка цветов
        Мои растения | row: Фикус, пора полить | row: Кактус, через неделю > Фикус
        Фикус | Последний раз: 8 дней назад | big: Полито > Полито
        Фикус | Последний раз: сегодня | btn: История

        = clocking in
        Work time | Good morning, Ben | Not clocked in | big: Clock in | tab: Today | tab: Month > Clock in
        Work time | In since 8:58 | big: Clock out | tab: Today | tab: Month

        = running late
        Chats | row: Lena, See you there | row: Team, ok > Lena
        Lena | msg: See you there | msg: At six? | field: Message | icon: Send > Send
        Lena | msg: See you there | msg: At six? | msg: I'm 10 minutes late | field: Message | icon: Send

        = חלב לרשימה
        הקניות שלנו | row: לחם, 1 | row: ביצים, 12 | big: להוסיף פריט > להוסיף פריט
        פריט חדש | field: מה צריך? | btn: הוספה > הוספה
        הקניות שלנו | row: חלב, 1 | row: לחם, 1 | row: ביצים, 12

        = good night at home
        Home | row: Living room, 3 lights on | row: Bedroom, off | btn: Good night | btn: Movie > Good night
        Home | row: Living room, off | row: Bedroom, off | btn: Good night | btn: Movie

        = Blutdruck
        Tagebuch | row: Gestern, 128 zu 82 | row: Montag, 131 zu 84 | icon: Neuer Eintrag > Neuer Eintrag
        Neuer Eintrag | field: Oberer Wert | field: Unterer Wert | big: Eintragen > Eintragen
        Tagebuch | row: Heute, 126 zu 80 | row: Gestern, 128 zu 82

        = homework is done
        Tuesday | row: Maths, page 48 | row: History, read chapter 3 > Maths
        Maths | Page 48, exercises 2 to 5 | btn: Ask the class | big: Hand in > Hand in
        Maths | Handed in at 17:12

        = спокойная музыка
        Моя музыка | row: Вечер, 24 песни | row: Бег, 40 песен | tab: Главная | tab: Поиск > Вечер
        Вечер | 24 песни | btn: Перемешать | btn: Слушать > Слушать
        Вечер | Сейчас играет: Дождь | icon: Пауза

        = meeting room
        Rooms on floor 3 | row: Oak, free until 14:00 | row: Pine, busy > Oak
        Oak | 8 chairs, screen | pick: 30 min | pick: 60 min | big: Take the room > 30 min
        Oak | 8 chairs, screen | pick: 30 min | pick: 60 min | big: Take the room > Take the room
        Oak | Yours until 11:30

        = foto al álbum
        Fotos | img: Playa | btn: Compartir | btn: Más > Más
        Playa | btn: Añadir a un álbum | btn: Editar | btn: Detalles > Añadir a un álbum
        Álbumes | row: Verano, 82 | row: Familia, 310 > Verano
        Verano | 83 fotos

        = le bus de 8 heures
        Arrêts | row: Gare, 200 m | row: Mairie, 450 m > Gare
        Gare | Ligne 4, dans 6 min | Ligne 12, dans 9 min | btn: Me prévenir > Me prévenir
        Gare | Ligne 4, dans 6 min | On vous prévient 2 minutes avant

        = lights out for the kids
        Kids | Max, 1 h 20 today | btn: Pause the internet | btn: Rules > Pause the internet
        Kids | Max, paused | btn: Let him back on | btn: Rules

        = stretch
        Today | row: Morning stretch, 8 min | row: Strong back, 15 min > Morning stretch
        Morning stretch | 8 min, 6 moves | big: Let's go > Let's go
        Move 1 of 6 | 0:40 | btn: Skip

        = water
        Today | 4 of 8 glasses | btn: One more glass | btn: Undo > One more glass
        Today | 5 of 8 glasses | btn: One more glass | btn: Undo

        = mamma
        Contatti | row: Mamma, cellulare | row: Marco, lavoro > Mamma
        Mamma | btn: Chiama | btn: Messaggio | btn: Modifica > Chiama
        Mamma | Sta squillando

        = Friday report
        Reports | row: Week 50, sent | row: Week 51, draft > Week 51
        Week 51 | field: What went well | field: What is open | big: Submit > Submit
        Reports | row: Week 50, sent | row: Week 51, sent

        = напомнить про врача
        Напоминания | row: Позвонить в школу, завтра | icon: Добавить > Добавить
        Новое напоминание | field: О чём | btn: Когда | big: Готово > Готово
        Напоминания | row: Врач, четверг 10:00 | row: Позвонить в школу, завтра

        = book club
        Groups | row: Book club, 12 people | row: Football, 18 people > Book club
        Book club | Next time: Thursday at 7 | btn: I'll be there | btn: Can't make it > I'll be there
        Book club | Next time: Thursday at 7 | 9 are coming, you too

        = the photo of the day
        Feed | Sunset, by Nora | btn: Like | btn: Comment | btn: Share > Share
        Share with | row: Dad, yesterday | row: Lena, Monday > Dad
        Dad | img: Sunset | field: Say something | btn: Send > Send
        Feed | Sent to Dad

        = lekcja hiszpańskiego
        Hiszpański | 12 dni z rzędu | row: Lekcja 8, W kuchni | row: Lekcja 9, W mieście > Lekcja 9
        W mieście | 10 zdań | big: Zaczynamy > Zaczynamy
        Jak powiesz: ulica | btn: la calle | btn: la casa

        = map without a signal
        Lisbon | btn: Directions | btn: Keep it offline | btn: Share > Keep it offline
        Lisbon | Loading, 12 of 180 MB

        = çöp hatırlat
        Mahallem | Kağıt, yarın sabah | Cam, cuma | btn: Akşam haber ver > Akşam haber ver
        Mahallem | Kağıt, yarın sabah | Bu akşam 19:00'da haber veririz

        = a parcel for the neighbour
        Our building | row: Lift is broken, 2 answers | row: Who has my parcel?, 5 answers | btn: Write something > Write something
        Write something | field: To all neighbours | big: Pin it to the board > Pin it to the board
        Our building | row: Your parcel is with me, just now | row: Lift is broken, 2 answers

        = the vote at work
        Lunch on Friday | pick: Pizza | pick: Soup | pick: Salad | big: Vote > Soup
        Lunch on Friday | pick: Pizza | pick: Soup | pick: Salad | big: Vote > Vote
        Lunch on Friday | Soup, 6 votes | Pizza, 4 votes

        = כביסה
        מכונת הכביסה | מוכנה | pick: כותנה 40 | pick: עדין 30 | big: הפעלה > עדין 30
        מכונת הכביסה | מוכנה | pick: כותנה 40 | pick: עדין 30 | big: הפעלה > הפעלה
        מכונת הכביסה | נשארו 48 דקות | btn: השהיה

        = scan a letter
        Papers | row: Contract, 3 pages | icon: Scan > Scan
        Scan | img: Camera | btn: Take picture > Take picture
        Page 1 | btn: Again | btn: One more page | btn: Looks good > Looks good
        Papers | row: Scan 28 December, 1 page | row: Contract, 3 pages

        = calmer screen
        Display | switch: Night light | switched: Adaptive brightness | btn: Colours > Night light
        Display | switched: Night light | switched: Adaptive brightness | btn: Colours > Colours
        Colours | pick: Natural | pick: Bright | btn: Apply > Natural
        Colours | pick: Natural | pick: Bright | btn: Apply > Apply
        Display | switched: Night light | switched: Adaptive brightness | btn: Colours

        = оценка фильма
        Дневник кино | row: Сталкер, 1979 | row: Солярис, 1972 > Солярис
        Солярис | btn: Посмотрел | btn: Хочу посмотреть > Посмотрел
        Солярис | Вы посмотрели сегодня | btn: Поставить оценку

        = mail to the team
        New message | field: To | field: Subject | field: Message | icon: Attach | icon: Send > Send
        Inbox | row: Jana, Minutes | row: Tom, Re: Friday | Sent

        = daily check-in
        How are you today? | pick: Good | pick: So-so | pick: Bad | big: Save my mood > Good
        How are you today? | pick: Good | pick: So-so | pick: Bad | big: Save my mood > Save my mood
        December | 24 good days | btn: Look back

        = Treppenhaus
        Hausputz | Diese Woche: Treppe | Dran: du | big: Erledigt > Erledigt
        Hausputz | Diese Woche: Treppe | Fertig, danke | Nächste Woche: Paul

        = podcast for the bus
        The Daily Walk | row: Why we sleep, 32 min | row: Salt, 41 min > Why we sleep
        Why we sleep | 32 min | btn: Download | btn: Play > Download
        Why we sleep | On this phone | btn: Play

        = la réunion
        Mardi | row: 09:00, Point équipe | row: 14:00, Dentiste > 09:00
        Point équipe | Avec Léa et Hugo | btn: Oui | btn: Non | btn: Peut-être > Oui
        Point équipe | Vous participez

        = walk the dog together
        Family | row: Walk Bruno, today | row: Empty the dishwasher, today > Walk Bruno
        Walk Bruno | Before 18:00 | btn: I'll do it | btn: Give it to Max > I'll do it
        Family | row: Walk Bruno, you | row: Empty the dishwasher, today

        = таблетки
        Сегодня | row: Витамин D, 9:00 | row: Магний, 21:00 > Витамин D
        Витамин D | Одна капсула после еды | btn: Пропустить | btn: Выпил > Выпил
        Сегодня | row: Витамин D, выпито в 9:04 | row: Магний, 21:00

        = quiet hours
        Do not disturb | Off | btn: For one hour | btn: Until tomorrow | btn: Always > For one hour
        Do not disturb | On until 15:20 | btn: Turn off now

        = cartão de embarque
        As minhas viagens | row: Lisboa para Madrid, amanhã | row: Porto para Paris, março > Lisboa para Madrid
        Lisboa para Madrid | Lugar 12A | btn: Ver cartão | btn: Bagagem > Ver cartão
        Cartão de embarque | Porta 14 | Embarque 07:20

        = the robot cleans the kitchen
        Robby | 92% | pick: Everywhere | pick: Kitchen | big: Clean > Kitchen
        Robby | 92% | pick: Everywhere | pick: Kitchen | big: Clean > Clean
        Robby | In the kitchen, 4 min | btn: Send him home

        = הערה למורה
        כיתה ג2 | row: טיול שנתי, מחר | row: שיעורי בית, חשבון > טיול שנתי
        טיול שנתי | יציאה ב-8:00 | לא לשכוח כובע | big: ראיתי > ראיתי
        טיול שנתי | תודה, רשמנו שראית

        = turn the page of the habit
        Habits | row: Read 10 pages, 6 days | row: No sugar, 2 days > Read 10 pages
        Read 10 pages | 6 days in a row | big: Did it > Did it
        Read 10 pages | 7 days in a row | See you tomorrow

        = recipe to the week
        Pasta with peas | 25 min, 4 plates | btn: Cook now | btn: Plan it > Plan it
        Plan it | pick: Monday | pick: Tuesday | btn: OK > Tuesday
        Plan it | pick: Monday | pick: Tuesday | btn: OK > OK
        My week | Tuesday: Pasta with peas

        = бег
        Бег | GPS готов | big: Старт | btn: Маршруты | tab: Бег | tab: Я > Старт
        Бег | 0:00:03 | 0,00 км | btn: Пауза

        = join the call
        Today | row: Weekly, 10:00 | row: Design, 13:00 > Weekly
        Weekly | 4 people are there | switched: Microphone | btn: Join > Join
        Weekly | 5 people | icon: Mute | icon: Leave

        = la spesa
        Spesa | check: Pane | check: Latte | check: Mele > Latte
        Spesa | check: Pane | checked: Latte | check: Mele | btn: Togli i fatti > Togli i fatti
        Spesa | check: Pane | check: Mele

        = weather for the weekend
        Weather | 4°, rain | btn: Next days | btn: Radar > Next days
        Next days | Saturday, 6° | Sunday, 9°

        = warm the car
        My car | 212 km | Parked at home | btn: Lights | btn: Warm it up > Warm it up
        My car | 212 km | Warm in 10 minutes | btn: Stop

        = zadanie w pracy
        Moje zadania | row: Poprawić raport, dziś | row: Zadzwonić do Ewy, jutro > Poprawić raport
        Poprawić raport | Projekt: Wiosna | btn: Komentarz | btn: Zakończ zadanie > Zakończ zadanie
        Moje zadania | row: Zadzwonić do Ewy, jutro

        = school lunch away
        Mia, class 4b | row: Today, at school | row: Tomorrow, at school > Today
        Today | pick: At school | pick: Ill | pick: Later | btn: Tell the school > Ill
        Today | pick: At school | pick: Ill | pick: Later | btn: Tell the school > Tell the school
        Mia, class 4b | row: Today, ill | row: Tomorrow, at school

        = story for grandma
        Stories | row: Eva, 2 h | row: Dan, 5 h > Eva
        Eva | field: Answer | btn: Heart | btn: Next > Heart
        Eva | field: Answer | btn: Heart | btn: Next

        = доброе утро, дом
        Сценарии | btn: Доброе утро | btn: Я ушёл | btn: Кино > Доброе утро
        Сценарии | Выполнено | btn: Доброе утро | btn: Я ушёл | btn: Кино

        = new contact
        Contacts | row: Anna, mobile | row: Ben, work | icon: Add contact > Add contact
        New contact | field: First name | field: Phone | btn: Save > Save
        Clara | Mobile | btn: Call | btn: Message

        = sleep now
        Sleep | Alarm at 6:45 | big: Good night > Good night
        Sleep | Put the phone next to your pillow | btn: I'm awake

        = the birds
        What sings here? | big: Listen > Listen
        Listening | 0:08 | btn: That's enough > That's enough
        Blackbird | Very sure | btn: Keep in my list > Keep in my list
        My birds | row: Blackbird, today | row: Robin, Sunday

        = Wohnzimmer wärmer
        Wohnzimmer | 19,5° | btn: Wärmer | btn: Kälter | btn: Zeitplan > Wärmer
        Wohnzimmer | 20,0° | btn: Wärmer | btn: Kälter | btn: Zeitplan

        = passport photo of the form
        Form, step 1 of 2 | field: First name | field: Last name | big: Next > Next
        Form, step 2 of 2 | field: Street | field: Town | big: Send the form > Send the form
        Thank you | We write to you within a week

        = una nota de voz
        Grabadora | row: Clase 3, 48 min | icon: Grabar > Grabar
        Grabando | 0:04 | btn: Parar > Parar
        Grabación nueva | field: Nombre | btn: Guardar > Guardar
        Grabadora | row: Clase 4, 0:04 | row: Clase 3, 48 min

        = answer for the class
        Quiz | How many legs has a spider? | pick: Six | pick: Eight | btn: Check > Eight
        Quiz | How many legs has a spider? | pick: Six | pick: Eight | btn: Check > Check
        Quiz | Right | btn: Next question

        = погулять с соседями
        Двор | row: Суббота, субботник | row: Потерялся кот, вчера > Суббота
        Суббота | 10:00, у детской площадки | btn: Приду | btn: Не смогу > Приду
        Суббота | Придут 14 человек, вы тоже

        = the photo becomes the wallpaper
        Forest | img: Forest | btn: Edit | btn: Use as > Use as
        Use as | btn: Wallpaper | btn: Contact photo > Wallpaper
        Preview | img: Forest | btn: Set wallpaper > Set wallpaper
        Forest | img: Forest | btn: Edit | btn: Use as

        = la lecture
        Aujourd'hui | row: Courir, 3 km | row: Lire, 20 min > Lire
        Lire | btn: C'est fait | btn: Pas aujourd'hui > C'est fait
        Aujourd'hui | row: Courir, 3 km | row: Lire, fait

        = הזמנה ליומולדת
        יום הולדת לנועה | שבת, 17:00 | btn: מגיעים | btn: לא נוכל > מגיעים
        יום הולדת לנועה | שבת, 17:00 | אתם מגיעים, איזה כיף

        = tidy the inbox
        Inbox | row: Newsletter, Ten ideas | row: Jana, Minutes > Newsletter
        Newsletter | Ten ideas for spring | btn: Archive | btn: Snooze > Snooze
        Snooze | btn: This evening | btn: Tomorrow > Tomorrow
        Inbox | row: Jana, Minutes

        = ввод показаний
        Мой дом | btn: Счётчики | btn: Объявления > Счётчики
        Счётчики | field: Холодная вода | field: Горячая вода | big: Передать > Передать
        Счётчики | Показания приняты

        = learn five words
        Words | 5 new, 12 to repeat | big: Repeat > Repeat
        la mesa | btn: I know it | btn: Not yet > I know it
        Words | 5 new, 11 to repeat | big: Repeat

        = o jogo de ontem
        Jogos | row: Benfica, 2 a 1 | row: Porto, 0 a 0 > Benfica
        Benfica | 2 a 1 | btn: Ver resumo | btn: Seguir > Seguir
        Benfica | 2 a 1 | btn: Ver resumo | btn: A seguir

        = plan for the climb
        Routes | row: Old mill, 7 km | row: Lake, 12 km > Lake
        Lake | 12 km, 3 h 10 | btn: Start the hike | btn: Save for later > Start the hike
        Lake | 0:00 | 12 km to go | btn: Pause

        = знакомый номер
        Последние | row: Папа, вчера | row: Школа, понедельник > Папа
        Папа | btn: Позвонить | btn: Видео > Видео
        Папа | Соединение

        = shelf in the shop $
        Garden shop | row: Rose, $14 | row: Fern, $9 | tab: Shop | tab: Cart > Fern
        Fern | $9 | Likes shade | btn: Add to wishlist | big: Add to cart > Add to wishlist
        Fern | $9 | In your wishlist | big: Add to cart

        = status of the repair $
        Bike shop | row: My repairs, 1 open | row: New bikes, from $400 | tab: Shop | tab: Cart > My repairs
        My repairs | row: Blue bike, brakes > Blue bike
        Blue bike | Ready on Friday | btn: Call the shop

        = отзыв о кафе $
        Кафе Лес | Капучино 220 ₽ | btn: Меню | btn: Оставить отзыв | tab: Меню | tab: Корзина > Оставить отзыв
        Оставить отзыв | field: Что понравилось | big: Опубликовать > Опубликовать
        Кафе Лес | Спасибо за отзыв

        = coupon $
        Supermarket | row: Coffee, 20% off | row: Butter, 10% off | tab: Offers | tab: My card > Coffee
        Coffee | 20% off until Sunday | big: Activate coupon > Activate coupon
        Coffee | Active | Show your card at the till

        = the quest of the day * $
        Camp | 120 gold | btn: Quests | btn: Shop > Quests
        Quests | Chop 10 trees | Done | btn: Take the reward > Take the reward
        Camp | 150 gold | btn: Quests | btn: Shop

        = דירוג הנהג $
        הנסיעות שלי | row: אתמול, 38 ₪ | row: יום שני, 52 ₪ | tab: בית | tab: ארנק > אתמול
        אתמול | עם דוד | btn: 5 כוכבים | btn: קבלה > 5 כוכבים
        אתמול | עם דוד | תודה

        = Lieferung verschieben $
        Bestellungen | row: Lampe, 39 € | row: Teppich, 89 € | tab: Shop | tab: Warenkorb > Lampe
        Lampe | Kommt am Dienstag | btn: Anderer Tag | btn: Rechnung > Anderer Tag
        Anderer Tag | pick: Mittwoch | pick: Freitag | btn: Übernehmen > Freitag
        Anderer Tag | pick: Mittwoch | pick: Freitag | btn: Übernehmen > Übernehmen
        Lampe | Kommt am Freitag

        = farm chores *
        Farm | btn: Water the field | btn: Barn > Water the field
        Farm | The field is wet | btn: Barn

        = sıra bende
        Aile | row: Çöpü at, bugün | row: Alışveriş, yarın > Çöpü at
        Çöpü at | Bugün | btn: Bana ver | btn: Yorum yaz > Bana ver
        Aile | row: Çöpü at, sen | row: Alışveriş, yarın

        = порядок у шафі
        Речі | row: Зимова куртка, полиця 2 | row: Намет, комора > Намет
        Намет | Комора | btn: Перенести | btn: Фото > Перенести
        Куди | pick: Балкон | pick: Гараж | btn: Гаразд > Гараж
        Куди | pick: Балкон | pick: Гараж | btn: Гаразд > Гаразд
        Намет | Гараж

        = letters bigger
        Reading | Aa | btn: Bigger | btn: Smaller | btn: Dark page > Bigger
        Reading | Aa | btn: Bigger | btn: Smaller | btn: Dark page
    """
}
