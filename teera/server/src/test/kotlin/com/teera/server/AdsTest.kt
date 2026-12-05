package com.teera.server

import com.teera.core.ClientMessage
import com.teera.core.Protocol
import com.teera.core.ServerMessage
import com.teera.room.Ads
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
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.h2.jdbcx.JdbcDataSource

/** Ads: a click on /a/CODE, then a download and a first opening from the same address. */
class AdsTest {
    private val key = "secret123"

    private fun books(clock: () -> Long = System::currentTimeMillis) = SqlRecords(
        JdbcDataSource().apply { setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1") },
        clock = clock,
    )

    @Test
    fun `an install counts for the ad clicked from the same address and device, once`() = runBlocking {
        var now = 1_000_000_000L
        val books = books { now }
        val phone = Ads.visitor("1.2.3.4")
        books.adEvent("click", "reel1", phone, "android")
        books.adEvent("click", "reel1", phone, "android") // the same person twice: one click
        books.adEvent("click", "reel1", Ads.visitor("5.6.7.8"), "ios")
        books.adFollow("download", phone, "android")
        // A new player opens the app from the clicked address.
        books.playerSeen("new-1", "Ali", "")
        books.adFollow("install", phone, "android", "new-1")
        books.adFollow("install", phone, "android", "new-1") // the second opening is not a second install
        // Somebody new on another address, and an old player on the clicked one: neither counts.
        books.playerSeen("other", "Sara", "")
        books.adFollow("install", Ads.visitor("9.9.9.9"), "android", "other")
        books.flush() // writes read the clock when they run
        now += Ads.NEW_PLAYER_MS * 2
        books.adFollow("install", phone, "android", "other")
        // An iPhone click does not take a Windows install from the same address.
        books.playerSeen("pc", "Pc", "")
        books.adFollow("install", Ads.visitor("5.6.7.8"), "windows", "pc")
        books.flush()

        val counts = books.adCounts().associate { (it.campaign to it.kind) to it.people }
        assertEquals(2, counts["reel1" to "click"])
        assertEquals(1, counts["reel1" to "download"])
        assertEquals(1, counts["reel1" to "install"])
        assertEquals(null, counts["reel1" to "played"])
    }

    @Test
    fun `a click on the ad's link is counted, and the first opening after it is its install`() = testApplication {
        val books = books()
        books.saveSetting("remindersOn", "true")
        books.flush()
        application { gameServer(records = books, adminKey = key) }

        val made = client.post("/admin/api/ads") {
            header("X-Admin-Key", key)
            setBody("""{"name":"ريل إنستا","platform":"instagram","views":"1200","fullViews":"300","spend":"20$"}""")
        }.bodyAsText()
        val code = Protocol.json.parseToJsonElement(made).jsonObject["code"]!!.jsonPrimitive.content
        books.flush()

        val noFollow = createClient { followRedirects = false; install(WebSockets) }
        val android = "Mozilla/5.0 (Linux; Android 14; SM-A546E)"
        repeat(2) {
            noFollow.get("/a/$code") { header("X-Forwarded-For", "77.1.2.3"); header("User-Agent", android) }
        }
        noFollow.get("/a/nosuch") { header("X-Forwarded-For", "77.1.2.3") }
        noFollow.get("/teera.apk") { header("X-Forwarded-For", "77.1.2.3, 10.0.0.1") }
        books.flush()

        val ws = noFollow.webSocketSession("/ws") { header("X-Forwarded-For", "77.1.2.3") }
        ws.send(Protocol.encode(ClientMessage.Hello("New", playerId = "fresh", appVersion = 99, platform = "android")))
        withTimeout(10_000) {
            while (true) {
                val frame = ws.incoming.receive() as? Frame.Text ?: continue
                if (Protocol.decodeServer(frame.readText()) is ServerMessage.Welcome) break
            }
        }
        kotlinx.coroutines.delay(300)
        books.flush()

        val answer = client.get("/admin/api/ads") { header("X-Admin-Key", key) }.bodyAsText()
        val row = Protocol.json.parseToJsonElement(answer).jsonObject["ads"]!!.jsonArray.single().jsonObject
        assertEquals(1200, row["ad"]!!.jsonObject["views"]!!.jsonPrimitive.int)
        assertEquals(1, row["clicks"]!!.jsonPrimitive.int)
        assertEquals(1, row["downloads"]!!.jsonPrimitive.int)
        assertEquals(1, row["installs"]!!.jsonPrimitive.int)

        // Without the password: nothing.
        assertEquals(403, client.get("/admin/api/ads").status.value)
    }

    @Test
    fun `the in-game ad's steps reach the ads page, per player and per time`() = testApplication {
        val books = books()
        application { gameServer(records = books, adminKey = key) }
        val ws = createClient { install(WebSockets) }.webSocketSession("/ws")
        ws.send(Protocol.encode(ClientMessage.Hello("A", playerId = "pa", appVersion = 99, platform = "android")))
        withTimeout(10_000) {
            while (true) {
                val frame = ws.incoming.receive() as? Frame.Text ?: continue
                if (Protocol.decodeServer(frame.readText()) is ServerMessage.Welcome) break
            }
        }
        listOf("seen", "full", "seen", "click", "nonsense").forEach { ws.send(Protocol.encode(ClientMessage.AdSeen(it))) }
        kotlinx.coroutines.delay(400)
        books.flush()
        val answer = client.get("/admin/api/ads") { header("X-Admin-Key", key) }.bodyAsText()
        val g = Protocol.json.parseToJsonElement(answer).jsonObject["inGame"]!!.jsonObject
        assertEquals(1, g["seenPeople"]!!.jsonPrimitive.int)
        assertEquals(2, g["seenTimes"]!!.jsonPrimitive.int)
        assertEquals(1, g["fullPeople"]!!.jsonPrimitive.int)
        assertEquals(1, g["clickTimes"]!!.jsonPrimitive.int)
    }
}
