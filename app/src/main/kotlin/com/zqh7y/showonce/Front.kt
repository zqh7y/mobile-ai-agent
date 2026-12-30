package com.zqh7y.showonce

import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.annotation.RawRes
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zqh7y.showonce.chat.Act
import com.zqh7y.showonce.chat.ChatWords
import com.zqh7y.showonce.chat.Chats
import com.zqh7y.showonce.chat.Event
import com.zqh7y.showonce.chat.GENERAL
import com.zqh7y.showonce.chat.Notes
import com.zqh7y.showonce.chat.Page
import com.zqh7y.showonce.chat.Report
import com.zqh7y.showonce.chat.TaskName
import com.zqh7y.showonce.data.Opening
import com.zqh7y.showonce.look.Circled
import com.zqh7y.showonce.look.Paper
import com.zqh7y.showonce.model.Theme
import com.zqh7y.showonce.pages.AgreePage
import com.zqh7y.showonce.pages.AppFace
import com.zqh7y.showonce.pages.ChatFace
import com.zqh7y.showonce.pages.ChatHands
import com.zqh7y.showonce.pages.ChatPage
import com.zqh7y.showonce.pages.FileFace
import com.zqh7y.showonce.pages.Films
import com.zqh7y.showonce.pages.Head
import com.zqh7y.showonce.pages.LineChoice
import com.zqh7y.showonce.pages.LoadPage
import com.zqh7y.showonce.pages.LockedPage
import com.zqh7y.showonce.pages.NoTouchPage
import com.zqh7y.showonce.pages.NotNowPage
import com.zqh7y.showonce.pages.PlansPage
import com.zqh7y.showonce.pages.PracticePage
import com.zqh7y.showonce.pages.ReadPage
import com.zqh7y.showonce.pages.ReportPage
import com.zqh7y.showonce.pages.SavePage
import com.zqh7y.showonce.pages.SettingsPage
import com.zqh7y.showonce.pages.TaskPage
import com.zqh7y.showonce.pages.TasksPage
import com.zqh7y.showonce.pages.TokensPage
import com.zqh7y.showonce.pages.WithMenu
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.phone.speakingHere
import com.zqh7y.showonce.phone.speech
import com.zqh7y.showonce.service.Doing
import com.zqh7y.showonce.service.Link
import com.zqh7y.showonce.talk.Faces
import com.zqh7y.showonce.tokens.Tier
import com.zqh7y.showonce.tokens.Tokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The page that is open, in the colours and the language the user chose. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Front(graph: AppGraph, activity: MainActivity) {
    val settings by graph.store.settings.collectAsStateWithLifecycle()
    val phone = LocalConfiguration.current
    val dark = when (settings.theme) {
        Theme.LIGHT -> false
        Theme.DARK -> true
        Theme.PHONE -> phone.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    }
    val locale = speech(settings.language)
    val context = LocalContext.current
    val speaking = remember(context, phone, locale) { context.speakingHere(locale) }
    LaunchedEffect(dark) { activity.bars(dark) }
    LaunchedEffect(settings.appLock) { activity.hide(settings.appLock) }
    CompositionLocalProvider(
        LocalContext provides speaking,
        LocalConfiguration provides speaking.resources.configuration,
        // The direction of what the app speaks, not of what the phone speaks.
        LocalLayoutDirection provides
            if (speaking.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL) LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
        Paper(if (dark) Ink.DARK else Ink.LIGHT) {
            val opening by graph.store.opening.collectAsStateWithLifecycle()
            val open by graph.lock.isOpen.collectAsStateWithLifecycle()
            // Nothing is shown before it is clear whether it may be shown.
            val how = opening?.how ?: return@Paper
            when {
                how == Opening.How.NOT_NOW -> {
                    val notDeleted by graph.notDeleted.collectAsStateWithLifecycle()
                    NotNowPage(notDeleted, graph::again, graph::startOver)
                }

                settings.appLock && !open -> Locked(activity)

                else -> Pages(graph, activity)
            }
        }
    }
}

@Composable
private fun Locked(activity: MainActivity) {
    val title = stringResource(R.string.app_name)
    LaunchedEffect(Unit) { activity.askLock(title) }
    LockedPage { activity.askLock(title) }
}

@Composable
private fun Pages(graph: AppGraph, activity: MainActivity) {
    val stack by graph.places.stack.collectAsStateWithLifecycle()
    val place = stack.last()
    val context = LocalContext.current
    val words = remember(context, graph.phone.hours24) { ChatWords(context, graph.phone.hours24) }
    // Whoever comes back to a page finds it where he left it.
    val kept = rememberSaveableStateHolder()
    fun back() {
        val left = graph.places.back() ?: return
        kept.removeState(left.key)
        // Going away is not a yes.
        if (left.page == Page.DISCLOSURE) graph.tell(Event.Decided(false))
        if (left.page == Page.SAVE || left.page == Page.LOAD) graph.files.begin()
    }
    BackHandler(stack.size > 1) { back() }
    kept.SaveableStateProvider(place.key) { Shown(graph, activity, place, words, ::back) }
}

@Composable
private fun Shown(graph: AppGraph, activity: MainActivity, place: Place, words: ChatWords, back: () -> Unit) {
    val tasks by graph.store.tasks.collectAsStateWithLifecycle()
    val plans by graph.store.plans.collectAsStateWithLifecycle()
    val chat by graph.talk.chat.collectAsStateWithLifecycle()
    val settings by graph.store.settings.collectAsStateWithLifecycle()
    val today = graph.clock.here().toLocalDate()
    val context = LocalContext.current
    val faces = remember(words) { Faces(context, words) }
    fun plan(id: String) = plans.firstOrNull { it.taskId == id }
    fun open(page: Page) = graph.places.open(page)
    when (place.page) {
        Page.CHAT -> {
            val doing by Link.doing.collectAsStateWithLifecycle()
            val all = chat ?: return
            val here = all.memory.open
            val messages = remember(all) { Chats.messages(all, here) }
            // Back closes the keyboard first. The chat may have changed while it was open, and the phone asks the newest one first.
            BackHandler(here != GENERAL && !WindowInsets.isImeVisible) { graph.chats.open(GENERAL) }
            val lines by graph.chats.all.collectAsStateWithLifecycle()
            val asks by graph.chats.asks.collectAsStateWithLifecycle()
            val deleted by graph.chats.deleted.collectAsStateWithLifecycle()
            val chats = lines.map { ChatFace(it.id, it.name, it.app, it.taskId != null, calls = it.id != here && (it.isNew || asks?.chat == it.id)) }
            val hands = remember(graph) {
                ChatHands(
                    open = graph.chats::open,
                    new = graph.chats::new,
                    rename = graph.chats::rename,
                    steps = { graph.places.open(Page.TASK, it) },
                    delete = graph.chats::delete,
                    undo = graph.chats::undo,
                    settings = { graph.places.open(Page.SETTINGS) },
                )
            }
            WithMenu(chats, here, deleted?.let { it.name.orEmpty() }, hands) { menu ->
                val now = chats.firstOrNull { it.id == here }
                ChatPage(
                    messages,
                    today,
                    words,
                    face = { t -> tasks.firstOrNull { it.id == t.id }?.let { faces.of(it, plan(it.id), today) } },
                    film = { b -> tasks.firstOrNull { it.id == b.taskId }?.let { t -> Films.of(t, b.lines) { words.step(it) } } },
                    watches = doing == Doing.WATCHING,
                    finish = { Link.service.value?.finishShow() },
                    head = Head(now?.name, now?.app, chats.any { it.calls }, menu),
                    recent = lines.mapNotNull { l -> l.taskId?.let { TaskName(it, l.name.orEmpty()) } },
                    isNew = here != GENERAL,
                    tell = graph::tell,
                )
            }
        }

        Page.PRACTICE -> PracticePage(real = { graph.tell(Event.Did(Act.GoReal)) }, settings.vibrate, done = { graph.tell(Event.Practised) })

        Page.DISCLOSURE -> AgreePage(agree = {
            graph.places.back()
            graph.tell(Event.Decided(true))
        }, leave = back)

        Page.WHAT_I_SEE -> AgreePage(agree = null, leave = back)

        Page.TASKS -> TasksPage(
            tasks.map { faces.of(it, plan(it.id), today) },
            run = { graph.tell(Event.PressedTask(it)) },
            open = { graph.places.open(Page.TASK, it) },
            new = { graph.tell(Event.Did(Act.Show)) },
            back = back,
        )

        Page.TASK -> {
            val task = tasks.firstOrNull { it.id == place.taskId }
            // It was deleted, or it never was.
            if (task == null) return LaunchedEffect(place) { back() }
            val runs by remember(task.id) { graph.store.runs(task.id, LAST_RUNS) }.collectAsStateWithLifecycle(emptyList())
            TaskPage(
                faces.of(task, plan(task.id), today),
                faces.steps(task, today) { graph.tell(Event.Did(it)) },
                runs.map { faces.run(it, today) },
                // The yellow one is at the thumb already.
                choices = Notes.choices(task, plan(task.id)).filterNot {
                    it.acts
                }.map { c -> LineChoice(words.say(c.word, today)) { graph.tell(Event.Did(c.act)) } },
                run = { graph.tell(Event.PressedTask(task.id)) },
                back = back,
                film = remember(task, words) { Films.of(task) { words.step(it) } },
            )
        }

        Page.TOKENS -> {
            val tokens by graph.store.tokens.collectAsStateWithLifecycle()
            val now = Tokens.now(tokens, graph.shop.tier, graph.facts.moment)
            val shelf by graph.shop.shelf.collectAsStateWithLifecycle()
            val plans = { graph.tell(Event.Did(Act.Open(Page.PLANS))) }.takeIf { shelf.prices.isNotEmpty() }
            TokensPage(now, now.fullAt?.let(words::time), plans, back)
        }

        Page.SETTINGS -> {
            val service by Link.service.collectAsStateWithLifecycle()
            val notDeleted by graph.notDeleted.collectAsStateWithLifecycle()
            val settings by graph.store.settings.collectAsStateWithLifecycle()
            SettingsPage(
                settings,
                graph.phone.version,
                stringResource(R.string.legal_rights),
                activity.canLock,
                isOn = service != null,
                notDeleted = notDeleted,
                turn = { on -> graph.tell(if (on) Event.Did(Act.TurnOn) else Event.TurnedOff) },
                change = { new -> graph.talk.then { graph.store.change { settings { new } } } },
                go = ::open,
                deleteAll = graph::deleteEverything,
                back = back,
            )
        }

        Page.NO_TOUCH -> {
            val settings by graph.store.settings.collectAsStateWithLifecycle()
            val apps by produceState(emptyList<AppFace>()) { value = withContext(Dispatchers.IO) { graph.phone.apps() } }
            NoTouchPage(apps, settings.noTouch, change = { app, never ->
                graph.talk.then { graph.store.change { settings { it.copy(noTouch = if (never) it.noTouch + app else it.noTouch - app) } } }
            }, back = back)
        }

        Page.TERMS -> Read(R.raw.terms, back)

        Page.PRIVACY -> Read(R.raw.privacy, back)

        Page.ACCESSIBILITY -> Read(R.raw.accessibility, back)

        Page.LICENCES -> Read(R.raw.licences, back)

        Page.CONTACT -> Read(R.raw.contact, back) {
            val mail = stringResource(R.string.contact_email)
            if (mail.isNotEmpty()) Circled(stringResource(R.string.contact_write)) { activity.go(Intent(Intent.ACTION_SENDTO, "mailto:$mail".toUri())) }
        }

        Page.REPORT -> {
            val text by produceState("") {
                val phone = Report.Phone(graph.phone.version, "${Build.VERSION.RELEASE} (${Build.VERSION.SDK_INT})", "${Build.MANUFACTURER} ${Build.MODEL}")
                value = Report.of(phone, graph.store.tasks.value, graph.lastRuns())
            }
            ReportPage(text, share = activity::share, back = back)
        }

        Page.PLANS -> {
            val shelf by graph.shop.shelf.collectAsStateWithLifecycle()
            fun did(act: Act) = graph.tell(Event.Did(act))
            PlansPage(
                shelf,
                plus = { did(Act.Buy(Tier.PLUS)) },
                forever = { did(Act.Buy(Tier.FOREVER)) },
                restore = { did(Act.Restore) },
                cancel = { did(Act.OpenSubscriptions) },
                terms = { open(Page.TERMS) },
                back = back,
            )
        }

        Page.SAVE -> {
            val saving by graph.files.saving.collectAsStateWithLifecycle()
            SavePage(tasks.size, SHORTEST_PASSWORD, saving, save = { graph.files.save(it, activity::pickPlace) }, back = back)
        }

        Page.LOAD -> {
            val found by graph.files.found.collectAsStateWithLifecycle()
            val file = remember(found, faces) {
                FileFace(found.tasks.map { t -> faces.of(t, null, today) to faces.all(t) }, found.leftOut)
            }
            LoadPage(found.state, file, activity::pickFile, graph.files::open, graph.files::take, back)
        }
    }
}

@Composable
private fun Read(@RawRes id: Int, back: () -> Unit, more: @Composable () -> Unit = {}) {
    val resources = LocalResources.current
    val text = remember(resources, id) { resources.openRawResource(id).bufferedReader().use { it.readText() } }
    ReadPage(text, back, more)
}

private const val LAST_RUNS = 5

/** Shorter ones can be tried out by a computer. */
private const val SHORTEST_PASSWORD = 8
