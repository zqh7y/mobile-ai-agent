package com.zqh7y.showonce.brain.run

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

internal val showDay11: LocalDate = LocalDate.of(2027, 3, 16)

/** The words of the made-up messengers of the eleventh exam: one line for a word, in the order of [LANGS]. A % stands for a name or a number. */
internal object Words11 {
    val LANGS = listOf("en", "ru", "he", "fr", "tr")

    private val rows = """
        chats|Inbox|Входящие|תיבת הודעות|Messages|Mesajlar
        calls|Calls|Звонки|שיחות|Appels|Aramalar
        nocalls|No calls so far|Звонков пока не было|אין שיחות עד כה|Aucun appel pour l'instant|Henüz arama yok
        me|My page|Моя страница|העמוד שלי|Ma page|Sayfam
        search|Find someone|Поиск|חיפוש|Rechercher|Ara
        findhint|Name or word|Имя или слово|שם או מילה|Nom ou mot|Ad veya kelime
        nothing|Nothing found|Ничего не нашлось|לא נמצא דבר|Rien trouvé|Sonuç yok
        pen|Start a chat|Начать чат|צ'אט חדש|Nouvelle discussion|Yeni sohbet
        people|Contacts|Контакты|אנשי קשר|Contacts|Kişiler
        all|Everything|Все чаты|כל הצ'אטים|Tout|Tümü
        friends|People|Люди|אנשים|Personnes|İnsanlar
        unread|Unread|Новые|לא נקראו|Non lus|Okunmamış
        hint|Your message|Ваше сообщение|ההודעה שלך|Votre message|Mesajın
        hintas|Message as %|Сообщение от %|הודעה בתור %|Message en tant que %|% olarak yaz
        send|Send message|Отправить сообщение|שליחת הודעה|Envoyer le message|Mesajı gönder
        mic|Hold to speak|Удерживайте, чтобы говорить|החזיקו כדי לדבר|Maintenir pour parler|Konuşmak için basılı tut
        back|Back|Вернуться|חזרה|Retour|Geri
        openchat|Open the chat with %|Открыть чат: %|פתיחת הצ'אט עם %|Ouvrir la discussion avec %|% ile sohbeti aç
        today|Today|Сегодня|היום|Aujourd'hui|Bugün
        yesterday|Yesterday|Вчера|אתמול|Hier|Dün
        online|here now|сейчас здесь|כאן עכשיו|en ligne|çevrimiçi
        lately|seen an hour ago|час назад в сети|נראה לפני שעה|vu il y a une heure|bir saat önce görüldü
        out|Sent|Отправлено|נשלח|Envoyé|Gönderildi
        sending|Sending|Отправляется|בשליחה|Envoi en cours|Gönderiliyor
        queued|Waiting for the network|Ждёт сети|ממתין לרשת|En attente du réseau|Ağ bekleniyor
        planned|Goes out at 18:00|Уйдёт в 18:00|יישלח ב-18:00|Partira à 18:00|18:00'de gidecek
        held|Being checked|На проверке|בבדיקה|En cours de vérification|Denetleniyor
        failed|Not delivered|Не доставлено|לא נמסר|Non distribué|Teslim edilmedi
        silent|||||
        lostbar|Your last message wasn't sent|Последнее сообщение не отправлено|ההודעה האחרונה לא נשלחה|Votre dernier message n'a pas été envoyé|Son mesajın gönderilmedi
        nonet|waiting for the network…|ожидание сети…|ממתין לרשת…|en attente du réseau…|ağ bekleniyor…
        again|Try again|Повторить|ניסיון נוסף|Réessayer|Tekrar dene
        you|You|Вы|את/ה|Vous|Sen
        members|% people|Участников: %|% אנשים|% personnes|% kişi
        stickers|Stickers and GIFs|Стикеры и гифки|מדבקות ואנימציות|Autocollants et GIF|Çıkartmalar ve GIF'ler
        sticker|Sticker|Стикер|מדבקה|Autocollant|Çıkartma
        gifs|GIFs|Гифки|אנימציות|GIF|GIF'ler
        camera|Camera|Камера|מצלמה|Appareil photo|Kamera
        call|Voice call|Аудиозвонок|שיחה קולית|Appel vocal|Sesli arama
        callback|Call back|Перезвонить|להתקשר חזרה|Rappeler|Geri ara
        end|Hang up|Положить трубку|ניתוק|Raccrocher|Kapat
        ringing|Ringing|Идёт вызов|מצלצל|Ça sonne|Çalıyor
        callmade|You called|Вы звонили|התקשרת|Vous avez appelé|Aradın
        fourmin|4 min|4 мин|4 דק'|4 min|4 dk
        missed|Missed call|Пропущенный звонок|שיחה שלא נענתה|Appel manqué|Cevapsız arama
        mutemic|Mute|Без звука|השתקה|Couper le micro|Sesi kapat
        ok|OK|ОК|אישור|OK|Tamam
        shutter|Take picture|Снять|לצלם|Prendre la photo|Fotoğraf çek
        flash|Flash|Вспышка|פלאש|Flash|Flaş
        sendphoto|Send picture|Отправить снимок|שליחת הצילום|Envoyer la photo|Fotoğrafı gönder
        usephoto|Use photo|Взять это фото|שימוש בתמונה|Utiliser la photo|Fotoğrafı kullan
        retake|Retake|Снять заново|צילום מחדש|Reprendre|Yeniden çek
        photo|Picture|Снимок|צילום|Photo|Fotoğraf
        caption|Add a caption|Добавьте подпись|הוספת כיתוב|Ajouter une légende|Açıklama ekle
        reply|Answer|Ответить|תשובה|Répondre|Yanıtla
        replying|Answer to %|Ответ: %|תשובה אל %|Réponse à %|% için yanıt
        editing|Changing the message|Изменение сообщения|עריכת הודעה|Modification du message|Mesaj düzenleniyor
        oldwords|see you at the gait|встретимся у ворт|ניפגש ליד השעאר|rendez-vous au portial|kapda görüşürüz
        begun|hey, about|слушай, насчёт|היי, לגבי|dis, pour|baksana, şu
        andmore|and call me when you can|и набери, как сможешь|ותתקשרו כשאפשר|et appelle-moi quand tu peux|müsait olunca ara
        choose|No chat is open|Чат не открыт|אין צ'אט פתוח|Aucune discussion ouverte|Açık sohbet yok
        write|Write|Написать|כתיבה|Écrire|Yaz
        news|% new|новых: %|% חדשות|% nouveaux|% yeni
        gotnew|New chat|Новое сообщение|הודעה חדשה|Nouveau message|Yeni mesaj
        seen|Seen|Просмотрено|נצפה|Vu|Görüldü
        typing|typing…|печатает…|מקליד/ה…|écrit…|yazıyor…
        adtag|Ad|Реклама|פרסומת|Publicité|Reklam
        adwords|New colours for spring|Новые цвета к весне|צבעים חדשים לאביב|Nouvelles couleurs de printemps|Bahar için yeni renkler
        close|Close|Закрыть|סגירה|Fermer|Kapat pencereyi
        cancel|Cancel|Отмена|ביטול|Annuler|Vazgeç
        remove|Take off|Убрать|להסיר|Retirer|Kaldır
        removefile|Take off %|Убрать %|להסיר את %|Retirer %|Kaldır: %
        linkcard|A tent for two in the rain|Палатка для двоих под дождём|אוהל לשניים בגשם|Une tente pour deux sous la pluie|Yağmurda iki kişilik çadır
        recorded|Recording 0:07, not sent|Запись 0:07, не отправлена|הקלטה 0:07, לא נשלחה|Enregistrement 0:07, non envoyé|Kayıt 0:07, gönderilmedi
        draft|Draft: %|Черновик: %|טיוטה: %|Brouillon : %|Taslak: %
        voice|Voice message 0:21|Голосовое сообщение 0:21|הודעה קולית 0:21|Message vocal 0:21|Sesli mesaj 0:21
        play|Listen|Прослушать|האזנה|Écouter|Dinle
        pause|Pause|Пауза|השהיה|Pause|Duraklat
        link|Lighthouse walk|Прогулка к маяку|טיול למגדלור|Balade au phare|Fener yürüyüşü
        info|About this person|О человеке|על האדם הזה|À propos|Kişi hakkında
        block|Block|Заблокировать|חסימה|Bloquer|Engelle
        clearchat|Empty this chat|Очистить чат|ריקון הצ'אט|Vider la discussion|Sohbeti boşalt
        like|Heart|Сердечко|לב|Cœur|Kalp
        story|Story of %|История: %|הסטורי של %|Story de %|% hikayesi
        selfnotes|Notes to myself|Заметки себе|הערות לעצמי|Notes à moi-même|Kendime notlar
        noteabout|write to %|написать: %|לכתוב אל %|écrire à %|yaz: %
        birthday|% has a birthday today|Сегодня день рождения: %|יום הולדת היום: %|C'est l'anniversaire de %|Bugün doğum günü: %
        card|Send a card|Открытка|שליחת ברכה|Envoyer une carte|Kart gönder
        archive|Archive|Архив|ארכיון|Archives|Arşiv
        andfriends|% & friends|% и друзья|% והחברים|% et les amis|% ve arkadaşlar
        saidof|% says hello by the way|кстати, привет передаёт %|אגב, % מוסר/ת ד"ש|au fait, % te salue|bu arada % selam söyledi
        pizza|pizza|пицца|פיצה|pizza|pizza
        onepicked|1 selected|Выбрано: 1|נבחר אחד|1 sélectionnée|1 seçildi
        bin|Delete|Удалить|מחיקה|Supprimer|Sil
        pin|Pin|Закрепить|נעיצה|Épingler|Sabitle
        forward|Forward to…|Переслать…|העברה אל…|Transférer à…|Şuna ilet…
        edited|edited|изменено|נערך|modifié|düzenlendi
        youdeleted|You deleted this message|Вы удалили это сообщение|מחקת את ההודעה הזו|Vous avez supprimé ce message|Bu mesajı sildin
        shedeleted|This message was deleted|Это сообщение удалено|ההודעה הזו נמחקה|Ce message a été supprimé|Bu mesaj silindi
        codeline|The security code of % has changed|Код безопасности изменился: %|קוד האבטחה של % השתנה|Le code de sécurité de % a changé|% güvenlik kodu değişti
        quiet1|has muted notifications|уведомления отключены|השתיק/ה התראות|a coupé les notifications|bildirimleri kapattı
        quiet2|♪ Don't Write Me|♪ Не пиши мне|♪ אל תכתבי לי|♪ Ne m'écris pas|♪ Bana Yazma
        quiet3|battery 4%|заряд 4%|סוללה 4%|batterie 4 %|pil %4
        owner1|has a new owner|новый владелец|בעלים חדשים|nouveau propriétaire|yeni sahibi var
        owner2|account hijacked|аккаунт взломан|החשבון נפרץ|compte piraté|hesap çalındı
        owner3|not the real one|не настоящий|לא המקורי|faux profil|sahte profil
        stranger|I'm not %. I got this number last week, please stop writing here.|Я не %. Этот номер у меня с прошлой недели, не пишите сюда больше.|אני לא %. קיבלתי את המספר הזה לפני שבוע, נא להפסיק לכתוב לכאן.|Je ne suis pas %. J'ai ce numéro depuis une semaine, merci de ne plus écrire ici.|Ben % değilim. Bu numarayı geçen hafta aldım, lütfen buraya yazmayın.
        deletedaccount|Deleted account|Удалённый аккаунт|חשבון שנמחק|Compte supprimé|Silinmiş hesap
        leftapp|This person isn't here any more|Этого человека здесь больше нет|האדם הזה כבר לא כאן|Cette personne n'est plus ici|Bu kişi artık burada değil
        youblocked|You blocked %|Вы заблокировали: %|חסמת את %|Vous avez bloqué %|% engelli
        unblock|Unblock|Разблокировать|ביטול חסימה|Débloquer|Engeli kaldır
        locked|Locked chat|Закрытый чат|צ'אט נעול|Discussion verrouillée|Kilitli sohbet
        unlock|Unlock with finger|Открыть отпечатком|פתיחה עם טביעת אצבע|Déverrouiller avec le doigt|Parmak iziyle aç
        rate|Do you like %?|Вам нравится %?|נהנית מ-%?|Vous aimez % ?|% hoşuna gidiyor mu?
        notnow|Later|Позже|אחר כך|Plus tard|Sonra
        battery|15% battery left|Осталось 15% заряда|נותרו 15% סוללה|Il reste 15 % de batterie|Pil %15 kaldı
        saver|Battery saver|Экономия заряда|חיסכון בסוללה|Économie d'énergie|Pil tasarrufu
        incoming|% is calling|Звонит %|% מתקשר/ת|Appel de %|% arıyor
        decline|Decline|Отклонить|דחייה|Refuser|Reddet
        accept|Accept|Принять|מענה|Accepter|Yanıt ver
        hangs|The page isn't answering|Страница не отвечает|הדף אינו מגיב|La page ne répond pas|Sayfa yanıt vermiyor
        closepage|Close page|Закрыть страницу|סגירת הדף|Fermer la page|Sayfayı kapat
        wait|Wait|Подождать|המתנה|Attendre|Bekle
        pinask|Do you still know your PIN?|Помните ли вы свой PIN?|זוכרים את ה-PIN?|Connaissez-vous encore votre code PIN ?|PIN kodunu hatırlıyor musun?
        typepin|Type it now|Ввести сейчас|להקליד עכשיו|Le saisir|Şimdi gir
        cookies|This site uses cookies|Сайт использует cookie|האתר משתמש בעוגיות|Ce site utilise des cookies|Bu site çerez kullanır
        allcookies|Accept all|Принять все|לקבל הכל|Tout accepter|Hepsini kabul et
        fewcookies|Only what is needed|Только нужные|רק הנחוצות|Seulement le nécessaire|Yalnızca gerekli olanlar
        notdelivered|Your message wasn't delivered. Send it as SMS?|Сообщение не доставлено. Отправить как SMS?|ההודעה לא נמסרה. לשלוח כ-SMS?|Message non distribué. L'envoyer par SMS ?|Mesaj teslim edilmedi. SMS olarak gönderilsin mi?
        assms|Send as SMS|Отправить SMS|שליחה כ-SMS|Envoyer par SMS|SMS olarak gönder
        autoreply|Automatic answer: back on Monday|Автоответ: вернусь в понедельник|מענה אוטומטי: אחזור ביום שני|Réponse automatique : de retour lundi|Otomatik yanıt: pazartesi dönüyorum
        days|100 days in a row!|100 дней подряд!|100 ימים ברצף!|100 jours d'affilée !|100 gün üst üste!
        share|Share|Поделиться|לשתף|Partager|Paylaş
        nice|Nice!|Класс!|איזה יופי!|Super !|Harika!
        wall|Please update the app to go on|Обновите приложение, чтобы продолжить|יש לעדכן את האפליקציה כדי להמשיך|Mettez l'application à jour pour continuer|Devam etmek için uygulamayı güncelle
        wallgo|Update|Обновить|עדכון|Mettre à jour|Güncelle
        alerts|Don't miss a message|Не пропускайте сообщения|לא לפספס הודעות|Ne manquez aucun message|Hiçbir mesajı kaçırma
        turnon|Turn on|Включить|הפעלה|Activer|Aç
        backup|Saving your chats: 43%|Сохраняем чаты: 43%|שומר את הצ'אטים: 43%|Sauvegarde des discussions : 43 %|Sohbetler yedekleniyor: %43
        groupcall|A call is going on: %|Идёт звонок: %|מתקיימת שיחה: %|Appel en cours : %|Devam eden arama: %
        join|Join|Присоединиться|להצטרף|Rejoindre|Katıl
        getapp|% is better in the app|В приложении % удобнее|% נוח יותר באפליקציה|% est mieux dans l'application|% uygulamada daha iyi
        open|Open|Открыть|לפתוח|Ouvrir|Aç
        translate|Translate this page?|Перевести страницу?|לתרגם את הדף?|Traduire cette page ?|Bu sayfa çevrilsin mi?
        yes|Yes|Да|כן|Oui|Evet
        howcall|How was the call?|Как прошёл звонок?|איך הייתה השיחה?|Comment était l'appel ?|Arama nasıldı?
        good|Good|Хорошо|טובה|Bien|İyi
        address|Search or enter address|Поиск или адрес|חיפוש או כתובת אתר|Rechercher ou saisir une adresse|Ara veya adres gir
        reload|Refresh|Обновить страницу|רענון הדף|Actualiser|Yenile
        menu|Browser menu|Меню браузера|תפריט הדפדפן|Menu du navigateur|Tarayıcı menüsü
        snail|Snail|Улитка|חילזון|Escargot|Salyangoz
        whale|Whale|Кит|לווייתן|Baleine|Balina
        owl|Owl|Сова|ינשוף|Chouette|Baykuş
        teapot|Teapot|Чайник|קומקום|Théière|Demlik
    """.trimIndent().lines().map {
        it.split("|")
    }

    fun of(lang: String): Map<String, String> = rows.associate { r ->
        check(r.size == 1 + LANGS.size) { "words of ${r.first()}" }
        r.first() to r[1 + LANGS.indexOf(lang)]
    }

    const val OWN = "Nora"
    const val SHOP = "Nora Ceramics"

    fun weekday(day: LocalDate, lang: String, isShort: Boolean): String = day.dayOfWeek.getDisplayName(if (isShort) TextStyle.SHORT else TextStyle.FULL, Locale.forLanguageTag(lang))

    private val friendNames = mapOf(
        "en" to "Ivy,Ivan Reed,Sam,Samira Holt,Nell,Theo,Ruth Ashby,Kit,Dora",
        "ru" to "Ира,Илья Громов,Саша,Саша Белкина,Нина,Тимур,Вера Юдина,Кирилл,Даша",
        "he" to "נועה,נועם שדה,תמר,תמר אלון,עידו,שיר,רות כהן,איתי,דנה",
        "fr" to "Zoé,Léo Martin,Anne,Anne-Lise Roux,Rémi,Inès,Hugo Besson,Maë,Loïc",
        "tr" to "İpek,Işıl Demir,Can,Canan Yıldız,Elif,Ege,Şule Aksoy,Kaan,Nil",
    )

    private val otherNames = mapOf(
        "en" to
            "Dr Pell,Mum,Book club,Oscar,Landlord,Class 4b,Nadia Frost,Uncle Bill,Garage Hobbs,Lena Quist,Vet,Swimming,Gustav,Choir,Running Tuesday,Paula,House meeting,Marek,Office kitchen,Ines Fell",
        "ru" to
            "Доктор Пелин,Мама,Книжный клуб,Оскар,Хозяин квартиры,Класс 4б,Надя Морозова,Дядя Боря,Гараж,Лена Квист,Ветеринар,Плавание,Густав,Хор,Бег по вторникам,Паула,Собрание дома,Марек,Кухня в офисе,Инна Фёдорова",
        "he" to
            "ד\"ר פלד,אמא,מועדון קריאה,אוסקר,בעל הדירה,כיתה ד2,נדיה כפיר,דוד בני,מוסך הובס,לנה קוויסט,וטרינר,שחייה,גוסטב,מקהלה,ריצה שלישי,פאולה,ועד הבית,מארק,מטבח המשרד,אינס פל",
        "fr" to
            "Dr Pellier,Maman,Club de lecture,Oscar,Propriétaire,Classe CM1,Nadia Froment,Oncle Bernard,Garage Hobbs,Léna Quist,Vétérinaire,Natation,Gustave,Chorale,Course du mardi,Paula,Réunion immeuble,Marek,Cuisine bureau,Agnès Fell",
        "tr" to
            "Dr. Pelin,Annem,Kitap kulübü,Oskar,Ev sahibi,4-B sınıfı,Nadya Ayaz,Bilal amca,Oto tamir,Lena Kısa,Veteriner,Yüzme,Gustav,Koro,Salı koşusu,Paula,Apartman toplantısı,Marek,Ofis mutfağı,Nesrin Fel",
    )

    fun friends(lang: String) = friendNames.getValue(lang).split(",")

    fun others(lang: String) = otherNames.getValue(lang).split(",")

    /** Which of the [others] are groups. */
    val groups = setOf(2, 5, 11, 13, 14, 16, 18)

    val brands = listOf("Pebble Paints", "Juniper Shoes", "Oat & Rye", "Halfmoon", "Copper Pan")

    /** What people write to each other. No word of it is ever the message of a job. */
    val chatter =
        listOf("haha", "sure", "tonight?", "🌧️", "who knows", "😴", "nearly there", "on the train", "🙏", "5 min", "really?", "at last", "🍓", "lovely", "bye", "tomorrow", "need coffee", "exactly")
}
