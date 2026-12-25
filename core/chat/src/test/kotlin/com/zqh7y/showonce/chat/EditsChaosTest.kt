package com.zqh7y.showonce.chat

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.Sentences
import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import org.junit.Test
import kotlin.random.Random

/** Many changes one after the other, in any order. The task must stay whole, and a message only ever goes to the one it is for. */
class EditsChaosTest {
    private val people = listOf("Anna", "Ben", "Dana", "Mia", "Noa", "Oleg", "Pavel", "Rita")
    private val texts = listOf("hi", "good morning", "streak")

    private fun show(what: Lab.User.() -> Unit): List<Step> {
        val lab = Lab(people)
        lab.show { open("Chat") }
        return lab.show(fromHome = false, what = what).steps
    }

    private fun first(r: Random): Task {
        val friends = people.shuffled(r).take(r.nextInt(1, 4))
        val text = texts.random(r)
        val shown = Lab(people).show {
            open("Chat")
            friends.forEachIndexed { i, f ->
                tap(f)
                send(text)
                if (i < friends.lastIndex) back()
            }
        }
        val (steps, groups) = Edits.grouped(shown.steps)
        return Task("t1", "Streaks", steps, groups, salt = Lab.SALT)
    }

    private fun change(t: Task, r: Random, now: Long): Pair<String, Task?> {
        val s = t.steps.random(r)
        val friend = people.random(r)
        val text = texts.random(r)
        val list = t.steps.indexOfFirst { it.kind == StepKind.PICK_IN_LIST }.coerceAtLeast(0)
        return when (r.nextInt(9)) {
            0, 1 -> "add $friend: $text" to Edits.insert(
                t,
                null,
                show {
                    tap(friend)
                    send(text)
                },
                list,
                now,
            )

            2 -> "add $friend behind ${s.id}" to Edits.insert(
                t,
                s.id,
                show {
                    tap(friend)
                    send(text)
                },
                list,
                now,
            )

            3 -> "remove ${s.id}" to Edits.remove(t, s.id, now)

            4 -> t.groups.randomOrNull(r).let { g ->
                val m = g?.members?.random(r)?.name.orEmpty()
                "remove $m" to Edits.removePerson(t, g?.id.orEmpty(), m, now)
            }

            5 -> "text of ${s.id}: $text" to Edits.text(t, s.id, text, now)

            6 -> Answer.entries.random(r).let { "$it for ${s.id}" to Edits.answer(t, s.id, it, now) }

            7 -> "write $text instead of ${s.id}" to Edits.replace(
                t,
                s.id,
                show {
                    tap(friend)
                    type(text)
                },
                list,
                now,
            )

            else -> "$friend instead of ${s.id}" to Edits.replace(t, s.id, show { tap(friend) }, list, now)
        }
    }

    private fun check(t: Task, story: String) {
        val ids = t.steps.map { it.id }
        assertWithMessage("every step has its own number\n$story").that(ids.toSet()).hasSize(ids.size)
        val used = t.steps.mapNotNull { it.group }
        assertWithMessage("groups that exist\n$story").that(t.groups.map { it.id }).isEqualTo(used.distinct())
        for (g in t.groups) {
            val at = t.steps.indices.filter { t.steps[it].group == g.id }
            assertWithMessage("${g.id} is in one piece\n$story").that(at).isEqualTo((at.first()..at.last()).toList())
            assertWithMessage("everybody once\n$story").that(g.members.map { it.name }.toSet()).hasSize(g.members.size)
            assertWithMessage("somebody\n$story").that(g.members).isNotEmpty()
        }
        // Whoever is open right now is the one the step is for.
        var open: String? = null
        for (f in t.flat) {
            val s = f.step
            when (s.kind) {
                StepKind.OPEN_APP, StepKind.HOME, StepKind.BACK -> open = null
                StepKind.PICK_IN_LIST -> open = if (s.values.byPosition) Step.THE_ROW else s.mark?.row?.name
                else -> if (open != null && (s.kind == StepKind.TYPE || s.once)) assertWithMessage("for whom is ${f.key}\n$story").that(s.person).isEqualTo(open)
            }
        }
        // The list the user reads can always be made.
        assertWithMessage(story).that(Sentences.of(t)).isNotEmpty()
    }

    /** Runs it, and compares what everybody got with what the steps say. */
    private fun run(t: Task, story: String) {
        val lab = Lab(people)
        val asked = t.steps.filter { it.values.askText }.associate { it.id to "asked" }
        val r = lab.run(RunRequest(t, asked))
        // For whom, and which texts. A text that was typed but not sent waits in the chat with that person.
        val meant = ArrayList<Pair<String, Set<String>>>()
        val drafts = HashMap<String, String>()
        for (f in t.flat) {
            val whom = f.step.person.orEmpty()
            if (f.step.kind == StepKind.TYPE) drafts[whom] = asked[f.step.id] ?: f.step.values.text.orEmpty()
            if (f.step.once) meant += whom to if (whom == Step.THE_ROW) drafts.values.toSet() else setOfNotNull(drafts[whom])
        }
        for ((g, n) in lab.got.groupingBy { it }.eachCount()) {
            val most = meant.count { (whom, texts) -> (whom == g.first || whom == Step.THE_ROW) && g.second in texts }
            assertWithMessage("$r\n$g came too often\n$story").that(n).isAtMost(most)
        }
    }

    @Test
    fun `whatever is changed, the task stays whole and nobody gets what isn't for them`() {
        for (seed in 1..500) {
            val r = Random(seed)
            var t = first(r)
            val story = StringBuilder("seed $seed\nfor ${t.groups.flatMap { g -> g.members.map { it.name } }.ifEmpty { t.steps.mapNotNull { it.mark?.row?.name } }}\n")
            for (i in 1..8) {
                val (what, next) = change(t, r, i.toLong())
                story.append(what).append(if (next == null) " (no)" else "").append('\n')
                t = next ?: continue
                story.append(t.steps.joinToString(" ", "   ", "\n") { s -> "${s.id}:${s.kind}/${s.group.orEmpty()}(${s.person ?: s.mark?.row?.name.orEmpty()})" })
                check(t, story.toString())
            }
            if (t.steps.any { !it.sometimes }) run(t, "$story${Sentences.of(t).joinToString("\n")}")
        }
    }
}
