package com.teera.server

import com.teera.room.NotifyGate
import com.teera.room.Pusher
import com.teera.room.TextAsk
import com.teera.room.TextLine
import com.teera.room.TextListBook
import com.teera.room.TextLists
import com.teera.room.TextWriter
import com.teera.room.gameServer
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.h2.jdbcx.JdbcDataSource

/** Item 4: the admin page's lists of words, kept and used, and «ولّد». */
class TextListsTest {
    private val key = "secret123"

    private fun books() = SqlRecords(
        JdbcDataSource().apply { setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1") },
    )

    @BeforeTest fun setUp() { ReminderLines.register(); TextLists.reset(); TextLists.writers = emptyList() }
    @AfterTest fun tearDown() { TextLists.reset(); TextLists.writers = emptyList() }

    @Test
    fun `every list the players see is on the page, with the game's own lines`() = testApplication {
        application { gameServer(records = books(), adminKey = key) }
        assertEquals(403, client.get("/admin/api/texts").status.value)
        val page = Json.parseToJsonElement(client.get("/admin/api/texts") { header("X-Admin-Key", key) }.bodyAsText()).jsonObject
        assertEquals("ideas", page["engine"]!!.jsonPrimitive.content)
        val ids = page["lists"]!!.jsonArray.map { it.jsonObject["def"]!!.jsonObject["id"]!!.jsonPrimitive.content }
        com.teera.core.Words.DEFAULTS.keys.forEach { assertTrue("n.$it" in ids, it) }
        listOf("rem.lines", "rem.title", "rem.rank", "rem.live", "page.announce", "page.push", "page.testers", "page.move").forEach { assertTrue(it in ids, it) }
        val lines = page["lists"]!!.jsonArray.first { it.jsonObject["def"]!!.jsonObject["id"]!!.jsonPrimitive.content == "rem.lines" }
        assertEquals(ReminderLines.LINES.size, lines.jsonObject["def"]!!.jsonObject["game"]!!.jsonArray.size)
    }

    @Test
    fun `own lines are kept, bad ones dropped, and the game's can be switched off`() = testApplication {
        val books = books()
        application { gameServer(records = books, adminKey = key) }
        val body = """{"own":[{"title":"يلا {name}","body":"الطاولة تنطرك"},{"title":"خطأ","body":"{nobody} مو موجود"},{"title":"يلا نلعب 🎲","body":"الطاولة فاضية والچاي حاضر، تعال"}],"gameOff":[0,1,999]}"""
        val answer = Json.parseToJsonElement(client.post("/admin/api/texts/rem.lines") { header("X-Admin-Key", key); setBody(body) }.bodyAsText()).jsonObject
        assertTrue(answer["ok"]!!.jsonPrimitive.boolean)
        assertEquals(1, answer["kept"]!!.jsonPrimitive.int)
        assertEquals(2, answer["dropped"]!!.jsonPrimitive.int)
        // Saved in the books, and read back after a restart.
        TextLists.reset()
        runBlocking { TextLists.load(books) }
        val live = TextLists.live("rem.lines")
        assertEquals(ReminderLines.LINES.size - 2 + 1, live.size)
        assertTrue(live.any { it.title == "يلا {name}" })
        assertTrue(live.none { it.title == ReminderLines.LINES[0].first })
        // A list the page may only fill a box from keeps nothing.
        assertEquals("""{"ok":false}""", client.post("/admin/api/texts/page.testers") { header("X-Admin-Key", key); setBody("""{"own":[{"body":"x"}]}""") }.bodyAsText())
    }

    @Test
    fun `generate with no AI set up draws new lines from the built-in bank`() = testApplication {
        application { gameServer(records = books(), adminKey = key) }
        val answer = Json.parseToJsonElement(client.post("/admin/api/texts/rem.lines/generate") { header("X-Admin-Key", key); setBody("""{"count":5}""") }.bodyAsText()).jsonObject
        assertEquals("ideas", answer["engine"]!!.jsonPrimitive.content)
        val lines = answer["lines"]!!.jsonArray
        assertEquals(5, lines.size)
        val games = ReminderLines.LINES.map { it.second }.toSet()
        lines.forEach { assertTrue(it.jsonObject["body"]!!.jsonPrimitive.content !in games) }
    }

    @Test
    fun `a writer's lines are checked, and when it fails the next one answers`() {
        val broken = object : TextWriter {
            override val name = "claude"
            override fun write(ask: TextAsk): List<TextLine> = error("no key")
        }
        val good = object : TextWriter {
            override val name = "gemini"
            override fun write(ask: TextAsk) = listOf(
                TextLine("شكو {name}؟", "تعال العب"), TextLine("", "بلا عنوان"), TextLine("{rank} غلط", "ما يصير هنا"),
                TextLine("يلا نلعب 🎲", "الطاولة فاضية والچاي حاضر، تعال"), TextLine("وينك {name}", "الربع ينطرون"),
            )
        }
        TextLists.writers = listOf(broken, good)
        val answer = runBlocking { TextLists.generate("rem.lines", 5, "", false) }
        assertEquals("gemini", answer.engine)
        assertEquals(listOf("شكو {name}؟", "وينك {name}"), answer.lines.map { it.title })
        assertTrue(answer.note.contains("claude"))
    }

    @Test
    fun `notifications pick from the page's list, and never send a brace`() {
        val gate = NotifyGate(Pusher.NONE, com.teera.room.Records.NONE, kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined))
        // Untouched list: the game's own words stand.
        assertEquals("a" to "b", gate.say("a", "b", mapOf("say" to "gift", "w_name" to "Ali", "w_n" to "50")))
        TextLists.use(com.teera.room.TextBook(mapOf("n.gift" to TextListBook(listOf(TextLine("{name} دزلك هدية", "وصلتك {n} دينار 🎁")), gameOff = listOf(0))), migrated = true))
        assertEquals("Ali دزلك هدية" to "وصلتك 50 دينار 🎁", gate.say("a", "b", mapOf("say" to "gift", "w_name" to "Ali", "w_n" to "50")))
        // A value missing: the game's own words, not «{n}».
        assertEquals("a" to "b", gate.say("a", "b", mapOf("say" to "gift", "w_name" to "Ali")))
    }

    @Test
    fun `the old one-line words of the messages page move into the lists once`() = runBlocking {
        val records = books()
        TextLists.load(records, mapOf("turn.body" to "ارجع بسرعة"))
        val live = TextLists.live("n.turn")
        assertEquals(1, live.size)
        assertEquals("دورك بطيرة!" to "ارجع بسرعة", live[0].title to live[0].body)
        // The books write in the background: wait for it, as a restart would.
        repeat(50) { if (records.loadBlob(TextLists.KEY) == null) kotlinx.coroutines.delay(100) }
        TextLists.reset()
        TextLists.load(records, mapOf("turn.body" to "شي ثاني"))
        assertEquals("ارجع بسرعة", TextLists.live("n.turn")[0].body)
    }

    @Test
    fun `reminders use the page's lines, with every placeholder filled`() {
        TextLists.use(com.teera.room.TextBook(mapOf(
                    "rem.lines" to TextListBook(listOf(TextLine("{name} تعال", "الطاولة تنطرك")), gameOff = ReminderLines.LINES.indices.toList()),
                    "rem.rank" to TextListBook(listOf(TextLine("المركز {rank}", "{name} اصعد")), gameOff = ReminderLines.RANK.indices.toList()),
                ), migrated = true))
        assertEquals("علي تعال" to "الطاولة تنطرك", ReminderLines.pick("p1", 0, "علي حسن", null, null, 0).second)
        assertEquals("المركز 3" to "علي اصعد", ReminderLines.pick("p1", 4, "علي", null, 3, 0).second)
        assertNull(Regex("\\{").find(ReminderLines.pick("p1", 7, "علي", null, null, 0).second.toString()))
    }
}
