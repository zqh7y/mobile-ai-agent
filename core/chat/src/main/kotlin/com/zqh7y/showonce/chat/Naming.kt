package com.zqh7y.showonce.chat

import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.brain.Sentences
import com.zqh7y.showonce.brain.onlyLeaves
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task

/** Finds a name for a new task: the app and the most telling button, "Wolt: go online". */
object Naming {
    /** @param taken names of the other tasks. */
    fun suggest(t: Task, taken: Collection<String>): String {
        val telling = telling(t)
        val app = app(t, telling?.first)
        val name = when {
            telling == null -> app
            app == null -> telling.second.replaceFirstChar { it.uppercase() }
            else -> "$app: ${telling.second}"
        }
        return unique(Sentences.short(name ?: "#1", LONGEST), taken)
    }

    /** "Morning", "Morning 2", "Morning 3". */
    fun unique(name: String, taken: Collection<String>): String {
        if (!isTaken(name, taken)) return name
        // "#1" counts itself.
        val base = if (name == "#1") "#" else "$name "
        return generateSequence(2) { it + 1 }.map { "$base$it" }.first { !isTaken(it, taken) }
    }

    fun isTaken(name: String, taken: Collection<String>): Boolean = taken.any { Clean.text(it) == Clean.text(name) }

    /** What the user typed as a name. Quotes around it aren't a part of it. */
    fun tidy(typed: String): String = typed.replace(Regex("\\s+"), " ").trim().trim(*quotes).trim().take(MOST_TYPED)

    /** The step a person would name the task after, and the words for it. */
    private fun telling(t: Task): Pair<Step, String>? {
        // For whom it is done says more than any button.
        t.groups.maxByOrNull { it.members.size }?.let { g ->
            return t.steps.first { it.group == g.id } to people(g.members.map { it.name })
        }
        val steps = t.steps.filterNot { it.sometimes }
        steps.forEachIndexed { i, s ->
            val isPerson =
                s.kind == StepKind.PICK_IN_LIST &&
                    steps.drop(i + 1).takeWhile { !it.isMoving }.any { it.person != null }
            if (isPerson) s.called?.let { return s to it }
        }
        // The last thing that was pressed is what it was all about. What only leads there comes second.
        val named = steps.filter { it.kind in pressing && !it.onlyLeaves && it.called?.let { name -> Clean.text(name) !in usual } == true }
        val best = named.lastOrNull { !it.expected.newScreen } ?: named.lastOrNull()
            // The app may only bring the user to a button that he presses himself.
            ?: steps.lastOrNull { it.kind == StepKind.YOUR_TURN && it.values.yourTurn !in typedByUser && it.called != null }
            ?: return null
        return best to small(checkNotNull(best.called))
    }

    private fun people(names: List<String>): String {
        var some = names
        while (some.size > 1 && some.joinToString(", ").length > MOST_PEOPLE) some = some.dropLast(1)
        return some.joinToString(", ") + if (some.size < names.size) " +${names.size - some.size}" else ""
    }

    private fun app(t: Task, telling: Step?): String? {
        val until = telling?.let { t.steps.indexOf(it) } ?: t.steps.lastIndex
        return (t.steps.take(until + 1).lastOrNull { it.kind == StepKind.OPEN_APP } ?: t.steps.firstOrNull { it.kind == StepKind.OPEN_APP })?.called
    }

    /** "Go online" is "go online" behind the name of the app. "SMS" stays "SMS". */
    private fun small(name: String): String = if (name.length > 1 && name[1].isLowerCase()) name.replaceFirstChar { it.lowercase() } else name

    private val pressing = setOf(StepKind.PRESS, StepKind.HOLD, StepKind.SET_SWITCH, StepKind.PICK_IN_LIST)
    private val quotes = charArrayOf('"', '\'', '“', '”', '„', '«', '»', '‘', '’')

    /** Buttons that every app has. They don't say what a task is about. */
    private val usual = setOf(
        "ok", "done", "save", "next", "continue", "send", "search", "back", "menu", "more", "more options", "close", "yes", "confirm", "apply", "submit",
        "cancel", "open", "navigate up", "home", "add", "allow", "got it",
        "ок", "готово", "сохранить", "далее", "продолжить", "отправить", "поиск", "назад", "меню", "ещё", "еще", "другие параметры", "закрыть", "да",
        "подтвердить", "применить", "отмена", "открыть", "добавить", "перейти вверх", "разрешить", "понятно", "хорошо", "главная",
        "אישור", "שמור", "שמירה", "הבא", "המשך", "שלח", "שליחה", "חיפוש", "חזרה", "תפריט", "עוד", "סגור", "כן", "ביטול", "סיום",
    )

    private const val LONGEST = 40
    private const val MOST_PEOPLE = 26
    private const val MOST_TYPED = 60
}
