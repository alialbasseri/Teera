package com.teera.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HeadsetOff
import androidx.compose.material.icons.rounded.VoiceOverOff
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.foundation.Image
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.teera.app.ShownEmote
import com.teera.app.ui.theme.Felt
import com.teera.core.Arm
import com.teera.core.Domino
import com.teera.core.Emote
import com.teera.core.GameEnd
import com.teera.core.GameEvent
import com.teera.core.Move
import com.teera.core.Phase
import com.teera.core.PlayerView
import com.teera.core.teamOf
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

/** What the rescuer has chosen to do for the seat stuck after them. */
internal enum class RescueMode { GIVE, PLAY_FOR }

/** The two switches a player reaches for mid-game. */
data class SoundSettings(
    val effectsOn: Boolean = true,
    val musicOn: Boolean = true,
    val onEffects: (Boolean) -> Unit = {},
    val onMusic: (Boolean) -> Unit = {},
    /** The café around the table (الهوسة). */
    val cafeOn: Boolean = true,
    val onCafe: (Boolean) -> Unit = {},
    /** The ad's sound, on and off with it. */
    val onAd: (Boolean) -> Unit = {},
    /** The faces' little sound as they land, apart from the stickers' sounds. */
    val emojiOn: Boolean = true,
    val onEmoji: ((Boolean) -> Unit)? = null,
)

/**
 * The table.
 *
 * Everything drawn here comes from the [PlayerView] the referee sent, the list of legal
 * moves included, so the screen can never offer a move the server would refuse.
 */
@Composable
fun TableScreen(
    view: PlayerView,
    /** The ad between games is showing (AdOverlay); [onAdDone] when it ends or is skipped. */
    ad: Boolean = false,
    onAdDone: () -> Unit = {},
    /** The ad's steps (seen, full, click), for the developer's ads page. */
    onAdStep: (String) -> Unit = {},
    onMove: (Move) -> Unit,
    onNextGame: () -> Unit,
    /** After the match: the whole table back to the room's lobby for another. */
    onBackToLobby: (() -> Unit)? = null,
    onLeave: () -> Unit,
    emotes: List<ShownEmote> = emptyList(),
    onEmote: (Emote) -> Unit = {},
    sound: SoundSettings = SoundSettings(),
    /** Table talk; null at a table of bots, where there is nobody to talk to. */
    talk: Talk? = null,
    /** Table chat, oldest first; null where there is nobody to write to (bots). */
    chat: List<com.teera.app.ChatLine> = emptyList(),
    onChat: ((String) -> Unit)? = null,
    /** A player showing their tiles to the watchers; a watcher choosing whose. */
    onShowHand: (Boolean) -> Unit = {},
    onWatch: (Int) -> Unit = {},
    /** A watcher playing a dropped player's chair; null hands it back. */
    onStandIn: (Int?) -> Unit = {},
    /** Asking the table to play to another score, and answering somebody who asked. */
    onProposeTarget: ((Int) -> Unit)? = null,
    onVoteTarget: (Boolean) -> Unit = {},
    /** Lets anyone watch this table from the list of games being played; null with bots. */
    onListed: ((Boolean) -> Unit)? = null,
    /** Who this player is, and whether they run the room: the host sends people out and locks it. */
    myId: String = "",
    isHost: Boolean = false,
    locked: Boolean = false,
    onKick: ((String) -> Unit)? = null,
    /** People the host sent out, and letting one back in (point 23). */
    sentOut: List<com.teera.core.SentOut> = emptyList(),
    onLetBack: ((String) -> Unit)? = null,
    onSwap: ((seated: String, watcher: String) -> Unit)? = null,
    onFeedback: ((kind: String, text: String, image: com.teera.app.Picture?) -> Unit)? = null,
    onLock: ((Boolean) -> Unit)? = null,
    /** Blocking, kept on this phone: who is blocked, and blocking or unblocking somebody. */
    blocked: Map<String, String> = emptyMap(),
    onBlock: ((id: String, name: String, block: Boolean) -> Unit)? = null,
    /** Muting somebody for now (voice, writing, faces), and reporting them to the developer. */
    muted: Set<String> = emptySet(),
    onMute: ((id: String, mute: Boolean) -> Unit)? = null,
    onReport: ((id: String, name: String, reason: String, text: String, alsoBlock: Boolean) -> Unit)? = null,
    /** "ناخذ خاوة" on the other team; null where there is nobody to vote (bots). */
    onRaiseAlert: (() -> Unit)? = null,
    onVoteAlert: (Boolean) -> Unit = {},
    /** Draws a seat's picture; by default the first letter of their name. */
    avatarFor: @Composable (seat: Int, size: androidx.compose.ui.unit.Dp) -> Unit =
        { seat, size -> Initial(view.seatInfo(seat)?.name.orEmpty(), size) },
    /** What happened this game, move by move; only shown once the game is over. */
    steps: List<GameEvent> = emptyList(),
) {
    // The table is the same in every language (agreed 19-20 Dec): seats, chain and tray keep
    // their right-to-left places in English too; only the words change (item 24).
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl) {
    // These two state holders live for the whole table and are never swapped out. Keying
    // them on the board, as this screen once did, handed a fresh holder to each new frame
    // while a click handler remembered from an earlier one kept writing to the old one —
    // so a tap on a lit bone went nowhere. They are cleared in place instead.
    val selectedState = remember { mutableStateOf<Domino?>(null) }
    val rescueState = remember { mutableStateOf<RescueMode?>(null) }
    LaunchedEffect(view.gameNumber, view.board.size) { selectedState.value = null }
    LaunchedEffect(view.stuckSeat) { rescueState.value = null }

    // Handlers below read the table through these, so however old the handler, it acts
    // on the table as it stands now.
    val currentView by rememberUpdatedState(view)
    val send by rememberUpdatedState(onMove)

    val tapTile: (Domino) -> Unit = remember {
        { tile ->
            when (val tap = decideTap(currentView, tile, selectedState.value, rescueState.value)) {
                is Tap.Send -> {
                    send(tap.move)
                    selectedState.value = null
                    rescueState.value = null
                }
                is Tap.Select -> selectedState.value = tap.tile
                Tap.Ignore -> Unit
            }
        }
    }
    val tapArm: (Arm) -> Unit = remember {
        { arm ->
            val chosen = selectedState.value
            if (chosen != null) {
                send(placeOn(currentView, chosen, arm))
                selectedState.value = null
                rescueState.value = null
            }
        }
    }

    val selected = selectedState.value
    val rescueMode = rescueState.value
    var confirmLeave by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    var askAlert by remember { mutableStateOf(false) }
    var askTarget by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf<PeopleAction?>(null) }
    var reporting by remember { mutableStateOf<Pair<String, String>?>(null) }
    var scoresOpen by remember { mutableStateOf(false) }
    var feedbackOpen by remember { mutableStateOf(false) }
    var pickingView by remember { mutableStateOf(false) }
    if (feedbackOpen && onFeedback != null) FeedbackDialog(onSend = onFeedback, onClose = { feedbackOpen = false })
    if (ad) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = {},
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
            ),
        ) { AdOverlay(onDone = onAdDone, audio = sound.onAd, onStep = onAdStep) }
    }
    // The game's own video for «ضاعف ربحك» (under a won match's result), in a window of its own.
    if (DoubleWinNow.playing) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = {},
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
            ),
        ) {
            AdOverlay(
                onDone = { DoubleWinNow.onPlayed(true) },
                audio = sound.onAd,
                onSkip = { DoubleWinNow.onPlayed(false) },
            )
        }
    }

    // The game ends with a moment, and only then the sums.
    val over = view.phase == Phase.GAME_OVER || view.phase == Phase.MATCH_OVER
    var showSummary by remember { mutableStateOf(false) }
    LaunchedEffect(over, view.gameNumber) {
        showSummary = false
        if (over) {
            delay(CELEBRATION_MS)
            showSummary = true
        }
    }

    // The phone's back gesture is easy to make by accident: ask, as the menu's button does.
    com.teera.app.BackPress(enabled = !over && !view.spectating) { confirmLeave = true }
    // The screen stays lit at the table: waiting on the others is part of the game.
    com.teera.app.KeepScreenOn()

    // A stand-in plays somebody else's chair; they can hand it back.
    val standingIn = !view.spectating && view.seatInfo(view.yourSeat)?.standIn != null

    val look = TableLook.current()
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.radialGradient(look.screen, radius = 1400f))) {
    // A tablet or a computer can start with its own view, set on the admin page.
    val bigScreen = minOf(maxWidth, maxHeight) >= TableViewNow.BIG_SCREEN_DP.dp
    androidx.compose.runtime.SideEffect { TableViewNow.bigScreen = bigScreen }
    // A watcher on a short phone gets a smaller tray, so the felt keeps room for the bones (item 20).
    val shortScreen = maxHeight < SHORT_SCREEN
    Column(Modifier.fillMaxSize()) {

        // Watchers choose whose shoulder to look over, or take a dropped player's chair;
        // players choose whether to be looked at.
        // The whole «if» in brackets: without them the list below joined only its last branch, so a
        // stand-in (everybody who takes a bot's chair in «العب ويا ناس») got one line and none of the
        // table view, block, mute, report or the other choices a friends' table has (Dec 27).
        val options = (if (view.spectating) {
            (0 until 4).map { seat ->
                val showing = if (seat in view.showingHands) " (بولاته تنشاف)" else ""
                MenuOption("تفرّج من ورا ${view.seatName(seat)}$showing", lit = seat == view.yourSeat) { onWatch(seat) }
            } + view.openChairs().map { seat ->
                MenuOption("العب بدال ${view.seatName(seat)}") { onStandIn(seat) }
            }
        } else {
            val showing = view.yourSeat in view.showingHands
            listOfNotNull(
                if (standingIn) MenuOption("رجّع الكرسي وارجع تفرّج") { onStandIn(null) } else null,
                if (onChat != null) {
                    MenuOption(if (showing) "المتفرجين يشوفون بولاتي" else "بولاتي مخفية عن المتفرجين", lit = showing) { onShowHand(!showing) }
                } else null,
            )
        }) + listOfNotNull(
            onLock?.takeIf { isHost && onChat != null }?.let { lock ->
                MenuOption(if (locked) "الغرفة مقفولة لجماعتك" else "اقفل الغرفة على جماعتك", lit = locked) { lock(!locked) }
            },
            onKick?.takeIf { isHost && onChat != null && view.others(myId).isNotEmpty() }?.let {
                MenuOption("طلّع واحد…", short = "طلّع") { picking = PeopleAction.KICK }
            },
            onLetBack?.takeIf { isHost && onChat != null && sentOut.isNotEmpty() }?.let {
                MenuOption("رجّع واحد طلّعته…", short = "رجّع") { picking = PeopleAction.LET_BACK }
            },
            onSwap?.takeIf { isHost && onChat != null && view.spectators.isNotEmpty() && !over }?.let {
                MenuOption("بدّل لاعب ويا متفرج…", short = "بدّل") { picking = PeopleAction.SWAP }
            },
            onMute?.takeIf { onChat != null && view.others(myId).isNotEmpty() }?.let {
                MenuOption("اكتم واحد…", short = "اكتم") { picking = PeopleAction.MUTE }
            },
            onBlock?.takeIf { onChat != null && view.others(myId).isNotEmpty() }?.let {
                MenuOption("احظر واحد…", short = "احظر") { picking = PeopleAction.BLOCK }
            },
            onReport?.takeIf { onChat != null && view.others(myId).isNotEmpty() }?.let {
                MenuOption("بلّغ على واحد…", short = "بلّغ") { picking = PeopleAction.REPORT }
            },
            // Everybody this phone has blocked, here or not, can be let back in from the table.
            onBlock?.takeIf { blocked.isNotEmpty() }?.let {
                MenuOption("شيل الحظر عن واحد…", short = "شيل الحظر") { picking = PeopleAction.UNBLOCK }
            },
            onListed?.takeIf { !view.spectating && onChat != null }?.let { set ->
                MenuOption(if (view.listed) "لعبتنا تبين للكل" else "خلي لعبتنا تبين للكل", lit = view.listed) { set(!view.listed) }
            },
            onProposeTarget?.takeIf { !view.spectating && !over && view.targetVote == null && view.targetChoices().isNotEmpty() }
                ?.let { MenuOption("غيّر النقاط (هسه ${view.rules.target})") { askTarget = true } },
            MenuOption("طريقة عرض الطاولة: ${com.teera.core.TableViews.nameOf(TableViewNow.currentFor(bigScreen))}") { pickingView = true },
            onFeedback?.let { MenuOption("بلّغ عن مشكلة أو اقترح") { feedbackOpen = true } },
            if (com.teera.app.FullScreen.supported) {
                MenuOption(
                    if (com.teera.app.FullScreen.on) "اطلع من ملء الشاشة" else "ملء الشاشة",
                    icon = if (com.teera.app.FullScreen.on) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                ) { com.teera.app.FullScreen.toggle() }
            } else null,
        )
        ScoreRail(
            view, sound, onLeave = { if (over || view.spectating || standingIn) onLeave() else confirmLeave = true },
            talk = talk, onRules = { showRules = true }, options = options,
            onScores = { scoresOpen = true },
        )
        // The table (design3 WinterTable): a railed cabinet, the felt inside it, and everyone
        // seated on the felt where they sit: partner across, the other team either side. In
        // right-to-left order the start is on the right, and play passes to the right.
        val speaking = talk?.speaking.orEmpty()
        fun seatAt(offset: Int) = (view.yourSeat + offset) % 4
        // The player's own pick of how the table looks (⋮ menu), else the admin page's.
        val tableView = TableViewNow.currentFor(bigScreen)
        val inRow = tableView == com.teera.core.TableViews.ROW
        val camera = tableView == com.teera.core.TableViews.CAMERA
        // The table as it was before the three views (D): bigger players at the edges and the
        // line of play straight, the whole cross shrinking so every bone stays on the felt.
        val old = tableView == com.teera.core.TableViews.OLD
        val sideColumn = if (old) OLD_COLUMN else EDGE_COLUMN
        @Composable
        fun Seated(offset: Int, side: Side, modifier: Modifier = Modifier) {
            val seat = seatAt(offset)
            SeatAtTable(
                view, seat, side, speaking = seat in speaking, modifier = modifier,
                avatar = { size -> avatarFor(seat, size) },
                // At the edges the players sit smaller, so the felt is the bones'; the old table
                // keeps them at the size they always had, the same card as the other views.
                faceSize = if (old) OLD_FACE else EDGE_FACE, stacked = old, sideWidth = sideColumn,
            )
        }
        @Composable
        fun InRow(offset: Int, stackedPill: Boolean, modifier: Modifier = Modifier) {
            val seat = seatAt(offset)
            SeatAtTable(
                view, seat, Side.TOP, speaking = seat in speaking, modifier = modifier,
                avatar = { size -> avatarFor(seat, size) },
                faceSize = if (stackedPill) ROW_FACE_NARROW else ROW_FACE,
                chip = true, chipStacked = stackedPill,
            )
        }
        // A word from the game shows in the turn line's place on this felt, not over the score or
        // the bones (a watcher's own chair sits there, so a watcher has it at the top).
        androidx.compose.runtime.DisposableEffect(view.spectating) {
            NoticeSpot.onTable = !view.spectating
            onDispose { NoticeSpot.onTable = false; NoticeSpot.message = null }
        }
        androidx.compose.foundation.layout.BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, bottom = 10.dp)
                .then(if (com.teera.app.ui.theme.Looks.winter) Modifier.snowCap(thick = 10.dp, inset = 26.dp) else Modifier),
        ) {
        // Each of the three in the row gets a third of the felt: on a phone that is too narrow
        // for the picture beside the name, so there they stand one under the other.
        val rowSlot = (maxWidth - (12.dp + FELT_LINE_CLEAR) * 2 - ROW_GAP * 2) / 3
        val rowStacked = rowSlot < ROW_WIDE_SLOT
        val topRoomAcross = maxWidth - (12.dp + FELT_LINE_CLEAR + sideColumn + 4.dp) * 2
        val noticeAcross = maxWidth - (12.dp + FELT_LINE_CLEAR) * 2
        val sideSeatHeight = when {
            old && view.spectating -> OLD_SIDE_SEAT_HEIGHT_WATCHING
            old -> OLD_SIDE_SEAT_HEIGHT
            view.spectating -> SIDE_SEAT_HEIGHT_WATCHING
            else -> SIDE_SEAT_HEIGHT
        }
        val roomForCups = maxHeight >= CUPS_MIN_FELT
        RailedPanel(look, radius = 30.dp, rail = 12.dp, modifier = Modifier.fillMaxSize()) {
            FeltBed(Modifier.fillMaxSize())
            // Hookah smoke from behind the player, on the felt and under everything on it.
            TableSmoke(on = sound.cafeOn)
            BoardView(
                board = view.board,
                bare = true,
                // Clear of the chairs on the felt: the line of play never runs under anyone.
                modifier = Modifier.fillMaxSize().padding(
                    top = when {
                        old -> OLD_TOP_ROOM
                        !inRow -> EDGE_TOP_ROOM
                        rowStacked -> ROW_ROOM_STACKED
                        else -> ROW_ROOM
                    },
                    // A player's own edge holds the turn line (below), so the bones stop short of it.
                    bottom = if (view.spectating) (if (old) OLD_TOP_ROOM else EDGE_TOP_ROOM) else 54.dp,
                    // A little air between the side players and the bones.
                    start = if (inRow) FELT_LINE_CLEAR else FELT_LINE_CLEAR + sideColumn + 4.dp,
                    end = if (inRow) FELT_LINE_CLEAR else FELT_LINE_CLEAR + sideColumn + 4.dp,
                ),
                unitsAcross = when {
                    camera -> CAMERA_UNITS_ACROSS
                    inRow -> SNAKE_UNITS_ACROSS
                    else -> EDGE_UNITS_ACROSS
                },
                focusEnds = camera,
                straight = old,
                bendBelowUnits = TableViewNow.oldBendUnits.toFloat(),
                liveArms = selected?.let { armsFor(view, it).toSet() } ?: emptySet(),
                onArmTapped = tapArm,
                arrival = arrivalOf(view, inRow),
                // The last tile of a game won by going out is slammed down.
                slam = (view.phase == com.teera.core.Phase.GAME_OVER || view.phase == com.teera.core.Phase.MATCH_OVER) &&
                    view.lastGame?.end == com.teera.core.GameEnd.X,
                // Seen from this player's chair: their own side of the double faces them.
                quarterTurns = view.yourSeat,
            )
            if (inRow) {
                // The other three in one row across the head of the felt: the next player on
                // the reading-start side, the partner in the middle.
                Row(
                    // Inside the felt's dotted line, clear of the gold frame.
                    Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(start = FELT_LINE_CLEAR, end = FELT_LINE_CLEAR, top = FELT_LINE_CLEAR + 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(ROW_GAP),
                ) {
                    // Each card in the middle of its third: on a phone it fills the third, on a
                    // wide screen it stops at the card's own width.
                    for (offset in 1..3) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                            InRow(offset, rowStacked)
                        }
                    }
                }
            } else {
                // The partner's card stays between the two side columns, so on a small phone it
                // never reaches over them.
                Seated(2, Side.TOP, Modifier.align(Alignment.TopCenter).padding(top = 10.dp).widthIn(max = topRoomAcross))
                // Inside the felt's dotted line, both at one height whatever their names and bones,
                // in the felt's middle; the partner's card sits between them, so a short felt still
                // has the whole column of bones.
                Box(
                    Modifier.align(Alignment.CenterStart).fillMaxHeight()
                        .padding(start = FELT_LINE_CLEAR, top = FELT_LINE_CLEAR, bottom = FELT_LINE_CLEAR),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.heightIn(max = sideSeatHeight).height(sideSeatHeight)) {
                        Seated(1, Side.RIGHT, Modifier.align(Alignment.TopCenter))
                    }
                }
                Box(
                    Modifier.align(Alignment.CenterEnd).fillMaxHeight()
                        .padding(end = FELT_LINE_CLEAR, top = FELT_LINE_CLEAR, bottom = FELT_LINE_CLEAR),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.heightIn(max = sideSeatHeight).height(sideSeatHeight)) {
                        Seated(3, Side.LEFT, Modifier.align(Alignment.TopCenter))
                    }
                }
            }
            // A watcher sees the one they watch in their own chair, at the foot of the felt.
            if (view.spectating) Seated(0, Side.TOP, Modifier.align(Alignment.BottomCenter).padding(bottom = FELT_LINE_CLEAR).widthIn(max = topRoomAcross))
            // Whose turn and what to do, at this player's own edge of the felt (it used to sit in
            // the tray's row, where the buttons squeezed it to an empty slot).
            // A word from the game (a player left, a bot sits in) takes the turn line's place for
            // its few seconds; the clock stays.
            if (!view.spectating) {
                val line = tableStatus(view, selected, standingIn)
                val notice = NoticeSpot.message
                if (line.isNotBlank() || notice != null) Row(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = FELT_LINE_CLEAR + 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val clock = view.isYourMove && view.turnMillisLeft != null
                    if (clock) {
                        OwnTurnClock(view)
                        Spacer(Modifier.width(6.dp))
                    }
                    if (notice != null) TableNotice(notice, Modifier.widthIn(max = noticeAcross - if (clock) 48.dp else 0.dp))
                    else TurnPill(line, lit = view.isYourMove, modifier = Modifier.testTag("turn-pill"))
                }
            }

            // A glass of tea and a cup of coffee in the two bottom corners of the felt, below the
            // line of play, as the café table always had them. A word from the game takes the
            // whole width for its few seconds, and the two stand back meanwhile. On a felt too short
            // to keep them clear of the chairs they stay off the table. They come with the café's
            // sounds: with those turned off, the table is bare.
            val cups = sound.cafeOn && roomForCups && (view.spectating || NoticeSpot.message == null)
            if (cups) TeaGlass(Modifier.align(Alignment.BottomEnd).padding(end = CUP_INSET, bottom = FELT_LINE_CLEAR + 4.dp).size(32.dp, 38.dp))
            if (cups) CoffeeCup(Modifier.align(Alignment.BottomStart).padding(start = CUP_INSET, bottom = FELT_LINE_CLEAR + 6.dp).size(37.dp, 30.dp))

            GivenTile(view, inRow)

            Celebration(view, visible = over && !showSummary, modifier = Modifier.fillMaxSize())

            // «دورك!» slides in over the table when the turn comes round to this player.
            TurnBanner(view, Modifier.align(Alignment.Center))

            // Sounds and faces show over the edge of the table nearest whoever sent them.
            // The table keeps its size, so a long line never nudges it aside.
            listOf(
                seatAt(1) to Alignment.CenterStart,
                seatAt(3) to Alignment.CenterEnd,
                view.yourSeat to Alignment.BottomCenter,
            ).forEach { (seat, edge) ->
                emotes.lastOrNull { it.seat == seat }?.let {
                    EmoteBubble(it, Modifier.align(edge).padding(horizontal = 6.dp, vertical = 8.dp))
                }
            }
            // The partner across sits at the top middle: their bubble shows on the felt just
            // under the chairs, so it never covers a picture or a chair's number (Ali, Dec 27).
            emotes.lastOrNull { it.seat == seatAt(2) }?.let {
                val underChairs = when {
                    old -> OLD_TOP_ROOM
                    !inRow -> EDGE_TOP_ROOM
                    rowStacked -> ROW_ROOM_STACKED
                    else -> ROW_ROOM
                }
                EmoteBubble(it, Modifier.align(Alignment.TopCenter).padding(top = underChairs, start = 6.dp, end = 6.dp))
            }
            // From a watcher: in the corner, with their name.
            emotes.lastOrNull { it.seat == com.teera.core.ServerMessage.EmoteShown.WATCHER_SEAT }?.let {
                EmoteBubble(it, Modifier.align(Alignment.TopStart).padding(8.dp))
            }
        }
        }

        Hand(
            view = view,
            selected = selected,
            playable = handHighlights(view, rescueMode),
            onTap = { tile -> if (!view.spectating) tapTile(tile) },
            onEmote = onEmote,
            talk = talk,
            chat = chat,
            onChat = onChat,
            onRaiseAlert = onRaiseAlert?.takeIf { view.alertVote == null && !over }?.let { raise -> { askAlert = true } },
            onStandIn = onStandIn.takeIf { view.spectating && onChat != null && !over },
            avatar = { size -> avatarFor(view.yourSeat, size) },
            onReport = onReport?.takeIf { onChat != null && view.others(myId).isNotEmpty() }?.let { { picking = PeopleAction.REPORT } },
            speaking = speaking,
            compact = view.spectating && shortScreen,
        )

    if (pickingView) {
        Dialog(onDismissRequest = { pickingView = false }) {
            TableViewPicker(current = TableViewNow.currentFor(bigScreen), onPick = { TableViewNow.pick(it); pickingView = false })
        }
    }

    if (picking == PeopleAction.SWAP) {
        SwapPicker(view.seats, view.spectators, onSwap = { a, b -> onSwap?.invoke(a, b) }, onClose = { picking = null })
    }

    if (picking == PeopleAction.LET_BACK) {
        PeopleDialog(
            title = "ترجّع منو؟",
            note = "يگدر يرجع للغرفة يتفرج، ويقعد بكرسي إذا فرغ. ما ينطرد مرة ثانية إلا إذا طلّعته.",
            people = sentOut.map { it.playerId to it.name },
            label = { "رجّعه" },
            onPick = { id, _ -> onLetBack?.invoke(id); picking = null },
            onClose = { picking = null },
        )
    }

    if (picking == PeopleAction.UNBLOCK) {
        PeopleDialog(
            title = "شيل الحظر عن منو؟",
            note = "يرجعلك صوته وكتابته وعزايمه.",
            people = blocked.entries.map { it.key to it.value },
            label = { "شيل الحظر" },
            onPick = { id, name -> onBlock?.invoke(id, name, false); picking = null },
            onClose = { picking = null },
        )
    }

    if (picking == PeopleAction.MUTE) {
        PeopleDialog(
            title = "اكتم منو؟",
            note = "ما تسمع صوته ولا تشوف كتابته ووجوهه لحد ما تسكّر اللعبة. هو ما يدري.",
            people = view.others(myId),
            label = { id -> if (id in muted) "رجّع صوته" else "اكتم" },
            onPick = { id, _ -> onMute?.invoke(id, id !in muted); picking = null },
            onClose = { picking = null },
        )
    }

    if (picking == PeopleAction.REPORT) {
        PeopleDialog(
            title = "بلّغ على منو؟",
            note = "على اللي يسب أو يغش أو اسمه وصورته مسيئة. البلاغ يروح للمطور.",
            people = view.others(myId),
            label = { "بلّغ" },
            onPick = { id, name -> reporting = id to name; picking = null },
            onClose = { picking = null },
        )
    }

    reporting?.let { (id, name) ->
        ReportDialog(
            name = name,
            blocked = id in blocked,
            onSend = { reason, text, alsoBlock -> onReport?.invoke(id, name, reason, text, alsoBlock) },
            onClose = { reporting = null },
        )
    }

    picking?.takeIf { it == PeopleAction.KICK || it == PeopleAction.BLOCK }?.let { action ->
        PeopleDialog(
            title = if (action == PeopleAction.KICK) "طلّع منو؟" else "احظر منو؟",
            note = if (action == PeopleAction.KICK) "يطلع من الغرفة وما يرجع إلا بعزيمة. إذا جان يلعب، يكمل بوت بكرسيه."
            else "ما توصلك عزايمه، وما تسمع صوته ولا تشوف كتابته. الحظر بتليفونك بس.",
            people = view.others(myId),
            label = { id -> if (action == PeopleAction.KICK) "طلّع" else if (id in blocked) "شيل الحظر" else "احظر" },
            onPick = { id, name ->
                if (action == PeopleAction.KICK) onKick?.invoke(id) else onBlock?.invoke(id, name, id !in blocked)
                picking = null
            },
            onClose = { picking = null },
        )
    }

    if (askTarget) {
        Dialog(onDismissRequest = { askTarget = false }) {
            Plaque {
                Text("غيّر النقاط", color = Felt.Brass, style = MaterialTheme.typography.displaySmall)
                Text(
                    "هسه اللعبة لـ ${view.rules.target}. تتغير إذا وافق كل اللي بالطاولة.",
                    color = Felt.Parchment,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    view.targetChoices().forEach { target ->
                        Button(
                            onClick = { askTarget = false; onProposeTarget?.invoke(target) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (target > view.rules.target) Felt.Brass else Felt.Rail,
                                contentColor = if (target > view.rules.target) Felt.Ink else Felt.Parchment,
                            ),
                            modifier = Modifier.testTag("target-$target"),
                        ) { Text("$target") }
                    }
                }
                OutlinedButton(onClick = { askTarget = false }) { Text("رجوع", color = Felt.Parchment) }
            }
        }
    }

    if (askAlert) {
        Dialog(onDismissRequest = { askAlert = false }) {
            Plaque {
                Text("ناخذ خاوة؟", color = Felt.Brass, style = MaterialTheme.typography.displaySmall)
                Text(
                    "على ${view.teamName(1 - view.yourTeam)}. الطاولة تصوّت، وتنقبل إذا وافق أكثر من النص.",
                    color = Felt.Parchment,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                GoldButton("إي، ناخذها", { askAlert = false; onRaiseAlert?.invoke() })
                TextButton(onClick = { askAlert = false }) { Text("لا، خليها", color = Felt.Muted) }
            }
        }
    }
    }

    // Not under the ad: the ad plays over the table alone, then the next game comes.
    if (over && showSummary && !ad) GameSummary(view, steps, onNextGame, onLeave, onBackToLobby)
    if (scoresOpen) ScoreSheet(view, onClose = { scoresOpen = false })

    // The rules, over the table, without leaving it.
    if (showRules) {
        Dialog(
            onDismissRequest = { showRules = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
            RulesScreen(onClose = { showRules = false })
        }
    }

    if (confirmLeave) {
        Dialog(onDismissRequest = { confirmLeave = false }) {
            Plaque {
                Text("تطلع من الطاولة؟", color = Felt.Brass, style = MaterialTheme.typography.titleLarge)
                Text(
                    if (onChat != null) {
                        "مكانك يبقى محفوظ: يلعب بوت بدالك لحد ما ترجع من «ارجع للطاولة» بالقائمة"
                    } else {
                        "الگيم ويا البوتات راح ينتهي"
                    },
                    color = Felt.Parchment,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { confirmLeave = false; onLeave() },
                        colors = ButtonDefaults.buttonColors(containerColor = Felt.Danger),
                    ) { Text("أطلع") }
                    OutlinedButton(onClick = { confirmLeave = false }) { Text("أبقى", color = Felt.Parchment) }
                }
            }
        }
    }

        // Winter: snow falling over the table, light enough to see the bones through; touches pass.
        if (com.teera.app.ui.theme.Looks.winter) FallingSnow(flakes = 36, seed = 5, alpha = 0.6f)

        // Questions, votes and table talk sit over the top of the screen (the scores and
        // the partner's chair), solid, inside the screen: nothing covers the bones.
        Column(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Prompt(
                view = view,
                rescueMode = rescueMode,
                onRescueMode = { rescueState.value = it },
                onMove = onMove,
            )
            view.alertVote?.let { vote -> AlertVotePanel(view, vote, onVoteAlert, Modifier) }
            view.targetVote?.takeIf { view.alertVote == null }?.let { vote -> TargetVotePanel(view, vote, onVoteTarget, Modifier) }
            if (onChat != null) ChatToast(chat, Modifier)
        }
    }
    }
}

private const val CELEBRATION_MS = 1_900L

/** How wide a side chair on the felt is, and how much of the felt's head the chair across takes. */
/** The players at the edges of the felt (two of the three table views): their pictures and columns. */
private val EDGE_FACE = 28.dp
private val EDGE_COLUMN = 48.dp
/** The two side seats' room, the same for both, so they sit level. */
private val SIDE_SEAT_HEIGHT = 136.dp
/** A watcher sees the shown hands at the sides, face up, so those seats are a little taller. */
private val SIDE_SEAT_HEIGHT_WATCHING = 166.dp
/** How far in from the felt's edge anything sits: past the dotted gold line drawn 10dp in. */
private val FELT_LINE_CLEAR = 14.dp

/** The tea and the coffee stand this far in from the felt's side, clear of its corner flowers. */
private val CUP_INSET = 36.dp

/** The shortest felt that has room for the tea and the coffee below the chairs at its sides. */
private val CUPS_MIN_FELT = 300.dp
/** Above the bones: the partner's row at the head of the felt. */
private val EDGE_TOP_ROOM = 68.dp
/**
 * The old table (D): the players larger than in A, as they sat before the three views (50 dp
 * then), in the same card as the other views: 40 dp is the most the partner's card holds.
 */
private val OLD_FACE = 40.dp
private val OLD_COLUMN = 64.dp
private val OLD_SIDE_SEAT_HEIGHT = 150.dp
private val OLD_SIDE_SEAT_HEIGHT_WATCHING = 180.dp
/** Above the bones in the old table: the partner's card, as tall as in A. */
private val OLD_TOP_ROOM = 68.dp
/**
 * The tray's buttons, centred, ten apart where there is room; where there is not (a very
 * small phone), closer, down to two, so every button shows whole.
 */
private object TrayArrangement : Arrangement.Horizontal {
    override val spacing = 2.dp

    override fun androidx.compose.ui.unit.Density.arrange(
        totalSize: Int,
        sizes: IntArray,
        layoutDirection: LayoutDirection,
        outPositions: IntArray,
    ) {
        if (sizes.isEmpty()) return
        val sum = sizes.sum()
        val gaps = sizes.size - 1
        val gap = if (gaps == 0) 0 else ((totalSize - sum) / gaps).coerceIn(spacing.roundToPx(), 10.dp.roundToPx())
        var x = ((totalSize - sum - gap * gaps) / 2).coerceAtLeast(0)
        val order = if (layoutDirection == LayoutDirection.Rtl) sizes.indices.reversed() else sizes.indices
        for (i in order) {
            outPositions[i] = x
            x += sizes[i] + gap
        }
    }
}

/** The other three in one row (the third view): their pictures, and the room above the bones. */
private val ROW_FACE = 28.dp
/** On a phone, where each card has only a third of the felt, the picture a little smaller. */
private val ROW_FACE_NARROW = 26.dp
/** The room above the bones: the three cards, picture set into the top edge of each. */
private val ROW_ROOM = 72.dp
private val ROW_ROOM_STACKED = 106.dp
/** Between the three cards in the row. */
private val ROW_GAP = 5.dp
/** A third of the felt narrower than this is a phone's: the pictures a little smaller. */
private val ROW_WIDE_SLOT = 150.dp
/** Bigger bones where the board is narrower between the side seats, and closer still with the camera. */
private const val EDGE_UNITS_ACROSS = 10.5f
private const val CAMERA_UNITS_ACROSS = 10.5f

// -- deciding taps -----------------------------------------------------------

/** What pressing a bone in hand comes to. */
internal sealed interface Tap {
    /** The tap settles it: send this move. */
    data class Send(val move: Move) : Tap

    /** The bone could go more than one way, so hold it up and let the table be tapped. */
    data class Select(val tile: Domino?) : Tap

    data object Ignore : Tap
}

/**
 * Decides what a tap on [tile] means, from nothing but the table as it stands.
 *
 * Kept free of Compose so it can be checked in a plain test, and so the click handler
 * that calls it carries no state of its own that could go stale.
 */
internal fun decideTap(view: PlayerView, tile: Domino, selected: Domino?, rescueMode: RescueMode?): Tap {
    if (!view.isYourMove) return Tap.Ignore

    if (view.phase == Phase.RESCUE) {
        return when (rescueMode) {
            RescueMode.GIVE ->
                if (view.legalMoves.any { it is Move.Give && it.domino == tile }) Tap.Send(Move.Give(tile))
                else Tap.Ignore
            RescueMode.PLAY_FOR -> {
                val arms = armsFor(view, tile)
                when (arms.size) {
                    0 -> Tap.Ignore
                    1 -> Tap.Send(Move.PlayFor(tile, arms.first()))
                    else -> Tap.Select(if (selected == tile) null else tile)
                }
            }
            null -> Tap.Ignore
        }
    }

    val plays = view.legalMoves.filterIsInstance<Move.Play>().filter { it.domino == tile }
    if (plays.isEmpty()) return Tap.Ignore

    // While the opening double's sides are being closed the engine picks the side, and
    // the moves carry no arm; a single home also needs no question asking.
    val arms = plays.mapNotNull { it.arm }.distinct()
    return when {
        arms.size <= 1 -> Tap.Send(plays.first())
        else -> Tap.Select(if (selected == tile) null else tile)
    }
}

/** Where a held bone may go: the arms the referee will accept it on. */
internal fun armsFor(view: PlayerView, tile: Domino): List<Arm> = when (view.phase) {
    Phase.RESCUE -> view.legalMoves.filterIsInstance<Move.PlayFor>().filter { it.domino == tile }.map { it.arm }
    else -> view.legalMoves.filterIsInstance<Move.Play>().filter { it.domino == tile }.mapNotNull { it.arm }
}

/** The move that lays a held bone on [arm]. */
internal fun placeOn(view: PlayerView, tile: Domino, arm: Arm): Move =
    if (view.phase == Phase.RESCUE) Move.PlayFor(tile, arm) else Move.Play(tile, arm)

/** Which tiles in hand are worth lighting up right now. */
private fun handHighlights(view: PlayerView, rescueMode: RescueMode?): Set<Domino> {
    if (!view.isYourMove) return emptySet()
    val moves = view.legalMoves
    return when {
        view.phase == Phase.RESCUE && rescueMode == RescueMode.GIVE ->
            moves.filterIsInstance<Move.Give>().map { it.domino }.toSet()
        view.phase == Phase.RESCUE && rescueMode == RescueMode.PLAY_FOR ->
            moves.filterIsInstance<Move.PlayFor>().map { it.domino }.toSet()
        view.phase == Phase.RESCUE -> emptySet()
        else -> moves.filterIsInstance<Move.Play>().map { it.domino }.toSet()
    }
}

/** The tile the last move put down, and the seat it came from, so it can fly in. */
private fun arrivalOf(view: PlayerView, inRow: Boolean = false): Arrival? =
    view.events.firstNotNullOfOrNull {
        when (it) {
            is GameEvent.Opened -> Arrival(it.domino, spotOf(view, it.seat, inRow))
            is GameEvent.Played -> Arrival(it.domino, spotOf(view, it.seat, inRow))
            is GameEvent.PlayedFor -> Arrival(it.domino, spotOf(view, it.rescuer, inRow))
            else -> null
        }
    }

/**
 * Where a seat's bones come from on the felt. With the other three in a row across the top,
 * the two at the sides sit at the top's two ends, so their bones come down from there rather
 * than in from the felt's edge.
 */
internal fun spotOf(view: PlayerView, seat: Int, inRow: Boolean = false): SeatSpot =
    when ((seat - view.yourSeat + 4) % 4) {
        0 -> SeatSpot.BOTTOM
        1 -> if (inRow) SeatSpot.TOP_START else SeatSpot.SIDE_START
        2 -> SeatSpot.TOP_MIDDLE
        else -> if (inRow) SeatSpot.TOP_END else SeatSpot.SIDE_END
    }

// -- the rail ----------------------------------------------------------------

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ScoreRail(
    view: PlayerView,
    sound: SoundSettings,
    onLeave: () -> Unit,
    talk: Talk? = null,
    onRules: () -> Unit = {},
    options: List<MenuOption> = emptyList(),
    /** Tapping the scores opens the whole sheet, game by game. */
    onScores: () -> Unit = {},
) {
    val us = view.scores.getOrElse(view.yourTeam) { 0 }
    val them = view.scores.getOrElse(1 - view.yourTeam) { 0 }
    val look = TableLook.current()
    val rolledUs = animateIntAsState(us, animationSpec = tween(900), label = "us").value
    val rolledThem = animateIntAsState(them, animationSpec = tween(900), label = "them").value

    // The scoreboard is a plaque of its own over the table (design3 WinterTable): the two
    // sides either end, what the match is played to in a medallion over the middle, and
    // which game hanging under it. It never runs into the table.
    Box(Modifier.fillMaxWidth().height(SCOREBOARD_HEIGHT)) {
        RailedPanel(
            look, radius = 18.dp, rail = 4.dp,
            modifier = Modifier
                .padding(start = 32.dp, end = 32.dp, top = 12.dp)
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onScores)
                .testTag("scores"),
        ) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                SideScore(
                    if (view.spectating) view.teamName(view.yourTeam) else "فريقك",
                    rolledUs, Color(0xFF9FE3B0), Modifier.weight(1f),
                )
                Spacer(Modifier.width(84.dp))
                SideScore(
                    if (view.spectating) view.teamName(1 - view.yourTeam) else "خصمك",
                    rolledThem, Color(0xFFFFB3A8), Modifier.weight(1f),
                )
            }
        }
        if (view.rules.byGames) {
            // Which game of how many: a locked game is played again, so it does not count.
            TableMedallion("گيمات", "${view.rules.games}", Modifier.align(Alignment.TopCenter).padding(top = 6.dp).testTag("target"))
            GamePill("گيم ${minOf(view.gamesPlayed + 1, view.rules.games)}", Modifier.align(Alignment.TopCenter).padding(top = 68.dp))
        } else {
            TableMedallion("الهدف", "${view.rules.target}", Modifier.align(Alignment.TopCenter).padding(top = 6.dp).testTag("target"))
            GamePill("گيم ${view.gameNumber}", Modifier.align(Alignment.TopCenter).padding(top = 68.dp))
        }
        if (view.alerts.any { it > 0 }) {
            Text(
                "خاوة ${view.alerts.getOrElse(view.yourTeam) { 0 }} · ${view.alerts.getOrElse(1 - view.yourTeam) { 0 }}",
                color = Felt.Danger,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.TopStart).padding(start = 44.dp, top = 70.dp),
            )
        }
        // The menu, small and round in the margin beside the plaque.
        Box(Modifier.align(Alignment.TopEnd).padding(top = 24.dp, end = 1.dp)) {
            // Everything else a player reaches for mid-game, behind one button.
            var menuOpen by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(30.dp).testTag("table-menu")) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "القائمة", tint = Felt.Brass)
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    // Item 20: the menu was a long list of tall lines, bigger than a phone's screen once a
                    // table of people had all its choices. Now the sounds are one row of round switches,
                    // the people choices small chips, and the rest short lines; same colours and icons.
                    modifier = Modifier.background(Felt.Rail).widthIn(min = 220.dp, max = 292.dp).testTag("table-menu-list"),
                ) {
                    // The words keep their size on a phone set to big text, as on the home.
                    val here = LocalDensity.current
                    androidx.compose.runtime.CompositionLocalProvider(
                        LocalDensity provides androidx.compose.ui.unit.Density(here.density, here.fontScale.coerceAtMost(1.15f)),
                    ) {
                    @Composable
                    fun Entry(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, lit: Boolean = true, action: () -> Unit) =
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 40.dp).clickable(onClick = action).padding(horizontal = 14.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(icon, contentDescription = null, tint = if (lit) Felt.Brass else Felt.Muted, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(label, color = if (lit) Felt.Parchment else Felt.Muted, fontSize = 15.sp, lineHeight = 20.sp, maxLines = 2)
                        }
                    @Composable
                    fun Switch(word: String, said: String, icon: androidx.compose.ui.graphics.vector.ImageVector, on: Boolean, tag: String, action: () -> Unit) =
                        Column(
                            Modifier.width(54.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = action).padding(vertical = 4.dp)
                                .semantics(mergeDescendants = true) { contentDescription = said }.testTag(tag),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier.size(38.dp).clip(CircleShape)
                                    .background(if (on) Felt.Brass.copy(alpha = 0.18f) else Color.Transparent)
                                    .border(1.5.dp, if (on) Felt.Brass else Felt.Muted.copy(alpha = 0.55f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { Icon(icon, contentDescription = null, tint = if (on) Felt.Brass else Felt.Muted, modifier = Modifier.size(20.dp)) }
                            Text(word, color = if (on) Felt.Parchment else Felt.Muted, fontSize = 10.5.sp, lineHeight = 13.sp, maxLines = 1, modifier = Modifier.padding(top = 3.dp))
                        }
                    androidx.compose.foundation.layout.FlowRow(
                        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Switch("الموسيقى", if (sound.musicOn) "الموسيقى شغّالة" else "الموسيقى طافية",
                            if (sound.musicOn) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff, sound.musicOn, "menu-music") { sound.onMusic(!sound.musicOn) }
                        Switch("الأصوات", if (sound.effectsOn) "أصوات اللعب شغّالة" else "أصوات اللعب طافية",
                            if (sound.effectsOn) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff, sound.effectsOn, "menu-effects") { sound.onEffects(!sound.effectsOn) }
                        Switch("المقهى", if (sound.cafeOn) "جو المقهى شغّال" else "جو المقهى طافي",
                            Icons.Rounded.LocalCafe, sound.cafeOn, "menu-cafe") { sound.onCafe(!sound.cafeOn) }
                        sound.onEmoji?.let { set ->
                            Switch("الإيموجي", if (sound.emojiOn) "أصوات الإيموجي شغّالة" else "أصوات الإيموجي طافية",
                                Icons.Rounded.EmojiEmotions, sound.emojiOn, "menu-emoji") { set(!sound.emojiOn) }
                        }
                        if (talk != null) {
                            Switch("جماعتي", if (talk.hearing) "أسمع جماعتي" else "جماعتي مكتومين",
                                if (talk.hearing) Icons.Rounded.RecordVoiceOver else Icons.Rounded.VoiceOverOff, talk.hearing, "menu-hearing") { talk.onHearing() }
                        }
                    }
                    HorizontalDivider(color = Felt.Brass.copy(alpha = 0.25f), modifier = Modifier.padding(vertical = 2.dp))
                    // Doing something about one of the people: small chips, the name is picked after.
                    val people = options.filter { it.short != null }
                    if (people.isNotEmpty()) {
                        Text("واحد من الناس", color = Felt.Muted, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.padding(start = 14.dp, top = 2.dp))
                        androidx.compose.foundation.layout.FlowRow(
                            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            people.forEach { option ->
                                Text(
                                    option.short!!, color = Felt.Parchment, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 1,
                                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).border(1.dp, Felt.Brass.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                                        .clickable { menuOpen = false; option.action() }.padding(horizontal = 12.dp, vertical = 5.dp),
                                )
                            }
                        }
                        HorizontalDivider(color = Felt.Brass.copy(alpha = 0.25f), modifier = Modifier.padding(vertical = 2.dp))
                    }
                    options.filter { it.short == null }.forEach { option ->
                        Entry(option.label, option.icon ?: Icons.Rounded.Visibility, option.lit) { menuOpen = false; option.action() }
                    }
                    Entry("القوانين", Icons.AutoMirrored.Rounded.MenuBook) { menuOpen = false; onRules() }
                    HorizontalDivider(color = Felt.Brass.copy(alpha = 0.4f))
                    Entry("اطلع من الطاولة", Icons.AutoMirrored.Rounded.ExitToApp) { menuOpen = false; onLeave() }
                    }
                }
            }
        }
    }
}

/** One side of the scoreboard: who, and their points rolling to the new number. */
@Composable
private fun SideScore(label: String, value: Int, labelColour: Color, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            label, color = labelColour, fontSize = 11.sp, lineHeight = 12.sp, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
        // A score can go below zero; isolated so the minus stays in front of it.
        Text("\u2066$value\u2069", color = Color.White, fontSize = 21.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

internal val SCOREBOARD_HEIGHT = 92.dp

/** Below this the screen is short: a watcher's tray closes up (item 20). */
private val SHORT_SCREEN = 640.dp

/** Lapis and gold, as the home's rosette: the score the match is played to, and a «گيم N» pill under it. */
@Composable
private fun TargetMedallion(target: String, game: String) {
    Box(Modifier.size(width = 64.dp, height = 62.dp).testTag("target"), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier
                .size(50.dp)
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Home3.LapisLit, Home3.Lapis)))
                .border(2.dp, Home3.disc, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(target, color = Home3.GoldTop, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .clip(RoundedCornerShape(50))
                .background(Home3.disc)
                .border(1.dp, Home3.GoldDeep, RoundedCornerShape(50))
                .padding(horizontal = 8.dp, vertical = 1.dp),
        ) {
            Text(game, color = Home3.GoldInk, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/**
 * An engraved plaque: a small label over a big value. A score rolls to its new number
 * rather than jumping to it.
 */
@Composable
private fun ScorePlate(label: String, value: String, colour: Color, animated: Int? = null) {
    val rolled = animated?.let { target -> animateIntAsState(target, animationSpec = tween(900), label = "score").value }
    Column(
        modifier = Modifier
            .height(58.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF120B05).copy(alpha = 0.55f))
            .border(1.dp, Felt.Brass.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            label,
            color = Felt.Muted,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 92.dp),
        )
        Text(
            // A score can go below zero; isolated so the minus stays in front of it.
            "\u2066" + (rolled?.toString() ?: value) + "\u2069",
            color = colour,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
        )
    }
}

// -- the seats ----------------------------------------------------------------

private fun Emote.words(): String = when (this) {
    Emote.GULP -> "ابلع!"
    Emote.DRUMROLL -> "طبول…"
    Emote.SAD -> "راحت عليك"
    Emote.SLAP -> "خذ!"
    Emote.NO_WAY -> "بالله ما طيغ!"
    Emote.CHAT -> "يلا شباب خلي نسولف"
    Emote.SHEEL -> "شيل!"
    Emote.SPLOOSH -> "سبلوش!"
    Emote.WALLAH -> ""
    Emote.GHASHANA -> "غشعنا على وجه الخير"
    Emote.KHATLA -> "خاتلة!"
    Emote.MALYAN -> "مليان مليان"
    Emote.BAS_QALEEL -> "بس قليييل"
    Emote.MUKHRIJ -> "مخرج جيبلي النعال"
    Emote.LAW_ATEEQ -> "لو اطيق اقوم دقوم"
    Emote.AFYA -> "عفية!"
    Emote.MAQAMAT -> "وحّد المقامات"
    Emote.FEEMA_BAAD -> "فيما بعد"
    Emote.YA_SALAM -> "يا سلام!"
    Emote.SAKKIRHA -> "سكّرها"
    Emote.KHALLI_NSHOOF -> "خلّي نشوف"
    Emote.MINU_LIABHA -> "هاي منو لعبها؟"
    Emote.WALAK_SHNU -> "ولك شنو هذا!"
    Emote.ALA_KEIFAK -> "على كيفك"
    Emote.YALLA_KHALLISNI -> "يلا خلّصني"
    Emote.DAGGEIT -> "دگّيت"
    else -> ""
}

/** A soundboard press, popping up over whoever pressed it. */
@Composable
private fun EmoteBubble(shown: ShownEmote, modifier: Modifier = Modifier) {
    if (shown.emote.isFace || shown.emote.isSticker) {
        FaceBurst(shown, modifier)
        return
    }
    key(shown.id) {
        val pop = remember { Animatable(0.4f) }
        LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium)) }
        Box(
            modifier
                .scale(pop.value)
                .clip(RoundedCornerShape(14.dp))
                .background(Felt.Parchment)
                .border(1.5.dp, Felt.Brass, RoundedCornerShape(14.dp))
                .widthIn(max = 200.dp)
                .padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Text(
                shown.from?.let { "$it: ${shown.emote.words()}" } ?: shown.emote.words(),
                color = Felt.Ink,
                style = MaterialTheme.typography.titleMedium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

// -- moments -------------------------------------------------------------------

/**
 * A tile handed to a stuck player crosses the table face down, from the hand that gave
 * it to the hand that has to take it.
 */
@Composable
private fun GivenTile(view: PlayerView, inRow: Boolean = false) {
    val gave = view.events.filterIsInstance<GameEvent.Gave>().lastOrNull() ?: return
    val from = spotOf(view, gave.from, inRow)
    val to = spotOf(view, gave.to, inRow)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val travel = remember(view) { Animatable(0f) }
    LaunchedEffect(view) { travel.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
    if (travel.value >= 1f) return

    Canvas(Modifier.fillMaxSize()) {
        val start = from.anchor(size.width, size.height, rtl)
        val end = to.anchor(size.width, size.height, rtl)
        val t = travel.value
        val arc = -size.height * 0.18f * sin(kotlin.math.PI * t).toFloat()
        val at = Offset(start.x + (end.x - start.x) * t, start.y + (end.y - start.y) * t + arc)
        val w = size.minDimension * 0.07f
        rotate(t * 200f, at) {
            translate(at.x - w / 2f, at.y - w) {
                drawDomino(null, null, w, w * 2f, vertical = true, faceUp = false)
            }
        }
    }
}

/**
 * The moment a game ends: the word for it, large, with gold thrown in the air. Kept short,
 * then the sums take over.
 */
@Composable
private fun Celebration(view: PlayerView, visible: Boolean, modifier: Modifier = Modifier) {
    val result = view.lastGame
    val matchOver = view.phase == Phase.MATCH_OVER
    val weLost = view.losingTeam == view.yourTeam
    val ourGame = result?.winnerSeat?.let { teamOf(it) == view.yourTeam } ?: false

    val word = when {
        matchOver -> if (weLost) "خسرنا" else "فزنا"
        result?.end == GameEnd.TEERA -> "طيرة!"
        result?.end == GameEnd.X -> "اكس!"
        result?.end == GameEnd.BLOCKED -> "قفلت"
        else -> ""
    }
    val festive = (matchOver && !weLost) || (!matchOver && ourGame && result?.end != GameEnd.BLOCKED)

    AnimatedVisibility(
        visible = visible && word.isNotEmpty(),
        enter = fadeIn(tween(160)) + scaleIn(spring(dampingRatio = 0.5f), initialScale = 0.4f),
        exit = fadeOut(tween(220)),
        modifier = modifier,
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
            if (festive || result?.end == GameEnd.TEERA) GoldBurst(seed = view.gameNumber)
            Text(
                word,
                color = if (festive) Felt.Brass else Felt.Parchment,
                fontSize = 76.sp,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.displayLarge,
            )
        }
    }
}

/** Gold leaf thrown up from the middle of the table and falling back. */
@Composable
private fun GoldBurst(seed: Int) {
    val progress = remember(seed) { Animatable(0f) }
    LaunchedEffect(seed) { progress.animateTo(1f, tween(1700, easing = LinearEasing)) }
    val flakes = remember(seed) {
        val rng = Random(seed * 7919 + 11)
        List(46) {
            Triple(rng.nextFloat() * 360f, 0.35f + rng.nextFloat() * 0.65f, rng.nextFloat())
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        val t = progress.value
        val origin = Offset(size.width / 2f, size.height * 0.48f)
        val reach = size.minDimension * 0.62f
        flakes.forEach { (angle, speed, shade) ->
            val radians = angle.toDouble() * kotlin.math.PI / 180.0
            val distance = reach * speed * (1f - (1f - t) * (1f - t))
            val fall = size.height * 0.28f * t * t
            val at = Offset(
                origin.x + (cos(radians) * distance).toFloat(),
                origin.y + (sin(radians) * distance).toFloat() * 0.75f + fall,
            )
            val colour = if (shade > 0.5f) Felt.GoldLit else Felt.Brass
            val s = 3.5f + shade * 5f
            rotate(angle + t * 540f * (shade - 0.5f), at) {
                drawRect(colour.copy(alpha = (1f - t).coerceIn(0f, 1f)), Offset(at.x - s, at.y - s / 2f),
                    androidx.compose.ui.geometry.Size(s * 2f, s))
            }
        }
    }
}

// -- what the table is waiting for ---------------------------------------------

/** The one thing the table is waiting for, said plainly. */
@Composable
private fun Prompt(
    view: PlayerView,
    rescueMode: RescueMode?,
    onRescueMode: (RescueMode?) -> Unit,
    onMove: (Move) -> Unit,
    modifier: Modifier = Modifier,
) {
    val waitingOn = view.actingSeat?.let { view.seatInfo(it)?.name } ?: ""
    val asking = view.isYourMove && view.phase in setOf(Phase.TEERA_OFFER, Phase.REDEAL_OFFER, Phase.RESCUE) ||
        view.phase == Phase.RESCUE && view.stuckSeat == view.yourSeat
    // Nothing to ask: take no room at all, not even an empty margin over the scores.
    if (!asking) return

    Box(modifier) {
        when {
            view.phase == Phase.TEERA_OFFER && view.isYourMove -> Panel {
                Text(
                    if (view.handPips == 0) "تقدر تطير بصفر" else "تقدر تطير ${teeraWord(view.handPips)}",
                    color = Felt.Brass,
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    "الطيرة تنهي الگيم بدون اكس" + if (view.handPips == 1) "، والواحد ينحسب عليكم" else "",
                    color = Felt.Parchment,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onMove(Move.Teera) },
                        colors = ButtonDefaults.buttonColors(containerColor = Felt.Brass, contentColor = Felt.Ink),
                    ) { Text("طيّر", style = MaterialTheme.typography.labelLarge) }
                    OutlinedButton(onClick = { onMove(Move.CarryOn) }) {
                        Text("كمّل للاكس", color = Felt.Parchment)
                    }
                }
            }

            view.phase == Phase.REDEAL_OFFER && view.isYourMove -> Panel {
                Text("بيدك أربع چفتات", color = Felt.Brass, style = MaterialTheme.typography.titleLarge)
                Text("تقدر تعيد الخلط، أو تكمّل بيدك", color = Felt.Parchment, style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onMove(Move.Redeal) },
                        colors = ButtonDefaults.buttonColors(containerColor = Felt.Brass, contentColor = Felt.Ink),
                    ) { Text("أعد الخلط") }
                    OutlinedButton(onClick = { onMove(Move.KeepHand) }) { Text("كمّل", color = Felt.Parchment) }
                }
            }

            view.phase == Phase.RESCUE && view.isYourMove -> Panel {
                val stuckName = view.stuckSeat?.let { view.seatInfo(it)?.name }.orEmpty()
                Text("$stuckName گلى", color = Felt.Brass, style = MaterialTheme.typography.titleLarge)
                when (rescueMode) {
                    null -> {
                        Text("تلعب تنطي؟", color = Felt.Parchment, style = MaterialTheme.typography.bodyLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onRescueMode(RescueMode.PLAY_FOR) },
                                enabled = view.legalMoves.any { it is Move.PlayFor },
                                colors = ButtonDefaults.buttonColors(containerColor = Felt.Brass, contentColor = Felt.Ink),
                            ) { Text("العب بداله", maxLines = 1, softWrap = false) }
                            OutlinedButton(onClick = { onRescueMode(RescueMode.GIVE) }) {
                                Text("انطيه بول", color = Felt.Parchment, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    RescueMode.GIVE -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("اختر البول اللي تنطيه", color = Felt.Parchment)
                        TextButton(onClick = { onRescueMode(null) }) { Text("رجوع", color = Felt.Brass) }
                    }
                    RescueMode.PLAY_FOR -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("اختر البول اللي تلعبه", color = Felt.Parchment)
                        TextButton(onClick = { onRescueMode(null) }) { Text("رجوع", color = Felt.Brass) }
                    }
                }
            }

            view.phase == Phase.RESCUE && view.stuckSeat == view.yourSeat -> Panel {
                Text("گليت", color = Felt.Danger, style = MaterialTheme.typography.titleLarge)
                Text(
                    "$waitingOn إما ينطيك بول أو يلعب بدالك",
                    color = Felt.Parchment,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            else -> Unit
        }
    }
}

@Composable
private fun Panel(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Felt.Rail)
            .border(1.dp, Felt.Brass.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) { content() }
}

// -- your hand ------------------------------------------------------------------

@Composable
private fun Hand(
    view: PlayerView,
    selected: Domino?,
    playable: Set<Domino>,
    onTap: (Domino) -> Unit,
    onEmote: (Emote) -> Unit,
    talk: Talk? = null,
    onRaiseAlert: (() -> Unit)? = null,
    chat: List<com.teera.app.ChatLine> = emptyList(),
    onChat: ((String) -> Unit)? = null,
    onStandIn: ((Int) -> Unit)? = null,
    /** The watched player's picture, for a watcher: they sit where this player's own chair would be. */
    avatar: (@Composable (Dp) -> Unit)? = null,
    /** Reporting somebody at the table, from the tray (a watcher has it there too). */
    onReport: (() -> Unit)? = null,
    /** Seats talking now, to ring the watchers who are. */
    speaking: Set<Int> = emptySet(),
    /** A watcher on a short phone: the backs of the bones smaller and the lines closer. */
    compact: Boolean = false,
) {
    // Which tray is up over the hand: the faces or the sounds; null for neither.
    var trayOpen by remember { mutableStateOf<Boolean?>(null) }
    val standingIn = !view.spectating && view.seatInfo(view.yourSeat)?.standIn != null
    var chatOpen by remember { mutableStateOf(false) }
    // Lines that arrived while the chat was closed.
    var seenChat by remember { mutableStateOf(chat.size) }
    if (chatOpen) seenChat = chat.size
    val status = tableStatus(view, selected, standingIn)
    val look = TableLook.current()
    // The tray is a railed panel of its own under the table (design3 WinterTable): the turn
    // pill and the round gold buttons along its head, the bones on a ledge at its foot.
    Box(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 12.dp)) {
    RailedPanel(look, radius = 26.dp, rail = 4.dp, modifier = Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
        Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp)) {
            // One row of round buttons, each named under it, centred: whose turn it is now sits
            // on the felt at this player's own edge (TableScreen), so nothing here is squeezed.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.Top,
            ) {
                if (onStandIn != null) {
                    view.openChairs().firstOrNull { view.isDropped(it) }?.let { seat ->
                        StandInButton(view.seatName(seat)) { onStandIn(seat) }
                        Spacer(Modifier.width(4.dp))
                    }
                }
            // The tray: one gold button each, always in the same places, so the thumb
            // learns them. A watcher has the same, and can report from it too; a player
            // reports from the ⋮ menu, which keeps the row short.
            Row(
                // The rest of the row, so on a very small phone the buttons close up a little
                // rather than the last of them being cut at the edge.
                Modifier.weight(1f).testTag("tray"),
                horizontalArrangement = TrayArrangement,
                verticalAlignment = Alignment.Top,
            ) {
                if (talk != null) {
                    TrayButton(
                        if (talk.micOn) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                        if (talk.micOn) "سد المايك" else "افتح المايك", "mic", lit = talk.micOn, ring = talk.micOn && talk.talking,
                        onClick = talk.onMic,
                    )
                    TrayButton(
                        // Headphones: what the others say comes to this player; off, nobody is heard.
                        if (talk.hearing) Icons.Rounded.Headphones else Icons.Rounded.HeadsetOff,
                        if (talk.hearing) "اكتم أصواتهم" else "رجّع أصواتهم", "hearing", lit = talk.hearing,
                        onClick = talk.onHearing,
                    )
                }
                if (onChat != null) {
                    TrayButton(
                        Icons.AutoMirrored.Rounded.Chat, "الكتابة", "chat",
                        badge = (chat.size - seenChat).coerceAtLeast(0),
                    ) { chatOpen = true }
                }
                TrayButton(null, "وجوه", "faces", lit = trayOpen == true, face = true) {
                    trayOpen = if (trayOpen == true) null else true
                }
                TrayButton(Icons.Rounded.Campaign, "ردود صوتية", "sounds", lit = trayOpen == false) {
                    trayOpen = if (trayOpen == false) null else false
                }
                if (onReport != null && view.spectating) TrayButton(Icons.Rounded.Flag, "بلّغ", "report", onClick = onReport)
                if (onRaiseAlert != null) AlertButton(onRaiseAlert)
            }
            }
            // A watcher sees who else is watching with them, as the mockup's spectator tray.
            // A watcher has six buttons in the head row; whose shoulder they look over goes under it.
            if (view.spectating) {
                Box(Modifier.fillMaxWidth().padding(top = if (compact) 4.dp else 8.dp, start = 12.dp, end = 12.dp)) {
                    TurnPill(status, lit = false, modifier = Modifier.testTag("turn-pill"))
                }
            }
            if (view.spectators.isNotEmpty()) Box(Modifier.padding(top = if (compact) 2.dp else 6.dp)) { Watchers(view, speaking) }
            // The tray floats above the hand rather than pushing it down, so the bones stay
            // exactly where the thumb expects them.
            if (trayOpen != null) {
                androidx.compose.ui.window.Popup(
                    popupPositionProvider = AboveAnchor,
                    onDismissRequest = { trayOpen = null },
                ) {
                    Box(
                        Modifier
                            .padding(horizontal = 10.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Felt.Rail)
                            .border(1.dp, Felt.Brass.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
                            .padding(vertical = 6.dp),
                    ) {
                        val pick: (Emote) -> Unit = { emote ->
                            onEmote(emote)
                            trayOpen = null
                        }
                        if (trayOpen == true) {
                            Column {
                                FacesTray(pick)
                                // The café stickers, for everybody, under the faces (point 25).
                                CafeStickerRow(pick)
                                // Opened with the winter look: its stickers, under the faces.
                                if (com.teera.app.ui.theme.Skin.WINTER in com.teera.app.ui.theme.Looks.opened) StickerRow(pick)
                            }
                        } else SoundTray(pick)
                    }
                }
            }

            if (chatOpen && onChat != null) {
                ChatDialog(chat, onSend = onChat, onClose = { chatOpen = false })
            }

            Spacer(Modifier.height(4.dp))

            // Bones sized to the hand: seven sit comfortably, and a hand swollen by tiles
            // pushed onto it still fits on one row without scrolling.
            BoxWithConstraints(Modifier.fillMaxWidth().height(if (compact) 78.dp else 112.dp).padding(horizontal = 10.dp)) {
                // The ledge the bones stand on.
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(14.dp)
                        .shadow(3.dp, RoundedCornerShape(7.dp))
                        .clip(RoundedCornerShape(7.dp))
                        .background(Brush.verticalGradient(look.ledge)),
                )
                val count = (if (view.spectating && view.hand.isEmpty()) view.handCounts.getOrElse(view.yourSeat) { 0 } else view.hand.size).coerceAtLeast(1)
                val gap = 5.dp
                val tileWidth = ((maxWidth - gap * (count - 1)) / count).coerceIn(if (compact) 24.dp else 30.dp, if (compact) 32.dp else 48.dp)

                // The player's own arrangement of their bones: press, hold and slide one to
                // move it. Kept for the whole game; tiles that arrive go on the end.
                var order by remember(view.gameNumber) { mutableStateOf(listOf<Domino>()) }
                val shown = order.filter { it in view.hand } + view.hand.filter { it !in order }
                var dragging by remember { mutableStateOf<Domino?>(null) }
                var dragX by remember { mutableStateOf(0f) }
                val density = LocalDensity.current
                val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                val step = with(density) { (tileWidth + gap).toPx() }
                val rowWidth = with(density) { maxWidth.toPx() }
                val currentShown by rememberUpdatedState(shown)

                Row(
                    Modifier
                        .fillMaxSize()
                        .padding(bottom = 7.dp)
                        .pointerInput(step, rowWidth, rtl) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { at ->
                                    val tiles = currentShown
                                    val start = (rowWidth - (step * tiles.size - (step - with(density) { tileWidth.toPx() }))) / 2f
                                    val fromLeft = ((at.x - start) / step).toInt().coerceIn(0, tiles.lastIndex.coerceAtLeast(0))
                                    dragging = tiles.getOrNull(if (rtl) tiles.lastIndex - fromLeft else fromLeft)
                                    dragX = 0f
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    val tile = dragging ?: return@detectDragGesturesAfterLongPress
                                    dragX += amount.x
                                    val shift = (dragX / step).let { if (it > 0.5f) 1 else if (it < -0.5f) -1 else 0 }
                                    if (shift != 0) {
                                        val tiles = currentShown.toMutableList()
                                        val from = tiles.indexOf(tile)
                                        // Right to left, the list runs from the right edge.
                                        val to = (from + if (rtl) -shift else shift).coerceIn(0, tiles.lastIndex)
                                        if (to != from) {
                                            tiles.removeAt(from)
                                            tiles.add(to, tile)
                                            order = tiles
                                        }
                                        dragX -= shift * step
                                    }
                                },
                                onDragEnd = { dragging = null; dragX = 0f },
                                onDragCancel = { dragging = null; dragX = 0f },
                            )
                        },
                    horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    // A watcher behind somebody who keeps their bones hidden sees their backs.
                    if (view.spectating && shown.isEmpty()) {
                        repeat(view.handCounts.getOrElse(view.yourSeat) { 0 }) {
                            DominoTile(null, Modifier.size(tileWidth, tileWidth * 2), faceUp = false)
                        }
                    }
                    shown.forEachIndexed { index, tile ->
                        key(view.gameNumber, tile) {
                            val lifted = tile == dragging
                            Box(
                                Modifier
                                    .zIndex(if (lifted) 1f else 0f)
                                    .graphicsLayer {
                                        if (lifted) {
                                            translationX = dragX
                                            translationY = -14f
                                            scaleX = 1.08f
                                            scaleY = 1.08f
                                        }
                                    },
                            ) {
                                HandTile(
                                    tile = tile,
                                    index = index,
                                    width = tileWidth,
                                    live = tile in playable,
                                    picked = selected == tile,
                                    faded = view.isYourMove && tile !in playable,
                                    onTap = onTap,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
}

@Composable
private fun HandTile(
    tile: Domino,
    index: Int,
    width: androidx.compose.ui.unit.Dp,
    live: Boolean,
    picked: Boolean,
    faded: Boolean,
    onTap: (Domino) -> Unit,
) {
    // Dealt in one at a time, as a hand is picked up off the table.
    val dealt = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 70L)
        dealt.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow))
    }
    // You push a bone forward before you lay it, so a playable one stands a little proud
    // of the rest and the chosen one stands further still.
    val lift by animateDpAsState(
        targetValue = if (picked) 16.dp else if (live) 8.dp else 0.dp,
        label = "lift",
    )
    DominoTile(
        domino = tile,
        modifier = Modifier
            .padding(bottom = lift)
            .size(width, width * 2)
            .scale(0.6f + 0.4f * dealt.value)
            .alpha(dealt.value.coerceIn(0f, 1f))
            .clickable { onTap(tile) }
            .testTag("hand-tile-$tile"),
        highlight = when {
            picked -> Felt.Brass
            live -> Felt.Playable.copy(alpha = 0.85f)
            else -> null
        },
        faded = faded,
    )
}

/**
 * The soundboard: a button that opens a tray of sounds everybody at the table hears.
 * Six are too many to sit beside the mic all the time, so they come up when wanted.
 */
@Composable
private fun SoundboardButton(open: Boolean, onToggle: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (open) Felt.Brass else Color(0xFF120B05).copy(alpha = 0.5f))
            .border(1.dp, Felt.Brass.copy(alpha = 0.7f), CircleShape)
            .clickable(onClick = onToggle)
            .testTag("soundboard"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.Campaign,
            contentDescription = "الأصوات",
            tint = if (open) Felt.Ink else Felt.Brass,
        )
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun SoundTray(onEmote: (Emote) -> Unit) {
    // With the new voices the tray is taller than a small phone has room for above the hand,
    // so it stops at a height that always fits and scrolls inside.
    val scroll = rememberScrollState()
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth().heightIn(max = 340.dp)
            // The row that does not fit fades at the bottom, so the tray reads as one that slides.
            .graphicsLayer(compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                val fade = 34.dp.toPx()
                if (scroll.value < scroll.maxValue) drawRect(
                    androidx.compose.ui.graphics.Brush.verticalGradient(1f - fade / size.height to Color.Black, 1f to Color.Transparent),
                    blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                )
                if (scroll.value > 0) drawRect(
                    androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, fade / size.height to Color.Black),
                    blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                )
            }
            .verticalScroll(scroll)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Emote.BOARD.forEach { emote ->
            // A voice not opened yet shows locked; a tap opens its buy card (ShopPage.kt).
            val mine = Shelf.hasVoice(emote)
            Box(
                Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF120B05).copy(alpha = 0.55f))
                    .border(1.dp, Felt.Brass.copy(alpha = if (mine) 0.7f else 0.35f), RoundedCornerShape(14.dp))
                    .clickable { if (mine) onEmote(emote) else Shelf.ask(com.teera.core.Store.voiceId(emote)) }
                    .padding(start = 12.dp, end = if (mine) 12.dp else 6.dp, top = 5.dp, bottom = 5.dp)
                    .testTag("emote-${emote.name}"),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(emote.label(), color = if (mine) Felt.Parchment else Felt.Muted, style = MaterialTheme.typography.labelLarge)
                    if (!mine) LockMark(size = 16.dp)
                }
            }
        }
    }
}

/**
 * One round gold button of the table's tray. Lit, it is solid gold; dark, a gold rim on
 * walnut. A ring outside it (the voice going out) never moves what is around it.
 */
@Composable
private fun TrayButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    label: String,
    tag: String,
    lit: Boolean = false,
    ring: Boolean = false,
    badge: Int = 0,
    face: Boolean = false,
    onClick: () -> Unit,
) {
    val look = TableLook.current()
    Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
        if (ring) SpeakingHalo(46.dp)
        // A gold ring round a dark disc (lit: all gold), as the mockup's tray buttons.
        Box(
            Modifier
                .size(40.dp)
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(Brush.sweepGradient(listOf(Color(0xFFFFF0C2), Color(0xFFC99A45), Color(0xFFFFF8DD), Color(0xFFA67C2E), Color(0xFFFFF0C2))))
                .padding(3.dp)
                .clip(CircleShape)
                .background(if (lit) Home3.disc else Brush.radialGradient(look.button))
                .clickable(onClick = onClick)
                .testTag(tag),
            contentAlignment = Alignment.Center,
        ) {
            if (face) {
                Image(com.teera.app.facePainter("face_joy"), contentDescription = label, modifier = Modifier.size(24.dp))
            } else if (icon != null) {
                Icon(icon, contentDescription = label, tint = if (lit) Home3.GoldInk else Color(0xFFF0D79A), modifier = Modifier.size(20.dp))
            }
        }
        if (badge > 0) {
            Box(
                Modifier.align(Alignment.TopEnd).size(18.dp).clip(CircleShape).background(Felt.Danger),
                contentAlignment = Alignment.Center,
            ) { Text("${badge.coerceAtMost(9)}", color = Felt.Parchment, style = MaterialTheme.typography.labelSmall) }
        }
    }
}

/** One more line in the table's ⋮ menu. */
data class MenuOption(
    val label: String,
    val lit: Boolean = true,
    /** The option's own mark in the menu; most show the eye. */
    val icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    /** Makes it one of the chips for doing something about one of the people («اكتم», «احظر»…). */
    val short: String? = null,
    val action: () -> Unit,
)

/** Who is watching: small pictures under the partner's seat, ringed while they talk. */
@Composable
private fun Watchers(view: PlayerView, speaking: Set<Int>) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("يتفرجون:", color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.width(6.dp))
        view.spectators.take(6).forEach { watcher ->
            // A watcher's picture opens their profile too, like a seat's (review item 12).
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 3.dp).then(
                    if (!watcher.isBot && watcher.playerId.isNotBlank()) Modifier.clip(CircleShape).clickable(onClickLabel = "بروفايل ${watcher.name}") { ProfileNow.show(watcher.playerId, watcher.name, watcher.avatar) }
                    else Modifier,
                ),
            ) {
                if (watcher.seat in speaking) SpeakingHalo(32.dp)
                Box(Modifier.size(26.dp).clip(CircleShape).border(1.dp, Felt.Brass.copy(alpha = 0.6f), CircleShape)) {
                    Avatar(watcher.avatar.takeIf { it != "photo" }.orEmpty(), watcher.name, 26.dp)
                }
            }
        }
    }
}

/** Opens the table's chat; a gold count of lines not read yet. */
@Composable
private fun ChatButton(unread: Int, onClick: () -> Unit) {
    Box(contentAlignment = Alignment.TopEnd) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color(0xFF120B05).copy(alpha = 0.5f))
                .border(1.dp, Felt.Brass.copy(alpha = 0.7f), CircleShape)
                .clickable(onClick = onClick)
                .testTag("chat"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = "الكتابة", tint = Felt.Brass)
        }
        if (unread > 0) {
            Box(
                Modifier.size(18.dp).clip(CircleShape).background(Felt.Danger),
                contentAlignment = Alignment.Center,
            ) { Text("${unread.coerceAtMost(9)}", color = Felt.Parchment, style = MaterialTheme.typography.labelSmall) }
        }
    }
}

/** The table's chat: what has been said, and a line to say more. */
@Composable
private fun ChatDialog(chat: List<com.teera.app.ChatLine>, onSend: (String) -> Unit, onClose: () -> Unit) {
    var draft by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onClose) {
        Plaque {
            Text("السوالف", color = Felt.Brass, style = MaterialTheme.typography.titleLarge)
            PagedLazy(
                startAtEnd = true,
                modifier = Modifier.fillMaxWidth().height(260.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (chat.isEmpty()) {
                    item { Text("محد كتب شي بعد", color = Felt.Muted, style = MaterialTheme.typography.bodyMedium) }
                }
                items(chat.size) { index ->
                    val line = chat[index]
                    Column {
                        Text(line.name, color = if (line.seat >= 4) Felt.Muted else Felt.Brass, style = MaterialTheme.typography.labelSmall)
                        Text(line.text, color = Felt.Parchment, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(200) },
                    placeholder = { Text("اكتب شي…", color = Felt.Muted) },
                    singleLine = true,
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Felt.Brass,
                        unfocusedBorderColor = Felt.Brass.copy(alpha = 0.5f),
                        focusedTextColor = Felt.Parchment,
                        unfocusedTextColor = Felt.Parchment,
                        cursorColor = Felt.Brass,
                    ),
                    modifier = Modifier.weight(1f).testTag("chat-input"),
                )
                Spacer(Modifier.width(8.dp))
                BrassButton("دزّ", { onSend(draft); draft = "" }, enabled = draft.isNotBlank())
            }
        }
    }
}

/** The newest chat line, held over the table for a few seconds as it arrives. */
@Composable
private fun ChatToast(chat: List<com.teera.app.ChatLine>, modifier: Modifier) {
    val last = chat.lastOrNull() ?: return
    var shown by remember(last.id, last.text) { mutableStateOf(true) }
    LaunchedEffect(last.id, last.text) {
        delay(4_000)
        shown = false
    }
    if (!shown) return
    Row(
        modifier
            .padding(horizontal = 24.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xE6120B05))
            .border(1.dp, Felt.Brass.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text("${last.name}: ", color = Felt.Brass, style = MaterialTheme.typography.labelLarge)
        Text(last.text, color = Felt.Parchment, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
    }
}

/** The "خاوة" button: a red-edged plaque, so it is not pressed by mistake for a sound. */
@Composable
private fun StandInButton(name: String, onClick: () -> Unit) {
    Box(
        Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Felt.Brass)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag("stand-in"),
        contentAlignment = Alignment.Center,
    ) {
        Text("العب بدال $name", color = Felt.Ink, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
private fun AlertButton(onClick: () -> Unit) {
    // The one call in the row, so a plaque rather than another round button: gold rim, red
    // enamel, the word large. As tall as the round buttons, so the row lines up.
    val plaque = RoundedCornerShape(21.dp)
    Box(Modifier.height(42.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(64.dp, 40.dp)
                .shadow(4.dp, plaque)
                .clip(plaque)
                .background(Brush.verticalGradient(listOf(Color(0xFFFFF0C2), Color(0xFFEBC56E), Color(0xFFC99A45), Color(0xFFA67C2E))))
                .padding(2.5.dp)
                .clip(plaque)
                .background(Brush.verticalGradient(listOf(Color(0xFFD8473A), Color(0xFF9E241A), Color(0xFF6A130D))))
                .clickable(onClick = onClick)
                .testTag("raise-alert"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "خاوة", color = Felt.Parchment,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                maxLines = 1, softWrap = false,
            )
        }
    }
}

/**
 * The vote, over the top of the table: who raised it against whom, the clock running
 * down, each voter's answer as it comes in, and this player's two buttons if they have
 * not answered yet.
 */
@Composable
private fun AlertVotePanel(view: PlayerView, vote: com.teera.core.AlertVote, onVote: (Boolean) -> Unit, modifier: Modifier) {
    var now by remember { mutableStateOf(com.teera.app.nowMillis()) }
    LaunchedEffect(vote.deadlineEpochMs) {
        while (true) {
            now = com.teera.app.nowMillis()
            delay(500)
        }
    }
    val left = ((vote.deadlineEpochMs - now) / 1000).coerceIn(0, 99)
    val raiser = view.seatInfo(vote.raisedBy)?.name.orEmpty()
    val mine = view.yourSeat
    val waitingOnMe = mine in vote.voters && mine !in vote.yes && mine !in vote.no
    Column(
        modifier
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Felt.Rail)
            .border(1.5.dp, Felt.Danger, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("ناخذ خاوة!", color = Felt.Brass, style = MaterialTheme.typography.displaySmall, fontSize = 28.sp)
        Text(
            "$raiser يريد خاوة على ${view.teamName(vote.againstTeam)}",
            color = Felt.Parchment,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 6.dp)) {
            vote.voters.forEach { seat ->
                val answer = when (seat) {
                    in vote.yes -> "✓"
                    in vote.no -> "✗"
                    else -> "…"
                }
                val colour = when (seat) {
                    in vote.yes -> Felt.Playable
                    in vote.no -> Felt.Danger
                    else -> Felt.Muted
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(view.seatInfo(seat)?.name.orEmpty().take(6), color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
                    Text(answer, color = colour, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
        Text("يحتاج ${vote.needed} · باقي $left ثانية", color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
        if (waitingOnMe) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                Button(
                    onClick = { onVote(true) },
                    colors = ButtonDefaults.buttonColors(containerColor = Felt.Brass, contentColor = Felt.Ink),
                    modifier = Modifier.testTag("vote-yes"),
                ) { Text("أوافق") }
                OutlinedButton(onClick = { onVote(false) }, modifier = Modifier.testTag("vote-no")) {
                    Text("لا", color = Felt.Parchment)
                }
            }
        }
    }
}

/** Asking everyone at the table to play the match to another score. */
@Composable
private fun TargetVotePanel(view: PlayerView, vote: com.teera.core.TargetVote, onVote: (Boolean) -> Unit, modifier: Modifier) {
    var now by remember { mutableStateOf(com.teera.app.nowMillis()) }
    LaunchedEffect(vote.deadlineEpochMs) {
        while (true) {
            now = com.teera.app.nowMillis()
            delay(500)
        }
    }
    val left = ((vote.deadlineEpochMs - now) / 1000).coerceIn(0, 99)
    val mine = view.yourSeat
    val waitingOnMe = !view.spectating && mine in vote.voters && mine !in vote.yes && mine !in vote.no
    Column(
        modifier
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Felt.Rail)
            .border(1.5.dp, Felt.Brass, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("${view.rules.target} ← ${vote.target}", color = Felt.Brass, style = MaterialTheme.typography.displaySmall, fontSize = 28.sp)
        Text(
            "${view.seatName(vote.proposedBy)} يريد اللعبة لـ ${vote.target}",
            color = Felt.Parchment,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 6.dp)) {
            vote.voters.forEach { seat ->
                val (answer, colour) = when (seat) {
                    in vote.yes -> "✓" to Felt.Playable
                    in vote.no -> "✗" to Felt.Danger
                    else -> "…" to Felt.Muted
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(view.seatName(seat).take(6), color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
                    Text(answer, color = colour, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
        Text("لازم الكل يوافق · باقي $left ثانية", color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
        if (waitingOnMe) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                Button(
                    onClick = { onVote(true) },
                    colors = ButtonDefaults.buttonColors(containerColor = Felt.Brass, contentColor = Felt.Ink),
                    modifier = Modifier.testTag("target-yes"),
                ) { Text("أوافق") }
                OutlinedButton(onClick = { onVote(false) }, modifier = Modifier.testTag("target-no")) {
                    Text("لا", color = Felt.Parchment)
                }
            }
        }
    }
}

private enum class PeopleAction { KICK, LET_BACK, BLOCK, UNBLOCK, SWAP, MUTE, REPORT }

/** The other people here, players and watchers, by id and name; no bots. */
internal fun PlayerView.others(myId: String): List<Pair<String, String>> =
    (seats.filter { !it.isBot && it.playerId.isNotBlank() } + spectators)
        .filter { it.playerId != myId && it.playerId.isNotBlank() }
        .distinctBy { it.playerId }
        .map { it.playerId to it.name.ifBlank { "لاعب" } }

/**
 * Swapping a player and a watcher is two picks: the chair (a person or a bot), then the
 * watcher who takes it and its bones.
 */
@Composable
internal fun SwapPicker(
    seats: List<com.teera.core.Seat>,
    watchers: List<com.teera.core.Seat>,
    onSwap: (seated: String, watcher: String) -> Unit,
    onClose: () -> Unit,
) {
    var chair by remember { mutableStateOf<Pair<String, String>?>(null) }
    val picked = chair
    if (picked == null) {
        PeopleDialog(
            title = "منو يطلع يتفرج؟",
            note = "تختار اللاعب، وبعدين المتفرج اللي ياخذ كرسيه وبولاته.",
            people = seats.sortedBy { it.seat }.map { s ->
                (if (s.isBot) "bot-${s.seat}" else s.playerId) to (if (s.isBot) "بوت ${s.seat + 1}" else s.name.ifBlank { "لاعب" })
            }.filter { it.first.isNotBlank() },
            label = { "هذا" },
            onPick = { id, name -> chair = id to name },
            onClose = onClose,
        )
    } else {
        PeopleDialog(
            title = "منو يلعب بدال ${picked.second}؟",
            note = "${picked.second} يصير يتفرج من ورا كرسيه.",
            people = watchers.map { it.playerId to it.name.ifBlank { "متفرج" } },
            label = { "يلعب" },
            onPick = { id, _ -> onSwap(picked.first, id); onClose() },
            onClose = onClose,
        )
    }
}

/** Picks one of the people here for something done to them: sending out, or blocking. */
@Composable
private fun PeopleDialog(
    title: String,
    note: String,
    people: List<Pair<String, String>>,
    label: (String) -> String,
    onPick: (String, String) -> Unit,
    onClose: () -> Unit,
) {
    Dialog(onDismissRequest = onClose) {
        Plaque {
            Text(title, color = Felt.Brass, style = MaterialTheme.typography.headlineSmall)
            Text(note, color = Felt.Muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            people.forEach { (id, name) ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(name, color = Felt.Parchment, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { onPick(id, name) }, modifier = Modifier.testTag("person-$id")) {
                        Text(label(id), color = Felt.Parchment)
                    }
                }
            }
            OutlinedButton(onClick = onClose) { Text("رجوع", color = Felt.Parchment) }
        }
    }
}

/** Scores the table could move to: off the list, not the current one, above both scores. */
internal fun PlayerView.targetChoices(): List<Int> =
    if (rules.byGames) emptyList()
    else com.teera.core.TARGET_CHOICES.filter { it != rules.target && it > (scores.maxOrNull() ?: 0) && it in 151..301 }

/** Puts a popup just above whatever it is anchored to, centred across it. */
private object AboveAnchor : androidx.compose.ui.window.PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: androidx.compose.ui.unit.IntRect,
        windowSize: androidx.compose.ui.unit.IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: androidx.compose.ui.unit.IntSize,
    ) = androidx.compose.ui.unit.IntOffset(
        x = (anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2).coerceAtLeast(0),
        y = (anchorBounds.top - popupContentSize.height).coerceAtLeast(0),
    )
}

/** What a soundboard button says on it. */
private fun Emote.label(): String = when (this) {
    Emote.GULP -> "ابلع"
    Emote.NO_WAY -> "بالله ما طيغ!"
    Emote.SHEEL -> "شيل"
    Emote.SPLOOSH -> "سبلوش"
    Emote.WALLAH -> ""
    Emote.CHAT -> "يلا نسولف"
    Emote.DRUMROLL -> "طبل"
    Emote.SAD -> "حسرة"
    Emote.SLAP -> "خذ"
    Emote.GHASHANA -> "غشعنا على وجه الخير"
    Emote.KHATLA -> "خاتلة"
    Emote.MALYAN -> "مليان مليان"
    Emote.BAS_QALEEL -> "بس قليييل"
    Emote.MUKHRIJ -> "مخرج جيبلي النعال"
    Emote.LAW_ATEEQ -> "لو اطيق اقوم دقوم"
    Emote.AFYA -> "عفية"
    Emote.MAQAMAT -> "وحّد المقامات"
    Emote.FEEMA_BAAD -> "فيما بعد"
    Emote.YA_SALAM -> "يا سلام!"
    Emote.SAKKIRHA -> "سكّرها"
    Emote.KHALLI_NSHOOF -> "خلّي نشوف"
    Emote.MINU_LIABHA -> "هاي منو لعبها؟"
    Emote.WALAK_SHNU -> "ولك شنو هذا!"
    Emote.ALA_KEIFAK -> "على كيفك"
    Emote.YALLA_KHALLISNI -> "يلا خلّصني"
    Emote.DAGGEIT -> "دگّيت"
    else -> ""
}

// -- the sums -----------------------------------------------------------------

/** A card in the cabinet's materials: walnut, with gold along its edge. */
@Composable
internal fun Plaque(content: @Composable () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .border(1.5.dp, Felt.Brass, RoundedCornerShape(16.dp)),
    ) {
        WalnutSurface(Modifier.matchParentSize())
        Column(
            Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { content() }
    }
}

@Composable
private fun GameSummary(
    view: PlayerView,
    steps: List<GameEvent>,
    onNextGame: () -> Unit,
    onLeave: () -> Unit,
    onBackToLobby: (() -> Unit)? = null,
) {
    val result = view.lastGame
    // «لقطة الضربة»'s picture is drawn with the app's own fonts.
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    var reviewing by remember { mutableStateOf(false) }
    if (reviewing) StepsDialog(view, steps, onClose = { reviewing = false })
    val matchOver = view.phase == Phase.MATCH_OVER
    val weLost = view.losingTeam == view.yourTeam
    // Closing a whole match's result plays its cups first (item 29), then goes on; the result
    // steps aside while they are up, as a dialog would cover them.
    if (CelebrationNow.showing != null) return
    val closing: (() -> Unit) -> () -> Unit = { go -> if (matchOver && !view.spectating) ({ CelebrationNow.matchClosed(go) }) else go }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Plaque {
            Text(
                when {
                    matchOver && weLost -> "خسرتوا المباراة"
                    matchOver -> "فزتوا بالمباراة"
                    result?.end == GameEnd.BLOCKED -> "قفلت"
                    result?.end == GameEnd.TEERA -> "طيرة"
                    result?.winnerSeat == view.yourSeat -> "خلّصت — اكس"
                    else -> "خلص الگيم"
                },
                color = Felt.Brass,
                style = MaterialTheme.typography.displaySmall,
            )
            if (result != null) {
                val winner = result.winnerSeat?.let { view.seatInfo(it)?.name } ?: "لا أحد"
                Text(
                    when (result.end) {
                        GameEnd.BLOCKED -> "ما تسجّلت نقاط، والفتحة لـ ${view.seatInfo(result.nextOpener)?.name.orEmpty()}"
                        GameEnd.TEERA -> "$winner طيّر بـ ${result.handPips.getOrElse(result.winnerSeat ?: 0) { 0 }}"
                        GameEnd.X -> "$winner خلّص وأخذ اكس"
                    },
                    color = Felt.Parchment,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                HorizontalDivider(color = Felt.Brass.copy(alpha = 0.4f))
            }
            // The sums as a little table: one column per team, named for its players.
            val teams = listOf(view.yourTeam, 1 - view.yourTeam)
            SumRow("", teams.map { Cell.Name(view.teamName(it)) })
            if (result != null) {
                SumRow(
                    "هذا الگيم",
                    teams.map { team ->
                        val tookX = result.end == GameEnd.X && result.winnerSeat?.let(::teamOf) == team
                        if (tookX) Cell.X else Cell.Points(result.scored.getOrElse(team) { 0 }, signed = true)
                    },
                )
            }
            SumRow("المجموع", teams.map { Cell.Points(view.scores.getOrElse(it) { 0 }, signed = false) })
            Text(
                if (view.rules.byGames) {
                    val left = view.rules.games - view.gamesPlayed
                    if (left > 0) "باقي $left من ${view.rules.games} گيمات، وبالآخر الأكثر نقاط يخسر"
                    else "خلصت ${view.rules.games} گيمات، والأكثر نقاط يخسر"
                } else {
                    "اللي يوصل ${view.rules.target} يخسر"
                },
                color = Felt.Muted,
                style = MaterialTheme.typography.labelSmall,
            )
            Spacer(Modifier.height(4.dp))
            if (steps.isNotEmpty()) {
                OutlinedButton(
                    onClick = { reviewing = true },
                    border = BorderStroke(1.dp, Felt.Brass.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Felt.Brass),
                    modifier = Modifier.fillMaxWidth().testTag("reviewSteps"),
                ) { Text("شوف خطوات الگيم", style = MaterialTheme.typography.labelLarge) }
            }
            val again = onBackToLobby.takeIf { matchOver }
            Button(
                onClick = closing(again ?: if (matchOver) onLeave else onNextGame),
                colors = ButtonDefaults.buttonColors(containerColor = Felt.Brass, contentColor = Felt.Ink),
                modifier = Modifier.fillMaxWidth().testTag("summary-go"),
            ) {
                Text(
                    when {
                        again != null -> "ارجع للغرفة"
                        matchOver -> "رجوع للقائمة"
                        else -> "الگيم الجاي"
                    },
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            if (again != null) {
                Text(
                    "اطلع من الغرفة",
                    color = Felt.Muted,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = closing(onLeave)).padding(8.dp),
                )
            }
            // «لقطة الضربة» (point 22): a game our side ended, sent to the group with the game's link.
            if (result != null && !view.spectating && HouseAdsNow.features.finishShot &&
                result.end != GameEnd.BLOCKED && result.winnerSeat?.let(::teamOf) == view.yourTeam
            ) {
                Text(
                    "📸 شارك لقطة الضربة",
                    color = Felt.GoldLit,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                        val winner = result.winnerSeat?.let { view.seatInfo(it)?.name }.orEmpty().ifBlank { "فريقنا" }
                        val pips = result.handPips.getOrElse(result.winnerSeat ?: 0) { 0 }
                        val how = if (result.end == GameEnd.TEERA) "طيّر بـ $pips 🕊️" else "خلّص وأخذ اكس ❌"
                        val score = "إحنا ${view.scores.getOrElse(view.yourTeam) { 0 }} · هم ${view.scores.getOrElse(1 - view.yourTeam) { 0 }}"
                        val words = "🁫 لقطة الضربة بطيرة!\n$winner $how\n$score\n" +
                            "تعال العب ويا جماعتك: ${ProfileNow.link}" + SocialNow.channelLine()
                        // The finished table as a picture, the same words under it; the words alone if it cannot be drawn.
                        // The picture's line has no emoji: not every computer's fonts draw them.
                        val shot = finishShotPicture(
                            view.board,
                            quarterTurns = view.yourSeat,
                            winnerLine = "$winner " + if (result.end == GameEnd.TEERA) "طيّر بـ $pips" else "خلّص وأخذ اكس",
                            scoreLine = score,
                            measurer = measurer,
                        )
                        if (shot != null) ProfileNow.sharePicture(shot, words) else ProfileNow.share(words)
                        HouseAdsNow.tap("finish", "share")
                    }.padding(8.dp).testTag("finish-shot"),
                )
            }
            // «ضاعف ربحك»: a won match with people, the player's own choice of a video.
            if (matchOver && !weLost && !view.spectating && view.seats.count { !it.isBot } >= 2) DoubleWinCard()
            // The match's end: the game's own card from the admin page, under the result (never mid-match).
            if (matchOver && !view.spectating) AfterMatchAdCard()
        }
    }
}

/**
 * The score sheet, opened by tapping the scores: every game of the match so far, how it
 * ended, what each team took, and where that left them.
 */
@Composable
private fun ScoreSheet(view: PlayerView, onClose: () -> Unit) {
    val teams = listOf(view.yourTeam, 1 - view.yourTeam)
    Dialog(onDismissRequest = onClose) {
        Plaque {
            Text("حساب المباراة", color = Felt.Brass, style = MaterialTheme.typography.headlineSmall)
            SumRow("", teams.map { Cell.Name(view.teamName(it)) })
            HorizontalDivider(color = Felt.Brass.copy(alpha = 0.4f))
            if (view.history.isEmpty()) {
                Text("بعد ما خلص ولا گيم", color = Felt.Muted, style = MaterialTheme.typography.bodyMedium)
            }
            PagedLazy(
                Modifier.fillMaxWidth().heightIn(max = 380.dp).testTag("score-sheet"),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(view.history.size) { i ->
                    val game = view.history[i]
                    val who = game.winnerSeat?.let { view.seatInfo(it)?.name?.trim() }.orEmpty()
                    val how = when (game.end) {
                        GameEnd.X -> "اكس $who"
                        GameEnd.TEERA -> "طيرة $who"
                        GameEnd.BLOCKED -> "قفلت"
                    }
                    SumRow(
                        "${i + 1}. $how",
                        teams.map { team ->
                            val tookX = game.end == GameEnd.X && game.winnerSeat?.let(::teamOf) == team
                            if (tookX) Cell.X else Cell.Points(game.scored.getOrElse(team) { 0 }, signed = true)
                        },
                    )
                }
            }
            HorizontalDivider(color = Felt.Brass.copy(alpha = 0.4f))
            SumRow("المجموع", teams.map { Cell.Points(view.scores.getOrElse(it) { 0 }, signed = false) })
            if (view.alerts.any { it > 0 }) {
                Text(
                    "خاوات: ${view.alerts.getOrElse(view.yourTeam) { 0 }} علينا · ${view.alerts.getOrElse(1 - view.yourTeam) { 0 }} عليهم",
                    color = Felt.Danger,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            Text(
                if (view.rules.byGames) "${view.rules.games} گيمات، والأكثر نقاط يخسر" else "اللي يوصل ${view.rules.target} يخسر",
                color = Felt.Muted,
                style = MaterialTheme.typography.labelSmall,
            )
            GoldButton("تمام", onClose)
        }
    }
}

/** One cell of the sums: a team's name, its points, or the X it took. */
private sealed interface Cell {
    data class Name(val text: String) : Cell
    data class Points(val value: Int, val signed: Boolean) : Cell
    data object X : Cell
}

@Composable
private fun SumRow(label: String, cells: List<Cell>) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Felt.Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.9f))
        cells.forEach { cell ->
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                when (cell) {
                    is Cell.Name -> Text(
                        cell.text,
                        color = Felt.Brass,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                    // Isolated left-to-right, or the bidi algorithm puts the sign after the digits: "25-".
                    is Cell.Points -> Text(
                        "\u2066" + when {
                            cell.signed && cell.value > 0 -> "+${cell.value}"
                            cell.value < 0 -> "−${-cell.value}"
                            else -> "${cell.value}"
                        } + "\u2069",
                        color = Felt.Parchment,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    // The X is a mark, not a number: it gets its own gold seal.
                    Cell.X -> Box(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Brush.verticalGradient(listOf(Felt.GoldLit, Felt.Brass, Felt.GoldDeep)))
                            .border(1.dp, Felt.GoldLit, RoundedCornerShape(8.dp))
                            .padding(horizontal = 14.dp, vertical = 1.dp),
                    ) {
                        Text("X", color = Felt.Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

/**
 * A team as its players: "علي/عمر". In seat order, so every phone at the table calls a
 * team by the same name.
 */
internal fun PlayerView.teamName(team: Int): String =
    seats.filter { teamOf(it.seat) == team }
        .sortedBy { it.seat }
        .joinToString("/") { seat ->
            when {
                seat.isBot -> "بوت ${seat.seat + 1}"
                seat.name.isBlank() -> "لاعب"
                else -> seat.name.trim().split(" ").first()
            }
        }

/** A person (not a bot) whose connection has dropped; the referee is holding their seat. */
internal fun PlayerView.isDropped(seat: Int): Boolean =
    seatInfo(seat)?.let { !it.isBot && it.playerId.isNotEmpty() && !it.connected && it.standIn == null } == true

/** Chairs a watcher could play: a dropped player's or a bot's, with nobody standing in yet. */
internal fun PlayerView.openChairs(): List<Int> = (0 until 4).filter { seat ->
    val info = seatInfo(seat)
    info != null && info.standIn == null && (info.isBot || isDropped(seat))
}

/** A chair's name as the table says it. */
internal fun PlayerView.seatName(seat: Int): String {
    val info = seatInfo(seat)
    return when {
        // Somebody playing the chair for a bot or a dropped player: it is them the table sees.
        info?.standIn?.isNotBlank() == true -> info.standIn!!.trim()
        info == null || info.name.isBlank() -> "لاعب"
        info.isBot -> "البوت"
        else -> info.name.trim()
    }
}

/** How a teera of [spots] is said: بواحد، باثنين، بثلاثة. */
internal fun teeraWord(spots: Int): String = when (spots) {
    1 -> "بواحد"
    2 -> "باثنين"
    else -> "بثلاثة"
}

/**
 * «دورك!»: a banner that drops in when the turn comes to this player and lifts away after a
 * moment, so a turn is never missed while looking away. Not for watchers.
 */
@Composable
private fun TurnBanner(view: PlayerView, modifier: Modifier = Modifier) {
    val mine = view.isYourMove && !view.spectating
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(mine, view.gameNumber, view.board.size) {
        if (mine) {
            shown = true
            delay(1_300)
        }
        shown = false
    }
    androidx.compose.animation.AnimatedVisibility(
        visible = shown,
        enter = androidx.compose.animation.slideInVertically { -it } + androidx.compose.animation.fadeIn() +
            androidx.compose.animation.scaleIn(initialScale = 0.8f),
        exit = androidx.compose.animation.slideOutVertically { -it } + androidx.compose.animation.fadeOut(),
        modifier = modifier,
    ) {
        Box(
            Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Felt.GoldLit, Felt.Brass)))
                .border(1.5.dp, Felt.Ink.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                .padding(horizontal = 26.dp, vertical = 8.dp),
        ) {
            Text("دورك!", color = Felt.Ink, style = MaterialTheme.typography.titleLarge)
        }
    }
}

/** The line under the table that says whose turn it is and what to do now. */
internal fun tableStatus(view: PlayerView, selected: Domino?, standingIn: Boolean): String {
    return when {
            standingIn && !view.isYourMove -> "تلعب بدال " + view.seatInfo(view.yourSeat).let { chair ->
                // A bot's chair is the bot's, said in Arabic, never its English "Bot 2".
                if (chair == null || chair.isBot || chair.name.startsWith("Bot ")) "البوت" else chair.name.trim()
            }
                        view.spectating -> "تتفرّج من ورا ${view.seatName(view.yourSeat)}" + when {
                            view.isDropped(view.yourSeat) -> " — انقطع"
                            view.actingSeat == view.yourSeat -> " — دوره"
                            view.hand.isEmpty() -> " — بولاته مخفية"
                            else -> ""
                        }
                        view.phase == Phase.GAME_OVER || view.phase == Phase.MATCH_OVER -> " "
                        view.isYourMove && view.board.isEmpty -> "افتح بچفت"
                        // A bone picked that fits two ends, playing for somebody stuck too.
                        view.isYourMove && selected != null -> "دوس على الجهة اللي تريدها"
                        view.isYourMove && view.phase == Phase.RESCUE -> "قرارك"
                        view.isYourMove && view.phase == Phase.TEERA_OFFER -> "قرارك"
                        view.isYourMove && selected != null -> "دوس على الجهة اللي تريدها"
                        view.isYourMove -> "دورك"
                        view.actingSeat?.let(view::isDropped) == true ->
                            "${view.actingSeat?.let { view.seatInfo(it)?.name }.orEmpty()} انقطع… ننتظره شوي"
                        else -> "دور ${view.actingSeat?.let { view.seatInfo(it)?.name?.substringBefore(' ') }.orEmpty()}"
                    }
}

