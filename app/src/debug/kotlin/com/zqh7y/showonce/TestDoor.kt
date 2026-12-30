package com.zqh7y.showonce

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Debug
import android.os.Process
import android.os.SystemClock
import com.zqh7y.showonce.billing.FakeCounter
import com.zqh7y.showonce.brain.Groups
import com.zqh7y.showonce.brain.Sentences
import com.zqh7y.showonce.brain.run.RunEffect
import com.zqh7y.showonce.brain.run.RunEvent
import com.zqh7y.showonce.brain.run.RunRequest
import com.zqh7y.showonce.brain.run.RunResult
import com.zqh7y.showonce.brain.watch.ShowRequest
import com.zqh7y.showonce.brain.watch.Shown
import com.zqh7y.showonce.brain.watch.Sign
import com.zqh7y.showonce.brain.watch.Way
import com.zqh7y.showonce.chat.Act
import com.zqh7y.showonce.chat.Answer
import com.zqh7y.showonce.chat.Choice
import com.zqh7y.showonce.chat.Edits
import com.zqh7y.showonce.chat.Event
import com.zqh7y.showonce.chat.Page
import com.zqh7y.showonce.chat.Questions
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Speed
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TaskState
import com.zqh7y.showonce.service.Doing
import com.zqh7y.showonce.service.Host
import com.zqh7y.showonce.service.Link
import com.zqh7y.showonce.service.ServiceSettings
import com.zqh7y.showonce.service.read.ScreenReader
import com.zqh7y.showonce.service.watch.Asks
import com.zqh7y.showonce.service.words.StepWords
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.Tier
import com.zqh7y.showonce.tokens.TimePlan
import com.zqh7y.showonce.tokens.TokenState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put
import java.io.File

/**
 * The way in for the test scripts: `adb shell am broadcast -n com.zqh7y.showonce/.TestDoor -a show`. Answers are files
 * in `files/door/`. This class is not in the finished app, and `verify` checks that.
 */
class TestDoor : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val dir = File(context.filesDir, "door").apply { mkdirs() }
        if (intent.action == "plan" || intent.action == "ran") return times(context, intent, dir)
        if (intent.action in Inside.actions) return inside(context, intent, dir)
        val service = Link.service.value
        if (service == null) {
            File(dir, "answer.txt").writeText("no service\n")
            return
        }
        val old = Link.host as? DoorHost
        val host = old ?: DoorHost(context.applicationContext, dir).also {
            own = Link.host
            Link.host = it
        }
        when (intent.action) {
            "show" -> {
                File(dir, "steps.txt").delete()
                host.hiding = intent.getStringExtra("hiding")?.split(",")?.toSet().orEmpty()
                // One line for everything that was noticed. Can be played again on the PC.
                val signs = File(dir, "signs.jsonl").apply { delete() }
                service.show(ShowRequest("door", intent.getBooleanExtra("home", true)), Way.valueOf(intent.getStringExtra("way") ?: "BOTH")) { s ->
                    if (s is Sign) signs.appendText(json.encodeToString(s) + "\n")
                    // Nobody is there to answer. The show goes on until somebody does.
                    if (s is Asks) File(dir, "steps.txt").writeText("ASKS ${s.names.joinToString()}\n")
                }
            }

            "done" -> service.finishShow()

            "run" -> {
                File(dir, "result.txt").delete()
                host.speed = Speed.valueOf(intent.getStringExtra("speed") ?: "FAST")
                val t = json.decodeFromString<Task>(File(dir, intent.getStringExtra("task") ?: "task.json").readText())
                val log = File(dir, "run.txt").apply { delete() }
                service.run(RunRequest(t.copy(hasRun = !intent.getBooleanExtra("first", false)), counted = true)) { log.appendText(short(it) + "\n") }
            }

            "stop" -> service.stop()

            // Saves what the brain would see right now. That is how pages of real apps get into the tests on the PC.
            "look" -> {
                val working = goAsync()
                Thread {
                    val forget = { service.serviceInfo = service.serviceInfo }
                    val seen = ScreenReader(service, SystemClock::elapsedRealtime, forget).read()
                    File(dir, "look.json").writeText(json.encodeToString(seen.screen))
                    File(dir, "look.txt").writeText("hides=${seen.hides} late=${seen.late} split=${seen.split} millis=${seen.until - seen.at}\n")
                    working.finish()
                }.start()
            }

            "state" -> File(dir, "state.txt").writeText(
                "doing ${service.doing} events ${service.events} screens ${service.screensRead} heapKb ${Debug.getNativeHeapAllocatedSize() / 1024}\n",
            )
        }
    }

    /**
     * For what can only be tried from outside, because it ends the app: Android kills it, it is updated, the phone restarts.
     * "plan" gives the first task (or the one with this `id`) a time in some minutes, "ran" tells what ran and what the chat says.
     */
    private fun times(context: Context, intent: Intent, dir: File) {
        val graph = (context.applicationContext as App).graph
        val working = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            graph.store.open()
            if (intent.action == "plan") {
                val t = intent.getStringExtra("id")?.let(graph.store::task) ?: graph.store.tasks.value.first()
                val at = graph.clock.here().plusMinutes(intent.getIntExtra("minutes", 2).toLong())
                val plan = TimePlan(t.id, Repeat.DAILY, at.hour * 60 + at.minute, from = at.minusMinutes(1).toInstant().toEpochMilli())
                val saved = graph.store.change { keep(plan) }
                File(dir, "planned.txt").writeText("${t.name} ${at.hour}:${at.minute} saved=$saved\n")
            } else {
                val lines = graph.store.runs().first().map { "$it" } + graph.store.plans.value.map { "$it" }
                File(dir, "ran.txt").writeText(lines.joinToString("\n", postfix = "\n"))
            }
            working.finish()
        }
    }

    /** From here on the app works by itself again, with its own chat and its own memory. */
    private fun inside(context: Context, intent: Intent, dir: File) {
        if (Link.host is DoorHost) Link.host = own
        val working = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            Inside((context.applicationContext as App).graph, intent, dir).does()
            working.finish()
        }
    }

    /** Whole screens would be too long to read. */
    private fun short(x: Any): String = when (x) {
        is RunEvent.Looked -> x.look.screen.let { s ->
            "${x.now} Looked ${s.packageName} nodes=${s.nodes.size} hidden=${s.hidden} cut=${s.cut} ${s.windows.map {
                "${it.kind}:${it.packageName}"
            }} ${s.nodes.mapNotNull { it.text ?: it.description }.take(8)}"
        }

        is RunEffect.Act -> "Act ${x.action} step=${x.step?.id} ring=${x.ring}"

        is RunEvent.Start -> "${x.now} Start"

        is RunEffect.Save -> "Save"

        is RunEffect.Ask -> "Ask ${x.question::class.simpleName}"

        is Sign.Seen -> "${x.at} Seen ${x.screen.packageName}"

        else -> "$x".take(300)
    }

    private class DoorHost(private val context: Context, private val dir: File) : Host {
        var speed = Speed.FAST
        var hiding: Set<String> = emptySet()

        override fun settings() = ServiceSettings(speed = speed, hiding = hiding)
        override fun texts(): Context = context

        override fun shown(r: Shown) {
            val (steps, groups) = Groups.group(r.steps)
            val t = Task("door", "Door", steps, groups, salt = "door")
            File(dir, "task.json").writeText(json.encodeToString(t))
            val words = StepWords(context)
            val lines = Sentences.of(t).joinToString("\n", transform = words::of)
            File(dir, "steps.txt").writeText("${r.end}\n$lines\n")
        }

        override fun ran(request: RunRequest, r: RunResult) = File(dir, "result.txt").writeText("$r\n")
        override fun learned(t: Task) = File(dir, "learned.json").writeText(json.encodeToString(t))
        override fun goesOut(far: SoFar, saved: () -> Unit) = saved()
        override fun hides(packageName: String) = File(dir, "hides.txt").appendText("$packageName\n")
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }

        /** The host of the app, while a [DoorHost] stands in its place. */
        var own: Host? = null
    }
}

/**
 * The app as it is, with its own chat, memory and service, for `tools/killed-test.py` and `ErrorsTest`. Whatever is told here
 * goes the same way as a press of the user or a word of the phone.
 */
private class Inside(private val graph: AppGraph, private val intent: Intent, private val dir: File) {
    private fun word(name: String): String = intent.getStringExtra(name).orEmpty()

    suspend fun does() {
        graph.store.open()
        // Dies so many milliseconds after it began with this.
        intent.getIntExtra("dies", -1).let { if (it >= 0) end(it.toLong()) }
        when (intent.action) {
            "keep" -> keep()
            "forget" -> graph.store.change { forget(word("id")) }
            "tell" -> tell()
            "say" -> File(dir, "say.json").writeText("${say()}")
            "save" -> graph.files.save(word("password")) { graph.files.put(Uri.fromFile(File(dir, word("file")))) }
            "load" -> load()
            "take" -> graph.files.take()
            "die" -> die()
            "shop" -> shop()
        }
    }

    /** The task that was shown through the door becomes one of the app, as if it had been shown in the app. */
    private suspend fun keep() {
        val shown = json.decodeFromString<Task>(File(dir, intent.getStringExtra("task") ?: "task.json").readText())
        val now = graph.clock.wall()
        val state = if (intent.getBooleanExtra("ran", true)) TaskState.WORKS else TaskState.UNTESTED
        val t = shown.copy(id = word("id"), name = word("name"), created = now, changed = now, hasRun = state == TaskState.WORKS, state = state)
        graph.store.change {
            keep(free(t, now))
            // Whoever comes through this door has read the page about it.
            settings { if (it.agreedAt > 0) it else it.copy(agreedAt = now) }
            tokens { TokenState() }
        }
    }

    /** After a show the chat asks once if a button costs something. No task of a test pays, so the answer is no. */
    private fun free(t: Task, now: Long): Task {
        val open = Questions.doubts(t, t.steps.mapTo(HashSet()) { it.id })
        val ask = open.ask.firstOrNull() ?: return t
        return Edits.answer(open.task, ask.stepId, Answer.COSTS_NOTHING, now) ?: t
    }

    private suspend fun tell() {
        val text = word("text")
        when (word("what")) {
            "page" -> graph.places.open(Page.valueOf(text))

            "show" -> graph.talk.told(Event.Did(Act.Show))

            "finish" -> Link.service.value?.finishShow()

            "stop" -> Link.service.value?.stop()

            "run" -> {
                graph.talk.told(Event.PressedTask(text))
                // Before the first message it asks once more.
                if (Link.doing.value == Doing.NOTHING) choose { it.act == Act.Run(text) }
            }

            "type" -> graph.talk.told(Event.Typed(text))

            "choose" -> choose { it.word.text.name == text }
        }
    }

    /** Presses this under the newest message that has it. */
    private suspend fun choose(which: (Choice) -> Boolean) {
        val m = graph.talk.chat.value?.messages.orEmpty().lastOrNull { it.isOpen && it.choices.any(which) } ?: return
        graph.talk.told(Event.Chose(m.id, m.choices.indexOfFirst(which)))
    }

    /** Everything the app knows, out of its own file, and what it is doing. */
    private suspend fun say(): JsonObject = buildJsonObject {
        val store = graph.store
        val service = Link.service.value
        put("pid", Process.myPid())
        put("on", service != null)
        put("doing", "${Link.doing.value}")
        put("pressed", service?.pressed ?: 0)
        put("trouble", service?.trouble?.stackTraceToString().orEmpty())
        put("opening", "${store.opening.value?.how}")
        put("tasks", JsonArray(store.tasks.value.map { json.encodeToJsonElement(it) }))
        put("plans", JsonArray(store.plans.value.map { JsonPrimitive("$it") }))
        put("tokens", "${store.tokens.value}")
        put("settings", "${store.settings.value}")
        put("runs", JsonArray(store.runs(newest = MANY).first().map { json.encodeToJsonElement(it) }))
        put("messages", JsonArray(store.messages(MANY).first().map { json.parseToJsonElement(it.content) }))
        put("running", "${store.running()}")
        put("saving", graph.files.saving.value.name)
        put("found", graph.files.found.value.state.name)
        put("foundTasks", graph.files.found.value.tasks.size)
    }

    /** Without a password the user has to type it. */
    private fun load() {
        graph.files.begin()
        graph.files.picked(Uri.fromFile(File(dir, word("file"))))
        if (word("password").isNotEmpty()) graph.files.open(word("password"))
    }

    /**
     * The app dies around the message with the number `nth`: "before" when the note about it is saved and it isn't out yet,
     * "after" so many `millis` after it was pressed.
     */
    private fun die() {
        val own = Link.host ?: return
        Link.host = LastWords(own, word("when") == "before", intent.getIntExtra("nth", 1), intent.getIntExtra("millis", 0).toLong())
    }

    private class LastWords(private val own: Host, private val before: Boolean, private val nth: Int, private val millis: Long) : Host by own {
        private var count = 0

        override fun goesOut(far: SoFar, saved: () -> Unit) {
            if (++count != nth) return own.goesOut(far, saved)
            own.goesOut(far) {
                val service = Link.service.value
                val pressed = service?.pressed
                if (before) Process.killProcess(Process.myPid())
                saved()
                Thread {
                    while (service?.pressed == pressed) Thread.sleep(1)
                    end(millis)
                }.start()
            }
        }
    }

    /** Google Play as it is on a bad day. "none" is a phone without anything bought. */
    private fun shop() {
        val counter = FakeCounter()
        when (word("how")) {
            "off" -> counter.owned = null
            "pending" -> counter.has(Tier.PLUS, paid = false)
        }
        graph.shop.counter = counter
        if (word("ask") == "restore") graph.shop.restore() else graph.shop.look()
    }

    companion object {
        val actions = setOf("keep", "forget", "tell", "say", "save", "load", "take", "die", "shop")
        private val json = Json { ignoreUnknownKeys = true }
        private const val MANY = 1_000

        /** Like Android when it needs the memory: nobody is asked, nothing is tidied up. */
        private fun end(millis: Long) = Thread {
            Thread.sleep(millis)
            Process.killProcess(Process.myPid())
        }.start()
    }
}
