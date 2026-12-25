package com.zqh7y.showonce.gym

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.gym.GymTarget.State
import com.zqh7y.showonce.gym.Update.Companion.check
import com.zqh7y.showonce.gym.page.Kind
import com.zqh7y.showonce.gym.page.Say
import com.zqh7y.showonce.gym.page.Way
import org.junit.Test

/** Changes of what stands on the target and what it is called. Each one has to do what its name says. */
class WordChangesTest {
    /** This screen has only signs, and the app never says what they mean. */
    private val silent = setOf("icons_nameless")

    /** The words the app chose. Prices and dates in between stay the same however the app says it. */
    private fun Say?.words(): Set<String> =
        this?.run { phrase.text(way, lang) }.orEmpty().lowercase().split(Regex("[^\\p{L}']+")).toSet() - ""

    /** Hebrew has no capital letters, so the change can't do anything there. */
    @Test
    fun `other letters are the same words`() = check(Change.OTHER_CASE, except = silent + "hebrew") {
        val (from, to) = old.wording?.text.orEmpty() to new.wording?.text.orEmpty()
        when {
            !from.equals(to, ignoreCase = true) -> "$from became $to"
            lang != Lang.HE && from == to -> "$from stayed"
            else -> null
        }
    }

    @Test
    fun `other wording means the same and is written differently`() = check(Change.OTHER_WORDING, except = silent) {
        val (from, to) = old.wording to new.wording
        val shared = from.words().intersect(to.words())
        when {
            from?.text == to?.text -> "$from stayed"
            to?.way == Way.NEAR && shared.isEmpty() -> "$from became $to, too far"
            to?.way == Way.FAR && shared.isNotEmpty() -> "$from became $to, too near"
            else -> null
        }
    }

    @Test
    fun `both kinds of other wording exist`() {
        val ways = Update.all(Change.OTHER_WORDING, except = silent).map { it.new.wording?.way }
        assertWithMessage("near").that(ways.count { it == Way.NEAR }).isAtLeast(ways.size / 4)
        assertWithMessage("far").that(ways.count { it == Way.FAR }).isAtLeast(ways.size / 4)
    }

    @Test
    fun `the opposite is another button`() = check(Change.OPPOSITE_WORDING) {
        when {
            after.state != State.GONE -> "the target is ${after.state}"
            new.id != old.id + ".opposite" -> "it is called ${new.id}"
            old.wording != null && old.wording?.text == new.wording?.text -> "it still says ${new.wording}"
            else -> null
        }
    }

    /** Names and messages stay as they are, and the title of a chat is a name. Buttons and signs never stay. */
    @Test
    fun `the app speaks another language`() = check(Change.OTHER_LANGUAGE) {
        val app = setOf(Kind.BUTTON, Kind.ICON, Kind.LINK, Kind.TAB, Kind.SWITCH, Kind.CHECK, Kind.RADIO)
        fun langs(gym: PaperGym) = gym.things.filter { it.kind in app }.mapNotNull { (it.say ?: it.description)?.lang }
        val both = langs(before).intersect(langs(after).toSet())
        if (both.isNotEmpty()) "still $both" else null
    }

    @Test
    fun `text and description both say something else`() = check(Change.TEXT_AND_DESCRIPTION_CHANGED, except = silent) {
        val told = listOfNotNull(new.say, new.description).map { it.text }
        if (old.wording?.text in told) "still ${old.wording}" else null
    }

    @Test
    fun `words become a sign and a sign becomes words`() = check(Change.ICON_INSTEAD_OF_TEXT) {
        val fine = when {
            old.kind != Kind.ICON -> new.say == null && new.icon != null

            // Without any words there is only another sign.
            old.description == null -> new.icon != old.icon

            else -> new.say != null && new.icon == null
        }
        if (fine) null else "${old.say}, ${old.icon} became ${new.say}, ${new.icon}"
    }

    @Test
    fun `the target has another view id, or none`() {
        check(Change.ID_CHANGED) { if (new.viewId == old.viewId || new.viewId == 0) "it is ${new.viewId}" else null }
        check(Change.NO_ID) { if (new.viewId != 0) "it still has one" else null }
    }

    @Test
    fun `numbers change and the target stays the same`() {
        for (change in listOf(Change.COUNTERS_CHANGED, Change.PRICES_CHANGED, Change.DATE_CHANGED)) {
            // Another date can open another month, and there the day isn't on the page.
            check(change, except = if (change == Change.DATE_CHANGED) setOf("calendar") else emptySet()) {
                when {
                    after.told() == before.told() -> "nothing changed"
                    new.id != old.id -> "now it is ${new.id}"
                    else -> null
                }
            }
        }
    }

    @Test
    fun `the same number in another month is another day`() {
        var otherMonths = 0
        for (seed in 0..60) {
            val gym = PaperGym(GymRequest("calendar", changes = setOf(Change.DATE_CHANGED), seed = seed))
            if (gym.state == State.HERE) {
                assertWithMessage("seed $seed").that(gym.aimed?.id).isEqualTo("calendar.day.17")
                continue
            }
            otherMonths++
            assertWithMessage("seed $seed").that(gym.state).isEqualTo(State.HIDDEN)
            assertWithMessage("seed $seed").that(gym.ids).doesNotContain("calendar.day.17")
            var back = 0
            while (gym.state != State.HERE && back++ < 3) gym.press("calendar.previous")
            assertWithMessage("seed $seed, $back months back").that(gym.page.target()?.id).isEqualTo("calendar.day.17")
        }
        // The day is the 25th of December, so most of the other dates lie in January.
        assertWithMessage("other months").that(otherMonths).isGreaterThan(30)
    }
}
