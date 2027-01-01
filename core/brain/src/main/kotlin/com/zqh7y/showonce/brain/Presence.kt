package com.zqh7y.showonce.brain

import java.time.DayOfWeek
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

/**
 * The line right below the name of a friend. Almost every chat says there when he was last seen, in words of its own: "here an hour ago", "vor einer
 * Stunde hier". That is true today and wrong tomorrow, and says nothing about who it is. "New owner" is as short and stands in the same place. So the
 * length of a line tells nothing. It is quiet when every single word of it is about time or about being there, and whatever else is new is a question.
 */
internal object Presence {
    /** Nothing but when he was there, or one of the few things that phones say by themselves about how somebody is. */
    fun isQuiet(said: String): Boolean {
        if (warns(said)) return false
        val line = said.replace(orHer, "")
        // "on-line"
        val clean = Clean.text(line).replace("-", "").let { if (States.isState(it)) return true else Clean.text(line) }
        val words = Clean.words(clean)
        if (words.isEmpty()) return true
        if (States.isState(line) || begins.lengthAt(words, 0) > 0 && clock.containsMatchIn(clean) || isPreset(clean) || isTyping(clean, words)) return true
        if (isSong.containsMatchIn(said) || isPower.matches(clean) || silence.matches(clean) && Clean.words(silence.cut(clean)).size <= 2) return true
        return line.count(Char::isDigit) < PHONE && words.all(::isAboutTime) && words.any { w -> w.any(Char::isDigit) || w in time || w !in glue }
    }

    /** "Account hacked", "belongs to somebody else". In one piece with the name the small letters of such a line look like "at the sea". */
    fun warns(line: String): Boolean = Clean.text(line).let { t -> alarms.matches(t) || closeWritten.any { it.isAlarm && it.word in t } }

    /** "this is mark now", "mark's new phone", "wrong number, sorry": whose chat this is. More than a mood like "at the sea". */
    fun tellsWho(line: String): Boolean = who.matches(Clean.text(line)) || line.any { it in ",'’:;" } || Clean.words(line).size > MOOD

    private fun isTyping(clean: String, words: List<String>): Boolean = ChatLines.isTyping(clean) && words.size <= FEW

    private fun isPreset(clean: String): Boolean = Clean.words(clean).joinToString(" ") in presets

    private fun isAboutTime(word: String): Boolean {
        if (word.none(Char::isLetter)) return true
        // "5min", "08h31"
        if (word.any(Char::isDigit)) return word.split(digits).filter { w -> w.any(Char::isLetter) }.all(::isAboutTime)
        if (word in glue || word in time) return true
        val front = fronts.firstOrNull { word.length > it.length + 1 && word.startsWith(it) && word[0] in '\u0590'..'\u06FF' }
        if (front != null && word.removePrefix(front).let { it in time || it in glue || isAboutTime(it) }) return true
        return word.any(::isWrittenClose) && isMadeOfTime(word)
    }

    /** Chinese, Japanese, Korean and Thai write no spaces between the words, or hang the small ones at the end. */
    private fun isWrittenClose(c: Char): Boolean = c in '\u0E00'..'\u0E7F' || c in '\u3040'..'\u30FF' || c in '\u4E00'..'\u9FFF' || c in '\uAC00'..'\uD7AF'

    private fun isMadeOfTime(word: String): Boolean {
        var rest = word
        while (rest.isNotEmpty()) rest = rest.removePrefix(closeWritten.firstOrNull { !it.isAlarm && rest.startsWith(it.word) }?.word ?: return false)
        return true
    }

    private class Piece(val word: String, val isAlarm: Boolean)

    private val clock = Regex("(?<!\\d)\\d{1,2}[.:]\\d{2}(?!\\d)")
    private val digits = Regex("\\d+")

    /** "♪ Stop Calling Me" is what he listens to, whatever the song is called. */
    private val isSong = Regex("^\\s*[♪♫♬🎵🎶🎧]")
    private val isPower = Regex(
        "(?:phone |his |her )?(?:battery|power|батарея|заряд|батарейка|סוללה|הסוללה|akku|batterie|batería|bateria|" +
            "batteria|pil|şarj|batterij|batteri|بطارية|البطارية)" +
            "(?: (?:is )?(?:at|on|low|almost empty))?:? ?\\d{1,3} ?%",
    )
    private val silence = WordList(
        "do not disturb", "don't disturb", "не беспокоить", "נא לא להפריע", "לא להפריע", "nicht stören", "bitte nicht stören", "não perturbe", "não incomodar",
        "не турбувати", "no molestar", "ne pas déranger", "non disturbare", "rahatsız etme", "nie przeszkadzać", "niet storen", "stör ej", "عدم الإزعاج",
    )

    /** "פעיל/ה", "был(а)": an app that doesn't know whether it is a he or a she. */
    private val orHer = Regex("(?<=\\p{L}{2})(?:/\\p{L}{1,2}|\\(\\p{L}{1,2}\\))(?!\\p{L})")

    /** "In", "the", "and" and the like hang in front of the word in Hebrew and Arabic. */
    private val fronts = listOf("ול", "וב", "שב", "ב", "ל", "ה", "מ", "ו", "כ", "ש", "وال", "بال", "ال", "ب", "و", "ل", "ق")

    private val begins = WordList(
        "last seen", "last online", "active", "был", "была", "נראה", "נראתה", "zuletzt", "últ", "última vez", "vu", "vue", "ostatnio", "son görülme",
        "ultimo accesso", "visto",
    )

    private fun wordsOf(text: String): Set<String> = text.split(' ', '\n').flatMapTo(HashSet()) { Clean.words(Clean.text(it)) }

    /** Words between the others. They say nothing alone. */
    private val glue = wordsOf(
        """
        a an the at on in of since about around for over under than more less some few couple only and or to till until this that was were is are been be has have had
        а в во на с со около где то за и более менее больше меньше чем уже ещё до по этой этом прошлой прошлом раз
        у о об від до близько понад майже цього минулого як та і з зі
        של על את עם זה זו כ ב ל עד מ יותר פחות כמעט בערך עוד
        vor seit um am im in der die das den dem ein eine einer einem einen es war ist bis gegen etwa ungefähr rund circa ca mehr weniger als und noch über
        a al el la los las en de del desde hace hacía hasta y o u un una unos unas por sobre casi más menos que era fue es está estuvo estaba
        il le la les l à au aux du de des en dans depuis y a une un vers environ plus moins que d qu et ou était est été dernière dernier dernières
        da dal dalla alle ai agli nel nella un una uno circa più meno di del della fa era è stato stata ed e o il lo gli i le
        há às ao aos os as do da dos das no na num numa desde cerca mais menos quase foi esteve estava é e ou um uma uns umas
        bir da de ta te den dan önce beri az çok ile ve daha kadar yaklaşık fazla civarında
        o w we na od do ponad około prawie więcej mniej niż temu przed był była było jest i lub to
        om op de het een in van voor tot sinds rond ongeveer meer minder dan is was geweest en of nog
        för sedan om i på kl klockan ett en än mer mindre cirka omkring ca var är till och siden for et den det af fra omkring ca
        pred před v ve od do kolem asi více méně než byl byla je a před přibližně
        acum în la de pe cu o un peste circa mai mult puțin și fost a
        volt van ezelőtt óta kb körülbelül több mint és
        noin yli alle oli on sitten ja kello klo
        πριν από στις στη στην στο σε το τη την τον η ο τα ένα μια μία εδώ και περίπου ήταν είναι
        منذ قبل في على من الى إلى عند حوالي كان كانت و
        pada di yang sejak sekitar lebih kurang dari ke itu ini dan
        lúc vào trước khoảng hơn từ cách đây
        """,
    )

    /** Being there, parts of a day, how long ago, and small numbers. No word that could be about who somebody is. */
    private val time: Set<String> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        wordsOf(
            """
            last seen active activity online offline here now just ago recently lately today yesterday tonight morning noon afternoon evening night midnight week weeks
            month months year years day days hour hours minute minutes second seconds moment moments while long time early earlier late later before within ago hr hrs h min mins m sec secs s d w mo
            yr yrs am pm half quarter one two three four five six seven eight nine ten eleven twelve twenty thirty visit visited available present away idle around there
            был была были бывал бывала заходил заходила ла видели виден видна появлялся появлялась появился появилась последний последнее последняя посещение визит
            сети сеть онлайн офлайн активен активна активность здесь тут сейчас только что недавно давно назад сегодня вчера позавчера утром утра днём дня вечером вечера ночью ночи
            полдень полночь час часа часов часик ч минуту минута минуты минут минутку минуточку мин м секунду секунды секунд сек с день дней дн неделю недели недель неделе нед
            месяц месяца месяцев месяце мес год года лет году один одна одну два две три четыре пять шесть семь восемь девять десять одиннадцать двенадцать полчаса полтора четверть
            несколько пару пара минуло связи
            був була були заходив заходила востаннє останній останнє мережі мережа тут зараз щойно нещодавно давно тому назад сьогодні вчора позавчора вранці ранку вдень увечері ввечері
            вечора вночі ночі година годину години годин год хвилину хвилина хвилини хвилин хв секунду секунди секунд сек днів дні день тиждень тижня тижні тижнів місяць місяці місяців рік
            року роки років один одна одну два дві три чотири п'ять шість сім вісім дев'ять десять півгодини кілька декілька пару
            נראה נראתה נצפה נצפתה היה הייתה היתה ביקר ביקרה לאחרונה פעיל פעילה פעילות מחובר מחוברת מקוון מקוונת זמין זמינה כאן פה עכשיו כעת כרגע הרגע עתה ממש זמן קצר רב לפני היום אתמול שלשום
            הבוקר בוקר בצהריים צהריים ערב הערב לילה הלילה חצות שעה שעות שעתיים דקה דקות דק דקותיים שנייה שניה שניות שני יום ימים יומיים שבוע שבועות שבועיים חודש חודשים חודשיים שנה שנים
            שנתיים אחת אחד שתי שתיים שניים שלוש שלושה ארבע ארבעה חמש חמישה שש שישה שבע שבעה שמונה תשע תשעה עשר עשרה חצי רבע כמה מספר ברשת
            zuletzt gesehen online offline aktiv hier da anwesend jetzt gerade eben soeben kürzlich neulich vorhin heute gestern vorgestern früh morgen morgens vormittag mittag nachmittag
            abend abends nacht nachts mitternacht uhr stunde stunden std minute minuten min sekunde sekunden sek tag tage tagen woche wochen monat monate monaten jahr jahre jahren lange langem
            kurzem kurz zeit weile paar einigen wenigen eins zwei drei vier fünf sechs sieben acht neun zehn elf zwölf halben halbe halb viertel letzte letzten letzter verfügbar
            últ última últimas último ultima ultimo vez visto vista activo activa actividad línea linea conectado conectada aquí ahora mismo recién recientemente poco mucho tiempo rato hoy ayer
            anteayer mañana mediodía tarde noche medianoche madrugada hora horas h minuto minutos min segundo segundos seg día días semana semanas mes meses año años dos tres cuatro cinco
            seis siete ocho nueve diez once doce media medio cuarto momento momentos instante instantes disponible estuvo pasada pasado
            vu vue ligne actif active connecté connectée connexion ici maintenant instant instants récemment peu longtemps temps aujourd'hui aujourd hui hier avant matin midi après soir
            nuit minuit heure heures minute minutes min seconde secondes sec jour jours semaine semaines mois an ans année années deux trois quatre cinq six sept huit neuf dix onze douze
            demi demie quart quelques passé passée fois visite présent présente disponible moment
            accesso attivo attiva attività linea connesso connessa qui qua ora adesso appena recentemente poco tanto tempo oggi ieri altroieri stamattina mattina mattino mezzogiorno
            pomeriggio sera stasera notte mezzanotte ora ore minuto minuti secondo secondi giorno giorni settimana settimane mese mesi anno anni due tre quattro cinque sei sette otto nove dieci
            undici dodici mezza mezz'ora mezzora quarto volta scorso scorsa disponibile momento
            visto vista ativo ativa atividade linha conectado conectada ligado ligada aqui agora mesmo recentemente pouco muito tempo hoje ontem anteontem manhã meio dia tarde noite madrugada
            hora horas minuto minutos segundo segundos dias semana semanas mês meses ano anos dois duas três quatro cinco seis sete oito nove dez onze doze meia instantes atrás vez passada
            passado momento momentos disponível
            son görülme görüldü çevrimiçi çevrimdışı aktif aktifti etkin buradaydı burada buradaki buralardaydı şimdi şu an anda az önce demin yeni yakında yakın zamanda uzun zaman süre bugün dün
            evvelsi sabah öğle öğlen öğleden sonra akşam gece yarısı saat saati saatte dakika dk saniye sn gün gündüz hafta ay yıl iki üç dört beş altı yedi sekiz dokuz on yarım buçuk çeyrek
            birkaç geçen müsait vardı
            ostatnio widziany widziana widziano aktywny aktywna online offline dostępny dostępna tu tutaj teraz przed chwilą chwilę właśnie niedawno dawno dziś dzisiaj wczoraj przedwczoraj rano
            ranem południe południu popołudniu wieczorem wieczór nocą nocy północ godzinę godzina godziny godzin godz minutę minuta minuty minut min sekundę sekundy sekund sek dzień dni
            tydzień tygodnie tygodni tygodniu miesiąc miesiące miesięcy rok lata lat jeden jedną dwa dwie trzy cztery pięć sześć siedem osiem dziewięć dziesięć pół kwadrans kilka parę sieci
            laatst gezien actief online offline hier nu net zojuist onlangs kort lang geleden tijd tijdje vandaag gisteren eergisteren ochtend morgen middag avond nacht middernacht uur uren
            minuut minuten min seconde seconden sec dag dagen week weken maand maanden jaar jaren een twee drie vier vijf zes zeven acht negen tien half halfuur kwartier paar aanwezig beschikbaar
            senast sedd sågs aktiv inloggad här nu nyss precis nyligen länge sen tid idag igår förrgår morse morgon förmiddag middag eftermiddag kväll kvällen natt natten midnatt timme timmar tim
            minut minuter min sekund sekunder sek dag dagar vecka veckor månad månader år två tre fyra fem sex sju åtta nio tio halvtimme kvart några
            sidst sist set sett her nå lige akkurat nylig nyligt længe lenge tid tiden i dag går morges morgen formiddag ettermiddag eftermiddag aften kveld nat timer time timen minutter minut
            minutt sekunder dager dage uge uger uke uker måned måneder to fire seks syv sju otte åtte ni ti nogle noen par halv tilgjengelig tilgængelig
            naposledy viděn viděna aktivní zde tady teď nyní právě nedávno dávno chvílí chvíli dnes včera předevčírem ráno dopoledne poledne odpoledne večer noci půlnoc hodinou hodina hodiny
            hodin hodinami minutou minuta minuty minut minutami sekundou sekundami dnem den dny dní týdnem týden týdny týdnů měsícem měsíci měsíců rokem roky lety jeden jednou dva dvě dvěma třemi tři čtyři pět
            ultima dată văzut văzută activ activă aici acum recent mult puțin timp azi astăzi ieri alaltăieri dimineață dimineața prânz seara noapte noaptea oră ora ore minut minute secunde
            secundă zi zile săptămână săptămâni lună luni an ani două doi trei patru cinci șase șapte opt nouă zece jumătate câteva
            utoljára legutóbb látták elérhető aktív itt most éppen nemrég rég régen ma tegnap tegnapelőtt reggel délelőtt délben délután este éjjel éjfél óra órája órával perc perce perccel
            másodperce nap napja nappal hét hete héttel hónap hónapja hónappal éve évvel egy két három négy öt hat nyolc kilenc tíz fél néhány
            viimeksi nähty paikalla täällä nyt juuri äskettäin hiljattain kauan aikaa tänään eilen aamulla aamupäivällä iltapäivällä illalla yöllä tunti tuntia minuutti minuuttia min sekuntia
            päivä päivää viikko viikkoa kuukausi kuukautta vuosi vuotta kaksi kolme neljä viisi kuusi puoli muutama
            τελευταία φορά σύνδεση εμφάνιση ενεργός ενεργή εδώ τώρα μόλις πρόσφατα πολύ λίγο ώρα ώρες ώρας σήμερα χθες εχθές προχθές πρωί μεσημέρι απόγευμα βράδυ νύχτα μεσάνυχτα λεπτό λεπτά
            λεπτών δευτερόλεπτα μέρα μέρες ημέρα ημέρες εβδομάδα εβδομάδες μήνα μήνες χρόνο χρόνια δύο τρεις τέσσερις πέντε έξι επτά οκτώ μισή
            قبل منذ حوالي د س ث ي
            آخر ظهور متصل متصلة نشط نشطة متاح متاحة هنا الآن للتو قليل طويل وقت لحظات لحظة اليوم أمس البارحة صباحا صباح ظهرا ظهر مساء ليلا ليل ساعة ساعات ساعتين دقيقة دقائق دقيقتين
            ثانية ثوان ثواني يوم يومين أيام أسبوع أسبوعين أسابيع شهر شهرين أشهر سنة سنوات ص م نصف ربع بضع
            terakhir dilihat terlihat aktif daring online sini sekarang baru saja tadi lalu hari kemarin pagi siang sore malam jam menit detik minggu bulan tahun satu dua tiga empat lima setengah
            truy cập hoạt động trực tuyến ở đây bây giờ vừa mới xong gần lâu hôm nay qua sáng trưa chiều tối đêm giờ phút giây ngày tuần tháng năm một hai ba bốn nửa lần cuối
            """,
        ) + languages.flatMap { l ->
            listOf(TextStyle.FULL, TextStyle.FULL_STANDALONE, TextStyle.SHORT, TextStyle.SHORT_STANDALONE).flatMap { s ->
                DayOfWeek.entries.map { it.getDisplayName(s, l) } + Month.entries.map { it.getDisplayName(s, l) }
            }
        }.flatMap { Clean.words(Clean.text(it)) }.filter { it.any(Char::isLetter) }
    }

    private val languages = "en ru he uk es de fr tr it pl pt nl sv ar cs da nb fi el ro hu id vi".split(' ').map(Locale::forLanguageTag)

    /** What phones and messengers offer as a ready line about oneself. */
    private val presets: Set<String> =
        """
        available|busy|away|at work|at school|at the gym|at the movies|in a meeting|in a call|on a call|on the phone|sleeping|driving|resting|do not disturb|don't disturb|dnd|focus|focus mode
        focus on|sleep mode|quiet mode|silent mode|be right back|brb|can't talk|out of office|on vacation|on holiday|out sick|working remotely|working from home|battery low|low battery
        battery about to die|urgent calls only|invisible|tap here for contact info
        muted|notifications off|без звука|заглушено|уведомления выключены|מושתק|מושתקת|ללא צליל|stummgeschaltet|stumm|en sourdine|silencieux|silenciado|silenciada|silenziato|silenziata
        sessizde|sessize alındı|wyciszono|wyciszony|wyciszona|gedempt|ljud av|lydløs|dæmpet|ztlumeno|mykistetty|némítva|вимкнено звук|без звуку
        доступен|доступна|занят|занята|на работе|в школе|в кино|в спортзале|на встрече|на совещании|сплю|за рулём|не беспокоить|режим фокусировки|режим сна|отошёл|отошла|в отпуске
        батарея садится|батарея разряжена|низкий заряд|только срочные звонки|на связи|скоро вернусь
        доступний|доступна|зайнятий|зайнята|на роботі|у школі|на зустрічі|сплю|за кермом|не турбувати|у відпустці|батарея сідає|на зв'язку
        זמין|זמינה|עסוק|עסוקה|בעבודה|בבית הספר|בקולנוע|בחדר כושר|בפגישה|ישן|ישנה|בנהיגה|לא להפריע|נא לא להפריע|מצב ריכוז|מצב שינה|בחופשה|סוללה חלשה|הסוללה חלשה|שיחות דחופות בלבד
        verfügbar|beschäftigt|bei der arbeit|in der schule|im kino|im fitnessstudio|in einer besprechung|schläft|am schlafen|am steuer|bitte nicht stören|nicht stören|fokus|fokus an
        abwesend|im urlaub|akku fast leer|akku schwach|nur dringende anrufe|gleich zurück
        disponible|ocupado|ocupada|en el trabajo|en la escuela|en el cine|en el gimnasio|en una reunión|durmiendo|conduciendo|no molestar|modo concentración|ausente|de vacaciones
        batería baja|batería a punto de agotarse|solo llamadas urgentes
        occupé|occupée|au travail|à l'école|au cinéma|à la salle de sport|en réunion|je dors|en voiture|ne pas déranger|absent|absente|en vacances|en congé|batterie faible
        appels urgents uniquement|concentration
        disponibile|occupato|occupata|al lavoro|a scuola|al cinema|in palestra|in riunione|dormendo|alla guida|non disturbare|assente|in vacanza|in ferie|batteria scarica|in linea
        disponível|no trabalho|na escola|no cinema|na academia|em reunião|em uma reunião|dormindo|dirigindo|não perturbe|não incomodar|ausente|de férias|bateria fraca|somente chamadas urgentes
        müsait|meşgul|işte|okulda|sinemada|spor salonunda|toplantıda|uyuyor|araba kullanıyor|rahatsız etmeyin|rahatsız etme|odak modu|dışarıda|tatilde|pil az|pili bitiyor|yalnızca acil aramalar
        dostępny|dostępna|zajęty|zajęta|w pracy|w szkole|w kinie|na siłowni|na spotkaniu|śpię|za kierownicą|nie przeszkadzać|zaraz wracam|na urlopie|słaba bateria
        beschikbaar|bezet|op het werk|op school|in de bioscoop|in de sportschool|in vergadering|aan het slapen|niet storen|afwezig|op vakantie|batterij bijna leeg
        """.split('|', '\n').map {
            Clean.words(Clean.text(it)).joinToString(" ")
        }.filterTo(HashSet()) { it.isNotEmpty() }

    /** Somebody else has this account, or something is wrong with it. */
    private val who = WordList(
        "this", "its", "im", "i am", "is", "number*", "phone*", "mobile", "account", "wrong", "new", "now", "not", "no longer", "here",
        "formerly", "ex", "aka",
        "это", "теперь", "номер*", "телефон*", "аккаунт*", "нов*", "не", "бывш*", "тут", "здесь", "пишет", "це", "тепер", "новий",
        "זה", "זאת", "זו", "מספר*", "טלפון", "חשבון", "חדש*", "לא", "עכשיו", "כאן",
        "das", "ist", "nummer", "handy", "konto", "neu*", "nicht", "jetzt", "este", "esta", "es", "soy", "numero", "número", "teléfono",
        "nuevo", "nueva", "ahora", "cest", "cette", "numéro", "téléphone", "nouveau", "nouvelle", "pas",
        "bu", "yeni", "numara", "questo", "sono", "nuovo", "to", "nowy", "numer",
    )
    private const val MOOD = 6

    private val alarms = WordList(
        "hack*", "stolen", "compromised", "owner*", "another", "other person", "other people", "other user", "somebody else", "someone else",
        "somebody",
        "someone", "scam*",
        "fraud*", "fake", "impersonat*", "deleted", "suspended", "banned", "unsafe", "suspicious", "belongs", "different", "no longer", "any more",
        "anymore", "moved to", "different person", "wrong person", "changed hands",
        "взлом*", "владел*", "хозяин", "хозяйка", "другой", "другая", "другие", "другого", "другому", "чужой", "чужая", "чужие", "кто-то", "кто то",
        "мошен*", "фейк*", "поддел*",
        "удален*", "украден*", "украли", "угнан*", "подозрит*", "принадлежит", "заблокирован*", "больше не", "уже не", "более не",
        "зламан*", "власник*", "інший", "інша", "інші", "іншого", "чуже", "чужий", "чужа", "хтось", "шахра*", "підробл*", "видален*",
        "вкраден*", "належить",
        "більше не", "вже не",
        "נפרץ", "נפרצה", "פרוץ", "בעלים", "אחר", "אחרת", "אחרים", "מישהו", "מישהי", "הונאה", "מתחזה", "מזויף", "מזויפת", "נמחק", "נמחקה",
        "נגנב", "חשוד",
        "שייך", "כבר לא",
        "gehackt*", "gekapert", "besitzer*", "inhaber*", "andere", "anderer", "anderes", "anderen", "anderem", "jemand*", "betrug*", "betrüger*",
        "gefälscht*", "gelöscht*", "gestohlen*",
        "fremde*", "gehört", "gesperrt", "verdächtig*", "nicht mehr",
        "hacke*", "pirate*", "dueñ*", "propietari*", "otra persona", "otro", "otra", "alguien", "estafa*", "falso", "falsa", "eliminad*", "borrad*",
        "robad*", "suplanta*", "pertenece",
        "sospechos*", "ya no",
        "pirat*", "propriétaire*", "autre", "quelqu'un", "arnaque*", "faux", "fausse", "supprimé*", "volé*", "usurp*", "appartient",
        "suspendu*", "est plus",
        "suis plus",
        "violat*", "proprietari*", "altra persona", "altro", "altra", "qualcun*", "truffa*", "eliminat*", "rubat*", "appartiene", "non è più",
        "invadid*", "proprietári*", "dono", "dona", "outra", "outro", "alguém", "golpe", "excluíd*", "apagad*", "roubad*", "pertence", "já não",
        "não é mais",
        "çalın*", "ele geçir*", "sahib*", "başka", "başkası*", "biri", "birisi", "dolandır*", "sahte", "silin*", "ait", "şüpheli",
        "zhakow*", "przejęt*", "właściciel*", "inny", "inna", "inni", "ktoś", "oszust*", "fałszyw*", "usunięt*", "skradzion*", "należy", "już nie",
        "gekaapt", "eigenaar*", "ander", "andere", "iemand", "oplicht*", "nep", "verwijderd*", "gestolen", "niet meer",
        "hackad*", "kapad*", "ägare*", "annan", "någon", "bedräg*", "raderat*", "stulen*", "hacket", "ejer", "eier", "anden", "annen", "nogen",
        "noen",
        "slettet", "stjålet", "övertag*", "inte längre", "ikke længere", "ikke lenger",
        "napaden*", "hacknut*", "majitel*", "vlastník*", "jiný", "jiná", "někdo", "podvod*", "smazán*", "ukraden*",
        "spart", "piratat*", "alt", "altă", "altcineva", "cineva", "înșel*", "șters*", "furat*",
        "feltör*", "tulajdonos*", "másik", "valaki*", "csal*", "törölt*", "ellop*",
        "kaapat*", "omistaja*", "toinen", "joku", "huijau*", "poistet*", "varastet*",
        "παραβιάστηκε", "χακ*", "ιδιοκτήτ*", "άλλος", "άλλη", "άλλο", "κάποιος", "απάτη", "διαγράφηκε",
        "مخترق", "اختراق", "مالك", "شخص", "احتيال", "مزيف", "محذوف", "حذف", "مسروق",
        "diretas", "pemilik*", "orang", "penipu*", "palsu", "dihapus", "dicuri",
    )

    /** How such words are written where nothing stands between them. The longer ones come first. */
    private val closeWritten: List<Piece> = (
        (
            "分钟 分鐘 小时 小時 秒钟 秒 分 天 周 週 个月 個月 月 年 日 星期 前 刚刚 剛剛 刚才 剛才 在线 在線 上线 上線 离线 離線 最近 最后 最後 上次 看到 出现 出現 活跃 活躍 今天 昨天 前天 早上 上午 中午 下午 晚上 凌晨 " +
                "点 點 时 時 半 几 幾 一 二 两 兩 三 四 五 六 七 八 九 十 个 個 于 於 在 的 了 这里 這裡 现在 現在 不久 " +
                "時間 時間前 分前 たった今 今 オンライン オフライン アクティブ 最終 ログイン 今日 昨日 おととい 朝 昼 夜 午前 午後 頃 ごろ に は の で まで 週間 か月 ヶ月 以内 ここ " +
                "방금 전 지금 시간 분 초 일 주 개월 달 년 오늘 어제 그제 아침 오전 오후 저녁 밤 온라인 오프라인 접속 중 마지막 최근 활동 여기 에 시 한 두 세 네 몇 " +

                "ชั่วโมง นาที วินาที วัน สัปดาห์ เดือน ปี ที่แล้ว ที่ผ่านมา เมื่อ เมื่อสักครู่ ออนไลน์ ออฟไลน์ ใช้งาน ล่าสุด ตอนนี้ วันนี้ เมื่อวาน เช้า บ่าย เย็น คืน น."
            ).split(' ').map { Piece(Clean.text(it), isAlarm = false) } +
            "被盗 被盜 盗用 盜用 黑客 主人 别人 別人 他人 其他 乗っ取 所有者 詐欺 诈骗 詐騙 注销 註銷 削除 해킹 도용 주인 다른 삭제 사기 ถูกแฮ็ก เจ้าของ คนอื่น".split(' ')
                .map { Piece(Clean.text(it), isAlarm = true) }
        ).filter { it.word.isNotEmpty() }.sortedByDescending { it.word.length }

    private const val PHONE = 7
    private const val FEW = 3
}
