package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind

/** A slider isn't pressed somewhere: the place decides what comes out. Its place in the slider is learned, because the slider may move. */
internal object Sliders {
    fun within(box: Box, x: Int, y: Int): Pair<Float, Float>? =
        if (box.isEmpty || !box.contains(x, y)) null else (x - box.left).toFloat() / box.width to (y - box.top).toFloat() / box.height

    fun place(step: Step, n: Node, screen: Screen): Pair<Float, Float>? {
        if (step.kind != StepKind.PRESS || n.role != Role.SLIDER) return null
        val x = step.values.x
        val y = step.values.y
        return if (x != null && y != null) x to y else byShare(step, n, screen)
    }

    /** Nobody saw where the finger was, but the slider said "67%" afterwards. Its line begins and ends a little inside. */
    private fun byShare(step: Step, n: Node, screen: Screen): Pair<Float, Float>? {
        val said = step.mark?.after?.state?.let(share::matchEntire) ?: return null
        val part = said.groupValues[1].toInt().takeIf { it <= FULL } ?: return null
        if (n.box.width < n.box.height) return null
        val edge = minOf(screen.width * EDGE / n.box.width, MOST_EDGE)
        val x = edge + part.toFloat() / FULL * (1 - 2 * edge)
        return (if (screen.rtl) 1 - x else x) to MIDDLE
    }

    /** It stands where he put it already. Pressed there once more nothing would move, and nobody could tell if the press arrived. */
    fun isThere(step: Step, n: Node): Boolean {
        val after = step.mark?.after ?: return false
        if (step.once || step.kind != StepKind.PRESS || n.role != Role.SLIDER) return false
        val wanted = listOf(after.state to n.state, after.description to n.description, after.text to n.text).filter { it.first != null }
        return wanted.isNotEmpty() && wanted.all { (then, now) -> then == now }
    }

    private const val FULL = 100
    private const val EDGE = 0.04f
    private const val MOST_EDGE = 0.2f
    private const val MIDDLE = 0.5f
    private val share = Regex("(\\d{1,3}) ?%")
}
