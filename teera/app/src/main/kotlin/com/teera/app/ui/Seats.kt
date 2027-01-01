package com.teera.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.teera.app.ui.theme.Felt
import com.teera.core.PlayerView
import com.teera.core.teamOf

/** Where a seat sits round the table, seen from this player's chair at the bottom. */
enum class Side { LEFT, TOP, RIGHT }

/**
 * Someone else at the table, where they would actually be sitting: their picture, their
 * name, what is happening to them, and their bones lying face down in front of them -
 * counted by eye, the way you would across a real table, rather than as a number.
 */
@Composable
fun SeatAtTable(
    view: PlayerView,
    seat: Int,
    side: Side,
    speaking: Boolean,
    modifier: Modifier = Modifier,
    avatar: @Composable (size: Dp) -> Unit = { size -> Initial(view.seatInfo(seat)?.name.orEmpty(), size) },
    /** The picture's size; the table's 3.0 look sits people larger, on the felt. */
    faceSize: Dp = 40.dp,
    /** The seat across: picture over name, as the side seats are, rather than in a row. */
    stacked: Boolean = false,
    /** The width of a side seat's column. */
    sideWidth: Dp = SIDE_WIDTH,
    /** One small pill (picture, name, what they are doing, their bones), for a row of seats. */
    chip: Boolean = false,
    /**
     * A pill too narrow for the picture and the name side by side (a phone, a third of its
     * width each): everything one under the other and centred, so no name is cut.
     */
    chipStacked: Boolean = false,
) {
    val info = view.seatInfo(seat)
    // Somebody playing the chair for a bot or a dropped player: it is them the table sees, and
    // the line under says whose chair it is, short enough to show whole on a small phone.
    val standIn = info?.standIn?.trim()?.ifBlank { null }
    val name = when {
        standIn != null -> standIn
        info == null || info.name.isBlank() -> "لاعب"
        // Each bot by its chair's number, so three bots at a table are told apart.
        info.isBot -> "بوت ${seat + 1}"
        else -> info.name.trim() + cupsMark(info.cups)
    }
    val acting = seat == view.actingSeat
    val partner = teamOf(seat) == view.yourTeam
    val stuck = seat == view.stuckSeat
    val dropped = view.isDropped(seat)
    val tiles = view.handCounts.getOrElse(seat) { 0 }
    val status = when {
        standIn != null -> if (info?.isBot != false || info.name.startsWith("Bot ")) "بدال البوت" else "بدال ${info.name.trim().split(" ").first()}"
        dropped -> "انقطع"
        stuck -> "گلى"
        acting -> "دوره"
        // A watcher is nobody's partner: the one across the table is theirs.
        partner -> if (view.spectating) "شريكه" else "شريكك"
        else -> ""
    }
    val statusColour = when {
        dropped || stuck -> Felt.Danger
        acting -> Felt.Brass
        partner -> Felt.Playable
        else -> Felt.Muted
    }

    val face = @Composable {
        // One fixed size whatever rings are showing, so a voice or a turn never nudges the seat.
        Box(Modifier.size(faceSize + FACE_RING_ROOM), contentAlignment = Alignment.Center) {
            if (speaking) SpeakingHalo(faceSize + 10.dp)
            // The frame the player wears (point 10), round the picture and under the turn's clock.
            val frame = info?.frame.orEmpty().takeIf { info?.isBot != true && HouseAdsNow.features.frames }
            if (!frame.isNullOrEmpty()) FrameRing(frame, faceSize + 11.dp)
            // A clocked table shows the time running out round the picture; otherwise it breathes.
            if (acting && view.turnMillisLeft != null) TurnClock(view, faceSize + 8.dp)
            else if (acting) TurnRing(faceSize + 2.dp)
            Box(
                Modifier
                    .size(faceSize)
                    .shadow(if (faceSize > 40.dp) 6.dp else 0.dp, CircleShape)
                    .clip(CircleShape)
                    .border(if (acting || faceSize > 40.dp) 2.dp else 1.dp, Felt.Brass.copy(alpha = if (acting) 1f else 0.75f), CircleShape)
                    // A person's picture opens their profile: likes, cups, a gift.
                    .then(
                        if (info != null && !info.isBot && info.playerId.isNotBlank()) {
                            Modifier.clickable(onClickLabel = "بروفايل ${info.name}") { ProfileNow.show(info.playerId, info.name, info.avatar) }
                        } else Modifier,
                    ),
                contentAlignment = Alignment.Center,
            ) { if (info?.isBot == true) Initial("${seat + 1}", faceSize) else avatar(faceSize) }
        }
    }
    val atSide = !chip && side != Side.TOP
    // A person's microphone, on or off; bots have none.
    val mic = @Composable {
        if (info != null && !info.isBot) {
            androidx.compose.material3.Icon(
                if (info.micOn) androidx.compose.material.icons.Icons.Rounded.Mic else androidx.compose.material.icons.Icons.Rounded.MicOff,
                contentDescription = if (info.micOn) "المايك مفتوح" else "المايك مسدود",
                tint = if (info.micOn) Felt.Playable else Felt.Muted.copy(alpha = 0.7f),
                modifier = Modifier.size(13.dp).testTag("mic-$seat"),
            )
            Spacer(Modifier.width(2.dp))
        }
    }
    // The name over what they are doing. In a narrow card the name has the whole width to itself
    // and the microphone sits by the second line; a long name is cut short with «…» rather than
    // pushing the seat about.
    val label = @Composable { align: TextAlign, narrow: Boolean ->
        Column(
            if (align == TextAlign.Start) Modifier.fillMaxWidth() else Modifier,
            horizontalAlignment = if (align == TextAlign.Start) Alignment.Start else Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!narrow) mic()
                FittedName(
                    name,
                    color = if (acting) Felt.Brass else Felt.Parchment,
                    style = (if (narrow) MaterialTheme.typography.labelMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    else MaterialTheme.typography.labelLarge).inCard(),
                    // The slim side column has room for a name on two lines.
                    maxLines = if (narrow && atSide) 2 else 1,
                    align = align,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            // The line is kept even when empty, so «دوره» coming and going moves nothing. In the
            // slim side column a word like «انقطع» needs the line to itself, so the microphone
            // shows there only while nothing else does.
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (narrow && (status.isEmpty() || !atSide)) mic()
                // A little smaller in a narrow card rather than cut with «…» (alignment round, Dec 27).
                FitLine(
                    status.ifEmpty { " " }, color = statusColour, style = MaterialTheme.typography.labelSmall.inCard(), textAlign = align,
                    modifier = Modifier.weight(1f, fill = false), minScale = 0.6f,
                )
            }
        }
    }

    // The card's edge says what is happening to them: gold for their turn, green for a partner,
    // red for someone dropped or stuck.
    val cardEdge = when {
        dropped || stuck -> Felt.Danger
        acting -> Felt.Brass
        partner -> Felt.Playable.copy(alpha = 0.75f)
        else -> Felt.Brass.copy(alpha = 0.4f)
    }
    val cardFill = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xF02A1B0E), Color(0xF0150D06)))
    val faceBox = faceSize + FACE_RING_ROOM
    val card = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
    val cardLook = Modifier.clip(card).background(cardFill).border(1.dp, cardEdge, card)
    // Every seat is a small card of one fixed size for its place, whatever it says, so nothing
    // at the table moves when a name, a turn or a word changes, and the felt stays the bones'.
    when {
        // At the sides of the felt: a slim column, the picture set into the card's top edge, the
        // name and what they are doing under it, and their bones lying at its foot.
        atSide -> Box(modifier.width(sideWidth).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .padding(top = faceBox / 2)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .then(cardLook)
                    .padding(start = 3.dp, end = 3.dp, top = faceBox / 2 + 1.dp, bottom = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                label(TextAlign.Center, true)
                Spacer(Modifier.weight(1f))
                SeatTiles(view, seat, tiles, lying = true, small = true)
            }
            face()
        }
        // A third of a phone's felt, too narrow for the picture beside the name: as at the sides,
        // the picture set into the card's top edge, the name and what they are doing across the
        // card's whole width under it, and the bones in a row at its foot.
        chip && chipStacked -> Box(modifier.fillMaxWidth().height(NARROW_CARD_HEIGHT + faceBox / 2), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .padding(top = faceBox / 2)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .then(cardLook)
                    .padding(start = 4.dp, end = 4.dp, top = faceBox / 2 + 1.dp, bottom = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                label(TextAlign.Center, true)
                Spacer(Modifier.weight(1f))
                SeatTiles(view, seat, tiles, lying = false, small = true)
            }
            face()
        }
        // Across the table (the partner, a seat in the row on a wide screen, a watcher's own
        // chair): one slim card, the picture at its start, the name and what they are doing,
        // and the bones standing at its end.
        else -> Row(
            modifier.then(if (chip) Modifier.widthIn(max = TOP_CARD_WIDTH).fillMaxWidth() else Modifier.width(TOP_CARD_WIDTH)).height(TOP_CARD_HEIGHT)
                .then(cardLook).padding(horizontal = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            face()
            Spacer(Modifier.width(3.dp))
            Box(Modifier.weight(1f)) { label(TextAlign.Start, false) }
            Spacer(Modifier.width(4.dp))
            SeatTiles(view, seat, tiles, lying = false, small = true)
        }
    }
}

/**
 * What lies in front of a seat: the backs of its bones, or, for a watcher, the bones
 * themselves when that player lets them be seen.
 */
@Composable
private fun SeatTiles(view: PlayerView, seat: Int, count: Int, lying: Boolean, small: Boolean = false) {
    val shown = if (view.spectating) view.revealedAt(seat) else emptyList()
    if (shown.isEmpty()) TileBacks(count, lying, small) else FaceUpTiles(shown, lying, small)
}

/** A shown hand, small: a column of bones lying on their side, or a row standing up. */
@Composable
fun FaceUpTiles(tiles: List<com.teera.core.Domino>, lying: Boolean, small: Boolean = false) {
    // Small inside a seat's card: seven fit across a third of a phone's felt.
    val long = if (small) 18.dp else 26.dp
    val short = if (small) 9.dp else 13.dp
    if (lying) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.testTag("shown-hand")) {
            tiles.forEach { DominoTile(it, Modifier.size(long, short), vertical = false) }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.testTag("shown-hand")) {
            tiles.forEach { DominoTile(it, Modifier.size(short, long)) }
        }
    }
}

/**
 * A seat's card keeps one fixed size, so its words follow the phone's text size only up to 1.1x
 * and stay inside the card (alignment round, Dec 27). At the usual text size nothing changes.
 */
@Composable
private fun androidx.compose.ui.text.TextStyle.inCard(): androidx.compose.ui.text.TextStyle =
    copy(fontSize = fontSize.capped(), lineHeight = lineHeight.capped())

/** The picture's place, rings and all. */
private val FACE_BOX = 52.dp

/** The room round a seat's picture for its rings (a voice, a turn, a frame). */
private val FACE_RING_ROOM = 6.dp

/** The width of the card across the table; a small felt narrows it to what is left. */
private val TOP_CARD_WIDTH = 200.dp

/** The card across the table: room for the name over what they are doing, whole. */
val TOP_CARD_HEIGHT = 48.dp

/** A third of a phone's felt, under the picture set in its top edge: two lines, then a row of bones. */
val NARROW_CARD_HEIGHT = 70.dp



/** How wide a seat on the side of the table is; the board fits between two of them. */
val SIDE_WIDTH = 62.dp

/**
 * The turn's clock as a ring that empties: green while there is time, gold past half,
 * red near the end. It counts down from what the server said was left when the view
 * came, so a phone whose clock is off still shows the right time.
 */
@Composable
fun TurnClock(view: PlayerView, size: Dp, stroke: Dp = 3.dp, content: @Composable () -> Unit = {}) {
    val left = view.turnMillisLeft ?: return
    val total = view.rules.turnSeconds * 1000L
    if (total <= 0) return
    val received = remember(view) { com.teera.app.uptimeMillis() }
    var now by remember { mutableLongStateOf(com.teera.app.uptimeMillis()) }
    LaunchedEffect(view) {
        while (true) withFrameMillis { now = com.teera.app.uptimeMillis() }
    }
    val remaining = (left - (now - received)).coerceIn(0, total)
    val fraction = remaining / total.toFloat()
    val colour = when {
        fraction > 0.5f -> lerp(Felt.Brass, Felt.Playable, (fraction - 0.5f) * 2f)
        else -> lerp(Felt.Danger, Felt.Brass, (fraction * 2f).coerceIn(0f, 1f))
    }
    Box(Modifier.size(size).testTag("turn-clock"), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = stroke.toPx()
            val inset = w / 2
            val arcSize = Size(this.size.width - w, this.size.height - w)
            drawArc(
                Color.Black.copy(alpha = 0.35f), 0f, 360f, useCenter = false,
                topLeft = Offset(inset, inset), size = arcSize, style = Stroke(w),
            )
            drawArc(
                colour, -90f, 360f * fraction, useCenter = false,
                topLeft = Offset(inset, inset), size = arcSize, style = Stroke(w, cap = StrokeCap.Round),
            )
        }
        content()
    }
}

/** The turn's clock for yourself, by your bones: the seconds left inside the ring. */
@Composable
fun OwnTurnClock(view: PlayerView) {
    val left = view.turnMillisLeft ?: return
    val received = remember(view) { com.teera.app.uptimeMillis() }
    var now by remember { mutableLongStateOf(com.teera.app.uptimeMillis()) }
    LaunchedEffect(view) {
        while (true) withFrameMillis { now = com.teera.app.uptimeMillis() }
    }
    val seconds = ((left - (now - received)).coerceAtLeast(0) + 999) / 1000
    TurnClock(view, 36.dp) {
        Text(
            "$seconds",
            color = if (seconds <= 10) Felt.Danger else Felt.Parchment,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/** The breathing ring round whoever the table is waiting on. */
@Composable
private fun TurnRing(size: Dp) {
    val pulse = rememberInfiniteTransition(label = "turn")
    val ring by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.22f,
        animationSpec = infiniteRepeatable(tween(850, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "ring",
    )
    Box(
        Modifier
            .size(size)
            .scale(ring)
            .alpha((1.6f - ring).coerceIn(0f, 1f))
            .border(2.dp, Felt.Brass, CircleShape),
    )
}

/**
 * A player's bones, backs up. Standing in a row for the partner across the table, lying
 * in a stack for the players either side: what you would see from your chair.
 */
@Composable
fun TileBacks(count: Int, lying: Boolean, small: Boolean = false) {
    if (count <= 0) return
    // A long hand folds into a second row or column rather than running off the table.
    val perLine = 7
    val lines = (count + perLine - 1) / perLine
    val long = if (small) 9.dp else 15.dp
    val short = if (small) 5.dp else 8.dp
    val gap = if (small) 1.5.dp else 2.dp
    val across = if (lying) long else short
    val along = if (lying) short else long
    val inLine = minOf(count, perLine)
    val width = if (lying) across * lines + gap * (lines - 1) else (across + gap) * inLine - gap
    val height = if (lying) (along + gap) * inLine - gap else along * lines + gap * (lines - 1)
    Canvas(Modifier.size(width, height)) {
        val a = across.toPx()
        val b = along.toPx()
        val g = gap.toPx()
        for (i in 0 until count) {
            val line = i / perLine
            val at = i % perLine
            val topLeft = if (lying) Offset(line * (a + g), at * (b + g)) else Offset(at * (a + g), line * (b + g))
            val size = Size(a, b)
            drawRoundRect(Felt.TileBack, topLeft, size, CornerRadius(2.dp.toPx()))
            drawRoundRect(
                Felt.Brass.copy(alpha = 0.55f), topLeft, size, CornerRadius(2.dp.toPx()),
                style = Stroke(1.dp.toPx() * 0.8f),
            )
        }
    }
}

/** A picture-less player: the first letter of their name on lapis. */
@Composable
fun Initial(name: String, size: Dp) {
    Box(Modifier.size(size).background(Felt.Lapis), contentAlignment = Alignment.Center) {
        // The circle keeps its size at the phone's big text, so its letter does too (alignment
        // round, Dec 27): at the usual text size nothing changes.
        val style = MaterialTheme.typography.titleMedium
        Text(
            name.trim().take(1).ifEmpty { "؟" },
            color = Felt.Parchment,
            style = style.copy(fontSize = style.fontSize.capped(1f), lineHeight = style.lineHeight.capped(1f)),
        )
    }
}

/** A player's cups after their name, for all to see: " 🏆" or " 🏆3". */
internal fun cupsMark(cups: Int): String = when {
    cups <= 0 -> ""
    cups == 1 -> " 🏆"
    else -> " 🏆$cups"
}

/**
 * A seat's name, always whole: the name as it is, a step or three smaller if need be, and in a
 * card too narrow for it even then, the first name alone. Never cut with «…» (Ali, 23 Dec).
 */
@Composable
private fun FittedName(name: String, color: Color, style: androidx.compose.ui.text.TextStyle, maxLines: Int, align: TextAlign, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        val width = constraints.maxWidth
        val base = if (style.fontSize != androidx.compose.ui.unit.TextUnit.Unspecified) style.fontSize else androidx.compose.ui.unit.TextUnit(14f, androidx.compose.ui.unit.TextUnitType.Sp)
        val fit = androidx.compose.runtime.remember(name, width, style, maxLines) {
            if (width == androidx.compose.ui.unit.Constraints.Infinity) return@remember name to base
            val whole = name.trim()
            val first = whole.split(Regex("\\s+")).first()
            val steps = listOf(1f, 0.92f, 0.84f, 0.76f, 0.68f)
            for (words in listOf(whole, first).distinct()) for (k in steps) {
                val size = base * k
                val laid = measurer.measure(
                    androidx.compose.ui.text.AnnotatedString(words),
                    style.copy(fontSize = size, lineHeight = size * 1.25f),
                    maxLines = maxLines,
                    constraints = androidx.compose.ui.unit.Constraints(maxWidth = width),
                )
                // A word broken across two lines counts as not fitting.
                val broken = (0 until laid.lineCount - 1).any { line ->
                    val end = laid.getLineEnd(line)
                    end in 1 until words.length && !words[end - 1].isWhitespace() && !words[end].isWhitespace()
                }
                if (!laid.hasVisualOverflow && !broken) return@remember words to size
            }
            first to base * steps.last()
        }
        Text(
            fit.first, color = color, style = style.copy(fontSize = fit.second, lineHeight = fit.second * 1.25f),
            maxLines = maxLines, overflow = TextOverflow.Ellipsis, textAlign = align,
        )
    }
}
