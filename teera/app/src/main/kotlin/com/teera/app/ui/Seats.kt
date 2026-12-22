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
import androidx.compose.material3.Text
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
        info.isBot -> "بوت"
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
        Box(Modifier.size(faceSize + if (chip) 8.dp else 12.dp), contentAlignment = Alignment.Center) {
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
            ) { avatar(faceSize) }
        }
    }
    val label = @Composable { align: TextAlign ->
        // A fixed width: a long name is cut short with «…» rather than pushing the seat about.
        Column(
            // The card round it sets the width; a long name is cut short with «…».
            Modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // A person's microphone, on or off, by their name; bots have none.
                if (info != null && !info.isBot) {
                    androidx.compose.material3.Icon(
                        if (info.micOn) androidx.compose.material.icons.Icons.Rounded.Mic else androidx.compose.material.icons.Icons.Rounded.MicOff,
                        contentDescription = if (info.micOn) "المايك مفتوح" else "المايك مسدود",
                        tint = if (info.micOn) Felt.Playable else Felt.Muted.copy(alpha = 0.7f),
                        modifier = Modifier.size(13.dp).testTag("mic-$seat"),
                    )
                    Spacer(Modifier.width(2.dp))
                }
                Text(
                    name,
                    color = if (acting) Felt.Brass else Felt.Parchment,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = align,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            // The line is kept even when empty, so «دوره» coming and going moves nothing.
            Text(
                status.ifEmpty { " " }, color = statusColour, style = MaterialTheme.typography.labelSmall, textAlign = align,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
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
    val faceBox = faceSize + if (chip) 8.dp else 12.dp
    val card = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
    // Every seat, in every view of the table: a card with the picture set into its top edge, as
    // a badge, and inside it the name, what they are doing and their bones, all on its middle line.
    // Across the top (the row of three, the partner, a watcher's own chair) the bones stand in a
    // row; at the sides of the felt they lie in a column, and the card is the side's width.
    val atSide = !chip && side != Side.TOP
    // The two side cards fill their seat's whole height, so they stand the same size whatever
    // each one says, with the bones at the foot of both.
    Box(modifier.then(if (atSide) Modifier.fillMaxHeight() else Modifier), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .padding(top = faceBox / 2)
                .then(if (atSide) Modifier.width(sideWidth).fillMaxHeight() else Modifier.widthIn(max = CARD_WIDTH).fillMaxWidth())
                .clip(card)
                .background(cardFill)
                .border(1.dp, cardEdge, card)
                .padding(start = 4.dp, end = 4.dp, top = faceBox / 2 + 1.dp, bottom = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            label(TextAlign.Center)
            Spacer(Modifier.height(if (atSide) 4.dp else 3.dp))
            if (atSide) Spacer(Modifier.weight(1f))
            SeatTiles(view, seat, tiles, lying = atSide, small = true)
        }
        face()
    }
}

/**
 * What lies in front of a seat: the backs of its bones, or, for a watcher, the bones
 * themselves when that player lets them be seen.
 */
@Composable
private fun SeatTiles(view: PlayerView, seat: Int, count: Int, lying: Boolean, small: Boolean = false) {
    val shown = if (view.spectating) view.revealedAt(seat) else emptyList()
    if (shown.isEmpty()) TileBacks(count, lying, small) else FaceUpTiles(shown, lying)
}

/** A shown hand, small: a column of bones lying on their side, or a row standing up. */
@Composable
fun FaceUpTiles(tiles: List<com.teera.core.Domino>, lying: Boolean) {
    val long = 26.dp
    val short = 13.dp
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

/** The picture's place, rings and all. */
private val FACE_BOX = 52.dp

/** The widest a seat's card grows, on a wide screen; on a phone it is a third of the felt. */
private val CARD_WIDTH = 150.dp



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
        Text(
            name.trim().take(1).ifEmpty { "؟" },
            color = Felt.Parchment,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

/** A player's cups after their name, for all to see: " 🏆" or " 🏆3". */
internal fun cupsMark(cups: Int): String = when {
    cups <= 0 -> ""
    cups == 1 -> " 🏆"
    else -> " 🏆$cups"
}
