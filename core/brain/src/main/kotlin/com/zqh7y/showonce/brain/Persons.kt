package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.Look.Companion.usable
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind

/**
 * A right message to the wrong person is a wrong press. Everything that is typed or sent after a person was
 * picked from a list carries that person's name, and is only done when the name is in the title of the open chat.
 */
object Persons {
    /** Who gets what is typed or sent on this screen: the name of the row that led here, as the title writes it. */
    fun whose(look: Look, before: List<Step>): String? {
        val pick = before.lastOrNull { it.kind in ending || it.onlyLeaves || it.kind == StepKind.PICK_IN_LIST && it.expected.newScreen } ?: return null
        val name = pick.mark?.row?.name
        if (pick.kind != StepKind.PICK_IN_LIST || name == null) return null
        if (isOpen(look, name)) return name
        // The list says "Anna", the chat says "My Annie". Then the title has to say the same next time.
        return titles(look).firstOrNull { t -> t.any(Char::isLetter) }
    }

    private val ending = setOf(StepKind.OPEN_APP, StepKind.HOME)

    /** Is [name] written in the title of what is open right now? */
    fun isOpen(look: Look, name: String): Boolean = titles(look).any { holds(it, name) }

    /** What a person would read as the title of this page. */
    private fun titles(look: Look): List<String> {
        val s = look.screen
        val written = s.nodes.indices.filter { i ->
            val n = s.nodes[i]
            look.visible(i) && !n.editable && n.box.top < s.height * TITLE_PART && look.rowOf(i) == null
        }.sortedBy { s.nodes[it].box.top / 40 }.mapNotNull { s.nodes[it].text.usable() ?: s.nodes[it].description.usable() }
        return (written + listOfNotNull(s.title) + s.paneTitles + s.windows.filter { it.active }.mapNotNull { it.title }).distinct()
    }

    /** The whole name, not a part: "Anna" is not the chat with "Anna K". A status after the name is fine. */
    private fun holds(title: String, name: String): Boolean {
        val t = Label(title)
        val n = Label(name)
        if (t.isEmpty || n.isEmpty) return false
        if (t.clean == n.clean) return true
        val at = t.clean.indexOf(n.clean)
        if (at < 0) return false
        val before = t.clean.substring(0, at)
        val after = t.clean.substring(at + n.clean.length)
        // The name has to end where a word ends: "Dan" is not "Dana".
        if (before.lastOrNull()?.isLetterOrDigit() == true || after.firstOrNull()?.isLetterOrDigit() == true) return false
        // "Anna, online" is Anna. "Anna, Ben" is a group and "Anna (work)" is somebody else.
        return onlyStatus(before) && onlyStatus(after)
    }

    private fun onlyStatus(part: String): Boolean =
        Clean.words(Numbers.without(part)).filter { it.any(Char::isLetterOrDigit) }.all { it in around }

    private const val TITLE_PART = 0.2f

    /** Words apps write around a name. */
    private val around = setOf(
        "chat", "with", "online", "offline", "conversation", "to", "from", "message", "typing", "last", "seen", "recently", "profile", "photo",
        "picture", "open",
        "contact", "info", "active", "now", "today", "yesterday", "at", "ago", "min", "minutes", "hour", "hours", "am", "pm", "чат", "с", "в",
        "сети", "был", "была", "недавно", "онлайн", "сообщение", "кому", "для", "профиль", "фото", "печатает",
        "сегодня", "вчера", "назад", "мин", "минут", "минуту", "минуты", "час", "часа", "часов", "только", "что", "היום", "אתמול", "לפני", "נראה",
        "נראתה", "לאחרונה",
        "צ'אט", "צאט", "עם", "מחובר", "מחוברת", "שיחה", "אל", "פרופיל", "תמונת", "מקליד", "מקלידה",
    )
}
