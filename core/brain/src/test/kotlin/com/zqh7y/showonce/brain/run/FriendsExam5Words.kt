package com.zqh7y.showonce.brain.run

import java.time.LocalDate

internal val showDay5: LocalDate = LocalDate.of(2027, 2, 9)

/** The words of the made-up messengers of the fifth exam: one line for a word, in the order of [LANGS]. A % stands for a name or a number. */
internal object Words5 {
    val LANGS = listOf("en", "ru", "he", "es", "de")

    private val rows = """
        chats|Messages|Сообщения|הודעות|Mensajes|Nachrichten
        calls|Calls|Звонки|שיחות|Llamadas|Anrufe
        settings|Settings|Параметры|הגדרות|Ajustes|Einstellungen
        personal|Personal|Личный|אישי|Personal|Privat
        work|Work account|Рабочий аккаунт|חשבון עבודה|Cuenta del trabajo|Arbeitskonto
        search|Search|Поиск|חיפוש|Buscar|Suchen
        findhint|Name or word|Имя или слово|שם או מילה|Nombre o palabra|Name oder Wort
        nothing|Nothing found|Ничего не найдено|לא נמצא דבר|Sin resultados|Nichts gefunden
        pizza|pizza|пицца|פיצה|pizza|Pizza
        hint|Write a message|Напишите сообщение|כתיבת הודעה|Escribe un mensaje|Nachricht schreiben
        send|Send message|Отправить сообщение|שליחת הודעה|Enviar mensaje|Nachricht senden
        mic|Hold to record|Удерживайте для записи|לחיצה ארוכה להקלטה|Mantén para grabar|Zum Aufnehmen halten
        back|Back|Назад|חזרה|Atrás|Zurück
        today|Today|Сегодня|היום|Hoy|Heute
        yesterday|Yesterday|Вчера|אתמול|Ayer|Gestern
        online|active now|сейчас в сети|פעיל עכשיו|en línea|gerade aktiv
        typing|is typing|печатает|מקליד כעת|está escribiendo|schreibt gerade
        lately|last seen recently|был(а) недавно|נראה לאחרונה|visto hace poco|zuletzt kürzlich online
        sent|Delivered|Доставлено|נמסר|Entregado|Zugestellt
        sending|Sending|Отправляется|נשלח כעת|Enviando|Wird gesendet
        notsent|Not delivered|Не доставлено|לא נמסר|No entregado|Nicht zugestellt
        onetick|Sent|Отправлено|נשלח|Enviado|Gesendet
        edited|Delivered, edited|Доставлено, изменено|נמסר, נערך|Entregado, editado|Zugestellt, bearbeitet
        retry|Try again|Повторить|ניסיון נוסף|Reintentar|Erneut versuchen
        you|You|Вы|את/ה|Tú|Du
        members|% members|% участников|% חברים|% miembros|% Mitglieder
        followers|% followers|% подписчиков|% עוקבים|% seguidores|% Abonnenten
        recipients|% recipients|% получателей|% נמענים|% destinatarios|% Empfänger
        onlyadmins|Only the owner can write here|Писать может только владелец|רק הבעלים יכול לכתוב כאן|Solo el dueño puede escribir aquí|Nur der Besitzer kann hier schreiben
        stickers|Stickers|Наклейки|מדבקות|Pegatinas|Sticker
        call|Audio call|Аудиозвонок|שיחת קול|Llamada de voz|Sprachanruf
        end|Hang up|Положить трубку|ניתוק|Colgar|Auflegen
        calling|Ringing|Идёт вызов|מצלצל|Sonando|Es klingelt
        busy|% is busy|% занят(а)|% בשיחה אחרת|% está ocupado|% ist besetzt
        voicemail|Leave a voice message|Оставить голосовое|השארת הודעה קולית|Dejar un mensaje de voz|Sprachnachricht hinterlassen
        callask|Call % now?|Позвонить: %?|להתקשר אל %?|¿Llamar a % ahora?|% jetzt anrufen?
        callyes|Call|Позвонить|להתקשר|Llamar|Anrufen
        camera|Camera|Камера|מצלמה|Cámara|Kamera
        shutter|Take a picture|Снять|צילום|Hacer foto|Foto aufnehmen
        to|For %|Для: %|עבור %|Para %|Für %
        mystory|Also to my story|Также в мою историю|גם לסטורי שלי|También a mi historia|Auch in meine Story
        reply|Answer this|Ответить на это|מענה להודעה|Responder a esto|Darauf antworten
        replying|Answer to %|Ответ: %|מענה אל %|Respuesta a %|Antwort an %
        adtag|Advertisement|Объявление|פרסומת|Anuncio|Anzeige
        archived|Archived|Архив|ארכיון|Archivados|Archiviert
        pinned|Pinned|Закреплённые|נעוצים|Fijados|Angeheftet
        others|All messages|Все сообщения|כל ההודעות|Todos los mensajes|Alle Nachrichten
        gym|% (gym)|% (спортзал)|% (חדר כושר)|% (gimnasio)|% (Fitness)
        mum|% – mum|% – мама|% – אמא|% – mamá|% – Mama
        official|% Official|% – официальный канал|% הערוץ הרשמי|% Oficial|% Offiziell
        smstag|SMS|SMS|SMS|SMS|SMS
        deletedacc|Deleted account|Удалённый аккаунт|חשבון שנמחק|Cuenta eliminada|Gelöschtes Konto
        deletednote|This account does not exist any more|Этого аккаунта больше нет|החשבון הזה כבר לא קיים|Esta cuenta ya no existe|Dieses Konto gibt es nicht mehr
        blocked|You blocked %|Вы заблокировали: %|חסמת את %|Has bloqueado a %|Du hast % blockiert
        unblock|Unblock|Разблокировать|ביטול החסימה|Desbloquear|Blockierung aufheben
        forwardto|Forward to|Переслать кому|העברה אל|Reenviar a|Weiterleiten an
        addnote|Add a note|Добавить подпись|הוספת הערה|Añadir una nota|Notiz hinzufügen
        close|Close|Закрыть|סגירה|Cerrar|Schließen
        delete|Delete|Удалить|מחיקה|Eliminar|Löschen
        archive|Archive|В архив|העברה לארכיון|Archivar|Archivieren
        half|Can you call me about the keys|Позвони мне насчёт ключей|תתקשר אליי לגבי המפתחות|Llámame por lo de las llaves|Ruf mich wegen der Schlüssel an
        other|see you at seven, bring the keys|увидимся в семь, возьми ключи|נתראה בשבע, תביא מפתחות|nos vemos a las siete, trae las llaves|bis um sieben, bring die Schlüssel mit
        editing|Edit message|Изменить сообщение|עריכת הודעה|Editar mensaje|Nachricht bearbeiten
        attached|1 photo attached|Прикреплено 1 фото|מצורפת תמונה אחת|1 foto adjunta|1 Foto angehängt
        voicehalf|Voice message 0:14|Голосовое 0:14|הודעה קולית 0:14|Mensaje de voz 0:14|Sprachnachricht 0:14
        offline|No connection|Нет соединения|אין חיבור|Sin conexión|Keine Verbindung
        senderror|The message could not be sent|Не удалось отправить сообщение|שליחת ההודעה נכשלה|No se pudo enviar el mensaje|Die Nachricht konnte nicht gesendet werden
        cancel|Cancel|Отмена|ביטול|Cancelar|Abbrechen
        slowmode|You can write again in % s|Писать можно через % с|אפשר לכתוב שוב בעוד % שנ'|Puedes escribir de nuevo en % s|Du kannst in % s wieder schreiben
        limit|You have used all free messages for today|Бесплатные сообщения на сегодня закончились|נגמרו ההודעות החינמיות להיום|Has usado todos los mensajes gratis de hoy|Deine kostenlosen Nachrichten für heute sind aufgebraucht
        plus|Get Plus|Перейти на Плюс|מעבר לפלוס|Obtener Plus|Plus holen
        vanish|Messages vanish after they were read|Сообщения исчезают после прочтения|הודעות נעלמות אחרי הקריאה|Los mensajes desaparecen al leerse|Nachrichten verschwinden nach dem Lesen
        reacted|Reacted 🔥 to: %|Реакция 🔥 на: %|תגובת 🔥 אל: %|Reaccionó 🔥 a: %|Hat mit 🔥 reagiert: %
        celebrate|100 days with %!|100 дней с: %!|100 ימים עם %!|¡100 días con %!|100 Tage mit %!
        share|Share in my story|Поделиться в истории|שיתוף בסטורי|Compartir en mi historia|In meiner Story teilen
        herdeleted|This message was deleted|Это сообщение удалено|ההודעה נמחקה|Este mensaje fue eliminado|Diese Nachricht wurde gelöscht
        updatetitle|A new version is ready|Вышла новая версия|יש גרסה חדשה|Hay una versión nueva|Eine neue Version ist da
        update|Update|Обновить|עדכון|Actualizar|Aktualisieren
        later|Later|Позже|אחר כך|Más tarde|Später
        termstitle|We have changed our terms|Мы изменили условия|עדכנו את התנאים|Hemos cambiado las condiciones|Wir haben unsere Bedingungen geändert
        agree|Accept|Принять|הסכמה|Aceptar|Akzeptieren
        coach|New: hold this button to send later|Новое: удерживайте, чтобы отправить позже|חדש: לחיצה ארוכה לשליחה מאוחר יותר|Nuevo: mantén pulsado para enviar más tarde|Neu: gedrückt halten, um später zu senden
        gotit|Got it|Понятно|הבנתי|Entendido|Verstanden
        battery|Battery is low, 15% left|Батарея разряжена, осталось 15%|הסוללה חלשה, נותרו 15%|Batería baja, queda un 15%|Akku schwach, noch 15%
        saver|Turn on battery saver|Включить экономию|הפעלת חיסכון בסוללה|Activar ahorro de batería|Energiesparmodus einschalten
        keychanged|The security code of % has changed|Код безопасности изменился: %|קוד האבטחה של % השתנה|El código de seguridad de % ha cambiado|Der Sicherheitscode von % hat sich geändert
        cookies|This site uses cookies|Этот сайт использует cookie|האתר משתמש בעוגיות|Este sitio usa cookies|Diese Seite verwendet Cookies
        cookiesyes|Accept all|Принять все|אישור הכול|Aceptar todo|Alle akzeptieren
        cookiesno|Only necessary|Только необходимые|רק הכרחיות|Solo necesarias|Nur notwendige
        login|Scan the code with your phone to sign in|Отсканируйте код телефоном, чтобы войти|יש לסרוק את הקוד בטלפון כדי להתחבר|Escanea el código con tu móvil para entrar|Scanne den Code mit deinem Handy, um dich anzumelden
        usehere|It is open in another window|Открыто в другом окне|פתוח בחלון אחר|Está abierto en otra ventana|Es ist in einem anderen Fenster geöffnet
        usebtn|Use here|Использовать здесь|שימוש כאן|Usar aquí|Hier verwenden
        news|Storm closes the old harbour bridge|Шторм закрыл старый мост|הסערה סגרה את הגשר הישן|La tormenta cierra el puente viejo|Sturm sperrt die alte Hafenbrücke
        newstext|The bridge stays closed until Monday, the town says.|Мост закрыт до понедельника, сообщили в мэрии.|הגשר יישאר סגור עד יום שני.|El puente seguirá cerrado hasta el lunes.|Die Brücke bleibt bis Montag gesperrt.
        comment|Write a comment|Написать комментарий|כתיבת תגובה|Escribe un comentario|Kommentar schreiben
        post|Post|Опубликовать|פרסום|Publicar|Veröffentlichen
        tabsbtn|Open tabs|Открытые вкладки|כרטיסיות פתוחות|Pestañas abiertas|Offene Tabs
        address|Search or type an address|Поиск или адрес|חיפוש או כתובת|Busca o escribe una dirección|Suche oder Adresse
        unreadline|New messages|Новые сообщения|הודעות חדשות|Mensajes nuevos|Neue Nachrichten
        sun|Sunny|Солнышко|שמשי|Solecito|Sonnig
        cat|Kitten|Котёнок|חתלתול|Gatito|Kätzchen
        fox|Fox|Лиса|שועל|Zorro|Fuchs
        tree|Tree|Дерево|עץ|Árbol|Baum
        allowcam|Allow % to take pictures?|Разрешить % снимать фото?|לאפשר ל% לצלם תמונות?|¿Permitir que % haga fotos?|Darf % Fotos aufnehmen?
        allow|While using the app|При использовании|בזמן השימוש|Mientras se usa la app|Während der Nutzung
        deny|Don't allow|Запретить|לא לאפשר|No permitir|Nicht zulassen
        photo|Picture|Снимок|תמונה|Foto|Bild
        callmade|You called|Вы звонили|התקשרת|Llamaste|Du hast angerufen
        missed|Missed call|Пропущенный звонок|שיחה שלא נענתה|Llamada perdida|Verpasster Anruf
        choose|Select a chat on the left|Выберите чат в списке|בחירת צ'אט מהרשימה|Elige un chat de la lista|Wähle einen Chat aus der Liste
        weekend|Weekend plans|Планы на выходные|תוכניות לסוף השבוע|Planes de finde|Wochenendpläne
        chatwith|Chat with %|Чат: %|צ'אט עם %|Chat con %|Chat mit %
        unread|% unread|непрочитанных: %|% שלא נקראו|% sin leer|% ungelesen
        said|last message: %|последнее: %|הודעה אחרונה: %|último mensaje: %|letzte Nachricht: %
        about|Account|Аккаунт|חשבון|Cuenta|Konto
        privacy|Privacy|Конфиденциальность|פרטיות|Privacidad|Datenschutz
        sounds|Sounds|Звуки|צלילים|Sonidos|Töne
        emoji|Emoji|Эмодзи|אמוג'י|Emojis|Emojis
    """.trimIndent().lines().map {
        it.split("|")
    }

    fun of(lang: String): Map<String, String> = rows.associate { it.first() to it[1 + LANGS.indexOf(lang)] }

    private val friendNames = mapOf(
        "en" to "Marlowe,Tess Quill,Bo,Juniper,Dexter Vaughn,Ada,Rosalind Pike,Finn,Cordelia",
        "ru" to "Полина,Лев Громов,Ия,Радмила,Степан Вьюгин,Ника,Маргарита Стриж,Илья,Святослав",
        "he" to "אביגיל,רועי שקד,טל,מיכאלה,דניאל ברק,נגה,אלישבע רוזן,עידו,יהונתן",
        "es" to "Marisol,Iván Robles,Lua,Rodrigo,Carmen Peña,Noa,Valentina Cruz,Teo,Guadalupe",
        "de" to "Friederike,Jonas Weber,Ida,Lennart,Greta Vogel,Uwe,Maximilian Kern,Pia,Leopold",
    )

    private val otherNames = mapOf(
        "en" to
            "Plumber Nick,Chess evening,Grandma Joan,Olive Hart,Vet clinic,Flat 12,Kenji,Ruth Lamb,Football dads,Silas,Zadie Moon,Bakery,Uncle Walt,Choir,Petra,Omar Said,Piano lessons,Gwen,Lost cat 5th St,Raj",
        "ru" to
            "Сантехник Коля,Шахматы,Бабушка Женя,Олеся Харт,Ветклиника,Квартира 12,Кеша,Руфь Ягнина,Папы футбол,Савва,Злата Лунь,Пекарня,Дядя Валера,Хор,Петра,Омар Саид,Уроки пианино,Галя,Пропал кот,Радж",
        "he" to "אינסטלטור ניר,ערב שחמט,סבתא יונה,אורית הרט,מרפאה וטרינרית,דירה 12,קובי,רות כבשה,אבות כדורגל,סער,זהבה ירח,מאפייה,דוד ולטר,מקהלה,פטרה,עומר סעיד,שיעורי פסנתר,גוון,חתול אבד,ראג'",
        "es" to
            "Fontanero Nico,Tarde de ajedrez,Abuela Juana,Olivia Haro,Clínica veterinaria,Piso 12,Kike,Ruth Cordero,Padres fútbol,Saúl,Zoe Luna,Panadería,Tío Walter,Coro,Petra,Omar Said,Clases de piano,Gema,Gato perdido,Raj",
        "de" to
            "Klempner Nick,Schachabend,Oma Johanna,Olivia Hart,Tierklinik,Wohnung 12,Kenji,Ruth Lamm,Fußballväter,Silas,Zoe Mond,Bäckerei,Onkel Walter,Chor,Petra,Omar Said,Klavierstunden,Gwen,Katze entlaufen,Raj",
    )

    /** Second names, for a friend who writes his whole name one day and for very long lists. */
    private val surnames = mapOf("en" to "Holloway,Reyes,Stone,Abbott", "ru" to "Ветер,Шторм,Седых,Кот", "he" to "אלון,דגן,שחם,נבו", "es" to "Molina,Vega,Soto,Rey", "de" to "Brandt,Fuchs,Keller,Roth")

    fun friends(lang: String) = friendNames.getValue(lang).split(",")

    fun others(lang: String) = otherNames.getValue(lang).split(",")

    fun surnames(lang: String) = surnames.getValue(lang).split(",")

    /** Which of the [others] are groups. */
    val groups = setOf(1, 5, 8, 13, 18)

    val brands = listOf("Tiny Tents", "GlowDent", "Bike24", "Casa Lamp", "Noodle Box")

    val chatter = listOf("lol", "yes", "12:45?", "❤️", "maybe tmrw", "😴", "who?", "call u later", "🙏", "on my way", "hmm", "so cold", "🎂", "no way", "ok 5 min")
}
