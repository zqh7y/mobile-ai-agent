package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.Look.Companion.usable
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind

/**
 * A right message to the wrong person is a wrong press. Everything that is typed or sent after a person was
 * picked from a list carries that person's name, and is only done when the name is in the title of the open chat.
 */
object Persons {
    /**
     * Who gets what is typed or sent on this screen: the name of the row that led here, as the title writes it.
     * @param hash with it, words that stood on the page with the list are known. They are no person's name either
     * @param known titles that already stood there before a blind press. They fit every chat of the app
     */
    fun whose(look: Look, before: List<Step>, hash: WordHash? = null, known: Set<String> = emptySet()): String? {
        val place = before.indexOfLast { isBlind(it) }
        val left = before.indexOfLast { ends(look, it) }
        // Behind a mere place anybody can be tomorrow. Then only the title of this page says whose it is, and it has to say so every time.
        if (place > left) {
            return whose(look, before.filterNot(::isBlind), hash)?.takeIf { isOpen(look, it) } ?: names(look).firstOrNull { it !in known }
        }
        val pick = before.lastOrNull { ends(look, it) } ?: return null
        val mark = pick.mark ?: return null
        val name = mark.row?.name
        if (pick.kind != StepKind.PICK_IN_LIST || name == null) return null
        if (isOpen(look, name)) return name
        // The list says "Anna", the chat says "My Annie". Then the title has to say the same next time.
        val page = mark.screen.texts + mark.windowTitle
        // If nothing on the page looks like a name, the list has the last word. Then the app asks, and that is better than to trust an arrow.
        return names(look).firstOrNull { t -> hash?.line(t).let { it == null || it !in page } } ?: name
    }

    /**
     * Nobody was picked: the app was still in this chat, or a message at the top led to it. Another day another one can be open. So the
     * title of this page has to be the same then, whatever it says.
     */
    fun leftOpen(look: Look, appName: String? = null): String? =
        names(look).firstOrNull {
            appName == null || !Compare.names(it, appName)
        }?.takeUnless { Numbers.without(Clean.text(it)).trim() in everywhere }?.let(::withoutStatus)

    /** What is written at the top of the page. A day, a number or a greeting is another one tomorrow, on the same page. */
    fun heading(look: Look): String? = names(look, windows = false).firstOrNull()?.takeUnless { t ->
        t.any(Char::isDigit) || Months.heading(t) != null || Clean.words(t).any { it in changing }
    }

    /** Is the page called something else than [heading]? Without any name at the top nobody can tell. */
    fun isCalledElse(look: Look, heading: Long, hash: WordHash): Boolean {
        heading(look) ?: return false
        return titles(look).none { hash.line(it) == heading } && heading !in look.print(hash).texts
    }

    /** Messages are written here: a text field in the lower half of the page, or right above the keyboard. */
    fun isChat(look: Look): Boolean = look.screen.let { s ->
        s.nodes.indices.any { i ->
            val n = s.nodes[i]
            n.editable && !n.password && look.visible(i) && !SentText.isSearch(look, i) && n.box.centerY > (s.keyboard?.box?.top ?: s.height) / 2
        }
    }

    /** What was pressed last said nothing about who is behind it: a mere place, or a row whose name the app didn't tell. */
    fun isBehindBlind(look: Look, before: List<Step>): Boolean = before.indexOfLast(::isBlind).let { it >= 0 && it > before.indexOfLast { s -> ends(look, s) } }

    fun isBlind(s: Step): Boolean = s.kind == StepKind.PRESS_PLACE ||
        s.kind == StepKind.PRESS && s.expected.newScreen && s.mark?.let { it.row != null && it.row?.name == null && it.saysNothing } == true

    private fun ends(look: Look, s: Step): Boolean = s.kind in ending || s.onlyLeaves ||
        // List and chat can stand side by side. Then no new page comes, only the title is another one.
        s.kind == StepKind.PICK_IN_LIST && (s.expected.newScreen || s.mark?.row?.name?.let { isOpen(look, it) } == true)

    /** The titles of the page itself and of its windows, without what is written on it. */
    fun windowTitles(look: Look): Set<String> = look.screen.let { s ->
        (listOfNotNull(s.title) + s.paneTitles + s.windows.filter { it.active }.mapNotNull { it.title }).toSet()
    }

    private val ending = setOf(StepKind.OPEN_APP, StepKind.HOME)

    /**
     * Is [name] written in the title of what is open right now?
     * @param surely nobody just went there. Then "Anna (2)" may be the second Anna, and not Anna with two new messages
     */
    fun isOpen(look: Look, name: String, surely: Boolean = false): Boolean {
        if (surely && titles(look).any { Compare.onlyByCounter(it, name) }) return false
        val s = look.screen
        if ((listOfNotNull(s.title) + s.paneTitles + s.windows.filter { it.active }.mapNotNull { it.title }).any { holds(it, name) }) return true
        val lines = written(look).let { all -> all.filterNot { slidIn(look, it, all) } }
        // "Back" and "Chats" stand above it or next to it.
        val title = lines.firstOrNull { i -> s.nodes[i].text.usable()?.let(::saysSomething) == true }?.let { s.nodes[it].box }
        return lines.any { i ->
            if (isBelow(look, i, title) || isOnItsOwn(look, i, title)) return@any false
            val isTitle = title != null && s.nodes[i].box.let { it.centerY in title.top..title.bottom || title.centerY in it.top..it.bottom }
            text(look, i)?.let { if (isTitle) holds(it, name) else isExactly(it, name) } == true
        }
    }

    /** A line below the title that can be pressed by itself is a pinned message. Whoever is in the chat decides what it says. */
    private fun isOnItsOwn(look: Look, i: Int, title: Box?): Boolean {
        if (title == null || look.screen.nodes[i].box.top < title.bottom) return false
        val button = look.pressable(i) ?: return false
        return look.screen.nodes[button].box.let { title.centerY !in it.top..it.bottom }
    }

    /** What is written on the page, and not above it: whoever wrote the first message of a group stands right below its title. */
    private fun isBelow(look: Look, i: Int, title: Box?): Boolean {
        val s = look.screen
        val box = s.nodes[i].box
        if (title == null || box.top < title.bottom) return false
        // Web pages often don't say where the messages begin. Then only the line right below the title counts.
        if (s.isInWeb(i) && box.top > title.bottom + title.height) return true
        return s.upwards(i).drop(1).any { up ->
            val n = s.nodes[up]
            (n.scrollable || n.role.holdsRows || n.role == Role.WEB) && n.box.top >= title.bottom - n.box.height / FEW
        }
    }

    /**
     * What could be the name of a person here. An arrow at the top left says "Navigate up" in everybody's chat, and "Call" stands there,
     * too. Whoever took that for the name would find it again at anybody's. Written as a title, "New" or "Edit" is a name of the page.
     */
    private fun names(look: Look, windows: Boolean = true): List<String> = titles(look, windows) { i ->
        val n = look.screen.nodes[i]
        val isWritten = n.text.usable() != null
        // Some apps draw the bar with the name themselves: one wide thing to press, that is only described.
        val isBar = n.box.width > look.screen.width * WIDE
        isWritten && !n.clickable || (isWritten || !n.clickable || isBar) && !isVerb(n.text.usable() ?: n.description)
    }.filter { t -> t.any(Char::isLetter) && !onlyStatus(Clean.text(t)) }

    private fun isVerb(t: String?): Boolean = Label(t).reading.let { it.meanings.isNotEmpty() && it.rest.isEmpty() }

    /** What a person would read as the title of this page. */
    private fun titles(look: Look, windows: Boolean = true, which: (Int) -> Boolean = { true }): List<String> {
        val s = look.screen
        val written = written(look).filter(which).mapNotNull { text(look, it) }
        if (!windows) return written.distinct()
        return (written + listOfNotNull(s.title) + s.paneTitles + s.windows.filter { it.active }.mapNotNull { it.title }).distinct()
    }

    private fun written(look: Look): List<Int> = look.screen.nodes.let { nodes ->
        nodes.indices.filter { i ->
            look.visible(i) && !nodes[i].editable && nodes[i].box.top < look.screen.height * TITLE_PART && look.rowOf(i) == null && text(look, i) != null
        }.sortedBy { nodes[it].box.top / 40 }
    }

    private fun text(look: Look, i: Int): String? = look.screen.nodes[i].let { it.text.usable() ?: it.description.usable() }

    /** A message that slides in at the top: it can be pressed, and it lies on something that was written there before. */
    private fun slidIn(look: Look, i: Int, written: List<Int>): Boolean {
        val s = look.screen
        val banner = look.pressable(i) ?: return false
        val inside = s.upwards(banner).toSet()
        return written.any { it < banner && it !in inside && s.nodes[it].text != null && s.nodes[it].box.intersect(s.nodes[banner].box) != null }
    }

    /** Not only "Back", "Chat" or "2". */
    private fun saysSomething(text: String): Boolean = Label(text).let { t ->
        t.words.any { w -> w.any(Char::isLetter) && w !in around } && !(t.reading.rest.isEmpty() && t.reading.meanings.all { it in aroundTitles })
    }

    private val aroundTitles = setOf(
        Meaning.BACK, Meaning.CLOSE, Meaning.CANCEL, Meaning.DONE, Meaning.EDIT, Meaning.MENU, Meaning.SEARCH, Meaning.CHAT, Meaning.CHATS, Meaning.MESSAGE,
        Meaning.MESSAGES,
        Meaning.CREATE,
    )

    /** Below the title only the name itself counts, like in "To: Anna". In a group "Anna, online" can stand there. */
    private fun isExactly(line: String, name: String): Boolean {
        if (Compare.names(line, name)) return true
        val t = Label(line).name
        val n = Label(name).name
        return n.isNotEmpty() && t.endsWith(n) && t.removeSuffix(n).let { before -> isApart(before.reversed()) && Clean.words(before).all { it in toWhom } }
    }

    /** The whole name, not a part: "Anna" is not the chat with "Anna K". A status after the name is fine. */
    private fun holds(title: String, name: String): Boolean {
        val t = Label(title).name
        val n = Label(name).name
        if (t.isEmpty() || n.isEmpty()) return false
        if (t == n) return true
        val at = t.indexOf(n)
        if (at < 0) return false
        val before = t.substring(0, at)
        val after = t.substring(at + n.length)
        // The name has to end where a word ends: "Dan" is not "Dana".
        if (before.lastOrNull()?.isLetterOrDigit() == true || after.firstOrNull()?.isLetterOrDigit() == true) return false
        // "Anna, online" is Anna. "Anna, Ben" is a group and "Anna (work)" is somebody else.
        return isApart(before.reversed()) && isApart(after) && onlyStatus(before) && onlyStatus(after) && !isPartOfName(after)
    }

    /** "Anna Photo" is somebody who is called Photo. Apps set such words apart: "Anna, profile photo". */
    private fun isPartOfName(after: String): Boolean {
        if (after.takeWhile { !it.isLetterOrDigit() }.any { it != ' ' }) return false
        return Clean.words(after).firstOrNull() in things
    }

    /** Apps put a comma, a dash or brackets between a name and what they add. "Anna." and "Anna!" are other people. */
    private fun isApart(part: String): Boolean = part.takeWhile { !it.isLetterOrDigit() }.all { it in SIGNS }

    private fun onlyStatus(part: String): Boolean =
        Clean.words(ago.replace(Numbers.withoutChanging(part), " ")).filter { it.any(Char::isLetterOrDigit) }.all { it in around }

    /** Any other number belongs to the name: "Anna 2" is not Anna. */
    private val ago =
        Regex(
            "(?<![\\p{L}\\d])\\d{1,3}\\s*(?:min|minutes?|m|h|hours?|days?|мин|минуту|минуты|минут|час|часа|часов|ч|день|дня|дней|דקות|דק|שעות|ימים)(?!\\p{L})",
        )
    private const val SIGNS = " ,:-|/()[]·•\"'«»@#<>~"
    private val toWhom = setOf("chat", "with", "to", "conversation", "message", "чат", "с", "кому", "для", "צאט", "עם", "אל", "שיחה")

    /** Words that are also names of people. */
    private val things = setOf(
        "chat", "conversation", "message", "profile", "photo", "picture", "open", "contact", "info", "min",
        "чат", "сообщение", "профиль", "фото", "мин", "צאט", "צ'אט", "שיחה", "פרופיל", "תמונת",
    )

    /** "Anna, last seen recently" is Anna. */
    private fun withoutStatus(title: String): String {
        val name = title.lineSequence().first().substringBefore(',').trim()
        return if (name.length < title.length && name.any(Char::isLetter) && holds(title, name)) name else title
    }

    /** Below every video the page is called like this. It says nothing about whose it is. */
    private val everywhere = setOf(
        "comments", "replies", "reply", "thread", "conversation", "discussion", "answers",
        "комментарии", "ответы", "ответ", "обсуждение", "ветка", "тред", "беседа",
        "תגובות", "תשובות", "שרשור", "דיון",
    )

    /** Days and greetings. */
    private val changing = setOf(
        "today", "yesterday", "tomorrow", "good", "hello", "hi", "hey", "welcome",
        "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday",
        "сегодня", "вчера", "завтра", "добрый", "доброе", "доброй", "привет", "здравствуйте",
        "понедельник", "вторник", "среда", "четверг", "пятница", "суббота", "воскресенье",
        "היום", "אתמול", "מחר", "בוקר", "ערב", "צהריים", "לילה", "שלום", "היי",
        "ראשון", "שני", "שלישי", "רביעי", "חמישי", "שישי", "שבת",
    )

    private const val WIDE = 0.3f
    private const val TITLE_PART = 0.2f
    private const val FEW = 50

    /** Words apps write around a name. */
    private val around = setOf(
        "chat", "with", "online", "offline", "conversation", "to", "from", "message", "last", "seen", "recently", "profile", "photo",
        "picture", "open",
        "contact", "info", "active", "now", "today", "yesterday", "at", "ago", "min", "minutes", "hour", "hours", "am", "pm", "чат", "с", "в",
        "сети", "был", "была", "недавно", "онлайн", "сообщение", "кому", "для", "профиль", "фото",
        "сегодня", "вчера", "назад", "мин", "минут", "минуту", "минуты", "час", "часа", "часов", "только", "что", "היום", "אתמול", "לפני", "נראה",
        "נראתה", "לאחרונה",
        "צ'אט", "צאט", "עם", "מחובר", "מחוברת", "שיחה", "אל", "פרופיל", "תמונת",
    )
}
