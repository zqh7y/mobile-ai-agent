package com.zqh7y.showonce.look

import android.os.Build
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.service.R as ServiceR

/** The one place for colours, letters and distances of all pages. */
object Look {
    /** From the edge of the screen to the words. */
    val side = 22.dp

    /** From one thing that was said to the next. */
    val between = 24.dp

    /** From words to what belongs to them: a note, the choices of a question. */
    val near = 12.dp

    /** Between two choices. */
    val gap = 8.dp

    /** Everything that can be pressed is at least that big, also when it looks smaller. */
    val finger = 48.dp

    /** Longer lines are hard to read on a tablet. */
    val line = 640.dp

    /** How far words stay away from the edges, a camera hole and the bars of the phone. Stripes don't. */
    val sides: PaddingValues
        @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).add(WindowInsets(left = side, right = side)).asPaddingValues()

    val ink: Ink
        @Composable @ReadOnlyComposable
        get() = LocalInk.current
}

private val LocalInk = staticCompositionLocalOf { Ink.LIGHT }

/** Nothing on the page moves: the user has switched that off in the phone, or somebody takes a picture. */
internal val LocalStill = staticCompositionLocalOf { false }

/** All kinds of text there are. [READS] is only for texts of several pages. */
enum class Type(private val size: Int, private val line: Int, private val weight: Int) {
    /** The first thing the app ever says, and what a page is about. */
    TITLE(22, 30, 500),
    SAYS(16, 23, 500),
    WROTE(15, 22, 400),
    CHOICE(14, 19, 500),
    TASK(16, 21, 500),
    READS(15, 23, 400),
    NOTE(13, 19, 400),

    /** Under a bubble. */
    SIGN(12, 16, 500),
    TOKENS(52, 58, 600),
    ;

    fun style(color: Color, align: TextAlign = TextAlign.Start) = TextStyle(
        color = color,
        fontFamily = geologica,
        fontWeight = FontWeight(weight),
        fontSize = size.sp,
        lineHeight = line.sp,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        textAlign = align,
    )

    private companion object {
        @OptIn(ExperimentalTextApi::class)
        val geologica = FontFamily(
            listOf(400, 500, 600).map { w ->
                Font(ServiceR.font.geologica, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
            },
        )
    }
}

/** An empty page in the colours of [ink]. @param still nothing moves on it, for pictures. */
@Composable
fun Paper(ink: Ink, modifier: Modifier = Modifier, still: Boolean = false, content: @Composable BoxScope.() -> Unit) {
    val marks = remember(ink) { TextSelectionColors(handleColor = Color(ink.accent), backgroundColor = Color(ink.pale)) }
    // Up to Android 11 lists glow at their end. Later they give way a little, and that is fine.
    val end = LocalOverscrollFactory.current.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.S }
    val life = rememberLife()
    CompositionLocalProvider(
        LocalInk provides ink,
        LocalStill provides (still || life.isOff),
        LocalLife provides life,
        LocalTextSelectionColors provides marks,
        LocalOverscrollFactory provides end,
    ) {
        Box(modifier.fillMaxSize().stirs(life).background(Color(ink.page)), content = content)
    }
}

/** Something to read. Dark on the page unless [color] says otherwise. @param splits there is so little room that long words may be split. */
@Composable
fun Writing(
    text: String,
    type: Type,
    modifier: Modifier = Modifier,
    color: Int = Look.ink.ink,
    align: TextAlign = TextAlign.Start,
    most: Int = Int.MAX_VALUE,
    splits: Boolean = false,
) {
    BasicText(text, modifier, splitting(type.style(Color(color), align), splits), maxLines = most, overflow = TextOverflow.Ellipsis)
}

/** The same with words in it that open something. @param apart the lines lie so far from each other that a finger hits the right one. */
@Composable
fun Writing(
    text: AnnotatedString,
    type: Type,
    modifier: Modifier = Modifier,
    color: Int = Look.ink.ink,
    apart: Boolean = false,
    align: TextAlign = TextAlign.Start,
) {
    val style = type.style(Color(color), align)
    // A finger doesn't grow with the letters.
    val finger = with(LocalDensity.current) { APART.toSp() }
    BasicText(text, modifier, splitting(if (apart && finger > style.lineHeight) style.copy(lineHeight = finger) else style))
}

/** In very big letters a long word may not fit into one line of a small phone. Then it is split where it may be split. */
@Composable
private fun splitting(style: TextStyle, always: Boolean = false): TextStyle {
    if (!always && LocalDensity.current.fontScale <= BIG_LETTERS) return style
    val language = LocalConfiguration.current.locales[0].toLanguageTag()
    return remember(style, language) { style.copy(hyphens = Hyphens.Auto, localeList = LocaleList(language)) }
}

private const val BIG_LETTERS = 1.3f
private val APART = 34.dp
