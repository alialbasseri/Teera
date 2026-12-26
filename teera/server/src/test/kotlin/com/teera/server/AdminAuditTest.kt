package com.teera.server

import com.teera.core.AppConfig
import com.teera.core.Protocol
import com.teera.room.AdminSettings
import com.teera.room.Audit
import com.teera.room.AuditRow
import com.teera.room.gameServer
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.serialization.builtins.ListSerializer
import org.h2.jdbcx.JdbcDataSource

/** The audit log (Ali, 24 Dec): every change in Arabic, old and new, who, and an undo. */
class AdminAuditTest {
    private val key = "secret123"

    private fun books() = SqlRecords(
        JdbcDataSource().apply { setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1") },
    )

    @Test
    fun `a change reads in Arabic with its old and new value`() {
        val before = AdminSettings(app = AppConfig())
        val after = before.copy(
            remindersOn = false,
            app = before.app.copy(
                adsOn = true,
                economy = before.app.economy.copy(adDinars = 150),
                testers = before.app.testers.copy(mode = "banner", groupUrl = "https://groups.google.com/g/teera"),
            ),
        )
        val changes = Audit.diff(before, after).associateBy { it.key }
        assertEquals(setOf("remindersOn", "adsOn", "economy", "testers"), changes.keys)
        assertEquals("التذكيرات: من شغّال لـ طافي", changes.getValue("remindersOn").lines.single())
        assertEquals("دنانير إعلان المكافأة: من 100 لـ 150", changes.getValue("economy").lines.single())
        val testers = changes.getValue("testers").lines
        assertTrue("شلون تطلع: من طافية لـ كارت يتسكر" in testers, testers.toString())
        assertTrue(testers.any { it.startsWith("رابط مجموعة Google: من فارغ لـ «https://groups.google.com") }, testers.toString())
        assertEquals("الإعدادات: التذكيرات، إعلانات جوجل (AdMob)، الدنانير والمهام والدوري، دعوة المختبرين",
            Audit.summary(Audit.diff(before, after)))
        // Put back, it is the old settings again.
        assertEquals(before, Audit.restore(after, changes.values.toList()))
    }

    @Test
    fun `only the newest rows keep what an undo needs`() {
        val change = Audit.diff(AdminSettings(), AdminSettings(remindersOn = false))
        val rows = (0 until 60).map { AuditRow(at = 1000L - it, what = "x", changes = change) }
        val kept = Audit.trim(rows)
        assertEquals(Audit.UNDO_ROWS, kept.count { r -> r.changes.any { it.before != null } })
        assertTrue(kept.last().changes.single().lines.isNotEmpty(), "the words stay when the undo data goes")
    }

    @Test
    fun `a saved change can be undone from the log, and says when it changed again since`() = testApplication {
        val books = books()
        application { gameServer(records = books, adminKey = key) }
        fun log(text: String) = Protocol.json.decodeFromString(ListSerializer(AuditRow.serializer()), text)

        client.post("/admin/api/settings") { header("X-Admin-Key", key); setBody("""{"minAppVersion":25,"remindersOn":true}""") }
        books.flush() // the log is written in the background
        val first = log(client.get("/admin/api/audit") { header("X-Admin-Key", key) }.bodyAsText()).first()
        assertEquals("الإعدادات: أقل نسخة أندرويد (الإعدادات)", first.what)
        assertEquals("ADMIN_KEY", first.who)
        assertEquals("أقل نسخة أندرويد (الإعدادات): من 0 لـ 25", first.changes.single().lines.single())

        // Changed again after: the undo asks first, then goes on when told.
        client.post("/admin/api/settings") { header("X-Admin-Key", key); setBody("""{"minAppVersion":30,"remindersOn":true}""") }
        books.flush() // the log is written in the background
        val asked = client.post("/admin/api/audit/undo") { header("X-Admin-Key", key); setBody("""{"at":${first.at}}""") }.bodyAsText()
        assertTrue("\"why\":\"moved\"" in asked && "أقل نسخة أندرويد" in asked, asked)
        val done = client.post("/admin/api/audit/undo") { header("X-Admin-Key", key); setBody("""{"at":"${first.at}","force":true}""") }.bodyAsText()
        assertTrue("\"ok\":true" in done, done)
        books.flush()
        assertEquals("0", books.loadSettings()["minAppVersion"])

        val rows = log(client.get("/admin/api/audit") { header("X-Admin-Key", key) }.bodyAsText())
        val undo = rows.first()
        assertEquals(first.at, undo.undoOf)
        assertTrue(undo.what.startsWith("تراجع عن تغيير"), undo.what)
        assertEquals("أقل نسخة أندرويد (الإعدادات): من 30 لـ 0", undo.changes.single().lines.single())
        assertNotNull(rows.firstOrNull { it.at == first.at && it.undoneAt > 0 }, "the first row shows it was undone")
        // Undone once is enough.
        val again = client.post("/admin/api/audit/undo") { header("X-Admin-Key", key); setBody("""{"at":${first.at},"force":true}""") }.bodyAsText()
        assertFalse("\"ok\":true" in again)
    }

    @Test
    fun `messages and marks are in the log too`() = testApplication {
        val books = books()
        application { gameServer(records = books, adminKey = key) }
        client.post("/admin/api/announce") { header("X-Admin-Key", key); setBody("""{"text":"بطولة الجمعة"}""") }
        books.flush() // the log is written in the background; wait for it like the other tests
        val rows = Protocol.json.decodeFromString(ListSerializer(AuditRow.serializer()),
            client.get("/admin/api/audit") { header("X-Admin-Key", key) }.bodyAsText())
        assertTrue(rows.any { it.what.startsWith("رسالة داخل اللعبة") && "بطولة الجمعة" in it.what }, rows.toString())
    }
}
