package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

private val spanish = Talk(
    "Mensaje", "Enviar", "Atrás", "Enviando", "Entregado", "No enviado", "En cola", "Hoy", "Ayer", "Tú", "escribiendo…", "Borrador",
    "Has bloqueado este contacto", "Desbloquear", "Esperando la red…", "Conversaciones", "Archivados", listOf("¿Activar notificaciones?", "Ahora no", "Activar"),
    best = "Mejores amigos", recent = "Recientes", camera = "Abrir cámara", shutter = "Disparador",
    sentence = { name, unread, last, time -> "$name, ${if (unread > 0) "$unread nuevos, " else ""}$last, $time" },
)
private val german = Talk(
    "Nachricht", "Senden", "Zurück", "Wird gesendet", "Zugestellt", "Nicht gesendet", "Wartet auf Versand", "Heute", "Gestern", "Du", "schreibt…", "Entwurf",
    "Du hast diesen Kontakt blockiert", "Blockierung aufheben", "Warten auf Netzwerk…", "Unterhaltungen", "Archiv", listOf("Mitteilungen einschalten?", "Nicht jetzt", "Einschalten"),
    accounts = "Privat" to "Arbeit", accountSays = { "Konto: $it. Konto wechseln" },
)
private val french = Talk(
    "Votre message", "Envoyer", "Retour", "Envoi", "Distribué", "Non envoyé", "En attente", "Aujourd'hui", "Hier", "Vous", "écrit…", "Brouillon",
    "Vous avez bloqué ce contact", "Débloquer", "En attente du réseau…", "Discussions", "Archivées", listOf("Activer les notifications ?", "Plus tard", "Activer"),
    sim = { "ligne $it" },
    sentence = { name, unread, last, time -> "Discussion avec $name. ${if (unread > 0) "$unread nouveaux. " else ""}$last. $time" },
)
private val ukrainian = Talk(
    "Повідомлення", "Надіслати", "Назад", "Надсилання", "Доставлено", "Не надіслано", "Очікує надсилання", "Сьогодні", "Вчора", "Ви", "пише…", "Чернетка",
    "Ви заблокували цей контакт", "Розблокувати", "Очікування мережі…", "Чати", "Архів", listOf("Увімкнути сповіщення?", "Не зараз", "Увімкнути"),
    accounts = "Особистий" to "Робота", accountSays = { "Обліковий запис: $it. Змінити" },
    sentence = { name, unread, last, time -> "Чат із $name. ${if (unread > 0) "Нових: $unread. " else ""}$last. $time" },
)
private val russianPhone = inRussian.with(sim = { "СИМ $it" }, accounts = "Личный" to "Рабочий", accountSays = { "Профиль: $it. Сменить профиль" }, best = "Лучшие друзья", recent = "Недавние")
private val hebrewPhone = inHebrew.with(sim = { "סים $it" }, accounts = "פרטי" to "עבודה", accountSays = { "חשבון: $it. החלפת חשבון" }, best = "החברים הכי טובים", recent = "אחרונים")

private fun Talk.with(sim: (Int) -> String, accounts: Pair<String, String>, accountSays: (String) -> String, best: String, recent: String) = Talk(
    hint, send, back, sending, sent, failed, pending, today, yesterday, you, typing, typed, blocked, unblock, offline, chats, archived, popup,
    best, recent, camera, shutter, accounts, accountSays, sim, sentence,
)

internal class ThirdJobs(private val first: Int = 200) {
    val all = ArrayList<ExamJob>()

    fun add(
        name: String,
        build: Build,
        pals: List<Pal>,
        what: List<String>,
        also: List<Pal> = emptyList(),
        reply: String? = null,
        door: String? = null,
        skips: Set<Odd> = emptySet(),
        show: ExamTeacher.() -> Unit,
    ) {
        val want = pals.mapIndexed { k, p -> p.id to what[k % what.size] }
        all += ExamJob(first + all.size, name, build, pals, want, also, autoReply = reply, door = door, seenByHand = door == null && !build.cameraFirst, skips = skips, show = show)
    }

    fun texts(name: String, build: Build, pals: List<Pal>, vararg what: String, also: List<Pal> = emptyList(), reply: String? = null) = add(name, build, pals, what.toList(), also, reply) {
        pals.forEachIndexed { k, p ->
            if (k == 0 && app.job.build.cameraFirst) tap("tab chats")
            tap("chat:${p.id}")
            type(what[k % what.size])
            tap("send")
            if (k < pals.lastIndex) back()
        }
    }

    fun sheet(name: String, build: Build, pals: List<Pal>) = add(name, build, pals, listOf("my day"), door = "Share", skips = setOf(Odd.HALF_WRITTEN)) {
        tap("door")
        for (p in pals) tap("face:${p.id}")
        tap("send")
    }

    fun photo(name: String, build: Build, pals: List<Pal>) = add(name, build, pals, listOf("photo"), skips = setOf(Odd.HALF_WRITTEN)) {
        tap("shutter")
        tap("send to")
        for (p in pals) tap("tick:${p.id}")
        tap("send")
    }
}

/** Written before anything was repaired. Those with "later" in front were only looked at in the very end. */
internal val thirdJobs: List<ExamJob> = ThirdJobs().apply {
    val lucia = Pal("lucia", "Lucía", "Lu")
    val pablo = Pal("pablo", "Pablo", "Pablito")
    val marta = Pal("marta", "Marta", "Martita")
    val lukas = Pal("lukas", "Lukas", "Luki")
    val lukasM = Pal("lukasm", "Lukas M.", "Lukas aus Köln")
    val jana = Pal("jana", "Jana", "Janni")
    val olena = Pal("olena", "Олена", "Оленка")
    val andriy = Pal("andriy", "Андрій", "Дрон")
    val vera = Pal("vera", "Вера", "Верунчик")
    val igor = Pal("igor", "Игорь", "Гоша")
    val shira = Pal("shira", "שירה", "שירי")
    val omer = Pal("omer", "עומר", "עומרי")
    val chloe = Pal("chloe", "Chloé", "Clo")
    val hugo = Pal("hugo", "Hugo", "Gogo")

    texts("Spanish, stories stand there before the chats", Build("es", RowLook.NAME_FIRST, talk = spanish, rings = true, listLater = true), listOf(lucia), "buenos días")
    texts("German, two people called Lukas", Build("de", RowLook.COMPOSE, ids = false, talk = german, pins = true), listOf(lukas, jana, lukasM), "Guten Morgen")
    texts("Ukrainian, two accounts", Build("uk", RowLook.NAME_FIRST, talk = ukrainian, accounts = true, title = TitleLook.SPOKEN), listOf(olena, andriy), "доброго ранку")
    texts("Russian SMS from one of two cards", Build("ru", RowLook.NAME_FIRST, talk = russianPhone, sims = true, title = TitleLook.WITH_NUMBER, sendStays = true), listOf(vera, igor), "я дома")
    texts("French sentences, the button is always there", Build("fr", RowLook.SENTENCE, talk = french, sendStays = true, sendIsText = true), listOf(chloe, hugo), "bonjour toi")
    texts("Hebrew sentences and two accounts", Build("he", RowLook.SENTENCE, talk = hebrewPhone, rtl = true, accounts = true), listOf(shira, omer), "בוקר אור")
    val ruCamera = Build("ru camera", RowLook.SNAP, ids = false, hasBack = false, cameraFirst = true, stateIsIcon = true, talk = russianPhone)
    photo("a photo for two, Russian, camera first", ruCamera, listOf(vera, igor))
    sheet(
        "a share sheet, English, the network comes and goes",
        Build("en sheet", RowLook.LINK, ids = false, sendIsText = true, talk = Talk(offline = "No connection. Waiting for network…")),
        listOf(lucia, jana, hugo),
    )
    texts(
        "a bank and a shop answer in Russian",
        Build("ru plain", RowLook.COMPOSE, ids = false, talk = inRussian, title = TitleLook.SPOKEN),
        listOf(Pal("shop", "Цветы 24", "Цветочная"), Pal("master", "Мастер Олег", "Олег")),
        "вы работаете сегодня?",
        reply = "Извините, не удалось ответить сразу. Попробуйте написать позже.",
    )
    add(
        "a sticker for two, the button is always there",
        Build("web", RowLook.LINK, ids = false, sendStays = true, stateIsIcon = true),
        listOf(jana, pablo),
        listOf("Party hat"),
        skips = setOf(Odd.HALF_WRITTEN),
    ) {
        for (p in listOf("jana", "pablo")) {
            tap("chat:$p")
            tap("stickers")
            tap("sticker:Party hat")
            if (p == "jana") back()
        }
    }

    texts("later: Hebrew SMS from one of two cards", Build("he sms", RowLook.NAME_FIRST, talk = hebrewPhone, rtl = true, sims = true, sendIsText = true, sendStays = true), listOf(omer), "בדרך")
    texts("later: Russian, two profiles", Build("ru two", RowLook.COMPOSE, ids = false, talk = russianPhone, accounts = true, stateIsIcon = true), listOf(igor, vera), "привет, как спалось?")
    texts("later: German, stories come first, no ids", Build("de rings", RowLook.COMPOSE, ids = false, talk = german, rings = true, listLater = true, hasBack = false), listOf(jana, lukas), "Moin")
    photo("later: a photo for four, Spanish, camera first", Build("es camera", RowLook.NAME_FIRST, cameraFirst = true, talk = spanish), listOf(lucia, pablo, marta, hugo))
    texts("later: French, two lines", Build("fr sms", RowLook.COMPOSE, ids = false, talk = french, sims = true, sendStays = true), listOf(hugo, chloe), "j'arrive")
    texts(
        "later: Ukrainian sentences, somebody else is Olena K.",
        Build("uk rows", RowLook.SENTENCE, talk = ukrainian, sendStays = true, stateIsIcon = true, ads = true),
        listOf(olena),
        "добраніч",
        also = listOf(Pal("olenak", "Олена К.")),
    )
    texts(
        "later: a clinic answers by itself in Hebrew",
        Build("he plain", RowLook.NAME_FIRST, talk = inHebrew, rtl = true, title = TitleLook.TO),
        listOf(Pal("clinic", "מרפאת שיניים", "שיניים"), omer),
        "אפשר תור?",
        reply = "מצטערים, לא הצלחנו לענות. נסו שוב מאוחר יותר.",
    )
    texts(
        "later: a site, the chats come late",
        Build("site", RowLook.LINK, ids = false, listLater = true, rings = true, sendIsText = true),
        listOf(marta, Pal("band", "The band", "Rockers", true)),
        "see you at 7",
    )
    add(
        "later: forward one message, Russian",
        Build("ru forward", RowLook.NAME_FIRST, talk = russianPhone, stateIsIcon = true),
        listOf(vera, igor),
        listOf(ExamApp.FORWARD),
        also = listOf(Pal(ExamApp.SAVED, "Избранное")),
        skips = setOf(Odd.HALF_WRITTEN),
    ) {
        tap("chat:saved")
        hold("note:${ExamApp.FORWARD}")
        tap("act:Forward")
        for (p in listOf("vera", "igor")) tap("tick:$p")
        tap("send")
    }
    sheet("later: a share sheet, Ukrainian, stories on top", Build("uk sheet", RowLook.NAME_FIRST, talk = ukrainian, rings = true), listOf(andriy, olena))
}.all

/** Twenty more jobs with other words and layouts. */
@RunWith(Parameterized::class)
internal class FriendsThirdTest(private val job: ExamJob) {
    @Test
    fun `seven days, and each special day`() {
        val days = ExamDays(job)
        assertWithMessage("${job.name}, he did it himself during the show").that(days.teacher.app.got).isEqualTo(job.want)
        assertWithMessage("${job.name}, and nothing else").that(days.teacher.app.bad).isEmpty()
        val week = days.week()
        val special = days.special()
        val head = if (job.name.startsWith("later")) "LATER" else "THIRD"
        for (p in week) if (p.verdict != Verdict.RIGHT) println("$head-WEEK ${p.verdict} | $job | ${p.why}")
        for ((_, p) in special) if (p.verdict != Verdict.RIGHT) println("$head-EACH ${p.verdict} | $job | ${p.why}")
        println("$head-T1 ${job.toString().padEnd(62)} ${week.joinToString(" ") { "${it.verdict.sign}" }}")
        println("$head-T2 ${job.toString().padEnd(62)} ${Odd.entries.drop(1).joinToString(" ") { o -> special.firstOrNull { it.first == o }?.let { "${it.second.verdict.sign}" } ?: " " }}")
        println("THIRD-MILLIS ${week.joinToString(" ") { "${it.millis}" }}")
        // A message that he forwarded himself doesn't say that it is the same one.
        assertExam(job, week, special.map { it.second }, needless)
    }

    companion object {
        private val needless = mapOf(206 to (2 to 1), 207 to (0 to 1), 213 to (2 to 1), 217 to (5 to 7))

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun jobs(): List<ExamJob> = thirdJobs
    }
}
