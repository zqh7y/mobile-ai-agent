package com.zqh7y.showonce.look

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.pen.Ink
import kotlin.math.absoluteValue

/**
 * The screens of a task next to each other, from one edge of the page to the other. The one it is about is in the middle.
 * @param plays a finger goes through the steps. Otherwise, and when the page rests, every step has its number and the
 * screens can be moved with a finger.
 */
@Composable
fun Strip(film: Film, plays: Boolean, modifier: Modifier = Modifier) {
    val ink = Look.ink
    val pager = rememberPagerState { film.screens.size }
    val dragged by pager.interactionSource.collectIsDraggedAsState()
    var touched by remember { mutableStateOf(false) }
    if (dragged) touched = true
    val runs = plays && !touched && LocalLife.current.moves && !LocalStill.current
    // The step that is done now. Before the first one -1.
    var now by remember { mutableIntStateOf(-1) }
    val press = remember { Animatable(0f) }
    LaunchedEffect(runs, film) {
        now = -1
        press.snapTo(0f)
        while (runs) {
            if (pager.currentPage != 0) pager.animateScrollToPage(0, animationSpec = tween(SLIDES, easing = FastOutSlowInEasing))
            now = -1
            pause(BEGINS)
            film.beats.forEachIndexed { i, b ->
                if (pager.currentPage != b.screen) pager.animateScrollToPage(b.screen, animationSpec = tween(SLIDES, easing = FastOutSlowInEasing))
                now = i
                pause(GOES)
                press.animateTo(1f, tween(PRESSES))
                press.animateTo(0f, tween(PRESSES * 2))
                pause(STAYS)
            }
            pause(ENDS)
        }
    }
    val says = film.tiles.joinToString(". ") { "${it.number}: ${it.says}" }
    BoxWithConstraints(modifier.fillMaxWidth().height(HIGH).background(Color(ink.band)).clipToBounds().clearAndSetSemantics { contentDescription = says }) {
        HorizontalPager(
            pager,
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = (maxWidth - WIDE) / 2),
            pageSize = PageSize.Fixed(WIDE),
            pageSpacing = 22.dp,
            beyondViewportPageCount = 1,
            verticalAlignment = Alignment.CenterVertically,
        ) { page ->
            val beat = film.beats.getOrNull(now)
            ScreenView(
                film.screens[page],
                shows = { spot -> !runs || film.beats.take(now + 1).any { it.screen == page && it.spot == spot } },
                finger = if (runs && beat?.screen == page) beat.spot else null,
                press = { press.value },
                numbers = !runs,
                Modifier.graphicsLayer {
                    val away = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                    alpha = 1 - 0.6f * away
                },
            )
        }
    }
}

@Composable
private fun ScreenView(s: Screen, shows: (Int) -> Boolean, finger: Int?, press: () -> Float, numbers: Boolean, modifier: Modifier) {
    val ink = Look.ink
    val face = appLook(s.app)
    val places = remember(s) { s.spots.map { place(it, s.spots) } }
    Box(modifier.size(WIDE, INNER)) {
        // The top line: the app, and a way back when it was used.
        Row(Modifier.height(HEAD).padding(start = if (s.spots.any { it.sign == Sign.BACK }) 18.dp else 2.dp), verticalAlignment = Alignment.CenterVertically) {
            val name = s.name ?: face.name.orEmpty()
            if (face.icon != null) Image(face.icon, null, Modifier.size(19.dp)) else Initial(name, ink.onBand)
            Spacer(Modifier.width(8.dp))
            Writing(name, Type.SIGN, most = 1)
        }
        for (slot in 0 until SLOTS) {
            if (s.spots.none { it.slot == slot }) {
                Spacer(
                    Modifier.offset(
                        y = top(slot),
                    ).size(WIDE * empty[(slot + s.spots.size) % empty.size], ROW).background(Color(ink.onBand).copy(alpha = EMPTY), CircleShape),
                )
            }
        }
        s.spots.forEachIndexed { i, spot ->
            val p = places[i]
            val seen by animateFloatAsState(if (shows(i)) 1f else UNSEEN, tween(if (LocalStill.current) 0 else 220))
            Box(Modifier.offset(p.at.x, p.at.y).size(p.wide, p.high).graphicsLayer { alpha = seen }) {
                SpotView(spot, done = shows(i))
                if (numbers) {
                    Writing(
                        spot.numbers.joinToString("·"),
                        Type.SIGN,
                        Modifier.align(Alignment.TopEnd).offset(6.dp, (-7).dp).background(Color(ink.page), CircleShape).padding(horizontal = 5.dp),
                        color = ink.ink,
                    )
                }
            }
        }
        if (finger != null) Finger(places[finger].finger(s.spots[finger].sign), press)
    }
}

/** What can be pressed has to stand out from the band, by day and by night. */
private val Ink.onBand: Int get() = if (isDark) mine else paper

/** Where a spot is drawn on its small screen. */
private class Spotted(val at: DpOffset, val wide: Dp, val high: Dp) {
    /** Where the finger comes down: next to words and switches, so that it covers nothing. */
    fun finger(s: Sign) = DpOffset(
        at.x + when (s) {
            Sign.ON, Sign.OFF -> wide - 48.dp
            Sign.ROW, Sign.WRITE, Sign.PRESS -> wide - if (wide > 90.dp) 20.dp else 10.dp
            else -> wide / 2
        },
        at.y + high / 2,
    )
}

private fun place(s: Spot, all: List<Spot>): Spotted {
    val slot = s.slot ?: return Spotted(DpOffset(if (s.sign == Sign.HOME) WIDE - HEAD else 0.dp, 0.dp), HEAD, HEAD)
    val row = all.filter { it.slot == slot }.sortedBy { it.middle }
    val cell = WIDE / row.size
    val wide = when (s.sign) {
        Sign.PLACE, Sign.UP, Sign.DOWN, Sign.LEFT, Sign.RIGHT -> ROW
        Sign.WRITE, Sign.ROW, Sign.ON, Sign.OFF -> WIDE
        else -> maxOf(WIDE * (s.right - s.left), LETTER * (s.words?.length ?: 1) + 26.dp).coerceAtMost(cell - if (row.size > 1) 4.dp else 0.dp)
    }
    val x = if (row.size > 1) cell * row.indexOf(s) + (cell - wide) / 2 else (WIDE * s.middle - wide / 2).coerceIn(0.dp, WIDE - wide)
    return Spotted(DpOffset(x, top(slot)), wide, ROW)
}

private fun top(slot: Int): Dp = HEAD + 8.dp + (ROW + GAP) * slot

/** The thing itself, the way such things look everywhere. @param done a switch turns when it is pressed, not before. */
@Composable
private fun SpotView(s: Spot, done: Boolean) {
    val ink = Look.ink
    val words = s.words.orEmpty()
    val round = RoundedCornerShape(ROW / 2)
    val inside = Modifier.fillMaxSize()
    when (s.sign) {
        Sign.PRESS, Sign.ENTER -> Box(
            if (s.mine) {
                inside.background(Color(ink.onBand), round).drawBehind {
                    drawRoundRect(Color(ink.ink), cornerRadius = CornerRadius(size.height / 2), style = pen(1.5.dp))
                }
            } else {
                inside.background(Color(ink.ink), round)
            },
            contentAlignment = Alignment.Center,
        ) {
            val on = if (s.mine) ink.ink else ink.page
            if (s.sign == Sign.ENTER) {
                Pictogram(Sign.ENTER, on, Modifier.size(16.dp))
            } else {
                Writing(words, Type.SIGN, Modifier.padding(horizontal = 9.dp), color = on, align = TextAlign.Center, most = 1)
            }
        }

        Sign.ROW, Sign.ON, Sign.OFF, Sign.WRITE -> Row(
            inside.background(Color(ink.onBand), round).padding(start = if (s.sign == Sign.ROW) 5.dp else 11.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (s.sign == Sign.ROW) {
                Initial(words, if (ink.isDark) ink.pale else ink.mine)
                Spacer(Modifier.width(7.dp))
            }
            Writing(words, Type.SIGN, Modifier.weight(1f), most = 1)
            if (s.sign == Sign.ON || s.sign == Sign.OFF) Switch((s.sign == Sign.ON) == done)
        }

        else -> Box(inside, contentAlignment = Alignment.Center) {
            if (s.sign != Sign.OPEN) Pictogram(s.sign, ink.ink, Modifier.size(if (s.slot == null) 14.dp else 20.dp))
        }
    }
}

@Composable
private fun Initial(words: String, inside: Int) =
    Box(Modifier.size(19.dp).background(Color(inside), CircleShape), contentAlignment = Alignment.Center) { Writing(words.take(1).uppercase(), Type.SIGN) }

@Composable
internal fun Switch(on: Boolean, modifier: Modifier = Modifier) {
    val ink = Look.ink
    val at by animateFloatAsState(if (on) 1f else 0f, if (LocalStill.current) snap() else spring(dampingRatio = 0.6f, stiffness = 500f))
    Spacer(
        modifier.size(28.dp, 16.dp).drawBehind {
            drawRoundRect(Color(Ink.mix(ink.pale, ink.accent, at.coerceIn(0f, 1f))), cornerRadius = CornerRadius(size.height / 2))
            val r = size.height / 2
            val part = if (layoutDirection == LayoutDirection.Rtl) 1 - at else at
            drawCircle(Color(Ink.WHITE), r * 0.76f, Offset(r + (size.width - 2 * r) * part, r))
        },
    )
}

/** Small signs for what has no words. Drawn in a square. */
@Composable
internal fun Pictogram(s: Sign, color: Int, modifier: Modifier) = Spacer(
    modifier.drawBehind {
        val a = size.minDimension
        val line = a * 0.12f

        // Lines from one point to the next, each point as x and y from 0 to 1.
        fun way(vararg xy: Float) {
            val points = xy.toList().chunked(2) { (x, y) -> Offset(center.x + (x - 0.5f) * a, center.y + (y - 0.5f) * a) }
            points.zipWithNext { from, to -> drawLine(Color(color), from, to, line, StrokeCap.Round) }
        }
        when (s) {
            Sign.BACK -> way(0.64f, 0.16f, 0.3f, 0.5f, 0.64f, 0.84f)

            Sign.HOME -> {
                way(0.12f, 0.5f, 0.5f, 0.14f, 0.88f, 0.5f)
                way(0.24f, 0.46f, 0.24f, 0.86f, 0.76f, 0.86f, 0.76f, 0.46f)
            }

            Sign.ENTER -> {
                way(0.86f, 0.2f, 0.86f, 0.6f, 0.14f, 0.6f)
                way(0.36f, 0.36f, 0.14f, 0.6f, 0.36f, 0.84f)
            }

            Sign.UP -> {
                way(0.5f, 0.9f, 0.5f, 0.1f)
                way(0.22f, 0.38f, 0.5f, 0.1f, 0.78f, 0.38f)
            }

            Sign.DOWN -> {
                way(0.5f, 0.1f, 0.5f, 0.9f)
                way(0.22f, 0.62f, 0.5f, 0.9f, 0.78f, 0.62f)
            }

            Sign.LEFT -> {
                way(0.9f, 0.5f, 0.1f, 0.5f)
                way(0.38f, 0.22f, 0.1f, 0.5f, 0.38f, 0.78f)
            }

            Sign.RIGHT -> {
                way(0.1f, 0.5f, 0.9f, 0.5f)
                way(0.62f, 0.22f, 0.9f, 0.5f, 0.62f, 0.78f)
            }

            else -> {
                drawCircle(Color(color), a * 0.42f, style = pen(line))
                drawCircle(Color(color), a * 0.17f)
            }
        }
    },
)

/** The finger that shows what is pressed. */
@Composable
private fun Finger(to: DpOffset, press: () -> Float) {
    val ink = Look.ink
    val density = LocalDensity.current
    val goal = with(density) { Offset(to.x.toPx(), to.y.toPx()) }
    var from by remember { mutableStateOf(goal + with(density) { Offset(24.dp.toPx(), 60.dp.toPx()) }) }
    val part = remember { Animatable(0f) }
    LaunchedEffect(goal) {
        from = lerp(from, goal, part.value)
        part.snapTo(0f)
        part.animateTo(1f, tween(GOES.toInt(), easing = FastOutSlowInEasing))
        from = goal
    }
    Spacer(
        Modifier.fillMaxSize().drawBehind {
            val at = lerp(from, goal, part.value)
            val down = press()
            if (down > 0f) drawCircle(Color(ink.accent), (9 + 12 * down).dp.toPx(), at, alpha = 0.25f)
            drawCircle(Color.White, 10.dp.toPx() * (1 - 0.2f * down), at)
            drawCircle(Color(ink.accent), 8.dp.toPx() * (1 - 0.2f * down), at)
        },
    )
}

private val HIGH = 212.dp
private val WIDE = 196.dp
private val HEAD = 22.dp
private val ROW = 26.dp
private val GAP = 5.dp
private val INNER = HEAD + 8.dp + (ROW + GAP) * SLOTS
private val LETTER = 7.dp

/** What nobody knows any more is only hinted at. */
private const val EMPTY = 0.32f
private const val UNSEEN = 0.4f
private val empty = listOf(1f, 0.72f, 1f, 0.86f, 0.6f)

private const val SLIDES = 520
private const val BEGINS = 500L
private const val GOES = 380L
private const val PRESSES = 110
private const val STAYS = 420L
private const val ENDS = 1_500L
