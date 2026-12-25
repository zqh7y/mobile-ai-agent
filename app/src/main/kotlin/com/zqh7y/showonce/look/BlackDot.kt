package com.zqh7y.showonce.look

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * The black dot. It starts a new show. While something is written next to it it shows an arrow and sends that instead
 * ([sends]). Red only while the app really watches ([watches]).
 */
@Composable
fun BlackDot(label: String, sends: Boolean, modifier: Modifier = Modifier, watches: Boolean = false, press: () -> Unit) {
    val ink = Look.ink
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val focused by touch.collectIsFocusedAsState()
    Spacer(
        modifier.size(56.dp).semantics { contentDescription = label }.clickable(touch, null, role = Role.Button, onClick = press).drawBehind {
            val r = size.minDimension / 2
            drawCircle(Color(if (watches) ink.watches else ink.ink), if (pressed) r * 0.86f else r)
            if (focused) drawCircle(Color(ink.page), r * 0.82f, style = pen(2.dp))
            if (sends) {
                val c = center
                val arrow = Path().apply {
                    moveTo(c.x, c.y + r * 0.42f)
                    lineTo(c.x, c.y - r * 0.42f)
                    moveTo(c.x - r * 0.34f, c.y - r * 0.08f)
                    lineTo(c.x, c.y - r * 0.42f)
                    lineTo(c.x + r * 0.34f, c.y - r * 0.08f)
                }
                drawPath(arrow, Color(ink.page), style = pen(3.dp))
            }
        },
    )
}

/** Where the finger is expected next: a yellow ring with a black edge, readable on every background. */
internal fun DrawScope.ring(at: Offset, radius: Float, works: Color, edge: Color) {
    drawCircle(edge, radius, at, style = pen(8.dp))
    drawCircle(works, radius, at, style = pen(5.dp))
}
