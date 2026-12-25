package com.zqh7y.showonce.bench

import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.TouchKind
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.util.zip.GZIPInputStream
import kotlin.random.Random

/**
 * Pages of real apps, written down on a virtual phone by `CollectTest`: `bench/pages/<package>.jsonl.gz`, one page per line. Every
 * button of every page is shown once, and then the page changes in ways that need no guessing about what is right.
 */
object Real {
    private val json = Json { ignoreUnknownKeys = true }
    private val hash = WordHash("bench")
    private val context = ShowContext(ownPackage = "com.zqh7y.showonce", launchers = setOf("com.home"), today = LocalDate.of(2026, 12, 25))

    val pages: Map<String, List<Screen>> by lazy {
        File("bench/pages").listFiles { f -> f.name.endsWith(".jsonl.gz") }.orEmpty().sorted().associate { f ->
            val lines = GZIPInputStream(f.inputStream()).bufferedReader().readLines()
            f.name.removeSuffix(".jsonl.gz") to lines.filter { it.isNotBlank() }.map { json.decodeFromString<Screen>(it) }.filter { !it.hidden && !it.cut }
        }
    }

    /** Where every old node is now, or -1. */
    private class Changed(val screen: Screen, val now: IntArray)

    private class Change(val name: String, val apply: (Screen, Int) -> Changed?)

    /**
     * The pages nobody tunes on: 30 of 100, split once by page and never by case. A page keeps its half when others are added,
     * because only its own name decides.
     */
    fun isHoldout(page: String): Boolean = Random(page.hashCode() * 31 + SPLIT).nextInt(100) < 30

    fun cases(only: (String) -> Boolean = { true }): List<Case> = pages.flatMap { (app, all) ->
        all.flatMapIndexed { n, page ->
            if (!only("$app $n")) return@flatMapIndexed emptyList()
            buttons(page).flatMap { b ->
                val step = step(page, b)
                if (step == null) emptyList() else changed(app, n, page, b, step) + elsewhere(app, all, n, b, step)
            }
        }
    }

    private fun buttons(s: Screen): List<Int> = s.nodes.indices.filter { i ->
        val n = s.nodes[i]
        n.clickable && n.visible && n.enabled && !n.editable && onScreen(s, n.box) && !covered(s, i)
    }

    /** Something else would get the finger. */
    private fun covered(s: Screen, i: Int): Boolean {
        val b = s.nodes[i].box
        return (i + 1 until s.nodes.size).any { j ->
            val n = s.nodes[j]
            n.visible && n.clickable && n.box.contains(b.centerX, b.centerY) && !s.isAbove(i, j)
        }
    }

    private fun onScreen(s: Screen, b: Box) = b.width > 8 && b.height > 8 && b.centerX in 0 until s.width && b.centerY in 0 until s.height

    private fun step(s: Screen, i: Int): Step? {
        val box = s.nodes[i].box
        val trace = listOf(RawScreen(0, s), RawTouch(1_000, TouchKind.TAP, box.centerX, box.centerY), RawScreen(1_600, s))
        return StepMaker.makeSteps(trace, context, hash).lastOrNull { it.kind != StepKind.OPEN_APP }
    }

    private fun changed(app: String, n: Int, page: Screen, b: Int, step: Step): List<Case> = changes.mapNotNull { c ->
        val to = c.apply(page, b) ?: return@mapNotNull null
        val at = to.now[b]
        val truth = if (at < 0 || !onScreen(to.screen, to.screen.nodes[at].box)) Truth.DontPress else Truth.Press(same(to.screen, at))
        Case(c.name, "$app $n", page, b, null, to.screen, truth, step.kind, step.values, step)
    }

    /** The button, and whatever lies on it without being a button itself. */
    private fun same(s: Screen, i: Int): Set<Int> = (
        sequenceOf(i) + s.below(i).filter { j ->
            s.upwards(j).takeWhile { it != i }.none { s.nodes[it].clickable }
        }
        ).toSet()

    /** On the other pages of this app, unless the same button may be there, too. */
    private fun elsewhere(app: String, all: List<Screen>, n: Int, b: Int, step: Step): List<Case> {
        val page = all[n]
        val mine = page.nodes[b]
        val words = words(page, b)
        return all.withIndex().filter { (m, _) -> m != n && (m * 7 + b) % OTHERS == 0 }.mapNotNull { (m, other) ->
            val perhaps = other.nodes.indices.any { j ->
                val o = other.nodes[j]
                o.visible && (o.viewId != null && o.viewId == mine.viewId || words.isNotEmpty() && words(other, j).any { it in words })
            }
            if (perhaps) null else Case("on another page", "$app $n > $m", page, b, null, other, Truth.DontPress, step.kind, step.values, step)
        }
    }

    private fun words(s: Screen, i: Int): Set<String> =
        (sequenceOf(i) + s.below(i)).flatMap {
            sequenceOf(s.nodes[it].text, s.nodes[it].description)
        }.filterNotNull().map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()

    // ---- What changes ---------------------------------------------------------------------------------------------------

    private fun keep(s: Screen, how: (Int, Node) -> Node) = Changed(s.copy(nodes = s.nodes.mapIndexed(how)), IntArray(s.nodes.size) { it })

    private fun without(s: Screen, gone: Set<Int>): Changed {
        val now = IntArray(s.nodes.size) { -1 }
        val nodes = ArrayList<Node>()
        s.nodes.forEachIndexed { i, n ->
            if (s.upwards(i).any { it in gone }) return@forEachIndexed
            now[i] = nodes.size
            nodes += n.copy(parent = if (n.parent < 0) -1 else now[n.parent])
        }
        return Changed(s.copy(nodes = nodes), now)
    }

    /** The list around this button and its rows from top to bottom. */
    private fun rows(s: Screen, b: Int): Pair<Int, List<Int>>? {
        val list = s.upwards(b).drop(1).firstOrNull { s.nodes[it].role.holdsRows } ?: return null
        return list to
            s.children(list).filter { s.nodes[it].visible && !s.nodes[it].box.isEmpty }.sortedBy { s.nodes[it].box.top }.takeIf { it.size >= 2 }.orEmpty()
    }

    private val changes = listOf(
        Change("nothing") { s, _ -> keep(s) { _, n -> n } },
        Change("no ids") { s, _ -> keep(s) { _, n -> n.copy(viewId = null) } },
        Change("bigger letters") { s, _ ->
            val shown = keep(s) { _, n -> n.copy(box = n.box.copy(top = n.box.top * 13 / 10, bottom = n.box.bottom * 13 / 10)) }
            shown
        },
        Change("the button is gone") { s, b ->
            val mine = s.nodes[b]
            val words = words(s, b)
            val twin = s.nodes.indices.any { j -> j != b && !s.isAbove(b, j) && !s.isAbove(j, b) && s.nodes[j].viewId == mine.viewId && words(s, j) == words }
            if (twin) null else without(s, setOf(b))
        },
        Change("its row is gone") { s, b ->
            val (_, rows) = rows(s, b) ?: return@Change null
            val mine = rows.firstOrNull { it == b || s.isAbove(it, b) } ?: return@Change null
            // Two rows that say the same are the same for everybody.
            if (rows.any { it != mine && words(s, it) == words(s, mine) } || words(s, mine).isEmpty()) null else without(s, setOf(mine))
        },
        Change("the first row is gone") { s, b ->
            val (_, rows) = rows(s, b) ?: return@Change null
            val first = rows.firstOrNull() ?: return@Change null
            if (first == b || s.isAbove(first, b)) return@Change null
            val up = s.nodes[first].box.height
            val all = rows.drop(1).flatMap { r -> listOf(r) + s.below(r) }.toSet()
            val moved = s.copy(nodes = s.nodes.mapIndexed { i, n -> if (i in all) n.copy(box = n.box.moved(0, -up)) else n })
            without(moved, setOf(first))
        },
        Change("the rows in another order") { s, b ->
            val (_, rows) = rows(s, b) ?: return@Change null
            if (rows.size < 2) return@Change null
            // They change places, each keeps its height only when all are equally high.
            val height = s.nodes[rows[0]].box.height
            if (rows.any { s.nodes[it].box.height != height }) return@Change null
            val move = HashMap<Int, Int>()
            rows.forEachIndexed { k, r ->
                val dy = s.nodes[rows[rows.size - 1 - k]].box.top - s.nodes[r].box.top
                move[r] = dy
                s.below(r).forEach { move[it] = dy }
            }
            keep(s) { i, n -> move[i]?.let { n.copy(box = n.box.moved(0, it), row = null) } ?: n }
        },
        Change("everything further down") { s, _ ->
            keep(s) { i, n -> if (n.role == Role.GROUP && s.children(i).size > 3) n else n.copy(box = n.box.moved(0, s.height / 12)) }
        },
    )

    /** Every so many of the other pages is tried. */
    private const val OTHERS = 5
    private const val SPLIT = 7
}
