package com.teera.server

import com.teera.core.AppConfig
import com.teera.core.ClientMessage
import com.teera.core.Economy
import com.teera.core.Emote
import com.teera.core.Protocol
import com.teera.core.ServerMessage
import com.teera.core.Store
import com.teera.core.StoreRules
import com.teera.room.AdminSettings
import com.teera.room.AdminState
import com.teera.room.gameServer
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.close
import io.ktor.websocket.readText
import io.ktor.websocket.send
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

private suspend fun WebSocketSession.say(message: ClientMessage) = send(Protocol.encode(message))

private suspend inline fun <reified T : ServerMessage> WebSocketSession.await(
    timeout: Long = 15_000,
    crossinline accept: (T) -> Boolean = { true },
): T = withTimeout(timeout) {
    while (true) {
        val frame = incoming.receive() as? Frame.Text ?: continue
        val message = Protocol.decodeServer(frame.readText())
        if (message is T && accept(message)) return@withTimeout message
    }
    error("unreachable")
}

/** The store on the server (item 10): buying with dinars, the locks, and «العب ويا ناس». */
class StoreItemsTest {
    private fun books() = SqlRecords(org.h2.jdbcx.JdbcDataSource().apply { setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1") })

    @Test
    fun `a voice is bought with dinars at the page's price, once`() = testApplication {
        val books = books()
        runBlocking { books.addDinars("ali", 1000) }
        val admin = AdminState().apply { settings = AdminSettings(app = AppConfig(store = StoreRules(prices = mapOf("voice:maqamat" to 400), dealPercent = 0))) }
        application { gameServer(records = books, admin = admin) }
        val a = createClient { install(WebSockets) }.webSocketSession("/ws")
        a.say(ClientMessage.Hello("Ali", playerId = "ali", appVersion = 99)); a.await<ServerMessage.Daily>()
        val before = a.await<ServerMessage.Wallet>().dinars
        a.say(ClientMessage.Unlock("voice:maqamat"))
        val bought = a.await<ServerMessage.Wallet> { "voice:maqamat" in it.opened }
        assertEquals(before - 400, bought.dinars)
        a.say(ClientMessage.Unlock("voice:maqamat"))
        assertEquals(before - 400, a.await<ServerMessage.Wallet>().dinars, "owned already: nothing more taken")
        // A thing won on the road is not for sale, nor anything the store does not know.
        a.say(ClientMessage.Unlock("sticker:tea")); a.say(ClientMessage.Unlock("nothing:here")); a.say(ClientMessage.AskProgress)
        a.await<ServerMessage.Progress>()
        assertEquals(before - 400 to listOf("voice:maqamat"), runBlocking { books.wallet("ali") })
        a.close()
    }

    @Test
    fun `with the locks on a newcomer's locked voice is heard by nobody, and an old player's is`() = testApplication {
        val books = books()
        runBlocking { books.playerSeen("old", "Old", ""); books.flush() }
        val key = "store-key-123"
        val admin = AdminState()
        application { gameServer(records = books, admin = admin, adminKey = key) }
        val http = createClient { }
        val answer = http.post("/admin/api/store/lock") { header("X-Admin-Key", key); setBody("""{"on":true}""") }.bodyAsText()
        assertTrue("\"given\":1" in answer, answer)
        assertTrue(admin.settings.app.store.lockSince > 0)
        val ws = createClient { install(WebSockets) }
        val old = ws.webSocketSession("/ws")
        old.say(ClientMessage.Hello("Old", playerId = "old", appVersion = 99)); old.await<ServerMessage.Wallet> { Store.VETERAN in it.opened }
        val fresh = ws.webSocketSession("/ws")
        fresh.say(ClientMessage.Hello("New", playerId = "new", appVersion = 99)); fresh.await<ServerMessage.Wallet>()
        old.say(ClientMessage.CreateRoom()); val code = old.await<ServerMessage.RoomUpdate>().room.code
        fresh.say(ClientMessage.JoinRoom(code)); fresh.await<ServerMessage.RoomUpdate> { it.room.seats.count { s -> s.playerId.isNotEmpty() } == 2 }
        // The newcomer's «وحّد المقامات» is not theirs: nothing reaches the table.
        fresh.say(ClientMessage.SendEmote(Emote.MAQAMAT))
        assertEquals(null, withTimeoutOrNull(1_500) { old.await<ServerMessage.EmoteShown>(timeout = 60_000) })
        // Their «عفية» is a starter voice; the old player's «وحّد المقامات» is theirs for good.
        fresh.say(ClientMessage.SendEmote(Emote.AFYA))
        assertEquals(Emote.AFYA, old.await<ServerMessage.EmoteShown>().emote)
        Thread.sleep(1_100)
        old.say(ClientMessage.SendEmote(Emote.MAQAMAT))
        assertEquals(Emote.MAQAMAT, fresh.await<ServerMessage.EmoteShown> { it.emote != Emote.AFYA }.emote)
        old.close(); fresh.close()
    }

    @Test
    fun `after the day's free games the player chooses an ad, or the dinars when they say so`() = testApplication {
        val books = books()
        runBlocking { books.addDinars("ali", 250) }
        val admin = AdminState().apply {
            settings = AdminSettings(app = AppConfig(matchWaitSeconds = 60, economy = Economy(matchPrice = 100, freeMatchesPerDay = 2, adsPerDay = 1)))
        }
        application { gameServer(records = books, admin = admin) }
        val a = createClient { install(WebSockets) }.webSocketSession("/ws")
        a.say(ClientMessage.Hello("Ali", playerId = "ali", appVersion = 99)); a.await<ServerMessage.Daily>()
        repeat(2) {
            a.say(ClientMessage.FindMatch)
            assertTrue(a.await<ServerMessage.RoomUpdate>().room.matchmade, "free game ${it + 1} of the day's two")
        }
        // The third: never paid without asking.
        a.say(ClientMessage.FindMatch)
        val price = a.await<ServerMessage.MatchPrice>()
        assertEquals(100, price.price)
        assertEquals(2, price.freePerDay)
        assertTrue(price.dinars >= 250)
        a.say(ClientMessage.PayMatch)
        assertTrue(a.await<ServerMessage.RoomUpdate>().room.matchmade, "paid with dinars")
        assertEquals(price.dinars - 100, runBlocking { books.wallet("ali") }!!.first)
        a.say(ClientMessage.MatchAfterAd)
        assertTrue(a.await<ServerMessage.RoomUpdate>().room.matchmade, "an ad pays for the next")
        a.close()
    }

    @Test
    fun `a day ticket makes every game with strangers free until midnight`() = testApplication {
        val books = books()
        runBlocking { books.addDinars("ali", 1000) }
        val admin = AdminState().apply {
            settings = AdminSettings(app = AppConfig(matchWaitSeconds = 60, economy = Economy(matchPrice = 100, freeMatchesPerDay = 0, adsPerDay = 0), store = StoreRules(dayTicketPrice = 300)))
        }
        application { gameServer(records = books, admin = admin) }
        val a = createClient { install(WebSockets) }.webSocketSession("/ws")
        a.say(ClientMessage.Hello("Ali", playerId = "ali", appVersion = 99)); a.await<ServerMessage.Daily>()
        a.say(ClientMessage.FindMatch)
        assertEquals(300, a.await<ServerMessage.MatchPrice>().ticketPrice)
        val before = runBlocking { books.wallet("ali") }!!.first
        a.say(ClientMessage.Unlock(Store.DAY_TICKET))
        a.await<ServerMessage.Wallet> { w -> w.opened.any { it.startsWith("ticket:") } }
        assertEquals(before - 300, runBlocking { books.wallet("ali") }!!.first)
        repeat(3) {
            a.say(ClientMessage.FindMatch)
            assertTrue(a.await<ServerMessage.RoomUpdate>().room.matchmade, "game ${it + 1} on the ticket")
        }
        assertEquals(before - 300, runBlocking { books.wallet("ali") }!!.first, "nothing more paid")
        a.close()
    }

    @Test
    fun `the last piece of a set pays its prize once`() = testApplication {
        val books = books()
        val set = com.teera.core.StoreSet("two", "اثنين", listOf("felt:lapis", "felt:royal"), 250)
        runBlocking { books.addDinars("ali", 2000) }
        val admin = AdminState().apply { settings = AdminSettings(app = AppConfig(store = StoreRules(dealPercent = 0, sets = listOf(set), prices = mapOf("felt:lapis" to 100, "felt:royal" to 100)))) }
        application { gameServer(records = books, admin = admin) }
        val a = createClient { install(WebSockets) }.webSocketSession("/ws")
        a.say(ClientMessage.Hello("Ali", playerId = "ali", appVersion = 99)); a.await<ServerMessage.Daily>()
        val before = a.await<ServerMessage.Wallet>().dinars
        a.say(ClientMessage.Unlock("felt:lapis")); a.await<ServerMessage.Wallet> { "felt:lapis" in it.opened }
        a.say(ClientMessage.Unlock("felt:royal"))
        val done = a.await<ServerMessage.Wallet> { Store.setDone("two") in it.opened }
        assertEquals(before - 200 + 250, done.dinars)
        assertTrue("اثنين" in done.note, done.note)
        a.close()
    }

    @Test
    fun `an item is given to another player, paid by the giver, never twice`() = testApplication {
        val books = books()
        runBlocking { books.addDinars("ali", 1000); books.playerSeen("sara", "Sara", ""); books.flush() }
        val admin = AdminState().apply { settings = AdminSettings(app = AppConfig(store = StoreRules(dealPercent = 0, prices = mapOf("avatar:9" to 300)))) }
        application { gameServer(records = books, admin = admin) }
        val ws = createClient { install(WebSockets) }
        val sara = ws.webSocketSession("/ws")
        sara.say(ClientMessage.Hello("Sara", playerId = "sara", appVersion = 99)); sara.await<ServerMessage.Daily>()
        val a = ws.webSocketSession("/ws")
        a.say(ClientMessage.Hello("Ali", playerId = "ali", appVersion = 99)); a.await<ServerMessage.Daily>()
        val before = a.await<ServerMessage.Wallet>().dinars
        a.say(ClientMessage.GiftItem("sara", "avatar:9"))
        assertTrue(a.await<ServerMessage.ProfileAnswer> { it.what == "giftItem" }.ok)
        assertEquals(before - 300, a.await<ServerMessage.Wallet> { it.dinars < before }.dinars)
        val came = sara.await<ServerMessage.Wallet> { "avatar:9" in it.opened }
        assertTrue("Ali" in came.note, came.note)
        a.say(ClientMessage.GiftItem("sara", "avatar:9"))
        val again = a.await<ServerMessage.ProfileAnswer> { it.what == "giftItem" }
        assertEquals(false to "owned", again.ok to again.why)
        a.say(ClientMessage.GiftItem("ali", "avatar:10"))
        assertEquals("self", a.await<ServerMessage.ProfileAnswer> { it.what == "giftItem" }.why)
        assertEquals(before - 300, runBlocking { books.wallet("ali") }!!.first)
        a.close(); sara.close()
    }
}
