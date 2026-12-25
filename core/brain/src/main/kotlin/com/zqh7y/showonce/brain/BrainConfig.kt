package com.zqh7y.showonce.brain

import kotlinx.serialization.Serializable

/**
 * All numbers of the brain. They are tuned with the benchmark (`./gradlew benchTune`), never by hand for one app
. Raise [version] with every change.
 */
@Serializable
data class BrainConfig(
    val version: Int = 3,
    // How much each sign counts.
    val idOnce: Double = 40.0,
    val idMany: Double = 10.0,
    val text: Double = 32.0,
    val description: Double = 25.0,
    val label: Double = 20.0,
    val neighbours: Double = 15.0,
    val path: Double = 10.0,
    val place: Double = 10.0,
    val role: Double = 9.0,
    /** The words of the row or the line it is in. */
    val row: Double = 20.0,
    // How much of a sign is kept when it fits only partly.
    val counterText: Double = 0.95,
    val meaningText: Double = 0.9,
    val almostText: Double = 0.7,
    val longerText: Double = 0.55,
    val numberText: Double = 0.25,
    /** The name moved from the text to the description or back, for example an icon instead of a word. */
    val movedName: Double = 0.95,
    /** How much a sign costs when the candidate simply doesn't have it. 1 means like a wrong one. */
    val missing: Double = 0.45,
    /** The same, when the whole app changed its ids: how much a wrong id still costs. */
    val idsChanged: Double = 0.15,
    // Decisions.
    val found: Double = 0.72,
    /** The same, when the page is known and only one thing on it has this name. */
    val foundByName: Double = 0.66,
    val lead: Double = 0.15,
    val unsure: Double = 0.50,
    /** Marks with fewer points than this are weak: a high score means little. */
    val weak: Double = 35.0,
    val weakScreen: Double = 0.80,
    val weakPlace: Double = 0.03,
    /** Below this, the screen is another one. */
    val otherScreen: Double = 0.12,
    /** From here on it is surely the same one. */
    val knownScreen: Double = 0.45,
)
