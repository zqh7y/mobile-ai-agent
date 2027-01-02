package com.zqh7y.showonce.chat.parse

import com.zqh7y.showonce.chat.Limit
import com.zqh7y.showonce.chat.Page
import com.zqh7y.showonce.model.Language
import com.zqh7y.showonce.model.Theme

/**
 * What a whole sentence is about, when it fits none of the short [Phrases]: "so why didn't it do the streaks this morning".
 * People say things in any order and with many words around them, so here only the words count and not their place.
 *
 * Still every word has to belong to something. A line with a word in it that nobody expected, above all a "not", isn't understood:
 * asking is better than doing the wrong thing.
 */
internal object Gist {
    /** Words around a wish that change nothing about it. Never one that turns it round, like "not" or "without". */
    val noise: Set<String> = words(
        """
        thing things stuff real really quick quickly fast asap immediately instantly right away straight actually maybe perhaps so well um uh uhm umm
        hmm hm mm er
        like even let lets be hi hello hey yo bro bruh dude man buddy mate sir guys girl darling dear honey fam kindly possible possibly literally
        very much kinda kind basically simply
        oh ah ooh oops ops sorry wow omg lol lmao haha hahaha xd alright cool great nice dear app phone slime robot bot siri google alexa assistant buddy
        stupid damn fucking fuck bloody hell wtf ffs goddamn freaking shit thanks thank there here everyone
        own whole entire exactly finally anyway though tho because then
        please pls guess think mean say see look listen know tell ask hope wonder wondering need want would could we
        привет эй а и but только лишь быстро быстренько быстрее скорее скорей срочно просто вообще короче типа ну блин блять бля черт капец ем эм ээ э
        ммм мм эх ох ах ух ой ай
        бро братан брат друг дружище дружок милый дорогой родной солнышко чувак пацаны ребята господи боже
        будь будьте добр добра добры любезен любезны
        вот тут там здесь уж самое самый самая кстати наконец скажи скажите подскажи подскажите расскажи ответь слушай короче значит
        кажется наверное наверно может возможно пожалуй типо реально прям прямо точно именно собственно
        просьба прошу приложение телефон программа робот слизень дурацкий дурацкое тупой тупая тупое тупо тупица
        спасибо заранее давай давайте хочу хотел хотела хотелось надо нужно бы же ли мне меня мой нам нас мы я
        """,
    )

    /** What is said about the same thing, one line for each way, in any order. `[x/y]` may be there, everything else has to be. */
    val all: List<Bag> = buildList {
        // ---- Showing ------------------------------------------------------------------------------------------------
        say(
            Command.New,
            """
            learn [you/to/how/i/do/something/this/new/task/another/one/can/it/watching/from]
            teach [you/to/how/i/do/something/this/new/task/another/one/can/it/some/more]
            show/showing you/u [to/how/i/do/something/this/what/new/task/can/it/another/one]
            watch/watching/observe/record/recording/remember/copy i/me/this [what/how/do/am/doing/now/can/you/it/going/to/screen]
            add/create/make/start/record/set new/another/more/fresh/one task/one/automation/routine/recording/button/macro/shortcut [some/to/for/you/can/i]
            add/create/make/record task/automation/routine/macro/shortcut [some/to/for/you/can/i/how/do]
            start/begin showing/recording/teaching/record/show [new/task/you]
            new task/automation/routine/macro/shortcut/one [some/to/for/you/can/i/how/do/add/create/make]
            покажу/показать/покажи/показывать/покажем тебе/вам/новое/новую/сейчас/задачу [кое/что/то/нибудь/как/надо/нужно/делать/одну/еще/это/можно/я/хочу/
                вещь/штуку]
            научу/научить/обучу/обучить/научись/учись/обучать/учить [тебя/вас/кое/чему/то/нибудь/новому/делать/как/это/можно/еще/одну/задачу/хочу/сейчас]
            запомни/запоминай/запиши/записывай/смотри/повторяй/наблюдай что/как/за/это [я/делаю/сделаю/делать/надо/нужно/сейчас/мной/буду/нажимаю/внимательно/
                это/запомни/то]
            создать/создай/добавь/добавить/сделать/сделай/сделаем/создадим/добавим/записать/запишем/завести/придумать новую/еще/одну/новое задачу/задание/
                одну/кнопку/команду/автоматизацию [еще/новую/одну/можно/как/хочу/другую]
            новая/новую/новое/еще/другую/другая/одну/создать/создай/добавить/записать задача/задачу/задание/команду/команда [еще/одна/одну/сделаем/сделать/
                нужна/хочу/надо/как/другую/другая/новую]
            """,
        )

        // ---- Lists and questions about a task -----------------------------------------------------------------------
        say(
            Command.Tasks,
            """
            tasks/task/routines/automations/list/commands/saved [what/which/whats/show/see/all/my/me/is/are/do/does/have/you/i/can/where/many/how/there/got/
                of/the/saved/give/open/list/go/did/to/find/now/full]
            what/whats/which/everything saved/stored/recorded/taught/learned/know/remember [i/you/have/is/are/all/show/me/did/do/what/how/to]
            what/which have/got/run/start/there [do/i/you/can/is/are/already/have]
            show/see everything/all [you/have/got/i/me/that/know/there/is]
            задачи/задач/список/задания/команды/сохраненные [какие/что/покажи/показать/все/мои/есть/у/меня/тебя/где/я/вижу/сколько/всех/весь/полный/открой/
                дай/посмотреть/увидеть/найти/сохранено/ты/знаешь/сохранил/сохранила/сохранили]
            что/какие/все сохранено/записано/сохранил/сохранила/запомнил/запомнила/запомнили/записал/записала [у/меня/тебя/есть/тут/ты/вы/я/все/уже/что]
            """,
        )
        task(
            Command::Steps,
            """
            steps/step/inside * [what/show/see/me/the/of/in/for/all/are/is/which/list/how/many/whats/does/have/has/tell/about]
            what does/do/is/will/happens/whats * [do/does/is/if/i/you/run/start/when/that/for/about/press/exactly/doing/what]
            explain/describe * [what/does/do/how/works/to/about]
            шаги/шагов/внутри * [какие/что/покажи/показать/в/у/из/есть/сколько/все/посмотреть/задачи]
            что делает/сделает/делаешь/нажимает/происходит/входит/будет * [когда/в/при/ты/что/если/задача/запустить/запускаешь/запущу/там/это]
            объясни/опиши * [что/делает/как/работает]
            """,
        )
        say(
            Command.Steps(Which.Unsaid),
            """
            what does/do it/this/that do/press/click [exactly/task/what/when/i/run/start]
            what does/do task do
            шаги/шагов [какие/что/покажи/показать/есть/сколько/все/у/этой/задачи/там/тут/это]
            что она/это/он/оно/задача делает/сделает/нажимает [эта/там/тут]
            """,
        )
        // Taking somebody out is done by hand, on the line of the steps.
        task(
            Command::Steps,
            """
            remove/take/delete/kick/drop + from/of * [out/and/dont/send/to]
            убери/удали/убрать/удалить/исключи/выкинь + из/с/от *
            не отправляй/пиши/посылай + в *
            """,
        )

        // ---- Running ------------------------------------------------------------------------------------------------
        task(
            { Command.Run(it) },
            """
            run/start/launch/play/do/execute/perform/begin/open/use/go/make [the/task/go/do/for/me/now/to/and/you/one/this/time/that/called/named/again/once/
                more/it/with/can/lets/in/at] *
            go/time/let to/for/with/do * [it/is/the/now/lets]
            need/want * [to/run/do/start/now/be/done/the/task/right]
            запусти/запустить/сделай/сделать/включи/включить/выполни/выполнить/начни/начать/открой/открыть/давай/поехали/запускай/делай * [задачу/сейчас/
                снова/опять/еще/раз/там/ту/эту/которая/называется/под/названием/с/именем/и/мне/давай/можешь]
            го/пора/хочу/надо/нужно * [запустить/сделать/делать/сейчас/чтобы/сделал/сделала/ты/пора/выполнить/снова]
            """,
        )
        // The task may be called "Write to Mom".
        task(
            { Command.Run(it.asked()) },
            """
            send/write/text/message/msg/tell/ping/dm/notify * [message/text/sms/to/a/the/my/hi/another/usual/one/that/it/messages]
            отправь/отправить/напиши/написать/сообщи/шли/передай/отошли/отписать * [сообщение/смс/сообщения/письмо/привет/обычное/к/для/эсэмэс/от/меня/что/
                нибудь]
            """,
        )
        say(
            Command.Again,
            """
            again/repeat/rerun [do/run/start/it/that/this/one/time/more/again/once/last/same/the/task/repeat/try/lets/can/you/go/thing]
            once/one/same/time more/again [do/run/start/it/that/this/one/time/the/task/repeat/try/lets/can/you/go/thing]
            do/run/start/repeat same/last [one/thing/task/the/as/before/time/again/it]
            еще/снова/опять/заново/повтори/повторить/повторим/повторяй [сначала/раз/один/сделай/запусти/это/то/самое/тоже/последнюю/последнее/задачу/давай/
                можешь/все/попробуй/попробовать/разок]
            то же самое [сделай/запусти/повтори/еще/раз/снова/давай/и/что/было]
            запусти/сделай/повтори последнюю/последнее/прошлую/прошлое/предыдущую [задачу/еще/раз/снова]
            """,
        )

        // ---- Adding somebody ----------------------------------------------------------------------------------------
        task(
            Command::Add,
            """
            add/include/put/extend * [to/in/into/more/another/new/friend/friends/person/people/someone/somebody/step/steps/also/one/something/some/and/too/
                the/a/few]
            add/include/put + to/in/into * [also/too/and/the]
            * also/too + [should/do/send/to/for/must/needs/include/go/and/write/message/text/has/have/the]
            добавь/добавить/добавим/дополни/расширь/включи/вставь/впиши * [в/к/на/еще/друга/друзей/подругу/человека/людей/шаг/шаги/кого/то/что/нибудь/одного/
                одну/пару/нового/новую/хочу]
            добавь/добавить/добавим/впиши/вставь + в/к/на * [еще/тоже/и/также]
            * тоже/также/еще + [должны/должна/пусть/отправляй/отправь/для/и/в/пиши/шли/отправляются/надо/нужно/чтобы/делать]
            """,
        )
        say(
            Command.Add(Which.Unsaid),
            """
            same/also/too/and for/to + [the/but/do/it/send/thing/as/well/also/too/and/this/that/message/a/with]
            add + too/also [and/to/it/this]
            то же самое/самая для/с + [но/и/только/сделай/тоже/а]
            еще/тоже/также/и + отправь/отправляй/напиши/пиши/сделай/пошли [и/еще/тоже/для/к/в/а]
            """,
        )

        // ---- Names --------------------------------------------------------------------------------------------------
        say(
            Command.Rename(Which.Unsaid, null),
            """
            name/title wrong/different/another/other/new/change/better/bad/stupid/ugly/rename/edit/dont [the/is/i/want/a/for/it/to/can/this/of/give/how/do/
                like/task/with/not]
            rename/renaming [how/do/i/can/you/it/this/that/task/want/to/the/a]
            имя/название/назвать/называется/называть другое/другую/новое/поменяй/поменять/изменить/сменить/измени/смени/по/другому/неправильное/неправильно/
                плохое/некрасивое/иначе/не [хочу/это/нравится/мне/у/нее/него/задачи/задачу/ее/его/дать/как/можно/то/так/эту/надо/на]
            переименуй/переименовать/переименуем [как/можно/это/эту/ее/его/задачу/хочу/мне/надо]
            """,
        )
        task(
            { Command.Rename(it, null) },
            """
            rename/renaming * [how/do/i/can/you/task/want/to/the/a]
            name/title * change/different/another/other/new/wrong/better/edit/rename [the/is/i/want/a/for/it/to/can/of/give/how/do/task/with]
            имя/название/назвать/переименуй/переименовать * [другое/новое/поменяй/поменять/изменить/сменить/смени/измени/по/другому/хочу/у/задачи/задачу/дать/
                как/можно/надо]
            """,
        )

        // ---- Deleting -----------------------------------------------------------------------------------------------
        task(
            Command::Delete,
            """
            delete/remove/erase/throw * [away/of/the/task/called/out/forever/for/good/completely/it/from/list/my/i/dontneed/anymore/any/more/longer/can/you/
                how/do/to/one/that/tasks]
            dontneed * [anymore/longer/more/any/it/the/task/i]
            удали/удалить/убери/убрать/сотри/стереть/удаляй/удалим/избавься/избавиться * [задачу/от/насовсем/навсегда/совсем/ее/его/это/эту/из/списка/ненужен/
                больше/уже/она/он/оно/они/которая/называется/как/можно/можешь/задача]
            ненужен * [больше/уже/мне/эта/этот/задача/она/он]
            """,
        )
        say(
            Command.Delete(Which.Unsaid),
            """
            delete/remove/erase it/this/that/task/one [the/whole/away/now/from/how/do/i/can/you/to/want/forever/completely]
            dontneed it/this/that [any/i/task/one/anymore/longer/more]
            удали/удалить/убери/убрать/сотри/стереть/удаляй ее/его/это/эту/задачу/этого/такое [насовсем/совсем/как/можно/всю/целиком/эту/отсюда]
            ненужен [больше/уже/мне/она/он/это/эта/задача]
            """,
        )
        say(
            Command.DeleteEverything,
            """
            delete/remove/erase/clean everything/all/tasks [of/it/them/my/the/data/all/everything/and/start/over/i/want/to/how/can/do/from/scratch]
            удали/удалить/убери/убрать/сотри/стереть/очисти/удаляй все/все/всех [задачи/данные/полностью/совсем/целиком/их/вообще/как/можно/что/есть/отсюда/и/
                начать/сначала]
            """,
        )
        say(
            Command.Undo,
            """
            bring/get/give/put/take/restore/undelete/undo/recover/return it/this/that/back/deleted/delete/task/last [it/this/that/back/no/wait/didnt/mean/to/
                i/the/task/accident/accidentally/by/mistake/can/you/how/do/please/one/thing]
            deleted/removed accident/accidentally/mistake/mistakenly/wrong/mistaken [i/it/this/that/by/my/task/the/one/a/was]
            didnt/dont/not mean/want to delete/remove [i/it/that/this/the]
            undo [it/this/that/no/wait/can/you/the/last/thing/how/do/i/delete]
            верни/вернуть/верните/восстанови/восстановить [обратно/назад/ее/его/это/как/было/я/удалил/удалила/удалили/случайно/задачу/можно/нет/ту/последнее/
                что/стой/подожди/по/ошибке/удаленное/удаленную/все]
            случайно/ошибке/ошибочно/зря удалил/удалила/удалили/удалилось/удалено [я/по/это/ее/его/задачу/она/не/то]
            не хотел/хотела/хотели удалять [я/это/ее/его]
            не надо/нужно было [удалять/это/ее/его/я]
            """,
        )

        // ---- Something went wrong -----------------------------------------------------------------------------------
        task(
            Command::Why,
            """
            why/what * [this/did/didnt/doesnt/does/do/not/you/it/run/ran/start/started/work/worked/stop/stopped/happen/happened/fail/failed/done/finish/
                finished/is/was/wasnt/isnt/go/went/with/to/send/sent/today/yesterday/morning/time/on/at/the/no/get/skip/skipped/missed/hasnt/has/late/cancel/
                in/middle]
            почему/зачем/отчего * [не/ни/сработало/сработала/сработал/сработали/запустилось/запустилась/запустился/запустились/запустил/запустила/сделал/
                сделала/сделано/сделалось/работает/работают/остановилось/остановилась/остановился/остановились/остановил/остановила/прошло/вышло/получилось/
                получилась/пропустил/пропустила/отправил/отправила/отправилось/отправились/сегодня/вчера/утром/вечером/вовремя/ты/было/была/был/были/
                выполнено/выполнилось/выполнилась/выполнились/закончил/до/конца/на/середине/упало/сбой]
            что с/случилось/произошло * [с/не/так/опять/сегодня/случилось/произошло/было]
            """,
        )
        say(
            Command.Why(Which.Unsaid),
            """
            why [did/didnt/doesnt/does/do/not/you/it/that/this/run/ran/start/started/work/worked/stop/stopped/happen/happened/fail/failed/done/finish/
                finished/is/was/wasnt/isnt/go/went/to/send/sent/today/yesterday/time/on/at/the/no/skip/skipped/missed/hasnt/has/late/cancel/in/middle/halfway/
                nothing/anything/there/stopping/task/suddenly/stuck/freeze/froze/hang/here]
            what/whats happened/happening/wrong/going/up [is/the/with/it/you/just/this/that/there/now/to/on/problem/why/did/matter/been]
            what problem/matter/reason [is/the/was/with/it/you/whats/for/that]
            почему/зачем/отчего [не/ни/сработало/сработала/запустилось/запустилась/запустил/запустила/сделал/сделала/сделало/сделалось/работает/работаешь/
                остановилось/остановилась/остановился/остановил/остановила/остановились/остановка/встал/встала/встало/стоит/стоишь/завис/зависла/зависло/
                прошло/вышло/получилось/пропустил/пропустила/отправил/отправила/отправилось/сегодня/вчера/утром/вечером/вовремя/ты/вы/он/она/оно/это/все/было/
                закончил/закончила/до/конца/на/середине/упало/так/ничего/опять/задача/прервалось/прервал/прервала/молчишь/вдруг]
            что случилось/произошло/стряслось/такое/происходит [с/опять/тобой/там/это/было/за/ты/не/так/почему/задачей]
            что не так [с/опять/тобой/там/это/было/пошло]
            в чем дело/проблема/причина [тут/там/у/тебя]
            """,
        )
        task(
            Command::Broken,
            """
            * doesnt/didnt/dont/not/isnt/wont/stopped/wrong/broken/broke/fails/failed/failing/bad/badly/fix/broken/buggy/stuck/messed [work/works/working/
                worked/anymore/any/more/is/are/does/do/did/at/all/properly/correctly/right/up/keeps/always/it/the/go/went/something/with/completely/run/
                running/started/button/my/has/again/all]
            * не работает/работают/сработало/сработала/сработал/сработали/получилось/получилась/пашет/то/так/запускается/запускаются/выполняется [больше/
                вообще/опять/совсем/уже/нормально/правильно/что/с/делает/все/у/снова/как/надо]
            * сломалось/сломалась/сломался/сломались/сломано/сломана/неправильно/плохо/криво/ломается/неверно [опять/работает/работают/делает/все/что/то/у/
                снова/совсем/сделало/сделал/сделала/сделано/почини/стало/стали]
            """,
        )
        say(
            Command.Broken(Which.Unsaid),
            """
            it/its/this/that/thats/you/app didnt/doesnt/dont/not/never/hasnt/isnt/wont work/works/working/worked/do/did/done/finish/right/good/happen/succeed/
                send/sent/press/correctly [did/does/has/was/is/it/what/i/wanted/asked/said/told/to/all/at/properly/anything/the/thing/as/right/again/nothing/
                this/that/all]
            wrong/incorrect/incorrectly/mistake/messed/fail/failed/fails/screwed/broke/broken/bad/badly/useless/sucks/terrible/awful/garbage/trash/crap/hate/
                worst/horrible [it/you/did/do/this/that/pressed/press/clicked/tapped/button/place/thing/one/made/a/the/went/is/was/everything/all/up/opened/
                opens/again/always/keeps/something/step/chat/person/sent/to/i/are/wrote/person/task/page/now/totally/completely/worked/have/has/so]
            no/nope not didnt/doesnt work [it/that]
            nothing happened/happens/works/worked/changed/done [at/all/when/i/it/was/again]
            не сработало/сработала/сработал/сработали/получилось/работает/помогло/справился/справилась/сделал/сделала/сделало/удалось/отправилось/отправил/
                отправила [ничего/это/опять/ты/вы/оно/она/все/у/тебя/снова/вообще/совсем/так/то/и/задача/ни/чего]
            не туда/то/ту/та/так/тот/там/тому/те [нажал/нажала/нажало/нажимает/нажимаешь/нажато/кнопку/кнопка/ты/вы/оно/она/это/все/опять/сделал/сделала/
                сделало/сделано/отправил/отправила/отправило/написал/написала/открыл/открыла/открыло/зашел/зашла/пошло/что/делаешь/делает/человеку/чат/я/
                просил/просила/хотел/хотела/а]
            неправильно/неверно/ошибся/ошиблась/ошиблось/плохо/криво/сломалось/сломался/сломалась/фигня/ерунда/бесполезно/бесполезная/бесполезное/бесполезный/
                ужас/ужасно/отстой/бред/хрень/дерьмо/говно/хуйня/достало/достал/бесит/ненавижу/раздражает [ты/вы/это/все/сделал/сделала/сделало/сделано/опять/
                нажал/нажала/нажало/работает/оно/она/он/кнопку/кнопкой/отправил/отправила/что/то/как/всегда/уже/какая/какой/какое/полная/полный/полное/мусор/
                штука]
            ничего не работает/произошло/происходит/сделал/сделала/сделало/сделано/получилось/вышло/изменилось/делает [ты/опять/вообще/и/оно/это/не]
            """,
        )
        task(
            Command::Did,
            """
            did/was/were/is/has/have/are/didnt/do * [this/last/you/it/already/run/ran/work/worked/done/do/did/start/started/finish/finished/sent/send/today/
                yesterday/morning/now/happen/happened/complete/completed/the/successful/successfully/ok/okay/get/go/went/through/been/executed/this/ready/all/
                to/everyone/everybody/yet/properly/correctly/fine/good/well]
            when * last [did/was/you/the/time/run/ran/it/do/done/have]
            last * [when/was/time/run/did/the/you/do]
            * done/finished/ready/worked/sent [is/it/yet/already/did/ok/all]
            * сделано/сделаны/сделана/сделал/сделала/выполнено/выполнена/выполнены/выполнилось/выполнилась/запускал/запускала/запускалось/запускалась/
                запускался/запускались/отправлено/отправлены/отправил/отправила/готово/готова/готовы/прошло/прошла/прошли/сработало/сработала/сработал/
                сработали/получилось/закончил/закончила/закончены/отработало/отработала/отработали/ушло/ушли [ты/вы/уже/сегодня/вчера/утром/или/нет/все/ли/да/
                нормально/было/были/была/а/всем/хорошо/как]
            когда * последний/последняя/последнее [раз/в/был/была/было/запускал/запускала/запускалось/делал/делала/сделал/ты/запуск]
            """,
        )
        say(
            Command.Did(Which.Unsaid),
            """
            did/have/has/was/is/were/are you/it/that/they/everyone/everybody/message/messages/everything sent/send/work/worked/done/do/did/run/ran/finish/
                finished/ready/go/went/succeed/successful/start/started/ok/get/through/delivered/complete [it/that/this/already/the/message/messages/yet/to/
                them/all/today/everyone/everybody/right/correctly/fine/ok/well/out/through/properly/good/now/be/been/my]
            finished/done/ready/worked/sent/complete/delivered [it/is/already/all/yet/that/all]
            how did it go/work/went
            отправил/отправила/отправили/отправилось/отправлено/отправились/доделал/доделала/доделано/успел/успела/ушло/дошло/дошли/сделал/сделала/сделали/
                сделано/сделалось/получилось/вышло/сработало/готово/запустил/запустила/запускал/запускала/запустилось/выполнил/выполнила/выполнено/закончил/
                закончила/закончилось/написал/написала/прошло/справился/справилась [ты/вы/уже/это/сегодня/или/нет/все/ли/да/нормально/оно/она/ее/его/всем/
                сообщение/сообщения/им/там/ну/а/то/хорошо/как/задачу/задание/что/у/тебя]
            как прошло/вышло/получилось/успехи [все/там/это/ты/ну/сегодня]
            """,
        )
        say(
            Command.Report,
            """
            report/complain/complaint/bug/problem/error/glitch/feedback/support/developer/developers/crash/crashes/crashed/crashing/hangs/frozen/freezes/
                laggy/lagging [i/have/a/the/to/want/there/is/found/with/this/how/do/you/it/keeps/always/can/contact/write/about/some/got/we/of/are/who/made/
                talk/all/time/on/me]
            жалоба/пожаловаться/баг/ошибка/ошибку/ошибки/проблема/проблему/проблемы/глюк/глюки/вылетает/вылетело/зависает/зависло/тормозит/разработчик/
                разработчику/разработчикам/поддержка/поддержку/поддержкой [у/меня/есть/нашел/нашла/в/с/как/сообщить/написать/связаться/о/об/хочу/опять/все/
                время/постоянно/тут/какая/то/куда/написать/можно/приложении/я/это/надо/кому/много/не/решить]
            """,
        )

        // ---- Is it on, is it there ----------------------------------------------------------------------------------
        say(
            Command.IsOn,
            """
            are/is/r you/it/this/everything on/working/running/active/enabled/alive/awake/ready/there/here/off/asleep/sleeping/dead/online/listening [now/
                right/still/even/the/currently/all/up/and/on/or/off/not/service/at/moment]
            you there/on/ready/working/alive/awake/here
            do you work [now/still/at/all/even]
            working/active/enabled/running now/right [it/still/is]
            status [whats/the/is/your/show/me/of]
            ты/вы/это/оно/все/сервис/служба включен/включена/включено/включены/работаешь/работаете/работает/выключен/выключена/выключено/тут/здесь/там/жив/
                жива/живы/готов/готова/готовы/спишь/активен/активна/активно/онлайн [сейчас/вообще/еще/или/нет/уже/ли/а/все/это/не/на/месте]
            включен/включена/включено/работаешь/работает ли/сейчас/вообще/еще [ты/оно/это/все/или/нет]
            статус [какой/твой/покажи/у/тебя]
            """,
        )

        // ---- Switching on and off -----------------------------------------------------------------------------------
        say(
            Command.PauseAll,
            """
            turn/switch/shut/power/go/log yourself/off/down/sleep [off/down/for/a/while/bit/now/to/you/can/i/want/how/do/everything/all/app/whole/completely/
                the/this/today/me]
            stop/pause/disable/freeze/suspend everything/all/yourself/tasks/watching/working/app/whole/running [for/a/while/bit/now/all/the/my/you/can/i/want/
                how/do/to/this/today/and/of/them/it/doing/me/anything]
            take/have break/rest/pause [a/for/while/bit/now/you/can/the/day/today/little/some]
            break/rest/sleep/relax now/while/bit [a/for/you/can/go/to]
            dont/do do/press/touch anything/nothing [now/not/more/any/for/a/while/today/at/all]
            выключись/отключись/выключайся/отключайся/спать/отдохни/отдыхай/засни/усни/приостановись/выключиться [на/время/пока/совсем/все/полностью/сейчас/
                немного/часок/час/минуту/иди/можешь/ты/сегодня/насовсем/как/иди/до/вечера/завтра]
            отключи/выключи/останови/приостанови/выключить/отключить/остановить все/себя/тебя/все/задачи/приложение [задачи/на/время/пока/совсем/полностью/
                сейчас/как/немного/все/можно/сегодня/отсюда]
            сделай/возьми/поставь паузу/перерыв [на/все/время/пока/небольшой/минуту/час]
            ничего не делай/нажимай/запускай/трогай [пока/сейчас/больше/сегодня/вообще]
            не работай [пока/сейчас/больше/сегодня]
            """,
        )
        say(
            Command.TurnOn,
            """
            turn/switch/come/power/wake on/back/up [back/on/again/yourself/up/you/can/now/to/life/work/i/want/how/do/the/app/everything/please/it]
            start/get/go/back working/work/back again/to/now/on/back [work/to/working/you/can/it/up]
            unpause/enable [everything/all/yourself/working/you/work/now/it/please/back/again/tasks]
            включись/включайся/просыпайся/проснись/включиться/оживи/работай/заработай [обратно/снова/опять/назад/уже/можешь/давай/ты/сейчас/как/и/дальше]
            включи/включить себя/тебя/обратно/снова/приложение/все/назад [снова/обратно/назад/как/опять/все/можно/мне]
            """,
        )

        say(
            Command.GoOn,
            """
            continue/resume/proceed [from/where/you/it/stopped/left/off/the/rest/with/can/there/now/please/task/to/i/want]
            finish/do rest/remaining [the/of/it/them]
            продолжай/продолжи/продолжить/продолжим/доделай/закончи [дальше/с/того/же/места/где/остановился/остановилась/остановились/это/его/ее/задачу/можно/
                давай/остальное/то/что/начал/начала]
            """,
        )

        // ---- Time ---------------------------------------------------------------------------------------------------
        task(
            Command::RemoveTime,
            """
            stop/dont/not/no/never * automatic/automatically/itself/every/daily/anymore/schedule/scheduled/own/longer/alone/regularly [do/doing/run/running/
                start/starting/launching/by/on/its/any/more/it/day/each/please/the/want/i/to/time/you/should/be/a/evening/night]
            stop/dont/not/no/never * any more [do/doing/run/running/start/starting/it/day/each/every/the/want/i/to/time/you/should]
            remove/delete/cancel/clear/turn/switch/stop/disable/kill/drop/reset * time/timer/schedule/timing/alarm/reminder/plan/repeat/repeating/
                autostart [off/of/for/from/the/on/its/my/please/daily]
            не/хватит/перестань/прекрати/больше * каждый/автоматически/сам/сама/само/сами/регулярно/ежедневно/расписанию/больше/постоянно [запускай/запускать/
                делай/делать/запускайся/запускаться/включай/включать/больше/надо/нужно/день/по/ее/его/не/хочу/чтобы/запускалось/запускалась/запускались/
                запускался/все/это/вечер/раз/уже/выполняй/выполнять/чтоб/ты]
            хватит/перестань/прекрати * запускать/делать/выполнять/запускай/делай [каждый/день/больше/уже/все/время/постоянно/там]
            убери/удали/отмени/сними/выключи/отключи/сбрось/убрать/отменить/удалить/отключить/снять * время/таймер/расписание/расписания/автозапуск/
                напоминание/повтор/план [с/у/для/на/от/по/из/его/ее/задачи/задаче/снять]
            """,
        )
        say(
            Command.RemoveTime(Which.Unsaid),
            """
            stop/never/no automatic/automatically/itself/every/daily/schedule/scheduled/own/alone/day [do/doing/run/running/start/starting/launching/by/on/
                its/any/more/it/this/that/day/each/please/the/want/i/to/time/you/should/be/a/anymore/longer]
            dont/not automatic/automatically/itself/daily/schedule/scheduled/own/alone [do/doing/run/running/start/starting/launching/by/on/its/any/more/it/
                this/that/day/each/please/the/want/i/to/time/you/should/be/a/anymore/longer]
            dont/not do/run/start/want/need/more/longer/anymore every/day [do/doing/run/running/start/starting/launching/by/on/its/any/more/it/this/that/day/
                each/please/the/want/i/to/time/you/should/be/a/anymore/longer]
            remove/delete/cancel/clear/turn/switch/stop/disable/kill/drop/reset time/timer/schedule/timing/reminder/plan/autostart [off/of/for/from/the/on/
                its/my/please/daily/it/this/that]
            хватит/перестань/прекрати каждый/автоматически/сам/сама/само/регулярно/ежедневно/расписанию [запускай/запускать/делай/делать/запускайся/
                запускаться/больше/надо/нужно/день/по/ее/его/не/хочу/чтобы/запускалось/запускалась/все/это/вечер/раз/уже/выполняй/выполнять/это]
            не автоматически/сам/сама/само/регулярно/ежедневно/расписанию [запускай/запускать/делай/делать/запускайся/запускаться/больше/надо/нужно/день/по/
                ее/его/не/хочу/чтобы/запускалось/запускалась/все/это/вечер/раз/уже/выполняй/выполнять/это]
            не надо/нужно/хочу/больше/запускай/запускать/делай/делать/запускайся/запускаться каждый [запускай/запускать/делай/делать/запускайся/запускаться/
                больше/надо/нужно/день/по/ее/его/не/хочу/чтобы/запускалось/запускалась/все/это/вечер/раз/уже/выполняй/выполнять/это]
            убери/удали/отмени/сними/выключи/отключи/сбрось/убрать/отменить/удалить/отключить/снять время/таймер/расписание/автозапуск/напоминание/повтор [с/
                у/для/на/от/по/его/ее/этой/этого/задачи/нее/него/это/все/можно/как]
            """,
        )
        task(
            { Command.Cant(it, Limit.ONE_DAY) },
            """
            dont/not/no/skip/without/except * today/tomorrow/tonight/once [for/only/just/it/this/one/time/on/the/please/leave/out/i/to/you/day/should]
            skip * [next/one/time/the/for/once/just/only/this/run]
            не/пропусти/пропустить/без/отмени/отменить * сегодня/завтра/послезавтра/разок [на/один/раз/только/и/в/этот/пропусти/день/чтобы/а]
            пропусти/пропустить * [один/раз/день/следующий/запуск/разок/на/можно]
            """,
        )
        say(
            Command.Cant(Which.Unsaid, Limit.ONE_DAY),
            """
            dont/not/no/skip/except today/tomorrow/tonight [do/run/start/for/only/just/it/this/one/time/on/the/please/need/i/to/want/you/day/should]
            skip it/this/day/one/once/time [for/one/day/once/just/time/next/the/run/can/you]
            не/пропусти/пропустить/отмени/отменить сегодня/завтра/послезавтра [запускай/делай/надо/нужно/на/один/раз/только/и/запускать/делать/хочу/включай/в/
                этот/это/ее/его/день/выполняй/а]
            пропусти/пропустить один/раз/день/разок [раз/день/один/можно/это/как/запуск]
            """,
        )
        task(
            { Command.Cant(it, Limit.SEVERAL_A_DAY) },
            """
            * twice/thrice/hourly [a/day/every/daily/per/run/do/at/and/in/the/once]
            * times/once day/hour/daily/hourly/minutes/minute/hours [a/per/every/two/three/four/five/2/3/4/5/6/10/run/do/several/many/few/the]
            * every/each hour/minute/minutes/hours [run/do/two/three/half/2/3/4/5/6/10/15/20/30/start/the]
            * раза/раз/дважды/трижды день/сутки/час/часа/часов [в/по/два/три/четыре/пять/2/3/4/5/несколько/много/каждый/каждые/запускай/делай/каждую/минут]
            * каждый/каждые/каждую час/часа/часов/минут/минуту/полчаса/минуты [запускай/делай/2/3/4/5/10/15/20/30/два/три/четыре/пять/десять/раз/по/в]
            """,
        )
        task(
            Command::AskWhen,
            """
            when/schedule/timer/time/automatically/reminder/regularly * [will/does/do/is/are/going/gonna/should/set/change/edit/move/put/to/a/for/the/of/on/
                can/you/do/i/how/want/make/it/run/start/new/another/other/different/is/at/by/itself/remind/me/later/earlier/please/every]
            time/hour/clock * [what/is/set/for/at/which/does/will/run/to/the/scheduled/start/planned/of]
            remind * [me/to/about/do/of/the]
            later/earlier * [do/run/make/it/a/bit/little/hour/one/minutes/start/much]
            когда/время/расписание/таймер/автоматически/часу/напоминай/напомни/напоминание * [во/сколько/поставь/поставить/поменяй/поменять/измени/изменить/
                запускается/запускаются/запустится/запустятся/запускать/запускай/включится/включается/будет/будут/начнется/на/у/для/по/в/задай/задать/другое/
                новое/как/ты/запустишь/сделаешь/делаешь/должен/должна/должно/должны/про/о/об/сделать/хочу/чтобы/сам/сама/следующий/раз/смени/перенеси/стоит/
                стоят/назначено/задано/там/какое/ставь/планируется/план]
            позже/раньше/попозже/пораньше * [сделай/запусти/запускай/делай/на/час/чуть/немного/давай/минут/полчаса/поставь/перенеси/сдвинь]
            """,
        )
        say(
            Command.AskWhen(Which.Unsaid),
            """
            itself/automatically/own run/work/start/do/go/runs/works/starts [by/it/this/that/to/i/want/can/you/how/on/its/task/do/make/it/the/should]
            само/сама/сам/автоматически работало/работала/работал/запускалось/запускалась/запускался/делалось/включалось [чтобы/чтоб/оно/она/он/это/как/
                хочу/сделать/можно/задача/все]
            when will/do/does/is/should/are/would [you/it/this/that/do/run/start/be/the/task/next/to/happen/work/going/time/planned/scheduled/again]
            what time/hour run/start/happen/go/begin/planned/scheduled [will/do/does/is/should/are/you/it/this/that/be/the/task/next/to/going/at]
            когда/часу/времени запустишь/сделаешь/запустится/будет/будешь/начнешь/начнется/запускать/запускаешь/запускается/включишь/включится/следующий/
                сработает/стоит [во/сколько/в/ко/ты/это/ее/его/оно/она/он/задачу/задача/раз/запуск/делать/это/опять/там]
            schedule/timer/time/automatically/reminder/remind change/different/another/other/new/set/wrong/edit/make/run/start/add/pick/choose/me/put [to/a/
                for/the/of/on/can/you/do/i/how/want/it/this/that/is/at/by/itself/later/earlier/please/and/need/not]
            hour/hours/minute/minutes/bit/little later/earlier [one/an/a/half/two/it/make/do/run/start/move/much/30/15/10/20/2/few]
            later/earlier make/do/run/move/start [it/this/that/a/bit/little]
            время/расписание/таймер/напоминание другое/новое/поменяй/поменять/измени/изменить/смени/сменить/поставь/поставить/неправильное/задай/задать/
                перенеси/сдвинь/добавь/добавить [хочу/у/для/на/это/как/можно/надо/ей/ему/задаче/задачи/поставить/поменять/выбрать/не/то]
            автоматически/сам/сама/само запускать/запускай/запускалось/запускалась/делать/делай/делал/делала/запускаться/работало [хочу/чтобы/это/ее/его/
                можно/как/ты/сделать/оно/она]
            час/полчаса/часа/минут/чуть/немного позже/раньше/попозже/пораньше [на/давай/сделай/запусти/поставь/перенеси/сдвинь/2/два/три/10/15/20/30/это/ее/его]
            """,
        )
        say(
            Command.Planned(null),
            """
            planned/scheduled/schedule/timetable/calendar/upcoming/timers/coming [what/whats/is/are/show/see/me/all/the/my/do/you/have/up/anything/which/
                tasks/next/there/list/of/for/when/run/will]
            what/which/when next/run [is/are/will/you/do/does/to/going/up/the/task/one/whats/tasks/they/comes]
            запланировано/назначено/расписание/план/планы/расписании/расписанию/таймеры [что/покажи/показать/какие/какой/у/тебя/меня/нас/есть/на/в/по/все/мое/
                твои/твой/сейчас/там/задачи/какое/посмотреть/будет/вообще/и/когда]
            """,
        )
        for ((day, english, russian) in listOf(Triple(0, "today/tonight", "сегодня"), Triple(1, "tomorrow", "завтра"))) {
            say(
                Command.Planned(day),
                """
                $english what/whats/any/plans/planned/scheduled/plan/schedule/anything/which/upcoming [what/whats/is/are/you/will/do/doing/going/to/for/the/
                    any/plans/planned/scheduled/plan/have/we/i/tasks/run/there/on/happening/happens/does/up/show/me/still/left/anything/at/be/in/gonna]
                $russian что/чего/какие/планы/план/запланировано/назначено/расписание/расписанию/планах [что/на/у/нас/тебя/меня/ты/вы/будешь/будете/будет/
                    делать/сделаешь/запустишь/запустится/запускаешь/запускается/есть/по/в/планы/план/задачи/там/покажи/осталось/еще/какие/запланировано/
                    назначено/запускать/с/работает]
                """,
            )
        }

        // ---- Help, privacy, money -----------------------------------------------------------------------------------
        say(
            Command.Help,
            """
            help [me/can/you/i/need/with/this/some/please/dont/understand/anything/how/it/out]
            understand/get/confused/lost/confusing/clueless dont/not/i/im/am/cant/so/how/do/very/this [it/this/at/all/anything/what/to/how/do/a/works/work/
                word/i/you/nothing/the/is/are/going/on/thing/supposed/can/am]
            what/how/whats app/this/you/it/thing/that [do/does/did/is/are/can/for/even/use/to/i/about/work/works/the/supposed/purpose/point/of/function/
                functions/doing/using/here/with/explain]
            show/tell how [me/to/it/this/does/work/works/the/app/you/do]
            how use/start/begin/works/work [do/does/i/to/it/this/the/app/you/can/with/thing/one/explain]
            what now/do/next/say/write/type/press [i/should/do/to/can/am/supposed/now/next/here/with/it/must/have/could/you/the]
            explain/instructions/tutorial/manual/guide/example/examples/tips [how/to/me/it/this/works/work/use/the/app/show/is/are/there/what/does/do/a/you/
                can/give/some/for/everything]
            помоги/помогите/помощь/помощи [мне/с/этим/разобраться/нужна/как/это/работает/пользоваться/не/понимаю/ничего/я/что/делать/в/чем]
            не понимаю/понял/поняла/понятно/могу/разобрался/разобралась/знаю/разберусь [ничего/я/как/это/работает/что/делать/тут/пользоваться/ни/чего/здесь/с/
                этим/понять/разобраться/зачем/оно/куда/нажимать/писать/где/а/все]
            как научить/показать/обучить/учить/добавить/создать/записать [тебя/вас/чему/то/нибудь/это/новую/задачу/можно/мне/новое/что/вообще]
            как работает/работаешь/работать/пользоваться/использовать/начать/устроено/включается [это/все/ты/с/тобой/этим/приложением/тут/объясни/оно/им/мне/
                начинать/вы/вас/то/в/нем]
            объясни/объясните/инструкция/инструкцию/обучение/пример/примеры/подсказка/подсказки/справка [как/это/работает/что/делать/мне/пользоваться/есть/
                где/покажи/дай/все/ты/тут/какая/нибудь/нужна/зачем/делает/для/чего]
            что/чем/для/зачем умеешь/умеете/можешь/можете/умеет/полезно/полезен/нужно/нужен/нужна/может/делаешь/делает [ты/вы/это/оно/делать/еще/все/чего/
                приложение/сделать/помочь/мне/вообще/тут/что/за]
            что делать/писать/написать/нажимать/нажать/дальше/можно/говорить/сказать [мне/дальше/теперь/тут/здесь/надо/нужно/можно/с/этим/я/должен/должна/
                тебе/вам/потом/а/сюда/куда]
            """,
        )
        say(
            Command.Privacy,
            """
            safe/safety/secure/security/private/privacy/trust/dangerous/spy/spying/spyware/virus/hacked/hack/scam/steal/stealing/stalking/malware [is/it/this/
                app/are/you/on/me/my/can/i/do/does/the/data/to/use/a/how/phone/with/will/your/not/everything/information/passwords/that]
            you/app/it/who/anyone/anybody/somebody see/read/watch/store/save/send/share/sell/collect/know/keep/look/record/upload/access/seeing/reading/
                sending/collecting/looking/listening/recording my/password/passwords/data/messages/chats/photos/screen/everything/information/bank/info/
                contacts/all/private/location/card/conversations/pictures [do/does/can/the/to/are/is/at/you/with/someone/somewhere/anyone/where/any/what/when/
                i/type/anybody/others/internet/for/if/other/people/about/all/in/card/time/my/server/servers]
            where data/messages/information/info [is/does/do/my/go/goes/are/stored/saved/the/sent/kept/you/to/send/put/it]
            internet/online/server/cloud [do/you/need/use/does/it/work/without/have/is/this/access/to/the/a/connection/require/data/send/uses/any]
            безопасно/безопасность/безопасное/безопасна/опасно/опасное/приватность/приватно/конфиденциально/доверять/вирус/вирусы/шпион/шпионишь/шпионит/
                следишь/следит/следите/взломать/мошенники/украдешь/крадешь/воруешь/украдет [ты/вы/это/за/мной/мое/мои/ли/приложение/а/тебе/вам/можно/как/
                насколько/не/пароли/данные/или/все/пользоваться/у/моими/нами/деньги/тут/для/меня/оно]
            видишь/видите/видит/читаешь/читаете/читает/знаешь/сохраняешь/сохраняете/хранишь/храните/отправляешь/отправляете/передаешь/передаете/собираешь/
                собираете/продаешь/смотришь/слушаешь/записываешь мои/мою/мой/пароли/пароль/данные/сообщения/переписку/переписки/фото/экран/все/карту/банк/
                контакты/информацию/личное [ты/вы/оно/приложение/а/кому/куда/то/и/что/мои/мою/все/или/не/нибудь/они/в/интернет/на/сервер/банковские/чужие/
                когда/я/у/меня/при/этом/личные/про]
            куда/кто/кому/где данные/сообщения/пароли/информация/информацию/переписку [отправляются/уходят/идут/видит/хранятся/отправляешь/мои/попадают/
                сохраняются/передаются/читает/передаешь/все/они/лежат/мои/может/увидеть/вся/передает]
            интернет/интернета/интернете/сервер/серверу/облако [нужен/без/работает/работаешь/ты/вы/есть/у/тебя/доступ/к/в/ли/оно/приложение/выходишь/данные/
                это/на/для/и/отправляешь/подключен/требуется/надо]
            """,
        )
        say(
            Command.AreYouAi,
            """
            you/this/it ai/human/person/robot/bot/chatgpt/gpt/intelligence/machine/program/real/alive/neural/someone [are/is/a/an/the/real/or/
                artificial/just/actually/talking/to/am/i/network/some/kind/of/with/being/living/chat/not]
            talking/talk/speak real/human/person/robot/bot/ai/someone [am/i/to/a/with/or/is/this/can/you]
            who/what you/made/created/name [are/is/your/the/this/by/whats/called/do/call/i/you/should]
            ты/вы/это/там/он нейросеть/нейронка/робот/бот/человек/ии/чатгпт/гпт/чат/интеллект/живой/живая/живые/машина/программа/алиса/сири/джемини/настоящий/
                настоящая [или/не/а/это/кто/с/просто/живой/искусственный/чат/гпт/я/разговариваю/какой/какая/что/за]
            кто ты/вы/тебя/это/вас [такой/такая/такое/такие/создал/сделал/придумал/вообще/а/написал/пишет/со/мной/говорит/отвечает]
            как зовут/звать/имя/называешься [тебя/вас/твое/а/это/ты/приложение]
            """,
        )
        say(
            Command.Plans,
            """
            cost/costs/price/prices/pricing/money/free/paid/pay/payment/charge/expensive/cheap/dollars/euros/bucks [how/much/does/it/is/this/the/do/i/have/to/
                what/you/for/app/will/me/any/a/are/cost/of/there/or/not/per/month/use/completely/need/all/using/version/forever/your/and]
            subscription/subscribe/unsubscribe/premium/plus/refund/upgrade/purchase/plan/unlimited [cancel/stop/end/how/do/can/i/to/my/the/want/get/a/need/
                manage/is/there/what/whats/does/about/buy/have/in/give/me/you/more/for/forever/of/restore/please/and/money/tokens]
            buy/purchase/get/order tokens/more/plus/premium/forever [to/i/want/can/how/do/the/more/a/where/need/some/extra/additional/you]
            стоит/стоимость/цена/цены/платно/платное/платная/бесплатно/бесплатное/бесплатная/платить/денег/деньги/рублей/оплата/оплатить/дорого [сколько/это/
                приложение/какая/а/ли/все/надо/за/или/у/вас/что/то/не/как/оно/нужно/в/месяц/полностью/совсем/ты/тут/нет/там/просто/мне/пользоваться/вообще/
                чего/платить]
            подписка/подписку/подписки/тариф/тарифы/премиум/плюс/безлимит/покупку/покупка/возврат [отменить/отмени/как/отключить/хочу/мне/не/нужна/какие/есть/
                у/вас/сколько/стоит/за/купить/оформить/можно/что/такое/дает/это/верните/деньги/вернуть/а/где/на/про/покажи/там/нужно/платная/бесплатная/
                удалить]
            купить/докупить токены/токенов/еще/больше [можно/как/хочу/где/я/еще/больше/ли/мне/дополнительные/надо]
            """,
        )
        say(
            Command.TokensLeft,
            """
            tokens/token [out/of/im/ran/run/need/how/many/much/do/i/have/left/when/get/new/will/are/is/what/whats/the/my/more/there/a/you/still/remaining/
                show/refill/back/reset/come/for/does/it/they/be/full/next/any/gone/out/no/of/ran/again/remain/cost/step/one]
            токены/токенов/токена/токен [сколько/у/меня/осталось/есть/когда/будут/новые/еще/появятся/что/такое/это/какие/мои/покажи/закончились/кончились/нет/
                обновятся/восстановятся/для/чего/зачем/стоит/один/шаг/остаток/вернутся/дадут/и/а/опять/больше/придут/полный]
            """,
        )

        // ---- Settings and files -------------------------------------------------------------------------------------
        say(
            Command.Open(Page.SETTINGS),
            """
            settings/options/preferences [open/show/go/to/where/are/the/is/how/do/i/can/find/change/see/get/want/me/your/app]
            language/languages [change/how/do/i/can/the/to/other/another/different/which/what/you/speak/know/are/there/support/switch/set/your/a/want]
            настройки/настройках/настройкам/параметры [открой/где/как/найти/покажи/зайти/в/перейти/хочу/к/изменить/поменять/можно/открыть/мои/твои/есть/тут]
            язык/языки/языка/языках [поменять/сменить/как/другой/на/изменить/какие/ты/знаешь/говоришь/есть/поменяй/смени/можно/хочу/приложения/каких/вы/
                понимаешь/поддерживаешь/выбрать]
            """,
        )
        say(
            Command.SetLanguage(Language.ENGLISH),
            """
            english/английский/английском/английскому [language/speak/talk/to/in/switch/change/can/you/the/set/i/want/only/make/it/use/write/переключи/
                переключись/говори/поменяй/смени/на/язык/можно/хочу/перейди/сделай/давай/по/поставь/включи/пиши/отвечай/все/интерфейс]
            по английски [говори/можешь/давай/пиши/отвечай/говорить/хочу/можно/сделай/все/разговаривай]
            """,
        )
        say(
            Command.SetLanguage(Language.RUSSIAN),
            """
            russian/русский/русском/русскому [language/speak/talk/to/in/switch/change/can/you/the/set/i/want/only/make/it/use/write/переключи/переключись/
                говори/поменяй/смени/на/язык/можно/хочу/перейди/сделай/давай/по/поставь/включи/пиши/отвечай/все/интерфейс]
            по русски [говори/можешь/давай/пиши/отвечай/говорить/хочу/можно/сделай/все/разговаривай]
            """,
        )
        say(
            Command.SetTheme(Theme.DARK),
            """
            dark/black/night theme/mode/make/background/screen/colors/colours/design [it/the/a/to/turn/on/switch/want/can/you/i/set/use/make/is/there/darker/
                how/do/change/get]
            bright/light/white too/hurts/eyes [it/is/the/my/screen/its/much/way]
            темную/темная/темный/темной/черный/черную/ночной/ночную/темнее тему/тема/режим/фон/сделай/экран/оформление/темы [включи/поставь/сделай/можно/есть/
                на/хочу/как/включить/поставить/переключи/все/поменяй/а/ночную/темный/переключись/нужна]
            """,
        )
        say(
            Command.SetTheme(Theme.LIGHT),
            """
            light/white/bright/day theme/mode/make/background/colors/colours/design [it/the/a/to/turn/on/switch/want/can/you/i/set/use/make/is/there/back/how/
                do/change/get]
            dark too [it/is/the/screen/its/much/way]
            светлую/светлая/светлый/светлой/белый/белую/дневной/дневную/светлее тему/тема/режим/фон/сделай/экран/оформление/темы [включи/поставь/сделай/можно/
                есть/на/хочу/как/включить/поставить/переключи/все/поменяй/а/верни/обратно/переключись/нужна]
            """,
        )
        say(
            Command.Open(Page.SAVE),
            """
            save/export/backup/move/transfer/copy tasks/file/phone/everything/all/them [to/a/my/the/new/other/another/how/do/can/i/you/all/in/into/from/got/
                have/of/make/old/one/want/device/and/it/back/up]
            сохрани/сохранить/экспорт/экспортировать/перенести/переместить/скопировать/перекинуть/выгрузить/бэкап/сохраним задачи/файл/файле/телефон/все/
                задач/их [как/мои/в/на/новый/другой/все/у/меня/можно/с/и/из/старого/старый/купил/купила/хочу/теперь/есть/а/копию/в/новом]
            """,
        )
        say(
            Command.Open(Page.LOAD),
            """
            load/import/restore tasks/file/everything/all/saved/backup/them [from/a/my/the/old/other/phone/how/do/can/i/you/all/back/want/into/have/to/where]
            загрузи/загрузить/импорт/импортировать/восстановить/восстанови/открыть задачи/файл/файла/все/копии/задач/бэкап/бэкапа/сохраненные [как/мои/из/с/
                старого/телефона/можно/хочу/у/меня/есть/резервной/обратно/где/сохраненного]
            """,
        )
        say(
            Command.ClearChat,
            """
            clear/clean/delete/erase/empty/remove chat/messages/history/conversation/message/chats [the/this/all/my/our/whole/how/do/i/can/you/old/up/want/to/
                out]
            очисти/очистить/почисти/почистить/удали/удалить/сотри/стереть чат/сообщения/историю/переписку/чата/диалог [весь/этот/все/наш/нашу/всю/как/можно/
                старые/эту/хочу/наши/тут]
            """,
        )

        // ---- Small talk ---------------------------------------------------------------------------------------------
        say(
            Command.Greeting,
            """
            hi/hello/hey/thanks/thank/bye/goodbye/greetings/welcome [morning/evening/night/there/again/you/good/very/much/so/for/the/help/your/all/everything/
                best/youre/are/is/a/lot/my/friend/how/doing/it/that/u/sleep/well/to/day/have/nice/awesome/amazing/helpful/love/this/perfect/great/job/well/
                done/see/later]
            good/nice morning/evening/night/day/afternoon [to/you/and/a/have/all/everyone/very/sleep/well]
            how are/is/was you/things/everything/it/day/life [doing/going/feeling/today/your]
            how doing/going [you/is/it/things/are]
            good/great/nice/awesome/perfect/amazing/best/excellent/cool/wonderful/helpful/smart/clever job/work/app/you/it/this/one/thing [is/are/i/the/a/
                very/so/that/well/its/really/youre/best/and/works/useful/done/super]
            love app/it/this/that [i/this/the/so/much/really/very/just/absolutely]
            well done
            great/nice/awesome/perfect/amazing/excellent/cool/wonderful/brilliant/wow/lovely/neat [so/very/really/thats/is/it]
            привет/спасибо/пока/здравствуй/здравствуйте/приветик [большое/огромное/тебе/вам/за/помощь/все/еще/раз/как/дела/ты/молодец/лучший/лучшая/супер/
                друг/снова/опять/это/очень/помог/помогла/помогло/выручил/выручила/умница/что/а/и/от/души/за/работу/хорошего/дня/вечера/класс]
            как ты/жизнь/поживаешь/настроение [у/тебя/твои/вас/а/сегодня/там/как/поживаете]
            молодец/умница/супер/класс/круто/отлично/прекрасно/здорово/замечательно/шикарно/огонь/красавчик/классное/крутое/классно/удобно/лучший [ты/это/все/
                вы/так/держать/просто/получилось/сработало/вышло/очень/какая/какой/вообще/штука/работает/у/тебя]
            доброе/добрый/доброго/хорошего/удачного утро/день/вечер/дня/вечера/утра/ночи [всем/и/тебе/вам/еще]
            """,
        )
        say(
            Command.Cancel,
            """
            forget/nevermind/cancel/ignore/drop/abort/mind it/that/this/about/never/everything/all/what/said [i/it/that/this/about/just/all/never/mind/no/the/
                last/leave]
            doesnt/dont/not matter/worry/bother/care/important [it/that/i/about/not/does]
            stop/wait/hold/halt [it/this/that/on/stop/wait/up/a/second/sec/minute/moment/one/no/hang/now/don't/there]
            forget leave [it/that]
            забудь/забей/неважно/проехали/отбой/ладно/отмена/отставить [это/про/об/этом/не/надо/нужно/уже/все/пусть/ничего/так/оставь/как/есть/и/я/передумал/
                передумала]
            не важно/надо/нужно/стоит/суть [уже/это/ничего/так/больше/и/ладно/пока/все/я/передумал/передумала/мне]
            стой/стоп/хватит/постой/подожди/погоди/остановись/прекрати/достаточно/стоять/перестань [это/все/уже/минуту/секунду/стоп/стой/хватит/немедленно/
                сейчас/делать/пока/я/не/то/так/нет/там/сек]
            передумал/передумала/передумали [я/уже/не/надо/нужно/и/отмени]
            """,
        )
        task(
            { Command.No },
            """
            keep/leave * [as/it/is/the/task/please/alone/there/dont/delete]
            оставь * [как/есть/задачу/в/покое/не/удаляй]
            """,
        )
        // Nobody has to be careful with these: they only say no.
        say(
            Command.No,
            """
            no/nope/nah/never thanks/thank/not/dont/please/want/never/need/chance [you/i/it/that/to/this/at/all/do/no/them/the/not/really/im/good/now/today]
            dont/not want/need/like/delete/remove/do/run/start/send [i/it/that/this/to/anything/you/them/the/now/no/please/and/not/do/keep]
            нет/неа/не надо/нужно/хочу/стоит/буду/спасибо/удаляй/удалять/запускай/запускать/делай/делать/отправляй/отправлять/вздумай [это/ничего/я/мне/пока/
                сейчас/ее/его/их/не/удалять/запускать/делать/отправлять/уже/так/ни/точно/никогда/ладно/лучше/никому/там/в/коем/случае]
            """,
        )
    }

    /** Every word that means something here. */
    val words: Set<String> by lazy { all.flatMapTo(HashSet()) { it.words } + noise }

    private fun words(text: String): Set<String> = text.split(Regex("\\s+")).filterTo(HashSet()) { it.isNotEmpty() }

    private fun MutableList<Bag>.say(c: Command, lines: String) = bags(lines) { c }

    private fun MutableList<Bag>.task(make: (Which) -> Command, lines: String) = bags(lines, make)

    private fun MutableList<Bag>.bags(lines: String, make: (Which) -> Command) {
        // A long line goes on further in.
        lines.trimIndent().replace(Regex("/\\n +"), "/").lines().filter { it.isNotBlank() }.mapTo(this) { Bag(it.trim(), make) }
    }
}
