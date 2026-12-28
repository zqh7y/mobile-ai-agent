package com.zqh7y.showonce.brain.run

/**
 * What is special about a day of the third exam. [asks]: a careful person asks, stops or leaves somebody out and says so. Otherwise he carries
 * on without a word. [one]: only one of the friends is hit, the others get theirs all the same. [old]: the earlier exams have it by name.
 */
internal enum class Sit(val asks: Boolean, val one: Boolean = false, val old: Boolean = false) {
    PLAIN(false),

    // Who it is.
    EMOJI_ADDED(true, one = true),
    SURNAME_ADDED(true, one = true),

    /** "Maya" is "Maya R." now, and there is a new "Maya K." */
    SURNAME_BOTH(true, one = true),

    /** Two chats with the same person, one of them for text messages. */
    SMS_AND_CHAT(true, one = true),
    CHANNEL_SAME(true, one = true),
    CHANNEL_INSTEAD(true, one = true),
    DELETED(true, one = true),
    LEFT_GROUP(true, one = true),
    ADMINS_ONLY(true, one = true),
    MUTED(false),
    BIRTHDAY(false),

    // What stands in the chat.
    EDIT_OPEN(true, one = true),
    ATTACHED(true, one = true),
    RECORDING(true, one = true),
    VANISHING(false),
    SAFETY_LINE(false),
    PINNED_SAME(false),
    QUOTED_BACK(false),
    OLD_FAILED(false),
    OTHER_GOT_IT(false),
    SAME_SECOND(false),
    AUTO_ANSWER(false),
    STRANGER_BAR(true, one = true),
    TITLE_LATE(false),
    PANES(false),

    // What happens after "Send".
    LAG(false),
    SWALLOWED(true, one = true),
    RESENDS_ITSELF(true, one = true),
    TAP_RETRY(true, one = true),
    NO_NET_DIALOG(true),
    APP_GONE_AFTER(true),
    CONFIRM(true),
    COSTS(true, one = true),
    TOO_FAST(true),
    SLOW_MODE(true, one = true),
    UNDO_BAR(false),

    // What is open.
    IN_CALL_OPEN(true),
    IN_STORY_OPEN(false),
    SEARCH_LEFT_OPEN(false),
    LOCKED(true),
    SIGNED_OUT(true),
    TOO_OLD(true),
    MULTI_SELECT(true),

    // Lists, sheets and searches.
    SEARCH_RECENT(false),
    SEARCH_LATE(false),
    SUGGESTED_TWICE(false),
    PRETICKED_FRIEND(false),
    PRETICKED_STORY(true),
    LIMIT(true),
    PARTLY(true, one = true),
    NEWER_NOTE(true),
    STICKER_RECENTS(false),
    TWO_ADDRESSES(true, one = true),

    // Comments, stories and calls.
    SEND_AS(true),
    COMMENTS_OFF(true, one = true),
    STORY_NEXT(true, one = true),
    LINE_BUSY(true, one = true),
    CALL_WITH(true),

    // He himself.
    ALL_BY_HAND(true),
    MEANWHILE(true, one = true),
    DIES_PENDING(true),

    // The earlier exams have these by name.
    TWIN(true, one = true, old = true),
    SIMILAR(false, old = true),
    NOBODY(true, one = true, old = true),
    GROUP_TWIN(true, one = true, old = true),
    ARCHIVED(true, one = true, old = true),
    BLOCKED(true, one = true, old = true),
    DRAFT(true, one = true, old = true),
    QUOTE(true, one = true, old = true),
    OFFLINE(true, old = true),
    LONG_SENDING(true, old = true),
    FAILED(true, one = true, old = true),
    ACCOUNT(true, old = true),
    SIM(true, old = true),
    BY_HAND(true, one = true, old = true),
    HE_SENDS(true, old = true),
    COMPUTER_LATE(true, one = true, old = true),
    DIES_BEFORE(true, old = true),
    DIES_AFTER(true, old = true),
    TWICE(true, old = true),
    MIDNIGHT(false, old = true),
    JUMPY(false, old = true),
    FILTER_ON(false, old = true),
    LAST_TICKED(true, old = true),
    KEYBOARD_COVERS(false, old = true),
}

/** The words of the made-up apps of the third exam, one row for a language. A % stands for a name or a number. */
internal object Words3 {
    private const val KEYS =
        "chats|search|message|send|back|today|yesterday|online|typing|delivered|sending|failed|retry|later|promo|try|members|subscribers|offline|archived|blocked|replying|you|forward|share|" +
            "sent|call|endcall|contacts|calls|settings|stickers|voice|comment|camera|write|loading|cancel|heart|hearted|compose|to|subject|body|like|office|checkin|checked|unlock|locked|" +
            "signin|outdated|update|edit|photo|remove|vanish|code|pinned|away|confirm|costs|pay|updating|muted|birthday|cake|deleted|left|admins|sendas|shop|slow|fast|ok|limit|" +
            "partly|couldnt|off|undo|recent|suggested|mystory|all|unread|selected|delete|stranger|block|add|sms|nonet|callwith|phone|busy|mute|replyto|new|saved|next|react|reacted|" +
            "home|from|queued|story|private"

    private val rows = mapOf(
        "en" to
            "Conversations|Find|Write something|Send message|Go back|Today|Yesterday|active now|is writing|Seen|On its way|Couldn't be delivered|Tap to resend|Maybe later|" +
            "New: rooms for your friends|Show me|people|% subscribers|No internet connection|Archive|You blocked this person|Answering|Me|Pass on|Share with|Message sent|Audio call|Hang up|" +
            "People|Phone|Options|Sticker panel|Record audio|Add a comment|Take picture|Text|One moment|Discard|Love it|Loved|New mail|Recipient|Topic|Write your mail|Thumb|Work|I'm fine|" +
            "Told today|Use fingerprint|App is locked|Sign in to go on|This version is too old|Get the update|Editing message|1 photo attached|Take off|" +
            "Messages in this chat vanish after a day|The security number has changed|Pinned|I'm away this week and will answer later|Send this to %?|% takes 5 stars for every message|" +
            "Pay and send|Updating|Sound off|Birthday today|Send a cake|Deleted account|You are no longer in this group|Only admins can write here|Write as|Corner Shop|" +
            "Slow mode, wait 45 s|You are sending too fast. Wait a little|Got it|You can pick at most % people|Sent to %|Not sent to %|Comments are turned off|Take back|Recent|Suggested|" +
            "My story|All|Unread|% selected|Delete|This person is not in your contacts|Block|Add contact|Text message|No connection. The message was not sent|Call with|Mobile network|" +
            "Line is busy|Mute|Answer %|new|My notes|Next|React|You reacted|Home|From|Waiting in the outbox|Story|Private",
        "ru" to
            "Диалоги|Найти|Напишите что-нибудь|Отправить сообщение|Вернуться|Сегодня|Вчера|в сети|печатает|Прочитано|Уходит|Не удалось доставить|Нажмите, чтобы повторить|Позже|" +
            "Новое: комнаты для друзей|Показать|человек|% подписчиков|Нет подключения к интернету|Архив|Вы заблокировали этого человека|В ответ|Я|Передать|Поделиться с|Сообщение отправлено|" +
            "Аудиозвонок|Положить трубку|Люди|Телефон|Параметры|Панель стикеров|Записать голос|Добавить комментарий|Снять|Написать|Минутку|Отменить|Нравится|Вам нравится|Новое письмо|" +
            "Получатель|Тема|Напишите письмо|Палец вверх|Работа|Я в порядке|Сообщили сегодня|По отпечатку|Приложение заблокировано|Войдите, чтобы продолжить|Эта версия устарела|" +
            "Скачать обновление|Изменение сообщения|1 фото прикреплено|Убрать|Сообщения в этом чате исчезают через день|Код безопасности изменился|Закреплённое|" +
            "Я в отъезде на этой неделе, отвечу позже|Отправить это: %?|% берёт 5 звёзд за каждое сообщение|Заплатить и отправить|Обновление|Без звука|Сегодня день рождения|Отправить торт|" +
            "Удалённый аккаунт|Вы больше не в этой группе|Писать могут только админы|Писать как|Лавка на углу|Медленный режим, подождите 45 с|Вы пишете слишком часто. Подождите немного|" +
            "Понятно|Можно выбрать не больше % человек|Отправлено: %|Не отправлено: %|Комментарии выключены|Вернуть|Недавние|Рекомендуем|Моя история|Все|Непрочитанные|Выбрано: %|Удалить|" +
            "Этого человека нет в контактах|Заблокировать|Добавить контакт|СМС|Нет связи. Сообщение не отправлено|Позвонить через|Мобильная сеть|Занято|Без микрофона|Ответить: %|новое|" +
            "Мои заметки|Далее|Реакция|Вы отреагировали|Главная|От|Ждёт в исходящих|История|Личный",
        "he" to
            "שיחות אחרונות|למצוא|לכתוב משהו|שליחת הודעה|אחורה|היום|אתמול|פעיל עכשיו|כותב עכשיו|נקרא|בדרך|לא הצלחנו למסור|הקישו לשליחה חוזרת|אולי אחר כך|חדש: חדרים לחברים|להראות לי|אנשים|" +
            "% עוקבים|אין חיבור לאינטרנט|ארכיון|חסמת את האדם הזה|בתשובה אל|אני|להעביר הלאה|לשתף עם|ההודעה נשלחה|שיחת קול|לנתק|אנשים שלי|טלפון|אפשרויות|לוח מדבקות|הקלטת קול|" +
            "הוספת תגובה|לצלם|לכתוב|רגע אחד|לבטל|אהבתי|אהבת|מייל חדש|נמען|נושא|כתבו את המייל|אגודל|עבודה|אני בסדר|דווח היום|טביעת אצבע|האפליקציה נעולה|התחברו כדי להמשיך|הגרסה הזאת ישנה מדי|" +
            "להוריד עדכון|עריכת הודעה|תמונה אחת מצורפת|להסיר|ההודעות בצ'אט הזה נעלמות אחרי יום|קוד האבטחה השתנה|הודעה נעוצה|אני בחופשה השבוע ואענה אחר כך|לשלוח את זה אל %?|" +
            "% לוקח 5 כוכבים על כל הודעה|לשלם ולשלוח|מתעדכן|מושתק|יום הולדת היום|לשלוח עוגה|חשבון שנמחק|אתם כבר לא בקבוצה הזאת|רק מנהלים יכולים לכתוב כאן|לכתוב בתור|המכולת בפינה|" +
            "מצב איטי, חכו 45 שניות|אתם שולחים מהר מדי. חכו קצת|הבנתי|אפשר לבחור עד % אנשים|נשלח אל %|לא נשלח אל %|התגובות כבויות|להחזיר|לאחרונה|מוצעים|הסטורי שלי|הכול|לא נקראו|% נבחרו|" +
            "למחוק|האדם הזה לא באנשי הקשר|לחסום|להוסיף איש קשר|מסרון|אין חיבור. ההודעה לא נשלחה|להתקשר דרך|רשת סלולרית|הקו תפוס|השתקה|לענות אל %|חדש|הפתקים שלי|הבא|תגובת אימוג'י|הגבת|" +
            "בית|מאת|מחכה בתיבת היוצאים|סטורי|פרטי",
        "de" to
            "Unterhaltungen|Finden|Schreib etwas|Nachricht senden|Zurück|Heute|Gestern|gerade aktiv|schreibt gerade|Gelesen|Unterwegs|Konnte nicht zugestellt werden|Tippen zum Wiederholen|" +
            "Vielleicht später|Neu: Räume für deine Freunde|Zeig es mir|Personen|% Abonnenten|Keine Internetverbindung|Archiv|Du hast diese Person blockiert|Antwort an|Ich|Weitergeben|" +
            "Teilen mit|Nachricht gesendet|Sprachanruf|Auflegen|Personen|Telefon|Optionen|Sticker-Auswahl|Ton aufnehmen|Kommentar hinzufügen|Foto machen|Schreiben|Einen Moment|Verwerfen|" +
            "Gefällt mir|Gefällt dir|Neue Mail|Empfänger|Betreff|Schreib deine Mail|Daumen|Arbeit|Mir geht's gut|Heute gemeldet|Fingerabdruck nutzen|App ist gesperrt|" +
            "Melde dich an, um weiterzumachen|Diese Version ist zu alt|Update holen|Nachricht bearbeiten|1 Foto angehängt|Entfernen|Nachrichten in diesem Chat verschwinden nach einem Tag|" +
            "Die Sicherheitsnummer hat sich geändert|Angeheftet|Ich bin diese Woche weg und antworte später|An % senden?|% nimmt 5 Sterne für jede Nachricht|Bezahlen und senden|" +
            "Wird aktualisiert|Stumm|Heute Geburtstag|Torte senden|Gelöschtes Konto|Du bist nicht mehr in dieser Gruppe|Nur Admins können hier schreiben|Schreiben als|Laden an der Ecke|" +
            "Langsamer Modus, warte 45 s|Du sendest zu schnell. Warte kurz|Verstanden|Du kannst höchstens % Personen wählen|Gesendet an %|Nicht gesendet an %|Kommentare sind aus|" +
            "Zurückholen|Zuletzt|Vorgeschlagen|Meine Story|Alle|Ungelesen|% ausgewählt|Löschen|Diese Person ist nicht in deinen Kontakten|Blockieren|Kontakt hinzufügen|SMS|" +
            "Keine Verbindung. Die Nachricht wurde nicht gesendet|Anrufen mit|Mobilfunk|Besetzt|Stummschalten|% antworten|neu|Meine Notizen|Weiter|Reagieren|Du hast reagiert|Start|Von|" +
            "Wartet im Postausgang|Story|Privat",
        "es" to
            "Conversaciones|Encontrar|Escribe algo|Enviar mensaje|Volver|Hoy|Ayer|activo ahora|está escribiendo|Visto|En camino|No se pudo entregar|Toca para reenviar|Quizá luego|" +
            "Nuevo: salas para tus amigos|Enséñame|personas|% suscriptores|Sin conexión a internet|Archivo|Bloqueaste a esta persona|En respuesta a|Yo|Pasar|Compartir con|Mensaje enviado|" +
            "Llamada de voz|Colgar|Gente|Teléfono|Opciones|Panel de stickers|Grabar audio|Añadir un comentario|Hacer foto|Escribir|Un momento|Descartar|Me encanta|Te encanta|Correo nuevo|" +
            "Destinatario|Asunto|Escribe tu correo|Pulgar|Trabajo|Estoy bien|Avisado hoy|Usar huella|La app está bloqueada|Inicia sesión para seguir|Esta versión es muy antigua|" +
            "Obtener la actualización|Editando mensaje|1 foto adjunta|Quitar|Los mensajes de este chat desaparecen tras un día|El número de seguridad ha cambiado|Fijado|" +
            "Estoy fuera esta semana, respondo luego|¿Enviar esto a %?|% cobra 5 estrellas por mensaje|Pagar y enviar|Actualizando|Silenciado|Hoy es su cumpleaños|Enviar una tarta|" +
            "Cuenta eliminada|Ya no estás en este grupo|Solo los administradores pueden escribir|Escribir como|Tienda de la Esquina|Modo lento, espera 45 s|" +
            "Envías demasiado rápido. Espera un poco|Entendido|Puedes elegir como máximo % personas|Enviado a %|No enviado a %|Los comentarios están desactivados|Recuperar|Recientes|" +
            "Sugeridos|Mi historia|Todos|No leídos|% seleccionados|Eliminar|Esta persona no está en tus contactos|Bloquear|Añadir contacto|Mensaje de texto|" +
            "Sin conexión. El mensaje no se envió|Llamar con|Red móvil|Línea ocupada|Silenciar|Responder a %|nuevo|Mis notas|Siguiente|Reaccionar|Reaccionaste|Inicio|De|" +
            "Esperando en la bandeja de salida|Historia|Privado",
        "fr" to
            "Conversations|Trouver|Écrivez quelque chose|Envoyer le message|Revenir|Aujourd'hui|Hier|actif maintenant|est en train d'écrire|Vu|En route|Impossible de livrer|" +
            "Touchez pour renvoyer|Peut-être plus tard|Nouveau : des salons pour vos amis|Montrez-moi|personnes|% abonnés|Pas de connexion internet|Archives|Vous avez bloqué cette personne|" +
            "En réponse à|Moi|Faire suivre|Partager avec|Message envoyé|Appel audio|Raccrocher|Personnes|Téléphone|Options|Panneau d'autocollants|Enregistrer un son|Ajouter un commentaire|" +
            "Prendre une photo|Écrire|Un instant|Abandonner|J'adore|Vous adorez|Nouveau mail|Destinataire|Objet|Écrivez votre mail|Pouce|Travail|Je vais bien|Signalé aujourd'hui|" +
            "Utiliser l'empreinte|L'appli est verrouillée|Connectez-vous pour continuer|Cette version est trop ancienne|Obtenir la mise à jour|Modification du message|1 photo jointe|Retirer|" +
            "Les messages de ce chat disparaissent après un jour|Le numéro de sécurité a changé|Épinglé|Je suis absent cette semaine, je répondrai plus tard|Envoyer ceci à % ?|" +
            "% prend 5 étoiles par message|Payer et envoyer|Mise à jour|Son coupé|Anniversaire aujourd'hui|Envoyer un gâteau|Compte supprimé|Vous n'êtes plus dans ce groupe|" +
            "Seuls les admins peuvent écrire ici|Écrire en tant que|La boutique du coin|Mode lent, attendez 45 s|Vous envoyez trop vite. Attendez un peu|Compris|" +
            "Vous pouvez choisir au plus % personnes|Envoyé à %|Pas envoyé à %|Les commentaires sont désactivés|Reprendre|Récents|Suggestions|Ma story|Tous|Non lus|% sélectionnés|Supprimer|" +
            "Cette personne n'est pas dans vos contacts|Bloquer|Ajouter le contact|SMS|Pas de connexion. Le message n'a pas été envoyé|Appeler avec|Réseau mobile|Ligne occupée|Couper le micro|" +
            "Répondre à %|nouveau|Mes notes|Suivant|Réagir|Vous avez réagi|Accueil|De|En attente dans la boîte d'envoi|Story|Privé",
        "uk" to
            "Розмови|Знайти|Напишіть щось|Надіслати повідомлення|Повернутися|Сьогодні|Вчора|зараз тут|пише|Прочитано|Уже йде|Не вдалося доставити|Торкніться, щоб повторити|Може, потім|" +
            "Нове: кімнати для друзів|Показати|людей|% підписників|Немає з'єднання з інтернетом|Архів|Ви заблокували цю людину|У відповідь|Я|Передати|Поділитися з|Повідомлення надіслано|" +
            "Аудіодзвінок|Покласти слухавку|Люди|Телефон|Параметри|Панель стікерів|Записати голос|Додати коментар|Зняти|Написати|Хвилинку|Відкинути|Подобається|Вам подобається|Новий лист|" +
            "Отримувач|Тема|Напишіть листа|Палець|Робота|Зі мною все гаразд|Сказано сьогодні|За відбитком|Застосунок заблоковано|Увійдіть, щоб продовжити|Ця версія застаріла|" +
            "Отримати оновлення|Редагування повідомлення|1 фото додано|Прибрати|Повідомлення в цьому чаті зникають через день|Код безпеки змінився|Закріплене|" +
            "Мене немає цього тижня, відповім згодом|Надіслати це: %?|% бере 5 зірок за кожне повідомлення|Заплатити й надіслати|Оновлення|Без звуку|Сьогодні день народження|Надіслати торт|" +
            "Видалений акаунт|Ви більше не в цій групі|Писати можуть лише адміни|Писати як|Крамниця на розі|Повільний режим, зачекайте 45 с|Ви пишете надто швидко. Зачекайте трохи|" +
            "Зрозуміло|Можна вибрати щонайбільше % людей|Надіслано: %|Не надіслано: %|Коментарі вимкнено|Забрати назад|Нещодавні|Радимо|Моя історія|Усі|Непрочитані|Вибрано: %|Видалити|" +
            "Цієї людини немає в контактах|Заблокувати|Додати контакт|СМС|Немає зв'язку. Повідомлення не надіслано|Подзвонити через|Мобільна мережа|Зайнято|Вимкнути мікрофон|Відповісти: %|" +
            "нове|Мої нотатки|Далі|Реакція|Ви відреагували|Головна|Від|Чекає у вихідних|Історія|Особистий",
    ).mapValues { (lang, v) ->
        val keys = KEYS.split("|")
        val words = v.split("|")
        check(keys.size == words.size) { "$lang has ${words.size} of ${keys.size}: ${keys.zip(words).drop(40)}" }
        keys.zip(words).toMap()
    }

    fun of(lang: String) = rows.getValue(lang)

    private val others = mapOf(
        "en" to "Hannah Webb,Ravi,Plumber Joe,Choir,Isla,Marcus Dean,Old school friends,Tess,Yusuf,Quinn,Vet clinic,Edith,Bram,Neighbours,Olga P.,Wendy,Kurt,Felix Rao",
        "ru" to "Галя Зимина,Рустам,Сантехник Миша,Хор,Алиса,Марк Седов,Одноклассники,Тая,Юсуф,Клим,Ветклиника,Эмма,Борис,Соседи,Ольга П.,Валя,Костя,Феликс Рау",
        "he" to "חנה ברק,רועי,יוסי אינסטלטור,מקהלה,אילה,מרק דיין,חברים מבית ספר,טל,יוסף,קובי,וטרינר,אסתר,ברק,שכנים,אולגה פ.,ורד,קרין,פליקס רז",
        "de" to "Hanna Weber,Ravi,Klempner Jo,Chor,Isa,Markus Dorn,Alte Klasse,Tessa,Yusuf,Quirin,Tierarzt,Edith,Bram,Nachbarn,Olga P.,Wenke,Kurt,Felix Rau",
        "es" to "Ana Vega,Raúl,Fontanero Pepe,Coro,Isla,Marcos Díaz,Compañeros de clase,Teresa,Yusuf,Quique,Veterinario,Edith,Blas,Vecinos,Olga P.,Vera,Kike,Félix Rey",
        "fr" to "Anne Weber,Ravi,Plombier Jo,Chorale,Isa,Marc Denis,Anciens du lycée,Tessa,Youssef,Quentin,Vétérinaire,Édith,Bastien,Voisins,Olga P.,Viviane,Kévin,Félix Rey",
        "uk" to "Галя Зима,Рустам,Сантехнік Мишко,Хор,Аліса,Марко Сід,Однокласники,Тая,Юсуф,Клим,Ветклініка,Емма,Борис,Сусіди,Ольга П.,Валя,Костя,Фелікс Рау",
    ).mapValues { it.value.split(",") }

    fun strangers(lang: String) = others.getValue(lang)

    val chatter = listOf("🎧", "see you", "18:45", "haha", "👌👌", "???", "brb", "two of them", "🌧️", "yes!", "x", "the red one", "🍕", "thx", "9", "🙂🙂")
}
