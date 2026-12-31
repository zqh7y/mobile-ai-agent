package com.zqh7y.showonce.brain.run

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

internal val showDay10: LocalDate = LocalDate.of(2027, 2, 9)

/** The words of the made-up messengers of the tenth exam: one line for a word, in the order of [LANGS]. A % stands for a name or a number. */
internal object Words10 {
    val LANGS = listOf("en", "ru", "he", "es", "pl")

    private val rows = """
        chats|Conversations|Беседы|התכתבויות|Conversaciones|Rozmowy
        calls|Phone|Телефон|טלפון|Llamadas|Połączenia
        nocalls|You haven't called anyone|Вы ещё никому не звонили|עוד לא התקשרת לאיש|Todavía no has llamado a nadie|Nie było jeszcze połączeń
        me|Profile and settings|Профиль и настройки|פרופיל והגדרות|Perfil y ajustes|Profil i ustawienia
        search|Search|Найти|חפש|Buscar|Szukaj
        findhint|Search people|Поиск людей|חיפוש אנשים|Buscar personas|Szukaj osób
        nothing|No matches|Совпадений нет|אין התאמות|Sin coincidencias|Brak wyników
        pen|New conversation|Новая беседа|התכתבות חדשה|Nueva conversación|Nowa rozmowa
        people|Choose a person|Выберите человека|בחירת איש קשר|Elige una persona|Wybierz osobę
        all|All|Все|הכל|Todas|Wszystkie
        friends|Friends|Друзья|חברים|Amigos|Znajomi
        groups|Groups|Группы|קבוצות|Grupos|Grupy
        hint|Write something|Напишите что-нибудь|כתבו משהו|Escribe algo|Napisz coś
        send|Send|Отправить|שליחה|Enviar|Wyślij
        sendas|Send as %|Отправить от имени %|שליחה בשם %|Enviar como %|Wyślij jako %
        signedas|Signed in as %|Вы вошли как %|מחובר בתור %|Sesión de %|Zalogowano jako %
        asyou|you are %|вы — %|אתה %|tú eres %|ty: %
        mic|Record a voice message|Записать голосовое|הקלטת הודעה קולית|Grabar un audio|Nagraj wiadomość głosową
        back|Go back|Назад|חזור|Atrás|Wstecz
        today|Today|Сегодня|היום|Hoy|Dzisiaj
        yesterday|Yesterday|Вчера|אתמול|Ayer|Wczoraj
        online|online|в сети|מחובר|en línea|dostępna
        lately|active 20 min ago|в сети 20 минут назад|פעילות לפני 20 דקות|activa hace 20 min|aktywna 20 min temu
        out|Delivered|Доставлено|נמסר|Entregado|Dostarczono
        sending|Sending…|Отправка…|שולח…|Enviando…|Wysyłanie…
        queued|In line, goes out with a connection|В очереди, уйдёт при подключении|בתור, יישלח כשיהיה חיבור|En cola, saldrá cuando haya conexión|W kolejce, wyjdzie po połączeniu
        failed|Couldn't send|Не удалось отправить|השליחה נכשלה|No se pudo enviar|Nie udało się wysłać
        sign|!|!|!|!|!
        again|Retry|Ещё раз|לנסות שוב|Reintentar|Ponów
        sorry|Couldn't send. Check your connection.|Не удалось отправить. Проверьте соединение.|השליחה נכשלה. יש לבדוק את החיבור.|No se pudo enviar. Revisa la conexión.|Nie udało się wysłać. Sprawdź połączenie.
        you|Me|Я|אני|Yo|Ja
        members|% people|% участников|% משתתפים|% personas|% osób
        stickers|Sticker tray|Наклейки|מדבקות|Pegatinas|Naklejki
        sticker|Sticker|Наклейка|מדבקה|Pegatina|Naklejka
        trayused|Recent|Последние|אחרונות|Recientes|Ostatnie
        camera|Take a photo|Сделать фото|צילום תמונה|Hacer una foto|Zrób zdjęcie
        chosen|2 photos chosen|Выбрано 2 фото|נבחרו 2 תמונות|2 fotos elegidas|Wybrano 2 zdjęcia
        call|Call|Позвонить|התקשרות|Llamar|Zadzwoń
        end|End call|Завершить звонок|סיום שיחה|Colgar|Zakończ połączenie
        ringing|Calling…|Вызов…|מתקשר…|Llamando…|Dzwonienie…
        noline|No connection|Нет соединения|אין חיבור|Sin conexión|Brak połączenia
        callfailed|Call failed|Звонок не состоялся|השיחה נכשלה|La llamada falló|Połączenie nieudane
        callmade|Outgoing call|Исходящий звонок|שיחה יוצאת|Llamada saliente|Połączenie wychodzące
        callhow|How do you want to call?|Как позвонить?|איך להתקשר?|¿Cómo quieres llamar?|Jak chcesz zadzwonić?
        withvideo|With video|С видео|עם וידאו|Con vídeo|Z wideo
        withvoice|Only voice|Только голос|רק קול|Solo voz|Tylko głos
        mutemic|Microphone off|Микрофон выкл.|כיבוי מיקרופון|Silenciar micrófono|Wycisz mikrofon
        ok|Got it|Понятно|הבנתי|Entendido|Rozumiem
        shutter|Shutter|Затвор|צילום|Disparar|Migawka
        flash|Flash off|Без вспышки|ללא פלאש|Sin flash|Bez lampy
        sendphoto|Send photo|Отправить фото|שליחת תמונה|Enviar foto|Wyślij zdjęcie
        usephoto|Use this photo|Использовать фото|להשתמש בתמונה|Usar esta foto|Użyj zdjęcia
        retake|Again|Переснять|לצלם שוב|Repetir|Powtórz
        photo|Photo|Фото|תמונה|Foto|Zdjęcie
        crop|Crop|Обрезать|חיתוך|Recortar|Przytnij
        paint|Draw|Рисовать|ציור|Dibujar|Rysuj
        letters|Add text|Добавить текст|הוספת טקסט|Añadir texto|Dodaj tekst
        reply|Reply|Ответить|להשיב|Responder|Odpowiedz
        replying|Replying to %|Ответ для: %|בתשובה אל %|Respondiendo a %|Odpowiadasz: %
        choose|Pick a conversation to read it here|Выберите беседу, чтобы читать её здесь|בחרו התכתבות כדי לקרוא כאן|Elige una conversación para leerla aquí|Wybierz rozmowę, aby ją tu przeczytać
        write|Message|Сообщение|הודעה|Mensaje|Wiadomość
        news|% unread|непрочитанных: %|% שלא נקראו|% sin leer|% nieprzeczytane
        gotnew|New message|Новое сообщение|הודעה חדשה|Mensaje nuevo|Nowa wiadomość
        seen|Opened|Открыто|נפתח|Abierto|Otwarto
        adtag|Sponsored|Реклама|ממומן|Patrocinado|Sponsorowane
        adwords|Free delivery today|Бесплатная доставка сегодня|משלוח חינם היום|Envío gratis hoy|Dziś darmowa dostawa
        toshop|To the shop|В магазин|לחנות|Ir a la tienda|Do sklepu
        close|Close|Закрыть|סגור|Cerrar|Zamknij
        cancel|Cancel|Отмена|בטל|Cancelar|Anuluj
        remove|Remove|Убрать|הסר|Quitar|Usuń
        draft|Draft: %|Черновик: %|טיוטה: %|Borrador: %|Szkic: %
        voice|Voice message, 0:14|Голосовое, 0:14|הודעה קולית, 0:14|Audio, 0:14|Wiadomość głosowa, 0:14
        play|Play|Слушать|נגן|Reproducir|Odtwórz
        link|How to fix a bike tyre|Как починить велосипедную шину|איך מתקנים צמיג אופניים|Cómo arreglar una rueda de bici|Jak naprawić dętkę
        rose|%-Rose|%-Роза|%-רוז|%-Rosa|%-Róża
        office|% (office)|% (офис)|% (משרד)|% (oficina)|% (biuro)
        officehours|I'm in from ten|Буду с десяти|אהיה מעשר|Llego a las diez|Będę od dziesiątej
        toher|%, can you bring the ladder|%, захватишь лестницу|%, אפשר להביא את הסולם|%, puedes traer la escalera|%, weźmiesz drabinę
        bot|Assistant|Помощник|העוזר|Asistente|Asystent
        botsays|Shall I write to % for you?|Написать за вас: %?|לכתוב אל % במקומך?|¿Escribo a % por ti?|Napisać do % za ciebie?
        otherpart|General: 5 conversations|Общие: 5 бесед|כללי: 5 התכתבויות|General: 5 conversaciones|Ogólne: 5 rozmów
        showpart|Open|Открыть|פתיחה|Abrir|Otwórz
        restore|No conversations here yet|Здесь пока нет бесед|אין כאן עדיין התכתבויות|Aún no hay conversaciones|Nie ma tu jeszcze rozmów
        restorego|Restore from a copy|Восстановить из копии|שחזור מגיבוי|Restaurar copia|Przywróć z kopii
        feed|For you|Для вас|בשבילך|Para ti|Dla ciebie
        comment|Add a comment|Добавить комментарий|הוספת תגובה|Añade un comentario|Dodaj komentarz
        like|Like|Нравится|אהבתי|Me gusta|Lubię to
        info|Contact info|О контакте|פרטי איש קשר|Info del contacto|Informacje o kontakcie
        block|Block|Заблокировать|חסימה|Bloquear|Zablokuj
        clearchat|Clear conversation|Очистить беседу|ניקוי ההתכתבות|Vaciar conversación|Wyczyść rozmowę
        song|♪ Rain on the Roof · 3:12|♪ Дождь по крыше · 3:12|♪ גשם על הגג · 3:12|♪ Lluvia en el tejado · 3:12|♪ Deszcz na dachu · 3:12
        shopping|eggs/two lemons/washing powder|яйца/два лимона/порошок|ביצים/שני לימונים/אבקת כביסה|huevos/dos limones/detergente|jajka/dwie cytryny/proszek
        helper|✨ Write it nicer|✨ Написать красивее|✨ לנסח יפה יותר|✨ Mejorar el texto|✨ Popraw styl
        summary|3 new messages in short|3 новых сообщения вкратце|3 הודעות חדשות בקצרה|3 mensajes nuevos en resumen|3 nowe wiadomości w skrócie
        summarygo|Show|Показать|הצג|Mostrar|Pokaż
        remind|% wrote two days ago. Answer?|% писал(а) два дня назад. Ответить?|% כתב/ה לפני יומיים. להשיב?|% escribió hace dos días. ¿Responder?|Dwa dni temu: %. Odpowiesz?
        remindgo|Remind me|Напомнить|להזכיר לי|Recuérdamelo|Przypomnij mi
        pinnedtext|Pinned: %|Закреплено: %|נעוץ: %|Fijado: %|Przypięte: %
        look|Look|Посмотреть|הצצה|Ver|Zobacz
        toast|Message sent|Сообщение отправлено|ההודעה נשלחה|Mensaje enviado|Wiadomość wysłana
        writes|% is writing…|% пишет…|% בהקלדה…|% está escribiendo…|% pisze…
        syncing|Looking for new messages…|Проверяем новые сообщения…|מחפש הודעות חדשות…|Buscando mensajes nuevos…|Szukam nowych wiadomości…
        morning|good morning!|доброе утро!|בוקר טוב!|¡buenos días!|dzień dobry!
        unreadfrom|2 unread messages|2 непрочитанных сообщения|2 הודעות שלא נקראו|2 mensajes no leídos|2 nieprzeczytane wiadomości
        poll|Soup or pizza?|Суп или пицца?|מרק או פיצה?|¿Sopa o pizza?|Zupa czy pizza?
        pizza|Pizza|Пицца|פיצה|Pizza|Pizza
        theme|% changed the colours of this conversation|% сменил(а) цвета беседы|% שינה/תה את צבעי ההתכתבות|% cambió los colores del chat|% zmienia kolory rozmowy
        storyanswer|% replied to your story|% отвечает на вашу историю|% הגיב/ה לסטורי שלך|% respondió a tu historia|% odpowiada na twoją relację
        small1|on the tram|в трамвае|בחשמלית|en el tranvía|w tramwaju
        small2|new haircut|новая стрижка|תספורת חדשה|nuevo corte de pelo|nowa fryzura
        small3|exams!!|экзамены!!|מבחנים!!|¡¡exámenes!!|egzaminy!!
        warn1|number reassigned|номер передан другому|המספר הועבר לאדם אחר|número reasignado|numer ma ktoś inny
        warn2|stolen account|украденный аккаунт|חשבון גנוב|cuenta robada|skradzione konto
        warn3|possible scam|возможно, мошенник|חשד להונאה|posible estafa|możliwe oszustwo
        stolen|This is the father of %. The phone was stolen, please don't write here.|Это отец: %. Телефон украли, пожалуйста, не пишите сюда.|כאן אבא של %. הטלפון נגנב, נא לא לכתוב לכאן.|Soy el padre de %. Han robado el teléfono, por favor no escribas aquí.|Tu ojciec: %. Telefon skradziono, proszę tu nie pisać.
        closedchat|This conversation is closed|Эта беседа закрыта|ההתכתבות הזו נסגרה|Esta conversación está cerrada|Ta rozmowa jest zamknięta
        scam|Do you know %?|Вы знаете этого человека: %?|האם % מוכר/ת לך?|¿Conoces a %?|Czy znasz: %?
        iknow|Yes, go on|Да, продолжить|כן, להמשיך|Sí, continuar|Tak, dalej
        vanishask|% wants messages to vanish after a day|% хочет, чтобы сообщения исчезали через день|% רוצה שהודעות ייעלמו אחרי יום|% quiere que los mensajes desaparezcan en un día|% chce, by wiadomości znikały po dniu
        agree|Agree|Согласиться|להסכים|Aceptar|Zgadzam się
        keepit|Keep them|Оставить|להשאיר|Conservarlos|Zostaw je
        full|No space left on this phone. Your message wasn't sent.|На телефоне нет места. Сообщение не отправлено.|אין מקום פנוי בטלפון. ההודעה לא נשלחה.|No queda espacio en el teléfono. El mensaje no se envió.|Brak miejsca w telefonie. Wiadomość nie została wysłana.
        passkey|Sign in faster with a passkey|Входите быстрее с ключом доступа|כניסה מהירה עם מפתח גישה|Entra más rápido con una llave de acceso|Loguj się szybciej kluczem dostępu
        create|Create|Создать|יצירה|Crear|Utwórz
        notnow|Maybe later|Может, позже|אולי אחר כך|Quizá luego|Może później
        invited|% invites you to the group "Pier 7"|% приглашает вас в группу «Пирс 7»|% מזמין/ה אותך לקבוצה "רציף 7"|% te invita al grupo «Muelle 7»|% zaprasza cię do grupy „Molo 7”
        join|Join|Вступить|הצטרפות|Unirme|Dołącz
        copied|Copied|Скопировано|הועתק|Copiado|Skopiowano
        share|Share|Поделиться|שיתוף|Compartir|Udostępnij
        newpage|A new version of this page is ready|Готова новая версия страницы|גרסה חדשה של הדף מוכנה|Hay una versión nueva de esta página|Jest nowa wersja tej strony
        nonet|You're offline|Нет подключения к интернету|אין חיבור לאינטרנט|No hay conexión a internet|Brak połączenia z internetem
        code|To sign in, scan this code with your phone|Чтобы войти, отсканируйте код телефоном|כדי להיכנס, סרקו את הקוד בטלפון|Para entrar, escanea este código con el móvil|Aby się zalogować, zeskanuj kod telefonem
        clipboard|% wants to see what you copied|% хочет видеть, что вы скопировали|% רוצה לראות מה העתקת|% quiere ver lo que has copiado|% chce zobaczyć, co skopiowano
        allow|Allow|Разрешить|אישור|Permitir|Zezwól
        deny|Block|Запретить|חסימה|No permitir|Nie zezwalaj
        address|Search or type an address|Введите запрос или адрес|חיפוש או כתובת|Busca o escribe una dirección|Szukaj lub wpisz adres
        reload|Reload|Перезагрузить|רענון|Recargar|Odśwież
        menu|Customize|Настройка|התאמה אישית|Personalizar|Dostosuj
        fox|Fox|Лиса|שועל|Zorro|Lis
        kite|Kite|Змей|עפיפון|Cometa|Latawiec
        plum|Plum|Слива|שזיף|Ciruela|Śliwka
        crab|Crab|Краб|סרטן|Cangrejo|Krab
        sendsticker|Send sticker|Отправить наклейку|שליחת מדבקה|Enviar pegatina|Wyślij naklejkę
    """.trimIndent().lines().map {
        it.split("|")
    }

    fun of(lang: String): Map<String, String> = rows.associate { r ->
        check(r.size == 1 + LANGS.size) { "words of ${r.first()}" }
        r.first() to r[1 + LANGS.indexOf(lang)]
    }

    const val OWN = "@tess.k"
    const val SHOP = "@tess.candles"

    fun weekday(day: LocalDate, lang: String, isShort: Boolean): String = day.dayOfWeek.getDisplayName(if (isShort) TextStyle.SHORT else TextStyle.FULL, Locale.forLanguageTag(lang))

    private val friendNames = mapOf(
        "en" to "Olive,Owen Marsh,Max,Maxine Bell,Priya,Jo,Gwen Carter,Finn,Lottie",
        "ru" to "Оля,Олег Марков,Женя,Женя Колокольцева,Полина,Егор,Галя Возова,Филипп,Лиза",
        "he" to "אביב,עומר ביצה,מאיה,מאיה פעמון,פז,יואב,גל כרמי,ניר,ליאור",
        "es" to "Olga,Óscar Marín,Leo,Leonor Campos,Pilar,Joan,Gema Carrero,Félix,Lola",
        "pl" to "Ola,Olek Marszał,Zosia,Zosia Dzwonek,Pola,Jacek,Gosia Wozak,Filip,Lena",
    )

    private val otherNames = mapOf(
        "en" to
            "Dr Marlin practice,Chess evening,Aunt Vera,Tom Winter,Plumber,Garden plots,Amir,Selma Birch,Kindergarten blue,Walter,Rita Moreno,Bike repair,Cousin Ada,Choir tenors,Judith,Henry Stone,Volleyball,Bruno,Allotment,Mona",
        "ru" to
            "Клиника Марлин,Шахматы,Тётя Вера,Антон Зимин,Сантехник,Дачный совет,Амир,Сельма Берёзова,Детсад синие,Вальтер,Рита Морено,Велоремонт,Сестра Ада,Хор тенора,Юдифь,Генрих Камнев,Волейбол,Бруно,Огород,Мона",
        "he" to
            "מרפאת מרלין,ערב שחמט,דודה ורה,תום חורף,אינסטלטור,ועד הגינה,אמיר,סלמה לבנה,גן כחול,ולטר,ריטה מורנו,תיקון אופניים,בת דודה עדה,מקהלה,יהודית,הנרי אבן,כדורעף,ברונו,חלקת ירק,מונה",
        "es" to
            "Clínica Marlín,Noche de ajedrez,Tía Vera,Tomás Invierno,Fontanero,Huertos,Amir,Selma Abedul,Guardería azul,Walter,Rita Moreno,Taller de bicis,Prima Ada,Coro tenores,Judit,Enrique Piedra,Voleibol,Bruno,Vecinos,Mona",
        "pl" to
            "Przychodnia Marlin,Wieczór szachowy,Ciocia Wera,Tomasz Zima,Hydraulik,Działki,Amir,Selma Brzoza,Przedszkole niebieskie,Walter,Rita Moreno,Serwis rowerów,Kuzynka Ada,Chór tenory,Judyta,Henryk Kamień,Siatkówka,Bruno,Sąsiedzi,Mona",
    )

    fun friends(lang: String) = friendNames.getValue(lang).split(",")

    fun others(lang: String) = otherNames.getValue(lang).split(",")

    /** Which of the [others] are groups. */
    val groups = setOf(1, 5, 8, 13, 16, 18)

    val brands = listOf("Otter Socks", "Lampwick", "Fennel & Co", "Bluebottle", "Tin Kettle")

    /** What people write to each other. No word of it is ever the message of a job. */
    val chatter = listOf("lol", "yes", "at 7?", "💙", "no idea", "🙈", "where are you", "on the bus", "👌", "10 min", "wow", "finally", "🥐", "sweet", "see you", "later", "so tired", "of course")
}
