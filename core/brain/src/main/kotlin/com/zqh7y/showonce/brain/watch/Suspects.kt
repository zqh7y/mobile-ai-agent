package com.zqh7y.showonce.brain.watch

import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.model.Role

/**
 * Finds out what a press can have been that the app didn't tell about.
 *
 * Android only passes on "this was pressed" when the button is still there after the press. A "Send" that makes room
 * for a microphone, or a dialog that closes at once, is never told. So in an app that usually tells its presses, the
 * button was one of those that are gone.
 */
internal object Suspects {
    /** Things that could be pressed before and are gone now. Things inside a list that was scrolled don't count. */
    fun gone(before: Look, now: Look, scrolled: Boolean): List<Int> {
        val left = HashMap<Any, Int>()
        for (i in pressables(now)) left.merge(key(now, i), 1, Int::plus)
        return pressables(before).filter { i ->
            val k = key(before, i)
            val n = left[k] ?: 0
            if (n > 0) left[k] = n - 1
            n == 0 && !(scrolled && before.screen.upwards(i).drop(1).any { before.screen.nodes[it].scrollable })
        }
    }

    /** Things that are still at the same place, but look different: a switch that moved, a tab that is chosen now. */
    fun changed(before: Look, now: Look): List<Int> {
        val there = pressables(now).groupBy { now.screen.nodes[it].box }
        return pressables(before).filter { i ->
            val a = before.screen.nodes[i]
            there[a.box].orEmpty().any { j ->
                val b = now.screen.nodes[j]
                val x = before.stateHolder(i)?.let { before.screen.nodes[it] } ?: a
                val y = now.stateHolder(j)?.let { now.screen.nodes[it] } ?: b
                a.viewId == b.viewId && a.role == b.role &&
                    (x.checked != y.checked || !x.selected && y.selected || x.state != y.state || before.face(i).name != now.face(j).name)
            }
        }
    }

    /** Everything a finger could have pressed, without the things a press only gets to by accident. */
    private fun pressables(l: Look): List<Int> = l.screen.nodes.indices.filter { i ->
        val n = l.screen.nodes[i]
        n.clickable && n.enabled && !n.editable && n.role != Role.LIST && l.visible(i) && l.pressable(i) == i
    }

    private fun key(l: Look, i: Int): Any {
        val name = l.face(i).name
        val id = l.screen.nodes[i].viewId
        return if (name == null && id == null) l.screen.nodes[i].box else id to name
    }
}
