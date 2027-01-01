package com.teera.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Arms that bend at the edge of the felt (Ali, Dec 2026: the bones got tiny and far away
 * because the cross only ever shrank to fit). Whatever the game, no two bones may lie on
 * each other, rows stay inside the reach they were given while there is room, and the
 * line of play keeps its faces in order.
 */
class SnakeLayoutTest {

    private data class Box(val x0: Float, val y0: Float, val x1: Float, val y1: Float)

    private fun boxOf(p: BoardLayout.Placement): Box {
        val upright = p.rotationDegrees % 180f != 0f
        val hw = if (upright) 0.5f else 1f
        val hh = if (upright) 1f else 0.5f
        return Box(p.centreX - hw, p.centreY - hh, p.centreX + hw, p.centreY + hh)
    }

    /** A whole game's worth of bones laid at random, as far as they go. */

    private fun randomBoard(seed: Int): Board {
        val random = Random(seed)
        val pool = (0..6).flatMap { a -> (a..6).map { b -> Domino.of(a, b) } }.toMutableList()
        pool.remove(Domino.of(6, 6))
        var board = Board().open(Domino.of(6, 6))
        repeat(200) {
            val arm = Arm.ALL[random.nextInt(4)]
            val fits = pool.filter { board.accepts(it, arm) }
            if (fits.isNotEmpty()) {
                val pick = fits[random.nextInt(fits.size)]
                board = board.place(pick, arm)
                pool.remove(pick)
            }
        }
        return board
    }

    private fun assertNoOverlap(layout: BoardLayout.Layout, what: String) {
        val boxes = layout.placements.map(::boxOf)
        for (i in boxes.indices) for (j in 0 until i) {
            val a = boxes[i]; val b = boxes[j]
            val w = minOf(a.x1, b.x1) - maxOf(a.x0, b.x0)
            val h = minOf(a.y1, b.y1) - maxOf(a.y0, b.y0)
            assertTrue(w <= 0.001f || h <= 0.001f, "$what: ${layout.placements[i].domino} lies on ${layout.placements[j].domino}")
        }
    }

    @Test
    fun `bent arms never lie on each other`() {
        for (seed in 0 until 300) {
            val board = randomBoard(seed)
            for ((rx, ry) in listOf(4f to 6f, 5f to 7f, 6f to 9f, 7f to 7f, 3f to 3f, 9f to 12f)) {
                assertNoOverlap(BoardLayout.compute(board, rx, ry), "seed $seed reach $rx×$ry")
            }
        }
    }

    @Test
    fun `a long game stays near the size it was given`() {
        for (seed in 0 until 100) {
            val board = randomBoard(seed)
            val layout = BoardLayout.compute(board, 6f, 8f)
            // Rows bend at the reach (plus the step across); the arm stepping on may go further,
            // and a bone after a double runs straight on, and a step across carries on past a
            // double, so a double is never a corner: up to a bone and a half further across.
            assertTrue(layout.width <= 2 * 6f + 5.5f || layout.height > 2 * 8f, "seed $seed: ${layout.width}×${layout.height}")
            val straight = BoardLayout.compute(board)
            assertTrue(
                maxOf(layout.width / 13f, layout.height / 17f) <= maxOf(straight.width / 13f, straight.height / 17f) + 0.001f,
                "seed $seed: bending made it no smaller to fit",
            )
        }
    }

    @Test
    fun `each bone follows on from the one before`() {
        for (seed in 0 until 50) {
            val board = randomBoard(seed)
            val layout = BoardLayout.compute(board, 5f, 7f)
            for (arm in Arm.ALL) {
                val tiles = layout.placements.filter { it.arm == arm }
                tiles.zipWithNext { a, b ->
                    val gap = kotlin.math.hypot(b.centreX - a.centreX, b.centreY - a.centreY)
                    assertTrue(gap in 0.99f..2.01f, "seed $seed $arm: ${a.domino} to ${b.domino} are $gap apart")
                    assertEquals(a.outer, b.inner)
                }
            }
        }
    }

    @Test
    fun `without a reach the arms run straight as before`() {
        val board = randomBoard(7)
        val layout = BoardLayout.compute(board)
        layout.placements.filter { !it.isCentre }.forEach {
            when (it.arm) {
                Arm.EAST, Arm.WEST -> assertEquals(0f, it.centreY)
                else -> assertEquals(0f, it.centreX)
            }
        }
    }

    /**
     * Ali, Dec 22 2026: where a row turned right after a double, the next bone lay on top of
     * the double, offset, and the turn looked crooked. A double lies across the line, and a
     * turn after it comes straight off its end, so the bone after a double is always square
     * with it: straight on along the line, or straight off its end.
     */
    @Test
    fun `a turn after a double comes straight off its end`() {
        for (seed in 0 until 300) {
            val board = randomBoard(seed)
            for ((rx, ry) in listOf(3.75f to 8.6f, 5.5f to 5.9f, 4f to 6f, 3f to 3f, 7f to 9f)) {
                val layout = BoardLayout.compute(board, rx, ry)
                for (arm in Arm.ALL) {
                    layout.placements.filter { it.arm == arm }.zipWithNext { a, b ->
                        if (a.domino.isDouble) {
                            val ddx = b.centreX - a.centreX
                            val ddy = b.centreY - a.centreY
                            assertTrue(
                                kotlin.math.abs(ddx) < 0.001f || kotlin.math.abs(ddy) < 0.001f,
                                "seed $seed reach $rx×$ry $arm: ${b.domino} sits off to the side of ${a.domino}",
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `every double lies across the line`() {
        for (seed in 0 until 200) {
            val layout = BoardLayout.compute(randomBoard(seed), 5f, 7f)
            layout.placements.filter { !it.isCentre && it.domino.isDouble }.forEach {
                val expected = if (it.dirX != 0) 90f else 0f
                assertEquals(expected, it.rotationDegrees, "seed $seed: ${it.domino} on ${it.arm} lies along the line")
            }
        }
    }

    @Test
    fun `a double never sits at the corner of a turn`() {
        for ((reachX, reachY) in listOf(5f to 7f, 5.5f to 5.9f, 4f to 6f, 7f to 4.5f, 6f to 9f)) {
            for (seed in 0 until 300) {
                val layout = BoardLayout.compute(randomBoard(seed), reachX, reachY)
                for (arm in Arm.ALL) {
                    val tiles = layout.placements.filter { it.arm == arm }
                    tiles.zipWithNext().forEach { (a, b) ->
                        if (a.domino.isDouble) {
                            assertTrue(
                                a.dirX == b.dirX && a.dirY == b.dirY,
                                "seed $seed reach $reachX,$reachY: the bone after ${a.domino} on $arm turns at the double",
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `a row runs straight to its reach before it turns`() {
        for (seed in 0 until 100) {
            val layout = BoardLayout.compute(randomBoard(seed), 5.5f, 5.9f)
            for (arm in Arm.ALL) {
                val tiles = layout.placements.filter { it.arm == arm }
                val firstTurn = tiles.indexOfFirst { it.dirX != tiles.first().dirX || it.dirY != tiles.first().dirY }
                if (firstTurn <= 0) continue
                val last = tiles[firstTurn - 1]
                // A turn may come one bone early so that a double never sits at its corner.
                if (tiles[firstTurn].domino.isDouble) continue
                val (ax, ay) = tiles.first().dirX to tiles.first().dirY
                val span = if (last.domino.isDouble) 0.5f else 1f
                val end = (last.centreX * ax + last.centreY * ay) + span
                val reach = if (ax != 0) 5.5f else 5.9f
                // The row only turned because the next bone would have passed the reach.
                assertTrue(end + 2f > reach, "seed $seed $arm turned at $end, well short of $reach")
            }
        }
    }
}
