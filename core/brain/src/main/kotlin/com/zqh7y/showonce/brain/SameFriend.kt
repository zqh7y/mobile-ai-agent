package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Mark
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.RowMark

/**
 * "Anna" stands below "Best friends" and once more below "Recent". That is one person only if both rows get the mark when one of them is
 * pressed. Two people with the same name never do.
 */
internal object SameFriend {
    /** The show pressed one of several rows with this name, and all of them got the mark. Then they are no twins, and no doubles. */
    fun shown(mark: Mark, before: Look, node: Int, after: Look): Mark {
        val row = mark.row?.takeIf { it.isTwin } ?: return mark
        val (list, mine) = before.rowOf(node) ?: return mark
        val name = Clean.text(row.name)
        val was = before.rows(list).filter { Clean.text(it.name) == name }
        if (was.size < 2 || !stand(before, list, was) || mine !in was.map { it.node } || was.any { before.isMarked(it.node) }) return mark
        val now = marks(after, name)
        if (now.size != was.size || !now.all { it }) return mark
        return mark.copy(row = row.copy(isTwin = false, exact = true), doubles = 0, doublesFit = 0f)
    }

    /** May these rows of today be one friend? Each of them below a headline of its own, all without a mark, and nothing more is known than in the show. */
    fun isTwice(look: Look, mark: Mark, rows: List<Row>, hash: WordHash): Boolean {
        val row = mark.row ?: return false
        if (row.isTwin || !row.exact) return false
        // Only a mark can prove it afterwards. A press that opens something can't be taken back.
        val isTicked = mark.after?.checked == true || mark.after?.selected == true ||
            rows.all { r -> (sequenceOf(r.node) + look.screen.below(r.node)).any { look.screen.nodes[it].checkable } }
        if (!isTicked) return false
        val list = look.rowOf(rows[0].node)?.first ?: return false
        // The "Light" below "Kitchen" is another one than the "Light" below "Bedroom". There the headline tells which one it is.
        if (row.headline != null && rows.count { hash.line(look.headline(list, it.node)) == row.headline } == 1) return false
        return rows.all { look.rowOf(it.node)?.first == list } && stand(look, list, rows) && rows.none { look.isMarked(it.node) }
    }

    /** The name of the one who stands there twice, when this row is pressed now. */
    fun pressed(look: Look, mark: Mark?, node: Int, hash: WordHash): String? {
        val name = mark?.row?.name ?: return null
        val list = look.rowOf(node)?.first ?: return null
        val rows = look.rows(list).filter { !it.ad && Clean.text(it.name) == Clean.text(name) }
        return name.takeIf { rows.size > 1 && isTwice(look, mark, rows, hash) }
    }

    /** One more was pressed: did all rows with this name get the mark? Null when there is only one in view. */
    fun isProven(look: Look, name: String): Boolean? = marks(look, Clean.text(name)).takeIf { it.size > 1 }?.all { it }

    /** Two of them in one part of the list are two people. */
    private fun stand(look: Look, list: Int, rows: List<Row>): Boolean =
        rows.map { partOf(look, list, it.node) }.let { all -> all.any { it != null } && all.distinct().size == all.size }

    /** The line above this row that belongs to all rows below it. In many lists it is no row, but only a text in between. */
    fun partOf(look: Look, list: Int, row: Int): String? = look.headline(list, row) ?: look.screen.let { s ->
        s.children(list).takeWhile {
            it != row
        }.lastOrNull { look.visible(it) && s.nodes[it].role == Role.TEXT && !s.nodes[it].clickable }?.let { s.nodes[it].text }
    }

    private fun marks(look: Look, name: String): List<Boolean> = look.screen.nodes.indices.filter { look.screen.nodes[it].role.holdsRows && look.visible(it) }
        .flatMap(look::rows).filter { !it.ad && Clean.text(it.name) == name }.map { look.isMarked(it.node) }

    private fun Look.isMarked(row: Int): Boolean = (sequenceOf(row) + screen.below(row)).any { screen.nodes[it].checked || screen.nodes[it].selected }
}
