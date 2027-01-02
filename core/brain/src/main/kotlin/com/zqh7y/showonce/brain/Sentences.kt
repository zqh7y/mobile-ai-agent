package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Swipe
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.YourTurnReason
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Which sentence a step is told with. The words themselves are in the text files of the app. */
enum class Say {
    OPEN,
    PRESS,
    PRESS_AT,
    PRESS_NEXT_TO,
    PRESS_IN_ROW,
    PRESS_IN_FIRST,
    PRESS_TWICE,
    PRESS_TWICE_AT,
    HOLD,
    HOLD_AT,

    /** Held and brought to something else, or only to another place. */
    CARRY,
    CARRY_AT,

    /** Nothing has a name there: the finger holds something and pulls it along, or it draws. */
    PULL_HELD,
    DRAW,
    TURN_ON,
    TURN_OFF,
    FLIP,
    TYPE,
    TYPE_ASKED,

    /** Every person of a group gets another text. */
    TYPE_EACH,
    PICK,
    PICK_FIRST,
    PICK_NUMBER,
    DATE_TODAY,
    DATE,
    ENTER,
    SWIPE_UP,
    SWIPE_DOWN,
    SWIPE_LEFT,
    SWIPE_RIGHT,
    BACK,
    HOME,
    YOU_PRESS,
    YOU_PRESS_AT,
    YOU_CARRY,
    YOU_TYPE_PASSWORD,
    YOU_TYPE_CODE,
    YOU_TYPE,
    IF_POPS_UP,
}

/** Nine places on a page, for buttons without a name. */
enum class Corner { TOP_LEFT, TOP, TOP_RIGHT, LEFT, MIDDLE, RIGHT, BOTTOM_LEFT, BOTTOM, BOTTOM_RIGHT }

/** One step in plain words. [x] is a name, a text or a date, [row] the row a button belongs to. */
@Serializable
data class StepLine(
    val say: Say,
    val x: String? = null,
    val row: String? = null,
    val corner: Corner? = null,
    val number: Int = 0,
    /** Where something was brought, when a name lies there, or else which part of the page that is. */
    val to: String? = null,
    val toCorner: Corner? = null,
)

/** One line of the list the user reads: a step, or a group of steps for several people. */
@Serializable
sealed interface TaskLine {
    /** [index] is the place in [Task.steps]. */
    @Serializable
    @SerialName("one")
    data class One(val index: Int, val step: StepLine) : TaskLine

    /** "For Anna, Ben and Mia: write 'hi', send". */
    @Serializable
    @SerialName("group")
    data class Group(val index: Int, val id: String, val names: List<String>, val steps: List<StepLine>) : TaskLine
}

object Sentences {
    /** Nothing is left out: also every text that is only for one person. For a task that comes from somebody else. */
    fun inFull(t: Task): List<TaskLine> = of(t).flatMap { line -> if (line is TaskLine.Group) listOf(line) + ownTexts(t, line) else listOf(line) }

    private fun ownTexts(t: Task, line: TaskLine.Group): List<TaskLine> {
        if (line.steps.none { it.say == Say.TYPE_EACH }) return emptyList()
        val typed = t.steps.filter { it.group == line.id && it.kind == StepKind.TYPE && !it.values.askText }
        return t.groups.first { it.id == line.id }.members.map { m ->
            line.copy(names = listOf(m.name), steps = typed.map { StepLine(Say.TYPE, m.texts[it.id] ?: it.values.text) })
        }
    }

    fun of(t: Task): List<TaskLine> {
        val out = ArrayList<TaskLine>()
        var i = 0
        while (i < t.steps.size) {
            val s = t.steps[i]
            val group = s.group?.let { id -> t.groups.firstOrNull { it.id == id } }
            if (group == null) {
                out += TaskLine.One(i, of(s))
                i++
                continue
            }
            val shared = t.steps.drop(i).takeWhile { it.group == group.id }
            // Opening the row of a person and going back to the list are clear from the names.
            val told = shared.filterNot {
                it.onlyLeaves || it.between ||
                    it.kind == StepKind.PICK_IN_LIST && group.members.any { m -> it.id in m.marks }
            }
            val lines = told.map { step ->
                val texts = group.members.map { it.texts[step.id] ?: step.values.text }.distinct()
                when {
                    step.kind != StepKind.TYPE || step.values.askText -> of(step)
                    texts.size > 1 -> StepLine(Say.TYPE_EACH)
                    else -> of(step.copy(values = step.values.copy(text = texts.single())))
                }
            }
            out += TaskLine.Group(i, group.id, group.members.map { it.name }, lines)
            i += shared.size
        }
        return out
    }

    fun of(s: Step): StepLine {
        val m = s.mark
        val name = m?.let(::nameOf)
        val corner = m?.place?.let(::corner)
        if (s.sometimes) return StepLine(Say.IF_POPS_UP, name, corner = corner)
        if (s.doer == Doer.USER || s.kind == StepKind.YOUR_TURN) {
            return when (s.values.yourTurn) {
                YourTurnReason.PASSWORD -> StepLine(Say.YOU_TYPE_PASSWORD)

                YourTurnReason.CODE -> StepLine(Say.YOU_TYPE_CODE)

                else -> when {
                    s.kind == StepKind.TYPE -> StepLine(Say.YOU_TYPE, name)
                    s.isCarried && name != null -> StepLine(Say.YOU_CARRY, name)
                    else -> press(m, Say.YOU_PRESS, Say.YOU_PRESS_AT)
                }
            }
        }
        return when (s.kind) {
            StepKind.OPEN_APP -> StepLine(Say.OPEN, s.values.appName ?: s.values.appPackage)

            StepKind.PRESS -> {
                // A picture without a name is known by what stands next to it.
                val beside = m?.let(::besideOf)
                when {
                    s.values.twice -> press(m, Say.PRESS_TWICE, Say.PRESS_TWICE_AT)
                    s.values.byPosition -> if (m?.row?.whole == true) StepLine(Say.PICK_FIRST) else StepLine(Say.PRESS_IN_FIRST, m?.name)
                    beside != null -> StepLine(Say.PRESS_NEXT_TO, beside)
                    m?.row?.name != null && !m.row!!.whole && m.name != null -> StepLine(Say.PRESS_IN_ROW, m.name, row = m.row!!.name)
                    else -> press(m, Say.PRESS, Say.PRESS_AT)
                }
            }

            StepKind.HOLD -> if (s.isCarried) carried(s, m) else press(m, Say.HOLD, Say.HOLD_AT)

            StepKind.SET_SWITCH -> StepLine(
                when (s.values.switchOn) {
                    true -> Say.TURN_ON
                    false -> Say.TURN_OFF
                    null -> Say.FLIP
                },
                switchName(m) ?: name,
                row = m?.row?.name,
                corner = corner,
            )

            StepKind.TYPE -> {
                val text = s.values.text.takeUnless { s.values.askText }
                if (text == null) StepLine(Say.TYPE_ASKED) else StepLine(Say.TYPE, Clean.upright(text))
            }

            StepKind.ENTER -> StepLine(Say.ENTER)

            StepKind.PICK_IN_LIST -> if (s.values.byPosition) {
                val n = m?.row?.position ?: 0
                if (n <= 0) StepLine(Say.PICK_FIRST) else StepLine(Say.PICK_NUMBER, number = n + 1)
            } else {
                StepLine(Say.PICK, m?.row?.name ?: name)
            }

            StepKind.PICK_DATE -> if (s.values.date == null) StepLine(Say.DATE_TODAY) else StepLine(Say.DATE, s.values.date)

            StepKind.SWIPE -> when {
                s.values.way.isNotEmpty() -> StepLine(Say.DRAW, corner = placeOf(s))

                s.values.stood != null -> StepLine(Say.PULL_HELD, corner = placeOf(s))

                else -> StepLine(
                    when (s.values.swipe) {
                        Swipe.DOWN -> Say.SWIPE_DOWN
                        Swipe.LEFT -> Say.SWIPE_LEFT
                        Swipe.RIGHT -> Say.SWIPE_RIGHT
                        else -> Say.SWIPE_UP
                    },
                )
            }

            StepKind.PRESS_PLACE -> StepLine(if (s.values.twice) Say.PRESS_TWICE_AT else Say.PRESS_AT, corner = placeOf(s))

            StepKind.BACK -> StepLine(Say.BACK)

            StepKind.HOME -> StepLine(Say.HOME)

            StepKind.YOUR_TURN -> StepLine(Say.YOU_PRESS_AT, corner = corner)
        }
    }

    private fun placeOf(s: Step): Corner = corner(s.values.x, s.values.y)

    private fun corner(x: Float?, y: Float?): Corner = Place(x ?: 0.5f, y ?: 0.5f, x ?: 0.5f, y ?: 0.5f).let(::corner)

    /** An entry is called by its name, also when he took it by the little handle beside it. */
    private fun carried(s: Step, m: Mark?): StepLine {
        fun called(
            m: Mark?,
        ): String? = m?.let { (it.row?.name ?: it.name)?.let { name -> short(name.replace(Regex("\\s+"), " ").trim(), MAX_NAME) } }?.takeIf { it.isNotEmpty() }
        val what = called(m) ?: return StepLine(Say.PULL_HELD, corner = placeOf(s))
        val to = called(s.onto)
        return if (to != null) StepLine(Say.CARRY, what, to = to) else StepLine(Say.CARRY_AT, what, toCorner = corner(s.values.toX, s.values.toY))
    }

    private fun press(m: Mark?, named: Say, nameless: Say): StepLine {
        val name = m?.let(::nameOf)
        return if (name != null) StepLine(named, name) else StepLine(nameless, corner = m?.place?.let(::corner) ?: Corner.MIDDLE)
    }

    /** A switch is called like the row it stands in. */
    private fun switchName(m: Mark?): String? = m?.title ?: m?.text ?: m?.label ?: m?.row?.name

    /**
     * What stands next to a button that says nothing itself. In a row that is the name of the row, because the other words in it
     * change: "Iron" stays, "1 tablet" doesn't.
     */
    private fun besideOf(m: Mark): String? = when {
        m.title != null || m.text != null || m.description != null -> null
        else -> m.row?.takeUnless { it.whole }?.name ?: m.label ?: m.row?.name
    }

    /** The words by which the user knows this button, to their end. Null when he only knows its place. */
    internal fun wordsOf(m: Mark, kind: StepKind): String? = when (kind) {
        StepKind.SET_SWITCH -> switchName(m) ?: m.description
        StepKind.PRESS -> besideOf(m) ?: m.name
        else -> m.name
    }?.takeIf { it.isNotBlank() }

    /** Long texts are cut at a word. A button that is called like a whole paragraph would fill the list. */
    private fun nameOf(m: Mark): String? = m.name?.replace(Regex("\\s+"), " ")?.trim()?.takeIf { it.isNotEmpty() }?.let { short(it, MAX_NAME) }

    fun short(s: String, max: Int): String {
        if (s.length <= max) return s
        val cut = s.take(max - 1)
        val word = cut.lastIndexOf(' ')
        return (if (word > max / 2) cut.take(word) else cut).trimEnd(' ', ',', '.', '-', ':') + "…"
    }

    fun corner(p: Place): Corner {
        val column = (p.centerX * 3).toInt().coerceIn(0, 2)
        val row = (p.centerY * 3).toInt().coerceIn(0, 2)
        return Corner.entries[row * 3 + column]
    }

    private const val MAX_NAME = 40
}
