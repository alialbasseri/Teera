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
            // Rows bend before the reach (plus the step across); the arm stepping on may go further.
            assertTrue(layout.width <= 2 * 6f + 2f || layout.height > 2 * 8f, "seed $seed: ${layout.width}×${layout.height}")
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
}
