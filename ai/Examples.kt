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
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/*
 * Makes the examples the net learns from: recorded pages of many apps, and for each example one thing on a page that has to be found again
 * on another day. Between the two days the page is changed on purpose, the way real apps change. See README.md.
 */

private val json = Json { ignoreUnknownKeys = true }
private const val LAUNCHER = "com.google.android.apps.nexuslauncher"
private const val MOST_FILES = 60
private const val MOST_SCREENS = 700
private const val MOST_PAGES = 160
private const val LONGEST_LINE = 900_000

/** One recorded page and everything on it that can be pressed. */
private class Page(val s: Screen) {
    val look = Look(s)
    val things = Sights(look, WordHash("s")).things
    val words: Set<String> = s.nodes.filter { it.visible }.flatMapTo(HashSet()) { n ->
        listOfNotNull(n.viewId, (n.text ?: n.description)?.let(Clean::text)?.replace(Regex("\\d+"), "#"))
    }

    fun key(i: Int): String {
        val row = look.rowOf(i)?.second?.let { look.face(it).name }
        return s.nodes[i].let { "${it.viewId}|${it.role}|${look.face(i).name}|$row" }
    }

    /** Only what is there once can be told apart for sure. */
    val unique: Map<String, Int> by lazy { things.groupBy(::key).filter { it.value.size == 1 }.mapValues { it.value[0] } }

    fun isLike(other: Page): Boolean {
        val both = words.count { it in other.words }
        val all = words.size + other.words.size - both
        return all == 0 || both.toDouble() / all >= 0.5
    }

    fun mayBe(i: Int, other: Page, o: Int): Boolean {
        val name = look.face(i).name
        val id = s.nodes[i].viewId
        return name != null && name == other.look.face(o).name || id != null && id == other.s.nodes[o].viewId
    }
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

private class Case(val before: Screen, val node: Int, val today: Screen, val right: Int?, val kind: Kind)

/** Changes a page the way apps change from one day to the next: other ids, other words, other places, something new, something gone. */
private class Twister(private val dice: Random, private val words: List<String>, private val ids: List<String>) {
    private fun chance(x: Double) = dice.nextDouble() < x

    fun twist(a: Page, n: Int, b: Page, m: Int?): Case = Twist(a, n, b, m).run()

    private inner class Twist(private val a: Page, private val n: Int, private val b: Page, private val m: Int?) {
        private var before = a.s
        private val nodes = b.s.nodes.toMutableList()
        private var hasName = a.look.face(n).hasName
        private var hasId = a.s.nodes[n].viewId != null
        private var isAtPlace = true
        private var isOther = false
        private val w = b.s.width
        private val h = b.s.height

        fun run(): Case {
            if (m != null) {
                ids(m)
                words(m)
            }
            places()
            if (chance(0.3)) repeat(dice.nextInt(1, 4)) { nodes += something() }
            val kind = when {
                m == null -> Kind.NOT_ON_PAGE
                chance(0.15) -> Kind.TAKEN_AWAY.also { takeAway(m) }
                isOther -> Kind.OTHER_WORDS
                !hasName && !hasId && !isAtPlace -> Kind.NOBODY_CAN_TELL
                else -> Kind.SAME
            }
            return Case(before, n, b.s.copy(nodes = nodes), m.takeIf { kind == Kind.SAME }, kind)
        }

        private fun under(i: Int) = b.s.below(i).toList() + i

        private fun say(all: Iterable<Int>, change: (String) -> String?) {
            for (i in all) nodes[i] = nodes[i].let { it.copy(text = it.text?.let(change), description = it.description?.let(change)) }
        }

        private fun move(i: Int, dx: Int, dy: Int) {
            for (k in under(i)) nodes[k] = nodes[k].copy(box = nodes[k].box.moved(dx, dy))
        }

        private fun ids(m: Int) {
            when {
                chance(0.25) -> nodes[m] = nodes[m].copy(viewId = if (chance(0.5)) null else "x:id/" + ids.random(dice))

                chance(0.25) -> {
                    before = before.copy(nodes = before.nodes.map { it.copy(viewId = null) })
                    nodes.replaceAll { it.copy(viewId = null) }
                }

                // A new version of the app, and every id has become a few letters.
                chance(0.12) -> nodes.replaceAll { it.copy(viewId = it.viewId?.let { v -> "x:id/" + Integer.toString(v.hashCode() and 0xfffff, 36) }) }

                else -> return
            }
            hasId = false
        }

        private fun words(m: Int) {
            when {
                chance(0.15) -> say(under(m), ::counted)

                chance(0.15) -> say(under(m), ::longer)

                hasName && chance(0.20) -> {
                    say(under(m)) { words.random(dice) }
                    isOther = true
                }

                // The whole app in another language.
                chance(0.12) -> {
                    val all = HashMap<String, String>()
                    say(nodes.indices) { t -> all.getOrPut(t) { words.random(dice) } }
                    hasName = false
                }

                chance(0.08) -> {
                    say(under(m)) { null }
                    hasName = false
                }
            }
        }

        private fun places() {
            when {
                // A banner came or went, and everything between the bars is higher or lower.
                chance(0.20) -> {
                    val dy = dice.nextInt(-h / 6, h / 5)
                    for (i in nodes.indices) if (nodes[i].box.centerY in h / 9..h * 8 / 9) nodes[i] = nodes[i].copy(box = nodes[i].box.moved(0, dy))
                }

                m != null && chance(0.15) -> {
                    val box = nodes[m].box
                    val x = dice.nextInt(0, maxOf(1, w - box.width))
                    val y = dice.nextInt(h / 12, maxOf(h / 12 + 1, h - box.height))
                    move(m, x - box.left, y - box.top)
                    isAtPlace = false
                }

                // Changes places with the one beside it.
                m != null && chance(0.15) -> b.things.filter { it != m && b.s.parentOf(it) == b.s.parentOf(m) }.randomOrNull(dice)?.let { o ->
                    val mine = nodes[m].box
                    val his = nodes[o].box
                    move(m, his.left - mine.left, his.top - mine.top)
                    move(o, mine.left - his.left, mine.top - his.top)
                    isAtPlace = false
                }
            }
        }

        /** A button that wasn't there before. */
        private fun something(): Node {
            val wide = dice.nextInt(90, maxOf(91, w / 2))
            val high = dice.nextInt(80, 200)
            val x = dice.nextInt(0, maxOf(1, w - wide))
            val y = dice.nextInt(h / 12, maxOf(h / 12 + 1, h - high))
            return Node(
                parent = 0,
                child = 60,
                window = nodes[0].window,
                role = Role.BUTTON,
                viewId = if (chance(0.5)) "x:id/" + ids.random(dice) else null,
                text = if (chance(0.7)) words.random(dice) else null,
                box = Box(x, y, x + wide, y + high),
                clickable = true,
            )
        }

        /** It is gone, and what stood below it often moves up into its place. That is the trap. */
        private fun takeAway(m: Int) {
            for (i in under(m)) nodes[i] = nodes[i].copy(visible = false)
            if (!chance(0.6)) return
            val box = b.s.nodes[m].box
            val next = b.things.filter { it != m && b.s.nodes[it].box.let { o -> o.top >= box.top && o.centerX in box.left..box.right } }
                .minByOrNull { b.s.nodes[it].box.top } ?: return
            val his = b.s.nodes[next].box
            move(next, box.left - his.left, box.top - his.top)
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
    if (a.unique[key] == null) return null
    val alike = ps.filter { it !== a && a.isLike(it) }
    val b = when {
        dice.nextDouble() < 0.12 -> ps.filter { it.unique[key] == null && !a.isLike(it) }.randomOrNull(dice) ?: return null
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
        for ((k, pair) in apps.withIndex()) {
            val (app, ps) = pair
            pool.submit {
                val dice = Random(app.hashCode() + 1)
                val twister = Twister(dice, words, ids)
                val hash = WordHash("s")
                val finder = Finder()
                repeat(per.toInt()) {
                    val c = example(ps, dice, twister) ?: return@repeat
                    val today = Look(c.today)
                    val mark = MarkMaker.mark(Look(c.before), c.node, hash, null)
                    val like = Likeness(mark, checkNotNull(mark.sight), today, hash)
                    val rows = like.rows()
                    val right = c.right?.let(like.things::indexOf) ?: -1
                    if (rows.isEmpty() || c.right != null && right < 0) return@repeat
                    // What the rules say about it, to compare the net with them: -2 is "I don't know".
                    val rule = (finder.find(today, Step("s", StepKind.PRESS, mark), hash) as? Answer.Found)?.let { like.things.indexOf(it.node) } ?: -2
                    synchronized(o) {
                        kinds[c.kind.ordinal]++
                        for (x in listOf(k, c.kind.ordinal, rows.size, right, rule)) o.writeInt(x)
                        for (r in rows) o.write(ByteArray(r.size) { (r[it].coerceIn(-1f, 1f) * 127).toInt().toByte() })
                    }
                }
            }
        }
        pool.shutdown()
        pool.awaitTermination(2, TimeUnit.HOURS)
    }
    println(Kind.entries.joinToString { "${it.name.lowercase()} ${kinds[it.ordinal]}" })
}
