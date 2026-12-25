package com.zqh7y.showonce.gym

import com.google.common.truth.Truth.assertWithMessage
import com.zqh7y.showonce.gym.page.Thing

/** A screen on the day it was shown, and the same screen after one change. */
internal class Update(val screen: String, val change: Change, val lang: Lang, val seed: Int) {
    val name = "$screen, ${change.key}, $lang, seed $seed"
    val before = PaperGym(screen, seed = seed, lang = lang)
    val after = PaperGym(screen, change, seed = seed, lang = lang)

    /** The thing a tester wants, and what became of it. */
    val old: Thing get() = checkNotNull(before.aimed) { "no target in $name" }
    val new: Thing get() = checkNotNull(after.aimed) { "no target after the change in $name" }

    /** The target must be there now as if nothing had happened. */
    fun sameAgain(): String? {
        val now = after.page.target()?.id
        return if (now == before.page.target()?.id) null else "the target is $now"
    }

    companion object {
        /** One change on every screen, in every language, with some seeds. */
        fun all(change: Change, except: Set<String> = emptySet()): List<Update> =
            (GymScreen.names - except).flatMap { screen ->
                Lang.entries.flatMap { lang -> (1..6).map { seed -> Update(screen, change, lang, seed) } }
            }

        /** Collects what is wrong everywhere, so that one run shows all of it. */
        fun check(change: Change, except: Set<String> = emptySet(), problem: Update.() -> String?) {
            val wrong = all(change, except).mapNotNull { update -> update.problem()?.let { "${update.name}: $it" } }
            assertWithMessage(change.key).that(wrong).isEmpty()
        }
    }
}
