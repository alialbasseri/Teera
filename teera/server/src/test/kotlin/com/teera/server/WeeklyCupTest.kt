package com.teera.server

import com.teera.core.AppConfig
import com.teera.core.ClientMessage
import com.teera.core.CupPhase
import com.teera.core.Features
import com.teera.core.Protocol
import com.teera.core.ServerMessage
import com.teera.core.WeeklyCup
import com.teera.core.shortCodeOf
import com.teera.room.CupClock
import com.teera.room.CupDesk
import com.teera.room.CupEntry
import com.teera.room.CupRules
import com.teera.room.CupState
import com.teera.room.Tallies
import com.teera.room.Tournaments
import com.teera.room.gameServer
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import io.ktor.websocket.send
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.h2.jdbcx.JdbcDataSource

/** «بطولة الأسبوع»: opened when sign-up opens, pairs made, drawn at its hour, cancelled for want of pairs, paid once. */
class WeeklyCupTest {
    private fun books() = SqlRecords(JdbcDataSource().apply { setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1") })

    private val baghdad = ZoneId.of("Asia/Baghdad")
    private fun at(day: Int, hour: Int, minute: Int = 0) = ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, baghdad).toInstant().toEpochMilli()

    // Friday 25 December 2026, 21:00 in Baghdad; sign-up opens 48 hours before, on the Wednesday.
    private val friday = at(25, 21)

    @Test
    fun `the week's start, sign-up and id follow the admin page's day and hour`() {
        val cup = WeeklyCup()
        assertEquals(friday, CupClock.startOf(at(23, 21), cup), "sign-up opens on the Wednesday at the same hour")
        assertEquals(friday, CupClock.startOf(at(25, 23), cup), "after the start it is still this week's cup")
        assertEquals(at(18, 21), CupClock.startOf(at(23, 20, 59), cup), "a minute before sign-up opens it is still last week's")
        assertEquals("W20261225", CupClock.idOf(friday))
        assertTrue(CupClock.isCupId("W20261225"))
        assertFalse(CupClock.isCupId("TABCD"))
        // Saturday 18:00, sign-up a day before.
        assertEquals(at(26, 18), CupClock.startOf(at(25, 18), WeeklyCup(day = 6, hour = 18, opensHours = 24)))
    }

    @Test
    fun `players are paired in the order they came, a friend's code first`() {
        fun e(id: String, wants: String = "") = CupEntry(id, id, 0, wants)
        val base = CupState("W1", "x", 0)
        // Alone: the first two make a pair, the third waits.
        val three = CupRules.settle(base.copy(waiting = listOf(e("a"), e("b"), e("c"))))
        assertEquals(listOf(listOf("a", "b")), three.pairs.map { it.ids })
        assertEquals(listOf("c"), three.waiting.map { it.playerId })
        // A friend's code: d asked for c, who waited alone; e waits for f, who has not come.
        val next = CupRules.settle(three.copy(waiting = three.waiting + e("d", wants = "c") + e("x", wants = "f")))
        assertEquals(listOf(listOf("a", "b"), listOf("c", "d")), next.pairs.map { it.ids })
        assertEquals(listOf("x"), next.waiting.map { it.playerId })
        // At the draw, whoever still waits is paired anyway.
        val last = CupRules.settle(next.copy(waiting = next.waiting + e("y")), final = true)
        assertEquals(3, last.pairs.size)
        assertTrue(last.waiting.isEmpty())
        assertEquals(listOf(0, 2, 2, 4, 4, 4, 4, 8), (1..8).map { CupRules.bracketSize(it, 8) })
        assertEquals(4, CupRules.bracketSize(12, 4))
    }

    @Test
    fun `signing up, drawn at its hour, and the winners paid once`() = runBlocking {
        val books = books()
        var now = at(23, 22)
        var config = AppConfig()
        val tournaments = Tournaments(books)
        val told = mutableListOf<Pair<String, ServerMessage>>()
        val desk = CupDesk(books, tournaments, { config }, { now }, tell = { who, m -> told += who to m })

        // Wednesday night: the week's cup is open, nobody in yet.
        val open = assertNotNull(desk.current())
        assertEquals("W20261225", open.id)
        assertEquals(CupPhase.OPEN, open.phase)
        assertEquals(friday, open.startsAt)
        assertTrue(open.name.startsWith("بطولة الأسبوع"))

        val friends = mapOf(shortCodeOf("omar-1") to ("omar-1" to "Omar"))
        suspend fun join(id: String, code: String = "") = desk.signUp(id, id.substringBefore('-').replaceFirstChar(Char::uppercase), code) { friends[it] }
        assertEquals(1, join("ali-1").cup!!.waiting)
        assertEquals("Ali", join("sara-1").cup!!.partner)
        assertTrue(told.any { (who, m) -> who == "ali-1" && m is ServerMessage.Cup && m.cup?.partner == "Sara" }, "Ali hears he has a partner")
        assertEquals("إنت مسجّل من قبل", join("ali-1").note)
        assertEquals("ما لگينا لاعب بهالكود", join("zaid-1", "ZZZZZZ").note)
        // Hamza gives Omar's code and waits for him; Omar comes alone and is his.
        assertEquals(shortCodeOf("omar-1"), join("hamza-1", shortCodeOf("omar-1")).cup!!.waitingFor)
        assertEquals("Hamza", join("omar-1").cup!!.partner)
        // Zaid comes and goes before the draw.
        assertTrue(join("zaid-1").cup!!.mine)
        assertFalse(desk.leave("zaid-1").cup!!.mine)
        books.flush()

        // A server restarted before the draw finds everyone where they were.
        val again = CupDesk(books, Tournaments(books), { config }, { now })
        assertEquals(2, again.viewFor("ali-1")!!.pairs)

        // Friday at nine: drawn as a final of the two pairs.
        now = friday
        val running = assertNotNull(desk.current())
        assertEquals(CupPhase.RUNNING, running.phase)
        val bracket = assertNotNull(tournaments.get(running.tournamentId!!))
        assertEquals(listOf("Ali و Sara", "Hamza و Omar"), bracket.teams)
        assertEquals(1, bracket.rounds.size)
        assertEquals("ما تكدر تنسحب بعد القرعة", desk.leave("ali-1").note)
        assertTrue(told.any { (who, m) -> who == "omar-1" && m is ServerMessage.Cup && m.note.contains("قرعة") })

        // Ali and Sara win the final; the room finishing again changes nothing and pays nothing more.
        val before = listOf("ali-1", "sara-1", "hamza-1", "omar-1").associateWith { books.wallet(it)?.first ?: 0 }
        tournaments.matchFinished(bracket.id, 0, 0, losingSide = 1)
        val won = assertNotNull(tournaments.get(bracket.id))
        assertEquals(0, won.champion)
        desk.bracketChanged(won)
        tournaments.matchFinished(bracket.id, 0, 0, losingSide = 0)
        assertEquals(0, tournaments.get(bracket.id)!!.champion, "a cup's result stands")
        desk.bracketChanged(tournaments.get(bracket.id)!!)
        books.flush()
        assertEquals(before["ali-1"]!! + 500, books.wallet("ali-1")!!.first)
        assertEquals(before["sara-1"]!! + 500, books.wallet("sara-1")!!.first)
        assertEquals(before["hamza-1"]!! + 200, books.wallet("hamza-1")!!.first)
        assertEquals(before["omar-1"]!! + 200, books.wallet("omar-1")!!.first)
        assertEquals(1400L, books.tallies(30).filter { it.name == Tallies.EARNED && it.dim == "cup" }.sumOf { it.times })
        val done = desk.viewFor("sara-1")!!
        assertEquals(CupPhase.DONE, done.phase)
        assertEquals("Ali و Sara", done.champion)

        // Switched off on the admin page: no cup at all.
        config = config.copy(features = Features(weeklyCup = false))
        assertNull(desk.current())
    }

    @Test
    fun `fewer than two pairs calls it off, and those signed up are told`() = runBlocking {
        val books = books()
        var now = at(24, 12)
        val told = mutableListOf<Pair<String, ServerMessage>>()
        val tournaments = Tournaments(books)
        val desk = CupDesk(books, tournaments, { AppConfig() }, { now }, tell = { who, m -> told += who to m })
        desk.signUp("ali-1", "Ali", "") { null }
        desk.signUp("sara-1", "Sara", "") { null }
        desk.signUp("noor-1", "Noor", "") { null }
        now = friday + 60_000
        val off = assertNotNull(desk.current())
        assertEquals(CupPhase.CANCELLED, off.phase)
        assertNull(off.tournamentId)
        assertNull(tournaments.get("W20261225"))
        for (who in listOf("ali-1", "sara-1", "noor-1")) {
            assertTrue(told.any { (to, m) -> to == who && m is ServerMessage.Cup && m.note.startsWith("انلغت") }, "$who is told")
        }
        assertEquals("التسجيل مسكّر هسه", desk.signUp("zaid-1", "Zaid", "") { null }.note)
    }

    @Test
    fun `the app asks, signs up and leaves over the game's line, and the cup is drawn at the clock's hour`() = testApplication {
        val books = books()
        var now = at(23, 22)
        application { gameServer(records = books, clock = { now }) }
        val ws = createClient { install(WebSockets) }
        suspend fun player(id: String, name: String) = ws.webSocketSession("/ws").also {
            it.send(Protocol.encode(ClientMessage.Hello(name, playerId = id, appVersion = 99)))
            it.await<ServerMessage.Welcome>()
        }
        val ali = player("ali-2", "Ali")
        val sara = player("sara-2", "Sara")
        val hamza = player("hamza-2", "Hamza")
        val omar = player("omar-2", "Omar")

        ali.say(ClientMessage.AskCup)
        val open = assertNotNull(ali.await<ServerMessage.Cup>().cup)
        assertEquals(CupPhase.OPEN, open.phase)
        assertEquals(500, open.winnerDinars)
        assertFalse(open.mine)

        ali.say(ClientMessage.CupSignUp())
        assertTrue(ali.await<ServerMessage.Cup>().cup!!.mine)
        sara.say(ClientMessage.CupSignUp())
        assertEquals("Ali", sara.await<ServerMessage.Cup>().cup!!.partner)
        assertEquals("Sara", ali.await<ServerMessage.Cup> { it.cup?.partner?.isNotEmpty() == true }.cup!!.partner, "Ali hears it at once")
        // Hamza signs up with Omar's code, which the server knows from Omar being online.
        hamza.say(ClientMessage.CupSignUp(shortCodeOf("omar-2")))
        assertEquals(shortCodeOf("omar-2"), hamza.await<ServerMessage.Cup>().cup!!.waitingFor)
        omar.say(ClientMessage.CupSignUp())
        assertEquals("Hamza", omar.await<ServerMessage.Cup>().cup!!.partner)
        omar.say(ClientMessage.CupLeave)
        assertFalse(omar.await<ServerMessage.Cup>().cup!!.mine)
        omar.say(ClientMessage.CupSignUp())
        assertEquals("Hamza", omar.await<ServerMessage.Cup>().cup!!.partner)

        now = friday
        ali.say(ClientMessage.AskCup)
        val drawn = ali.await<ServerMessage.Cup> { it.cup?.phase == CupPhase.RUNNING }.cup!!
        assertEquals("W20261225", drawn.tournamentId)
        assertEquals(2, drawn.pairs)
        ali.say(ClientMessage.AskTournament(drawn.tournamentId!!))
        val bracket = assertNotNull(ali.await<ServerMessage.TournamentIs>().tournament)
        assertEquals(listOf("Ali و Sara", "Hamza و Omar"), bracket.teams)
        // Nobody may settle a cup's match by hand.
        ali.say(ClientMessage.SetTournamentWinner(bracket.id, 0, 0, 0))
        assertNull(ali.await<ServerMessage.TournamentIs>().tournament!!.champion)
    }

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
}
