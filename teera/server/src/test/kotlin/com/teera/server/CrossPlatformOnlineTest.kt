package com.teera.server

import com.teera.core.AppConfig
import com.teera.core.ClientMessage
import com.teera.core.Emote
import com.teera.core.ErrorCode
import com.teera.core.Protocol
import com.teera.core.ServerMessage
import com.teera.room.AdminSettings
import com.teera.room.AdminState
import com.teera.room.gameServer
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.close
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

/**
 * Review item 15: one table of four, one from each platform, on the same server. Everything
 * the phones sent that the old server could not read ("Could not read that message") is
 * answered here, and the table hears it when a bot takes somebody's chair.
 */
class CrossPlatformOnlineTest {
    private fun quick() = AdminState().apply { settings = AdminSettings(app = AppConfig(matchWaitSeconds = 5)) }

    @Test
    fun `android, iphone, web and windows meet through play-with-people and play one table`() = testApplication {
        application { gameServer(admin = quick()) }
        val ws = createClient { install(WebSockets) }
        val platforms = listOf("android" to "Ali", "ios" to "Sara", "web" to "Omar", "windows" to "Noor")
        val people = platforms.map { (platform, name) ->
            ws.webSocketSession("/ws").also {
                it.say(ClientMessage.Hello(name, appVersion = 99, platform = platform)); it.await<ServerMessage.Welcome>()
            }
        }
        // What each phone asks for on the home screen, which the old server refused.
        people.forEach { p ->
            p.say(ClientMessage.AskProgress); p.await<ServerMessage.Progress>()
            p.say(ClientMessage.AskProfile()); p.await<ServerMessage.Profile>()
        }
        people.forEach {
            it.say(ClientMessage.FindMatch)
            it.await<ServerMessage.RoomUpdate>()
        }
        val room = people.last().await<ServerMessage.RoomUpdate>(timeout = 8_000) { it.room.started }.room
        assertEquals(0, room.seats.count { it.isBot }, "four people, no bots")
        assertEquals(setOf("Ali", "Sara", "Omar", "Noor"), room.seats.map { it.name }.toSet())

        // «فيما بعد» from the iPhone reaches the other three.
        people[1].say(ClientMessage.SendEmote(Emote.FEEMA_BAAD))
        listOf(0, 2, 3).forEach { i -> people[i].await<ServerMessage.EmoteShown> { it.emote == Emote.FEEMA_BAAD } }

        // The Windows player walks away: the rest are told a bot keeps the chair.
        people[3].say(ClientMessage.LeaveRoom)
        listOf(0, 1, 2).forEach { i ->
            val note = people[i].await<ServerMessage.TableNote>()
            assertEquals("Noor طلع من الطاولة، يلعب بوت بكرسيه لحد ما يرجع", note.text)
        }
        people.forEach { it.close() }
    }

    @Test
    fun `a message this server does not know yet is not called garbled`() = testApplication {
        application { gameServer(admin = quick()) }
        val ws = createClient { install(WebSockets) }
        val a = ws.webSocketSession("/ws")
        a.say(ClientMessage.Hello("Ali", appVersion = 99)); a.await<ServerMessage.Welcome>()
        a.send("""{"t":"somethingFromTheFuture","x":1}""")
        assertEquals(ErrorCode.UNSUPPORTED, a.await<ServerMessage.Failure>().code)
        a.send("""{"t":"emote","emote":"A_SOUND_FROM_THE_FUTURE"}""")
        assertEquals(ErrorCode.UNSUPPORTED, a.await<ServerMessage.Failure>().code)
        a.send("not json at all")
        assertEquals(ErrorCode.BAD_MESSAGE, a.await<ServerMessage.Failure>().code)
        a.close()
    }

    @Test
    fun `with nobody else looking, bots fill the table after the wait and the game starts`() = testApplication {
        application { gameServer(admin = quick()) }
        val ws = createClient { install(WebSockets) }
        val a = ws.webSocketSession("/ws")
        a.say(ClientMessage.Hello("Ali", appVersion = 99, platform = "ios")); a.await<ServerMessage.Welcome>()
        a.say(ClientMessage.FindMatch)
        assertTrue(a.await<ServerMessage.RoomUpdate>().room.matchmade)
        val started = a.await<ServerMessage.RoomUpdate>(timeout = 20_000) { it.room.started }.room
        assertEquals(3, started.seats.count { it.isBot })
        a.close()
    }

    @Test
    fun `somebody who came late and played a bot's chair leaving is told to the table`() = testApplication {
        application { gameServer(admin = quick()) }
        val ws = createClient { install(WebSockets) }
        val first = listOf("android" to "Ali", "ios" to "Sara").map { (platform, name) ->
            ws.webSocketSession("/ws").also {
                it.say(ClientMessage.Hello(name, appVersion = 99, platform = platform)); it.await<ServerMessage.Welcome>()
                it.say(ClientMessage.FindMatch); it.await<ServerMessage.RoomUpdate>()
            }
        }
        // The wait runs out with two: bots in the other chairs, and the deal.
        first[0].await<ServerMessage.RoomUpdate>(timeout = 20_000) { it.room.started }
        val late = ws.webSocketSession("/ws")
        late.say(ClientMessage.Hello("Noor", appVersion = 99, platform = "web")); late.await<ServerMessage.Welcome>()
        late.say(ClientMessage.FindMatch)
        first[0].await<ServerMessage.TableNote>() // «Noor دخل بدل البوت»
        late.say(ClientMessage.LeaveRoom)
        val note = first[0].await<ServerMessage.TableNote>()
        assertEquals("Noor طلع من الطاولة، يلعب بوت بكرسيه", note.text)
        (first + late).forEach { it.close() }
    }
}
