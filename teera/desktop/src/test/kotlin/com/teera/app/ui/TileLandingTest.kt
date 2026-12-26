package com.teera.app.ui

import com.teera.core.Arm
import com.teera.core.Board
import com.teera.core.BoardLayout
import com.teera.core.Domino
import com.teera.core.turnPoint
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Where every bone lands, in each of the four table views (item 23, Ali 20 Dec: "check how
 * every tile lands, not only doubles"). Whole games laid at random, every bone of them in
 * turn, on felts from a small phone's to a computer's, seen from each of the four chairs:
 *
 * - A, B and D: every bone on the table stays on the felt.
 * - all four, the camera too: every end that can be played on, and the round target beyond
 *   it, stays on the felt, so the bone laid there is seen landing.
 * - every double lies across the line, every other bone along it.
 */
class TileLandingTest {

    private fun games(seed: Int): List<Board> {
        val random = Random(seed)
        val pool = (0..6).flatMap { a -> (a..6).map { b -> Domino.of(a, b) } }.toMutableList()
        pool.remove(Domino.of(6, 6))
        var board = Board().open(Domino.of(6, 6))
        val every = mutableListOf(board)
        repeat(200) {
            val arm = Arm.ALL[random.nextInt(4)]
            val fits = pool.filter { board.accepts(it, arm) }
            if (fits.isNotEmpty()) {
                val pick = fits[random.nextInt(fits.size)]
                board = board.place(pick, arm)
                pool.remove(pick)
                every += board
            }
        }
        return every
    }

    private enum class View(val units: Float, val camera: Boolean = false, val straight: Boolean = false) {
        B_ROW(SNAKE_UNITS_ACROSS), A_EDGES(10.5f), C_CAMERA(10.5f, camera = true), D_OLD(10.5f, straight = true)
    }

    /** The felt left for the bones (dp), from the small phone to the computer, phones held upright and Fold open. */
    private val felts = listOf(290 to 300, 300 to 420, 330 to 470, 340 to 520, 360 to 560, 400 to 620, 760 to 800, 800 to 560, 1300 to 480)

    @Test
    fun `every bone lands on the felt in every view`() {
        var checked = 0
        for (view in View.entries) for (seed in 0 until 60) for (board in games(seed)) for ((wd, hd) in felts) for (seat in 0..3) {
            val w = wd * 2f
            val h = hd * 2f
            val (across, down) = if (view.straight) Float.MAX_VALUE to Float.MAX_VALUE else snakeReach(w, h, view.units)
            val (rx, ry) = if (seat % 2 == 0) across to down else down to across
            val untouched = BoardLayout.compute(board, rx, ry)
            val layout = untouched.turned(seat)
            val frame = if (view.camera) cameraFrameFor(layout, w, h, minUnit = minOf(w, h) / view.units) else frameFor(layout, w, h)
            val what = "$view seed $seed, ${board.size} bones, felt ${wd}x$hd, seat $seat"
            fun onFelt(p: BoardLayout.Placement): Boolean {
                val upright = p.rotationDegrees % 180f != 0f
                val halfW = (if (upright) 0.5f else 1f) * frame.unit
                val halfH = (if (upright) 1f else 0.5f) * frame.unit
                val c = frame.pointOf(p.centreX, p.centreY)
                return c.x - halfW >= -0.5f && c.x + halfW <= w + 0.5f && c.y - halfH >= -0.5f && c.y + halfH <= h + 0.5f
            }
            if (!view.camera) layout.placements.forEach { assertTrue(onFelt(it), "$what: ${it.domino} off the felt") }
            for (arm in Arm.ALL) {
                val end = layout.placements.lastOrNull { it.arm == arm } ?: continue
                assertTrue(onFelt(end), "$what: the end ${end.domino} off the felt")
                // The target sits beyond the end, the way the line now runs (armTarget).
                val last = untouched.placements.last { it.arm == arm }
                val (tx, ty) = turnPoint(last.centreX + last.dirX * 1.5f, last.centreY + last.dirY * 1.5f, seat)
                val t = frame.pointOf(tx, ty)
                assertTrue(t.x in -0.5f..w + 0.5f && t.y in -0.5f..h + 0.5f, "$what: the target past ${end.domino} off the felt")
            }
            for (p in untouched.placements) {
                if (p.isCentre) continue
                val lineAcross = p.dirX != 0
                val lyingAcross = p.rotationDegrees % 180f == 0f
                if (p.domino.isDouble) assertTrue(lineAcross != lyingAcross, "$what: double ${p.domino} along the line")
                else assertTrue(lineAcross == lyingAcross, "$what: ${p.domino} across the line")
            }
            checked++
        }
        assertTrue(checked > 100_000, "only $checked tables")
    }
}
