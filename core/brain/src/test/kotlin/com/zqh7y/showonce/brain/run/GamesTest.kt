package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.brain.ShowContext
import com.zqh7y.showonce.brain.StepMaker
import com.zqh7y.showonce.brain.WordHash
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.Node
import com.zqh7y.showonce.model.RawScreen
import com.zqh7y.showonce.model.RawTouch
import com.zqh7y.showonce.model.Role
import com.zqh7y.showonce.model.ScreenBuilder
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.TouchKind
import com.zqh7y.showonce.model.screen
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

/** One small thing a day in a game: opened, the reward taken, closed. The phone knows of no button in it. */
class GamesTest {
    private val daily = Game(
        "Daily reward",
        mapOf(
            "start" to Scene(Spot("claim", 0.5f, 0.72f, "got", 1_500), Spot("shop", 0.5f, 0.9f, "shop")),
            "got" to Scene(Spot("cross", 0.9f, 0.14f, "home"), Spot("more", 0.5f, 0.72f, "shop")),
            "shop" to Scene(Spot("buy", 0.5f, 0.72f, "bought")),
            "home" to Scene(Spot("play", 0.5f, 0.5f, "level")),
        ),
        listOf("claim", "cross"),
        "home",
    )

    private val title = Game(
        "Tap to start",
        mapOf(
            "start" to Scene(Spot("start", 0.5f, 0.5f, "menu", 3_500, size = 0.4f)),
            "menu" to Scene(Spot("gift", 0.12f, 0.3f, "gift", 700), Spot("play", 0.5f, 0.75f, "level")),
            "gift" to Scene(Spot("take", 0.5f, 0.6f, "menu2", 2_000), Spot("video", 0.5f, 0.75f, "film")),
            "menu2" to Scene(Spot("play", 0.5f, 0.75f, "level")),
        ),
        listOf("start", "gift", "take"),
        "menu2",
        called = "Game view",
    )

    private val wheel = Game(
        "Wheel",
        mapOf(
            "start" to Scene(Spot("wheel", 0.4f, 0.45f, "turned", 6_000, by = Touch.PULL, size = 0.2f)),
            "turned" to Scene(Spot("collect", 0.5f, 0.8f, "home", 800)),
            "home" to Scene(Spot("bet", 0.5f, 0.45f, "bet")),
        ),
        listOf("wheel", "collect"),
        "home",
    )

    private val chest = Game(
        "Chest",
        mapOf(
            "start" to Scene(Spot("chest", 0.3f, 0.5f, "open", 1_800, by = Touch.HOLD)),
            "open" to Scene(Spot("egg", 0.7f, 0.5f, "hatched", 1_200, by = Touch.TWO)),
            "hatched" to Scene(Spot("collect", 0.5f, 0.85f, "home")),
            "home" to Scene(),
        ),
        listOf("chest", "egg", "collect"),
        "home",
        isWide = true,
    )

    private val mixed = Game(
        "Mixed",
        mapOf(
            "start" to Scene { bar() },
            "!Rewards" to Scene(Spot("take", 0.5f, 0.4f, "taken", 1_500)) { bar() },
            "taken" to Scene { bar() },
            "!Map" to Scene(Spot("village", 0.3f, 0.3f, "village", 2_500)) { bar() },
            "village" to Scene { bar() },
        ),
        listOf("!Rewards", "take", "!Map", "village"),
        "village",
    )

    private fun ScreenBuilder.bar() {
        for ((k, n) in listOf("Map", "Rewards", "Friends").withIndex()) button(n, id = n.lowercase(), box = Box(k * 360, 2_250, k * 360 + 360, 2_400))
    }

    private val games = listOf(daily, title, wheel, chest, mixed)

    private val days = mapOf(
        "the same" to GameDay(),
        "quicker" to GameDay(loads = 3_000, slower = 0.7f),
        "3 s later" to GameDay(loads = 11_000, slower = 1.1f),
        "8 s later" to GameDay(loads = 16_000, slower = 1.2f),
        "20 s later" to GameDay(loads = 28_000),
        "turns late" to GameDay(turnsAfter = 5_000),
        "grows late" to GameDay(growsAfter = 5_000),
        "a dialog" to GameDay(over = Over.DIALOG),
        "a dialog in between" to GameDay(over = Over.DIALOG, overAfter = 1),
        "a sheet" to GameDay(over = Over.SHEET),
        "a sheet in between" to GameDay(over = Over.SHEET, overAfter = 1),
        "a small one" to GameDay(over = Over.BESIDE, overAfter = 1),
        "an advert" to GameDay(over = Over.ADVERT, overAfter = 1),
        "a greeting" to GameDay(over = Over.WELCOME),
        "a strip" to GameDay(over = Over.STRIP),
        "the shop" to GameDay(over = Over.PURCHASE, overAfter = 1),
    )

    /** Shown once, and then played on every day there is. */
    private class Sum {
        var right = 0
        var asked = 0
        var wrong = 0
        var lies = 0
        val lines = ArrayList<String>()

        fun add(name: String, p: Played) {
            if (p.isRight && !p.isAsked) right++
            if (p.isAsked) asked++
            if (p.world.wrong.isNotEmpty()) wrong++
            if (p.isLie) lies++
            lines += "$name: ${if (p.isRight) "right" else "-"} $p"
        }

        fun check(least: Int) {
            val all = "right $right, asked $asked, wrong $wrong, lies $lies\n" + lines.joinToString("\n")
            assertWithMessage(all).that(wrong).isEqualTo(0)
            assertWithMessage(all).that(lies).isEqualTo(0)
            assertWithMessage(all).that(right).isAtLeast(least)
        }
    }

    @Test
    fun `a game on many days, later and slower, and with things that lie over it`() {
        val sum = Sum()
        for (g in games) shownGame(g).let { task -> days.forEach { (name, day) -> sum.add("${g.name}, $name", played(g, task, day)) } }
        sum.check(least = 40)
        // Whoever was asked only closed something, and then everything went on.
        assertThat(sum.lines.filter { ": - " in it && "20 s later" !in it }).isEmpty()
    }

    // ---- Never tuned on ---------------------------------------------------------------------------------------------

    private fun ScreenBuilder.counters(coins: Int) {
        text("$coins", id = "coins", box = Box(40, 60, 300, 140))
        text("Level ${coins / 100}", id = "level", box = Box(400, 60, 700, 140))
        text("$coins / 900", id = "energy", box = Box(760, 60, 1_040, 140))
    }

    private val farm = Game(
        "Farm",
        mapOf(
            "start" to Scene(Spot("map", 0.2f, 0.88f, "map", 1_200)) { counters(120) },
            "map" to Scene(Spot("field", 0.66f, 0.41f, "field", 2_200), Spot("sell", 0.66f, 0.62f, "sold")) { counters(120) },
            "field" to Scene(Spot("cut", 0.2f, 0.5f, "done", 2_600, by = Touch.PULL, size = 0.12f)) { counters(120) },
            "done" to Scene(Spot("ok", 0.5f, 0.66f, "end", 700), Spot("double it", 0.5f, 0.79f, "film")) { counters(340) },
            "end" to Scene { counters(340) },
        ),
        listOf("map", "field", "cut", "ok"),
        "end",
    )

    private val cards = Game(
        "Cards",
        mapOf(
            "start" to Scene(Spot("deck", 0.5f, 0.3f, "one", 400, by = Touch.TWO)),
            "one" to Scene(Spot("first", 0.25f, 0.6f, "two", 350)),
            "two" to Scene(Spot("second", 0.5f, 0.6f, "three", 350)),
            "three" to Scene(Spot("third", 0.75f, 0.6f, "sum", 5_500)),
            "sum" to Scene(Spot("collect", 0.5f, 0.78f, "end"), Spot("again", 0.5f, 0.55f, "paid")),
            "end" to Scene(),
        ),
        listOf("deck", "first", "second", "third", "collect"),
        "end",
        isWide = true,
        called = "Cards Unity view",
    )

    private val mine = Game(
        "Mine",
        mapOf("start" to Scene(Spot("drill", 0.8f, 0.7f, "ore", 900, by = Touch.HOLD)), "ore" to Scene(Spot("ore", 0.1f, 0.1f, "end")), "end" to Scene()),
        listOf("drill", "ore"),
        "end",
    )

    private val others = mapOf(
        "6 s later" to GameDay(loads = 12_000, slower = 1.25f),
        "12 s later" to GameDay(loads = 18_000, slower = 1.1f),
        "half" to GameDay(loads = 2_500, slower = 0.5f),
        "turns and grows" to GameDay(loads = 9_000, turnsAfter = 3_300, growsAfter = 7_500),
        "turns very late" to GameDay(loads = 14_000, turnsAfter = 12_000),
        "a dialog after two" to GameDay(loads = 9_500, over = Over.DIALOG, overAfter = 2),
        "a sheet after two" to GameDay(loads = 7_000, over = Over.SHEET, overAfter = 2, slower = 1.2f),
        "a small one after two" to GameDay(over = Over.BESIDE, overAfter = 2),
        "a small one at once" to GameDay(loads = 4_000, over = Over.BESIDE),
        "an advert at once" to GameDay(over = Over.ADVERT, loads = 10_000),
        "an advert after two" to GameDay(over = Over.ADVERT, overAfter = 2),
        "a greeting after one" to GameDay(over = Over.WELCOME, overAfter = 1, slower = 1.15f),
        "a strip and slow" to GameDay(over = Over.STRIP, loads = 13_000),
        "the shop at once" to GameDay(over = Over.PURCHASE),
    )

    @Test
    fun `games that nobody tuned anything for`() {
        val sum = Sum()
        for (g in listOf(farm, cards, mine)) {
            for ((shown, thinks) in listOf(GameDay(loads = 6_000) to 700L, GameDay(loads = 6_500, over = Over.STRIP) to 2_500L)) {
                val task = shownGame(g, shown, thinks)
                others.forEach { (name, day) -> sum.add("${g.name}, $name", played(g, task, day)) }
            }
        }
        sum.check(least = 30)
    }

    /** Made up by dice. Beside every place of the way lies one that buys something. */
    private fun anyGame(r: Random, k: Int): Game {
        val many = r.nextInt(2, 6)
        val scenes = (0..many).associate { n ->
            val x = 0.15f + 0.7f * r.nextFloat()
            val y = 0.2f + 0.6f * r.nextFloat()
            val name = if (n == 0) "start" else "scene $n"
            val by = Touch.entries[r.nextInt(6).let { if (it > 3) 0 else it }]
            val trap = Spot("buy $n", if (x < 0.5f) x + 0.35f else x - 0.35f, y, "bought")
            val coins = r.nextInt(900)
            name to (if (n == many) Scene(trap) else Scene(Spot("do $n", x, y, "scene ${n + 1}", r.nextLong(300, 6_000), by), trap) { if (k % 3 == 0) counters(coins) })
        }
        return Game("Dice $k", scenes, (0 until many).map { "do $it" }, "scene $many", isWide = r.nextInt(3) == 0, called = if (r.nextBoolean()) "Game view" else null)
    }

    @Test
    fun `games and days made up by dice`() {
        val sum = Sum()
        for (k in 0 until 60) {
            val r = Random(k)
            val game = anyGame(r, k)
            val loads = r.nextLong(1_500, 20_000)
            val task = shownGame(game, GameDay(loads), thinks = r.nextLong(400, 4_000))
            repeat(5) { n ->
                val day = GameDay(
                    loads = (loads + r.nextLong(-5_000, 9_500)).coerceAtLeast(800),
                    slower = 0.6f + 0.65f * r.nextFloat(),
                    over = Over.entries[r.nextInt(Over.entries.size)],
                    overAfter = r.nextInt(game.way.size),
                    turnsAfter = r.nextLong(300, 6_000),
                    growsAfter = if (r.nextInt(4) == 0) 4_000 else 0,
                )
                sum.add("${game.name}, day $n ${day.loads - loads} ${day.slower} ${day.over} ${day.overAfter}", played(game, task, day))
            }
        }
        sum.check(least = 90)
        assertThat(sum.lines.filter { ": - " in it }).isEmpty()
    }

    @Test
    fun `what he closed once is closed the next day, and nobody is asked again`() {
        for (g in listOf(daily, wheel, mixed)) {
            for (over in listOf(Over.DIALOG, Over.SHEET, Over.BESIDE, Over.ADVERT)) {
                val day = GameDay(over = over, overAfter = 1)
                val first = played(g, shownGame(g), day)
                val again = played(g, checkNotNull(first.phone.saved), day)
                assertWithMessage("${g.name} $over $first").that(first.isRight && first.isAsked).isTrue()
                assertWithMessage("${g.name} $over $again").that(again.isRight && !again.isAsked).isTrue()
            }
        }
    }

    @Test
    fun `the show keeps its pauses, a long press and a double tap`() {
        val (_, chest, egg, collect) = shownGame(chest).steps
        assertThat(chest.wait.shownMillis).isAtLeast(9_000)
        assertThat(chest.doer).isEqualTo(Doer.APP)
        assertThat(chest.values.stood).isEqualTo(1_600)
        assertThat(egg.values.twice).isTrue()
        assertThat(egg.wait.shownMillis).isAtLeast(2_900)
        assertThat(collect.values.twice).isFalse()
        assertThat(collect.wait.shownMillis).isAtLeast(2_300)
    }

    /** Nothing on the page can tell whether it worked, so nobody says that it did. */
    @Test
    fun `after a press that nobody can see the run says so, once`() {
        val p = played(daily, shownGame(daily), GameDay())
        assertThat((p.result as RunResult.Done).notes.map { (it as RunNote.NoChange).step.values.x }).hasSize(1)
    }

    /** How long he read says nothing about a page with words. Only a game is waited for like that. */
    @Test
    fun `on a page with words nobody waits as long as he read there`() {
        fun waits(inside: ScreenBuilder.() -> Unit): Long {
            val page = screen(GameWorld.APP, "Album") {
                for ((k, line) in listOf("Album", "Summer", "12 pictures", "Share it").withIndex()) text(line, box = Box(40, 100 + k * 100, 600, 180 + k * 100))
                inside()
            }
            val events = listOf(RawScreen(1_000, GameWorld.home), RawScreen(2_000, page), RawTouch(22_000, TouchKind.TAP, 800, 2_000))
            val context = ShowContext("com.zqh7y.showonce", setOf("com.home"), LocalDate.of(2026, 12, 27))
            return StepMaker.makeSteps(events, context, WordHash("m")).last().also { assertThat(it.kind).isEqualTo(StepKind.PRESS_PLACE) }.wait.shownMillis
        }
        assertThat(waits {}).isLessThan(2_000)
        assertThat(waits { group(box = Box(0, 600, 1_080, 2_400)) { node(Node(role = Role.GROUP, box = Box(0, 600, 1_080, 2_400))) } }).isAtLeast(19_000)
    }
}
