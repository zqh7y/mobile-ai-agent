package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Role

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
        val i = nodeOf(look, t) ?: return false
        val said = listOfNotNull(t.field.hint, look.face(i).label, t.field.description).filter(String::isNotBlank)
        if (said.isEmpty() || says(said)) return false
        // Whole sentences are for somebody, whatever the field says.
        if (said.any { isOne(it) || asks(it) in players } && Clean.words(t.text).size <= A_NAME) return true
        return t.text.any(Char::isDigit) && t.text.none(Char::isLetter)
    }

    /** One of several is chosen here, not written: an arrow in it opens the list, and the arrow is told as something that is on or off. */
    fun isPicker(look: Look, field: Int): Boolean {
        val nodes = look.screen.nodes
        val box = nodes[field].box
        if (says(listOfNotNull(nodes[field].hint, nodes[field].description))) return false
        val around = look.screen.children(field).toList() + nodes[field].parent.let { if (it < 0) emptyList() else look.screen.children(it).toList() }
        return around.any { c ->
            c != field &&
                nodes[c].let { (it.role == Role.SWITCH || it.role == Role.PICKER) && it.visible && it.box.width * 3 <= box.width && box.contains(it.box) }
        }
    }

    fun hintOf(look: Look, t: SentText.Typed): String? = t.field.hint ?: nodeOf(look, t)?.let { look.face(it).label } ?: t.field.description

    /** A list with something written in it lies above the field and doesn't hold it, like the messages of a chat. A form scrolls with its fields. */
    fun isBelowLines(look: Look, t: SentText.Typed): Boolean {
        val s = look.screen
        val field = nodeOf(look, t) ?: return true
        return s.nodes.indices.any { i ->
            val n = s.nodes[i]
            (n.scrollable || n.role.holdsRows) && look.visible(i) && !s.isAbove(i, field) && n.box.centerY < t.field.box.top &&
                n.box.height * LIST >= s.height && s.below(i).any { !s.nodes[it].text.isNullOrBlank() }
        }
    }

    private fun nodeOf(look: Look, t: SentText.Typed): Int? = look.screen.nodes.indexOfFirst { it === t.field }.takeIf { it >= 0 }

    fun isOne(hint: String?): Boolean = asks(hint ?: return false) in asked

    private fun says(said: List<String>): Boolean = said.any { s -> Clean.words(Clean.text(s)).let { w -> w.indices.any { messages.lengthAt(w, it) > 0 } } }

    private fun asks(hint: String): String = Clean.words(Clean.text(hint)).filterNot(little::contains).joinToString(" ")

    private const val A_NAME = 2

    /** A list is at least this part of the page. */
    private const val LIST = 6
}
