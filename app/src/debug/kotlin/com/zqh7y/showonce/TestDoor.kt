package com.zqh7y.showonce

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Debug
import android.os.SystemClock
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
import com.zqh7y.showonce.model.SoFar
import com.zqh7y.showonce.model.Speed
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.service.Host
import com.zqh7y.showonce.service.Link
import com.zqh7y.showonce.service.ServiceSettings
import com.zqh7y.showonce.service.read.ScreenReader
import com.zqh7y.showonce.service.words.StepWords
import com.zqh7y.showonce.tokens.Repeat
import com.zqh7y.showonce.tokens.TimePlan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.File

/**
 * The way in for the test scripts: `adb shell am broadcast -n com.zqh7y.showonce/.TestDoor -a show`. Answers are files
 * in `files/door/`. This class is not in the finished app, and `verify` checks that.
 */
class TestDoor : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val dir = File(context.filesDir, "door").apply { mkdirs() }
        if (intent.action == "plan" || intent.action == "ran") return times(context, intent, dir)
        val service = Link.service.value
        if (service == null) {
            File(dir, "answer.txt").writeText("no service\n")
            return
        }
        val old = Link.host as? DoorHost
        val host = old ?: DoorHost(context.applicationContext, dir).also { Link.host = it }
        when (intent.action) {
            "show" -> {
                File(dir, "steps.txt").delete()
                host.hiding = intent.getStringExtra("hiding")?.split(",")?.toSet().orEmpty()
                // One line for everything that was noticed. Can be played again on the PC.
                val signs = File(dir, "signs.jsonl").apply { delete() }
                service.show(ShowRequest("door", intent.getBooleanExtra("home", true)), Way.valueOf(intent.getStringExtra("way") ?: "BOTH")) { s ->
                    if (s is Sign) signs.appendText(json.encodeToString(s) + "\n")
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
     * "plan" gives the first task a time in some minutes, "ran" tells what ran and what the chat says.
     */
    private fun times(context: Context, intent: Intent, dir: File) {
        val graph = (context.applicationContext as App).graph
        val working = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            graph.store.open()
            if (intent.action == "plan") {
                val t = graph.store.tasks.value.first()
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
    }
}
