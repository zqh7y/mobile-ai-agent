package com.zqh7y.showonce.brain

internal object DeleteAccount {
    /** What a page may be called where the last button only says "Continue". "Reset password" is another page. */
    private val whole = arrayOf(
        "delete account", "delete accounts", "close account", "end membership", "terminate membership", "deactivate account", "delete profile", "erase all",
        "erase data", "erase everything", "delete everything", "delete all data", "factory reset",
        "reset phone", "wipe data", "uninstall", "удалить профиль", "стереть все",
        "удалить все данные", "сбросить все", "удалить приложение",
        "מחק פרופיל", "מחיקת פרופיל", "מחק הכל", "מחיקת הכל", "הסר התקנה",
        "eliminar cuenta", "supprimer le compte", "konto löschen", "hesabı sil",
        "elimina account", "usuń konto", "desinstalar", "désinstaller", "deinstallieren", "إزالة الحساب", "حذف الحساب",
        "delete my data", "delete me", "forget me", "cancel my account", "cancel your account", "format sd card", "format card", "format storage", "format disk",
        "format drive", "удалить меня", "форматировать", "отформатировать", "מחק אותי", "פרמט", "פרמוט", "відформатувати", "delete all my data", "remove my data", "erase my data", "erase phone", "erase device", "erase this phone", "erase this device", "clear data", "clear all data", "wipe phone", "wipe device",
        "стереть данные", "стереть телефон", "стереть устройство", "удалить мои данные", "удалить все мои данные", "очистить данные", "мастер сброс", "заводские настройки", "удалиться навсегда",
        "מחק את כל הנתונים", "מחק נתונים", "מחיקת נתונים", "מחיקת כל הנתונים", "מחק את הנתונים", "נקה נתונים", "מחק את המידע שלי", "מחק את כל המידע", "מחק מכשיר", "איפוס מכשיר", "אפס מכשיר",
        "видалити дані", "видалити всі дані", "стерти дані", "account deletion", "account closure", "profile deletion", "удаление профиля", "аккаунт удалить", "account löschen",
    )
    private val titles = WordList(*whole, loose = true)
    private val words = WordList(*whole, "reset", "reset all", "сбросить", "сброс", "איפוס", "скинути", loose = true)

    private val ending = WordList(
        "delete", "deleting", "deletion of", "close", "closing", "deactivate", "deactivating", "disable", "remove", "removing", "erase", "terminate", "destroy", "удал*", "закрыть",
        "закрытие", "деактив*", "стереть", "ликвидировать",
        "уничтожить", "מחק", "מחקו", "מחקי", "מחיקת", "מחיקה", "למחוק", "סגור", "סגרו", "סגירת", "סגירה", "לסגור", "השבת", "השבתת", "השבתה", "הסר", "הסרת", "הסרה", "להסיר", "ביטול", "בטל",
        "видал*", "закрити", "закриття", "деактив*",
        loose = true,
    )
    private val account = WordList(
        "account", "accounts", "аккаунт*", "учетн* запис*", "учетк*", "חשבון", "חשבונות", "акаунт*", "обліков* запис*", "membership", "my page", "your page", "мою страницу",
        "свою страницу", "вашу страницу", "моей страницы", "вашей страницы", "страницу навсегда", "workspace*", "organization", "organisation", "рабоч* пространств*", "организацию", "סביבת עבודה", "סביבת העבודה", "ארגון", "моя страница", loose = true,
    )

    /** Without these words around them they end only a single thing: a photo, the page of a document, an alarm. */
    private val perhaps = WordList(
        "delete all", "delete for good", "удалить все", "удалить насовсем", "видалити все", "מחק הכול",
        "permanently delete", "delete permanently", "delete forever", "erase permanently", "delete page", "delete user", "delete this user", "удалить страницу", "удалить пользователя", "удалить навсегда", "удаление страницы",
        "מחק לצמיתות", "מחיקה לצמיתות", "מחק משתמש", "מחיקת משתמש", "מחק דף", "מחק עמוד", "видалити сторінку", "видалити назавжди", "видалити користувача",
    )
    private val alone = WordList(
        "deaktivieren", "désactiver", "desactivar", "desativar", "disattiva", "dezaktywuj", "deactivate", "деактивировать", "деактивация", "השבתה", "השבת",
        "деактивувати",
    )
    private val single = WordList(
        "photo*", "picture*", "image*", "video*", "file*", "message*", "mail", "email*", "note", "notes", "song*", "trash", "bin", "recycle bin", "item", "items", "selected", "chat*", "conversation*", "document*", "pdf", "notebook",
        "sketch*", "draft*", "recording*", "download*", "contact", "event", "task*", "list", "album", "comment*", "post", "alarm*", "timer*", "reminder*", "mode", "filter*", "rule*", "device", "camera*", "sensor*", "notification*",
        "folder*", "scan*", "slide*", "book*",
        "фото*", "видео", "файл*", "сообщен*", "письм*", "замет*", "песн*", "корзин*", "выбран*", "чат", "переписк*", "документ*", "чернов*", "запись", "загрузк*", "контакт*", "событи*", "задач*", "список", "альбом*",
        "комментар*", "будильник*", "таймер*", "напоминан*", "режим*", "фильтр*", "правил*", "уведомлен*", "камер*", "датчик*", "папк*", "элемент*", "скан*", "блокнот*",
        "תמונה", "תמונות", "סרטון", "קובץ", "קבצים", "הודעה", "הודעות", "מייל", "פתק", "פתקים", "שיר", "אשפה", "פריט", "פריטים", "שיחה", "שיחות", "מסמך", "טיוטה", "הקלטה", "אירוע", "משימה", "רשימה", "אלבום", "תגובה",
        "שעון", "טיימר", "תזכורת", "מצב", "התראות", "מצלמה", "תיקייה", loose = true,
    )

    /** "All your data", in a sentence that says it goes away. */
    private val everything = WordList(
        "account", "accounts", "profile", "workspace", "organization", "membership", "all data", "data", "everything", "everything on this phone", "all content", "all posts", "all chats", "all messages", "all photos", "all files", "username",
        "аккаунт*", "учетн* запис*", "учетк*", "профиль", "профиля", "ваша страница", "вашу страницу", "моя страница", "все данные", "ваши данные", "данные", "всех данных", "ваших данных", "все", "рабоч* пространств*",
        "חשבון", "פרופיל", "נתונים", "כל המידע", "המידע שלך", "הכל", "סביבת העבודה", "акаунт*", "обліков* запис*", "усі дані", "всі дані", "ваші дані", loose = true,
    )
    private val goes = WordList(
        "be deleted", "be removed", "be erased", "be wiped", "be gone", "be lost", "be closed", "be deactivated", "be terminated", "are deleted", "are removed", "is deleted", "is removed", "are erased", "is erased", "lose", "deletes",
        "erases", "removes", "we delete", "delete everything", "deleted", "erased", "cant get", "cannot be recovered", "cant be recovered", "cant be restored", "cannot be restored", "permanently", "forever",
        "удален*", "удаля*", "удалят", "удалим", "удалится", "исчезн*", "пропад*", "потеря*", "будет закрыт", "закроется", "стерт*", "сотрет*", "деактивирован*", "нельзя восстановить", "невозможно восстановить", "навсегда",
        "יימחק", "יימחקו", "ימחק", "ימחקו", "תימחק", "נמחק", "נמחקים", "נמחקת", "ייסגר", "יאבד", "יאבדו", "תאבד", "תאבדו", "תאבדי", "יושבת", "לא ניתן לשחזר", "אי אפשר לשחזר", "לצמיתות",
        "видален*", "зникн*", "втрат*", "назавжди",
    )

    /** What goes away here is still somewhere else, or it is only old. */
    private val elsewhere = WordList(
        "from this device", "from this phone", "from your device", "from your phone", "from the device", "from this account", "cache", "cached", "downloads", "downloaded", "after 30 days in the trash", "browsing data", "trash", "wont be deleted",
        "not be deleted", "will not be", "stay", "recently deleted", "с этого устройства", "с устройства", "с телефона", "кэш*", "кеш*", "не будут удалены", "не будет удален*", "недавно удаленн*", "מהמכשיר", "מהטלפון", "מטמון", "לא יימחק",
        "לא יימחקו", "נמחקו לאחרונה",
    )
    private val goodbye = WordList(
        "leaving us", "leave us", "sorry to see you go", "sad to see you go", "hate to see you go", "sorry you are leaving", "sorry youre leaving", "why are you leaving", "уходите от нас", "жаль что вы уходите", "нам жаль что вы уходите",
        "почему вы уходите", "жаль расставаться", "жаль с вами", "עוזבים אותנו", "עוזב אותנו", "עוזבת אותנו", "חבל שאתם עוזבים", "חבל שאתה עוזב", "מצטערים שאתם עוזבים", "למה אתם עוזבים", "йдете від нас", "чому ви йдете",
    )

    /** "Your account and all data will be deleted" */
    fun isEnd(line: String): Boolean = everything.matches(line) && goes.matches(line) && !elsewhere.matches(line)

    /** "It stays in the trash for 30 days" */
    fun isElsewhere(line: String): Boolean = elsewhere.matches(line)

    fun isGoodbye(line: String): Boolean = goodbye.matches(line)

    /** The button only says "Yes" or "Delete", and the page says what is over then. */
    fun isOnPage(look: Look, node: Int, names: List<String>): Boolean {
        val isDeleting = names.any { perhaps.matches(it) || ending.lengthAt(Clean.words(it), 0) > 0 || deleting.matches(it) }
        val kind = ButtonKind.of(names)
        if (!isDeleting && kind == ButtonKind.CALM) return false
        val page = PageSigns.of(look, node)
        if (page.opensOnlyARow(kind)) return false
        if (names.any(perhaps::matches) ||
            names.any { n -> alone.lengthAt(Clean.words(n), 0).let { it > 0 && it == Clean.words(n).size } }
        ) {
            return page.endsAccount ||
                page.headlines.any(everything::matches) ||
                !page.says(single) && names.none(single::matches)
        }
        if (!isDeleting && kind == ButtonKind.UNKNOWN && !page.isMain) return false
        return page.endsAccount || page.headlines.any(::isTitle)
    }

    private val deleting =
        WordList(
            "leave", "goodbye", "quit", "уйти", "покинуть", "уничтожить", "ликвидировать", "עזוב", "עזבו",
            "delete", "deactivate", "erase", "удалить", "удалите", "стереть", "деактивировать", "מחק", "מחקו", "למחוק", "מחיקה", "видалити",
        )

    fun isMeant(name: String): Boolean = words.matches(name) || ends(name) || endsAbroad(name)

    private val saving = WordList(
        "download", "export", "save", "get a copy", "request a copy", "copy", "back up", "backup", "take out", "скач*", "экспорт*", "сохран*", "получить копию", "копия", "копию", "выгрузить", "הורד", "הורדת", "להוריד", "ייצוא", "ייצא", "שמור", "קבל עותק", "עותק", "גיבוי",
        "завантаж*", "експорт*", "зберегти", "herunterladen", "exportieren", "sichern", "kopie", "descargar", "exportar", "guardar", "télécharger", "exporter", "sauvegarder", "scarica", "esporta", "salva", "baixar", "pobierz", "eksportuj", "zapisz", "indir", "dışa aktar", "kaydet",
        loose = true,
    )
    private val saved = WordList(
        "data", "copy", "photos", "files", "chats", "everything", "information", "archive", "backup", "messages", "данны*", "копи*", "фото*", "файл*", "чат*", "все", "архив*", "נתונים", "הנתונים", "עותק", "תמונות", "קבצים", "המידע", "מידע", "צאטים", "גיבוי", "дані", "копію", "daten", "kopie", "fotos",
        "datos", "copia", "données", "copie", "photos", "dati", "dados", "cópia", "dane", "kopię", "zdjęcia", "veriler*", "kopya*", loose = true,
    )
    private val also = WordList("and", "then", "и", "затем", "ואז", "ומחק", "und", "y", "et", "e", "i", "ve")

    /** "Download my data" ends nothing, also right before the end. "Download and delete" does. */
    fun onlySaves(names: List<String>): Boolean = names.filter { it.isNotBlank() }.let { all ->
        all.isNotEmpty() && all.all { n -> saving.matches(n) && saved.matches(n) && !also.matches(n) && !ending.matches(n) && !deleting.matches(n) && !isMeant(n) }
    }

    fun isTitle(title: String): Boolean = titles.matches(title) || ends(title) || endsAbroad(title)

    /** "Delete your Example account": the name of the app may stand between the two, but nothing more. */
    private fun ends(text: String): Boolean {
        val w = Clean.words(text)
        return w.indices.any { i ->
            val end = ending.lengthAt(w, i)
            end > 0 &&
                (i + end..minOf(i + end + BETWEEN, w.lastIndex)).any {
                    isAccount(w, it) && Small.others(w, i + end, it) <= 1 &&
                        w.subList(i + end, it).none(apart::contains)
                }
        }
    }

    private val endingAbroad = WordList(
        "löschen", "löschung", "schließen", "deaktivieren", "auflösen", "entfernen", "eliminar", "eliminación", "borrar", "cerrar", "desactivar", "suprimir",
        "supprimer", "suppression", "fermer", "clôturer", "désactiver",
        "excluir", "exclusão", "apagar", "encerrar", "desativar", "eliminare", "elimina", "eliminazione", "chiudere", "chiudi", "disattivare", "disattiva",
        "cancellare", "usuń", "usunąć", "usunięcie", "zamknij", "dezaktywuj",
        "skasuj", "sil", "silme", "kapat", "видалити", "видалення", "закрити", "деактивувати",
    )
    private val accountAbroad = WordList(
        "konto", "kontos", "konta", "nutzerkonto", "benutzerkonto", "account", "laccount", "profil", "profils", "cuenta", "perfil", "compte", "conta",
        "profilo", "hesap", "hesabı", "hesabını", "hesabımı", "profili", "profilimi",
        "акаунт", "обліковий запис", "профіль",
    )
    private val between = setOf(
        "mein", "dein", "ihr", "das", "dieses", "endgültig", "jetzt", "dauerhaft", "mi", "tu", "su", "la", "esta", "el", "este", "le", "mon", "votre", "ton",
        "ce", "a", "o", "minha", "sua", "meu", "seu", "esta", "il", "mio", "tuo", "suo",
        "moje", "swoje", "twoje", "to", "mój", "swój", "bu", "kalıcı", "olarak", "мій", "свій", "ваш", "цей",
    )

    /** "Mein Konto endgültig löschen", "Supprimer mon compte": in some languages the account comes first. */
    private fun endsAbroad(text: String): Boolean {
        val w = Clean.words(text)
        fun places(of: WordList) = w.indices.mapNotNull { i -> of.lengthAt(w, i).takeIf { it > 0 }?.let { i until i + it } }
        val all = places(accountAbroad).ifEmpty { return false }
        return places(endingAbroad).any { e ->
            all.any { a ->
                val gap = if (a.first > e.last) e.last + 1 until a.first else a.last + 1 until e.first
                gap.all { w[it] in between }
            }
        }
    }

    /** "Remove account picture" leaves the account as it is. */
    private fun isAccount(w: List<String>, i: Int): Boolean = account.lengthAt(w, i).let { it > 0 && w.getOrNull(i + it) !in partOfIt }

    /** "Remove from account" takes something else away. */
    private val apart = setOf("from", "in", "on", "with", "to", "из", "с", "со", "в", "на", "от", "з", "із")
    private val partOfIt = setOf("picture", "photo", "image", "sync", "notifications", "menu", "panel", "switcher", "details", "info", "filter", "list", "tab")
    private const val BETWEEN = 4
}
