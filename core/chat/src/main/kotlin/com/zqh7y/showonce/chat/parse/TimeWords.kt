package com.zqh7y.showonce.chat.parse

/** Words about times and days in both languages. Other forms of a word are found by [Closeness]. */
internal object TimeWords {
    /** Monday first. */
    val weekdays = listOf(
        "monday mondays mon понедельник понедельникам пн пон",
        "tuesday tuesdays tue tues вторник вторникам вт",
        "wednesday wednesdays wed weds среда среду средам ср",
        "thursday thursdays thu thur thurs четверг четвергам чт чет",
        "friday fridays fri пятница пятницу пятницам пт пят",
        "saturday saturdays sat суббота субботу субботам сб суб",
        "sunday sundays sun воскресенье воскресеньям вс воскр",
    ).map(::set)
    val months = listOf(
        "january jan января янв", "february feb февраля фев", "march mar марта мар", "april apr апреля апр", "may мая май", "june jun июня июн",
        "july jul июля июл", "august aug августа авг", "september sep sept сентября сен сент", "october oct октября окт",
        "november nov ноября ноя нояб", "december dec декабря дек",
    ).map(::set)

    val every = set("every each каждый каждую каждое каждые")
    val daily = set("daily everyday ежедневно")
    val weekly = set("weekly еженедельно")
    val day = set("day days день дня дней дни дням")
    val week = set("week weeks неделя неделю недели недель")
    val by = set("по")
    val on = set("on at в во на с from")

    /** Only together with "day": "working days", «по рабочим дням». */
    val working = set("work working business week будний будние будним рабочий рабочие рабочим")
    val weekday = set("weekday weekdays workday workdays будни будням буднях")
    val weekend = set("weekend weekends выходные выходным выходной")
    val except = set("except but not кроме но не")
    val until = set("- to through till until по до")
    val next = set("next this следующий следующую следующее эту этот ближайший ближайшую")
    val today = set("today сегодня")
    val tonight = set("tonight")
    val tomorrow = set("tomorrow tmrw завтра")
    val dayAfter = set("послезавтра")
    val afterThat = set("after")

    /** Behind a number: "27th", «27-го», «27 числа». */
    val th = set("th st nd rd го ого числа")

    val after = set("in after через спустя")
    val minutes = set("minute minutes min mins минута минуту минуты минут мин")
    val hours = set("hour hours hr hrs h час часа часов ч")
    val half = set("half пол")
    val halfHour = set("полчаса")
    val halfOf = set("пол половина половине половину")
    val oneAndHalf = set("полтора")
    val quarter = set("quarter четверть четверти")
    val of = set("a an of the")
    val and = set("and и")
    val past = set("past after")
    val to = set("to before")
    val minus = set("без")

    val fromHere = set("from")
    val now = set("now")
    val later = set("later")

    val at = set("at to for by around @ в во к на около")
    val oClock = set("oclock h час часа часов ч")
    val noon = set("noon midday полдень")

    /** Only in «в обед». */
    val lunch = set("обед")
    val midnight = set("midnight полночь")
    val inThe = set("in at the")
    val am = set("am")
    val pm = set("pm")
    val morning = set("morning mornings утро утра утром утрам")
    val afternoon = set("afternoon afternoons дня днем")
    val evening = set("evening evenings вечер вечера вечером вечерам")
    val night = set("night nights ночь ночи ночью ночам")

    /** These say when by themselves: «вечером». The English ones need "in the". */
    val alone = set("утром днем вечером ночью")

    val once = set("once однажды разово")
    val one = set("one один 1 just")
    val times = set("time раз once")

    val numbers: Map<Int, Set<String>> = mapOf(
        1 to "one один одну одна",
        2 to "two два две",
        3 to "three три",
        4 to "four четыре",
        5 to "five пять пяти",
        6 to "six шесть",
        7 to "seven семь",
        8 to "eight восемь",
        9 to "nine девять",
        10 to "ten десять десяти",
        11 to "eleven одиннадцать",
        12 to "twelve двенадцать",
        15 to "fifteen пятнадцать",
        20 to "twenty двадцать двадцати",
        30 to "thirty тридцать",
        40 to "forty сорок",
        50 to "fifty пятьдесят",
    ).mapValues { set(it.value) }

    val many: Set<String> = numbers.filterKeys { it > 1 }.values.flatten().toSet() + "several" + "many" + "несколько" + "много"

    /** «Половина восьмого» */
    val ordinals = listOf(
        "первого", "второго", "третьего", "четвертого", "пятого", "шестого", "седьмого", "восьмого", "девятого", "десятого", "одиннадцатого", "двенадцатого",
    )

    /** «Первого января», from 1. */
    val datesInWords = ordinals + listOf(
        "тринадцатого",
        "четырнадцатого",
        "пятнадцатого",
        "шестнадцатого",
        "семнадцатого",
        "восемнадцатого",
        "девятнадцатого",
        "двадцатого",
    )

    /** What can't be planned, word by word: every other day, every 3 days, «через день», «раз в два дня». */
    val everyOther: List<List<Set<String>>> by lazy {
        val some = numbers.filterKeys { it > 1 }.flatMap { (n, words) -> words + "$n" }.toSet()
        val second = set("other second third второй вторую второе третий третью третье")
        val days = day + week + weekdays.flatten()
        listOf(
            listOf(every, second, days),
            listOf(every, some, day + week),
            listOf(set("раз"), set("в"), some, day + week),
            listOf(set("через"), set("день")),
        )
    }

    /** With one of these in front only the time is new, and the days stay. */
    val move = set("change move shift reschedule перенеси перенести измени изменить поменяй поменять сдвинь сдвинуть передвинь передвинуть")

    /** They belong to a sentence about a time and say nothing by themselves. */
    val small = set(
        "run start do launch play repeat set put schedule plan make change move it to at on in time for the a please my me now of - and from " +
            "запускай запускать запусти запустить запускается включай включать включи делай делать сделай сделать выполняй повторяй поставь ставь поставить " +
            "назначь запланируй планируй перенеси измени поменяй перенести сдвинь передвинь shift reschedule в во на к по и время пожалуйста мне это",
    )

    /** Names of tasks nobody knows don't have these in them: "morning every" is a sentence that wasn't understood. */
    val noNames: Set<String> by lazy {
        (listOf(every, day, week, except, today, tonight, tomorrow, dayAfter, minutes, hours, weekday, weekend, daily) + weekdays).flatten().toSet()
    }

    val all: Set<String> by lazy {
        (
            weekdays + months + numbers.values +
                listOf(
                    every, daily, day, week, working, weekday, weekend, except, next, today, tonight, tomorrow, dayAfter, minutes, hours, halfHour, halfOf,
                    oneAndHalf, quarter, noon, lunch, midnight, morning, afternoon, evening, night, alone, once, small, datesInWords.toSet(),
                )
            ).flatten().toSet()
    }

    private fun set(words: String): Set<String> = words.split(' ').toSet()
}
