package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.ScreenPrint
import kotlin.math.abs

/**
 * No app tells what became of a text: whether the Enter key of the keyboard sent it, or a button that is called "OK", "→" or
 * nothing at all. Only the page shows it: the text left its field and stands in the chat now. Then it went out just like with
 * the button "Send".
 */
internal object SentText {
    /** Long messages are cut on the page: "… Read more". */
    private const val ENOUGH = 60

    /** So many of the last messages are compared. */
    private const val LAST = 4

    /** At most so many lines are new at the end: "Today", the message, "Sent". */
    private const val NEW = 3

    /** The same heart is written with this sign and without it. */
    private const val AS_PICTURE = "\uFE0F"
    private val searchId = Regex("(?<![a-z])(?:search|query)")
    private val capital = Regex("(?<=[a-z])(?=[A-Z])")

    /** The start of what was typed, as it may stand on the page with a time or a name around it. */
    private class Message(text: String) {
        private val line = Clean.text(text.lineSequence().firstOrNull { it.isNotBlank() })
        private val onlySigns = line.none(Char::isLetterOrDigit)
        private val whole = Clean.words(line).joinToString(" ")
        private val start = if (whole.length <= ENOUGH) "$whole " else whole.take(ENOUGH).substringBeforeLast(' ')

        fun isIn(raw: String?): Boolean {
            val all = Clean.text(raw)
            return when {
                all.isEmpty() || line.isEmpty() -> false
                onlySigns -> line.replace(AS_PICTURE, "") in all.replace(AS_PICTURE, "")
                else -> " $start" in Clean.words(all).joinToString(" ", " ", " ")
            }
        }

        /** Everywhere on the page where it stands, but not in text fields. */
        fun placesOn(l: Look): List<Int> = l.screen.nodes.indices.filter { i ->
            l.screen.nodes[i].let { !it.editable && (isIn(it.text) || isIn(it.description)) } && l.visible(i)
        }
    }

    /** What stands in a text field while something is pressed. */
    class Typed(val text: String, val field: Node)

    /** Everything that could go out with the next press. Passwords and words to search for don't. */
    fun typed(l: Look): List<Typed> = l.screen.nodes.indices.filter { i ->
        val n = l.screen.nodes[i]
        n.editable && !n.password && !isEmpty(n) && l.visible(i) && !isSearch(l, i)
    }.map { Typed(l.screen.nodes[it].text.orEmpty(), l.screen.nodes[it]) }

    /** Fields with something that isn't one of [ours]: a draft, or what the app filled in itself. Apps set phone numbers apart and add a sign. */
    fun strange(l: Look, ours: Collection<String>): Int {
        val known = ours.map(::bare)
        return typed(l).count { t -> bare(t.text).let { x -> known.none { it == x || it.length >= SURE && it in x && x.length <= it.length + SURE } } }
    }

    private fun bare(text: String): String = Clean.text(text).filter(Char::isLetterOrDigit).ifEmpty { Clean.text(text) }

    private const val SURE = 4

    private fun isEmpty(field: Node): Boolean = field.text.isNullOrBlank() || field.text == field.hint

    /**
     * Did a press take this text along? An empty field is enough: some messages are only drawn, and some show up when nobody looks any more.
     * If the whole field is gone, the text has to stand on the page.
     * @param leadsAway the button is called "Next" or "Close". Then it takes both, the empty field and the text on the page
     */
    fun wentWithPress(before: Look, now: Look, t: Typed, leadsAway: Boolean): Boolean {
        val field = field(now, t.field)?.let { now.screen.nodes[it] } ?: return !leadsAway && wentOut(before, now, t.text)
        if (!isEmpty(field) && Clean.text(t.text) in Clean.text(field.text)) return false
        val known = before.screen.nodes.mapTo(HashSet()) { it.box to it.text }
        val new = Message(t.text).placesOn(now).map { now.screen.nodes[it] }.filter { it.box to it.text !in known }
        if (new.isNotEmpty() && new.all { isInLine(it, field) }) return false
        return !leadsAway && isEmpty(field) || wentOut(before, now, t.text)
    }

    /** The messages around one of them, the newest at the end, and how much room there is for them. */
    private class Chat(val messages: List<String>, val height: Int)

    /** Did [text] go out between these two looks? Whoever writes the same every day finds yesterday's words on the page, too. */
    fun wentOut(before: Look, now: Look, text: String): Boolean {
        val message = Message(text)
        val here = message.placesOn(now)
        val was = message.placesOn(before)
        if (here.isEmpty() || was.isEmpty()) return here.isNotEmpty()
        val old = chat(before, was) ?: return false
        val new = chat(now, here) ?: return false
        for (k in 0..NEW) {
            val known = new.messages.dropLast(k)
            val n = minOf(LAST, old.messages.size, known.size)
            if (n == 0 || known.takeLast(n) != old.messages.takeLast(n)) continue
            if (k > 0) return new.messages.takeLast(k).any(message::isIn)
            // Nothing but these words again and again, without a time. Then only one line more tells.
            return new.messages.size > old.messages.size && new.height <= old.height
        }
        // "Delivered" became "Read" as well.
        return new.messages.takeLast(2).any(message::isIn)
    }

    private val todayWords = setOf("today", "сегодня", "היום", "сьогодні", "hoy", "heute", "aujourd'hui", "oggi", "bugün", "dzisiaj")

    /**
     * Do exactly these words stand in the chat below "Today", and not on the side of the other one? Without that line nobody can tell
     * them from those of yesterday.
     * @param above only what stands higher up is the chat. Below that are the stickers to choose from
     */
    fun isFromToday(l: Look, text: String, above: Int = Int.MAX_VALUE): Boolean {
        val wanted = Clean.text(text).ifEmpty { return false }
        val s = l.screen
        fun lines(i: Int) = listOfNotNull(s.nodes[i].text, s.nodes[i].description)
        val seen = s.nodes.indices.filter { l.visible(it) && !s.nodes[it].editable }
        val day = seen.filter { i -> lines(i).any { Clean.text(it) in todayWords } }.minOfOrNull { s.nodes[it].box.bottom } ?: return false
        return seen.any { i ->
            val box = s.nodes[i].box
            val gap = if (s.rtl) box.left else s.width - box.right
            box.top >= day && box.bottom <= above && lines(i).any { Clean.text(it) == wanted } && gap < s.width * THEIRS
        }
    }

    /**
     * Did he write exactly this into this chat himself, on any day? Then it is the chat from the show, and not the one of somebody else with
     * the same name. What the other one wrote stands on the other side. When nothing says whose it is, it counts for nothing.
     */
    fun isHisOwn(l: Look, text: String): Boolean {
        val wanted = Clean.text(text).ifEmpty { return false }
        val s = l.screen
        return s.nodes.indices.any { i ->
            val n = s.nodes[i]
            val before = if (s.rtl) s.width - n.box.right else n.box.left
            val behind = if (s.rtl) n.box.left else s.width - n.box.right
            // Only what stands among the messages counts, and no button there.
            l.visible(i) && !n.editable && before > behind + s.width * CLEARLY && l.rowOf(i).let { it != null && (!n.clickable || it.second == i) } &&
                listOfNotNull(n.text, n.description).map(Clean::text).any { it == wanted || wanted.length >= SURE_WORDS && wanted in it }
        }
    }

    private const val CLEARLY = 0.02f

    /** Some apps read the time and "You" aloud together with the words. Shorter words could be a part of others. */
    private const val SURE_WORDS = 6

    /** What the other one wrote stands at the side where a line begins, and leaves so much room behind it. */
    private const val THEIRS = 0.4f

    private fun chat(l: Look, places: List<Int>): Chat? {
        val s = l.screen
        val newest = places.maxBy { s.nodes[it].box.bottom }
        var list = s.upwards(newest).firstOrNull { it != newest && (s.nodes[it].scrollable || s.nodes[it].role.holdsRows) } ?: return null
        val height = s.nodes[list].box.height
        fun rows() = s.children(list).filter(l::visible)
        while (true) list = rows().singleOrNull()?.takeIf { s.children(it).isNotEmpty() } ?: break
        val all = rows().sortedBy { s.nodes[it].box.top }.map { row ->
            (sequenceOf(row) + s.below(row)).flatMap { sequenceOf(s.nodes[it].text, s.nodes[it].description) }.filterNotNull().joinToString(" ")
        }
        return Chat(all, height)
    }

    /**
     * "Edit message" or "Reply to Anna" stands right above the field, with a cross to get out of it, and in the show it didn't. "Send" would
     * change an old message then. "Anna is typing" stands there too, but nobody can close it.
     * @param button what sends
     * @param known the page of the show, right before it was pressed
     */
    fun isInOtherMode(l: Look, button: Int, known: ScreenPrint, hash: WordHash): Boolean {
        val nodes = l.screen.nodes
        val field = nodes.indices.filter { nodes[it].editable && !nodes[it].password && l.visible(it) && !isSearch(l, it) }
            .minByOrNull { abs(nodes[it].box.centerY - nodes[button].box.centerY) } ?: return false
        val bar = nodes[field].box
        fun isAboveIt(i: Int) = l.visible(i) && !nodes[i].editable && nodes[i].window == nodes[field].window && l.rowOf(i) == null &&
            nodes[i].box.let { it.bottom <= bar.top + EDGE && it.bottom >= bar.top - bar.height * 2 && it.height <= bar.height * 2 }
        val above = nodes.indices.filter(::isAboveIt)
        val crosses = above.filter { i -> nodes[i].clickable && isCross(l, i) }
        return crosses.isNotEmpty() && above.any { t ->
            val says = nodes[t].text
            says?.any(Char::isLetterOrDigit) == true && l.pressable(t).let { it == null || it !in crosses } &&
                crosses.any { abs(nodes[it].box.centerY - nodes[t].box.centerY) <= bar.height } && hash.line(says)?.let { it !in known.texts } == true
        }
    }

    private fun isCross(l: Look, i: Int): Boolean = l.face(i).let { f ->
        !f.hasName || Label(f.name).reading.let { it.rest.isEmpty() && it.meanings.isNotEmpty() && it.meanings.all { m -> m in closing } }
    }

    private val closing = setOf(Meaning.CLOSE, Meaning.CANCEL, Meaning.REMOVE, Meaning.DELETE, Meaning.BACK)
    private const val EDGE = 10

    /** A search field only looks something up. */
    fun isSearch(l: Look, field: Int): Boolean {
        val face = l.face(field)
        val names = listOfNotNull(face.hint, face.description)
        if (names.any { Meaning.SEARCH in Label(it).reading.meanings }) return true
        // Without a name of its own only a label counts. What somebody wrote above it doesn't.
        if (names.isEmpty() && face.labelLabel.reading.let { Meaning.SEARCH in it.meanings && it.rest.isEmpty() }) return true
        return isSearch(l.screen.nodes[field].viewId)
    }

    /** The same for a field that is only known from a task. */
    fun isSearch(m: Mark): Boolean = listOfNotNull(m.hint, m.description).any { Meaning.SEARCH in Label(it).reading.meanings } || isSearch(m.viewId)

    private fun isSearch(viewId: String?): Boolean =
        viewId != null && searchId.containsMatchIn(viewId.substringAfterLast('/').replace(capital, "_").lowercase())

    /** "anna@example.com" in the line of "To" waits there for the rest of the form. */
    fun staysInLine(now: Look, field: Node, text: String): Boolean = Message(text).placesOn(now).all { isInLine(now.screen.nodes[it], field) }

    private fun isInLine(n: Node, field: Node): Boolean = n.box.centerY in field.box.top..field.box.bottom

    /** The same text field on another look. */
    fun field(l: Look, was: Node): Int? {
        val fields = l.screen.nodes.indices.filter { l.screen.nodes[it].editable }
        fun hasItsId(i: Int) = was.viewId != null && l.screen.nodes[i].viewId == was.viewId
        fun isInItsPlace(i: Int) = l.screen.nodes[i].box == was.box

        // When the keyboard goes, some pages move by a hair.
        fun isBesideIt(i: Int) = l.screen.nodes[i].let { n ->
            n.hint == was.hint && n.box.left == was.box.left && n.box.right == was.box.right && abs(n.box.top - was.box.top) * 8 <= was.box.height
        }
        return fields.firstOrNull { hasItsId(it) && isInItsPlace(it) } ?: fields.firstOrNull(::hasItsId) ?: fields.firstOrNull(::isInItsPlace)
            ?: fields.firstOrNull(::isBesideIt)
    }
}
