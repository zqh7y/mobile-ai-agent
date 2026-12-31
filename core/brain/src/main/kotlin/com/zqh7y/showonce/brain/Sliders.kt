package com.zqh7y.showonce.brain

import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind

/** A slider isn't pressed somewhere: the place decides what comes out. Its place in the slider is learned, because the slider may move. */
internal object Sliders {
    fun within(box: Box, x: Int, y: Int): Pair<Float, Float>? =
        if (box.isEmpty || !box.contains(x, y)) null else (x - box.left).toFloat() / box.width to (y - box.top).toFloat() / box.height

    fun place(step: Step, n: Node): Pair<Float, Float>? {
        if (step.kind != StepKind.PRESS || n.role != Role.SLIDER) return null
        return (step.values.x ?: return null) to (step.values.y ?: return null)
    }

    /** It stands where he put it already. Pressed there once more nothing would move, and nobody could tell if the press arrived. */
    fun isThere(step: Step, n: Node): Boolean {
        val after = step.mark?.after ?: return false
        if (step.once || place(step, n) == null) return false
        val wanted = listOf(after.state to n.state, after.description to n.description, after.text to n.text).filter { it.first != null }
        return wanted.isNotEmpty() && wanted.all { (then, now) -> then == now }
    }
}
