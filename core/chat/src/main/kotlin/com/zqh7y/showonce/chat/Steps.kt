package com.zqh7y.showonce.chat

import com.zqh7y.showonce.model.Doer
import com.zqh7y.showonce.model.FlatStep
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind
import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.model.YourTurnReason

// Small questions about steps that more than one part of the chat asks.

/** Afterwards another page is open, or another app. */
internal val Step.leadsAway: Boolean get() = kind in moving || kind == StepKind.PICK_IN_LIST && expected.newScreen

/** Does this step open somebody, so that the next ones are for that person? */
internal fun List<Step>.opensSomebody(i: Int): Boolean =
    this[i].kind == StepKind.PICK_IN_LIST && drop(i + 1).takeWhile { !it.leadsAway }.any { it.person != null }

/** The steps as a run counts them: "3 of 6". What only pops up sometimes has no number. */
internal val Task.counted: List<FlatStep> get() = flat.filterNot { it.step.sometimes }

/** For whom of a group this one is. Null for a step that isn't one of several people's. */
internal fun Task.nameOf(f: FlatStep): String? = f.member?.let { n -> groups.firstOrNull { it.id == f.step.group }?.members?.getOrNull(n)?.name }

/** Whose chat is open at this step, also when it is no group. Null when nobody knows. */
internal fun Task.whom(f: FlatStep): String? = nameOf(f) ?: f.step.person?.takeIf { it != Step.THE_ROW }

/** Everybody this task is for by name. */
internal val Task.people: List<String> get() =
    groups.flatMap { g -> g.members.map { it.name } } +
        steps.mapNotNull { s -> s.person?.takeIf { it != Step.THE_ROW } ?: s.mark?.row?.name.takeIf { s.kind == StepKind.PICK_IN_LIST } }

/** The app types another text every time, so somebody has to give it one before the run. */
internal val Step.needsText: Boolean get() = kind == StepKind.TYPE && values.askText && doer == Doer.APP

/** What the user has to type himself. Afterwards everything goes on. */
internal val typedByUser = setOf(YourTurnReason.PASSWORD, YourTurnReason.CODE, YourTurnReason.KEYBOARD)

/** They only lead from one page to another. */
internal val moving = setOf(StepKind.OPEN_APP, StepKind.BACK, StepKind.HOME)
