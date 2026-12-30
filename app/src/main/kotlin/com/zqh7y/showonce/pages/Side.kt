package com.zqh7y.showonce.pages

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.zqh7y.showonce.R
import com.zqh7y.showonce.look.Circled
import com.zqh7y.showonce.look.Dots
import com.zqh7y.showonce.look.LocalStill
import com.zqh7y.showonce.look.Look
import com.zqh7y.showonce.look.Mood
import com.zqh7y.showonce.look.SlimeView
import com.zqh7y.showonce.look.Type
import com.zqh7y.showonce.look.WriteLine
import com.zqh7y.showonce.look.Writing
import com.zqh7y.showonce.look.appLook
import com.zqh7y.showonce.pen.Ink

/** One chat in the menu. @property app the package of its app. @property calls it has something the user hasn't seen, or a question. */
@Immutable
data class ChatFace(val id: String, val name: String?, val app: String?, val hasTask: Boolean, val calls: Boolean = false)

/** What can be done with the chats. */
class ChatHands(
    val open: (String) -> Unit,
    val new: () -> Unit,
    val rename: (String, String) -> Unit,
    val steps: (String) -> Unit,
    val delete: (String) -> Unit,
    val undo: () -> Unit,
    val settings: () -> Unit,
)

/**
 * The page with the menu of all chats behind it. The page moves aside to show it.
 * @param chats the main one first. @param here the one that is open. @param gone the name of the one that was just deleted.
 * @param out only for pictures: the menu is open at the beginning.
 * @param page gets what opens the menu.
 */
@Composable
fun WithMenu(
    chats: List<ChatFace>,
    here: String,
    gone: String?,
    hands: ChatHands,
    out: Boolean = false,
    page: @Composable (open: () -> Unit) -> Unit,
) {
    val ink = Look.ink
    var isOut by rememberSaveable { mutableStateOf(out) }
    val shift = if (LocalStill.current) {
        (if (isOut) 1f else 0f)
    } else {
        animateFloatAsState(
            if (isOut) 1f else 0f,
            spring(dampingRatio = 0.82f, stiffness = 260f),
            // The spring swings a little past its end, and a corner smaller than nothing ends the app.
        ).value.coerceAtLeast(0f)
    }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val focus = LocalFocusManager.current
    fun then(what: () -> Unit) = {
        isOut = false
        what()
    }
    Box(Modifier.fillMaxSize().background(Color(ink.mine))) {
        // Once it was open it stays, but nobody can see, hear or press it while it is away. So it comes back as it was left.
        var was by remember { mutableStateOf(isOut) }
        if (isOut) was = true
        if (was) Menu(chats, here, isOut, hands, ::then, Modifier.beside(shown = shift > 0f))
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                translationX = minOf(size.width * PART, WIDEST.toPx()) * shift * if (rtl) -1 else 1
                scaleX = 1 - 0.06f * shift
                scaleY = scaleX
                transformOrigin = TransformOrigin(if (rtl) 1f else 0f, 0.5f)
                shape = RoundedCornerShape(30.dp * shift)
                clip = shift > 0f
                shadowElevation = 14.dp.toPx() * shift
            }.background(Color(ink.page)),
        ) {
            page {
                // The keyboard would lie over the menu, and "back" would close it first.
                focus.clearFocus()
                isOut = true
            }
            if (isOut) {
                val close = stringResource(R.string.menu_close)
                Spacer(
                    Modifier.fillMaxSize().semantics {
                        contentDescription = close
                    }.clickable(remember { MutableInteractionSource() }, null, role = Role.Button) {
                        isOut =
                            false
                    },
                )
            }
        }
        if (gone != null) Gone(gone, hands.undo, Modifier.align(Alignment.BottomCenter))
        BackHandler(isOut) { isOut = false }
    }
}

@Composable
private fun Menu(chats: List<ChatFace>, here: String, awake: Boolean, hands: ChatHands, then: (() -> Unit) -> () -> Unit, modifier: Modifier) {
    val wanted = rememberTextFieldState()
    var shut by rememberSaveable { mutableStateOf(emptySet<String>()) }
    // The chat whose three dots were pressed.
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val none = stringResource(R.string.menu_no_app)
    val names = HashMap<String?, String?>()
    for (app in chats.mapNotNull { it.app }.distinct()) key(app) { names[app] = appLook(app).name }
    val said = wanted.text.trim().toString().lowercase()
    val main = chats.firstOrNull()
    val folders = chats.drop(1).filter { c -> said.isEmpty() || said in c.name.orEmpty().lowercase() || said in c.app?.let(names::get).orEmpty().lowercase() }
        .groupBy { it.app }.toList().sortedWith(compareBy({ it.first == null }, { names[it.first]?.lowercase() ?: it.first }))
    Column(modifier.statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            WriteLine(wanted, stringResource(R.string.tasks_search), Modifier.weight(1f), action = ImeAction.Search)
            val says = stringResource(R.string.menu_new)
            val touch = remember { MutableInteractionSource() }
            Box(
                Modifier.size(Look.finger).semantics { contentDescription = says }.clickable(touch, null, role = Role.Button, onClick = then(hands.new)),
                contentAlignment = Alignment.Center,
            ) { Plus() }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 16.dp)) {
            if (main != null && said.isEmpty()) Line(main, stringResource(R.string.menu_main), main.id == here, Type.CHOICE, then { hands.open(main.id) })
            for ((app, inside) in folders) {
                val its = app.orEmpty()
                val open = said.isNotEmpty() || its !in shut
                Folder(names[app] ?: app?.let(::short) ?: none, inside.size, open, awake) { shut = if (its in shut) shut - its else shut + its }
                val grows = if (LocalStill.current) Modifier else Modifier.animateContentSize()
                Column(Modifier.fillMaxWidth().then(grows).drip(Look.ink, inside.size)) {
                    if (open) {
                        for (c in inside) {
                            Hanging(c, c.id == here, then { hands.open(c.id) }) { picked = if (picked == c.id) null else c.id }
                            if (picked == c.id) Does(c, hands, then) { picked = null }
                        }
                    }
                }
            }
            if (folders.isEmpty()) {
                Writing(
                    stringResource(if (said.isEmpty()) R.string.menu_empty else R.string.menu_none_found),
                    Type.NOTE,
                    Modifier.padding(12.dp),
                    color = Look.ink.soft,
                )
            }
        }
        val settings = stringResource(R.string.settings_title)
        Line(null, settings, false, Type.NOTE, then(hands.settings), Modifier.padding(start = 14.dp, end = 6.dp))
    }
}

/** An app: a small slime that is awake while its chats are shown. */
@Composable
private fun Folder(name: String, count: Int, open: Boolean, awake: Boolean, press: () -> Unit) {
    val state = stringResource(if (open) R.string.page_open else R.string.page_closed)
    Row(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = Look.finger).semantics { stateDescription = state }
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = press).padding(start = 4.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SlimeView(if (open && awake) Mood.LOOKS else Mood.SLEEPS, SLIME, at = { Offset(0.2f, 0.7f) }, bare = true)
        Spacer(Modifier.width(11.dp))
        Writing(name, Type.CHOICE, Modifier.weight(1f), most = 2)
        Writing(count.toString(), Type.NOTE, color = Look.ink.soft)
    }
}

/** A chat hangs on the thin line under its app. */
@Composable
private fun Hanging(c: ChatFace, here: Boolean, open: () -> Unit, more: () -> Unit) {
    val name = c.name ?: stringResource(R.string.menu_new)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Line(c, name, here, Type.NOTE, open, Modifier.weight(1f).padding(start = 24.dp))
        Dots(stringResource(R.string.menu_more, name), on = Look.ink.mine, press = more)
    }
}

/** A pink drop marks the chat that is open, a pink dot at the end one that calls. */
@Composable
private fun Line(c: ChatFace?, name: String, here: Boolean, type: Type, press: () -> Unit, modifier: Modifier = Modifier) {
    val ink = Look.ink
    val calls = c?.calls == true
    val news = stringResource(R.string.menu_calls)
    Row(
        modifier.fillMaxWidth().defaultMinSize(minHeight = Look.finger).semantics {
            selected = here
            if (calls) stateDescription = news
        }.clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = press)
            .drawBehind {
                if (!here) return@drawBehind
                val x = if (layoutDirection == LayoutDirection.Rtl) size.width - 6.dp.toPx() else 6.dp.toPx()
                drawCircle(Color(ink.accent), 4.dp.toPx(), Offset(x, center.y))
            }.padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Writing(name, type, Modifier.weight(1f, fill = false), color = ink.ink, most = 2)
        if (calls) {
            Spacer(Modifier.width(8.dp))
            Spacer(Modifier.size(8.dp).background(Color(Ink.mix(ink.accent, ink.ink, 0.25f)), CircleShape))
        }
    }
}

@Composable
private fun Does(c: ChatFace, hands: ChatHands, then: (() -> Unit) -> () -> Unit, done: () -> Unit) {
    var names by remember { mutableStateOf(false) }
    Column(Modifier.padding(start = 40.dp, bottom = 8.dp)) {
        if (names) {
            val name = remember { TextFieldState(c.name.orEmpty()) }
            WriteLine(name, stringResource(R.string.menu_name)) {
                name.text.trim().toString().takeIf { it.isNotEmpty() && it != c.name }?.let { hands.rename(c.id, it) }
                done()
            }
        } else {
            Circled(stringResource(R.string.menu_rename)) { names = true }
            if (c.hasTask) Circled(stringResource(R.string.menu_steps), press = then { hands.steps(c.id) })
            Circled(stringResource(R.string.menu_delete)) {
                hands.delete(c.id)
                done()
            }
        }
    }
}

/** For a few seconds what was deleted can come back. */
@Composable
private fun Gone(name: String, undo: () -> Unit, modifier: Modifier) {
    val says = if (name.isEmpty()) stringResource(R.string.menu_gone) else stringResource(R.string.deleted, name)
    Row(
        modifier.navigationBarsPadding().imePadding().padding(
            start = 16.dp,
            end = 16.dp,
            bottom = 84.dp,
        ).background(Color(Ink.NIGHT), RoundedCornerShape(24.dp))
            .semantics { liveRegion = LiveRegionMode.Polite }.padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Writing(says, Type.CHOICE, Modifier.weight(1f, fill = false), color = Ink.ON_NIGHT, most = 3)
        Box(
            Modifier.defaultMinSize(Look.finger, Look.finger).clickable(
                remember {
                    MutableInteractionSource()
                },
                null,
                role = Role.Button,
                onClick = undo,
            ).padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) { Writing(stringResource(R.string.menu_undo), Type.CHOICE, color = Ink.DARK.slime) }
    }
}

@Composable
private fun Plus() {
    val ink = Look.ink
    Spacer(
        Modifier.size(18.dp).drawBehind {
            val line = 2.2.dp.toPx()
            drawLine(Color(ink.ink), Offset(center.x, line), Offset(center.x, size.height - line), line, StrokeCap.Round)
            drawLine(Color(ink.ink), Offset(line, center.y), Offset(size.width - line, center.y), line, StrokeCap.Round)
        },
    )
}

/** As wide as the page moves aside, and as high as the page. */
private fun Modifier.beside(shown: Boolean): Modifier = layout { it, space ->
    val p = it.measure(Constraints.fixed(minOf((space.maxWidth * PART).toInt(), WIDEST.roundToPx()), space.maxHeight))
    layout(p.width, p.height) { if (shown) p.placeRelative(0, 0) }
}.then(if (shown) Modifier else Modifier.clearAndSetSemantics {})

/** What hangs from a small slime: a thin line with a drop at its end. */
private fun Modifier.drip(ink: Ink, count: Int): Modifier = drawBehind {
    if (count == 0 || size.height < 1f) return@drawBehind
    val rtl = layoutDirection == LayoutDirection.Rtl
    val x = (4.dp + SLIME / 2).toPx().let { if (rtl) size.width - it else it }
    val wide = 2.5.dp.toPx()
    val end = size.height - 22.dp.toPx()
    if (end <= 0f) return@drawBehind
    drawRoundRect(Color(ink.slime), Offset(x - wide / 2, 0f), Size(wide, end), CornerRadius(wide))
    drawOval(Color(ink.slime), Offset(x - 3.5.dp.toPx(), end - 4.dp.toPx()), Size(7.dp.toPx(), 9.dp.toPx()))
}

/** For an app that isn't on this phone any more: "com.example.clock" is "Clock". */
private fun short(app: String): String = app.substringAfterLast('.').replaceFirstChar(Char::uppercase)

/** So much of the page the menu takes. */
private const val PART = 0.8f
private val WIDEST = 300.dp

private val SLIME = 23.dp
