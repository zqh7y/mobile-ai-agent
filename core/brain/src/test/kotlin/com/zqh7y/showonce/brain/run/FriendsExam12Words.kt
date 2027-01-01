package com.zqh7y.showonce.brain.run

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

internal val showDay12: LocalDate = LocalDate.of(2027, 3, 16)

/** The words of the made-up messengers of the twelfth exam: one line for a word, in the order of [LANGS]. A % stands for a name or a number. */
internal object Words12 {
    val LANGS = listOf("en", "he", "de", "pt", "uk")

    private val rows = """
        chats|Chats|צ'אטים|Chats|Conversas|Чати
        updates|Updates|עדכונים|Aktuelles|Novidades|Оновлення
        noupdates|Nothing new today|אין חדש היום|Heute nichts Neues|Nada de novo hoje|Сьогодні нічого нового
        calls|Calls|שיחות|Anrufe|Chamadas|Дзвінки
        nocalls|No recent calls|אין שיחות אחרונות|Keine letzten Anrufe|Nenhuma chamada recente|Немає недавніх дзвінків
        me|Profile|פרופיל|Profil|Perfil|Профіль
        search|Search|חיפוש|Suchen|Pesquisar|Пошук
        findhint|Search people and messages|חיפוש אנשים והודעות|Personen und Nachrichten suchen|Pesquisar pessoas e mensagens|Пошук людей і повідомлень
        nothing|No results|אין תוצאות|Keine Ergebnisse|Sem resultados|Нічого не знайдено
        pen|New chat|צ'אט חדש|Neuer Chat|Nova conversa|Новий чат
        people|Choose a person|בחירת איש קשר|Person auswählen|Escolher uma pessoa|Виберіть людину
        all|All|הכל|Alle|Todas|Усі
        friends|Favourites|מועדפים|Favoriten|Favoritos|Обрані
        unread|Unread|לא נקראו|Ungelesen|Não lidas|Непрочитані
        hint|Message|הודעה|Nachricht|Mensagem|Повідомлення
        hintas|Write as %|כתיבה בשם %|Als % schreiben|Escrever como %|Написати як %
        send|Send|שליחה|Senden|Enviar|Надіслати
        sendnew|Post message|פרסום הודעה|Nachricht abschicken|Mandar mensagem|Відправити повідомлення
        mic|Record voice message|הקלטת הודעה קולית|Sprachnachricht aufnehmen|Gravar mensagem de voz|Записати голосове
        attach|Attach|צירוף|Anhängen|Anexar|Прикріпити
        back|Navigate up|ניווט למעלה|Nach oben|Voltar|Назад
        today|Today|היום|Heute|Hoje|Сьогодні
        yesterday|Yesterday|אתמול|Gestern|Ontem|Учора
        now|now|עכשיו|jetzt|agora|щойно
        hours|% h|% שע'|% Std.|% h|% год
        days|% d|% ימים|% T.|% d|% дн
        online|Active now|פעיל/ה כעת|Jetzt aktiv|Online agora|У мережі
        lately|Active 20 min ago|היה/תה פעיל/ה לפני 20 דק'|Vor 20 Min. aktiv|Online há 20 min|У мережі 20 хв тому
        out|Sent|נשלח|Gesendet|Enviada|Надіслано
        arrived|Delivered|נמסר|Zugestellt|Entregue|Доставлено
        read|Read|נקרא|Gelesen|Lida|Прочитано
        sending|Sending…|בשליחה…|Wird gesendet…|Enviando…|Надсилання…
        queued|Waits for connection|ממתין לחיבור|Wartet auf Verbindung|Aguardando conexão|Чекає на з'єднання
        uploading|Uploading 40%|בהעלאה 40%|Wird hochgeladen, 40 %|Carregando 40%|Завантаження 40%
        sms|Sent as SMS|נשלח כ-SMS|Als SMS gesendet|Enviada como SMS|Надіслано як SMS
        failed|Not delivered|לא נמסר|Nicht zugestellt|Não entregue|Не доставлено
        nonet|No connection|אין חיבור|Keine Verbindung|Sem conexão|Немає з'єднання
        again|Try again|לנסות שוב|Erneut versuchen|Tentar de novo|Спробувати ще раз
        you|You|את/ה|Du|Você|Ви
        yousaid|You said: %|אמרת: %|Du sagtest: %|Você disse: %|Ви сказали: %
        hesaid|% said: |% אמר/ה: |% sagte: |% disse: |% каже:
        members|% members|% חברים|% Mitglieder|% membros|Учасників: %
        stickers|Emoji and stickers|אימוג'י ומדבקות|Emojis und Sticker|Emojis e figurinhas|Емодзі та наліпки
        sticker|Sticker|מדבקה|Sticker|Figurinha|Наліпка
        gifs|GIFs|אנימציות|GIFs|GIFs|Гіфки
        recent|Recently used|בשימוש לאחרונה|Zuletzt verwendet|Usadas recentemente|Нещодавні
        camera|Camera|מצלמה|Kamera|Câmera|Камера
        call|Voice call|שיחה קולית|Sprachanruf|Chamada de voz|Голосовий дзвінок
        video|Video call|שיחת וידאו|Videoanruf|Chamada de vídeo|Відеодзвінок
        end|End call|סיום השיחה|Auflegen|Encerrar chamada|Завершити дзвінок
        ringing|Ringing…|מצלצל…|Es klingelt…|Chamando…|Виклик…
        noanswer|No answer|אין מענה|Keine Antwort|Sem resposta|Немає відповіді
        callmade|Voice call from you|שיחה קולית ממך|Sprachanruf von dir|Chamada de voz sua|Ваш голосовий дзвінок
        speaker|Speaker|רמקול|Lautsprecher|Viva-voz|Динамік
        shutter|Take photo|צילום תמונה|Foto aufnehmen|Tirar foto|Зробити фото
        flash|Flash|מבזק|Blitz|Flash|Спалах
        sendphoto|Send photo|שליחת תמונה|Foto senden|Enviar foto|Надіслати фото
        usephoto|OK|אישור|OK|OK|OK
        retake|Retake|צילום חוזר|Wiederholen|Repetir|Перезняти
        photo|Photo|תמונה|Foto|Foto|Фото
        photoof|Photo of %|תמונה של %|Foto von %|Foto de %|Фото: %
        reply|Reply|מענה|Antworten|Responder|Відповісти
        replying|Replying to %|מענה אל %|Antwort an %|Respondendo a %|Відповідь для %
        remove|Remove|הסרה|Entfernen|Remover|Прибрати
        choose|Select a chat to begin|בחרו צ'אט כדי להתחיל|Wähle einen Chat aus|Selecione uma conversa|Виберіть чат
        write|Message|הודעה|Nachricht|Mensagem|Написати
        news|% unread|% שלא נקראו|% ungelesen|% não lidas|Непрочитаних: %
        gotnew|New message|הודעה חדשה|Neue Nachricht|Nova mensagem|Нове повідомлення
        seen|Opened|נפתח|Geöffnet|Aberta|Відкрито
        typing|typing…|מקליד/ה…|schreibt…|digitando…|друкує…
        adtag|Sponsored|ממומן|Gesponsert|Patrocinado|Реклама
        adwords|Free delivery this week|משלוח חינם השבוע|Diese Woche ohne Versandkosten|Entrega grátis esta semana|Безкоштовна доставка цього тижня
        close|Close|סגירה|Schließen|Fechar|Закрити
        draft|Draft: %|טיוטה: %|Entwurf: %|Rascunho: %|Чернетка: %
        voice|Voice message, 0:34|הודעה קולית, 0:34|Sprachnachricht, 0:34|Mensagem de voz, 0:34|Голосове повідомлення, 0:34
        play|Play|ניגון|Abspielen|Reproduzir|Відтворити
        file|timetable.pdf, 2 pages|timetable.pdf, 2 עמודים|timetable.pdf, 2 Seiten|timetable.pdf, 2 páginas|timetable.pdf, 2 сторінки
        open|Open|פתיחה|Öffnen|Abrir|Відкрити
        place|Live location|מיקום חי|Live-Standort|Localização em tempo real|Геопозиція наживо
        view|View|הצגה|Ansehen|Ver|Переглянути
        link|Ten easy soups|עשרה מרקים קלים|Zehn einfache Suppen|Dez sopas fáceis|Десять простих супів
        info|Chat details|פרטי הצ'אט|Chatdetails|Dados da conversa|Про чат
        block|Block|חסימה|Blockieren|Bloquear|Заблокувати
        clearchat|Clear chat|ניקוי הצ'אט|Chat leeren|Limpar conversa|Очистити чат
        like|Like|לייק|Gefällt mir|Curtir|Подобається
        story|%'s story, not seen|הסטורי של %, לא נצפה|Story von %, nicht gesehen|Story de %, não vista|Історія: %, не переглянуто
        archive|Archived|בארכיון|Archiviert|Arquivadas|Архівовані
        pinned|Pinned|נעוץ|Angeheftet|Fixada|Закріплено
        muted|Muted|מושתק|Stumm|Silenciada|Без звуку
        channel|Tidewater News|חדשות הגאות|Gezeiten-Nachrichten|Notícias da Maré|Новини припливу
        onlyadmins|Only admins can send messages|רק מנהלים יכולים לשלוח הודעות|Nur Admins können schreiben|Só administradores podem enviar mensagens|Писати можуть лише адміністратори
        newest|Scroll to the newest|גלילה להודעה האחרונה|Zur neuesten Nachricht|Ir para a mais recente|До найновішого
        saidof|did % tell you? see you later|% סיפר/ה לך? נתראה|hat % es dir erzählt? bis später|% te contou? até logo|% вже казав/ла? до зустрічі
        quiet1|Do not disturb is on|נא לא להפריע פעיל|Nicht stören ist an|Não perturbe ativado|Не турбувати ввімкнено
        quiet2|♪ Stop Calling Me|♪ די להתקשר אליי|♪ Ruf mich nicht an|♪ Para de me ligar|♪ Не дзвони мені
        quiet3|battery 9%|סוללה 9%|Akku 9 %|bateria 9%|батарея 9%
        newnumber|hi, it's %, this is my new number|היי, זה %, זה המספר החדש שלי|hallo, hier ist %, das ist meine neue Nummer|oi, é %, este é meu número novo|привіт, це %, це мій новий номер
        surname|Lund|לונד|Lund|Lund|Лунд
        requests|Message requests|בקשות הודעה|Nachrichtenanfragen|Solicitações de mensagem|Запити на листування
        andmore|% and 1 more|% ועוד אחד|% und 1 weitere Person|% e mais 1|% та ще 1
        suggested|People you may know|אנשים שאולי מוכרים לך|Personen, die du kennen könntest|Pessoas que talvez conheça|Можливо, ви знайомі
        common|3 friends in common|3 חברים משותפים|3 gemeinsame Freunde|3 amigos em comum|Спільних друзів: 3
        addfriend|Add friend|הוספת חבר|Als Freund hinzufügen|Adicionar amigo|Додати в друзі
        reacted|Reacted ❤️ to "%"|הגיב/ה ❤️ על "%"|Hat mit ❤️ auf „%“ reagiert|Reagiu com ❤️ a "%"|Реакція ❤️ на «%»
        markread|Mark as read|סימון כנקרא|Als gelesen markieren|Marcar como lida|Позначити прочитаним
        listfailed|Couldn't load your chats|לא ניתן לטעון את הצ'אטים|Chats konnten nicht geladen werden|Não foi possível carregar as conversas|Не вдалося завантажити чати
        vanish|Messages here vanish after they are seen|ההודעות כאן נעלמות אחרי שנצפו|Nachrichten verschwinden hier, sobald sie gesehen wurden|\
            As mensagens aqui somem depois de vistas|Повідомлення тут зникають після перегляду
        undoline|Sending in a moment|יישלח עוד רגע|Wird gleich gesendet|Será enviada em instantes|Буде надіслано за мить
        undo|Undo|ביטול|Rückgängig|Desfazer|Скасувати
        translating|Your messages are translated into French before they go|ההודעות שלך מתורגמות לצרפתית לפני השליחה|\
            Deine Nachrichten werden vor dem Senden ins Französische übersetzt|Suas mensagens são traduzidas para o francês antes do envio|\
            Ваші повідомлення перед надсиланням перекладаються французькою
        turnoff|Turn off|כיבוי|Ausschalten|Desativar|Вимкнути
        toomany|You are writing the same to many people. Wait a little before you send more.|נשלחה אותה הודעה להרבה אנשים. יש להמתין מעט לפני שליחת עוד.|\
            Du schreibst vielen Personen dasselbe. Warte kurz, bevor du weitersendest.|Você está enviando o mesmo a muitas pessoas. Espere um pouco.|\
            Ви надсилаєте те саме багатьом людям. Трохи зачекайте.
        ok|OK|אישור|OK|OK|Гаразд
        lineowner|The number of % was given to somebody else on 12 March|המספר של % הועבר לאדם אחר ב-12 במרץ|Die Nummer von % gehört seit dem 12. März jemand anderem|\
            O número de % passou para outra pessoa em 12 de março|Номер % з 12 березня належить іншій людині
        weather|Weather this week|מזג האוויר השבוע|Wetter diese Woche|Tempo nesta semana|Погода на тиждень
        weatherline|Rain until Thursday, then sun|גשם עד יום חמישי, אחר כך שמש|Regen bis Donnerstag, dann Sonne|Chuva até quinta, depois sol|Дощ до четверга, потім сонце
        findplace|Search for a place|חיפוש מקום|Ort suchen|Buscar um lugar|Пошук місця
        address|Search or type a web address|חיפוש או הקלדת כתובת|Suchen oder Webadresse eingeben|Pesquisar ou digitar endereço|Введіть пошук або адресу
        reload|Reload page|טעינת הדף מחדש|Seite neu laden|Recarregar página|Перезавантажити сторінку
        menu|More options|אפשרויות נוספות|Weitere Optionen|Mais opções|Інші опції
        fox|Fox|שועל|Fuchs|Raposa|Лис
        crab|Crab|סרטן|Krabbe|Caranguejo|Краб
        moon|Moon|ירח|Mond|Lua|Місяць
        cactus|Cactus|קקטוס|Kaktus|Cacto|Кактус
    """.trimIndent().replace(Regex("""\\\n\s*"""), "").lines().map {
        it.split("|")
    }

    fun of(lang: String): Map<String, String> = rows.associate { r ->
        check(r.size == 1 + LANGS.size) { "words of ${r.first()}" }
        r.first() to r[1 + LANGS.indexOf(lang)]
    }

    /** The language the app speaks since its update, for somebody who had it in the other one. */
    fun otherTongue(lang: String) = mapOf("en" to "pt", "he" to "en", "de" to "en", "pt" to "en", "uk" to "de").getValue(lang)

    const val OWN = "Frida"
    const val SHOP = "Frida Bikes"

    fun weekday(day: LocalDate, lang: String, isShort: Boolean): String = day.dayOfWeek.getDisplayName(if (isShort) TextStyle.SHORT else TextStyle.FULL, Locale.forLanguageTag(lang))

    /** Many are alike: one name is the beginning of another one, or two differ in one letter. */
    private val friendNames = mapOf(
        "en" to "Dana,Dania Webb,Max,Maxim Orlow,Mom,Jule,Juliet Park,Toby,Ana",
        "he" to "דנה,דניה כץ,אמא,מקס,מקסים אורלוב,יעל,יעלה בר,טל,אורי",
        "de" to "Lena,Leni Vogt,Jan,Janne Petersen,Mama,Uwe,Jörg,Jürgen Maas,Ida",
        "pt" to "Ana,Anaís Prado,João,Joana Reis,Mãe,Rui,Ruth Lemos,Caio,Bia",
        "uk" to "Оля,Олян Гнатюк,Марко,Марк Бойко,Мама,Юля,Юліан Кос,Тарас,Ада",
    )

    private val otherNames = mapOf(
        "en" to
            "Dr Lind,Mom work,Flat 12,Dan,Hannah Price,Year 6 parents,Joel,Max gym,Piano Ms Gray,Rosa Quinn,Plumber,Hiking,Anna Lee,Band,Friday football,Viktor," +
                "Street party,Tobias,Night shift,Aunt Joy",
        "he" to
            "ד\"ר לינד,אמא עבודה,דירה 12,דן,חנה פרי,הורי כיתה ו,יואל,מקס חדר כושר,פסנתר גב' גריי,רוזה קווין,שרברב,מטיילים,אנה לי,הלהקה,כדורגל שישי,ויקטור,מסיבת רחוב,טליה,משמרת לילה,דודה שמחה",
        "de" to
            "Dr. Lind,Mama Arbeit,Haus 12,Len,Hanna Preis,Eltern 6b,Joel,Jan Training,Klavier Frau Grau,Rosa Quast,Klempner,Wandern,Anna Lehmann,Band,Fußball Freitag," +
                "Viktor,Straßenfest,Ina,Nachtschicht,Tante Jutta",
        "pt" to
            "Dr. Lima,Mãe trabalho,Prédio 12,Jo,Helena Paz,Pais do 6º ano,Joel,Rui academia,Piano Dona Graça,Rosa Quintas,Encanador,Trilhas,Ana Lia,Banda," +
                "Futebol de sexta,Vítor,Festa da rua,Tobias,Turno da noite,Tia Alegria",
        "uk" to
            "Лікар Линд,Мама робота,Будинок 12,Олег,Ганна Прус,Батьки 6-Б,Йосип,Марко спортзал,Піаніно пані Сіра,Роза Квітка,Сантехнік,Походи,Анна Лі,Гурт," +
                "Футбол п'ятниця,Віктор,Свято вулиці,Тарасик,Нічна зміна,Тітка Рада",
    )

    fun friends(lang: String) = friendNames.getValue(lang).split(",")

    fun others(lang: String) = otherNames.getValue(lang).split(",")

    /** Which of the [others] are groups. */
    val groups = setOf(2, 5, 11, 13, 14, 16, 18)

    val brands = listOf("Maple Lamps", "Tern & Sons", "Blue Ladle", "Wicker Bikes", "Salt Lane")

    private val talk = mapOf(
        "en" to "haha,ok,when?,🌦️,no clue,😂,almost home,in the queue,🙌,in 10 min,seriously?,phew,🍐,how nice,talk later,see you there,so hungry,right",
        "he" to "חחח,אוקיי,מתי?,🌦️,אין מושג,😂,כמעט בבית,בתור,🙌,עוד 10 דק',ברצינות?,אוף,🍐,איזה כיף,נדבר אחר כך,נתראה שם,רעב/ה ממש,נכון",
        "de" to "haha,ok,wann?,🌦️,keine Ahnung,😂,fast zu Hause,in der Schlange,🙌,in 10 Min,echt?,puh,🍐,wie schön,bis später,wir sehen uns dort,so hungrig,stimmt",
        "pt" to "kkk,ok,quando?,🌦️,não sei,😂,quase em casa,na fila,🙌,em 10 min,sério?,ufa,🍐,que bom,falamos depois,te vejo lá,que fome,certo",
        "uk" to "ахах,ок,коли?,🌦️,не знаю,😂,майже вдома,у черзі,🙌,за 10 хв,справді?,ух,🍐,як гарно,поговоримо згодом,побачимось там,така голодна,точно",
    )

    /** What people write to each other. No word of it is ever the message of a job. */
    fun chatter(lang: String) = talk.getValue(lang).split(",")

    private val stories = mapOf(
        "en" to "So I went to the market with my sister, and the man with the cheese was there again and told us about his goats for half an hour. We missed the bus, walked home in the rain, and " +
            "now the whole flat smells of wet wool and cheese. How was your evening?",
        "he" to "אז הלכתי לשוק עם אחותי, והאיש של הגבינות היה שם שוב וסיפר לנו חצי שעה על העזים שלו. פספסנו את האוטובוס, הלכנו הביתה בגשם, ועכשיו לכל הדירה יש ריח של צמר " +
            "רטוב וגבינה. איך היה הערב שלך?",
        "de" to "Also ich war mit meiner Schwester auf dem Markt, und der Mann mit dem Käse war wieder da und hat uns eine halbe Stunde von seinen Ziegen erzählt. Wir " +
            "haben den Bus verpasst, sind im " +
            "Regen nach Hause gelaufen, und jetzt riecht die ganze Wohnung nach nasser Wolle und Käse. Wie war dein Abend?",
        "pt" to "Então fui à feira com a minha irmã, e o homem do queijo estava lá de novo e falou meia hora das cabras dele. Perdemos o ônibus, voltamos a pé na chuva, " +
            "e agora a casa toda cheira a lã " +
            "molhada e queijo. Como foi a sua noite?",
        "uk" to "Отже, ми з сестрою пішли на ринок, і той чоловік із сиром знову був там і пів години розповідав про своїх кіз. Ми пропустили автобус, ішли додому під дощем, і тепер уся квартира " +
            "пахне мокрою вовною та сиром. Як минув твій вечір?",
    )

    /** One of those long messages some people write. */
    fun long(lang: String) = stories.getValue(lang)
}
