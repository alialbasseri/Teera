package com.teera.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Point 4: while four doubles decide, nobody else can tell who holds them. */
class FourDoublesWaitTest {
    @Test
    fun `the wait shows beside the last game's finisher, never beside the four doubles`() {
        val found = (1L..400L).firstNotNullOfOrNull { seed ->
            Engine.newMatch(Rules.DEFAULT, seats(), seed).takeIf { it.phase == Phase.REDEAL_OFFER }
        }
        val dealt = assertNotNull(found, "no seed in range dealt four doubles")
        val asked = dealt.actingSeat!!
        val finisher = (asked + 1) % Pack.PLAYERS
        val state = dealt.copy(lastGame = GameResult(1, GameEnd.X, finisher, listOf(0, 0, 0, 0), listOf(0, 0), finisher))

        assertEquals(asked, state.viewFor(asked, "ROOM").actingSeat, "the one deciding sees their own question")
        assertTrue(state.viewFor(asked, "ROOM").isYourMove)
        for (seat in 0 until Pack.PLAYERS) {
            if (seat == asked) continue
            val view = state.viewFor(seat, "ROOM")
            assertNotEquals(asked, view.actingSeat, "seat $seat must not see who holds the doubles")
            if (seat == finisher) assertNull(view.actingSeat) else assertEquals(finisher, view.actingSeat)
            assertTrue(!view.isYourMove)
        }
    }
}
