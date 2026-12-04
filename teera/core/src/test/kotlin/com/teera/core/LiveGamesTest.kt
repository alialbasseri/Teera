package com.teera.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A game shows in the list for anyone to watch only once one of its players says so. */
class LiveGamesTest {
    private fun dealt(): Room = Room("KHAN", hostId = "a").apply {
        listOf("a" to "Ali", "b" to "Sara", "c" to "Omar").forEach { (id, name) -> join(id, name) }
        setBot("a", 3, true, Difficulty.NORMAL)
        start("a", seed = 5)
    }

    @Test
    fun `a table is in the list until a player hides it, and any one of them can`() {
        val room = dealt()
        val listed = assertNotNull(room.liveGame(), "tables are open to watchers unless hidden")
        assertEquals(listOf("Ali", "Sara", "Omar", "بوت"), listed.names)
        room.join("w", "Hassan")
        room.setListed("w", false)
        assertTrue(assertNotNull(room.liveGame()).open, "a watcher cannot hide somebody else's game")
        assertEquals(1, assertNotNull(room.liveGame()).watchers)

        room.setListed("c", false)
        assertNull(room.liveGame(), "hidden: an older list does not show it")
        assertFalse(assertNotNull(room.liveGame(everyRoom = true)).open, "the server only counts it")
        assertFalse(room.viewFor("a")!!.listed, "everyone at the table can see it is hidden")

        room.setListed("b", true)
        assertTrue(room.viewFor("b")!!.listed)
    }

    @Test
    fun `a table nobody is at any more drops out of the list`() {
        val room = dealt()
        room.setListed("a", true)
        listOf("a", "b", "c").forEach { room.disconnect(it) }
        assertNull(room.liveGame())
    }
}
