package com.teera.server

import com.teera.core.AppConfig
import com.teera.core.ClientMessage
import com.teera.core.NameRules
import com.teera.core.Names
import com.teera.core.Protocol
import com.teera.core.ServerMessage
import com.teera.room.AdminSettings
import com.teera.room.AdminState
import com.teera.room.NamePlan
import com.teera.room.NamedPlayer
import com.teera.room.gameServer
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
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
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.h2.jdbcx.JdbcDataSource

/** One name, one player, on every platform (review item 16). */
class UniqueNamesTest {
    private fun books() = SqlRecords(JdbcDataSource().apply { setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1") })
    private fun unique() = AdminState().apply { settings = AdminSettings(app = AppConfig(names = NameRules(unique = true))) }

    private suspend fun DefaultClientWebSocketSession.say(message: ClientMessage) = send(Protocol.encode(message))
    private suspend inline fun <reified T : ServerMessage> DefaultClientWebSocketSession.await(
        crossinline accept: (T) -> Boolean = { true },
    ): T = withTimeout(10_000) {
        while (true) {
            val frame = incoming.receive() as? Frame.Text ?: continue
            val message = Protocol.decodeServer(frame.readText())
            if (message is T && accept(message)) return@withTimeout message
        }
        @Suppress("UNREACHABLE_CODE") error("unreachable")
    }

    /** Whether a [T] comes before the hello's Config and the day's numbers are through. */
    private suspend inline fun <reified T : ServerMessage> DefaultClientWebSocketSession.hears(): T? =
        withTimeoutOrNull(1_500) {
            var found: T? = null
            while (true) {
                val frame = incoming.receive() as? Frame.Text ?: continue
                val message = Protocol.decodeServer(frame.readText())
                if (message is T) found = message
                if (message is ServerMessage.Config) return@withTimeoutOrNull found
            }
            @Suppress("UNREACHABLE_CODE") found
        }

    @Test
    fun `a name is checked as it is typed and taken by one player only`() = testApplication {
        val books = books()
        application { gameServer(records = books, admin = unique()) }
        val ws = createClient { install(WebSockets) }
        val ali = ws.webSocketSession("/ws")
        ali.say(ClientMessage.Hello("علي", playerId = "ali", appVersion = 99, platform = "android"))
        ali.await<ServerMessage.Welcome>()
        val sara = ws.webSocketSession("/ws")
        sara.say(ClientMessage.Hello("سارة", playerId = "sara", appVersion = 99, platform = "ios"))
        sara.await<ServerMessage.Welcome>()

        // Ali's name, however it is spelled, is not free for Sara; her own is.
        sara.say(ClientMessage.CheckName("عَلي ⭐"))
        val check = sara.await<ServerMessage.NameCheck>()
        assertFalse(check.free)
        assertEquals("هذا الاسم مأخوذ", check.problem)
        assertEquals(3, check.suggestions.size)
        sara.say(ClientMessage.CheckName("ساره"))
        assertTrue(sara.await<ServerMessage.NameCheck>().free, "her own name, spelled another way, is hers")
        sara.say(ClientMessage.CheckName("بوت 3"))
        assertEquals("هذا الاسم محجوز للعبة", sara.await<ServerMessage.NameCheck>().problem)

        // Taking it fails and leaves her name as it was; a suggestion goes.
        sara.say(ClientMessage.ClaimName("علي"))
        val refused = sara.await<ServerMessage.NameSet>()
        assertFalse(refused.ok)
        assertEquals("سارة", refused.name)
        sara.say(ClientMessage.ClaimName(check.suggestions.first()))
        val took = sara.await<ServerMessage.NameSet>()
        assertTrue(took.ok)
        assertEquals(check.suggestions.first(), took.name)
        books.flush()
        assertEquals(check.suggestions.first(), books.heldName("sara")?.name)
        // Her old name is free again.
        ali.say(ClientMessage.CheckName("سارة"))
        assertTrue(ali.await<ServerMessage.NameCheck>().free)
    }

    @Test
    fun `a player whose name another holds keeps everything under a name close to it`() = testApplication {
        val books = books()
        application { gameServer(records = books, admin = unique()) }
        val ws = createClient { install(WebSockets) }
        val first = ws.webSocketSession("/ws")
        first.say(ClientMessage.Hello("Omar", playerId = "omar-1", appVersion = 99))
        assertNull(first.hears<ServerMessage.NameTaken>())

        // The same name from another player, on another platform: they become «Omar 2».
        val second = ws.webSocketSession("/ws")
        second.say(ClientMessage.Hello("OMAR", playerId = "omar-2", appVersion = 99, platform = "web"))
        val taken = checkNotNull(second.hears<ServerMessage.NameTaken>()) { "second" }
        assertEquals("OMAR", taken.was)
        assertEquals("OMAR 2", taken.now)
        assertTrue(taken.suggestions.isNotEmpty())
        books.flush()
        assertEquals("OMAR 2", books.players("", 50).first { it.id == "omar-2" }.name, "the books show the name others see")

        // An old app keeps saying "OMAR": they stay «OMAR 2», and are asked again until they choose.
        val again = ws.webSocketSession("/ws")
        again.say(ClientMessage.Hello("OMAR", playerId = "omar-2", appVersion = 99))
        assertEquals("OMAR 2", checkNotNull(again.hears<ServerMessage.NameTaken>()) { "again" }.now)
        // Keeping it is a choice: no more asking.
        again.say(ClientMessage.ClaimName("OMAR 2"))
        assertTrue(again.await<ServerMessage.NameSet>().ok)
        val later = ws.webSocketSession("/ws")
        later.say(ClientMessage.Hello("OMAR 2", playerId = "omar-2", appVersion = 99))
        assertNull(later.hears<ServerMessage.NameTaken>())

        // The first Omar is still Omar, and can change the spelling of his own name.
        val back = ws.webSocketSession("/ws")
        back.say(ClientMessage.Hello("omar", playerId = "omar-1", appVersion = 99))
        assertNull(back.hears<ServerMessage.NameTaken>())
        books.flush()
        assertEquals("omar", books.heldName("omar-1")?.name)

        // A name changed on a phone while away to one somebody holds: the old one stays.
        val away = ws.webSocketSession("/ws")
        away.say(ClientMessage.Hello("Omar", playerId = "omar-2", appVersion = 99))
        val kept = checkNotNull(away.hears<ServerMessage.NameSet>()) { "away" }
        assertFalse(kept.ok)
        assertEquals("OMAR 2", kept.name)

        // Deleting the account lets the name go.
        assertTrue(books.deletePlayer("omar-1"))
        val third = ws.webSocketSession("/ws")
        third.say(ClientMessage.Hello("Omar", playerId = "omar-3", appVersion = 99))
        assertNull(third.hears<ServerMessage.NameTaken>())
    }

    @Test
    fun `with the switch off nothing is checked`() = testApplication {
        val books = books()
        application { gameServer(records = books) }
        val ws = createClient { install(WebSockets) }
        val one = ws.webSocketSession("/ws")
        one.say(ClientMessage.Hello("Ali", playerId = "a1", appVersion = 99))
        assertNull(one.hears<ServerMessage.NameTaken>())
        val two = ws.webSocketSession("/ws")
        two.say(ClientMessage.Hello("Ali", playerId = "a2", appVersion = 99))
        assertNull(two.hears<ServerMessage.NameTaken>())
        two.say(ClientMessage.CheckName("Ali"))
        assertTrue(two.await<ServerMessage.NameCheck>().free)
        delay(10)
    }

    @Test
    fun `putting the names in order keeps the first comer's name`() {
        val day = 86_400_000L
        val players = listOf(
            NamedPlayer("late", "علي", firstSeen = 30 * day, lastSeen = 31 * day, matches = 90, email = "late@x.com"),
            NamedPlayer("early", "عَلي", firstSeen = 2 * day, lastSeen = 3 * day, matches = 1),
            NamedPlayer("mid", "علی", firstSeen = 10 * day, lastSeen = 40 * day, matches = 5),
            NamedPlayer("bot", "بوت", firstSeen = 1 * day, lastSeen = 2 * day, matches = 0),
            NamedPlayer("new", "Player", firstSeen = 1 * day, lastSeen = 2 * day, matches = 0),
            NamedPlayer("taken2", "علي 2", firstSeen = 50 * day, lastSeen = 51 * day, matches = 0),
            NamedPlayer("sara", "Sara", firstSeen = 5 * day, lastSeen = 6 * day, matches = 3),
        )
        val (holds, changes) = NamePlan.plan(players)
        val to = holds.associate { (p, name) -> p.id to name }
        assertEquals("عَلي", to["early"], "the first to come keeps it")
        assertEquals("Sara", to["sara"])
        assertEquals("علي 2", to["taken2"], "a name that is already «علي 2» is that player's")
        assertEquals("علی 3", to["mid"])
        assertEquals("علي 4", to["late"])
        assertEquals("طيار 2", to["bot"], "a name the game keeps for itself")
        assertFalse("new" in to, "no name yet: the app asks")
        assertEquals(setOf("mid", "late", "bot"), changes.map { it.id }.toSet())
        assertEquals(changes.size, changes.distinctBy { Names.key(it.to) }.size)
        assertEquals(holds.size, holds.distinctBy { Names.key(it.second) }.size, "no two players hold one name")
        val view = NamePlan.view(players, NameRules(), 0)
        assertEquals(1, view.unnamed)
        assertEquals(3, view.keep)
    }

    @Test
    fun `a player changes their own name once every two weeks`() = testApplication {
        val books = books()
        var now = 1_000_000_000_000L
        val day = 24L * 60 * 60 * 1000
        application { gameServer(records = books, admin = unique(), clock = { now }) }
        val ws = createClient { install(WebSockets) }
        val zain = ws.webSocketSession("/ws")
        zain.say(ClientMessage.Hello("زين", playerId = "zain", appVersion = 99, platform = "android"))
        zain.await<ServerMessage.Welcome>()

        // The first change is free; it starts the two weeks.
        zain.say(ClientMessage.ClaimName("زين العابدين"))
        assertTrue(zain.await<ServerMessage.NameSet>().ok)
        assertEquals(now, books.heldName("zain")?.renamedAt)

        // Five days on: another change waits nine more days, checked and claimed alike;
        // the same name spelled a little differently is still theirs.
        now += 5 * day
        zain.say(ClientMessage.CheckName("زينو"))
        val check = zain.await<ServerMessage.NameCheck>()
        assertFalse(check.free)
        assertEquals(Names.renameWait(14, 9), check.problem)
        assertEquals("تكدر تغيّر اسمك بعد 9 أيام، مرة كل 14 يوم", check.problem)
        zain.say(ClientMessage.ClaimName("زينو"))
        val refused = zain.await<ServerMessage.NameSet>()
        assertFalse(refused.ok)
        assertEquals("زين العابدين", refused.name)
        zain.say(ClientMessage.CheckName("زين العابدين ⭐"))
        assertTrue(zain.await<ServerMessage.NameCheck>().free)

        // Changed on the phone while away: the server keeps the name they have.
        val again = ws.webSocketSession("/ws")
        again.say(ClientMessage.Hello("زينو", playerId = "zain", appVersion = 99, platform = "android"))
        assertEquals("زين العابدين", again.await<ServerMessage.Welcome>().let { books.heldName("zain")?.name })

        // Fourteen days after the first change it is theirs to make again.
        now += 9 * day
        zain.say(ClientMessage.ClaimName("زينو"))
        assertTrue(zain.await<ServerMessage.NameSet>().ok)
        assertEquals("زينو", books.heldName("zain")?.name)
    }
}
