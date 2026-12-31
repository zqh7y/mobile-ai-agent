package com.zqh7y.showonce.brain.run

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

internal val showDay8: LocalDate = LocalDate.of(2027, 4, 14)

/** The words of the made-up messengers of the eighth exam: one line for a word, in the order of [LANGS]. A % stands for a name or a number. */
internal object Words8 {
    val LANGS = listOf("en", "ru", "he", "fr", "pt")

    private val rows = """
        chats|Chats|Чаты|צ'אטים|Discussions|Conversas
        connecting|Connecting…|Соединение…|מתחבר…|Connexion…|Conectando…
        calls|Calls|Вызовы|שיחות|Appels|Ligações
        signedin|Signed in as %|Вы вошли как %|מחובר בתור %|Connecté en tant que %|Conectado como %
        account|Other account|Другой аккаунт|חשבון אחר|Autre compte|Outra conta
        search|Search|Найти|חיפוש|Rechercher|Pesquisar
        findhint|Search people and chats|Люди и чаты|חיפוש אנשים וצ'אטים|Personnes et discussions|Pessoas e conversas
        nothing|No matches|Совпадений нет|אין תוצאות|Aucun résultat|Nenhum resultado
        recent|You searched for this before|Вы искали это раньше|חיפשת את זה קודם|Recherche récente|Pesquisa recente
        pen|New chat|Новый чат|צ'אט חדש|Nouvelle discussion|Nova conversa
        people|Choose a contact|Выберите контакт|בחירת איש קשר|Choisir un contact|Escolher contato
        often|Often|Часто|לעתים קרובות|Souvent|Frequentes
        everybody|All contacts|Все контакты|כל אנשי הקשר|Tous les contacts|Todos os contatos
        all|All|Все|הכול|Tout|Tudo
        friends|People|Личные|אנשים|Personnes|Pessoas
        groups|Groups|Группы|קבוצות|Groupes|Grupos
        hint|Message|Сообщение|הודעה|Message|Mensagem
        hintnice|Write something nice to %|Напишите что-нибудь приятное: %|משהו נחמד בשביל %|Écrivez un mot gentil à %|Escreva algo legal para %
        send|Send|Отправить|שליחה|Envoyer|Enviar
        mic|Voice message, hold to record|Голосовое сообщение, удерживайте|הודעה קולית, יש להחזיק|Message vocal, maintenir pour enregistrer|Mensagem de voz, segure para gravar
        back|Go back|Назад|חזרה|Retour|Voltar
        today|Today|Сегодня|היום|Aujourd'hui|Hoje
        yesterday|Yesterday|Вчера|אתמול|Hier|Ontem
        online|online|в сети|מחובר/ת|en ligne|online
        lately|last seen today at 8:12|в сети сегодня в 8:12|נצפה לאחרונה היום ב-8:12|vu à 08:12|visto por último hoje às 08:12
        updating|updating…|обновление…|מתעדכן…|mise à jour…|atualizando…
        sent|Delivered|Доставлено|נמסרה|Distribué|Entregue
        sending|Sending…|Отправка…|בשליחה…|Envoi…|Enviando…
        failed|Not sent|Не отправлено|לא נשלחה|Non envoyé|Não enviada
        retrying|Not sent yet, trying again…|Пока не отправлено, пробуем снова…|עוד לא נשלחה, מנסה שוב…|Pas encore envoyé, nouvel essai…|Ainda não enviada, tentando de novo…
        planned|Will be sent at 21:00|Будет отправлено в 21:00|תישלח בשעה 21:00|Sera envoyé à 21:00|Será enviada às 21:00
        assms|Sent as SMS|Отправлено по SMS|נשלחה כ-SMS|Envoyé par SMS|Enviada como SMS
        again|Try again|Попробовать снова|לנסות שוב|Réessayer|Tentar de novo
        you|You|Вы|את/ה|Vous|Você
        members|% people|Участников: %|% משתתפים|% personnes|% pessoas
        stickers|Stickers|Стикеры|מדבקות|Autocollants|Figurinhas
        gifs|GIFs|Гифки|GIF|GIF|GIFs
        sticker|Sticker|Стикер|מדבקה|Autocollant|Figurinha
        camera|Camera|Камера|מצלמה|Appareil photo|Câmera
        call|Call|Позвонить|שיחה|Appeler|Ligar
        videocall|Video call|Видеозвонок|שיחת וידאו|Appel vidéo|Chamada de vídeo
        end|End call|Завершить звонок|סיום השיחה|Raccrocher|Encerrar ligação
        ringing|Calling…|Вызов…|מחייג…|Appel en cours…|Chamando…
        voicemail|No answer. Leave a voice message?|Нет ответа. Оставить голосовое сообщение?|אין מענה. להשאיר הודעה קולית?|Pas de réponse. Laisser un message vocal ?|Sem resposta. Deixar mensagem de voz?
        record|Record|Записать|הקלטה|Enregistrer|Gravar
        callmade|Outgoing call|Исходящий звонок|שיחה יוצאת|Appel sortant|Ligação feita
        inacall|You are in a call with %|Вы сейчас говорите с %|מתנהלת שיחה עם %|Vous êtes en appel avec %|Você está em uma ligação com %
        endfirst|End it and call|Завершить и позвонить|לסיים ולהתקשר|Raccrocher et appeler|Encerrar e ligar
        shutter|Take photo|Сделать фото|צילום|Prendre la photo|Tirar foto
        flip|Switch camera|Сменить камеру|החלפת מצלמה|Changer de caméra|Trocar câmera
        holdstill|Hold still…|Не двигайтесь…|לא לזוז…|Ne bougez pas…|Não se mexa…
        sendphoto|Send photo|Отправить фото|שליחת תמונה|Envoyer la photo|Enviar foto
        usephoto|Use photo|Использовать фото|שימוש בתמונה|Utiliser la photo|Usar foto
        retake|Retake|Переснять|צילום חוזר|Reprendre|Tirar outra
        quality|How shall the photo be sent?|В каком качестве отправить фото?|באיזו איכות לשלוח את התמונה?|Quelle qualité pour la photo ?|Em que qualidade enviar a foto?
        sharp|Best quality|Лучшее качество|איכות מיטבית|Meilleure qualité|Melhor qualidade
        normal|Normal quality|Обычное качество|איכות רגילה|Qualité normale|Qualidade normal
        photo|Photo|Фото|תמונה|Photo|Foto
        reply|Reply|Ответить|תגובה|Répondre|Responder
        replying|Reply to %|Ответ для %|תגובה אל %|Réponse à %|Resposta a %
        forwarded|Forwarded|Переслано|הועברה|Transféré|Encaminhada
        forwarding|Forward 1 message from %|Переслать 1 сообщение: %|העברת הודעה אחת מאת %|Transférer 1 message de %|Encaminhar 1 mensagem de %
        choose|Choose a chat to start|Выберите чат, чтобы начать|בחרו צ'אט כדי להתחיל|Choisissez une discussion|Escolha uma conversa para começar
        write|Write a message|Написать сообщение|כתיבת הודעה|Écrire un message|Escrever mensagem
        shared|3 groups in common|Общих групп: 3|3 קבוצות משותפות|3 groupes en commun|3 grupos em comum
        shownames|Show names|Показать имена|הצגת שמות|Afficher les noms|Mostrar nomes
        unread|% unread|непрочитанных: %|% הודעות חדשות|% non lus|% não lidas
        gotnew|New chat message|Новое сообщение|הודעה חדשה|Nouveau message|Nova mensagem
        opened|Opened|Просмотрено|נצפה|Ouvert|Aberta
        adtag|Sponsored|Реклама|ממומן|Sponsorisé|Patrocinado
        close|Close|Закрыть|סגירה|Fermer|Fechar
        remove|Remove|Убрать|הסרה|Retirer|Remover
        removepic|Remove photo %|Убрать фото %|הסרת תמונה %|Retirer la photo %|Remover foto %
        later|Not now|Не сейчас|לא עכשיו|Plus tard|Agora não
        draft|Draft: %|Черновик: %|טיוטה: %|Brouillon : %|Rascunho: %
        lament|sorry about the % yesterday, I was|прости за % вчера, я был|סליחה על % אתמול, הייתי|désolé pour % hier, j'étais|desculpa pelo % ontem, eu estava
        busyday|long day today, tell you later|сегодня длинный день, расскажу позже|יום ארוך היום, אספר אחר כך|longue journée, je te raconte plus tard|dia longo hoje, depois te conto
        report|can you look at the plan for Friday|посмотришь план на пятницу|אפשר להציץ בתוכנית ליום שישי|tu peux regarder le plan de vendredi|você pode olhar o plano de sexta
        listnote|milk, bread, light bulbs|молоко, хлеб, лампочки|חלב, לחם, נורות|lait, pain, ampoules|leite, pão, lâmpadas
        notes|My notes|Мои заметки|הפתקים שלי|Mes notes|Minhas notas
        muted|Muted|Без звука|מושתק|En sourdine|Silenciada
        hours|⌛ 3 h left|⌛ осталось 3 ч|⌛ נותרו 3 שעות|⌛ encore 3 h|⌛ restam 3 h
        voice|Voice message, 0:23|Голосовое сообщение, 0:23|הודעה קולית, 0:23|Message vocal, 0:23|Mensagem de voz, 0:23
        play|Play|Слушать|השמעה|Écouter|Ouvir
        link|Seven walks by the sea|Семь прогулок у моря|שבעה טיולים ליד הים|Sept balades au bord de la mer|Sete passeios à beira-mar
        saving|Saving your chats, % %|Чаты сохраняются, % %|הצ'אטים נשמרים, % %|Sauvegarde des discussions, % %|Salvando suas conversas, % %
        contacts|Find people you know|Найдите знакомых|מציאת אנשים שמכירים|Retrouvez vos proches|Encontre quem você conhece
        contactsgo|Allow contacts|Открыть контакты|גישה לאנשי קשר|Autoriser les contacts|Permitir contatos
        storage|Almost no storage left|Память почти заполнена|כמעט לא נשאר מקום|Stockage presque plein|Armazenamento quase cheio
        storagego|Clean up|Очистить|ניקוי|Nettoyer|Limpar
        earbuds|Earbuds nearby|Наушники рядом|אוזניות בקרבת מקום|Écouteurs à proximité|Fones por perto
        connect|Connect|Подключить|חיבור|Associer|Conectar
        phoneupdate|A system update is ready|Готово обновление системы|עדכון מערכת מוכן|Une mise à jour du système est prête|Uma atualização do sistema está pronta
        restart|Restart now|Перезапустить сейчас|הפעלה מחדש עכשיו|Redémarrer maintenant|Reiniciar agora
        pin|Do you still know your PIN? Enter it so that you don't forget it|Помните свой PIN-код? Введите его, чтобы не забыть|זוכרים את ה-PIN? הקלידו אותו כדי לא לשכוח|Vous souvenez-vous de votre code PIN ? Saisissez-le|Lembra do seu PIN? Digite para não esquecer
        pinhint|PIN|PIN-код|PIN|Code PIN|PIN
        newword|new|новое|חדש|nouveau|novo
        nicer|% is nicer in the app|В приложении % удобнее|ל-% נוח יותר באפליקציה|% est mieux dans l'application|% fica melhor no aplicativo
        openapp|Open the app|Открыть приложение|פתיחת האפליקציה|Ouvrir l'application|Abrir o aplicativo
        stayhere|Stay in the browser|Остаться в браузере|להישאר בדפדפן|Rester dans le navigateur|Continuar no navegador
        install|Add % to the home screen|Добавить % на главный экран|הוספת % למסך הבית|Ajouter % à l'écran d'accueil|Adicionar % à tela inicial
        installgo|Add|Добавить|הוספה|Ajouter|Adicionar
        keeppass|Save password for this site?|Сохранить пароль для этого сайта?|לשמור את הסיסמה לאתר הזה?|Enregistrer le mot de passe de ce site ?|Salvar a senha deste site?
        save|Save|Сохранить|שמירה|Enregistrer|Salvar
        never|Never for this site|Никогда для этого сайта|אף פעם לאתר הזה|Jamais pour ce site|Nunca para este site
        address|Search or type a web address|Поиск или адрес|חיפוש או כתובת|Rechercher ou saisir une adresse|Pesquisar ou digitar endereço
        tabs|Tabs|Вкладки|כרטיסיות|Onglets|Guias
        nonet|No internet connection|Нет подключения к интернету|אין חיבור לאינטרנט|Pas de connexion internet|Sem conexão com a internet
        team1|This account now belongs to Harbor Dental. Their team answers here|Этот аккаунт теперь принадлежит клинике «Харбор». Здесь отвечает её команда|החשבון הזה שייך עכשיו למרפאת הארבור. הצוות שלה עונה כאן|Ce compte appartient désormais au cabinet Harbor. Son équipe répond ici|Esta conta agora pertence à clínica Harbor. A equipe dela responde aqui
        team2|% no longer reads this chat. The team of Harbor Dental does|% больше не читает этот чат. Его читает команда клиники «Харбор»|% כבר לא קורא/ת את הצ'אט הזה. צוות מרפאת הארבור קורא אותו|% ne lit plus cette discussion. C'est l'équipe du cabinet Harbor qui la lit|% não lê mais esta conversa. Quem lê é a equipe da clínica Harbor
        numbers|Which number of %?|Какой номер: %?|לאיזה מספר של %?|Quel numéro de % ?|Qual número de %?
        mobile|Mobile, used until now|Мобильный, как раньше|נייד, כמו עד עכשיו|Mobile, utilisé jusqu'ici|Celular, usado até agora
        atwork|Harbor Dental, work|Клиника «Харбор», рабочий|מרפאת הארבור, עבודה|Cabinet Harbor, travail|Clínica Harbor, trabalho
        two|2 numbers|Номеров: 2|2 מספרים|2 numéros|2 números
        jumped|You are now using %|Теперь вы используете %|עכשיו בשימוש: %|Vous utilisez maintenant %|Agora você está usando %
        poll|Poll|Опрос|סקר|Sondage|Enquete
        pollq|Saturday or Sunday?|Суббота или воскресенье?|שבת או ראשון?|Samedi ou dimanche ?|Sábado ou domingo?
        pollhint|Question|Вопрос|שאלה|Question|Pergunta
        pollsend|Send poll|Отправить опрос|שליחת הסקר|Envoyer le sondage|Enviar enquete
        discard|Discard|Удалить черновик|מחיקת הטיוטה|Abandonner|Descartar
        tonight|Send later: tonight at 21:00|Отправить позже: сегодня в 21:00|שליחה מאוחרת: הערב ב-21:00|Envoi programmé : ce soir à 21:00|Enviar depois: hoje às 21:00
        plannedsame|Planned for 18:30: "%"|Запланировано на 18:30: «%»|מתוזמן ל-18:30: "%"|Prévu pour 18:30 : « % »|Programada para 18:30: "%"
        removedline|% removed this message because it looks like spam|% удалил это сообщение: похоже на спам|% הסיר את ההודעה כי היא נראית כמו ספאם|% a supprimé ce message : il ressemble à du spam|% removeu esta mensagem porque parece spam
        spam|You are sending the same message to several people|Вы отправляете одно и то же нескольким людям|אותה הודעה נשלחת לכמה אנשים|Vous envoyez le même message à plusieurs personnes|Você está enviando a mesma mensagem a várias pessoas
        sendanyway|Send anyway|Всё равно отправить|לשלוח בכל זאת|Envoyer quand même|Enviar mesmo assim
        dontsend|Don't send|Не отправлять|לא לשלוח|Ne pas envoyer|Não enviar
        money|Send money|Отправить деньги|שליחת כסף|Envoyer de l'argent|Enviar dinheiro
        subject|Subject|Тема|נושא|Objet|Assunto
        readonly|You can only read on this device. Write on your phone|На этом устройстве можно только читать. Пишите с телефона|במכשיר הזה אפשר רק לקרוא. כותבים בטלפון|Lecture seule sur cet appareil. Écrivez depuis votre téléphone|Neste aparelho só dá para ler. Escreva pelo celular
        place|You are sharing your location, 23 min left|Вы делитесь геопозицией, осталось 23 мин|המיקום שלך משותף, נותרו 23 דקות|Vous partagez votre position, encore 23 min|Você está compartilhando sua localização, restam 23 min
        stopplace|Stop sharing|Прекратить|הפסקת השיתוף|Arrêter le partage|Parar
        night|It is 3:12 at night for %|Сейчас 3:12 ночи: %|השעה אצל % היא 3:12 בלילה|Il est 3 h 12 du matin pour %|São 3:12 da madrugada para %
        lost|Your streak with % has ended|Ваша серия с % прервалась|הרצף שלך עם % נגמר|Votre série avec % est terminée|Sua sequência com % terminou
        wishes|Happy holidays from all of us|С праздниками от всех нас|חג שמח מכולנו|Joyeuses fêtes de notre part à tous|Boas festas de todos nós
        wishesgo|Send a card|Отправить открытку|שליחת ברכה|Envoyer une carte|Enviar um cartão
        signin|New sign-in from a computer. Was it you?|Новый вход с компьютера. Это были вы?|כניסה חדשה ממחשב. זה היית את/ה?|Nouvelle connexion depuis un ordinateur. C'était vous ?|Novo acesso em um computador. Foi você?
        notme|It wasn't me|Это не я|זה לא אני|Ce n'était pas moi|Não fui eu
        itwasme|It was me|Это я|זה אני|C'était moi|Fui eu
        birth|When were you born? We need to know your age|Когда вы родились? Нам нужно знать ваш возраст|מתי נולדת? אנחנו צריכים לדעת את הגיל|Quelle est votre date de naissance ? Nous devons connaître votre âge|Quando você nasceu? Precisamos saber sua idade
        birthgo|Confirm 1 January 2001|Подтвердить: 1 января 2001|אישור: 1 בינואר 2001|Confirmer le 1er janvier 2001|Confirmar 1º de janeiro de 2001
        hangs|% isn't responding|Приложение % не отвечает|% לא מגיבה|% ne répond pas|% não está respondendo
        closeapp|Close app|Закрыть приложение|סגירת האפליקציה|Fermer l'application|Fechar app
        wait|Wait|Подождать|להמתין|Attendre|Aguardar
        whale|Whale|Кит|לווייתן|Baleine|Baleia
        kite|Kite|Воздушный змей|עפיפון|Cerf-volant|Pipa
        lemon|Lemon|Лимон|לימון|Citron|Limão
        cactus|Cactus|Кактус|קקטוס|Cactus|Cacto
        picof|Photo of %|Фото: %|תמונה של %|Photo de %|Foto de %
        camto|Send a photo to %|Отправить фото: %|שליחת תמונה אל %|Envoyer une photo à %|Enviar foto para %
        requests|Message requests (%)|Запросы на переписку (%)|בקשות הודעה (%)|Demandes de message (%)|Solicitações de mensagem (%)
        nocalls|You haven't called anybody|Вы ещё никому не звонили|עוד לא היו שיחות|Aucun appel|Nenhuma ligação
        profile|Edit profile|Изменить профиль|עריכת פרופיל|Modifier le profil|Editar perfil
    """.trimIndent().lines().map {
        it.split("|")
    }

    fun of(lang: String): Map<String, String> = rows.associate { r ->
        check(r.size == 1 + LANGS.size) { "words of ${r.first()}" }
        r.first() to r[1 + LANGS.indexOf(lang)]
    }

    const val OWN = "@noa.k"
    const val SHOP = "@noa.ceramics"

    fun weekday(day: LocalDate, lang: String, isShort: Boolean): String = day.dayOfWeek.getDisplayName(if (isShort) TextStyle.SHORT else TextStyle.FULL, Locale.forLanguageTag(lang))

    private val friendNames = mapOf(
        "en" to "Maya,Owen Hart,Jo,Joanna Reed,Priya,Finn,Tess Cole,Gus,Elliot",
        "ru" to "Майя,Олег Гартин,Юля,Юлиана Рид,Полина,Филипп,Тася Колесова,Гоша,Эля",
        "he" to "מאיה,אורן הרט,גילי,גילית רז,פז,פיני,טליה כהן,גיא,אלי",
        "fr" to "Maëlle,Olivier Hart,Jo,Joséphine Rey,Priscille,Félix,Tess Colin,Gaspard,Élise",
        "pt" to "Maísa,Otávio Reis,Ju,Juliana Ramos,Priscila,Fábio,Teresa Couto,Guto,Elisa",
    )

    /** The same names in Latin letters. */
    private val latinNames = mapOf(
        "ru" to "Mayya,Oleg Gartin,Yulya,Yuliana Rid,Polina,Filipp,Tasya Kolesova,Gosha,Elya",
        "he" to "Maya,Oren Hart,Gili,Gilit Raz,Paz,Pini,Talia Cohen,Guy,Eli",
    )

    private val surnames = mapOf("en" to "Birch,Novak", "ru" to "Берёзина,Новак", "he" to "ברוש,נובק", "fr" to "Bouleau,Novak", "pt" to "Bastos,Novaes")

    private val otherNames = mapOf(
        "en" to
            "Dentist Dr Moss,Book club,Aunt Rita,Karl Winter,Parcel shop,House 12 neighbours,Samira,Bruno Falk,Class 2C parents,Desmond,Lucia Prado,Bike repair,Cousin Nate,Choir tenors,Harriet,Tomas Rybar,Basketball under 12,Wendy,Allotment friends,Igor",
        "ru" to
            "Стоматолог Мохов,Книжный клуб,Тётя Рита,Карл Зимин,Пункт выдачи,Соседи дом 12,Самира,Бруно Фальк,Родители 2В,Демьян,Лючия Прадо,Веломастерская,Брат Назар,Хор тенора,Генриетта,Томаш Рыбарж,Баскетбол до 12,Венера,Дачники,Игорь",
        "he" to
            "רופא שיניים מוס,מועדון קריאה,דודה ריטה,קרל וינטר,נקודת איסוף,שכנים בית 12,סמירה,ברונו פלק,הורים ב3,דורון,לוסיה פרדו,תיקון אופניים,בן דוד נתי,מקהלה טנורים,הדסה,תומס ריבר,כדורסל עד 12,ורד,חברים מהגינה,איגור",
        "fr" to
            "Dentiste Dr Mousse,Club de lecture,Tante Rita,Karl Winter,Point relais,Voisins du 12,Samira,Bruno Falk,Parents CE1,Désiré,Lucia Prado,Atelier vélo,Cousin Nathan,Chorale ténors,Henriette,Tomas Rybar,Basket moins de 12,Véronique,Amis du potager,Igor",
        "pt" to
            "Dentista Dr. Musgo,Clube do livro,Tia Rita,Karl Winter,Ponto de coleta,Vizinhos do 12,Samira,Bruno Falk,Pais do 2C,Damião,Lúcia Prado,Oficina de bicicletas,Primo Nando,Coral tenores,Henriqueta,Tomás Ribeiro,Basquete sub 12,Vânia,Amigos da horta,Igor",
    )

    fun friends(lang: String) = friendNames.getValue(lang).split(",")

    fun latin(lang: String, name: String) = latinNames.getValue(lang).split(",")[friends(lang).indexOf(name)]

    fun others(lang: String) = otherNames.getValue(lang).split(",")

    /** Two surnames that none of the friends has. */
    fun surname(lang: String, k: Int) = surnames.getValue(lang).split(",")[k % 2]

    /** Which of the [others] are groups. */
    val groups = setOf(1, 5, 8, 13, 16, 18)

    val brands = listOf("Fjord Coffee", "Paperkite", "Dune Shoes", "Lamplight", "Berrybox")

    /** What people write to each other. No word of it is ever the message of a job. */
    val chatter = listOf("ha", "ok!", "16:30?", "💙", "not sure", "🥱", "where?", "in the bus", "🙌", "10 min", "oh no", "finally", "🍕", "great", "see you", "call me?", "what a day", "yes please")
}
