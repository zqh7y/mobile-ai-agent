package com.zqh7y.showonce.chat

import com.zqh7y.showonce.brain.Sentences
import com.zqh7y.showonce.model.Step
import com.zqh7y.showonce.model.StepKind

/** What a person would call the thing this step is about: a button, a row, a field, an app. Null when it has no name. */
internal val Step.called: String? get() {
    val name = when (kind) {
        StepKind.OPEN_APP -> values.appName
        StepKind.PICK_IN_LIST -> if (values.byPosition) null else mark?.row?.name ?: mark?.name
        StepKind.PRESS -> mark?.name.takeUnless { values.byPosition && mark?.row?.whole == true }
        else -> mark?.name
    }
    return name?.replace(Regex("\\s+"), " ")?.trim()?.takeIf { it.isNotEmpty() }?.let { Sentences.short(it, LONGEST) }
}

private const val LONGEST = 40
