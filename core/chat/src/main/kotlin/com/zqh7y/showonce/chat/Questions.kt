package com.zqh7y.showonce.chat

import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.brain.WordList
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.YourTurnReason
import java.time.LocalDate

/** The few things that have to be clear after a show. Everything else gets the safest answer. */
object Questions {
    /** For one task. */
    const val MOST = 3

    /** So many buttons in one question can still be read. */
    private const val MOST_NAMES = 3

    /** @property task already with the safest answer to every question, so it is right even if nobody ever answers. */
    class Open(val task: Task, val ask: List<Ask>)

    /** @param new ids of the steps that were just shown. */
    fun about(t: Task, new: Set<String>, today: LocalDate, now: Long): Open {
        val doubts = doubts(t, new)
        val all = t.steps.filter { it.id in new && !isOpen(it) }.mapNotNull { s -> about(t, s, today)?.let { Ask(s.id, it) } } + doubts.ask
        val order = t.steps.withIndex().associate { (i, s) -> s.id to i }
        val chosen = all.sortedBy { it.about.ordinal }.take(MOST).toSet()
        val safe = all.filter { it.about == About.DELETE }.fold(doubts.task) { task, a -> Edits.answer(task, a.stepId, Answer.USER_PRESSES, now) ?: task }
        return Open(safe, all.sortedBy { order[it.stepId] }.filter { it in chosen })
    }

    /** The page spoke of money or of an end, and he hasn't said anything about it yet. */
    private fun isOpen(s: Step): Boolean = s.doer == Doer.APP && !s.sometimes && s.doubt?.let { it.open.isNotEmpty() && !it.asked } == true

    /** One question for all of these steps, after a show and after a run. If there are too many, the last ones just stay his. */
    fun doubts(t: Task, among: Set<String>): Open {
        val all = t.steps.filter { it.id in among && isOpen(it) }
        if (all.isEmpty()) return Open(t, emptyList())
        // The board of a game has no names, and he knows what he pressed there. So the question says how many there are. Nobody could
        // answer for a button he isn't told about.
        val called = all.mapNotNull { it.called }.distinct()
        val names = called.take(MOST_NAMES)
        val about = all.filter { if (it.called == null) called.size <= MOST_NAMES else it.called in names }
        val asked = about.mapTo(LinkedHashSet()) { it.id }
        return Open(Edits.doubts(t, all.mapTo(HashSet()) { it.id }, asked), listOf(Ask(asked.first(), About.COSTS)))
    }

    /** The steps that the question is about. */
    internal fun doubted(t: Task): List<Step> = t.steps.filter { s -> s.doubt?.let { it.asked && it.open.isNotEmpty() } == true }

    private fun about(t: Task, s: Step, today: LocalDate): About? {
        if (s.doer != Doer.APP || s.sometimes) return null
        return when (s.kind) {
            StepKind.TYPE -> About.TEXT.takeIf { !s.values.askText && !s.values.text.isNullOrBlank() && !isDifferentForEach(t, s) }

            // Whoever pressed the fifth one didn't mean "whatever is first".
            StepKind.PICK_IN_LIST -> About.ROW.takeIf {
                s.group == null && s.mark?.row?.let { it.position == 0 && it.name != null } == true &&
                    !s.values.byPosition
            }

            StepKind.PICK_DATE -> About.DATE.takeIf { s.values.date == today.toString() }

            StepKind.SET_SWITCH -> About.SWITCH.takeIf { s.values.switchOn != null }

            else -> About.DELETE.takeIf { s.once && deletes(s.mark) }
        }
    }

    private fun isDifferentForEach(t: Task, s: Step): Boolean = t.groups.any { g -> g.members.any { s.id in it.texts } }

    private fun deletes(m: Mark?): Boolean {
        if (m == null) return false
        val names = listOfNotNull(m.text, m.description, m.title, m.label)
        if (names.any { words.matches(Clean.text(it)) }) return true
        val id = m.viewId?.substringAfterLast('/')?.lowercase() ?: return false
        return names.isEmpty() && ids.any { it in id }
    }

    /** The question in words, with its two answers. Null when the step isn't there any more. */
    fun ask(t: Task, a: Ask): Pair<Words, List<Choice>>? {
        val s = t.steps.firstOrNull { it.id == a.stepId } ?: return null
        fun choice(text: Text, answer: Answer, vararg args: Arg) = Choice(Words(text, *args), Act.Settle(t.id, s.id, answer))
        return when (a.about) {
            About.TEXT -> Words(Text.Q_TEXT, Arg.Name(s.values.text.orEmpty())) to
                listOf(choice(Text.SAME_TEXT, Answer.SAME_TEXT), choice(Text.ASK_ME, Answer.ASK_TEXT))

            About.ROW -> {
                val name = Arg.Name(s.mark?.row?.name.orEmpty())
                Words(Text.Q_LIST, name) to listOf(choice(Text.ALWAYS, Answer.THIS_ROW, name), choice(Text.THE_FIRST, Answer.FIRST_ROW))
            }

            About.SWITCH -> {
                val on = s.values.switchOn != false
                val name = s.called ?: return null
                Words(if (on) Text.Q_SWITCH_ON else Text.Q_SWITCH_OFF, Arg.Name(name)) to listOf(
                    if (on) choice(Text.SWITCH_ON, Answer.SWITCH_ON) else choice(Text.SWITCH_OFF, Answer.SWITCH_OFF),
                    choice(Text.FLIP, Answer.FLIP),
                )
            }

            About.DATE -> {
                val day = Arg.Day(s.values.date ?: return null)
                Words(Text.Q_DATE, day, day) to listOf(choice(Text.ALWAYS_DAY, Answer.THIS_DATE, day), choice(Text.TODAY, Answer.TODAY))
            }

            About.COSTS -> {
                val all = doubted(t)
                if (s !in all) return null
                val names = all.mapNotNull { it.called }.distinct()
                val nameless = all.count { it.called == null }
                val words = when {
                    names.isEmpty() && nameless == 1 -> Words(Text.Q_COSTS_NAMELESS)
                    names.isEmpty() -> Words(Text.Q_COSTS_PLACES, Arg.Count(nameless))
                    nameless > 0 -> Words(Text.Q_COSTS_AND_PLACES, Arg.Names(names), Arg.Count(nameless))
                    names.size == 1 -> Words(Text.Q_COSTS, Arg.Name(names.single()))
                    else -> Words(Text.Q_COSTS_MANY, Arg.Names(names))
                }
                words to listOf(choice(Text.COSTS, Answer.COSTS), choice(Text.COSTS_NOTHING, Answer.COSTS_NOTHING))
            }

            About.DELETE -> {
                val words = s.called?.let { Words(Text.Q_DELETE, Arg.Name(it)) } ?: Words(Text.Q_DELETE_NAMELESS)
                words to listOf(choice(Text.APP_PRESSES, Answer.APP_PRESSES), choice(Text.USER_PRESSES, Answer.USER_PRESSES))
            }
        }
    }

    /** What stays with the user because it pays for something. It isn't asked, only said. */
    fun money(steps: List<Step>): List<Words> = steps.filter { it.values.yourTurn == YourTurnReason.MONEY }.map { it.called }.distinct()
        .map { name -> if (name == null) Words(Text.MONEY_NAMELESS) else Words(Text.MONEY, Arg.Name(name)) }

    private val words = WordList(
        "delete*", "remove", "erase", "trash", "discard",
        "удал*", "стереть", "убрать", "корзин*", "очистить", "видал*", "прибрати",
        "מחק", "מחיקה", "הסר", "הסרה",
        "eliminar", "borrar", "supprimer", "löschen", "entfernen", "sil", "elimina", "usuń",
    )
    private val ids = listOf("delete", "remove", "trash", "erase")
}
