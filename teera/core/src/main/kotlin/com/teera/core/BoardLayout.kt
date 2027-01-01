package com.teera.core

/**
 * Where every tile sits on the table.
 *
 * Kept out of the UI so the geometry can be unit tested rather than eyeballed on a
 * phone. Coordinates are in tile units: one unit is the short side of a bone, so a bone
 * lying down is 2 by 1. The opening double stands in the middle and the four arms grow
 * away from it, which is the shape Teera actually makes on a table.
 */
object BoardLayout {

    const val TILE_LENGTH = 2f
    const val TILE_WIDTH = 1f

    data class Placement(
        val arm: Arm?,
        val index: Int,
        val domino: Domino,
        /** The face nearer the middle of the table, and the one further out. */
        val inner: Int,
        val outer: Int,
        val centreX: Float,
        val centreY: Float,
        /** 0 means lying left to right; 90 means standing on end. */
        val rotationDegrees: Float,
        val isCentre: Boolean = false,
        /**
         * Which way the line of play runs through this tile, on the untouched table: an arm
         * that bends at the edge of the felt runs back along a new row. The face nearer the
         * middle ([inner]) is the one this way runs from.
         */
        val dirX: Int = 0,
        val dirY: Int = 0,
    )

    data class Layout(
        val placements: List<Placement>,
        val minX: Float,
        val minY: Float,
        val maxX: Float,
        val maxY: Float,
    ) {
        val width: Float get() = maxX - minX
        val height: Float get() = maxY - minY

        /**
         * The same table turned [quarterTurns] times clockwise, as seen from another chair.
         * Each tile keeps which face points where along its arm; only where it sits and
         * which way it lies turn with the table.
         */
        fun turned(quarterTurns: Int): Layout {
            val k = ((quarterTurns % 4) + 4) % 4
            if (k == 0) return this
            var result = this
            repeat(k) {
                result = Layout(
                    placements = result.placements.map {
                        it.copy(centreX = -it.centreY, centreY = it.centreX, rotationDegrees = it.rotationDegrees + 90f)
                    },
                    minX = -result.maxY,
                    minY = result.minX,
                    maxX = -result.minY,
                    maxY = result.maxX,
                )
            }
            return result
        }
    }

    private val EMPTY = Layout(emptyList(), 0f, 0f, 0f, 0f)

    /**
     * [reachX] and [reachY] are how far from the middle, in tile units, a row may run before
     * it bends round (a snake), so a long game keeps its bones big instead of shrinking the
     * whole cross to fit. Left out, the arms run straight as they always did.
     */
    fun compute(board: Board, reachX: Float = Float.MAX_VALUE, reachY: Float = Float.MAX_VALUE): Layout {
        val centre = board.centre ?: return EMPTY

        val placements = mutableListOf<Placement>()

        // The opening double stands upright in the middle, so the east and west arms run
        // off its long sides and the north and south arms off its ends.
        placements += Placement(
            arm = null,
            index = 0,
            domino = centre,
            inner = centre.low,
            outer = centre.high,
            centreX = 0f,
            centreY = 0f,
            rotationDegrees = 90f,
            isCentre = true,
        )

        for (arm in Arm.ALL) {
            val tiles = board.tilesOn(arm)
            // Where the arm must turn early so that no double sits at a corner: found by laying
            // the arm out, finding a double next to a turn, and moving the turn back before it.
            val forced = mutableSetOf<Int>()
            val accepted = mutableSetOf<Int>()
            var laid = layArm(arm, tiles, reachX, reachY, forced)
            repeat(tiles.size) {
                val bad = cornerDouble(laid, accepted) ?: return@repeat
                val fix = (bad - 1 downTo maxOf(1, bad - 8)).firstOrNull { j ->
                    if (j in forced || tiles[j].isDouble) return@firstOrNull false
                    val trial = layArm(arm, tiles, reachX, reachY, forced + j)
                    val again = cornerDouble(trial, accepted)
                    again == null || again > bad
                }
                if (fix == null) accepted += bad else { forced += fix; laid = layArm(arm, tiles, reachX, reachY, forced) }
            }
            placements += laid
        }

        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (placement in placements) {
            val upright = placement.rotationDegrees != 0f
            val halfWide = if (upright) TILE_WIDTH / 2f else TILE_LENGTH / 2f
            val halfTall = if (upright) TILE_LENGTH / 2f else TILE_WIDTH / 2f
            minX = minOf(minX, placement.centreX - halfWide)
            maxX = maxOf(maxX, placement.centreX + halfWide)
            minY = minOf(minY, placement.centreY - halfTall)
            maxY = maxOf(maxY, placement.centreY + halfTall)
        }
        return Layout(placements, minX, minY, maxX, maxY)
    }

    /**
     * The first double on an arm that sits at a corner, the bone before or after it running
     * another way, leaving out the ones in [accepted] that no earlier turn can mend.
     */
    private fun cornerDouble(laid: List<Placement>, accepted: Set<Int>): Int? {
        for (k in laid.indices) {
            val p = laid[k]
            if (!p.domino.isDouble || k in accepted) continue
            val before = laid.getOrNull(k - 1)
            val after = laid.getOrNull(k + 1)
            val bent = (before != null && (before.dirX != p.dirX || before.dirY != p.dirY)) ||
                (after != null && (after.dirX != p.dirX || after.dirY != p.dirY))
            if (bent) return k
        }
        return null
    }

    private fun layArm(arm: Arm, tiles: List<LaidTile>, reachX: Float, reachY: Float, forced: Set<Int>): List<Placement> {
        val placements = mutableListOf<Placement>()
        val (ax, ay) = arm.axis
        val (px, py) = arm.bend
        // Along the arm's own axis, how far out its first row may reach before it bends.
        val reach = if (arm.isHorizontal) reachX else reachY
        var cx = ax * startOffset(arm)
        var cy = ay * startOffset(arm)
        var dx = ax
        var dy = ay
        // After the step across, the row runs back the other way.
        var nextX = -ax
        var nextY = -ay
        // The double just laid across the line, if the last tile was one: a turn right after
        // it goes off the double's end, an L, rather than a tile lying on top of it.
        var doubleX = 0f
        var doubleY = 0f
        var lastWasDouble = false
        var carryOn = false
        tiles.forEachIndexed { index, laid ->
            val double = laid.isDouble
            val along = dx == ax && dy == ay || dx == -ax && dy == -ay
            val outwardRow = dx == ax && dy == ay
            val centreX: Float
            val centreY: Float
            val rotation: Float
            var crosswise = false
            if (along) {
                val span = if (double) TILE_WIDTH else TILE_LENGTH
                val endX = cx + dx * span
                val endY = cy + dy * span
                val outward = endX * ax + endY * ay
                fun fitsFrom(fromX: Float, fromY: Float, isDouble: Boolean, afterDouble: Boolean): Boolean {
                    val step = if (isDouble) TILE_WIDTH else TILE_LENGTH
                    val out = (fromX + dx * step) * ax + (fromY + dy * step) * ay
                    return when {
                        // A double takes one short side and stays in the line.
                        outwardRow && isDouble -> true
                        // A row runs straight as far as the felt allows; it only bends once it
                        // is out far enough for the row back to clear the middle. After a
                        // double the turn comes off its middle, further in, so the double must
                        // be a short side further out for the row back to clear the middle.
                        // Right after a double the bone always runs straight on, past the reach
                        // if it must (the table then shrinks a little to fit): a double is never
                        // the corner of a turn.
                        outwardRow -> out <= reach || afterDouble ||
                            fromX * ax + fromY * ay < MIN_BEND_OUT + (if (afterDouble) TILE_WIDTH else 0f)
                        // A double on the row back may come a short side nearer the middle: it
                        // is no longer than it is wide, so it still clears the arm beside.
                        isDouble -> out >= RETURN_CLEAR
                        else -> out - TILE_WIDTH >= RETURN_CLEAR
                    }
                }
                var fits = fitsFrom(cx, cy, double, lastWasDouble)
                // A bone the arm must turn at, so that a double further on is never at a corner.
                if (!double && index in forced && (!outwardRow ||
                        cx * ax + cy * ay >= MIN_BEND_OUT + (if (lastWasDouble) TILE_WIDTH else 0f))) fits = false
                if (fits) {
                    centreX = cx + dx * span / 2f
                    centreY = cy + dy * span / 2f
                    rotation = if (dx != 0f) (if (double) 90f else 0f) else (if (double) 0f else 90f)
                    crosswise = double
                    cx = endX; cy = endY
                } else if (lastWasDouble) {
                    // The turn off a double: this bone runs on from the double's end, square
                    // to the row, centred on it like the double's other half.
                    nextX = -dx; nextY = -dy
                    dx = px; dy = py
                    centreX = doubleX + dx * TILE_LENGTH
                    centreY = doubleY + dy * TILE_LENGTH
                    rotation = if (dx != 0f) 0f else 90f
                    cx = centreX + dx * TILE_LENGTH / 2f
                    cy = centreY + dy * TILE_LENGTH / 2f
                } else if (double) {
                    // A double never makes the turn itself: it lies across the line where it
                    // is, and the turn comes off its end with the next bone.
                    centreX = cx + dx * TILE_WIDTH / 2f
                    centreY = cy + dy * TILE_WIDTH / 2f
                    rotation = if (dx != 0f) 90f else 0f
                    crosswise = true
                    cx += dx * TILE_WIDTH; cy += dy * TILE_WIDTH
                } else {
                    // The step across: a whole tile at a right angle, off the end of the row.
                    nextX = -dx; nextY = -dy
                    centreX = cx + dx * TILE_WIDTH / 2f + px * TILE_WIDTH / 2f
                    centreY = cy + dy * TILE_WIDTH / 2f + py * TILE_WIDTH / 2f
                    dx = px; dy = py
                    rotation = if (dx != 0f) 0f else 90f
                    cx = centreX + dx * TILE_LENGTH / 2f
                    cy = centreY + dy * TILE_LENGTH / 2f
                }
            } else if (double) {
                // A double straight after the step across lies across the step's own line, and
                // the step runs on past it with the next bone, so the double is never a corner.
                centreX = cx + dx * TILE_WIDTH / 2f
                centreY = cy + dy * TILE_WIDTH / 2f
                rotation = if (dx != 0f) 90f else 0f
                crosswise = true
                cx += dx * TILE_WIDTH; cy += dy * TILE_WIDTH
                carryOn = true
            } else if (carryOn || index in forced) {
                // The bone after that double carries the step on in a straight line; so does a
                // bone that must keep a double further on clear of the row back's corner.
                centreX = cx + dx * TILE_LENGTH / 2f
                centreY = cy + dy * TILE_LENGTH / 2f
                rotation = if (dx != 0f) 0f else 90f
                cx += dx * TILE_LENGTH; cy += dy * TILE_LENGTH
                carryOn = false
            } else {
                // Off the step across into the next row, back the other way.
                centreX = cx + dx * TILE_WIDTH / 2f + nextX * TILE_WIDTH / 2f
                centreY = cy + dy * TILE_WIDTH / 2f + nextY * TILE_WIDTH / 2f
                dx = nextX; dy = nextY
                rotation = if (dx != 0f) 0f else 90f
                cx = centreX + dx * TILE_LENGTH / 2f
                cy = centreY + dy * TILE_LENGTH / 2f
            }
            lastWasDouble = crosswise
            if (crosswise) { doubleX = centreX; doubleY = centreY }
            placements += Placement(
                arm = arm,
                index = index,
                domino = laid.domino,
                inner = laid.inner,
                outer = laid.outer,
                centreX = centreX,
                centreY = centreY,
                rotationDegrees = rotation,
                dirX = dx.toInt(),
                dirY = dy.toInt(),
            )
        }
        return placements
    }

    /** How far back towards the middle a row that has bent may come: clear of the arm beside it. */
    private const val RETURN_CLEAR = 1f

    /** How far out a row must have come before it may bend: the row back needs a whole bone. */
    private const val MIN_BEND_OUT = 3f

    /** How far the first tile of an arm starts from the middle of the opening double. */
    private fun startOffset(arm: Arm): Float =
        if (arm.isHorizontal) TILE_WIDTH / 2f else TILE_LENGTH / 2f

}

private val Arm.isHorizontal: Boolean get() = this == Arm.EAST || this == Arm.WEST

/** The way an arm grows, as a step in x and y. */
private val Arm.axis: Pair<Float, Float>
    get() = when (this) {
        Arm.EAST -> 1f to 0f
        Arm.WEST -> -1f to 0f
        Arm.NORTH -> 0f to -1f
        Arm.SOUTH -> 0f to 1f
    }

/**
 * Which way an arm steps across when it bends: each arm turns the same way round (east
 * down, south left, west up, north right), so each fills its own quarter of the table and
 * no two ever meet.
 */
private val Arm.bend: Pair<Float, Float>
    get() = when (this) {
        Arm.EAST -> 0f to 1f
        Arm.SOUTH -> -1f to 0f
        Arm.WEST -> 0f to -1f
        Arm.NORTH -> 1f to 0f
    }


/** A point on the table turned [quarterTurns] times clockwise, as [BoardLayout.Layout.turned] turns tiles. */
fun turnPoint(x: Float, y: Float, quarterTurns: Int): Pair<Float, Float> {
    var px = x
    var py = y
    repeat(((quarterTurns % 4) + 4) % 4) {
        val nx = -py
        py = px
        px = nx
    }
    return px to py
}
