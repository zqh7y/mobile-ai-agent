package com.zqh7y.showonce.brain.run

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

internal val showDay9: LocalDate = LocalDate.of(2027, 5, 18)

/** The words of the made-up messengers of the ninth exam: one line for a word, in the order of [LANGS]. A % stands for a name or a number. */
internal object Words9 {
    val LANGS = listOf("en", "ru", "he", "de", "tr")

    private val rows = """
        chats|Messages|Сообщения|הודעות|Nachrichten|Mesajlar
        messages|In messages|В сообщениях|בתוך הודעות|In Nachrichten|Mesajlarda
        calls|Recent calls|Недавние звонки|שיחות אחרונות|Letzte Anrufe|Son aramalar
        nocalls|No calls yet|Звонков пока нет|אין שיחות עדיין|Noch keine Anrufe|Henüz arama yok
        me|My profile|Мой профиль|הפרופיל שלי|Mein Profil|Profilim
        search|Find|Поиск|חיפוש|Suchen|Ara
        findhint|Name or word|Имя или слово|שם או מילה|Name oder Wort|İsim veya kelime
        nothing|Nothing found|Ничего не найдено|לא נמצא דבר|Nichts gefunden|Sonuç yok
        pen|Write to someone|Написать кому-нибудь|כתיבה למישהו|Jemandem schreiben|Birine yaz
        people|Who to?|Кому?|למי?|An wen?|Kime?
        invite|Not here yet. Invite by SMS|Ещё не здесь. Пригласить по SMS|עוד לא כאן. הזמנה ב-SMS|Noch nicht hier. Per SMS einladen|Henüz burada değil. SMS ile davet et
        all|Everything|Всё|הכול|Alles|Tümü
        friends|People|Люди|אנשים|Personen|Kişiler
        groups|Groups|Группы|קבוצות|Gruppen|Gruplar
        hint|Your message|Ваше сообщение|ההודעה שלך|Deine Nachricht|Mesajınız
        hintas|Message as %|Сообщение от %|הודעה בתור %|Nachricht als %|% olarak mesaj yaz
        send|Send message|Отправить сообщение|שליחת הודעה|Nachricht senden|Mesajı gönder
        sendother|Off it goes|Поехали|יוצא לדרך|Ab damit|Yolla gitsin
        sendall|Send to all chats|Отправить во все чаты|שליחה לכל הצ'אטים|An alle Chats senden|Tüm sohbetlere gönder
        mic|Hold to talk|Удерживайте, чтобы говорить|להחזיק כדי לדבר|Zum Sprechen halten|Konuşmak için basılı tut
        back|Back|Назад|חזרה|Zurück|Geri
        today|Today|Сегодня|היום|Heute|Bugün
        yesterday|Yesterday|Вчера|אתמול|Gestern|Dün
        online|here now|сейчас здесь|כאן עכשיו|gerade hier|şu an burada
        lately|here an hour ago|был(а) час назад|כאן לפני שעה|vor einer Stunde hier|bir saat önce buradaydı
        out|Sent|Отправлено|נשלח|Gesendet|Gönderildi
        sending|Sending|Отправляется|בשליחה|Wird gesendet|Gönderiliyor
        waiting|Waiting for network|Ожидание сети|ממתין לרשת|Wartet auf Netz|Ağ bekleniyor
        failed|Not sent|Не отправлено|לא נשלח|Nicht gesendet|Gönderilmedi
        onetick|Not delivered|Не доставлено|לא נמסר|Nicht zugestellt|Teslim edilmedi
        again|Try again|Повторить|ניסיון נוסף|Nochmal versuchen|Tekrar dene
        you|You|Вы|את/ה|Du|Sen
        members|% members|Участников: %|% חברים|% Mitglieder|% üye
        stickers|Stickers|Стикеры|מדבקות|Sticker|Çıkartmalar
        sticker|Sticker|Стикер|מדבקה|Sticker|Çıkartma
        trayused|Used lately|Недавние|בשימוש לאחרונה|Zuletzt benutzt|Son kullanılanlar
        camera|Camera|Камера|מצלמה|Kamera|Kamera
        call|Voice call|Аудиозвонок|שיחה קולית|Sprachanruf|Sesli arama
        end|Hang up|Положить трубку|ניתוק|Auflegen|Kapat
        ringing|Ringing|Идёт вызов|מצלצל|Klingelt|Çalıyor
        busy|Line is busy|Линия занята|הקו תפוס|Besetzt|Hat meşgul
        wasbusy|Call, line was busy|Звонок, линия была занята|שיחה, הקו היה תפוס|Anruf, besetzt|Arama, hat meşguldü
        callmade|You called|Вы звонили|התקשרת|Du hast angerufen|Aradınız
        mutemic|Mute|Выключить микрофон|השתקה|Stumm|Sessiz
        nocallshere|Calls don't work in this network|В этой сети звонки не работают|שיחות לא עובדות ברשת הזו|Anrufe gehen in diesem Netz nicht|Bu ağda arama yapılamıyor
        ok|OK|ОК|אישור|OK|Tamam
        shutter|Take picture|Снять|לצלם|Auslösen|Çek
        flash|Flash|Вспышка|פלאש|Blitz|Flaş
        sendphoto|Send picture|Отправить снимок|שליחת התמונה|Bild senden|Resmi gönder
        usephoto|Use picture|Использовать снимок|שימוש בתמונה|Bild verwenden|Resmi kullan
        retake|Once more|Ещё раз|שוב|Noch einmal|Bir daha
        photo|Picture|Снимок|תמונה|Bild|Resim
        caption|Add some words|Добавьте подпись|להוסיף כמה מילים|Ein paar Worte dazu|Birkaç kelime ekle
        tostory|To my story|В мою историю|לסטורי שלי|In meine Story|Hikâyeme
        maytake|Allow % to take pictures and record video?|Разрешить приложению % снимать фото и видео?|לאפשר ל-% לצלם תמונות וסרטונים?|Darf % Bilder und Videos aufnehmen?|% fotoğraf ve video çekebilsin mi?
        whileusing|While using the app|При использовании приложения|בזמן השימוש באפליקציה|Bei Nutzung der App|Uygulamayı kullanırken
        dontallow|Don't allow|Запретить|לא לאפשר|Nicht zulassen|İzin verme
        onlyonce|Only this time|Только в этот раз|רק הפעם|Nur dieses Mal|Yalnızca bu sefer
        reply|Answer|Ответить|תשובה|Antworten|Yanıtla
        markread|Mark as read|Прочитано|סימון כנקרא|Gelesen|Okundu say
        replying|Answer to %|Ответ на сообщение: %|תשובה אל %|Antwort an %|% için yanıt
        editing|Edit message|Изменение сообщения|עריכת הודעה|Nachricht bearbeiten|Mesajı düzenle
        edited|edited|изменено|נערך|bearbeitet|düzenlendi
        choose|Nothing open yet|Пока ничего не открыто|עוד לא נפתח דבר|Noch nichts geöffnet|Henüz bir şey açık değil
        write|Write|Написать|לכתוב|Schreiben|Yaz
        news|% new|новых: %|% חדשות|% neu|% yeni
        gotnew|New for you|Новое для вас|חדש בשבילך|Neu für dich|Sana yeni
        seen|Seen|Просмотрено|נצפה|Gesehen|Görüldü
        adtag|Ad|Реклама|מודעה|Anzeige|Reklam
        adwords|This week only|Только на этой неделе|רק השבוע|Nur diese Woche|Yalnızca bu hafta
        close|Close|Закрыть|סגירה|Schließen|Kapat
        cancel|Cancel|Отмена|ביטול|Abbrechen|Vazgeç
        remove|Take off|Убрать|הסרה|Entfernen|Kaldır
        delete|Delete|Удалить|מחיקה|Löschen|Sil
        mute|Mute|Без звука|השתקה|Stummschalten|Sessize al
        marked|% selected|Выбрано: %|נבחרו: %|% ausgewählt|% seçildi
        draft|Draft: %|Черновик: %|טיוטה: %|Entwurf: %|Taslak: %
        voice|Voice message 0:31|Голосовое сообщение 0:31|הודעה קולית 0:31|Sprachnachricht 0:31|Sesli mesaj 0:31
        play|Listen|Прослушать|להאזין|Anhören|Dinle
        link|Five soups for cold days|Пять супов для холодных дней|חמישה מרקים לימים קרים|Fünf Suppen für kalte Tage|Soğuk günler için beş çorba
        late|the meeting is at three|встреча в три|הפגישה בשלוש|das Treffen ist um drei|toplantı saat üçte
        work|work|работа|עבודה|Arbeit|iş
        party|Birthday of %|День рождения: %|יום הולדת ל%|Geburtstag von %|% doğum günü
        cake|who brings the cake|кто принесёт торт|מי מביא עוגה|wer bringt den Kuchen mit|pastayı kim getiriyor
        captain|Captain|Капитан|קפטן|Käpt'n|Kaptan
        pinned|Pinned|Закреплено|נעוץ|Angeheftet|Sabitlendi
        archive|Archive (%)|Архив (%)|ארכיון (%)|Archiv (%)|Arşiv (%)
        archived|Archive|Архив|ארכיון|Archiv|Arşiv
        onlyunread|Only unread chats|Только непрочитанные|רק צ'אטים שלא נקראו|Nur ungelesene Chats|Yalnızca okunmamış sohbetler
        showall|Show all|Показать все|הצגת הכול|Alle zeigen|Tümünü göster
        maybeknown|You may know each other|Возможно, вы знакомы|אולי אתם מכירים|Vielleicht kennt ihr euch|Tanıyor olabilirsin
        add|Add|Добавить|הוספה|Hinzufügen|Ekle
        public|%.official|%.official|%.official|%.official|%.official
        followers|Public account, 120K followers|Публичный аккаунт, 120 тыс. подписчиков|חשבון ציבורי, 120 אלף עוקבים|Öffentliches Konto, 120 Tsd. Follower|Herkese açık hesap, 120 B takipçi
        mentions1|% is coming too|% тоже придёт|גם % מגיע/ה|% kommt auch|% de geliyor
        mentions2|ask %|спроси: %|לשאול את %|frag mal %|% ile konuş
        mentions3|saw % at the market|на рынке была %|ראיתי את % בשוק|hab % auf dem Markt gesehen|pazarda % vardı
        storyof|New story of %|Новая история: %|סטורי חדש של %|Neue Story von %|% yeni hikâye
        storytime|2 hours ago|2 часа назад|לפני שעתיים|vor 2 Stunden|2 saat önce
        storyreply|Answer the story of %|Ответить на историю: %|תגובה לסטורי של %|Auf die Story von % antworten|% hikâyesine yanıt ver
        heart|Give a heart|Поставить сердечко|לתת לב|Herz geben|Kalp bırak
        hearted|❤️ to "%"|❤️ на «%»|❤️ על "%"|❤️ auf „%“|“%” için ❤️
        typing|typing…|печатает…|מקליד/ה…|schreibt…|yazıyor…
        shedeleted|This message was deleted|Это сообщение удалено|ההודעה הזו נמחקה|Diese Nachricht wurde gelöscht|Bu mesaj silindi
        youdeleted|You deleted this message|Вы удалили это сообщение|מחקת את ההודעה הזו|Du hast diese Nachricht gelöscht|Bu mesajı sildiniz
        newlines|New messages|Новые сообщения|הודעות חדשות|Neue Nachrichten|Yeni mesajlar
        tonewest|To the newest, %|К последним, %|אל החדשות, %|Zu den neuesten, %|En yenilere, %
        code|The security code with % has changed|Код безопасности с % изменился|קוד האבטחה עם % השתנה|Der Sicherheitscode mit % hat sich geändert|% ile güvenlik kodu değişti
        vanish|Messages here vanish after 24 hours|Сообщения здесь исчезают через 24 часа|ההודעות כאן נעלמות אחרי 24 שעות|Nachrichten verschwinden hier nach 24 Stunden|Mesajlar burada 24 saat sonra kaybolur
        small1|at the sea|на море|בים|am Meer|deniz kenarında
        small2|focus mode|не беспокоить|מצב ריכוז|Fokus an|odak modu
        small3|battery low|батарея садится|סוללה חלשה|Akku fast leer|pil az
        warn1|new owner|новый владелец|בעלים חדשים|neuer Besitzer|yeni sahibi var
        warn2|account hacked|аккаунт взломан|החשבון נפרץ|Konto gehackt|hesap çalındı
        warn3|another person now|теперь другой человек|עכשיו אדם אחר|jetzt jemand anderes|artık başka biri
        gone|account deleted|аккаунт удалён|החשבון נמחק|Konto gelöscht|hesap silindi
        oldphone|my old phone, I hardly look here|мой старый телефон, сюда почти не смотрю|הטלפון הישן שלי, כמעט לא מסתכל/ת כאן|mein altes Handy, hier schaue ich kaum rein|eski telefonum, buraya pek bakmıyorum
        cooks|% cooks|% готовит|% מבשל/ת|% kocht|% mutfakta
        recipe|today: lentils|сегодня: чечевица|היום: עדשים|heute: Linsen|bugün: mercimek
        grew|This chat with % is a group now|Чат с % теперь группа|הצ'אט עם % הוא עכשיו קבוצה|Der Chat mit % ist jetzt eine Gruppe|% ile sohbet artık bir grup
        blocked|You have blocked %|Вы заблокировали: %|חסמת את %|Du hast % blockiert|% engellendi
        unblock|Unblock|Разблокировать|ביטול החסימה|Freigeben|Engeli kaldır
        newnumber|% has a new number|Новый номер: %|ל% יש מספר חדש|% hat eine neue Nummer|% yeni numara aldı
        writethere|Write there|Написать туда|לכתוב לשם|Dort schreiben|Oraya yaz
        birthday|% has a birthday today|Сегодня день рождения: %|יום הולדת היום: %|% hat heute Geburtstag|Bugün % doğum günü
        giftgo|Buy a gift|Купить подарок|לקנות מתנה|Geschenk kaufen|Hediye satın al
        refuses|% doesn't take messages from you|% не принимает ваши сообщения|% לא מקבל/ת ממך הודעות|% nimmt keine Nachrichten von dir an|% mesajlarını kabul etmiyor
        request|% must accept you first. One message is allowed|Сначала % должен принять запрос. Можно одно сообщение|% צריך/ה לאשר אותך קודם. מותרת הודעה אחת|% muss dich erst annehmen. Eine Nachricht ist erlaubt|Önce % seni kabul etmeli. Bir mesaj gönderebilirsin
        paused|You can't write until 18:00|Писать нельзя до 18:00|אי אפשר לכתוב עד 18:00|Du kannst bis 18:00 nicht schreiben|18:00'e kadar yazamazsın
        undosays|Goes out in 5 seconds|Уйдёт через 5 секунд|יישלח בעוד 5 שניות|Geht in 5 Sekunden raus|5 saniye içinde gider
        undo|Undo|Отменить|ביטול|Rückgängig|Geri al
        weak|The connection is weak. The message may not arrive|Слабая связь. Сообщение может не дойти|החיבור חלש. ייתכן שההודעה לא תגיע|Die Verbindung ist schwach. Vielleicht kommt die Nachricht nicht an|Bağlantı zayıf. Mesaj ulaşmayabilir
        sendanyway|Send anyway|Всё равно отправить|לשלוח בכל זאת|Trotzdem senden|Yine de gönder
        sendhow|How shall it be sent?|Как отправить?|איך לשלוח?|Wie soll es gesendet werden?|Nasıl gönderilsin?
        silently|Silently|Без звука|בשקט|Lautlos|Sessizce
        sendlater|Later|Позже|אחר כך|Später|Sonra
        sendnow|Now|Сейчас|עכשיו|Jetzt|Şimdi
        incoming|is calling you|звонит вам|מתקשר/ת אליך|ruft dich an|seni arıyor
        decline|Decline|Отклонить|דחייה|Ablehnen|Reddet
        pickup|Pick up|Принять|מענה|Annehmen|Aç
        limit|5 minutes left today for %|На сегодня осталось 5 минут: %|נותרו היום 5 דקות: %|Heute noch 5 Minuten für %|Bugün % için 5 dakika kaldı
        closeapp|Close the app|Закрыть приложение|סגירת האפליקציה|App schließen|Uygulamayı kapat
        fivemore|Go on|Продолжить|להמשיך|Weiter|Devam et
        battery|Battery is low|Низкий заряд батареи|הסוללה חלשה|Akku ist schwach|Pil zayıf
        saver|Save battery|Экономить заряд|חיסכון בסוללה|Akku sparen|Pil tasarrufu
        stars|Do you like %?|Вам нравится %?|אהבת את %?|Gefällt dir %?|% hoşuna gitti mi?
        rate|Yes, give stars|Да, поставить оценку|כן, לדרג|Ja, Sterne geben|Evet, puan ver
        notnow|Not now|Не сейчас|לא עכשיו|Nicht jetzt|Şimdi değil
        locked|% is locked|Приложение % заблокировано|% נעול|% ist gesperrt|% kilitli
        unlock|Unlock with your finger|Разблокировать пальцем|פתיחה עם האצבע|Mit dem Finger entsperren|Parmağınla aç
        whatsnew|New in %|Новое в %|חדש ב-%|Neu in %|% yenilikleri
        newthing|Voice messages can be read now|Голосовые сообщения теперь можно читать|עכשיו אפשר לקרוא הודעות קוליות|Sprachnachrichten kann man jetzt lesen|Sesli mesajlar artık okunabiliyor
        trynew|Have a look|Посмотреть|להציץ|Ansehen|Göz at
        goon|All right|Хорошо|בסדר|Alles klar|Pekâlâ
        notify|% wants to notify you about new messages|% хочет сообщать вам о новых сообщениях|% רוצה להודיע לך על הודעות חדשות|% möchte dich über neue Nachrichten informieren|% yeni mesajları bildirmek istiyor
        turnon|Turn on|Включить|הפעלה|Einschalten|Etkinleştir
        cookies|This site uses cookies|Этот сайт использует файлы cookie|האתר הזה משתמש בעוגיות|Diese Seite verwendet Cookies|Bu site çerez kullanıyor
        allcookies|Accept all|Принять все|לקבל הכול|Alle annehmen|Hepsini kabul et
        fewcookies|Only what is needed|Только нужные|רק מה שצריך|Nur notwendige|Yalnızca gerekli olanlar
        otherwindow|% is open in another window|% открыт в другом окне|% פתוח בחלון אחר|% ist in einem anderen Fenster offen|% başka bir pencerede açık
        usehere|Use it here|Использовать здесь|להשתמש כאן|Hier benutzen|Burada kullan
        translate|Translate this page?|Перевести эту страницу?|לתרגם את הדף הזה?|Diese Seite übersetzen?|Bu sayfa çevrilsin mi?
        translatego|Translate|Перевести|תרגום|Übersetzen|Çevir
        incall|In a call with %|Идёт разговор: %|בשיחה עם %|Im Gespräch mit %|% ile görüşme sürüyor
        returncall|Back to it|Вернуться|לחזור|Zurück dazu|Geri dön
        missed|Missed call: %|Пропущенный звонок: %|שיחה שלא נענתה: %|Verpasster Anruf: %|Cevapsız arama: %
        callback|Call back|Перезвонить|להתקשר חזרה|Zurückrufen|Geri ara
        wifi|Sign in to this network|Войдите в эту сеть|כניסה לרשת הזו|In diesem Netz anmelden|Bu ağda oturum aç
        signinwifi|To the sign-in page|К странице входа|אל דף הכניסה|Zur Anmeldeseite|Giriş sayfasına
        signedout|You have been signed out|Вы вышли из аккаунта|נותקת מהחשבון|Du wurdest abgemeldet|Oturumun kapatıldı
        phonenumber|Phone number|Номер телефона|מספר טלפון|Telefonnummer|Telefon numarası
        signin|Sign in|Войти|כניסה|Anmelden|Giriş yap
        tooold|This version of % is too old|Эта версия % устарела|הגרסה הזו של % ישנה מדי|Diese Version von % ist zu alt|% sürümü çok eski
        update|Update now|Обновить сейчас|לעדכן עכשיו|Jetzt aktualisieren|Şimdi güncelle
        address|Address|Адрес|כתובת|Adresse|Adres
        reload|Reload|Обновить страницу|טעינה מחדש|Neu laden|Yenile
        menu|More|Ещё|עוד|Mehr|Diğer
        owl|Owl|Сова|ינשוף|Eule|Baykuş
        boat|Boat|Лодка|סירה|Boot|Tekne
        pear|Pear|Груша|אגס|Birne|Armut
        snail|Snail|Улитка|חילזון|Schnecke|Salyangoz
        bell|Bell|Колокольчик|פעמון|Glocke|Çan
    """.trimIndent().lines().map {
        it.split("|")
    }

    fun of(lang: String): Map<String, String> = rows.associate { r ->
        check(r.size == 1 + LANGS.size) { "words of ${r.first()}" }
        r.first() to r[1 + LANGS.indexOf(lang)]
    }

    const val OWN = "@ron.b"
    const val STUDIO = "@ron.prints"

    fun weekday(day: LocalDate, lang: String, isShort: Boolean): String = day.dayOfWeek.getDisplayName(if (isShort) TextStyle.SHORT else TextStyle.FULL, Locale.forLanguageTag(lang))

    private val friendNames = mapOf(
        "en" to "Nora,Theo Lang,Sam,Samantha Frost,Ines,Kai,Ruth Baker,Bea,Marcus",
        "ru" to "Нора,Тимур Ланге,Саша,Саша Морозов,Инна,Кирилл,Рита Пекарская,Боря,Марк",
        "he" to "נורה,תום לנג,תמי,תמיר שלג,ענבל,קובי,רות אופה,בארי,מיכל",
        "de" to "Nele,Jonas Lange,Lu,Luisa Frost,Ines,Kai,Ruth Becker,Bea,Moritz",
        "tr" to "Nehir,Tolga Uzun,Ali,Aliye Ayaz,İnci,Kaan,Rüya Fırıncı,Bora,Mert",
    )

    private val surnames = mapOf("en" to "Alder,Quinn", "ru" to "Ольхова,Квин", "he" to "אלון,קווין", "de" to "Erle,Quast", "tr" to "Kızılağaç,Koç")

    private val otherNames = mapOf(
        "en" to
            "Dentist Dr Pike,Running group,Uncle Fred,Clara Summer,Locksmith,Stairwell B,Yusuf,Greta Holm,Class 4A,Vincent,Paula Reyes,Tyre shop,Cousin Zoe,Brass band,Edith,Oscar Lind,Swimming under 10,Hugo,Potluck,Dina",
        "ru" to
            "Стоматолог Щукин,Беговой клуб,Дядя Фёдор,Клара Летова,Слесарь,Подъезд 2,Юсуф,Грета Холм,Класс 4А,Виктор,Паула Рейес,Шиномонтаж,Кузина Зоя,Духовой оркестр,Эдита,Оскар Линд,Плавание до 10,Гурий,Общий стол,Дина",
        "he" to
            "מרפאת ד\"ר פייק,קבוצת ריצה,דוד פרד,קלרה זומר,מנעולן,כניסה ב,יוסוף,גרטה הולם,כיתה ד1,וינסנט,פאולה רייס,פנצ'ריה,זואי בת דודה,תזמורת,אדית,אוסקר לינד,שחייה עד 10,הוגו,ארוחה משותפת,דינה",
        "de" to
            "Zahnarzt Dr. Hecht,Laufgruppe,Onkel Fred,Clara Sommer,Schlüsseldienst,Aufgang B,Yusuf,Greta Holm,Klasse 4a,Vincent,Paula Reyes,Reifendienst,Cousine Zoe,Blaskapelle,Edith,Oskar Lind,Schwimmen U10,Hugo,Brunchrunde,Dina",
        "tr" to
            "Dişçi Dr. Turna,Koşu grubu,Fuat Amca,Klara Yaz,Çilingir,B Blok,Yusuf,Greta Holm,4A Sınıfı,Vedat,Paula Reyes,Lastikçi,Kuzen Zehra,Bando,Edibe,Oskar Lind,Yüzme 10 yaş,Hulusi,Kahvaltı ekibi,Dilara",
    )

    fun friends(lang: String) = friendNames.getValue(lang).split(",")

    fun others(lang: String) = otherNames.getValue(lang).split(",")

    /** Two surnames that none of the friends has. */
    fun surname(lang: String, k: Int) = surnames.getValue(lang).split(",")[k % 2]

    /** Which of the [others] are groups. */
    val groups = setOf(1, 5, 8, 13, 16, 18)

    val brands = listOf("Heron Tea", "Papercup", "Moss Boots", "Nightlamp", "Plumbox")

    /** What people write to each other. No word of it is ever the message of a job. */
    val chatter = listOf("haha", "ok", "at 5?", "💚", "maybe", "😴", "which one?", "on the train", "👏", "5 min", "oh", "at last", "🍜", "nice", "bye", "call you later", "long day", "sure")
}
