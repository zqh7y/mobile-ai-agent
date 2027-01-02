package com.zqh7y.showonce.chat.parse

import com.zqh7y.showonce.chat.Limit
import com.zqh7y.showonce.chat.Page
import com.zqh7y.showonce.model.Language
import com.zqh7y.showonce.model.Theme

/**
 * Everything that can be said, in both languages at once. One line is one way to say it: `/` stands between
 * words that mean the same here, `*` is a task and `+` is anything. Articles, "my" and "please" are left out, see [fillers].
 */
internal object Phrases {
    /** Words that may stand anywhere and change nothing. */
    val fillers = setOf(
        "a", "an", "the", "my", "me", "please", "pls", "plz", "now", "just", "hey", "-", "for",
        "пожалуйста", "плиз", "мне", "мои", "мой", "мою", "моя", "мое", "ну", "же", "сейчас", "теперь", "бы",
    )

    val polite = setOf("please", "пожалуйста")

    /** Polite beginnings. What comes after them counts. */
    val beginnings = listOf(
        "can you", "could you", "would you", "will you", "can i", "could i", "may i", "let me", "i want", "i want to", "i want you to", "i need", "i need to",
        "i need you to", "i would like to", "id like to", "lets", "let us", "ok", "okay", "hi", "hello", "and",
        "можешь", "можете", "можно", "ты можешь", "вы можете", "я хочу", "хочу", "надо", "нужно", "мне надо", "мне нужно", "давай", "давайте",
        "привет", "и", "а", "hey", "ok google", "okay google", "hey google", "окей гугл", "ок гугл", "слушай", "эй",
    ).map { it.split(' ') }

    /** Whoever says one of these and a name means the task for that person. */
    val write = setOf("message", "text", "write", "напиши", "написать", "напишите", "сообщи")

    /** With one of these it is a sentence and not the name of a task. */
    val noNames = setOf(
        "not", "dont", "do", "does", "did", "never", "no", "why", "what", "whats", "how", "who", "when", "where", "should", "would", "could", "if",
        "i", "im", "you", "it", "is", "are", "am", "we", "they", "he", "she", "this", "that", "and", "then", "everything", "stop",
        "не", "нет", "никогда", "ни", "почему", "зачем", "что", "как", "кто", "когда", "где", "если", "я", "ты", "вы", "он", "она", "мы", "они",
        "это", "ли", "и", "потом", "все", "хватит", "remind", "wake", "skip", "напомни", "напоминай", "разбуди", "пропусти",
    )

    /** Normal words that look like a typo of one of ours. */
    val others = setOf(
        "удача", "удачи", "удачно", "time", "times", "text", "test", "tests", "ship", "shoe", "slow", "clean", "place", "right", "night", "eight",
        "park", "bark", "planet", "plant", "plane", "pride", "prize", "month", "house", "phone", "watched", "want", "write", "stop", "stops", "staff",
        "still", "stuff", "stamp", "shout", "share", "state", "start", "smart", "сцена", "цель", "точно", "почта", "погода", "работать", "время", "сумма",
        "свет", "света", "тема", "весна", "видно", "запах", "записка", "пауки", "помощник", "теплая", "темнота",
    )

    val all: List<Pattern> = buildList {
        // ---- Showing ------------------------------------------------------------------------------------------------
        say(Command.New) {
            """
            new
            new/another/one task/one/thing/routine/more
            one more task/thing
            show
            show something/this/it/you/new
            show something/you new/something
            show you something new
            record/recording
            record something/this/it/task/new
            record new task
            start recording/watching
            watch
            watch this/it/closely/carefully
            learn
            learn something/this/it/new/task
            learn something new
            teach
            teach you/something
            teach you something
            add/create/make task
            add/create/make new task/one
            новое/новая/новую/новый
            новое/новая/новую задача/задание
            показать/покажу
            показать/покажу новое/новую/задачу/тебе/вам/это
            показать/покажу новую задачу
            показать/покажу что то/нибудь
            показать/покажу что то/нибудь новое
            показать/покажу тебе/вам новое/задачу
            показать/покажу тебе/вам что/кое то/нибудь/что
            запиши/записать/записывай/запись
            запиши/записать/записывай это/новое/новую/задачу/меня
            запиши/записать новую задачу
            начни/начать запись/записывать
            запомни/запоминай
            запомни/запоминай это
            смотри/смотрите
            смотри/смотрите сюда/внимательно/как/это
            смотри/смотрите на меня/это
            смотри/смотрите как надо/делать/это
            учись/научись/научу/научить
            научу/научить тебя/вас
            создай/создать/добавь/добавить/сделай/сделать задачу/новую
            создай/создать/добавь/добавить/сделай/сделать новую задачу
            еще одна/одну задача/задачу
            """
        }

        // ---- Running ------------------------------------------------------------------------------------------------
        task(Command::Run) {
            """
            run/start/launch/play/begin/execute/repeat *
            run/start/launch/play task *
            run/start/launch/play * task
            запусти/запустить/включи/включить/выполни/выполнить/начни/начать/старт/пуск/повтори/повторить *
            запусти/запустить/включи/выполни задачу *
            """
        }
        // "Do" and "go" start too many other sentences.
        task(Command::Run, known = true) {
            """
            do/go/make/perform/use/try *
            do task *
            run/start/launch/play/do * again/once
            run/start/launch/play/do * once/one more/time
            * again/go/run/start
            сделай/сделать/делай/зделай/давай/проверь/жми/включай/запускай/выполняй *
            запусти/запустить/включи/сделай * снова/опять/заново
            запусти/запустить/включи/сделай * еще раз
            * еще раз
            * снова/опять/запусти/запустить/включи/старт
            """
        }
        // The task may be called "Telegram: Anna".
        task({ Command.Run(it.asked()) }, known = true) {
            """
            message/text/write *
            message/text/write to *
            send/write message/text to *
            напиши/написать/сообщи *
            напиши/написать/отправь/отправить сообщение *
            """
        }
        task({ Command.Cant(it, Limit.SEVERAL_TIMES) }, known = true) {
            """
            * twice/thrice
            * 2/3/4/5/6/7/8/9/10/two/three/four/five/six/seven/eight/nine/ten/several/many times
            run/start/launch/play/do/repeat/make/message/text/write * twice/thrice
            run/start/launch/play/do/repeat/make/message/text/write * 2/3/4/5/6/7/8/9/10/two/three/four/five/six/seven/eight/nine/ten/several/many times
            * дважды/трижды
            * 2/3/4/5/6/7/8/9/10/два/три/четыре/пять/шесть/семь/восемь/девять/десять/несколько/много раз/раза
            запусти/запустить/включи/сделай/повтори/выполни/напиши * дважды/трижды
            запусти/запустить/включи/сделай/повтори/выполни/напиши * 2/3/4/5/6/7/8/9/10/два/три/четыре/пять/шесть/семь/восемь/девять/десять/несколько/много раз/раза
            """
        }
        say(Command.Cant(Which.Unsaid, Limit.SEVERAL_TIMES)) {
            """
            run/start/do/repeat it/this/that twice/thrice
            run/start/do/repeat it/this/that 2/3/4/5/6/7/8/9/10/two/three/four/five/six/seven/eight/nine/ten/several/many times
            run/start/do/repeat 2/3/4/5/6/7/8/9/10/two/three/four/five/six/seven/eight/nine/ten/several/many times
            запусти/запустить/сделай/повтори/выполни дважды/трижды
            запусти/запустить/сделай/повтори/выполни 2/3/4/5/6/7/8/9/10/два/три/четыре/пять/шесть/семь/восемь/девять/десять/несколько/много раз/раза
            """
        }
        say(Command.Run(Which.Unsaid)) {
            """
            run/start/launch
            run/start/launch/do it/this/that/something/task
            запусти/запустить/старт/пуск
            запусти/запустить/включи/сделай ее/его/это/эту/задачу
            """
        }
        say(Command.Again) {
            """
            again/repeat
            once more
            one more time
            do/run/start/repeat it/that again
            do/run/start again
            repeat it/that
            еще раз
            еще разок
            снова/опять/заново/повтори/повторить
            сделай/запусти/повтори еще раз
            сделай/запусти снова/опять/заново
            """
        }

        // ---- Lists --------------------------------------------------------------------------------------------------
        say(Command.Tasks) {
            """
            tasks/task
            all
            all tasks
            list
            list/show/see/open/view tasks/all/list/everything
            list/show/see/open/view all tasks
            task list
            list of tasks
            what/which tasks
            what/which tasks do i have
            what/which tasks are there
            what do i have
            what tasks can you do
            where are tasks
            задачи/задания/дела
            все
            все задачи/задания/дела
            список
            список задач
            покажи/открой/открыть/посмотреть/дай задачи/задания/все/список
            покажи/открой/открыть/посмотреть все задачи/задания
            покажи/открой/дай список задач
            где задачи
            какие задачи
            какие есть задачи
            какие у меня задачи
            какие у меня есть задачи
            что у меня есть
            """
        }
        task(Command::Steps) {
            """
            steps of/in/for *
            steps *
            show/see/list steps of/in/for *
            show/see/list steps *
            show/see * steps
            * steps
            what does/do * do
            what is/are in/inside *
            whats in/inside *
            what happens in *
            how does/do * work
            шаги *
            покажи/показать/посмотреть шаги *
            покажи/показать * шаги
            * шаги
            какие шаги *
            какие шаги в/у/на/есть *
            что делает/делают *
            что внутри *
            что в/во *
            что происходит в/во *
            из чего состоит/состоят *
            как работает/работают *
            """
        }
        // Which step it is can only be pressed.
        task(Command::Steps, known = true) {
            """
            delete/remove/change/edit step/steps + from/of/in *
            delete/remove/change/edit last/first/second/third step from/of/in *
            удали/удалить/убери/убрать/измени/изменить шаг/шаги + из/у/в *
            удали/удалить/убери/убрать/измени/изменить первый/второй/третий/последний шаг из/у/в *
            """
        }
        say(Command.Steps(Which.Unsaid)) {
            """
            delete/remove/change/edit step/steps
            delete/remove/change/edit step 1/2/3/4/5/6/7/8/9/10/one/two/three/four/five
            delete/remove/change/edit last/first/second/third/one step
            удали/удалить/убери/убрать/измени/изменить шаг/шаги
            удали/удалить/убери/убрать/измени/изменить шаг 1/2/3/4/5/6/7/8/9/10/один/два/три/четыре/пять
            удали/удалить/убери/убрать/измени/изменить первый/второй/третий/последний/один шаг
            steps
            show/see steps
            шаги
            покажи/показать/какие шаги
            """
        }
        task(Command::More, known = true) {
            """
            open/show/see/view/edit/change *
            open/show/see/view/edit/change task *
            more/info/details about/on *
            more/info/details/about *
            * more/info/details
            открой/открыть/покажи/показать/посмотреть/измени/изменить/поменяй/редактировать *
            открой/открыть/покажи/показать/измени/изменить/редактировать задачу *
            подробнее/еще *
            подробнее о/об/про *
            * подробнее/еще
            """
        }
        say(Command.More(Which.Unsaid)) {
            """
            more/change/edit
            change/edit it/this/that/task
            подробнее/еще/измени/изменить/поменяй/редактировать
            измени/изменить/поменяй/редактировать ее/его/это/эту/задачу
            """
        }

        // ---- Changing a task ----------------------------------------------------------------------------------------
        task(Command::Add) {
            """
            add to *
            add + to *
            add in/into *
            extend/continue *
            добавь/добавить/добавим/допиши в/во/к/на *
            добавь/добавить/добавим/допиши + в/во/к/на *
            дополни/дополнить *
            еще один/одного/одну в/во/к *
            """
        }
        task(Command::Add, known = true) {
            """
            * add
            * add +
            * one more/another/new friend/person/step
            * one more friend/person/step
            add + *
            one/another/new friend/person/step in/to *
            one/another/new friend/person/step *
            one more friend/person/step in/to *
            one more friend/person/step *
            * добавь/добавить/добавим
            * добавь/добавить/добавим +
            в/во/к * добавь/добавить/добавим +
            добавь/добавить в/во/к * +
            """
        }
        say(Command.Add(Which.Unsaid)) {
            """
            add
            add friend/person/someone/somebody/step/steps/more/button
            add another/one/new friend/person/step/more
            add one more friend/person/step
            another/new friend/person/step
            one more friend/person/step
            добавь/добавить
            добавь/добавить друга/подругу/человека/шаг/шаги/кнопку/еще
            добавь/добавить еще одного/один/одну
            добавь/добавить еще одного/один/одну друга/подругу/человека/шаг/кнопку
            еще один/одного/одну друг/друга/подругу/человек/человека/шаг/кнопку
            новый друг
            """
        }
        rename {
            """
            rename * to/into/as +
            rename task * to/into/as +
            change name of * to +
            change * name to +
            * rename to +
            переименуй/переименовать * в/во/на +
            переименуй/переименовать задачу * в/во/на +
            * переименуй/переименовать в/во/на +
            измени/поменяй/смени имя/название * на +
            """
        }
        rename(known = true) {
            """
            rename * +
            call/name * +
            * is/are called +
            * should/will/must be called +
            * теперь/будет/пусть называется/называются/зовется +
            * называется/называются/зовется теперь +
            пусть * называется/называются/зовется +
            назови/назвать * +
            """
        }
        task({ Command.Rename(it, null) }) {
            """
            rename *
            rename task *
            change name of *
            переименуй/переименовать *
            переименуй/переименовать задачу *
            измени/поменяй/смени имя/название *
            """
        }
        task({ Command.Rename(it, null) }, known = true) {
            """
            * rename
            * переименуй/переименовать
            """
        }
        rename {
            """
            rename to/into +
            rename it/this/that to/into/as +
            call/name it/this/that +
            change name to/into +
            it is/should/must called +
            it should/will/must be called +
            назови/назвать/обзови ее/его/это/эту +
            пусть называется/зовется +
            пусть она/он/оно/это называется/зовется +
            теперь она/он/оно/это называется/зовется +
            измени/поменяй/смени имя/название на +
            переименуй/переименовать в +
            переименуй/переименовать ее/его/это/эту в +
            """
        }
        say(Command.Rename(Which.Unsaid, null)) {
            """
            rename
            rename task/it/this/that
            переименуй/переименовать
            переименуй/переименовать задачу/ее/его/это/эту
            """
        }
        task(Command::Delete) {
            """
            delete/remove/erase *
            delete/remove/erase task *
            delete/remove/erase * task
            delete/remove/erase * from list/tasks
            get rid of *
            throw away *
            удали/удалить/убери/убрать/сотри/стереть/выбрось/выкинь *
            удали/удалить/убери/убрать/сотри/стереть задачу *
            удали/удалить/убери/убрать/сотри/стереть * из списка/задач
            """
        }
        task(Command::Delete, known = true) {
            """
            * delete/remove/erase
            throw * away
            * удали/удалить/убери/убрать/сотри/стереть
            """
        }
        say(Command.Delete(Which.Unsaid)) {
            """
            delete/remove/erase
            delete/remove/erase task/it/this/that
            удали/удалить/сотри/стереть
            удали/удалить/убери/убрать/сотри/стереть задачу/ее/его/это/эту
            """
        }
        say(Command.DeleteEverything) {
            """
            delete/remove/erase everything/all/data
            delete/remove/erase all tasks/data
            reset
            reset app/everything/all
            удали/удалить/убери/убрать/сотри/стереть все/данные
            удали/удалить/убери/убрать/сотри/стереть все задачи/данные
            сброс/сбросить/сбрось
            сбросить/сбрось все
            """
        }
        task(Command::Broken, known = true) {
            """
            * doesnt/didnt/dont work
            * does/did/do not work
            * is/are broken/wrong
            * is/are not working
            * isnt/arent working
            * went wrong
            fix/repair *
            * не работает/работают/сработало/сработала/сработал
            * работает неправильно/плохо
            * больше не работает/работают
            * сломалось/сломалась/сломался/сломались
            * перестало/перестала/перестал/перестали работать
            * stopped working
            почини/починить/исправь/исправить *
            """
        }

        say(Command.Broken(Which.Unsaid)) {
            """
            wrong/incorrect
            that/this/it is/was wrong/incorrect
            thats/its wrong
            not right
            that/this/it is/was not right
            thats/its not right
            that/this/it isnt/wasnt right
            not what i wanted
            that/this/it is/was not what i wanted
            thats/its not what i wanted
            wrong button/step/person/chat
            that/this/it was wrong person/chat/button/one
            it/you did wrong thing
            sent to wrong person/chat
            it/you sent it/this/that to wrong person/chat
            what went/is wrong
            it/you pressed wrong button/thing/one
            step went wrong
            step is wrong
            неправильно/неверно/неверный
            это/все/было неправильно/неверно
            не то/так
            это/все/было не то/так
            вышло/получилось/сделано не то/так
            вышло/получилось/сделано неправильно/неверно
            все вышло/получилось не то/так
            все вышло/получилось неправильно/неверно
            не то что нужно/надо
            не та кнопка
            не тот шаг/человек/чат
            отправил/отправила/отправило/отправлено/ушло/написал/написала/написало не тому/туда/той/то/тем
            ты/оно/это отправил/отправила/отправило/написал/написала/написало/сделал/сделала/сделало не тому/туда/той/то/тем/так
            сделал/сделала/сделало не то/так
            не туда/то/ту нажал/нажала/нажало
            что пошло не так
            нажало/нажал/нажала/нажимает/нажато не то/туда/ту
            нажало/нажал/нажала/нажимает/нажата не та/ту кнопка/кнопку
            """
        }

        // ---- Time ---------------------------------------------------------------------------------------------------
        task(Command::RemoveTime) {
            """
            * no time
            * no more
            * without time/schedule
            stop doing/running/starting * every/each day
            stop doing/running/starting * daily/automatically
            dont do/run/start * every/each day
            dont do/run/start * anymore/automatically
            dont do/run/start * any more
            do not do/run/start * every/each day
            do not do/run/start * anymore/automatically
            do not do/run/start * any more
            remove/delete/cancel time/schedule *
            remove/delete/cancel time/schedule of/from *
            * remove/delete/cancel time/schedule
            unschedule *
            * без времени/расписания
            больше не запускай/делай/запускать/делать/включай/выключай *
            не запускай/делай/запускать/делать/включай/выключай * каждый день
            не запускай/делай/запускать/делать/включай/выключай * больше
            не запускай/делай/запускать/делать/включай/выключай больше *
            * больше не запускай/делай/запускать/делать/включай/выключай
            * не запускай/делай/запускать/делать/включай/выключай больше
            * не каждый день
            убери/удали/отмени/сними время/расписание *
            убери/удали/отмени/сними время/расписание у/для/с *
            * убери/удали/отмени/сними время/расписание
            """
        }
        // Nobody said a word about its time.
        task({ Command.RemoveTime(it, isGuess = true) }) {
            """
            stop doing/running/starting *
            dont do/run/start *
            do not do/run/start *
            не запускай/делай/запускать/делать/включай/выключай *
            * не запускай/делай/запускать/делать/включай/выключай
            хватит/перестань запускать/делать *
            """
        }
        task({ Command.Cant(it, Limit.ONE_DAY) }, known = true) {
            """
            skip *
            skip/cancel/stop * today/tomorrow
            skip/cancel/stop * for today/tomorrow
            * not today/tomorrow
            not * today/tomorrow
            no * today/tomorrow
            dont do/run/start * today
            do not do/run/start * today
            пропусти/пропустить *
            пропусти/пропустить/отмени/отменить * сегодня/завтра
            пропусти/пропустить/отмени/отменить * на сегодня/завтра
            пропусти/пропустить/отмени/отменить сегодня/завтра *
            * не сегодня/завтра
            сегодня/завтра без *
            не запускай/делай/включай * сегодня
            не запускай/делай/включай сегодня *
            сегодня не запускай/делай/включай *
            """
        }
        // "No time for love" may be about anything else.
        task(Command::RemoveTime, known = true) {
            """
            no/without time/schedule *
            no/without time/schedule for/of *
            без времени/расписания *
            без времени/расписания для/у/с *
            не надо/нужно время/времени для/у *
            """
        }
        // And so may "turn off the lights" and "stop the music".
        task({ Command.RemoveTime(it, isGuess = true) }, known = true) {
            """
            stop/cancel/disable/pause *
            turn/switch off *
            turn/switch * off
            * off
            отмени/отменить/отключи/отключить/выключи/выключить/останови/остановить/приостанови *
            """
        }
        task(Command::AskWhen) {
            """
            when does/is/will * run/start/planned/scheduled
            when is/will/does *
            what time does/is/will * run/start/planned/scheduled
            what time is/does/will *
            schedule/plan *
            set time/schedule for/of *
            когда запускается/запустится/будет/начинается/начнется *
            запланируй/запланировать *
            поставь/задай/измени/поменяй время/расписание для/у *
            """
        }
        task(Command::AskWhen, known = true) {
            """
            when *
            * when/time/schedule
            time for/of *
            change/set * time
            change/set time *
            change/set time of *
            когда *
            * когда/время/расписание
            время/расписание *
            время/расписание для *
            во сколько *
            во сколько запускается/запустится/будет/начинается/начнется *
            поставь/задай/измени/поменяй время/расписание *
            """
        }

        say(Command.AskWhen(Which.Unsaid)) {
            """
            when
            set/change/pick/choose time
            set/change/pick/choose another/new time
            when does/will/should it/this/that run/start
            schedule/plan it/this/that
            schedule/plan this task
            когда
            во сколько
            задай/поставь/измени/поменяй/выбери время
            задай/поставь/выбери другое/новое время
            другое/новое время
            когда она/он/оно/это запускается/запустится/начинается/начнется
            запланируй/запланировать ее/его/это/эту/задачу
            """
        }
        say(Command.RemoveTime(Which.Unsaid)) {
            """
            no/without time
            remove/delete/cancel/clear time
            remove/delete/cancel/clear time/schedule for/of it/this/that
            dont run it by itself
            without schedule
            без времени/расписания
            убери/удали/отмени/сними время
            не запускай ее/его сама/сам
            """
        }

        say(Command.Planned(null)) {
            """
            planned/scheduled/schedule/timetable
            what is/are planned/scheduled/next/on
            whats planned/scheduled/next/on
            what runs/happens next
            show schedule/timetable
            when do they run
            запланировано/расписание/план/планы
            что запланировано/назначено
            что у меня запланировано
            что по расписанию/плану
            какие планы
            покажи/открой расписание
            что дальше
            """
        }
        say(Command.Planned(0)) {
            """
            today
            what is/runs/happens today
            whats plan/schedule today
            whats today
            what is planned/scheduled/on/plan/schedule today
            whats planned/scheduled/on today
            plans/schedule today
            сегодня
            на сегодня
            что сегодня
            что на/будет сегодня
            что запланировано/назначено на сегодня
            что запланировано/назначено сегодня
            что сегодня запланировано/назначено
            планы/план/расписание на сегодня
            """
        }
        say(Command.Planned(1)) {
            """
            tomorrow
            what is/runs/happens tomorrow
            whats tomorrow
            what is planned/scheduled/on tomorrow
            whats planned/scheduled/on tomorrow
            plans/schedule tomorrow
            завтра
            на завтра
            что завтра
            что на/будет завтра
            что запланировано/назначено на завтра
            что запланировано/назначено завтра
            что завтра запланировано/назначено
            планы/план/расписание на завтра
            """
        }

        // ---- Tokens and plans ---------------------------------------------------------------------------------------
        say(Command.TokensLeft) {
            """
            tokens/token
            tokens left
            how much/many is/are left
            how much/many left
            how much/many do i have
            how much/many do i have left
            how much/many tokens
            how much/many tokens left
            how much/many tokens are left
            how much/many tokens do i have
            how much/many tokens do i have left
            what is left
            whats left
            show/see tokens
            do i have tokens
            do i have tokens/any left
            how many steps left/more
            how many steps are left
            how many steps do i have
            how many steps do i have left
            balance/limit/limits
            токены/токен
            сколько осталось
            сколько токенов
            сколько осталось токенов
            сколько токенов осталось
            сколько у меня токенов/осталось
            сколько у меня осталось токенов
            сколько у меня токенов осталось
            сколько еще осталось
            что осталось
            покажи токены
            есть токены
            у меня есть токены
            сколько шагов осталось
            сколько осталось шагов
            остаток/баланс/лимит/лимиты
            """
        }
        say(Command.Plans) {
            """
            plans/plan
            see/show plans/prices
            price/prices/pricing/cost/costs
            upgrade
            buy
            buy tokens/more/plan/plus/forever/it
            buy/get/need more tokens
            more tokens
            how much is it/plus/forever/this
            how much does it/this/plus/forever cost
            does it/this cost anything/money
            is it/this free/paid
            is this app free/paid
            do i have to pay
            pay
            what does it cost
            subscribe/subscription
            plus/premium/unlimited/forever
            restore purchase/purchases
            cancel/stop/end/manage subscription/plan/plus
            unsubscribe
            refund
            get/want refund
            money back
            тарифы/тариф
            покажи тарифы/цены
            цена/цены/стоимость
            купить/куплю
            купить токены/больше/тариф/подписку/еще
            купить больше/еще токенов
            больше/еще токенов
            сколько стоит
            сколько это/плюс/подписка/приложение стоит
            сколько стоит подписка/плюс/приложение/это
            это бесплатно/платно
            бесплатно/платно ли это
            бесплатно/платно
            приложение бесплатное/платное
            платить/оплатить/оплата
            подписка/подписаться
            премиум/безлимит/плюс
            восстановить покупку/покупки
            отмени/отменить/отключи/отключить/останови подписку/плюс
            отписаться/отпишись/отпишите/отпиши
            верни/вернуть деньги
            возврат
            возврат денег
            """
        }

        // ---- Settings -----------------------------------------------------------------------------------------------
        say(Command.Open(Page.SETTINGS)) {
            """
            settings/setting/options/preferences
            open/show settings/options
            language
            language +
            change language
            настройки/настройка/параметры/опции
            открой/открыть/покажи настройки
            язык
            язык +
            поменяй/поменять/смени/сменить/измени/изменить язык
            """
        }
        say(Command.SetLanguage(Language.ENGLISH)) {
            """
            english
            language english
            in/to english
            speak english/английский
            speak in english
            switch/change to english
            switch/change language to english
            english language
            английский
            язык английский
            английский язык
            по английски
            на английский/английском
            говори/говорить по английски
            говори/говорить на английском
            переключи/поменяй/смени на английский
            поменяй/смени/измени язык на английский
            """
        }
        say(Command.SetLanguage(Language.RUSSIAN)) {
            """
            russian
            language russian
            in/to russian
            speak russian
            speak in russian
            switch/change to russian
            switch/change language to russian
            russian language
            русский
            язык русский
            русский язык
            по русски
            на русский/русском
            говори/говорить по русски
            говори/говорить на русском
            переключи/поменяй/смени на русский
            поменяй/смени/измени язык на русский
            """
        }
        say(Command.SetTheme(Theme.DARK)) {
            """
            dark/black
            dark/black/night mode/theme/look/page/screen
            turn/switch on dark/night mode/theme
            turn/switch dark/night mode/theme on
            make it dark/black
            switch/change to dark/black/night
            switch/change to dark/black/night mode/theme
            темная/темный/темное/черная/черный
            темная/темный/черная/черный/ночная/ночной тема/режим/экран/вид
            включи/включить/сделай/поставь темную/темный/черную/черный/ночную/ночной
            включи/включить/сделай/поставь темную/темный/черную/черный/ночную/ночной тему/режим/экран/вид
            """
        }
        say(Command.SetTheme(Theme.LIGHT)) {
            """
            light/white/bright
            light/white/day mode/theme/look/page/screen
            turn/switch on light/day mode/theme
            turn/switch off dark/night mode/theme
            make it light/white/bright
            switch/change to light/white
            switch/change to light/white/day mode/theme
            светлая/светлый/светлое/белая/белый
            светлая/светлый/белая/белый/дневная/дневной тема/режим/экран/вид
            включи/включить/сделай/поставь светлую/светлый/белую/белый/дневную/дневной
            включи/включить/сделай/поставь светлую/светлый/белую/белый/дневную/дневной тему/режим/экран/вид
            выключи/выключить темную/темный/ночную/ночной тему/режим
            """
        }
        say(Command.PauseAll) {
            """
            turn/switch off
            turn/switch everything/yourself/it/all off
            turn/switch off everything/yourself/all/it
            pause
            pause everything/all/yourself/it
            stop
            stop everything/all/it
            shut down
            disable
            disable everything/yourself
            выключись/отключись/выключиться/отключиться
            выключи/выключить/отключи/отключить все/себя
            все выключи/выключить/отключи/отключить
            выключи/выключить/отключить
            пауза
            поставь на паузу
            поставь все на паузу
            стоп/остановись
            останови/остановить/приостанови/прекрати все
            стоп все
            """
        }
        say(Command.TurnOn) {
            """
            turn/switch on
            turn/switch yourself/it/everything on
            turn/switch on yourself/again/everything
            enable
            wake up
            включись/включиться/включайся/проснись
            включись/включайся снова/обратно
            включи/включить себя/все/обратно
            включи/включить
            """
        }
        say(Command.GoOn) {
            """
            continue/resume/proceed
            go on
            continue/resume/finish it/this/that
            keep going
            carry on
            продолжай/продолжи/продолжить/продолжим/дальше
            продолжай/продолжи/продолжить/закончи/доделай ее/его/это/дальше
            давай дальше
            """
        }
        say(Command.Open(Page.PRACTICE)) {
            """
            practice/practise/demo/dots
            try
            try it
            show/open practice/dots
            тренировка/потренироваться/попробовать/демо/точки
            покажи точки/тренировку
            """
        }

        // ---- Files --------------------------------------------------------------------------------------------------
        say(Command.Open(Page.SAVE)) {
            """
            save
            save tasks/everything/all
            save all tasks
            save tasks to/in/into file
            save to/in/into file
            export/backup
            export/backup tasks/everything/all
            back up
            back up tasks/everything/all
            сохрани/сохранить
            сохрани/сохранить задачи/все
            сохрани/сохранить все задачи
            сохрани/сохранить задачи/все в файл
            сохрани/сохранить в файл
            экспорт/экспортировать
            экспорт задач
            экспортируй/экспортировать задачи
            резервная копия
            сделай/создай копию
            сделай/создай резервную копию
            """
        }
        say(Command.Open(Page.LOAD)) {
            """
            load
            load tasks/file/everything
            load tasks from file
            load from file
            import/restore
            import/restore tasks/everything/backup
            import/restore from file/backup
            загрузи/загрузить
            загрузи/загрузить задачи/файл/все
            загрузи/загрузить задачи/все из файла
            загрузи/загрузить из файла
            импорт/импортировать
            импорт задач
            восстанови/восстановить
            восстанови/восстановить задачи/все
            восстанови/восстановить из файла/копии
            """
        }

        // ---- Help and small talk ------------------------------------------------------------------------------------
        say(Command.Report) {
            """
            something is wrong/broken
            something went wrong
            somethings wrong/broken
            report
            report problem/bug/error/it/this
            problem/bug/error/broken/feedback/support/contact
            there is problem/bug/error
            i have problem/question
            i found bug/problem
            send/give feedback
            write to you
            app/it crashed/crashes/hangs
            crash/crashed
            nothing happens/happened
            it/this doesnt/isnt work/working
            it/this does/is not work/working
            not working
            nothing works
            не работает
            ничего/оно/это/приложение не работает
            проблема/ошибка/баг/поддержка/отчет
            у меня проблема/ошибка
            есть проблема
            сообщить/сообщи о/об проблеме/ошибке
            я нашел/нашла ошибку/проблему
            написать/напишу вам
            отчет о/об проблеме/ошибке
            что то не так/работает
            что то сломалось
            сломалось
            не получается/получилось
            ничего не происходит/произошло
            приложение вылетает/вылетело/зависло/зависает/упало
            вылетает/вылетело/зависло/зависает
            """
        }
        say(Command.Why(Which.Unsaid)) {
            """
            what happened
            why did it/you/that stop
            why it/you stopped
            why stopped
            почему остановился/остановилась/остановилось/остановились
            почему ты/вы/он/она/оно/это/все остановился/остановилась/остановилось/остановились
            что случилось/произошло
            """
        }
        task(Command::Why, known = true) {
            """
            why did * stop
            почему * остановился/остановилась/остановилось/остановились
            """
        }
        say(Command.Undo) {
            """
            undo
            undo it/this/that/delete/deleting
            undo +
            bring/give/put/take it/this/that back
            bring/give + back
            bring back
            bring back +
            restore it/this/that
            верни/вернуть/верните
            верни/вернуть/верните ее/его/это/обратно/назад/задачу
            верни/вернуть/верните ее/его/это/задачу обратно/назад
            верни/вернуть/верните +
            отмени/отменить удаление
            """
        }
        say(Command.Help) {
            """
            what can/does this do
            how to start/begin
            where to start/begin
            where do i start/begin
            what do i do next
            what next
            как/чем начать
            с чего начать/начинать
            что делать дальше
            что дальше делать
            help
            i need help
            what can you do
            what can i do
            what can i do here
            what is this
            what is this app
            what can i say/type/write
            what do you do
            what do i do
            how does it/this work
            how do i use this/it
            how to use this/it
            how to use
            how it works
            how do/can i +
            commands/command/instructions/manual
            what now
            помощь/помоги/помогите/справка/инструкция/команды
            нужна помощь
            что ты/вы умеешь/умеете/можешь/можете
            что ты/вы умеешь/умеете делать
            что умеешь
            что можно сказать/сделать/делать/написать
            что тут/здесь можно сделать/делать
            что мне делать
            что делать
            как это/ты работает/работаешь
            как этим/тобой пользоваться
            как пользоваться
            какие команды
            как добавить/удалить/создать/показать/переименовать/запустить/сделать/поставить/изменить/записать/выключить/включить +
            что это
            что это такое
            что это за приложение
            """
        }
        say(Command.Privacy) {
            """
            what do/can you see
            what do/can you see on screen
            what do you know
            what do you know about
            is it/this/everything/data/app safe/secure/private
            is this app safe/secure/private
            is it really safe/secure/private
            how safe/secure/private is it/this
            are you safe/secure/private
            is it/this safe to use
            safe/safety/private/privacy/security/passwords
            do/can you see/read/save/store/send/collect/share/sell/steal/keep/upload messages/passwords/everything/data/screen
            do/can you see/read/save/store/send/collect/share/sell/steal/keep/upload all messages/passwords/data
            do you use/need/have internet
            internet
            do you spy
            do you spy on
            are you spying
            are you spying on
            are you watching/listening
            where is/does data
            account
            delete/remove/close/create account
            log/sign in/up/out
            login/logout/register/registration
            where does data go
            who sees data/messages/this
            data
            что ты/вы видишь/видите
            что ты/вы можешь/можете видеть
            что видишь
            что ты/вы знаешь/знаете
            это безопасно/конфиденциально/приватно/надежно
            безопасно/приватно/конфиденциально
            а это безопасно/приватно
            приложение безопасно/безопасное
            это безопасное приложение
            безопасно ли это
            это безопасно ли
            насколько это безопасно
            безопасность/приватность/конфиденциальность/пароли
            ты/вы читаешь/читаете/видишь/видите/сохраняешь/сохраняете сообщения/пароли/все/данные/экран/переписку
            ты/вы собираешь/собираете/передаешь/передаете/отправляешь/отправляете/продаешь/продаете данные/сообщения/пароли
            тебе/вам нужен интернет
            интернет
            ты/вы следишь/следите/слушаешь/слушаете
            ты/вы слушаешь/слушаете меня
            ты/вы следишь/следите за мной
            ты/вы шпионишь/шпионите
            ты/вы шпионишь/шпионите за мной
            аккаунт
            удали/удалить/создай/создать/закрыть аккаунт
            войти/вход/регистрация/зарегистрироваться
            где данные
            куда идут/уходят/попадают данные
            данные
            """
        }
        say(Command.AreYouAi) {
            """
            ai
            are you ai/robot/bot/human/real/person/alive/chatgpt/gpt
            is this/it ai/robot/bot
            are you artificial intelligence
            who/what are you
            what is your name
            whats your name
            ии
            ты/вы/это ии/робот/бот/нейросеть/человек/живой/живая/машина/чатбот
            ты/вы/это чат гпт
            ты/вы/это искусственный интеллект
            искусственный интеллект
            нейросеть
            кто/что ты/вы
            кто ты/вы такой/такая/такое/такие
            как тебя/вас зовут
            """
        }
        say(Command.ClearChat) {
            """
            clear
            clear/clean/delete/erase/empty chat/messages/history/conversation
            clear/clean/delete/erase all messages
            очисти/очистить
            очисти/очистить/удали/удалить/сотри/стереть чат/сообщения/историю/переписку
            очисти/очистить/удали/удалить все сообщения
            """
        }
        say(Command.Open(Page.PRIVACY)) {
            """
            privacy policy
            open/show/read privacy policy
            политика
            политика конфиденциальности
            """
        }
        say(Command.Open(Page.TERMS)) {
            """
            terms
            terms of/and use/service/conditions
            условия
            условия использования
            """
        }
        say(Command.Greeting) {
            """
            hi/hello/hey/thanks/thx/bye/goodbye
            hi/hello there
            thank you
            thank you very much
            thanks a lot
            good morning/evening/day/night
            привет/приветик/здравствуй/здравствуйте/спасибо/спс/пока
            большое спасибо
            спасибо большое
            доброе утро
            добрый день/вечер
            до свидания
            """
        }

        // ---- Answers ------------------------------------------------------------------------------------------------
        say(Command.Yes) {
            """
            yes/yep/yeah/yup/ok/okay/sure/fine/good/correct
            yes please
            yes/ok/sure do/run/start/delete/remove/clear/continue it/that/this
            yes/ok/sure do/run/start/delete/remove/clear/continue
            of course
            да/ага/угу/ок/окей/хорошо/конечно/верно/ладно/давай/давайте
            да конечно/давай/хочу/можно/верно
            да/ок/хорошо запусти/запускай/сделай/делай/удали/удаляй/убери/очисти/продолжай
            да/ок/хорошо запусти/запускай/сделай/делай/удали/удаляй/убери/очисти/продолжай ее/его/это/все
            """
        }
        say(Command.No) {
            """
            no/nope/nah
            no thanks
            no dont
            no dont do/run/start/delete/remove/clear it/that/this
            нет/неа/не
            нет спасибо
            нет не надо/нужно/хочу
            нет не запускай/делай/удаляй/убирай/очищай
            """
        }
        say(Command.Cancel) {
            """
            cancel/back/later/close/exit/quit
            never mind
            nevermind
            not now
            forget it
            отмена/отмени/отменить/назад/потом/позже/закрой/закрыть/выйти/выход
            не надо/нужно/сейчас
            забудь
            """
        }
    }

    /** Good enough for "Rename it?" and too little to delete something or to write to somebody. */
    val mildYes: List<Pattern> = buildList {
        say(Command.Yes) {
            """
            yes/yep/yeah/yup/ok/okay yes/yep/yeah/yup/ok/okay/sure/fine/great/good/right/correct/definitely
            sounds good/great/fine/right
            sure thing
            yea/k/kk/okey/okie
            go ahead
            why not
            absolutely/definitely/certainly/exactly/alright
            yes of course
            да да
            ну да/ок/окей/хорошо/ладно/конечно/давай/давайте/ага
            да ок/окей/хорошо/именно/точно
            точно/именно/безусловно/разумеется/непременно
            почему нет
            норм/лан/окэй/оки
            почему бы нет
            """
        }
    }

    /** A no to whatever was asked. Nobody means one of these as a command of its own then, not even "stop". */
    val refusals: List<Pattern> = buildList {
        say(Command.Cancel) {
            """
            stop/wait/no/nope
            stop stop
            stop it/that/this
            wait/no wait/no
            keep it/this/that/everything
            leave it/this/that
            leave it alone/there
            oh no
            no no
            better not
            rather not
            of course not
            certainly not
            dont
            dont do/run/start/delete/remove/clear/send/write/type it/this/that/anything
            dont do/run/start/delete/remove/clear/send/write/type
            do not
            do not do/run/start/delete/remove/clear/send/write/type it/this/that/anything
            do not do/run/start/delete/remove/clear/send/write/type
            cancel it/this/that/everything
            i changed mind
            i dont want/want to
            i dont want this/that/it
            стоп/стой/стойте/подожди/подождите/погоди/оставь/оставьте/нельзя
            стоп стоп
            стоп/нет/ой/ай стоп/нет/подожди/стой
            оставь/оставьте ее/его/это/все/как/так
            оставь/оставьте как/так есть
            пусть останется
            лучше не надо/нужно
            лучше не
            ой/ни не надо
            конечно/точно нет/не
            ни в коем случае
            не удаляй/удаляйте/убирай/убирайте/запускай/запускайте/делай/делайте/отправляй/отправляйте/пиши/пишите/трогай/трогайте/очищай/выключай/выключайся
            не удаляй/удаляйте/убирай/убирайте/запускай/запускайте/делай/делайте/отправляй/отправляйте/пиши/пишите/трогай/трогайте/очищай ее/его/это/ничего
            не удалять/убирать/запускать/делать/отправлять/писать
            не хочу
            я/уже передумал/передумала
            передумал/передумала
            я уже передумал/передумала
            отмени/отменить ее/его/это/все
            """
        }
        task({ Command.Cancel }) {
            """
            keep/leave *
            dont delete/remove *
            do not delete/remove *
            оставь/оставьте *
            не удаляй/удаляйте/убирай/убирайте/трогай *
            не надо/нужно удалять/убирать *
            """
        }
    }

    private fun MutableList<Pattern>.say(c: Command, lines: () -> String) = lines(lines, known = false) { c }

    private fun MutableList<Pattern>.task(make: (Which) -> Command, known: Boolean = false, lines: () -> String) = lines(lines, known) { make(it.task) }

    private fun MutableList<Pattern>.rename(known: Boolean = false, lines: () -> String) = lines(lines, known) { Command.Rename(it.task, it.free) }

    private fun MutableList<Pattern>.lines(lines: () -> String, known: Boolean, make: (Gaps) -> Command) {
        lines().trimIndent().lines().filter { it.isNotBlank() }.mapTo(this) { Pattern(it, known, make) }
    }
}
