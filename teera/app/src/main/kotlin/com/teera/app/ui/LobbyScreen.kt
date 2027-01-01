package com.teera.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.Felt
import com.teera.core.Domino
import com.teera.core.RoomInfo
import com.teera.core.Rules
import com.teera.core.Seat
import com.teera.core.teamOf

/**
 * The room before the deal.
 *
 * Teera is four players in two pairs, and the players sort the pairs out themselves by
 * choosing where to sit. So the room is drawn as the table they will sit at: you along
 * the bottom, your partner across from you, the other pair either side, and tapping an
 * empty chair moves you to it.
 */
@Composable
fun LobbyScreen(
    room: RoomInfo,
    myId: String,
    isHost: Boolean,
    offline: Boolean,
    wifiAddress: String? = null,
    onTakeSeat: (Int) -> Unit,
    onToggleBot: (seat: Int, enabled: Boolean) -> Unit,
    onSetRules: (Rules) -> Unit,
    onStart: () -> Unit,
    onLeave: () -> Unit,
    /** Sends the room code through WhatsApp or whatever the phone has; null hides it. */
    onShare: ((String) -> Unit)? = null,
    /** Table talk; null when the other chairs can only hold bots. */
    talk: Talk? = null,
    avatarFor: @Composable (Seat?, androidx.compose.ui.unit.Dp) -> Unit = { seat, size -> Initial(seat?.name.orEmpty(), size) },
    /** The host's say: sending somebody out, and locking the room to the invited. */
    onKick: ((String) -> Unit)? = null,
    onLock: ((Boolean) -> Unit)? = null,
    /** The host puts a watcher in a chair and its player out to watch. */
    onSwap: ((seated: String, watcher: String) -> Unit)? = null,
    /** The host names the room. */
    onRename: ((String) -> Unit)? = null,
) {
    // A table the server is filling («العب ويا ناس»): nobody hosts it, it deals by itself.
    @Suppress("NAME_SHADOWING") val isHost = isHost && !room.matchmade
    var renaming by remember { mutableStateOf(false) }
    var rulesOpen by remember { mutableStateOf(false) }
    if (renaming && onRename != null) RenameDialog(room.name, onRename, onClose = { renaming = false })
    var swapping by remember { mutableStateOf(false) }
    if (swapping && onSwap != null) {
        SwapPicker(room.seats.filter { it.isBot || it.playerId.isNotEmpty() }, room.spectators, onSwap, onClose = { swapping = false })
    }
    val mySeat = room.seats.firstOrNull { it.playerId == myId }?.seat ?: 0
    val ready = room.seats.all { it.playerId.isNotEmpty() || it.isBot }

    WalnutRoom {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        // Item 20: on a short phone the plate and the choices close up, so the chairs keep their size;
        // on a wide screen (an open Fold turned sideways, a tablet) the table goes beside the choices.
        val roomWidth = maxWidth
        val wide = maxWidth > maxHeight * 1.15f && maxWidth >= 600.dp
        val compact = maxHeight < 760.dp
        val top: @Composable () -> Unit = {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // The code goes on a brass plate, big enough to read across a room.
            Column(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF120B05).copy(alpha = 0.55f))
                    .border(1.5.dp, Felt.Brass, RoundedCornerShape(12.dp))
                    .padding(horizontal = 30.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // The room's name over its code; the host taps it to change it.
                val canRename = isHost && onRename != null
                Text(
                    room.name.ifBlank { "كود الغرفة" } + if (canRename) "  ✎" else "",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (canRename) Felt.GoldLit else Felt.Muted,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = canRename) { renaming = true }
                        .padding(horizontal = 6.dp)
                        .testTag("room-name"),
                )
                Text(room.code, fontSize = if (compact) 32.sp else 40.sp, style = MaterialTheme.typography.headlineLarge, color = Felt.Brass)
            }
            val hint = when {
                offline -> "لعب بدون إنترنت"
                wifiAddress != null -> "أصحابك على نفس الواي فاي يشوفون الطاولة بالقائمة"
                else -> ""
            }
            if (hint.isNotEmpty()) Text(
                when {
                    offline -> "لعب بدون إنترنت"
                    wifiAddress != null -> "أصحابك على نفس الواي فاي يشوفون الطاولة بالقائمة"
                    else -> ""
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Felt.Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp),
            )
            if (wifiAddress != null) {
                Text(
                    "أو يدخلون بالعنوان: $wifiAddress",
                    style = MaterialTheme.typography.labelLarge,
                    color = Felt.Brass,
                )
            }
            // A full table: newcomers watch, and can sit down if a chair comes free.
            if (room.spectators.any { it.playerId == myId }) {
                Text(
                    "إنت تتفرّج: الكراسي مليانة. إذا فرغ كرسي دوس عليه وتگعد.",
                    color = Felt.GoldLit,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            if (room.spectators.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    Text(
                        "يتفرجون: " + room.spectators.joinToString("، ") { it.name },
                        color = Felt.Muted,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    if (isHost && onSwap != null) {
                        Text(
                            "بدّل",
                            color = Felt.Brass,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { swapping = true }
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                .testTag("lobby-swap"),
                        )
                    }
                }
            }

            // Sharing the code and opening the mic share one row: the chairs need the height.
            val sharing = onShare != null && !offline && wifiAddress == null
            if (sharing || talk != null) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    if (sharing) BrassButton("دزّ اللنك", { onShare?.invoke(room.code) })
                    if (talk != null) {
                        Spacer(Modifier.width(10.dp))
                        MicButton(talk, size = 40.dp)
                        if (!sharing) {
                            Text(
                                if (talk.micOn) "المايك مفتوح، تكلّم" else "افتح المايك وسولف وياهم",
                                color = if (talk.micOn) Felt.Playable else Felt.Muted,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }
            }
          }
        }
        // The table and its four chairs, laid out in rows so no chair can sit on the
        // table or run off the edge however narrow the phone; fitted to the room left.
        val chairs: @Composable (Modifier) -> Unit = { m ->
            FitHeight(m) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                // The table with a chair on each side, every picture the same distance from it.
                AroundTable {
                    RoundTable(Modifier.size(TABLE_SIZE))
                    SeatChair(room, (mySeat + 2) % 4, myId, mySeat, isHost, onTakeSeat, onToggleBot, speaking = talk.speakingSeats(myId, room), avatar = avatarFor, onKick = onKick, labelsAbove = true)
                    SeatChair(room, (mySeat + 1) % 4, myId, mySeat, isHost, onTakeSeat, onToggleBot, speaking = talk.speakingSeats(myId, room), avatar = avatarFor, onKick = onKick, side = true)
                    SeatChair(room, (mySeat + 3) % 4, myId, mySeat, isHost, onTakeSeat, onToggleBot, speaking = talk.speakingSeats(myId, room), avatar = avatarFor, onKick = onKick, side = true)
                    SeatChair(room, mySeat, myId, mySeat, isHost, onTakeSeat, onToggleBot, speaking = talk.speakingSeats(myId, room), avatar = avatarFor, onKick = onKick)
                }
            }
            }
        }
        val bottom: @Composable () -> Unit = {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            RosetteRule(Modifier.padding(horizontal = 40.dp, vertical = 2.dp))

            room.tournament?.let { label ->
                Text("🏆 $label", style = MaterialTheme.typography.titleSmall, color = Felt.GoldLit, textAlign = TextAlign.Center)
                Text("كل فريق يگعد بالكراسي اللي عليها اسمه", style = MaterialTheme.typography.labelSmall, color = Felt.Muted)
                Spacer(Modifier.height(6.dp))
            }
            // On a short phone the match's rules are one line, opened to change (item 20): the chairs get the room.
            val rulesFull: @Composable () -> Unit = {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("المباراة لـ", style = MaterialTheme.typography.labelLarge, color = Felt.Brass)
            Spacer(Modifier.height(6.dp))
            // The three boxes take 292 dp; on a phone narrower than that (320 wide) they all
            // narrow alike, so the games box is not squeezed and its words cut (item 18).
            val fit = ((roomWidth - 40.dp) / 292.dp).coerceIn(0.5f, 1f)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp * fit)) {
                // To a score (the team reaching it loses), or a set number of games.
                (Rules.TARGETS.map { it to "$it" } + (0 to "${Rules.GAMES} گيمات")).forEach { (target, label) ->
                    val chosen = if (target == 0) room.rules.byGames else !room.rules.byGames && room.rules.target == target
                    val pick = if (target == 0) room.rules.copy(games = Rules.GAMES) else room.rules.copy(target = target, games = 0)
                    Box(
                        Modifier
                            .width((if (target == 0) 104.dp else 84.dp) * fit)
                            .height(if (compact) 40.dp else 46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (chosen) Brush.verticalGradient(listOf(Felt.GoldLit, Felt.Brass, Felt.GoldDeep))
                                else Brush.verticalGradient(listOf(Color(0x99120B05), Color(0x99120B05))),
                            )
                            .border(1.dp, Felt.Brass.copy(alpha = if (chosen) 0.9f else 0.5f), RoundedCornerShape(12.dp))
                            .clickable(enabled = isHost) { onSetRules(pick) }
                            .testTag("rules-$label"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            color = if (chosen) Felt.Ink else Felt.Parchment,
                            style = (if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge).capped(),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
            Text(
                if (room.rules.byGames) "بعد ${Rules.GAMES} گيمات، الفريق الأكثر نقاط يخسر" else "الفريق اللي يوصل الرقم يخسر",
                style = MaterialTheme.typography.labelSmall,
                color = Felt.Muted,
                modifier = Modifier.padding(top = 4.dp),
            )
            // Rule 20: how light a hand may fly. One spot is the house rule; a table may agree on two.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 6.dp),
            ) {
                Text("الطيرة", style = MaterialTheme.typography.labelLarge, color = Felt.Brass)
                Rules.TEERA_LIMITS.forEach { limit ->
                    val chosen = room.rules.teeraLimit == limit
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (chosen) Felt.Brass else Color(0x99120B05))
                            .border(1.dp, Felt.Brass.copy(alpha = if (chosen) 0.9f else 0.5f), RoundedCornerShape(10.dp))
                            .clickable(enabled = isHost) { onSetRules(room.rules.copy(teeraLimit = limit)) }
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .testTag("teera-$limit"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            teeraWord(limit),
                            color = if (chosen) Felt.Ink else Felt.Parchment,
                            style = MaterialTheme.typography.labelLarge.capped(),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
              }
            }
            if (compact) {
                val target = if (room.rules.byGames) "${Rules.GAMES} گيمات" else "${room.rules.target}"
                Text(
                    "المباراة لـ $target · الطيرة ${teeraWord(room.rules.teeraLimit)}" + if (isHost) "  ✎" else "",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isHost) Felt.GoldLit else Felt.Parchment,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, Felt.Brass.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .clickable(enabled = isHost) { rulesOpen = true }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .testTag("rules-line"),
                )
                if (rulesOpen) androidx.compose.ui.window.Dialog(onDismissRequest = { rulesOpen = false }) {
                    Plaque {
                        rulesFull()
                        Spacer(Modifier.height(6.dp))
                        GoldButton("تمام", { rulesOpen = false })
                    }
                }
            } else rulesFull()
            // The host can close the room to everybody but the people they invite.
            if (isHost && onLock != null) {
                Text(
                    if (room.locked) "🔒 مقفولة: بس اللي تعزمه يدخل" else "🔓 مفتوحة: يدخل أي واحد عنده اللنك",
                    color = if (room.locked) Felt.GoldLit else Felt.Muted,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onLock(!room.locked) }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("lock"),
                )
            } else if (room.locked) {
                Text("🔒 الغرفة مقفولة", color = Felt.Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 6.dp))
            }

            Spacer(Modifier.height(10.dp))
            if (room.matchmade) {
                val people = room.seats.count { it.playerId.isNotEmpty() && !it.isBot }
                Text(
                    "ندوّرلك ناس يلعبون… ($people من 4)",
                    color = Felt.Parchment, style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.testTag("matchWaiting"),
                )
                Text("إذا محد إجا، يكمّلون البوتات", color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
            } else if (isHost) {
                GoldButton(if (ready) "وزّع" else "ناقص لاعبين", onStart, enabled = ready)
            } else {
                Text("ننتظر صاحب الغرفة يوزّع", color = Felt.Parchment, style = MaterialTheme.typography.bodyLarge)
            }
            TextButton(onClick = onLeave) { Text("اترك الطاولة", color = Felt.Muted) }
          }
        }
        if (wide) {
            Row(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                chairs(Modifier.weight(1f).fillMaxHeight())
                Spacer(Modifier.width(16.dp))
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly,
                ) { top(); bottom() }
            }
        } else {
            // One screen, fixed: nothing scrolls. The chairs round the table take whatever
            // height is left and are fitted to it, so the buttons are always on screen.
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                top()
                chairs(Modifier.weight(1f).fillMaxWidth())
                bottom()
            }
        }
        }
    }
}

/** A round table in felt, with a gold rim and the opening six-six laid in the middle. */
@Composable
private fun RoundTable(modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(Color.Black.copy(alpha = 0.35f), r, c.copy(y = c.y + 6f))
            drawCircle(Brush.radialGradient(listOf(Felt.TableLight, Felt.Table, Felt.Deep), c, r), r, c)
            drawCircle(Brush.verticalGradient(listOf(Felt.GoldLit, Felt.Brass, Felt.GoldDeep)), r, c, style = Stroke(5f))
            drawCircle(Felt.GoldDeep.copy(alpha = 0.6f), r - 10f, c, style = Stroke(1.5f))
        }
        DominoTile(Domino(6, 6), Modifier.size(26.dp, 52.dp))
    }
}

/** One chair: who sits there and which side they are on, or an empty seat to take. */
@Composable
private fun SeatChair(
    room: RoomInfo,
    seat: Int,
    myId: String,
    mySeat: Int,
    isHost: Boolean,
    onTakeSeat: (Int) -> Unit,
    onToggleBot: (Int, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    speaking: Set<Int> = emptySet(),
    onKick: ((String) -> Unit)? = null,
    avatar: @Composable (Seat?, androidx.compose.ui.unit.Dp) -> Unit = { seat, size -> Initial(seat?.name.orEmpty(), size) },
    /** The chair across the table: its words above the picture, so the picture sits by the table. */
    labelsAbove: Boolean = false,
    /** A chair beside the table: its words stay within the picture's reach, off the table (alignment round, Dec 27). */
    side: Boolean = false,
) {
    val info: Seat? = room.seats.firstOrNull { it.seat == seat }
    val reach = if (side) Modifier.widthIn(max = SIDE_WORDS) else Modifier
    val human = !info?.playerId.isNullOrEmpty() && info?.isBot != true
    val bot = info?.isBot == true
    val mine = info?.playerId == myId
    val partnered = teamOf(seat) == teamOf(mySeat)
    val empty = !human && !bot

    Column(
        modifier
            .width(104.dp)
            .clickable(enabled = empty) { onTakeSeat(seat) }
            .testTag("seat-$seat"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val picture: @Composable () -> Unit = {
        // The ring is drawn past the chair's edge rather than making the chair bigger.
        Box(Modifier.size(CHAIR_PICTURE), contentAlignment = Alignment.Center) {
        if (seat in speaking) SpeakingHalo(CHAIR_PICTURE + 8.dp, Modifier.requiredSize(CHAIR_PICTURE + 8.dp))
        Box(
            Modifier
                .size(CHAIR_PICTURE)
                .clip(CircleShape)
                .background(if (empty) Color(0x66120B05) else Felt.Lapis),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val ring = if (mine) 4f else 2f
                drawCircle(
                    color = Felt.Brass.copy(alpha = if (empty) 0.6f else 1f),
                    radius = size.minDimension / 2f - ring,
                    style = Stroke(
                        width = ring,
                        pathEffect = if (empty) PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null,
                    ),
                )
            }
            if (empty || bot) {
                Text(
                    if (empty) "+" else "ب",
                    color = if (empty) Felt.Brass else Felt.Parchment,
                    style = MaterialTheme.typography.titleLarge,
                )
            } else {
                Box(Modifier.size(CHAIR_PICTURE - 6.dp).clip(CircleShape), contentAlignment = Alignment.Center) { avatar(info, CHAIR_PICTURE - 6.dp) }
            }
        }
        }
        }
        val words: @Composable () -> Unit = {
        // A long name at big text gets smaller to fit the chair, never cut (alignment round, Dec 27).
        FitLine(
            when {
                mine -> "أنت"
                human -> info?.name.orEmpty() + cupsMark(info?.cups ?: 0)
                bot -> "بوت"
                else -> "فاضي"
            },
            color = if (empty) Felt.Muted else Felt.Parchment,
            style = MaterialTheme.typography.titleMedium,
            modifier = reach,
            // Too long even a little smaller: the first name alone, never cut (as at the table, Ali 23 Dec).
            short = if (human && !mine) info?.name.orEmpty().trim().substringBefore(' ') + cupsMark(info?.cups ?: 0) else null,
        )
        FitLine(
            // A tournament match names the teams; otherwise it is yours or theirs.
            room.teamNames.getOrNull(seat % 2) ?: if (partnered) "فريقك" else "الخصم",
            color = if (partnered) Felt.Playable else Felt.Muted,
            style = MaterialTheme.typography.labelSmall,
            modifier = reach,
        )
        // The host can send somebody else out of their chair.
        if (isHost && onKick != null && info != null && !bot && !empty && info.playerId != myId) {
            // One line that gets a little smaller in a long translation, never two lines that
            // spill past the chair (alignment round, Dec 27).
            FitLine(
                "طلّع",
                color = Felt.Danger,
                style = MaterialTheme.typography.labelSmall,
                // Under the name and the team, below the table's round edge: the chair's full width.
                modifier = Modifier
                    .padding(top = 2.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onKick(info.playerId) }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("kick-${info.playerId}"),
            )
        }
        if (isHost && (empty || bot)) {
            FitLine(
                if (bot) "شيل البوت" else "حط بوت",
                color = Felt.Brass,
                style = MaterialTheme.typography.labelSmall,
                // Under the name and the team, below the table's round edge: the chair's full width.
                modifier = Modifier
                    .padding(top = 2.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onToggleBot(seat, !bot) }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        }
        if (labelsAbove) { words(); picture() } else { picture(); words() }
    }
}

/**
 * Lays out its content at full size, then shrinks it (from its top edge, centred) to fit the height
 * it is given. Taps land where they look, since the shrinking is a drawing layer.
 */
@Composable
internal fun FitHeight(modifier: Modifier = Modifier, grow: Boolean = true, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.SubcomposeLayout(modifier) { constraints ->
        val width = constraints.maxWidth
        val tall = constraints.copy(minWidth = 0, minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity)
        // Measured once at phone size, never shown (kept out of what screen readers and tests see).
        val probe = subcompose("probe") {
            Box(Modifier.clearAndSetSemantics {}) { content() }
        }.first().measure(tall)
        val height = if (constraints.hasBoundedHeight) constraints.maxHeight else probe.height
        // Shrunk to fit a short phone; grown on a big screen (an open Fold, a tablet), where the chairs
        // at phone size looked lost in the middle (item 20): at most half again, and never so much
        // that the chairs' row gets narrower than a phone.
        var k = if (probe.height > 0) height.toFloat() / probe.height else 1f
        if (k > 1f) k = if (!grow) 1f else minOf(k, MAX_GROW, width.toFloat() / MIN_ROW.roundToPx()).coerceAtLeast(1f)
        // Laid out again at that size (the screen's density times k), not drawn bigger or smaller
        // as a picture: every chair then sits exactly where its taps land, and nothing spills out
        // over the words under the table (item 20: «أنت» ran over the rules on small phones).
        val here = androidx.compose.ui.unit.Density(density * k, fontScale)
        val real = subcompose("real") {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides here) { content() }
        }.first().measure(tall.copy(maxWidth = width))
        layout(width, height) {
            real.place((width - real.width) / 2, ((height - real.height) / 2).coerceAtLeast(0))
        }
    }
}

/**
 * The rule buttons are fixed boxes: their words grow with the phone's text size only up to
 * [max] (1.1x), so «10 گيمات» is never cut and «بثلاثة» never breaks in two (item 18).
 * At the usual text size nothing changes.
 */
@Composable
private fun androidx.compose.ui.text.TextStyle.capped(max: Float = 1.1f): androidx.compose.ui.text.TextStyle {
    val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    if (scale <= max) return this
    val k = max / scale
    return copy(
        fontSize = if (fontSize.isSpecified) fontSize * k else fontSize,
        lineHeight = if (lineHeight.isSpecified) lineHeight * k else lineHeight,
    )
}

private val TABLE_SIZE = 132.dp

/** How much bigger than phone size the table and chairs may grow where there is room. */
private const val MAX_GROW = 1.5f

/** The chairs' row is never laid out narrower than this before it grows. */
private val MIN_ROW = 380.dp

/** A chair's picture. */
private val CHAIR_PICTURE = 60.dp

/** How wide a side chair's words may be: no further toward the table than its picture's near edge. */
private val SIDE_WORDS = 72.dp

/** Between the table and each chair's picture. */
private val CHAIR_GAP = 10.dp

/**
 * The table in the middle and its four chairs: across (labels above it), this side and that,
 * and the player's own. Each picture sits [CHAIR_GAP] from the table's edge whatever words
 * hang off it, so the four are spaced alike; the side chairs' pictures are level with the
 * table's middle. Children in order: table, across, start side, end side, own.
 */
@Composable
private fun AroundTable(content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content, Modifier.fillMaxWidth()) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val (table, across, start, end, own) = measurables.map { it.measure(loose) }
        val gap = CHAIR_GAP.roundToPx()
        val picture = CHAIR_PICTURE.roundToPx()
        val tableTop = across.height + gap
        val tableBottom = tableTop + table.height
        val middleY = tableTop + table.height / 2
        val sideTop = middleY - picture / 2
        val height = maxOf(tableBottom + gap + own.height, sideTop + start.height, sideTop + end.height)
        val width = constraints.maxWidth
        val tableLeft = (width - table.width) / 2
        layout(width, height) {
            table.placeRelative(tableLeft, tableTop)
            across.placeRelative((width - across.width) / 2, 0)
            own.placeRelative((width - own.width) / 2, tableBottom + gap)
            // The side pictures' near edges [gap] from the table, as above and below.
            start.placeRelative((tableLeft - gap - (start.width + picture) / 2).coerceAtLeast(0), sideTop)
            end.placeRelative((tableLeft + table.width + gap - (end.width - picture) / 2).coerceAtMost(width - end.width), sideTop)
        }
    }
}
