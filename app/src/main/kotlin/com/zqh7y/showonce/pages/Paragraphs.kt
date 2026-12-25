package com.zqh7y.showonce.pages

/** A piece of a text to read: the legal pages are written with a few simple marks (docs/legal). */
sealed interface Paragraph {
    data class Title(val text: String) : Paragraph
    data class Head(val text: String) : Paragraph
    data class Plain(val parts: List<Part>) : Paragraph
    data class Point(val parts: List<Part>) : Paragraph
}

/** Some words in a row, all of them strong or none. */
data class Part(val text: String, val strong: Boolean = false)

/**
 * Reads the few marks our own texts use: `# title`, `**head**` on a line of its own, `- point`, and `*strong*` or
 * `**strong**` inside a line. Everything else stays what it is.
 */
object Paragraphs {
    fun of(text: String): List<Paragraph> {
        val out = ArrayList<Paragraph>()
        val open = ArrayList<String>()
        fun close() {
            if (open.isNotEmpty()) out += Paragraph.Plain(parts(open.joinToString(" ")))
            open.clear()
        }
        for (line in text.lines().map { it.trim() }) {
            when {
                line.isEmpty() -> close()

                line.startsWith("# ") -> {
                    close()
                    out += Paragraph.Title(line.drop(2).trim())
                }

                line.startsWith("- ") -> {
                    close()
                    out += Paragraph.Point(parts(line.drop(2).trim()))
                }

                line.length > 4 && line.startsWith("**") && line.endsWith("**") && "**" !in line.drop(2).dropLast(2) -> {
                    close()
                    out += Paragraph.Head(line.drop(2).dropLast(2).trim())
                }

                else -> open += line
            }
        }
        close()
        return out
    }

    private fun parts(line: String): List<Part> {
        val out = ArrayList<Part>()
        var at = 0
        for (m in marked.findAll(line)) {
            if (m.range.first > at) out += Part(line.substring(at, m.range.first))
            out += Part(m.groupValues[1].ifEmpty { m.groupValues[2] }, strong = true)
            at = m.range.last + 1
        }
        if (at < line.length) out += Part(line.substring(at))
        return out
    }

    private val marked = Regex("""\*\*(.+?)\*\*|(?<!\*)\*([^*\s][^*]*?)\*(?!\*)""")
}
