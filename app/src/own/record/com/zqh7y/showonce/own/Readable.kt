package com.zqh7y.showonce.own

import com.zqh7y.showonce.model.Screen
import kotlinx.serialization.json.Json

/** A kept run in words: how it ended, what went wrong on the way, and then each page with everything that is written on it. */
object Readable {
    const val PAGE = "page "
    const val END = "ends "

    /** Before everything that isn't as it should be. */
    const val ODD = "! "
    private val json = Json { ignoreUnknownKeys = true }

    fun of(text: Sequence<String>): List<String> {
        val lines = text.filter { it.isNotBlank() }.map(::line).toList()
        val (end, rest) = lines.partition { what(it).startsWith(END) }
        return end + odd(rest) + rest
    }

    /** The same trouble again and again is one line with its number, the most frequent first. */
    private fun odd(lines: List<String>): List<String> = lines.map(::what).filter { it.startsWith(ODD) }
        .groupingBy { it.replace(number, "…") }.eachCount().entries.sortedByDescending { it.value }.map { (what, n) -> "$n × ${what.removePrefix(ODD)}" }

    /** Without the seconds at its beginning. */
    private fun what(l: String): String = l.replaceFirst(seconds, "")

    private fun line(l: String): String {
        val what = what(l)
        if (!what.startsWith(PAGE)) return if (l.length > MOST) l.take(MOST) + "…" else l
        val at = l.removeSuffix(what)
        val s = try {
            json.decodeFromString<Screen>(what.removePrefix(PAGE))
        } catch (_: IllegalArgumentException) {
            return at + PAGE
        }
        val words = s.nodes.flatMap { listOfNotNull(it.text, it.description) }.filter(String::isNotBlank).distinct()
        return "$at• ${s.packageName}: " + words.joinToString(" · ")
    }

    private const val MOST = 400
    private val seconds = Regex("^\\d+\\.\\d ")
    private val number = Regex("-?\\d+")
}
