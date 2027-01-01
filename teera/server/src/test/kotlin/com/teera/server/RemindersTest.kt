package com.teera.server

import com.teera.core.DayBlock
import com.teera.core.NotifyDefault
import com.teera.core.NotifyPrefs
import com.teera.room.NotifyGate
import com.teera.room.Pusher
import com.teera.room.RoomRegistry
import java.time.LocalDateTime
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.h2.jdbcx.JdbcDataSource

class RemindersTest {
    private fun at(day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(2026, 11, day, hour, minute).atZone(SqlRecords.ZONE).toInstant().toEpochMilli()

    private var now = at(9, 12, 0)

    private fun books() = SqlRecords(
        JdbcDataSource().apply { setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1") },
        clock = { now },
    )

    private val sent = CopyOnWriteArrayList<Pair<String, String>>()
    private val pusher = object : Pusher {
        override fun notify(playerId: String, title: String, body: String, data: Map<String, String>) {
            sent += playerId to "$title|$body"
        }
    }

    @Test
    fun `a month of three a day never repeats a line`() {
        val lines = (0 until 90).map { ReminderLines.pick("player-1", it, "Ali", null, null, 0) }
        assertEquals(90, lines.map { it.first }.toSet().size, "every line once")
        assertEquals(90, lines.map { it.second }.toSet().size, "and every one reads differently")
        assertEquals(ReminderLines.LINES.size, ReminderLines.LINES.toSet().size)
    }

    private fun twoPlayers(): Pair<SqlRecords, RoomRegistry> {
        val books = books()
        books.playerSeen("ali", "Ali Albasseri", "", 25)
        books.playerSeen("sara", "Sara", "", 25)
        books.flush()
        books.save("ali", "token-ali-000000000000000")
        books.save("sara", "token-sara-00000000000000")
        return books to RoomRegistry()
    }

    /** The player's choices in front of the sender, as on the cloud server, with the page's [default]. */
    private fun gate(books: SqlRecords, default: NotifyDefault = NotifyDefault()) = NotifyGate(
        pusher, books, CoroutineScope(Dispatchers.Unconfined), clock = { now }, defaults = { default },
    )

    @Test
    fun `all day by default - the morning, after the afternoon prayer and the night, once each, and not to somebody playing`() {
        now = at(9, 6, 0)
        val (books, registry) = twoPlayers()
        val reminders = Reminders(books, gate(books), registry, clock = { now })

        // Before ten in the morning: nothing. Late in the morning window: Ali (away since six) gets one.
        now = at(9, 9, 30)
        assertEquals(0, reminders.round())
        now = at(9, 11, 59)
        // Sara has the app open: no nudge for her.
        registry.online["sara"] = RoomRegistry.Present("Sara", "", java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap()))
        assertEquals(1, reminders.round())
        assertEquals("ali", sent.single().first)
        // Same window again: nothing new.
        assertEquals(0, reminders.round())
        // Three a day spread over the day: none at noon, one after the afternoon prayer, one at night.
        now = at(9, 15, 59)
        assertEquals(0, reminders.round())
        now = at(9, 19, 59)
        assertEquals(1, reminders.round())
        now = at(9, 23, 44)
        assertEquals(1, reminders.round())
        assertEquals(3, sent.map { it.second }.toSet().size, "a different line each time")
        // After a quarter to midnight, and after midnight: nothing (the late hours are off by default).
        now = at(9, 23, 50)
        assertEquals(0, reminders.round())
        now = at(10, 1, 0)
        assertEquals(0, reminders.round())
    }

    @Test
    fun `evening only is the player's own choice, and it stays theirs`() {
        now = at(9, 6, 0)
        val (books, registry) = twoPlayers()
        val gate = gate(books)
        gate.set("ali", NotifyPrefs(blocks = DayBlock.EVENING, chosen = true))
        books.flush()
        val reminders = Reminders(books, gate, registry, clock = { now })
        now = at(9, 11, 59)
        reminders.round()
        assertEquals(listOf("sara"), sent.map { it.first }, "Sara keeps the default, Ali chose the evening")
        for (time in listOf(at(9, 19, 59), at(9, 23, 44))) {
            sent.clear()
            now = time
            reminders.round()
            assertEquals(setOf("ali", "sara"), sent.map { it.first }.toSet())
        }
    }

    @Test
    fun `the page's default holds for whoever has not chosen, and a phone from before counts as not chosen`() {
        now = at(9, 6, 0)
        val (books, registry) = twoPlayers()
        val gate = gate(books, NotifyDefault(blocks = DayBlock.EVENING, cap = 2))
        // Sara's app is from before 3.0's default: it sent the old default, untouched.
        gate.set("sara", NotifyPrefs(blocks = setOf("noon", "asr", "evening"), cap = 3))
        // Ali set all day himself.
        gate.set("ali", NotifyPrefs(blocks = DayBlock.DEFAULT, chosen = true))
        books.flush()
        val reminders = Reminders(books, gate, registry, clock = { now })
        now = at(9, 11, 59)
        reminders.round()
        assertEquals(listOf("ali"), sent.map { it.first })
        sent.clear()
        now = at(9, 19, 59)
        reminders.round()
        assertEquals(setOf("ali", "sara"), sent.map { it.first }.toSet())
    }

    @Test
    fun `turned off, they stop`() {
        val books = books()
        books.playerSeen("ali", "Ali", "", 25)
        books.flush()
        books.save("ali", "token-ali-000000000000000")
        books.setReminders("ali", false)
        books.flush()
        now = at(9, 18, 59)
        assertEquals(0, Reminders(books, pusher, RoomRegistry(), clock = { now }).round())
    }
}
