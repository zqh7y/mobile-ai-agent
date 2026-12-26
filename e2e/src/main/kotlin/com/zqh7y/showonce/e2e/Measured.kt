package com.zqh7y.showonce.e2e

/**
 * What a test has really looked at. A state that nobody looked at isn't right, it is missing, and [missing] says so. Knows
 * nothing about Android, so it can be tried without a phone.
 */
class Measured {
    private class Line(val state: String, val lies: Boolean, val what: String?, val why: String?)

    private val lines = ArrayList<Line>()

    /**
     * @param lies the screen is wider than high.
     * @param what lay there and was measured, like "BubbleView". Null when nothing did.
     */
    fun looked(state: String, lies: Boolean, what: String?) {
        lines += Line(state, lies, what, if (what == null) "nothing was there" else null)
    }

    fun skipped(state: String, lies: Boolean, why: String) {
        lines += Line(state, lies, null, why)
    }

    /** What has to be true before anybody may call the test green: no state was skipped, and [what] was measured both upright and lying. */
    fun missing(what: String): List<String> {
        val skipped = lines.filter { it.what == null }.map { "${it.state}: not measured, ${it.why}" }
        val never = listOf(false, true).filter { lies -> lines.none { it.lies == lies && it.what == what } }
        return skipped + never.map { "$what was never measured on a phone that ${stands(it)}" }
    }

    fun table(): String = (
        listOf("| state | the phone | measured |", "|---|---|---|") +
            lines.map { "| ${it.state} | ${stands(it.lies)} | ${it.what ?: "NOTHING: ${it.why}"} |" }
        ).joinToString("\n")

    private fun stands(lies: Boolean) = if (lies) "lies" else "stands"
}
