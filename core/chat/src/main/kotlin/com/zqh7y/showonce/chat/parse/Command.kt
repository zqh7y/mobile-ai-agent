package com.zqh7y.showonce.chat.parse

import com.zqh7y.showonce.chat.Page
import com.zqh7y.showonce.chat.TimeWish
import com.zqh7y.showonce.model.Language
import com.zqh7y.showonce.model.Theme

/** Which task was meant. */
sealed interface Which {
    /** No name was said. */
    data object Unsaid : Which

    /** @property sure false when letters were guessed or only a part of the name was typed. */
    data class One(val id: String, val sure: Boolean = true) : Which

    /** These fit equally well. */
    data class Several(val ids: List<String>) : Which

    /** The how-manieth in the list the user sees, from 1. */
    data class Number(val n: Int) : Which

    /** There is no such task. */
    data class Unknown(val name: String) : Which
}

/** What a typed line means. */
sealed interface Command {
    data object New : Command
    data class Run(val task: Which) : Command

    /** The last one once more. */
    data object Again : Command
    data object Tasks : Command
    data class Steps(val task: Which) : Command

    /** The page of a task. */
    data class More(val task: Which) : Command
    data class Add(val task: Which) : Command

    /** @property name null when only "rename" was said. */
    data class Rename(val task: Which, val name: String?) : Command
    data class Delete(val task: Which) : Command
    data object DeleteEverything : Command
    data class SetTime(val task: Which, val wish: TimeWish) : Command
    data class RemoveTime(val task: Which) : Command
    data class AskWhen(val task: Which) : Command

    /** @property inDays 0 is today, 1 is tomorrow, null is everything. */
    data class Planned(val inDays: Int?) : Command
    data object TokensLeft : Command
    data object Plans : Command

    /** Pages that have nothing to answer. */
    data class Open(val page: Page) : Command
    data class SetLanguage(val language: Language) : Command
    data class SetTheme(val theme: Theme) : Command
    data object Privacy : Command
    data object PauseAll : Command
    data object TurnOn : Command
    data object Report : Command

    /** "Morning doesn't work". */
    data class Broken(val task: Which) : Command
    data object Help : Command
    data object AreYouAi : Command
    data object ClearChat : Command

    /** "Hi", "thanks". */
    data object Greeting : Command

    // Answers to whatever was asked last.
    data object Yes : Command
    data object No : Command
    data object Cancel : Command
    data class Number(val n: Int) : Command
}
