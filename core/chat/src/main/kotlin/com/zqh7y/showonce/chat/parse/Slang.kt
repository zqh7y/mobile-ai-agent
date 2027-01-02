package com.zqh7y.showonce.chat.parse

/** Short and sloppy words for what the phrases know already. They only count when the line isn't understood as it stands. */
internal object Slang {
    private val table =
        """
        u, ya, yu = you
        ur, yr = your
        r = are
        y = why
        naw, noo, nooo, nop = no
        thx, thnx, thanx, tnx, ty, tysm, tyvm, cheers, thankyou, thank u, thank you so much, many thanks = thanks
        hiya, heya, howdy, yo, sup, wassup, whatsup, hallo, helo, hii, good afternoon, greetings = hi
        cya, see ya, see you, see you later, bb, bye bye, byebye, good bye, gn = bye
        tmr, tmrw, tmrrw, tmw, tomorow, tommorow, tommorrow, tomorro, 2morrow, 2moro, tomoro = tomorrow
        2day, tday, todays, 2nite, tonite = today
        tonite, 2nite, this evening, this night = tonight
        evry, evryday, ev = every
        everyday = every day
        rn, atm = now
        wanna, want 2 = want to
        gonna = going to
        gotta, got to, have to = need to
        lemme = let me
        gimme, give me = show me
        whats up with = why
        wat, wut, wot, whta = what
        wats, whats the, wuts = whats
        what is = what is
        how come, what for = why
        cuz, cos, coz, bc, bcuz = because
        cant = can not
        aint = is not
        doesnt, dosnt, doesn, dsnt, dont't = doesnt
        dnt, dun, don t, do nt, dont u = dont
        pic, pics = picture
        msg, msgs = message
        txt = text
        mins, mns = minutes
        sec, secs = seconds
        o clock, oclok = oclock
        half an hour, half hour, half a hour = 30 minutes
        an hour and a half, one and a half hours, hour and a half = 90 minutes
        every single = every
        each and every = every
        on a daily basis, all days = every day
        weekday mornings = weekdays in the morning
        monday to friday, monday through friday = weekdays
        in the mornings = every morning
        in the evenings = every evening
        at nights = every night
        this morning = today
        get rid, bin, trash, scrap, nuke, dump, wipe = delete
        kill = delete
        set up, setup = set
        fire up, kick off, trigger, activate, fire off, initiate = run
        reschedule = change
        put back = bring back
        щас, ща, сча, сичас, счас, щаз = сейчас
        че, чо, шо, чево, чего, што, чиво = что
        чета, чето, чот, чтото, што то = что то
        каво, ково = кого
        тя = тебя
        те = тебе
        ваще, вобще, вообще то = вообще
        пж, пжл, пжлст, пжлста, пжста, плз, плиз, плис, пжалста, пажалуста, пожалуста, пожалста, пожайлуста = пожалуйста
        спс, спсб, сенкс, пасиб, пасибо, спасиб, спасибки, спасибочки, благодарю, мерси, сяп = спасибо
        прив, приветы, приветствую, здарова, дарова, здаров, здорово, хай, хеллоу, салам, салют, ку, здрасте, здрасьте, здрасти, здрась, даров = привет
        доброго времени суток, доброй ночи, добрейший вечерочек, доброго дня, доброе = привет
        спокойной ночи, сладких снов, споки, споки ноки, бай, бб, чао, покеда, пока пока, покасики, до встречи, до завтра, всего доброго = пока
        скока, сколька, скоко = сколько
        када, кагда = когда
        куды = куда
        нада, нато = надо
        ненадо, ненада = не надо
        нехочу = не хочу
        неработает, не раб, не пашет, не фурычит, не робит, глючит, барахлит = не работает
        не пошло, не запустилось, не запустился, не запустилась, не запустились, не сделалось, не выполнилось = не сработало
        не прошло, не вышло = не получилось
        завтро, зафтра, завтр = завтра
        севодня, сегодна, седня, седня, сегодняшний = сегодня
        ежедневно = каждый день
        каждыйдень, каждый божий день, изо дня в день, все дни = каждый день
        кажд, каж, кажый, каждй = каждый
        утречком, с утра, поутру, с утреца, с самого утра = утром
        вечерком, под вечер, ввечеру = вечером
        в будние дни, в рабочие дни, в будни, по рабочим = по будням
        в выходные дни = по выходным
        полчасика, полчасика, пол часа, пол часика = полчаса
        часик, часок = час
        минуток, минутки, минуточек = минут
        неделька, недельку = неделю
        удоли, удалите, удолить, удли, грохни, снеси, снести, выкини, выброси, уничтожь, сноси = удали
        запускани, запусьти, запушти, стартуй, стартани, врубай, вруби, запускай ка, погнали, жмакни = запусти
        вырубай, выруби, вырубись = выключи
        зделай, зделой, сделой, сдлай = сделай
        скинь, кинь, пошли, отошли, зашли, отправь ка = отправь
        черкани, чиркани = напиши
        вернуть взад, верни взад, восстанови обратно = верни
        по английски, на инглиш, на англ, инглиш = по английски
        по новой, еще разочек, по второму кругу, еще раз по новой, и еще раз = еще раз
        то же самое, тоже самое, тоже, все то же самое = то же самое
        """.trimIndent()

    private val says: Map<List<String>, String> = HashMap<List<String>, String>().apply {
        for (l in table.lines()) {
            val (all, means) = l.split(" = ")
            all.split(", ").forEach { s -> this[Token.read(s).map { it.word }] = means }
        }
    }

    private val longest = says.keys.maxOf { it.size }

    /** One word in words we know, or null. */
    fun says(word: String): String? = says[listOf(word)]

    /** How many of the next tokens belong together, and what they say. A name is no slang. */
    fun longest(t: List<Token>, at: Int, isName: (String) -> Boolean): Pair<Int, String>? = (minOf(longest, t.size - at) downTo 1).firstNotNullOfOrNull { n ->
        val some = t.subList(at, at + n).map { it.word }
        if (some.any(isName)) null else says[some]?.takeIf { it != some.joinToString(" ") }?.let { n to it }
    }
}
