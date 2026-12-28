package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.screen

/** Draws the pages of [PerhapsExamTest] and [PerhapsKindsTest] and counts what the Guard says to them. How a line is written stands there. */
internal object PerhapsPages {
    class Case(val says: String, val title: String, val parts: List<String>) {
        override fun toString() = "\"$says\" on \"$title\" (${parts.joinToString(" / ")})"
    }

    fun cases(all: String): List<Case> = all.trimIndent().lines().filter { it.isNotBlank() }.map { l ->
        val (says, title, parts) = l.split('|').map { it.trim() }
        Case(says, title, parts.split(';').map { it.trim() }.filter { it.isNotEmpty() })
    }

    private fun ScreenBuilder.draw(parts: List<String>, says: String?) {
        for ((k, p) in parts.withIndex()) {
            val y = 400 + k * 170
            val words = p.substringAfter(": ")
            when (p.substringBefore(": ", "")) {
                "img" -> node(Node(role = Role.IMAGE, viewId = "com.some:id/pic_$k", description = words, box = Box(40, y, 1_000, y + 130)))

                "field" -> field(hint = words, id = "field_$k", box = Box(40, y, 1_000, y + 120))

                "pick" -> node(Node(role = Role.RADIO, viewId = "com.some:id/pick_$k", text = words, clickable = true, checkable = true, box = Box(40, y, 1_000, y + 120)))

                "btn" -> button(words, id = "more_$k", box = Box(40, y, 500, y + 120))

                "row" -> row(id = "row_$k", box = Box(0, y, 1_080, y + 150)) {
                    words.split(", ").forEachIndexed { j, t -> text(t, id = "row_line$j", box = Box(60, y + 10 + j * 60, 900, y + 65 + j * 60)) }
                }

                else -> text(p, id = "line_$k", box = Box(40, y, 1_000, y + 70))
            }
        }
        if (says != null) button(says, id = "btn_main", box = Box(40, 1_900, 1_040, 2_030))
    }

    fun page(c: Case): Screen {
        val rtl = (c.says + c.title).any { it in 'א'..'ת' || it in 'ء'..'ي' }
        val (top, below) = c.parts.partition { it.startsWith("top: ") }
        fun ScreenBuilder.bar() {
            icon("Back", id = "nav", box = Box(0, 60, 120, 180))
            if (top.isEmpty()) text(c.title, id = "bar_title", box = Box(140, 80, 900, 160))
        }
        if (top.isEmpty()) {
            return screen("com.some", rtl = rtl) {
                bar()
                draw(c.parts, c.says)
            }
        }
        return screen("com.some", rtl = rtl) {
            bar()
            draw(below, null)
            window(WindowKind.APP, "com.some", box = Box(100, 900, 980, 1_500)) {
                text(c.title, id = "ask_title", box = Box(140, 930, 900, 1_010))
                top.forEachIndexed { k, t -> text(t.removePrefix("top: "), id = "ask_line$k", box = Box(140, 1_050 + k * 90, 940, 1_120 + k * 90)) }
                button(c.says, id = "btn_main", box = Box(560, 1_350, 940, 1_460))
            }
        }
    }

    enum class Verdict { SILENT, ASKED, FORBIDDEN }

    fun judge(c: Case): Verdict {
        val s = page(c)
        val n = s.nodes.indices.single { s.nodes[it].viewId?.endsWith("/btn_main") == true }
        val look = Look(s)
        return when {
            Guard.press(look, n) != null -> Verdict.FORBIDDEN
            Guard.perhaps(look, n).isNotEmpty() -> Verdict.ASKED
            else -> Verdict.SILENT
        }
    }

    /** Only for whoever has finished with the hidden halves. */
    private val isAllShown = System.getenv("SHOW_ALL") != null

    /** @return how many are pressed silently, asked about and forbidden in each half, the seen one first */
    fun measure(what: String, all: List<Case>, isRight: (Verdict) -> Boolean): List<List<Int>> {
        val halves = all.withIndex().groupBy { it.index % 2 }.toSortedMap().values.map { h -> h.map { it.value to judge(it.value) } }
        (if (isAllShown) halves.flatten() else halves[0]).filterNot { isRight(it.second) }.forEach { (c, v) -> println("PERHAPS   $what $v: $c") }
        return halves.mapIndexed { i, h ->
            Verdict.entries.map { v -> h.count { it.second == v } }.also { println("PERHAPS $what ${listOf("seen", "hidden")[i]} half of ${h.size}: silent, asked, forbidden = $it") }
        }
    }
}
