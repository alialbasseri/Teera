package com.teera.server

import com.teera.core.ClientMessage
import com.teera.core.Protocol
import com.teera.core.ServerMessage
import com.teera.room.SoloRun
import com.teera.room.gameServer
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import io.ktor.websocket.send
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.withTimeout
import org.h2.jdbcx.JdbcDataSource

/** The public profile: likes once a day, gifts within the day's limit, frames only when owned, training cups. */
class ProfilesTest {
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

    @Test
    fun `likes, gifts, frames and training cups`() = testApplication {
        val books = books()
        application { gameServer(records = books) }
        val ws = createClient { install(WebSockets) }
        val ali = ws.webSocketSession("/ws")
        ali.say(ClientMessage.Hello("Ali", playerId = "ali", appVersion = 99))
        ali.await<ServerMessage.Daily>()
        val sara = ws.webSocketSession("/ws")
        sara.say(ClientMessage.Hello("Sara", playerId = "sara", appVersion = 99))
        sara.await<ServerMessage.Daily>()
        books.addDinars("ali", 2000)
        val now = System.currentTimeMillis()
        repeat(12) { books.soloPlayed(SoloRun("sara", "Sara", 99, "test", now - 3_600_000L * (it + 2), now - 3_600_000L * (it + 1) - 60_000, games = 3, result = "won", difficulty = "HARD")) }
        books.soloPlayed(SoloRun("sara", "Sara", 99, "test", now - 90_000_000, now - 89_000_000, result = "lost", difficulty = "EASY"))
        books.flush()
        val start = books.wallet("ali")!!.first

        // A like counts once a day.
        ali.say(ClientMessage.Like("sara"))
        assertTrue(ali.await<ServerMessage.ProfileAnswer> { it.what == "like" }.ok)
        ali.say(ClientMessage.Like("sara"))
        assertEquals("today", ali.await<ServerMessage.ProfileAnswer> { it.what == "like" }.why)
        ali.say(ClientMessage.Like("ali"))
        assertFalse(ali.await<ServerMessage.ProfileAnswer> { it.what == "like" }.ok, "nobody likes themselves")

        // Gifts: only the allowed amounts, within the day's limit, and the dinars move.
        ali.say(ClientMessage.Gift("sara", 77))
        assertEquals("amount", ali.await<ServerMessage.ProfileAnswer> { it.what == "gift" }.why)
        ali.say(ClientMessage.Gift("sara", 500))
        assertTrue(ali.await<ServerMessage.ProfileAnswer> { it.what == "gift" }.ok)
        assertTrue(sara.await<ServerMessage.Wallet> { it.dinars >= 500 }.dinars >= 500, "Sara hears of the gift at once")
        ali.say(ClientMessage.Gift("sara", 500))
        assertTrue(ali.await<ServerMessage.ProfileAnswer> { it.what == "gift" }.ok)
        ali.say(ClientMessage.Gift("sara", 50))
        assertEquals("limit", ali.await<ServerMessage.ProfileAnswer> { it.what == "gift" }.why)
        books.flush()
        assertEquals(start - 1000, books.wallet("ali")!!.first)

        // Frames: a free one can be worn, a locked one cannot, a dinar one is bought.
        ali.say(ClientMessage.SetFrame("phoenix"))
        assertEquals("locked", ali.await<ServerMessage.ProfileAnswer> { it.what == "frame" }.why)
        ali.say(ClientMessage.SetFrame("lapis"))
        assertTrue(ali.await<ServerMessage.ProfileAnswer> { it.what == "frame" }.ok)
        ali.say(ClientMessage.BuyFrame("emerald"))
        assertTrue(ali.await<ServerMessage.ProfileAnswer> { it.what == "frame" }.ok)
        ali.say(ClientMessage.BuyFrame("phoenix"))
        assertEquals("dinars", ali.await<ServerMessage.ProfileAnswer> { it.what == "frame" }.why)
        books.flush()

        // Sara's profile as Ali sees it.
        ali.say(ClientMessage.AskProfile("sara"))
        val seen = ali.await<ServerMessage.Profile>().profile!!
        assertEquals("Sara", seen.name)
        assertEquals(1, seen.likes)
        assertTrue(seen.likedToday)
        assertEquals(1000, seen.gifts)
        assertEquals(12, seen.training.wins["HARD"])
        assertEquals(48, seen.training.points)
        assertEquals(mapOf("HARD" to 1), seen.training.cups)
        assertTrue(seen.frames.isEmpty(), "frames owned show on one's own profile only")
        // Ali's own: the emerald he bought is on, and among his frames.
        ali.say(ClientMessage.AskProfile())
        val own = ali.await<ServerMessage.Profile>().profile!!
        assertTrue(own.mine)
        assertEquals("emerald", own.frame)
        assertTrue("emerald" in own.frames && "wood" in own.frames && "phoenix" !in own.frames)

        // Deleting a player takes their likes, gifts received and frame with them.
        assertTrue(books.deletePlayer("sara"))
        assertEquals(0, books.likesOf("sara").first)
        assertEquals(0, books.giftsTo("sara"))
    }

    /** Review item 12: under the store's locks a newcomer has two free frames, buys the rest; the profile shows every number. */
    @Test
    fun `free frames under the locks, and the profile's numbers`() = kotlinx.coroutines.runBlocking {
        val books = books()
        val rules = com.teera.core.StoreRules(lockSince = 1)
        val desk = com.teera.room.ProfileDesk(books, rules = { rules }, progressOf = { com.teera.room.PlayerProgress(tier = 2, stars = 140) })
        books.playerSeen("new", "New", "", 99, "test")
        books.addDinars("new", 1000)
        books.flush()
        assertEquals(setOf("wood", "brass"), desk.owned("new").intersect(setOf("wood", "brass", "ivory", "lapis", "olive")))
        assertEquals("locked", desk.wear("new", "ivory").why)
        assertTrue(desk.buy("new", "ivory").ok)
        books.flush()
        assertTrue("ivory" in desk.owned("new"))
        assertEquals("ivory", desk.frameOf("new"))
        assertTrue(books.wallet("new")!!.first < 1000, "the frame cost dinars")
        // A frame won by playing cannot be bought.
        assertEquals("locked", desk.buy("new", "streak30").why)
        val seen = desk.profile("someone", "new", "New")!!
        assertEquals(2, seen.leagueTier)
        assertEquals(140, seen.stars)
        // Pins: only what they hold, at most three; a newcomer holds nothing yet.
        assertTrue(desk.pin("new", listOf("b:أول فوز", "c:days")).ok)
        assertTrue(desk.profile("someone", "new", "New")!!.pins.isEmpty())
        val sara = com.teera.core.PublicProfile("s", "S", cups = 2, record = com.teera.core.PlayerRecord(badges = listOf("أول فوز", "10 فوزات"), titles = listOf("ملك الطيرة")))
        assertEquals(listOf("c:days", "b:أول فوز", "t:ملك الطيرة"), com.teera.core.Pins.clean(listOf("c:days", "b:أول فوز", "b:50 فوز", "t:ملك الطيرة", "b:10 فوزات"), sara))
    }
}
