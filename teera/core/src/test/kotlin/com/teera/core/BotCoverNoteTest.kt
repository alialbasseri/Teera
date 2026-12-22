package com.teera.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * When somebody leaves or drops mid-match and a bot keeps their chair, the rest of the table
 * hears it once; when they come back, the table hears that too.
 */
class BotCoverNoteTest {
    private var now = 50_000L

    private fun dealtRoom(): Room = Room("KHAN", hostId = "a", clock = { now }).apply {
        listOf("a" to "Ali", "b" to "Sara", "c" to "Omar", "d" to "Noor").forEach { (id, name) -> join(id, name) }
        start("a", seed = 7)
    }

    private fun Room.Output.notes(): List<Pair<String, String>> =
        direct.mapNotNull { (to, m) -> (m as? ServerMessage.TableNote)?.let { to to it.text } }

    @Test
    fun `leaving mid-match tells the other three that a bot plays the chair`() {
        val room = dealtRoom()
        val notes = room.leave("b").notes()
        assertEquals(setOf("a", "c", "d"), notes.map { it.first }.toSet())
        assertTrue(notes.all { it.second == "Sara طلع من الطاولة، يلعب بوت بكرسيه لحد ما يرجع" }, notes.toString())
        // Said once: the ticker does not say it again.
        now += Room.RECONNECT_GRACE_MS + 1
        assertTrue(room.noteBotCovers().notes().isEmpty())
    }

    @Test
    fun `a dropped line is told only once the bot really takes over, after the grace`() {
        val room = dealtRoom()
        room.disconnect("c")
        assertTrue(room.noteBotCovers().notes().isEmpty(), "a few seconds of bad signal say nothing")
        now += Room.RECONNECT_GRACE_MS
        val notes = room.noteBotCovers().notes()
        assertEquals(setOf("a", "b", "d"), notes.map { it.first }.toSet())
        assertEquals("Omar انقطع، يلعب بوت بكرسيه لحد ما يرجع", notes.first().second)
        assertTrue(room.noteBotCovers().notes().isEmpty(), "once")
    }

    @Test
    fun `coming back is told, and only after a bot was announced`() {
        val room = dealtRoom()
        room.disconnect("d")
        // Back within the grace: nobody was told anything, so nothing to take back.
        assertTrue(room.join("d", "Noor").notes().isEmpty())

        room.leave("d")
        val back = room.join("d", "Noor").notes()
        assertEquals(setOf("a", "b", "c"), back.map { it.first }.toSet())
        assertEquals("Noor رجع لكرسيه", back.first().second)
    }

    @Test
    fun `the host sending a player out mid-match tells the table a bot carries on`() {
        val room = dealtRoom()
        val notes = room.kick("a", "b").notes()
        assertEquals(setOf("a", "c", "d"), notes.map { it.first }.toSet())
        assertEquals("Sara طلع من الطاولة، يكمل بوت بكرسيه", notes.first().second)
    }

    @Test
    fun `nothing is said before the deal`() {
        val room = Room("KHAN", hostId = "a", clock = { now })
        room.join("a", "Ali")
        room.join("b", "Sara")
        assertTrue(room.leave("b").notes().isEmpty())
    }

    @Test
    fun `somebody playing a bot's chair who leaves is told too, and the bot carries on`() {
        val room = dealtRoom()
        room.join("w", "Hassan") // came late: watches, then takes a chair
        room.disconnect("d")
        now += Room.RECONNECT_GRACE_MS
        room.noteBotCovers()
        val seat = room.seatOf("d")!!
        room.standIn("w", seat)
        val notes = room.leave("w").notes()
        assertEquals(setOf("a", "b", "c"), notes.map { it.first }.toSet())
        assertEquals("Hassan طلع من الطاولة، يلعب بوت بكرسيه", notes.first().second)
    }

    @Test
    fun `giving a chair back mid-match is told`() {
        val room = dealtRoom()
        room.join("w", "Hassan")
        room.disconnect("d")
        val seat = room.seatOf("d")!!
        room.standIn("w", seat)
        val notes = room.standIn("w", null).notes()
        assertTrue(notes.isNotEmpty() && notes.all { it.second == "Hassan قام من الكرسي، يلعب بوت بمكانه" }, notes.toString())
    }
}
