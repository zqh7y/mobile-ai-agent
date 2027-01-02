package com.zqh7y.showonce.brain

/**
 * What common button words mean, in several languages.
 *
 * It is used for two things: "Next" and "Continue" may be the same button after an update, and "Follow" and
 * "Unfollow" are never the same button, no matter how similar the letters are. It holds everyday words
 * only. No rule in here is about one specific app.
 */
internal enum class Meaning(vararg val words: String) {
    SEND("send", "отправить", "отправь", "послать", "שלח", "שלחו", "שליחה", "надіслати", "enviar", "envoyer", "senden", "gönder", "invia", "wyślij"),
    SENT("sent", "отправлено", "נשלח", "надіслано"),
    RECEIVE("receive", "получить", "קבל", "отримати"),
    SAVE("save", "сохранить", "שמור", "שמירה", "зберегти", "guardar", "enregistrer", "speichern", "kaydet", "salva", "zapisz"),
    SAVED("saved", "сохранено", "נשמר"),
    DELETE("delete", "удалить", "стереть", "מחק", "מחיקה", "видалити", "eliminar", "borrar", "supprimer", "löschen", "sil", "elimina", "usuń", "trash"),
    REMOVE("remove", "убрать", "הסר", "הסרה", "прибрати", "quitar", "entfernen"),
    DISCARD("discard", "отбросить", "не сохранять", "don't save", "dont save", "ignore changes"),
    ADD("add", "добавить", "הוסף", "הוספה", "додати", "añadir", "ajouter", "hinzufügen", "ekle", "aggiungi", "dodaj"),
    ADDED("added", "добавлено", "נוסף"),
    CREATE("create", "new", "создать", "новый", "новая", "новое", "צור", "חדש", "створити", "crear", "créer", "erstellen", "neu", "创建", "新建", "建立"),
    EDIT("edit", "change", "modify", "изменить", "редактировать", "правка", "ערוך", "עריכה", "שנה", "змінити", "редагувати", "editar", "modifier", "bearbeiten"),
    NEXT("next", "next step", "continue", "proceed", "следующий шаг", "השלב הבא", "nächster schritt", "siguiente paso", "étape suivante", "далее", "дальше", "продолжить", "следующий", "следующее", "следующая", "הבא", "המשך", "далі", "продовжити", "siguiente", "continuar", "suivant", "continuer", "weiter", "fortfahren", "devam", "sonraki", "avanti", "dalej"),
    BACK("back", "go back", "previous", "navigate up", "назад", "перейти вверх", "נווט למעלה", "перейти вгору", "desplazarse hacia arriba", "nach oben", "вернуться", "предыдущий", "предыдущая", "חזור", "חזרה", "הקודם", "попередній", "atrás", "volver", "retour", "zurück", "geri", "indietro", "wstecz"),
    OK("ok", "okay", "confirm", "ок", "окей", "хорошо", "подтвердить", "подтверждаю", "אישור", "אשר", "підтвердити", "aceptar", "confirmar", "confirmer", "bestätigen", "tamam", "onayla", "conferma", "potwierdź"),
    CANCEL("cancel", "отмена", "отменить", "ביטול", "בטל", "скасувати", "cancelar", "annuler", "abbrechen", "iptal", "annulla", "anuluj"),
    DONE("done", "finish", "ready", "complete", "готово", "завершить", "закончить", "סיום", "סיים", "בוצע", "завершити", "listo", "terminé", "terminer", "fertig", "bitti", "fine"),
    YES("yes", "да", "כן", "так", "sí", "oui", "ja", "evet", "tak"),
    NO("no", "нет", "לא", "ні", "non", "nein", "hayır", "nie"),
    ACCEPT("accept", "agree", "i agree", "got it", "принять", "принимаю", "согласен", "согласна", "понятно", "אני מסכים", "קבלה", "הבנתי", "прийняти", "accepter", "akzeptieren", "kabul et", "accetta", "akceptuj"),
    DECLINE("decline", "reject", "refuse", "deny", "dismiss", "отклонить", "отказаться", "запретить", "דחה", "דחייה", "סרב", "відхилити", "rechazar", "refuser", "ablehnen", "reddet", "rifiuta", "odrzuć"),
    ALLOW("allow", "permit", "grant", "разрешить", "אפשר", "התר", "дозволити", "permitir", "autoriser", "erlauben", "zulassen", "izin ver", "consenti", "zezwól"),
    APPROVE("approve", "одобрить", "утвердить", "אשרו", "схвалити", "aprobar", "approuver", "genehmigen"),
    ON("on", "turn on", "switch on", "enable", "activate", "enabled", "activated", "вкл", "включить", "включено", "включен", "включена", "активировать", "הפעל", "הפעלה", "פועל", "דלוק", "מופעל", "увімкнути", "увімкнено", "encender", "activar", "activer", "einschalten", "aktivieren", "aç", "attiva", "włącz"),
    OFF("off", "turn off", "switch off", "disable", "deactivate", "disabled", "deactivated", "выкл", "выключить", "отключить", "выключено", "отключено", "выключен", "выключена", "деактивировать", "כבה", "כיבוי", "השבת", "כבוי", "מושבת", "вимкнути", "вимкнено", "apagar", "desactivar", "désactiver", "ausschalten", "deaktivieren", "kapat", "disattiva", "wyłącz"),
    ONLINE("online", "go online", "на линии", "на линию", "выйти на линию", "в сети", "מחובר", "онлайн"),
    OFFLINE("offline", "go offline", "не в сети", "не на линии", "уйти с линии", "сойти с линии", "מנותק", "офлайн", "оффлайн"),
    START("start", "begin", "launch", "run", "начать", "старт", "запустить", "התחל", "התחלה", "почати", "empezar", "iniciar", "commencer", "démarrer", "starten", "başla", "başlat", "inizia", "avvia", "rozpocznij"),
    STOP("stop", "halt", "стоп", "остановить", "прекратить", "עצור", "הפסק", "зупинити", "parar", "detener", "arrêter", "stoppen", "durdur", "ferma", "zatrzymaj"),
    END("end", "конец", "окончить", "סוף", "закінчити", "terminar", "beenden", "bitir", "termina", "zakończ"),
    PAUSE("pause", "пауза", "приостановить", "השהה", "השהיה", "пауза", "pausar", "duraklat", "pausa", "wstrzymaj"),
    RESUME("resume", "возобновить", "חדש פעולה", "відновити", "reanudar", "reprendre", "fortsetzen", "wznów"),
    PLAY("play", "воспроизвести", "играть", "слушать", "נגן", "הפעל שיר", "відтворити", "reproducir", "lire", "abspielen", "oynat", "riproduci", "odtwórz"),
    OPEN("open", "открыть", "פתח", "פתיחה", "відкрити", "abrir", "ouvrir", "öffnen", "apri", "otwórz"),
    CLOSE("close", "закрыть", "סגור", "סגירה", "закрити", "cerrar", "fermer", "schließen", "chiudi", "zamknij"),
    USE("use", "использовать", "использование", "השתמש", "שימוש", "використовувати", "usar", "utiliser", "verwenden", "nutzen", "kullan", "użyj"),
    SHOW("show", "view", "see", "показать", "посмотреть", "смотреть", "הצג", "הראה", "צפה", "показати", "mostrar", "ver", "afficher", "voir", "anzeigen", "göster", "mostra", "pokaż"),
    HIDE("hide", "скрыть", "спрятать", "הסתר", "приховати", "ocultar", "masquer", "ausblenden", "gizle", "nascondi", "ukryj"),
    FOLLOW("follow", "подписаться", "עקוב", "підписатися", "seguir", "suivre", "folgen", "takip et", "segui", "obserwuj"),
    UNFOLLOW("unfollow", "отписаться", "הפסק לעקוב", "הסר עוקב", "відписатися", "dejar de seguir", "entfolgen"),
    FOLLOWING("following", "вы подписаны", "подписки", "עוקב", "в подписках"),
    SUBSCRIBE("subscribe", "оформить подписку", "הירשם כמנוי", "suscribirse", "s'abonner", "abonnieren", "abone ol", "iscriviti", "subskrybuj"),
    UNSUBSCRIBE("unsubscribe", "отменить подписку", "בטל מנוי", "désabonner", "abbestellen"),
    LIKE("like", "нравится", "лайк", "אהבתי", "me gusta", "j'aime", "gefällt mir", "beğen", "mi piace"),
    UNLIKE("unlike", "dislike", "не нравится", "дизлайк", "לא אהבתי", "no me gusta"),
    MUTE("mute", "silence", "без звука", "выключить звук", "השתק", "השתקה", "silenciar", "stummschalten", "sessize al", "wycisz"),
    UNMUTE("unmute", "включить звук", "בטל השתקה", "ביטול השתקה", "со звуком"),
    BLOCK("block", "заблокировать", "חסום", "חסימה", "заблокувати", "bloquear", "bloquer", "blockieren", "engelle", "blocca", "zablokuj"),
    UNBLOCK("unblock", "разблокировать", "בטל חסימה", "ביטול חסימה", "розблокувати", "desbloquear", "débloquer", "entsperren"),
    LOCK("lock", "закрыть на замок", "נעל", "נעילה", "cerrar con llave", "verrouiller", "verriegeln", "kilitle"),
    UNLOCK("unlock", "открыть замок", "בטל נעילה", "שחרר נעילה", "déverrouiller", "entriegeln"),
    PIN("pin", "закрепить", "הצמד", "закріпити", "fijar", "épingler", "anheften"),
    UNPIN("unpin", "открепить", "בטל הצמדה", "відкріпити"),
    ARCHIVE("archive", "в архив", "архивировать", "העבר לארכיון", "archivar", "archiver", "archivieren"),
    UNARCHIVE("unarchive", "из архива", "разархивировать", "הוצא מהארכיון"),
    CONNECT("connect", "подключить", "подключиться", "соединить", "חבר", "התחבר למכשיר", "підключити", "conectar", "connecter", "verbinden", "bağlan", "connetti", "połącz"),
    DISCONNECT("disconnect", "отсоединить", "отключиться", "разъединить", "נתק", "התנתק מהמכשיר", "від'єднати", "desconectar", "déconnecter", "trennen", "bağlantıyı kes", "disconnetti", "rozłącz"),
    LOGIN("log in", "login", "sign in", "войти", "вход", "התחבר", "התחברות", "כניסה", "увійти", "iniciar sesión", "se connecter", "anmelden", "giriş yap", "accedi", "zaloguj"),
    LOGOUT("log out", "logout", "sign out", "log off", "выйти", "выход", "התנתק", "התנתקות", "יציאה", "вийти", "cerrar sesión", "se déconnecter", "abmelden", "çıkış yap", "esci", "wyloguj"),
    SIGNUP("sign up", "register", "create account", "зарегистрироваться", "регистрация", "создать аккаунт", "הרשמה", "הירשם", "зареєструватися", "registrarse", "s'inscrire", "registrieren", "kaydol", "registrati", "zarejestruj"),
    CHECK_IN("check in", "checkin", "clock in", "punch in", "отметиться", "начать смену", "כניסה למשמרת", "start shift"),
    CHECK_OUT("check out", "clock out", "punch out", "закончить смену", "завершить смену", "יציאה ממשמרת", "end shift"),
    JOIN("join", "присоединиться", "вступить", "הצטרף", "приєднатися", "unirse", "rejoindre", "beitreten", "katıl", "unisciti", "dołącz"),
    LEAVE("leave", "exit", "quit", "покинуть", "выйти из группы", "עזוב", "צא", "покинути", "salir", "quitter", "verlassen", "ayrıl", "lascia", "opuść"),
    CALL("call", "dial", "позвонить", "вызов", "набрать", "התקשר", "חייג", "שיחה", "зателефонувати", "llamar", "appeler", "anrufen", "ara", "chiama", "zadzwoń"),
    HANG_UP("hang up", "end call", "завершить звонок", "сбросить звонок", "положить трубку", "נתק שיחה", "colgar", "raccrocher", "auflegen"),
    ANSWER("answer", "ответить", "ענה", "відповісти", "contestar", "répondre", "annehmen", "cevapla", "rispondi", "odbierz"),
    REPLY("reply", "ответ", "השב", "responder", "antworten", "yanıtla"),
    FORWARD("forward", "переслать", "העבר הלאה", "переслати", "reenviar", "transférer", "weiterleiten"),
    SHARE("share", "поделиться", "שתף", "שיתוף", "поділитися", "compartir", "partager", "teilen", "paylaş", "condividi", "udostępnij"),
    COPY("copy", "копировать", "скопировать", "העתק", "копіювати", "copiar", "copier", "kopieren", "kopyala", "copia", "kopiuj"),
    PASTE("paste", "вставить", "הדבק", "вставити", "pegar", "coller", "einfügen", "yapıştır", "incolla", "wklej"),
    CUT("cut", "вырезать", "גזור", "вирізати"),
    UNDO("undo", "отменить действие", "בטל פעולה"),
    REDO("redo", "повторить действие", "בצע שוב"),
    SEARCH("search", "find", "поиск", "найти", "искать", "חיפוש", "חפש", "пошук", "знайти", "buscar", "rechercher", "chercher", "suchen", "ara bul", "cerca", "szukaj"),
    REFRESH("refresh", "reload", "update", "обновить", "רענן", "רענון", "עדכן", "оновити", "actualizar", "actualiser", "aktualisieren", "yenile", "aggiorna", "odśwież"),
    RETRY("retry", "try again", "again", "повторить", "попробовать снова", "еще раз", "נסה שוב", "שוב", "повторити", "reintentar", "réessayer", "erneut versuchen", "tekrar dene", "riprova", "ponów"),
    SKIP("skip", "not now", "later", "maybe later", "пропустить", "не сейчас", "позже", "потом", "דלג", "לא עכשיו", "אחר כך", "пропустити", "пізніше", "omitir", "ahora no", "ignorer", "plus tard", "überspringen", "später", "atla", "salta", "pomiń"),
    UPLOAD("upload", "загрузить на сервер", "выгрузить", "העלה", "העלאה", "вивантажити", "subir", "hochladen", "karşıya yükle", "carica"),
    DOWNLOAD("download", "скачать", "загрузить", "הורד", "הורדה", "завантажити", "descargar", "télécharger", "herunterladen", "indir", "scarica", "pobierz"),
    IMPORT("import", "импорт", "импортировать", "ייבא", "ייבוא"),
    EXPORT("export", "экспорт", "экспортировать", "ייצא", "ייצוא"),
    INSTALL("install", "установить", "התקן", "התקנה", "встановити", "instalar", "installer", "installieren", "yükle", "installa", "zainstaluj"),
    UNINSTALL("uninstall", "удалить приложение", "הסר התקנה", "деинсталлировать", "desinstalar", "désinstaller", "deinstallieren"),
    EXPAND("expand", "show more", "развернуть", "показать еще", "הרחב", "הצג עוד", "розгорнути", "expandir", "développer", "ausklappen"),
    COLLAPSE("collapse", "show less", "свернуть", "כווץ", "הצג פחות", "згорнути", "contraer", "réduire", "einklappen"),
    SELECT("select", "choose", "pick", "check", "выбрать", "отметить", "בחר", "בחירה", "обрати", "вибрати", "elegir", "seleccionar", "choisir", "sélectionner", "auswählen", "wählen", "seç", "seleziona", "wybierz"),
    DESELECT("deselect", "unselect", "uncheck", "снять выбор", "снять отметку", "снять выделение", "בטל בחירה", "désélectionner", "abwählen"),
    MORE("more", "plus", "increase", "higher", "louder", "еще", "больше", "плюс", "увеличить", "громче", "עוד", "יותר", "הגבר", "більше", "más", "mehr", "daha", "di più", "więcej", "+"),
    LESS("less", "minus", "decrease", "lower", "quieter", "меньше", "минус", "уменьшить", "тише", "פחות", "הנמך", "менше", "menos", "moins", "weniger", "az", "meno", "mniej", "-"),
    UP("up", "вверх", "למעלה", "вгору", "arriba", "haut", "hoch", "yukarı", "su", "w górę"),
    DOWN("down", "вниз", "למטה", "abajo", "bas", "runter", "aşağı", "giù", "w dół"),
    LEFT("left", "влево", "налево", "слева", "שמאל", "שמאלה", "ліворуч", "izquierda", "gauche", "links", "sol", "sinistra", "lewo"),
    RIGHT("right", "вправо", "направо", "справа", "ימין", "ימינה", "праворуч", "derecha", "droite", "rechts", "sağ", "destra", "prawo"),
    FIRST("first", "первый", "первая", "первое", "ראשון", "перший"),
    LAST("last", "последний", "последняя", "последнее", "אחרון", "останній"),
    TODAY("today", "сегодня", "היום", "сьогодні", "hoy", "aujourd'hui", "heute", "bugün", "oggi", "dzisiaj", "hoje", "vandaag", "idag", "اليوم"),
    TOMORROW("tomorrow", "завтра", "מחר", "mañana", "demain", "morgen", "yarın", "domani", "jutro"),
    YESTERDAY("yesterday", "вчера", "אתמול", "вчора", "учора", "ayer", "hier", "gestern", "dün", "ieri", "wczoraj", "ontem", "gisteren", "igår", "أمس"),
    MORNING("morning", "утро", "утром", "בוקר", "ранок"),
    EVENING("evening", "вечер", "вечером", "ערב", "вечір"),
    DAY("day", "день", "днем", "יום"),
    NIGHT("night", "ночь", "ночью", "לילה", "ніч"),
    INCOMING("incoming", "входящие", "входящий", "נכנס", "נכנסות", "вхідні"),
    OUTGOING("outgoing", "исходящие", "исходящий", "יוצא", "יוצאות", "вихідні"),
    ARRIVED("arrive", "arrived", "i'm here", "im here", "i arrived", "прибыл", "на месте", "я на месте", "приехал", "הגעתי"),
    DEPARTED("depart", "departed", "left the place", "уехал", "отбыл", "выехал", "יצאתי"),
    PICK_UP("pick up", "picked up", "забрал", "забрать", "אסוף", "אספתי", "איסוף"),
    DROP_OFF("drop off", "deliver", "delivered", "доставить", "доставил", "отдать", "мסור", "מסרתי", "מסירה"),
    BUY("buy", "purchase", "купить", "קנה", "купити", "comprar", "acheter", "kaufen", "satın al", "acquista", "kup"),
    SELL("sell", "продать", "מכור", "продати", "vender", "vendre", "verkaufen", "sat", "vendi", "sprzedaj"),
    ALL("all", "everyone", "everybody", "everything", "все", "всем", "всех", "всё", "הכל", "כולם", "לכולם", "усі", "всі", "усім", "todos", "todo", "tous", "tout", "alle", "alles", "hepsi", "herkes", "tutti", "tutto", "wszystko", "wszyscy"),
    NONE("none", "nobody", "nothing", "ничего", "никто", "никому", "כלום", "אף אחד", "нічого", "ніхто", "ninguno", "aucun", "keine", "hiçbiri", "nessuno", "żaden"),
    PUBLIC("public", "публичный", "открытый", "ציבורי", "публічний"),
    PRIVATE("private", "приватный", "закрытый", "личный", "פרטי", "приватний"),
    READ("read", "mark as read", "прочитано", "прочитать", "נקרא", "סמן כנקרא"),
    UNREAD("unread", "mark as unread", "непрочитанные", "непрочитано", "לא נקרא", "סמן כלא נקרא"),
    ACTIVE("active", "активен", "активно", "активна", "פעיל"),
    INACTIVE("inactive", "неактивен", "неактивно", "неактивна", "לא פעיל"),
    SETTINGS("settings", "preferences", "options", "настройки", "параметры", "הגדרות", "налаштування", "ajustes", "configuración", "paramètres", "réglages", "einstellungen", "ayarlar", "impostazioni", "ustawienia"),
    HOME("home", "main", "главная", "домой", "בית", "ראשי", "головна", "inicio", "accueil", "startseite", "ana sayfa", "strona główna"),
    PROFILE("profile", "account", "профиль", "аккаунт", "учетная запись", "פרופיל", "חשבון", "профіль", "perfil", "cuenta", "profil", "compte", "konto", "hesap", "profilo"),
    MESSAGES("messages", "chats", "сообщения", "чаты", "הודעות", "צ'אטים", "צאטים", "повідомлення", "чати", "mensajes", "nachrichten", "mesajlar", "messaggi", "wiadomości"),
    MESSAGE("message", "сообщение", "הודעה", "повідомлення", "mensaje", "nachricht", "mesaj", "messaggio", "wiadomość"),
    HELP("help", "support", "помощь", "поддержка", "справка", "עזרה", "תמיכה", "допомога", "ayuda", "aide", "hilfe", "yardım", "aiuto", "pomoc"),

    // Things. They have no opposite, they only help when an app speaks another language than during the show.
    MENU(
        "menu", "navigation drawer", "navigation menu", "side menu", "меню", "панель навигации", "меню навигации", "боковое меню", "תפריט", "תפריט ניווט",
        "תפריט הניווט", "меню навігації", "панель навігації", "menú", "panel de navegación", "menú de navegación", "menü", "navigationsmenü",
    ),
    OPTIONS("options", "more options", "параметры", "опции", "ещё параметры", "אפשרויות", "אפשרויות נוספות", "опції", "opciones", "optionen"),
    CAMERA("camera", "take photo", "take a photo", "камера", "сделать фото", "снять фото", "מצלמה", "צלם", "cámara", "caméra", "kamera"),
    PHOTO("photo", "picture", "image", "фото", "фотография", "картинка", "изображение", "תמונה", "foto", "bild", "zdjęcie"),
    PHOTOS("photos", "pictures", "images", "gallery", "фотографии", "галерея", "изображения", "תמונות", "גלריה", "fotos", "galería", "galerie", "bilder"),
    VIDEO("video", "видео", "סרטון", "וידאו", "וידיאו", "відео", "vídeo"),
    VIDEO_CALL(
        "video call", "видеозвонок", "видеовызов", "שיחת וידאו", "відеодзвінок", "videollamada", "appel vidéo", "videoanruf",
        "görüntülü arama", "videochiamata", "chamada de vídeo", "połączenie wideo", "videogesprek", "videosamtal",
    ),
    VOICE_CALL(
        "voice call", "audio call", "аудиозвонок", "голосовой вызов", "голосовой звонок", "שיחה קולית", "שיחת שמע", "голосовий дзвінок", "аудіодзвінок",
        "llamada de voz", "appel vocal", "appel audio", "sprachanruf", "audioanruf", "sesli arama", "chiamata vocale", "chiamata audio", "chamada de voz",
        "połączenie głosowe", "spraakoproep", "röstsamtal",
    ),
    MUSIC("music", "songs", "музыка", "песни", "מוזיקה", "שירים", "музика", "música", "musique", "musik", "müzik"),
    FILE("file", "document", "файл", "документ", "קובץ", "מסמך", "archivo", "fichier", "datei", "dosya", "plik"),
    FILES("files", "documents", "файлы", "документы", "קבצים", "מסמכים", "файли", "archivos", "fichiers", "dateien"),
    FOLDER("folder", "папка", "תיקייה", "תיקיה", "carpeta", "dossier", "ordner", "klasör"),
    ATTACH("attach", "attach file", "attachment", "прикрепить", "прикрепить файл", "вложение", "צרף", "צרף קובץ", "קובץ מצורף", "прикріпити", "adjuntar", "joindre", "anhängen"),
    MAP("map", "карта", "מפה", "mapa", "carte", "karte", "harita", "mappa"),
    PLACE("location", "place", "местоположение", "место", "геопозиция", "מיקום", "מקום", "ubicación", "position", "standort", "konum"),
    ROUTE("route", "directions", "navigate", "маршрут", "в путь", "מסלול", "נווט", "ניווט", "ruta", "itinéraire", "rota"),
    CALENDAR("calendar", "календарь", "לוח שנה", "יומן", "календар", "calendario", "calendrier", "kalender", "takvim"),
    CLOCK("clock", "часы", "שעון", "годинник", "reloj", "horloge", "uhr", "saat"),
    ALARM("alarm", "alarms", "alarm clock", "будильник", "будильники", "שעון מעורר", "שעונים מעוררים", "alarma", "alarme", "wecker"),
    TIMER("timer", "таймер", "טיימר", "temporizador", "minuteur"),
    STOPWATCH("stopwatch", "секундомер", "שעון עצר", "секундомір", "cronómetro", "chronomètre", "stoppuhr"),
    WEATHER("weather", "погода", "מזג אוויר", "מזג האוויר", "tiempo", "météo", "wetter"),
    NOTE("note", "заметка", "פתק", "הערה", "нотатка", "nota", "notiz"),
    NOTES("notes", "заметки", "פתקים", "הערות", "нотатки", "notas", "notizen"),
    REMINDER("reminder", "reminders", "напоминание", "напоминания", "תזכורת", "תזכורות", "recordatorio", "rappel", "erinnerung"),
    TASK("task", "to do", "задача", "дело", "משימה", "завдання", "tarea", "tâche", "aufgabe"),
    TASKS("tasks", "to-do list", "задачи", "дела", "список дел", "משימות", "tareas", "tâches", "aufgaben"),
    CONTACTS("contacts", "people", "контакты", "люди", "אנשי קשר", "אנשים", "контакти", "contactos", "kontakte", "kişiler"),
    FRIENDS("friends", "друзья", "חברים", "друзі", "amigos", "amis", "freunde", "arkadaşlar"),
    FAMILY("family", "семья", "משפחה", "сім'я", "familia", "famille", "familie", "aile"),
    GROUP("group", "группа", "קבוצה", "група", "grupo", "groupe", "gruppe", "grup"),
    CHANNEL("channel", "канал", "ערוץ", "canal", "kanal"),
    CHAT("chat", "чат", "צ'אט", "צאט", "conversation", "беседа", "переписка", "שיחת צ'אט"),
    CHATS("chats", "conversations", "чаты", "беседы", "צ'אטים", "צאטים", "чати"),
    MAIL("mail", "email", "e-mail", "почта", "письмо", "דואר", "אימייל", "דואר אלקטרוני", "пошта", "correo", "courriel"),
    NEWS("news", "новости", "חדשות", "новини", "noticias", "actualités", "nachrichten", "haberler"),
    SPORT("sport", "sports", "спорт", "ספורט", "deporte", "deportes", "spor"),
    STATISTICS("statistics", "stats", "analytics", "статистика", "аналитика", "סטטיסטיקה", "נתונים", "estadísticas", "statistiques", "statistik"),
    INFO("info", "information", "details", "информация", "инфо", "сведения", "подробности", "подробнее", "מידע", "פרטים", "інформація", "información", "détails"),
    ABOUT("about", "о приложении", "о программе", "אודות", "про додаток", "acerca de", "à propos", "über"),
    FEEDBACK("feedback", "отзыв", "обратная связь", "משוב", "відгук", "comentarios"),
    REPORT("report", "отчет", "отчёт", "דוח", "דו״ח", "звіт", "informe", "rapport", "bericht"),
    LANGUAGE("language", "languages", "язык", "языки", "שפה", "שפות", "мова", "idioma", "langue", "sprache", "dil"),
    SOUND("sound", "sounds", "volume", "звук", "звуки", "громкость", "צליל", "צלילים", "עוצמת קול", "sonido", "ton", "ses"),
    NOTIFICATIONS("notifications", "notification", "уведомления", "оповещения", "התראות", "הודעות מערכת", "сповіщення", "notificaciones", "benachrichtigungen", "bildirimler"),
    DISPLAY("display", "дисплей", "экран", "תצוגה", "מסך", "екран", "pantalla", "écran", "bildschirm"),
    BRIGHTNESS("brightness", "яркость", "בהירות", "яскравість", "brillo", "luminosité", "helligkeit"),
    BATTERY("battery", "батарея", "аккумулятор", "סוללה", "батарея", "batería", "batterie", "akku", "pil"),
    STORAGE("storage", "memory", "память", "хранилище", "אחסון", "זיכרון", "сховище", "almacenamiento", "stockage", "speicher"),
    WIFI("wi-fi", "wifi", "вай-фай", "вайфай", "wlan"),
    BLUETOOTH("bluetooth", "блютуз", "בלוטות'"),
    AIRPLANE("airplane mode", "flight mode", "режим полета", "режим полёта", "самолет", "מצב טיסה", "режим польоту", "modo avión", "mode avion", "flugmodus"),
    HOTSPOT("hotspot", "mobile hotspot", "точка доступа", "режим модема", "נקודה חמה", "נקודת גישה", "точка доступу"),
    MOBILE_DATA("mobile data", "cellular data", "мобильные данные", "мобильный интернет", "נתונים סלולריים", "נתונים ניידים", "мобільні дані"),
    SECURITY("security", "безопасность", "защита", "אבטחה", "безпека", "seguridad", "sécurité", "sicherheit"),
    PRIVACY("privacy", "конфиденциальность", "приватность", "פרטיות", "приватність", "privacidad", "confidentialité", "datenschutz"),
    ACCOUNT("account", "аккаунт", "учетная запись", "учётная запись", "חשבון", "обліковий запис", "cuenta", "compte", "konto", "hesap"),
    THEME("theme", "appearance", "тема", "оформление", "внешний вид", "ערכת נושא", "מראה", "tema", "thème", "design"),
    DARK_MODE("dark mode", "dark theme", "night mode", "темная тема", "тёмная тема", "ночной режим", "מצב כהה", "ערכת נושא כהה", "темна тема", "modo oscuro", "mode sombre", "dunkelmodus"),
    ROTATE("auto-rotate", "auto rotate", "rotation", "автоповорот", "поворот экрана", "סיבוב אוטומטי", "автоповорот екрана"),
    QUIET("do not disturb", "не беспокоить", "נא לא להפריע", "не турбувати", "no molestar", "ne pas déranger", "nicht stören"),
    TORCH("flashlight", "torch", "фонарик", "פנס", "ліхтарик", "linterna", "lampe", "taschenlampe"),
    FILTER("filter", "filters", "фильтр", "фильтры", "סינון", "מסנן", "фільтр", "filtro", "filtre"),
    SORT("sort", "sort by", "сортировка", "сортировать", "מיון", "מיין", "сортування", "ordenar", "trier", "sortieren"),
    MICROPHONE("microphone", "voice message", "record voice", "микрофон", "голосовое сообщение", "записать голосовое", "מיקרופון", "הודעה קולית", "мікрофон"),
    FAVOURITES("favorites", "favourites", "add to favorites", "add to favourites", "избранное", "в избранное", "מועדפים", "הוסף למועדפים", "обране", "favoritos", "favoris", "favoriten"),
    HISTORY("history", "история", "היסטוריה", "історія", "historial", "historique", "verlauf", "geçmiş"),
    RECENT("recent", "recents", "недавние", "последние", "אחרונים", "לאחרונה", "нещодавні", "recientes", "récents"),
    WEEK("week", "неделя", "שבוע", "тиждень", "semana", "semaine", "woche"),
    MONTH("month", "месяц", "חודש", "місяць", "mes", "mois", "monat"),
    YEAR("year", "год", "שנה אחת", "рік", "año", "année", "jahr"),
    PASSWORD("password", "пароль", "סיסמה", "סיסמא", "contraseña", "mot de passe", "passwort", "şifre"),
    PHONE("phone", "phone number", "телефон", "номер телефона", "טלפון", "מספר טלפון", "teléfono", "téléphone"),
    NAME("name", "имя", "название", "שם", "ім'я", "nombre", "nom"),
    ADDRESS("address", "адрес", "כתובת", "адреса", "dirección", "adresse"),
    LIBRARY("library", "библиотека", "медиатека", "ספרייה", "ספריה", "бібліотека", "biblioteca", "bibliothèque", "bibliothek"),
    SHIFT("shift", "смена", "משמרת", "зміна", "turno", "schicht"),
    BREAK("break", "take a break", "перерыв", "הפסקה", "перерва", "descanso", "pause machen"),
    EARNINGS("earnings", "my earnings", "заработок", "мой заработок", "доход", "הכנסות", "ההכנסות שלי", "заробіток", "ganancias", "gains"),
    ORDER("order", "заказ", "הזמנה", "замовлення", "pedido", "commande", "bestellung"),
    ORDERS("orders", "my orders", "заказы", "мои заказы", "הזמנות", "ההזמנות שלי", "замовлення", "pedidos", "commandes", "bestellungen"),
    CART("cart", "basket", "корзина", "עגלה", "סל קניות", "кошик", "carrito", "panier", "warenkorb"),
    MONDAY("monday", "mon", "понедельник", "пн", "יום שני", "понеділок"),
    TUESDAY("tuesday", "tue", "вторник", "вт", "יום שלישי", "вівторок"),
    WEDNESDAY("wednesday", "wed", "среда", "ср", "יום רביעי", "середа"),
    THURSDAY("thursday", "thu", "четверг", "чт", "יום חמישי", "четвер"),
    FRIDAY("friday", "fri", "пятница", "пт", "יום שישי", "п'ятниця"),
    SATURDAY("saturday", "sat", "суббота", "сб", "שבת", "субота"),
    SUNDAY("sunday", "sun", "воскресенье", "вс", "יום ראשון", "неділя"),
    ;

    companion object {
        /** Pairs that must never be mixed up. */
        private val pairs: List<Pair<Meaning, Meaning>> = listOf(
            SEND to RECEIVE, SEND to SENT, SAVE to SAVED, SAVE to DELETE, SAVE to DISCARD, SAVE to REMOVE,
            ADD to REMOVE, ADD to DELETE, ADD to ADDED, CREATE to DELETE, EDIT to DELETE,
            NEXT to BACK, NEXT to CANCEL, OK to CANCEL, DONE to CANCEL, YES to NO, YES to CANCEL, OK to NO,
            ACCEPT to DECLINE, ALLOW to DECLINE, APPROVE to DECLINE, ACCEPT to CANCEL, ACCEPT to NO, ALLOW to NO,
            ON to OFF, ONLINE to OFFLINE, START to STOP, START to END, START to PAUSE, RESUME to PAUSE, RESUME to STOP,
            PLAY to PAUSE, PLAY to STOP, START to DONE, OPEN to CLOSE, SHOW to HIDE, FOLLOW to UNFOLLOW,
            FOLLOW to FOLLOWING, UNFOLLOW to FOLLOWING, SUBSCRIBE to UNSUBSCRIBE, FOLLOW to UNSUBSCRIBE,
            SUBSCRIBE to UNFOLLOW, LIKE to UNLIKE, MUTE to UNMUTE, BLOCK to UNBLOCK, LOCK to UNLOCK, PIN to UNPIN,
            ARCHIVE to UNARCHIVE, CONNECT to DISCONNECT, LOGIN to LOGOUT, LOGIN to SIGNUP, LOGOUT to SIGNUP,
            CHECK_IN to CHECK_OUT, JOIN to LEAVE, CALL to HANG_UP, ANSWER to DECLINE, ANSWER to HANG_UP,
            COPY to PASTE, CUT to PASTE, COPY to CUT, UNDO to REDO, UPLOAD to DOWNLOAD, IMPORT to EXPORT,
            INSTALL to UNINSTALL, INSTALL to DELETE, INSTALL to REMOVE, EXPAND to COLLAPSE, SELECT to DESELECT, MORE to LESS, UP to DOWN, LEFT to RIGHT,
            FIRST to LAST, TODAY to TOMORROW, TODAY to YESTERDAY, TOMORROW to YESTERDAY, MORNING to EVENING,
            DAY to NIGHT, INCOMING to OUTGOING, ARRIVED to DEPARTED, PICK_UP to DROP_OFF, BUY to SELL, ALL to NONE,
            PUBLIC to PRIVATE, READ to UNREAD, ACTIVE to INACTIVE, REPLY to FORWARD, SKIP to NEXT, SKIP to OK,
            SKIP to ACCEPT, SKIP to ALLOW, SKIP to YES, CLOSE to OK, CLOSE to NEXT,
        )
        private val opposites: Map<Meaning, Set<Meaning>> = buildMap<Meaning, MutableSet<Meaning>> {
            for ((a, b) in pairs) {
                getOrPut(a) { mutableSetOf() } += b
                getOrPut(b) { mutableSetOf() } += a
            }
        }

        fun areOpposite(a: Meaning, b: Meaning): Boolean = opposites[a]?.contains(b) == true

        private class Phrase(val words: List<String>, val meaning: Meaning)

        private val phrases: Map<String, List<Phrase>> = entries
            .flatMap { m -> m.words.map { Phrase(Clean.words(Clean.text(it)), m) } }
            .filter { it.words.isNotEmpty() }
            .groupBy { it.words.first() }
            .mapValues { (_, v) -> v.sortedByDescending { it.words.size } }

        /** Splits a text into known meanings and other words. The longest known phrase wins. */
        fun read(words: List<String>): Reading {
            val meanings = LinkedHashSet<Meaning>()
            val rest = ArrayList<String>(words.size)
            var i = 0
            while (i < words.size) {
                val hit = phrases[words[i]]?.firstOrNull { p ->
                    p.words.size <= words.size - i && p.words.indices.all { words[i + it] == p.words[it] }
                }
                if (hit == null) {
                    rest += words[i]
                    i++
                } else {
                    meanings += hit.meaning
                    i += hit.words.size
                }
            }
            return Reading(meanings, rest)
        }
    }
}

internal data class Reading(val meanings: Set<Meaning>, val rest: List<String>)
