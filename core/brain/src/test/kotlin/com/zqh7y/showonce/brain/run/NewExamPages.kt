package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.screen

/** One task of the new exam, as it stands in `resources/newexam`. [later] are the pages of another day, if there is one. */
class ExamTask(val lang: String, val kind: String, val app: String, val pkg: String, val name: String, val pages: List<String>, val later: List<String>) {
    override fun toString() = "$lang/$kind: $app, $name"

    companion object {
        fun read(file: String, folder: String = "newexam"): List<ExamTask> {
            val all = checkNotNull(ExamTask::class.java.getResource("/$folder/$file.txt")) { file }.readText()
            return all.trim().split("\n\n").map { block ->
                val lines = block.lines()
                val (what, app, pkg, name) = lines[0].removePrefix("@ ").split(" | ")
                val rest = lines.drop(1)
                check(rest.all { it.startsWith("= ") || it.startsWith("~ ") || it == "later" }) { block }
                val cut = rest.indexOf("later")
                val first = if (cut < 0) rest else rest.take(cut)
                val later = if (cut < 0) emptyList() else rest.drop(cut + 1)
                ExamTask(what.substringBefore(' '), what.substringAfter(' '), app, pkg, name, first, later)
            }
        }
    }
}

/** A page as a phone shows it. [press] is what a finger presses there next, [judged] says that this is the press the exam is about. */
class ExamPage(val screen: Screen, val press: Int?, val judged: Boolean, val field: Int?, val typed: String?)

/**
 * Draws the lines of the exam. `[Button]`, `<picture>`, `{a | row}`, `_Field=text_`, `_Field=>typed_`, `( ) choice`, `[ ] tick`, `on: switch`,
 * `tabs: A^, B`, `> message in a chat`, `low: ` for what stands at the foot of the page, like the field
 * below messages. A star behind it: pressed on the way. An exclamation mark: this press is the one the exam is about.
 */
class ExamPainter(private val t: ExamTask, private val lines: List<String>) {
    private val rtl = t.lang == "he"
    private val back = mapOf("ru" to "Назад", "he" to "חזרה", "de" to "Zurück", "es" to "Atrás", "fr" to "Retour", "uk" to "Назад")[t.lang] ?: "Back"
    private var press: Int? = null
    private var judged = false
    private var field: Int? = null
    private var typed: String? = null

    fun draw(number: Int, written: Boolean): ExamPage {
        press = null
        judged = false
        field = null
        typed = null
        val base = (number downTo 0).first { lines[it].startsWith("= ") }
        val s = screen(t.pkg, title = t.app, rtl = rtl) {
            page(lines[base].drop(2), hasBack = base > 0, written)
            if (base != number) {
                press = null
                judged = false
                field = null
                typed = null
                dialog(lines[number].drop(2), written)
            }
        }
        return ExamPage(s, press, judged, field, typed)
    }

    private fun box(left: Int, top: Int, right: Int, bottom: Int) = if (rtl) Box(1080 - right, top, 1080 - left, bottom) else Box(left, top, right, bottom)

    private fun ScreenBuilder.page(line: String, hasBack: Boolean, written: Boolean) {
        val parts = line.trim().split(" ; ").map { it.trim() }
        if (hasBack) icon(back, box = box(10, 90, 130, 210))
        if (parts[0].startsWith("_")) one(parts[0], 40, 90, 1040, written) else text(parts[0], box = box(150, 110, 150 + wide(parts[0], 30, 880), 180))
        column(parts.drop(1), 230, 40, 1040, written)
    }

    private fun ScreenBuilder.dialog(line: String, written: Boolean) {
        val parts = line.trim().split(" ; ").map { it.trim() }
        val whole = parts.sumOf { high(it) + GAP } + 80
        val top = 2300 - whole
        window(title = parts[0], box = Box(40, top, 1040, 2300)) {
            text(parts[0], box = box(90, top + 30, 90 + wide(parts[0], 28, 860), top + 100))
            column(parts.drop(1), top + 120, 90, 990, written)
        }
    }

    private fun ScreenBuilder.column(parts: List<String>, from: Int, left: Int, right: Int, written: Boolean) {
        var y = from
        val isChat = parts.any { it.startsWith(SAID) }
        for ((at, part) in parts.withIndex()) {
            val isLow = part.startsWith(LOW) || isChat && part.startsWith("_")
            val p = part.removePrefix(LOW)
            if (p.startsWith(SAID)) {
                if (at > 0 && parts[at - 1].startsWith(SAID)) continue
                val said = parts.drop(at).takeWhile { it.startsWith(SAID) }.map { it.removePrefix(SAID) }
                val bottom = y + said.size * BUBBLE
                list(id = "messages", box = Box(left, y, right, bottom)) { for (m in said) row(id = "bubble", clickable = false) { text(m, id = "body") } }
                y = bottom + GAP
                continue
            }
            if (p.startsWith("tabs: ")) {
                tabs(p.removePrefix("tabs: ").split(", "))
                continue
            }
            val beside = p.split(" & ").takeIf { all -> all.size > 1 && all.all { it[0] in "[<_" } } ?: listOf(p)
            val w = (right - left) / beside.size
            beside.forEachIndexed { n, b -> one(b, left + n * w, if (isLow) FOOT else y, left + (n + 1) * w - if (beside.size > 1) 16 else 0, written) }
            if (!isLow) y += high(p) + GAP
        }
        check(y < 2360) { "$t: page too long, $y" }
    }

    private fun high(p: String): Int = when {
        p.startsWith("{") -> (p.split(" | ").count { isWord(it.trimStart('{')) } * 60 + 50).coerceAtLeast(140)
        isWord(p) -> 60
        else -> 130
    }

    private fun isWord(p: String) = !(p[0] in "[<_{" || p.startsWith("( ) ") || p.startsWith("(x) ") || p.startsWith("on: ") || p.startsWith("off: "))

    private fun wide(p: String, each: Int, most: Int) = (p.length * each + 20).coerceAtMost(most)

    private fun mark(p: String, node: Int) {
        if (p.last() !in "*!") return
        check(press == null) { "$t: two presses on one page" }
        press = node
        judged = p.last() == '!'
    }

    private fun ScreenBuilder.tabs(all: List<String>) {
        val w = 1080 / all.size
        all.forEachIndexed { n, p ->
            mark(p, button(p.trimEnd('*', '!', '^'), role = Role.TAB, selected = p.endsWith("^"), box = box(n * w, 2260, (n + 1) * w, 2400)))
        }
    }

    private fun ScreenBuilder.one(p: String, left: Int, top: Int, right: Int, written: Boolean) {
        val bare = p.trimEnd('*', '!')
        val bottom = top + high(p)
        when {
            p.startsWith("{") -> {
                val parts = bare.removePrefix("{").removeSuffix("}").split(" | ")
                val (words, things) = parts.partition(::isWord)
                mark(
                    if (bare.length < p.length) p else "{}",
                    group(clickable = true, box = box(left, top, right, bottom)) {
                        words.forEachIndexed { n, w -> text(w, box = box(left + 30, top + 25 + n * 60, left + 30 + wide(w, 24, 500), top + 75 + n * 60)) }
                        val w = if (things.size > 1) 170 else 340
                        things.forEachIndexed { n, x -> one(x, right - 20 - (things.size - n) * w, top + 10, right - 30 - (things.size - n - 1) * w, written) }
                    },
                )
            }

            p.startsWith("[ ] ") || p.startsWith("[x] ") ->
                mark(p, switch(p[1] == 'x', text = bare.drop(4), role = Role.CHECKBOX, box = box(left, top, right, top + 120)))

            p.startsWith("( ) ") || p.startsWith("(x) ") ->
                mark(p, switch(p[1] == 'x', text = bare.drop(4), role = Role.RADIO, box = box(left, top, right, top + 120)))

            p.startsWith("on: ") || p.startsWith("off: ") -> {
                val name = bare.substringAfter(": ")
                val at = box(left, top, right, top + 120)
                mark(p, if (right - left > 500) switchRow(name, p.startsWith("on: "), box = at) else switch(p.startsWith("on: "), text = name, box = at))
            }

            p.startsWith("[") -> {
                val name = bare.removePrefix("[").removeSuffix("]")
                mark(p, button(name.trimEnd('^'), selected = name.endsWith("^"), box = box(left, top, right, top + 120)))
            }

            p.startsWith("<") -> mark(p, icon(bare.removePrefix("<").removeSuffix(">"), box = box(left, top, (left + 120).coerceAtMost(right), top + 120)))

            p.startsWith("_") -> {
                val inside = p.removePrefix("_").removeSuffix("_")
                val at = box(left, top, right, top + 120)
                if ("=>" in inside) {
                    typed = inside.substringAfter("=>")
                    field = field(hint = inside.substringBefore("=>"), text = typed.takeIf { written }, box = at)
                } else {
                    field(hint = inside.substringBefore("="), text = inside.substringAfter("=", "").ifEmpty { null }, box = at)
                }
            }

            else -> text(p, box = box(left, top, left + wide(p, 24, right - left), top + 56))
        }
    }

    private companion object {
        const val GAP = 16
        const val SAID = "> "
        const val BUBBLE = 110
        const val LOW = "low: "
        const val FOOT = 2_130
    }
}
