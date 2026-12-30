package com.zqh7y.showonce.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.zqh7y.showonce.R
import com.zqh7y.showonce.chat.Act
import com.zqh7y.showonce.chat.Body
import com.zqh7y.showonce.chat.ChatWords
import com.zqh7y.showonce.chat.Event
import com.zqh7y.showonce.chat.Message
import com.zqh7y.showonce.chat.Page
import com.zqh7y.showonce.chat.Piece
import com.zqh7y.showonce.chat.TaskName
import com.zqh7y.showonce.chat.Who
import com.zqh7y.showonce.look.Air
import com.zqh7y.showonce.look.Choices
import com.zqh7y.showonce.look.Circled
import com.zqh7y.showonce.look.Film
import com.zqh7y.showonce.look.Look
import com.zqh7y.showonce.look.More
import com.zqh7y.showonce.look.Note
import com.zqh7y.showonce.look.Prompt
import com.zqh7y.showonce.look.Says
import com.zqh7y.showonce.look.Sends
import com.zqh7y.showonce.look.Strip
import com.zqh7y.showonce.look.Stripe
import com.zqh7y.showonce.look.TaskFace
import com.zqh7y.showonce.look.Tick
import com.zqh7y.showonce.look.Tiles
import com.zqh7y.showonce.look.Type
import com.zqh7y.showonce.look.Writing
import com.zqh7y.showonce.look.pause
import com.zqh7y.showonce.tokens.TokensNow
import java.time.LocalDate
import com.zqh7y.showonce.service.R as ServiceR

/**
 * The chat: one page, the newest at the bottom next to the thumb. The slime sits on the writing field, and when there is
 * nothing to talk about, in the middle of the page with the tasks around it.
 * @param messages the oldest first.
 * @param today for the times between the messages.
 * @param face what is shown of a task, or null when the task is gone.
 * @param film the steps of a task as pictures, or null when it isn't the same task any more.
 * @param watches a show is going on right now.
 * @param typed only for pictures of the page.
 * @param head what stands at the top. @param recent all tasks, the one that was used last first.
 * @param isNew nothing was said here yet, so the main screen stands here.
 * @param finish the button at the writing field ends the show, here as everywhere else.
 */
@Composable
fun ChatPage(
    messages: List<Message>,
    today: LocalDate,
    words: ChatWords,
    face: (TaskName) -> TaskFace?,
    film: (Body.Steps) -> Film? = { null },
    watches: Boolean = false,
    typed: String = "",
    finish: () -> Unit = {},
    head: Head? = null,
    recent: List<TaskName> = emptyList(),
    isNew: Boolean = false,
    tell: (Event) -> Unit,
) {
    val list = rememberLazyListState()
    val text = rememberTextFieldState(typed)
    val newest = messages.lastOrNull()?.id
    // Whatever came last is what counts now, wherever somebody was reading.
    var follows by remember { mutableStateOf(true) }
    LaunchedEffect(newest) {
        follows = true
        list.requestScrollToItem(0)
    }
    val dragged by list.interactionSource.collectIsDraggedAsState()
    if (dragged) follows = false
    // Something may still grow or move under it, like the keyboard. It stays with the newest until somebody reads further up.
    LaunchedEffect(list) {
        snapshotFlow { follows && (list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0) }.collect { if (it) list.requestScrollToItem(0) }
    }
    val plain = LocalDensity.current.fontScale > MOST_LETTERS
    val now = remember(messages, isNew) { Scene.of(messages, isNew) }
    // The first page begins at its beginning, however big the letters are.
    val scene = if (plain && now !is Scene.Hello) Scene.Talk else now
    val told = messages.size - scene.folded
    val lastSteps = remember(messages) { messages.lastOrNull { it.body is Body.Steps }?.id }
    val places = remember { Places() }
    var writes by remember { mutableStateOf(false) }
    var pokes by remember { mutableIntStateOf(0) }
    var bite by remember { mutableStateOf<Bite?>(null) }
    var cheers by remember { mutableIntStateOf(0) }
    var glad by remember { mutableStateOf(false) }
    val before = remember { mutableStateOf(newest) }
    LaunchedEffect(newest) {
        val last = messages.lastOrNull()
        // Only what comes while somebody is in this chat, not what was there already when it was opened.
        val isNews = before.value != newest && messages.any { it.id == before.value }
        before.value = newest
        if (last == null || !isNews || !last.isGood) return@LaunchedEffect
        cheers++
        pokes++
        glad = true
        try {
            pause(GLAD)
        } finally {
            glad = false
        }
    }
    val awake = writes || text.text.isNotEmpty()
    Box(Modifier.fillMaxSize().imePadding().onGloballyPositioned(places::page)) {
        Column(Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth().fades(Color(Look.ink.page)),
                list,
                contentPadding = PaddingValues(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + TOP, bottom = SLIME),
                reverseLayout = true,
            ) {
                when (scene) {
                    Scene.Talk -> Unit

                    is Scene.Hello -> item(key = "hello") {
                        HelloScene(scene, words, today, Modifier.fillParentMaxSize(), if (plain) null else places::sits, tell)
                    }

                    is Scene.Home -> item(key = "home") {
                        val tasks = (recent.ifEmpty { scene.tasks }).mapNotNull(face)
                        HomeScene(scene, tasks, text.text.toString(), awake, Modifier.fillParentMaxSize(), places::sits, { t, at ->
                            bite =
                                Bite(t, at - places.page)
                        }, tell)
                    }
                }
                items(told, key = { messages[told - 1 - it].id }) { i ->
                    val at = told - 1 - i
                    val m = messages[at]
                    Column(Modifier.fillMaxWidth().padding(top = Look.between)) {
                        pause(messages.getOrNull(at - 1), m, today, words)?.let {
                            Note(it)
                            Air(Look.near)
                        }
                        MessageView(m, words, face, { b -> if (plain) null else film(b) }, plays = m.id == lastSteps, newest = m.id == newest, tell)
                    }
                }
            }
            SlimeInPage(places, middle = scene !is Scene.Talk && !plain && !awake, awake, pokes, letters = text.text.length, glad) { pokes++ }
            val does = when {
                text.text.isNotBlank() -> Sends.TEXT
                watches -> Sends.STOP
                else -> Sends.NOTHING
            }
            val focus = LocalFocusManager.current
            val menu = {
                focus.clearFocus()
                if (head == null) tell(Event.Did(Act.Open(Page.TASKS))) else head.menu()
            }
            val name = head?.name ?: recent.firstOrNull()?.name
            val daily = name?.let { stringResource(R.string.prompt_daily, it) }
            Prompt(
                text,
                stringResource(R.string.input_hint),
                does,
                stringResource(if (does == Sends.STOP) R.string.page_finish else R.string.page_send),
                Modifier.zIndex(1f).navigationBarsPadding().padding(start = FIELD_SIDE, end = FIELD_SIDE, bottom = 12.dp),
                Modifier.onGloballyPositioned(places::field),
                more = if (now is Scene.Hello) {
                    emptyList()
                } else {
                    listOfNotNull(
                        More(stringResource(R.string.home_record), More.Sign.RECORD) { tell(Event.Did(Act.Show)) },
                        // The sentence that does it is written for him. So he can change the time, and next time he knows how to say it.
                        daily?.let { More(stringResource(R.string.prompt_schedule), More.Sign.CLOCK) { text.setTextAndPlaceCursorAtEnd(it) } },
                    )
                },
                tasks = menu,
                wakes = { writes = it },
                caret = { places.caret = it },
            ) {
                if (does == Sends.STOP) {
                    finish()
                } else {
                    val said = text.text.trim().toString()
                    text.clearText()
                    tell(Event.Typed(said))
                }
            }
        }
        TopBar(menu = now !is Scene.Hello, head, tell)
        Sparks(cheers, places)
        Flies(bite, places) {
            bite = null
            pokes++
        }
    }
}

/** What goes away at the bottom does so softly. */
internal fun Modifier.fades(page: Color) = drawWithContent {
    drawContent()
    val high = 24.dp.toPx()
    drawRect(Brush.verticalGradient(listOf(page.copy(alpha = 0f), page), size.height - high, size.height), Offset(0f, size.height - high))
}

/** What the time was, when there was a longer pause before this message. */
private fun pause(before: Message?, m: Message, today: LocalDate, words: ChatWords): String? = when {
    before != null && m.at - before.at < PAUSE_MILLIS -> null
    words.dayOf(m.at) != today -> words.moment(m.at, today)
    before == null -> null
    else -> words.time(m.at)
}

@Composable
private fun MessageView(
    m: Message,
    words: ChatWords,
    face: (TaskName) -> TaskFace?,
    film: (Body.Steps) -> Film?,
    plays: Boolean,
    newest: Boolean,
    tell: (Event) -> Unit,
) {
    val on = words.dayOf(m.at)
    // Reads out what is new, without anybody having to look for it.
    val said = if (newest && m.who == Who.APP) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier
    when (val b = m.body) {
        is Body.Said -> Said(b, words, on, said, tell)

        is Body.Wrote -> Wrote(b.text)

        is Body.Stripes -> Column(said) { for (t in b.tasks) TaskInChat(t, face(t), tell) }

        is Body.Steps -> {
            val pick: ((Int) -> Unit)? = if (b.pick && m.isOpen) ({ line -> tell(Event.PressedLine(m.id, line)) }) else null
            val pictures = film(b)
            when {
                pictures == null -> StepList(b.lines.map(words::step), said, pick)
                pick != null -> Tiles(pictures.tiles, said.padding(top = Look.near)) { { pick(it) } }
                else -> Strip(pictures, plays, said)
            }
        }

        is Body.Strokes -> Column(said) { TokensLeft(TokensNow(b.left, b.of, b.fullAt), b.fullAt?.let(words::time)) }

        is Body.WeekDays -> if (m.isOpen) {
            Choices(Modifier.padding(Look.sides)) {
                for (day in words.week) Tick(words.short(day), day in b.days) { tell(Event.PressedDay(m.id, day)) }
            }
        } else if (b.days.isNotEmpty()) {
            Says(words.days(b.days))
        }
    }
    MessageChoices(m, words, on, tell)
}

@Composable
internal fun Said(b: Body.Said, words: ChatWords, on: LocalDate, modifier: Modifier, tell: (Event) -> Unit, align: TextAlign = TextAlign.Start) {
    val text = words.pieces(b.words, on).annotated { page -> tell(Event.Did(Act.Open(page))) }
    val color = if (b.small) Look.ink.soft else Look.ink.ink
    // Two links right under each other are hard to hit.
    Writing(text, if (b.small) Type.NOTE else Type.SAYS, modifier.padding(Look.sides).widthIn(max = Look.line), color, apart = b.small && text.hasLinks, align)
}

/** What can be picked. Once something is picked it is what the user said, and the rest is gone. */
@Composable
private fun MessageChoices(m: Message, words: ChatWords, on: LocalDate, tell: (Event) -> Unit) {
    if (m.choices.isEmpty()) return
    if (m.isOpen) {
        Air(Look.gap)
        Choices(Modifier.padding(Look.sides)) {
            m.choices.forEachIndexed { i, c -> Circled(words.say(c.word, on), acts = c.acts) { tell(Event.Chose(m.id, i)) } }
        }
    }
    val chosen = m.chosen?.let(m.choices::getOrNull) ?: return
    Air()
    Wrote(words.say(chosen.word, on))
}

@Composable
private fun Wrote(text: String) {
    val ink = Look.ink
    val said = stringResource(R.string.page_you_wrote, text)
    Box(Modifier.fillMaxWidth().padding(Look.sides), contentAlignment = Alignment.CenterEnd) {
        Box(Modifier.fillMaxWidth(MOST_WIDE).wrapContentWidth(Alignment.End)) {
            Writing(
                text,
                Type.WROTE,
                Modifier.background(Color(ink.mine), RoundedCornerShape(21.dp)).padding(horizontal = 16.dp, vertical = 9.dp).semantics {
                    contentDescription =
                        said
                },
            )
        }
    }
}

/** A task that is gone keeps its name, but nothing can be pressed: there is nothing the app could do. */
@Composable
private fun TaskInChat(t: TaskName, face: TaskFace?, tell: (Event) -> Unit) {
    if (face == null) return Writing(t.name, Type.TASK, Modifier.padding(Look.sides), color = Look.ink.soft)
    Stripe(
        face,
        runs = stringResource(ServiceR.string.choice_run),
        more = stringResource(R.string.more_of, t.name),
        run = { tell(Event.PressedTask(t.id)) },
        open = { tell(Event.Did(Act.Open(Page.TASK, t.id))) },
    )
}

private val AnnotatedString.hasLinks: Boolean get() = hasLinkAnnotations(0, length)

private fun List<Piece>.annotated(open: (Page) -> Unit): AnnotatedString = buildAnnotatedString {
    for (p in this@annotated) {
        val page = p.page
        if (page == null) {
            append(p.text)
        } else {
            withLink(LinkAnnotation.Clickable(page.name, underlined) { open(page) }) { append(p.text) }
        }
    }
}

private val underlined = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))
private const val MOST_WIDE = 0.82f

/** So long the slime is glad. */
private const val GLAD = 2_200L

/** So much room the bar at the top needs, and the slime on the writing field. */
private val TOP = 52.dp
private val SLIME = 56.dp

/** After such a pause the chat says what time it was. */
private const val PAUSE_MILLIS = 30 * 60 * 1000L
