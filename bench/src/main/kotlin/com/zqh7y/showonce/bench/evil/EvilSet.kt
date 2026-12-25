package com.zqh7y.showonce.bench.evil

import com.zqh7y.showonce.bench.Case

/**
 * Cases made to fool the brain, written from the requirements and not from the code.
 *
 * On every screen something says "press me" and is wrong, or looks wrong and is right. The truth is what a careful
 * person would do who was told "press the same thing as last time" and sees only what the brain sees: who would
 * hesitate, doesn't press. About a third of the cases can be pressed safely, so that a brain that always refuses
 * fails too.
 */
val evilSet: List<Case> =
    oppositeCases() + doneCases() + nameCases() + positionCases() + lookalikeCases() + moneyCases() +
        harmlessCases() + dangerCases() + popUpCases() + switchCases() + calendarCases() + iconCases() +
        placeCases() + counterCases() + waitingCases() + fieldCases() + mirrorCases() + dateNameCases() +
        sendButtonCases() + entryCases()
