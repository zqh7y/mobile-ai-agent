package com.zqh7y.showonce.brain

/** What a field asks for when it belongs to the app itself and never to a chat: "Host", "Port", "Weight". */
internal object FormField {
    private val asked = setOf(
        "host", "hostname", "host name", "ip", "ip address", "host or ip", "hostname or ip", "hostname or ip address",
        "domain", "domain name", "url", "web address",
        "website", "server", "server url", "server address", "server name", "port", "port number", "path", "username", "user name", "login",
        "weight", "height", "age", "amount", "price", "quantity", "distance", "temperature", "duration", "width", "length", "depth", "volume", "speed", "year",
        "хост", "имя хоста", "ip адрес", "домен", "адрес сервера", "сервер", "порт", "адрес сайта", "сайт", "имя пользователя", "логин", "вес", "рост",
        "возраст", "сумма", "цена", "количество", "расстояние", "температура", "ширина", "длина", "высота", "глубина", "объем", "объём", "скорость", "год",
        "מארח", "כתובת ip", "שרת", "כתובת השרת", "פורט", "שם משתמש",
        "משקל", "גובה", "גיל", "סכום", "מחיר", "כמות", "מרחק", "טמפרטורה", "רוחב", "אורך", "מהירות", "שנה",
    )
    private val little = setOf("enter", "type", "your", "the", "a", "an", "введите", "ваш", "ваше", "הזן", "הזינו", "הקלד", "optional", "required")

    private val players = setOf(
        "name", "player", "player name", "name of player", "nickname", "nick", "display name", "team name", "username", "имя", "имя игрока", "игрок",
        "никнейм", "ник",
        "название команды",
        "שם", "שם השחקן", "כינוי", "שם הקבוצה", "spielername", "nombre del jugador", "apodo", "nom du joueur", "pseudo", "你的名字", "昵称",
    )
    private val messages =
        WordList(
            "message*", "reply", "comment*", "chat", "write", "сообщени*", "ответ*", "комментари*", "напис*", "הודעה", "תגובה",
            "nachricht", "mensaje", "mensagem",
        )

    /** It says itself what belongs into it, or nothing but a number stands in a field with a name or an example. Then nobody is written to. */
    fun isFilled(look: Look, t: SentText.Typed): Boolean {
        val i = look.screen.nodes.indexOfFirst { it === t.field }.takeIf { it >= 0 } ?: return false
        val said = listOfNotNull(t.field.hint, look.face(i).label, t.field.description).filter(String::isNotBlank)
        if (said.isEmpty() || said.any { s -> Clean.words(Clean.text(s)).let { w -> w.indices.any { messages.lengthAt(w, it) > 0 } } }) return false
        // Whole sentences are for somebody, whatever the field says.
        if (said.any { isOne(it) || asks(it) in players } && Clean.words(t.text).size <= A_NAME) return true
        return t.text.any(Char::isDigit) && t.text.none(Char::isLetter)
    }

    fun isOne(hint: String?): Boolean = asks(hint ?: return false) in asked

    private fun asks(hint: String): String = Clean.words(Clean.text(hint)).filterNot(little::contains).joinToString(" ")

    private const val A_NAME = 2
}
