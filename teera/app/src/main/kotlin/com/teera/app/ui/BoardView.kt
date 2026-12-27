package com.teera.app.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.teera.app.ui.theme.Felt
import com.teera.core.Arm
import com.teera.core.Board
import com.teera.core.BoardLayout

/**
 * The table.
 *
 * The opening double sits in the middle with its four arms running off it, which is the
 * shape Teera makes in life. Where every tile goes is worked out by [BoardLayout] in the
 * shared module, so the geometry is unit tested rather than eyeballed on a phone.
 *
 * The ends a chosen tile can reach are real buttons sitting over the table rather than
 * circles painted into the canvas, so they can be tapped, described to a screen reader,
 * and clicked by a test.
 */
@Composable
fun BoardView(
    board: Board,
    modifier: Modifier = Modifier,
    liveArms: Set<Arm> = emptySet(),
    onArmTapped: (Arm) -> Unit = {},
    /** The tile just laid, and where its player sits, so it can be seen arriving. */
    arrival: Arrival? = null,
    /**
     * Quarter turns clockwise, so this player's own side of the opening double points
     * at them: each player sees the table from their own chair.
     */
    quarterTurns: Int = 0,
    /** Things on the table under the bones (a tea glass, a coffee cup): above the felt, below every tile. */
    decor: @Composable BoxScope.() -> Unit = {},
    /** The tile arriving won the game: it is slammed down, the hardest knock of all. */
    slam: Boolean = false,
    /** The felt is laid by whoever holds the board (FeltBed): only the bones are drawn here. */
    bare: Boolean = false,
    /**
     * How many short sides of a bone fit across the table's narrower side before rows bend:
     * smaller is bigger bones. The table's view (the ⋮ menu) sets it.
     */
    unitsAcross: Float = SNAKE_UNITS_ACROSS,
    /**
     * The camera view: the table is brought close to the ends that can be played on rather
     * than fitting every bone, with a small map of the whole table in the corner.
     */
    focusEnds: Boolean = false,
    /**
     * The old table (D): the arms never bend, they run straight out from the opening double and
     * the whole cross shrinks to fit, as the table was before the three views.
     */
    straight: Boolean = false,
    /**
     * With [straight]: once a bone would be smaller than the table's short side over this many,
     * the rows bend round as in the other views (0: never), so a long game stays readable.
     */
    bendBelowUnits: Float = 0f,
) {
    // Worked out once the table's size is known (below): rows bend round at its edges.
    var untouched = BoardLayout.compute(board)
    var layout = untouched.turned(quarterTurns)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // Which way the cross was drawn last frame, so it only turns for a clear gain.
    val turnedLast = remember { mutableStateOf(false) }
    LaunchedEffect(board.isEmpty) { if (board.isEmpty) turnedLast.value = false }

    // A laid tile travels from the hand that played it, turning as it lands.
    val flight = remember { Animatable(1f) }
    // Then it lands. Only a strong move shakes the table: a double, slapped down as they are.
    // Every other tile just lands, so the knock means something when it comes.
    val impact = remember { Animatable(1f) }
    LaunchedEffect(arrival, board.size) {
        if (arrival != null) {
            flight.snapTo(0f)
            impact.snapTo(1f)
            flight.animateTo(1f, tween(440, easing = FastOutSlowInEasing))
            if (arrival.domino.isDouble || slam) {
                impact.snapTo(0f)
                impact.animateTo(1f, tween(IMPACT_MS, easing = androidx.compose.animation.core.LinearEasing))
            }
        }
    }
    val knock = if (slam) 3.2f else 1.8f

    // Two fingers pinch the table closer, as with a photo, when a long game has made the
    // bones small; they also slide it about while it is close. One finger stays for play.
    var zoom by remember { mutableStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(board.isEmpty) { if (board.isEmpty) { zoom = 1f; pan = Offset.Zero } }

    BoxWithConstraints(
        modifier = modifier
            .then(if (bare) Modifier else Modifier.background(Felt.Rail))
            .clipToBounds()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.count { it.pressed } >= 2) {
                            val next = (zoom * event.calculateZoom()).coerceIn(1f, MAX_ZOOM)
                            val centroid = event.calculateCentroid(useCurrent = true)
                            // Keep the spot between the fingers where it is while zooming.
                            val moved = centroid - (centroid - pan) * (next / zoom) + event.calculatePan()
                            zoom = next
                            pan = Offset(
                                moved.x.coerceIn(size.width * (1f - zoom), 0f),
                                moved.y.coerceIn(size.height * (1f - zoom), 0f),
                            )
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        if (board.isEmpty) {
            if (!bare) Canvas(Modifier.fillMaxSize()) {
                val inset = 11f
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Felt.TableLight, Felt.Table, Felt.Deep),
                        center = Offset(size.width / 2f, size.height * 0.42f),
                        radius = size.maxDimension * 0.72f,
                    ),
                    topLeft = Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f),
                )
                drawWeave()
                drawFrame(inset)
                if (com.teera.app.ui.theme.Looks.winter) drawWinterFelt(inset)
            }
            decor()
            Text(
                text = "العب الچفت",
                color = Color.White.copy(alpha = 0.3f),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.align(Alignment.Center),
            )
            return@BoxWithConstraints
        }

        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        // The bones keep a good size: each row runs as far as the felt allows at that size,
        // then bends round (a snake), so a long game no longer shrinks the whole cross.
        val (reachX, reachY) = remember(board, widthPx, heightPx, quarterTurns, straight, bendBelowUnits, unitsAcross) {
            reachFor(board, widthPx, heightPx, quarterTurns, straight, bendBelowUnits, unitsAcross)
        }
        untouched = remember(board, reachX, reachY) { BoardLayout.compute(board, reachX, reachY) }
        layout = remember(untouched, quarterTurns) { untouched.turned(quarterTurns) }
        val target = if (focusEnds) cameraFrameFor(layout, widthPx, heightPx, minUnit = minOf(widthPx, heightPx) / unitsAcross)
        else frameFor(layout, widthPx, heightPx, wasTurned = turnedLast.value)
        SideEffect { turnedLast.value = target.turned }
        // When a new tile makes the table shrink or shift to fit, it glides there rather
        // than jumping, so the eye can follow the line of play.
        val glide = androidx.compose.animation.core.tween<Float>(520, easing = FastOutSlowInEasing)
        val unit by androidx.compose.animation.core.animateFloatAsState(target.unit, glide, label = "unit")
        val originX by androidx.compose.animation.core.animateFloatAsState(target.originX, glide, label = "x")
        val originY by androidx.compose.animation.core.animateFloatAsState(target.originY, glide, label = "y")
        val frame = Frame(unit, originX, originY, target.turned)

        // A table pinched close: a bone laid out of sight brings the view gliding to it, so the
        // player sees where it landed (item 23), then the pinch stays as it was.
        val arrivedAt = arrival?.let { a -> layout.placements.firstOrNull { it.domino == a.domino } }
        LaunchedEffect(arrival, board.size) {
            val landed = arrivedAt ?: return@LaunchedEffect
            if (zoom <= 1.01f) return@LaunchedEffect
            val at = target.pointOf(landed.centreX, landed.centreY)
            val margin = BoardLayout.TILE_LENGTH * target.unit * zoom
            val goal = glideTo(at, zoom, pan, widthPx, heightPx, margin) ?: return@LaunchedEffect
            val from = pan
            androidx.compose.animation.core.animate(0f, 1f, animationSpec = tween(460, easing = FastOutSlowInEasing)) { k, _ ->
                pan = Offset(from.x + (goal.x - from.x) * k, from.y + (goal.y - from.y) * k)
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                    // The knock: a quick shudder that dies away, and a breath of give in the felt.
                    val k = impact.value
                    val shake = if (k < 1f) kotlin.math.sin(k * kotlin.math.PI.toFloat() * 7f) * (1f - k) * 3.2f * knock * density.density else 0f
                    val give = if (k < 1f) 1f - 0.012f * knock * kotlin.math.sin(k * kotlin.math.PI.toFloat()) else 1f
                    scaleX = zoom * give
                    scaleY = zoom * give
                    translationX = pan.x + shake
                    translationY = pan.y + shake * 0.45f
                },
        ) {
        if (!bare) Canvas(Modifier.fillMaxSize()) {
            // Felt laid inside the cabinet: the light falls in the middle and the
            // corners drop away, so the eye goes to the line of play.
            val inset = 11f
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(Felt.TableLight, Felt.Table, Felt.Deep),
                    center = Offset(size.width / 2f, size.height * 0.42f),
                    radius = size.maxDimension * 0.72f,
                ),
                topLeft = Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f),
            )
            drawWeave()
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.5f)),
                    center = Offset(size.width / 2f, size.height * 0.45f),
                    radius = size.maxDimension * 0.72f,
                ),
            )
            drawFrame(inset)
            if (com.teera.app.ui.theme.Looks.winter) drawWinterFelt(inset)
        }
        decor()
        Canvas(Modifier.fillMaxSize()) {
            // The arriving tile is drawn last, so it passes over the others on its way in.
            val arriving = arrival?.let { a -> layout.placements.firstOrNull { it.domino == a.domino } }
            val ordered = layout.placements.filter { it !== arriving } + listOfNotNull(arriving)

            for (placement in ordered) {
                // A tile is drawn lying down and then turned, so the face nearer the
                // middle of the table has to end up pointing inwards.
                // Which way the line runs through it, on the untouched table (rows bend round).
                val inward = placement.dirX < 0 || placement.dirY < 0
                val home = frame.pointOf(placement.centreX, placement.centreY)
                val t = if (placement === arriving) flight.value else 1f
                val from = arrival?.from?.anchor(size.width, size.height, rtl) ?: home
                val spin = if (arrival?.from == SeatSpot.BOTTOM) -38f else 38f

                drawDominoAt(
                    leftFace = if (inward) placement.outer else placement.inner,
                    rightFace = if (inward) placement.inner else placement.outer,
                    centre = Offset(from.x + (home.x - from.x) * t, from.y + (home.y - from.y) * t),
                    width = BoardLayout.TILE_LENGTH * frame.unit * 0.97f,
                    height = BoardLayout.TILE_WIDTH * frame.unit * 0.97f,
                    rotationDegrees = placement.rotationDegrees + frame.twist + spin * (1f - t),
                    highlight = when {
                        placement.isCentre -> Felt.Brass.copy(alpha = 0.75f)
                        placement === arriving && t >= 1f -> Felt.Brass.copy(alpha = 0.45f)
                        else -> null
                    },
                    // Lifted while it travels, so it reads as in the hand and then down.
                    scale = 1f + 0.28f * (1f - t),
                )
            }

            // Dust from under the tile just laid: a ring that spreads and fades, and specks.
            val landed = arriving
            val k = impact.value
            if (landed != null && k < 1f) {
                val at = frame.pointOf(landed.centreX, landed.centreY)
                val reach = BoardLayout.TILE_LENGTH * frame.unit * (0.55f + 0.6f * k) * (if (knock > 1f) 1.25f else 1f)
                drawCircle(
                    color = androidx.compose.ui.graphics.Color(0xFFF3E6C8).copy(alpha = 0.32f * (1f - k)),
                    radius = reach,
                    center = at,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5f * (1f - k) + 0.5f),
                )
                repeat(DUST_SPECKS) { i ->
                    val angle = (i * 360f / DUST_SPECKS + landed.centreX * 37f) * (kotlin.math.PI.toFloat() / 180f)
                    val r = reach * (0.55f + 0.5f * ((i * 7) % 5) / 5f)
                    drawCircle(
                        color = androidx.compose.ui.graphics.Color(0xFFE8DCC0).copy(alpha = 0.55f * (1f - k)),
                        radius = (2.2f + (i % 3)) * (1f - 0.5f * k) * density.density,
                        center = Offset(at.x + kotlin.math.cos(angle) * r, at.y + kotlin.math.sin(angle) * r - 6f * k * density.density),
                    )
                }
            }
        }

        for (arm in liveArms) {
            val end = layout.placements.lastOrNull { it.arm == arm } ?: continue
            val (ax, ay) = armTarget(untouched, arm)
            val (x, y) = com.teera.core.turnPoint(ax, ay, quarterTurns)
            val centre = frame.pointOf(x, y)
            val diameter = with(density) { (frame.unit * 1.05f).toDp() }.coerceAtLeast(44.dp)

            Box(
                modifier = Modifier
                    // Absolute, not offset, and from the top-left corner: the tiles are
                    // painted left to right whatever the phone's language. Right to left,
                    // "start" is the right edge, and the targets landed off the table.
                    .align(androidx.compose.ui.AbsoluteAlignment.TopLeft)
                    .absoluteOffset {
                        androidx.compose.ui.unit.IntOffset(
                            (centre.x - with(density) { diameter.toPx() } / 2f).toInt(),
                            (centre.y - with(density) { diameter.toPx() } / 2f).toInt(),
                        )
                    }
                    .size(diameter)
                    .clip(CircleShape)
                    .background(Felt.Playable.copy(alpha = 0.18f))
                    .border(2.dp, Felt.Playable, CircleShape)
                    .clickable { onArmTapped(arm) }
                    .testTag("arm-${arm.name}"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${end.outer}",
                    color = Felt.Playable,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        }

        // The camera view's map of the whole table, with what is on screen marked.
        if (focusEnds && (layout.width * frame.unit > widthPx + 1f || layout.height * frame.unit > heightPx + 1f)) {
            TableMap(layout, frame, widthPx, heightPx, Modifier.align(Alignment.BottomStart).padding(6.dp))
        }

        if (zoom > 1.01f) {
            Text(
                "رجّع الحجم",
                color = Felt.Parchment,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 16.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable { zoom = 1f; pan = Offset.Zero }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("zoom-reset"),
            )
        }
    }
}

/**
 * The camera view's frame: as close as the ends that can be played on allow (and never
 * further off than the whole table), centred on them, and kept from showing empty felt
 * beyond the bones where the table is bigger than the screen.
 */
internal fun cameraFrameFor(layout: BoardLayout.Layout, width: Float, height: Float, minUnit: Float = 0f): Frame {
    val whole = frameFor(layout, width, height)
    val ends = layout.placements.filter { p -> p.isCentre || layout.placements.lastOrNull { it.arm == p.arm } === p }
    if (ends.isEmpty()) return whole
    val reach = TARGET_REACH + 1f
    val x0 = ends.minOf { it.centreX } - reach
    val x1 = ends.maxOf { it.centreX } + reach
    val y0 = ends.minOf { it.centreY } - reach
    val y1 = ends.maxOf { it.centreY } + reach
    val padding = 14f
    val close = minOf((width - padding * 2) / (x1 - x0), (height - padding * 2) / (y1 - y0))
        .coerceAtMost(minOf(width, height) * MAX_UNIT_SHARE)
    // Never smaller than the view's own size: the camera keeps the bones big and leaves the
    // far bones to the map and a pinch. The board ends short of the side players and clips at its
    // own edge, so a bone past it is cut there, never seen under a player.
    // And every end that can be played on stays on screen with its target, so the bone laid
    // there lands where the player sees it (item 23: on a wide screen the view's own bone size
    // pushed an end, doubles too, off the top or the foot of the felt).
    val ex0 = ends.minOf { it.centreX } - TARGET_REACH
    val ex1 = ends.maxOf { it.centreX } + TARGET_REACH
    val ey0 = ends.minOf { it.centreY } - TARGET_REACH
    val ey1 = ends.maxOf { it.centreY } + TARGET_REACH
    val endsFit = minOf((width - padding * 2) / (ex1 - ex0), (height - padding * 2) / (ey1 - ey0))
    // Item 20: the camera is always closer than the whole table, so view C never looks like A or
    // B: at least a third closer (both ways: the board stops short of the side players and clips at
    // its own edge, and the map shows the rest), but never so close that an end leaves the screen.
    val closer = (whole.unit * CAMERA_CLOSER).coerceAtMost(minOf(width, height) * CAMERA_MAX_SHARE)
    val unit = maxOf(whole.unit, minOf(maxOf(close, minUnit, closer), endsFit).coerceAtMost(minOf(width, height) * CAMERA_MAX_SHARE))
    fun place(lo: Float, hi: Float, endLo: Float, endHi: Float, min: Float, max: Float, room: Float): Float {
        // The whole table fits this way: centre it. Else centre the ends, but show no felt past
        // the bones, and never so far that an end and its target leave the screen.
        if ((max - min + TARGET_REACH * 2) * unit + padding * 2 <= room) return (room - (max - min) * unit) / 2f - min * unit
        val centred = (room - (hi - lo) * unit) / 2f - lo * unit
        val tidyLow = room - max * unit - padding
        val tidyHigh = -min * unit + padding
        val tidy = if (tidyLow <= tidyHigh) centred.coerceIn(tidyLow, tidyHigh) else (room - (max - min) * unit) / 2f - min * unit
        val keepLow = padding - endLo * unit
        val keepHigh = room - padding - endHi * unit
        // (The ends always fit at this size; a hair of rounding can still cross the two bounds.)
        return if (keepLow <= keepHigh) tidy.coerceIn(keepLow, keepHigh) else (keepLow + keepHigh) / 2f
    }
    return Frame(
        unit = unit,
        originX = place(x0, x1, ex0, ex1, layout.minX, layout.maxX, width),
        originY = place(y0, y1, ey0, ey1, layout.minY, layout.maxY, height),
        turned = false,
    )
}

/** A small map of the whole table, with the part on screen outlined (the camera view). */
@Composable
private fun TableMap(layout: BoardLayout.Layout, frame: Frame, width: Float, height: Float, modifier: Modifier) {
    Canvas(
        modifier
            .size(64.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
            .background(Color(0xB3200608))
            .border(1.dp, Felt.Brass.copy(alpha = 0.55f), androidx.compose.foundation.shape.RoundedCornerShape(10.dp)),
    ) {
        val inset = 5.dp.toPx()
        val k = minOf((size.width - inset * 2) / layout.width, (size.height - inset * 2) / layout.height)
        val ox = (size.width - layout.width * k) / 2f - layout.minX * k
        val oy = (size.height - layout.height * k) / 2f - layout.minY * k
        for (p in layout.placements) {
            val upright = p.rotationDegrees % 180f != 0f
            val w = (if (upright) BoardLayout.TILE_WIDTH else BoardLayout.TILE_LENGTH) * k * 0.9f
            val h = (if (upright) BoardLayout.TILE_LENGTH else BoardLayout.TILE_WIDTH) * k * 0.9f
            drawRect(Color(0xFFF3E6C8), Offset(ox + p.centreX * k - w / 2f, oy + p.centreY * k - h / 2f), androidx.compose.ui.geometry.Size(w, h))
        }
        // The screen, in table units, drawn on the map.
        val left = -frame.originX / frame.unit
        val top = -frame.originY / frame.unit
        drawRect(
            Felt.Playable,
            Offset(ox + left * k, oy + top * k),
            androidx.compose.ui.geometry.Size(width / frame.unit * k, height / frame.unit * k),
            style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()),
        )
    }
}

/**
 * How far rows may run before they bend, as reachX to reachY for this table: the view's own
 * snake, or for the old table (straight) no bend at all, until a straight cross would make a
 * bone smaller than the short side over [bendBelowUnits]; from then on it bends at that size.
 */
internal fun reachFor(
    board: Board, width: Float, height: Float, quarterTurns: Int,
    straight: Boolean, bendBelowUnits: Float, unitsAcross: Float,
): Pair<Float, Float> {
    fun turn(p: Pair<Float, Float>) = if (quarterTurns % 2 == 0) p else p.second to p.first
    if (!straight) return turn(snakeReach(width, height, unitsAcross))
    if (bendBelowUnits <= 0f) return Float.MAX_VALUE to Float.MAX_VALUE
    val whole = BoardLayout.compute(board).turned(quarterTurns)
    val unit = frameFor(whole, width, height).unit
    return if (unit >= minOf(width, height) / bendBelowUnits) Float.MAX_VALUE to Float.MAX_VALUE
    else turn(snakeReach(width, height, bendBelowUnits))
}

/** Bones across the narrower side of the table before a row bends round, by default. */
const val SNAKE_UNITS_ACROSS = 14f

/**
 * How far from the middle, in tile units, rows may run across and down a table of this size
 * before they bend, with the bone's short side at [unitsAcross] to the narrower side.
 */
internal fun snakeReach(width: Float, height: Float, unitsAcross: Float): Pair<Float, Float> {
    val unit = minOf(width, height) / unitsAcross
    if (unit <= 0f) return Float.MAX_VALUE to Float.MAX_VALUE
    // Room is left for the round target beyond each end.
    return (width / unit / 2f - TARGET_REACH) to (height / unit / 2f - TARGET_REACH)
}

/**
 * Where a pinched table's pan must go so the point [at] (on the unzoomed table) is on screen
 * with [margin] round it, the table still filling the screen; null when it is already in view.
 */
internal fun glideTo(at: Offset, zoom: Float, pan: Offset, width: Float, height: Float, margin: Float): Offset? {
    val seen = Offset(pan.x + at.x * zoom, pan.y + at.y * zoom)
    val m = minOf(margin, width / 2f, height / 2f)
    if (seen.x in m..(width - m) && seen.y in m..(height - m)) return null
    fun axis(p: Float, room: Float, now: Float): Float {
        val shown = now + p * zoom
        val want = when {
            shown < m -> now + (m - shown)
            shown > room - m -> now - (shown - (room - m))
            else -> now
        }
        return want.coerceIn(room * (1f - zoom), 0f)
    }
    return Offset(axis(at.x, width, pan.x), axis(at.y, height, pan.y))
}

/** How close two fingers may bring the table. */
private const val MAX_ZOOM = 3f

/**
 * How the table in tile units maps onto the pixels we have.
 *
 * When [turned], the whole cross is drawn a quarter turn round. The four arms are alike,
 * so nothing about the game changes; it only lets a cross that has grown wide use the
 * height of a phone held upright instead of shrinking to fit its width.
 */
internal class Frame(val unit: Float, val originX: Float, val originY: Float, val turned: Boolean) {
    fun pointOf(x: Float, y: Float): Offset =
        if (turned) Offset(originX - y * unit, originY + x * unit)
        else Offset(originX + x * unit, originY + y * unit)

    /** Extra rotation every tile takes when the cross is turned. */
    val twist: Float get() = if (turned) 90f else 0f
}

private const val TARGET_REACH = BoardLayout.TILE_LENGTH / 2f + 0.5f

/** How large a tile may get, as a share of the table's short side: a lone double stays a tile. */
private const val MAX_UNIT_SHARE = 1f / 7.5f

/** How much closer than the whole table the camera always comes, and how close it may come at most. */
private const val CAMERA_CLOSER = 1.35f
private const val CAMERA_MAX_SHARE = 1f / 5.5f

/** Bigger tiles from turning the cross only count if they are bigger by at least this much. */
private const val TURN_GAIN = 1.12f

internal fun frameFor(
    layout: BoardLayout.Layout,
    width: Float,
    height: Float,
    wasTurned: Boolean = false,
): Frame {
    // Leave room for the targets, which sit a little beyond the ends of the arms.
    val padding = 14f
    fun fit(across: Float, down: Float) = minOf(
        (width - padding * 2) / (across + TARGET_REACH * 2),
        (height - padding * 2) / (down + TARGET_REACH * 2),
    )
    val straight = fit(layout.width, layout.height)

    // The table keeps still. Turning the cross a quarter round when it grew wide made more
    // room, but players lost their place when the whole table swung mid-game; now it only
    // shrinks to fit. Frame and [wasTurned] still carry the turn, for a setting one day.
    val turned = false
    val unit = straight
        .coerceAtMost(minOf(width, height) * MAX_UNIT_SHARE)
        .coerceAtLeast(4f)

    return if (turned) {
        // Turned a quarter: x runs from -maxY to -minY and y from minX to maxX.
        Frame(
            unit = unit,
            originX = (width - layout.height * unit) / 2f + layout.maxY * unit,
            originY = (height - layout.width * unit) / 2f - layout.minX * unit,
            turned = true,
        )
    } else {
        Frame(
            unit = unit,
            originX = (width - layout.width * unit) / 2f - layout.minX * unit,
            originY = (height - layout.height * unit) / 2f - layout.minY * unit,
            turned = false,
        )
    }
}

private fun armTarget(layout: BoardLayout.Layout, arm: Arm): Pair<Float, Float> {
    val last = layout.placements.lastOrNull { it.arm == arm } ?: return 0f to 0f
    // Beyond the end the line now runs towards, which after a bend is not the arm's own way.
    return (last.centreX + last.dirX * TARGET_REACH) to (last.centreY + last.dirY * TARGET_REACH)
}

/**
 * Where a player sits relative to you on screen: you along the bottom, the other three
 * along the top in the order the seats are drawn.
 */
enum class SeatSpot {
    BOTTOM, SIDE_START, TOP_MIDDLE, SIDE_END,

    /** The two ends of the row across the top, where the side players sit in that table view. */
    TOP_START, TOP_END;

    /**
     * The point on the table nearest that seat: the partner across the top, the other two
     * at either side, the next player on the reading-start side.
     */
    fun anchor(width: Float, height: Float, rtl: Boolean): Offset = when (this) {
        BOTTOM -> Offset(width / 2f, height * 0.98f)
        TOP_MIDDLE -> Offset(width / 2f, height * 0.02f)
        SIDE_START -> Offset(if (rtl) width * 0.98f else width * 0.02f, height * 0.5f)
        SIDE_END -> Offset(if (rtl) width * 0.02f else width * 0.98f, height * 0.5f)
        TOP_START -> Offset(if (rtl) width * 0.83f else width * 0.17f, height * 0.02f)
        TOP_END -> Offset(if (rtl) width * 0.17f else width * 0.83f, height * 0.02f)
    }
}

/** A tile that has just gone down, and where it came from. */
data class Arrival(val domino: com.teera.core.Domino, val from: SeatSpot)

/** How long the table takes the knock of a tile landing. */
private const val IMPACT_MS = 380

/** Specks of dust thrown up round a tile as it lands. */
private const val DUST_SPECKS = 10


/**
 * The felt of the table on its own, for a board drawn [bare] over it: the light of the lamp
 * in the middle, the weave, the corners dropping away, the gold frame and a faint rosette.
 */
@Composable
fun FeltBed(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val inset = 0f
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Felt.TableLight, Felt.Table, Felt.Deep),
                center = Offset(size.width / 2f, size.height * 0.42f),
                radius = size.maxDimension * 0.72f,
            ),
        )
        drawWeave()
        // The lamp over the table.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x33FFC46B), Color(0x0AFFC46B), Color.Transparent),
                center = Offset(size.width / 2f, size.height * 0.40f),
                radius = size.maxDimension * 0.55f,
            ),
        )
        drawRosette(Offset(size.width / 2f, size.height * 0.5f), size.minDimension * 0.30f, alpha = 0.10f)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)),
                center = Offset(size.width / 2f, size.height * 0.45f),
                radius = size.maxDimension * 0.75f,
            ),
        )
        drawFrame(inset + 10.dp.toPx())
        if (com.teera.app.ui.theme.Looks.winter) drawWinterFelt(inset + 4.dp.toPx())
    }
}
