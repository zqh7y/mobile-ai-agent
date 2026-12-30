package com.zqh7y.showonce.look

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Where the slime sits on the main screen. @property at its middle, from the top left of the window. @property size how wide it is. */
class Seat(val at: Offset, val size: Dp)

/** The task that was used last: the one button that stands out. @param runs what pressing it does. @param drop for its picture. */
@Composable
fun BigTask(task: TaskFace, runs: String, drop: (TaskFace) -> Modifier = { Modifier }, press: () -> Unit) {
    val ink = Look.ink
    Big("$runs: ${task.name}", ink.ink, press) {
        Drop(task, 34.dp, drop(task))
        Writing(task.name, Type.TASK, Modifier.weight(1f), color = ink.page, most = 2)
        Spacer(
            Modifier.size(15.dp, 17.dp).drawBehind {
                val sign = Path().apply {
                    moveTo(size.width * 0.1f, size.height * 0.06f)
                    lineTo(size.width * 0.94f, size.height / 2)
                    lineTo(size.width * 0.1f, size.height * 0.94f)
                    close()
                }
                drawPath(sign, Color(ink.page), style = Fill)
                drawPath(sign, Color(ink.page), style = pen(2.dp))
            },
        )
    }
}

/** Shows the app something new. @param stands it is the only thing to do here. */
@Composable
fun BigRecord(says: String, stands: Boolean, press: () -> Unit) {
    val ink = Look.ink
    val on = if (stands) ink.page else ink.ink
    Big(says, if (stands) ink.ink else ink.paper, press) {
        Spacer(Modifier.padding(horizontal = 6.dp).size(22.dp).drawBehind { drawCircle(Color(on), size.minDimension / 2 - 3.dp.toPx(), style = pen(6.dp)) })
        Writing(says, Type.TASK, Modifier.weight(1f), color = on, most = 2)
    }
}

/** Two smaller ones next to each other. */
@Composable
fun SmallTasks(tasks: List<TaskFace>, runs: String, drop: (TaskFace) -> Modifier = { Modifier }, press: (TaskFace) -> Unit) {
    val ink = Look.ink
    Row(Modifier.widthIn(max = WIDE).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (t in tasks) {
            val touch = remember(t.id) { MutableInteractionSource() }
            Row(
                Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "$runs: ${t.name}" }
                    .clickable(touch, null, role = Role.Button) { press(t) }
                    .pressed(touch, ink.paper, RoundedCornerShape(26.dp)).defaultMinSize(minHeight = 52.dp).padding(horizontal = 12.dp, vertical = 6.dp),
                Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                Alignment.CenterVertically,
            ) {
                Drop(t, 28.dp, drop(t))
                Writing(t.name, Type.CHOICE, Modifier.weight(1f, fill = false), most = 1)
            }
        }
    }
}

@Composable
private fun Big(says: String, inside: Int, press: () -> Unit, content: @Composable RowScope.() -> Unit) {
    val touch = remember { MutableInteractionSource() }
    Row(
        Modifier.widthIn(max = WIDE).fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = says }
            .clickable(touch, null, role = Role.Button, onClick = press)
            .pressed(touch, inside, RoundedCornerShape(30.dp)).defaultMinSize(minHeight = 60.dp).padding(start = 16.dp, end = 22.dp, top = 8.dp, bottom = 8.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
        content,
    )
}

private val WIDE = 300.dp
