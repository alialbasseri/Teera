package com.teera.server

import com.teera.core.CallMode
import com.teera.core.ClientMessage
import com.teera.core.Protocol
import com.teera.core.ServerMessage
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
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.withTimeout
import org.h2.jdbcx.JdbcDataSource

/** What the store release sets from the admin page reaches the apps, and is counted, without an update. */
class StoreReleaseAdminTest {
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

    // A one-pixel PNG.
    private val png = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="

    @Test
    fun `the tester call, a house ad and its picture reach the app, and taps are counted`() = testApplication {
        val books = books()
        application { gameServer(records = books, adminKey = key) }
        val settings = """{"minAppVersion":0,"remindersOn":true,"app":{
            "testers":{"mode":"banner","androidUrl":"https://play.google.com/apps/testing/com.teera.app","iosUrl":"http://not-https.example"},
            "houseAds":[{"id":"shop1","name":"المتجر","kind":"image","link":"https://techvisi0n.com","weight":3,"spots":["between","home","nowhere"]}],
            "minBuilds":{"android":40,"ios":7,"windows":0},
            "words":{"turn.title":"يلا دورك","not.a.key":"x"}}}"""
        assertTrue(client.post("/admin/api/settings") { header("X-Admin-Key", key); setBody(settings) }.bodyAsText().contains("true"))
        assertTrue(client.post("/admin/api/housead/shop1/picture") { header("X-Admin-Key", key); setBody("""{"picture":"data:image/png;base64,$png"}""") }.bodyAsText().contains("true"))
        assertTrue(client.post("/admin/api/housead/shop1/picture") { header("X-Admin-Key", key); setBody("""{"picture":"bm90IGEgcGljdHVyZQ=="}""") }.bodyAsText().contains("false"), "not a picture")
        books.flush()

        val ws = createClient { install(WebSockets) }
        val ali = ws.webSocketSession("/ws")
        ali.say(ClientMessage.Hello("Ali", playerId = "ali", appVersion = 99, region = "iq"))
        val config = ali.await<ServerMessage.Config>().config
        assertEquals(CallMode.BANNER, config.testers.mode)
        assertEquals("https://play.google.com/apps/testing/com.teera.app", config.testers.androidUrl)
        assertEquals("", config.testers.iosUrl, "only https links reach the apps")
        val ad = config.houseAds.single()
        assertEquals(setOf("between", "home"), ad.spots)
        assertEquals(40, config.minBuilds.android)
        assertEquals(mapOf("turn.title" to "يلا دورك"), config.words)

        ali.say(ClientMessage.AskHouseAd("shop1"))
        assertEquals(png, ali.await<ServerMessage.HouseAdPicture>().picture)
        ali.say(ClientMessage.Tapped("tester", "click"))
        ali.say(ClientMessage.Tapped("house:shop1", "seen"))
        ali.say(ClientMessage.Tapped("<script>", "click"))
        kotlinx.coroutines.delay(300)
        books.flush()
        val tallies = books.tallies(2)
        assertTrue(tallies.any { it.name == "tap" && it.dim == "tester|click" && it.people == 1 })
        assertTrue(tallies.any { it.name == "tap" && it.dim == "house:shop1|seen" })
        assertTrue(tallies.none { it.dim.contains("script") }, "only taps the page counts")
        assertTrue(tallies.any { it.name == "region" && it.dim == "IQ" })

        val audit = client.get("/admin/api/audit") { header("X-Admin-Key", key) }.bodyAsText()
        assertTrue("صورة إعلان: shop1" in audit && "الإعدادات" in audit)
        val summary = client.get("/admin/api/summary") { header("X-Admin-Key", key) }.bodyAsText()
        assertTrue("headline" in summary)

        // Deleting the account deletes its counts.
        books.deletePlayer("ali")
        books.flush()
        assertTrue(books.tallies(2).isEmpty())
    }

    @Test
    fun `a photo goes with the player to a phone that does not have it (point 9)`() = testApplication {
        val books = books()
        application { gameServer(records = books, adminKey = key) }
        val ws = createClient { install(WebSockets) }
        val first = ws.webSocketSession("/ws")
        first.say(ClientMessage.Hello("Ali", playerId = "ali", avatar = "photo", photo = png, appVersion = 99))
        first.await<ServerMessage.Welcome>()
        kotlinx.coroutines.delay(200)
        books.flush()
        // A new phone signed in to the same player says "photo" but has none: the server sends it.
        val second = ws.webSocketSession("/ws")
        second.say(ClientMessage.Hello("Ali", playerId = "ali", avatar = "photo", appVersion = 99))
        val back = second.await<ServerMessage.Avatar> { it.playerId == "ali" }
        assertEquals(png, back.photo)
        // The page takes an offensive photo off: it is not sent again.
        client.post("/admin/api/players/ali/photo/remove") { header("X-Admin-Key", key) }
        books.flush()
        assertEquals("", books.loadBlob(com.teera.room.Photos.key("ali")))
    }
}
