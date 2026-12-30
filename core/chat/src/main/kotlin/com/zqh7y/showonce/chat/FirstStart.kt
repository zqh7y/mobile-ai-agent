package com.zqh7y.showonce.chat

import com.zqh7y.showonce.model.Task
import com.zqh7y.showonce.tokens.Tier

// The first minute, and everything about the switch of the service.

/** The app came to the front. */
internal fun Talk.opened() {
    val before = memory.power
    if (isNewVisit) forgetOldQuestions()
    if (canAct && before != Power.ON) return isOnNow()
    // Whoever only has to find the switch doesn't need anything else.
    if (isNewVisit && (tasks.isNotEmpty() || canAct || settings.agreedAt == 0L)) home()
    // Next to the thumb stands what matters most.
    when {
        world.on || settings.agreedAt == 0L -> Unit

        before == Power.WAITING -> stillOff()

        before == Power.ON -> lost()

        isNewVisit -> {
            close(::isAboutSwitch)
            isOff()
        }
    }
    if (memory.terms in 1 until world.terms && once(Text.TERMS_CHANGED)) {
        val terms = Arg.Link(Text.TERMS, Page.TERMS)
        val from = world.termsFrom?.takeIf { today.isBefore(it) }
        if (from == null) say(Text.TERMS_CHANGED, terms, small = true) else say(Text.TERMS_CHANGE_ON, terms, Arg.Day("$from"), small = true)
    }
    if (world.on && (isNewVisit || memory.open == GENERAL)) unread()?.let(::go)
}

/**
 * The task whose last word needs an answer and wasn't read yet: it didn't run at its time, or it stopped. The page with the
 * tasks doesn't say so, and nobody would find out. So the chat of that one is opened first.
 */
internal fun Talk.unread(): String? =
    tasks.mapNotNull { t ->
        all(t.id).bottom()?.takeIf { m -> !isSeen(m) && m.choices.any { it.act == Act.Run(t.id) || it.act == Act.GoOn(t.id) } }
    }.maxByOrNull { it.id }?.chat

/** Nobody answers questions of yesterday. What came in while nobody was here stays open. */
private fun Talk.forgetOldQuestions() {
    if (message(memory.question)?.let(::isSeen) != false) {
        stopWaiting()
        memory = memory.copy(queue = emptyList())
    }
    close(::isSeen)
    val setup = memory.setup?.takeIf { s -> messages.any { m -> m.asks && m.choices.any { it.act.task == s.taskId } } }
    memory = memory.copy(setup = setup)
}

/** "What should I do?" */
internal fun Talk.home() {
    goToGeneral()
    when {
        tasks.isNotEmpty() -> {
            say(Text.HOME)
            stripes(Likely.now(tasks, runs, world.now), listOf(choice(Text.SHOW_NEW, Act.Show), choice(Text.ALL_TASKS, Act.Open(Page.TASKS))))
        }

        canAct -> say(Text.HOME_EMPTY, choices = listOf(choice(Text.SHOW_NEW, Act.Show)))

        settings.agreedAt == 0L -> hello()

        else -> isOff()
    }
}

internal fun Talk.stripes(all: List<Task>, choices: List<Choice> = emptyList()) =
    add(Who.APP, Body.Stripes(all.map { TaskName(it.id, it.name) }), choices)

private fun Talk.hello() {
    val practice = Act.Open(Page.PRACTICE)
    val knowsIt = Text.PRACTICE_DONE in memory.told
    say(
        Text.HELLO,
        // Whoever doesn't want to practise first saves four presses.
        choices = if (knowsIt) {
            listOf(choice(Text.IN_MY_APPS, Act.GoReal), choice(Text.PRACTISE, practice))
        } else {
            listOf(choice(Text.TRY_IT, practice), choice(Text.IN_MY_APPS, Act.GoReal))
        },
    )
    if (memory.terms == 0) say(Text.ACCEPT, Arg.Link(Text.TERMS, Page.TERMS), Arg.Link(Text.PRIVACY_POLICY, Page.PRIVACY), small = true)
}

/** Whoever goes on accepts the terms that were shown. Only reading them isn't going on, and new ones count from their day. */
internal fun Talk.acceptTerms() {
    val counts = world.termsFrom?.let { !today.isBefore(it) } ?: true
    if (memory.terms == 0 ||
        Text.TERMS_CHANGED in memory.told && counts
    ) {
        memory = memory.copy(terms = world.terms, termsAt = now, told = memory.told - Text.TERMS_CHANGED)
    }
}

/** The page of the three dots says the same. Here it stays for those who leave that page. */
internal fun Talk.practised() {
    once(Text.PRACTICE_DONE)
    val practice = Act.Open(Page.PRACTICE)
    // Whoever leaves that page too early presses the word once more, so it is an answer only now.
    val led = message(memory.practice)?.takeIf { it.asks }
    if (led != null) change(led.id) { m -> m.copy(chosen = m.choices.indexOfFirst { it.act == practice }) }
    close { m -> m.choices.any { it.act == practice } }
    say(
        Text.PRACTICE_DONE,
        choices = listOf(if (canAct) choice(Text.SHOW_NEW, Act.Show) else choice(Text.IN_MY_APPS, Act.GoReal), choice(Text.AGAIN, practice)),
    )
}

internal fun Talk.goReal() = if (canAct) startShow() else turnOn()

/** On the disclosure page. */
internal fun Talk.decided(agreed: Boolean) {
    open(Page.CHAT)
    if (agreed) {
        settings = settings.copy(agreedAt = now)
        turnOn()
    } else if (settings.agreedAt == 0L) {
        say(Text.DECLINED, choices = listOf(choice(Text.TURN_ON, Act.TurnOn), choice(Text.PRACTISE, Act.Open(Page.PRACTICE))))
    }
}

/** Nobody gets to the switch without having read what it is for. */
internal fun Talk.turnOn() {
    goToGeneral()
    when {
        settings.agreedAt == 0L -> open(Page.DISCLOSURE)

        world.on -> if (memory.power == Power.ON) home() else isOnNow()

        // The phone doesn't let us in, so there is nothing to look for.
        world.blocked == Blocked.PROTECTED || world.blocked == Blocked.WORK -> whyOff()

        else -> {
            memory = memory.copy(power = Power.WAITING)
            say(Text.WAIT_FOR_SWITCH, Arg.App, choices = listOf(choice(Text.IT_WONT_TURN_ON, Act.WontTurnOn)))
            effect(Effect.OpenAccessibility)
        }
    }
}

/** The user looked for the switch and came back without it. */
private fun Talk.stillOff() {
    if (world.blocked != null) return whyOff()
    close(::isAboutSwitch)
    say(Text.STILL_OFF, choices = listOf(choice(Text.TURN_ON, Act.TurnOn), choice(Text.IT_WONT_TURN_ON, Act.WontTurnOn)))
}

/** What stops it, as far as an app can know, and what the user can do about it. */
internal fun Talk.whyOff() {
    close(::isAboutSwitch)
    val both = listOf(choice(Text.OPEN_APP_INFO, Act.OpenAppInfo), choice(Text.TURN_ON, Act.TurnOn))
    // The three dots work on every phone.
    val practice = listOf(choice(Text.PRACTISE, Act.Open(Page.PRACTICE)))
    when (world.blocked) {
        Blocked.RESTRICTED -> say(Text.RESTRICTED, choices = both)
        Blocked.PROTECTED -> say(Text.PROTECTED, choices = practice)
        Blocked.WORK -> say(Text.WORK_PHONE, choices = practice)
        null -> say(Text.WONT_TURN_ON_HELP, choices = both)
    }
}

private fun Message.says(text: Text): Boolean = (body as? Body.Said)?.words?.text == text

private fun isAboutSwitch(m: Message): Boolean = m.choices.any { it.act == Act.TurnOn || it.act == Act.WontTurnOn }

internal fun Talk.switchedOn() {
    val waited = memory.queue
    // Android connects it again after every start of the phone. That doesn't mean that it was missing before.
    val phoneWasOff = memory.power == Power.ON && memory.onBoot.let { it != null && it != world.moment.boot }
    // Else whatever was planned before this moment may have passed because nobody was there to do it.
    memory = memory.copy(queue = emptyList(), onSince = if (phoneWasOff) memory.onSince else now, onBoot = world.moment.boot)
    if (settings.agreedAt == 0L) {
        // Switched on in the settings of the phone, without having read what for. It does nothing before that.
        open(Page.DISCLOSURE)
        effect(Effect.ComeBack)
        return
    }
    val searched = memory.power == Power.WAITING
    // The user said yes to them, but that was before the app was ended. Now they would come out of the blue.
    waited.mapNotNull(::task).forEach { say(Text.MISSED, Arg.Name(it.name), choices = listOf(choice(Text.RUN, Act.Run(it.id)))) }
    if (memory.power != Power.ON) isOnNow()
    if (searched) mustBeSeen = true
}

private fun Talk.isOnNow() {
    memory = memory.copy(power = Power.ON, onSince = now, onBoot = world.moment.boot)
    // Whoever read in the chat of a task that it is off looks there again.
    val alsoIn = memory.open.takeIf { open ->
        task(open) != null &&
            all(open).lastOrNull { isAboutSwitch(it) || it.says(Text.ON_AGAIN) }?.let(::isAboutSwitch) == true
    }
    close(::isAboutSwitch)
    if (alsoIn != null) {
        val back = here
        go(alsoIn)
        say(Text.ON_AGAIN)
        go(back)
    }
    if (tasks.isEmpty()) {
        val ideas = listOf(Text.IDEA_ALARM, Text.IDEA_MESSAGE, Text.IDEA_HOTSPOT, Text.SHOW_NEW)
        say(Text.ON_FIRST, choices = ideas.map { choice(it, Act.Show) })
    } else {
        say(Text.ON_AGAIN)
        home()
    }
}

internal fun Talk.switchedOff() {
    if (memory.power == Power.ON) lost()
}

/** It wasn't asked for, so the phone did it. */
private fun Talk.lost() {
    memory = memory.copy(power = Power.LOST)
    isOff()
    when (world.brand) {
        Brand.XIAOMI -> say(Text.KEEP_ON_XIAOMI, choices = listOf(choice(Text.OPEN_APP_INFO, Act.OpenAppInfo)), small = true)
        Brand.SAMSUNG -> say(Text.KEEP_ON_SAMSUNG, small = true)
        Brand.HUAWEI -> say(Text.KEEP_ON_HUAWEI, small = true)
        Brand.OPPO -> say(Text.KEEP_ON_OPPO, choices = listOf(choice(Text.OPEN_APP_INFO, Act.OpenAppInfo)), small = true)
        Brand.OTHER -> say(Text.KEEP_ON, choices = listOf(choice(Text.OPEN_APP_INFO, Act.OpenAppInfo)), small = true)
    }
}

/** The chat of a task is open, and what was said about the switch stands in another one. Whoever comes back has to see it here. */
internal fun Talk.saysOff() {
    if (world.on || memory.power != Power.LOST || settings.agreedAt == 0L || task(memory.open) == null) return
    go(memory.open)
    if (all(here).none { m -> m.asks && m.choices.any { it.act == Act.TurnOn } }) isOff()
}

internal fun Talk.isOff() {
    val phoneDidIt = memory.power == Power.LOST || memory.power == Power.ON
    say(if (phoneDidIt) Text.SWITCHED_OFF else Text.PAUSED_ALL, choices = listOf(choice(Text.TURN_ON, Act.TurnOn)))
}

/** Nothing can be shown or done like this. */
internal fun Talk.needsSwitch() = say(Text.NEEDS_SWITCH, choices = listOf(choice(Text.TURN_ON, Act.TurnOn)))

internal fun Talk.askPauseAll() {
    goToGeneral()
    if (world.on) say(Text.PAUSE_ALL_Q, choices = listOf(choice(Text.TURN_OFF, Act.PauseAll), choice(Text.CANCEL, Act.Nothing))) else isOff()
}

internal fun Talk.pauseAll() {
    memory = memory.copy(power = Power.PAUSED, queue = emptyList(), due = emptyList())
    isOff()
    effect(Effect.SwitchOff)
}

// ---- Tokens and plans -------------------------------------------------------------------------------------

internal fun Talk.bought(e: Event.Bought) {
    memory = memory.copy(has = e.tier)
    when (e.tier) {
        Tier.FREE -> Unit

        Tier.PLUS -> {
            say(Text.BOUGHT_PLUS, Arg.Number(e.tier.tokens ?: 0))
        }

        Tier.FOREVER -> {
            say(Text.BOUGHT_FOREVER)
            // Google Play would go on taking money for it. Whoever has cancelled it before isn't told to do it again.
            if (e.plusRenews) {
                say(Text.PLUS_GOES_ON, choices = listOf(choice(Text.CANCEL_PLUS, Act.OpenSubscriptions)))
            }
        }
    }
}

/** Whoever gets his money back for Forever can still have Plus. */
internal fun Talk.planEnded() {
    val hadForever = memory.has == Tier.FOREVER || world.tier == Tier.PLUS
    memory = memory.copy(has = world.tier)
    val tokens = Arg.Number(world.tier.tokens ?: 0)
    if (hadForever) say(Text.FOREVER_ENDED, tokens) else say(Text.PLAN_ENDED, tokens)
}
