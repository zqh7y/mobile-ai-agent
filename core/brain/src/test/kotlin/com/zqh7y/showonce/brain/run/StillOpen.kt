package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage

/**
 * What the friends' jobs still ask for nothing, or send though he did it by hand. Every case is listed. The numbers may only go down.
 * To the wrong person, twice, or "Done" when it didn't go out: never, in none of them.
 */
internal object StillOpen {
    /** Needless questions, by the table and the job. */
    private val needless: Map<Pair<String, String>, Int> = mapOf(
        // One show can't tell "the newest" from this very photo, and nobody guesses about a photo that goes to somebody.
        ("EACH" to "the newest photo for Anna, classic, green") to 10,
        ("EACH" to "the newest photo for Anna, no ids at all") to 7,
        ("WEEK" to "the newest photo for Anna, no ids at all") to 2,
        // The folder that was left open looks like another choice.
        ("EACH" to "my day with a button for each friend, classic, green") to 1,
        ("WEEK" to "my day with a button for each friend, classic, green") to 1,
        ("UNSEEN-EACH" to "a button for each of four, Volga") to 1,
        ("UNSEEN-WEEK" to "a button for each of four, Volga") to 1,
        // Nothing on the page has an id, and the next page is slow or the last one is still open.
        ("EACH" to "a greeting card for three friends, no ids at all") to 1,
        ("EACH" to "Anna by the search, no ids at all") to 1,
        ("WIDE" to "SLOW card 2800, no ids at all") to 1,
        // A bare number could be a name. After two days it is clear that it counts.
        ("WIDE" to "NAME 1, in brackets") to 2,
        ("WIDE" to "NAME 3, in brackets") to 2,
        ("WIDE" to "NAME 1, only the number") to 2,
        ("WIDE" to "NAME 3, only the number") to 2,
    )

    /** He sent it by hand the same day, and it has no words by which the app could know its own thing again. */
    private val afterHim: Map<Pair<String, String>, Int> = mapOf(
        ("EACH" to "a greeting card for three friends, classic, green") to 1,
        ("EACH" to "a greeting card for three friends, no ids at all") to 1,
        ("WEEK" to "a greeting card for three friends, no ids at all") to 1,
        ("EACH" to "a heart for the story of Anna") to 1,
        ("EACH" to "a new photo for three friends at once, camera first") to 1,
        ("EACH" to "a new photo for three friends at once, camera first, no ids") to 1,
        ("WEEK" to "a new photo for three friends at once, camera first, no ids") to 1,
        ("EACH" to "a photo from the row of Anna") to 1,
        ("EACH" to "a voice message for Anna") to 1,
        ("EACH" to "a voice message for three friends") to 1,
        ("EACH" to "an answer to the story of Anna, flames beside the name") to 1,
        ("WEEK" to "an answer to the story of Anna, flames beside the name") to 1,
        ("EACH" to "an answer to the story of Anna, thumb instead of send") to 1,
        ("EACH" to "my day with a button for each friend, classic, green") to 1,
        ("EACH" to "my day with a button for each friend, flames in the name") to 1,
        ("EACH" to "my day with a button for each friend, no ids at all") to 1,
        ("EACH" to "the thumb for three friends") to 1,
        ("UNSEEN-EACH" to "a button for each of four, Volga") to 1,
        ("UNSEEN-EACH" to "a photo for four at once") to 1,
        ("UNSEEN-WEEK" to "a photo for four at once") to 1,
        ("UNSEEN-EACH" to "a thumb for four") to 1,
        ("UNSEEN-EACH" to "a voice message for two, ring") to 1,
    )

    private val never = setOf(Way.WRONG, Way.FALSE_DONE, Way.SECOND_START, Way.FALSE_ALARM)

    fun check(table: String, job: String, all: List<FriendsDays.Played>) {
        assertWithMessage("$job, wrong, twice or not done").that(all.filter { it.way in never }.map { "${it.way} ${it.why}" }).isEmpty()
        atMost("$job, asked for nothing", all, Way.NEEDLESS, needless[table to job])
        atMost("$job, sent after he did it by hand", all, Way.AFTER_HIM, afterHim[table to job])
    }

    private fun atMost(head: String, all: List<FriendsDays.Played>, way: Way, most: Int?) {
        val some = all.filter { it.way == way }.map { it.why }
        assertWithMessage("$head: ${some.joinToString("\n")}").that(some.size).isAtMost(most ?: 0)
    }
}
