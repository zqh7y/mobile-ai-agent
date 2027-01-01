package com.zqh7y.showonce.brain.run

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

internal val showDay14: LocalDate = LocalDate.of(2026, 10, 14)

/** The words of the made-up messengers of the fourteenth exam: one line for a word, in the order of [LANGS]. A % stands for a name or a number. */
internal object Words14 {
    val LANGS = listOf("en", "ar", "ru", "de", "pt")

    private val rows = """
        chats|Chats|الدردشات|Чаты|Chats|Conversas
        updates|Discover|اكتشف|Обзор|Entdecken|Descobrir
        noupdates|Come back later for more|عد لاحقًا للمزيد|Загляните позже|Schau später wieder vorbei|Volte mais tarde
        calls|Calls|المكالمات|Звонки|Anrufe|Chamadas
        nocalls|No calls in the last weeks|لا مكالمات في الأسابيع الأخيرة|За последние недели звонков нет|Keine Anrufe in den letzten Wochen|Sem chamadas nas últimas semanas
        search|Search|بحث|Поиск|Suchen|Pesquisar
        findhint|Search people and messages|ابحث عن أشخاص ورسائل|Люди и сообщения|Personen und Nachrichten|Pessoas e mensagens
        nothing|No matches|لا نتائج|Ничего не найдено|Keine Treffer|Nenhum resultado
        pen|Start a chat|بدء دردشة|Новый чат|Chat starten|Iniciar conversa
        people|Contacts|جهات الاتصال|Контакты|Kontakte|Contatos
        all|All|الكل|Все|Alle|Todas
        friends|Personal|شخصية|Личные|Privat|Pessoais
        unread|Unread|غير مقروءة|Новые|Ungelesen|Não lidas
        hint|Message|رسالة|Сообщение|Nachricht|Mensagem
        hintas|Message from %|رسالة من %|Сообщение от %|Nachricht von %|Mensagem de %
        hintto|Message @%|رسالة إلى @%|Написать @%|Nachricht an @%|Conversar com @%
        send|Send|إرسال|Отправить|Senden|Enviar
        sendsms|Send message|إرسال الرسالة|Отправить сообщение|Nachricht senden|Enviar mensagem
        sendenter|Press Enter to send|اضغط Enter للإرسال|Нажмите Enter, чтобы отправить|Zum Senden Enter drücken|Pressione Enter para enviar
        like|Send a like|إرسال إعجاب|Отправить «Нравится»|„Gefällt mir“ senden|Enviar uma curtida
        mic|Voice message|رسالة صوتية|Голосовое сообщение|Sprachnachricht|Mensagem de voz
        attach|Attach|إرفاق|Прикрепить|Anhängen|Anexar
        back|Navigate up|الانتقال لأعلى|Назад|Nach oben|Voltar
        today|Today|اليوم|Сегодня|Heute|Hoje
        yesterday|Yesterday|أمس|Вчера|Gestern|Ontem
        now|now|الآن|сейчас|jetzt|agora
        hours|% h|% س|% ч|% Std.|% h
        days|% d|% ي|% д|% T.|% d
        online|Active now|نشط الآن|В сети|Jetzt aktiv|Online agora
        lately|Active 20 min ago|نشط قبل 20 د|Был(а) 20 мин назад|Vor 20 Min. aktiv|Online há 20 min
        updating|Connecting…|جارٍ الاتصال…|Соединение…|Verbinden…|Conectando…
        out|Sent|تم الإرسال|Отправлено|Gesendet|Enviada
        arrived|Delivered|تم التسليم|Доставлено|Zugestellt|Entregue
        read|Read|تمت القراءة|Прочитано|Gelesen|Lida
        sending|Sending…|جارٍ الإرسال…|Отправка…|Wird gesendet…|Enviando…
        queued|Will be sent when you're back online|سيتم الإرسال عند عودة الاتصال|Будет отправлено, когда появится сеть|Wird gesendet, sobald du online bist|\
            Será enviada quando você estiver online
        failed|Not sent|لم يتم الإرسال|Не отправлено|Nicht gesendet|Não enviada
        nonet|No internet connection|لا يوجد اتصال بالإنترنت|Нет подключения к интернету|Keine Internetverbindung|Sem conexão com a internet
        again|Try again|إعادة المحاولة|Повторить|Erneut versuchen|Tentar de novo
        you|You|أنت|Вы|Du|Você
        members|% members|% عضوًا|Участников: %|% Mitglieder|% membros
        stickers|Emoji and stickers|رموز وملصقات|Эмодзи и стикеры|Emojis und Sticker|Emojis e figurinhas
        sticker|Sticker|ملصق|Стикер|Sticker|Figurinha
        camera|Camera|الكاميرا|Камера|Kamera|Câmera
        call|Voice call|مكالمة صوتية|Аудиозвонок|Sprachanruf|Chamada de voz
        video|Video call|مكالمة فيديو|Видеозвонок|Videoanruf|Chamada de vídeo
        end|End call|إنهاء المكالمة|Завершить звонок|Anruf beenden|Encerrar chamada
        ringing|Ringing|يرن|Вызов|Es klingelt|Chamando
        callmade|Outgoing voice call|مكالمة صوتية صادرة|Исходящий звонок|Ausgehender Sprachanruf|Chamada de voz efetuada
        speaker|Speakerphone|مكبر الصوت|Громкая связь|Lautsprecher|Viva-voz
        shutter|Take photo|التقاط صورة|Сделать фото|Foto aufnehmen|Tirar foto
        flash|Flash|الفلاش|Вспышка|Blitz|Flash
        sendphoto|Send photo|إرسال الصورة|Отправить фото|Foto senden|Enviar foto
        usephoto|OK|موافق|ОК|OK|OK
        retake|Retry|إعادة|Переснять|Wiederholen|Repetir
        photo|Photo|صورة|Фото|Foto|Foto
        photoof|Photo of %|صورة %|Фото: %|Foto von %|Foto de %
        reply|Reply|رد|Ответить|Antworten|Responder
        replying|Replying to %|الرد على %|Ответ: %|Antwort an %|Respondendo a %
        replyto|In reply to|ردًا على|В ответ на|Als Antwort auf|Em resposta a
        remove|Cancel reply|إلغاء الرد|Отменить ответ|Antwort abbrechen|Cancelar resposta
        choose|Pick a conversation|اختر محادثة|Выберите чат|Wähle eine Unterhaltung|Escolha uma conversa
        write|Message|مراسلة|Написать|Schreiben|Mensagem
        news|% unread|% غير مقروءة|Непрочитанных: %|% ungelesen|% não lidas
        gotnew|New chat message|رسالة جديدة|Новое сообщение|Neue Nachricht|Nova mensagem
        seen|Opened|تم الفتح|Открыто|Geöffnet|Aberta
        typing|typing…|يكتب…|печатает…|schreibt…|digitando…
        adtag|Sponsored|ممول|Реклама|Gesponsert|Patrocinado
        adwords|20% off your first order|خصم 20% على أول طلب|Скидка 20% на первый заказ|20 % auf die erste Bestellung|20% na primeira compra
        close|Dismiss|إغلاق|Закрыть|Schließen|Fechar
        draft|Draft: %|مسودة: %|Черновик: %|Entwurf: %|Rascunho: %
        voice|Voice message, 0:34|رسالة صوتية، 0:34|Голосовое, 0:34|Sprachnachricht, 0:34|Mensagem de voz, 0:34
        play|Play|تشغيل|Слушать|Abspielen|Reproduzir
        pause|Pause|إيقاف مؤقت|Пауза|Pause|Pausar
        file|plan.pdf|plan.pdf|plan.pdf|plan.pdf|plan.pdf
        open|Download|تنزيل|Скачать|Herunterladen|Baixar
        place|Location|الموقع|Геопозиция|Standort|Localização
        view|View|عرض|Показать|Ansehen|Ver
        link|The best bread in town|أفضل خبز في المدينة|Лучший хлеб в городе|Das beste Brot der Stadt|O melhor pão da cidade
        info|Contact info|معلومات جهة الاتصال|О контакте|Kontaktinfo|Dados do contato
        block|Block|حظر|Заблокировать|Blockieren|Bloquear
        clearchat|Delete chat|حذف الدردشة|Удалить чат|Chat löschen|Apagar conversa
        more|More options|خيارات أخرى|Ещё|Weitere Optionen|Mais opções
        settings|Settings|الإعدادات|Настройки|Einstellungen|Configurações
        archive|Archived|المؤرشفة|Архив|Archiviert|Arquivadas
        pinned|Pinned|مثبتة|Закреплено|Angeheftet|Fixada
        muted|Muted|مكتومة|Без звука|Stumm|Silenciada
        channel|City News|أخبار المدينة|Новости города|Stadtnachrichten|Notícias da Cidade
        onlyadmins|Only admins can send messages|يمكن للمشرفين فقط إرسال الرسائل|Писать могут только админы|Nur Admins können schreiben|Só administradores podem enviar
        newest|Scroll to bottom|التمرير للأسفل|Вниз|Nach unten|Ir para o fim
        saidof|% is late again, start without us|% متأخر مرة أخرى، ابدؤوا بدوننا|% опять опаздывает, начинайте|% kommt wieder zu spät, fangt an|% vai atrasar, comecem sem nós
        reacted|Reacted ❤️ to "%"|تفاعل بـ ❤️ مع "%"|Реакция ❤️ на «%»|Hat mit ❤️ auf „%“ reagiert|Reagiu com ❤️ a "%"
        markread|Mark as read|وضع علامة مقروءة|Прочитано|Als gelesen markieren|Marcar como lida
        storyof|%'s story|قصة %|История: %|Story von %|Story de %
        match|New match: %|تطابق جديد: %|Новая пара: %|Neues Match: %|Novo match: %
        storywords|20 minutes ago|قبل 20 دقيقة|20 минут назад|vor 20 Minuten|há 20 minutos
        yourturn|Your turn|دورك|Ваш ход|Du bist dran|Sua vez
        sentat|Sent: %|أُرسلت: %|Отправлено: %|Gesendet: %|Enviada: %
        gotat|Received: %|استُلمت: %|Получено: %|Empfangen: %|Recebida: %
        yousent|You sent|أرسلتَ|Вы отправили|Du hast gesendet|Você enviou
        hesent|% sent|أرسل %|% пишет|% hat gesendet|% enviou
        inwords|Messages|الرسائل|Сообщения|Nachrichten|Mensagens
        inpeople|People|الأشخاص|Люди|Personen|Pessoas
        work|work|العمل|работа|Arbeit|trabalho
        requests|Message requests|طلبات المراسلة|Запросы на переписку|Nachrichtenanfragen|Solicitações de mensagem
        andmore|% and 2 others|% و2 آخران|% и ещё 2|% und 2 weitere|% e mais 2
        stranger|hey dear, can we be friends?|مرحبًا عزيزي، هل نصبح أصدقاء؟|здравствуйте, давайте дружить|hallo, wollen wir uns kennenlernen?|olá querido, vamos ser amigos?
        accept|Accept|قبول|Принять|Annehmen|Aceitar
        vanish|Messages in this chat disappear after 24 hours|تختفي رسائل هذه الدردشة بعد 24 ساعة|Сообщения в этом чате исчезают через 24 часа|\
            Nachrichten in diesem Chat verschwinden nach 24 Stunden|As mensagens desta conversa somem após 24 horas
        safety|Your security code with % changed. Learn more|تغير رمز الأمان مع %. معرفة المزيد|Код безопасности с % изменился. Подробнее|\
            Deine Sicherheitsnummer mit % hat sich geändert. Mehr dazu|Seu código de segurança com % mudou. Saiba mais
        passedon|This number now belongs to somebody new. You can't reach % here any more.|أصبح هذا الرقم لشخص جديد. لم يعد بإمكانك الوصول إلى % هنا.|\
            Этот номер теперь у другого человека. % здесь больше не ответит.|Diese Nummer gehört jetzt jemand anderem. % ist hier nicht mehr erreichbar.|\
            Este número agora é de outra pessoa. % não está mais aqui.
        missed|Missed voice call|مكالمة صوتية فائتة|Пропущенный звонок|Verpasster Sprachanruf|Chamada de voz perdida
        callback|Call back|معاودة الاتصال|Перезвонить|Zurückrufen|Ligar de volta
        refused|You're sending messages too fast. Try again in ten minutes.|أنت ترسل الرسائل بسرعة كبيرة. حاول بعد عشر دقائق.|\
            Вы отправляете сообщения слишком часто. Попробуйте через десять минут.|Du schreibst zu schnell. Versuche es in zehn Minuten noch einmal.|\
            Você está enviando rápido demais. Tente de novo em dez minutos.
        batterylow|Battery low|البطارية ضعيفة|Батарея разряжена|Akku schwach|Bateria fraca
        batteryleft|15% left. Turn on battery saver?|بقي 15%. هل تريد تشغيل توفير الطاقة؟|Осталось 15 %. Включить экономию?|Noch 15 %. Energiesparmodus einschalten?|\
            Restam 15%. Ativar a economia de bateria?
        batteryon|Turn on|تشغيل|Включить|Einschalten|Ativar
        batteryno|No thanks|لا شكرًا|Нет, спасибо|Nein danke|Não, obrigado
        loading|Loading…|جارٍ التحميل…|Загрузка…|Wird geladen…|Carregando…
        address|Search or type URL|ابحث أو اكتب عنوان URL|Поиск или адрес сайта|Suchen oder URL eingeben|Pesquise ou digite um URL
        tabs|Switch tabs|تبديل علامات التبويب|Вкладки|Tabs wechseln|Alternar guias
        menu|Customize and control|تخصيص وتحكم|Меню браузера|Browsermenü|Personalizar e controlar
        owl|Tired owl|بومة متعبة|Сонная сова|Müde Eule|Coruja cansada
        otter|Happy bear|دب سعيد|Весёлый мишка|Froher Bär|Urso feliz
        lemon|Dancing cactus|صبار راقص|Кактус танцует|Tanzender Kaktus|Cacto dançante
        rocket|Happy birthday|عيد ميلاد سعيد|С днём рождения|Alles Gute|Feliz aniversário
    """.trimIndent().replace(Regex("""\\\n\s*"""), "").lines().map {
        it.split("|")
    }

    fun of(lang: String): Map<String, String> = rows.associate { r ->
        check(r.size == 1 + LANGS.size) { "words of ${r.first()}" }
        r.first() to r[1 + LANGS.indexOf(lang)]
    }

    const val OWN = "Robin"
    const val SHOP = "Robin Bikes"

    fun weekday(day: LocalDate, lang: String, isShort: Boolean): String = day.dayOfWeek.getDisplayName(if (isShort) TextStyle.SHORT else TextStyle.FULL, Locale.forLanguageTag(lang))

    /** Many are alike: one name is the beginning of another one, or two differ in one letter. */
    private val friendNames = mapOf(
        "en" to "Dana,Dania Wolf,Mom,Alex,Alexa Reed,Jo,Joel Stone,Max,Ruby",
        "ar" to "دانا,دانية منصور,أمي,علي,علياء حداد,نور,نورا سالم,ريم,سامي",
        "ru" to "Ира,Ирина Котова,Мама,Юля,Юлиан Громов,Яна,Янис Лац,Макс,Вера",
        "de" to "Jan,Janina Kraus,Mama,Lena,Lenard Vogt,Tim,Timo Brandt,Finn,Ida",
        "pt" to "Bia,Bianca Melo,Mãe,Ana,Anabela Reis,Davi,David Lopes,Caio,Lia",
    )

    private val otherNames = mapOf(
        "en" to
            "Dr Hale,Mom work,Flat 3,Dan,Sara Lindt,Class 2c parents,Omar,Alex football,Vet,Lara Moss,Plumber,Chess club,Jody Ray,Band practice,Ski weekend,Milo," +
            "Street group,Noor,Night shift,Aunt May",
        "ar" to
            "د. هاني,أمي العمل,شقة 3,دان,سارة لطفي,أولياء أمور 2ج,عمر,علي كرة القدم,البيطري,لارا موسى,السباك,نادي الشطرنج,نوري رائد,تدريب الفرقة,رحلة الجمعة,ميلاد," +
            "مجموعة الحي,نوران,وردية الليل,خالتي مي",
        "ru" to
            "Доктор Ильин,Мама работа,Квартира 3,Ян,Сара Линд,Родители 2 «В»,Омар,Макс футбол,Ветклиника,Лара Мосс,Сантехник,Шахматный клуб,Юлиана Рэй,Репетиция,Лыжи в субботу," +
            "Милан,Наша улица,Нора,Ночная смена,Тётя Майя",
        "de" to
            "Dr. Hahn,Mama Arbeit,Wohnung 3,Jana,Sara Lindner,Eltern 2c,Omar,Tim Fußball,Tierarzt,Lara Moos,Klempner,Schachclub,Lenny Rau,Bandprobe,Skiwochenende,Milo," +
            "Nachbarschaft,Nora,Nachtschicht,Tante Maja",
        "pt" to
            "Dr. Hélio,Mãe trabalho,Apto 3,Dani,Sara Lima,Pais do 2º C,Omar,Ana academia,Veterinário,Lara Moura,Encanador,Clube de xadrez,Biel Reis,Ensaio da banda," +
            "Viagem de sábado,Milo,Vizinhos,Nora,Turno da noite,Tia Maia",
    )

    fun friends(lang: String) = friendNames.getValue(lang).split(",")

    fun others(lang: String) = otherNames.getValue(lang).split(",")

    /** Which of the [others] are groups. */
    val groups = setOf(2, 5, 11, 13, 14, 16, 18)

    val brands = listOf("Maple & Rye", "Blue Lantern", "Tin Whistle", "Otto's Shoes", "Velvet Plum")

    private val talk = mapOf(
        "en" to "hihi,ok,really?,🌧️,no idea,😂,in the train,at the gym,🥳,ten minutes,stop it,argh,🍕,so cute,talk later,same here,need a nap,absolutely",
        "ar" to "ههههه,تمام,حقًا؟,🌧️,لا أدري,😂,في القطار,في النادي,🥳,عشر دقائق,لا تمزح,يا إلهي,🍕,لطيف جدًا,نتكلم لاحقًا,وأنا أيضًا,أحتاج إلى قيلولة,بالتأكيد",
        "ru" to "хихи,ладно,правда?,🌧️,понятия не имею,😂,в поезде,в спортзале,🥳,десять минут,да ну,ой,🍕,как мило,потом поговорим,и я,хочу спать,точно",
        "de" to "hihi,okay,echt jetzt?,🌧️,keine Ahnung,😂,im Zug,beim Sport,🥳,zehn Minuten,hör auf,ach Mensch,🍕,wie süß,bis später,ich auch,brauche Schlaf,auf jeden Fall",
        "pt" to "hihi,beleza,sério?,🌧️,sei lá,😂,no trem,na academia,🥳,dez minutos,para com isso,poxa,🍕,que fofo,falamos depois,eu também,preciso dormir,com certeza",
    )

    /** What people write to each other. No word of it is ever the message of a job. */
    fun chatter(lang: String) = talk.getValue(lang).split(",")

    private val stories = mapOf(
        "en" to "So, the cake. I put it on the balcony to cool, went to answer the door, and when I came back there was a seagull standing in the middle of it, looking at me as if I was the " +
            "one who didn't belong there. We had ice cream instead and nobody complained. Shall I keep you a feather?",
        "ar" to "اسمع قصة الكعكة. وضعتها على الشرفة لتبرد وذهبت لأفتح الباب، وعندما عدت وجدت نورسًا في وسطها ينظر إليّ كأنني الغريب هنا. أكلنا المثلجات ولم يشتكِ أحد. هل أحتفظ لك بريشة؟",
        "ru" to "Слушай, про торт. Я поставила его остывать на балкон, пошла открыть дверь, а когда вернулась, посреди торта стояла чайка и смотрела на меня так, будто это я тут лишняя. " +
            "В итоге ели мороженое, и никто не жаловался. Оставить тебе пёрышко?",
        "de" to "Also, der Kuchen. Ich stelle ihn zum Abkühlen auf den Balkon, gehe an die Tür, und als ich zurückkomme, steht eine Möwe mittendrin und schaut mich an, als wäre ich hier " +
            "falsch. Es gab dann Eis, und niemand hat sich beschwert. Soll ich dir eine Feder aufheben?",
        "pt" to "Então, o bolo. Deixei na varanda para esfriar, fui atender a porta e, quando voltei, tinha uma gaivota bem no meio dele me olhando como se eu é que estivesse no lugar " +
            "errado. Acabamos tomando sorvete e ninguém reclamou. Guardo uma pena para você?",
    )

    /** One of those long messages some people write. */
    fun long(lang: String) = stories.getValue(lang)
}
