package com.teera.room

import com.teera.core.Protocol
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/*
 * Item 4: every list of words the players see, in one place on the admin page. Each list has
 * the game's own lines (which the page can switch off, never delete) and the page's own,
 * written by hand or made with «ولّد» and kept only once the developer saves them. What the
 * game sends then picks among the lines that are switched on.
 */

/** One line of a list: a title and a body (or just a body, for one-part lists). */
@Serializable
data class TextLine(
    val title: String = "",
    val body: String = "",
    val on: Boolean = true,
    /** game, ali (written by hand), claude, gemini or ideas (the built-in bank). */
    val from: String = "ali",
    val at: Long = 0,
    /** Seasonal lines: from and to, "MM-DD" every year or "YYYY-MM-DD" once (Baghdad days); empty = always. */
    val start: String = "",
    val end: String = "",
    /** Only on these days of the week (1 Monday … 5 Friday, 6 Saturday, 7 Sunday); empty = every day. */
    val days: List<Int> = emptyList(),
)

/** What a list is, for the page and for whoever writes new lines for it. */
@Serializable
data class TextDef(
    val id: String,
    /** notify, reminders, page, missions */
    val group: String,
    val name: String,
    val about: String,
    val twoParts: Boolean = true,
    val titleMax: Int = 60,
    val bodyMax: Int = 200,
    /** The {x} the game fills in for this list. */
    val tokens: List<String> = emptyList(),
    val game: List<TextLine> = emptyList(),
    /** false: «ولّد» only fills a box on the page; nothing is kept here. */
    val keeps: Boolean = true,
    /** What the list is for, told to the writer (English). */
    val brief: String = "",
)

/** What the page keeps for one list. */
@Serializable
data class TextListBook(val own: List<TextLine> = emptyList(), val gameOff: List<Int> = emptyList())

@Serializable
data class TextBook(val lists: Map<String, TextListBook> = emptyMap(), val migrated: Boolean = false)

/** One list as the page shows it. */
@Serializable
data class TextListView(val def: TextDef, val own: List<TextLine>, val gameOff: List<Int>)

@Serializable
data class TextsPage(
    val engine: String,
    val engines: List<String>,
    val lists: List<TextListView>,
    /** list id → "title|body" → sent and came back (TextExtras.kt). */
    val stats: Map<String, Map<String, TextStat>> = emptyMap(),
)

@Serializable
data class GenerateAnswer(val ok: Boolean, val engine: String, val lines: List<TextLine>, val note: String = "")

/** What a writer is asked for. */
data class TextAsk(val def: TextDef, val count: Int, val hint: String, val web: Boolean, val existing: List<TextLine>)

/** Something that writes new lines: Claude or Gemini on the cloud server (TextWriters.kt there). */
interface TextWriter {
    /** claude or gemini */
    val name: String
    /** Blocking; may throw. Lines as written, checked by [TextLists.check] afterwards. */
    fun write(ask: TextAsk): List<TextLine>
}

object TextLists {
    const val KEY = "texts"
    private val defs = ConcurrentHashMap<String, TextDef>()
    private val order = java.util.concurrent.CopyOnWriteArrayList<String>()
    @Volatile var book: TextBook = TextBook()
        private set
    @Volatile var loaded = false
        private set
    /** Set by the cloud server, first choice first. Empty: the built-in bank only. */
    @Volatile var writers: List<TextWriter> = emptyList()
    private val random = java.util.Random()
    private val TOKEN = Regex("\\{([a-z]+)\\}")

    /** What each notification is, for the page. */
    private val NOTIFY_ABOUT = mapOf(
        "turn" to "يوصل من يجي دوره والتطبيق مسكّر.",
        "room" to "من صديق يعزمه على طاولته.",
        "match" to "من ناس ينتظرون رابع بـ«العب ويا ناس».",
        "friend" to "من صديق يفتح اللعبة.",
        "claim" to "خلص مهام وما أخذ دنانيرها.",
        "rest" to "باقيله مهام اليوم.",
        "streak" to "سلسلة أيامه راح تنقطع الليلة.",
        "league" to "راح ينزل من دوريه هالأسبوع.",
        "season" to "الموسم يخلص قريب.",
        "invitePaid" to "صديق عزمه لعب أول لعبة وأخذ دنانير.",
        "gift" to "لاعب دزله دنانير هدية.",
        "like" to "لاعب حط لايك على بروفايله.",
    )

    /** English notes for the writer on each notification. */
    private val NOTIFY_BRIEF = mapOf(
        "turn" to "It is the player's turn at a table while the app is closed; they must come back within seconds.",
        "room" to "A friend ({name}) invites the player to their table.",
        "match" to "{waiting} people are waiting for a fourth player in 'play with people'.",
        "friend" to "A friend ({name}) just came online.",
        "claim" to "The player finished {n} missions but did not take their dinars yet.",
        "rest" to "{n} missions are left today; finishing them brings the weekly chest nearer.",
        "streak" to "The player's run of {n} days will break unless they open the game before midnight.",
        "league" to "The player is about to drop from the {tier} league; they are at place {rank}.",
        "season" to "The season named {season} ends soon; take the season ticket's prizes before then.",
        "invitePaid" to "A friend the player invited played their first game; the player got {n} dinars.",
        "gift" to "{name} sent the player a gift of {n} dinars.",
        "like" to "{name} liked the player's profile.",
    )

    init {
        com.teera.core.Words.DEFAULTS.forEach { (key, v) ->
            val (about, title, body) = v
            register(
                TextDef(
                    id = "n.$key", group = "notify", name = about,
                    about = NOTIFY_ABOUT[key] ?: "إشعار «$about».",
                    tokens = tokensIn(title + " " + body), game = listOf(TextLine(title, body, from = "game")),
                    brief = NOTIFY_BRIEF[key].orEmpty(),
                )
            )
        }
        register(TextDef("page.announce", "page", "رسالة داخل اللعبة", "مسودات جاهزة لرسالة «داخل اللعبة» بصفحة الرسائل. تختار وحدة وتدزها.",
            twoParts = false, bodyMax = 400, brief = "A short in-game announcement shown to everyone who has the app open now: an event, a tournament tonight, a new item, a thank-you."))
        register(TextDef("page.push", "page", "إشعار للتليفونات", "مسودات جاهزة لـ«إشعار للتليفونات» بصفحة الرسائل.",
            brief = "A phone notification sent by the developer to every player: news, an event, a weekend tournament, a new season. Title up to 60 characters."))
        register(TextDef("page.testers", "page", "دعوة المختبرين", "كلام دعوة اللاعبين للاختبار (صفحة المتاجر والمختبرين).", twoParts = false, bodyMax = 300, keeps = false,
            brief = "Invites current players to join the closed test on Google Play or TestFlight, so they get new things first and help find problems."))
        register(TextDef("page.move", "page", "النقل للمتجر", "كلام نقل اللاعبين لنسخة المتجر (صفحة المتاجر والمختبرين).", twoParts = false, bodyMax = 300, keeps = false,
            brief = "Asks players on the downloaded version to move to the store version (Google Play / App Store); their account, dinars and items stay."))
        register(TextDef("missions.text", "missions", "كلام المهام", "اسم المهمة مثل ما يبين للاعب. {n} = العدد.", twoParts = false, bodyMax = 60, keeps = false, tokens = listOf("n"),
            brief = "The name of a daily mission as shown on the missions card, e.g. play N games with people, win N against the bots. Very short."))
        register(TextDef("missions.road", "missions", "كلام جوائز طريق النجوم", "اسم الجائزة أو كلامها بطريق النجوم وتذكرة الموسم.", twoParts = false, bodyMax = 60, keeps = false,
            brief = "The short label of a prize on the stars road or the season ticket: a frame, a sticker, a voice, dinars."))
    }

    fun register(def: TextDef) {
        if (defs.put(def.id, def) == null) order += def.id
    }

    fun def(id: String): TextDef? = defs[id]
    /** Reminders first (the ones that go out most), then notifications, the page's own, missions. */
    fun all(): List<TextDef> = order.mapNotNull { defs[it] }.sortedBy { GROUPS.indexOf(it.group).let { i -> if (i < 0) 99 else i } }
    private val GROUPS = listOf("reminders", "notify", "page", "missions")

    /** The lines that are on now: the game's not switched off, and the page's own switched on. */
    fun live(id: String, now: Long = System.currentTimeMillis()): List<TextLine> {
        val def = defs[id] ?: return emptyList()
        val mine = book.lists[id] ?: return def.game
        return def.game.filterIndexed { i, _ -> i !in mine.gameOff } +
            mine.own.filter { it.on && (it.title.isNotBlank() || it.body.isNotBlank()) && Seasons.today(it, now) }
    }

    /** Whether the page changed this list at all (else the game's own way stands). */
    fun changed(id: String): Boolean = book.lists[id]?.let { it.own.isNotEmpty() || it.gameOff.isNotEmpty() } == true

    /** One of the lines that are on, at random; null when none is. */
    fun pick(id: String, now: Long = System.currentTimeMillis()): TextLine? {
        // A seasonal line that is on today goes out every other time, so it is not lost among the rest.
        val seasonal = live(id, now).filter { Seasons.seasonal(it) }
        if (seasonal.isNotEmpty() && random.nextBoolean()) return seasonal[random.nextInt(seasonal.size)]
        return live(id, now).takeIf { it.isNotEmpty() }?.let { it[random.nextInt(it.size)] }
    }

    suspend fun load(records: Records, oldWords: Map<String, String> = emptyMap()) {
        val saved = records.loadBlob(KEY)
        var b = saved?.let { runCatching { Protocol.json.decodeFromString(TextBook.serializer(), it) }.getOrNull() } ?: TextBook()
        // The old one-line-per-notification words of the messages page become the first of the page's own.
        if (!b.migrated && oldWords.isNotEmpty()) {
            val lists = b.lists.toMutableMap()
            com.teera.core.Words.DEFAULTS.forEach { (key, v) ->
                val t = oldWords["$key.title"]; val body = oldWords["$key.body"]
                if (t == null && body == null) return@forEach
                lists["n.$key"] = TextListBook(own = listOf(TextLine(t ?: v.second, body ?: v.third, from = "ali")), gameOff = listOf(0))
            }
            b = TextBook(lists, migrated = true)
            records.saveBlob(KEY, Protocol.json.encodeToString(TextBook.serializer(), b))
        } else if (saved == null && !b.migrated) b = b.copy(migrated = true)
        book = b
        loaded = true
    }

    fun save(records: Records, id: String, list: TextListBook) {
        val next = TextBook(book.lists + (id to list), migrated = true)
        book = next
        records.saveBlob(KEY, Protocol.json.encodeToString(TextBook.serializer(), next))
    }

    /** For tests. */
    fun reset() { book = TextBook(); loaded = false }

    /** For tests: these lists, as if read from the books. */
    fun use(b: TextBook) { book = b; loaded = true }

    fun tokensIn(text: String): List<String> = TOKEN.findAll(text).map { it.groupValues[1] }.distinct().toList()

    private fun norm(s: String) = s.replace(Regex("[\\s\\p{Punct}؟،…«»🎲☕🔥🎁🪙⏳🟢❤️🎉👑👀🏆🌙]+"), "")

    /** A line fit for [def]: within its lengths, only its own {x}, not one already there. Null when not. */
    fun check(def: TextDef, line: TextLine, existing: Collection<TextLine>): TextLine? {
        val title = if (def.twoParts) line.title.trim().replace('\n', ' ').take(def.titleMax) else ""
        val body = line.body.trim().replace('\n', ' ').take(def.bodyMax)
        if (body.isEmpty() || (def.twoParts && title.isEmpty())) return null
        if (tokensIn(title + body).any { it !in def.tokens }) return null
        val key = norm(title + "|" + body)
        if (existing.any { norm(it.title + "|" + it.body) == key }) return null
        val start = line.start.trim().takeIf { Seasons.valid(it) }.orEmpty()
        val end = line.end.trim().takeIf { Seasons.valid(it) }.orEmpty()
        return line.copy(title = title, body = body, start = if (end.isEmpty()) "" else start, end = if (start.isEmpty()) "" else end,
            days = line.days.filter { it in 1..7 }.distinct().sorted())
    }

    /**
     * New lines for [id]: the first writer that answers (Claude, then Gemini), else the
     * built-in bank. Nothing is kept; the page shows them and keeps the ones picked.
     */
    suspend fun generate(id: String, count: Int, hint: String, web: Boolean, extra: List<TextLine> = emptyList()): GenerateAnswer {
        val def = defs[id] ?: return GenerateAnswer(false, "", emptyList(), "ماكو هيج قائمة")
        val n = count.coerceIn(1, 20)
        val existing = (def.game + (book.lists[id]?.own ?: emptyList()) + extra)
        val failed = mutableListOf<String>()
        for (w in writers) {
            val got = runCatching { withContext(Dispatchers.IO) { w.write(TextAsk(def, n, hint.take(200), web, existing)) } }
                .onFailure { org.slf4j.LoggerFactory.getLogger("TextLists").warn("{} could not write: {}", w.name, it.message) }
                .getOrNull().orEmpty()
            val seen = existing.toMutableList()
            val good = got.mapNotNull { l -> check(def, l.copy(from = w.name, on = true, at = System.currentTimeMillis()), seen)?.also { seen += it } }.take(n)
            if (good.isNotEmpty()) return GenerateAnswer(true, w.name, good,
                if (failed.isEmpty()) "" else failed.joinToString("، ") + " ما جاوب، فكتبها ${w.name}")
            failed += w.name
        }
        val seen = existing.toMutableList()
        val bank = TextIdeas.FOR[id].orEmpty().shuffled()
            .mapNotNull { (t, b) -> check(def, TextLine(t, b, from = "ideas", at = System.currentTimeMillis()), seen)?.also { seen += it } }
            .take(n)
        val note = when {
            writers.isEmpty() -> "الذكاء الاصطناعي بعده مو مربوط، فهذني من بنك الأفكار اللي بالسيرفر."
            else -> failed.joinToString("، ") + " ما جاوب هسه، فهذني من بنك الأفكار."
        } + if (bank.isEmpty()) " وخلصت أفكار البنك لهاي القائمة." else ""
        return GenerateAnswer(bank.isNotEmpty(), "ideas", bank, note)
    }

    /** What the page says it writes with. */
    fun engine(): String = writers.firstOrNull()?.name ?: "ideas"

}

/** The page's calls for the lists, under /admin/api/texts, behind the same door as the rest. */
internal fun Route.adminTexts(context: AdminContext) {
    val records = context.records

    suspend fun ApplicationCall.allowed(): Boolean {
        if (context.auth.allows(this)) return true
        kotlinx.coroutines.delay(1_500)
        respondText("""{"ok":false}""", ContentType.Application.Json, HttpStatusCode.Forbidden)
        return false
    }

    suspend fun audit(what: String) {
        val list = Audit.parse(records.loadBlob(Audit.KEY))
        records.saveBlob(Audit.KEY, Audit.encode((listOf(AuditRow(System.currentTimeMillis(), what.take(200))) + list).take(300)))
    }

    get("/texts") {
        if (!call.allowed()) return@get
        // Read again each time: another server or a sleepy database at boot never hides saved lines.
        runCatching { TextLists.load(records, context.admin.settings.app.words) }
        val page = TextsPage(
            engine = TextLists.engine(),
            engines = TextLists.writers.map { it.name } + "ideas",
            lists = TextLists.all().map { d -> TextLists.book.lists[d.id].let { TextListView(d, it?.own ?: emptyList(), it?.gameOff ?: emptyList()) } },
            stats = TextStats.view(),
        )
        call.respondText(Protocol.json.encodeToString(TextsPage.serializer(), page), ContentType.Application.Json)
    }

    post("/texts/{id}") {
        if (!call.allowed()) return@post
        val def = TextLists.def(call.parameters["id"].orEmpty())
        if (def == null || !def.keeps) return@post call.respondText("""{"ok":false}""", ContentType.Application.Json)
        val sent = runCatching { Protocol.json.decodeFromString(TextListBook.serializer(), call.receiveText()) }.getOrNull()
            ?: return@post call.respondText("""{"ok":false}""", ContentType.Application.Json)
        val kept = mutableListOf<TextLine>()
        sent.own.take(300).forEach { l -> TextLists.check(def, l, def.game + kept)?.let { kept += it.copy(from = l.from.take(10).ifBlank { "ali" }) } }
        val off = sent.gameOff.filter { it in def.game.indices }.distinct().sorted()
        runCatching { TextLists.load(records, context.admin.settings.app.words) }
        val before = TextLists.book.lists[def.id]
        TextLists.save(records, def.id, TextListBook(kept, off))
        val added = kept.size - (before?.own?.size ?: 0)
        audit("الكلام: ${def.name} (${kept.size} إلك، ${def.game.size - off.size} من اللعبة شغّالة" + (if (added > 0) "، +$added" else "") + ")")
        call.respondText("""{"ok":true,"kept":${kept.size},"dropped":${sent.own.size - kept.size}}""", ContentType.Application.Json)
    }

    adminTextExtras(context)

    post("/texts/{id}/generate") {
        if (!call.allowed()) return@post
        val body = runCatching { Protocol.json.parseToJsonElement(call.receiveText()) as JsonObject }.getOrNull()
        val count = body?.get("count")?.jsonPrimitive?.intOrNull ?: 5
        val hint = body?.get("hint")?.jsonPrimitive?.content.orEmpty()
        val web = body?.get("web")?.jsonPrimitive?.booleanOrNull ?: false
        // Lines already on the page but not saved yet, so they are not written twice.
        val extra = runCatching {
            Protocol.json.decodeFromJsonElement(kotlinx.serialization.builtins.ListSerializer(TextLine.serializer()), body!!["pending"]!!)
        }.getOrDefault(emptyList())
        val answer = TextLists.generate(call.parameters["id"].orEmpty(), count, hint, web, extra.take(300))
        call.respondText(Protocol.json.encodeToString(GenerateAnswer.serializer(), answer), ContentType.Application.Json)
    }
}
