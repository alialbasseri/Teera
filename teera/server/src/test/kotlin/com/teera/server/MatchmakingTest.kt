package com.teera.server

import com.teera.core.AppConfig
import com.teera.core.ClientMessage
import com.teera.core.Protocol
import com.teera.core.ServerMessage
import com.teera.room.AdminSettings
import com.teera.room.AdminState
import com.teera.room.gameServer
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.readText
import io.ktor.websocket.send
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.withTimeout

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

/** «العب ويا ناس»: the server puts people together at a table of its own. */
class MatchmakingTest {
    private fun quick() = AdminState().apply { settings = AdminSettings(app = AppConfig(matchWaitSeconds = 5)) }

    @Test
    fun `two people asking are seated together, and bots fill the rest after the wait`() = testApplication {
        application { gameServer(admin = quick()) }
        val ws = createClient { install(WebSockets) }
        val a = ws.webSocketSession("/ws")
        a.say(ClientMessage.Hello("Ali", appVersion = 99)); a.await<ServerMessage.Welcome>()
        a.say(ClientMessage.FindMatch)
        val first = a.await<ServerMessage.RoomUpdate>().room
        assertTrue(first.matchmade)

        val b = ws.webSocketSession("/ws")
        b.say(ClientMessage.Hello("Sara", appVersion = 99)); b.await<ServerMessage.Welcome>()
        b.say(ClientMessage.FindMatch)
        val together = b.await<ServerMessage.RoomUpdate> { it.room.seats.count { s -> s.name.isNotEmpty() && !s.isBot } == 2 }.room
        assertEquals(first.code, together.code, "the second asker is put at the first one's table")

        // Within the wait the empty chairs get bots and the deal comes by itself.
        val started = a.await<ServerMessage.RoomUpdate>(timeout = 20_000) { it.room.started }.room
        assertEquals(2, started.seats.count { it.isBot })
        a.close(); b.close()
    }

    @Test
    fun `four people asking start at once without bots`() = testApplication {
        application { gameServer(admin = quick()) }
        val ws = createClient { install(WebSockets) }
        val people = (1..4).map { i ->
            ws.webSocketSession("/ws").also {
                it.say(ClientMessage.Hello("P$i", appVersion = 99)); it.await<ServerMessage.Welcome>()
                it.say(ClientMessage.FindMatch)
                it.await<ServerMessage.RoomUpdate>()
            }
        }
        val room = people.last().await<ServerMessage.RoomUpdate>(timeout = 4_000) { it.room.started }.room
        assertEquals(0, room.seats.count { it.isBot })
        people.forEach { it.close() }
    }

    @Test
    fun `somebody coming after the deal takes a bot's chair and the table is told`() = testApplication {
        application { gameServer(admin = quick()) }
        val ws = createClient { install(WebSockets) }
        val a = ws.webSocketSession("/ws")
        a.say(ClientMessage.Hello("Ali", appVersion = 99)); a.await<ServerMessage.Welcome>()
        a.say(ClientMessage.FindMatch)
        a.await<ServerMessage.RoomUpdate>(timeout = 25_000) { it.room.started }

        val late = ws.webSocketSession("/ws")
        late.say(ClientMessage.Hello("Omar", appVersion = 99)); late.await<ServerMessage.Welcome>()
        late.say(ClientMessage.FindMatch)
        val note = a.await<ServerMessage.TableNote>()
        assertEquals("Omar دخل بدل البوت", note.text)
        val view = late.await<ServerMessage.GameUpdate> { it.view.seats.any { s -> s.standIn == "Omar" } }.view
        assertTrue(view.yourSeat in 0..3, "the newcomer plays the chair")
        a.close(); late.close()
    }

    @Test
    fun `after the day's free game the dinars or an ad pay, and an ad game counts among the day's ads`() = testApplication {
        val books = SqlRecords(org.h2.jdbcx.JdbcDataSource().apply { setURL("jdbc:h2:mem:${java.util.UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1") })
        val admin = AdminState().apply {
            settings = AdminSettings(app = AppConfig(matchWaitSeconds = 60, economy = com.teera.core.Economy(matchPrice = 5000, adsPerDay = 1)))
        }
        application { gameServer(records = books, admin = admin) }
        val ws = createClient { install(WebSockets) }
        val a = ws.webSocketSession("/ws")
        a.say(ClientMessage.Hello("Ali", playerId = "ali", appVersion = 99)); a.await<ServerMessage.Daily>()
        a.say(ClientMessage.FindMatch)
        assertTrue(a.await<ServerMessage.RoomUpdate>().room.matchmade, "the day's first is free")
        a.say(ClientMessage.FindMatch)
        val price = a.await<ServerMessage.MatchPrice>()
        assertEquals(5000, price.price)
        assertEquals(1, price.adsLeft)
        a.say(ClientMessage.MatchAfterAd)
        assertTrue(a.await<ServerMessage.RoomUpdate>().room.matchmade, "an ad pays for the next")
        a.say(ClientMessage.MatchAfterAd)
        assertEquals(0, a.await<ServerMessage.MatchPrice>().adsLeft, "the day's ads are used up")
        a.close()
    }
}
