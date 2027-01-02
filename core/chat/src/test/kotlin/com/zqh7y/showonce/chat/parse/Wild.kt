package com.zqh7y.showonce.chat.parse

import com.zqh7y.showonce.chat.TaskName
import java.io.File

/**
 * Messages the way people really type them, written down before anybody looked at what the app makes of them.
 * One line: the message, then everything that would be right, all between " | ".
 */
internal class Wild(val text: String, val right: List<String>, val russian: Boolean) {
    enum class Mark {
        /** Understood. */
        RIGHT,

        /** Not understood or not sure, so the app asks and nothing happens. */
        ASKS,

        /** Something was done or said that nobody wanted. */
        WRONG,
    }

    private val parser get() = parser(if (russian) russians else englishes)

    /** What he gets to see: that it can't be "every hour" is no command, but the app says so. */
    fun said(): String {
        val said = parser.said(text)
        val which = (if (said == "?") parser.tooOften(text) else null) ?: return said
        return "can't ${parser.names.firstOrNull { it.id == (which as? Which.One)?.id }?.name ?: "-"} several_a_day"
    }

    /** "Turn off the hotspot": it is asked whether that means its time. */
    private val isGuess: Boolean get() = (parser.parse(text) as? Command.RemoveTime)?.isGuess == true

    fun mark(said: String = said()): Mark = when {
        said in right || "unknown(" in said && right.any { it == "?" || it == "run unknown" } -> Mark.RIGHT
        said == "?" || said.startsWith("about ") || isGuess || "unknown(" in said || " or " in said && "weekly" !in said -> Mark.ASKS
        said.startsWith("run ") && said.endsWith("?") -> Mark.ASKS
        UNSURE.replace(said, "$1") in right -> Mark.ASKS
        else -> Mark.WRONG
    }

    companion object {
        /** A name with a question mark behind it. */
        private val UNSURE = Regex("""(\p{L})\?""")

        private val englishes = names("Morning", "Streaks", "Wolt: go online", "Hotspot on", "Write to Mom", "Alarm", "Gym check-in")
        private val russians = names("Утро", "Серии", "Вайфай", "Написать маме", "Смена", "Отчёт", "Будильник")

        private fun names(vararg all: String) = all.mapIndexed { i, n -> TaskName("w$i", n) }

        fun read(lines: List<String>): List<Wild> {
            var russian = false
            return lines.filter { it.isNotBlank() }.mapNotNull { l ->
                if (l.startsWith("# ")) {
                    russian = l == "# ru"
                    return@mapNotNull null
                }
                val parts = l.split(" | ").map { it.trim() }
                Wild(parts.first(), parts.drop(1), russian)
            }
        }
    }
}

/** Prints the exam: every message that wasn't simply understood, and how many there are of each. */
fun main(args: Array<String>) {
    val all = Wild.read(File(args[0]).readLines())
    val marks = all.groupingBy { it.mark() }.eachCount()
    for (w in all) {
        val m = w.mark()
        if (m != Wild.Mark.RIGHT || "all" in args) println("$m\t${w.text}\t=> ${w.said()}\t(${w.right.joinToString(" | ")})")
    }
    println("${all.size}: $marks")
}
