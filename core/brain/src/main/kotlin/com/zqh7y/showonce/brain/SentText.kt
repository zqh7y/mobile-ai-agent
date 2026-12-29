package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.run.PostSign
import com.zqh7y.showonce.brain.run.PostSigns
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenPrint
import kotlin.math.abs

/**
 * No app tells what became of a text: whether the Enter key of the keyboard sent it, or a button that is called "OK", "→" or
 * nothing at all. Only the page shows it: the text left its field and stands in the chat now. Then it went out just like with
 * the button "Send".
 */
internal object SentText {
    /** Kept with "Send" when the message stood in the chat after it, so that it has to stand there next time. No page says this. */
    const val STANDS = "\u0001stands"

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

    /** The page is full of nothing but these words, without a time. One more of them pushes the oldest away, and the page looks as before. */
    fun looksTheSame(before: Look, text: String): Boolean {
        val message = Message(text)
        val was = message.placesOn(before)
        if (was.size < LAST) return false
        return chat(before, was)?.messages?.all(message::isIn) == true
    }

    /**
     * Lines in the lower half that belong to nothing around them: no button, no row, nothing that can be scrolled. "Message sent" comes up
     * like this and goes away again.
     * @param known the words of the pages as they are without it
     */
    fun passing(l: Look, known: Set<Long>, hash: WordHash): List<String> = l.screen.nodes.indices.filter { i ->
        val n = l.screen.nodes[i]
        l.visible(i) && !n.editable && n.role != Role.TAB && n.box.centerY * 2 > l.screen.height && l.pressable(i) == null && l.rowOf(i) == null
    }.mapNotNull { l.screen.nodes[it].text }.filter { t -> isWords(Clean.text(t)) && hash.line(t) !in known }

    /** What stands beside the message that has just gone out. */
    enum class Beside {
        /** Only what stood beside the older ones, too. */
        AS_ALWAYS,

        /** A word or a sign that no other message has. It may still change. */
        NEW,

        /** Something to press that no other message has: the app wants something for this one. */
        BUTTON,
    }

    /**
     * What an app writes at a message says how it went, in words that nobody can list. But those that went well look like the older ones,
     * and the one that didn't gets something to press.
     */
    fun beside(before: List<Look>, now: Look, text: String?, came: Set<Long>, hash: WordHash): Beside {
        val nodes = now.screen.nodes
        val message = text?.let(::Message)
        val places = message?.placesOn(now)
            ?: nodes.indices.filter { i -> now.visible(i) && isAmongOthers(now, i) && nodes[i].text?.let { hash.line(words(it)) in came } == true }
        val own = ownPlaces(now).toSet()
        val here = places.filter { it in own }.ifEmpty { places }.maxByOrNull { nodes[it].box.bottom } ?: return Beside.AS_ALWAYS
        val box = nodes[here].box
        val known = before.flatMapTo(HashSet()) { l -> l.screen.nodes.indices.flatMap { signsOf(l, it) } }
        val near = nodes.indices.filter { i ->
            val b = nodes[i].box
            i != here && now.visible(i) && !nodes[i].editable && nodes[i].window == nodes[here].window && !now.screen.isAbove(i, here) &&
                b.height <= box.height * 2 && b.centerY >= box.top && b.centerY <= box.bottom + box.height * 3 / 2 && isAmongOthers(now, i)
        }
        val inside = Clean.text(nodes[here].text ?: nodes[here].description).split(apart).filterNot { message?.isIn(it) ?: (hash.line(it) in came) }
        val new = near.filter { i -> signsOf(now, i).any { it !in known } }
        return when {
            new.any { i -> nodes[i].clickable && isOdd(now.face(i).name) } -> Beside.BUTTON
            new.any { !nodes[it].clickable } || inside.any { says(it) && it !in known } -> Beside.NEW
            else -> Beside.AS_ALWAYS
        }
    }

    /** "Reply" and "Copy" are offered at every message. */
    private fun isOdd(name: String?): Boolean =
        PostSigns.read(name) == PostSign.LOST || Label(name).reading.let { it.meanings.isEmpty() || it.rest.isNotEmpty() }

    /** What it says, piece by piece. Something without a word is known by its shape. */
    private fun signsOf(l: Look, i: Int): List<String> = l.screen.nodes[i].let { n ->
        val said = listOfNotNull(n.text, n.description).flatMap { Clean.text(it).split(apart) }
        if (n.clickable && said.all { it.isBlank() }) listOf("${n.role} ${n.viewId} ${n.box.width} ${n.box.height}") else said.filter(::says)
    }

    private fun says(piece: String): Boolean = isWords(piece) && PostSigns.read(piece) != PostSign.OUT

    private fun isWords(piece: String): Boolean = piece.any(Char::isLetter) && !Numbers.isNews(piece)

    private val apart = Regex("\\s*[,;·•|]\\s+|\\n|\\.\\s+")

    private val besides = Regex("\\s*(?:[,;·•|]\\s+|\\n)")

    /** The words alone, when the app writes the hour and what became of it into the same line: "Good morning, 8:14, Delivered". */
    fun words(raw: String?): String {
        val clean = Clean.text(raw)
        var end = clean.length
        while (true) {
            val cut = besides.findAll(clean.substring(0, end)).lastOrNull() ?: return clean.substring(0, end)
            val last = clean.substring(cut.range.last + 1, end).trim()
            if (PostSigns.read(last) == null &&
                !(last.any(Char::isDigit) && Numbers.withoutChanging(last).none(Char::isLetterOrDigit))
            ) {
                return clean.substring(0, end)
            }
            end = cut.range.first
        }
    }

    /** Where his own messages stand: on his side, or below "You" when the page writes both on the same side. */
    private fun ownPlaces(l: Look): List<Int> = l.screen.nodes.indices.filter {
        l.visible(it) && !l.screen.nodes[it].editable &&
            (isOnHisSide(l, it) || isBelowYou(l, it))
    }

    private fun isOnHisSide(l: Look, i: Int): Boolean {
        val s = l.screen
        val n = s.nodes[i]
        val before = if (s.rtl) s.width - n.box.right else n.box.left
        val behind = if (s.rtl) n.box.left else s.width - n.box.right
        // Only what stands among the messages counts, and no button there.
        return before > behind + s.width * CLEARLY && if (n.clickable) l.rowOf(i)?.second == i else isAmongOthers(l, i)
    }

    /** In something that moves by itself: a message, and nothing that belongs to the page. */
    private fun isAmongOthers(l: Look, i: Int): Boolean = l.screen.upwards(i).drop(1).any { l.screen.nodes[it].role.holdsRows || l.screen.nodes[it].scrollable }

    /** "You: nice picture". Below a picture there are no sides, so only this says that it was him. */
    fun isFromYou(l: Look, text: String): Boolean {
        val wanted = Clean.text(text).ifEmpty { return false }
        return l.screen.nodes.indices.any { i ->
            val n = l.screen.nodes[i]
            l.visible(i) && !n.editable && listOfNotNull(n.text, n.description).map(Clean::text).any { t ->
                t.substringBefore(':', "").trim() in youWords && words(t.substringAfter(':')).trim() == wanted
            }
        }
    }

    /**
     * What he wrote to whom today, as the list of chats tells it: "You: see you there" below the name, and a time of day beside it. A row
     * with "Yesterday" or without any time tells nothing.
     */
    fun lastOfToday(l: Look): Map<String, String> {
        val out = HashMap<String, String>()
        val s = l.screen
        for (list in s.nodes.indices) {
            if (!s.nodes[list].role.holdsRows || !l.visible(list)) continue
            for (r in l.rows(list)) {
                val name = r.name?.takeUnless { r.ad } ?: continue
                val lines = (sequenceOf(r.node) + s.below(r.node)).filter(l::visible).mapNotNull { s.nodes[it].text }.toList()
                val his = lines.firstOrNull { Clean.text(it.substringBefore(':', "")).trim() in youWords } ?: continue
                if (lines.any { clock.matches(it.trim()) }) out[Clean.text(name)] = words(Clean.text(his).substringAfter(':')).trim()
            }
        }
        return out
    }

    /** The end of a long message is cut off in the list. */
    fun isStartOf(short: String, whole: String): Boolean {
        val all = words(Clean.text(whole)).trim()
        val cut = short.trimEnd('.', '…', ' ')
        return short == all || cut.length < short.length && cut.length >= SURE_WORDS && all.startsWith(cut)
    }

    private val clock = Regex("\\d{1,2}[:.]\\d{2}(\\s?[AaPp]\\.?[Mm]\\.?)?")

    private fun isBelowYou(l: Look, i: Int): Boolean {
        val s = l.screen
        if (s.nodes[i].clickable) return false
        val parent = s.nodes[i].parent.takeIf { it >= 0 } ?: return false
        // The box of one message: "You" at its top, and nobody else's name in it.
        val box = s.children(parent).filter(l::visible)
        return box.size in 2..MOST_IN_BOX && box.first() != i && Clean.text(s.nodes[box.first()].text).trimEnd(':') in youWords
    }

    private val youWords = setOf(
        "you", "me", "вы", "ты", "я", "אתה", "את", "אני", "ви", "ти", "tú", "yo", "du", "ich", "vous", "moi", "tu", "io", "sen", "siz", "ben", "ty", "ja",
        "você", "eu", "jij", "ik", "jag",
        "أنت", "أنا",
    )
    private const val MOST_IN_BOX = 5

    private fun saidAt(l: Look, i: Int): List<String> = listOfNotNull(l.screen.nodes[i].text, l.screen.nodes[i].description).filter { t ->
        val clean = Clean.text(t)
        PostSigns.read(clean) == null && !Numbers.isNews(clean) && clean !in todayWords
    }.map(::words)

    /** The lines he wrote or sent himself, as hashes. Short ones like "ok" stand in every chat and prove nothing. */
    fun ownLines(l: Look, hash: WordHash, isProof: Boolean): Set<Long> =
        ownPlaces(l).flatMap { saidAt(l, it) }.filter { !isProof || it.count(Char::isLetterOrDigit) >= SURE_WORDS }.mapNotNullTo(HashSet()) { hash.line(it) }

    /** Does one of these stand there on his side, below "Today"? */
    fun hasOwnToday(l: Look, lines: Set<Long>, hash: WordHash): Boolean {
        val day = dayLine(l) ?: return false
        return ownPlaces(l).any { i -> l.screen.nodes[i].box.top >= day && saidAt(l, i).any { hash.line(it) in lines } }
    }

    /** One of these lines stands there, and it says itself that it is from today: "Told today". */
    fun saysToday(l: Look, lines: Set<Long>, hash: WordHash): Boolean = l.screen.nodes.indices.any { i ->
        val n = l.screen.nodes[i]
        l.visible(i) && !n.editable && !n.clickable && listOfNotNull(n.text, n.description).any { t ->
            hash.line(t) in lines && Clean.words(Clean.text(t)).any { it in todayWords }
        }
    }

    fun hasDay(l: Look): Boolean = dayLine(l) != null

    /** Where the messages of today begin. */
    private fun dayLine(l: Look): Int? = l.screen.nodes.indices.filter { i ->
        val n = l.screen.nodes[i]
        l.visible(i) && !n.editable && listOfNotNull(n.text, n.description).any { Clean.text(it) in todayWords }
    }.minOfOrNull { l.screen.nodes[it].box.bottom }

    private val todayWords =
        setOf("today", "сегодня", "היום", "сьогодні", "hoy", "heute", "aujourd'hui", "oggi", "bugün", "dzisiaj", "hoje", "vandaag", "idag", "i dag", "اليوم")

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
            box.top >= day && box.bottom <= above && lines(i).any { Clean.text(it) == wanted || words(it) == wanted } && gap < s.width * THEIRS
        }
    }

    /**
     * Did he write exactly this into this chat himself, on any day? Then it is the chat from the show, and not the one of somebody else with
     * the same name. What the other one wrote stands on the other side. When nothing says whose it is, it counts for nothing.
     */
    fun isHisOwn(l: Look, text: String): Boolean {
        val wanted = Clean.text(text).ifEmpty { return false }
        return ownPlaces(l).any { i ->
            listOfNotNull(l.screen.nodes[i].text, l.screen.nodes[i].description).map(Clean::text).any {
                it == wanted ||
                    wanted.length >= SURE_WORDS && wanted in it
            }
        }
    }

    private const val CLEARLY = 0.02f

    /** Some apps read the time and "You" aloud together with the words. Shorter words could be a part of others. */
    private const val SURE_WORDS = 6

    /** What the other one wrote stands at the side where a line begins, and leaves so much room behind it. */
    private const val THEIRS = 0.3f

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
        // Whoever answers sees the message once more above the field. Then the cross beside it is one, whatever it is called.
        val quotes = above.filter { t -> l.pressable(t) == null && nodes[t].text?.let { isQuote(l, field, it) } == true }

        // One small thing to press beside a line, and nothing else on that line to press: it can only be about the line.
        fun isAlone(i: Int) = nodes[i].box.width * 3 < l.screen.width &&
            above.none { it != i && nodes[it].clickable && nodes[it].box.centerY in nodes[i].box.top..nodes[i].box.bottom }
        val crosses = above.filter { i ->
            nodes[i].clickable &&
                (
                    isAlone(i) || isCross(l, i) ||
                        nodes[i].box.let { it.width * FEW <= l.screen.width } && quotes.any { abs(nodes[it].box.centerY - nodes[i].box.centerY) <= bar.height }
                    )
        }
        return crosses.isNotEmpty() && above.any { t ->
            val says = nodes[t].text
            says?.any(Char::isLetterOrDigit) == true && l.pressable(t).let { it == null || it !in crosses } &&
                crosses.any { abs(nodes[it].box.centerY - nodes[t].box.centerY) <= bar.height } && hash.line(says)?.let { it !in known.texts } == true
        }
    }

    /**
     * "Comment as: Bakery" at the field, and in the show another name stood there. Suggestions and what somebody is doing don't say it with a
     * colon.
     */
    fun speaksAsAnother(l: Look, button: Int, known: ScreenPrint, hash: WordHash): Boolean {
        val nodes = l.screen.nodes
        val bar = nodes.indices.filter { nodes[it].editable && !nodes[it].password && l.visible(it) && !isSearch(l, it) }
            .minByOrNull { abs(nodes[it].box.centerY - nodes[button].box.centerY) }?.let { nodes[it].box } ?: return false
        return nodes.indices.any { i ->
            val said = Clean.text(nodes[i].text ?: nodes[i].description)
            val value = said.substringAfter(':', "").trim()
            nodes[i].clickable && !nodes[i].editable && l.visible(i) && l.rowOf(i) == null &&
                nodes[i].box.let { it.bottom <= bar.bottom && it.bottom >= bar.top - bar.height * 2 } &&
                value.any(Char::isLetter) && said.substringBefore(':').any(Char::isLetter) && Clean.words(said).size <= FEW + 1 &&
                hash.line(said) !in known.texts
        }
    }

    /** The name of the one whose chat it is, or words of a message that is on the page as well. */
    private fun isQuote(l: Look, field: Int, text: String): Boolean = Clean.text(text).let { says ->
        val words = " ${Clean.words(says).joinToString(" ")} "
        Persons.titles(l).any { t -> Clean.words(Clean.text(t)).joinToString(" ").let { it.isNotEmpty() && " $it " in words } } ||
            l.screen.nodes.indices.any { i ->
                val n = l.screen.nodes[i]
                l.visible(i) && !n.editable && !n.clickable && n.box.bottom < l.screen.nodes[field].box.top && isAmongOthers(l, i) &&
                    Clean.text(n.text).let { it.length >= FEW && it in says }
            }
    }

    private fun isCross(l: Look, i: Int): Boolean = l.face(i).let { f ->
        !f.hasName || Label(f.name).reading.let { it.rest.isEmpty() && it.meanings.isNotEmpty() && it.meanings.all { m -> m in closing } }
    }

    private val closing = setOf(Meaning.CLOSE, Meaning.CANCEL, Meaning.REMOVE, Meaning.DELETE, Meaning.BACK)
    private const val EDGE = 10
    private const val FEW = 5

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
