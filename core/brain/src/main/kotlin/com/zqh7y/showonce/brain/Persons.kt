package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.Look.Companion.usable
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import kotlin.math.abs

/**
 * A right message to the wrong person is a wrong press. Everything that is typed or sent after a person was
 * picked from a list carries that person's name, and is only done when the name is in the title of the open chat.
 */
object Persons {
    /**
     * Who gets what is typed or sent on this screen: the name of the row that led here, as the title writes it.
     * @param hash with it, words that stood on the page with the list are known. They are no person's name either
     * @param known titles that already stood there before a blind press. They fit every chat of the app
     */
    fun whose(look: Look, before: List<Step>, hash: WordHash? = null, known: Set<String> = emptySet()): String? {
        val place = before.indexOfLast { isBlind(it) }
        val left = before.indexOfLast { ends(look, it) }
        // Behind a mere place anybody can be tomorrow. Then only the title of this page says whose it is, and it has to say so every time.
        if (place > left) {
            return whose(look, before.filterNot(::isBlind), hash)?.takeIf { isOpen(look, it) } ?: names(look).firstOrNull { it !in known }
        }
        val pick = before.lastOrNull { ends(look, it) } ?: return null
        val mark = pick.mark ?: return null
        val name = mark.row?.name
        if (pick.kind != StepKind.PICK_IN_LIST || name == null) return null
        if (isOpen(look, name)) return name
        // The list says "Anna", the chat says "My Annie". Then the title has to say the same next time.
        val page = mark.screen.texts + mark.windowTitle
        // If nothing on the page looks like a name, the list has the last word. Then the app asks, and that is better than to trust an arrow.
        return names(look).firstOrNull { t -> hash?.line(t).let { it == null || it !in page } }?.let(::withoutStatus) ?: name
    }

    /** A small button in the bar, whatever its word means, and the title stands beside it as mere text. */
    private fun isBesideTitle(look: Look, name: String, all: List<String>): Boolean {
        val nodes = look.screen.nodes
        val i = nodes.indices.firstOrNull { nodes[it].text == name && look.visible(it) } ?: return false
        if (!nodes[i].clickable || nodes[i].box.width > look.screen.width * WIDE) return false
        return nodes.indices.any { t ->
            t != i && look.pressable(t) == null && look.visible(t) && nodes[t].text != name && nodes[t].text in all &&
                nodes[t].box.top < look.screen.height * TITLE_PART && nodes[i].box.centerY in nodes[t].box.top..nodes[t].box.bottom
        }
    }

    /** This very name is written at the top, and it isn't the button that was pressed before: that one is gone, or it stands in a list beside it. */
    fun isCalled(look: Look, name: String): Boolean = names(look, windows = false).any { Clean.text(it) == Clean.text(name) }

    /**
     * Nobody was picked: the app was still in this chat, or a message at the top led to it. Another day another one can be open. So the
     * title of this page has to be the same then, whatever it says.
     */
    fun leftOpen(look: Look, appName: String? = null): String? =
        names(look).let { all -> all.filterNot { isBesideTitle(look, it, all) }.ifEmpty { all } }.firstOrNull {
            appName == null || !Compare.names(it, appName)
        }?.takeUnless { Numbers.without(Clean.text(it)).trim(' ', ':').let { t -> t in everywhere || t in fields } || isOnlyChanging(it) }?.let(::withoutStatus)

    /** "Name" stands at the top, and the first field below it: that is no chat, whatever goes out of it. */
    fun isForm(look: Look): Boolean = names(look, windows = false).firstOrNull()?.let { Clean.text(it).trim(' ', ':') in fileNames } == true

    /** What is written at the top of the page. A day, a number or a greeting is another one tomorrow, on the same page. */
    fun heading(look: Look): String? = names(look, windows = false).firstOrNull()?.takeUnless { t ->
        // "Waiting for network…" stands there instead of the name for a while.
        t.any(Char::isDigit) || Network.isMissing(t) || Months.heading(t) != null || Clean.words(Clean.text(t)).any { it in changing }
    }

    /** Nothing but a day or a greeting. "Good Vibes" is a chat, and Shani is called like a day in Hebrew. */
    internal fun isOnlyChanging(t: String): Boolean {
        val words = Clean.words(Clean.text(t))
        if (words.isEmpty() || t.count(Char::isDigit) >= PHONE_DIGITS || words.singleOrNull()?.let { it in ordinals } == true) return false
        if (words[0] in goodDay && words.getOrNull(1) in partsOfDay) return true
        val hasNumber = t.any(Char::isDigit)
        return words.all { w -> w.any(Char::isDigit) || w in changing || w in partsOfDay || hasNumber && Months.ofWord(w) != null }
    }

    /**
     * Whoever was chosen in a form is a little button beside the field, or in the lines above it when there are more. The field itself is
     * empty then. Around the field of a chat stand suggestions that are others every day, so only fields at the top count. Beside the address in a
     * browser stands how many pages are open, and that is nobody.
     */
    fun chips(look: Look): Set<String> {
        val s = look.screen
        val out = LinkedHashSet<String>()
        for (f in s.nodes.indices) {
            val field = s.nodes[f].box
            if (!s.nodes[f].editable || !look.visible(f) || look.isOfBrowser(f) || field.centerY * 2 > s.height || field.height > s.height * LINE) continue
            var top = field.top
            for (i in s.nodes.indices) {
                val n = s.nodes[i]
                if (n.editable || !look.visible(i) || n.box.centerY !in field.top..field.bottom || n.box.height > field.height * 2) continue
                val name = if (n.clickable) look.face(i).name else n.text.usable()?.takeIf { look.pressable(i) == null }
                if (name != null) out += name
                top = minOf(top, n.box.top)
            }
            repeat(MOST_LINES) {
                val line = s.nodes.indices.filter { i ->
                    val n = s.nodes[i]
                    n.clickable && !n.editable && look.visible(i) && look.face(i).text != null && n.box.height <= field.height * 3 / 2 &&
                        n.box.bottom <= top + field.height / 4 && n.box.bottom >= top - field.height / 2
                }
                line.mapNotNullTo(out) { look.face(it).name }
                top = line.minOfOrNull { s.nodes[it].box.top } ?: return@repeat
            }
        }
        return out.filterNotTo(LinkedHashSet()) { isVerb(it) || isOnlyChanging(it) }
    }

    /** Apps with several accounts write the one that is signed in on the picture at the top: "Signed in as anna@example.com". */
    fun account(look: Look): String? = look.screen.nodes.let { nodes ->
        // Whoever stands in "To" gets the mail and doesn't send it.
        val getsIt by lazy(LazyThreadSafetyMode.NONE) { chips(look) }
        val atTop = nodes.indices.filter { i ->
            nodes[i].clickable && nodes[i].box.top < look.screen.height * TITLE_PART && look.visible(i) && look.rowOf(i) == null &&
                (nodes[i].text.usable() == null || look.face(i).name !in getsIt)
        }
        val pictures = atTop.associateWith { pictureIn(look, it) }
        atTop.mapNotNull { mail.find(Clean.text(nodes[it].description ?: pictures[it]))?.value }.distinct().singleOrNull()
            ?: atTop.mapNotNull { Accounts.named(nodes[it].description ?: nodes[it].text ?: pictures[it]) }.distinct().singleOrNull()
    } ?: writtenAs(look) ?: cardBeside(look)

    /** Newer apps write the name on the picture and not on the button around it. */
    private fun pictureIn(look: Look, button: Int): String? = look.screen.nodes.let { nodes ->
        if (nodes[button].text.usable() != null || nodes[button].description.usable() != null) return null
        look.screen.below(button).toList().takeIf { all -> all.none { nodes[it].text.usable() != null || nodes[it].clickable } }
            ?.mapNotNull { nodes[it].description.usable() }?.singleOrNull()
    }

    /** "SIM 2" on a button beside the field of a message. */
    private fun cardBeside(look: Look): String? {
        val nodes = look.screen.nodes
        val field = nodes.indices.lastOrNull { nodes[it].editable && look.visible(it) && !SentText.isSearch(look, it) }?.let { nodes[it].box } ?: return null
        return nodes.indices.filter { nodes[it].clickable && look.visible(it) && look.rowOf(it) == null && nodes[it].box.centerY in field.top..field.bottom }
            .mapNotNull { Accounts.card(nodes[it].text ?: nodes[it].description) }.distinct().singleOrNull()
    }

    /** "From me@home.org" where something is written. Nothing else may stand in that line: above a mail to read it is somebody else. */
    private fun writtenAs(look: Look): String? {
        val nodes = look.screen.nodes
        val fields = nodes.indices.filter { nodes[it].editable && look.visible(it) && !SentText.isSearch(look, it) }.ifEmpty { return null }
        fields.firstNotNullOfOrNull { Accounts.writer(nodes[it].hint) }?.let { return it }
        return nodes.indices.filter { look.visible(it) && !nodes[it].editable && look.rowOf(it) == null }
            .mapNotNull { from.matchEntire(Clean.text(nodes[it].text ?: nodes[it].description))?.groupValues?.get(1) }.distinct().singleOrNull()
    }

    private val from = Regex("(?:from|as|sending as|signed in as|от|как|מאת|від|de|von|als|kimden|da|od):?\\s+([\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+)")

    private val mail = Regex("[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+")

    /** Is the page called something else than [heading]? Without any name at the top nobody can tell. */
    fun isCalledElse(look: Look, heading: Long, hash: WordHash): Boolean {
        heading(look) ?: return false
        return titles(look).none { hash.line(it) == heading } && heading !in look.print(hash).texts
    }

    /** What the page says right below the name about who that is. "Online" and the like say only what he does. */
    fun about(look: Look, name: String): List<String> = names(look, windows = false).flatMap(String::lines).map(String::trim).filterNot {
        it.isEmpty() || Compare.names(it, name) || holds(it, name) || States.isState(it) || Presence.isQuiet(it) || Network.isMissing(it)
    }

    /** Messages are written here: a text field in the lower half of the page, or right above the keyboard. */
    fun isChat(look: Look): Boolean = look.screen.let { s ->
        s.nodes.indices.any { i ->
            val n = s.nodes[i]
            n.editable && !n.password && look.visible(i) && !SentText.isSearch(look, i) && n.box.centerY > (s.keyboard?.box?.top ?: s.height) / 2 &&
                !FormField.isPicker(look, i)
        }
    }

    /** Whatever is written or sent here goes to [name]: it is his chat, or he stands in "To" of what is written. */
    fun isFor(look: Look, name: String): Boolean =
        isOpen(look, name) || (!isChat(look) || isLetter(look)) && chips(look).any { Compare.names(it, name) } || isNamedBeside(look, name)

    /** A photo before it goes out: no title at all, no list, and only a line beside the button says for whom it is. */
    private fun isNamedBeside(look: Look, name: String): Boolean {
        val nodes = look.screen.nodes
        if (names(look, windows = false).isNotEmpty() || isChat(look) && nodes.any { it.scrollable || it.role.holdsRows }) return false
        return nodes.indices.any { i ->
            !nodes[i].clickable && look.visible(i) && look.rowOf(i) == null && nodes[i].text.usable()?.let { Compare.names(it, name) } == true
        }
    }

    /** A line for whoever gets it stands at the top, and what is written comes below it. With the keyboard open, that field looks like the one of a chat. */
    private fun isLetter(look: Look): Boolean {
        val s = look.screen
        val fields = s.nodes.indices.filter { s.nodes[it].editable && !s.nodes[it].password && look.visible(it) }
        val first = fields.minByOrNull { s.nodes[it].box.top } ?: return false
        return s.nodes[first].box.centerY * 2 <= s.height && !SentText.isSearch(look, first) && fields.any { s.nodes[it].box.top >= s.nodes[first].box.bottom }
    }

    /** What was pressed last said nothing about who is behind it: a mere place, or a row whose name the app didn't tell. */
    fun isBehindBlind(look: Look, before: List<Step>): Boolean = before.indexOfLast(::isBlind).let { it >= 0 && it > before.indexOfLast { s -> ends(look, s) } }

    fun isBlind(s: Step): Boolean = s.kind == StepKind.PRESS_PLACE ||
        s.kind == StepKind.PRESS && s.expected.newScreen && s.mark?.let { it.row != null && it.row?.name == null && it.saysNothing } == true

    private fun ends(look: Look, s: Step): Boolean = s.kind in ending || s.onlyLeaves ||
        // List and chat can stand side by side. Then no new page comes, only the title is another one.
        s.kind == StepKind.PICK_IN_LIST && (s.expected.newScreen || s.mark?.row?.name?.let { isOpen(look, it) } == true)

    /** The titles of the page itself and of its windows, without what is written on it. */
    fun windowTitles(look: Look): Set<String> = look.screen.let { s ->
        (listOfNotNull(s.title) + s.paneTitles + s.windows.filter { it.active }.mapNotNull { it.title }).toSet()
    }

    private val ending = setOf(StepKind.OPEN_APP, StepKind.HOME)

    /**
     * Is [name] written in the title of what is open right now?
     * @param surely nobody just went there. Then "Anna (2)" may be the second Anna, and not Anna with two new messages
     */
    fun isOpen(look: Look, name: String, surely: Boolean = false): Boolean {
        if (surely && titles(look).any { Compare.onlyByCounter(it, name) }) return false
        val s = look.screen
        if ((listOfNotNull(s.title) + s.paneTitles + s.windows.filter { it.active }.mapNotNull { it.title }).any { holds(it, name) }) return true
        val lines = written(look).let { all -> all.filterNot { slidIn(look, it, all) } }
        // "Back" and "Chats" stand above it or next to it.
        val title = lines.firstOrNull { i ->
            // Some apps draw the bar with the name themselves, and it is only read aloud.
            val isBar = s.nodes[i].text.usable() == null && s.nodes[i].box.width > s.width * WIDE && s.nodes[i].role != Role.IMAGE
            (if (isBar) s.nodes[i].description.usable() else s.nodes[i].text.usable())?.let(::saysSomething) == true
        }?.let { s.nodes[it].box }
        return lines.any { i ->
            if (isBelow(look, i, title) || isOnItsOwn(look, i, title)) return@any false
            val isTitle = title != null && s.nodes[i].box.let { it.centerY in title.top..title.bottom || title.centerY in it.top..it.bottom }
            text(look, i)?.let { if (isTitle) holds(it, name) else isExactly(it, name) } == true
        }
    }

    /** A line below the title that can be pressed by itself is a pinned message. Whoever is in the chat decides what it says. */
    private fun isOnItsOwn(look: Look, i: Int, title: Box?): Boolean {
        if (title == null || look.screen.nodes[i].box.top < title.bottom) return false
        val button = look.pressable(i) ?: return false
        return look.screen.nodes[button].box.let { title.centerY !in it.top..it.bottom }
    }

    /** What is written on the page, and not above it: whoever wrote the first message of a group stands right below its title. */
    private fun isBelow(look: Look, i: Int, title: Box?): Boolean {
        val s = look.screen
        val box = s.nodes[i].box
        if (title == null || box.top < title.bottom) return false
        // Web pages often don't say where the messages begin. Then only the line right below the title counts.
        if (s.isInWeb(i) && box.top > title.bottom + title.height) return true
        return s.upwards(i).drop(1).any { up ->
            val n = s.nodes[up]
            (n.scrollable || n.role.holdsRows || n.role == Role.WEB) && n.box.top >= title.bottom - n.box.height / FEW
        }
    }

    /**
     * What could be the name of a person here. An arrow at the top left says "Navigate up" in everybody's chat, and "Call" stands there,
     * too. Whoever took that for the name would find it again at anybody's. Written as a title, "New" or "Edit" is a name of the page.
     */
    private fun names(look: Look, windows: Boolean = true): List<String> = titles(look, windows) { i ->
        val n = look.screen.nodes[i]
        val isWritten = n.text.usable() != null
        // Some apps draw the bar with the name themselves: one wide thing to press, that is only described.
        val isBar = n.box.width > look.screen.width * WIDE
        isWritten && !n.clickable || (isWritten || !n.clickable || isBar) && !isVerb(n.text.usable() ?: n.description)
    }.filter { t -> t.any(Char::isLetter) && !onlyStatus(Clean.text(t)) }

    /**
     * What may be the name of the team, the shop or the account that is open: a word or two at the top that can be pressed, and that is no
     * button. Nothing else on the page says that the same people stand there in another place.
     */
    fun places(look: Look): Set<String> = look.screen.nodes.let { nodes ->
        nodes.indices.filter { i ->
            nodes[i].clickable && nodes[i].role != Role.TAB && !nodes[i].editable && look.visible(i) && look.rowOf(i) == null &&
                nodes[i].box.top < look.screen.height * TITLE_PART
        }.mapNotNull { nodes[it].text.usable() }.filterNot { isOpenBeside(look, it) }.filterTo(LinkedHashSet()) { t ->
            val words = Clean.words(Clean.text(t))
            words.size in 1..MOST_LINES && t.any(Char::isLetter) && t.none(Char::isDigit) && Label(t).reading.meanings.isEmpty() && !Network.isMissing(t) &&
                !isOnlyChanging(t) &&
                !onlyStatus(Clean.text(t))
        }
    }

    /** On a wide page the chat of somebody is open beside the list, and his name above it says nothing about the list: he is one of those in it. */
    private fun isOpenBeside(look: Look, name: String): Boolean = beside(look) != null && heading(look) == name &&
        look.screen.nodes.indices.any { look.screen.nodes[it].text == name && look.rowOf(it) != null }

    /** A word or two at the top beside the title, that is no button with a known word and doesn't tell the time, a number or how things are going. */
    fun linesOnTop(look: Look): Set<String> = look.screen.nodes.let { nodes ->
        nodes.indices.filter { i ->
            nodes[i].role != Role.TAB && !nodes[i].editable && look.visible(i) && look.rowOf(i) == null && nodes[i].box.top < look.screen.height * TITLE_PART
        }.mapNotNull { nodes[it].text.usable() ?: nodes[it].description.usable() }.filterTo(LinkedHashSet()) { t ->
            Clean.words(Clean.text(t)).size in 1..MOST_LINES && t.any(Char::isLetter) && t.none(Char::isDigit) && !isVerb(t) && !Network.isMissing(t) &&
                !t.trimEnd().let { it.endsWith("…") || it.endsWith("...") } && !isOnlyChanging(t) && !onlyStatus(Clean.text(t))
        }
    }

    /** Of these only the buttons on the same line as the title. */
    fun besideTitle(look: Look): Set<String> {
        val nodes = look.screen.nodes
        val title = written(look).firstOrNull()?.let { nodes[it].box } ?: return emptySet()
        val beside = nodes.indices.filter {
            nodes[it].clickable && look.visible(it) && nodes[it].box.let { b -> title.centerY in b.top..b.bottom && b != title }
        }
            .mapTo(HashSet()) { nodes[it].text }
        return linesOnTop(look).filterTo(LinkedHashSet()) { it in beside }
    }

    /** The small line right below the title of the page, at the same edge: an address, or which account this is. */
    fun belowTitle(look: Look): String? {
        val nodes = look.screen.nodes
        val lines = written(look).filter { nodes[it].text.usable() != null }
        val title = heading(look)?.let { t -> lines.firstOrNull { nodes[it].text.usable() == t } }?.let { nodes[it].box } ?: return null
        return lines.filter { i ->
            val b = nodes[i].box
            b.top - title.bottom in -title.height / 4..title.height / 4 &&
                (abs(b.left - title.left) <= title.height || abs(b.right - title.right) <= title.height)
        }.minByOrNull { nodes[it].box.top }?.let { nodes[it].text.usable() }
    }

    private fun isVerb(t: String?): Boolean = Label(t).reading.let { it.meanings.isNotEmpty() && it.rest.isEmpty() }

    /** What a person would read as the title of this page. */
    internal fun titles(look: Look, windows: Boolean = true, which: (Int) -> Boolean = { true }): List<String> {
        val s = look.screen
        val written = written(look).filter(which).mapNotNull { text(look, it) }
        if (!windows) return written.distinct()
        return (written + listOfNotNull(s.title) + s.paneTitles + s.windows.filter { it.active }.mapNotNull { it.title }).distinct()
    }

    private fun written(look: Look): List<Int> = look.screen.nodes.let { nodes ->
        nodes.indices.filter { i ->
            look.visible(i) && !nodes[i].editable && nodes[i].box.top < look.screen.height * TITLE_PART && look.rowOf(i) == null && text(look, i) != null &&
                !isBigPicture(look, i) && look.screen.upwards(i).none { nodes[it].editable || look.isStrip(it) } && !isIconAtEnd(look, i) &&
                !isOfSearch(look, i)
        }.let { all -> beside(look)?.let { list -> all.filter { nodes[it].box.centerX !in list.left..list.right }.ifEmpty { null } } ?: all }
            .let { all -> all.filterNot { isStripAbove(look, it, all) } }
            .sortedBy { nodes[it].box.top / 40 }
    }

    /** "GO" in the line of the address, or beside the field where something is looked for. It belongs to the field. */
    private fun isOfSearch(look: Look, i: Int): Boolean {
        val nodes = look.screen.nodes
        if (nodes[i].role != Role.BUTTON || !nodes[i].clickable) return false
        return nodes.indices.any { f ->
            nodes[f].editable && look.visible(f) && nodes[f].window == nodes[i].window && nodes[i].box.centerY in nodes[f].box.top..nodes[f].box.bottom &&
                SentText.isSearch(look, f)
        }
    }

    /**
     * A little picture to press at the end of the bar, like the wheel for the settings. Its name is what it does, in a language that may
     * not be known here. The picture of a friend stands at the beginning.
     */
    private fun isIconAtEnd(look: Look, i: Int): Boolean {
        val nodes = look.screen.nodes
        if (nodes[i].text.usable() != null) return false
        val button = (listOf(i) + look.screen.upwards(i)).firstOrNull { nodes[it].clickable } ?: return false
        val b = nodes[button].box
        val width = look.screen.width
        return b.width * 6 < width && b.height * 6 < width && b.width * 3 > b.height * 2 && b.height * 3 > b.width * 2 && b.left * 3 > width * 2
    }

    /**
     * "Playing: Anna" in a thin strip on every page, above the bar with the arrow and the name. The bar is known by its buttons, and the
     * strip has none.
     */
    private fun isStripAbove(look: Look, i: Int, all: List<Int>): Boolean {
        val nodes = look.screen.nodes
        val strip = nodes[i].box
        fun buttons(line: Box) = nodes.indices.count { b ->
            nodes[b].clickable && look.visible(b) && nodes[b].window == nodes[i].window && nodes[b].box.let {
                it.centerY in line.top..line.bottom && it.width < look.screen.width * WIDE
            }
        }
        if (look.pressable(i) != null || buttons(strip) > 0) return false
        return all.any { t -> nodes[t].box.let { it.top >= strip.bottom - strip.height / 2 && it.height > strip.height && buttons(it) >= 2 } }
    }

    /** On a wide page the list of all chats stands beside the one that is open. What is written above the list is no name of that one. */
    internal fun beside(look: Look): Box? {
        val nodes = look.screen.nodes
        val field = nodes.indices.filter {
            nodes[it].editable && !nodes[it].password && look.visible(it) && nodes[it].box.centerY * 2 > look.screen.height && !SentText.isSearch(look, it)
        }.maxByOrNull { nodes[it].box.bottom }?.let { nodes[it].box } ?: return null
        return nodes.indices.filter { i ->
            val b = nodes[i].box
            (nodes[i].role.holdsRows || nodes[i].scrollable) && look.visible(i) && b.height * 2 > look.screen.height &&
                (b.right <= field.left || b.left >= field.right)
        }.map { nodes[it].box }.maxByOrNull { it.area }
    }

    /**
     * "A lake in the evening" is what is on the photo, and nobody's name. On a web page these words come as a text. A little picture beside
     * the name may say whose chat it is.
     */
    private fun isBigPicture(look: Look, i: Int): Boolean = look.screen.nodes[i].let { n ->
        n.role == Role.IMAGE && n.box.width > look.screen.width * WIDE && n.box.height > look.screen.height * TALL
    }

    private fun text(look: Look, i: Int): String? = look.screen.nodes[i].let { it.text.usable() ?: it.description.usable() }

    /** A message that slides in at the top: it can be pressed, and it lies on something that was written there before. */
    private fun slidIn(look: Look, i: Int, written: List<Int>): Boolean {
        val s = look.screen
        val banner = look.pressable(i) ?: return false
        val inside = s.upwards(banner).toSet()
        return written.any { it < banner && it !in inside && s.nodes[it].text != null && s.nodes[it].box.intersect(s.nodes[banner].box) != null }
    }

    /** Not only "Back", "Chat" or "2". */
    private fun saysSomething(text: String): Boolean = Label(text).let { t ->
        t.words.any { w -> w.any(Char::isLetter) && w !in around } && !(t.reading.rest.isEmpty() && t.reading.meanings.all { it in aroundTitles })
    }

    private val aroundTitles = setOf(
        Meaning.BACK, Meaning.CLOSE, Meaning.CANCEL, Meaning.DONE, Meaning.EDIT, Meaning.MENU, Meaning.SEARCH, Meaning.CHAT, Meaning.CHATS, Meaning.MESSAGE,
        Meaning.MESSAGES,
        Meaning.CREATE,
    )

    /** Below the title only the name itself counts, like in "To: Anna". In a group "Anna, online" can stand there. */
    private fun isExactly(line: String, name: String): Boolean {
        if (Compare.names(line, name)) return true
        val t = Label(line).name
        val n = Label(name).name
        return n.isNotEmpty() && t.endsWith(n) && t.removeSuffix(n).let { before -> isApart(before.reversed()) && Clean.words(before).all { it in toWhom } }
    }

    /** The whole name, not a part: "Anna" is not the chat with "Anna K". A status after the name is fine. */
    private fun holds(title: String, name: String): Boolean {
        val t = Label(title).name
        val n = Label(name).name
        if (t.isEmpty() || n.isEmpty()) return false
        if (t == n) return true
        // "Anna, is recording a message…", in whatever language the app speaks.
        States.cut(title)?.let { bare -> if (Label(bare).name == n) return true }
        // Some apps draw the name and what she is doing as one text with two lines. The first of them is the name, as it would be alone.
        val rows = title.trim().lines().map(String::trim)
        if (rows.size == 2 && (isSubtitle(rows[1]) || isWhenSeen(rows[1])) && Label(rows[0]).name == n) return true
        // "Anna 🔥46" is Anna, and she was "Anna 🔥45" yesterday.
        CalledToday.withoutStreak(title)?.let { bare -> return holds(bare, CalledToday.withoutStreak(name) ?: name) }
        val at = t.indexOf(n)
        if (at < 0) return false
        val before = t.substring(0, at)
        val after = t.substring(at + n.length)
        // The name has to end where a word ends: "Dan" is not "Dana".
        if (before.lastOrNull()?.isLetterOrDigit() == true || after.firstOrNull()?.isLetterOrDigit() == true) return false
        // "Anna, online" is Anna. "Anna, Ben" is a group and "Anna (work)" is somebody else.
        return isApart(before.reversed()) && isApart(after) && onlyStatus(before) && onlyStatus(after) && !isPartOfName(after)
    }

    /** "active 20 min ago". "6 members" isn't about when: that is a group. */
    private fun isWhenSeen(line: String): Boolean = line.any(Char::isLetter) && Presence.isQuiet(line) ||
        ago.containsMatchIn(line) && !Presence.warns(line) && isSubtitle(ago.replace(line, " "))

    /** A few words, and no other names and no number of members. */
    internal fun isSubtitle(line: String): Boolean =
        line.none { it.isDigit() || it in ",;&+" } && Clean.words(Clean.text(line)).size in 1..SUBTITLE &&
            // "Friend of Karim": whoever is named inside of a line is written with a big letter.
            line.trim().split(' ').dropWhile { w -> w.none(Char::isLetter) }.drop(1).none { w -> w.firstOrNull()?.isUpperCase() == true }

    /** "Anna Photo" is somebody who is called Photo. Apps set such words apart: "Anna, profile photo". */
    private fun isPartOfName(after: String): Boolean {
        if (after.takeWhile { !it.isLetterOrDigit() }.any { it != ' ' }) return false
        return Clean.words(after).firstOrNull() in things
    }

    /** Apps put a comma, a dash or brackets between a name and what they add. "Anna." and "Anna!" are other people. */
    private fun isApart(part: String): Boolean = part.takeWhile { !it.isLetterOrDigit() }.all { it in SIGNS }

    internal fun isOnlyStatus(part: String): Boolean = onlyStatus(part)

    private fun onlyStatus(part: String): Boolean =
        Clean.words(ago.replace(Numbers.withoutChanging(part), " ")).filter { it.any(Char::isLetterOrDigit) }.all { it in around }

    /** Any other number belongs to the name: "Anna 2" is not Anna. */
    private val ago =
        Regex(
            "(?<![\\p{L}\\d])\\d{1,3}\\s*(?:min|minutes?|m|h|hours?|days?|мин|минуту|минуты|минут|час|часа|часов|ч|день|дня|дней|דקות|דק|שעות|ימים)(?!\\p{L})",
        )
    private const val SIGNS = " ,:-|/()[]·•\"'«»@#<>~"
    private val toWhom = setOf("chat", "with", "to", "conversation", "message", "чат", "с", "кому", "для", "צאט", "עם", "אל", "שיחה")

    /** Words that are also names of people. */
    private val things = setOf(
        "chat", "conversation", "message", "profile", "photo", "picture", "open", "contact", "info", "min",
        "чат", "сообщение", "профиль", "фото", "мин", "צאט", "צ'אט", "שיחה", "פרופיל", "תמונת",
    )

    /** "Anna, last seen recently" is Anna. */
    private fun withoutStatus(title: String): String {
        States.cut(title)?.let { return it }
        val name = title.lineSequence().first().substringBefore(',').trim()
        return if (name.length < title.length && name.any(Char::isLetter) && holds(title, name)) name else title
    }

    /** Below every video the page is called like this. It says nothing about whose it is. */
    private val everywhere = setOf(
        "comments", "replies", "reply", "thread", "conversation", "discussion", "answers",
        "комментарии", "ответы", "ответ", "обсуждение", "ветка", "тред", "беседа",
        "תגובות", "תשובות", "שרשור", "דיון",
    )

    /** Whoever is asked for this makes a thing of his own. A "Title" may also be for a post that others see. */
    private val fileNames = setOf(
        "name", "file name", "filename", "название", "имя файла", "назва", "שם", "שם הקובץ", "שם קובץ",
    )

    /** What stands above the first field of a form. Nobody is called so. */
    private val fields = setOf(
        "name", "title", "file name", "filename", "full name", "first name", "description",
        "имя", "название", "заголовок", "имя файла", "описание", "назва", "опис",
        "שם", "כותרת", "שם הקובץ", "שם קובץ", "תיאור",
    )

    private const val LINE = 0.12f
    private const val MOST_LINES = 3
    private const val SUBTITLE = 4
    private const val PHONE_DIGITS = 7

    /** In Hebrew the days are only numbered, and these are names of people as well. */
    private val ordinals = setOf("ראשון", "שני", "שלישי", "רביעי", "חמישי", "שישי", "שבת")
    private val goodDay = setOf("good", "добрый", "доброе", "доброй")
    private val partsOfDay =
        setOf("morning", "afternoon", "evening", "night", "day", "утро", "день", "вечер", "ночи", "בוקר", "ערב", "צהריים", "לילה", "טוב", "יום")

    /** Days and greetings. */
    private val changing = setOf(
        "today", "yesterday", "tomorrow", "good", "hello", "hi", "hey", "welcome",
        "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday",
        "сегодня", "вчера", "завтра", "добрый", "доброе", "доброй", "привет", "здравствуйте",
        "понедельник", "вторник", "среда", "четверг", "пятница", "суббота", "воскресенье",
        "היום", "אתמול", "מחר", "בוקר", "ערב", "צהריים", "לילה", "שלום", "היי",
        "ראשון", "שני", "שלישי", "רביעי", "חמישי", "שישי", "שבת",
    )

    private const val WIDE = 0.3f
    private const val TALL = 0.12f
    private const val TITLE_PART = 0.2f
    private const val FEW = 50

    /** Words apps write around a name. */
    private val around = setOf(
        "chat", "with", "online", "offline", "conversation", "to", "from", "message", "last", "seen", "recently", "profile", "photo",
        "picture", "open",
        "contact", "info", "active", "typing", "recording", "available", "away", "busy", "now", "today", "yesterday", "at", "ago", "min", "minutes",
        "hour", "hours", "am", "pm", "чат", "с", "в",
        "сети", "печатает", "набирает", "пишет", "записывает", "был", "была", "а", "недавно", "онлайн", "сообщение", "кому", "для", "профиль", "фото",
        "сегодня", "вчера", "назад", "мин", "минут", "минуту", "минуты", "час", "часа", "часов", "только", "что", "היום", "אתמול", "לפני", "שעה",
        "שעתיים", "דקה", "יומיים",
        "נראה",
        "נראתה", "לאחרונה",
        "צ'אט", "צאט", "עם", "מחובר", "מחוברת", "ת", "ה", "מקליד", "מקלידה", "מקליטה", "פעיל", "פעילה", "שיחה", "אל", "פרופיל", "תמונת",
    )
}
