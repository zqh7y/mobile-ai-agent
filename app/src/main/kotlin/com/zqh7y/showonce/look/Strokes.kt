package com.zqh7y.showonce.look

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** How many tokens are [left], as a bar that gets shorter. */
@Composable
fun Strokes(left: Int, of: Int, modifier: Modifier = Modifier) {
    val ink = Look.ink
    Spacer(
        modifier.widthIn(max = 420.dp).fillMaxWidth().height(14.dp).drawBehind {
            val round = CornerRadius(size.height / 2)
            drawRoundRect(Color(ink.pale), cornerRadius = round)
            val wide = size.width * (left.toFloat() / of.coerceAtLeast(1)).coerceIn(0f, 1f)
            if (wide > 0f) {
                val bar = Size(wide.coerceAtLeast(size.height), size.height)
                drawRoundRect(Color(ink.ink), Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - bar.width else 0f, 0f), bar, round)
            }
        },
    )
}
