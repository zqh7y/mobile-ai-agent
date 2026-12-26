package com.zqh7y.showonce.look

import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.zqh7y.showonce.pen.TaskPicture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * What the pages show of a task.
 * @property note how many steps, and when it runs by itself.
 * @property app the app it begins in. Its icon says faster than words what the task is about.
 * @property at only the time it runs by itself, like "8:00".
 */
@Immutable
class TaskFace(val id: String, val picture: TaskPicture, val name: String, val note: String?, val app: String? = null, val at: String? = null)

/** Almost round, like a drop that has just landed. */
internal object Blob : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        fun r(x: Float, y: Float) = CornerRadius(size.width * x, size.height * y)
        return Outline.Rounded(RoundRect(0f, 0f, size.width, size.height, r(0.52f, 0.48f), r(0.48f, 0.54f), r(0.46f, 0.46f), r(0.54f, 0.52f)))
    }
}

/** What an app looks like. Both are null while they are being loaded, and when the app isn't on this phone any more. */
internal class AppLook(val icon: ImageBitmap? = null, val name: String? = null)

@Composable
internal fun appLook(app: String?): AppLook {
    val phone = LocalContext.current.packageManager
    val look by produceState(AppLook(), app) {
        value = app?.let { withContext(Dispatchers.IO) { load(phone, it) } } ?: AppLook()
    }
    return look
}

private fun load(phone: PackageManager, app: String): AppLook? = try {
    val info = phone.getApplicationInfo(app, 0)
    AppLook(phone.getApplicationIcon(info).toBitmap(ICON_PIXELS, ICON_PIXELS).asImageBitmap(), phone.getApplicationLabel(info).toString())
} catch (_: PackageManager.NameNotFoundException) {
    null
}

/** What a task looks like: the icon of its app on a drop. Without one the first letter of its name. */
@Composable
internal fun Drop(task: TaskFace, size: Dp, modifier: Modifier = Modifier) {
    val ink = Look.ink
    val icon = appLook(task.app).icon
    Box(modifier.size(size).background(Color(ink.paper), Blob).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        if (icon != null) {
            Image(icon, null, Modifier.size(size * ICON))
        } else {
            Writing(task.name.trim().take(1).uppercase(), Type.TASK)
        }
    }
}

/**
 * A task in one line. Pressing it runs the task.
 * @param more what the three dots do, in words. They open the page of the task. Null when that page is open already.
 * @param runs what pressing the line does, for people who can't see it.
 * @param run null when the task can't run from here, because it isn't saved yet.
 */
@Composable
fun Stripe(task: TaskFace, runs: String?, modifier: Modifier = Modifier, more: String? = null, run: (() -> Unit)?, open: () -> Unit = {}) {
    val ink = Look.ink
    val touch = remember { MutableInteractionSource() }
    Row(modifier.fillMaxWidth().padding(Look.sides), verticalAlignment = Alignment.CenterVertically) {
        val can = if (run != null) Modifier.clickable(touch, null, role = Role.Button, onClickLabel = runs, onClick = run) else Modifier
        Row(Modifier.weight(1f).then(can).defaultMinSize(minHeight = 64.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Drop(task, 46.dp, Modifier.pressed(touch, ink.paper, Blob))
            Spacer(Modifier.width(14.dp))
            Column {
                Writing(task.name, Type.TASK)
                if (task.note != null) Writing(task.note, Type.NOTE, color = ink.soft)
            }
        }
        if (more != null) Dots(more, press = open)
    }
}

/** Three dots: there is more. @param says what they open, for people who can't see them. @param on the colour they stand on. */
@Composable
internal fun Dots(says: String, on: Int = Look.ink.page, press: () -> Unit) {
    val ink = Look.ink
    val touch = remember { MutableInteractionSource() }
    Box(
        Modifier.size(Look.finger).semantics { contentDescription = says }.clickable(touch, null, role = Role.Button, onClick = press),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            Modifier.pressed(touch, on, CircleShape).size(34.dp).drawBehind {
                val r = 1.9.dp.toPx()
                for (i in -1..1) drawCircle(Color(ink.soft), r, center + Offset(i * 7.dp.toPx(), 0f))
            },
        )
    }
}

private const val ICON = 0.6f
private const val ICON_PIXELS = 144
