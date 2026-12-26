package com.teera.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Item 22: the table in the status bar says the same thing from the phone and from the server's push. */
class LiveStateTest {
    private var now = 50_000L

    private fun dealtRoom(): Room = Room("KHAN", hostId = "a", clock = { now }).apply {
        listOf("a" to "Ali", "b" to "Sara", "c" to "Omar", "d" to "Noor").forEach { (id, name) -> join(id, name) }
        start("a", seed = 7)
    }

    @Test
    fun `whose turn it is, from each chair`() {
        val room = dealtRoom()
        val seat = assertNotNull(room.game?.actingSeat)
        val acting = room.info().seats.first { it.seat == seat }
        val mine = assertNotNull(room.viewFor(acting.playerId)?.liveState())
        assertEquals(LiveState.MINE, mine.kind)
        assertEquals("دورك هسه!", mine.title)
        val other = room.info().seats.first { it.seat != seat }
        val theirs = assertNotNull(room.viewFor(other.playerId)?.liveState())
        assertEquals(LiveState.WAIT, theirs.kind)
        assertEquals("دور ${acting.name}", theirs.title)
        assertEquals("0-0", theirs.chip)
        assertTrue(theirs.text.startsWith("إحنا 0 · هم 0 · لـ "))
        assertEquals("KHAN", theirs.room)
    }

    @Test
    fun `the push's data comes back as the same state`() {
        val state = LiveState(LiveState.MINE, us = 87, them = 60, target = 151, left = 25_000, room = "KHAN")
        val back = assertNotNull(LiveState.fromMap(state.toMap()))
        assertEquals(state, back)
        assertEquals("", back.chip, "the capsule counts the turn's seconds itself")
        assertEquals("دورك", back.copy(left = 0).chip)
        assertNull(LiveState.fromMap(mapOf("kind" to "turn", "code" to "KHAN")), "any other push is left alone")
        assertNull(LiveState.fromMap(mapOf("kind" to "live", "live" to "hack")))
    }

    @Test
    fun `chips stay short enough for the capsule to show them whole`() {
        listOf(
            LiveState(LiveState.WAIT, us = 145, them = 150, target = 151),
            LiveState(LiveState.OVER, us = 151, them = 90, won = true),
            LiveState(LiveState.OVER, us = 90, them = 151),
            LiveState(LiveState.LOBBY, seated = 3),
            LiveState(LiveState.MINE),
            LiveState(LiveState.STREAK, us = 12, left = 3_600_000),
            LiveState.watch("بطولة الأسبوع · النهائي", listOf("أ", "ب"), listOf(140, 150), 151, false, null, "K"),
            LiveState.watch("بطولة الأسبوع · النهائي", listOf("أ", "ب"), listOf(151, 120), 151, true, 1, "K"),
        ).forEach { assertTrue(it.chip.length <= 7, "«${it.chip}»") }
    }

    @Test
    fun `only the players in a chair who look away are counted`() {
        val room = dealtRoom()
        assertEquals(emptyList(), room.absentSeated())
        room.setAway("b", true)
        room.disconnect("c")
        assertEquals(setOf("b", "c"), room.absentSeated().toSet())
        room.setAway("b", false)
        assertEquals(listOf("c"), room.absentSeated())
    }

    @Test
    fun `a cup final keeps its label and names through a push`() {
        val final = LiveState.watch("بطولة الأسبوع · النهائي", listOf("علي وسارة", "عمر ونور"), listOf(151, 112), 151, true, 1, "KHAN")
        assertEquals(final, LiveState.fromMap(final.toMap()))
        assertEquals("علي وسارة فازوا بالنهائي 🏆", final.title)
        assertTrue(LiveState.isFinal("بطولة الأسبوع · النهائي"))
        assertTrue(!LiveState.isFinal("بطولة الأسبوع · نص النهائي"))
        assertTrue(!LiveState.isFinal(null))
        val streak = LiveState(LiveState.STREAK, us = 12, left = 5 * 3_600_000L)
        assertEquals(streak, LiveState.fromMap(streak.toMap()), "five hours to midnight survive the trip")
        assertEquals("ادخل هسه", streak.action)
    }
}
