package com.teera.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The score sheet travels with the view; a finished match sends the table back to its lobby. */
class BackToLobbyTest {
    private fun table(): Room = Room("BOOK", "ali", Rules(target = 60), clock = { 0L }).apply {
        join("ali", "Ali")
        (1..3).forEach { setBot("ali", it, true, Difficulty.NORMAL) }
        start("ali", seed = 7)
    }

    @Test
    fun `every finished game is on the score sheet, and it adds up`() {
        val room = table()
        playOut(room, "ali")
        val view = assertNotNull(room.viewFor("ali"))
        assertEquals(Phase.MATCH_OVER, view.phase)
        assertTrue(view.history.isNotEmpty())
        assertEquals(view.history.map { it.gameNumber }, view.history.map { it.gameNumber }.sorted())
        (0..1).forEach { team ->
            assertEquals(view.scores[team], view.history.sumOf { it.scored[team] }, "team $team adds up")
        }
    }

    @Test
    fun `after the match the table goes back to the lobby together, and can play again`() {
        val room = table()
        assertEquals(Room.Output.NOTHING, room.backToLobby("ali"), "not while the match is on")
        playOut(room, "ali")
        val output = room.backToLobby("ali")
        assertTrue(output.roomChanged)
        assertFalse(room.isStarted)
        assertFalse(room.info().started)
        assertEquals(0, room.seatOf("ali"), "same chair")
        assertTrue(room.start("ali", seed = 9).viewChanged, "and another match starts")
        assertTrue(assertNotNull(room.viewFor("ali")).history.isEmpty(), "with a fresh sheet")
    }

    @Test
    fun `at a table the server filled, whoever took a bot's chair keeps it for the next match`() {
        val room = Room("MTCH", "ali", Rules(target = 60), clock = { 0L }).apply {
            matchmade = true
            join("ali", "Ali")
            (1..3).forEach { setBot("ali", it, true, Difficulty.NORMAL) }
            start("ali", seed = 7)
            join("omar", "Omar")
        }
        room.takeBotChair("omar")
        val seat = assertNotNull(room.seatOf("omar"))
        repeat(20_000) {
            val game = room.game ?: return@repeat
            when {
                game.phase == Phase.MATCH_OVER -> return@repeat
                game.phase == Phase.GAME_OVER -> room.nextGame("ali")
                room.awaitingBot() -> room.stepBot()
                else -> listOf("ali", "omar").firstNotNullOfOrNull { id -> room.viewFor(id)?.legalMoves?.firstOrNull()?.let { id to it } }
                    ?.let { (id, move) -> room.move(id, move) }
            }
        }
        assertEquals(Phase.MATCH_OVER, room.game?.phase)
        room.backToLobby("ali")
        assertEquals(seat, room.seatOf("omar"), "a player now, in the same chair")
        assertFalse(room.isWatching("omar"))
        assertFalse(room.info().seats.first { it.seat == seat }.isBot)
    }
}
