package com.zqh7y.showonce.brain.run

import java.time.LocalDate

internal val showDay6: LocalDate = LocalDate.of(2027, 4, 13)

/** The words of the made-up messengers of the sixth exam: one line for a word, in the order of [LANGS]. A % stands for a name or a number. */
internal object Words6 {
    val LANGS = listOf("en", "ru", "he", "uk", "fr")

    private val rows = """
        chats|Inbox|Диалоги|תיבת הודעות|Розмови|Discussions
        stories|Moments|Моменты|רגעים|Миті|Moments
        me|Profile|Профиль|פרופיל|Профіль|Profil
        account|Account: %|Аккаунт: %|חשבון: %|Обліковий запис: %|Compte : %
        search|Find|Найти|איתור|Знайти|Rechercher
        findhint|Find people|Найти людей|איתור אנשים|Знайти людей|Trouver quelqu'un
        nothing|No matches|Совпадений нет|אין התאמות|Збігів немає|Aucun résultat
        pen|New chat|Новый диалог|צ'אט חדש|Нова розмова|Nouvelle discussion
        people|Choose a person|Выберите человека|בחירת איש קשר|Виберіть людину|Choisir une personne
        hint|Aa… say something|Введите текст|מה בא לך לכתוב|Введіть текст|Écrire ici
        send|Send|Отправить|שלח|Надіслати|Envoyer
        mic|Voice note|Голосовое|הקלטה|Голосове|Note vocale
        back|Go back|Вернуться|חזור|Повернутися|Retour
        today|Today|Сегодня|היום|Сьогодні|Aujourd'hui
        yesterday|Yesterday|Вчера|אתמול|Учора|Hier
        online|Online|В сети|מחובר|У мережі|En ligne
        typing|typing…|печатает…|מקליד…|друкує…|écrit…
        lately|Active 2 h ago|Был(а) 2 ч назад|פעיל לפני שעתיים|Був(ла) 2 год тому|Actif il y a 2 h
        sent|Sent|Отправлено|נשלח|Надіслано|Envoyé
        sending|Sending…|Отправка…|בשליחה…|Надсилання…|Envoi…
        failed|Not sent|Не отправлено|לא נשלח|Не надіслано|Non envoyé
        seen|Seen|Просмотрено|נצפה|Переглянуто|Vu
        scheduled|Will be sent at 11:30|Будет отправлено в 11:30|יישלח בשעה 11:30|Буде надіслано об 11:30|Sera envoyé à 11:30
        watch|Sent from your watch|Отправлено с часов|נשלח מהשעון|Надіслано з годинника|Envoyé depuis la montre
        uploading|Uploading %%|Загрузка %%|מעלה %%|Завантаження %%|Envoi %%
        again|Send again|Отправить ещё раз|שלח שוב|Надіслати ще раз|Renvoyer
        you|You|Вы|אני|Ви|Vous
        members|% people|участников: %|% משתתפים|учасників: %|% membres
        stickers|Sticker tray|Стикеры|סטיקרים|Наліпки|Autocollants
        camera|Take photo|Сделать фото|צלם תמונה|Зробити фото|Prendre une photo
        call|Voice call|Голосовой вызов|שיחה קולית|Голосовий виклик|Appel vocal
        end|End call|Завершить|סיום שיחה|Завершити|Raccrocher
        calling|Calling…|Вызов…|מחייג…|Виклик…|Appel en cours…
        declined|Call declined|Вызов отклонён|השיחה נדחתה|Виклик відхилено|Appel refusé
        shutter|Shoot|Снимок|צילום|Знімок|Déclencher
        record|Record|Запись видео|הסרטה|Запис відео|Filmer
        modephoto|Photo|Фото|תמונה|Фото|Photo
        modevideo|Video|Видео|וידאו|Відео|Vidéo
        to|To: %|Кому: %|אל: %|Кому: %|À : %
        reply|Reply|Ответить|השב|Відповісти|Répondre
        replying|Replying to %|В ответ: %|בתשובה אל %|Відповідь: %|En réponse à %
        photo|Photo|Фото|תמונה|Фото|Photo
        callmade|Voice call, 0:12|Голосовой вызов, 0:12|שיחה קולית, 0:12|Голосовий виклик, 0:12|Appel vocal, 0:12
        missed|Missed voice call|Пропущенный вызов|שיחה שלא נענתה|Пропущений виклик|Appel manqué
        choose|Pick a chat to read it here|Выберите диалог, чтобы читать здесь|יש לבחור צ'אט כדי לקרוא כאן|Виберіть розмову, щоб читати тут|Choisissez une discussion
        unread|% new|новых: %|% חדשות|нових: %|% non lus
        adtag|Sponsored|Реклама|ממומן|Реклама|Sponsorisé
        close|Close|Закрыть|סגור|Закрити|Fermer
        cancel|Cancel|Отмена|ביטול|Скасувати|Annuler
        remove|Remove|Убрать|הסר|Прибрати|Retirer
        photoof|Picture of %|Фото: %|תמונת %|Світлина: %|Photo de %
        club|Board games Tuesday|Настолки по вторникам|משחקי קופסה|Настілки щовівторка|Jeux du mardi
        coming|is % coming too?|а % тоже придёт?|גם % באה?|а % теж буде?|est-ce que % vient aussi ?
        dice|I'll bring the dice 🎲|я возьму кубики 🎲|אני מביאה קוביות 🎲|я візьму кубики 🎲|j'apporte les dés 🎲
        self|Notes to myself|Заметки себе|פתקים לעצמי|Нотатки собі|Notes perso
        shop|% Flowers|Цветы от %|הפרחים של %|Квіти від %|Fleurs %
        order|Your order is on its way|Ваш заказ в пути|ההזמנה שלך בדרך|Ваше замовлення в дорозі|Votre commande est en route
        away|🌴 On holiday|🌴 В отпуске|🌴 בחופשה|🌴 У відпустці|🌴 En vacances
        otheracc|3 new messages in your account "%"|3 новых в вашем аккаунте «%»|3 הודעות חדשות בחשבון "%"|3 нових у вашому записі «%»|3 nouveaux messages sur votre compte « % »
        switch|Switch|Перейти|מעבר|Перейти|Changer
        secchats|Chats|Диалоги|צ'אטים|Розмови|Discussions
        secgroups|Groups|Группы|קבוצות|Групи|Groupes
        secmessages|Messages|Сообщения|הודעות|Повідомлення|Messages
        secglobal|Everybody on %|Все в %|כל המשתמשים ב-%|Усі в %|Tout le monde sur %
        half|did you find my grey scarf|ты не находила мой серый шарф|מצאת את הצעיף האפור שלי|ти не бачила мій сірий шарф|tu as trouvé mon écharpe grise
        other|dinner at eight at mum's|ужин в восемь у мамы|ארוחה בשמונה אצל אמא|вечеря о восьмій у мами|dîner à huit heures chez maman
        linkcard|Cinema Lux · two seats, row F|Кино Люкс · два места, ряд F|קולנוע לוקס · שני מקומות, שורה F|Кіно Люкс · два місця, ряд F|Cinéma Lux · deux places, rang F
        file|lease_2027.pdf · 2 MB|договор_2027.pdf · 2 МБ|חוזה_2027.pdf · 2 MB|договір_2027.pdf · 2 МБ|bail_2027.pdf · 2 Mo
        place|My location · Mill Road 4|Моё место · Мельничная, 4|המיקום שלי · דרך הטחנה 4|Моє місце · Млинова, 4|Ma position · 4 rue du Moulin
        picked|3 photos chosen|Выбрано 3 фото|נבחרו 3 תמונות|Вибрано 3 фото|3 photos choisies
        caption|Add a caption|Добавить подпись|הוסף כיתוב|Додати підпис|Ajouter une légende
        plan|Planned for 20:00: %|Запланировано на 20:00: %|מתוזמן ל-20:00: %|Заплановано на 20:00: %|Prévu à 20:00 : %
        reconnect|Reconnecting…|Восстановление связи…|מתחבר מחדש…|Відновлення зв'язку…|Reconnexion…
        outage|We are having some trouble today. Sorry!|Сегодня у нас небольшие неполадки. Простите!|יש אצלנו קצת תקלות היום. סליחה!|Сьогодні в нас невеликі негаразди. Вибачте!|Nous avons quelques soucis aujourd'hui. Désolés !
        flames|🔥 121 days in a row!|🔥 121 день подряд!|🔥 121 ימים ברצף!|🔥 121 день поспіль!|🔥 121 jours de suite !
        sendnow|Send now|Отправить сейчас|שלח עכשיו|Надіслати зараз|Envoyer maintenant
        sendlater|Send later…|Отправить позже…|שלח מאוחר יותר…|Надіслати пізніше…|Envoyer plus tard…
        sendsilent|Send without sound|Отправить без звука|שלח בלי צליל|Надіслати без звуку|Envoyer sans son
        coffee|coffee later? ☕|кофе потом? ☕|קפה אחר כך? ☕|кава потім? ☕|un café après ? ☕
        markread|Mark as read|Прочитано|סמן כנקרא|Прочитано|Marquer comme lu
        wifi|Sign in to the Wi-Fi "Cafe Mila"|Войдите в сеть Wi-Fi «Cafe Mila»|התחברות לרשת "Cafe Mila"|Увійдіть у мережу Wi-Fi «Cafe Mila»|Connectez-vous au Wi-Fi « Cafe Mila »
        signin|Sign in|Войти|התחברות|Увійти|Se connecter
        notnow|Not now|Не сейчас|לא עכשיו|Не зараз|Pas maintenant
        gold|Gold: twice as many flames|Gold: вдвое больше огоньков|Gold: פי שניים להבות|Gold: удвічі більше вогників|Gold : deux fois plus de flammes
        tryfree|Try for free|Попробовать бесплатно|נסיון חינם|Спробувати безкоштовно|Essai gratuit
        webnotify|% wants to show notifications|% хочет показывать уведомления|% רוצה להציג התראות|% хоче показувати сповіщення|% souhaite afficher des notifications
        allow|Allow|Разрешить|אישור|Дозволити|Autoriser
        block|Block|Блокировать|חסימה|Блокувати|Bloquer
        limit|You have used % for 30 minutes today|Сегодня вы провели в % 30 минут|השתמשת ב-% במשך 30 דקות היום|Сьогодні ви провели в % 30 хвилин|Vous avez passé 30 minutes sur % aujourd'hui
        closeapp|Close the app|Закрыть приложение|סגירת האפליקציה|Закрити застосунок|Fermer l'application
        fivemore|5 more minutes|Ещё 5 минут|עוד 5 דקות|Ще 5 хвилин|5 minutes de plus
        alarm|Alarm 9:05 · take the pills|Будильник 9:05 · принять таблетки|שעון מעורר 9:05 · לקחת כדורים|Будильник 9:05 · прийняти ліки|Réveil 9:05 · prendre les cachets
        stop|Stop|Стоп|עצור|Стоп|Arrêter
        snooze|Snooze|Отложить|נודניק|Відкласти|Répéter
        tour1|New: colours for every chat|Новое: цвета для каждого диалога|חדש: צבע לכל צ'אט|Нове: кольори для кожної розмови|Nouveau : une couleur par discussion
        tour2|New: longer voice notes|Новое: длинные голосовые|חדש: הקלטות ארוכות יותר|Нове: довші голосові|Nouveau : notes vocales plus longues
        next|Next|Дальше|הבא|Далі|Suivant
        ready|Done|Готово|סיום|Готово|Terminé
        syncing|Loading your chats, %%|Загружаем ваши диалоги, %%|טוען את הצ'אטים שלך, %%|Завантажуємо ваші розмови, %%|Chargement de vos discussions, %%
        loading|Loading|Загрузка|טוען|Завантаження|Chargement
        colours|% changed the colours of this chat|% поменял(а) цвета диалога|% החליפה את צבעי הצ'אט|% змінює кольори розмови|% a changé les couleurs de la discussion
        more|Show more chats|Показать ещё|הצג עוד צ'אטים|Показати ще|Afficher plus
        istyping|% is typing…|% печатает…|% מקליד/ה…|% друкує…|% écrit…
        left|% is not on this app any more|% больше не пользуется приложением|% כבר לא משתמש/ת באפליקציה|% більше не користується застосунком|% n'utilise plus l'application
        invite|Invite by SMS|Пригласить по SMS|הזמן ב-SMS|Запросити через SMS|Inviter par SMS
        writeas|You write as: %|Вы пишете как: %|כותב/ת בשם: %|Ви пишете як: %|Vous écrivez en tant que : %
        callhow|How do you want to call?|Как позвонить?|איך להתקשר?|Як зателефонувати?|Comment appeler ?
        byphone|Mobile network, costs may apply|Через оператора, платно|רשת סלולרית, בתשלום|Через оператора, платно|Réseau mobile, payant
        byapp|Free over the internet|Бесплатно через интернет|חינם דרך האינטרנט|Безкоштовно через інтернет|Gratuit par internet
        video|Playing: Tiny kitchen|Воспроизводится: Кухня|מתנגן: מטבח קטן|Відтворюється: Кухня|Lecture : Petite cuisine
        rocket|Rocket|Ракета|טיל|Ракета|Fusée
        frog|Frog|Жаба|צפרדע|Жабка|Grenouille
        cake|Cake|Торт|עוגה|Торт|Gâteau
        tabsbtn|Tabs|Вкладки|כרטיסיות|Вкладки|Onglets
        address|Web address|Адрес сайта|כתובת אתר|Адреса сайту|Adresse web
        omnibox|Search or type web address|Введите поисковый запрос или URL|יש לחפש או להקליד כתובת אתר|Введіть пошуковий запит або URL-адресу|Rechercher ou saisir une adresse Web
        settings|Edit my profile|Изменить профиль|עריכת הפרופיל שלי|Змінити профіль|Modifier mon profil
        stranger|Not in your contacts|Нет в ваших контактах|לא באנשי הקשר שלך|Немає у ваших контактах|Pas dans vos contacts
        days|% days|дней: %|% ימים|днів: %|% jours
        tabof|%, tab|%, вкладка|%, כרטיסייה|%, вкладка|%, onglet
        newstory|new moment|новый момент|רגע חדש|нова мить|nouveau moment
        own|Dana|Дана|רונית|Дана|Dana
        second|Dana's shop|Магазин Даны|החנות של רונית|Крамниця Дани|Boutique de Dana
    """.trimIndent().lines().map {
        it.split("|")
    }

    fun of(lang: String): Map<String, String> = rows.associate { r ->
        check(r.size == 1 + LANGS.size) { "words of ${r.first()}" }
        r.first() to r[1 + LANGS.indexOf(lang)]
    }

    private val friendNames = mapOf(
        "en" to "Hazel,Milo Trent,Zoe,Bennett,Clara Osei,Max,Philippa Lane,Eli,Jasmine",
        "ru" to "Алиса,Тимур Зимин,Ян,Василиса,Глеб Орлов,Оля,Екатерина Белая,Макс,Ярослава",
        "he" to "הילה,אורי לביא,גל,שירלי,איתמר צור,דנה,תמר גולן,נועם,עמליה",
        "uk" to "Соломія,Остап Гай,Єва,Мирослава,Данило Бойко,Зоя,Христина Мороз,Іван,Ярина",
        "fr" to "Capucine,Hugo Martel,Léa,Bastien,Inès Morin,Zoé,Mathilde Roux,Paul,Apolline",
    )

    /** Other people whose names look alike. In the order of the friends. */
    private val alikeNames = mapOf(
        "en" to "Hazen,Milo Brent,Zoey,Bennet,Clara Osborne,Maxi,Philippa Land,Elia,Jasmin",
        "ru" to "Алина,Тимур Зимов,Яна,Василий,Глеб Орлик,Юля,Екатерина Белова,Марк,Ярослав",
        "he" to "הילי,אורי לוי,גיל,שירי,איתמר צוק,דינה,תמר גולד,נעם ב,עמית",
        "uk" to "Соломон,Остап Гайда,Євген,Мирослав,Данило Бойчук,Зоряна,Христина Морозюк,Іванна,Ярема",
        "fr" to "Capucin,Hugo Marteau,Léo,Bastienne,Inès Moreau,Zora,Mathilde Rousseau,Paula,Apollinaire",
    )

    private val otherNames = mapOf(
        "en" to
            "Dentist Dr Moss,Book circle,Aunt Bev,Harvey Lind,Gym front desk,Block C neighbours,Noor,Priscilla Wade,Parents 3B,Otis,Leila Frost,Bike repair,Cousin Ned,Band practice,Agnes,Tomasz Wolny,Swim school,Dory,Garden swap,Ike",
        "ru" to
            "Стоматолог Мхов,Книжный кружок,Тётя Белла,Харитон Линд,Спортзал ресепшн,Соседи корпус В,Нура,Прасковья Вад,Родители 3Б,Остап,Лейла Мороз,Ремонт велосипедов,Брат Назар,Репетиция,Агния,Томаш Вольный,Бассейн,Дора,Обмен рассадой,Игнат",
        "he" to
            "רופא שיניים מוס,חוג ספר,דודה בלה,הראל לינד,קבלה חדר כושר,שכנים בניין ג,נור,פנינה ודר,הורים ג2,אופיר,לילה כפור,תיקון אופניים,בן דוד נדב,חזרת להקה,אגת,תומש וולני,בית ספר לשחייה,דורית,החלפת שתילים,איזק",
        "uk" to
            "Стоматолог Мох,Книжковий гурток,Тітка Белла,Харитон Лінд,Спортзал рецепція,Сусіди корпус В,Нура,Параска Вад,Батьки 3Б,Омелян,Лейла Сніг,Ремонт велосипедів,Кузен Назар,Репетиція,Агнія,Томаш Вольний,Басейн,Дора,Обмін розсадою,Гнат",
        "fr" to
            "Dentiste Dr Mousse,Cercle de lecture,Tante Berthe,Hervé Lind,Accueil salle de sport,Voisins bloc C,Nour,Priscille Wade,Parents CE2,Octave,Leïla Givre,Réparation vélos,Cousin Ned,Répétition,Agnès,Tomasz Wolny,École de natation,Dorine,Troc de plantes,Ismaël",
    )

    private val nicks = mapOf("en" to "moonmoth 🦋", "ru" to "лунный мотылёк 🦋", "he" to "פרפר לילה 🦋", "uk" to "нічний метелик 🦋", "fr" to "papillon de nuit 🦋")

    fun friends(lang: String) = friendNames.getValue(lang).split(",")

    fun alike(lang: String, name: String) = alikeNames.getValue(lang).split(",")[friends(lang).indexOf(name)]

    fun others(lang: String) = otherNames.getValue(lang).split(",")

    fun nick(lang: String) = nicks.getValue(lang)

    /** Which of the [others] are groups. */
    val groups = setOf(1, 5, 8, 13, 18)

    val brands = listOf("Pillow & Co", "Runlet", "Green Kettle", "Lampion", "Sock Club")

    /** What people write to each other. No word of it is ever the message of a job. */
    val chatter = listOf("haha", "ok!", "14:30?", "💙", "not sure yet", "🥱", "where?", "in the bus", "🙌", "2 min", "hmm?", "so tired", "🍕", "wow", "see u")
}
