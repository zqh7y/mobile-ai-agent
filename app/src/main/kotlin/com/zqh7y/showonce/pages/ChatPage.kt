package com.zqh7y.showonce.pages

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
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
import com.zqh7y.showonce.look.BlackDot
import com.zqh7y.showonce.look.Choices
import com.zqh7y.showonce.look.Circled
import com.zqh7y.showonce.look.Look
import com.zqh7y.showonce.look.Note
import com.zqh7y.showonce.look.Says
import com.zqh7y.showonce.look.Stripe
import com.zqh7y.showonce.look.Taken
import com.zqh7y.showonce.look.TaskFace
import com.zqh7y.showonce.look.Tick
import com.zqh7y.showonce.look.Type
import com.zqh7y.showonce.look.WriteLine
import com.zqh7y.showonce.look.Writing
import com.zqh7y.showonce.tokens.TokensNow
import java.time.LocalDate
import com.zqh7y.showonce.service.R as ServiceR

/**
 * The chat: one page, the newest at the bottom next to the thumb.
 * @param messages the oldest first.
 * @param today for the times between the messages.
 * @param face what stands on the stripe of a task, or null when the task is gone.
 * @param watches a show is going on right now.
 * @param typed only for pictures of the page.
 * @param finish the red dot ends the show, here as everywhere else.
 */
@Composable
fun ChatPage(
    messages: List<Message>,
    today: LocalDate,
    words: ChatWords,
    face: (TaskName) -> TaskFace?,
    watches: Boolean = false,
    typed: String = "",
    finish: () -> Unit = {},
    tell: (Event) -> Unit,
) {
    val list = rememberLazyListState()
    val newest = messages.lastOrNull()?.id
    // Whatever came last is what counts now, wherever somebody was reading.
    LaunchedEffect(newest) { list.requestScrollToItem(0) }
    // A stripe is only pulled across the page while its task is really being saved, not when somebody scrolls back to it.
    val old = remember { messages.mapTo(HashSet()) { it.id } }
    Column(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            list,
            contentPadding = PaddingValues(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(), bottom = Look.near),
            reverseLayout = true,
        ) {
            items(messages.size, key = { messages[messages.lastIndex - it].id }) { i ->
                val at = messages.lastIndex - i
                val m = messages[at]
                Column(Modifier.fillMaxWidth().padding(top = Look.between)) {
                    pause(messages.getOrNull(at - 1), m, today, words)?.let {
                        Note(it)
                        Air(Look.near)
                    }
                    MessageView(m, words, face, fresh = old.add(m.id), newest = m.id == newest, tell)
                }
            }
        }
        InputLine(typed, watches, finish, tell)
    }
}

/** What the time was, when there was a longer pause before this message. */
private fun pause(before: Message?, m: Message, today: LocalDate, words: ChatWords): String? = when {
    before != null && m.at - before.at < PAUSE_MILLIS -> null
    words.dayOf(m.at) != today -> words.moment(m.at, today)
    before == null -> null
    else -> words.time(m.at)
}

@Composable
private fun MessageView(m: Message, words: ChatWords, face: (TaskName) -> TaskFace?, fresh: Boolean, newest: Boolean, tell: (Event) -> Unit) {
    val on = words.dayOf(m.at)
    // Reads out what is new, without anybody having to look for it.
    val said = if (newest && m.who == Who.APP) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier
    when (val b = m.body) {
        is Body.Said -> {
            val text = b.words.let { w -> words.pieces(w, on).annotated { page -> tell(Event.Did(Act.Open(page))) } }
            val type = if (b.small) Type.NOTE else Type.SAYS
            val color = if (b.small) Look.ink.soft else Look.ink.ink
            // Two links right under each other are hard to hit.
            Writing(text, type, said.padding(Look.sides).widthIn(max = Look.line), color, apart = b.small && text.hasLinks)
        }

        is Body.Wrote -> Wrote(b.text)

        is Body.Stripes -> Column(said) {
            b.tasks.forEachIndexed { i, t ->
                if (i > 0) Air(Look.gap)
                TaskInChat(t, face(t), fresh && b.tasks.size == 1, tell)
            }
        }

        is Body.Steps -> {
            val pick: ((Int) -> Unit)? = if (b.pick && m.isOpen) ({ line -> tell(Event.PressedLine(m.id, line)) }) else null
            StepList(b.lines.map(words::step), said, pick)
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
    if (m.choices.isEmpty()) return
    Air(Look.near)
    Choices(Modifier.padding(Look.sides)) {
        m.choices.forEachIndexed { i, c ->
            val taken = when {
                m.isOpen -> Taken.OPEN
                m.chosen == i -> Taken.YES
                else -> Taken.NO
            }
            Circled(words.say(c.word, on), acts = c.acts, taken = taken) { tell(Event.Chose(m.id, i)) }
        }
    }
}

@Composable
private fun Wrote(text: String) {
    val said = stringResource(R.string.page_you_wrote, text)
    Box(Modifier.fillMaxWidth().padding(Look.sides), contentAlignment = Alignment.CenterEnd) {
        Writing(
            text,
            Type.WROTE,
            Modifier.fillMaxWidth(MOST_WIDE).wrapContentWidth(Alignment.End).semantics { contentDescription = said },
            align = TextAlign.End,
        )
    }
}

/** A task that is gone keeps its name, but not the yellow: there is nothing the app could do. */
@Composable
private fun TaskInChat(t: TaskName, face: TaskFace?, fresh: Boolean, tell: (Event) -> Unit) {
    if (face == null) return Writing(t.name, Type.TASK, Modifier.padding(Look.sides), color = Look.ink.soft)
    Stripe(
        face,
        runs = stringResource(ServiceR.string.choice_run),
        more = stringResource(R.string.more),
        fresh = fresh,
        run = { tell(Event.PressedTask(t.id)) },
        open = { tell(Event.Did(Act.Open(Page.TASK, t.id))) },
    )
}

@Composable
private fun InputLine(typed: String, watches: Boolean, finish: () -> Unit, tell: (Event) -> Unit) {
    val text = rememberTextFieldState(typed)
    val writes = text.text.isNotBlank()
    val send = {
        val said = text.text.trim().toString()
        text.clearText()
        if (said.isNotEmpty()) tell(Event.Typed(said))
    }
    Row(Modifier.padding(Look.sides).padding(vertical = Look.gap).navigationBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
        WriteLine(text, stringResource(R.string.input_hint), Modifier.weight(1f), action = ImeAction.Send, done = send)
        Spacer(Modifier.width(16.dp))
        val label = when {
            writes -> R.string.page_send
            watches -> R.string.page_finish
            else -> R.string.show_new
        }
        BlackDot(stringResource(label), sends = writes, watches = watches) {
            when {
                writes -> send()
                watches -> finish()
                else -> tell(Event.Did(Act.Show))
            }
        }
    }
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
private const val MOST_WIDE = 0.8f

/** After such a pause the chat says what time it was. */
private const val PAUSE_MILLIS = 30 * 60 * 1000L
