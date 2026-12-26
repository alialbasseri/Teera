package com.teera.server

import com.teera.room.PushSchedule
import com.teera.room.Pusher
import com.teera.room.ScheduledPush
import com.teera.room.Seasons
import com.teera.room.TextBook
import com.teera.room.TextLine
import com.teera.room.TextListBook
import com.teera.room.TextLists
import com.teera.room.TextStats
import com.teera.room.gameServer
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.h2.jdbcx.JdbcDataSource

/** Item 4's extras: seasonal lines, which line brings players back, notifications at a set hour. */
class TextExtrasTest {
    private val key = "secret123"
    private val baghdad = ZoneId.of("Asia/Baghdad")
    private fun at(s: String) = LocalDateTime.parse(s).atZone(baghdad).toInstant().toEpochMilli()
    private fun books() = SqlRecords(JdbcDataSource().apply { setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1") })

    @BeforeTest fun setUp() { ReminderLines.register(); TextLists.reset(); TextStats.reset() }
    @AfterTest fun tearDown() { TextLists.reset(); TextStats.reset() }

    @Test
    fun `a seasonal line is on only between its dates or on its days`() {
        val winter = TextLine("شتا", "برد", start = "12-01", end = "02-28")
        assertTrue(Seasons.today(winter, at("2026-12-26T10:00")))
        assertTrue(Seasons.today(winter, at("2027-01-15T10:00")))
        assertFalse(Seasons.today(winter, at("2027-03-05T10:00")))
        val ramadan = TextLine("رمضان", "كريم", start = "2027-02-08", end = "2027-03-09")
        assertTrue(Seasons.today(ramadan, at("2027-02-20T22:00")))
        assertFalse(Seasons.today(ramadan, at("2028-02-20T22:00")))
        val friday = TextLine("جمعة", "طيرة", days = listOf(5))
        assertTrue(Seasons.today(friday, at("2026-12-25T21:00")))   // a Friday
        assertFalse(Seasons.today(friday, at("2026-12-26T21:00")))
        // Baghdad's day: 23:30 on Thursday UTC is already Friday there.
        assertTrue(Seasons.today(friday, LocalDateTime.parse("2026-12-24T23:30").atZone(ZoneId.of("UTC")).toInstant().toEpochMilli()))
    }

    @Test
    fun `reminders give a seasonal line every other time, and never out of season`() {
        TextLists.use(TextBook(mapOf("rem.lines" to TextListBook(listOf(TextLine("{name}، شتا الطيرة", "البرد برا والچاي حار", start = "12-01", end = "02-28")))), migrated = true))
        val inWinter = (0 until 10).map { ReminderLines.pickLine("p1", it, "علي", null, null, 0, at("2026-12-26T18:00")) }
        assertEquals(5, inWinter.count { it.words.first == "علي، شتا الطيرة" })
        val inSpring = (0 until 10).map { ReminderLines.pickLine("p1", it, "علي", null, null, 0, at("2027-04-10T18:00")) }
        assertEquals(0, inSpring.count { it.words.first == "علي، شتا الطيرة" })
    }

    @Test
    fun `a line counts as bringing a player back when they open the game within two hours`() {
        val t0 = 1_000_000L
        TextStats.sent("rem.lines", "يلا نلعب 🎲", "تعال", "p1", t0)
        TextStats.sent("rem.lines", "يلا نلعب 🎲", "تعال", "p2", t0)
        TextStats.seen(setOf("p3"), t0 + 60_000)            // someone else is in; already open counts as sent only
        TextStats.sent("rem.lines", "يلا نلعب 🎲", "تعال", "p3", t0 + 60_000)
        TextStats.seen(setOf("p1", "p3"), t0 + 30 * 60_000) // p1 came back
        TextStats.seen(setOf("p2"), t0 + 3 * 3600_000)      // p2 too late
        val stat = TextStats.view()["rem.lines"]!!["يلا نلعب 🎲|تعال"]!!
        assertEquals(3, stat.sent)
        assertEquals(1, stat.back)
    }

    @Test
    fun `notifications are counted for the line that went`() {
        val sent = mutableListOf<Pair<String, String>>()
        val inner = object : Pusher { override fun notify(playerId: String, title: String, body: String, data: Map<String, String>) { sent += title to body } }
        val gate = com.teera.room.NotifyGate(inner, com.teera.room.Records.NONE, kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined))
        gate.notify("p9", "x", "y", mapOf("kind" to "gift", "say" to "gift", "w_name" to "علي", "w_n" to "5"))
        Thread.sleep(200)
        assertEquals(1, sent.size)
        assertEquals(1, TextStats.view()["n.gift"]!!.values.sumOf { it.sent })
    }

    @Test
    fun `a push set for an hour goes out then, once, and a late one is missed`() = runBlocking {
        val blobs = java.util.concurrent.ConcurrentHashMap<String, String>()
        val books = object : com.teera.room.Records {
            override suspend fun pushable() = listOf("p1", "p2")
            override suspend fun loadBlob(key: String) = blobs[key]
            override fun saveBlob(key: String, value: String) { blobs[key] = value }
        }
        val got = mutableListOf<String>()
        val pusher = object : Pusher { override fun notify(playerId: String, title: String, body: String, data: Map<String, String>) { got += "$playerId:$title" } }
        val banned = { id: String -> id == "p2" }
        PushSchedule.add(books, ScheduledPush("a", at("2026-12-27T21:00"), "بطولة الليلة", "الساعة 9"))
        PushSchedule.add(books, ScheduledPush("b", at("2026-12-27T08:00"), "قديم", "فات"))
        assertEquals(0, PushSchedule.round(books, pusher, banned, at("2026-12-27T20:59")))
        assertEquals(1, PushSchedule.round(books, pusher, banned, at("2026-12-27T21:00:30")))
        assertEquals(0, PushSchedule.round(books, pusher, banned, at("2026-12-27T21:01")))
        assertEquals(listOf("p1:بطولة الليلة"), got)
        assertEquals("sent", PushSchedule.all.first { it.id == "a" }.state)
        assertEquals("missed", PushSchedule.all.first { it.id == "b" }.state)
    }

    @Test
    fun `the page schedules, lists and cancels a push`() = testApplication {
        application { gameServer(records = books(), adminKey = key) }
        assertEquals(403, client.get("/admin/api/pushes").status.value)
        val soon = LocalDateTime.now(baghdad).plusHours(3).withSecond(0).withNano(0).toString()
        val made = Json.parseToJsonElement(client.post("/admin/api/pushes") { header("X-Admin-Key", key); setBody("""{"at":"$soon","title":"جمعة طيرة","body":"تعالوا"}""") }.bodyAsText()).jsonObject
        assertTrue(made["ok"]!!.jsonPrimitive.boolean)
        val past = LocalDateTime.now(baghdad).minusHours(3).toString()
        assertEquals("""{"ok":false}""", client.post("/admin/api/pushes") { header("X-Admin-Key", key); setBody("""{"at":"$past","title":"x","body":"y"}""") }.bodyAsText())
        val id = made["id"]!!.jsonPrimitive.content
        val list = Json.parseToJsonElement(client.get("/admin/api/pushes") { header("X-Admin-Key", key) }.bodyAsText()).jsonArray
        assertTrue(list.any { it.jsonObject["id"]!!.jsonPrimitive.content == id && it.jsonObject["state"]!!.jsonPrimitive.content == "waiting" })
        assertEquals("""{"ok":true}""", client.post("/admin/api/pushes/$id/cancel") { header("X-Admin-Key", key) }.bodyAsText())
        assertEquals("""{"ok":false}""", client.post("/admin/api/pushes/$id/cancel") { header("X-Admin-Key", key) }.bodyAsText())
    }

    @Test
    fun `seasonal dates and days are kept when saved, bad ones dropped`() {
        val def = TextLists.def("rem.lines")!!
        val l = TextLists.check(def, TextLine("شتا", "برد", start = "12-01", end = "02-28", days = listOf(5, 9, 5)), emptyList())!!
        assertEquals(listOf("12-01", "02-28", listOf(5)), listOf(l.start, l.end, l.days))
        val bad = TextLists.check(def, TextLine("شتا2", "برد2", start = "13-40", end = "02-28"), emptyList())!!
        assertEquals("" to "", bad.start to bad.end)
    }
}
