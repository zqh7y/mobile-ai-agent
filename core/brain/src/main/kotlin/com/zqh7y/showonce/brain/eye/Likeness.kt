package com.zqh7y.showonce.brain.eye

import com.zqh7y.showonce.brain.Clean
import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Node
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
internal class Likeness(private val mark: Mark, private val was: Sight, private val now: Look, hash: WordHash) {
    private val sights = Sights(now, hash)

    /** Everything that could be it. */
    val things: List<Int> = sights.things.take(MOST)
    private val wasName = Clean.text(mark.title ?: mark.text ?: mark.description ?: mark.hint ?: mark.label).take(120)
    private val wasId = id(mark.viewId)
    private val page = now.print(hash)
    private val window = now.screen.title?.let(hash::line)

    /** One row of [WIDE] numbers for each of [things]. */
    fun rows(): List<FloatArray> {
        val own = things.map(::compare)
        return own.mapIndexed { k, f ->
            val out = f.copyOf(WIDE)
            // How much better is it than the best of the others? That it fits well is worth little when its neighbour fits as well.
            for (j in 0 until RIVALS) {
                var best = 0f
                own.forEachIndexed { o, g -> if (o != k) best = max(best, g[j]) }
                out[OWN + j] = f[j] - best
            }
            listOf(
                ln(1f + own.size) / 5,
                ln(1f + was.things) / 5,
                shared(mark.screen.texts, page.texts),
                shared(mark.screen.ids, page.ids),
                yes(mark.windowTitle != null && mark.windowTitle == window),
                min(was.twins, 5) / 5f,
                yes(wasName.isEmpty()),
                yes(wasId.isEmpty()),
            ).forEachIndexed { j, x -> out[OWN + RIVALS + j] = x }
            out
        }
    }

    /** Both are called something, and it isn't the same. However alike they look, that is another button. */
    fun hasOtherName(i: Int): Boolean {
        val name = Sights.name(now.face(i))
        return name.isNotEmpty() && wasName.isNotEmpty() && alike(wasName, name) < HARDLY && !isOnlyNumber(name)
    }

    private fun isOnlyNumber(name: String) = name.none(Char::isLetter) && wasName.none(Char::isLetter) && !mark.exact && !mark.numberIsName

    private fun compare(i: Int): FloatArray {
        val n = now.screen.nodes[i]
        val b = sights.of(i)
        val name = Sights.name(now.face(i))
        val id = id(n.viewId)
        val numbers = listOf(
            alike(wasName, name),
            alike(was.words, b.words),
            alike(wasId, id),
            yes(wasId.isNotEmpty() && wasId == id),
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
        )
        check(numbers.size == RIVALS)
        return (numbers + more(n, b, name, id)).toFloatArray().also { check(it.size == OWN) }
    }

    private fun more(n: Node, b: Sight, name: String, id: String): List<Float> = listOf(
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
        yes(name.isEmpty()),
        yes(id.isEmpty()),
        yes(wasName.isNotEmpty() && digits.replace(wasName, "#") == digits.replace(name, "#")),
        yes(wasName.isNotEmpty() && wasName == name),
        ratio(wasName.length + 1f, name.length + 1f),
        yes(n.role == Role.TAB),
        yes(n.enabled),
        // Both have a name, and it isn't the same one: usually that is something else.
        yes(wasName.isNotEmpty() && name.isNotEmpty() && alike(wasName, name) < HARDLY),
    )

    private fun same(b: Sight, bit: Int) = yes((was.can xor b.can) and (1 shl bit) == 0)

    companion object {
        /** So many of the numbers are also compared with the other things on the page. */
        private const val RIVALS = 16
        private const val OWN = 37
        private const val PAGE = 8

        /** So many numbers for each thing. */
        const val WIDE = OWN + RIVALS + PAGE
        private const val MOST = 150
        private const val SMALL = 0.002f
        private const val HARDLY = 0.2f
        private val digits = Regex("\\d+")

        private fun yes(b: Boolean) = if (b) 1f else 0f

        private fun id(raw: String?) = raw?.substringAfterLast('/').orEmpty().lowercase().replace('_', ' ').replace('-', ' ')

        private fun <T> shared(a: Set<T>, b: Set<T>): Float {
            if (a.isEmpty() || b.isEmpty()) return 0f
            val both = a.count { it in b }
            return both.toFloat() / (a.size + b.size - both)
        }

        private fun ratio(a: Float, b: Float) = (min(a, b) + SMALL) / (max(a, b) + SMALL)

        /** From the thing up: how many levels are of the same kind and at the same place among their brothers. */
        private fun path(a: List<Int>, b: List<Int>): Float =
            if (a.isEmpty()) 0f else a.zip(b).takeWhile { (x, y) -> x == y }.size.toFloat() / max(a.size, b.size)

        private fun alike(a: List<Long>, b: List<Long>): Float = if (a.isNotEmpty() && a == b) 1f else shared(a.toSet(), b.toSet()) * NEARLY

        /** 1 for the same words, 0 when nothing is alike: half by whole words, half by three letters in a row. */
        fun alike(a: String, b: String): Float {
            if (a.isEmpty() || b.isEmpty()) return 0f
            if (a == b) return 1f
            return (shared(a.split(' ').toSet(), b.split(' ').toSet()) + shared(threes(a), threes(b))) / 2 * NEARLY
        }

        private const val NEARLY = 0.95f

        private fun threes(t: String): Set<String> = " $t ".windowed(3).toSet()
    }
}
