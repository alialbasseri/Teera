package com.teera.server

import com.teera.core.AdStep
import com.teera.core.AppConfig
import com.teera.core.ClientMessage
import com.teera.core.Economy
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
import kotlinx.coroutines.withTimeout

/**
 * A rewarded ad watched on any phone, iPhone, computer or browser pays over the line the same
 * way (Ali, 20 Dec: the web paid, Android and iPhone gave nothing): the full reward first, then
 * the admin page's smaller steps, then a word that the day's are used up.
 */
class AdRewardOnlineTest {
    private suspend fun WebSocketSession.say(message: ClientMessage) = send(Protocol.encode(message))

    private suspend inline fun <reified T : ServerMessage> WebSocketSession.next(crossinline accept: (T) -> Boolean = { true }): T =
        withTimeout(15_000) {
            while (true) {
                val frame = incoming.receive() as? Frame.Text ?: continue
                val message = Protocol.decodeServer(frame.readText())
                if (message is T && accept(message)) return@withTimeout message
            }
            error("unreachable")
        }

    @Test
    fun `each platform's ad pays the ladder, with the words for it`() = testApplication {
        val books = SqlRecords(org.h2.jdbcx.JdbcDataSource().apply { setURL("jdbc:h2:mem:${java.util.UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1") })
        val economy = Economy(adDinars = 100, adsPerDay = 1, adLater = listOf(AdStep(50, 1)))
        val admin = AdminState().apply { settings = AdminSettings(app = AppConfig(economy = economy)) }
        application { gameServer(records = books, admin = admin) }
        val ws = createClient { install(WebSockets) }
        for ((i, platform) in listOf("android", "ios", "web", "windows").withIndex()) {
            val me = ws.webSocketSession("/ws")
            me.say(ClientMessage.Hello("P$i", playerId = "p$i", appVersion = 99, platform = platform)); me.next<ServerMessage.Daily>()
            me.say(ClientMessage.AdWatched)
            val first = me.next<ServerMessage.Progress> { it.note.isNotEmpty() }
            assertEquals("أخذت 100 دينار 🪙 · الإعلانات الجاية بـ50", first.note, platform)
            assertEquals(50, first.view.adDinars)
            assertEquals(1, first.view.adsLeft)
            val wallet = me.next<ServerMessage.Wallet>().dinars
            me.say(ClientMessage.AdWatched)
            assertEquals("أخذت 50 دينار 🪙 · هذا آخر إعلان اليوم", me.next<ServerMessage.Progress> { it.note.isNotEmpty() }.note, platform)
            assertEquals(wallet + 50, me.next<ServerMessage.Wallet>().dinars)
            me.say(ClientMessage.AdWatched)
            val none = me.next<ServerMessage.Progress> { it.note.isNotEmpty() }
            assertEquals("خلصت إعلانات اليوم، ترجع باچر", none.note, platform)
            assertEquals(0, none.view.adsLeft)
            me.close()
        }
    }
}
