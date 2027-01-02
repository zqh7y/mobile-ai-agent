package com.zqh7y.showonce.service.words

import android.content.Context
import com.zqh7y.showonce.brain.Corner
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Say
import com.zqh7y.showonce.brain.Sentences
import com.zqh7y.showonce.brain.StepLine
import com.zqh7y.showonce.brain.TaskLine
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.service.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle

/** Steps in plain words, in the language of the app. Used in the chat and on top of other apps. */
class StepWords(val context: Context) {
    /** @param whole also long texts are written out to the end */
    fun of(line: TaskLine, whole: Boolean = false): String = when (line) {
        is TaskLine.One -> of(line.step, whole)

        is TaskLine.Group -> context.getString(
            R.string.step_group,
            names(line.names),
            line.steps.joinToString(", ") { of(it, whole).replaceFirstChar(Char::lowercaseChar) },
        )
    }

    fun of(l: StepLine, whole: Boolean = false): String {
        val x = l.x
        return when (l.say) {
            Say.OPEN -> say(R.string.step_open, x)
            Say.PRESS -> say(R.string.step_press, x)
            Say.PRESS_AT -> say(R.string.step_press_at, at(l.corner))
            Say.PRESS_NEXT_TO -> say(R.string.step_press_next, x)
            Say.PRESS_IN_ROW -> context.getString(R.string.step_press_row, x.orEmpty(), l.row.orEmpty())
            Say.PRESS_IN_FIRST -> say(R.string.step_press_first, x)
            Say.PRESS_TWICE -> say(R.string.step_twice, x)
            Say.PRESS_TWICE_AT -> say(R.string.step_twice_at, at(l.corner))
            Say.HOLD -> say(R.string.step_hold, x)
            Say.HOLD_AT -> say(R.string.step_hold_at, at(l.corner))
            Say.CARRY -> context.getString(R.string.step_carry, x.orEmpty(), l.to.orEmpty())
            Say.CARRY_AT -> context.getString(R.string.step_carry_at, x.orEmpty(), at(l.toCorner))
            Say.PULL_HELD -> say(R.string.step_pull_held, at(l.corner))
            Say.DRAW -> say(R.string.step_draw, at(l.corner))
            Say.TURN_ON -> named(x, R.string.step_on, R.string.step_on_at, l.corner)
            Say.TURN_OFF -> named(x, R.string.step_off, R.string.step_off_at, l.corner)
            Say.FLIP -> named(x, R.string.step_flip, R.string.step_flip_at, l.corner)
            Say.TYPE -> say(R.string.step_type, if (whole) x else x?.let { Sentences.short(it, MAX_TYPED) })
            Say.TYPE_ASKED -> context.getString(R.string.step_type_ask)
            Say.TYPE_EACH -> context.getString(R.string.step_type_each)
            Say.PICK -> say(R.string.step_pick, x)
            Say.PICK_FIRST -> context.getString(R.string.step_pick_first)
            Say.PICK_NUMBER -> context.getString(R.string.step_pick_number, l.number)
            Say.DATE_TODAY -> context.getString(R.string.step_today)
            Say.DATE -> say(R.string.step_date, x?.let(::date))
            Say.ENTER -> context.getString(R.string.step_enter)
            Say.SWIPE_UP -> context.getString(R.string.step_up)
            Say.SWIPE_DOWN -> context.getString(R.string.step_down)
            Say.SWIPE_LEFT -> context.getString(R.string.step_left)
            Say.SWIPE_RIGHT -> context.getString(R.string.step_right)
            Say.BACK -> context.getString(R.string.step_back)
            Say.HOME -> context.getString(R.string.step_home)
            Say.YOU_PRESS -> say(R.string.step_you_press, x)
            Say.YOU_PRESS_AT -> say(R.string.step_you_press_at, at(l.corner))
            Say.YOU_CARRY -> say(R.string.step_you_carry, x)
            Say.YOU_TYPE_PASSWORD -> context.getString(R.string.step_you_password)
            Say.YOU_TYPE_CODE -> context.getString(R.string.step_you_code)
            Say.YOU_TYPE -> context.getString(R.string.step_you_type)
            Say.IF_POPS_UP -> named(x, R.string.step_popup, R.string.step_popup_at, l.corner)
        }
    }

    /** What a person would call the button of this step. */
    fun name(s: Step): String? {
        val line = Sentences.of(s)
        val name = when (line.say) {
            Say.OPEN -> line.x

            Say.DATE -> line.x?.let(::date)

            // The button knows only the day of the show.
            Say.DATE_TODAY -> null

            else -> line.x ?: s.mark?.name
        }
        return name?.let { Sentences.short(it, MAX_NAME) }
    }

    /**
     * The numbers of "Is it one of these?" for somebody who can't see where they stand: "2: Reply, Sunday at the lake". What else stands in
     * the row tells them apart, or the place on the screen.
     */
    fun choices(look: Look, nodes: List<Int>): List<String> {
        val s = look.screen
        val lines = nodes.map { linesBeside(look, it) }
        val rows = lines.mapIndexed { i, mine ->
            mine.firstOrNull { l -> lines.withIndex().none { (k, o) -> k != i && l in o } }?.let { Sentences.short(it, MAX_TYPED) }
        }
        val corners = nodes.map { s.nodes[it].box }.map { b ->
            at(Sentences.corner(Place(b.left.toFloat() / s.width, b.top.toFloat() / s.height, b.right.toFloat() / s.width, b.bottom.toFloat() / s.height)))
        }
        val fromTop = nodes.sortedWith(compareBy({ s.nodes[it].box.top }, { s.nodes[it].box.left }))
        val apart = listOf(rows, corners).firstOrNull { all -> all.none { it == null } && all.distinct().size == nodes.size }
            ?: nodes.map { context.getString(R.string.from_top, fromTop.indexOf(it) + 1) }
        return nodes.mapIndexed { i, n ->
            val name = look.face(n).name?.let { Sentences.short(it, MAX_NAME) }
            val number = "${i + 1}"
            if (name ==
                null
            ) {
                context.getString(R.string.choice_nameless, number, apart[i])
            } else {
                context.getString(R.string.choice_spoken, number, name, apart[i])
            }
        }
    }

    /** Everything that can be read in the row of this button, from the top. */
    private fun linesBeside(look: Look, node: Int): List<String> {
        val s = look.screen
        val row = look.rowOf(node)?.second ?: return emptyList()
        return s.nodes.indices.filter { (it == row || s.isAbove(row, it)) && look.visible(it) && !s.nodes[it].password && !s.nodes[it].editable }
            .mapNotNull { s.nodes[it].text ?: s.nodes[it].description }.filter { it.isNotBlank() }
    }

    /** "Anna, Ben and Mia" */
    fun names(all: List<String>): String = when (all.size) {
        0 -> ""
        1 -> all.single()
        else -> context.getString(R.string.and, all.dropLast(1).joinToString(", "), all.last())
    }

    private fun say(id: Int, x: String?): String = context.getString(id, x.orEmpty())

    private fun named(x: String?, name: Int, nameless: Int, corner: Corner?): String = if (x != null) say(name, x) else say(nameless, at(corner))

    private fun date(iso: String): String = try {
        LocalDate.parse(iso).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(context.resources.configuration.locales[0]))
    } catch (_: DateTimeParseException) {
        iso
    }

    private fun at(c: Corner?): String = context.getString(
        when (c ?: Corner.MIDDLE) {
            Corner.TOP_LEFT -> R.string.at_top_left
            Corner.TOP -> R.string.at_top
            Corner.TOP_RIGHT -> R.string.at_top_right
            Corner.LEFT -> R.string.at_left
            Corner.MIDDLE -> R.string.at_middle
            Corner.RIGHT -> R.string.at_right
            Corner.BOTTOM_LEFT -> R.string.at_bottom_left
            Corner.BOTTOM -> R.string.at_bottom
            Corner.BOTTOM_RIGHT -> R.string.at_bottom_right
        },
    )

    private companion object {
        const val MAX_TYPED = 60
        const val MAX_NAME = 32
    }
}
