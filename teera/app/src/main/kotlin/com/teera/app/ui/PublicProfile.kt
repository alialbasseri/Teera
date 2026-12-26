package com.teera.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.Felt
import com.teera.core.Badges
import com.teera.core.FrameDef
import com.teera.core.Frames
import com.teera.core.LEAGUE_TIERS
import com.teera.core.PublicProfile
import com.teera.core.Store
import com.teera.core.Training
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The public profile (point 5) and the frames (point 10), for every screen at once like
 * [HouseAdsNow]: any picture of a player can open their profile, and the view model answers.
 */
object ProfileNow {
    /** Whose profile is open: their id, and the name and picture known before the server answers. */
    var open by mutableStateOf<Opened?>(null)
    var profile by mutableStateOf<PublicProfile?>(null)
    /** A short line after a like, a gift or a frame ("وصلت الهدية"). */
    var note by mutableStateOf("")
    var giftChoices by mutableStateOf(listOf(50, 100, 250, 500))
    var photos by mutableStateOf<Map<String, ImageBitmap>>(emptyMap())
    var myId by mutableStateOf("")
    var dinars by mutableStateOf<Int?>(null)
    /** The frame this player wears, for their own picture on the home page. */
    var myFrame by mutableStateOf("")

    var ask: (String) -> Unit = {}
    var like: (String) -> Unit = {}
    var gift: (String, Int) -> Unit = { _, _ -> }
    var wear: (String) -> Unit = {}
    var buy: (String) -> Unit = {}
    /** Pins up to three badges, titles or cups to the top of one's own profile. */
    var pin: (List<String>) -> Unit = {}
    /** «ضيفه صديق»: id, name, picture. */
    var befriend: (String, String, String) -> Unit = { _, _, _ -> }
    /** «اعزمه»: to this table, or to a new one made for them. */
    var invite: (String, String, String) -> Unit = { _, _, _ -> }
    /** This player sits at an internet table not yet dealt, so a friend can be asked to it. */
    var atTable: () -> Boolean = { false }
    /** The ids of this player's friends. */
    var friendIds by mutableStateOf<Set<String>>(emptySet())
    /** The platform's share sheet (or the clipboard on a computer), set by each app's main. */
    var share: (String) -> Unit = {}
    /**
     * A picture to share with its words (the profile's card, «لقطة الضربة»), set by each app's
     * main; until then, and wherever the picture cannot go, the words alone are shared.
     */
    var sharePicture: (ImageBitmap, String) -> Unit = { _, words -> share(words) }
    /** The game's download link, for the share card. */
    var link: String = "https://teera.techvisi0n.com/download"

    data class Opened(val playerId: String, val name: String, val avatar: String)

    /**
     * Why the profile did not come (review item 12: on Android a tap «loaded and showed nothing»):
     * "offline" when there is no link to the server, "late" when it did not answer in time.
     */
    var failed by mutableStateOf("")
    /** Bumped by «جرّب مرة ثانية», so the wait starts over. */
    var attempt by mutableStateOf(0)

    /** Asks again for the profile that is open. */
    fun retry() {
        val opened = open ?: return
        failed = ""
        attempt++
        ask(if (opened.playerId == myId) "" else opened.playerId)
    }

    /** Opens [playerId]'s profile; empty for one's own. Bots have none. */
    fun show(playerId: String, name: String = "", avatar: String = "") {
        if (!HouseAdsNow.features.likes && !HouseAdsNow.features.gifts && !HouseAdsNow.features.frames) return
        val id = playerId.ifBlank { myId }
        if (id.isBlank() || id.startsWith("bot")) return
        open = Opened(id, name, avatar)
        profile = null
        note = ""
        failed = ""
        attempt++
        ask(if (id == myId) "" else id)
        HouseAdsNow.tap("profile", "seen")
    }

    fun close() {
        open = null
        profile = null
        note = ""
        failed = ""
    }

    /** The card's slide, for the pictures of the whole card (ProfileRender). */
    var scroller: androidx.compose.foundation.ScrollState? = null

    /** How long the profile may take before the layer says it did not come. */
    const val WAIT_MS = 9_000L
}

private fun Long.colour() = Color(this.toInt())

/**
 * The frame round a picture of [size]: rings in the frame's colours, its ornament, and for the
 * moving ones a slow turn of light. Nothing is drawn for no frame.
 */
@Composable
fun FrameRing(frame: String, size: Dp, modifier: Modifier = Modifier) {
    val def = Frames.byId(frame) ?: return
    val look = def.look
    val turn = if (look.animated && !com.teera.app.reducedMotion()) {
        val t = rememberInfiniteTransition(label = "frame")
        t.animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart), label = "turn").value
    } else 0f
    Canvas(modifier.size(size).semantics { contentDescription = "إطار ${def.name}" }) { drawFrame(def, turn) }
}

/** Drawn here and on the share card's picture. */
internal fun DrawScope.drawFrame(def: FrameDef, turn: Float) {
    val look = def.look
    val colours = look.ring.map { it.colour() }.ifEmpty { listOf(Felt.Brass) }
    val r = size.minDimension / 2f
    val width = r * 0.13f
    val brush = Brush.sweepGradient((colours + colours.first()), center)
    rotate(turn, center) {
        drawCircle(brush, radius = r - width / 2f, center = center, style = Stroke(width))
    }
    drawCircle(Color.Black.copy(alpha = 0.35f), radius = r - width, center = center, style = Stroke(r * 0.02f))
    val gem = if (look.gem != 0L) look.gem.colour() else colours.first()
    fun at(angle: Float, distance: Float) = Offset(center.x + cos(angle) * distance, center.y + sin(angle) * distance)
    when (look.ornament) {
        "beads" -> repeat(16) { i ->
            val a = (i / 16f) * 2f * PI.toFloat()
            drawCircle(if (i % 2 == 0) gem else colours.last(), radius = width * 0.32f, center = at(a, r - width / 2f))
        }
        "gems" -> repeat(6) { i ->
            val a = (i / 6f) * 2f * PI.toFloat() - PI.toFloat() / 2f
            val c = at(a, r - width / 2f)
            val d = width * 0.55f
            drawPath(Path().apply { moveTo(c.x, c.y - d); lineTo(c.x + d * 0.75f, c.y); lineTo(c.x, c.y + d); lineTo(c.x - d * 0.75f, c.y); close() }, gem)
            drawCircle(Color.White.copy(alpha = 0.7f), radius = d * 0.18f, center = Offset(c.x - d * 0.2f, c.y - d * 0.3f))
        }
        "laurel" -> for (side in listOf(-1f, 1f)) repeat(6) { i ->
            val a = PI.toFloat() / 2f + side * (0.35f + i * 0.33f)
            val c = at(a, r - width / 2f)
            drawOval(gem.takeIf { look.gem != 0L } ?: colours.first(), topLeft = Offset(c.x - width * 0.45f, c.y - width * 0.25f), size = androidx.compose.ui.geometry.Size(width * 0.9f, width * 0.5f))
        }
        "crown" -> {
            val top = Offset(center.x, center.y - r)
            val w = r * 0.62f
            val h = r * 0.34f
            drawPath(
                Path().apply {
                    moveTo(top.x - w / 2f, top.y + h * 0.75f)
                    lineTo(top.x - w / 2f, top.y)
                    lineTo(top.x - w / 4f, top.y + h * 0.45f)
                    lineTo(top.x, top.y - h * 0.2f)
                    lineTo(top.x + w / 4f, top.y + h * 0.45f)
                    lineTo(top.x + w / 2f, top.y)
                    lineTo(top.x + w / 2f, top.y + h * 0.75f)
                    close()
                },
                Brush.verticalGradient(listOf(Color(0xFFFFF0B8), Color(0xFFE8C06A), Color(0xFFA67C2E)), top.y - h * 0.2f, top.y + h),
            )
            drawCircle(gem, radius = h * 0.14f, center = Offset(top.x, top.y + h * 0.42f))
        }
        "flames" -> repeat(12) { i ->
            val a = (i / 12f) * 2f * PI.toFloat() + turn / 57.3f * 0.25f
            val base = at(a, r - width)
            val tip = at(a, r + width * 0.1f)
            drawLine(Brush.linearGradient(listOf(colours.last(), colours.first()), base, tip), base, tip, strokeWidth = width * 0.6f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        }
        "snow" -> repeat(8) { i ->
            val a = (i / 8f) * 2f * PI.toFloat()
            val c = at(a, r - width / 2f)
            repeat(3) { k ->
                val s = k * PI.toFloat() / 3f
                drawLine(Color.White, Offset(c.x - cos(s) * width * 0.4f, c.y - sin(s) * width * 0.4f), Offset(c.x + cos(s) * width * 0.4f, c.y + sin(s) * width * 0.4f), strokeWidth = width * 0.12f)
            }
        }
        "stars", "rays" -> repeat(if (look.ornament == "rays") 16 else 8) { i ->
            val a = (i / (if (look.ornament == "rays") 16f else 8f)) * 2f * PI.toFloat() + turn / 57.3f
            val c = at(a, r - width / 2f)
            val d = width * (if (look.ornament == "rays") 0.25f else 0.42f)
            drawPath(
                Path().apply {
                    repeat(8) { k ->
                        val ang = k * PI.toFloat() / 4f
                        val dist = if (k % 2 == 0) d else d * 0.38f
                        val p = Offset(c.x + cos(ang) * dist, c.y + sin(ang) * dist)
                        if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                    }
                    close()
                },
                gem,
            )
        }
        "lantern" -> {
            val c = Offset(center.x, center.y + r - width / 2f)
            drawRoundRect(gem, topLeft = Offset(c.x - width * 0.5f, c.y - width * 0.7f), size = androidx.compose.ui.geometry.Size(width, width * 1.4f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(width * 0.3f))
            drawCircle(Color(0xFFFFF4C2), radius = width * 0.25f, center = c)
            val moon = at(-PI.toFloat() / 2f, r - width / 2f)
            drawCircle(gem, radius = width * 0.45f, center = moon)
            drawCircle(colours.last(), radius = width * 0.38f, center = Offset(moon.x + width * 0.18f, moon.y - width * 0.05f))
        }
        "waves" -> repeat(3) { k ->
            rotate(turn * (1f + k * 0.4f), center) {
                drawArc(colours[k % colours.size].copy(alpha = 0.85f), startAngle = k * 120f, sweepAngle = 80f, useCenter = false, topLeft = Offset(width * 0.1f, width * 0.1f), size = androidx.compose.ui.geometry.Size(size.width - width * 0.2f, size.height - width * 0.2f), style = Stroke(width * 0.35f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }
        }
        "wings" -> for (side in listOf(-1f, 1f)) repeat(4) { i ->
            val a = PI.toFloat() / 2f + side * (PI.toFloat() * 0.55f + i * 0.16f)
            val base = at(a, r - width)
            val tip = at(a, r + width * (0.6f - i * 0.1f))
            drawLine(Brush.linearGradient(listOf(colours.last(), gem), base, tip), base, tip, strokeWidth = width * 0.55f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        }
        else -> Unit
    }
}

/** A picture with its frame, the picture a little inside the ring. */
@Composable
fun FramedPicture(frame: String, size: Dp, picture: @Composable (Dp) -> Unit) {
    val framed = Frames.byId(frame) != null && HouseAdsNow.features.frames
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        val inner = if (framed) size * 0.8f else size
        Box(Modifier.size(inner).clip(CircleShape), contentAlignment = Alignment.Center) { picture(inner) }
        if (framed) FrameRing(frame, size)
    }
}

/** The profile over whatever screen is showing, while one is open. */
@Composable
fun ProfileLayer(modifier: Modifier = Modifier) {
    val opened = ProfileNow.open ?: return
    val profile = ProfileNow.profile?.takeIf { it.playerId == opened.playerId }
    // The share card's picture is drawn with the app's own fonts.
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val scroll = rememberScrollState()
    ProfileNow.scroller = scroll
    com.teera.app.BackPress(true) { ProfileNow.close() }
    Box(
        modifier
            .fillMaxSize()
            .background(Color(0xD9000000))
            // A tap on the dark closes it; a screen reader gets the same as an action, and the
            // card's lines stay apart rather than merged into this layer.
            .pointerInput(Unit) { detectTapGestures { ProfileNow.close() } }
            .semantics { onClick(label = "سد البروفايل") { ProfileNow.close(); true } }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
            .testTag("profile-layer"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF3A2616), Color(0xFF1E1309))))
                .border(1.5.dp, Felt.Brass.copy(alpha = 0.7f), RoundedCornerShape(26.dp))
                .testTag("profile-card")
                // A tap on the card stays on it (the dark around it closes); without clickable's
                // merging, so each line of it reads on its own to a screen reader.
                .pointerInput(Unit) { detectTapGestures {} }
                // More numbers than a small phone holds: the card slides.
                .verticalScroll(scroll)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val name = profile?.name?.ifBlank { null } ?: opened.name.ifBlank { "لاعب" }
            val avatar = profile?.avatar?.ifBlank { null } ?: opened.avatar
            FramedPicture(profile?.frame.orEmpty(), 104.dp) { s -> Avatar(avatar, name, s, ProfileNow.photos[opened.playerId]) }
            Text(name, color = Felt.Parchment, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (profile == null) {
                // Never a wait without an end: after a while it says why, with a way to ask again.
                LaunchedEffect(opened.playerId, ProfileNow.attempt) {
                    if (ProfileNow.failed.isEmpty()) {
                        kotlinx.coroutines.delay(ProfileNow.WAIT_MS)
                        if (ProfileNow.profile?.playerId != opened.playerId && ProfileNow.failed.isEmpty()) ProfileNow.failed = "late"
                    }
                }
                if (ProfileNow.failed.isEmpty()) {
                    Text("لحظة…", color = Felt.Muted, style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text("ما وصل البروفايل", color = Felt.GoldLit, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        if (ProfileNow.failed == "offline") "البروفايل يحتاج إنترنت. اتصل وجرّب مرة ثانية"
                        else "السيرفر ما رد هسه. جرّب مرة ثانية بعد شوية",
                        color = Felt.Muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                    )
                    Pill("جرّب مرة ثانية", enabled = true, tag = "profile-retry", modifier = Modifier.fillMaxWidth()) { ProfileNow.retry() }
                }
                return@Column
            }
            val record = profile.record
            Text(
                listOfNotNull(
                    "رمزه ${profile.code}".takeIf { profile.code.isNotBlank() },
                    Frames.byId(profile.frame)?.name,
                ).joinToString(" · "),
                color = Felt.Muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
            )
            // A pinned title shows once, in gold among the pins.
            record?.titles?.filter { "t:$it" !in profile.pins }?.takeIf { it.isNotEmpty() }?.let { titles ->
                Text(titles.joinToString(" · ") { "👑 $it" }, color = Felt.GoldLit, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            }
            // What they pinned to show first.
            PinnedRow(profile)
            // Where they stand: the ranking, the week's league, and since when they play.
            StandingLine(profile)
            profile.partner?.let { p ->
                Text(
                    "🤝 أكثر شريك: ${p.name} · ${p.matches} مباراة، ${p.wins} فوز",
                    color = Felt.Parchment, fontSize = 12.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp))
                        .then(if (p.playerId.isNotBlank() && p.playerId != profile.playerId) Modifier.clickable { ProfileNow.show(p.playerId, p.name) } else Modifier)
                        .padding(horizontal = 6.dp, vertical = 2.dp).testTag("profile-partner"),
                )
            }
            // Every number of their record, as on one's own record card, and the win rate.
            Panel {
                val matches = record?.matches ?: 0
                val wins = record?.wins ?: 0
                Row(Modifier.fillMaxWidth()) {
                    Figure("$matches", "مباراة", Modifier.weight(1f))
                    Figure("$wins", "فوز", Modifier.weight(1f), Felt.Playable)
                    Figure("${record?.losses ?: 0}", "خسارة", Modifier.weight(1f), Felt.Danger)
                    Figure(if (matches > 0) "${(wins * 100 + matches / 2) / matches}%" else "—", "نسبة الفوز", Modifier.weight(1f), Felt.GoldLit)
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth()) {
                    Figure("${record?.games ?: 0}", "گيم", Modifier.weight(1f))
                    Figure("${record?.finishes ?: 0}", "خلّص", Modifier.weight(1f))
                    Figure("${record?.teeras ?: 0}", "طيرة", Modifier.weight(1f))
                    Figure("${profile.likes}", "لايك", Modifier.weight(1f))
                }
                RecentForm(record?.recent.orEmpty().mapNotNull { it.won }.take(5))
            }
            profile.vsYou?.let { VsYou(it) }
            BadgeGallery(record?.badges.orEmpty(), profile.mine)
            DayCups(profile)
            if (HouseAdsNow.features.trainingCups) TrainingShelf(profile)
            if (profile.gifts > 0 && HouseAdsNow.features.gifts) {
                Text("🎁 وصلته ${profile.gifts} دينار هدايا من اللاعبين", color = Felt.Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
            }
            if (ProfileNow.note.isNotBlank()) Text(ProfileNow.note, color = Felt.Playable, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            if (profile.mine) {
                PinEditor(profile)
                if (HouseAdsNow.features.frames) FramePicker(profile)
                // Where everybody else's profile is: Ali could not find it (review item 12).
                Text(
                    "تريد تشوف بروفايل غيرك؟ دوس على صورته بالطاولة، أو على اسمه بالترتيب أو بأصدقائك",
                    color = Felt.Muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.testTag("profile-where"),
                )
            } else {
                var gifting by remember(profile.playerId) { mutableStateOf(false) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (HouseAdsNow.features.likes) {
                        Pill(
                            if (profile.likedToday) "❤️ عجبك اليوم" else "🤍 لايك",
                            enabled = !profile.likedToday, tag = "profile-like", modifier = Modifier.weight(1f),
                        ) { ProfileNow.like(profile.playerId) }
                    }
                    if (HouseAdsNow.features.gifts) {
                        Pill("🎁 هدية", enabled = true, tag = "profile-gift", modifier = Modifier.weight(1f)) { gifting = !gifting }
                    }
                }
                // A friend, and a game together, straight from their profile.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val friend = profile.playerId in ProfileNow.friendIds
                    Pill(if (friend) "✓ صديقك" else "➕ ضيفه صديق", enabled = !friend, tag = "profile-befriend", modifier = Modifier.weight(1f)) {
                        ProfileNow.befriend(profile.playerId, profile.name, profile.avatar)
                    }
                    Pill(if (ProfileNow.atTable()) "🎲 اعزمه لطاولتك" else "🎲 اعزمه لطاولة", enabled = true, tag = "profile-invite", modifier = Modifier.weight(1f)) {
                        ProfileNow.invite(profile.playerId, profile.name, profile.avatar)
                    }
                }
                if (gifting) {
                    Text("كم دينار تدزله؟" + (ProfileNow.dinars?.let { " (عندك $it)" } ?: ""), color = Felt.Muted, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ProfileNow.giftChoices.forEach { amount ->
                            Pill("$amount", enabled = (ProfileNow.dinars ?: Int.MAX_VALUE) >= amount, tag = "gift-$amount") {
                                gifting = false
                                ProfileNow.gift(profile.playerId, amount)
                            }
                        }
                    }
                }
            }
            if (HouseAdsNow.features.shareCard) {
                Pill(if (profile.mine) "📤 شارك بروفايلك بصورة" else "📤 شارك بروفايله بصورة", enabled = true, tag = "profile-share", modifier = Modifier.fillMaxWidth()) {
                    // The card as a picture, with the same words under it; the words alone if it cannot be drawn.
                    val words = shareCard(profile)
                    val card = profilePicture(profile, ProfileNow.photos[profile.playerId], measurer)
                    if (card != null) ProfileNow.sharePicture(card, words) else ProfileNow.share(words)
                    HouseAdsNow.tap("profile", "share")
                }
            }
        }
    }
}

/** The words of the share card: the name, what they did, the code to add them, and the game's link. */
fun shareCard(profile: PublicProfile): String {
    val record = profile.record
    val lines = buildList {
        add("🁫 ${profile.name} بطيرة")
        record?.let { add("${it.wins} فوز من ${it.matches} مباراة" + (if (it.matches > 0) " (${(it.wins * 100 + it.matches / 2) / it.matches}%)" else "") + " · ${it.teeras} طيرة") }
        record?.titles?.takeIf { it.isNotEmpty() }?.let { add(it.joinToString(" · ") { t -> "👑 $t" }) }
        val cups = profile.training.cups
        if (cups.isNotEmpty()) add("كؤوس التدريب: " + cups.entries.joinToString(" ") { (level, n) -> "${Training.NAMES[level]} ×$n" })
        if (profile.code.isNotBlank()) add("ضيفني برمز: ${profile.code}")
        add(ProfileNow.link)
    }
    return lines.joinToString("\n")
}

@Composable
private fun Figure(value: String, label: String, modifier: Modifier = Modifier, colour: Color = Felt.Parchment) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = colour, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = Felt.Muted, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 2)
    }
}

/** The profile's boxes, in the card's own dark wood with a thin brass line. */
@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x66120B05))
            .border(1.dp, Felt.Brass.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}

/** The ranking's place and points, the week's league, and the month they started. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StandingLine(profile: PublicProfile) {
    val record = profile.record
    val parts = listOfNotNull(
        record?.rank?.let { rank -> "🏅 المرتبة $rank" + (record.rating?.let { " · $it نقطة" } ?: "") },
        LEAGUE_TIERS.getOrNull(profile.leagueTier)?.takeIf { HouseAdsNow.features.league }?.let { "دوري $it" },
        "⭐ ${profile.stars} نجمة".takeIf { profile.stars > 0 },
        record?.firstSeenEpochMs?.let { "يلعب من ${monthYear(it)}" },
    )
    if (parts.isEmpty()) return
    FlowRow(
        Modifier.fillMaxWidth().testTag("profile-standing"),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        parts.forEach { part ->
            Text(
                part, color = Felt.GoldLit, fontSize = 12.sp, maxLines = 1,
                modifier = Modifier.clip(RoundedCornerShape(50)).border(1.dp, Felt.Brass.copy(alpha = 0.45f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
    }
}

/** The month and year of [ms] in Baghdad, as "12/2026". */
internal fun monthYear(ms: Long): String {
    val z = (ms + 3 * 3_600_000L).floorDiv(86_400_000L) + 719_468
    val era = z.floorDiv(146_097L)
    val doe = z - era * 146_097
    val yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val month = if (mp < 10) mp + 3 else mp - 9
    val year = yoe + era * 400 + if (month <= 2) 1 else 0
    return "$month/$year"
}

/** Their last matches with people, newest on the right as one reads: a green tick won, a red cross lost. */
@Composable
private fun RecentForm(results: List<Boolean>) {
    if (results.isEmpty()) return
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.testTag("profile-form")) {
        Text("آخر المباريات", color = Felt.Muted, fontSize = 11.sp)
        Spacer(Modifier.width(2.dp))
        results.forEach { won ->
            Box(
                Modifier.size(18.dp).clip(CircleShape).background((if (won) Felt.Playable else Felt.Danger).copy(alpha = 0.22f))
                    .border(1.dp, if (won) Felt.Playable else Felt.Danger, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                // Drawn, not typed: a font's tick sits low in so small a ring.
                val c = if (won) Felt.Playable else Felt.Danger
                Canvas(Modifier.size(9.dp)) {
                    val w = size.width
                    val stroke = w * 0.2f
                    if (won) {
                        drawLine(c, Offset(w * 0.05f, w * 0.55f), Offset(w * 0.38f, w * 0.88f), stroke, androidx.compose.ui.graphics.StrokeCap.Round)
                        drawLine(c, Offset(w * 0.38f, w * 0.88f), Offset(w * 0.95f, w * 0.15f), stroke, androidx.compose.ui.graphics.StrokeCap.Round)
                    } else {
                        drawLine(c, Offset(w * 0.12f, w * 0.12f), Offset(w * 0.88f, w * 0.88f), stroke, androidx.compose.ui.graphics.StrokeCap.Round)
                        drawLine(c, Offset(w * 0.88f, w * 0.12f), Offset(w * 0.12f, w * 0.88f), stroke, androidx.compose.ui.graphics.StrokeCap.Round)
                    }
                }
            }
        }
    }
}

/**
 * The badges (review item 12): the ones earned bright, and, opened, every one with how it is won,
 * the locked ones dimmed.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BadgeGallery(earned: List<String>, mine: Boolean) {
    var all by remember { mutableStateOf(false) }
    val total = Badges.ALL.size
    Column(Modifier.fillMaxWidth().testTag("profile-badges"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (earned.isNotEmpty()) FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) { earned.forEach { BadgeChip(it, lit = true) } }
        Text(
            "الشارات ${earned.size} من $total · " + if (all) "سدّ" else if (mine) "شوف شلون تفتح الباقي" else "شوف الكل",
            color = Felt.Brass, fontSize = 12.sp, textAlign = TextAlign.Center,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { all = !all }.padding(horizontal = 8.dp, vertical = 4.dp).testTag("badges-all"),
        )
        if (all) Panel {
            Badges.ALL.filter { it.name !in earned }.forEach { b ->
                // One column for the badges and one for how they open, lined up.
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Plain words here, so a long name goes to a second line, never cut.
                    Text("🔒 ${b.name}", color = Felt.Parchment.copy(alpha = 0.7f), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.45f))
                    Spacer(Modifier.width(8.dp))
                    Text(b.hint, color = Felt.Muted, fontSize = 11.sp, modifier = Modifier.weight(0.55f))
                }
            }
            if (earned.size == total) Text("أخذ كل الشارات 👏", color = Felt.GoldLit, fontSize = 12.sp)
        }
    }
}

@Composable
private fun BadgeChip(name: String, lit: Boolean) {
    Text(
        (if (lit) "" else "🔒 ") + name, color = if (lit) Felt.Parchment else Felt.Muted, fontSize = 11.sp, maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(if (lit) 0x55120B05 else 0x22120B05))
            .border(1.dp, Felt.Brass.copy(alpha = if (lit) 0.3f else 0.15f), RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** «انت وياه»: the asker against them and as their partner, from the matches with people. */
@Composable
private fun VsYou(h: com.teera.core.HeadToHead) {
    Panel(Modifier.testTag("profile-vs")) {
        Text("انت وياه", color = Felt.GoldLit, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            Figure("${h.won}", "فزت عليه", Modifier.weight(1f), Felt.Playable)
            Figure("${h.lost}", "فاز عليك", Modifier.weight(1f), Felt.Danger)
            Figure("${h.togetherWon}/${h.together}", "فزتوا سوة", Modifier.weight(1f), Felt.GoldLit)
        }
    }
}

/** What a pin says on the profile. */
private fun pinWords(pin: String, profile: PublicProfile): String = when {
    pin.startsWith("b:") -> "🎖 " + pin.removePrefix("b:")
    pin.startsWith("t:") -> "👑 " + pin.removePrefix("t:")
    pin == "c:days" -> "🏆 ${profile.cups} كاس الأيام"
    pin.startsWith("c:") -> "🏆 ${Training.NAMES[pin.removePrefix("c:")] ?: ""} ×${profile.training.cups[pin.removePrefix("c:")] ?: 0}"
    else -> pin
}

/** Up to three things the player chose to show first, in gold. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PinnedRow(profile: PublicProfile) {
    if (profile.pins.isEmpty()) return
    FlowRow(
        Modifier.fillMaxWidth().testTag("profile-pins"),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        profile.pins.forEach { pin ->
            Text(
                pinWords(pin, profile), color = Felt.Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                modifier = Modifier.clip(RoundedCornerShape(50))
                    .background(Brush.verticalGradient(listOf(Color(0xFFF0D79A), Color(0xFFD9B166))))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

/** One's own: choose up to three badges, titles or cups to pin at the top. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PinEditor(profile: PublicProfile) {
    val choices = buildList {
        profile.record?.titles.orEmpty().forEach { add("t:$it") }
        if (profile.cups > 0) add("c:days")
        listOf("HARD", "NORMAL", "EASY").forEach { if ((profile.training.cups[it] ?: 0) > 0) add("c:$it") }
        profile.record?.badges.orEmpty().forEach { add("b:$it") }
    }
    var editing by remember(profile.playerId) { mutableStateOf(false) }
    var picked by remember(profile.pins) { mutableStateOf(profile.pins) }
    if (!editing) {
        Text(
            if (choices.isEmpty()) "📌 من تاخذ شارات أو كؤوس، تگدر تثبّت 3 منها فوق بروفايلك"
            else "📌 ثبّت ${com.teera.core.Pins.MAX} من شاراتك وكؤوسك فوق بروفايلك",
            color = if (choices.isEmpty()) Felt.Muted else Felt.Brass, fontSize = 12.sp, textAlign = TextAlign.Center,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(enabled = choices.isNotEmpty()) { editing = true }.padding(horizontal = 8.dp, vertical = 4.dp).testTag("pins-edit"),
        )
        return
    }
    Panel(Modifier.testTag("pins-editor")) {
        Text("اختار لحد ${com.teera.core.Pins.MAX} (${picked.size} مختارة)", color = Felt.GoldLit, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            choices.forEach { pin ->
                val on = pin in picked
                Text(
                    pinWords(pin, profile), color = if (on) Felt.Ink else Felt.Parchment, fontSize = 12.sp, maxLines = 1,
                    modifier = Modifier.clip(RoundedCornerShape(50))
                        .background(if (on) Felt.GoldLit else Color(0x55120B05))
                        .border(1.dp, Felt.Brass.copy(alpha = 0.5f), RoundedCornerShape(50))
                        .clickable { picked = if (on) picked - pin else if (picked.size < com.teera.core.Pins.MAX) picked + pin else picked }
                        .padding(horizontal = 10.dp, vertical = 4.dp).testTag("pin-$pin"),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("احفظ", enabled = true, tag = "pins-save", modifier = Modifier.weight(1f)) { editing = false; ProfileNow.pin(picked) }
            Pill("رجوع", enabled = true, tag = "pins-cancel", modifier = Modifier.weight(1f)) { editing = false; picked = profile.pins }
        }
    }
}

/**
 * «كاس الأيام» explained (review item 12: «cups unexplained»): a cup for every seven days running
 * the game was opened, the run going now and the longest one.
 */
@Composable
private fun DayCups(profile: PublicProfile) {
    Panel(Modifier.testTag("profile-day-cups")) {
        Text("كاس الأيام", color = Felt.GoldLit, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            Figure("🏆 ${profile.cups}", "كاس", Modifier.weight(1f))
            Figure("🔥 ${profile.streak}", "يوم ورا يوم هسه", Modifier.weight(1f))
            Figure("${profile.bestStreak}", "أطول سلسلة", Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        val left = DAYS_FOR_A_CUP - profile.streak % DAYS_FOR_A_CUP
        Text(
            "كل 7 أيام ورا بعض يفتح بيها اللعبة ياخذ كاس" + if (profile.mine) "، باقيلك $left ${if (left == 1) "يوم" else "أيام"} للكاس الجاي" else "",
            color = Felt.Muted, fontSize = 11.sp, textAlign = TextAlign.Center,
        )
    }
}

/** Days running for one cup of the days, as the server counts them (Database.DAYS_FOR_A_CUP). */
private const val DAYS_FOR_A_CUP = 7

/**
 * Training cups against the bots (point 18), explained (review item 12): a cup for every ten wins
 * at one level (easy bronze, middle silver, hard gold), the wins still needed under each, and
 * the points, which never count in the real ranking.
 */
@Composable
private fun TrainingShelf(profile: PublicProfile) {
    val training = profile.training
    Panel(Modifier.testTag("profile-training")) {
        Text("كؤوس التدريب ويا البوتات · ${training.points} نقطة", color = Felt.GoldLit, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            listOf(
                Triple("EASY", Color(0xFFCD8B4E), "سهل"),
                Triple("NORMAL", Color(0xFFC9CED6), "متوسط"),
                Triple("HARD", Color(0xFFF0D79A), "صعب"),
            ).forEach { (level, colour, words) ->
                val cups = training.cups[level] ?: 0
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f).testTag("cup-$level")) {
                    Cup(colour, lit = cups > 0, size = 30.dp)
                    Text("${Training.NAMES[level]} ×$cups", color = if (cups > 0) colour else Felt.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("بوت $words", color = Felt.Parchment, fontSize = 11.sp, maxLines = 1)
                    val left = Training.toNextCup(training, level)
                    Text("باقي $left فوز", color = Felt.Muted, fontSize = 10.sp, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "كل ${Training.PER_CUP} فوزات على نفس الصعوبة = كاس. النقاط: سهل ${Training.POINTS["EASY"]}، متوسط ${Training.POINTS["NORMAL"]}، صعب ${Training.POINTS["HARD"]} لكل فوز، وما تدخل بالترتيب الحقيقي",
            color = Felt.Muted, fontSize = 11.sp, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Cup(colour: Color, lit: Boolean, size: Dp) {
    Canvas(Modifier.size(size)) {
        val c = if (lit) colour else colour.copy(alpha = 0.25f)
        val w = this.size.width
        val h = this.size.height
        drawPath(Path().apply { moveTo(w * 0.2f, h * 0.1f); lineTo(w * 0.8f, h * 0.1f); quadraticBezierTo(w * 0.78f, h * 0.6f, w * 0.5f, h * 0.62f); quadraticBezierTo(w * 0.22f, h * 0.6f, w * 0.2f, h * 0.1f); close() }, c)
        drawRect(c, topLeft = Offset(w * 0.45f, h * 0.6f), size = androidx.compose.ui.geometry.Size(w * 0.1f, h * 0.2f))
        drawRoundRect(c, topLeft = Offset(w * 0.28f, h * 0.8f), size = androidx.compose.ui.geometry.Size(w * 0.44f, h * 0.12f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.04f))
        drawArc(c, 90f, 180f, false, topLeft = Offset(w * 0.06f, h * 0.16f), size = androidx.compose.ui.geometry.Size(w * 0.28f, h * 0.26f), style = Stroke(w * 0.05f))
        drawArc(c, -90f, 180f, false, topLeft = Offset(w * 0.66f, h * 0.16f), size = androidx.compose.ui.geometry.Size(w * 0.28f, h * 0.26f), style = Stroke(w * 0.05f))
    }
}

/** One's own frames, in a row that slides sideways: wear an owned one, buy a dinar one, see how the rest open. */
@Composable
private fun FramePicker(profile: PublicProfile) {
    var chosen by remember(profile.frame) { mutableStateOf(profile.frame) }
    val owned = profile.frames.toSet()
    val shown = Frames.byId(chosen)
    Text(
        shown?.let { "${it.name} · " + if (it.id in owned) "عندك" else howToOpen(it) } ?: "اختار إطار لصورتك",
        color = Felt.GoldLit, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
    )
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 4.dp), modifier = Modifier.fillMaxWidth().testTag("frames")) {
        item {
            FrameTile(null, selected = chosen.isEmpty(), owned = true) { chosen = "" }
        }
        items(Frames.ALL, key = { it.id }) { def ->
            FrameTile(def, selected = chosen == def.id, owned = def.id in owned, buyable = frameForSale(def) != null) { chosen = def.id }
        }
    }
    val def = Frames.byId(chosen)
    when {
        chosen == profile.frame -> Unit
        def == null || def.id in owned -> Pill(if (def == null) "شيل الإطار" else "لبّس ${def.name}", enabled = true, tag = "frame-wear", modifier = Modifier.fillMaxWidth()) { ProfileNow.wear(chosen) }
        frameForSale(def) != null -> {
            val price = Shelf.priceOf(frameForSale(def)!!)
            Pill("اشتري بـ $price دينار", enabled = (ProfileNow.dinars ?: 0) >= price, tag = "frame-buy", modifier = Modifier.fillMaxWidth()) { ProfileNow.buy(def.id) }
        }
        else -> Text("ينفتح: ${howToOpen(def)}", color = Felt.Muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
    }
}

/** The store's item for [def] when it can be bought now: a dinar frame, or a free one locked for a newcomer. */
private fun frameForSale(def: FrameDef) =
    Store.item(Frames.item(def.id))?.takeIf { (def.how == "dinar" || def.how == "free") && Store.forSale(it, Shelf.rules, Shelf.now()) }

/** How a frame one lacks is opened, in words: its price today, or how it is won. */
private fun howToOpen(def: FrameDef): String = frameForSale(def)?.let { "${Shelf.priceOf(it)} دينار من المتجر" }
    ?: def.hint.takeIf { def.how != "free" } ?: "مو متوفر هسه"

@Composable
private fun FrameTile(def: FrameDef?, selected: Boolean, owned: Boolean, buyable: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .size(62.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Felt.Brass.copy(alpha = 0.28f) else Color(0x55120B05))
            .border(if (selected) 2.dp else 1.dp, if (selected) Felt.Brass else Felt.Brass.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("frame-${def?.id ?: "none"}"),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(Color(0xFF55371F)))
        if (def != null) FrameRing(def.id, 52.dp) else Text("—", color = Felt.Muted)
        if (!owned) CoinText(if (buyable) "🪙" else "🔒", fontSize = 12.sp, modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp))
    }
}

@Composable
private fun Pill(text: String, enabled: Boolean, tag: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(if (enabled) Brush.verticalGradient(listOf(Color(0xFFF0D79A), Color(0xFFD9B166), Color(0xFFA67C2E))) else Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x22FFFFFF))))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        // Two lines if the phone's large text needs them, never cut.
        Text(text, color = if (enabled) Felt.Ink else Felt.Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2, textAlign = TextAlign.Center)
    }
}
