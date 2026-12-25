package com.zqh7y.showonce.look

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.pen.Tally

/** Tokens as people count with a pen: four strokes and one across. [left] of them are still there. */
@Composable
fun Strokes(left: Int, of: Int, modifier: Modifier = Modifier) {
    val ink = Look.ink
    val wide = Tally.width(of) + 2 * AIR
    val high = Tally.height(of) + 2 * AIR
    Spacer(
        modifier.widthIn(max = 420.dp).fillMaxWidth().aspectRatio(wide / high).drawWithCache {
            val k = size.width / wide
            val at = Offset(AIR * k, AIR * k)
            val marks = (0 until of).map { Tally.mark(it).path(k, at) }
            onDrawBehind {
                marks.forEachIndexed { i, m -> drawPath(m, Color(if (i < left) ink.ink else ink.pale), style = pen(3.dp)) }
            }
        },
    )
}

/** Strokes are a little longer than their place. */
private const val AIR = 0.12f
