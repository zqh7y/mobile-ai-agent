package com.zqh7y.showonce.gym.kit.compose

import android.graphics.Rect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.UnplacedAwareModifierNode
import androidx.compose.ui.platform.InspectorInfo
import kotlin.math.roundToInt

/** Remembers where everything was drawn. The secret ids stay in this map, they never go into the semantics. */
internal class Seen {
    private val places = mutableMapOf<String, LayoutCoordinates>()

    fun put(id: String, place: LayoutCoordinates) {
        places[id] = place
    }

    /** Only the place that was drawn last counts, two things can swap their places. */
    fun remove(id: String, place: LayoutCoordinates?) {
        if (places[id] === place) places -= id
    }

    /** The parts that are not cut off, in screen pixels. */
    fun boxes(): Map<String, Rect> = places.filterValues { it.isAttached }.mapValues { (_, place) ->
        val box = place.boundsInWindow()
        // A dialog is a window of its own and has its own corner.
        val corner = place.localToScreen(Offset.Zero) - place.localToWindow(Offset.Zero)
        Rect(
            (box.left + corner.x).roundToInt(),
            (box.top + corner.y).roundToInt(),
            (box.right + corner.x).roundToInt(),
            (box.bottom + corner.y).roundToInt(),
        )
    }
}

/** Tells the gym, and nobody else, where this is. */
internal fun Modifier.located(id: String, seen: Seen): Modifier = this then Located(id, seen)

private data class Located(private val id: String, private val seen: Seen) : ModifierNodeElement<LocatedNode>() {
    override fun create() = LocatedNode(id, seen)

    override fun update(node: LocatedNode) = node.rename(id)

    /** Without the id. Tools that look at the page don't need to know it. */
    override fun InspectorInfo.inspectableProperties() {
        name = "located"
    }
}

/**
 * Compose keeps pages and rows that were swiped away for a while. They still have their last place, but nobody can see
 * them. So it isn't enough to forget what is gone for good.
 */
private class LocatedNode(private var id: String, private val seen: Seen) :
    Modifier.Node(),
    GlobalPositionAwareModifierNode,
    UnplacedAwareModifierNode {
    private var place: LayoutCoordinates? = null

    /** A row that was swiped away is used again for another one. */
    fun rename(new: String) {
        if (new == id) return
        val here = place
        forget()
        id = new
        if (here != null) onGloballyPositioned(here)
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        place = coordinates
        seen.put(id, coordinates)
    }

    override fun onUnplaced() = forget()

    override fun onDetach() = forget()

    private fun forget() {
        seen.remove(id, place)
        place = null
    }
}
