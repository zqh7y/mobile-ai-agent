package com.zqh7y.showonce.own

import com.zqh7y.showonce.model.Screen
import kotlinx.serialization.json.Json

/** A kept run in words: each page with everything that is written on it. */
object Readable {
    const val PAGE = "page "
    private val json = Json { ignoreUnknownKeys = true }

    fun of(text: String): List<String> = text.lineSequence().filter { it.isNotBlank() }.map(::line).toList()

    private fun line(l: String): String {
        if (!l.startsWith(PAGE)) return if (l.length > MOST) l.take(MOST) + "…" else l
        val s = try {
            json.decodeFromString<Screen>(l.removePrefix(PAGE))
        } catch (_: IllegalArgumentException) {
            return PAGE
        }
        return "• ${s.packageName}: " + s.nodes.flatMap { listOfNotNull(it.text, it.description) }.filter(String::isNotBlank).distinct().joinToString(" · ")
    }

    private const val MOST = 400
}
