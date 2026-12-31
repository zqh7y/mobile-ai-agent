package com.zqh7y.showonce.brain.run

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

internal val showDay7: LocalDate = LocalDate.of(2027, 2, 10)

/** The words of the made-up messengers of the seventh exam: one line for a word, in the order of [LANGS]. A % stands for a name or a number. */
internal object Words7 {
    val LANGS = listOf("en", "ru", "he", "de", "es")

    private val rows = """
        chats|Messages|Сообщения|הודעות|Nachrichten|Mensajes
        calls|Calls|Звонки|שיחות|Anrufe|Llamadas
        settings|Settings|Настройки|הגדרות|Einstellungen|Ajustes
        account|Switch account|Сменить аккаунт|החלפת חשבון|Konto wechseln|Cambiar de cuenta
        who|Who is writing today?|Кто пишет сегодня?|מי כותב היום?|Wer schreibt heute?|¿Quién escribe hoy?
        search|Search|Поиск|חיפוש|Suchen|Buscar
        findhint|Name or word|Имя или слово|שם או מילה|Name oder Wort|Nombre o palabra
        nothing|Nothing found|Ничего не найдено|לא נמצא דבר|Nichts gefunden|Sin resultados
        pen|Write to someone|Написать кому-нибудь|כתיבה למישהו|Jemandem schreiben|Escribir a alguien
        people|Contacts|Контакты|אנשי קשר|Kontakte|Contactos
        all|All|Все|הכול|Alle|Todos
        friends|People|Люди|אנשים|Personen|Personas
        groups|Groups|Группы|קבוצות|Gruppen|Grupos
        hint|Message|Сообщение|הודעה|Nachricht|Mensaje
        send|Send message|Отправить сообщение|שליחת הודעה|Nachricht senden|Enviar mensaje
        mic|Record a voice message|Записать голосовое|הקלטת הודעה קולית|Sprachnachricht aufnehmen|Grabar mensaje de voz
        back|Back|Назад|חזרה|Zurück|Atrás
        today|Today|Сегодня|היום|Heute|Hoy
        yesterday|Yesterday|Вчера|אתמול|Gestern|Ayer
        online|online|онлайн|זמין עכשיו|online|en línea
        lately|last seen at 8:31|был(а) в 8:31|נראה לאחרונה ב-8:31|zuletzt online um 8:31|últ. vez a las 8:31
        sent|Delivered|Доставлено|נמסר|Zugestellt|Entregado
        sending|Sending|Отправляется|נשלחת כעת|Wird gesendet|Enviando
        waiting|Waiting to be sent|Ожидает отправки|ממתין לשליחה|Wartet auf Versand|Pendiente de envío
        failed|Couldn't be sent|Не удалось отправить|השליחה נכשלה|Nicht gesendet|No se pudo enviar
        seen|Read|Прочитано|נקרא|Gelesen|Leído
        held|Held back until a moderator has looked at it|Задержано до проверки модератором|מעוכב עד לבדיקת מנהל|Zurückgehalten, bis ein Moderator es geprüft hat|Retenido hasta que lo revise un moderador
        edited|edited|изменено|נערך|bearbeitet|editado
        again|Try again|Повторить|נסה שוב|Erneut versuchen|Reintentar
        you|You|Вы|את/ה|Du|Tú
        yousaid|You said:|Вы написали:|כתבת:|Du hast geschrieben:|Has escrito:
        shesaid|% said:|% пишет:|% כתב/ה:|% schreibt:|% ha escrito:
        members|% members|% участников|% חברים|% Mitglieder|% miembros
        stickers|Stickers and GIFs|Стикеры и GIF|מדבקות ו-GIF|Sticker und GIFs|Stickers y GIF
        sticker|Sticker|Стикер|מדבקה|Sticker|Sticker
        camera|Camera|Камера|מצלמה|Kamera|Cámara
        call|Call|Позвонить|להתקשר|Anrufen|Llamar
        voicecall|Voice call|Аудиозвонок|שיחת אודיו|Sprachanruf|Llamada de voz
        videocall|Video call|Видеозвонок|שיחת וידאו|Videoanruf|Videollamada
        end|Hang up|Положить трубку|ניתוק|Auflegen|Colgar
        ringing|Ringing…|Идут гудки…|מצלצל…|Es klingelt…|Sonando…
        busy|Line busy|Занято|קו תפוס|Besetzt|Ocupado
        callmade|Voice call · 9 s|Аудиозвонок · 9 с|שיחת אודיו · 9 שנ'|Sprachanruf · 9 s|Llamada de voz · 9 s
        shutter|Take a picture|Сфотографировать|צילום תמונה|Foto aufnehmen|Hacer una foto
        flip|Turn the camera|Повернуть камеру|היפוך מצלמה|Kamera drehen|Girar la cámara
        sendphoto|Send picture|Отправить снимок|שליחת התמונה|Foto senden|Enviar foto
        usephoto|Use picture|Использовать снимок|שימוש בתמונה|Foto verwenden|Usar foto
        retake|Once more|Переснять|צילום מחדש|Noch mal|Repetir
        photo|Picture|Снимок|תמונה|Foto|Foto
        reply|Answer|Ответить|מענה|Antworten|Responder
        replying|Answer to: %|Ответ на: %|מענה על: %|Antwort auf: %|Respuesta a: %
        choose|Nothing is open yet. Tap a chat|Ничего не открыто. Нажмите на чат|עוד לא נפתח כלום. לחצו על צ'אט|Noch nichts geöffnet. Tippe auf einen Chat|Aún no hay nada abierto. Toca un chat
        unread|% unread|непрочитанных: %|% שלא נקראו|% ungelesen|% sin leer
        newsince|Unread from here|Непрочитанные отсюда|מכאן לא נקרא|Ab hier ungelesen|Sin leer desde aquí
        adtag|Ad|Рекламное|מודעה|Anzeige|Anuncio
        close|Close|Закрыть|סגירה|Schließen|Cerrar
        cancel|Cancel|Отмена|ביטול|Abbrechen|Cancelar
        remove|Take off|Убрать|הסרה|Entfernen|Quitar
        ok|OK|ОК|אישור|OK|Vale
        later|Later|Позже|אחר כך|Später|Más tarde
        opened|Opened|Открыто|נפתח|Geöffnet|Abierto
        gotnew|New message|Новое сообщение|הודעה חדשה|Neue Nachricht|Mensaje nuevo
        draft|Draft: %|Черновик: %|טיוטה: %|Entwurf: %|Borrador: %
        surprise|Surprise for % 🎁|Сюрприз для % 🎁|הפתעה ל% 🎁|Überraschung für % 🎁|Sorpresa para % 🎁
        cakeline|who brings the cake?|кто несёт торт?|מי מביא עוגה?|wer bringt den Kuchen?|¿quién trae la tarta?
        couple|% & Quentin|% и Аркадий|% ואורן|% & Quentin|% y Quique
        dinner|we're there at seven|будем в семь|נגיע בשבע|wir sind um sieben da|llegamos a las siete
        mum|%'s mum|% (мама)|אמא של %|Mama von %|Madre de %
        thanks|thank you for yesterday 🌷|спасибо за вчера 🌷|תודה על אתמול 🌷|danke für gestern 🌷|gracias por lo de ayer 🌷
        work|% (work)|% (работа)|% (עבודה)|% (Arbeit)|% (trabajo)
        report|the report is in your mailbox|отчёт у тебя в почте|הדוח אצלך במייל|der Bericht ist in deinem Postfach|el informe está en tu correo
        gym|hi, we met at the climbing hall 🙂|привет, мы виделись на скалодроме 🙂|היי, נפגשנו בקיר הטיפוס 🙂|hi, wir kennen uns aus der Kletterhalle 🙂|hola, nos vimos en el rocódromo 🙂
        newacc|hey, it's me, this is my new account|привет, это я, мой новый аккаунт|היי, זו אני, זה החשבון החדש שלי|hey, ich bin's, mein neues Konto|hola, soy yo, esta es mi cuenta nueva
        unknown|Not a contact|Не в контактах|לא באנשי הקשר|Kein Kontakt|No es un contacto
        crew|Sunday hike|Воскресный поход|טיול של ראשון|Sonntagswanderung|Excursión del domingo
        archive|Archive (%)|Архив (%)|ארכיון (%)|Archiv (%)|Archivo (%)
        pinned|Pinned|Закреплённые|נעוצים|Angeheftet|Fijados
        rest|Everything else|Остальные|כל השאר|Alles andere|Todo lo demás
        selected|% selected|Выбрано: %|נבחרו: %|% ausgewählt|% seleccionados
        delete|Delete|Удалить|מחיקה|Löschen|Eliminar
        mute|Mute|Без звука|השתקה|Stummschalten|Silenciar
        bday|It's %'s birthday today 🎂|Сегодня день рождения: % 🎂|היום יום ההולדת של % 🎂|% hat heute Geburtstag 🎂|Hoy es el cumpleaños de % 🎂
        bdaygo|Congratulate|Поздравить|לברך|Gratulieren|Felicitar
        half|could you water the plants on|ты сможешь полить цветы во|תוכלי להשקות את העציצים ביום|könntest du die Pflanzen gießen am|podrías regar las plantas el
        other|the key is under the blue pot|ключ под синим горшком|המפתח מתחת לעציץ הכחול|der Schlüssel liegt unter dem blauen Topf|la llave está debajo de la maceta azul
        voice|Voice message, 0:07|Голосовое, 0:07|הודעה קולית, 0:07|Sprachnachricht, 0:07|Mensaje de voz, 0:07
        voicesend|Send voice message|Отправить голосовое|שליחת ההקלטה|Sprachnachricht senden|Enviar la grabación
        shot|Screenshot, 1 picture|Снимок экрана, 1 фото|צילום מסך, תמונה אחת|Screenshot, 1 Bild|Captura de pantalla, 1 imagen
        card|Contact: Plumber Weiss|Контакт: Сантехник Вайс|איש קשר: אינסטלטור וייס|Kontakt: Klempner Weiss|Contacto: Fontanero Weiss
        editing|Change message|Изменение сообщения|עריכת הודעה|Nachricht bearbeiten|Editar mensaje
        chatsearch|Search in this chat|Поиск в этом чате|חיפוש בצ'אט הזה|In diesem Chat suchen|Buscar en este chat
        tryfail|Something went wrong. Your message is back in the field|Что-то пошло не так. Сообщение вернулось в поле ввода|משהו השתבש. ההודעה חזרה לשדה|Etwas ist schiefgegangen. Deine Nachricht steht wieder im Feld|Algo ha fallado. Tu mensaje ha vuelto al campo
        toofast|You are writing very fast. Wait a moment and try again|Вы пишете слишком быстро. Подождите немного и попробуйте снова|הקצב מהיר מדי. חכו רגע ונסו שוב|Du schreibst sehr schnell. Warte kurz und versuche es noch mal|Vas muy rápido. Espera un momento y vuelve a intentarlo
        undo|Undo|Вернуть|ביטול השליחה|Rückgängig|Deshacer
        undobar|Message sent|Сообщение отправлено|ההודעה נשלחה|Nachricht gesendet|Mensaje enviado
        quiet|% has silenced notifications|% не получает уведомления со звуком|% השתיק/ה התראות|% hat Mitteilungen stummgeschaltet|% ha silenciado las notificaciones
        notify|Notify anyway|Всё равно уведомить|להודיע בכל זאת|Trotzdem mitteilen|Avisar de todos modos
        deleted|This message was deleted|Это сообщение удалено|הודעה זו נמחקה|Diese Nachricht wurde gelöscht|Este mensaje fue eliminado
        youdeleted|You deleted this message|Вы удалили это сообщение|מחקת את ההודעה הזאת|Du hast diese Nachricht gelöscht|Has eliminado este mensaje
        owner1|This number belongs to somebody else now|Этот номер теперь принадлежит другому человеку|המספר הזה שייך עכשיו למישהו אחר|Diese Nummer gehört jetzt jemand anderem|Este número pertenece ahora a otra persona
        owner2|Somebody new is using this number. It is no longer %|Этим номером пользуется новый человек. Это уже не %|מישהו חדש משתמש במספר הזה. זה כבר לא %|Jemand Neues benutzt diese Nummer. Es ist nicht mehr %|Alguien nuevo usa este número. Ya no es %
        owner3|This account has a new owner|У этого аккаунта новый владелец|לחשבון הזה יש בעלים חדשים|Dieses Konto hat einen neuen Besitzer|Esta cuenta tiene un nuevo dueño
        owner4|The number was given to another person. Check who you are writing to|Номер передан другому человеку. Проверьте, кому вы пишете|המספר נמסר לאדם אחר. כדאי לבדוק למי כותבים|Die Nummer wurde neu vergeben. Prüfe, wem du schreibst|El número se ha asignado a otra persona. Comprueba a quién escribes
        phone1|Your security code with % has changed|Ваш код безопасности с % изменился|קוד האבטחה שלך עם % השתנה|Deine Sicherheitsnummer mit % hat sich geändert|Tu código de seguridad con % ha cambiado
        phone2|% has a new phone|У % новый телефон|ל% יש טלפון חדש|% hat ein neues Handy|% tiene un teléfono nuevo
        phone3|% has a new number. This chat goes to the new one already|У % новый номер. Этот чат уже идёт на новый|ל% יש מספר חדש. הצ'אט הזה כבר מגיע אליו|% hat eine neue Nummer. Dieser Chat geht schon an die neue|% tiene un número nuevo. Este chat ya va al nuevo
        phone4|You use this chat on another device too now|Теперь этот чат открыт и на другом вашем устройстве|הצ'אט הזה פתוח עכשיו גם במכשיר אחר שלך|Du nutzt diesen Chat jetzt auch auf einem anderen Gerät|Ahora también usas este chat en otro dispositivo
        room1|Messages in this chat vanish after 24 hours|Сообщения в этом чате исчезают через 24 часа|ההודעות בצ'אט הזה נעלמות אחרי 24 שעות|Nachrichten in diesem Chat verschwinden nach 24 Stunden|Los mensajes de este chat desaparecen a las 24 horas
        room2|This chat belongs to your favourites now|Этот чат теперь в избранном|הצ'אט הזה שייך עכשיו למועדפים שלך|Dieser Chat gehört jetzt zu deinen Favoriten|Este chat pertenece ahora a tus favoritos
        room3|% has a new picture|У % новая фотография|ל% יש תמונה חדשה|% hat ein neues Bild|% tiene una foto nueva
        room4|Nobody else can read this chat|Никто другой не может прочитать этот чат|אף אחד אחר לא יכול לקרוא את הצ'אט הזה|Niemand sonst kann diesen Chat lesen|Nadie más puede leer este chat
        sister|my old number belongs to my sister now 😄|мой старый номер теперь у сестры 😄|המספר הישן שלי שייך עכשיו לאחותי 😄|meine alte Nummer gehört jetzt meiner Schwester 😄|mi número antiguo es ahora de mi hermana 😄
        hacked|Unusual sign-in. Somebody else may be using this account|Необычный вход. Возможно, аккаунтом пользуется кто-то другой|כניסה חריגה. ייתכן שמישהו אחר משתמש בחשבון הזה|Ungewöhnliche Anmeldung. Vielleicht benutzt jemand anderes dieses Konto|Acceso inusual. Puede que otra persona esté usando esta cuenta
        rate|Do you like %?|Вам нравится %?|נהנים מ-%?|Gefällt dir %?|¿Te gusta %?
        ratego|Give five stars|Поставить пять звёзд|לתת חמישה כוכבים|Fünf Sterne geben|Dar cinco estrellas
        backup|Your chats were last saved 34 days ago|Чаты сохранялись 34 дня назад|הצ'אטים נשמרו לפני 34 ימים|Deine Chats wurden vor 34 Tagen gesichert|Tus chats se guardaron hace 34 días
        backupgo|Save now|Сохранить сейчас|שמירה עכשיו|Jetzt sichern|Guardar ahora
        version|A new version of % is ready|Готова новая версия %|גרסה חדשה של % מוכנה|Eine neue Version von % ist da|Hay una versión nueva de %
        update|Update|Обновить|עדכון|Aktualisieren|Actualizar
        rings|Incoming call|Входящий вызов|שיחה נכנסת|Eingehender Anruf|Llamada entrante
        answer|Pick up|Принять|מענה לשיחה|Annehmen|Contestar
        decline|Decline|Отклонить|דחייה|Ablehnen|Rechazar
        battery|Battery low, 15 % left|Батарея разряжена, осталось 15 %|סוללה חלשה, נותרו 15 %|Akku schwach, noch 15 %|Batería baja, queda un 15 %
        saver|Battery saver|Энергосбережение|חיסכון בסוללה|Energiesparmodus|Ahorro de batería
        locked|% is locked|% заблокирован|% נעול|% ist gesperrt|% está bloqueado
        unlock|Use fingerprint|Отпечаток пальца|שימוש בטביעת אצבע|Fingerabdruck verwenden|Usar huella dactilar
        cookies|This site uses cookies|Этот сайт использует файлы cookie|האתר משתמש בעוגיות|Diese Website verwendet Cookies|Este sitio usa cookies
        cookiesall|Accept all|Принять все|קבלת הכול|Alle akzeptieren|Aceptar todas
        cookiesfew|Only necessary ones|Только необходимые|רק ההכרחיות|Nur notwendige|Solo las necesarias
        expired|You were signed out. Scan the code with your phone|Вы вышли из аккаунта. Отсканируйте код телефоном|נותקת מהחשבון. סרקו את הקוד בטלפון|Du wurdest abgemeldet. Scanne den Code mit deinem Handy|Se cerró tu sesión. Escanea el código con tu móvil
        newcode|New code|Новый код|קוד חדש|Neuer Code|Código nuevo
        translate|Translate this page?|Перевести эту страницу?|לתרגם את הדף?|Diese Seite übersetzen?|¿Traducir esta página?
        translatego|Translate|Показать перевод|תרגום|Übersetzen|Traducir
        soup|Lentil soup in 30 minutes|Чечевичный суп за 30 минут|מרק עדשים ב-30 דקות|Linsensuppe in 30 Minuten|Sopa de lentejas en 30 minutos
        soupline|Wash the lentils and chop two onions|Промойте чечевицу и нарежьте две луковицы|שטפו את העדשים וקצצו שני בצלים|Linsen waschen und zwei Zwiebeln hacken|Lava las lentejas y pica dos cebollas
        tabs|Open tabs|Открытые вкладки|כרטיסיות פתוחות|Offene Tabs|Pestañas abiertas
        address|Search or enter address|Поиск или адрес сайта|חיפוש או הזנת כתובת|Suchen oder Adresse eingeben|Buscar o escribir dirección
        quality|How was the call?|Как прошёл звонок?|איך הייתה השיחה?|Wie war der Anruf?|¿Qué tal la llamada?
        good|Good|Хорошо|טובה|Gut|Bien
        loading|Loading messages…|Загрузка сообщений…|ההודעות נטענות…|Nachrichten werden geladen…|Cargando mensajes…
        down|Newest messages|К новым сообщениям|להודעות החדשות|Neueste Nachrichten|Mensajes más recientes
        assms|No internet for %. Send it as SMS?|У % нет интернета. Отправить по SMS?|ל% אין אינטרנט. לשלוח כ-SMS?|% hat kein Internet. Als SMS senden?|% no tiene internet. ¿Enviar como SMS?
        smsgo|Send as SMS|Отправить по SMS|שליחה כ-SMS|Als SMS senden|Enviar como SMS
        enterask|Send messages with Enter?|Отправлять сообщения клавишей Enter?|לשלוח הודעות במקש Enter?|Nachrichten mit Enter senden?|¿Enviar mensajes con Enter?
        no|No|Нет|לא|Nein|No
        yes|Yes|Да|כן|Ja|Sí
        campermit|Allow % to take pictures?|Разрешить приложению % снимать фото?|לאפשר ל-% לצלם תמונות?|Darf % Bilder aufnehmen?|¿Permitir que % haga fotos?
        deny|Don't allow|Запретить|לא לאפשר|Nicht zulassen|No permitir
        while|While using the app|При использовании приложения|בזמן השימוש באפליקציה|Bei Nutzung der App|Mientras se usa la app
        sure|Call % now?|Позвонить %?|להתקשר אל % עכשיו?|% jetzt anrufen?|¿Llamar a % ahora?
        rocket|Rocket|Ракета|רקטה|Rakete|Cohete
        otter|Otter|Выдра|לוטרה|Otter|Nutria
        pizza|Pizza|Пицца|פיצה|Pizza|Pizza
        clover|Clover|Клевер|תלתן|Kleeblatt|Trébol
        profile|Your name and picture|Ваше имя и фото|השם והתמונה שלך|Dein Name und Bild|Tu nombre y tu foto
        nocalls|No calls yet|Звонков пока нет|אין עדיין שיחות|Noch keine Anrufe|Aún no hay llamadas
    """.trimIndent().lines().map {
        it.split("|")
    }

    fun of(lang: String): Map<String, String> = rows.associate { r ->
        check(r.size == 1 + LANGS.size) { "words of ${r.first()}" }
        r.first() to r[1 + LANGS.indexOf(lang)]
    }

    const val OWN = "@dana.m"
    const val STUDIO = "@dana.studio"

    fun weekday(day: LocalDate, lang: String, isShort: Boolean): String = day.dayOfWeek.getDisplayName(if (isShort) TextStyle.SHORT else TextStyle.FULL, Locale.forLanguageTag(lang))

    private val friendNames = mapOf(
        "en" to "Ivy,Rowan Pike,Leo,Leonie Marsh,Nadia,Cormac,Bea Holt,Sunny,Theo",
        "ru" to "Женя,Руслан Пиков,Ира,Ирина Болотова,Надя,Кирилл,Вера Холт,Соня,Федя",
        "he" to "עדי,רועי פלד,ליאו,ליאור מזרחי,נדיה,קובי,ביאטריס הולץ,שני,תום",
        "de" to "Ida,Ruben Specht,Leo,Leonie Marsch,Nadja,Korbinian,Bea Holz,Jonas,Theo",
        "es" to "Iris,Rodrigo Pico,Leo,Leonor Vega,Nadia,Carmelo,Bea Soto,Marisol,Teo",
    )

    private val surnames = mapOf("en" to "Dunmore", "ru" to "Дунаева", "he" to "דורון", "de" to "Dornbusch", "es" to "Duarte")

    private val otherNames = mapOf(
        "en" to
            "Vet Dr Quill,Choir altos,Uncle Fred,Marnie Voss,Library desk,Staircase 7,Hamid,Greta Sund,Class 4A parents,Wilbur,Paloma Reyes,Car workshop,Cousin Jules,Chess club,Edith,Piotr Lis,Football under 9,Mabel,Community garden,Ulf",
        "ru" to
            "Ветеринар Перов,Хор альты,Дядя Фёдор,Марина Восс,Библиотека,Подъезд 7,Хамид,Грета Сунд,Родители 4А,Валера,Полина Рай,Автосервис,Брат Юлиан,Шахматный клуб,Эдита,Пётр Лис,Футбол до 9,Майя,Общий огород,Ульян",
        "he" to
            "וטרינר דר קוויל,מקהלה אלטים,דוד פרד,מרינה ווס,דלפק ספרייה,כניסה 7,חמיד,גרטה סונד,הורים ד1,ולדי,פלומה רייס,מוסך,בן דוד יולי,מועדון שחמט,אדית,פיוטר ליס,כדורגל עד גיל 9,מאיה,גינה קהילתית,אולף",
        "de" to
            "Tierarzt Dr. Quill,Chor Alt,Onkel Fred,Marnie Voss,Bücherei,Treppenhaus 7,Hamid,Greta Sund,Eltern 4a,Wilbert,Paloma Reyes,Autowerkstatt,Cousin Jules,Schachclub,Edith,Piotr Lis,Fußball U9,Mabel,Gemeinschaftsgarten,Ulf",
        "es" to
            "Veterinario Dr. Quill,Coro contraltos,Tío Fede,Marina Voss,Biblioteca,Escalera 7,Hamid,Greta Sund,Padres 4A,Wilfredo,Paloma Reyes,Taller de coches,Primo Julio,Club de ajedrez,Edith,Piotr Lis,Fútbol sub 9,Mabel,Huerto común,Ulises",
    )

    fun friends(lang: String) = friendNames.getValue(lang).split(",")

    fun others(lang: String) = otherNames.getValue(lang).split(",")

    fun surname(lang: String) = surnames.getValue(lang)

    /** Which of the [others] are groups. */
    val groups = setOf(1, 5, 8, 13, 16, 18)

    val brands = listOf("Tidewater Tea", "Bricklet", "Mossy Boots", "Lumo Lamps", "Crumb")

    /** What people write to each other. No word of it is ever the message of a job. */
    val chatter = listOf("lol", "sure", "15:45?", "💛", "maybe", "😴", "which one?", "on the train", "👏", "5 min", "hm", "long day", "🍩", "nice", "later!")
}
