package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.run.PostSigns
import com.zqh7y.showonce.model.Role
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/**
 * Everything on a page of a messenger that is no message and no row: the head, the strips, what lies around the field, the tabs and the line that
 * says whose account it is. In the show it was one way, and he said yes to it that way. Whatever is new there, or is called something else now, is
 * worth one question before the first thing goes out. Nobody has to know what it means. States, counters, days and hours change all the time and
 * say nothing.
 */
internal object Surround {
    /**
     * The chat of [who], right before something goes out there. What the app says between the messages is found by [ChatLines].
     * @param known lines that stood on pages of this task before
     * @param mine names and texts that the task brought here itself
     * @param isSeen this very chat was open before, in the show or on a good day. Elsewhere nobody knows what her own address is
     * @param from the page on which she was opened a moment ago
     */
    fun inChat(
        look: Look,
        node: Int,
        who: String,
        hash: WordHash,
        known: Set<Long>,
        mine: List<String>,
        isSeen: Boolean,
        from: Look? = null,
    ): List<NewLines.New> {
        val nodes = look.screen.nodes
        val window = nodes[node].window
        if (!Persons.isChat(look) || look.question(window).isNotEmpty()) return emptyList()
        val field = field(look, window) ?: return emptyList()
        val bar = nodes[field].box
        val names = (mine.map(Clean::text) + CalledToday.namesIn(who).map(Clean::text)).filter { it.length > 1 }.sortedByDescending { it.length }
        val end = headEnds(look, window)
        val hasList = nodes.indices.any { isTalk(look, it, field) }
        val list = Persons.beside(look)
        // In a thin strip above the bar with the name apps show what plays right now, or a call. That isn't about this chat.
        val name = nodes.indices.firstOrNull { i ->
            nodes[i].window == window && look.visible(i) && nodes[i].box.centerY * UPPER <= look.screen.height &&
                look.rowOf(i) == null && (list == null || nodes[i].box.centerX !in list.left..list.right) &&
                Clean.text(ChatLines.written(look, i)).let { t -> names.any(t::startsWith) }
        }?.let { nodes[it].box }
        val here = nodes.indices.filter { i ->
            val b = nodes[i].box
            nodes[i].window == window && i != node && look.visible(i) && !nodes[i].editable && !nodes[i].password && nodes[i].role != Role.PROGRESS &&
                (list == null || b.centerX !in list.left..list.right) && ChatLines.written(look, i) != null &&
                look.rowOf(i) == null && !isInHeap(look, i, field) && (name == null || b.bottom > name.top || b.height >= name.height) &&
                // On a loose page the last message stands right above the field, and nothing tells it from a strip. There only the app's own
                // sentences are found.
                (b.centerY <= end || b.bottom >= bar.top - bar.height && (hasList || b.top >= bar.top) && !isInTalk(look, i, field))
        }
        // In another language nothing is known, and that says nothing.
        val buttons = here.filter { look.pressable(it) != null }
        if (buttons.size > 1 && buttons.none { ChatLines.isKnown(Clean.text(ChatLines.written(look, it)), known, hash) }) return emptyList()
        val offers = here.filter { isOffer(look, it) }
        return here.flatMap { i ->
            val isButton = look.pressable(i) != null
            // Ready answers lie at the field, and they are others every day.
            if (isButton && nodes[i].box.centerY > end && nodes[i].text.isNullOrBlank().not()) return@flatMap emptyList()
            if (offers.any { o -> nodes[o].box.let { it.top < nodes[i].box.bottom && it.bottom > nodes[i].box.top } }) return@flatMap emptyList()
            val raw = ChatLines.written(look, i).orEmpty()
            if (ChatLines.isKnown(Clean.text(raw), known, hash)) return@flatMap emptyList()
            // Who taps Enter in the show never pressed the button that sends. It is there all the same.
            // "Send as Robin", "Send as SMS" and "Send later" say more than that.
            if (isButton && isPlainSend(raw) && nodes[i].box.centerY in bar.top - bar.height..bar.bottom + bar.height) {
                return@flatMap emptyList()
            }
            if (isBelowName(look, i, names)) {
                // What her own address is nobody knows in a chat that was never open before.
                val isAddress = !isSeen && Clean.words(raw).size == 1 && raw.trim().startsWith('@')
                if (isAddress || Presence.isQuiet(raw) || isHerOwnLine(raw, from) || isShortOffer(look, i, raw)) return@flatMap emptyList()
                return@flatMap news(raw, names, known, hash, isButton, isHers = true).map { NewLines.New(it, "around: ${Clean.text(who)}: $it") }
            }
            // The same in one piece: the name, and below it in the same text what he does right now.
            if (nodes[i].box.centerY <= end && isNameAndQuiet(raw, names)) return@flatMap emptyList()
            // "Anna" and "active 2 hours ago", or "Anna" and "en línea", in one piece of text. The small letter says that it isn't a name.
            val behind = if (nodes[i].box.centerY <= end) names.firstOrNull { Clean.text(raw).startsWith(it) }?.let { raw.trim().drop(it.length) } else null
            val isSmall = behind != null && behind.firstOrNull(Char::isLetter)?.isLowerCase() == true && Clean.words(behind).size <= WITH_TIME && '@' !in behind
            news(raw, names, known, hash, isButton).filterNot {
                behind != null && (isSmall || isSince(it)) && !Presence.warns(it)
            }.map { NewLines.New(it, "around: ${Clean.text(who)}: $it") }
        }.distinctBy { it.sign }
    }

    /** "Send", or "Press Enter to send", and not one word more. */
    private fun isPlainSend(raw: String): Boolean = Clean.words(Clean.text(raw)).filter { it !in enterWords }.let { left ->
        left.size == 1 && Meaning.SEND in Label(left[0]).reading.meanings
    }

    private val enterWords = "press hit tap enter to нажмите нажми чтобы для".split(" ").toSet()

    private fun isNameAndQuiet(raw: String, names: List<String>): Boolean = raw.lines().filter(String::isNotBlank).let { all ->
        all.size in 2..3 && Clean.text(all[0]) in names && all.drop(1).all(Presence::isQuiet)
    }

    /** "at the sea": the few words that every row in the list shows below a name, and hers stood there as well. */
    private fun isHerOwnLine(raw: String, from: Look?): Boolean = from != null && raw.firstOrNull(Char::isLetter)?.isLowerCase() == true && '@' !in raw &&
        !Presence.warns(raw) && !Presence.tellsWho(raw) && from.screen.nodes.indices.any { from.visible(it) && from.screen.nodes[it].text == raw }

    /** "Translate this chat?" with a button beside it. */
    private fun isShortOffer(look: Look, i: Int, raw: String): Boolean =
        raw.trimEnd().lastOrNull() in asking && Clean.words(raw).size <= OFFER && !Presence.warns(raw) &&
            look.screen.nodes.indices.any { k ->
                k != i && look.visible(k) && look.pressable(k) == k &&
                    look.screen.nodes[k].box.let { b -> b.centerY in look.screen.nodes[i].box.let { it.top..it.bottom } }
            }

    private fun isSince(line: String): Boolean = line.count(Char::isDigit) in 1 until PHONE && '@' !in line && Clean.words(line).size <= WITH_TIME

    /** The line right below the name. What it says about when she was there is read by [Presence], and anything else is news. */
    private fun isBelowName(look: Look, i: Int, names: List<String>): Boolean {
        val nodes = look.screen.nodes
        val line = ChatLines.written(look, i) ?: return false
        if (look.pressable(i).let { it != null && ChatLines.written(look, it) == line }) return false
        val heading = Persons.heading(look)
        val b = nodes[i].box
        // On a tablet the same name stands in the list as well.
        return nodes.indices.any { k ->
            val n = nodes[k].box
            nodes[k].window == nodes[i].window && look.visible(k) && ChatLines.written(look, k).let {
                it != null && (it == heading || Clean.text(it) in names)
            } &&
                b.top >= n.centerY && b.top <= n.bottom + n.height / 2 && b.height <= n.height && b.left < n.right && b.right > n.left
        }
    }

    /** "Translate this chat?" with a button that takes it away. As long as nobody answers, nothing is different. */
    private fun isOffer(look: Look, i: Int): Boolean {
        val nodes = look.screen.nodes
        val b = nodes[i].box
        if (look.pressable(i) != null || nodes[i].text?.trimEnd()?.lastOrNull() !in asking) return false
        return nodes.indices.any { k ->
            val c = nodes[k].box
            nodes[k].window == nodes[i].window && nodes[k].clickable && look.visible(k) && c.top < b.bottom && c.bottom > b.top &&
                ChatLines.written(look, k)?.let { Label(Clean.text(it)).reading.meanings.any(closing::contains) } == true
        }
    }

    /**
     * Whose account is on, on the page with all chats: the name on a tab, or a line at the top or the bottom that can't be pressed. Something that
     * always stood there is gone, and this stands there now.
     * @param always lines that stood on every look at this page
     */
    fun onList(look: Look, hash: WordHash, known: Set<Long>, always: Set<Long>): List<String> {
        val nodes = look.screen.nodes
        val today = look.print(hash).texts
        if (always.none { it !in today }) return emptyList()
        val high = look.screen.height
        val list = Persons.beside(look)
        val seen = nodes.indices.filter { i ->
            look.visible(i) && !nodes[i].editable && look.rowOf(i) == null && ChatLines.written(look, i) != null &&
                (list == null || nodes[i].box.centerX in list.left..list.right)
        }
        val tabs = seen.filter { i -> look.pressable(i)?.let { nodes[it].role == Role.TAB || look.isInBar(it) || isAtBottom(look, it) } == true }
        val lines = seen.filter { look.pressable(it) == null && nodes[it].box.let { b -> b.top * EDGE < high || b.bottom * EDGE > high * (EDGE - 1) } }
        fun fresh(i: Int) = news(ChatLines.written(look, i).orEmpty(), emptyList(), known, hash, isButton = false)
        val tabNews = tabs.filter { fresh(it).isNotEmpty() }
        // All of them are called something else: that is another language.
        val isTranslated = tabNews.size > 1 && tabNews.size * 2 > tabs.size
        val names = if (isTranslated) emptyList() else tabNews.flatMap(::fresh)
        val addresses = (tabs + lines).flatMap(::fresh).mapNotNull { Accounts.address.find(it)?.value }
        val accounts = lines.flatMap(::fresh).mapNotNull(Accounts::named)
        return (addresses + accounts + names + listOfNotNull(onHisPicture(look, seen, known, hash))).distinct().filterNot {
            ChatLines.isKnown(Clean.text(it), known, hash)
        }
    }

    /**
     * "My profile, @mia" on his own picture above the list. Some apps say nowhere else which account is on. Of the small buttons up there exactly one
     * is called something else today, and the others are what they were.
     */
    private fun onHisPicture(look: Look, seen: List<Int>, known: Set<Long>, hash: WordHash): String? {
        val nodes = look.screen.nodes
        val buttons = seen.filter { i ->
            val b = nodes[i].box
            look.pressable(i) == i && nodes[i].role != Role.TAB && b.bottom * EDGE < look.screen.height && b.width * NARROW < look.screen.width
        }
        val (same, new) = buttons.partition { ChatLines.isKnown(Clean.text(ChatLines.written(look, it)), known, hash) }
        val raw = new.singleOrNull()?.takeIf { same.isNotEmpty() }?.let { ChatLines.written(look, it) } ?: return null
        Accounts.address.find(raw)?.let { return it.value }
        // Where no address stands, only two things together are an account: what the picture is, and whose.
        val pieces = Clean.text(raw).split(between).map(String::trim).filter { it.any(Char::isLetter) }
        return pieces.lastOrNull()?.takeIf { pieces.size > 1 && !changes(it, isButton = true) }
    }

    /** One of several buttons side by side at the bottom edge, in an app that has no bar for them. */
    private fun isAtBottom(look: Look, i: Int): Boolean {
        val nodes = look.screen.nodes
        val b = nodes[i].box
        val high = look.screen.height
        return b.bottom * EDGE > high * (EDGE - 1) && b.height * EDGE < high && look.rowOf(i) == null && nodes.indices.count { k ->
            nodes[k].clickable && look.visible(k) && nodes[k].window == nodes[i].window && nodes[k].box.top == b.top && nodes[k].box.height == b.height
        } >= FEWEST_TABS
    }

    /** What of this line is new and isn't one of the things that change by themselves. */
    private fun news(raw: String, names: List<String>, known: Set<Long>, hash: WordHash, isButton: Boolean, isHers: Boolean = false): List<String> {
        if (ChatLines.isKnown(Clean.text(raw), known, hash)) return emptyList()
        // A name may have a comma in it.
        return raw.lines().map { line -> names.fold(Clean.text(line)) { t, n -> t.replace(n, " ") } }.flatMap { it.split(between) }.map { part ->
            part.trim {
                !it.isLetterOrDigit() &&
                    it != '@'
            }
        }
            .filter { it.any(Char::isLetter) && !ChatLines.isKnown(it, known, hash) && !(if (isHers) changesBelowName(it) else changes(it, isButton)) }
    }

    /** "3 new", "7 members", "typing…". An hour alone doesn't make a line quiet there: "belongs to somebody else since 8:14". */
    private fun changesBelowName(part: String): Boolean = Presence.isQuiet(part) || !Presence.warns(part) && (
        part.count(Char::isLetter) < 2 || Numbers.isNews(part) || Numbers.isAmount(part) || Numbers.isHowLong(part) || Persons.isOnlyStatus(part) ||
            part.any(Char::isDigit) && part.count(Char::isDigit) < PHONE && '@' !in part && NewLines.size(part) <= COUNTED || ChatLines.goesOn(part) ||
            Network.isMissing(part)
        )

    private fun changes(part: String, isButton: Boolean): Boolean =
        part.count(Char::isLetter) < 2 || part in weekdays || Persons.isOnlyChanging(part) || Numbers.isNews(part) ||
            Numbers.hasTime(part) || Numbers.isAmount(part) || Numbers.isHowLong(part) || States.isState(part) || Persons.isOnlyStatus(part) ||
            Persons.isOnlyStatus(part.replace("-", "")) ||
            part.any(Char::isDigit) && part.count(Char::isDigit) < PHONE && '@' !in part && NewLines.size(part) <= COUNTED || ChatLines.goesOn(part) ||
            ChatLines.isTyping(part) ||
            Network.isMissing(part) ||
            PostSigns.read(part) != null ||
            isTool(part) || isButton && '@' !in part && Label(part).reading.meanings.isNotEmpty()

    /** A button that is called something else after an update of the app, and everybody knows what it does. That is no name of an account. */
    private fun isTool(part: String): Boolean = part in photo || Label(part).reading.let { it.rest.isEmpty() && it.meanings.isNotEmpty() }

    private val photo = setOf(
        "take picture", "take a picture", "take photos", "shoot", "сфотографировать", "снять", "снимок",
        "לצלם", "צילום", "зробити фото", "зняти", "сфотографувати",
        "tomar foto", "hacer foto", "hacer una foto", "prendre une photo", "photo", "foto aufnehmen", "foto machen", "tirar foto", "scatta foto",
        "fai una foto",
        "fotoğraf çek", "zrób zdjęcie", "foto maken", "ta foto", "تصوير", "التقاط صورة",
    )

    /** The bar with the name, and one line below the name. */
    private fun headEnds(look: Look, window: Int): Int {
        val nodes = look.screen.nodes
        val end = ChatLines.barEnds(look, window)
        val list = Persons.beside(look)
        val name =
            Persons.heading(look)?.let { h ->
                nodes.indices.firstOrNull {
                    nodes[it].window == window &&
                        // A web page has the name of the site, and so it is as high as everything on it.
                        nodes[it].box.height * UPPER <= look.screen.height &&
                        (list == null || nodes[it].box.centerX !in list.left..list.right) &&
                        look.visible(it) &&
                        ChatLines.written(look, it) == h
                }
            }
                ?: return end
        return nodes[name].box.let { minOf(maxOf(end, it.bottom), it.bottom + minOf(it.height, look.screen.height / LINES)) }
    }

    internal fun field(look: Look, window: Int): Int? = look.screen.nodes.let { nodes ->
        nodes.indices.filter { nodes[it].editable && !nodes[it].password && nodes[it].window == window && look.visible(it) && !SentText.isSearch(look, it) }
            .maxByOrNull { nodes[it].box.bottom }
    }

    /** The messages move behind the field. What hangs at the field can be moved as well, but it is only as high as itself. */
    internal fun isInTalk(look: Look, i: Int, field: Int): Boolean {
        val nodes = look.screen.nodes
        val bar = nodes[field].box
        if (look.screen.upwards(i).drop(1).any { isTalk(look, it, field) }) return true
        if (isInHeap(look, i, field)) return true
        // Without a list: whatever has the hour of a message beside or below it.
        val list = Persons.beside(look)
        return nodes[i].box.bottom <= bar.top && nodes.indices.any { h ->
            val b = nodes[h].box
            h != i && nodes[h].window == nodes[i].window && look.visible(h) && b.bottom <= bar.top && b.bottom > nodes[i].box.top &&
                (list == null || b.centerX !in list.left..list.right) &&
                isHour(nodes[h].text)
        }
    }

    /** A web page calls nothing a list. But what holds the hours of several messages is the talk. */
    private fun isInHeap(look: Look, i: Int, field: Int): Boolean {
        val nodes = look.screen.nodes
        val hours = nodes.indices.filter { h -> look.visible(h) && nodes[h].box.bottom <= nodes[field].box.top && isHour(nodes[h].text) }
        return look.screen.upwards(i).drop(1).takeWhile { !look.screen.isAbove(it, field) }.any { up -> hours.count { look.screen.isAbove(up, it) } > 1 }
    }

    private fun isHour(text: String?): Boolean = text != null && text.length <= SHORT && Numbers.hasTime(Clean.text(text))

    private fun isTalk(look: Look, i: Int, field: Int): Boolean {
        val n = look.screen.nodes[i]
        val bar = look.screen.nodes[field].box
        return (n.role.holdsRows || n.scrollable) && n.role != Role.WEB && n.box.top < bar.top - bar.height * TRAY && bar.centerX in n.box.left..n.box.right &&
            !look.screen.isAbove(i, field) &&
            look.visible(i)
    }

    /** "quinta-feira": the day of the first message in view stands at the top of many chats. */
    private val weekdays: Set<String> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        "en ru he uk es de fr tr it pl pt nl sv ar cs da fi nb el ro hu".split(' ').map(Locale::forLanguageTag).flatMapTo(HashSet()) { l ->
            DayOfWeek.entries.flatMap { d -> listOf(TextStyle.FULL, TextStyle.FULL_STANDALONE).map { Clean.text(d.getDisplayName(it, l)) } }
        }
    }

    private val between = Regex("\\n|\\s*[;·•|]\\s*|[,.]\\s+")
    private val asking = setOf('?', '؟', '？')
    private val closing = setOf(Meaning.CLOSE, Meaning.CANCEL)

    /** "active 2 hours ago", in a language that needs more words for it. */
    private const val WITH_TIME = 6

    /** The bar with the name ends in this part of the page. */
    private const val UPPER = 8
    private const val EDGE = 6
    private const val FEWEST_TABS = 3

    /** A picture in the bar is never as wide as this part of the page. */
    private const val NARROW = 4
    private const val OFFER = 3

    /** One line is about this part of the page. */
    private const val LINES = 33

    /** The hour of a message, and what became of it. */
    private const val SHORT = 24
    private const val PHONE = 7

    /** "3 new". */
    private const val COUNTED = 2

    /** So many times as high as the field nothing is that hangs at it. */
    const val TRAY = 3
}
