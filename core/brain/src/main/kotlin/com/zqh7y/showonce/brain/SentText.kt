package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.Look.Companion.usable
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

    /** "Seen just now" may still be a word for how far it is, but such words are known. */
    private const val SENTENCE = 3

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
    private class Chat(val messages: List<String>, val height: Int) {
        /** Some apps keep an empty line below the newest message, for a little sign. */
        val foot = messages.takeLastWhile(String::isBlank).size

        fun without(foot: Int): Chat = if (foot == 0) this else Chat(messages.dropLast(foot), height)
    }

    /** Did [text] go out between these two looks? Whoever writes the same every day finds yesterday's words on the page, too. */
    fun wentOut(before: Look, now: Look, text: String): Boolean {
        val message = Message(text)
        val here = message.placesOn(now)
        val was = message.placesOn(before)
        if (here.isEmpty() || was.isEmpty()) return here.isNotEmpty()
        val old = chat(before, was) ?: return false
        val new = chat(now, here) ?: return false
        val foot = minOf(old.foot, new.foot)
        return hasOneMore(old.without(foot), new.without(foot), message)
    }

    private fun hasOneMore(old: Chat, new: Chat, message: Message): Boolean {
        for (k in 0..NEW) {
            val known = new.messages.dropLast(k)
            val n = minOf(LAST, old.messages.size, known.size)
            if (n == 0 || known.takeLast(n) != old.messages.takeLast(n)) continue
            if (k > 0) return new.messages.takeLast(k).any(message::isIn)
            if (new.height > old.height) return false
            // The page is as it was and goes on below, as with "Hey, Delivered" again and again.
            if (new.messages.size > old.messages.size && new.messages.take(old.messages.size) == old.messages) return true
            // The same words again and again. Below the last other line, like an hour, there is one more of them now.
            val a = old.messages.indexOfLast { !message.isIn(it) }
            val b = new.messages.indexOfLast { !message.isIn(it) }
            if (a >= 0 && b >= 0 && old.messages[a] == new.messages[b]) return new.messages.size - b > old.messages.size - a
            // Nothing but these words. Then only one line more tells.
            return new.messages.size > old.messages.size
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
    fun passing(
        l: Look,
        known: Set<Long>,
        hash: WordHash,
    ): List<String> = l.screen.nodes.indices.filter { isPassing(l, it) }.mapNotNull { l.screen.nodes[it].text }.filter { t ->
        isWords(Clean.text(t)) &&
            hash.line(t) !in known
    }

    fun isPassing(l: Look, i: Int): Boolean = l.screen.nodes[i].let { n ->
        l.visible(i) && !n.editable && n.role != Role.TAB && n.box.centerY * 2 > l.screen.height && l.pressable(i) == null && l.rowOf(i) == null
    }

    /** Only the lines that lie at the very bottom and in line with nothing else on the page. In the browser a message has nothing to press either. */
    fun atTheBottom(l: Look): List<String> {
        val nodes = l.screen.nodes
        val texts = nodes.indices.filter { l.visible(it) && !nodes[it].text.isNullOrBlank() }
        return texts.filter { i ->
            val b = nodes[i].box
            isPassing(l, i) && b.top * LOW > l.screen.height * (LOW - 1) &&
                texts.none { o -> o != i && nodes[o].box.let { if (l.screen.rtl) it.right == b.right else it.left == b.left } }
        }.mapNotNull { nodes[it].text }.filter { isWords(Clean.text(it)) }
    }

    private const val LOW = 6

    /** What stands beside the message that has just gone out. */
    enum class Beside {
        /** Only what stood beside the older ones, too. */
        AS_ALWAYS,

        /** A word or a sign that no other message has. It may still change. */
        NEW,

        /** Even a whole sentence, "It will be shown after somebody has looked at it", and not only a word for how far it is. */
        SENTENCE,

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
        // A sticker that is there every day has nothing that is new. It is the lowest thing of his own, and there are more of them now.
        val lowest = own.takeIf { message == null && places.isEmpty() && before.isNotEmpty() && it.size > ownPlaces(before.first()).size }.orEmpty()
        val here = (places.filter { it in own }.ifEmpty { places }.ifEmpty { lowest }).maxByOrNull { nodes[it].box.bottom } ?: return Beside.AS_ALWAYS
        val box = nodes[here].box
        val known = before.flatMapTo(HashSet()) { l -> l.screen.nodes.indices.flatMap { signsOf(l, it) } }
        // In the browser "You 9:05" stands above the words, and beside it what became of them.
        val head = nodes.indices.firstOrNull { i ->
            val b = nodes[i].box
            i != here && now.visible(i) && b.bottom in box.top - box.height / 2..box.top + EDGE && b.left < box.right && b.right > box.left &&
                nodes[i].text.orEmpty().let { hour.containsMatchIn(it) && it.any(Char::isLetter) }
        }?.let { nodes[it].box }
        // On a wide page the rows of other chats stand at the same height.
        val page = pageOf(now)
        val near = nodes.indices.filter { i ->
            val b = nodes[i].box
            if (b.centerX !in page) return@filter false
            if (head != null && b.centerY in head.top..head.bottom && b != head) return@filter now.visible(i) && !nodes[i].clickable && isAmongOthers(now, i)
            i != here && now.visible(i) && !nodes[i].editable && nodes[i].window == nodes[here].window && !now.screen.isAbove(i, here) &&
                b.height <= box.height * 2 && b.centerY >= box.top && b.centerY <= box.bottom + box.height * 3 / 2 && isAmongOthers(now, i)
        }
        val said = withoutQuote(nodes[here].text ?: nodes[here].description, message, before)
        // "[Picture]", and in the next lines the hour and "Sent". Without words of his own nobody knows which line is his.
        val lines = if (message == null) said.orEmpty().lines().map(Clean::text) else listOf(withoutHour(Clean.text(said), text))
        val inside = lines.flatMap { it.split(apart) }.filterNot {
            message?.isIn(it)
                ?: (hash.line(it) in came)
        }
        val new = near.filter { i -> signsOf(now, i).any { it !in known } }
        val sentences = new.filter {
            !nodes[it].clickable && belongsTo(now, it, here, own) && !isAnotherMessage(now, it, here, message == null)
        }.flatMap { signsOf(now, it) }.plus(inside.filter(::says))
            .filter { it !in known && isSentence(it) }
        return when {
            new.any { i -> nodes[i].clickable && isOdd(now.face(i).name) } -> Beside.BUTTON
            sentences.isNotEmpty() -> Beside.SENTENCE
            new.any { !nodes[it].clickable } || inside.any { says(it) && it !in known } -> Beside.NEW
            else -> Beside.AS_ALWAYS
        }
    }

    /** "> at last" above his words: what he answers to stood in the chat before. */
    private fun withoutQuote(raw: String?, message: Message?, before: List<Look>): String? {
        val lines = raw?.lines()?.takeIf { it.size > 1 && message != null } ?: return raw
        val stood = before.flatMapTo(HashSet()) { l -> l.screen.nodes.flatMap { listOfNotNull(it.text, it.description) }.map(Clean::text) }
        return lines.filter { t ->
            message?.isIn(t) == true || Clean.text(t.trimStart { !it.isLetterOrDigit() }).let { it.isEmpty() || it !in stood }
        }.joinToString("\n")
    }

    /**
     * "Will be sent at 11:30": at the message that has just gone out stand words with an hour that isn't its own, and that stood at no
     * message before. So it lies in the app until then. "Seen at 9:05" is a sign that everybody knows.
     */
    fun isForLater(before: List<Look>, now: Look, text: String, came: Set<Long>, hash: WordHash): Boolean {
        val nodes = now.screen.nodes
        val message = Message(text)
        val here = message.placesOn(now).maxByOrNull { nodes[it].box.bottom } ?: return false
        val box = nodes[here].box
        val known = before.flatMapTo(HashSet()) { l -> l.screen.nodes.indices.flatMap { signsOf(l, it) } }
        // On a wide page the rows of other chats stand at the same height.
        val page = pageOf(now)
        val near = nodes.indices.filter { i ->
            val b = nodes[i].box
            b.centerX in page && now.visible(i) && !nodes[i].editable && !nodes[i].clickable && isAmongOthers(now, i) &&
                // The bubble itself says it in some apps, and not the whole list.
                (!now.screen.isAbove(i, here) || b.height <= box.height * 2) &&
                b.bottom >= box.top - box.height / 2 && b.centerY <= box.bottom + box.height * 3 / 2 && !isAnotherMessage(now, i, here, false)
        }
        val pieces = (near + here).distinct().flatMap { listOfNotNull(nodes[it].text, nodes[it].description) }.flatMap { Clean.text(it).split(apart) }
            // "9:05 Will be sent at 11:30"
            .flatMap { p -> ownHour.find(p)?.let { listOf(it.groupValues[1], p.substring(it.value.length)) } ?: listOf(p) }
            .map(String::trim).filterNot(message::isIn)
        val hours = pieces.filter(hourAlone::matches).mapNotNull { anHour.find(it)?.let { h -> minutes(h.value) } }
        return pieces.any { p ->
            val at = anHour.findAll(p).toList().singleOrNull() ?: return@any false
            val said = Clean.text(anHour.replace(p, " "))
            val m = minutes(at.value) ?: return@any false
            Clean.words(said).count { w -> w.any(Char::isLetter) } >= 2 && p !in known && PostSigns.read(said) != PostSign.OUT &&
                hash.line(words(p)) !in came && hours.none { abs(it - m) < A_MOMENT }
        }
    }

    private fun minutes(hour: String): Int? = hour.split(':', '.').mapNotNull(String::toIntOrNull).takeIf { it.size == 2 }?.let { (h, m) -> h * 60 + m }

    private val anHour = Regex("(?<![\\d.:])\\d{1,2}[.:]\\d{2}(?![\\d.:])")

    private val ownHour = Regex("^(\\d{1,2}[.:]\\d{2}) +(?=\\S)")

    /** The app writes "Seen at 9:06" right after "9:05". */
    private const val A_MOMENT = 3

    /** "Good morning 9:05 Sent" in one piece: what stands behind the hour. */
    private fun withoutHour(said: String, text: String?): String {
        val m = text?.let(Clean::text)?.takeIf { it.isNotEmpty() && said.startsWith("$it ") } ?: return said
        return hourBehind.matchEntire(said)?.takeIf { it.groupValues[1] == m }?.groupValues?.get(2) ?: said
    }

    /** The app writes something at his message: the hour, "Sent", or a word nobody knows. */
    fun isMoreThanWords(l: Look, text: String): Boolean {
        val nodes = l.screen.nodes
        val message = Message(text)
        val here = message.placesOn(l).maxByOrNull { nodes[it].box.bottom } ?: return true
        val box = nodes[here].box
        return Clean.text(nodes[here].text ?: nodes[here].description).split(apart).any { !message.isIn(it) && it.isNotBlank() } ||
            nodes.indices.any { i ->
                val b = nodes[i].box
                i != here && l.visible(i) && !nodes[i].editable && !l.screen.isAbove(i, here) && (nodes[i].text ?: nodes[i].description) != null &&
                    b.centerY >= box.top - box.height * 2 && b.centerY <= box.bottom + box.height * 3 / 2 && isAmongOthers(l, i) &&
                    !message.isIn(l.face(i).name)
            }
    }

    /** Words in a row of their own, with an hour of their own below them: somebody wrote that. */
    private fun isAnotherMessage(l: Look, i: Int, here: Int, isWordless: Boolean): Boolean {
        val row = l.rowOf(i) ?: return false
        if (!isWordless && row.second == l.rowOf(here)?.second) return false
        val nodes = l.screen.nodes
        return nodes.indices.any { k ->
            k != i && l.visible(k) && l.rowOf(k)?.second == row.second && nodes[k].text?.let { hourAlone.matches(Clean.text(it)) } == true &&
                nodes[i].box.top < nodes[k].box.top
        }
    }

    /** It stands at this message, and it isn't the answer of a friend that came right after it. */
    private fun belongsTo(l: Look, i: Int, message: Int, own: Set<Int>): Boolean {
        val s = l.screen
        if (i in own || l.rowOf(i).let { it != null && it.second == l.rowOf(message)?.second }) return true
        val a = s.nodes[i].box
        val b = s.nodes[message].box
        return abs(if (s.rtl) a.left - b.left else a.right - b.right) < s.width * CLEARLY
    }

    /** "Is being sent…": whatever it says, it isn't over. */
    private fun goesOn(piece: String): Boolean = piece.trimEnd().let { it.endsWith("…") || it.endsWith("...") }

    private fun isSentence(piece: String): Boolean =
        PostSigns.read(piece) == null && !isMessage(piece) && !goesOn(piece) && Clean.words(piece).count { w -> w.any(Char::isLetter) } >= SENTENCE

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

    /** "Good morning ✓✓" in one text. */
    private val ticks = Regex("\\s+[✓✔]{1,2}$")
    private val besides = Regex("\\s*(?:[,;·•|]\\s+|\\n)")

    /** The words alone, when the app writes the hour and what became of it into the same line: "Good morning, 8:14, Delivered". */
    fun words(raw: String?): String {
        val whole = Clean.text(raw)
        val clean = whole.replace(ticks, "").ifEmpty { whole }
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

    /** From where to where the chat goes. On a wide page the list of all chats stands beside it. */
    private fun pageOf(l: Look): IntRange {
        val list = Persons.beside(l) ?: return 0..l.screen.width
        return if (list.centerX * 2 < l.screen.width) list.right..l.screen.width else 0..list.left
    }

    internal fun isOnHisSide(l: Look, i: Int): Boolean {
        val s = l.screen
        val n = s.nodes[i]
        val page = pageOf(l)
        if (n.box.centerX !in page) return false
        val before = if (s.rtl) page.last - n.box.right else n.box.left - page.first
        val behind = if (s.rtl) n.box.left - page.first else page.last - n.box.right
        // Only what stands among the messages counts, and no button there.
        return before > behind + s.width * CLEARLY && if (n.clickable) l.rowOf(i)?.second == i else isAmongOthers(l, i)
    }

    /** In something that moves by itself: a message, and nothing that belongs to the page. */
    private fun isAmongOthers(l: Look, i: Int): Boolean =
        l.screen.upwards(i).drop(1).any { l.screen.nodes[it].role.holdsRows || l.screen.nodes[it].scrollable } || isLoose(l, i)

    /** A list lies above or below it. The list of all chats at the side doesn't matter. */
    private fun isBesideList(l: Look, i: Int): Boolean = l.screen.nodes.let { all ->
        all.indices.any {
            l.visible(it) && (all[it].role.holdsRows || all[it].scrollable) && all[it].role != Role.WEB &&
                all[i].box.centerX in all[it].box.left..all[it].box.right
        }
    }

    /** A page in the browser says nothing about where its messages are. Then they are what stands between the title and the field, and is no button. */
    private fun isLoose(l: Look, i: Int): Boolean {
        val nodes = l.screen.nodes
        if (l.pressable(i) != null || nodes[i].box.top < l.screen.height * TOP_PART || isBesideList(l, i)) return false
        val field = nodes.indices.filter { nodes[it].editable && l.visible(it) && !isSearch(l, it) }.maxOfOrNull { nodes[it].box.top } ?: return false
        return nodes[i].box.bottom <= field
    }

    /** "You: nice picture". Below a picture there are no sides, so only this says that it was him. */
    fun isFromYou(l: Look, text: String): Boolean {
        val wanted = Clean.text(text).ifEmpty { return false }
        val list = Persons.beside(l)
        return l.screen.nodes.indices.any { i ->
            val n = l.screen.nodes[i]
            l.visible(i) && !n.editable && (list == null || n.box.centerX !in list.left..list.right) &&
                listOfNotNull(n.text, n.description).map(Clean::text).any { t ->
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

    private val clock = Regex("\\d{1,2}[.:]\\d{2}(\\s?$HALF_DAY)?")

    private fun isBelowYou(l: Look, i: Int): Boolean {
        val s = l.screen
        if (s.nodes[i].clickable) return false
        val parent = s.nodes[i].parent.takeIf { it >= 0 } ?: return false
        // The box of one message: "You" at its top, and nobody else's name in it.
        val box = s.children(parent).filter(l::visible)
        return box.size in 2..MOST_IN_BOX && box.first() != i && Clean.text(s.nodes[box.first()].text).replace(hour, "").trimEnd(':', ',', ' ') in youWords
    }

    private val atHour = Regex("^\\d{1,2}[.:]\\d{2}(?:\\s?$HALF_DAY)?\\s+")
    private val hour = Regex("[ ,·•|]+\\d{1,2}[.:]\\d{2}$")
    private val youWords = setOf(
        "you", "me", "вы", "ты", "я", "אתה", "את", "אני", "ви", "ти", "tú", "yo", "du", "ich", "vous", "moi", "tu", "io", "sen", "siz", "ben", "ty", "ja",
        "você", "eu", "jij", "ik", "jag",
        "أنت", "أنا",
    )
    private const val MOST_IN_BOX = 5
    private const val PICTURE = 6

    private fun saidAt(l: Look, i: Int): List<String> = listOfNotNull(l.screen.nodes[i].text, l.screen.nodes[i].description).filter { t ->
        val clean = Clean.text(t)
        PostSigns.read(clean) == null && !Numbers.isNews(clean) && !isTodayLine(clean) && !isHourAndSign(clean)
    }.map(::words)

    /** "9:04 ✓✓" in one text: when it went out and how far it is, and nothing that anybody said. */
    private fun isHourAndSign(clean: String): Boolean =
        atHour.replaceFirst(clean, "").let { it != clean && PostSigns.read(it) != null }

    /** The lines he wrote or sent himself, as hashes. Short ones like "ok" stand in every chat and prove nothing. */
    fun ownLines(l: Look, hash: WordHash, isProof: Boolean): Set<Long> =
        ownPlaces(l).flatMap { saidAt(l, it) }.filter { !isProof || it.count(Char::isLetterOrDigit) >= SURE_WORDS }.mapNotNullTo(HashSet()) { hash.line(it) }

    /**
     * The lowest thing of his own, as a hash, when it stands there since [before]. A sticker that goes out every day has nothing that is new:
     * there is only one more of them.
     */
    fun oneMore(before: Look, now: Look, hash: WordHash): Long? {
        val lowest = ownPlaces(now).sortedByDescending {
            now.screen.nodes[it].box.bottom
        }.firstNotNullOfOrNull { saidAt(now, it).firstOrNull()?.ifBlank { null } }
        return lowest?.takeIf { wentOut(before, now, it) }?.let(hash::line)
    }

    /** A chat in which nobody has written anything yet. */
    fun isEmpty(l: Look): Boolean {
        if (saidBelowName(l).isNotEmpty()) return false
        val page = pageOf(l)
        return l.screen.nodes.indices.none { i ->
            val n = l.screen.nodes[i]
            l.visible(i) && !n.editable && n.box.centerX in page && (n.text.usable() ?: n.description.usable()) != null && l.pressable(i) == null &&
                isAmongOthers(l, i)
        }
    }

    /** Something of his own without a word stands below "Today": a picture that the app has no name for. */
    fun hasPictureToday(l: Look, above: Int): Boolean {
        val day = dayLine(l) ?: return false
        return ownPlaces(l).any { i ->
            val n = l.screen.nodes[i]
            n.role == Role.IMAGE && n.text.isNullOrBlank() && n.description.isNullOrBlank() && n.box.top >= day && n.box.bottom <= above && isBig(l, i)
        }
    }

    /** No little sign beside a message, like the ticks. */
    private fun isBig(l: Look, i: Int): Boolean = l.screen.nodes[i].box.let { it.width * PICTURE >= l.screen.width && it.height * PICTURE >= l.screen.width }

    /** Is one of these hashes the line "Today" of a page? */
    fun hasDayLine(known: Set<Long>, hash: WordHash): Boolean = todayWords.any { t ->
        hash.line(t) in known || behindToday.any { hash.line(t + it) in known }
    }

    /**
     * Does one of these stand there on his side, below "Today"?
     * @param sent the words that went out here just now. That they stand there says nothing about what comes after them
     */
    fun hasOwnToday(l: Look, lines: Set<Long>, hash: WordHash, sent: List<String> = emptyList()): Boolean {
        val day = dayLine(l) ?: return false
        val texts = sent.map(Clean::text).filter { it.isNotEmpty() }
        return ownPlaces(l).filter { l.screen.nodes[it].box.top >= day }.map { saidAt(l, it) }.any { all ->
            all.any { hash.line(it) in lines || beginsWith(it, lines, hash) } && all.none { t -> texts.any { isOnly(t, it, isShort = true) } }
        }
    }

    /** "[Photo] good morning!": the same thing, and he wrote something below it. */
    private fun beginsWith(raw: String, lines: Set<Long>, hash: WordHash): Boolean {
        val words = Clean.text(raw).split(' ', '\n')
        return (1 until minOf(words.size, FEW + 1)).map { words.take(it).joinToString(" ").trimEnd(',', ':') }
            .any { hash.line(it) in lines && it !in youWords && !Numbers.isNews(it) && PostSigns.read(it) == null }
    }

    /**
     * A picture or a sticker that he sends every day has nothing in the show that was new. But what he sends every day stands on his side from two
     * days before at least, and today it stands there again.
     * @param sent the words that went out here just now
     */
    fun repeatsToday(l: Look, above: Int, sent: List<String> = emptyList()): Boolean {
        val day = dayLine(l) ?: return false
        val texts = sent.map(Clean::text)
        fun says(i: Int) = listOfNotNull(l.screen.nodes[i].text, l.screen.nodes[i].description)
        // "You, 9:05" is only read aloud around the message itself.
        val said = ownPlaces(l).filter { i ->
            l.screen.nodes[i].box.bottom <= above &&
                l.screen.below(i).none { l.visible(it) && says(it).any(String::isNotBlank) }
        }
            .mapNotNull { i ->
                says(i).map(::alone).firstOrNull {
                    it.any(Char::isLetterOrDigit) && it !in youWords && !isOnlySign(it)
                }?.let { l.screen.nodes[i].box.top to it }
            }
        val (today, before) = said.partition { it.first >= day }
        // "[Photo] good morning!" is the picture of every day, and words below it.
        return today.any { (_, t) ->
            val short = howLong.replace(t, "")
            t !in texts && before.count { (_, b) ->
                b == t || howLong.replace(b, "") == short || t.startsWith("$b ") && b.last().let { !it.isLetterOrDigit() }
            } >= DAILY
        }
    }

    /** The words of a message in one piece, without who said it, the hour, and what became of it. Nothing when no words are left. */
    private fun alone(raw: String): String {
        val lines = raw.lines().map(Clean::text).filter { t -> t.isNotEmpty() && !Numbers.isNews(t) && PostSigns.read(t) == null && t !in youWords }
        val all = words(lines.joinToString(" "))
        return spokenAs.matchEntire(all)?.groupValues?.get(2) ?: all
    }

    /** "9:04 – Sent" */
    private fun isOnlySign(
        line: String,
    ): Boolean = hourOfDay.replace(line, " ").trim { !it.isLetterOrDigit() }.let { it.isEmpty() || PostSigns.read(it) != null }

    private val fileName =
        Regex(
            "[\\p{L}\\d)_-]\\.(?:pdf|docx?|odt|xlsx?|csv|pptx?|txt|rtf|zip|rar|" +
                "jpe?g|png|gif|webp|heic|svg|mp3|m4a|ogg|opus|wav|mp4|mov|mkv|avi|vcf|ics|gpx)(?![\\p{L}\\d])",
        )

    /** "You called, 4 min", "Voice message (0:42)": how long it took is another one every time. */
    private val howLong = Regex("(?<=[\\p{L}\\])])[\\s,·•|(–-]+\\d{1,3}(?::\\d{2}){0,2}(?:\\s*\\p{L}{1,8}[.'’׳]?)?(?:\\s*\\d{1,2}\\s*\\p{L}{1,8}[.'’׳]?)?\\)?$")

    private val hourOfDay = Regex("\\d{1,2}[.:]\\d{2}(?:\\s*$HALF_DAY)?")
    private const val DAILY = 2

    /** One of these lines stands there, and it says itself that it is from today: "Told today". */
    fun saysToday(l: Look, lines: Set<Long>, hash: WordHash): Boolean = l.screen.nodes.indices.any { i ->
        val n = l.screen.nodes[i]
        l.visible(i) && !n.editable && !n.clickable && listOfNotNull(n.text, n.description).any { t ->
            hash.line(t) in lines && Clean.words(Clean.text(t)).any { it in todayWords }
        }
    }

    fun hasDay(l: Look): Boolean = dayLine(l) != null

    /** The days stand between the messages. So the one of today would be there, too, and nobody has to guess. */
    fun tellsDays(l: Look): Boolean = l.screen.nodes.indices.any { i ->
        val n = l.screen.nodes[i]
        l.visible(i) && !n.editable && l.rowOf(i)?.second.let { it == null || l.screen.below(it).count(l::visible) <= 1 } &&
            listOfNotNull(n.text, n.description).map(Clean::text).any { isTodayLine(it) || isOtherDay(it) }
    }

    /** Where the messages of today begin. */
    private fun dayLine(l: Look): Int? = l.screen.nodes.indices.filter { i ->
        val n = l.screen.nodes[i]
        l.visible(i) && !n.editable && listOfNotNull(n.text, n.description).any(::isTodayLine)
    }.minOfOrNull { l.screen.nodes[it].box.bottom }

    private val todayWords =
        setOf("today", "сегодня", "היום", "сьогодні", "hoy", "heute", "aujourd'hui", "oggi", "bugün", "dzisiaj", "hoje", "vandaag", "idag", "i dag", "اليوم")

    /** "Today", and "Today, 7:58 AM" where the hour stands above the messages and not beside each of them. */
    private fun isTodayLine(raw: String): Boolean = Clean.text(raw).let { t ->
        t in todayWords || todayAt.matchEntire(t)?.groupValues?.get(1)?.trim() in todayWords
    }

    private val todayAt = Regex("(\\p{L}[\\p{L}' ]*?)(?:[,.·•|:–-]? | (?:at|в|о|ב-?|a las|um|à|alle|às|om|kl\\.?) ?)\\d{1,2}[.:]\\d{2}(?:\\s?$HALF_DAY)?")

    /** Hashes leave out the digits, so one hour stands for all. */
    private val behindToday = listOf(" 7:58", ", 7:58", " · 7:58", ", 7:58 am", " 7:58 am", ", 7:58 pm", " 7:58 pm", " at 7:58", " at 7:58 am", " at 7:58 pm")

    private val yesterdayWords = setOf(
        "yesterday", "вчера", "אתמול", "вчора", "учора", "ayer", "hier", "gestern", "dün", "ieri", "wczoraj", "ontem", "gisteren", "igår", "i går", "أمس",
    )
    private val hourAtEnd = Regex("(?:[,.·•|:–-]? | (?:at|в|о|ב-?|a las|um|à|alle|às|om|kl\\.?) ?)\\d{1,2}[.:]\\d{2}(?:\\s?$HALF_DAY)?$")

    /**
     * The messages fill the page, and no line says from which day they are. So "Today" may lie above, and what he sent himself this morning with it.
     * Two long messages may leave no room even for an hour.
     */
    fun hidesToday(l: Look, list: Int): Boolean {
        val said = l.screen.below(list).filter(l::visible).flatMap { sequenceOf(l.screen.nodes[it].text, l.screen.nodes[it].description) }
            .filterNotNull().map(Clean::text).filter { it.isNotEmpty() }.toList()
        if (said.any { isTodayLine(it) || isOtherDay(it) }) return false
        val box = l.screen.nodes[list].box
        val top = l.screen.below(list).filter { l.visible(it) && (l.screen.nodes[it].text ?: l.screen.nodes[it].description) != null }
            .minOfOrNull { l.screen.nodes[it].box.top } ?: return false
        return top - box.top < box.height / ROOM
    }

    /** A small button lies on the lower end of the messages and belongs to none of them: "4 new", or only an arrow down. */
    fun goesOnBelow(l: Look, list: Int): Boolean {
        val nodes = l.screen.nodes
        val box = nodes[list].box
        return nodes.indices.any { i ->
            val b = nodes[i].box
            i != list && nodes[i].clickable && !nodes[i].editable && l.visible(i) && !l.screen.isAbove(list, i) && !l.screen.isAbove(i, list) &&
                nodes[i].window == nodes[list].window && b.centerX in box.left..box.right && b.top > box.top + box.height / 2 && b.centerY < box.bottom &&
                b.height < box.height / ROOM && b.width < box.width * 3 / 4
        }
    }

    /** A chat that is shorter than its page has nothing above, and that room is empty. */
    private const val ROOM = 5

    /**
     * The lines that stand right below the name of who said them, where a talk is written like a play: "Jan", and below it what he said. Only the
     * first one, and what shares its little box. What the app itself says further down has no name above it.
     */
    fun saidBelowName(l: Look): Set<Int> {
        val nodes = l.screen.nodes
        val field = fieldOf(l) ?: return emptySet()
        val page = pageOf(l)
        val lines = nodes.indices.filter { i ->
            l.visible(i) && !nodes[i].editable && nodes[i].window == nodes[field].window && nodes[i].box.centerX in page &&
                nodes[i].box.bottom <= nodes[field].box.top && (nodes[i].text.usable() ?: nodes[i].description.usable()) != null
        }.sortedBy { nodes[it].box.top }
        val who = Senders.of(l, lines) ?: return emptySet()
        fun isSender(i: Int) = who.isOne(i)
        val out = HashSet<Int>()
        // "Anna, see you there" is only read aloud around what she said.
        for (i in nodes.indices) {
            val aloud = nodes[i].description?.let(Clean::text)?.takeIf { l.visible(i) && it.contains(", ") && who.isName(it.substringBefore(", ")) } ?: continue
            out += l.screen.below(i).filter { it in lines && Clean.text(nodes[it].text).let { t -> t.isNotEmpty() && t in aloud.substringAfter(", ") } }
        }
        if (lines.count(::isSender) < 2) return out
        for ((k, i) in lines.withIndex()) {
            if (!isSender(i)) continue
            val below = lines.drop(k + 1).firstOrNull { nodes[it].box.top >= nodes[i].box.bottom - 2 } ?: continue
            if (isSender(below) || nodes[below].box.top - nodes[i].box.bottom > nodes[i].box.height * 2) continue
            out += below
            val box = nodes[below].parent.takeIf { it >= 0 && it != nodes[i].parent && !l.screen.isAbove(it, i) } ?: continue
            out += l.screen.below(box).filter { it in lines }
        }
        // The name above the first one may be out of view already. Its bubble is built like hers further down.
        fun bubble(i: Int) = nodes[i].parent.takeIf { p -> p >= 0 && l.screen.below(p).count { it in lines } <= IN_BUBBLE }
            ?.let { p -> listOf(l.screen.upwards(i).count(), nodes[p].box.left, nodes[p].box.right) }
        val bubbles = out.mapNotNullTo(HashSet(), ::bubble)
        val first = lines.firstOrNull(::isSender) ?: return out
        out += lines.takeWhile { it != first }.filter { it != who.title && l.pressable(it) == null && bubble(it) in bubbles }
        return out
    }

    /** What a message may have besides its words: how long it is, when it came, that it was read. */
    private const val IN_BUBBLE = 4

    /** The title of a chat, and the small names above the messages. */
    private class Senders(private val l: Look, val title: Int) {
        private val name = Clean.text(l.screen.nodes[title].text)

        fun isName(t: String) = t == name || t in youWords || Clean.words(t).let { it.size in 2..3 && it[0] in youWords && t.none(Char::isDigit) }

        fun isOne(i: Int) = i != title && l.pressable(i) == null && isName(Clean.text(l.screen.nodes[i].text).trimEnd(':'))

        companion object {
            /** @param lines from the top to the bottom */
            fun of(l: Look, lines: List<Int>): Senders? {
                val titles = Persons.titles(l, windows = false).mapTo(HashSet(), Clean::text)
                return lines.firstOrNull { l.pressable(it) == null && Clean.text(l.screen.nodes[it].text) in titles }?.let { Senders(l, it) }
            }
        }
    }

    /**
     * Whether [button] belongs to a message, in a chat where a name stands above each of them. The messages lie side by side in one box, one name in
     * each. A bar at the field that shows the answered message once more has a name as well, but it lies beside the whole talk.
     */
    private fun isOfMessage(l: Look, button: Int, field: Int): Boolean {
        val nodes = l.screen.nodes
        val lines = nodes.indices.filter { l.visible(it) && !nodes[it].editable && nodes[it].window == nodes[field].window && nodes[it].text.usable() != null }
            .sortedBy { nodes[it].box.top }
        val who = Senders.of(l, lines) ?: return false
        val names = lines.filter(who::isOne)
        fun namesIn(box: Int) = names.count { it == box || l.screen.isAbove(box, it) }
        val message = l.screen.upwards(button).drop(1).firstOrNull { namesIn(it) > 0 } ?: return false
        val talk = nodes[message].parent.takeIf { it >= 0 } ?: return false
        return namesIn(message) == 1 && !l.screen.isAbove(message, field) &&
            nodes.indices.any { it != message && nodes[it].parent == talk && nodes[it].box.bottom <= nodes[message].box.top && namesIn(it) == 1 }
    }

    /** "Yesterday", "Saturday, 6:10", "24 December". */
    private fun isOtherDay(clean: String): Boolean = clean.replace(hourAtEnd, "").let { t ->
        t in yesterdayWords || Numbers.isWeekday(t) || Weekdays.isWhole(t) || Numbers.isOnlyDay(t)
    }

    /**
     * Do exactly these words stand in the chat below "Today", and not on the side of the other one? Without that line nobody can tell
     * them from those of yesterday.
     * @param above only what stands higher up is the chat. Below that are the stickers to choose from
     */
    fun isFromToday(l: Look, text: String, above: Int = Int.MAX_VALUE): Boolean {
        val wanted = Clean.text(text).ifEmpty { return false }
        val s = l.screen
        fun lines(i: Int) = listOfNotNull(s.nodes[i].text, s.nodes[i].description)
        // On a wide page the list of all chats says the same words, and "Today" as well.
        val page = pageOf(l)
        val seen = s.nodes.indices.filter { l.visible(it) && !s.nodes[it].editable && s.nodes[it].box.centerX in page }
        val day = seen.filter { i -> lines(i).any(::isTodayLine) }.minOfOrNull { s.nodes[it].box.bottom } ?: return false
        return seen.any { i ->
            val box = s.nodes[i].box
            val gap = if (s.rtl) box.left - page.first else page.last - box.right
            val away = if (s.rtl) page.last - box.right else box.left - page.first
            val isShort = away > gap + s.width * CLEARLY
            box.top >= day && box.bottom <= above && lines(i).any { isOnly(it, wanted, isShort) || isOnly(calm(it), calm(wanted), isShort) } &&
                gap < (page.last - page.first) * THEIRS
        }
    }

    /** "Oi!" and "oi" are the same message. The keyboard makes the one of the other. */
    private fun calm(says: String): String = says.replace(loud, "")

    private val loud = Regex("(?<=[\\p{L}\\d])[!.]+(?=[\\s,;·•|]|$)")

    /** These words, and beside them at most "You", the hour and how far the message is. Some apps read all of it aloud in one piece. */
    private fun isOnly(raw: String, wanted: String, isShort: Boolean = false): Boolean {
        // A sticker has no words, and some apps put its name in brackets then.
        if (Clean.text(raw) == wanted || words(raw).let { it == wanted || it.removeSurrounding("[", "]") == wanted }) return true
        val all = Clean.text(raw)
        // "You, 7:02 AM, ok, Sent": the whole message is one sentence, and the hour stands before the words.
        spokenAs.matchEntire(all)?.destructured?.let { (by, says) ->
            // "8:06 AM · edited, ok, Sent": something may stand beside the hour, too.
            val isIt = listOf(says, says.substringAfter(", ", "")).any { t ->
                t.startsWith(wanted) && t.drop(wanted.length).let { it.isEmpty() || behindIt.matches(it) }
            }
            if (isIt && (isShort || by.substringBefore('/').trim() in youWords)) return true
        }
        // "You: ok, 9:05, Read", whatever "you" is called there: on his side nobody else speaks.
        val said = all.substringAfter(": ", "").takeIf { all.substringBefore(':') in youWords || isShort }.orEmpty()
        if (said.isNotEmpty() && words(said) == wanted) return true
        // "Ok, 9:05, read, edited": what stands behind the hour is about the message, in any language.
        if (isShort && listOf(all, said).any { t -> t.startsWith(wanted) && aboutIt.matches(t.drop(wanted.length)) }) return true
        val pieces = raw.split(pieces).map(Clean::text).filter { it.isNotEmpty() }.let { if (it.firstOrNull() in youWords) it.drop(1) else it }
        if (isShort && saysInLines(raw, wanted)) return true
        fun isBeside(t: String) = t.any(Char::isDigit) && t.none(Char::isLetter) || isHour(t) || PostSigns.read(t) != null
        // Behind the hour comes only what the app has to say about it: "Sent from your watch".
        if (pieces.size > 1 && pieces[0] == wanted && (pieces.drop(1).all(::isBeside) || isShort && isHour(pieces[1]))) return true
        // "You, good morning, 8:32, Sent", whatever "you" is called: the message stands on his side.
        if (isShort && pieces.size > 2 && pieces[1] == wanted && pieces[0].any(Char::isLetter) && hourAlone.matches(pieces[2]) &&
            pieces.drop(2).all(::isBeside)
        ) {
            return true
        }
        return hourBehind.matchEntire(pieces.joinToString(" "))?.let { m ->
            m.groupValues[1] == wanted && m.groupValues[2].let { it.isEmpty() || isBeside(it) }
        } ==
            true
    }

    /** "8:32", and "Sent: 8:32". */
    private fun isHour(piece: String): Boolean = hourAlone.matches(piece.substringAfter(": ").takeIf { calledHour.matches(piece) } ?: piece)

    /** The whole message in one piece: what he answered to, his words or "[Otter]", and in the last line the hour and what became of it. */
    private fun saysInLines(raw: String, wanted: String): Boolean {
        val lines = raw.split('\n').map(Clean::text).filter { it.isNotEmpty() }
        if (lines.size < 2 || !hourFirst.containsMatchIn(lines.last())) return false
        return lines[lines.size - 2].let { it == wanted || it.removeSurrounding("[", "]") == wanted }
    }

    private val pieces = Regex("\\s*[,;·•|/]\\s+|\\n")

    /** "Not today 14:16 Sent": a message, the hour, and what became of it. Whatever it says, it was said in the chat. */
    fun isMessage(line: String): Boolean =
        hourBehind.matchEntire(line)?.groupValues?.get(2)?.let { it.isNotEmpty() && PostSigns.read(it) == PostSign.OUT } == true

    /** "Anna, 6:14, which one?": who said it, when, and what. */
    fun isReadAloud(line: String): Boolean = spoken.matches(line)

    private val spoken = Regex("[^,;·•|]{1,40}[,;·•|]\\s*\\d{1,2}[.:]\\d{2}(\\s*$HALF_DAY)?\\s*[,;·•|].*")

    private val spokenAs = Regex("([^,;·•|]{1,40})[,;·•|]\\s*\\d{1,2}[.:]\\d{2}(?:\\s*$HALF_DAY)?\\s*[,;·•|]\\s*(.+)")

    /** "Sent", "Read, edited": what became of a message that is read aloud. */
    private val behindIt = Regex("(?:\\s*[,;·•|]\\s*\\p{L}+(?: \\p{L}+){0,2}){1,2}")

    /** The hour, and at most three words behind it. */
    private val aboutIt = Regex("[\\s,;·•|]+\\d{1,2}[.:]\\d{2}(?:[\\s,;·•|]+\\p{L}+){0,3}")

    private val hourFirst = Regex("^(?:\\p{L}+: )?[^\\p{L}]*\\d{1,2}[.:]\\d{2}")
    private val calledHour = Regex("\\p{L}+: \\d.*")
    private val hourAlone = Regex("\\d{1,2}[.:]\\d{2}(?:\\s?$HALF_DAY)?")
    private val hourBehind = Regex("(.+?) \\d{1,2}[.:]\\d{2} ?(.*)")

    /**
     * Did he write exactly this into this chat himself, on any day? Then it is the chat from the show, and not the one of somebody else with
     * the same name. What the other one wrote stands on the other side. When nothing says whose it is, it counts for nothing.
     */
    fun isHisOwn(l: Look, text: String): Boolean {
        val wanted = Clean.text(text).ifEmpty { return false }
        return ownPlaces(l).any { i ->
            listOfNotNull(l.screen.nodes[i].text, l.screen.nodes[i].description).any { raw ->
                // Where a message is one piece, the hour and "Delivered" are lines behind the words.
                Clean.text(raw).let { it == wanted || wanted.length >= SURE_WORDS && wanted in it } || isWithHour(raw, wanted)
            }
        }
    }

    /** These words are the first line, then come the hour and perhaps what became of the message, and nothing else. */
    private fun isWithHour(raw: String, wanted: String): Boolean {
        val lines = raw.trim().lines()
        if (Clean.text(lines[0]) != wanted) return false
        val about = lines.drop(1).flatMap { it.split(", ") }.map(Clean::text)
        return about.size in 1..2 && about[0].let { Numbers.isNews(it) && Numbers.hasTime(it) } && about.drop(1).all { PostSigns.read(it) != null }
    }

    private const val TOP_PART = 0.1f
    private const val CLEARLY = 0.02f

    /** Some apps read the time and "You" aloud together with the words. Shorter words could be a part of others. */
    private const val SURE_WORDS = 6

    /** What the other one wrote stands at the side where a line begins, and leaves so much room behind it. */
    private const val THEIRS = 0.3f

    private fun chat(l: Look, places: List<Int>): Chat? {
        val s = l.screen
        fun listOf(i: Int) = s.upwards(i).firstOrNull { it != i && (s.nodes[it].scrollable || s.nodes[it].role.holdsRows) }
        // On a wide page the list of all chats stands beside it, and it says the same words. The messages are those above the field.
        val field = s.nodes.indices.filter { s.nodes[it].editable && l.visible(it) && !isSearch(l, it) }.maxByOrNull { s.nodes[it].box.bottom }
        val above = field?.let { f -> places.filter { p -> s.nodes[f].box.centerX in (listOf(p) ?: p).let { s.nodes[it].box.left..s.nodes[it].box.right } } }
        val newest = above.orEmpty().ifEmpty { places }.maxBy { s.nodes[it].box.bottom }
        val list = listOf(newest) ?: return field?.let { looseChat(l, it) }
        val height = s.nodes[list].box.height
        val all = rowsIn(l, list)
        return Chat(all, height)
    }

    /**
     * Where a message of this run stood in the chat: what was said right before it. Apps take a message away again a moment later, and yesterday's
     * words may be the same.
     */
    class Stand private constructor(private val message: Message, private val text: String?, private val above: List<String>, private val then: List<String>) {
        /** Null when nobody can tell, because neither the message nor what stood above it is in view. */
        fun isThere(l: Look): Boolean? {
            val rows = said(l).ifEmpty { return null }

            // Behind the name of a sticker may stand what became of it, in a word that nobody knows here.
            fun isStill(row: String) = isIt(row, message, text) ||
                text != null && bare(row).let { it.startsWith("$text ") && it.drop(text.length + 1).count { c -> c == ' ' } < 2 }
            fun isBehind(k: Int) = (k + 1 until rows.size).any { isStill(rows[it]) }
            fun places(all: List<String>) = all.indices.filter { k -> all[k] == above.lastOrNull() && (above.size < 2 || all.getOrNull(k - 1) == above[0]) }
            val both = places(rows).lastOrNull()
            // "Today" goes away together with the only message below it.
            val at = both ?: rows.indices.lastOrNull { above.size > 1 && rows[it] == above[0] }
            if (at != null) {
                if (isBehind(at)) return true
                // "Got there" is a line of its own in some apps, and now one stands below this message as well: the same two lines once more.
                if (at != both || !places(rows).any(::isBehind)) return false
                // The same text of the last days looks the same, too. Then only their number tells, as long as the page didn't move.
                return if (rows.first() != then.first()) null else rows.count { isIt(it, message, text) } >= then.count { isIt(it, message, text) }
            }
            return if (rows.any { isIt(it, message, text) }) true else null
        }

        companion object {
            /**
             * Null while it doesn't stand there.
             * @param isWhole the message is nothing but this, like the name of a sticker. "Reply to Anna" isn't the ready answer "Reply"
             */
            fun of(before: Look, now: Look, text: String, isWhole: Boolean): Stand? {
                if (text.isBlank() || !wentOut(before, now, text)) return null
                val message = Message(text)
                val whole = if (isWhole) bare(text) else null
                val rows = said(now)
                val at = rows.indexOfLast { isIt(it, message, whole) }.takeIf { it > 0 } ?: return null
                return Stand(message, whole, rows.subList(maxOf(0, at - 2), at), rows)
            }

            private fun isIt(row: String, message: Message, whole: String?) = if (whole == null) message.isIn(row) else bare(row) == whole

            private fun bare(text: String): String = Clean.words(Clean.text(text)).filter { w -> w.any(Char::isLetterOrDigit) }.joinToString(" ")

            /** Only what was said. The hours and what became of a message stand in lines of their own in some apps, and they change. */
            private fun said(l: Look): List<String> = talk(l).orEmpty().map(Clean::text).mapNotNull { r ->
                r.split(between).filter { PostSigns.read(it) == null }.joinToString(" ").trim().ifEmpty { null }
            }

            private val between = Regex("\\s*[,;·•|\\n]\\s*|(?<![\\d.:])\\d{1,2}[.:]\\d{2}(?![\\d.:])(?:\\s?$HALF_DAY(?!\\p{L}))?")
        }
    }

    /** What stands in the chat above the field, line by line, the newest at the end. */
    private fun talk(l: Look): List<String>? {
        val field = fieldOf(l) ?: return null
        return chatList(l)?.let { rowsIn(l, it, APART) } ?: looseChat(l, field, APART).messages
    }

    private fun fieldOf(l: Look): Int? =
        l.screen.nodes.indices.filter { l.screen.nodes[it].editable && l.visible(it) && !isSearch(l, it) }.maxByOrNull { l.screen.nodes[it].box.bottom }

    /** What the messages lie in: the biggest list above the field. */
    fun chatList(l: Look): Int? {
        val s = l.screen
        val field = fieldOf(l) ?: return null
        val at = s.nodes[field].box
        return s.nodes.indices.filter { i ->
            s.nodes[i].let { n ->
                (n.role.holdsRows || n.scrollable) && n.role != Role.WEB && l.visible(i) && !s.isAbove(i, field) && at.centerX in n.box.left..n.box.right &&
                    n.box.top < at.top - at.height * Surround.TRAY
            }
        }.maxByOrNull { s.nodes[it].box.area }
    }

    private fun rowsIn(l: Look, from: Int, apart: String = " "): List<String> {
        val s = l.screen
        var list = from
        fun rows() = s.children(list).filter(l::visible)
        while (true) list = rows().singleOrNull()?.takeIf { s.children(it).isNotEmpty() } ?: break
        return rows().sortedBy { s.nodes[it].box.top }.map { row ->
            (sequenceOf(row) + s.below(row)).flatMap { sequenceOf(s.nodes[it].text, s.nodes[it].description) }.filterNotNull().joinToString(apart)
        }
    }

    /** A page in the browser has no list for its messages. Then every line above the field is one, and nothing that can be pressed. */
    private fun looseChat(l: Look, field: Int, apart: String = " "): Chat {
        val nodes = l.screen.nodes
        val bar = nodes[field].box
        // The list of all chats beside it is no part of this one.
        val page = pageOf(l)
        val lines = nodes.indices.filter { i ->
            l.visible(i) && !nodes[i].editable && nodes[i].box.centerX in page && nodes[i].window == nodes[field].window && nodes[i].box.bottom <= bar.top &&
                l.pressable(i) == null &&
                (nodes[i].text.usable() ?: nodes[i].description.usable()) != null
        }.sortedBy { nodes[it].box.centerY }
        val rows = ArrayList<ArrayList<Int>>()
        for (i in lines) {
            val same = rows.lastOrNull()?.takeIf { nodes[i].box.centerY < nodes[it[0]].box.bottom }
            if (same != null) same += i else rows += arrayListOf(i)
        }
        return Chat(
            rows.map { r ->
                r.sortedBy { nodes[it].box.left }.joinToString(apart) { nodes[it].text.usable() ?: nodes[it].description.usable().orEmpty() }
            },
            bar.top,
        )
    }

    /**
     * "Edit message" or "Reply to Anna" stands right above the field, with a cross to get out of it, and in the show it didn't. "Send" would
     * change an old message then. "Anna is typing" stands there too, but nobody can close it.
     * @param button what sends
     * @param known the page of the show, right before it was pressed
     * @param pressed the names of what this task presses itself in this chat, like "Reply" beside a message. That is no way out of anything
     */
    fun isInOtherMode(
        l: Look,
        button: Int,
        known: ScreenPrint,
        hash: WordHash,
        his: List<String> = emptyList(),
        all: List<String> = emptyList(),
        pressed: Collection<String> = emptyList(),
    ): Boolean {
        val nodes = l.screen.nodes
        val field = fieldOf(l, button) ?: return false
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
            nodes[i].clickable && (
                isCalledClose(l, i) || !Bubble.has(l, i, field) &&
                    !isOfMessage(l, i, field) && l.face(i).name?.let(Clean::text) !in pressed
                ) &&
                (
                    isAlone(i) || isCross(l, i) ||
                        nodes[i].box.let { it.width * FEW <= l.screen.width } && quotes.any { abs(nodes[it].box.centerY - nodes[i].box.centerY) <= bar.height }
                    )
        }
        return crosses.isNotEmpty() && above.any { t ->
            // Some apps draw everything themselves and only say what it is. The words on a button are its name.
            val says = nodes[t].text.usable() ?: nodes[t].description?.takeIf { l.pressable(t) == null }
            says?.any(Char::isLetterOrDigit) == true && l.pressable(t).let { it == null || it !in crosses } &&
                crosses.any { abs(nodes[it].box.centerY - nodes[t].box.centerY) <= bar.height } && isNews(says, known, hash, his, all)
        }
    }

    /** The field that this button sends. */
    fun fieldOf(l: Look, button: Int): Int? = l.screen.nodes.let { nodes ->
        nodes.indices.filter { nodes[it].editable && !nodes[it].password && l.visible(it) && !isSearch(l, it) }
            .minByOrNull { abs(nodes[it].box.centerY - nodes[button].box.centerY) }
    }

    /**
     * Pictures hang at the field, chosen and never sent, and the next press takes them along. No line says so. They stand between the messages and
     * the field, each with something small beside it that takes it away, and in the show nothing stood there.
     * @param button what sends
     * @param known the page of the show, right before it was pressed
     */
    fun hasPictures(l: Look, button: Int, known: ScreenPrint, hash: WordHash): Boolean {
        val nodes = l.screen.nodes
        val field = fieldOf(l, button) ?: return false
        val bar = nodes[field].box
        fun name(i: Int) = nodes[i].text.usable() ?: nodes[i].description.usable()
        fun isNew(i: Int) = nodes[i].viewId?.let { hash.of(it) in known.ids } != true && hash.line(name(i))?.let { it in known.texts } != true

        val strip = nodes.indices.filter { i ->
            val b = nodes[i].box
            i != button && i != field && l.visible(i) && !nodes[i].editable && nodes[i].window == nodes[field].window && b.height <= bar.height * 2 &&
                b.width * 3 < l.screen.width && b.bottom <= bar.top + EDGE && b.bottom >= bar.top - bar.height * 2 && !Surround.isInTalk(l, i, field)
        }

        // Words beside it: a message with a picture in it, or a line that is read as one.
        val list = Persons.beside(l)
        fun isBesideWords(i: Int) = nodes.indices.any { t ->
            t != i && (list == null || nodes[t].box.centerX !in list.left..list.right) && l.visible(t) && !nodes[t].editable &&
                nodes[t].window == nodes[i].window &&
                l.pressable(t) == null &&
                nodes[t].box.let { it.centerY in nodes[i].box.top..nodes[i].box.bottom } &&
                (nodes[t].text.usable() ?: nodes[t].description?.takeIf { nodes[t].role != Role.IMAGE })?.any(Char::isLetterOrDigit) == true
        }
        val small = strip.filter { nodes[it].clickable && isNew(it) && !isBesideWords(it) }
        if (small.any { i -> Label(name(i)).reading.meanings.let { Meaning.REMOVE in it || Meaning.DELETE in it } }) return true
        val pictures = strip.filter { nodes[it].role == Role.IMAGE && isNew(it) && !isBesideWords(it) }
        return pictures.any { p ->
            val a = nodes[p].box
            small.any { c ->
                val b = nodes[c].box
                c != p && a.area >= b.area && b.centerY in a.top - b.height..a.bottom && maxOf(b.left - a.right, a.left - b.right) <= b.width / 2
            }
        }
    }

    /**
     * "2 photos chosen" on the button beside the field: he has picked something and never sent it, and it goes out with the words. In the show no
     * button there counted anything. "3 new messages" is only the way down. "Remove tickets.pdf" says the same about a file.
     */
    fun hasCounted(l: Look, button: Int, known: Set<Long>, hash: WordHash): Boolean {
        val nodes = l.screen.nodes
        // Enter is pressed in the field itself.
        val field = (if (nodes[button].editable) button else fieldOf(l, button)) ?: return false
        val bar = nodes[field].box
        fun isButton(i: Int) = i != field && l.pressable(i) == i && l.visible(i) && nodes[i].window == nodes[field].window && !nodes[i].editable
        fun isKnown(i: Int) = ChatLines.written(l, i)?.let { ChatLines.isKnown(Clean.text(it), known, hash) } == true

        // What was sent long ago stands among the messages, like the card of a link. And beside the chat stands the list of all the others.
        val talk = chatList(l)?.takeIf { !l.screen.isAbove(it, field) }

        // In some apps the small buttons stand in a row of their own above or below the field.
        fun isBeside(i: Int, isFile: Boolean): Boolean {
            val b = nodes[i].box
            if (b.centerY in bar.top..bar.bottom) return true
            return b.bottom > bar.top - bar.height * 2 && b.top < bar.bottom + bar.height * 2 &&
                (isFile || nodes.indices.any { k -> k != i && isButton(k) && nodes[k].box.centerY in b.top..b.bottom && isKnown(k) })
        }
        return nodes.indices.any { i ->
            isButton(i) && (talk == null || !l.screen.isAbove(talk, i) && nodes[i].box.centerX in nodes[talk].box.let { it.left..it.right }) &&
                listOfNotNull(nodes[i].text, nodes[i].description).map(Clean::text).any { t ->
                    // A file that somebody sent stands in the list, and this one hangs on the field.
                    val isFile = fileName.containsMatchIn(t) && l.rowOf(i) == null
                    val counts = t.any(Char::isDigit) && t.any(Char::isLetter) && '@' !in t && !Numbers.isNews(t) && !Numbers.hasTime(t)
                    (isFile || counts) && isBeside(i, isFile) && !ChatLines.isKnown(t, known, hash)
                }
        }
    }

    /** "In reply to Anna" is the same line as "In reply to Ben" in the show, while it is Anna's chat. */
    private fun isNews(says: String, known: ScreenPrint, hash: WordHash, his: List<String>, all: List<String>): Boolean {
        val line = hash.line(says) ?: return false
        if (line in known.texts) return false
        val text = Clean.text(says)
        return his.none { h -> h.isNotEmpty() && h in text && all.any { hash.line(text.replace(h, it))?.let { l -> l in known.texts } == true } }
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

    private fun isCross(l: Look, i: Int): Boolean = !l.face(i).hasName || isCalledClose(l, i)

    private fun isCalledClose(l: Look, i: Int): Boolean = l.face(i).let { f ->
        f.hasName && Label(f.name).reading.let { it.rest.isEmpty() && it.meanings.isNotEmpty() && it.meanings.all { m -> m in closing } }
    }

    private val closing = setOf(Meaning.CLOSE, Meaning.CANCEL, Meaning.REMOVE, Meaning.DELETE, Meaning.BACK)
    private const val EDGE = 10
    private const val FEW = 5

    /** Between two things that stand in one line of the chat. */
    private const val APART = " · "

    /** A search field only looks something up. So does the one in which a browser shows the address, in every language. */
    fun isSearch(l: Look, field: Int): Boolean {
        if (l.isOfBrowser(field)) return true
        val face = l.face(field)
        val names = listOfNotNull(face.hint, face.description)
        if (names.any { Meaning.SEARCH in Label(it).reading.meanings }) return true
        // Without a name of its own only a label counts. What somebody wrote above it doesn't.
        if (names.isEmpty() && face.labelLabel.reading.let { Meaning.SEARCH in it.meanings && it.rest.isEmpty() }) return true
        return isSearch(l.screen.nodes[field].viewId) || isAddressBar(l, field)
    }

    /** The bar of a browser: the address of a site stands in it, and the site itself lies below it. In any language it takes no message. */
    fun isAddressBar(l: Look, field: Int): Boolean {
        val n = l.screen.nodes[field]
        return n.text?.let { site.matches(it.trim()) } == true && !l.screen.isInWeb(field) &&
            l.screen.nodes.any { it.role == Role.WEB && it.window == n.window && it.box.top >= n.box.centerY }
    }

    private val site = Regex("(?:https?://)?[\\w-]+(?:\\.[\\w-]+)+(?::\\d+)?(?:/\\S*)?")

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
