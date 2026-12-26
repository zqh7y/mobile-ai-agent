package com.zqh7y.showonce.look

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * The steps of a task as small pictures, to pick one.
 * @param open the one that is picked, counted from 0. @param state what is said about it, for people who can't see it.
 * @param press null when a step can't be picked.
 */
@Composable
fun Tiles(tiles: List<Tile>, modifier: Modifier = Modifier, open: Int? = null, state: (Int) -> String? = { null }, press: (Int) -> (() -> Unit)?) {
    FlowRow(
        modifier.padding(Look.sides),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        tiles.forEachIndexed { i, t -> TileView(t, open == i, state(i), press(i)) }
    }
}

@Composable
private fun TileView(t: Tile, open: Boolean, state: String?, press: (() -> Unit)?) {
    val ink = Look.ink
    val touch = remember { MutableInteractionSource() }
    val can = if (press == null) Modifier else Modifier.clickable(touch, null, role = Role.Button, onClick = press)
    val shape = RoundedCornerShape(19.dp)
    Column(
        Modifier.width(80.dp).semantics(mergeDescendants = true) {
            contentDescription = t.says
            if (state != null) stateDescription = state
        }.then(can),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.padding(top = 6.dp)) {
            Box(Modifier.pressed(touch, if (open) ink.mine else ink.paper, shape).size(58.dp), contentAlignment = Alignment.Center) { Picture(t) }
            Writing(
                t.number.toString(),
                Type.SIGN,
                Modifier.align(Alignment.TopEnd).offset(7.dp, (-6).dp).background(Color(ink.ink), CircleShape).padding(horizontal = 6.dp, vertical = 1.dp)
                    .clearAndSetSemantics {},
                color = ink.page,
            )
        }
        Spacer(Modifier.height(6.dp))
        Writing(t.words.orEmpty(), Type.SIGN, Modifier.clearAndSetSemantics {}, align = TextAlign.Center, most = 2, splits = true)
    }
}

@Composable
private fun Picture(t: Tile) {
    val ink = Look.ink
    val icon = appLook(t.app).icon
    when {
        t.sign == Sign.OPEN -> if (icon != null) Image(icon, null, Modifier.size(34.dp)) else Writing(t.words.orEmpty().take(1).uppercase(), Type.TASK)

        t.sign == Sign.PRESS -> Spacer(
            Modifier.size(32.dp, 17.dp).drawBehind {
                val round = CornerRadius(size.height / 2)
                if (t.mine) drawRoundRect(Color(ink.ink), cornerRadius = round, style = pen(2.dp)) else drawRoundRect(Color(ink.ink), cornerRadius = round)
            },
        )

        t.sign == Sign.ON || t.sign == Sign.OFF -> Switch(t.sign == Sign.ON)

        t.sign == Sign.ROW || t.sign == Sign.WRITE -> Spacer(
            Modifier.size(36.dp, 20.dp).drawBehind {
                val r = size.height / 2
                drawRoundRect(Color(ink.pale), cornerRadius = CornerRadius(r))
                if (t.sign == Sign.ROW) {
                    drawCircle(Color(ink.ink), 4.dp.toPx(), Offset(r, r))
                    drawRoundRect(Color(ink.ink), Offset(r + 7.dp.toPx(), r - 1.5.dp.toPx()), Size(12.dp.toPx(), 3.dp.toPx()), CornerRadius(2.dp.toPx()))
                } else {
                    drawRoundRect(Color(ink.ink), Offset(8.dp.toPx(), 5.dp.toPx()), Size(2.dp.toPx(), size.height - 10.dp.toPx()), CornerRadius(1.dp.toPx()))
                }
            },
        )

        else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Pictogram(t.sign, ink.ink, Modifier.size(22.dp)) }
    }
}
