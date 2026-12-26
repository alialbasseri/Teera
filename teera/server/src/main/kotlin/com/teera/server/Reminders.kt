package com.teera.server

import com.teera.core.DayBlock
import com.teera.core.NotifyDefault
import com.teera.core.NotifyKind
import com.teera.core.NotifyPrefs
import com.teera.room.NotifyGate
import com.teera.room.Pusher
import com.teera.room.RoomRegistry
import java.time.Instant
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory

private val log = LoggerFactory.getLogger("Reminders")

/**
 * The «يلا نلعب» nudges, all day by default: up to the player's day's cap (three unless they
 * set another), spread over the hours they allow (out of the box morning to midnight; «بس
 * بالمسا» is their own choice, and the admin page sets the default for everyone who has not
 * chosen). Each person comes at their own minute so the phones do not all buzz at once.
 * Nobody is nudged while they have the app open or opened it in the last two hours, and
 * people away for a while get fewer. Each person goes through the lines in their own order,
 * so nothing repeats for a month.
 */
class Reminders(
    private val books: SqlRecords,
    private val pusher: Pusher,
    private val registry: RoomRegistry,
    private val clock: () -> Long = System::currentTimeMillis,
    /** The developer can stop them all from the page. */
    private val switchedOn: () -> Boolean = { true },
) {
    /** The player's own choices, when the notifications go through them (the cloud server). */
    private val gate = pusher as? NotifyGate

    fun start(scope: CoroutineScope) = scope.launch(Dispatchers.IO) {
        while (isActive) {
            runCatching { round() }.onFailure { log.warn("reminders: {}", it.message) }
            delay(5 * 60 * 1000L)
        }
    }

    /** One look at the clock: who is due a nudge now. */
    fun round(): Int {
        if (!switchedOn()) return 0
        val now = clock()
        val time = ZonedDateTime.ofInstant(Instant.ofEpochMilli(now), SqlRecords.ZONE)
        val minute = time.hour * 60 + time.minute
        val slot = SLOTS.indexOfFirst { (_, window) -> minute in window }
        if (slot < 0) return 0
        val (block, window) = SLOTS[slot]
        // Kept in the books from 10 up, apart from the old evening windows' 0 to 2.
        val kept = 10 + slot
        val day = time.toLocalDate().toString()
        val board = runCatching { runBlocking { books.leaderboard() } }.getOrNull()
        val live = registry.all().count { it.room.liveGame() != null }
        var sent = 0
        for (person in books.reachable()) {
            if (registry.online.containsKey(person.playerId)) continue
            if (now - person.lastSeen < 2 * 3600 * 1000L) continue
            // This player's reminder hours today: spread over what they allow, up to their cap.
            val hours = gate?.let { runBlocking { it.hoursOf(person.playerId) } } ?: NotifyPrefs().withDefault(NotifyDefault())
            val mine = DayBlock.spread(hours.blocks, hours.cap)
            if (block !in mine) continue
            // Away a week: one a day, the day's last. Away a month: one every three days.
            val awayDays = (now - person.lastSeen) / (24 * 3600 * 1000L)
            if (awayDays >= 7 && block != (if ("evening" in mine) "evening" else mine.last())) continue
            if (awayDays >= 30 && time.dayOfYear % 3 != 0) continue
            // Their own minute in the window.
            val offset = Math.floorMod("${person.playerId}|$day|$slot".hashCode(), window.last - window.first + 1)
            if (minute < window.first + offset) continue
            if (books.reminded(person.playerId, day, kept)) continue
            // Not past the day's cap the other nudges may have used already.
            if (gate != null && !runBlocking { gate.wouldGo(person.playerId, NotifyKind.REMINDER) }) continue

            val count = books.remindersSent(person.playerId)
            val title = board?.titles?.firstOrNull { it.playerId == person.playerId }?.title
            val rank = board?.players?.indexOfFirst { it.playerId == person.playerId }?.takeIf { it in 0..9 }?.plus(1)
            val picked = ReminderLines.pickLine(person.playerId, count, person.name, title, rank, live)
            val (line, words) = picked.index to picked.words
            books.noteReminder(person.playerId, day, kept, line)
            pusher.notify(person.playerId, words.first, words.second, mapOf("kind" to "reminder"))
            com.teera.room.TextStats.sent(picked.list, picked.template.first, picked.template.second, person.playerId, now)
            sent++
        }
        if (sent > 0) log.info("reminders sent: {}", sent)
        return sent
    }

    companion object {
        /**
         * When in each block of the day a reminder may come (minutes since midnight, Baghdad
         * time): late enough in the morning, never deep in the night.
         */
        val SLOTS: List<Pair<String, IntRange>> = listOf(
            "morning" to (10 * 60 until 12 * 60),
            "noon" to (13 * 60 until 16 * 60),
            "asr" to (16 * 60 + 30 until 20 * 60),
            "evening" to (20 * 60 + 30 until 23 * 60 + 45),
            "late" to (0 until 60 + 30),
        )
    }
}

/** What the reminders say. Ninety of them, and some about the person themselves. */
object ReminderLines {
    /** Item 4: the four lists on the admin page's «الكلام», with these as the game's own lines. */
    fun register() {
        fun def(id: String, name: String, about: String, tokens: List<String>, lines: List<Pair<String, String>>, brief: String) =
            com.teera.room.TextLists.register(com.teera.room.TextDef(id, "reminders", name, about, tokens = tokens,
                game = lines.map { (t, b) -> com.teera.room.TextLine(t, b, from = "game") }, brief = brief))
        def("rem.lines", "تذكيرات «يلا نلعب»", "التذكير العادي للي ما فتح اللعبة. كل لاعب يمشي بيها بترتيبه.", listOf("name"), LINES,
            "The everyday «let's play» reminder to a player who has not opened the game today. {name} is their first name.")
        def("rem.title", "تذكير صاحب اللقب", "للي عنده لقب: يحافظ عليه.", listOf("title", "name"), TITLE,
            "To a player who holds a title ({title}): keep it, others are catching up.")
        def("rem.rank", "تذكير العشرة الأوائل", "للي بالعشرة الأوائل: مركزه.", listOf("rank", "name"), RANK,
            "To a player in the top ten, at place {rank}: hold or climb.")
        def("rem.live", "تذكير اللعب الماشي", "من أكو لعبات ماشية يتفرج عليها.", listOf("live"), LIVE,
            "When {live} games are being played now that anyone may watch.")
    }

    /** The lines that are on: the page's choice (game's and own), never an empty list. */
    private fun on(id: String, game: List<Pair<String, String>>): List<Pair<String, String>> =
        com.teera.room.TextLists.live(id).map { it.title to it.body }.ifEmpty { game }

    /** One reminder picked: its list, its number, its words as written and as sent. */
    data class Picked(val list: String, val index: Int, val template: Pair<String, String>, val words: Pair<String, String>)

    /** Picks the [count]th line for this person: their own order through the lines, and a personal one now and then. */
    fun pick(playerId: String, count: Int, name: String, title: String?, rank: Int?, live: Int): Pair<Int, Pair<String, String>> =
        pickLine(playerId, count, name, title, rank, live).let { it.index to it.words }

    fun pickLine(playerId: String, count: Int, name: String, title: String?, rank: Int?, live: Int, now: Long = System.currentTimeMillis()): Picked {
        val first = name.trim().split(" ").firstOrNull().orEmpty().ifBlank { "حبيبي" }
        val titles = on("rem.title", TITLE)
        val ranks = on("rem.rank", RANK)
        val lives = on("rem.live", LIVE)
        val lines = on("rem.lines", LINES)
        // Every {x} filled in both the title and the body (the old code missed {rank} in a title).
        val values = mapOf("name" to first, "title" to title.orEmpty(), "rank" to "${rank ?: ""}", "live" to "$live")
        fun fill(p: Pair<String, String>) = com.teera.core.Words.fill(p.first, values) to com.teera.core.Words.fill(p.second, values)
        fun picked(list: String, i: Int, p: Pair<String, String>) = Picked(list, i, p, fill(p))
        when {
            title != null && count % 5 == 2 -> { val i = (count / 5) % titles.size; return picked("rem.title", 1000 + i, titles[i]) }
            rank != null && count % 5 == 4 -> { val i = (count / 5) % ranks.size; return picked("rem.rank", 2000 + i, ranks[i]) }
            live > 0 && count % 7 == 6 -> { val i = (count / 7) % lives.size; return picked("rem.live", 3000 + i, lives[i]) }
        }
        // A seasonal line that is on today goes out every other time (winter, Ramadan, Fridays…).
        val seasonal = com.teera.room.TextLists.live("rem.lines", now).filter { com.teera.room.Seasons.seasonal(it) }
        if (seasonal.isNotEmpty() && count % 2 == 1) {
            val i = (count / 2) % seasonal.size
            return picked("rem.lines", 4000 + i, seasonal[i].title to seasonal[i].body)
        }
        val order = lines.indices.shuffled(kotlin.random.Random(playerId.hashCode()))
        val i = order[count % lines.size]
        return picked("rem.lines", i, lines[i])
    }

    val LINES: List<Pair<String, String>> = listOf(
        "يلا نلعب 🎲" to "الطاولة فاضية والچاي حاضر، تعال",
        "وين الزلم؟" to "جماعتك يدورون رابع، لا تخليهم ينطرون",
        "{name}، وينك؟" to "صارلنا مدة ما شفناك على الطاولة",
        "الچاي برد ☕" to "وإنت بعدك ما فتحت غرفة",
        "گيم واحد بس" to "وبعدين نامي، وعد",
        "الطيرة تنادي" to "البولات مشتاقتلك",
        "مسا الخير 🌙" to "أحلى وكت للطيرة هسه",
        "عندك چفت الستات؟" to "تعال افتح بيه الگيم",
        "جماعتك فاضين" to "هسه وكتها، دزّلهم اللنك",
        "تعبان من الشغل؟" to "گيم طيرة يرد الروح",
        "الطاولة تنطرك" to "لا تخليها باردة",
        "صوت البولات" to "طق طق… اشتاقيت له؟",
        "يا بطل" to "ورّينا شطارتك اليوم",
        "خلي نسولف" to "افتح غرفة وشغّل المايك",
        "الليلة ليلتك" to "حاس إنك راح تاخذ اكس",
        "اشتقنا للخاوات" to "منو اليوم راح ياكلها؟",
        "{name} 👀" to "الكل يسأل عليك",
        "201 تنطرك" to "بس لا توصلها 😄",
        "الگعدة ما تكمل بدونك" to "تعال عدّل الطاولة",
        "سبلوش!" to "يلا خلي نسمعها منك اليوم",
        "شريكك ينطرك" to "لا تخليه يلعب ويا بوت",
        "ساعة طيرة؟" to "أحسن من ساعة سكرول",
        "البوتات زهگت" to "تريد واحد حقيقي يلعب وياها",
        "منو يتحدّاك؟" to "افتح غرفة وشوف",
        "الدومنة مصفوفة" to "بس ناقصتك انت، يلا رجّعوا الطاولة تحمى",
        "بالله ما طيغ" to "إلا تجي تلعب",
        "خوش وكت" to "الجو حلو للطيرة",
        "{name}، نشتاق" to "الطاولة ما الها طعم بدونك",
        "هسه وكت الطيرة" to "بعد العصر أحلى گيم",
        "دقيقة من وقتك" to "گيم سريع ضد البوتات؟",
        "عدّل مزاجك" to "طيرة وچاي، شتريد بعد",
        "الستات تنادي" to "6|6 بإيدك؟ افتح",
        "جماعة الكروب" to "منو فاتح؟ ادخل وعزمهم",
        "ترتيبك ينطرك" to "كل مباراة ترفعك",
        "اكس ولا طيرة؟" to "اليوم إنت تختار",
        "الليل طويل" to "خلي نقصّره بطيرة",
        "تعال اتحدى الصعب" to "البوت الصعب ينطرك",
        "شوكت آخر مرة فزت؟" to "اليوم يوم الثأر",
        "الطاولة مشتهيتك" to "لا تكسر خاطرها",
        "روح القعدة" to "إنت روح القعدة، وين رحت؟",
        "يلا شباب" to "خلي نسولف ونلعب",
        "حظك اليوم" to "يگولون حظك عالي، جرّب",
        "گلّيت؟" to "لا تهتم، تعال العب",
        "منو الأقوى؟" to "الترتيب يگول غير شي، تعال صلّحه",
        "بطولة؟" to "سوّي بطولة لجماعتك الليلة",
        "خاوة على الخصم" to "بس إذا لعبت",
        "صاير طيّار؟" to "ورّينا",
        "الگيم الجاي إلك" to "حاس بيها",
        "طرت بصفر؟" to "جرّبها اليوم",
        "ماكو أطيب من الطيرة" to "يلا افتح",
        "تعال نكسر الملل" to "گيمين وبس",
        "وين أيام زمان؟" to "الگعدة رجعت، بس بتليفونك",
        "{name} الأسطورة" to "الأساطير ما تغيب هلگد",
        "الطاولة جاهزة" to "بس ناقصها إنت",
        "الدومنة عراقية" to "والطيرة أحلاها، تعال",
        "شغّل المايك" to "واسمعهم شيگولون عليك 😄",
        "الشاي مخدّر" to "والبولات مخلوطة",
        "شنو رأيك بگيم؟" to "ما راح ياخذ وكت",
        "خلّصت شغلك؟" to "مكافأتك گيم طيرة",
        "الربع يدورون عليك" to "ادخل وشوف منو فاتح",
        "لعبة الليلة" to "طيرة، وبس",
        "ناخذ خاوة؟" to "على الغايب 😄",
        "تعال فز" to "النقاط الگليلة أحسن",
        "تمرين صغير" to "گيم ضد البوت السهل يحمّيك",
        "شكو ماكو؟" to "تعال گلّنا وإنت تلعب",
        "سهرة طيرة" to "أحلى سهرة",
        "جيب جماعتك" to "وتعال نلعب أربعة",
        "{name}، الطاولة تسأل" to "ليش ما إجيت اليوم؟",
        "البول الأخير" to "ينطر واحد يخلّصه، إنت؟",
        "اكسك ينطرك" to "-25 حلوة، تعال خذها",
        "إذا ملّيت" to "الطيرة دواها",
        "يلا هسه" to "قبل لا ينامون جماعتك",
        "آخر الليل" to "گيم أخير قبل النوم؟",
        "تحدّي الليلة" to "فوز بلا ولا خاوة",
        "الكأس 🏆" to "شوف منو صاير الأول",
        "الربع اتجمعوا؟" to "شوف اللعبات الماشية",
        "تفرّج على الأقل" to "أكو ناس دا يلعبون هسه",
        "الطاولة الخضرة" to "تشتاق لإيدك",
        "مو وكت نوم" to "وكت طيرة",
        "قافلها؟" to "لا تقفلها، العبها",
        "يلا ارجع" to "الكل راجع إلا إنت",
        "طيرة طيرة" to "يلا نسمعها",
        "إيدك حلوة" to "جرّبها اليوم",
        "مزاج طيرة" to "مزاجك يگول العب",
        "خمس دقايق" to "تكفي لگيم",
        "فرصة اليوم" to "تصعد بالترتيب",
        "ديربي الليلة" to "إنت وشريكك ضد الكل",
        "لا تخليها" to "الطيرة ما تنترك",
        "سلام عليكم" to "الطاولة ترد السلام، تعال",
        "إشتاقينا" to "البولات والچاي والسوالف",
    )

    /** For whoever holds a title: hang on to it. */
    val TITLE: List<Pair<String, String>> = listOf(
        "👑 {title}" to "حافظ على لقبك، أكو ناس يلحگونك",
        "لقبك بخطر" to "{name}، {title} لازم يدافع عن لقبه",
        "{title} وين؟" to "الكل يحاول ياخذ مكانك",
        "لا تنامي عليها" to "اللقب يروح إذا ما تلعب",
        "ملك بلا طاولة؟" to "تعال ثبّت لقبك",
        "{title} 👑" to "ورّيهم ليش إنت صاحب اللقب",
    )

    /** For the top ten: where they stand. */
    val RANK: List<Pair<String, String>> = listOf(
        "شوف إنت شكو" to "إنت بالمركز {rank}، تگدر تصعد؟",
        "المركز {rank}" to "{name}، واحد ورا ثاني يلحگك",
        "الترتيب تغيّر؟" to "إنت {rank}، تعال ثبّت مكانك",
        "قريب من القمة" to "المركز {rank}… گيمين ويصعد",
        "لا تنزل" to "مركزك {rank} يحتاجك تلعب",
    )

    /** When games are being played that anyone may watch. */
    val LIVE: List<Pair<String, String>> = listOf(
        "أكو لعب هسه" to "{live} لعبة ماشية، تعال تفرّج",
        "الطاولات شغالة" to "{live} لعبة دا تنلعب هسه",
        "تفرّج وسولف" to "أكو {live} لعبة ماشية، ادخل",
    )
}
