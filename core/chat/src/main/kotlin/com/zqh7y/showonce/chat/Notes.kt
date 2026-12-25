package com.zqh7y.showonce.chat

import com.zqh7y.showonce.brain.Learner
import com.zqh7y.showonce.brain.TaskLine
import com.zqh7y.showonce.brain.onlyLeaves
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.TimePlan

/** What the pages say about a task the same way as the chat. */
object Notes {
    /** The small note on a stripe: "6 steps, every day 8:00". The parts are written one after the other with a comma. */
    fun of(t: Task, plan: TimePlan?): List<Words> = listOfNotNull(Words(Text.NOTE_STEPS, Arg.Count(count(t))), plan?.takeIf { it.on }?.let(::time))

    /** As many as the run counts: "3 of 6". */
    fun count(t: Task): Int = t.counted.size

    /** Which step a line begins with, counted the same way. Null for what only pops up sometimes. */
    fun number(t: Task, line: TaskLine): Int? {
        val index = when (line) {
            is TaskLine.One -> line.index
            is TaskLine.Group -> line.index
        }
        val first = t.steps.getOrNull(index)?.takeUnless { it.sometimes } ?: return null
        return t.counted.indexOfFirst { it.step.id == first.id } + 1
    }

    fun time(p: TimePlan): Words {
        val time = Arg.Time(p.minute)
        return when (p.repeat) {
            Repeat.DAILY -> Words(Text.NOTE_DAILY, time)
            Repeat.DAYS -> Words(Text.NOTE_DAYS, Arg.Days(p.days), time)
            Repeat.ONCE -> Words(Text.NOTE_ONCE, Arg.Day(p.date.orEmpty()), time)
        }
    }

    /** The circled words on the page of a task. */
    fun choices(t: Task, plan: TimePlan?): List<Choice> = listOfNotNull(
        choice(Text.RUN, Act.Run(t.id)),
        choice(Text.WHEN_WORD, Act.AskWhen(t.id)),
        choice(Text.REMOVE_TIME, Act.RemoveTime(t.id)).takeIf { plan?.on == true },
        choice(Text.RENAME, Act.AskName(t.id)),
        wrong(t),
        choice(Text.DELETE, Act.AskDelete(t.id)),
    )

    /** "That was wrong". Only when the task has learned something. */
    private fun wrong(t: Task): Choice? {
        val last = Learner.last(t) ?: return null
        val act = Act.Unlearn(t.id, last.learnedAt)
        return last.called?.let { choice(Text.THAT_WAS_WRONG, act, Arg.Name(it)) } ?: choice(Text.THAT_WAS_WRONG_NAMELESS, act)
    }

    /** What can be done with one pressed line of the page of a task. Only what really works for it. */
    fun choices(t: Task, line: TaskLine): List<Choice> = when (line) {
        is TaskLine.One -> t.steps.getOrNull(line.index)?.let { forStep(t, it) }.orEmpty()
        is TaskLine.Group -> forGroup(t, line)
    }

    private fun forStep(t: Task, s: Step): List<Choice> = listOfNotNull(
        choice(Text.SHOW_THIS_AGAIN, Act.ShowAgain(t.id, s.id)).takeIf { canShowAgain(s) },
        choice(Text.CHANGE_TEXT, Act.AskText(t.id, s.id)).takeIf { types(s) },
        choice(Text.ASK_EACH_TIME, Act.Settle(t.id, s.id, Answer.ASK_TEXT)).takeIf { types(s) && !s.values.askText },
        choice(Text.ADD_AFTER, Act.AddAfter(t.id, s.id)).takeIf { !s.sometimes },
        choice(Text.I_DO_THIS, Act.Settle(t.id, s.id, Answer.USER_PRESSES)).takeIf { Edits.canLeaveToUser(s) },
        choice(Text.YOU_DO_THIS, Act.Settle(t.id, s.id, Answer.APP_PRESSES)).takeIf { Edits.canGiveBack(s) },
        choice(Text.REMOVE, Act.AskRemove(t.id, s.id)).takeIf { Edits.canRemove(t, s.id) },
    )

    private fun forGroup(t: Task, line: TaskLine.Group): List<Choice> {
        val steps = t.steps.filter { it.group == line.id }
        val group = t.groups.firstOrNull { it.id == line.id }
        if (steps.isEmpty() || group == null) return emptyList()
        val type = steps.singleOrNull(::types)
        // One line stands for several steps, so each of them says which one it is.
        val again = steps.filter(::canShowAgain).map { s ->
            choice(Text.SHOW_STEP_AGAIN, Act.ShowAgain(t.id, s.id), Arg.Number(t.counted.indexOfFirst { it.step.id == s.id } + 1))
        }
        return again + listOfNotNull(
            type?.let { choice(Text.CHANGE_TEXT, Act.AskText(t.id, it.id)) },
            type?.takeIf { !it.values.askText }?.let { choice(Text.ASK_EACH_TIME, Act.Settle(t.id, it.id, Answer.ASK_TEXT)) },
            choice(Text.ADD_SOMEONE, Act.AddAfter(t.id, steps.last().id)),
        ) + group.members.map { choice(Text.REMOVE_NAME, Act.AskRemovePerson(t.id, line.id, it.name), Arg.Name(it.name)) }
    }

    private fun types(s: Step): Boolean = s.kind == StepKind.TYPE && s.doer == Doer.APP

    /** Every person of a group has a row of his own, so one press can't be shown for all of them. */
    fun canShowAgain(s: Step): Boolean = !s.sometimes && (s.group == null || s.kind != StepKind.PICK_IN_LIST && !s.onlyLeaves)
}

/** Yellow is only for what makes the phone act. */
internal fun choice(text: Text, act: Act, vararg args: Arg): Choice =
    Choice(Words(text, *args), act, acts = act is Act.Run || act is Act.GoOn || act is Act.StartOver)
