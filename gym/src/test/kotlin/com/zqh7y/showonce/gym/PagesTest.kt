package com.zqh7y.showonce.gym

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.gym.GymTarget.State
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

/** Rules that hold for every page, whatever screen, changes, seed, language and day. */
class PagesTest {
    private val gone = setOf(Change.TARGET_GONE, Change.OPPOSITE_WORDING)

    @Test
    fun `there is one target, or none when it is gone`() {
        for (screen in GymScreen.names) {
            for (change in listOf(null) + Change.entries) {
                for (seed in 0..15) {
                    val gym = PaperGym(screen, *listOfNotNull(change).toTypedArray(), seed = seed)
                    check("$screen, ${change?.key}, seed $seed", gym, change in gone)
                }
            }
        }
    }

    @Test
    fun `any mix of changes works in any language`() {
        val dice = Random(1)
        repeat(6_000) {
            val changes = Change.entries.shuffled(dice).take(dice.nextInt(2, 7)).toSet()
            val request = GymRequest(
                GymScreen.names.random(dice),
                changes = changes,
                seed = dice.nextInt(1_000),
                lang = Lang.entries.random(dice),
            )
            check(request.toString(), PaperGym(request), changes.any { it in gone })
        }
    }

    @Test
    fun `every day of the winter is a good day`() {
        var day = LocalDate.of(2027, 12, 1)
        // Until after the 29th of February.
        while (day < LocalDate.of(2028, 3, 3)) {
            for (screen in GymScreen.names) {
                check("$screen on $day", PaperGym(GymRequest(screen), day), isGone = false)
                val later = PaperGym(GymRequest(screen, changes = setOf(Change.DATE_CHANGED)), day)
                check("$screen some days after $day", later, isGone = false)
            }
            day = day.plusDays(1)
        }
    }

    private fun check(name: String, gym: PaperGym, isGone: Boolean) {
        val targets = gym.things.count { it.target }
        assertWithMessage("targets of $name").that(targets).isAtMost(if (isGone) 0 else 1)
        assertWithMessage("is the target gone in $name").that(gym.state == State.GONE).isEqualTo(isGone)
        assertWithMessage("ids of $name").that(gym.ids).containsNoDuplicates()
    }

    @Test
    fun `the same seed makes the same page`() {
        for (screen in GymScreen.names) {
            for (change in Change.entries) {
                val (one, other) = List(2) { PaperGym(screen, change, seed = 5).told() }
                assertWithMessage("$screen, ${change.key}").that(other).isEqualTo(one)
            }
        }
    }

    /** After a press the page is made again. Whatever was mixed or moved must not jump then. */
    @Test
    fun `a page that is made again is the same`() {
        for (screen in GymScreen.names) {
            for (change in Change.entries) {
                val gym = PaperGym(screen, change, seed = 5)
                assertWithMessage("$screen, ${change.key}").that(gym.told()).isEqualTo(gym.told())
            }
        }
    }

    @Test
    fun `no view id looks like a secret id`() {
        val names = R.id::class.java.fields.associate { it.getInt(null) to it.name }
        for (screen in GymScreen.names) {
            for (change in listOf(null) + Change.entries) {
                val things = PaperGym(screen, *listOfNotNull(change).toTypedArray()).things
                val secrets = things.map { it.id.replace('.', '_') }
                val told = things.mapNotNull { names[it.viewId] }.distinct()
                val alike = told.filter { name -> secrets.any { it in name } }
                assertWithMessage("$screen, ${change?.key}").that(alike).isEmpty()
            }
        }
    }

    @Test
    fun `there are enough screens and changes`() {
        assertThat(GymScreen.names.size).isAtLeast(25)
        assertThat(Change.entries.size).isAtLeast(30)
        assertThat(Change.of("other_wording")).isEqualTo(Change.OTHER_WORDING)
    }
}
