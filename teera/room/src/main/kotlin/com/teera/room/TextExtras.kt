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
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.MonthDay
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/*
 * Item 4's extras (Ali, 26 Dec): seasonal lines, which line brings players back, and phone
 * notifications sent at a day and hour he sets. (The phone preview is the page's own.)
 */

/** When a line with dates or days is on. */
object Seasons {
    private val MD = Regex("\\d{2}-\\d{2}")
    private val YMD = Regex("\\d{4}-\\d{2}-\\d{2}")

    fun valid(s: String): Boolean = when {
        MD.matches(s) -> runCatching { MonthDay.parse("--$s") }.isSuccess
        YMD.matches(s) -> runCatching { LocalDate.parse(s) }.isSuccess
        else -> false
    }

    fun seasonal(l: TextLine): Boolean = (l.start.isNotEmpty() && l.end.isNotEmpty()) || l.days.isNotEmpty()

    /** Whether [l] may go out on the Baghdad day of [now]. */
    fun today(l: TextLine, now: Long): Boolean {
        val day = Instant.ofEpochMilli(now).atZone(GameClock.ZONE).toLocalDate()
        if (l.days.isNotEmpty() && day.dayOfWeek.value !in l.days) return false
        if (l.start.isEmpty() || l.end.isEmpty()) return true
        if (YMD.matches(l.start) && YMD.matches(l.end)) {
            val a = runCatching { LocalDate.parse(l.start) }.getOrNull() ?: return true
            val b = runCatching { LocalDate.parse(l.end) }.getOrNull() ?: return true
            return !day.isBefore(a) && !day.isAfter(b)
        }
        // Every year: month-days, and a range like 12-01 to 02-28 runs over the new year.
        val a = runCatching { MonthDay.parse("--" + l.start.takeLast(5)) }.getOrNull() ?: return true
        val b = runCatching { MonthDay.parse("--" + l.end.takeLast(5)) }.getOrNull() ?: return true
        val d = MonthDay.from(day)
        return if (!a.isAfter(b)) !d.isBefore(a) && !d.isAfter(b) else !d.isBefore(a) || !d.isAfter(b)
    }
}

/** How many got a line, and how many opened the game within two hours of it. */
@Serializable
data class TextStat(val sent: Int = 0, val back: Int = 0)

object TextStats {
    const val KEY = "texts-stats"
    const val WINDOW_MS = 2 * 3600 * 1000L
    private val counts = ConcurrentHashMap<String, TextStat>()
    /** player → (the line's key, when it went), until they open the game or two hours pass. */
    private val waiting = ConcurrentHashMap<String, Pair<String, Long>>()
    @Volatile private var dirty = false
    /** Who has the game open, seen at the last look. */
    @Volatile var openNow: Set<String> = emptySet()

    /** The key of a line: its list and its words before anything is filled in. */
    fun key(list: String, title: String, body: String) = "$list\u0001$title|$body"

    /** A line of [list] went to [playerId]. Someone with the game open counts as sent, not as brought back. */
    fun sent(list: String, title: String, body: String, playerId: String, now: Long = System.currentTimeMillis()) {
        val k = key(list, title, body)
        counts.merge(k, TextStat(sent = 1)) { a, _ -> a.copy(sent = a.sent + 1) }
        if (playerId !in openNow) waiting[playerId] = k to now
        dirty = true
    }

    /** A look at who is in the game now: those a line reached in the last two hours count for it. */
    fun seen(open: Set<String>, now: Long = System.currentTimeMillis()) {
        openNow = open
        val it = waiting.entries.iterator()
        while (it.hasNext()) {
            val (player, v) = it.next().let { e -> e.key to e.value }
            val (k, at) = v
            when {
                now - at > WINDOW_MS -> it.remove()
                player in open -> { counts.merge(k, TextStat(back = 1)) { a, _ -> a.copy(back = a.back + 1) }; it.remove(); dirty = true }
            }
        }
    }

    fun view(): Map<String, Map<String, TextStat>> = counts.entries.groupBy({ it.key.substringBefore('\u0001') }, { it.key.substringAfter('\u0001') to it.value })
        .mapValues { (_, v) -> v.toMap() }

    private val SER = MapSerializer(String.serializer(), TextStat.serializer())

    suspend fun load(records: Records) {
        val saved = records.loadBlob(KEY) ?: return
        runCatching { Protocol.json.decodeFromString(SER, saved) }.getOrNull()?.forEach { (k, v) -> counts.merge(k, v) { a, b -> TextStat(maxOf(a.sent, b.sent), maxOf(a.back, b.back)) } }
    }

    fun save(records: Records) {
        if (!dirty) return
        dirty = false
        records.saveBlob(KEY, Protocol.json.encodeToString(SER, counts.toMap()))
    }

    /** For tests. */
    fun reset() { counts.clear(); waiting.clear(); openNow = emptySet(); dirty = false }

    /** Every minute: who came back, and the counts kept in the books. */
    fun start(scope: CoroutineScope, records: Records, open: () -> Set<String>) = scope.launch(Dispatchers.IO) {
        runCatching { load(records) }
        while (isActive) {
            runCatching { seen(open()); save(records) }
            delay(60_000)
        }
    }
}

/** A phone notification to everyone, at a day and hour set on the page. */
@Serializable
data class ScheduledPush(
    val id: String,
    val at: Long,
    val title: String,
    val body: String,
    val made: Long = 0,
    /** waiting, sent, cancelled or missed (the server was asleep more than two hours past its time). */
    val state: String = "waiting",
    val reached: Int = 0,
)

object PushSchedule {
    const val KEY = "push-schedule"
    const val LATE_MS = 2 * 3600 * 1000L
    private val SER = ListSerializer(ScheduledPush.serializer())
    @Volatile var all: List<ScheduledPush> = emptyList()
        private set

    suspend fun load(records: Records) {
        all = records.loadBlob(KEY)?.let { runCatching { Protocol.json.decodeFromString(SER, it) }.getOrNull() } ?: all
    }

    private fun save(records: Records, next: List<ScheduledPush>) {
        // The waiting ones and the last 20 that ended.
        val (open, ended) = next.partition { it.state == "waiting" }
        all = open.sortedBy { it.at } + ended.sortedByDescending { it.at }.take(20)
        records.saveBlob(KEY, Protocol.json.encodeToString(SER, all))
    }

    fun add(records: Records, p: ScheduledPush) = save(records, all + p)

    fun cancel(records: Records, id: String): Boolean {
        val p = all.firstOrNull { it.id == id && it.state == "waiting" } ?: return false
        save(records, all.map { if (it.id == id) it.copy(state = "cancelled") else it })
        return p.state == "waiting"
    }

    /** Sends what is due, to everyone who can get notifications and is not barred. */
    suspend fun round(records: Records, pusher: Pusher, banned: (String) -> Boolean, now: Long = System.currentTimeMillis()): Int {
        val due = all.filter { it.state == "waiting" && it.at <= now }
        if (due.isEmpty()) return 0
        var sent = 0
        val done = due.associate { p ->
            if (now - p.at > LATE_MS) p.id to p.copy(state = "missed")
            else {
                val everyone = records.pushable().filter { !banned(it) }
                everyone.forEach { pusher.notify(it, p.title, p.body, mapOf("kind" to "admin")) }
                everyone.forEach { records.track(Tallies.PUSHED, "admin", it) }
                sent++
                p.id to p.copy(state = "sent", reached = everyone.size)
            }
        }
        save(records, all.map { done[it.id] ?: it })
        val list = Audit.parse(records.loadBlob(Audit.KEY))
        val rows = done.values.map { AuditRow(now, (if (it.state == "sent") "إشعار مجدول وصل (${it.reached}): " else "إشعار مجدول فات وقته وما انرسل: ") + it.title) }
        records.saveBlob(Audit.KEY, Audit.encode((rows + list).take(300)))
        return sent
    }

    fun start(scope: CoroutineScope, records: Records, pusher: Pusher, banned: (String) -> Boolean) = scope.launch(Dispatchers.IO) {
        runCatching { load(records) }
        while (isActive) {
            runCatching { round(records, pusher, banned) }
            delay(30_000)
        }
    }
}

/** The page's calls for the extras, mounted with the lists' own (same door). */
internal fun Route.adminTextExtras(context: AdminContext) {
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

    get("/pushes") {
        if (!call.allowed()) return@get
        runCatching { PushSchedule.load(records) }
        call.respondText(Protocol.json.encodeToString(ListSerializer(ScheduledPush.serializer()), PushSchedule.all), ContentType.Application.Json)
    }

    post("/pushes") {
        if (!call.allowed()) return@post
        val body = runCatching { Protocol.json.parseToJsonElement(call.receiveText()) as JsonObject }.getOrNull()
        val title = body?.get("title")?.jsonPrimitive?.content?.trim()?.take(60).orEmpty()
        val words = body?.get("body")?.jsonPrimitive?.content?.trim()?.take(200).orEmpty()
        // The page sends Baghdad's clock, as on the hours elsewhere: "2026-12-27T21:00".
        val at = runCatching { LocalDateTime.parse(body!!["at"]!!.jsonPrimitive.content).atZone(GameClock.ZONE).toInstant().toEpochMilli() }.getOrNull()
        val now = System.currentTimeMillis()
        if (title.isEmpty() || words.isEmpty() || at == null || at < now - 60_000 || at > now + 60L * 24 * 3600 * 1000)
            return@post call.respondText("""{"ok":false}""", ContentType.Application.Json)
        runCatching { PushSchedule.load(records) }
        val p = ScheduledPush(java.util.UUID.randomUUID().toString().take(8), at, title, words, now)
        PushSchedule.add(records, p)
        audit("إشعار مجدول: $title")
        call.respondText("""{"ok":true,"id":"${p.id}"}""", ContentType.Application.Json)
    }

    post("/pushes/{id}/cancel") {
        if (!call.allowed()) return@post
        runCatching { PushSchedule.load(records) }
        val p = PushSchedule.all.firstOrNull { it.id == call.parameters["id"] }
        val ok = p != null && PushSchedule.cancel(records, p.id)
        if (ok) audit("لغيت إشعار مجدول: ${p!!.title}")
        call.respondText("""{"ok":$ok}""", ContentType.Application.Json)
    }
}
