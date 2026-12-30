package com.zqh7y.showonce.brain.run

import java.time.LocalDate

internal val showDay4: LocalDate = LocalDate.of(2026, 12, 7)

/** The words of the made-up messengers of the fourth exam: one line for a word, in the order of [LANGS]. A % stands for a name or a number. */
internal object Words4 {
    val LANGS = listOf("en", "ru", "he", "pt", "tr")

    private val rows = """
        chats|Inbox|Входящие|תיבת הצ'אטים|Caixa de conversas|Sohbet kutusu
        search|Look up|Искать|חיפוש|Procurar|Ara
        hint|Your message|Ваше сообщение|ההודעה שלך|Sua mensagem|Mesajınız
        hint2|Say something nice|Скажите что-нибудь|להגיד משהו|Diga alguma coisa|Bir şey söyleyin
        send|Send|Отправить|שליחה|Enviar|Gönder
        mic|Record a voice note|Голосовая заметка|הקלטת פתק קולי|Gravar nota de voz|Sesli not kaydet
        back|Navigate up|Назад|חזרה|Voltar|Geri dön
        today|Today|Сегодня|היום|Hoje|Bugün
        yesterday|Yesterday|Вчера|אתמול|Ontem|Dün
        online|online|в сети|מחובר|on-line|çevrimiçi
        typing|typing…|печатает…|מקליד…|digitando…|yazıyor…
        sent|Sent|Отправлено|נשלח|Enviada|Gönderildi
        sending|Sending…|Отправка…|בשליחה…|Enviando…|Gönderiliyor…
        notsent|Not sent|Не отправлено|לא נשלח|Não enviada|Gönderilmedi
        you|You|Вы|את/ה|Você|Sen
        members|% members|Участников: %|% חברים בקבוצה|% participantes|% üye
        stickers|Stickers|Стикеры|מדבקות|Figurinhas|Çıkartmalar
        call|Voice call|Голосовой вызов|שיחה קולית|Ligação de voz|Sesli arama
        video|Video call|Видеовызов|שיחת וידאו|Chamada de vídeo|Görüntülü arama
        end|End call|Завершить вызов|סיום השיחה|Encerrar ligação|Aramayı bitir
        calling|Calling…|Вызов…|מחייג…|Chamando…|Aranıyor…
        camera|Camera|Камера|מצלמה|Câmera|Kamera
        shutter|Take photo|Сделать фото|צילום תמונה|Tirar foto|Fotoğraf çek
        to|To: %|Кому: %|אל: %|Para: %|Kime: %
        reply|Reply|Ответить|תשובה|Responder|Yanıtla
        replying|Replying to %|Ответ для: %|בתשובה ל%|Respondendo a %|Yanıtlanan: %
        newchat|New chat|Новый чат|צ'אט חדש|Nova conversa|Yeni sohbet
        settings|Settings|Настройки|הגדרות|Configurações|Ayarlar
        people|People|Люди|אנשים|Pessoas|Kişiler
        all|All|Все|הכל|Todas|Tümü
        family|Close ones|Близкие|קרובים|Próximos|Yakınlar
        sponsored|Sponsored|Реклама|ממומן|Patrocinado|Sponsorlu
        mayknow|You may know them|Возможно, вы знакомы|אולי אתם מכירים|Talvez você conheça|Tanıyor olabilirsin
        add|Add friend|Добавить в друзья|הוספה לחברים|Adicionar amigo|Arkadaş ekle
        nochats|No chats yet|Чатов пока нет|אין עדיין צ'אטים|Ainda não há conversas|Henüz sohbet yok
        loading|Loading|Загрузка|טעינה|Carregando|Yükleniyor
        newmsgs|% new messages|Новых сообщений: %|% הודעות חדשות|% mensagens novas|% yeni mesaj
        notnow|Not now|Не сейчас|לא עכשיו|Agora não|Şimdi değil
        ratetitle|Do you like the app?|Вам нравится приложение?|האפליקציה מוצאת חן בעיניך?|Está gostando do app?|Uygulamayı beğendiniz mi?
        rate|Give 5 stars|Поставить 5 звёзд|לתת 5 כוכבים|Dar 5 estrelas|5 yıldız ver
        backuptitle|Your chats are not backed up|Чаты не сохранены в копии|אין גיבוי לצ'אטים|Suas conversas não têm backup|Sohbetleriniz yedeklenmedi
        backup|Back up|Создать копию|גיבוי|Fazer backup|Yedekle
        restoretitle|Your streak with % has ended|Серия с % прервалась|הרצף עם % נגמר|Sua sequência com % acabou|% ile seriniz bitti
        restore|Restore for 50 coins|Вернуть за 50 монет|שחזור תמורת 50 מטבעות|Recuperar por 50 moedas|50 jetonla geri al
        nothanks|No, thanks|Нет, спасибо|לא תודה|Não, obrigado|Hayır, teşekkürler
        nighttitle|It is 03:12 for %|У % сейчас 03:12|אצל % השעה 03:12|Agora são 03:12 para %|% için saat 03:12
        sendnow|Send now|Отправить сейчас|לשלוח עכשיו|Enviar agora|Şimdi gönder
        sendat|Send at 09:00|Отправить в 09:00|לשלוח ב-09:00|Enviar às 09:00|09:00'da gönder
        human|Please confirm that you are a human|Подтвердите, что вы человек|נא לאשר שאינך רובוט|Confirme que você é humano|İnsan olduğunuzu onaylayın
        humanbtn|I am a human|Я человек|אני לא רובוט|Sou humano|Ben insanım
        held|Will be shown after a check|Появится после проверки|יוצג אחרי בדיקה|Será exibida após análise|İncelemeden sonra gösterilecek
        request|You can write once % accepts your request|Вы сможете писать, когда % примет запрос|אפשר לכתוב אחרי ש% יאשר את הבקשה|Você poderá escrever quando % aceitar|% isteğinizi kabul edince yazabilirsiniz
        unfriended|You and % are not friends any more|Вы и % больше не друзья|אתם ו% כבר לא חברים|Você e % não são mais amigos|% ile artık arkadaş değilsiniz
        translate|Translate this chat?|Перевести этот чат?|לתרגם את הצ'אט?|Traduzir esta conversa?|Bu sohbet çevrilsin mi?
        translatebtn|Translate|Перевести чат|תרגום|Traduzir|Çevir
        live|% is live now|% сейчас в эфире|% בשידור חי|% está ao vivo|% şu an canlı
        join|Join|Присоединиться|הצטרפות|Entrar|Katıl
        player|Voice note from %|Голосовая заметка от %|פתק קולי מ%|Nota de voz de %|% adlı kişiden sesli not
        countdown|Goes out in 5 s|Уйдёт через 5 с|יוצא בעוד 5 שנ'|Sai em 5 s|5 sn içinde gidecek
        undo|Undo|Отмена отправки|ביטול שליחה|Desfazer|Geri al
        also|Also post it in my status|Также в мой статус|לפרסם גם בסטטוס שלי|Publicar também no meu status|Durumumda da paylaş
        changed|% has a new number|У % новый номер|ל% יש מספר חדש|% mudou de número|% numarasını değiştirdi
        newtag|% (new)|% (новый)|% (חדש)|% (novo)|% (yeni)
        cleared|% cleared this chat|% очистил(а) чат|% ניקה את הצ'אט|% limpou a conversa|% sohbeti temizledi
        tookback|You deleted a message|Вы удалили сообщение|מחקת הודעה|Você apagou uma mensagem|Bir mesajı sildiniz
        lockedchats|Locked chats|Закрытые чаты|צ'אטים נעולים|Conversas trancadas|Kilitli sohbetler
        finger|Use your finger to open|Приложите палец|יש להניח אצבע|Use a digital para abrir|Açmak için parmağınızı kullanın
        searchin|Look in this chat|Искать в этом чате|חיפוש בצ'אט הזה|Procurar nesta conversa|Bu sohbette ara
        delete|Delete|Удалить|מחיקה|Apagar|Sil
        forward|Forward|Переслать|העברה|Encaminhar|İlet
        threadhint|Reply in the thread|Ответить в ветке|תגובה בשרשור|Responder no tópico|Konuda yanıtla
        photohint|Reply to this photo|Ответить на фото|תגובה לתמונה|Responder à foto|Bu fotoğrafa yanıt ver
        whosin|who is in?|кто со мной?|מי בא?|quem topa?|kim geliyor?
        noanswer|No answer|Нет ответа|אין מענה|Sem resposta|Cevap yok
        again|Call again|Позвонить ещё раз|חיוג חוזר|Ligar de novo|Tekrar ara
        cancel|Cancel|Отмена|ביטול|Cancelar|İptal
        allowtitle|Allow % to send you notifications?|Разрешить % отправлять уведомления?|לאפשר ל% לשלוח התראות?|Permitir que % envie notificações?|% bildirim göndersin mi?
        allow|Allow|Разрешить|אישור|Permitir|İzin ver
        deny|Don't allow|Не разрешать|לא לאפשר|Não permitir|İzin verme
        incoming|Incoming call|Входящий вызов|שיחה נכנסת|Chamada recebida|Gelen arama
        answer|Answer|Принять|מענה|Atender|Yanıtla
        decline|Decline|Отклонить|דחייה|Recusar|Reddet
        openwith|Open with|Открыть с помощью|פתיחה באמצעות|Abrir com|Şununla aç
        sun|Sun|Солнце|שמש|Sol|Güneş
        cat|Cat|Кот|חתול|Gato|Kedi
        boat|Boat|Лодка|סירה|Barco|Tekne
        owl|Owl|Сова|ינשוף|Coruja|Baykuş
        smiles|Favourites|Любимые|מועדפים|Favoritas|Favoriler
        funny|Funny|Смешные|מצחיקים|Engraçadas|Komik
        photo|Photo|Фотография|תמונה|Foto|Fotoğraf
        callmade|Outgoing call|Исходящий звонок|שיחה יוצאת|Ligação feita|Giden arama
        and|% and %|% и %|% ו%|% e %|% ve %
        hike|Sunday hike|Поход в воскресенье|טיול של יום ראשון|Trilha de domingo|Pazar yürüyüşü
        nails|% Nails & Hair|Маникюр у % дома|% מניקור ושיער|% Unhas e Cabelo|% Kuaför
        birthday|Birthday of %|День рождения: %|יום הולדת ל%|Aniversário de %|% doğum günü
        choose|Pick a chat to start|Выберите чат|יש לבחור צ'אט|Escolha uma conversa|Başlamak için sohbet seçin
        close|Close|Закрыть|סגירה|Fechar|Kapat
        about|About this person|Об этом человеке|על האדם הזה|Sobre esta pessoa|Bu kişi hakkında
        computer|from the computer|с компьютера|מהמחשב|pelo computador|bilgisayardan
        last|Last message|Последнее сообщение|הודעה אחרונה|Última mensagem|Son mesaj
        unread|% unread|Непрочитанных: %|% שלא נקראו|% não lidas|% okunmamış
        half|Listen, about Friday|Слушай, насчёт пятницы|תשמע, לגבי יום שישי|Olha, sobre sexta|Dinle, cuma konusu
        family2|Work|Работа|עבודה|Trabalho|İş
    """.trimIndent().lines().map {
        it.split("|")
    }

    fun of(lang: String): Map<String, String> = rows.associate { it.first() to it[1 + LANGS.indexOf(lang)] }

    private val friendNames = mapOf(
        "en" to "Freya,Theo Marsh,Imani,Callum,Priya Nair,Jo,Sebastian Holt,Wren",
        "ru" to "Ульяна,Глеб Орлов,Ася,Тимур,Варвара Лис,Ян,Матвей Соболь,Зоя",
        "he" to "נועם,שירה לביא,גיל,תמר,עומרי כץ,ליה,יונתן פרץ,הדס",
        "pt" to "Beatriz,Caio Lemos,Iara,Davi,Lívia Prado,Rui,Heitor Sales,Nina",
        "tr" to "Elif,Kerem Aydın,Defne,Mert,Zeynep Kaya,Can,Burak Şahin,Ece",
    )

    private val otherNames = mapOf(
        "en" to
            "Aunt Carol,Dentist Reed,Book club,Nadia,Piotr,Landlord,Gus Hale,Running crew,Mina,Oscar Bell,School parents,Leo F.,Garage Mills,Ingrid,Vince,Yoga Tue,Dale,Harriet Cole,Taxi Sam,Rosa,Building 4,Hugo",
        "ru" to
            "Тётя Нина,Стоматолог Рыбин,Книжный клуб,Надя,Пётр,Хозяйка квартиры,Гоша Белый,Бегуны,Мила,Оскар Белл,Родители 3Б,Лёва Ф.,Гараж Мельник,Инга,Витя,Йога вторник,Даля,Харитон Коль,Такси Саша,Роза,Подъезд 4,Гордей",
        "he" to
            "דודה כרמל,רופא שיניים רון,מועדון קריאה,נדיה,פיני,בעל הבית,גדי הלל,קבוצת ריצה,מינה,אוסקר בל,הורי כיתה ג,ליאור פ.,מוסך מילר,ענבל,ויקטור,יוגה שלישי,דליה,הראל כהן,מונית סמי,רוזה,בניין 4,הוגו",
        "pt" to
            "Tia Carla,Dentista Reis,Clube do livro,Nádia,Pedro,Dono do apê,Gustavo Hora,Corredores,Mila,Oscar Belo,Pais da escola,Léo F.,Oficina Melo,Ingrid,Vicente,Ioga terça,Dalva,Helena Costa,Táxi Samuel,Rosa,Prédio 4,Hugo",
        "tr" to
            "Teyze Canan,Dişçi Rıza,Kitap kulübü,Nadya,Polat,Ev sahibi,Gökhan Hale,Koşucular,Mina,Oktay Bal,Okul velileri,Levent F.,Garaj Mustafa,İnci,Volkan,Yoga salı,Dilara,Hülya Çelik,Taksi Sami,Gül,Bina 4,Hakan",
    )

    fun friends(lang: String) = friendNames.getValue(lang).split(",")

    fun others(lang: String) = otherNames.getValue(lang).split(",")

    /** Which of the [others] are groups. */
    val groups = setOf(2, 7, 10, 15, 20)

    val brands = listOf("Kettle & Co", "FlyLow", "Mattress Land", "QuickLoan", "Sock Shop")

    val chatter = listOf("ha", "ok!", "17:20 then", "🎉", "not today", "🙈", "where?", "see the link", "👍👍", "3 kg", "zzz", "it rains", "📎", "really??", "+1")
}
