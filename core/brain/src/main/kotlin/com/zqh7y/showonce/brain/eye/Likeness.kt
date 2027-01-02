package com.zqh7y.showonce.brain.eye

import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.brain.Ids
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.Meaning
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.PathStep
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Sight
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * What the small net sees when it compares a button from the show with everything on the page of now: only numbers, and the same
 * ones for every app. It knows no word and no app by name.
 */
internal class Likeness(private val mark: Mark, private val was: Sight, private val now: Look, private val hash: WordHash) {
    private val sights = Sights(now, hash)

    /** Everything that could be it. */
    val things: List<Int> = sights.things.take(MOST)
    private val wasName = Words(Clean.text(mark.title ?: mark.text ?: mark.description ?: mark.label ?: mark.hint).take(LONG))
    private val wasId = Words(id(mark.viewId))
    private val wasRow = Words(Clean.text(mark.row?.name).take(LONG))
    private val wasMeaning = wasName.meaning + meaning(mark.viewId)
    private val page = now.print(hash)
    private val window = now.screen.title?.let(hash::line)
    private val seen = things.map(sights::of)
    private val names = things.map { Words(sights.nameOf(it)) }
    private val rowsOf = HashMap<Int, RowNow?>()
    private val rows = things.map(::rowOf)
    private val ids: Map<String?, Int> = things.groupingBy { now.screen.nodes[it].viewId }.eachCount()
    private val calls: Map<String, Int> = names.groupingBy { it.text }.eachCount()
    private val shapes: Map<Any, Int> = seen.groupingBy(::shape).eachCount()

    /** In how many neighbourhoods each line stands. What stands beside everything says nothing. */
    private val common: Map<Long, Int> = seen.flatMap { it.near.distinct() }.groupingBy { it }.eachCount()

    /** The frame around a button and the word on it are one button. For each of [things] the outermost part of its button. */
    val spots: IntArray = IntArray(things.size).also { out ->
        val at = things.withIndex().associate { it.value to it.index }
        for ((k, i) in things.withIndex()) {
            val frame = now.screen.upwards(i).drop(1).firstNotNullOfOrNull { up -> at[up]?.takeIf { isOne(it, k) } }
            out[k] = frame?.let { out[it] } ?: k
        }
    }

    private fun isOne(a: Int, b: Int) =
        now.screen.nodes[things[a]].box == now.screen.nodes[things[b]].box || names[a].text.isNotEmpty() && names[a].text == names[b].text

    /** One row of [WIDE] numbers for each of [things]. */
    fun rows(): List<FloatArray> {
        val own = things.indices.map(::compare)
        val all = page()
        // The best of each button, as the frame and the word on it don't compete with each other.
        val best = List(RIVALS) { j ->
            val of = HashMap<Int, Float>()
            for (k in own.indices) of.merge(spots[k], own[k][j], ::max)
            of.entries.sortedByDescending { it.value }.take(2)
        }
        return own.mapIndexed { k, f ->
            val out = f.copyOf(WIDE)
            // How much better is it than the best of the others? That it fits well is worth little when its neighbour fits as well.
            for (j in 0 until RIVALS) out[OWN + j] = f[j] - (best[j].firstOrNull { it.key != spots[k] }?.value ?: 0f)
            all.copyInto(out, OWN + RIVALS)
            for (j in out.indices) out[j] = out[j].coerceIn(-1f, 1f)
            out
        }
    }

    /** What is the same for everything on the page. */
    private fun page(): FloatArray {
        val called = things.indices.count { wasName.text.isNotEmpty() && names[it].text == wasName.text }
        return floatArrayOf(
            ln(1f + things.size) / 5,
            ln(1f + was.things) / 5,
            shared(mark.screen.texts, page.texts),
            shared(mark.screen.ids, page.ids),
            yes(mark.windowTitle != null && mark.windowTitle == window),
            min(was.twins, 5) / 5f,
            yes(wasName.text.isEmpty()),
            yes(wasId.text.isEmpty()),
            kept(mark.screen.texts, page.texts),
            kept(mark.screen.ids, page.ids),
            yes(mark.screen.texts.isEmpty()),
            yes(mark.screen.ids.isEmpty()),
            yes(mark.tab == now.openTab(hash)),
            min(called, 3) / 3f,
            min(mark.viewId?.let { ids[it] } ?: 0, 3) / 3f,
            yes(mark.idIsUnique),
            yes(mark.row != null),
            yes(mark.numberIsName || mark.exact),
            min(wasName.text.length, 40) / 40f,
            was.y,
            was.width,
            was.height,
        ).also { check(it.size == PAGE) }
    }

    /**
     * Both are called something, and it isn't the same. However alike they look, that is another button. Only its own name counts: a sign that
     * has lost its word would be called by whatever stands beside it. A field has no other name than that.
     */
    fun hasOtherName(i: Int): Boolean {
        val f = now.face(i)
        val own = if (now.screen.nodes[i].editable) f.name else f.title ?: f.text ?: f.description
        if (own == null || mark.role != Role.FIELD && (mark.title ?: mark.text ?: mark.description) == null) return false
        val name = Words(Clean.text(own).take(LONG))
        return name.text.isNotEmpty() && wasName.text.isNotEmpty() && alike(wasName, name) < HARDLY && !isOnlyNumber(name.text)
    }

    private fun isOnlyNumber(name: String) =
        name.none(Char::isLetter) && wasName.text.none(Char::isLetter) && !mark.exact && !mark.numberIsName

    private fun compare(k: Int): FloatArray {
        val i = things[k]
        val n = now.screen.nodes[i]
        val b = seen[k]
        val id = Words(id(n.viewId))
        val numbers = listOf(
            alike(wasName, names[k]),
            alike(was.words, b.words),
            alike(wasId, id),
            yes(wasId.text.isNotEmpty() && wasId.text == id.text),
            shared(was.near.toSet(), b.near.toSet()),
            alike(was.left, b.left),
            alike(was.right, b.right),
            alike(was.above, b.above),
            alike(was.below, b.below),
            alike(was.row, b.row),
            path(was.path, b.path),
            1 - min(1f, abs(was.x - b.x) * 2),
            1 - min(1f, abs(was.y - b.y) * 2),
            1 - min(1f, abs(was.fromBottom - b.fromBottom) * 2),
            ratio(was.width, b.width) * ratio(was.height, b.height),
            yes(was.holder != null && was.holder == b.holder),
            rarely(b),
            beside(i),
            steps(now.path(i)),
            closely(was.x, b.x),
            max(closely(was.y, b.y), closely(was.fromBottom, b.fromBottom)),
            rows[k]?.let { alike(wasRow, it.name) } ?: 0f,
        )
        check(numbers.size == RIVALS)
        return (numbers + more(i, n, b, names[k], id) + rest(k, n, b, id)).toFloatArray().also { check(it.size == OWN) }
    }

    private fun more(i: Int, n: Node, b: Sight, name: Words, id: Words): List<Float> = listOf(
        yes(mark.role == n.role),
        same(b, 0),
        same(b, 1),
        same(b, 2),
        same(b, 3),
        same(b, 4),
        same(b, 5),
        yes((was.place >= 0) == (b.place >= 0)),
        yes(was.place >= 0 && was.place == b.place),
        yes(was.order == b.order),
        1 - min(1f, abs(was.order - b.order) / 10f),
        ratio(was.width, b.width),
        ratio(was.height, b.height),
        yes(name.text.isEmpty()),
        yes(id.text.isEmpty()),
        yes(wasName.text.isNotEmpty() && wasName.bare == name.bare),
        yes(wasName.text.isNotEmpty() && wasName.text == name.text),
        ratio(wasName.text.length + 1f, name.text.length + 1f),
        yes(n.role == Role.TAB),
        yes(n.enabled),
        // Both have a name, and it isn't the same one: usually that is something else.
        yes(hasOtherName(i)),
    )

    private fun rest(k: Int, n: Node, b: Sight, id: Words): List<Float> {
        val name = names[k]
        val row = rows[k]
        val means = name.meaning + meaning(n.viewId)
        return listOf(
            yes(wasMeaning.any { it in means }),
            yes(wasName.meaning.isNotEmpty() && name.meaning.isNotEmpty() && wasName.meaning.none { it in name.meaning }),
            inside(wasName.threes, name.threes),
            // One day it is called "Save", and on another one only its id says so.
            max(inside(wasId.threes, name.threes), inside(id.threes, wasName.threes)),
            yes(wasName.numbers.isNotEmpty() && wasName.numbers == name.numbers),
            yes(wasName.numbers != name.numbers),
            yes(wasName.letters == name.letters),
            min(twins(k), 5) / 5f,
            min((ids[n.viewId] ?: 1) - 1, 5) / 5f,
            min((shapes[shape(b)] ?: 1) - 1, 8) / 8f,
            yes(was.near.isNotEmpty() && was.near.firstOrNull() == b.near.firstOrNull()),
            yes(was.near == b.near),
            yes(was.path == b.path),
            yes(was.path.firstOrNull() == b.path.firstOrNull()),
            path(was.path.map { it / BROTHERS }, b.path.map { it / BROTHERS }),
            ratio(was.path.size.toFloat(), b.path.size.toFloat()),
            yes(mark.row != null && row != null && mark.row?.listId == row.list),
            yes(mark.row != null && row != null && mark.row?.position == row.position),
            yes(mark.row != null && row != null && mark.row?.whole == row.whole),
            yes((mark.row == null) == (row == null)),
            closely(was.width, b.width) * closely(was.height, b.height),
            yes(mark.windowsAbove == now.windowsAbove(things[k]).size),
            yes(was.twins == b.twins),
            b.y,
            b.width,
            b.height,
        )
    }

    private fun twins(k: Int) = names[k].text.let { if (it.isEmpty()) 0 else (calls[it] ?: 1) - 1 }

    private fun shape(b: Sight): Any = Triple((b.width * 100).toInt(), (b.height * 100).toInt(), b.path.firstOrNull()?.div(BROTHERS))

    /** The same lines beside both, and a line that stands beside few other things counts more. */
    private fun rarely(b: Sight): Float {
        fun worth(h: Long) = 1f / (common[h] ?: 1)
        val all = (was.near + b.near).distinct()
        return if (all.isEmpty()) 0f else all.filter { it in was.near && it in b.near }.map(::worth).sum() / all.map(::worth).sum()
    }

    /** How many of the words beside it are still on the same side of it. */
    private fun beside(i: Int): Float {
        if (mark.neighbours.isEmpty()) return 0f
        val today = now.neighbours(i, hash)
        return mark.neighbours.count { it in today }.toFloat() / max(mark.neighbours.size, today.size)
    }

    /** The same way up the tree, counted among those of the same kind. */
    private fun steps(b: List<PathStep>): Float =
        if (mark.path.isEmpty()) 0f else mark.path.zip(b).count { (x, y) -> x == y }.toFloat() / max(mark.path.size, b.size)

    private class RowNow(val name: Words, val position: Int, val list: String?, val whole: Boolean)

    private fun rowOf(i: Int): RowNow? {
        val (list, row) = now.rowOf(i) ?: return null
        val it = rowsOf.getOrPut(row) {
            now.rows(list).firstOrNull { it.node == row }
                ?.let { r -> RowNow(Words(Clean.text(r.name).take(LONG)), r.position, now.screen.nodes[list].viewId, true) }
        }
        return it?.let { r -> RowNow(r.name, r.position, r.list, now.isWholeRow(i, row)) }
    }

    private fun same(b: Sight, bit: Int) = yes((was.can xor b.can) and (1 shl bit) == 0)

    /** A cleaned text, taken apart once. */
    private class Words(val text: String) {
        val words: Set<String> = if (text.isEmpty()) emptySet() else text.split(' ').toSet()
        val threes: Set<String> = if (text.isEmpty()) emptySet() else " $text ".windowed(3).toSet()
        val bare: String = digits.replace(text, "#")
        val numbers: List<String> = digits.findAll(text).map { it.value }.toList()
        val meaning: Set<Meaning> = if (text.isEmpty() || text.length > SHORT) emptySet() else Meaning.read(Clean.words(text)).meanings

        /** Latin, Cyrillic, Hebrew, or none at all. */
        val letters: Character.UnicodeScript? = text.firstOrNull(Char::isLetter)?.let { Character.UnicodeScript.of(it.code) }
    }

    companion object {
        /** So many of the numbers are also compared with the other things on the page. */
        private const val RIVALS = 22
        private const val OWN = RIVALS + 21 + 26
        private const val PAGE = 22

        /** So many numbers for each thing. */
        const val WIDE = OWN + RIVALS + PAGE
        private const val MOST = 400
        private const val LONG = 120
        private const val SHORT = 40
        private const val BROTHERS = 64
        private const val SMALL = 0.002f
        private const val CLOSE = 0.05f
        private const val HARDLY = 0.2f
        private val digits = Regex("\\d+")

        private fun yes(b: Boolean) = if (b) 1f else 0f

        private fun id(raw: String?) = raw?.substringAfterLast('/').orEmpty().lowercase().replace('_', ' ').replace('-', ' ')

        private fun meaning(id: String?): Set<Meaning> = id?.let { Meaning.read(Ids.words(it)).meanings }.orEmpty()

        private fun closely(a: Float, b: Float) = 1 - min(1f, abs(a - b) / CLOSE)

        private fun <T> both(a: Set<T>, b: Set<T>): Int = if (a.size <= b.size) a.count { it in b } else b.count { it in a }

        private fun <T> shared(a: Set<T>, b: Set<T>): Float {
            if (a.isEmpty() || b.isEmpty()) return 0f
            val both = both(a, b)
            return both.toFloat() / (a.size + b.size - both)
        }

        private fun <T> kept(a: Set<T>, b: Set<T>): Float = if (a.isEmpty()) 0f else both(a, b).toFloat() / a.size

        /** So much of the shorter one is in the longer one. */
        private fun inside(a: Set<String>, b: Set<String>): Float = if (a.isEmpty() || b.isEmpty()) 0f else both(a, b).toFloat() / min(a.size, b.size)

        private fun ratio(a: Float, b: Float) = (min(a, b) + SMALL) / (max(a, b) + SMALL)

        /** From the thing up: how many levels are of the same kind and at the same place among their brothers. */
        private fun path(a: List<Int>, b: List<Int>): Float =
            if (a.isEmpty()) 0f else a.zip(b).takeWhile { (x, y) -> x == y }.size.toFloat() / max(a.size, b.size)

        private fun alike(a: List<Long>, b: List<Long>): Float = if (a.isNotEmpty() && a == b) 1f else shared(a.toSet(), b.toSet()) * NEARLY

        /** 1 for the same words, 0 when nothing is alike: half by whole words, half by three letters in a row. */
        fun alike(a: String, b: String): Float = alike(Words(a), Words(b))

        private fun alike(a: Words, b: Words): Float = when {
            a.text.isEmpty() || b.text.isEmpty() -> 0f
            a.text == b.text -> 1f
            else -> (shared(a.words, b.words) + shared(a.threes, b.threes)) / 2 * NEARLY
        }

        private const val NEARLY = 0.95f
    }
}
