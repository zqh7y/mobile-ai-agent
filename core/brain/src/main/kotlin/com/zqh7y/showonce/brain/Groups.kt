package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Direction
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Member
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepGroup
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.StepValues
import com.zqh7y.showonce.model.Task
import kotlin.math.hypot

/**
 * Notices that the same few steps repeat for different rows of a list: open Anna, write, send, back, open Ben, write,
 * send, back. Only the row and the text may differ. When in doubt the steps stay as they are.
 */
object Groups {
    private class Found(val start: Int, val size: Int, val times: Int, val tail: Int) {
        val covered: Int get() = size * times + tail
        val end: Int get() = start + covered
    }

    /** Replaces every repeated part by a group. */
    fun group(steps: List<Step>): Pair<List<Step>, List<StepGroup>> {
        val out = ArrayList<Step>()
        val groups = ArrayList<StepGroup>()
        var rest = steps
        while (true) {
            val f = best(rest) ?: break
            out += rest.take(f.start)
            val id = "g${groups.size + 1}"
            val (shared, group) = make(id, rest, f)
            out += shared
            groups += group
            rest = rest.drop(f.end)
        }
        out += rest
        return out to groups
    }

    private fun best(steps: List<Step>): Found? {
        var best: Found? = null
        for (size in 1..(steps.size + 1) / 2) {
            for (start in 0 until steps.size - size) {
                if (steps[start].onlyLeaves || steps[start].kind == StepKind.HOME) continue
                val f = repeatsAt(steps, start, size) ?: continue
                if (best == null || f.covered > best.covered) best = f
            }
        }
        return best
    }

    private fun repeatsAt(steps: List<Step>, start: Int, size: Int): Found? {
        val rows = (0 until size).filter { steps[start + it].kind == StepKind.PICK_IN_LIST }
        if (rows.isEmpty() || start + size + rows[0] >= steps.size) return null
        // It would begin in an open chat, and mix what is done for one with the row of the next one.
        if ((0 until rows[0]).any { steps[start + it].person != null }) return null
        // The chat opens beside the list, so nothing has to come back. Then everything between two rows is done for the first of them.
        val beside = rows.filter { k -> steps.getOrNull(start + size + k)?.let(::isBeside) == true }
        if (beside.size > 1 || beside.isNotEmpty() && rows[0] != 0) return null
        // Sound, and on its page "Do not disturb": one lies inside the other. For several people the list has to come back.
        val part = steps.subList(start, start + size)
        if (part.none {
                it.onlyLeaves || it.kind == StepKind.HOME || it.kind == StepKind.OPEN_APP || it.kind != StepKind.PICK_IN_LIST && it.expected.newScreen
            } &&
            rows.any { part[it].expected.newScreen } && beside.isEmpty()
        ) {
            return null
        }
        var times = 1
        while (start + size * (times + 1) <= steps.size && (0 until size).all { alike(steps[start + it], steps[start + size * times + it]) }) times++
        // The last person often misses the way back to the list, because the show ended there.
        var tail = 0
        val at = start + size * times
        while (tail < size - 1 && at + tail < steps.size && alike(steps[start + tail], steps[at + tail])) tail++
        if (tail > 0 && (at + tail < steps.size || (tail until size).any { !steps[start + it].onlyLeaves })) tail = 0
        val all = times + if (tail > 0) 1 else 0
        if (all < 2) return null
        // One and the same row twice is not "for different people".
        val names = (0 until all).map { t ->
            rows.filter { start + size * t + it < steps.size }.map { Clean.text(steps[start + size * t + it].mark?.row?.name) }
        }
        if (names.distinct().size != all || names.any { n -> n.any { it.isEmpty() } }) return null
        return Found(start, size, times, tail)
    }

    /** The page with the list was still there after the press, and only somebody else's chat stood on it. */
    private fun isBeside(s: Step): Boolean {
        if (s.kind != StepKind.PICK_IN_LIST || !s.expected.newScreen || s.mark?.row?.whole != true) return false
        val a = s.mark?.screen ?: return false
        val b = s.expected.screen ?: return false
        return Reach.isSame(a, b)
    }

    private fun isSamePull(v: StepValues, w: StepValues): Boolean = near(v.x, v.y, w.x, w.y) && near(v.toX, v.toY, w.toX, w.toY) &&
        (v.stood == null) == (w.stood == null) && v.way.size == w.way.size && v.way.indices.all { near(v.way[it].x, v.way[it].y, w.way[it].x, w.way[it].y) }

    /** Brought to the same thing, or to the same place when nothing with a name lies there. */
    private fun isSameTarget(a: Step, b: Step): Boolean {
        val p = a.onto
        val q = b.onto
        if (p == null || q == null) return p == null && q == null && near(a.values.toX, a.values.toY, b.values.toX, b.values.toY)
        return p.viewId == q.viewId && p.row?.name == q.row?.name && p.name == q.name
    }

    private fun near(x: Float?, y: Float?, otherX: Float?, otherY: Float?): Boolean =
        hypot((x ?: 0f) - (otherX ?: 0f), (y ?: 0f) - (otherY ?: 0f)) < SAME_PLACE

    /** The same step, apart from the row and the text. */
    fun alike(a: Step, b: Step): Boolean {
        if (a.kind != b.kind || a.doer != b.doer || a.once != b.once || a.sometimes != b.sometimes) return false
        val x = a.mark
        val y = b.mark
        val v = a.values
        val w = b.values
        when (a.kind) {
            StepKind.OPEN_APP -> return v.appPackage == w.appPackage
            StepKind.BACK, StepKind.HOME -> return true
            StepKind.SWIPE -> return v.swipe == w.swipe && (v.toX == null) == (w.toX == null) && (v.toX == null || isSamePull(v, w))
            StepKind.PRESS_PLACE -> return near(v.x, v.y, w.x, w.y)
            else -> Unit
        }
        if (x == null || y == null || x.packageName != y.packageName || x.role != y.role) return false
        if (a.isCarried != b.isCarried || a.isCarried && !isSameTarget(a, b)) return false
        if (a.kind == StepKind.PICK_IN_LIST) return x.row?.listId == y.row?.listId
        // "Add" beside Milk is not "Add" beside Rye bread. A group remembers only one of them.
        if (!Compare.names(x.row?.name.orEmpty(), y.row?.name.orEmpty()) && x.row?.name != y.row?.name) return false
        if (v.yourTurn != w.yourTurn || v.switchOn != w.switchOn || v.date != w.date || v.askText != w.askText) return false
        if (x.viewId != null && y.viewId != null && x.viewId != y.viewId) return false
        val names = listOf(x.text to y.text, x.description to y.description, x.hint to y.hint)
        val said = names.map { (p, q) -> Compare.texts(p, q) }.filter { it != TextMatch.UNKNOWN }
        if (said.any { it > TextMatch.COUNTER }) return false
        // Nothing is written on it: then the word on the same line says which one it is. Beside a text field or "Send" stand messages.
        val isButton = !a.once && a.kind != StepKind.TYPE && a.kind != StepKind.ENTER
        val p = beside(x)
        val q = beside(y)
        if (said.isEmpty() && isButton && p != null && q != null && p.none { it in q }) return false
        val sameId = x.viewId != null && x.viewId == y.viewId
        val near = hypot(x.place.centerX - y.place.centerX, x.place.centerY - y.place.centerY) < SAME_PLACE
        return said.isNotEmpty() || sameId || near
    }

    private fun beside(m: Mark): List<Long>? = m.neighbours.firstOrNull { it.direction == Direction.LEFT || it.direction == Direction.RIGHT }?.words

    private fun make(id: String, steps: List<Step>, f: Found): Pair<List<Step>, StepGroup> {
        val first = steps.subList(f.start, f.start + f.size)
        val shared = first.mapIndexed { k, s ->
            val same = (k until f.covered step f.size).map { steps[f.start + it] }
            s.copy(mark = s.mark?.let { ofAll(withoutChangingLabel(it, same), same) }, group = id, between = f.tail > 0 && k >= f.tail)
        }
        val people = f.times + if (f.tail > 0) 1 else 0
        val parts = (0 until people).map { t ->
            val from = f.start + f.size * t
            steps.subList(from, minOf(from + f.size, f.end))
        }
        val who = whose(parts)
        return shared to StepGroup(id, parts.map { member(shared, it, who) })
    }

    /** What the page was called and who stood on it is only kept if it was the same for everybody. */
    private fun ofAll(mark: Mark, same: List<Step>): Mark {
        val chips = same.map { it.mark?.chips }
        return mark.copy(
            heading = mark.heading.takeIf { same.mapNotNull { it.mark?.heading }.distinct().size < 2 },
            chosen = mark.chosen.takeIf { same.map { it.mark?.chosen }.distinct().size < 2 },
            came = same.map {
                it.mark?.came
            }.let { all -> if (all.any { it == null }) null else all.filterNotNull().reduce { a, b -> a intersect b }.ifEmpty { null } },
            own = null,
            chips = if (chips.any { it == null }) null else chips.filterNotNull().reduce { a, b -> a intersect b },
        )
    }

    /** Which of the rows is the person? A sticker out of a grid is a row as well, but it is pressed in somebody's chat. */
    private fun whose(parts: List<List<Step>>): Int {
        val rows = parts[0].indices.filter { parts[0][it].kind == StepKind.PICK_IN_LIST }
        val open = rows.filter { k -> parts.none { it.getOrNull(k)?.person != null } }.ifEmpty { rows }
        fun namesAt(k: Int) = parts.map { Clean.text(it.getOrNull(k)?.mark?.row?.name) }
        return open.lastOrNull { namesAt(it).distinct().size == parts.size } ?: open.last()
    }

    /** The step of a group that opens the person. */
    fun whoIn(g: StepGroup, shared: List<Step>): Step? {
        val rows = shared.filter { it.kind == StepKind.PICK_IN_LIST }
        val open = rows.filter { s -> g.members.none { s.id in it.people } }.ifEmpty { rows }
        return open.lastOrNull { s -> g.members.all { it.marks[s.id]?.row?.name == it.name } } ?: open.lastOrNull()
    }

    /** "Seen at 9:41" stood above the field of Anna and "Hi" above the one of Ben. So neither is what the field is called. */
    private fun withoutChangingLabel(mark: Mark, same: List<Step>): Mark =
        if (same.map { Label(it.mark?.label).clean }.distinct().size < 2) mark else mark.copy(label = null, labelWords = emptyList())

    /** @param who the how-manieth step opens the person */
    private fun member(shared: List<Step>, own: List<Step>, who: Int): Member {
        val pairs = shared.zip(own)
        val rows = pairs.filter { (s, _) -> s.kind == StepKind.PICK_IN_LIST }
        return Member(
            name = own.getOrNull(who)?.mark?.row?.name.orEmpty(),
            marks = rows.mapNotNull { (s, o) -> o.mark?.let { s.id to it } }.toMap(),
            texts = pairs.mapNotNull { (s, o) -> o.values.text?.takeIf { it != s.values.text }?.let { s.id to it } }.toMap(),
            people = pairs.mapNotNull { (s, o) -> o.person?.let { s.id to it } }.toMap(),
        )
    }

    /**
     * The user showed one more person for a group. Returns the group with that person, or null when the new steps are
     * something else. Opening the app again and going back at the end don't matter.
     */
    fun join(task: Task, new: List<Step>): Task? {
        val own = new.dropWhile { it.kind == StepKind.OPEN_APP || it.kind == StepKind.HOME }.dropLastWhile { it.onlyLeaves || it.kind == StepKind.HOME }
        if (own.isEmpty()) return null
        for (g in task.groups) {
            val shared = task.steps.filter { it.group == g.id }
            val open = shared.dropWhile { it.kind == StepKind.OPEN_APP }
            val core = open.dropLastWhile { it.onlyLeaves }
            if (core.size != own.size || !core.zip(own).all { (s, o) -> alike(s, o) }) continue
            val m = member(core, own, core.indexOf(whoIn(g, core)))
            if (m.name.isEmpty() || g.members.any { Compare.names(it.name, m.name) }) continue
            return task.copy(groups = task.groups.map { if (it.id == g.id) it.copy(members = it.members + m) else it })
        }
        return null
    }

    private const val SAME_PLACE = 0.05f
}
