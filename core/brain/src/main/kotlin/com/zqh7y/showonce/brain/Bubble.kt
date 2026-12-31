package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import kotlin.math.abs

/**
 * A message with something to press in it: a voice to hear, a card of a page, a picture. When it is the last one it lies right above the field, just
 * like the bar with a cross that says "Forwarded" or "Edit message". Only a message is built like the other ones on the page.
 */
internal object Bubble {
    private class Said(val node: Int, val line: String, val clock: String)

    /**
     * Whether [button] is a part of a message. It has to lie in one box with the words and with exactly one hour, and this hour is written like the one
     * of another message, comes after it, and the words begin or end where others do. A bar at the field has no hour of its own. When it shows an older
     * message once more, with everything, the same words with the same hour stand there twice, and then it counts as a bar.
     */
    fun has(l: Look, button: Int, field: Int): Boolean {
        val nodes = l.screen.nodes
        val box = l.screen.upwards(button).drop(1).firstOrNull { g -> written(l, g).any { it != button && !l.screen.isAbove(button, it) } } ?: return false
        if (box == field || l.screen.isAbove(box, field) || nodes[box].box.bottom > nodes[field].box.top) return false
        val inside = written(l, box).filter { it != button && !l.screen.isAbove(button, it) }.toList()
        val others = nodes.indices.filter { i ->
            nodes[i].window == nodes[field].window && l.visible(i) && !nodes[i].editable && i !in inside && i != button && !l.screen.isAbove(button, i) &&
                nodes[i].box.top < nodes[box].box.top && l.pressable(i) == null && said(nodes[i]).isNotEmpty() && nodes[i].box.isInChatOf(nodes[field], l)
        }
        val hours = others.flatMap { hoursOf(l, it) }
        fun often(h: Said) = hours.count { isWrittenAlike(l, h, it) }
        // How long a voice takes looks like an hour. But only voices have that, and every message has an hour.
        val mine = inside.flatMap { hoursOf(l, it) }.filter { often(it) > 0 }
        val hour = mine.maxByOrNull(::often)?.takeIf { h -> mine.count { often(it) == often(h) } == 1 } ?: return false
        val words = inside.flatMap { i -> said(nodes[i]).lines().filter { i != hour.node || it.trim() != hour.line } }.filter(String::isNotBlank)
        if (words.isEmpty()) return false
        val most = hours.maxOf(::often)
        val earlier = listOf(hours.filter { isWrittenAlike(l, hour, it) }) + hours.filter { often(it) == most }.groupBy { it.line.replace(digits, "0") }.values
        val isTwice = hours.any { it.clock == hour.clock && words.any { w -> isBeside(l, it, others, w) } }
        return !isTwice && earlier.all { comesAfter(l, hour, it, others, box) } && inside.any { i -> others.any { isInLine(l, i, it) } }
    }

    private fun Box.isInChatOf(field: Node, l: Look): Boolean = Persons.beside(l)?.let { centerX !in it.left..it.right } != false &&
        bottom <= field.box.top

    private fun written(l: Look, i: Int): Sequence<Int> = l.screen.below(i).filter {
        l.visible(it) && !l.screen.nodes[it].editable && said(l.screen.nodes[it]).isNotEmpty()
    }

    private fun said(n: Node): String = n.text?.takeUnless(String::isBlank) ?: n.description.orEmpty().trim()

    /** What is written with an hour. The hour may be a line of its own, or it is only read aloud together with the words. */
    private fun hoursOf(l: Look, i: Int): List<Said> {
        val n = l.screen.nodes[i]
        val text = n.text?.takeUnless(String::isBlank)
        val aloud = n.description?.takeIf { text != null && text in it }?.replace(text.orEmpty(), "")
        return (said(n).lines() + listOfNotNull(aloud)).mapNotNull { line -> clock.findAll(line).singleOrNull()?.let { Said(i, line.trim(), it.value) } }
    }

    private fun isWrittenAlike(l: Look, a: Said, b: Said): Boolean {
        val m = l.screen.nodes[a.node]
        val n = l.screen.nodes[b.node]
        return m.role == n.role && m.viewId == n.viewId && a.line.replace(digits, "0") == b.line.replace(digits, "0")
    }

    /** The words stand in the same node as this hour, or right at it. */
    private fun isBeside(l: Look, h: Said, others: List<Int>, words: String): Boolean {
        val b = l.screen.nodes[h.node].box
        return others.any { i ->
            words in said(l.screen.nodes[i]).lines() &&
                l.screen.nodes[i].box.let { it.top <= b.bottom + b.height && it.bottom >= b.top - b.height }
        }
    }

    /** The newest message is the last one. "0:23" below "7:41" is how long something takes. */
    private fun comesAfter(l: Look, h: Said, hours: List<Said>, others: List<Int>, box: Int): Boolean {
        val nodes = l.screen.nodes
        val before = hours.maxByOrNull { nodes[it.node].box.top } ?: return false
        if (minutes(h.line) >= minutes(before.line)) return true
        return others.any { i -> nodes[i].box.top in nodes[before.node].box.bottom..nodes[box].box.top && ChatLines.isDay(said(nodes[i])) }
    }

    private fun minutes(line: String): Int {
        val m = clock.find(line) ?: return 0
        val (h, min) = m.value.split(':', '.').map(String::toInt)
        val half = line.substring(m.range.last + 1).trimStart().lowercase()
        val hour = when {
            half.startsWith("am") || half.startsWith("a.m") -> h % 12
            half.startsWith("pm") || half.startsWith("p.m") -> h % 12 + 12
            else -> h
        }
        return hour * 60 + min
    }

    private fun isInLine(l: Look, a: Int, b: Int): Boolean {
        val m = l.screen.nodes[a]
        val n = l.screen.nodes[b]
        val near = l.screen.width / EDGE
        return m.role == n.role && m.viewId == n.viewId && (abs(m.box.left - n.box.left) <= near || abs(m.box.right - n.box.right) <= near)
    }

    private val clock = Regex("(?<![\\d.:])\\d{1,2}[.:]\\d{2}(?![\\d.:])")
    private val digits = Regex("\\d+")
    private const val EDGE = 100
}
