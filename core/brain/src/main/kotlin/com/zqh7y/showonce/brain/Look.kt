package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.run.PostSign
import com.zqh7y.showonce.brain.run.PostSigns
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Direction
import com.zqh7y.showonce.model.Neighbour
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.PathStep
import com.zqh7y.showonce.model.Place
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenPrint
import com.zqh7y.showonce.model.WindowInfo
import com.zqh7y.showonce.model.WindowKind
import kotlin.math.abs
import kotlin.math.max

/** What a button is called, wherever the app has written it. */
class Face(val text: String?, val description: String?, val hint: String?, val label: String?, val title: String? = null) {
    val textLabel = Label(text)
    val descriptionLabel = Label(description)
    val hintLabel = Label(hint)
    val labelLabel = Label(label)
    val hasName: Boolean get() = !textLabel.isEmpty || !descriptionLabel.isEmpty

    /** The best name for a person. */
    val name: String? get() = title ?: text ?: description ?: label ?: hint
}

/** One row of a list, as a person sees it. */
class Row(
    val node: Int,
    val name: String?,
    val lead: String?,
    val position: Int,
    val real: Boolean,
    val ad: Boolean,
    /** The whole line, when nothing is written in the row and it is only read aloud. */
    val spoken: String? = null,
    /** The same without the words that most of these rows begin with, like "Letters with". */
    val own: String? = null,
)

/**
 * One look at a screen. Works out once what several parts of the brain need: which things can be pressed, what they are
 * called, which rows a list has, and what covers what.
 */
class Look(private val raw: Screen) {
    /** An app that hides its ids gives the same one to everything. That is as good as none. And web pages often don't call a list a list. */
    val screen: Screen = WebLists.named(
        if (raw.nodes.none { it.viewId.isHidden() }) raw else raw.copy(nodes = raw.nodes.map { if (it.viewId.isHidden()) it.copy(viewId = null) else it }),
    ).let(Sheets::joined)
    private val nodes: List<Node> = screen.nodes
    private val faces = HashMap<Int, Face>()

    /** Only windows of apps. Ours, the keyboard and the system bars are never searched. */
    private val appWindow: BooleanArray = BooleanArray(screen.windows.size) {
        screen.windows[it].kind.let { k -> k == WindowKind.APP || k == WindowKind.OTHER }
    }

    val area: Box = Box(0, 0, screen.width, screen.height)

    /** Was this look made from this very screen? */
    fun isOf(s: Screen): Boolean = raw === s

    fun inApp(i: Int): Boolean = nodes[i].window.let { it !in appWindow.indices || appWindow[it] }

    /** Can be seen by a person right now, at least a good part of it. */
    fun visible(i: Int): Boolean {
        val n = nodes[i]
        if (!n.visible || n.box.isEmpty || !inApp(i)) return false
        val seen = n.box.intersect(area) ?: return false
        return seen.area * 5 >= n.box.area * 2 || seen.height >= 40 && seen.width >= 40
    }

    /**
     * The same page as if the screen were as high as all of it, or null when nothing is out of view. Many apps also tell what isn't in
     * view: below it the top is right and the bottom is cut off, and above it the other way round.
     */
    fun unrolled(): Look? {
        val out = nodes.indices.filter { i ->
            val b = nodes[i].box
            !nodes[i].visible && inApp(i) && b.bottom < b.top && (nodes[i].text.usable() ?: nodes[i].description.usable()) != null
        }.toSet()
        if (out.isEmpty()) return null
        fun whole(i: Int): Box = nodes[i].box.let { b ->
            if (b.bottom <
                area.height / 2
            ) {
                Box(b.left, b.bottom - LINE, b.right, b.bottom)
            } else {
                Box(b.left, b.top, b.right, b.top + LINE)
            }
        }
        val up = -minOf(0, out.minOf { whole(it).top })
        val height = maxOf(area.height, out.maxOf { whole(it).bottom }) + up
        fun moved(b: Box) = Box(b.left, b.top + up, b.right, b.bottom + up)
        return Look(
            screen.copy(
                height = height,
                nodes = nodes.mapIndexed { i, n -> if (i in out) n.copy(visible = true, box = moved(whole(i))) else n.copy(box = moved(n.box)) },
                windows = screen.windows.map { w ->
                    if (w.box.height * 2 >
                        area.height
                    ) {
                        w.copy(box = Box(w.box.left, 0, w.box.right, height))
                    } else {
                        w.copy(box = moved(w.box))
                    }
                },
            ),
        )
    }

    val idCount: Map<String, Int> by lazy(LazyThreadSafetyMode.NONE) {
        val m = HashMap<String, Int>()
        for (i in nodes.indices) if (visible(i)) nodes[i].viewId?.let { m.merge(it, 1, Int::plus) }
        m
    }

    /** The thing that takes the press when a finger lands on this node. */
    fun pressable(i: Int): Int? = screen.upwards(i).firstOrNull { nodes[it].clickable }

    fun holdable(i: Int): Int? = screen.upwards(i).firstOrNull { nodes[it].longClickable }

    /** The window of an app that takes a touch at this point. */
    fun windowAt(x: Int, y: Int): Int? = screen.windows.withIndex()
        .filter { (i, w) -> appWindow[i] && w.box.contains(x, y) }
        .maxByOrNull { it.value.layer }?.index

    /** The deepest thing under a point that a finger would hit, and that belongs to the top window there. */
    fun at(x: Int, y: Int): Int? {
        val here = under(x, y)
        var best: Int? = null
        var bestArea = Long.MAX_VALUE
        for (i in here) {
            val n = nodes[i]
            // A round button over a list, a sheet over the page: what lies behind it is out of reach, however small it is.
            if (here.any { isUnder(i, it) }) continue
            // Later nodes are drawn on top of earlier ones, deeper ones are smaller.
            // Web pages round up, so what fills the page may be a line larger than the frame around it. Only what is in sight counts.
            val area = n.box.intersect(area)?.area ?: n.box.area
            if (area <= bestArea) {
                best = i
                bestArea = area
            }
        }
        return best
    }

    /** Everything at this point in the window on top. */
    private fun under(x: Int, y: Int): List<Int> {
        val top = windowAt(x, y)
        return nodes.indices.filter { i ->
            val n = nodes[i]
            n.visible && !n.box.isEmpty && n.box.contains(x, y) && inApp(i) && (top == null || n.window == top)
        }
    }

    /**
     * Is [o] drawn over [i]? Apps say what they draw later at a later place. Web pages don't: their header comes first and stays on top
     * of everything that is scrolled below it.
     */
    private fun isUnder(i: Int, o: Int): Boolean =
        o > i && nodes[o].window == nodes[i].window && !screen.isAbove(i, o) && !screen.isAbove(o, i) && solid(o) &&
            screen.upwards(i).none { nodes[it].role == Role.WEB } && !Veil.isOne(screen, o)

    /** Something without a press of its own that lies completely in [i] belongs to it, like the word on a button. The finger goes through. */
    private fun goesThrough(o: Int, i: Int): Boolean {
        if (pressable(o) != null) return false
        val layer = screen.upwards(o).takeWhile { !screen.isAbove(it, i) }.last()
        return nodes[i].box.contains(nodes[layer].box)
    }

    /** What the finger pressed at this point: the pressable thing, or the bare node when nothing says it is pressable. */
    fun pressedAt(x: Int, y: Int): Int? {
        val leaf = at(x, y) ?: return null
        pressable(leaf)?.let { return it }
        // A smaller pressable sibling may lie on top of the leaf with the same box.
        val here = under(x, y)
        val direct = here.filter { i -> nodes[i].clickable && visible(i) && here.none { isUnder(i, it) && !goesThrough(it, i) } }
        return direct.minByOrNull { nodes[it].box.area } ?: leaf
    }

    /** Words lie over a button here. Many messages let the finger through, and only the app knows which of the two was pressed. */
    fun isUnsureAt(x: Int, y: Int): Boolean = pressedAt(x, y)?.let { pressable(it) == null } == true && under(x, y).any { nodes[it].clickable && visible(it) }

    /** What moves along with a finger that starts here: a list, or pages that are turned. */
    fun moverAt(x: Int, y: Int): Int? = at(x, y)?.let { screen.upwards(it).firstOrNull { i -> nodes[i].scrollable || nodes[i].role == Role.PAGER } }

    fun face(i: Int): Face = faces.getOrPut(i) { makeFace(i) }

    private fun makeFace(i: Int): Face {
        val n = nodes[i]
        if (n.password) return Face(null, n.description, n.hint, label(i))
        // The content of a text field changes, its name doesn't.
        if (n.editable) return Face(null, n.description, n.hint.usable() ?: hintInside(i), label(i))
        val inside = inside(i)
        val text = n.text.usable() ?: inside.mapNotNull { nodes[it].text.usable() }.take(MAX_TEXTS).joinToString(" ").usable()
        val description = n.description.usable() ?: inside.firstNotNullOfOrNull { nodes[it].description.usable() } ?: if (text == null) wrapped(i) else null
        val named = text != null || description != null
        return Face(text, description, n.hint.usable(), if (named) null else label(i), title(i, inside))
    }

    /** A low line that goes sideways, like "All", "Music", "Games" above a list. */
    fun isStrip(i: Int): Boolean = nodes[i].let { n ->
        n.scrollable && n.role != Role.PAGER && n.box.height * 6 <= screen.height && n.box.width * 2 > screen.width && n.box.height * 4 < n.box.width
    }

    /** The other buttons with a name that look like this one and stand with it in a row, a column or a grid. */
    fun alike(node: Int): List<Int> {
        val me = nodes[node].box
        return nodes.indices.filter { i ->
            val b = nodes[i].box
            i != node && nodes[i].window == nodes[node].window && visible(i) && nodes[i].clickable && !nodes[i].editable && nodes[i].role == nodes[node].role &&
                namesOf(i).isNotEmpty() && abs(b.height - me.height) * 5 <= me.height &&
                (abs(b.centerY - me.centerY) * 5 <= me.height || abs(b.left - me.left) * 5 <= me.height || abs(b.centerX - me.centerX) * 5 <= me.height)
        }
    }

    /** Some apps write the name on the frame around the button: the frame says "Play", and the button that fills it says nothing. */
    private fun wrapped(i: Int): String? {
        val p = nodes[i].parent.takeIf { it in nodes.indices } ?: return null
        val frame = nodes[p]
        val name = frame.text.usable() ?: frame.description.usable() ?: return null
        if (frame.clickable || frame.editable || frame.password || frame.scrollable || frame.role.holdsRows || frame.window != nodes[i].window) return null
        if (!(nodes[i].clickable || nodes[i].longClickable) || nodes[i].box.area * 2 < frame.box.area) return null
        return name.takeIf { screen.below(p).none { it != i && (nodes[it].clickable || nodes[it].editable) } }
    }

    /** Some apps lay the hint into the field as a text of its own. It is the topmost one that isn't what was typed. */
    private fun hintInside(i: Int): String? =
        inside(i).filter { nodes[it].text.usable() != null && nodes[it].text != nodes[i].text }.minByOrNull { nodes[it].box.top }?.let { nodes[it].text }

    /** Everything in a thing that isn't a button of its own. */
    private fun inside(i: Int): List<Int> =
        screen.below(i).filter { c -> (nodes[c].visible || isCutOff(c, i)) && !separate(c, i) && !nodes[c].editable }.toList()

    /**
     * A button that is half behind the edge of its list still says "Add", only the word lies just behind the edge. Words that are
     * hidden for any other reason lie where the list is, and they don't count.
     */
    private fun isCutOff(c: Int, i: Int): Boolean {
        if (!nodes[i].visible || nodes[c].box.isEmpty) return false
        val list = screen.upwards(i).drop(1).firstOrNull { nodes[it].scrollable || nodes[it].role.holdsRows } ?: return false
        val edge = nodes[list].box
        val b = nodes[c].box
        return b.left >= edge.right || b.right <= edge.left || b.top >= edge.bottom || b.bottom <= edge.top
    }

    /** The name line of a thing with several lines. Null when it has only one. */
    private fun title(i: Int, inside: List<Int>): String? {
        val own = nodes[i].text.usable() ?: nodes[i].description.usable()
        val lines = inside.filter { nodes[it].text.usable() != null }
        // "Anna, call me, 12:30" as a whole, and the same three lines once more inside.
        val isReadAloud = own != null && nodes[i].text.usable() == null && lines.count { nodes[it].text.usable().orEmpty() in own } > 1
        if (own != null && !isReadAloud) return firstLine(own).takeIf { it != own } ?: withoutBadge(i, own, lines)
        if (lines.size < 2) return null
        return rowName(i)?.let { firstLine(nodes[it].text ?: nodes[it].description) }
    }

    /**
     * "general" with a little "3" beside it, read aloud as "general, unread": the number only counts, because what is read aloud knows nothing of it.
     * "Gamers, 3 mentions" is "Gamers" as well. Null when nothing like that stands there.
     */
    private fun withoutBadge(i: Int, own: String, lines: List<Int>): String? {
        if (nodes[i].text.usable() != null) return null
        if (lines.isEmpty()) return Waiting.without(own)
        val (counts, names) = lines.partition { Numbers.isCount(Clean.text(nodes[it].text)) }
        val name = names.singleOrNull() ?: return null
        val said = Clean.words(Clean.text(own))
        val called = Clean.words(Clean.text(nodes[name].text))
        if (counts.isEmpty() || called.isEmpty() || said.windowed(called.size).none { it == called }) return null
        val isBeside = counts.all { c ->
            nodes[c].box.height <= nodes[name].box.height && Clean.text(nodes[c].text) !in said &&
                if (screen.rtl) nodes[c].box.right <= nodes[name].box.left else nodes[c].box.left >= nodes[name].box.right
        }
        // "Water 250" and "Water 500": there the number says which one.
        val isAlone = nodes.indices.none { it != name && visible(it) && nodes[it].text == nodes[name].text && pressable(it).let { p -> p != null && p != i } }
        return nodes[name].text.takeIf { isBeside && isAlone }
    }

    /**
     * What a thing calls itself, and what it is judged by. An entry of a list is its name: the lines below come from other
     * people. A chat whose last message says "buy bread" is no shop, and one that says "call me" calls nobody.
     */
    fun namesOf(i: Int): List<String> {
        val face = face(i)
        val all = listOfNotNull(face.text, face.description)
        if (all.any { partEnds.containsMatchIn(it) || '\n' in it } && People.isEntry(this, i)) {
            return all.flatMap { t ->
                t.split('\n').flatMap { it.split(partEnds) }.filter(String::isNotBlank).map(String::trim).let { p ->
                    p.take(1) +
                        p.drop(1).filter(::isOnlyVerb)
                }
            }
        }
        val (list, row) = rowOf(i) ?: return if (isCardAmongOthers(i)) namesOfCard(i, all) else all.flatMap(::namesOfOne)
        if (!isWholeRow(i, row)) return all
        val alike = looksLikeAnother(list, row)
        val inside = inside(i)
        val written = inside.mapNotNull { nodes[it].text.usable() }
        if (written.size < 2 || !isEntry(written, alike)) return all.flatMap { nameIn(it, alike) }
        val name = rowName(i)?.let { nodes[it].text.usable() } ?: written[0]
        // "Call" as a line of its own, or as a picture: that is what a press does.
        val verbs = written.withIndex().filter { (k, t) -> t != name && isOnlyVerb(t) && !isMessage(list, row, written, k) }.map { it.value } +
            inside.mapNotNull { nodes[it].description.usable() }.filter(::isOnlyVerb)
        val spoken = listOfNotNull(nodes[i].text.usable(), nodes[i].description.usable()).flatMap { nameIn(it, alike) }
        return listOfNotNull(firstLine(name)) + verbs + spoken.map { without(it, written) }.filter { it.any(Char::isLetter) }
    }

    /** "Anna\nYesterday\ncall me", and nothing else was found: still a chat, and what she wrote is no button. Sums and lone verbs count. */
    private fun namesOfOne(text: String): List<String> {
        val lines = text.lines().map(String::trim).filter(String::isNotEmpty)
        fun isWhen(t: String) = Clean.text(t).let { Numbers.hasTime(it) && (Numbers.isNews(it) || Numbers.isWeekday(it)) }
        if (lines.size < 3 || lines.drop(1).none(::isWhen)) return listOf(text)
        return lines.take(1) + lines.drop(1).filter { isOnlyVerb(it) || Numbers.hasPrice(Clean.text(it)) }
    }

    /**
     * One of several alike below each other, a name with other lines below it: an entry, although nobody says that this is a list. Not when it
     * says that it is a button.
     */
    internal fun isCardAmongOthers(i: Int): Boolean {
        fun lines(c: Int) = screen.below(c).count { nodes[it].visible && nodes[it].text.usable() != null }
        val n = nodes[i]
        if (!n.clickable || n.role == Role.BUTTON || n.role == Role.TAB || n.role.hasState || n.checkable || n.parent < 0 || lines(i) < 2) return false
        return screen.children(n.parent).any { c ->
            c != i && visible(c) && nodes[c].clickable && nodes[c].role == n.role && nodes[c].box.left == n.box.left && nodes[c].box.right == n.box.right &&
                lines(c) >= 2
        }
    }

    /** Its name, what else says what a press does, and every sum. What friends wrote in it is only theirs. */
    private fun namesOfCard(i: Int, all: List<String>): List<String> {
        val written = inside(i).mapNotNull { nodes[it].text.usable() }
        // The number of somebody says that he is a person.
        if (written.size < 2 || written.any { it.count(Char::isDigit) >= PHONE }) return all
        val isMail = written.map(Clean::text).let { w -> w.any(Numbers::hasTime) && w.none(Numbers::hasPrice) }
        return written.take(1).map(::withoutSum) +
            written.drop(1).filterNot { isPreview(it, written) }.filter {
                isOnlyVerb(it) ||
                    !isMail && (Prices.onButton(Clean.text(it)) || ButtonKind.of(listOf(Clean.text(it))) != ButtonKind.UNKNOWN)
            }
    }

    /** Two things that are said about an entry. "I paid the plumber 90 euros" beside a time was written by somebody. */
    internal fun isPreview(line: String, all: List<String>): Boolean =
        NewLines.size(Clean.text(line)) > SAID && all.any { it != line && Clean.text(it).let { t -> Numbers.hasTime(t) && Clean.words(t).size <= SAID } }

    /** "Rent prices climb by 200 euros a month" is a headline and costs nothing. */
    private fun withoutSum(name: String): String = if (NewLines.size(Clean.text(name)) >= HEADLINE) Numbers.without(Clean.text(name)) else name

    /** Some toolkits make one text of a whole entry: "Anna\ncall me\n12:30", "Anna, call me, 12:30". Then it begins with the name. */
    private fun nameIn(text: String, alike: Boolean): List<String> {
        val lines = text.lines().filter { it.isNotBlank() }
        val parts = if (lines.size > 1) lines else text.split(partEnds).filter { it.isNotBlank() }
        if (lines.size < 2 && parts.size < 3 || !isEntry(parts, alike && lines.size > 1)) return listOf(text)
        return listOf(parts[0].trim()) + parts.drop(1).filter(::isOnlyVerb)
    }

    /**
     * Is this something that came from somebody, and not a button at the end of the list? Others look like it, or it says when
     * it came. With a price in it a time alone proves nothing: "Continue, 12:30, 45 ₪".
     */
    private fun isEntry(parts: List<String>, alike: Boolean): Boolean =
        alike || parts.map(Clean::text).let { all -> all.any(Numbers::hasTime) && all.none(Numbers::hasPrice) }

    private fun looksLikeAnother(list: Int, row: Int): Boolean = screen.children(list).any { c ->
        c != row && nodes[c].visible && !nodes[c].box.isEmpty && nodes[c].viewId == nodes[row].viewId && (nodes[c].viewId != null || shape(c) == shape(row))
    }

    /**
     * Rita's last message was "Delete". That is no button: every entry says when it came, and in the same line of another one stands
     * something that no button says.
     */
    private fun isMessage(list: Int, row: Int, written: List<String>, line: Int): Boolean =
        written.any { Numbers.hasTime(Clean.text(it)) } && screen.children(list).any { c ->
            c != row && nodes[c].visible && nodes[c].viewId == nodes[row].viewId &&
                // Not only what is outside of buttons: often the whole entry is one link in a box.
                screen.below(c).filter { nodes[it].visible && !nodes[it].editable }.mapNotNull { nodes[it].text.usable() }.toList()
                    .let { other -> other.size == written.size && other.any { Numbers.hasTime(Clean.text(it)) } && !isOnlyVerb(other[line]) }
        }

    /** "Call", but not "Missed call" or "Send the photo". */
    private fun isOnlyVerb(text: String): Boolean = Label(text).reading.let { it.meanings.size == 1 && it.rest.isEmpty() }

    /** What the makers say about an entry besides what is written in it anyway: "Call" is left of "Call Anna". */
    private fun without(text: String, written: List<String>): String = written.sortedByDescending { it.length }
        .fold(text) { t, w -> Regex("(?<![\\p{L}\\d])${Regex.escape(w)}(?![\\p{L}\\d])").replace(t, " ") }

    /** Some toolkits glue a whole row together into one text with several lines. */
    private fun firstLine(s: String?): String? = s?.lineSequence()?.firstOrNull { it.isNotBlank() }?.trim()

    // ---- Which card or line does a button belong to? ------------------------------------------------------------

    /** Words that tell a button apart from its twins, and how many other texts lie between. */
    class Card(val name: String, val away: Int)

    /** Other buttons on this page that look and say the same. */
    private fun twins(i: Int): List<Int> = nodes.indices.filter { t ->
        t != i && visible(t) && nodes[t].role == nodes[i].role && nodes[t].clickable == nodes[i].clickable && nodes[t].viewId == nodes[i].viewId &&
            nodes[t].window == nodes[i].window && !screen.isAbove(t, i) && !screen.isAbove(i, t) && saysTheSame(t, i)
    }

    private fun saysTheSame(a: Int, b: Int): Boolean {
        val x = face(a)
        val y = face(b)
        // Two rows called "Melody". What stands below that is only what is set right now.
        if (x.title != null || y.title != null) return x.title != null && y.title != null && Compare.names(x.title, y.title)
        if (x.hasName || y.hasName) return sameWords(x.textLabel, y.textLabel) && sameWords(x.descriptionLabel, y.descriptionLabel)
        if (x.hint != y.hint) return false
        // Pictures and switches without any name. What stands next to them is found later, see [card].
        val p = nodes[a].box
        val q = nodes[b].box
        return nodes[a].viewId != null || abs(p.width - q.width) * 10 <= p.width && abs(p.height - q.height) * 10 <= p.height
    }

    /** "Like 12" and "Like 340" are the same button. "Room 12" and "Room 14" or "1x" and "2x" aren't. */
    private fun sameWords(a: Label, b: Label): Boolean {
        if (a.isEmpty || b.isEmpty) return a.isEmpty && b.isEmpty
        if (Numbers.isAmount(a.clean) || Numbers.isAmount(b.clean)) return a.clean == b.clean
        return when (Compare.texts(a, b)) {
            TextMatch.SAME, TextMatch.COUNTER -> true
            TextMatch.NUMBER -> !isNumbered(b) && Compare.mayCount(a, b)
            else -> false
        }
    }

    /** Is this the only thing with its id, at least in its row or card? */
    fun hasOwnId(i: Int): Boolean {
        val id = nodes[i].viewId ?: return false
        if ((idCount[id] ?: 0) <= 1) return true
        val home = rowOf(i)?.second?.takeIf { it != i } ?: frame(i, twins(i)) ?: return false
        return screen.below(home).count { nodes[it].viewId == id && visible(it) } == 1
    }

    /** Three buttons say "One more", one of them stands next to "Milk". Null when there are no twins or nothing tells them apart. */
    fun card(i: Int): Card? {
        val row = rowOf(i)
        val whole = row?.second == i
        if (row != null && whole && (isOnlyRow(row) || !nodes[i].clickable)) return null
        // The name of a row is enough, unless another row is called the same or this one has several such buttons.
        val twins = twins(i).let { all -> if (row != null && isOnlyRow(row)) all.filter { screen.isAbove(row.second, it) } else all }
        if (twins.isEmpty()) return if (row == null) pageOfMany(i) else null
        val near = nearNodes(i, twins)
        val mine = whoseNodes(i, twins, whole)
        val theirs = twins.map { t -> nearNodes(t, twins - t + i) }
        // "Tue" above "1 December" is a part of the date. Next month another day stands there.
        val isDay = Numbers.hasDay(own(i).clean)
        val telling = mine.filter { m -> !(isDay && Numbers.isWeekday(Clean.text(line(m)))) && theirs.none { o -> o.any { !tellsApart(m, it) } } }
        val steady = telling.filter(::isSteady)
        // What a person would call it: the thing called "name", the headline of the card, the start of the line.
        val words = steady.filterNot { isOtherButton(i, it) }
        val inFrame = frame(i, twins)?.let { f -> steady.filter { screen.isAbove(f, it) } }.orEmpty()

        // The only "title" is the one of the whole page, even if one of the buttons stands right below it.
        fun isOneOfSeveral(m: Int) = m in inFrame || onLine(i, m) || theirs.any { o -> o.any { nodes[it].viewId == nodes[m].viewId } }
        val name = steady.firstOrNull { isCalledName(it) && isOneOfSeveral(it) }
            ?: inFrame.filterNot { isOtherButton(i, it) && onLine(i, it) }.minWithOrNull(reading)
            ?: words.filter { onLine(i, it) }.minWithOrNull(reading)
            // "Anna", which leads to her page, in front of "Call".
            ?: steady.filter { onLine(i, it) && !isBehind(it, i) }.minWithOrNull(reading)
            // The same kind of line as the others have, and as near to its button. The headline of the page is further away.
            ?: words.filter { m ->
                val away = near.indexOf(m)
                twins.indices.any { t -> theirs[t].getOrNull(away)?.let { alike(nodes[m].box, nodes[i].box, nodes[it].box, nodes[twins[t]].box) } == true }
            }.minWithOrNull(reading)
            // "10 min", "20 min", each with a "Start". "11:30", "13:00", each with a "Book".
            ?: number(i, mine, theirs, Numbers::isAmount)
            ?: number(i, mine, theirs, Numbers::isHour)
            ?: return null
        return Card(line(name) ?: return null, mine.indexOf(name))
    }

    /** Of cards that are pushed aside only one is in view, so its button has no twins. What the card is called tells which one it is. */
    private fun pageOfMany(i: Int): Card? {
        val pager = screen.upwards(i).drop(1).firstOrNull { nodes[it].role == Role.PAGER } ?: return null
        // A pager as high as the page turns whole pages, and those have their tabs.
        if (nodes[pager].box.height * 4 > windowBox(i).height * 3) return null
        val near = nearNodes(i, emptyList())
        val inside = near.filter { screen.isAbove(pager, it) && isSteady(it) && !isOtherButton(i, it) }
        val name = inside.firstOrNull(::isCalledName) ?: inside.minWithOrNull(reading) ?: return null
        return Card(line(name) ?: return null, near.indexOf(name))
    }

    /** Whose button is this? The name of its card or row, and how many texts lie between. Null when nothing tells. */
    fun owner(i: Int): Card? {
        card(i)?.let { return it }
        val name = nameOfRow(i) ?: return null
        return Card(name, near(i).indexOfFirst { Compare.names(it, name) }.coerceAtLeast(0))
    }

    /**
     * Where it is written which one this is, when it doesn't say so itself: the name inside of a row, and "Anna" beside her "Call". Somebody
     * who wants to press it has to ask these as well, because a list puts other people into the same rows.
     */
    fun namedBy(i: Int): List<Int> {
        val own = nodes[i]
        if (own.editable) return emptyList()
        val isSilent = own.text.usable() == null && own.description.usable() == null
        fun says(k: Int, name: String) = Clean.text(nodes[k].text) == name || Clean.text(nodes[k].description) == name
        fun nearest(name: String?): Int? = Clean.text(name).ifEmpty { null }?.let { wanted ->
            nodes.indices.filter { k -> k != i && nodes[k].window == own.window && visible(k) && !nodes[k].editable && !nodes[k].password && says(k, wanted) }
                .minByOrNull { k -> abs(nodes[k].box.centerY - own.box.centerY) + abs(nodes[k].box.centerX - own.box.centerX) }
        }
        val inside = if (isSilent) nearest(face(i).title) ?: screen.below(i).firstOrNull { visible(it) && nodes[it].text.usable() != null } else null
        return listOfNotNull(inside, nearest(owner(i)?.name)).distinct()
    }

    /** Is this a button of the same card or row? One more line may stand between by now. */
    fun isOwnedBy(i: Int, owner: Card): Boolean {
        fun isName(text: String) = Compare.names(text, owner.name)
        return nameOfRow(i)?.let(::isName) == true || belongsTo(i, owner.away + 1, ::isName)
    }

    private fun nameOfRow(i: Int): String? = rowOf(i)?.let { (list, row) -> rows(list).firstOrNull { it.node == row }?.name }

    /**
     * Things that differ in nothing but a number, a date or an hour: the days of a calendar, the hours of a doctor, the amounts
     * of a machine. With another number it is another button then, wherever it stands.
     */
    fun isOneOfMany(i: Int): Boolean {
        val mine = own(i)
        if (mine.clean.none(Char::isDigit) || isAmongCounts(i)) return false
        // "Today, Dec 25" stands above "Sunday, Dec 27", and tomorrow that one is called "Tomorrow".
        val isDated = Numbers.hasDay(mine.clean) && mine.reading.meanings.none { it == Meaning.TODAY || it == Meaning.TOMORROW || it == Meaning.YESTERDAY }
        val id = nodes[i].viewId?.filterNot(Char::isDigit)
        return nodes.indices.any { t ->
            t != i && visible(t) && nodes[t].role == nodes[i].role && nodes[t].clickable == nodes[i].clickable && nodes[t].window == nodes[i].window &&
                nodes[t].viewId?.filterNot(Char::isDigit) == id && !screen.isAbove(t, i) && !screen.isAbove(i, t) &&
                own(t).let {
                    it.clean != mine.clean && it.clean.any(Char::isDigit) &&
                        (it.bare == mine.bare && numbers(it) == numbers(mine) || isDated && Numbers.hasDay(it.clean))
                }
        }
    }

    /**
     * The heart, the bubble and the arrow beside a film: "12.3K", "841", "1.1M". Each says only how many there are, in no order at all. What
     * somebody chooses from goes up: "5K", "10K", "21K".
     */
    fun isAmongCounts(i: Int): Boolean {
        fun size(k: Int) = face(k).let { if (it.title == null) Numbers.sizeOf(it.textLabel.clean) else null }
        size(i) ?: return false
        val me = nodes[i]
        val all = nodes.indices.filter { t ->
            val n = nodes[t]
            visible(t) && n.clickable && n.role == me.role && n.window == me.window && size(t) != null &&
                (t == i || abs(n.box.centerX - me.box.centerX) * 5 <= me.box.width || abs(n.box.centerY - me.box.centerY) * 5 <= me.box.height)
        }.sortedWith(reading)
        val sizes = all.mapNotNull(::size)
        if (sizes.size < 2 || sizes.max() < MANY) return false
        val isShort = all.any { k -> face(k).textLabel.clean.any(Char::isLetter) }
        return sizes.zipWithNext().any { (a, b) -> a > b } && (isShort || sizes.zipWithNext().any { (a, b) -> a < b })
    }

    /** "1/26" says how far somebody has come. It has nothing in common with a "0" that stands elsewhere on the page. */
    private fun numbers(l: Label): Int = NUMBER.findAll(l.clean).count()

    /** What the thing itself is called, without what stands next to it. */
    private fun own(i: Int): Label = face(i).let { f -> f.title?.let(::Label) ?: f.textLabel.takeUnless { it.isEmpty } ?: f.descriptionLabel }

    /** A number alone isn't a name: it may be the third one today and the first one tomorrow. */
    private fun isSteady(t: Int): Boolean {
        val words = Clean.text(line(t))
        return words.any(Char::isLetter) && !Numbers.isNews(words) && !Numbers.isAmount(words)
    }

    /** On the same line, but further on for somebody who reads it. A name comes first. */
    private fun isBehind(t: Int, i: Int): Boolean =
        onLine(i, t) && if (screen.rtl) nodes[t].box.right <= nodes[i].box.left + 1 else nodes[t].box.left >= nodes[i].box.right - 1

    /** "Show replies" next to "Reply" is a button of its own and no name. */
    private fun isOtherButton(i: Int, t: Int): Boolean = pressable(t)?.let { !screen.isAbove(it, i) } == true

    /** Nothing but a number next to each of them. Then the number is the name, but only if every one of them has its own. */
    private fun number(i: Int, mine: List<Int>, theirs: List<List<Int>>, isNumber: (String) -> Boolean): Int? {
        val my = mine.firstOrNull { onLine(i, it) && isNumber(Clean.text(line(it))) } ?: return null
        val others = theirs.map { o -> o.firstOrNull { isNumber(Clean.text(line(it))) } ?: return null }
        return my.takeIf { others.none { o -> Clean.text(line(o)) == Clean.text(line(my)) } }
    }

    /** From top to bottom, then in the direction people read. */
    private val reading: Comparator<Int> = compareBy({ nodes[it].box.top / 24 }, { if (screen.rtl) -nodes[it].box.right else nodes[it].box.left })

    private fun line(i: Int): String? = cardNames[i] ?: firstLine(words(i))

    /**
     * A whole card is read aloud as "Lunch, 320 kcal". Tomorrow it is another amount, and the same card. But "Water, 250 ml" beside "Water, 500 ml"
     * is told apart by nothing else.
     */
    private val cardNames: Map<Int, String> by lazy(LazyThreadSafetyMode.NONE) {
        val cards = nodes.indices.filter {
            nodes[it].text.usable() == null && nodes[it].description?.contains(", ") == true && visible(it) && screen.children(it).isNotEmpty()
        }
        val names = cards.associateWith { firstLine(nodes[it].description).orEmpty().split(", ") }
            .mapValues { (_, parts) -> parts.filterIndexed { k, p -> k == 0 || !amountSaid.matches(Clean.text(p)) }.joinToString(", ") }
        val many = names.values.groupingBy { it }.eachCount()
        names.filterValues { it.isNotEmpty() && many[it] == 1 }
    }

    private fun isOnlyRow(at: Pair<Int, Int>): Boolean {
        val all = rows(at.first)
        val name = all.firstOrNull { it.node == at.second }?.name ?: return false
        return all.none { it.node != at.second && Compare.names(it.name, name) }
    }

    private fun tellsApart(a: Int, b: Int): Boolean = differ(line(a), line(b))

    private fun differ(a: String?, b: String?): Boolean {
        val x = Clean.text(a)
        val y = Clean.text(b)
        if (x == y || Compare.names(x, y)) return false
        // "3 comments" and "5 comments" say nothing, "10 min" and "20 min" do.
        return Numbers.isAmount(x) || Numbers.withoutChanging(x) != Numbers.withoutChanging(y)
    }

    /** "text_subtitle" is what stands below the title. */
    private fun isCalledName(t: Int): Boolean =
        nodes[t].viewId?.substringAfterLast('/')?.lowercase()?.let { id -> nameIds.any { it in id } && lesserIds.none { it in id } } == true

    private fun onLine(i: Int, t: Int): Boolean {
        val b = nodes[i].box
        val o = nodes[t].box
        return b.centerY in o.top..o.bottom || o.centerY in b.top..b.bottom
    }

    /** The same kind of line in two cards: as high, and as far from the edge of its button. */
    private fun alike(a: Box, buttonA: Box, b: Box, buttonB: Box): Boolean =
        abs(a.height - b.height) * 6 < a.height &&
            (abs(a.left - buttonA.left - b.left + buttonB.left) < 8 || abs(a.right - buttonA.right - b.right + buttonB.right) < 8)

    /** The texts that belong to a button, the nearest first: on its line, then above it up to the next button of the same kind. */
    fun near(i: Int, twins: List<Int> = twins(i)): List<String> = nearNodes(i, twins).mapNotNull(::line)

    private fun words(i: Int): String? = nodes[i].text.usable() ?: nodes[i].description.usable()

    private fun nearNodes(i: Int, twins: List<Int> = twins(i)): List<Int> {
        val b = nodes[i].box
        val texts = nodes.indices.filter { t ->
            t != i && visible(t) && nodes[t].window == nodes[i].window && !screen.isAbove(i, t) && !screen.isAbove(t, i) && !nodes[t].editable &&
                words(t)?.any { it.isLetterOrDigit() } == true && (onLine(i, t) || nodes[t].box.centerY < b.top) && !isNamedButton(t)
        }
        val card = frame(i, twins)
        val inside = card?.let { c -> texts.filter { screen.isAbove(c, it) } }.orEmpty().takeIf { twins.isNotEmpty() }.orEmpty()
        val mine = inside.ifEmpty { listOfNotNull(saidAround(i, twins)) }.ifEmpty {
            texts.filter { t ->
                val x = nodes[t].box
                twins.none { w ->
                    val o = nodes[w].box
                    val between = !onLine(i, w) && o.centerY < b.top && o.centerY >= x.top
                    val closer = onLine(i, w) && abs(o.centerX - x.centerX) < abs(b.centerX - x.centerX)
                    between || closer
                }
            }
        }
        return mine.sortedWith(compareBy({ if (onLine(i, it)) 0 else b.top - nodes[it].box.bottom }, { abs(nodes[it].box.centerX - b.centerX) }))
    }

    /** Nothing is written in this card, and the card itself says it all: "Breakfast, 320 kcal", with "Add" in it. */
    private fun saidAround(i: Int, twins: List<Int>): Int? = screen.upwards(i).drop(1)
        .takeWhile { up ->
            !nodes[up].role.holdsRows && !nodes[up].scrollable && nodes[up].box.height * 3 < screen.height && twins.none { screen.isAbove(up, it) }
        }
        .firstOrNull { up -> visible(up) && nodes[up].box.area > nodes[i].box.area * 3 && words(up)?.any { it.isLetterOrDigit() } == true }

    /** A frame that holds this button and none of its twins is its card. */
    private fun frame(i: Int, twins: List<Int>): Int? = screen.upwards(i).drop(1).takeWhile { up -> twins.none { screen.isAbove(up, it) } }
        .lastOrNull { nodes[it].parent >= 0 && !nodes[it].role.holdsRows }

    /** "Call", "Save". The "Home" in "Home bakery" doesn't make a button of it. */
    private fun isNamedButton(t: Int): Boolean = pressable(t)?.let { p ->
        nodes[p].box.area * 6 < area.area && Label(words(t)).reading.let { it.meanings.isNotEmpty() && it.rest.isEmpty() }
    } == true

    /** The texts that may say whose button this is. */
    private fun whoseNodes(i: Int, twins: List<Int>, whole: Boolean): List<Int> {
        val near = nearNodes(i, twins)
        // Seat 5 in every row of a cinema: only the letter in front of the row counts, never the name of another seat.
        return if (whole) near.filter { onLine(i, it) && !isOtherButton(i, it) } else near
    }

    /** Does this button stand in the card or line with this name? [away] is how many texts lay between them during the show. */
    fun belongsTo(i: Int, away: Int, isName: (String) -> Boolean): Boolean {
        val near = whoseNodes(i, twins(i), rowOf(i)?.second == i)
        val k = near.indexOfFirst { t -> line(t)?.let(isName) == true }
        if (k < 0 || k > away + 1) return false
        if (k <= away) return true
        // One text further than during the show. Fine for a new line, but not when another name of the same kind is nearer.
        val found = nodes[near[k]].box
        return near.take(k).none { isSteady(it) && alike(nodes[it].box, nodes[i].box, found, nodes[i].box) }
    }

    /** Is [c] a button of its own inside [i]? Then its text doesn't belong to [i]. */
    private fun separate(c: Int, i: Int): Boolean =
        screen.upwards(c).takeWhile { it != i }.any { nodes[it].clickable && !nodes[it].box.contains(nodes[i].box) }

    /** The text next to an icon, a field or a switch. */
    private fun label(i: Int): String? {
        val n = nodes[i]
        for (up in screen.upwards(i).drop(1).take(3)) {
            if (nodes[up].role.holdsRows) return null
            val texts = screen.below(up).filter { c ->
                c != i && !screen.isAbove(i, c) && nodes[c].visible && nodes[c].text.usable() != null &&
                    !nodes[c].editable && !isInAButton(c, i) && !isInAList(c, i) && !(n.editable && (isNoLabel(c, up, i) || isSaid(nodes[c].text)))
            }.toList()
            val near = texts.minByOrNull { gap(n.box, nodes[it].box) } ?: continue
            if (gap(n.box, nodes[near].box) > max(n.box.height, 48) * 3) return null
            return nodes[near].text
        }
        return null
    }

    /**
     * What stands in a big part of the page of its own isn't the label of a field: a web page doesn't say that its messages are a list.
     * And a field that says itself what belongs into it has no label below.
     */
    private fun isNoLabel(text: Int, up: Int, field: Int): Boolean {
        val b = nodes[field].box
        if (nodes[field].hint.usable() != null && nodes[text].box.top >= b.bottom - b.height / 4) return true
        val part = screen.upwards(text).takeWhile { it != up }.last()
        return part != text && nodes[part].box.height > max(b.height, 48) * 3
    }

    /** "See you\n9:05": somebody wrote that, and no field is called so. */
    private fun isSaid(text: String?): Boolean =
        text.orEmpty().lines().let { l -> l.size > 1 && l.any { Numbers.isHour(Clean.text(it)) } } || SentText.isMessage(Clean.text(text))

    /** The word on "Send" beside a field is the name of that button. Unless the button holds both of them, like a row with its switch. */
    private fun isInAButton(text: Int, i: Int): Boolean = screen.upwards(text).takeWhile { !screen.isAbove(it, i) }.any { nodes[it].clickable }

    /** In something that moves by itself. The last message of a chat isn't the name of the field below it. */
    private fun isInAList(text: Int, i: Int): Boolean = screen.upwards(text).drop(1).takeWhile { !screen.isAbove(it, i) }
        .any { nodes[it].role.holdsRows || nodes[it].scrollable }

    /** The on/off thing inside a row, or the node itself. */
    fun stateHolder(i: Int): Int? {
        if (nodes[i].checkable) return i
        val inside = screen.below(i).filter { nodes[it].checkable && nodes[it].visible }.take(2).toList()
        return inside.singleOrNull()
    }

    /** Words that stand on this page with several numbers: "Room 12" and "Room 14". Then the number is the name. */
    private val numbered: Map<String, Set<String>> by lazy(LazyThreadSafetyMode.NONE) {
        val m = HashMap<String, MutableSet<String>>()
        for (i in nodes.indices) {
            val t = words(i)
            if (t == null || !visible(i) || t.none(Char::isDigit)) continue
            Label(t).let { l ->
                if (l.bare.isNotEmpty() && !isPicture(l.bare) && l.bare != l.steady) m.getOrPut(l.bare) { HashSet() } += l.steady
            }
        }
        m
    }

    /** Nothing but a little picture: "👍 12" and "👍 340" only count something. */
    private fun isPicture(bare: String): Boolean =
        bare.codePoints().allMatch { Character.getType(it) == Character.OTHER_SYMBOL.toInt() && it != '№'.code || Character.isWhitespace(it) }

    fun isNumbered(l: Label): Boolean = (numbered[l.bare]?.size ?: 0) > 1

    // ---- Lists -------------------------------------------------------------------------------------------------

    /** The list a node is in and the row it belongs to. */
    fun rowOf(i: Int): Pair<Int, Int>? {
        var below = i
        for (up in screen.upwards(i).drop(1)) {
            // Tabs also stand in something that calls itself a list. Nobody would say "Clock, in the list".
            if (nodes[below].role == Role.TAB) return null
            if (nodes[up].role.holdsRows) return if (isRow(below, up)) up to below else null
            below = up
        }
        return null
    }

    /**
     * Some toolkits throw everything in a list into one heap: names, pictures and buttons side by side. A row for a person
     * is as wide as the list, or one of many tiles of the same size.
     */
    private fun isRow(child: Int, list: Int): Boolean {
        val box = nodes[child].box
        if (box.width * 10 >= nodes[list].box.width * 6) return true
        // Lists keep things without any size, and some apps tell boxes that end before they begin. Nobody sees a row there.
        if (box.isEmpty) return false
        val all = screen.children(list).filter { nodes[it].visible && !nodes[it].box.isEmpty }
        fun sameLine(a: Box, b: Box) = abs(a.centerY - b.centerY) * 2 < max(a.height, b.height)
        // Chips, stories and pages that go sideways: everything stands on one line.
        if (all.all { sameLine(nodes[it].box, box) }) return true
        // Tiles: some of the same width stand side by side and fill the whole line.
        val alike = all.filter { nodes[it].role == nodes[child].role && abs(nodes[it].box.width - box.width) * 10 <= box.width }
        // None at all: it has no size itself, and only what lies in it can be seen.
        val most = alike.maxOfOrNull { a -> alike.count { b -> sameLine(nodes[a].box, nodes[b].box) } } ?: return false
        return most.toLong() * box.width * 10 >= nodes[list].box.width * 8L
    }

    private val plains = HashMap<String, Plain>()

    /** The same line is asked for by everything that stands near it. */
    internal fun plain(raw: String?): Plain = plains.getOrPut(raw.orEmpty()) { Plain(raw) }

    private val readRows = HashMap<Int, List<Row>>()

    /** A look never changes, and many ask for the same rows. */
    fun rows(list: Int): List<Row> = readRows.getOrPut(list) { readRows(list) }

    private fun readRows(list: Int): List<Row> {
        val children = screen.children(list).filter { nodes[it].visible && !nodes[it].box.isEmpty && nodes[it].box.height > 8 && isRow(it, list) }
        if (children.isEmpty()) return emptyList()
        val shapes = children.associateWith { shape(it) }
        val usual = shapes.values.groupingBy { it }.eachCount().maxByOrNull { it.value }?.takeIf { it.value >= 2 }?.key
        var position = 0
        val known = children.firstNotNullOfOrNull { c -> nodes[c].row?.let { c to it } }
        val invitations = Invitation.rowsOf(this, children)
        val inOneLine = children.filter { rowName(it).let { n -> n != null && isInOneLine(it, n) } }.let {
            if (it.size * 2 >
                children.size
            ) {
                it
            } else {
                emptyList()
            }
        }
        return children.map { c ->
            val name = rowName(c)
            val ad = isAd(c) || c in invitations
            val header = usual != null && shapes[c] != usual && looksLikeHeader(c) && !isStillGrey(c, children) || children.size > 1 && isNewBanner(c)
            val real = !ad && !header
            val here = position
            if (real) position++
            val absolute = known?.let { (_, _) -> nodes[c].row }
            Row(
                c,
                name?.let { firstLine(nodes[it].text.usable() ?: nodes[it].description) },
                name?.let { lead(c, it) },
                if (real) absoluteOr(absolute, here, list) else -1,
                real,
                ad,
                spoken = if (name != null && nodes[name].text.usable() != null) nodes[name].text.takeIf { c in inOneLine } else spoken(c),
            )
        }.let(CalledToday::withOwn)
    }

    /** "Anna, see you, 8:15, 2 unread": everything about a chat is written in one text, and nothing else stands in the row. */
    private fun isInOneLine(row: Int, name: Int): Boolean =
        (sequenceOf(row) + screen.below(row)).none { it != name && nodes[it].visible && nodes[it].text.usable() != null } &&
            nodes[name].text?.let(CalledToday::isWholeChat) == true

    /** The line above a row that belongs to all rows below it. Null when there is none, or when it is out of view. */
    fun headline(list: Int, row: Int): String? = rows(list).takeWhile { it.node != row }.lastOrNull { !it.ad && looksLikeHeader(it.node) }?.name

    /**
     * The headline of a row, when it says where the row belongs: "Kitchen", "People you may know". "Today", "Pinned" or "Good morning" only sort
     * the rows, and tomorrow the same row stands below another one.
     */
    fun section(list: Int, row: Int): String? = headline(list, row)?.takeUnless(Headlines::isPassing)

    /**
     * "People you may know" with two strangers, and then the chats go on. The row says when something was written there, like those above the
     * headline, and the first one right below the headline doesn't.
     */
    fun isBehindSection(list: Int, row: Int): Boolean {
        val all = rows(list)
        val head = all.indexOfLast { !it.ad && looksLikeHeader(it.node) && it.node < row }
        val first = all.drop(head + 1).firstOrNull()?.node
        return head > 0 && first != null && first != row && saysWhen(row) && !saysWhen(first) && all.take(head).any { it.real && saysWhen(it.node) }
    }

    private fun saysWhen(row: Int): Boolean = (sequenceOf(row) + screen.below(row)).filter(::visible)
        .flatMap { listOfNotNull(nodes[it].text, nodes[it].description) }.flatMap { it.split(partOfLine) }
        .map(Clean::text).any { t -> Numbers.isNews(t) && (Numbers.hasTime(t) || t.any(Char::isDigit) && t.any(Char::isLetter)) }

    private val partOfLine = Regex("\\n|\\s*[·•|]\\s*|,\\s+")

    /** Something can be pressed above the first headline of this list, so the rows there have none. */
    fun beginsWithout(list: Int): Boolean = rows(list).firstOrNull { !it.ad && it.name != null }?.let { !looksLikeHeader(it.node) } == true

    /** The headline of a list that lies in another one: "New books" above a shelf that goes sideways. A date or a whole sentence is none. */
    fun shelf(list: Int): String? = above(list)?.takeIf(Headlines::namesAPart)

    /** What stands above a list that lies in another one, whatever it says. */
    fun above(list: Int): String? {
        val (outer, part) = rowOf(list) ?: return null
        val above = if (part ==
            list
        ) {
            emptyList()
        } else {
            screen.below(part).filter { visible(it) && nodes[it].text.usable() != null && pressable(it) == null }.toList()
        }
        return above.filter { it != list && !screen.isAbove(list, it) && nodes[it].box.bottom <= nodes[list].box.top + nodes[it].box.height / 2 }
            .minByOrNull { nodes[it].box.top }?.let { nodes[it].text } ?: headline(outer, part)
    }

    /** Rows count from the start of the list. When the app doesn't tell the number, count what can be seen. */
    private fun absoluteOr(absolute: Int?, seen: Int, list: Int): Int {
        if (absolute == null) return seen
        // Headers and ads above are not rows for a person.
        val before = screen.children(list).filter { nodes[it].row != null && (nodes[it].row ?: 0) < absolute }
        val notReal = before.count { isAd(it) || (looksLikeHeader(it) && shape(it) != shape(screen.children(list).last())) }
        return (absolute - notReal).coerceAtLeast(0)
    }

    /** Does the first row look like the others? If not, a person would wonder, so we ask. */
    fun firstRowIsStrange(list: Int): Boolean {
        val real = rows(list).filter { it.real }
        if (real.size < 3) return false
        val first = shape(real[0].node)
        val others = real.drop(1).map { shape(it.node) }
        val usual = others.groupingBy { it }.eachCount().maxBy { it.value }
        return usual.value * 2 > others.size && first != usual.key && !near(first, usual.key)
    }

    /** Nothing to press and nothing to read in it: the app is still loading this row. */
    fun isEmptyRow(row: Int): Boolean = (sequenceOf(row) + screen.below(row)).none {
        nodes[it].visible &&
            (nodes[it].clickable || nodes[it].text.usable() != null || nodes[it].description.usable() != null)
    }

    private fun near(a: String, b: String): Boolean {
        val x = a.split(',').toSet()
        val y = b.split(',').toSet()
        return x.intersect(y).size * 4 >= x.union(y).size * 3
    }

    /** The kinds and ids of things in a row, without the words. */
    private fun shape(row: Int): String =
        (sequenceOf(row) + screen.below(row)).filter { nodes[it].visible }
            .map { nodes[it].role.name.take(3) + (nodes[it].viewId?.substringAfterLast('/') ?: "") }
            .toSortedSet().joinToString(",")

    /** As high as the others and without a word: a row that is still loading, and no headline. */
    private fun isStillGrey(row: Int, all: List<Int>): Boolean =
        isEmptyRow(row) && nodes[row].box.height * 10 >= all.map { nodes[it].box.height }.sorted()[all.size / 2] * 7

    private fun looksLikeHeader(row: Int): Boolean {
        val anyPress = (sequenceOf(row) + screen.below(row)).any { nodes[it].clickable }
        return !anyPress || isNewBanner(row)
    }

    /** "New: reactions", with "Got it" to make it go away. */
    private fun isNewBanner(row: Int): Boolean {
        if (nodes[row].viewId?.substringAfterLast('/')?.lowercase()?.let { id -> bannerIds.any { it in id } } == true) return true
        val words = rowName(row)?.let { Clean.words(Clean.text(words(it))) } ?: return false
        if (words.firstOrNull() !in newWords) return false
        return words.size <= 2 || screen.below(row).any { nodes[it].clickable && Label(face(it).name).reading.meanings.any { m -> m in goAway } }
    }

    /** In a frame that says "Sponsored" or "Ad". Nobody asked for those, so they are never pressed. */
    fun inAd(i: Int): Boolean {
        // On a tablet an app may get only a part of the width. Its page is as big as its window then, and not as the screen.
        val whole = screen.windows.getOrNull(nodes[i].window)?.box?.takeIf { it.height * 10 >= area.height * 9 }?.area ?: area.area
        return screen.upwards(i).drop(1).takeWhile { nodes[it].parent >= 0 && nodes[it].box.area * 5 < whole * 3 && !nodes[it].role.holdsRows }.any(::isAd)
    }

    /** This very thing is called so, like the picture between two games. */
    fun isAdvert(i: Int): Boolean = Clean.text(nodes[i].text ?: nodes[i].description) in adWords

    private fun isAd(row: Int): Boolean = (sequenceOf(row) + screen.below(row)).any { c ->
        val t = Clean.text(nodes[c].text ?: nodes[c].description)
        t in adWords || t.length < 40 && adStarts.any { t.startsWith(it) }
    }

    /** The app wrote this. What the user typed into a field is no name, and it may be a password. */
    private fun isWritten(i: Int): Boolean = nodes[i].let { it.visible && it.text.usable() != null && !it.editable && !it.password }

    /** The node that names a row: the one the app calls name or title, or simply the first text. */
    fun rowName(row: Int): Int? {
        val every = (sequenceOf(row) + screen.below(row)).filter { isWritten(it) }.toList()
        // "Follow" on a button inside the row isn't the name of the row, and neither is "2 hours ago".
        val texts = every.filterNot { isButtonInside(it, row) }.ifEmpty { every }
        texts.firstOrNull(::isCalledName)?.let { return it }
        val first = texts.filterNot { isWhen(it, texts) }.ifEmpty { texts }
            .minWithOrNull(compareBy({ nodes[it].box.top / 24 }, { if (screen.rtl) -nodes[it].box.right else nodes[it].box.left }))
        // A tile with a drawing begins with a small number of the drawing. The name is what stands there in the biggest letters. In a whole
        // row of a list the highest line is only the longest one, like the message below a name.
        if (first != null && nodes[row].box.width * 10 < area.width * 6 && isTinyNumber(first, texts)) {
            return texts.filter { nodes[it].text.orEmpty().any(Char::isLetter) }.maxBy { nodes[it].box.height }
        }
        // One letter in front of the name is the picture of somebody who has none, or a sample of a font or a card.
        if (first != null &&
            isOneLetter(first)
        ) {
            // Below the name of a friend who calls himself "M" stands what he wrote, and that may be another name.
            val isWhole = nodes[row].box.width * 10 >= area.width * 6
            texts.filterNot { isOneLetter(it) || saysNoName(it) || isWhen(it, texts) || isWhole && nodes[it].box.top >= nodes[first].box.bottom }
                .minByOrNull { nodes[it].box.top }?.let { return it }
        }
        if (first != null && nodes[row].box.width * 10 < area.width * 6) nameBelowAge(row, first, texts)?.let { return it }
        if (texts.any { Numbers.isOnlyDay(Clean.text(nodes[it].text)) } && texts.all(::saysNoName)) titleBeside(row)?.let { return it }
        if (first != null) return first.takeUnless { isOtherLine(it, row) }
        // Some apps read a whole row aloud: "Anna, see you later, 12:30". Where the name ends, nobody can tell. So it has none.
        val said = (sequenceOf(row) + screen.below(row)).filter { nodes[it].description.usable() != null }
            .partition { nodes[it].description.orEmpty().let { d -> '\n' in d || d.count { c -> c == ',' } < 2 } }
            // The camera beside such a line isn't called like the friend.
            .let { (said, whole) ->
                (
                    if (whole.isEmpty()) {
                        said
                    } else {
                        said.filterNot { k ->
                            screen.upwards(k).takeWhile { it != row }.firstOrNull { nodes[it].clickable }?.let { isWholeRow(it, row) } == false
                        }
                    }
                    )
            }
        // "Collapsed" around "Calendar, 0 items" says how the row stands, and not what it is.
        return said.firstOrNull { Clean.text(nodes[it].description) !in openOrClosed } ?: said.firstOrNull()
    }

    private fun isOneLetter(i: Int): Boolean = nodes[i].text.orEmpty().trim().let { it.length == 1 && it[0].isLetter() }

    /** "5h" above "Anna" on the picture of her story. Two that are both called "Breathe" are told apart by "5 min" and "10 min". */
    private fun nameBelowAge(row: Int, first: Int, texts: List<Int>): Int? {
        fun said(i: Int) = Clean.text(nodes[i].text)
        // "28" above "Monday" is the day itself.
        if (said(first).let { it.none(Char::isDigit) || it.none(Char::isLetter) || Numbers.isOnlyDay(it) } || !saysNoName(first)) return null
        val name = texts.filter { it != first && !saysNoName(it) }.minWithOrNull(reading) ?: return null
        val beside = if (nodes[row].parent < 0) emptySequence() else screen.children(nodes[row].parent).asSequence().filter { it != row && nodes[it].clickable }
        return name.takeIf { beside.none { t -> screen.below(t).any { said(it) == said(name) } } }
    }

    /** "Dec 26, 2026", "44 MB", "46:07": such words stand in many rows. */
    private fun saysNoName(i: Int): Boolean = Clean.text(nodes[i].text).let { s ->
        Numbers.isNews(s) || Numbers.isAmount(s) || Numbers.isOnlyDay(s) || s.none(Char::isLetter)
    }

    /** The title was only read aloud, or its text didn't come. */
    private fun titleBeside(row: Int): Int? = screen.below(row).filter {
        val n = nodes[it]
        n.visible && n.text.usable() == null && !n.clickable && !n.editable && n.role != Role.BUTTON &&
            n.description.usable()?.let { d -> d.count(Char::isLetter) >= 3 && Clean.text(d) !in openOrClosed && !Numbers.isNews(Clean.text(d)) } == true
    }.singleOrNull()

    private val openOrClosed = setOf(
        "collapsed", "expanded", "свернуто", "развернуто", "свёрнуто", "развёрнуто", "מכווץ", "מורחב", "згорнуто", "розгорнуто", "contraído", "contraída",
        "expandido", "expandida", "réduit", "réduite", "développé", "développée", "minimiert", "maximiert", "eingeklappt", "ausgeklappt",
        "daraltıldı", "genişletildi", "compresso", "espanso", "zwinięte", "rozwinięte", "recolhido", "samengevouwen", "uitgevouwen",
    )

    private val whens = HashMap<Int, String>()

    /** 18.02, 18/2 */
    private val shortDay = Regex("\\d{1,2}[./]\\d{1,2}\\.?")

    /** "Yesterday", "9:05" or the count of what is new, with a name beside it on the same line: that is no name, wherever it stands. */
    private fun isWhen(t: Int, texts: List<Int>): Boolean {
        fun said(i: Int) = whens.getOrPut(i) { Clean.text(nodes[i].text) }
        fun isTime(i: Int) = said(i).let { Numbers.isWeekday(it) || Numbers.isNews(it) && (Numbers.hasTime(it) || shortDay.matches(it)) }
        fun isCount(i: Int) = said(i).let { s -> s.any(Char::isDigit) && s.none(Char::isLetter) }

        // "1.4 MB" and "20 min" beside "Dec 21" are no names. The day at least tells the rows apart.
        fun isHowMuch(i: Int) = said(i).let { Numbers.isAmount(it) || Numbers.isNews(it) }
        if (texts.size < 2) return false
        return (isTime(t) || isCount(t) && texts.any(::isTime)) &&
            texts.any { it != t && onLine(it, t) && !isTime(it) && !isCount(it) && !isHowMuch(it) && said(it).any(Char::isLetter) }
    }

    /** A number in a little drawing, or the count on an icon, while the name stands there in much bigger letters. */
    private fun isTinyNumber(t: Int, texts: List<Int>): Boolean {
        val said = nodes[t].text.orEmpty().trim()
        if (said.length !in 1..3 || !said.all(Char::isDigit)) return false
        return texts.any { nodes[it].text.orEmpty().any(Char::isLetter) && nodes[it].box.height * 2 >= nodes[t].box.height * 3 }
    }

    /** The others in the same holder that look the same and have a name of their own: the choices of one question. */
    fun alikeBeside(i: Int): List<Int> {
        val n = nodes[i]
        if (n.parent < 0 || n.box.isEmpty) return emptyList()
        return screen.children(n.parent).filter { k ->
            val o = nodes[k]
            k != i && visible(k) && o.clickable && o.role == n.role && face(k).hasName && face(k).name != face(i).name &&
                abs(o.box.height - n.box.height) * 10 <= n.box.height
        }.toList()
    }

    /** The open one in a bar of tabs, also in an app that calls them buttons. Null when none or several say so. */
    val openInBar: Int? by lazy(LazyThreadSafetyMode.NONE) {
        nodes.indices.filter { visible(it) && nodes[it].selected && tabsBeside(it).size >= TABS }
            .singleOrNull()?.takeIf { face(it).hasName }
    }

    /** Every word and state on the page, wherever it stands. */
    val says: List<String> by lazy(LazyThreadSafetyMode.NONE) {
        nodes.filter { it.visible }.mapNotNull { n ->
            "${n.text.orEmpty()}|${n.description.orEmpty()}|${n.state.orEmpty()}|${n.checked}|${n.selected}|${n.enabled}".takeIf { it != "|||false|false|true" }
        }.sorted()
    }

    /** One of three or more of the same size beside each other, at the very bottom or the very top: the tabs of an app that calls them buttons. */
    fun tabsBeside(i: Int): List<Int> {
        val b = nodes[i].box
        if (b.isEmpty || b.top < area.top + area.height * 8 / 10 && b.bottom > area.top + area.height * 2 / 10) return emptyList()
        return nodes.indices.filter { k ->
            val n = nodes[k]
            // The open one often can't be pressed.
            visible(k) && (n.clickable || n.selected) && !n.box.isEmpty && n.window == nodes[i].window && abs(n.box.top - b.top) * 10 <= b.height &&
                abs(n.box.height - b.height) * 10 <= b.height &&
                abs(n.box.width - b.width) * 3 <= b.width
        }.takeIf { it.size >= TABS }.orEmpty()
    }

    private fun spoken(row: Int): String? = (sequenceOf(row) + screen.below(row)).takeIf { all -> all.none(::isWritten) }
        ?.firstNotNullOfOrNull { nodes[it].description.usable() }

    /** In the other rows this line stands next to a name. So the name of this row is missing, and this isn't it. */
    private fun isOtherLine(text: Int, row: Int): Boolean {
        val id = nodes[text].viewId ?: return false
        val parent = nodes[row].parent.takeIf { it >= 0 } ?: return false
        return id in otherLines.getOrPut(parent) {
            screen.children(parent).flatMapTo(HashSet()) { r ->
                val ids = (sequenceOf(r) + screen.below(r)).filter { isWritten(it) }.mapNotNull { nodes[it].viewId }.toList()
                if (ids.any(::isNameId)) ids.filterNot(::isNameId) else emptyList()
            }
        }
    }

    private val otherLines = HashMap<Int, Set<String>>()

    private fun isNameId(id: String): Boolean = id.substringAfterLast('/').lowercase().let { own -> nameIds.any { it in own } }

    /** A short text in front of the name, like the number of a bus line. Times don't count, they change. */
    private fun lead(row: Int, name: Int): String? {
        val n = nodes[name].box
        val written = screen.below(row).filter(::isWritten).toList()
        // The number of a bus on a tile stands above its name and begins where the name begins. A count sits in the other corner.
        if (nodes[row].box.width * 10 < area.width * 6) {
            written.firstOrNull { t ->
                val b = nodes[t].box
                val away = if (screen.rtl) b.right - n.right else b.left - n.left
                t != name && b.bottom <= n.top && abs(away) * 2 <= b.height && isTinyNumber(t, listOf(name))
            }?.let { return nodes[it].text }
        }
        return screen.below(row).filter { t ->
            val b = nodes[t].box
            t != name && isWritten(t) && !isButtonInside(t, row) &&
                (if (screen.rtl) b.left >= n.right else b.right <= n.left)
        }.filterNot {
            isWhen(it, written)
        }.mapNotNull { nodes[it].text }.firstOrNull { it.length <= 12 && Numbers.withoutChanging(Clean.text(it)).isNotEmpty() }
    }

    private fun isButtonInside(t: Int, row: Int): Boolean {
        val button = screen.upwards(t).takeWhile { it != row }.firstOrNull { nodes[it].clickable } ?: return false
        return !isWholeRow(button, row) && (nodes[button].role == Role.BUTTON || Label(nodes[t].text).reading.meanings.isNotEmpty())
    }

    /**
     * Is this the entry itself, and no button in it? Often the entry lies in a frame: a card with a margin around it, or something
     * that can be pushed aside. Then everything that can be read stands in it, except the words on other buttons.
     */
    fun isWholeRow(i: Int, row: Int): Boolean {
        if (i == row || nodes[i].box == nodes[row].box || isNameLink(i, row)) return true
        if (!nodes[i].clickable || nodes[i].box.area * 2 <= nodes[row].box.area) return false
        return screen.below(row).none { t ->
            nodes[t].visible && nodes[t].text.usable()?.any(Char::isLetter) == true &&
                screen.upwards(t).takeWhile { it != row }.none { nodes[it].clickable }
        }
    }

    /** On many pages in a browser only the name in a row can be pressed, and the lines around it are mere text. It opens the entry all the same. */
    private fun isNameLink(i: Int, row: Int): Boolean {
        val n = nodes[i]
        if (!n.clickable || n.checkable || n.editable || n.role.hasState || n.role == Role.TAB || !screen.isInWeb(i)) return false
        val name = n.text.usable() ?: return false
        if (!Label(name).reading.meanings.isEmpty() || nodes[row].clickable) return false
        val others = screen.below(row).filter { nodes[it].visible && it != i && !screen.isAbove(it, i) && !screen.isAbove(i, it) }
        // "Wave" stands behind every name, and it is the same word in each row.
        val isFirst = others.none { isWritten(it) && onLine(it, i) && if (screen.rtl) nodes[it].box.left >= n.box.right else nodes[it].box.right <= n.box.left }
        val parent = nodes[row].parent
        if (!isFirst ||
            parent >= 0 && screen.children(parent).any { r -> r != row && screen.below(r).any { nodes[it].clickable && nodes[it].text == n.text } }
        ) {
            return false
        }
        // Whatever stands beside or below it is no button, and nothing stands above it.
        return others.none { nodes[it].clickable || nodes[it].checkable || nodes[it].editable } &&
            others.any(::isWritten) && others.none { isWritten(it) && nodes[it].box.bottom <= n.box.top }
    }

    // ---- What is around a button --------------------------------------------------------------------------------

    private val textNodes: List<Int> by lazy(LazyThreadSafetyMode.NONE) {
        nodes.indices.filter { visible(it) && nodes[it].text.usable() != null && !nodes[it].editable && !nodes[it].password }
    }

    fun neighbours(i: Int, hash: WordHash): List<Neighbour> {
        val me = nodes[i].box
        val row = rowOf(i)?.second
        val around = textNodes.filter { t ->
            t != i && nodes[t].window == nodes[i].window && !screen.isAbove(i, t) && !screen.isAbove(t, i) &&
                (row == null || row == i || t == row || screen.isAbove(row, t))
        }
        if (row == i) return emptyList()
        return around.sortedBy { gap(me, nodes[it].box) }.take(MAX_NEIGHBOURS)
            .mapNotNull { t -> hash.words(plain(nodes[t].text)).takeIf { it.isNotEmpty() }?.let { Neighbour(direction(me, nodes[t].box), it.take(8)) } }
    }

    fun path(i: Int): List<PathStep> = screen.upwards(i).take(MAX_PATH).map { up ->
        val n = nodes[up]
        val same = if (n.parent < 0) 0 else screen.children(n.parent).takeWhile { it != up }.count { nodes[it].role == n.role }
        PathStep(n.role, same)
    }.toList()

    fun windowBox(i: Int): Box = screen.windows.getOrNull(nodes[i].window)?.box?.takeUnless { it.isEmpty } ?: area

    fun place(i: Int): Place {
        val w = windowBox(i)
        val b = nodes[i].box
        val sticks = buildSet {
            if (b.left - w.left < w.width * EDGE) add(Direction.LEFT)
            if (w.right - b.right < w.width * EDGE) add(Direction.RIGHT)
            if (b.top - w.top < w.height * EDGE) add(Direction.ABOVE)
            if (w.bottom - b.bottom < w.height * EDGE) add(Direction.BELOW)
        }
        return Place(
            (b.left - w.left).toFloat() / w.width,
            (b.top - w.top).toFloat() / w.height,
            (b.right - w.left).toFloat() / w.width,
            (b.bottom - w.top).toFloat() / w.height,
            sticks,
        )
    }

    /** The same texts as in [print], as they are, with their nodes. */
    internal fun fixedTexts(): List<Pair<Int, String>> = nodes.indices.mapNotNull { i ->
        val n = nodes[i]
        (n.text ?: n.description)?.takeIf { visible(i) && !n.editable && !n.password && rowOf(i) == null }?.let { i to it }
    }

    /** The fixed parts of this screen as hashes. Rows of lists and typed texts are not fixed. */
    fun print(hash: WordHash, window: Int? = null): ScreenPrint {
        val ids = HashSet<Long>()
        val texts = HashSet<Long>()
        for (i in nodes.indices) {
            if (!visible(i) || window != null && nodes[i].window != window) continue
            nodes[i].viewId?.let { ids += hash.of(it) }
            if (nodes[i].editable || nodes[i].password || rowOf(i) != null) continue
            val says = nodes[i].text ?: nodes[i].description
            hash.line(plain(says))?.let { texts += it }
            // "Gamers, 3 mentions" is "Gamers, unread" tomorrow, and it is the same page.
            says?.let(Waiting::without)?.let { hash.line(plain(it)) }?.let { texts += it }
        }
        return ScreenPrint(ids, texts)
    }

    /** The field for the address belongs to the browser and not to the page: it stands outside of what the browser shows, whatever it is called. */
    fun isOfBrowser(i: Int): Boolean = nodes[i].editable && webs.isNotEmpty() && screen.upwards(i).none { it in webs } &&
        webs.any { nodes[it].window == nodes[i].window && (nodes[i].box.bottom <= nodes[it].box.top || nodes[i].box.top >= nodes[it].box.bottom) }

    private val webs: List<Int> by lazy(LazyThreadSafetyMode.NONE) { nodes.indices.filter { nodes[it].role == Role.WEB && visible(it) } }

    /** Every line on the page that says something, also those in lists, without days, hours and signs of what is on its way. */
    fun lines(hash: WordHash): Set<Long> = nodes.indices.filter {
        visible(it) && !nodes[it].editable && !nodes[it].password && nodes[it].role != Role.TAB &&
            pressable(it) == null
    }
        .flatMap { listOfNotNull(nodes[it].text, nodes[it].description) }.map { SentText.words(it) }
        .filter { t ->
            t.any(Char::isLetterOrDigit) && !Numbers.isNews(t) && PostSigns.read(t).let { it == null || it == PostSign.OUT }
        }.mapNotNullTo(HashSet()) { hash.line(it) }

    /** Changes whenever a person would see a change: texts, states, places. Loading circles don't count. */
    val signature: Long by lazy(LazyThreadSafetyMode.NONE) { sign(nodes.indices.asSequence()) }

    /** The same, but a clock that runs on the page, like that of a game, doesn't count. With it no page would ever be still. */
    val still: Long by lazy(LazyThreadSafetyMode.NONE) {
        sign(nodes.indices.asSequence().filterNot { i -> nodes[i].text?.let { it.length <= LONGEST_CLOCK && clock.matches(it.trim()) } == true })
    }

    private val clock = Regex("(?:\\d{1,3}[.:]){1,3}\\d{1,3}|\\d{1,4}(?:[.,]\\d)? ?(?:s|sec|с|сек|שנ')")

    /** The same for one part of the screen, for example a list. */
    fun signatureOf(i: Int): Long = sign(screen.below(i))

    private fun sign(which: Sequence<Int>): Long {
        var h = 1469598103934665603L
        fun mix(x: Int) {
            h = (h xor x.toLong()) * 1099511628211L
        }
        for (i in which) {
            val n = nodes[i]
            if (!n.visible || !inApp(i) || n.role == Role.PROGRESS || n.role == Role.METER || n.box.isEmpty) continue
            mix(n.role.ordinal)
            mix(n.viewId.hashCode())
            mix(n.text.hashCode())
            mix(n.description.hashCode())
            mix(n.state.hashCode())
            mix((if (n.checked) 1 else 0) + (if (n.selected) 2 else 0) + (if (n.enabled) 4 else 0))
            mix(n.box.left / 4 * 31 + n.box.top / 4)
            mix(n.box.right / 4 * 31 + n.box.bottom / 4)
        }
        return h
    }

    /** The days of a calendar, see [CalendarPage]. */
    internal val calendar: List<CalendarPage.Grid> by lazy(LazyThreadSafetyMode.NONE) { CalendarPage.read(this) }

    /** Still loading: a circle turns, the page says so, or there is hardly anything to see. */
    val isLoading: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        var things = 0
        for (i in nodes.indices) {
            if (!visible(i)) continue
            if (nodes[i].role == Role.PROGRESS || saysLoading(nodes[i].text)) return@lazy true
            if (nodes[i].text.usable() != null || nodes[i].description.usable() != null || nodes[i].clickable) things++
        }
        things < 2
    }

    /** A little circle turns, and there is hardly anything else on the page yet. */
    val turnsRound: Boolean
        get() = !saysMuch && nodes.indices.any { i ->
            visible(i) && nodes[i].role == Role.PROGRESS && nodes[i].box.let { b -> b.height * 5 < screen.height && b.width < b.height * 2 }
        }

    /** So many texts are only on a page that is there already, whatever still turns on it. */
    val saysMuch: Boolean
        get() = nodes.indices.count { visible(it) && nodes[it].text.usable() != null } >= MUCH

    /** Nothing on the page has a word or can be pressed, not even far below. Whoever starts may look like that, and a web page that lost its words. */
    val isSilent: Boolean
        get() = nodes.none { it.text.usable() != null || it.description.usable() != null || it.editable || it.role == Role.PROGRESS || it.role == Role.METER }

    /** A field with something in it that a person may have written. */
    fun writtenText(except: Set<String> = emptySet(), isKnown: (String) -> Boolean = { false }): Boolean = nodes.indices.any { i ->
        val n = nodes[i]
        n.editable && visible(i) && n.text.usable() != null && n.text != n.hint && Clean.text(n.text) !in except && !isChoice(i) &&
            !isKnown(n.text.orEmpty())
    }

    /** What stands in the fields of this page, as hashes. Nothing that could be a code, a card or a phone number. */
    fun stood(hash: WordHash): Set<Long> = nodes.indices.mapNotNullTo(HashSet()) { i ->
        val n = nodes[i]
        n.text.usable()?.takeIf { n.editable && !n.password && visible(i) && it != n.hint && !isSecret(it) }?.let { stoodAs(it, hash) }
    }

    private fun isSecret(text: String): Boolean = text.count(Char::isDigit) >= CODE

    /** Not the same number as for a word on the page: it is another thing to have stood in a field. */
    fun stoodAs(text: String, hash: WordHash): Long = hash.of("field " + Clean.text(text))

    /** A box that opens a list, like "Auto": some apps build it as a field, but what stands in it was chosen and not written. */
    fun isChoice(i: Int): Boolean {
        val field = nodes[i]
        val text = field.text.usable() ?: return false
        if (!field.editable || Clean.words(text).size > CHOICE_WORDS || text.lines().size > 1) return false
        // The number in the middle of a wheel lies in it as a field, too.
        return screen.upwards(i).any { nodes[it].role == Role.PICKER } ||
            nodes.indices.any { nodes[it].role == Role.PICKER && visible(it) && nodes[it].box == field.box } || opensList(i)
    }

    /** The little arrow at the end of the box says it: "Show dropdown menu". */
    private fun opensList(field: Int): Boolean {
        val box = nodes[field].box
        return nodes.indices.any { i ->
            val b = nodes[i].box
            i != field && nodes[i].clickable && !nodes[i].editable && visible(i) && b.centerY in box.top..box.bottom && b.width < box.width &&
                b.left <= box.right + b.width && b.right >= box.left - b.width && dropdown.matches(Clean.text(nodes[i].description))
        }
    }

    /** Everything with a check mark, by its name. */
    fun checks(hash: WordHash): Set<Long> = nodes.indices.filter { nodes[it].checkable && nodes[it].checked == true && visible(it) }.mapNotNull { i ->
        val row = rowOf(i)?.let { (list, r) -> rows(list).firstOrNull { it.node == r }?.name }
        hash.line(row ?: face(i).run { name ?: label })
    }.toSet()

    /** What has a tick and stands in no list, by its name. */
    fun ticked(): List<String> = nodes.indices.filter { nodes[it].checkable && nodes[it].checked == true && visible(it) && rowOf(it) == null }
        .mapNotNull { i -> face(i).run { name ?: label } }

    /**
     * The short words and pictures in a thing that may say how it is: "On", "Selected", a tick. Numbers and longer lines are news. So are
     * those with a colon, like "Last: tea".
     */
    fun signs(i: Int, hash: WordHash): Set<Long> {
        val out = HashSet<Long>()
        for (c in listOf(i) + inside(i)) {
            val n = nodes[c]
            val said = n.text.usable()?.lines().orEmpty() + n.description.usable()?.split(partEnds).orEmpty() + listOfNotNull(n.state.usable())
            said.map(Clean::text).filterTo(ArrayList()) {
                it.isNotEmpty() && it.length <= SIGN_LENGTH && it.none { x -> x.isDigit() || x == ':' } &&
                    Clean.words(it).size <= SIGN_WORDS
            }
                .mapTo(out) { hash.of(it) }
            // A picture without any name.
            if (c != i && said.isEmpty() && n.role == Role.IMAGE && n.viewId != null) out += hash.of("picture ${n.viewId}")
        }
        return out
    }

    /**
     * What is chosen on the page around a button that ends it: "PM", "Also on my story", "View once". Left out are the open tab, the bar at
     * the bottom, the days of a calendar and the rows of long lists. All of those are other ones every day.
     * @param withDays also the one that is open in a line of days
     */
    fun chosenAround(i: Int, hash: WordHash, withDays: Boolean = true, isOurs: (String) -> Boolean = { false }): Set<Long> {
        val days = CalendarPage.days(this).mapTo(HashSet()) { it.node }
        val out = nodes.indices.filter { c ->
            val n = nodes[c]
            visible(c) && n.window == nodes[i].window && c != i && !screen.isAbove(c, i) && !screen.isAbove(i, c) && n.role != Role.TAB && !n.editable &&
                (if (n.checkable) n.checked else n.selected && !isInBar(c)) && c !in days && !isInLongList(c) && (withDays || !isInLineOfDays(c))
        }.mapNotNullTo(HashSet()) { c ->
            choice(c)?.takeUnless { !nodes[c].checkable && isDaily(it) || isOurs(it) }?.let { MarkMaker.choiceHash(steadyChoice(it), hash) }
        }
        // "Send tomorrow at 8:00" above "Send": then that one doesn't send now.
        if (nodes.indices.any { it != i && visible(it) && nodes[it].clickable && rowOf(it) == null && isSentLater(it) }) out += hash.of("sent later")
        return out
    }

    /** The names of everything that could be chosen there and isn't. */
    fun notChosenAround(i: Int, hash: WordHash, withDays: Boolean = true): Set<Long> = nodes.indices
        .filter { c ->
            visible(c) && nodes[c].window == nodes[i].window && (nodes[c].clickable || nodes[c].checkable) && !nodes[c].selected &&
                nodes[c].checked != true
        }
        .filter { c -> stateHolder(c).let { it == null || nodes[it].checked != true } && (withDays || !isInLineOfDays(c)) }
        .mapNotNullTo(HashSet()) { c -> choice(c)?.let { MarkMaker.choiceHash(steadyChoice(it), hash) } }

    /** "Car, 24 min" is "Car", unless something else on the page is called the same but for its number. */
    private fun steadyChoice(name: String): String {
        val short = Numbers.withoutNews(Clean.text(name))
        val isOne = short == Clean.text(name) || choices.none { it != Clean.text(name) && Numbers.withoutNews(it) == short }
        return if (isOne) short else Clean.text(name)
    }

    /** The names of everything with a number that can be pressed here. */
    private val choices: Set<String> by lazy(LazyThreadSafetyMode.NONE) {
        nodes.indices.filter { visible(it) && (nodes[it].clickable || nodes[it].checkable) }
            .mapNotNullTo(HashSet()) { c -> choice(c)?.takeIf { it.any(Char::isDigit) }?.let(Clean::text) }
    }

    private fun choice(c: Int): String? = rowOf(c)?.let { (list, r) -> rows(list).firstOrNull { it.node == r }?.name } ?: face(c).run { name ?: label }
        // The switch at the end of a line doesn't know its name, but the line does.
        ?: pressable(c)?.let { face(it).name } ?: nodes[c].viewId

    /** The day that is open in a line of days. Tomorrow it is the next one. */
    private fun isDaily(name: String): Boolean = Clean.text(name).let {
        Numbers.hasDay(it) || Numbers.isWeekday(it) ||
            it.none(Char::isDigit) && Numbers.isNews(it)
    }

    /** "Fr 26", "Sa 27", "Su 28": one day beside the other, each with its weekday or the first letter of it. */
    private fun isInLineOfDays(c: Int): Boolean {
        fun day(k: Int): Int? {
            val words = Clean.words(Clean.text(face(k).text ?: face(k).description)).map { it.trim('.', ',') }.filter { it.isNotEmpty() }
            val number = words.filter { it.all(Char::isDigit) }.singleOrNull()?.toIntOrNull()?.takeIf { it in 1..LAST_DAY } ?: return null
            val rest = words.filterNot { it.all(Char::isDigit) }.singleOrNull() ?: return null
            return number.takeIf { rest.length == 1 && rest[0].isLetter() || Numbers.isWeekday(rest) }
        }
        val me = pressable(c) ?: return false
        day(me) ?: return false
        val line = (alike(me) + me).filter { abs(nodes[it].box.centerY - nodes[me].box.centerY) * 5 <= nodes[me].box.height }.sortedBy { nodes[it].box.left }
        val all = line.map { day(it) ?: return false }.let { if (screen.rtl) it.reversed() else it }
        return all.size >= FEWEST_DAYS && all.zipWithNext().all { (a, b) -> b == a + 1 || b == 1 && a >= SHORTEST_MONTH }
    }

    private fun isSentLater(c: Int): Boolean {
        val name = Label(face(c).name)
        return name.words.isNotEmpty() && name.clean.length <= SHORT_LINE && later.lengthAt(name.words, 0) > 0 &&
            name.clean.any(Char::isDigit) && Numbers.hasTime(name.clean)
    }

    /** One of several things side by side at the very bottom that fill its whole width. They lead to other pages. */
    internal fun isInBar(c: Int): Boolean {
        val whole = windowBox(c)
        return screen.upwards(c).take(3).any { up ->
            val bar = nodes[up].parent.takeIf { it >= 0 } ?: return@any false
            val b = nodes[bar].box
            val all = screen.children(bar).filter(::visible)
            all.size >= 3 && b.width * 10 >= whole.width * 9 && b.height * 6 <= whole.height && (whole.bottom - b.bottom) * 20 <= whole.height &&
                all.all { nodes[it].box.centerY in b.top..b.bottom && nodes[it].box.width * 2 < b.width }
        }
    }

    private fun isInLongList(c: Int): Boolean {
        val (list, row) = rowOf(c) ?: return false
        val all = screen.children(list).filter(::visible)
        val isLine = all.all { abs(nodes[it].box.centerY - nodes[row].box.centerY) * 2 < nodes[row].box.height }
        // The rows of a short list can only be told apart from people when they have a real check mark.
        return !isLine && (!nodes[c].checkable || all.size > FEW_ROWS || (nodes[list].rows ?: 0) > all.size)
    }

    /** Is this text on the page, outside of text fields? */
    fun shows(text: String): Boolean {
        val first = Clean.text(text.lineSequence().firstOrNull { it.isNotBlank() })
        return first.isNotEmpty() && nodes.indices.any { i ->
            val n = nodes[i]
            !n.editable && visible(i) && (Clean.text(n.text).contains(first) || Clean.text(n.description).contains(first))
        }
    }

    /** Windows of apps above the window of this node, the top one last. A dialog blocks everything below it. */
    fun windowsAbove(i: Int): List<Int> {
        val mine = screen.windows.getOrNull(nodes[i].window) ?: return emptyList()
        return screen.windows.indices.filter {
            it != nodes[i].window &&
                screen.windows[it].let { w -> (w.kind == WindowKind.APP || isSystemDialog(w)) && w.layer > mine.layer }
        }
            .sortedBy { screen.windows[it].layer }
    }

    /** "This app isn't responding" and the like. The bars at the edges of the screen are system windows too, but thin. */
    private fun isSystemDialog(w: WindowInfo): Boolean =
        w.kind == WindowKind.SYSTEM && w.box.height * 100 > screen.height * 14 && w.box.width * 100 > screen.width * 30

    /** The page the app was on before. Android can keep it in the list for a while: same title, same size, and nothing in it any more. */
    fun isLeftOver(w: WindowInfo): Boolean = w.kind == WindowKind.OTHER && w.packageName == null && !w.active && w.title != null &&
        screen.windows.any { it.active && it.kind == WindowKind.APP && it.title == w.title && it.box == w.box }

    val hasSystemDialog: Boolean get() = screen.windows.any(::isSystemDialog)

    /**
     * Android itself asks something. Between two pages there is a moment without any app, with only the thin bars of the system
     * and nothing on them. That is no question.
     */
    val isSystemAsking: Boolean
        get() = hasSystemDialog || screen.packageName in Guard.systemDialogs && nodes.indices.any(::visible)

    /**
     * Something of Android lies over everything, and there is nothing on it: the bars are drawn anew because the phone got dark or its
     * letters bigger. That goes away by itself. A real question has words.
     */
    val isSystemEmpty: Boolean
        get() = screen.packageName in SystemPlaces.thePhone && nodes.indices.none { visible(it) && nodes[it].says }

    private val Node.says: Boolean get() = clickable || editable || text.usable() != null || description.usable() != null

    /** Only a notification with buttons slid in at the top, like that of a message or an alarm. The page below is still the same. */
    val isOnlyNotice: Boolean
        get() = screen.packageName !in Guard.systemDialogs && hasSystemDialog && screen.windows.filter(::isSystemDialog).all {
            it.packageName == "com.android.systemui" && it.box.top * 100 < screen.height * 10 && it.box.bottom * 100 < screen.height * 45
        }

    /** A dialog, a menu or a sheet of an app lies on top of a page. */
    val hasDialog: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        val apps = screen.windows.filter { it.kind == WindowKind.APP }
        val top = apps.maxByOrNull { it.layer }
        top != null && apps.any { it !== top && it.packageName == top.packageName && it.box.contains(top.box) } ||
            // Below a dialog of Android itself only the dialog is told about.
            top != null && apps.size == 1 && top.box.width * 100 <= screen.width * 96 &&
            // A long one goes nearly from the top to the bottom, and only a gap on both sides is left.
            (top.box.height * 100 <= screen.height * 90 || top.box.left > 0 && top.box.right < screen.width && screen.height > screen.width)
    }

    /** There is nothing on the page that could be pressed: it is still loading, or it is one big drawing like a game. */
    val isBlank: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        nodes.none { it.visible && (it.clickable || it.longClickable || it.checkable || it.editable || it.scrollable) }
    }

    /**
     * A big part of the page isn't described at all, like the board of a game between two rows of buttons. A press there is told by
     * nobody. The free end of a list doesn't count: nothing can be pressed there.
     */
    val hasBoard: Boolean by lazy(LazyThreadSafetyMode.NONE) { !isBlank && Board.isIn(this) }

    /** What a dialog says besides its buttons, line by line. Empty for whole pages. */
    fun question(window: Int): List<String> {
        val w = screen.windows.getOrNull(window) ?: return emptyList()
        if (w.kind != WindowKind.APP || w.box.area * 10 > area.area * 8) return emptyList()
        val texts = nodes.indices.filter {
            nodes[it].window == window && visible(it) && nodes[it].text.usable() != null && !nodes[it].editable &&
                pressable(it) == null &&
                rowOf(it) == null && !isChoiceName(it)
        }
            .sortedWith(compareBy({ nodes[it].box.top }, { nodes[it].box.left })).mapNotNull { nodes[it].text }
        return texts.ifEmpty { listOfNotNull(w.title.usable()) }.take(3)
    }

    /** "Dark" beside a ring. The chosen one can't be pressed, so it looks like a text, and tomorrow another one is chosen. */
    private fun isChoiceName(i: Int): Boolean = nodes[i].role == Role.RADIO ||
        screen.upwards(i).any { nodes[it].role.hasState && nodes[it].window == nodes[i].window }

    /** The name of the open tab. Null when no tab says that it is open. */
    fun openTab(hash: WordHash): Long? {
        val tabs = nodes.indices.filter { nodes[it].role == Role.TAB && visible(it) }
        val chosen = tabs.filter { nodes[it].selected }
        // Some apps call the others tabs, and the open one nothing at all, because it can't be pressed.
        val bare = openInBar?.takeIf { o -> chosen.isEmpty() && tabsBeside(o).count { it in tabs } > 1 }
        val open = (chosen.singleOrNull()?.takeIf { tabs.size > 1 } ?: bare)?.let { face(it).name }
        // "December" is open today and "January" next month. It is the same page.
        return open?.takeIf { Months.heading(it) == null }?.let(hash::line)
    }

    /** The filters side by side above a list: "All", "Work", "Friends". One of them is chosen, and the list shows only what belongs to it. */
    val folders: List<Int> by lazy(LazyThreadSafetyMode.NONE) {
        val lists = nodes.indices.filter { nodes[it].role.holdsRows && visible(it) }
        nodes.indices.asSequence().filter { visible(it) && nodes[it].selected && isFolder(it) }.map { open ->
            val box = nodes[open].box
            nodes.indices.filter { i ->
                visible(
                    i,
                ) && isFolder(i) && nodes[i].role == nodes[open].role && nodes[i].viewId == nodes[open].viewId && nodes[i].window == nodes[open].window &&
                    abs(nodes[i].box.centerY - box.centerY) * 4 < box.height
            }.takeIf { all ->
                lists.any { l -> nodes[l].box.let { it.top >= box.top && it.height > box.height * 3 } && all.none { screen.isAbove(l, it) } }
            }.orEmpty()
        }.singleOrNull { it.size > 1 }?.takeIf { all -> all.count { nodes[it].selected } == 1 }.orEmpty()
    }

    private fun isFolder(i: Int): Boolean = nodes[i].let { it.clickable && !it.checkable && !it.editable && it.role != Role.TAB } && face(i).hasName

    /** The name of the chosen one of [folders]. */
    fun openFolder(hash: WordHash): Long? = folders.firstOrNull { nodes[it].selected }?.let { hash.line(face(it).name) }

    /** Something else lies on top of the middle of this node. Returns that thing, or its window. */
    fun coveredBy(i: Int): Cover? {
        val b = nodes[i].box.intersect(area) ?: return null
        val x = b.centerX
        val y = b.centerY
        val mine = screen.windows.getOrNull(nodes[i].window)
        for ((index, w) in screen.windows.withIndex()) {
            if (index == nodes[i].window || w.kind == WindowKind.OURS || isLeftOver(w) || w.kind == WindowKind.SYSTEM && !isSystemDialog(w)) continue
            if (mine != null && w.layer > mine.layer && w.box.contains(x, y)) {
                return if (w.kind == WindowKind.KEYBOARD) Cover.Keyboard else Cover.Window(index)
            }
        }
        // Inside one window: things that come later are drawn on top.
        for (o in i + 1 until nodes.size) {
            val n = nodes[o]
            if (n.window != nodes[i].window || !n.visible || !n.box.contains(x, y)) continue
            if (screen.isAbove(i, o) || screen.isAbove(o, i) || n.box.contains(nodes[i].box) && !solid(o)) continue
            if (Sheets.isWrittenOn(screen, i, o) || isFaceOf(i, o)) continue
            if (solid(o) && !Veil.isOne(screen, o)) return Cover.Thing(o)
        }
        return noticeAt(x, y)?.let(Cover::Notice)
    }

    /**
     * Many sites lay one big link over a whole row, and the name and the words are drawn beside it in the same box. They are what the link looks
     * like, and not something above it. Nothing in them can be pressed.
     */
    private fun isFaceOf(button: Int, i: Int): Boolean {
        val row = nodes[button].parent
        val box = nodes[button].box
        if (row < 0 || !nodes[button].clickable || nodes[row].box != box || !screen.isAbove(row, i)) return false
        val piece = screen.upwards(i).first { nodes[it].parent == row }
        return screen.children(row).count { nodes[it].clickable && nodes[it].box == box } == 1 && box.contains(nodes[piece].box) && nodes[piece].box != box &&
            (sequenceOf(piece) + screen.below(piece)).none { nodes[it].clickable || nodes[it].longClickable || nodes[it].editable }
    }

    /** A small window of the system at this point, like a notification that slid in. A finger would hit it and not the page. */
    fun noticeAt(x: Int, y: Int): Int? = screen.windows.indices.firstOrNull { i ->
        screen.windows[i].let { it.kind == WindowKind.SYSTEM && !isBar(it) && it.box.contains(x, y) }
    }

    /** The bars with the clock and with "back" are always there. */
    private fun isBar(w: WindowInfo): Boolean {
        val isFlat = w.box.height * 100 <= screen.height * BAR && (w.box.top <= 0 || w.box.bottom >= screen.height)
        val isUpright = w.box.width * 100 <= screen.width * BAR * 2 && (w.box.left <= 0 || w.box.right >= screen.width)
        return isFlat || isUpright
    }

    /** Things that hide what is behind them: buttons, texts and what holds them, not empty frames. */
    private fun solid(i: Int): Boolean {
        val n = nodes[i]
        if (n.clickable || n.text.usable() != null || n.role == Role.IMAGE && n.box.area * 3 < area.area) return true
        return n.box.area * 2 < area.area && screen.children(i).any { nodes[it].visible && (nodes[it].clickable || nodes[it].text.usable() != null) }
    }

    sealed interface Cover {
        data object Keyboard : Cover
        data class Window(val index: Int) : Cover
        data class Thing(val node: Int) : Cover

        /** Only a finger can't reach it. A press by name still does. */
        data class Notice(val index: Int) : Cover
    }

    companion object {
        const val MAX_TEXTS = 3

        /** Nobody chooses a day, an hour or a key with a number like that. */
        const val MANY = 100.0
        const val MAX_NEIGHBOURS = 4
        const val MAX_PATH = 6

        /** "00:01:45" */
        private const val LONGEST_CLOCK = 12

        /** About as high as one line of text. */
        private const val LINE = 60

        /** "9:30" and "1,000" are one number, "1/26" are two. */
        private val NUMBER = Regex("\\d+(?:[.,:]\\d+)*")

        private val dropdown = WordList(
            "dropdown", "drop down", "раскрывающееся меню", "раскрывающийся список", "выпадающее меню", "выпадающий список", "תפריט נפתח", "רשימה נפתחת",
            "спадне меню", "розкривне меню", "menú desplegable", "lista desplegable", "dropdown menü", "drop down menü", "menu déroulant", "liste déroulante",
            "menu a discesa", "elenco a discesa", "menu suspenso", "lista suspensa", "menu pendente", "açılır menü*", "açılır liste*",
            "menu rozwijane", "listę rozwijaną",
            "vervolgkeuzemenu", "rullgardinsmeny*", "القائمة المنسدلة", "قائمة منسدلة",
        )
        private const val TABS = 3
        private const val SIGN_WORDS = 3

        /** What can be chosen is short. Longer texts were written by somebody. */
        private const val CHOICE_WORDS = 3

        /** So many digits may be a code, and what may be a code isn't kept. */
        private const val CODE = 4
        private const val SIGN_LENGTH = 24
        private const val SHORT_LINE = 40

        /** A list with more rows than this is a long one. */
        private const val FEW_ROWS = 8
        private val later =
            WordList(
                *Meaning.SEND.words, "schedule", "scheduled", "запланировано", "запланировать",
                "отложенн*", "отправится", "מתוזמן", "תזמון", "заплановано",
            )
        private const val EDGE = 0.04f
        private const val MUCH = 6
        private val amountSaid = Regex("\\d[\\d.,]*(?: ?/ ?\\d[\\d.,]*)?\\s?(?:\\p{L}+|%|°\\p{L}?)(?: \\p{L}+)?")
        private const val LAST_DAY = 31
        private const val SHORTEST_MONTH = 28
        private const val FEWEST_DAYS = 5

        /** So much of the screen the bars at its edges take at most, in percent. */
        private const val BAR = 7
        private val nameIds = listOf("name", "title", "contact", "from", "sender")
        private val lesserIds = listOf("subtitle", "sub_title", "subname", "sub_name", "title2", "title_2", "secondary")

        /** Where one thing ends and the next one begins when a whole entry is read aloud. */
        private val partEnds = Regex("[,،;:.!?•·|]+\\s+|\\s+[•·|–—-]\\s+")

        /** What Android's own build tools write when an app hides its ids. */
        private const val HIDDEN_ID = "0_resource_name_obfuscated"

        private fun String?.isHidden(): Boolean = this != null && endsWith(HIDDEN_ID)

        /** What stands on a page that isn't ready. Only when a text says nothing else. */
        private val loadingWords = setOf(
            "loading", "please wait", "just a moment", "one moment", "загрузка", "загружаем", "идет загрузка", "подождите", "пожалуйста подождите",
            "минутку", "טוען", "בטעינה", "נא להמתין", "אנא המתן", "завантаження", "зачекайте", "cargando", "chargement", "wird geladen", "laden", "yükleniyor",
            "caricamento", "ładowanie",
        )

        /** Without the dots: "Loading…" */
        private fun saysLoading(text: String?): Boolean =
            text != null && text.length <= LOADING_LENGTH && Clean.words(Clean.text(text)).joinToString(" ") in loadingWords

        private const val LOADING_LENGTH = 30
        private val adWords =
            setOf(
                "ad", "ads", "sponsored", "promoted", "advertisement", "реклама", "на правах рекламы", "спонсировано", "מודעה", "ממומן",
                "פרסומת", "publicidad", "anzeige", "sponsorisé", "reklam", "sponsorowane", "gesponsert", "werbung", "annonce", "publicité",
                "anuncio", "patrocinado", "anúncio", "publicidade", "annuncio", "sponsorizzato", "pubblicità", "reklama", "sponsorlu",
                "advertentie", "gesponsord", "annons", "annonse", "mainos", "hirdetés", "publicitate", "anunț", "спонсор", "спонсоване",
                "إعلان", "ممول", "إعلان ممول", "διαφημιση", "διαφήμιση", "χορηγούμενη", "広告", "スポンサー", "广告", "廣告", "赞助", "광고", "विज्ञापन",
                "प्रायोजित", "โฆษณา", "quảng cáo", "được tài trợ", "iklan", "bersponsor",
            )
        private val adStarts = listOf("ad ·", "ad •", "ad:", "sponsored", "реклама ", "реклама·", "реклама •", "מודעה ·", "ממומן")
        private val newWords =
            setOf("new", "whats", "новое", "новинка", "новые", "חדש", "חדשה", "neu", "nuevo", "nouveau", "nowe", "yeni", "nuovo", "novo", "нове")
        private val bannerIds = listOf("banner", "promo", "onboarding", "tooltip", "announcement")
        private val goAway = setOf(Meaning.CLOSE, Meaning.ACCEPT, Meaning.OK, Meaning.SKIP, Meaning.DECLINE, Meaning.HIDE)

        /** So many words a thing has that an app says about an entry, and so many a headline. */
        private const val SAID = 3
        private const val HEADLINE = 6
        private const val PHONE = 7

        fun String?.usable(): String? = this?.takeUnless { it.isBlank() }?.let(Clean::short)

        /** Empty space between two boxes. */
        fun gap(a: Box, b: Box): Int {
            val dx = max(0, max(a.left - b.right, b.left - a.right))
            val dy = max(0, max(a.top - b.bottom, b.top - a.bottom))
            return dx + dy + (abs(a.centerX - b.centerX) + abs(a.centerY - b.centerY)) / 16
        }

        fun direction(from: Box, to: Box): Direction {
            val dx = to.centerX - from.centerX
            val dy = to.centerY - from.centerY
            val sideways = to.top < from.bottom && to.bottom > from.top
            return when {
                sideways || abs(dx) > abs(dy) * 2 -> if (dx < 0) Direction.LEFT else Direction.RIGHT
                dy < 0 -> Direction.ABOVE
                else -> Direction.BELOW
            }
        }
    }
}
