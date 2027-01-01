package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import kotlin.math.abs

/**
 * What the app itself says in the chat of a friend, or in a strip below the name: "This number belongs to somebody else now", "Anna changed
 * the colours of this chat". Nobody can tell by the form of such a line whether it matters, in no language. So a new one is asked about once.
 */
internal object ChatLines {
    /**
     * @param who whose chat it is. His yes counts for this line in this chat, and not when the same is said of another friend
     * @param known lines that stood on pages of this task before
     * @param mine names and texts that the task brought here itself
     */
    fun of(look: Look, node: Int, who: String, hash: WordHash, known: Set<Long>, mine: List<String>): List<NewLines.New> {
        if (!Persons.isChat(look) || look.question(look.screen.nodes[node].window).isNotEmpty()) return emptyList()
        val lines = lines(look, node)
        val hours = lines.filter { clock.containsMatchIn(written(look, it).orEmpty()) }
        val texts = mine.map(Clean::text).filter { it.isNotEmpty() }
        // A message that is read aloud has its words in it. Whatever stands beside it is something else.
        val aloud = spoken(look, hours, texts)
        val said = said(look, lines - aloud, hours - aloud) + aloud
        // The hour of a message ends anywhere in its bubble.
        val talk = (said - hours.toSet()).ifEmpty { lines.filter { !isDay(written(look, it).orEmpty()) } }.toList()
        // "You sent", "Anna sent": what stands there again and again only belongs to the messages.
        val again = lines.mapNotNull { written(look, it)?.let(Clean::text) }.groupingBy { it }.eachCount().filter {
            it.value > 1 &&
                NewLines.size(it.key) <= SENTENCE
        }
        return lines.filter { i ->
            i !in said && Clean.text(written(look, i)) !in again && !isOneOfThem(look, i, talk) && !isInColumn(look, i, lines) && !look.inAd(i) &&
                !isOlder(look, i, texts) &&
                !NewLines.isInBubble(look, i, node) &&
                !isCard(look, i, node) && !isAddress(written(look, i)) && !isCardOfAddress(look, i) && !isBuiltLike(look, i, said, hours) &&
                (look.pressable(i) == null || NewLines.size(Clean.text(written(look, i))) >= SENTENCE) && !look.screen.isAbove(i, node)
        }.mapNotNull { i ->
            val line = Clean.text(written(look, i))
            if (line in texts || !says(line) || isKnown(line, known, hash) || isWhatHeDoes(line, texts)) return@mapNotNull null
            val rest = texts.sortedByDescending { it.length }.filter { it.length > 1 }.fold(Numbers.without(line)) { t, name -> t.replace(name, " ") }
            NewLines.New(line, "chat: ${Clean.text(who)}: ${Clean.text(rest)}")
        }.distinctBy { it.sign }
    }

    /**
     * "Anna, 7:45 PM, look at this": a message that is read aloud as one sentence, with its hour in the middle. The first piece is her name, or the
     * word before what this task has sent. The app itself has no such word.
     */
    private fun spoken(look: Look, hours: List<Int>, mine: List<String>): Set<Int> {
        val pieces = hours.associateWith {
            spokenBy.find(Clean.text(written(look, it)))?.groupValues
        }.filterValues { it != null }.mapValues { it.value.orEmpty() }
        val him = pieces.values.filter { p -> p[2].split(comma).any { it.trim() in mine } }.map { it[1] }
        return pieces.filterValues { it[1] in him || it[1] in mine }.keys
    }

    /** The app calls this piece of its page the same as the words of two messages with their hour, however much hangs on this one. */
    private fun isBuiltLike(look: Look, i: Int, said: Collection<Int>, hours: List<Int>): Boolean {
        val id = look.screen.nodes[i].viewId ?: return false
        return said.count { it != i && it !in hours && look.screen.nodes[it].viewId == id } >= 2
    }

    /** "heron.example/walks" and nothing else. Nobody is told anything by that. */
    private fun isAddress(raw: String?): Boolean = address.matches(Clean.text(raw))

    /** What can be pressed among the messages beside an address, in the same little group, is the page behind it. */
    private fun isCardOfAddress(look: Look, i: Int): Boolean {
        val card = look.pressable(i) ?: return false
        val s = look.screen
        // Outside of a talk nothing tells it from a card of the app.
        if (s.upwards(i).none { s.nodes[it].scrollable || s.nodes[it].role.holdsRows } && SentText.saidBelowName(look).isEmpty()) return false
        val group = s.nodes[card].parent.takeIf { it >= 0 && s.nodes[it].let { g -> !g.role.holdsRows && !g.scrollable && g.box.height * 4 < s.height } }
            ?: return false
        return s.below(group).any { it != i && !s.isAbove(card, it) && isAddress(written(look, it)) }
    }

    /** The title of a page that somebody sent: a card inside of a message, wherever that one stands in the chat. */
    private fun isCard(look: Look, i: Int, node: Int): Boolean {
        val card = look.pressable(i) ?: return false
        val field = SentText.fieldOf(look, node) ?: return false
        return Bubble.has(look, card, field, isLast = false)
    }

    /** "Anna is typing". */
    private fun isWhatHeDoes(line: String, names: List<String>): Boolean =
        names.any { n -> line.startsWith("$n ") && Clean.words(line.removePrefix("$n ")).let { w -> w.size <= 2 && w.any(Persons::isOnlyStatus) } }

    /** Whatever is written between the bar with the name and the field, on the side of the chat. */
    private fun lines(look: Look, node: Int): List<Int> = inside(look, node).filter { i ->
        look.screen.nodes[i].let { !it.password && it.role != Role.TAB && it.role != Role.IMAGE } && written(look, i) != null
    }

    private fun inside(look: Look, node: Int): List<Int> {
        val nodes = look.screen.nodes
        val window = nodes[node].window
        val field = nodes.indices.filter { nodes[it].editable && nodes[it].window == window && look.visible(it) && !SentText.isSearch(look, it) }
            .maxByOrNull { nodes[it].box.bottom }?.let { nodes[it].box } ?: return emptyList()
        val list = Persons.beside(look)
        val top = barEnds(look, window)
        return nodes.indices.filter { i ->
            val n = nodes[i]
            n.window == window && look.visible(i) && !n.editable && n.box.centerY in top..field.top && n.box.right > field.left && n.box.left < field.right &&
                list?.let { n.box.centerX in it.left..it.right } != true
        }
    }

    /** No message stands there: no words but those that say it is coming, and those on buttons. */
    fun isEmpty(look: Look, node: Int): Boolean = lines(look, node).none { i ->
        val line = written(look, i).orEmpty()
        !goesOn(line) && (look.pressable(i) == null || clock.containsMatchIn(line) || NewLines.size(Clean.text(line)) > SENTENCE)
    }

    /** What stands in the chat right now, to see that it has changed. */
    fun talk(
        look: Look,
        node: Int,
    ): Int = lines(look, node).filterNot { i -> written(look, i).orEmpty().let { isDay(it) || goesOn(it) } }.map { written(look, it) }.hashCode()

    /** Something turns where the messages should be, or a line there says that it isn't through yet. */
    fun isComing(look: Look, node: Int): Boolean = inside(look, node).any { i ->
        look.screen.nodes[i].role == Role.PROGRESS || look.pressable(i) == null && written(look, i)?.let(::goesOn) == true
    }

    /**
     * "Updating…" stands beside the name or in a strip below it, or something turns there: the chat shows what it knew yesterday, and what he sent on
     * another device is still to come. "Anna is typing…" says nothing about that.
     * @return that line, or nothing in it when only a sign turns. Null when the chat is through
     */
    fun updating(look: Look, node: Int): String? {
        val nodes = look.screen.nodes
        val window = nodes[node].window
        val end = barEnds(look, window)
        val list = Persons.beside(look)
        fun isStrip(i: Int) = look.rowOf(i) == null && look.screen.upwards(i).none { nodes[it].scrollable || nodes[it].role.holdsRows } &&
            nodes.indices.any { nodes[it].role.holdsRows && nodes[it].window == window && look.visible(it) && nodes[it].box.top >= nodes[i].box.top }
        val name = Persons.heading(look)?.lineSequence()?.first()?.let(Clean::text)
        return nodes.indices.firstNotNullOfOrNull { i ->
            val b = nodes[i].box
            if (nodes[i].window != window || !look.visible(i) || nodes[i].editable || list != null && b.centerX in list.left..list.right ||
                b.centerY > end && (!isStrip(i) || b.centerY * 2 > look.screen.height)
            ) {
                null
            } else if (nodes[i].role == Role.PROGRESS) {
                ""
            } else {
                listOfNotNull(nodes[i].text, nodes[i].description).flatMap { it.split(pieces) }.firstOrNull { goesOn(it) && !isWhatSheDoes(it, name) }
            }
        }
    }

    /** "Anna, is choosing a sticker…" in one piece, in words that nobody knows. That may be about her or about the chat. */
    fun isMaybeHers(look: Look, line: String): Boolean = line.isNotBlank() && Clean.words(line).none { w -> looksForNews.any(w::startsWith) } &&
        Persons.heading(look)?.let { it.length > line.length && line.trim() in it } == true

    /** How words begin that say "updating", "connecting", "loading" or "in sync" in the languages of the phones. */
    private val looksForNews = (
        "updat refresh connect reconnect load sync обновл соедин подключ загру синхр מעדכן מתחבר טוען מסתנכרן מסנכרן оновл з'єдн підключ завант " +
            "actualiz conect carg sincron actualis connex charg aktualis verbind laden lade lädt synchron aggiorn caric colleg atualiz carreg güncell bağlan " +
            "yükle eşitle aktualiz łącz wczyt ładow bijwerk opdater uppdater anslut ansluter laster laddar připoj načít päivit yhdist ladat"
        ).split(' ')

    private fun isWhatSheDoes(line: String, name: String?): Boolean = Clean.text(line).trimEnd('…', '.', ' ').let { t ->
        val rest = if (name.isNullOrEmpty()) t else t.removePrefix(name).trim()
        rest.isEmpty() || Persons.isOnlyStatus(rest) || States.isState(rest) || isTyping(rest)
    }

    internal fun isTyping(line: String): Boolean = Clean.words(line).let { w -> w.size <= TYPING_WORDS && w.any(typing::contains) }

    /** "She is typing" and "she is recording" in the languages of the phones, because a chat that looks for news says so in the same place. */
    private val typing = (
        "typing writing recording печатает пишет набирает записывает מקליד מקלידה מקליט מקליטה друкує пише набирає записує escribiendo grabando escribe " +
            "écrit écrire enregistre schreibt tippt scrivendo registrando digitando escrevendo gravando yazıyor kaydediyor pisze nagrywa typt opnemen " +
            "skriver spelar píše nahrává kirjoittaa äänittää γράφει ηχογραφεί scrie înregistrează gépel يكتب تكتب يسجل"
        ).split(' ').toSet()
    private const val TYPING_WORDS = 5

    /** "Loading messages…". A smile with three dots behind it was written by somebody. */
    internal fun goesOn(line: String): Boolean =
        line.trimEnd().let { (it.endsWith("…") || it.endsWith("...")) && it.count(Char::isLetter) >= SENTENCE && ':' !in it }

    internal fun written(look: Look, i: Int): String? = look.screen.nodes[i].let { n ->
        n.text?.takeUnless { it.isBlank() }
            ?: n.description?.takeUnless { it.isBlank() }
    }

    /** Below the bar with the name and the buttons beside it. What she does right now stands in it. */
    internal fun barEnds(look: Look, window: Int): Int {
        val nodes = look.screen.nodes
        val high = look.screen.height * BAR
        // On a tablet the same name stands in the list as well.
        val list = Persons.beside(look)
        fun isHere(i: Int) = nodes[i].window == window && look.visible(i) && (list == null || nodes[i].box.centerX !in list.left..list.right)
        val bar = nodes.indices.filter { i ->
            val b = nodes[i].box
            isHere(i) && nodes[i].clickable && !nodes[i].editable && b.top < high && b.width * WIDTHS < look.screen.width
        }.map { nodes[it].box }
        val name = nodes.indices.firstOrNull { isHere(it) && nodes[it].text.let { t -> t != null && Persons.heading(look) == t } }
            ?.let { nodes[it].box }
        val beside = if (name == null) bar else bar.filter { it.top < name.bottom && it.bottom > name.top }
        return beside.maxOfOrNull(Box::bottom) ?: name?.let { it.bottom + it.height } ?: 0
    }

    /** Messages: the hour is a part of the text, it lies in the same bubble, or it stands closer to this one than to any other. */
    private fun said(look: Look, lines: List<Int>, hours: List<Int>): Set<Int> {
        val nodes = look.screen.nodes
        val out = HashSet<Int>()
        fun away(h: Int, i: Int): Int {
            val t = nodes[h].box
            val b = nodes[i].box
            return maxOf(0, t.top - b.bottom, b.top - t.bottom) + maxOf(0, t.left - b.right, b.left - t.right)
        }

        fun isBelow(h: Int, i: Int) = nodes[i].box.top >= nodes[h].box.bottom

        // In one app every hour stands below its message, in the next one above it.
        val words = lines.filter { it !in hours }
        val votes = hours.mapNotNull { h -> words.minByOrNull { away(h, it) }?.let { isBelow(h, it) } }
        val isHourFirst = votes.count { it } * 2 > votes.size
        for (h in hours) {
            val text = Clean.text(written(look, h))
            if (NewLines.size(text) <= SENTENCE || atEnd.containsMatchIn(text)) out += h
            val group = nodes[h].parent
            val beside = if (group < 0) emptyList() else look.screen.below(group).filter { it in lines && it != h }.toList()
            if (beside.size in 1..MOST_IN_BUBBLE && beside.none { it in hours }) {
                out += beside
                continue
            }
            val t = nodes[h].box
            val near = words.filter { away(h, it) <= t.height * 3 / 2 }.sortedBy { away(h, it) }
            val isLevel = { i: Int -> nodes[i].box.top < t.bottom && nodes[i].box.bottom > t.top }
            near.firstOrNull { isLevel(it) || isBelow(h, it) == isHourFirst }?.let { out += it }
        }
        return out
    }

    /** Hers begin at the same edge, and his end at the same one. What the app says stands between them. */
    private fun isOneOfThem(look: Look, i: Int, talk: List<Int>): Boolean {
        val nodes = look.screen.nodes
        val near = look.screen.width / EDGE
        val b = nodes[i].box
        // As wide as the chat itself no message is.
        val isWide =
            b.width * 100 >=
                look.screen.nodes.indices.filter {
                    look.visible(it) && nodes[it].window == nodes[i].window && nodes[it].box.width < b.width * 2
                }.maxOf { nodes[it].box.width } *
                WIDE
        return talk.any { t ->
            val o = nodes[t].box
            val left = abs(o.left - b.left) <= near
            val right = abs(o.right - b.right) <= near
            t != i && if (isWide) left && right else left || right
        }
    }

    /** Some apps show the hour only at his own messages. Hers still stand one below the other on her side, and what the app says is in the middle. */
    private fun isInColumn(look: Look, i: Int, lines: List<Int>): Boolean {
        val nodes = look.screen.nodes
        val near = look.screen.width / EDGE
        val b = nodes[i].box
        val list = Persons.beside(look)
        val wide = look.screen.width
        val (left, right) = if (list == null) {
            0 to wide
        } else if (list.centerX * 2 > wide) {
            0 to list.left
        } else {
            list.right to wide
        }
        if (abs(b.centerX - (left + right) / 2) * MIDDLE <= right - left) return false
        return lines.any { k -> k != i && nodes[k].box.let { abs(it.left - b.left) <= near && abs(it.right - b.right) <= near } }
    }

    /** What he has sent there on another day stands below it, in the same list. So he had it before his eyes then. */
    private fun isOlder(look: Look, i: Int, mine: List<String>): Boolean {
        val nodes = look.screen.nodes
        val (list, _) = look.rowOf(i) ?: return false
        return look.screen.below(list).any { k ->
            nodes[k].box.top >= nodes[i].box.bottom && nodes[k].text?.let { Clean.text(it) in mine } == true && SentText.isOnHisSide(look, k)
        }
    }

    fun isDay(line: String): Boolean = Clean.text(line).let { Numbers.isNews(it) || Numbers.hasTime(it) || Persons.isOnlyChanging(line) }

    /** No date, no state, no count and no call. */
    private fun says(line: String): Boolean {
        val size = NewLines.size(line)
        // "She wrote:" is only read aloud above what she wrote.
        if (line.endsWith(":")) return false
        if (size < FEWEST || isDay(line) && size <= SENTENCE || Numbers.isAmount(line) || Numbers.hasDay(line) && size <= SENTENCE) return false
        if (goesOn(line) || States.isState(line) || Network.isMissing(line)) return false
        if (line.any(Char::isDigit) && size <= FEWEST) return false
        return size > SENTENCE || (Clean.words(line) + line).none { w -> Label(w).reading.meanings.any { it == Meaning.CALL || it == Meaning.VIDEO_CALL } }
    }

    internal fun isKnown(line: String, known: Set<Long>, hash: WordHash): Boolean = hash.line(line) in known || hash.of(line) in known ||
        Numbers.without(line).let { it.isEmpty() || hash.of(it) in known }

    private val clock = Regex("(?<!\\d)\\d{1,2}[.:]\\d{2}(?![\\d.:])")
    private val atEnd = Regex("(?<!\\d)\\d{1,2}[.:]\\d{2}(?:\\s*$HALF_DAY)?(?:[\\s,·•|]+[\\p{L}✓✔]+){0,3}$")
    private val spokenBy = Regex("^([^,]{1,60}), \\d{1,2}[.:]\\d{2}(?: ?$HALF_DAY)?, (.+)$")
    private val comma = Regex(",\\s*")
    private val pieces = Regex("\\n|\\s*[,;·•|]\\s+")
    private const val MOST_IN_BUBBLE = 4
    private const val FEWEST = 3
    private val address = Regex("(?:https?://)?(?:[\\p{L}\\d-]+\\.)+\\p{L}{2,}(?:/\\S*)?")
    private const val SENTENCE = 4
    private const val BAR = 0.12f
    private const val WIDTHS = 4
    private const val EDGE = 100
    private const val WIDE = 70
    private const val MIDDLE = 20
}
