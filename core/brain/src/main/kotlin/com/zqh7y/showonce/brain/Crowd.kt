package com.zqh7y.showonce.brain

/** "Send (3)", "3 selected": how many get it, also when their rows are far away in the list. */
internal object Crowd {
    /** The lines that counted the [ticked] ones in the show. The first tick alone proves nothing, a "1" stands in many places. */
    fun counters(look: Look, ticked: Int, hash: WordHash): Set<Long> =
        if (ticked == 0) emptySet() else lines(look).filter { (_, n) -> n == ticked }.mapTo(HashSet()) { (line, _) -> kept(line, hash) }

    /** One of the lines from the show counts more than the [ticked] ones of today. */
    fun hasMore(look: Look, ticked: Int, known: Set<Long>, hash: WordHash): Boolean =
        lines(look).any { (line, n) -> n > ticked && kept(line, hash) in known }

    private fun kept(line: String, hash: WordHash) = hash.of("counts: $line")

    private fun lines(look: Look): List<Pair<String, Int>> = look.screen.nodes.let { nodes ->
        nodes.indices.filter { look.visible(it) && !nodes[it].editable && look.rowOf(it) == null }
            .flatMap { listOfNotNull(nodes[it].text, nodes[it].description) }.map(Clean::text).mapNotNull { t ->
                val n = number.findAll(t).singleOrNull()?.value?.toIntOrNull() ?: return@mapNotNull null
                number.replace(t, "#") to n
            }
    }

    private val number = Regex("(?<![\\d.,:/])\\d{1,3}(?![\\d.,:/]\\d|\\d)")
}
