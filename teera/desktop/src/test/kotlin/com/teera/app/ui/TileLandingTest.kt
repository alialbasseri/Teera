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

    private enum class View(val units: Float, val camera: Boolean = false, val straight: Boolean = false, val bend: Float = 0f) {
        B_ROW(SNAKE_UNITS_ACROSS), A_EDGES(10.5f), C_CAMERA(10.5f, camera = true),
        D_OLD(10.5f, straight = true), D_OLD_BENDS(10.5f, straight = true, bend = 18f)
    }

    /** The felt left for the bones (dp), from the small phone to the computer, phones held upright and Fold open. */
    private val felts = listOf(290 to 300, 300 to 420, 330 to 470, 340 to 520, 360 to 560, 400 to 620, 760 to 800, 800 to 560, 1300 to 480)

    @Test
    fun `every bone lands on the felt in every view`() {
        var checked = 0
        for (view in View.entries) for (seed in 0 until 60) for (board in games(seed)) for ((wd, hd) in felts) for (seat in 0..3) {
            val w = wd * 2f
            val h = hd * 2f
            val (rx, ry) = reachFor(board, w, h, seat, view.straight, view.bend, view.units)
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

    @Test
    fun `the old table runs straight until its bones would get too small, then bends`() {
        val w = 380f * 2
        val h = 520f * 2
        var bent = 0
        for (seed in 0 until 60) {
            var wasBent = false
            for (board in games(seed)) {
                val (rx, _) = reachFor(board, w, h, 0, straight = true, bendBelowUnits = 18f, unitsAcross = 10.5f)
                val bends = rx != Float.MAX_VALUE
                val straightUnit = frameFor(BoardLayout.compute(board), w, h).unit
                if (!bends) assertTrue(straightUnit >= minOf(w, h) / 18f - 0.01f, "seed $seed: straight with bones smaller than the limit")
                else {
                    assertTrue(straightUnit < minOf(w, h) / 18f, "seed $seed: bent while straight bones were big enough")
                    // Once bent, the bones are kept at the limit or close to it, not shrunk away.
                    val unit = frameFor(BoardLayout.compute(board, rx, reachFor(board, w, h, 0, true, 18f, 10.5f).second), w, h).unit
                    assertTrue(unit >= straightUnit - 0.01f, "seed $seed: bending made the bones smaller")
                }
                // A game only grows, so once the table bends it stays bent: no jumping back and forth.
                assertTrue(!wasBent || bends, "seed $seed: straightened again after bending")
                wasBent = bends
            }
            if (wasBent) bent++
        }
        assertTrue(bent > 0, "no game was long enough to bend")
        // 0: the old table exactly as it was, never bending.
        val longest = games(0).last()
        assertTrue(reachFor(longest, w, h, 0, straight = true, bendBelowUnits = 0f, unitsAcross = 10.5f).first == Float.MAX_VALUE)
    }

    @Test
    fun `a pinched table glides to a bone that lands out of sight`() {
        val w = 800f
        val h = 1000f
        val zoom = 2f
        // Pinched into the top left: a bone landing at the bottom right is out of sight.
        val goal = glideTo(androidx.compose.ui.geometry.Offset(700f, 900f), zoom, androidx.compose.ui.geometry.Offset.Zero, w, h, 60f)
        assertTrue(goal != null)
        val seenX = goal!!.x + 700f * zoom
        val seenY = goal.y + 900f * zoom
        assertTrue(seenX in 0f..w && seenY in 0f..h, "still out of sight at $seenX,$seenY")
        // The table still fills the screen.
        assertTrue(goal.x in w * (1 - zoom)..0f && goal.y in h * (1 - zoom)..0f)
        // A bone that lands in sight moves nothing.
        assertTrue(glideTo(androidx.compose.ui.geometry.Offset(100f, 100f), zoom, androidx.compose.ui.geometry.Offset.Zero, w, h, 60f) == null)
    }
}
