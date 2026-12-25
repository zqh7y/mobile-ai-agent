package com.zqh7y.showonce.look

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.pen.TaskPicture

/**
 * The line of a task: the way the finger went. What is done is black, the rest is pale.
 * @param pale the colour of what is not done yet.
 */
@Composable
fun TaskLine(
    picture: TaskPicture,
    modifier: Modifier = Modifier,
    share: Float = 1f,
    color: Int = Look.ink.ink,
    page: Int = Look.ink.page,
    pale: Int = Look.ink.pale,
) {
    Spacer(
        modifier.size(54.dp, 72.dp).drawWithCache {
            val k = minOf(size.width / TaskPicture.WIDTH, size.height / TaskPicture.HEIGHT)
            val at = Offset((size.width - TaskPicture.WIDTH * k) / 2, (size.height - TaskPicture.HEIGHT * k) / 2)
            val line = pen(TaskPicture.PEN * k)
            val whole = picture.stroke.path(k, at)
            val done = if (share in 0.001f..0.999f) picture.stroke.part(share).path(k, at) else whole
            val start = Offset(picture.start.x * k + at.x, picture.start.y * k + at.y)
            val end = Offset(picture.end.x * k + at.x, picture.end.y * k + at.y)
            onDrawBehind {
                if (share < 1f) drawPath(whole, Color(pale), style = line)
                if (share > 0f) drawPath(done, Color(color), style = line)
                drawCircle(Color(if (share >= 1f) color else pale), TaskPicture.POINT * k, end)
                drawCircle(Color(page), TaskPicture.RING * k, start)
                drawCircle(Color(color), TaskPicture.RING * k, start, style = line)
            }
        },
    )
}

/** What stands on the stripe of a task. */
@Immutable
class TaskFace(val id: String, val picture: TaskPicture, val name: String, val note: String?)

/**
 * A task: a flat yellow stripe from one edge of the screen to the other. Pressing it runs the task.
 * @param more the circled word that opens the page of the task. Null when that page is open already.
 * @param runs what pressing the stripe does, for people who can't see it.
 * @param run null when the task can't run from here, because it isn't saved yet.
 * @param fresh it was just saved, so it is pulled across the page like with a marker.
 */
@Composable
fun Stripe(
    task: TaskFace,
    runs: String?,
    modifier: Modifier = Modifier,
    more: String? = null,
    fresh: Boolean = false,
    run: (() -> Unit)?,
    open: () -> Unit = {},
) {
    val ink = Look.ink
    val pulled = remember { Animatable(if (fresh && moves) 0f else 1f) }
    LaunchedEffect(Unit) { pulled.animateTo(1f, tween(PULL_MILLIS)) }
    Arranged(
        modifier.fillMaxWidth().clipToBounds().drawBehind {
            val w = size.width * pulled.value
            drawRect(Color(ink.works), Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - w else 0f, 0f), Size(w, size.height))
        }.then(if (run != null) Modifier.clickable(role = Role.Button, onClickLabel = runs, onClick = run) else Modifier).defaultMinSize(minHeight = 96.dp)
            .padding(Look.sides).padding(vertical = Look.gap),
        line = { TaskLine(task.picture, color = ink.onWorks, page = ink.works, pale = Ink.PALE_ON_WORKS) },
        words = {
            Column {
                Writing(task.name, Type.TASK, color = ink.onWorks)
                if (task.note != null) {
                    Spacer(Modifier.height(2.dp))
                    Writing(task.note, Type.NOTE, color = ink.onWorks)
                }
            }
        },
        more = { if (more != null) Circled(more, color = ink.onWorks, press = open) else Spacer(Modifier) },
    )
}

/** Side by side. If the longest word doesn't fit in between, on a small phone or in big letters, the words come below. */
@Composable
private fun Arranged(modifier: Modifier, line: @Composable () -> Unit, words: @Composable () -> Unit, more: @Composable () -> Unit) {
    Layout(listOf(line, words, more), modifier) { (l, w, m), space ->
        val loose = space.copy(minWidth = 0, minHeight = 0)
        val picture = l.first().measure(loose)
        val word = m.first().measure(loose)
        val left = picture.width + LINE_GAP.roundToPx()
        val right = if (word.width == 0) 0 else word.width + Look.gap.roundToPx()
        val between = space.maxWidth - left - right
        if (w.first().minIntrinsicWidth(Constraints.Infinity) <= between) {
            val text = w.first().measure(loose.copy(maxWidth = between))
            val height = maxOf(space.minHeight, picture.height, text.height, word.height)
            layout(space.maxWidth, height) {
                picture.placeRelative(0, (height - picture.height) / 2)
                text.placeRelative(left, (height - text.height) / 2)
                word.placeRelative(space.maxWidth - word.width, (height - word.height) / 2)
            }
        } else {
            val text = w.first().measure(loose)
            val top = maxOf(picture.height, word.height)
            layout(space.maxWidth, maxOf(space.minHeight, top + Look.gap.roundToPx() + text.height)) {
                picture.placeRelative(0, 0)
                word.placeRelative(space.maxWidth - word.width, (top - word.height) / 2)
                text.placeRelative(0, top + Look.gap.roundToPx())
            }
        }
    }
}

private const val PULL_MILLIS = 260
private val LINE_GAP = 16.dp
