package com.teera.server

import com.teera.core.ClientMessage
import com.teera.core.HouseAd
import com.teera.core.HouseKinds
import com.teera.core.Protocol
import com.teera.core.ServerMessage
import com.teera.room.AdminOverview
import com.teera.room.AdminSettings
import com.teera.room.AppSettings
import com.teera.room.HouseAds
import com.teera.room.LiveNow
import com.teera.room.adminPage
import com.teera.room.gameServer
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import io.ktor.websocket.send
import java.io.File
import java.util.Base64
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.withTimeout
import org.h2.jdbcx.JdbcDataSource

/** Item 26: Silencer and TechVision ads: the designs a saved list gets, an uploaded video, and the page. */
class HouseAdsItem26Test {
    private val key = "secret123"
    private fun books() = SqlRecords(JdbcDataSource().apply { setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1") })

    private suspend fun io.ktor.client.plugins.websocket.DefaultClientWebSocketSession.say(message: ClientMessage) = send(Protocol.encode(message))
    private suspend inline fun <reified T : ServerMessage> io.ktor.client.plugins.websocket.DefaultClientWebSocketSession.await(
        crossinline accept: (T) -> Boolean = { true },
    ): T = withTimeout(10_000) {
        while (true) {
            val frame = incoming.receive() as? Frame.Text ?: continue
            val message = Protocol.decodeServer(frame.readText())
            if (message is T && accept(message)) return@withTimeout message
        }
        @Suppress("UNREACHABLE_CODE") error("unreachable")
    }

    /** Two tiny JPEG frames packed as the page packs them. */
    private fun pack(): ByteArray {
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3, 0xFF.toByte(), 0xD9.toByte())
        val out = java.io.ByteArrayOutputStream()
        out.write("TEAD".toByteArray()); out.write(byteArrayOf(0, 8, 0, 2, 0, 0))
        repeat(2) { out.write(byteArrayOf(0, 0, 0, jpeg.size.toByte())); out.write(jpeg) }
        return out.toByteArray()
    }

    @Test
    fun `a list saved before item 26 gets the Silencer on Android only and the TechVision designs`() {
        val before = """{"houseAds":[{"id":"silencer","name":"Messenger Silencer","kind":"builtin:silencer","link":"https://silencer.techvisi0n.com","weight":2},
            {"id":"invite","kind":"builtin:invite"}]}"""
        val app = AppSettings.parse(before)
        assertEquals(setOf("android"), app.houseAds.first { it.id == "silencer" }.platforms)
        assertEquals(2, app.houseAds.first { it.id == "silencer" }.weight)
        assertTrue(app.houseAds.any { it.id == "tv-poster" && it.platforms.isEmpty() })
        assertTrue(app.houseAds.count { it.campaign == "techvision" } >= 5 && app.houseAds.count { it.campaign == "silencer" } >= 3, "several designs each")
        // Saved again as the page sends it back, it stays as it is (the developer's deletions hold).
        val again = AppSettings.parse(AppSettings.encode(app.copy(houseAds = app.houseAds.filter { it.id != "tv-card" })))
        assertFalse(again.houseAds.any { it.id == "tv-card" })
    }

    /** The same with its sound after the frames: "AUD1", the length, a tiny WAV. */
    private fun packWithSound(): ByteArray {
        val wav = "RIFF".toByteArray() + ByteArray(60)
        return pack() + "AUD1".toByteArray() + byteArrayOf(0, 0, 0, wav.size.toByte()) + wav
    }

    @Test
    fun `the packed video checks its frames`() {
        assertTrue(HouseAds.isVideoPack(pack()))
        assertTrue(HouseAds.isVideoPack(packWithSound()), "with its sound")
        assertFalse(HouseAds.isVideoPack(packWithSound().copyOf(packWithSound().size - 3)), "sound cut short")
        assertFalse(HouseAds.isVideoPack(pack() + "JUNK".toByteArray()), "something else after the frames")
        assertFalse(HouseAds.isVideoPack(pack().copyOf(pack().size - 1)), "cut short")
        assertFalse(HouseAds.isVideoPack("TEAD and some words".toByteArray()))
        assertEquals(HouseKinds.VIDEO, HouseAds.clean(listOf(HouseAd("v1", kind = "video", campaign = "TechVision!", media = 9))).single().kind)
        assertEquals("techvision", HouseAds.clean(listOf(HouseAd("v1", campaign = "techvision"))).single().campaign)
    }

    @Test
    fun `an uploaded video reaches the app by its id`() = testApplication {
        val books = books()
        application { gameServer(records = books, adminKey = key) }
        val video = Base64.getEncoder().encodeToString(pack())
        assertTrue(client.post("/admin/api/housead/tv-video/video") { header("X-Admin-Key", key); setBody("""{"video":"$video"}""") }.bodyAsText().contains("true"))
        assertTrue(client.post("/admin/api/housead/tv-video/video") { header("X-Admin-Key", key); setBody("""{"video":"bm90IGEgdmlkZW8="}""") }.bodyAsText().contains("false"), "not a video")
        assertTrue(client.post("/admin/api/housead/tv-video/video") { setBody("""{"video":"$video"}""") }.bodyAsText().let { "true" !in it }, "only the developer")
        books.flush()
        val ws = createClient { install(WebSockets) }
        val ali = ws.webSocketSession("/ws")
        ali.say(ClientMessage.Hello("Ali", playerId = "ali", appVersion = 99, region = "iq"))
        val config = ali.await<ServerMessage.Config>().config
        assertTrue(config.houseAds.any { it.id == "tv-poster" })
        ali.say(ClientMessage.AskHouseAd("tv-video"))
        assertEquals(video, ali.await<ServerMessage.HouseAdPicture>().picture)
        val audit = client.get("/admin/api/audit") { header("X-Admin-Key", key) }.bodyAsText()
        assertTrue("فيديو إعلان: tv-video" in audit)
    }

    @Test
    fun `the ads page draws the campaigns with their devices`() {
        fun write(name: String, app: com.teera.core.AppConfig) {
            val page = adminPage(AdminOverview(LiveNow(online = 6, rooms = 2, playing = 1, watchers = 2, peakToday = 9), null, AdminSettings(app = app)))
            val opened = page.replaceFirst(
                "<head>",
                "<head><script>try{sessionStorage.setItem('teera-admin-page','ads')}catch(e){}" +
                    "addEventListener('load',function(){setTimeout(function(){var h=document.getElementById('hadList');if(!h)return;var c=h.closest('.card');c.parentNode.insertBefore(c,c.parentNode.firstChild);window.scrollTo(0,0);},1500)});</script>",
            )
            File("build/$name.html").writeText(opened)
        }
        val fresh = AppSettings.parse("")
        write("admin-house-new", fresh)
        // After Ali uploads the pack's video and two pictures.
        val uploaded = fresh.copy(
            houseAds = fresh.houseAds.map { if (it.uploaded) it.copy(media = 1_766_700_000_000) else it },
            houseBoost = mapOf("tv-poster" to 1.4f, "tv-card" to 0.7f, "silencer-poster" to 1.2f),
        )
        write("admin-house-uploaded", uploaded)
        val page = File("../room/src/main/resources/admin/index.html").readText()
        assertTrue("data-cplat" in page && "videoToPack" in page && "/video\"" in page)
    }
}
