package com.zqh7y.showonce.gym.kit.compose

import android.content.res.Resources
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.zqh7y.showonce.gym.kit.Desk
import com.zqh7y.showonce.gym.kit.views.IconDrawable
import com.zqh7y.showonce.gym.page.Icon
import com.zqh7y.showonce.gym.page.Look
import com.zqh7y.showonce.gym.page.TextSize
import com.zqh7y.showonce.gym.page.drawMap
import kotlin.math.roundToInt

/** What all composables of the gym need. */
internal class Ui(private val resources: Resources, val look: Look, val desk: Desk, private val seen: Seen, val tellsTags: Boolean) {
    val page = Color(look.page)
    val ink = Color(look.ink)
    val soft = Color(look.soft)
    val accent = Color(look.accent)
    val onAccent = Color(look.onAccent)
    val card = Color(look.card)
    val line = Color(look.line)
    val scrim = Color(look.scrim)

    /** The name the developers gave to it, for their own tests. */
    fun Modifier.tagged(viewId: Int): Modifier =
        if (viewId == 0) this else testTag(resources.getResourceEntryName(viewId))

    /** Tells the gym, and nobody else, where this is. */
    fun Modifier.located(id: String): Modifier = located(id, seen)

    fun DrawScope.icon(icon: Icon, color: Color) = drawIntoCanvas {
        val drawable = IconDrawable(icon, color.toArgbInt(), size.width.roundToInt(), icon.mirrors && look.rtl)
        drawable.setBounds(0, 0, size.width.roundToInt(), size.height.roundToInt())
        drawable.draw(it.nativeCanvas)
    }

    fun DrawScope.map(zoom: Int) = drawIntoCanvas {
        drawMap(it.nativeCanvas, size.width, size.height, look, zoom, density)
    }

    private fun Color.toArgbInt(): Int = (value shr 32).toInt()
}

internal val LocalUi = staticCompositionLocalOf<Ui> { error("Outside of the gym") }

/** Changes with every page, see [Shown]. */
internal val LocalVersion = staticCompositionLocalOf { 0 }

/** The field that gets the cursor, by secret id. */
internal val LocalFocus = staticCompositionLocalOf<String?> { null }

internal fun TextSize.style(color: Color, align: TextAlign = TextAlign.Start) = TextStyle(
    color = color,
    fontSize = sp.sp,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    textAlign = align,
)

@Composable
internal fun Line(
    text: String,
    size: TextSize,
    color: Color,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start,
) = BasicText(text, modifier, size.style(color, align))
