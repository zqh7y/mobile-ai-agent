package com.zqh7y.showonce.brain.run

import com.zqh7y.showonce.brain.Look
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Dot
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.Raw
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.Screen
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.WindowKind
import com.zqh7y.showonce.model.screen
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.hypot

/** What a finger does in a game. */
internal enum class Touch { TAP, TWO, HOLD, PULL }

/** Something that is drawn and that the phone knows nothing of. [x] and [y] are parts of the surface. */
internal class Spot(val name: String, val x: Float, val y: Float, val to: String, val takes: Long = 900, val by: Touch = Touch.TAP, val size: Float = 0.09f)

/** One page of the drawing. [nodes] are the few real things on it, as in a game with a bar of Android's own buttons. */
internal class Scene(vararg val spots: Spot, val nodes: ScreenBuilder.() -> Unit = {})

/** What the user shows, one thing after the other: the name of a [Spot], or of a real button after "!". */
internal class Game(
    val name: String,
    val scenes: Map<String, Scene>,
    val way: List<String>,
    val goal: String,
    val isWide: Boolean = false,
    /** What newer engines call their surface. */
    val called: String? = null,
)

/** What lies over the game on this day. */
internal enum class Over {
    NOTHING,

    /** A dialog of the phone's own making, like "Rate us". */
    DIALOG,

    /** The same in the window of the game. */
    SHEET,

    /** A small one that lies beside the places. */
    BESIDE,

    /** An advert over everything, and its cross comes late. */
    ADVERT,

    /** "Welcome back, Ann" slides in and leaves by itself. */
    WELCOME,

    /** A strip with an advert at the lower edge, on every day. */
    STRIP,

    /** Something to buy, from the shop of the phone. */
    PURCHASE,
}

internal class GameDay(
    val loads: Long = 8_000,
    /** How much longer everything in the game takes than on the day of the show. */
    val slower: Float = 1f,
    val over: Over = Over.NOTHING,
    /** After how many things it comes up. */
    val overAfter: Int = 0,
    val turnsAfter: Long = 1_200,
    /** The surface gets its size late, and until then it has another one. */
    val growsAfter: Long = 0,
    /** The phone lies the other way round, and the game stands. */
    val isAsleep: Boolean = false,
)

/**
 * A game as the phone sees it: one big surface, and nothing of what is drawn there. What the finger really meets is written down here:
 * [hits] in the right order, [wrong] for everything else that did something, and [lost] for a finger that met nothing.
 */
internal class GameWorld(val game: Game, val day: GameDay) : World() {
    var scene = "loading"
    private var openedAt = -1L
    private var freeAt = 0L
    private var overSince = -1L
    private var overGone = false
    private var firstTap = -1L
    val hits = ArrayList<String>()
    val wrong = ArrayList<String>()
    val lost = ArrayList<String>()
    val isThere: Boolean get() = scene == game.goal

    private fun isTurned(now: Long) = game.isWide && now - openedAt >= day.turnsAfter
    private fun width(now: Long) = if (isTurned(now)) 2_400 else 1_080
    private fun height(now: Long) = if (isTurned(now)) 1_080 else 2_400

    private fun settle(now: Long) {
        if (openedAt >= 0 && scene == "loading" && now - openedAt >= day.loads) scene = "start"
        val isTime = openedAt >= 0 && hits.size >= day.overAfter && (day.overAfter > 0 || now - openedAt > 2_500)
        if (day.over != Over.NOTHING && overSince < 0 && isTime) overSince = now
        if (day.over == Over.WELCOME && overSince >= 0 && now - overSince > 4_000) overGone = true
    }

    private fun isOver(now: Long): Boolean {
        settle(now)
        return overSince >= 0 && !overGone
    }

    override fun screen(now: Long): Screen {
        if (openedAt < 0) return home
        settle(now)
        val w = width(now)
        val h = height(now)
        if (isOver(now) && day.over == Over.PURCHASE) {
            return screen("com.android.vending", "Google Play", w, h) {
                text("50 gems")
                text("4,99 €")
                button("Buy")
            }
        }
        return screen(APP, game.name, w, h) {
            val end = if (now - openedAt < day.growsAfter) h * 8 / 10 else h
            group(box = Box(0, 0, w, h)) { node(Node(role = Role.GROUP, description = game.called, box = Box(0, 0, w, end))) }
            game.scenes[scene]?.nodes?.invoke(this)
            if (isOver(now)) over(w, h, now)
        }
    }

    private fun ScreenBuilder.over(w: Int, h: Int, now: Long) {
        val box = Box(w / 10, h / 4, w * 9 / 10, h * 3 / 4)
        fun inside() {
            text("Do you like the game?", box = Box(box.left + 20, box.top + 20, box.right - 20, box.top + 120))
            button("Rate", box = Box(box.left + 20, box.bottom - 140, box.centerX - 10, box.bottom - 20))
            button("Later", box = Box(box.centerX + 10, box.bottom - 140, box.right - 20, box.bottom - 20))
        }
        when (day.over) {
            Over.DIALOG -> window(title = null, box = box) { inside() }

            Over.SHEET -> group(box = Box(0, 0, w, h)) { inside() }

            Over.BESIDE -> group(box = Box(0, 0, w, h)) {
                text("New season", box = Box(w / 5, h * 2 / 5, w * 4 / 5, h * 2 / 5 + 90))
                button("Later", box = Box(w * 2 / 5, h / 2, w * 3 / 5, h / 2 + 100))
            }

            Over.ADVERT -> group(role = Role.WEB, box = Box(0, 0, w, h)) {
                text("Farm Kings", box = Box(40, h / 3, w - 40, h / 3 + 100))
                button("Install", box = Box(40, h * 8 / 10, w - 40, h * 8 / 10 + 140))
                if (now - overSince > 5_000) button("Close", box = Box(w - 130, 20, w - 20, 130))
            }

            Over.WELCOME -> window(WindowKind.OTHER, "com.google.android.gms", null, Box(40, 40, w - 40, 240)) {
                text("Welcome back, Ann", box = Box(80, 80, w - 80, 200))
            }

            Over.STRIP -> (if (game.scenes.keys.any { it.startsWith("!") }) 0 else h - 150).let { top ->
                group(box = Box(0, top, w, top + 150)) {
                    text("Farm Kings", box = Box(40, top + 20, w / 2, top + 120))
                    button("Install", box = Box(w * 3 / 4, top + 20, w - 20, top + 120))
                }
            }

            else -> Unit
        }
    }

    override fun act(a: Action, on: Screen, node: Int?, now: Long) {
        settle(now)
        val w = on.width
        val h = on.height
        when (a) {
            is Action.Open -> if (openedAt < 0) openedAt = now

            is Action.Press -> on.nodes[checkNotNull(node)].let { n ->
                val name = Look(on).face(node).name
                if (name in closes && isOver(now)) overGone = true else real(name, n.box, now)
            }

            is Action.PressPlace -> finger(
                a.x,
                a.y,
                if (a.twice) {
                    Touch.TWO
                } else if (a.stood != null) {
                    Touch.HOLD
                } else {
                    Touch.TAP
                },
                now,
            )

            is Action.SwipeOver -> a.way(w, h).let { finger(it.first().first / w, it.first().second / h, Touch.PULL, now) }

            else -> Unit
        }
    }

    fun back() {
        overGone = true
    }

    private fun real(name: String?, box: Box, now: Long) {
        val next = name?.let { game.scenes["!$it"] }
        when {
            next == null -> wrong += "real $name ${box.top}"
            now < freeAt -> lost += "!$name"
            else -> done("!$name", "!$name", 300, now)
        }
    }

    /** A finger on the surface, by the same rules for him and for the app. */
    fun finger(x: Float, y: Float, by: Touch, now: Long) {
        settle(now)
        if (isOver(now) && day.over != Over.WELCOME && day.over != Over.STRIP) {
            wrong += "on ${day.over}"
            return
        }
        val spots = game.scenes[scene]?.spots.orEmpty()
        val s = spots.filter { hypot(it.x - x, it.y - y) <= it.size }.minByOrNull { abs(it.x - x) + abs(it.y - y) }
        if (s == null || now < freeAt || now - openedAt < day.growsAfter || game.isWide && !isTurned(now)) {
            lost += "$scene ${s?.name}"
            return
        }
        val isTwo = by == Touch.TWO || firstTap >= 0 && now - firstTap <= 400
        firstTap = now
        if (s.by == Touch.TWO && !isTwo || s.by != Touch.TWO && s.by != by) {
            lost += "$scene ${s.name} by $by"
            return
        }
        firstTap = -1
        done(s.name, s.to, s.takes, now)
    }

    private fun done(name: String, to: String, takes: Long, now: Long) {
        if (game.way.getOrNull(hits.size) == name) hits += name else wrong += name
        scene = to
        freeAt = now + (takes * day.slower).toLong()
    }

    companion object {
        const val APP = "com.example.game"
        val closes = setOf("Later", "Close")
        val home = screen("com.home") { icon("Game") }
    }
}

/** Shows the way through the game like a person: he waits until he sees something, thinks for a moment, and presses. */
internal fun shownGame(game: Game, day: GameDay = GameDay(), thinks: Long = 1_100): Task {
    val w = GameWorld(game, day)
    val events = ArrayList<Raw>()
    var now = 1_000L
    var last: Screen? = null
    fun see() {
        val s = w.screen(now)
        if (s != last) events += RawScreen(now, s)
        last = s
    }
    fun rest(millis: Long) {
        val end = now + millis
        while (now < end) {
            see()
            now += 100
        }
        see()
    }
    see()
    w.act(Action.Open(GameWorld.APP, atStart = false), w.screen(now), null, now)
    rest(day.loads + thinks)
    for ((k, name) in game.way.withIndex()) {
        val s = w.screen(now)
        if (name.startsWith("!")) {
            val n = s.nodes.indices.first { Look(s).face(it).name == name.drop(1) }
            val b = s.nodes[n].box
            events += RawTouch(now, TouchKind.TAP, b.centerX, b.centerY)
            w.act(Action.Press(n, hold = false, byFinger = true), s, n, now)
            rest(300 + thinks)
            continue
        }
        val spot = game.scenes.getValue(w.scene).spots.first { it.name == name }
        // Nobody meets the middle.
        val x = ((spot.x + spot.size * 0.2f) * s.width).toInt()
        val y = ((spot.y - spot.size * 0.1f) * s.height).toInt()
        fun at(kind: TouchKind, millis: Long) = RawTouch(now, kind, x, y, x, y, millis)
        when (spot.by) {
            Touch.TAP -> events += at(TouchKind.TAP, 70)

            // The glass doesn't wait for a second one in a game, so there are two.
            Touch.TWO -> {
                events += at(TouchKind.TAP, 70)
                w.finger(x.toFloat() / s.width, y.toFloat() / s.height, Touch.TAP, now)
                now += 220
                events += at(TouchKind.TAP, 70)
            }

            Touch.HOLD -> events += at(TouchKind.HOLD, 1_600)

            Touch.PULL -> events += RawTouch(now, TouchKind.MOVE, x, y, x + s.width / 4, y + s.height / 10, 520, via = listOf(Dot(x + s.width / 5, y)))
        }
        w.finger(x.toFloat() / s.width, y.toFloat() / s.height, spot.by, now)
        check(w.hits.size == k + 1) { "the show of ${game.name} went wrong at $name: ${w.wrong} ${w.lost}" }
        rest(spot.takes + thinks)
    }
    val context = ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 27))
    return Task("t", game.name, StepMaker.makeSteps(events, context, WordHash("m")), salt = "m", hasRun = true)
}

/** What he found when he came back. */
internal class Played(val world: GameWorld, val phone: FakePhone, val result: RunResult) {
    val isRight get() = world.isThere && world.wrong.isEmpty() && world.hits == world.game.way
    val isAsked get() = phone.questions.isNotEmpty() || phone.turns.isNotEmpty()

    /** It says that it is done, and it isn't. */
    val isLie get() = result is RunResult.Done && !isRight && !isAsked && result.notes.isEmpty()

    override fun toString() = "hits ${world.hits} wrong ${world.wrong} lost ${world.lost} asked ${phone.questions.map { it::class.simpleName }} " +
        "turns ${phone.turns.size} ${result::class.simpleName} ${result.notes.map { it::class.simpleName }} at ${world.scene} after ${result.millis}"
}

/** He closes what lies over the game when he is asked, tells the truth, and stops when nobody asks him anything he can do. */
internal fun played(game: Game, task: Task, day: GameDay): Played {
    val world = GameWorld(game, day)
    val phone = FakePhone(world)
    phone.isGame = { true }
    fun close(p: FakePhone): List<RunEvent> {
        // He waits for the cross of the advert, and leaves the shop with "back".
        if (day.over == Over.ADVERT) p.now += 6_000
        if (day.over == Over.PURCHASE) return emptyList<RunEvent>().also { world.back() }
        val s = world.screen(p.now)
        val name = GameWorld.closes.firstOrNull { c -> s.nodes.indices.any { Look(s).face(it).name == c } }
        return if (name == null) emptyList() else listOf(p.user(name))
    }
    phone.onAsk = { q, p ->
        when (q) {
            is Question.DidItWork -> listOf(RunEvent.Answered(world.isThere, p.now))
            is Question.Popup, is Question.Show -> close(p)
            else -> emptyList()
        }
    }
    val r = phone.run(task)
    return Played(world, phone, r)
}
