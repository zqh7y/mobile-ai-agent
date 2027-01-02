import com.zqh7y.showonce.brain.Answer
import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.brain.Finder
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.MarkMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.brain.eye.Likeness
import com.zqh7y.showonce.brain.eye.Sights
import com.zqh7y.showonce.brain.watch.Sign
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import kotlinx.serialization.json.Json
import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.random.Random

/*
 * Makes the examples the net learns from: recorded pages of many apps, and for each example one thing on a page that has to be found again
 * on another day. Between the two days the page is changed on purpose, the way real apps change. See README.md.
 */

private val json = Json { ignoreUnknownKeys = true }
private const val LAUNCHER = "com.google.android.apps.nexuslauncher"
private const val MOST_FILES = 150
private const val MOST_SCREENS = 1500
private const val MOST_PAGES = 260
private const val LONGEST_LINE = 900_000
private const val NEAR = 0.04
private val digits = Regex("\\d+")

/** One recorded page and everything on it that can be pressed. */
private class Page(val s: Screen) {
    val look = Look(s)
    val things = Sights(look, WordHash("s")).things
    val words: Set<String> = s.nodes.filter { it.visible }.flatMapTo(HashSet()) { n ->
        listOfNotNull(n.viewId, (n.text ?: n.description)?.let(Clean::text)?.replace(Regex("\\d+"), "#"))
    }
    private val rowNames = things.associateWith { i -> look.rowOf(i)?.second?.let { look.face(it).name } }
    private val names = things.groupingBy { look.face(it).name }.eachCount()
    private val ids = things.groupingBy { s.nodes[it].viewId }.eachCount()

    fun key(i: Int): String = s.nodes[i].let { "${it.viewId}|${it.role}|${look.face(i).name}|${rowNames[i]}" }

    /** Only what is there once can be told apart for sure. */
    val unique: Map<String, Int> by lazy { things.groupBy(::key).filter { it.value.size == 1 }.mapValues { it.value[0] } }

    fun isCalledOnce(i: Int) = look.face(i).hasName && names[look.face(i).name] == 1

    fun hasOwnId(i: Int) = s.nodes[i].viewId != null && ids[s.nodes[i].viewId] == 1

    fun hasOwnRow(i: Int): Boolean {
        val name = rowNames[i] ?: return false
        val row = look.rowOf(i)?.second ?: return false
        return things.all { rowNames[it] != name || look.rowOf(it)?.second == row }
    }

    fun isLike(other: Page): Boolean {
        val both = words.count { it in other.words }
        val all = words.size + other.words.size - both
        return all == 0 || both.toDouble() / all >= 0.5
    }

    fun isAtSamePlace(i: Int, other: Page, o: Int): Boolean {
        val a = s.nodes[i].box
        val b = other.s.nodes[o].box
        fun near(x: Int, all: Int, y: Int, every: Int) = abs(x.toDouble() / all - y.toDouble() / every) < NEAR
        return near(a.centerX, s.width, b.centerX, other.s.width) && near(a.centerY, s.height, b.centerY, other.s.height) &&
            s.nodes[i].role == other.s.nodes[o].role
    }

    /** It could be the same one under another name. Then nobody can say that it isn't there. */
    fun mayBe(i: Int, other: Page, o: Int): Boolean {
        val name = Sights.name(look.face(i))
        val id = s.nodes[i].viewId
        val now = Sights.name(other.look.face(o))
        if (name.isEmpty() && id == null || now.isEmpty()) return isAtSamePlace(i, other, o) || id != null && id == other.s.nodes[o].viewId
        return name.isNotEmpty() && (Likeness.alike(name, now) > 0.5f || isPart(name, now) || isPart(now, name)) || id != null && id == other.s.nodes[o].viewId
    }

    /** "Donate" and "Donate with a card", "Score 15" and "Score 33". */
    private fun isPart(short: String, long: String): Boolean {
        fun words(t: String) = t.split(' ').filter { w -> w.any(Char::isLetter) }.toSet()
        return words(short).let { it.isNotEmpty() && words(long).containsAll(it) }
    }

    /** Another one with its name and its id is still here, and nobody could tell it from the one that is gone. */
    fun hasSameAs(name: String, id: String?): Boolean =
        name.isNotEmpty() && id != null && things.any { Sights.name(look.face(it)) == name && s.nodes[it].viewId == id }
}

private fun read(line: String): Screen? = try {
    when {
        line.startsWith("{\"type\":\"seen\"") -> (json.decodeFromString<Sign>(line) as Sign.Seen).screen
        line.startsWith("{\"packageName\"") -> json.decodeFromString<Screen>(line)
        else -> null
    }
} catch (_: IllegalArgumentException) {
    null
}

/** Everything that was seen of one app, every page once. */
private fun pages(files: List<File>, dice: Random): List<Page> {
    val seen = HashSet<Int>()
    val out = ArrayList<Screen>()
    for (f in files.shuffled(dice).take(MOST_FILES)) {
        f.forEachLine { l ->
            if (out.size >= MOST_SCREENS || l.length > LONGEST_LINE) return@forEachLine
            val s = read(l)
            if (s == null || s.packageName == LAUNCHER || s.nodes.size < 4 || s.hidden) return@forEachLine
            if (seen.add(s.nodes.map { listOf(it.viewId, it.text, it.description, it.box, it.checked, it.visible) }.hashCode())) out += s
        }
    }
    return out.shuffled(dice).take(MOST_PAGES).map(::Page).filter { it.things.isNotEmpty() }
}

/** What became of the thing between the two days. */
private enum class Kind { SAME, NOT_ON_PAGE, TAKEN_AWAY, NOBODY_CAN_TELL, OTHER_WORDS }

/** What was done to the page, to see later where the net is good and where it isn't. */
private enum class Change { OTHER_DAY, ONE_OF_MANY, NO_ID, NO_NAME, OTHER_LANGUAGE, MOVED, BANNER, ROWS, OTHER_SCREEN, NEW_THING, TWIN, NEW_LAYOUT }

private class Case(val before: Screen, val node: Int, val today: Screen, val right: Int?, val kind: Kind, val changes: Set<Change>)

/** A page as a tree, so that things can come, go and change places in it. */
private class Thing(var n: Node, val kids: MutableList<Thing> = ArrayList()) {
    fun all(): Sequence<Thing> = sequence {
        yield(this@Thing)
        for (k in kids.toList()) yieldAll(k.all())
    }

    fun copy(): Thing = Thing(n, kids.mapTo(ArrayList()) { it.copy() })

    fun move(dx: Int, dy: Int) = all().forEach { it.n = it.n.copy(box = it.n.box.moved(dx, dy)) }
}

private class Tree(private val s: Screen) {
    val things = s.nodes.map { Thing(it) }
    private val roots = ArrayList<Thing>()
    val fixed = HashSet<Thing>()

    init {
        things.forEachIndexed { i, t -> s.nodes[i].parent.let { p -> if (p < 0) roots += t else things[p].kids += t } }
    }

    fun parentOf(t: Thing): Thing? = roots.firstNotNullOfOrNull { r -> r.all().firstOrNull { p -> p.kids.any { it === t } } }

    fun all(): Sequence<Thing> = roots.asSequence().flatMap { it.all() }

    val root: Thing get() = roots.first()

    /** All of it as a page again, and where [t] is on it now. */
    fun page(width: Int, height: Int, t: Thing?): Pair<Screen, Int?> {
        val out = ArrayList<Node>()
        var at: Int? = null
        fun add(x: Thing, parent: Int) {
            val me = out.size
            if (x === t) at = me
            out += x.n.copy(parent = parent)
            for (k in x.kids) add(k, me)
        }
        for (r in roots) add(r, -1)
        return s.copy(width = width, height = height, nodes = out, windows = s.windows.map { it.copy(box = scaled(it.box, width, height)) }) to at
    }

    fun scaled(b: Box, width: Int, height: Int): Box {
        fun x(v: Int) = (v.toLong() * width / s.width).toInt()
        fun y(v: Int) = (v.toLong() * height / s.height).toInt()
        return Box(x(b.left), y(b.top), x(b.right), y(b.bottom))
    }
}

/** Changes a page the way apps change from one day to the next: other ids, other words, other places, something new, something gone. */
private class Twister(private val dice: Random, private val words: List<String>, private val ids: List<String>) {
    private fun chance(x: Double) = dice.nextDouble() < x

    fun twist(a: Page, n: Int, b: Page, m: Int?): Case = Twist(a, n, b, m).run()

    private inner class Twist(private val a: Page, private val n: Int, private val b: Page, m: Int?) {
        private var before = a.s
        private val tree = Tree(b.s)
        private val t: Thing? = m?.let { tree.things[it] }
        private val rows: List<Thing> = (m?.let { b.look.rowOf(it)?.first } ?: b.things.firstNotNullOfOrNull { b.look.rowOf(it)?.first })
            ?.let { list -> b.look.rows(list).map { tree.things[it.node] } }.orEmpty()
        private val mine: Thing? = m?.let { b.look.rowOf(it)?.second }?.let { tree.things[it] }
        private val isUnique = m != null && b.unique[b.key(m)] == m

        // What can still tell him which one it is.
        private var byName = m != null && b.isCalledOnce(m) && a.isCalledOnce(n)
        private var byId = m != null && b.hasOwnId(m) && a.hasOwnId(n)
        private var byRow = m != null && isUnique && b.hasOwnRow(m) && a.hasOwnRow(n)
        private var byPlace = m != null && (a === b || a.isAtSamePlace(n, b, m))
        private var isOther = false
        private val done = HashSet<Change>()
        private val w = b.s.width
        private val h = b.s.height

        fun run(): Case {
            if (a !== b) done += Change.OTHER_DAY
            if (t != null && !isUnique) done += Change.ONE_OF_MANY
            if (t != null) {
                ids(t)
                words(t)
                state(t)
            }
            if (rows.size > 2 && chance(0.35)) rows()
            places()
            layout()
            val kind = when {
                t == null -> Kind.NOT_ON_PAGE
                chance(0.15) -> Kind.TAKEN_AWAY.also { takeAway(t) }
                isOther -> Kind.OTHER_WORDS
                byName || byId || byRow || byPlace -> Kind.SAME
                else -> Kind.NOBODY_CAN_TELL
            }
            val isOtherScreen = chance(0.15)
            val width = if (isOtherScreen) w * dice.nextInt(70, 135) / 100 else w
            val height = if (isOtherScreen) h * dice.nextInt(75, 125) / 100 else h
            if (isOtherScreen) {
                tree.all().forEach { it.n = it.n.copy(box = tree.scaled(it.n.box, width, height)) }
                done += Change.OTHER_SCREEN
            }
            val (page, at) = tree.page(width, height, t)
            val isStillHere = kind == Kind.TAKEN_AWAY && Page(page).hasSameAs(Sights.name(a.look.face(n)), before.nodes[n].viewId)
            val isSure = !isStillHere && (kind != Kind.SAME || !isOtherNumber(page, at))
            return Case(before, n, page, at.takeIf { kind == Kind.SAME && isSure }, if (isSure) kind else Kind.NOBODY_CAN_TELL, done)
        }

        /** "24:28" and "04:48" may be one clock or two days in a calendar. */
        private fun isOtherNumber(page: Screen, at: Int?): Boolean {
            val was = Sights.name(a.look.face(n))
            val now = at?.let { Sights.name(Look(page).face(it)) }.orEmpty()
            return was.isNotEmpty() && was.none(Char::isLetter) && digits.findAll(was).map { it.value }.toList() != digits.findAll(now).map { it.value }.toList()
        }

        private fun say(all: Sequence<Thing>, change: (String) -> String?) {
            for (x in all) x.n = x.n.let { it.copy(text = it.text?.let(change), description = it.description?.let(change)) }
        }

        private fun ids(t: Thing) {
            val other = HashMap<String, String>()
            when {
                chance(0.20) -> t.n = t.n.copy(viewId = if (chance(0.5)) null else "x:id/" + ids.random(dice))

                chance(0.25) -> {
                    before = before.copy(nodes = before.nodes.map { it.copy(viewId = null) })
                    tree.all().forEach { it.n = it.n.copy(viewId = null) }
                }

                // A new version of the app, and every id has become a few letters.
                chance(0.12) -> tree.all().forEach { x ->
                    x.n = x.n.copy(viewId = x.n.viewId?.let { v -> other.getOrPut(v) { "x:id/" + Integer.toString(v.hashCode() and 0xfffff, 36) } })
                }

                else -> return
            }
            done += Change.NO_ID
            byId = false
        }

        private fun words(t: Thing) {
            when {
                chance(0.12) -> say(t.all(), ::counted)

                chance(0.12) -> say(t.all(), ::longer)

                a.look.face(n).hasName && chance(0.18) -> {
                    say(t.all()) { words.random(dice) }
                    isOther = true
                }

                // The whole app in another language.
                chance(0.12) -> {
                    val all = HashMap<String, String>()
                    say(tree.all()) { x -> all.getOrPut(x) { words.random(dice) } }
                    done += Change.OTHER_LANGUAGE
                    byName = false
                    byRow = false
                }

                chance(0.08) -> {
                    say(t.all()) { null }
                    done += Change.NO_NAME
                    byName = false
                }

                // Nobody thought of those who can't see: no button of this app says what it is.
                chance(0.06) -> {
                    val bare = { x: Node -> if (x.text == null) x.copy(description = null) else x }
                    before = before.copy(nodes = before.nodes.map(bare))
                    tree.all().forEach { it.n = bare(it.n) }
                    if (t.all().none { it.n.text != null }) byName = false
                    done += Change.NO_NAME
                }
            }
            // The rest of the page counts on: new messages, other prices, another hour.
            if (chance(0.3)) say(tree.all().filter { x -> t.all().none { it === x } }) { x -> if (x.any(Char::isDigit)) counted(x) else x }
        }

        private fun state(t: Thing) {
            if (chance(0.08)) t.n = t.n.copy(selected = !t.n.selected)
            if (chance(0.04)) t.n = t.n.copy(enabled = !t.n.enabled)
        }

        /** Other news in the list, a new row, one that is gone, or all of them in another order. */
        private fun rows() {
            done += Change.ROWS
            val list = tree.parentOf(rows[0]) ?: return
            val others = rows.filter { it !== mine && it in list.kids }
            if (others.isEmpty()) return
            when (dice.nextInt(4)) {
                0 -> for (r in others) say(r.all()) { words.random(dice) }

                1 -> repeat(dice.nextInt(1, 4)) {
                    val above = others.random(dice)
                    val new = above.copy()
                    say(new.all()) { words.random(dice) }
                    put(list, new, above)
                }

                2 -> for (r in others.shuffled(dice).take(dice.nextInt(1, 4))) drop(list, r)

                else -> repeat(dice.nextInt(1, 5)) { swap(list, rows.random(dice), rows.random(dice)) }
            }
        }

        /** [new] comes to where [at] is, and everything from there on goes down. */
        private fun put(list: Thing, new: Thing, at: Thing) {
            val k = list.kids.indexOf(at)
            if (k < 0) return
            shift(list, k, at.n.box.height, 1)
            list.kids.add(k, new)
        }

        private fun drop(list: Thing, r: Thing) {
            val k = list.kids.indexOf(r)
            if (k < 0) return
            list.kids.removeAt(k)
            shift(list, k, -r.n.box.height, -1)
        }

        private fun shift(list: Thing, from: Int, dy: Int, by: Int) {
            for (x in list.kids.drop(from)) {
                x.move(0, dy)
                x.n = x.n.copy(child = maxOf(0, x.n.child + by))
                if (x === mine) byPlace = false
            }
        }

        private fun swap(list: Thing, x: Thing, y: Thing) {
            val i = list.kids.indexOf(x)
            val j = list.kids.indexOf(y)
            if (i < 0 || j < 0 || i == j) return
            val a = x.n
            val b = y.n
            x.move(b.box.left - a.box.left, b.box.top - a.box.top)
            y.move(a.box.left - b.box.left, a.box.top - b.box.top)
            x.n = x.n.copy(child = b.child)
            y.n = y.n.copy(child = a.child)
            list.kids[i] = y
            list.kids[j] = x
            if (x === mine || y === mine) byPlace = false
        }

        private fun places() {
            val t = t
            when {
                // A banner came or went, and everything between the bars is higher or lower.
                chance(0.20) -> {
                    val dy = dice.nextInt(-h / 6, h / 5)
                    tree.all().forEach { if (it.n.box.centerY in h / 9..h * 8 / 9) it.n = it.n.copy(box = it.n.box.moved(0, dy)) }
                    done += Change.BANNER
                }

                t != null && chance(0.12) -> {
                    val box = t.n.box
                    t.move(dice.nextInt(0, maxOf(1, w - box.width)) - box.left, dice.nextInt(h / 12, maxOf(h / 12 + 1, h - box.height)) - box.top)
                    done += Change.MOVED
                    byPlace = false
                }

                // Changes places with the one beside it.
                t != null && chance(0.15) -> {
                    val list = tree.parentOf(t) ?: return
                    swap(list, t, list.kids.filter { it !== t && (it.n.clickable || it.n.checkable) }.randomOrNull(dice) ?: return)
                    done += Change.MOVED
                    byPlace = false
                }
            }
        }

        /** The same page, built in another way: something new on it, one more frame around a thing, a second one with the same name. */
        private fun layout() {
            if (chance(0.25)) {
                repeat(dice.nextInt(1, 4)) { something().let { x -> tree.all().filter { it.kids.size > 1 }.toList().randomOrNull(dice)?.let { put(it, x) } } }
                done += Change.NEW_THING
            }
            if (t != null && chance(0.08)) {
                val other = t.copy()
                other.n = other.n.copy(viewId = if (chance(0.5)) null else other.n.viewId)
                other.move(dice.nextInt(-w / 2, w / 2), dice.nextInt(-h / 2, h / 2))
                if (byId && other.n.viewId != null) byId = false
                put(tree.root, other)
                byName = false
                done += Change.TWIN
            }
            if (chance(0.10)) {
                val x = (if (t != null && chance(0.5)) t else tree.all().toList().random(dice))
                tree.parentOf(x)?.let { p ->
                    p.kids[p.kids.indexOf(x)] = Thing(Node(child = x.n.child, window = x.n.window, role = Role.GROUP, box = x.n.box), arrayListOf(x))
                    x.n = x.n.copy(child = 0)
                }
                done += Change.NEW_LAYOUT
            }
        }

        private fun put(into: Thing, x: Thing) {
            val k = dice.nextInt(0, into.kids.size + 1)
            x.n = x.n.copy(child = k, window = into.n.window)
            into.kids.drop(k).forEach { it.n = it.n.copy(child = it.n.child + 1) }
            into.kids.add(k, x)
        }

        /** A button that wasn't there before. */
        private fun something(): Thing {
            val wide = dice.nextInt(90, maxOf(91, w / 2))
            val high = dice.nextInt(80, 200)
            val x = dice.nextInt(0, maxOf(1, w - wide))
            val y = dice.nextInt(h / 12, maxOf(h / 12 + 1, h - high))
            return Thing(
                Node(
                    role = if (chance(0.5)) Role.BUTTON else Role.GROUP,
                    viewId = if (chance(0.5)) "x:id/" + ids.random(dice) else null,
                    text = if (chance(0.7)) words.random(dice) else null,
                    box = Box(x, y, x + wide, y + high),
                    clickable = true,
                ),
            )
        }

        /** It is gone, and what stood below it often moves up into its place. That is the trap. */
        private fun takeAway(t: Thing) {
            val box = t.n.box
            tree.parentOf(t)?.kids?.remove(t)
            if (!chance(0.6)) return
            val next = tree.all().filter { it.n.clickable && it.n.visible && it.n.box.top >= box.top && it.n.box.centerX in box.left..box.right }
                .minByOrNull { it.n.box.top } ?: return
            next.move(box.left - next.n.box.left, box.top - next.n.box.top)
        }
    }

    private fun counted(t: String): String =
        if (t.any(Char::isDigit)) t.replace(Regex("\\d+")) { "${dice.nextInt(0, 99)}" } else "$t (${dice.nextInt(1, 30)})"

    private fun longer(t: String): String {
        val all = t.split(' ')
        val more = words.random(dice).substringBefore(' ')
        return when {
            all.size > 2 && chance(0.5) -> all.dropLast(1).joinToString(" ")
            chance(0.5) -> "$t $more"
            else -> "$more $t"
        }
    }
}

/** One example: a thing on one page, and the page on which it has to be found. Null when nobody could say what is right. */
private fun example(ps: List<Page>, dice: Random, twister: Twister): Case? {
    val a = ps.random(dice)
    val n = a.things.random(dice)
    val key = a.key(n)
    // One of many that look the same: only on the same page can be said which one it was.
    if (a.unique[key] == null) return if (dice.nextDouble() < 0.3) twister.twist(a, n, a, n) else null
    val alike = ps.filter { it !== a && a.isLike(it) }
    val b = when {
        dice.nextDouble() < 0.15 -> ps.filter { it.unique[key] == null && !a.isLike(it) }.randomOrNull(dice) ?: return null
        alike.isNotEmpty() && dice.nextDouble() < 0.7 -> alike.random(dice)
        else -> a
    }
    val m = b.unique[key]
    if (m == null && b.things.any { a.mayBe(n, b, it) }) return null
    return twister.twist(a, n, b, m)
}

/** Examples.kt <folder with recordings> <out.bin> <examples per app> */
fun main(args: Array<String>) {
    val (root, out, per) = args
    val files = File(root).walk().filter { it.name.endsWith("-show-show.txt") || it.name.endsWith("-pages.txt") }
        .filter { Regex("^[a-zA-Z]\\w*\\.[\\w.]+-").containsMatchIn(it.name) }.sortedBy { it.path }.toList()
    val apps = files.groupBy { it.name.substringBefore('-') }.toSortedMap()
        .map { (app, all) -> app to pages(all, Random(app.hashCode())) }.filter { it.second.size >= 3 }
    val words = apps.flatMap { (_, ps) -> ps.flatMap { p -> p.things.mapNotNull { p.look.face(it).name } }.distinct().take(150) }
    val ids = apps.flatMap { (_, ps) -> ps.flatMap { p -> p.s.nodes.mapNotNull { it.viewId?.substringAfterLast('/') } }.distinct().take(80) }
    println("${files.size} files, ${apps.size} apps, ${apps.sumOf { it.second.size }} pages")
    File("$out.apps").writeText(apps.joinToString("\n") { it.first })
    val kinds = IntArray(Kind.entries.size)
    val pool = Executors.newFixedThreadPool(3)
    DataOutputStream(BufferedOutputStream(FileOutputStream(out))).use { o ->
        val jobs = apps.withIndex().map { (k, pair) ->
            val (app, ps) = pair
            pool.submit {
                val dice = Random(app.hashCode() + 1)
                val twister = Twister(dice, words, ids)
                val hash = WordHash("s")
                val finder = Finder()
                repeat(per.toInt()) {
                    val c = example(ps, dice, twister) ?: return@repeat
                    val today = Page(c.today)
                    val mark = MarkMaker.mark(Look(c.before), c.node, hash, null)
                    val like = Likeness(mark, checkNotNull(mark.sight), today.look, hash)
                    val rows = like.rows()
                    val right = c.right?.let(like.things::indexOf)?.takeIf { it >= 0 }
                    if (rows.isEmpty() || c.right != null && right == null) return@repeat
                    // What the rules say about it, to compare the net with them: -2 is "I don't know".
                    val rule = (finder.find(today.look, Step("s", StepKind.PRESS, mark), hash) as? Answer.Found)?.let { like.things.indexOf(it.node) } ?: -2
                    val changes = c.changes.sumOf { 1 shl it.ordinal }
                    synchronized(o) {
                        kinds[c.kind.ordinal]++
                        for (x in listOf(k, c.kind.ordinal, changes, rule, right ?: -1, rows.size)) o.writeInt(x)
                        for (x in like.spots) o.writeShort(x)
                        for (r in rows) o.write(ByteArray(r.size) { (r[it].coerceIn(-1f, 1f) * 127).toInt().toByte() })
                    }
                }
            }
        }
        // Asking each of them also says it aloud when one of them broke.
        try {
            jobs.forEach { it.get() }
        } finally {
            pool.shutdownNow()
        }
    }
    println(Kind.entries.joinToString { "${it.name.lowercase()} ${kinds[it.ordinal]}" })
}
