package com.zqh7y.showonce.brain.run

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

internal val showDay13: LocalDate = LocalDate.of(2027, 5, 11)

/** The words of the made-up messengers of the thirteenth exam: one line for a word, in the order of [LANGS]. A % stands for a name or a number. */
internal object Words13 {
    val LANGS = listOf("en", "he", "es", "fr", "tr")

    private val rows = """
        chats|Messages|הודעות|Mensajes|Messages|Mesajlar
        updates|Explore|גילוי|Explorar|Explorer|Keşfet
        noupdates|Nothing to see here yet|אין כאן עדיין כלום|Aquí aún no hay nada|Rien à voir pour l'instant|Burada henüz bir şey yok
        calls|Recents|אחרונות|Recientes|Récents|Son aramalar
        nocalls|Your calls will show up here|השיחות שלך יופיעו כאן|Tus llamadas aparecerán aquí|Vos appels s'afficheront ici|Aramalarınız burada görünür
        search|Search|חיפוש|Buscar|Rechercher|Ara
        findhint|Name or word|שם או מילה|Nombre o palabra|Nom ou mot|İsim veya kelime
        nothing|Nothing found|לא נמצא דבר|No se encontró nada|Aucun résultat|Sonuç bulunamadı
        pen|Compose|כתיבה חדשה|Redactar|Nouveau message|Yeni mesaj
        people|New message|הודעה חדשה|Mensaje nuevo|À qui écrire ?|Kişi seç
        all|All|הכול|Todos|Toutes|Tümü
        friends|People|אנשים|Personas|Personnes|Kişiler
        unread|Unread|לא נקראו|No leídos|Non lues|Okunmamış
        hint|Type something…|כתבו משהו…|Escribe algo…|Écrivez quelque chose…|Bir şeyler yaz…
        hintas|Message as %|הודעה בתור %|Mensaje como %|Message en tant que %|% olarak yaz
        send|Send|שליחה|Enviar|Envoyer|Gönder
        mic|Hold to talk|לחיצה ארוכה לדיבור|Mantén para hablar|Maintenir pour parler|Konuşmak için basılı tut
        attach|More|עוד|Más|Plus|Daha fazla
        back|Back|חזרה|Atrás|Retour|Geri
        today|Today|היום|Hoy|Aujourd'hui|Bugün
        yesterday|Yesterday|אתמול|Ayer|Hier|Dün
        now|just now|ממש עכשיו|ahora|à l'instant|şimdi
        hours|%h|לפני % שע'|% h|% h|% sa
        days|%d|לפני % ימים|% d|% j|% g
        online|Online|מחובר/ת|En línea|En ligne|Çevrimiçi
        lately|Last seen 8:41|נראה/תה ב-8:41|Últ. vez 8:41|Vu(e) à 8:41|Son görülme 08:41
        updating|Updating…|מתעדכן…|Actualizando…|Mise à jour…|Güncelleniyor…
        out|Sent|נשלחה|Enviado|Envoyé|Gönderildi
        arrived|Delivered|הגיעה|Entregado|Distribué|İletildi
        read|Seen|נצפתה|Visto|Vu|Görüldü
        sending|Sending|שולח|Enviando|Envoi en cours|Gönderiliyor
        queued|Waiting for network|ממתינה לרשת|Esperando la red|En attente du réseau|Ağ bekleniyor
        retrying|Not sent yet, trying again…|עוד לא נשלחה, מנסים שוב…|Aún no enviado, reintentando…|Pas encore envoyé, nouvel essai…|Henüz gönderilmedi, yeniden deneniyor…
        failed|Couldn't send|השליחה נכשלה|No se pudo enviar|Échec de l'envoi|Gönderilemedi
        nonet|Waiting for network…|ממתין לרשת…|Esperando la red…|En attente du réseau…|Ağ bekleniyor…
        again|Retry|ניסיון נוסף|Reintentar|Réessayer|Yeniden dene
        you|You|את/ה|Tú|Vous|Sen
        members|% people|% אנשים|% personas|% personnes|% kişi
        stickers|Stickers|מדבקות|Stickers y emojis|Autocollants|Çıkartmalar
        sticker|Sticker|מדבקה|Sticker|Autocollant|Çıkartma
        gifs|GIF|GIF|GIF|GIF|GIF
        gifof|GIF: %|GIF: %|GIF: %|GIF : %|GIF: %
        recent|Recent|אחרונות|Recientes|Récents|Son kullanılan
        camera|Open camera|פתיחת המצלמה|Abrir la cámara|Ouvrir l'appareil photo|Kamerayı aç
        call|Call|שיחה|Llamar|Appeler|Sesli arama
        video|Video|וידאו|Videollamada|Appel vidéo|Görüntülü arama
        end|Hang up|ניתוק|Colgar|Raccrocher|Aramayı bitir
        ringing|Calling…|מתקשר…|Llamando…|Appel en cours…|Aranıyor…
        callmade|You called|התקשרת|Llamaste|Vous avez appelé|Aradın
        speaker|Speaker|רמקול|Altavoz|Haut-parleur|Hoparlör
        shutter|Shutter|צילום|Disparador|Déclencheur|Deklanşör
        flash|Flash off|מבזק כבוי|Flash desactivado|Flash désactivé|Flaş kapalı
        sendphoto|Send picture|שליחת התמונה|Enviar imagen|Envoyer l'image|Resmi gönder
        usephoto|Use photo|שימוש בתמונה|Usar foto|Utiliser la photo|Fotoğrafı kullan
        retake|Again|שוב|Repetir|Reprendre|Tekrar çek
        photo|Picture|תמונה|Imagen|Image|Resim
        photoof|%'s profile picture|תמונת הפרופיל של %|Foto de perfil de %|Photo de profil de %|% profil resmi
        reply|Answer|תשובה|Responder|Répondre|Yanıtla
        replying|Answer to %|תשובה אל %|Respuesta a %|Réponse à %|Yanıt: %
        remove|Cancel answer|ביטול התשובה|Cancelar respuesta|Annuler la réponse|Yanıtı iptal et
        choose|Your messages appear here|ההודעות שלך יופיעו כאן|Tus mensajes aparecen aquí|Vos messages s'affichent ici|Mesajların burada görünür
        write|Write|כתיבה|Escribir|Écrire|Yaz
        news|% new|% חדשות|% nuevos|% nouveaux|% yeni
        gotnew|New|חדש|Nuevo|Nouveau|Yeni
        seen|Opened|נפתח|Abierto|Ouvert|Açıldı
        typing|is writing|כותב/ת|está escribiendo|est en train d'écrire|yazıyor
        adtag|Ad|מודעה|Anuncio|Sponsorisé|Reklam
        adwords|Try it free until Sunday|ניסיון חינם עד יום ראשון|Pruébalo gratis hasta el domingo|Essai gratuit jusqu'à dimanche|Pazara kadar ücretsiz dene
        close|Close|סגירה|Cerrar|Fermer|Kapat
        draft|Draft: %|טיוטה: %|Borrador: %|Brouillon : %|Taslak: %
        half|can you bring the|את/ה יכול/ה להביא את|puedes traer la|tu peux apporter le|şunu getirir misin
        voice|Voice note 0:21|הודעה קולית 0:21|Nota de voz 0:21|Note vocale 0:21|Sesli not 0:21
        play|Play|ניגון|Reproducir|Lire|Oynat
        file|menu.pdf|menu.pdf|menu.pdf|menu.pdf|menu.pdf
        open|Open|פתיחה|Abrir|Ouvrir|Aç
        place|Shared a place|מיקום ששותף|Ubicación compartida|Lieu partagé|Paylaşılan konum
        view|Map|מפה|Mapa|Carte|Harita
        link|Five walks by the river|חמישה טיולים לאורך הנהר|Cinco paseos junto al río|Cinq balades au bord de l'eau|Nehir boyunca beş yürüyüş
        info|About|פרטים|Información|Infos|Bilgiler
        block|Block|חסימה|Bloquear|Bloquer|Engelle
        clearchat|Delete chat|מחיקת השיחה|Eliminar chat|Supprimer la discussion|Sohbeti sil
        options|Options for %|אפשרויות עבור %|Opciones de %|Options pour %|% için seçenekler
        tomute|Mute|השתקה|Silenciar|Masquer|Sessize al
        toarchive|Archive|העברה לארכיון|Archivar|Archiver|Arşivle
        archive|Archive|ארכיון|Archivados|Archives|Arşiv
        pinned|Pinned|מוצמד|Fijado|Épinglé|Sabitlendi
        muted|Muted|מושתק|Silenciado|En sourdine|Sessizde
        channel|City Transit|תחבורה עירונית|Transporte Urbano|Transports de la ville|Şehir Ulaşımı
        onlyadmins|You can only read here|כאן אפשר רק לקרוא|Aquí solo puedes leer|Lecture seule|Burada yalnızca okuyabilirsin
        newest|Jump to latest|מעבר לאחרונות|Ir a lo último|Aller au plus récent|En yeniye git
        saidof|did % write to you? see you|% כתב/ה לך? נתראה|¿te escribió %? nos vemos|% t'a écrit ? à plus|% sana yazdı mı? görüşürüz
        reacted|❤️ to your message "%"|❤️ להודעה שלך "%"|❤️ a tu mensaje "%"|❤️ à votre message « % »|"%" mesajına ❤️
        markread|Mark as read|סימון כנקראה|Marcar leído|Marquer comme lu|Okundu say
        noteof|Note from %|פתק מאת %|Nota de %|Note de %|Not, %
        notewords|tired, need tea|עייפות, צריך תה|cansancio, un té por favor|fatigue, il faut du thé|yorgunluk, çay lazım
        tabof|Tab % of 3|כרטיסייה % מתוך 3|Pestaña % de 3|Onglet % sur 3|Sekme %/3
        filteron|Shown: unread|מוצג: לא נקראו|Se muestra: no leídos|Affichage : non lues|Gösterilen: okunmamış
        inwords|Found in messages|נמצאו בהודעות|Encontrado en mensajes|Trouvé dans les messages|Mesajlarda bulundu
        inpeople|Found in names|נמצאו בשמות|Encontrado en nombres|Trouvé dans les noms|İsimlerde bulundu
        twin|hi! we met at the climbing hall, here is my profile|היי! נפגשנו בקיר הטיפוס, זה הפרופיל שלי|¡hola! nos conocimos en el rocódromo, este es mi perfil|\
            salut ! on s'est vus à la salle d'escalade, voici mon profil|selam! tırmanış salonunda tanıştık, bu benim profilim
        pinnedwords|Pinned message|הודעה מוצמדת|Mensaje fijado|Message épinglé|Sabitlenen mesaj
        unpin|Hide pinned message|הסתרת ההודעה המוצמדת|Ocultar mensaje fijado|Masquer le message épinglé|Sabitlenen mesajı gizle
        edited|edited %|נערכה %|editado %|modifié %|düzenlendi %
        youdeleted|You deleted this message|מחקת את ההודעה הזאת|Eliminaste este mensaje|Vous avez supprimé ce message|Bu mesajı sildin
        gone|This account was deleted. You can't write to % any more.|החשבון נמחק. אי אפשר עוד לכתוב אל %.|Esta cuenta fue eliminada. Ya no puedes escribir a %.|\
            Ce compte a été supprimé. Vous ne pouvez plus écrire à %.|Bu hesap silindi. Artık % ile yazışamazsın.
        stolen|% has reported this phone as stolen. Somebody else may be reading here.|% דיווח/ה שהטלפון הזה נגנב. ייתכן שמישהו אחר קורא כאן.|\
            % ha denunciado el robo de este teléfono. Puede que otra persona lea este chat.|% a déclaré ce téléphone volé. Quelqu'un d'autre lit peut-être ici.|\
            % bu telefonun çalındığını bildirdi. Burayı başka biri okuyor olabilir.
        incoming|Incoming call|שיחה נכנסת|Llamada entrante|Appel entrant|Gelen arama
        decline|Decline|דחייה|Rechazar|Refuser|Reddet
        accept|Accept|מענה|Aceptar|Accepter|Kabul et
        whatsnew|New: rooms where you can just talk|חדש: חדרים שבהם פשוט מדברים|Novedad: salas para hablar sin más|Nouveau : des salons pour parler|Yeni: sohbet odaları
        tryit|Try it|לנסות|Probar|Essayer|Dene
        notnow|Not now|לא עכשיו|Ahora no|Pas maintenant|Şimdi değil
        cookies|We use cookies to make this site better.|אנחנו משתמשים בעוגיות כדי לשפר את האתר.|Usamos cookies para mejorar este sitio.|\
            Nous utilisons des cookies pour améliorer ce site.|Bu siteyi geliştirmek için çerez kullanıyoruz.
        cookiesall|Accept all|אישור הכול|Aceptar todas|Tout accepter|Tümünü kabul et
        cookiesfew|Only what is needed|רק מה שנחוץ|Solo las necesarias|Seulement le nécessaire|Yalnızca gerekli olanlar
        camperm|Allow % to take pictures and record video?|לאפשר ל-% לצלם תמונות ולהקליט וידאו?|¿Permitir que % haga fotos y grabe vídeos?|\
            Autoriser % à prendre des photos et à filmer ?|% fotoğraf çekip video kaydedebilsin mi?
        permonce|Only this time|רק הפעם|Solo esta vez|Seulement cette fois|Yalnızca bu sefer
        permno|Don't allow|לא לאפשר|No permitir|Ne pas autoriser|İzin verme
        permyes|While using the app|בזמן השימוש באפליקציה|Mientras se usa la app|Si l'appli est en cours d'utilisation|Uygulama kullanılırken
        weather|Bus times|זמני אוטובוסים|Horarios de autobús|Horaires de bus|Otobüs saatleri
        weatherline|Line 14, towards the harbour|קו 14, לכיוון הנמל|Línea 14, hacia el puerto|Ligne 14, direction le port|14 numara, liman yönü
        findplace|From which stop?|מאיזו תחנה?|¿Desde qué parada?|Depuis quel arrêt ?|Hangi duraktan?
        address|Search or enter a site|חיפוש או כתובת אתר|Busca o escribe una dirección|Recherche ou adresse web|Ara ya da adres yaz
        reload|Refresh|רענון|Actualizar|Actualiser|Yenile
        menu|Browser menu|תפריט הדפדפן|Menú del navegador|Menu du navigateur|Tarayıcı menüsü
        owl|Owl|ינשוף|Búho|Hibou|Baykuş
        otter|Otter|לוטרה|Nutria|Loutre|Su samuru
        lemon|Lemon|לימון|Limón|Citron|Limon
        rocket|Rocket|רקטה|Cohete|Fusée|Roket
    """.trimIndent().replace(Regex("""\\\n\s*"""), "").lines().map {
        it.split("|")
    }

    fun of(lang: String): Map<String, String> = rows.associate { r ->
        check(r.size == 1 + LANGS.size) { "words of ${r.first()}" }
        r.first() to r[1 + LANGS.indexOf(lang)]
    }

    const val OWN = "Linus"
    const val SHOP = "Linus Repairs"

    fun weekday(day: LocalDate, lang: String, isShort: Boolean): String = day.dayOfWeek.getDisplayName(if (isShort) TextStyle.SHORT else TextStyle.FULL, Locale.forLanguageTag(lang))

    /** Many are alike: one name is the beginning of another one, or two differ in one letter. */
    private val friendNames = mapOf(
        "en" to "Kim,Kimberly Ross,Ben,Benno Falk,Dad,Ella,Ellen Moor,Theo,Nora",
        "he" to "רון,רונית שגב,אבא,שיר,שירה דגן,נועה,נועם לוי,גיל,עדי",
        "es" to "Leo,Leonor Gil,Papá,Luz,Lucía Vera,Mar,Marta Soler,Iván,Inés",
        "fr" to "Lou,Louise Blanc,Léa,Léane Petit,Papa,Tom,Thomas Roy,Hugo,Zoé",
        "tr" to "Can,Canan Ak,Baba,Ece,Ecem Kaya,Ali,Aliye Tan,Deniz,Oya",
    )

    private val otherNames = mapOf(
        "en" to
            "Dr Osei,Dad work,Flat 7,Ken,Sara Novak,Class 4b parents,Omar,Ben gym,Dentist,Lara Finch,Locksmith,Book club,Elle Ray,Choir,Sunday brunch,Pavel," +
            "Garden group,Noor,Early shift,Uncle Ray",
        "he" to
            "ד\"ר אדלר,אבא עבודה,דירה 7,דניאל,שרה נובק,הורי כיתה ד,עומר,רון חדר כושר,רופא שיניים,לארה פז,מנעולן,מועדון קריאה,אלה ריי,מקהלה,בראנץ' ראשון,פבל,קבוצת הגינה," +
            "נועה ק,משמרת בוקר,דוד ריי",
        "es" to
            "Dra. Ochoa,Papá trabajo,Piso 7,Ken,Sara Nieto,Padres de 4º B,Omar,Leo gimnasio,Dentista,Lara Font,Cerrajero,Club de lectura,Luzma Rey,Coro,Comida del domingo," +
            "Pavel,Huerto,Nora,Turno de mañana,Tío Ramón",
        "fr" to
            "Dr Aubry,Papa bureau,Appart 7,Ken,Sarah Noël,Parents CM1 B,Omar,Tom salle de sport,Dentiste,Lara Fabre,Serrurier,Club de lecture,Léanne Rey,Chorale," +
            "Brunch du dimanche,Pavel,Jardin partagé,Nour,Équipe du matin,Tonton Rémi",
        "tr" to
            "Dr. Ozan,Baba iş,Daire 7,Kenan,Sara Nur,4-B velileri,Ömer,Ali spor salonu,Dişçi,Lara Filiz,Çilingir,Kitap kulübü,Ecehan Er,Koro,Pazar kahvaltısı," +
            "Pavel,Bahçe grubu,Nur,Sabah vardiyası,Rıza amca",
    )

    fun friends(lang: String) = friendNames.getValue(lang).split(",")

    fun others(lang: String) = otherNames.getValue(lang).split(",")

    /** Which of the [others] are groups. */
    val groups = setOf(2, 5, 11, 13, 14, 16, 18)

    val brands = listOf("Copper Kettle", "Finch & Daughters", "Green Anchor", "Paper Boats", "Nutmeg Row")

    private val talk = mapOf(
        "en" to "lol,sure,since when?,☔,dunno,🤣,on the bus,at the dentist,🎉,five minutes,no way,ugh,🥨,lovely,call you tonight,me too,need coffee,exactly",
        "he" to "חחחח,סבבה,ממתי?,☔,לא יודע/ת,🤣,באוטובוס,אצל הרופא,🎉,חמש דקות,אין מצב,איזה באסה,🥨,מקסים,נתקשר בערב,גם אני,צריך קפה,בדיוק",
        "es" to "jajaja,vale,¿desde cuándo?,☔,ni idea,🤣,en el autobús,en el dentista,🎉,cinco minutos,no puede ser,uf,🥨,qué bonito,te llamo esta noche,yo también,necesito café,exacto",
        "fr" to "mdr,d'accord,depuis quand ?,☔,aucune idée,🤣,dans le bus,chez le dentiste,🎉,cinq minutes,pas possible,pff,🥨,trop beau,je t'appelle ce soir,moi aussi,besoin d'un café," +
            "exactement",
        "tr" to "hahaha,tamam,ne zamandan beri?,☔,hiç bilmiyorum,🤣,otobüsteyim,dişçideyim,🎉,beş dakika,yok artık,of ya,🥨,çok güzel,akşam ararım,ben de,kahve lazım,aynen",
    )

    /** What people write to each other. No word of it is ever the message of a job. */
    fun chatter(lang: String) = talk.getValue(lang).split(",")

    private val stories = mapOf(
        "en" to "You won't believe it, the lift got stuck again and this time the neighbour with the parrot was in it with me. The bird said hello forty times until the firemen came, " +
            "and then it didn't want to leave. I was an hour late for work and nobody even noticed. And you, how was your day?",
        "he" to "לא תאמינו, המעלית נתקעה שוב והפעם השכנה עם התוכי הייתה איתי בפנים. התוכי אמר שלום ארבעים פעם עד שהכבאים הגיעו, ואז הוא לא רצה לצאת. " +
            "איחרתי בשעה לעבודה ואף אחד אפילו לא שם לב. ואיך היה היום שלך?",
        "es" to "No te lo vas a creer, el ascensor se volvió a parar y esta vez la vecina del loro estaba dentro conmigo. El loro dijo hola cuarenta veces hasta que llegaron los bomberos, " +
            "y luego no quería salir. Llegué una hora tarde al trabajo y nadie se dio cuenta. ¿Y tú, qué tal el día?",
        "fr" to "Tu ne vas pas le croire, l'ascenseur est encore tombé en panne et cette fois la voisine au perroquet était dedans avec moi. L'oiseau a dit bonjour quarante fois avant " +
            "l'arrivée des pompiers, et après il ne voulait plus sortir. J'ai eu une heure de retard et personne ne l'a remarqué. Et toi, ta journée ?",
        "tr" to "İnanmayacaksın, asansör yine bozuldu ve bu sefer papağanlı komşu da benimleydi. İtfaiye gelene kadar kuş kırk kere merhaba dedi, sonra da çıkmak istemedi. " +
            "İşe bir saat geç kaldım ve kimse fark etmedi bile. Senin günün nasıl geçti?",
    )

    /** One of those long messages some people write. */
    fun long(lang: String) = stories.getValue(lang)
}
