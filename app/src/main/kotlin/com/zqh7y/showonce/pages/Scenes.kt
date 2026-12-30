package com.zqh7y.showonce.pages

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.R
import com.zqh7y.showonce.chat.Act
import com.zqh7y.showonce.chat.Body
import com.zqh7y.showonce.chat.ChatWords
import com.zqh7y.showonce.chat.Event
import com.zqh7y.showonce.chat.Message
import com.zqh7y.showonce.chat.Page
import com.zqh7y.showonce.chat.TaskName
import com.zqh7y.showonce.chat.Text
import com.zqh7y.showonce.look.Air
import com.zqh7y.showonce.look.BigRecord
import com.zqh7y.showonce.look.BigTask
import com.zqh7y.showonce.look.Circled
import com.zqh7y.showonce.look.LocalLife
import com.zqh7y.showonce.look.LocalStill
import com.zqh7y.showonce.look.Look
import com.zqh7y.showonce.look.Mood
import com.zqh7y.showonce.look.Seat
import com.zqh7y.showonce.look.SlimeView
import com.zqh7y.showonce.look.SmallTasks
import com.zqh7y.showonce.look.TEXT_SIDE
import com.zqh7y.showonce.look.TEXT_TOP
import com.zqh7y.showonce.look.TaskFace
import com.zqh7y.showonce.look.Type
import com.zqh7y.showonce.look.Writing
import com.zqh7y.showonce.look.appLook
import com.zqh7y.showonce.look.pressed
import java.time.LocalDate
import kotlin.math.hypot
import com.zqh7y.showonce.service.R as ServiceR

/** What stands below the chat instead of its last messages. [folded] so many of them are shown in another way. */
internal sealed interface Scene {
    val folded: Int

    data object Talk : Scene {
        override val folded get() = 0
    }

    /** The first words the app says. [small] are the terms. */
    data class Hello(val message: Message, val small: Body.Said?) : Scene {
        override val folded get() = if (small == null) 1 else 2
    }

    /** Nothing is asked and nothing goes on. [message] is null in a chat in which nothing was said yet. [words] only stand there as long as there are no tasks. */
    data class Home(val message: Message?, val tasks: List<TaskName>, val words: Text?) : Scene {
        override val folded get() = if (message == null) {
            0
        } else if (words == null) {
            2
        } else {
            1
        }
    }

    companion object {
        /** @param isNew a chat in which nothing was said yet has the main screen, too. */
        fun of(messages: List<Message>, isNew: Boolean = false): Scene {
            val last = messages.lastOrNull() ?: return if (isNew) Home(null, emptyList(), null) else Talk
            val before = messages.getOrNull(messages.lastIndex - 1)
            val body = last.body
            return when {
                body is Body.Said && body.small && before?.says(Text.HELLO) == true && before.isOpen -> Hello(before, body)
                last.says(Text.HELLO) && last.isOpen -> Hello(last, null)
                last.says(Text.HOME_EMPTY) && last.isOpen -> Home(last, emptyList(), Text.HOME_EMPTY)
                body is Body.Stripes && last.isOpen && before?.says(Text.HOME) == true -> Home(last, body.tasks, null)
                else -> Talk
            }
        }

        private fun Message.says(text: Text) = (body as? Body.Said)?.words?.text == text
    }
}

/**
 * The slime in the middle, what it says, and what to press.
 * @param seat null with big letters. Then the slime sits on the writing field, and the words begin at the top.
 */
@Composable
internal fun HelloScene(scene: Scene.Hello, words: ChatWords, today: LocalDate, modifier: Modifier, seat: ((Seat?) -> Unit)?, tell: (Event) -> Unit) {
    val m = scene.message
    val scroll = rememberScrollState()
    // In a low window it can be scrolled. As long as everything fits it fills the page.
    Column(modifier.fadesBelow(scroll).verticalScroll(scroll), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        if (seat != null) {
            Middle(seat)
            Air(28.dp)
        }
        val said = words.say((m.body as Body.Said).words, today)
        Writing(
            said,
            if (seat ==
                null
            ) {
                Type.SAYS
            } else {
                Type.TITLE
            },
            Modifier.padding(Look.sides).padding(horizontal = 8.dp).semantics { heading() },
            align = TextAlign.Center,
        )
        Air(Look.near)
        Column(Modifier.padding(Look.sides), horizontalAlignment = Alignment.CenterHorizontally) {
            m.choices.forEachIndexed { i, c -> Circled(words.say(c.word, today), acts = i == 0) { tell(Event.Chose(m.id, i)) } }
        }
        Air(Look.near)
        Spacer(Modifier.weight(1.2f))
        if (scene.small != null) Said(scene.small, words, today, Modifier, tell, TextAlign.Center)
    }
}

/** A place for the slime, as big as it is with its hat. */
@Composable
private fun Middle(seat: (Seat?) -> Unit) {
    val density = LocalDensity.current
    val isLow = with(density) { LocalWindowInfo.current.containerSize.height.toDp() } < LOW
    val size = if (isLow) BIG / 2 else BIG
    Spacer(
        Modifier.padding(top = size * 0.36f).size(size).onGloballyPositioned {
            val half = with(density) { size.toPx() } / 2
            seat(Seat(it.positionInRoot() + Offset(half, half), size))
        },
    )
}

/**
 * The main screen: the slime, one sentence, and what was used last. Nothing here has to do with the time of day.
 * @param recent the tasks, the one that was used last first.
 * @param awake somebody writes below. Then the slime sits there, and its place goes to the words.
 * @param eats a task was pressed, and its picture is there, from the top left of the window.
 */
@Composable
internal fun HomeScene(
    scene: Scene.Home,
    recent: List<TaskFace>,
    typed: String,
    awake: Boolean,
    modifier: Modifier,
    seat: (Seat?) -> Unit,
    eats: (TaskFace, Offset) -> Unit,
    tell: (Event) -> Unit,
) {
    val m = scene.message
    val runs = stringResource(ServiceR.string.choice_run)
    val said = typed.trim().lowercase()
    val found = remember(recent, said) { if (said.length < 2) null else recent.firstOrNull { fits(it.name.lowercase(), said) } }
    val at = remember { HashMap<String, Offset>() }
    val drop = { t: TaskFace -> Modifier.onGloballyPositioned { at[t.id] = it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f) } }
    val run = { t: TaskFace ->
        at[t.id]?.let { eats(t, it) }
        tell(Event.PressedTask(t.id))
    }
    val scroll = rememberScrollState()
    Column(modifier.fadesBelow(scroll).verticalScroll(scroll).padding(Look.sides), Arrangement.Center, Alignment.CenterHorizontally) {
        if (!awake) {
            Middle(seat)
            Air(26.dp)
        }
        val words = if (found !=
            null
        ) {
            stringResource(R.string.home_this)
        } else if (scene.words != null) {
            stringResource(R.string.home_empty)
        } else {
            stringResource(R.string.home)
        }
        Writing(words, if (scene.words != null) Type.SAYS else Type.TITLE, Modifier.semantics { heading() }, align = TextAlign.Center)
        Air(22.dp)
        val first = found ?: recent.firstOrNull()
        if (first != null) {
            BigTask(first, runs, drop) { run(first) }
            Air(Look.near)
        }
        val next = if (found == null) recent.drop(1).take(2) else emptyList()
        if (next.isNotEmpty()) {
            SmallTasks(next, runs, drop, run)
            Air(Look.near)
        }
        BigRecord(stringResource(R.string.home_record), stands = first == null) {
            val i = m?.choices?.indexOfFirst { it.act == Act.Show } ?: -1
            tell(if (m != null && i >= 0) Event.Chose(m.id, i) else Event.Did(Act.Show))
        }
    }
}

/** Tells that there is more below, as long as there is. */
@Composable
private fun Modifier.fadesBelow(scroll: ScrollState): Modifier = if (scroll.canScrollForward) fades(Color(Look.ink.page)) else this

/** "mor", "run morning" and "morning at 8" all mean Morning. */
private fun fits(name: String, said: String): Boolean = said in name || name in said || said.split(' ').any { it.length > 2 && name.startsWith(it) }

/**
 * Where everything is that the slime needs to know, from the top left of the page. The slime reads it while it is drawn, so
 * it stays on the writing field while the keyboard comes up.
 */
@Stable
internal class Places {
    private var root by mutableStateOf(Offset.Zero)
    private var here by mutableStateOf<Seat?>(null)

    var wide by mutableFloatStateOf(0f)
        private set

    /** The top edge of the writing field, or 0 before it is there. */
    var top by mutableFloatStateOf(0f)
        private set

    /** Where the slime is right now. Only read while something is drawn. */
    var slime = Offset.Zero

    /** And how high it is. */
    var high = 0f

    /** Where the next letter comes, from the top left of the text. */
    var caret by mutableStateOf(Offset.Zero)

    /** Somebody has said where the middle is, or that there is none. */
    var known by mutableStateOf(false)
        private set
    val page: Offset get() = root
    val hasSeat by derivedStateOf { here != null }
    val seat: Offset get() = (here?.at ?: root) - root
    val size: Dp get() = here?.size ?: SMALL

    fun page(at: LayoutCoordinates) {
        root = at.positionInRoot()
        wide = at.size.width.toFloat()
    }

    fun field(at: LayoutCoordinates) {
        top = at.positionInRoot().y - root.y
    }

    fun sits(at: Seat?) {
        here = at
        known = true
    }
}

/**
 * The slime, wherever it is right now. It jumps between the middle of the page and the writing field, and there it walks
 * along with the letters.
 * It stands in the column of the page, right above the writing field, so that the field hides its feet.
 * @param middle it belongs to the middle now, if there is one.
 * @param letters how many are written. @param glad something has worked.
 */
@Composable
internal fun SlimeInPage(places: Places, middle: Boolean, awake: Boolean, pokes: Int, letters: Int, glad: Boolean = false, poke: () -> Unit) {
    // On a new page nobody knows yet where the middle is. Without waiting it would jump there from the field.
    if (middle && !places.known) return
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val small = with(density) { SMALL.toPx() }
    val edge = with(density) { FIELD_SIDE.toPx() }
    // The letters begin after the edge of the field.
    val text = edge + with(density) { TEXT_SIDE.toPx() }
    val rest = edge + with(density) { 22.dp.toPx() } + small / 2
    val deep = with(density) { SITS.toPx() } - small / 2
    val line = places.wide - 2 * edge - with(density) { (TEXT_SIDE * 2).toPx() }
    // Only these two take their time. Where the field and the middle are can change under the slime, and it stays on them.
    val up by springy(if (middle && places.hasSeat) 1f else 0f)
    val goes = if (!awake) 0f else (if (rtl) line - places.caret.x else places.caret.x) * WALKS
    val walk by springy(goes)
    fun onField(far: Float) = Offset(if (rtl) places.wide - rest - far else rest + far, places.top + deep)
    val look = when {
        awake && places.caret != Offset.Zero -> {
            val letter = Offset(text + places.caret.x, places.top + with(density) { TEXT_TOP.toPx() } + places.caret.y)
            towards(letter - onField(goes), with(density) { 90.dp.toPx() })
        }

        awake -> Offset(-0.3f, 0.9f)

        else -> Offset(0f, 0.5f)
    }
    Box(
        // It takes no room between the chat and the writing field, and it is drawn from there.
        Modifier.layout { m, _ ->
            val slime = m.measure(Constraints())
            layout(0, 0) { slime.place(0, 0) }
        }.graphicsLayer {
            val at = if (places.hasSeat) lerp(onField(walk), places.seat, up) else onField(walk)
            places.slime = at
            places.high = small * (1 + (places.size / SMALL - 1) * up)
            translationX = at.x - small / 2
            translationY = at.y - places.top - small / 2
            scaleX = 1 + (places.size / SMALL - 1) * up
            scaleY = scaleX
            alpha = if (places.top == 0f) 0f else 1f
        }.size(SMALL).clearAndSetSemantics {}.clickable(remember { MutableInteractionSource() }, null, onClick = poke),
    ) {
        // In the middle it falls asleep when nobody has touched the page for a while.
        val sleeps = !awake && !(middle && LocalLife.current.moves)
        val mood = when {
            glad -> Mood.HAPPY
            sleeps -> Mood.SLEEPS
            else -> Mood.LOOKS
        }
        SlimeView(mood, SMALL, at = { look }, pokes = pokes, nods = letters)
    }
}

@Composable
private fun springy(to: Float): State<Float> =
    if (LocalStill.current) rememberUpdatedState(to) else animateFloatAsState(to, spring(dampingRatio = 0.66f, stiffness = 190f))

/** The direction, and how far the eye turns. What is [far] away is looked at from the corner of the eye. */
private fun towards(way: Offset, far: Float): Offset {
    val d = hypot(way.x, way.y)
    if (d == 0f) return Offset.Zero
    val part = (d / far * 1.6f).coerceAtMost(1f)
    return Offset(way.x / d * part, way.y / d * part)
}

/** What stands at the top of a chat. @property calls another chat has something to say. @property menu opens the menu of all chats. */
class Head(val name: String?, val app: String?, val calls: Boolean, val menu: () -> Unit)

/** Under the clock and the camera of the phone. What is said fades away below it. */
@Composable
internal fun TopBar(menu: Boolean, head: Head?, tell: (Event) -> Unit) {
    val page = Color(Look.ink.page)
    Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(0f to page, 0.7f to page, 1f to page.copy(alpha = 0f))).statusBarsPadding().height(56.dp)) {
        if (!menu) return@Box
        val ink = Look.ink
        val says = stringResource(
            if (head == null) {
                R.string.all_tasks
            } else if (head.calls) {
                R.string.menu_open_calls
            } else {
                R.string.menu_open
            },
        )
        val touch = remember { MutableInteractionSource() }
        Box(
            Modifier.padding(start = 8.dp, top = 4.dp).size(Look.finger).semantics { contentDescription = says }
                .clickable(touch, null, role = Role.Button) { if (head == null) tell(Event.Did(Act.Open(Page.TASKS))) else head.menu() },
            contentAlignment = Alignment.Center,
        ) {
            Spacer(
                Modifier.pressed(touch, ink.page, CircleShape).size(38.dp).drawBehind {
                    val line = 2.2.dp.toPx()
                    val left = center.x - 8.dp.toPx()
                    val start = if (layoutDirection == LayoutDirection.Rtl) center.x + 8.dp.toPx() else left
                    val short = if (layoutDirection == LayoutDirection.Rtl) -10.dp.toPx() else 10.dp.toPx()
                    drawLine(Color(ink.ink), Offset(left, center.y - 4.dp.toPx()), Offset(left + 16.dp.toPx(), center.y - 4.dp.toPx()), line, StrokeCap.Round)
                    drawLine(Color(ink.ink), Offset(start, center.y + 4.dp.toPx()), Offset(start + short, center.y + 4.dp.toPx()), line, StrokeCap.Round)
                    if (head?.calls ==
                        true
                    ) {
                        drawCircle(
                            Color(ink.accent),
                            4.dp.toPx(),
                            Offset(
                                center.x + (start + short - center.x).coerceIn(-1f, 1f) + 9.dp.toPx(),
                                center.y - 9.dp.toPx(),
                            ),
                        )
                    }
                },
            )
        }
        if (head?.name == null) return@Box
        Column(
            Modifier.align(Alignment.Center).padding(horizontal = 60.dp).semantics(mergeDescendants = true) {
                heading()
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Writing(head.name, Type.CHOICE, most = 1)
            val app = appLook(head.app).name
            if (app != null && LocalDensity.current.fontScale <= MOST_LETTERS) Writing(app, Type.SIGN, color = ink.soft, most = 1)
        }
    }
}

/** Between the edge of the screen and the writing field. */
internal val FIELD_SIDE = 14.dp

private val BIG = 116.dp

/** A small phone, a phone on its side, or half of a screen. */
private val LOW = 640.dp
private val SMALL = 46.dp

/** So deep the slime sits behind the writing field. */
private val SITS = 7.dp

/** It doesn't walk as far as the letters, so that it can look after them. */
private const val WALKS = 0.72f

/** With bigger letters than these there is no room for a slime in the middle, and the chat stays a chat. */
internal const val MOST_LETTERS = 1.3f
