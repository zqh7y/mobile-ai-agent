package com.zqh7y.showonce.brain

import com.zqh7y.showonce.brain.eye.Sights
import com.zqh7y.showonce.brain.eye.Signs
import com.zqh7y.showonce.model.AfterPress
import com.zqh7y.showonce.model.Direction
import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Neighbour
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.RowMark
import com.zqh7y.showonce.model.Screen

/** Writes down everything needed to find a pressed button again. */
object MarkMaker {
    fun mark(screen: Screen, node: Int, hash: WordHash, signer: String? = null, after: Screen? = null): Mark =
        mark(Look(screen), node, hash, signer, after)

    fun mark(look: Look, node: Int, hash: WordHash, signer: String? = null, after: Screen? = null): Mark {
        val screen = look.screen
        val n = screen.nodes[node]
        val face = look.face(node)
        val window = screen.windows.getOrNull(n.window)
        val row = row(look, node, hash)
        val card = look.card(node)
        val labelWords = hash.words(face.label)
        val mark = Mark(
            packageName = window?.packageName ?: screen.packageName,
            signer = signer,
            windowTitle = hash.line(window?.title ?: screen.title),
            screen = look.print(hash, n.window.takeIf { screen.windows.isNotEmpty() }).let { p ->
                // "Everybody on this app" above the row that was found may be a line of the list itself.
                hash.line(Found.heading(look, node).takeIf { row?.whole != false })?.let { p.copy(texts = p.texts + it) } ?: p
            },
            role = n.role,
            pressable = n.clickable || n.longClickable || n.checkable || n.editable,
            viewId = n.viewId,
            idIsUnique = look.idCount[n.viewId] == 1 || (card != null || row?.name != null && !row.whole) && look.hasOwnId(node),
            // Of a thing with several lines only the first one is kept. The others may be a message from somebody.
            text = face.title.takeIf { face.text != null } ?: face.text,
            description = if (face.title == null) face.description else face.title.takeIf { face.text == null },
            hint = face.hint,
            title = face.title,
            scopes = if (face.title != null && Compare.isVerb(face.title)) Compare.scopesIn(face.text ?: face.description) else emptyList(),
            line = card?.let { nameHash(it.name, hash) },
            lineAway = card?.away ?: 0,
            numberIsName = look.isNumbered(face.textLabel.takeUnless { it.isEmpty } ?: face.descriptionLabel),
            // In the card of Anna "12 comments" may be "15 comments" tomorrow.
            exact = card == null && (row?.name == null || row.whole) && look.isOneOfMany(node),
            tab = look.openTab(hash).takeIf { n.role != Role.TAB },
            folder = look.openFolder(hash).takeIf { node !in look.folders },
            question = look.question(n.window).mapNotNull(hash::line),
            away = row?.name?.let { name -> look.near(node).indexOfFirst { Compare.names(it, name) } }?.coerceAtLeast(0) ?: 0,
            label = face.label.takeUnless { face.hasName || labelWords.isEmpty() },
            labelWords = labelWords,
            // Beside the name in a row stands which of two with the same name it is.
            neighbours = if (row?.whole == true) badges(look, node, row.name, hash) else look.neighbours(node, hash),
            path = look.path(node),
            row = row,
            place = look.place(node),
            sight = Sights(look, hash).of(node).copy(signs = Signs.around(look, node)),
            stood = look.stood(hash),
            after = after?.let { afterPress(Look(it), look, node, hash) },
            rtl = screen.rtl,
            windowsAbove = look.windowsAbove(node).size,
        )
        return finder.withDoubles(look, node, mark, hash).let { if (it.doubles > 0 && it.line == null) it.copy(beside = beside(look, node, hash)) else it }
    }

    private fun badges(look: Look, node: Int, name: String?, hash: WordHash): List<Neighbour> =
        name?.let { Kinds.badges(look, node, it) }.orEmpty().map { Neighbour(if (look.screen.rtl) Direction.LEFT else Direction.RIGHT, hash.words(it)) }

    /** Everything written next to a thing, letter by letter. */
    internal fun beside(look: Look, node: Int, hash: WordHash): Long = hash.of(look.near(node).take(BESIDE).joinToString("\n") { Clean.text(it) })

    private const val BESIDE = 4
    private const val MOST_LINES = 12

    private val finder = Finder()

    /** Names are compared without their counter: "Family (3)". */
    fun nameHash(name: String, hash: WordHash): Long = hash.of("=" + Numbers.withoutCounter(Clean.text(name)))

    /** The same for something that is chosen. "Visa •••• 1234" ends with no counter. */
    internal fun choiceHash(name: String, hash: WordHash): Long = hash.of("=" + name)

    private fun row(look: Look, node: Int, hash: WordHash): RowMark? {
        val (list, row) = look.rowOf(node) ?: return null
        val rows = look.rows(list)
        val me = rows.firstOrNull { it.node == row } ?: return null
        return RowMark(
            name = me.name,
            position = me.position,
            count = look.screen.nodes[list].rows ?: rows.count { it.real },
            listId = look.screen.nodes[list].viewId,
            whole = look.isWholeRow(node, row) && !(look.screen.nodes[row].clickable && look.screen.nodes[node].box != look.screen.nodes[row].box),
            lead = me.lead?.let { nameHash(it, hash) },
            exact = rows.any { it !== me && Compare.names(it.name, me.name) },
            // "Light" below "Kitchen" and "Light" below "Bedroom" are told apart by their headlines.
            isTwin = me.name != null && rows.any { it !== me && Clean.text(it.name) == Clean.text(me.name) && isSameSection(look, list, it.node, row) },
            headline = hash.line(look.headline(list, row) ?: look.shelf(list)),
            whose = Kinds.ofRow(look, node),
            address = Kinds.addressOf(look, node)?.let(hash::exactly),
        )
    }

    /**
     * The row was only read aloud, so nobody knew where the name ends. The page behind it says so.
     * @param isBeside the list is still there, and only the chat beside it can be another one
     * @return the mark with the name. Null when there is nothing to add
     */
    fun named(mark: Mark, look: Look, node: Int, after: Look, isBeside: Boolean = false): Mark? {
        val old = mark.row?.takeIf { it.whole } ?: return null
        val (list, row) = look.rowOf(node) ?: return null
        val rows = look.rows(list)
        val me = rows.firstOrNull { it.node == row } ?: return null
        val name = CalledToday.openedBy(me, after)?.takeIf { it != old.name && !(isBeside && Persons.isOpen(look, it)) } ?: return null
        val others = rows.filter { it !== me }.mapNotNull { CalledToday.nameOf(it, name) }
        return mark.copy(
            row = old.copy(
                name = name,
                exact = others.any { Compare.names(it, name) },
                isTwin = others.any { Clean.text(it) == Clean.text(name) },
            ),
        )
    }

    private fun isSameSection(look: Look, list: Int, a: Int, b: Int): Boolean {
        val x = look.section(list, a) ?: return true
        val y = look.section(list, b) ?: return true
        return Clean.text(x) == Clean.text(y)
    }

    /** What the same button says after the press. Null when it is gone or nothing about it changed. */
    private fun afterPress(after: Look, before: Look, node: Int, hash: WordHash): AfterPress? {
        val old = before.screen.nodes[node]
        val same = after.screen.nodes.indices.filter { after.visible(it) && after.screen.nodes[it].role == old.role }
        val byId = same.filter { old.viewId != null && after.screen.nodes[it].viewId == old.viewId && after.idCount[old.viewId] == 1 }
        val byBox = same.filter { after.screen.nodes[it].viewId == old.viewId && after.screen.nodes[it].box == old.box }
        // Without an id: the button got wider or smaller with its new words, but stands at the same spot of the tree.
        val byPath by lazy {
            before.path(node).let { p ->
                same.filter {
                    after.screen.nodes[it].viewId == null && after.screen.nodes[it].box.top == old.box.top &&
                        after.path(it) == p
                }
            }
        }
        val twin = byId.singleOrNull() ?: byBox.singleOrNull() ?: byPath.singleOrNull().takeIf { old.viewId == null } ?: return null
        // Whatever is done leaves the list, and the next one moves up to its place. That one says nothing about this press.
        if (nameOfRow(before, node) != nameOfRow(after, twin) && !isSpokenAlike(before, node, after, twin) ||
            isNeighbour(before, node, after, twin)
        ) {
            return null
        }
        val was = before.face(node)
        val now = after.face(twin)
        val stateBefore = before.stateHolder(node)?.let { before.screen.nodes[it].checked }
        val stateAfter = after.stateHolder(twin)?.let { after.screen.nodes[it].checked }
        val state = after.screen.nodes[twin].state.takeIf { it != old.state }
        val chosen = after.screen.nodes[twin].selected.takeIf { it != old.selected }
        val textBefore = was.title ?: was.text
        val textAfter = now.title ?: now.text
        val descriptionAfter = now.description.takeIf { now.title == null }
        val signsBefore = before.signs(node, hash)
        val signsAfter = after.signs(twin, hash)
        val isSame = textBefore == textAfter && was.description == now.description && stateBefore == stateAfter && old.state == after.screen.nodes[twin].state
        if (isSame && chosen == null && signsBefore == signsAfter) return null
        // "On air" at the bottom of the page. A mark on the row alone may be the one from yesterday.
        val isMark = stateAfter == null && (chosen != null || (signsAfter - signsBefore).isNotEmpty())
        val lines = if (isMark) before.print(hash).texts to after.print(hash).texts else emptySet<Long>() to emptySet()
        return AfterPress(
            textAfter, descriptionAfter, state, stateAfter, chosen,
            came = signsAfter - signsBefore,
            went = signsBefore - signsAfter,
            cameElsewhere = (lines.second - lines.first).take(MOST_LINES).toSet(),
            wentElsewhere = (lines.first - lines.second).take(MOST_LINES).toSet(),
        )
    }

    /** "Desk lamp, Off" became "Desk lamp, On": a row that is read aloud as a whole. */
    private fun isSpokenAlike(before: Look, node: Int, after: Look, twin: Int): Boolean =
        isSpokenAlike(before.face(node).takeIf { it.text == null }?.description, after.face(twin).takeIf { it.text == null }?.description)

    /** The same name and then something short that may be how it is. */
    internal fun isSpokenAlike(a: String?, b: String?): Boolean {
        val x = Clean.text(a).split(", ")
        val y = Clean.text(b).split(", ")
        return x.size > 1 && x.size == y.size && x.dropLast(1) == y.dropLast(1) &&
            listOf(x.last(), y.last()).all { s -> Clean.words(s).size <= 2 && s.none(Char::isDigit) }
    }

    /** A box with its own name, "to-do: Milk". What stands in its place now stood somewhere else before, under the same name. */
    private fun isNeighbour(before: Look, node: Int, after: Look, twin: Int): Boolean {
        if (before.stateHolder(node) != node) return false
        val name = after.face(twin).name ?: return false
        val role = before.screen.nodes[node].role
        return name != before.face(node).name &&
            before.screen.nodes.indices.any { it != node && before.screen.nodes[it].role == role && before.face(it).name == name }
    }

    private fun nameOfRow(look: Look, i: Int): String? = look.rowOf(i)?.second?.let(look::rowName)?.let {
        Clean.text(look.screen.nodes[it].text ?: look.screen.nodes[it].description)
    }
}
