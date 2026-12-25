package com.zqh7y.showonce.talk

import com.zqh7y.showonce.chat.Offers
import com.zqh7y.showonce.chat.World
import com.zqh7y.showonce.data.Secrets
import com.zqh7y.showonce.data.Store
import com.zqh7y.showonce.model.Language
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.phone.PhoneFacts
import com.zqh7y.showonce.phone.speech
import com.zqh7y.showonce.service.Clock
import com.zqh7y.showonce.tokens.Moment
import com.zqh7y.showonce.tokens.Tier
import java.time.LocalDate

/** Collects what the conversation has to know at this moment. */
class Facts(
    private val store: Store,
    private val clock: Clock,
    private val phone: PhoneFacts,
    private val tier: () -> Tier,
    private val connected: () -> Long?,
    private val offers: () -> Offers?,
) {
    val moment: Moment get() = Moment(clock.wall(), clock.running(), clock.boot())

    suspend fun now(runs: List<RunRecord>): World {
        val settings = store.settings.value
        return World(
            now = clock.here(),
            moment = moment,
            salt = Secrets.newId(),
            tasks = store.tasks.value,
            plans = store.plans.value,
            runs = runs,
            far = store.running(),
            tokens = store.tokens.value,
            tier = tier(),
            offers = offers(),
            on = phone.isOn(),
            connected = connected(),
            blocked = phone.blocked,
            brand = phone.brand,
            language = if (speech(settings.language).language == "ru") Language.RUSSIAN else Language.ENGLISH,
            hours24 = phone.hours24,
            workDays = phone.workDays,
            settings = settings,
            mayNotify = phone.mayNotify,
            terms = TERMS,
            termsFrom = TERMS_FROM,
        )
    }

    private companion object {
        /** Goes up whenever the terms in `docs/legal` change in a way that matters. Then the user reads about it once. */
        const val TERMS = 1

        /** The day from which changed terms count for whoever has accepted older ones: at least 30 days after the update. */
        val TERMS_FROM: LocalDate? = null
    }
}
