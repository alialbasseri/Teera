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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.Felt
import com.teera.core.FrameDef
import com.teera.core.Frames
import com.teera.core.PublicProfile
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

    /** Opens [playerId]'s profile; empty for one's own. Bots have none. */
    fun show(playerId: String, name: String = "", avatar: String = "") {
        if (!HouseAdsNow.features.likes && !HouseAdsNow.features.gifts && !HouseAdsNow.features.frames) return
        val id = playerId.ifBlank { myId }
        if (id.isBlank() || id.startsWith("bot")) return
        open = Opened(id, name, avatar)
        profile = null
        note = ""
        ask(if (id == myId) "" else id)
        HouseAdsNow.tap("profile", "seen")
    }

    fun close() {
        open = null
        profile = null
        note = ""
    }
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
    com.teera.app.BackPress(true) { ProfileNow.close() }
    Box(
        modifier
            .fillMaxSize()
            .background(Color(0xD9000000))
            .clickable(remember { MutableInteractionSource() }, indication = null) { ProfileNow.close() }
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
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val name = profile?.name?.ifBlank { null } ?: opened.name.ifBlank { "لاعب" }
            val avatar = profile?.avatar?.ifBlank { null } ?: opened.avatar
            FramedPicture(profile?.frame.orEmpty(), 104.dp) { s -> Avatar(avatar, name, s, ProfileNow.photos[opened.playerId]) }
            Text(name, color = Felt.Parchment, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (profile == null) {
                Text("لحظة…", color = Felt.Muted, style = MaterialTheme.typography.bodyMedium)
                return@Column
            }
            val record = profile.record
            Text(
                listOfNotNull(
                    "رمزه ${profile.code}".takeIf { profile.code.isNotBlank() },
                    record?.rank?.let { "المرتبة $it" },
                    Frames.byId(profile.frame)?.name,
                ).joinToString(" · "),
                color = Felt.Muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
            )
            record?.titles?.takeIf { it.isNotEmpty() }?.let { titles ->
                Text(titles.joinToString(" · ") { "👑 $it" }, color = Felt.GoldLit, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Figure("${record?.matches ?: 0}", "مباراة")
                Figure("${record?.wins ?: 0}", "فوز")
                Figure("${record?.teeras ?: 0}", "طيرة")
                Figure("${profile.likes}", "لايك")
            }
            if (HouseAdsNow.features.trainingCups) TrainingShelf(profile)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Figure("🏆 ${profile.cups}", "كاس الأيام")
                Figure("🔥 ${profile.streak}", "يوم ورا يوم")
                Figure("🎁 ${profile.gifts}", "دينار هدايا")
            }
            if (ProfileNow.note.isNotBlank()) Text(ProfileNow.note, color = Felt.Playable, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            if (profile.mine) {
                if (HouseAdsNow.features.frames) FramePicker(profile)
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
                Pill("مشاركة البروفايل", enabled = true, tag = "profile-share", modifier = Modifier.fillMaxWidth()) {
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
        record?.let { add("${it.wins} فوز من ${it.matches} مباراة · ${it.teeras} طيرة") }
        record?.titles?.takeIf { it.isNotEmpty() }?.let { add(it.joinToString(" · ") { t -> "👑 $t" }) }
        val cups = profile.training.cups
        if (cups.isNotEmpty()) add("كؤوس التدريب: " + cups.entries.joinToString(" ") { (level, n) -> "${Training.NAMES[level]} ×$n" })
        if (profile.code.isNotBlank()) add("ضيفني برمز: ${profile.code}")
        add(ProfileNow.link)
    }
    return lines.joinToString("\n")
}

@Composable
private fun Figure(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Felt.Parchment, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Felt.Muted, fontSize = 11.sp)
    }
}

/** Training cups against the bots: bronze, silver and gold, with the points behind them (point 18). */
@Composable
private fun TrainingShelf(profile: PublicProfile) {
    val training = profile.training
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x66120B05))
            .border(1.dp, Felt.Brass.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("كؤوس التدريب ويا البوتات · ${training.points} نقطة", color = Felt.GoldLit, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf("EASY" to Color(0xFFCD8B4E), "NORMAL" to Color(0xFFC9CED6), "HARD" to Color(0xFFF0D79A)).forEach { (level, colour) ->
                val cups = training.cups[level] ?: 0
                val wins = training.wins[level] ?: 0
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.testTag("cup-$level")) {
                    Cup(colour, lit = cups > 0, size = 30.dp)
                    Text("${Training.NAMES[level]} ×$cups", color = if (cups > 0) colour else Felt.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("${wins % Training.PER_CUP}/${Training.PER_CUP}", color = Felt.Muted, fontSize = 10.sp)
                }
            }
        }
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
        shown?.let { "${it.name} · " + if (it.id in owned) "عندك" else it.hint } ?: "اختار إطار لصورتك",
        color = Felt.GoldLit, style = MaterialTheme.typography.bodyMedium,
    )
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 4.dp), modifier = Modifier.fillMaxWidth().testTag("frames")) {
        item {
            FrameTile(null, selected = chosen.isEmpty(), owned = true) { chosen = "" }
        }
        items(Frames.ALL, key = { it.id }) { def ->
            FrameTile(def, selected = chosen == def.id, owned = def.id in owned) { chosen = def.id }
        }
    }
    val def = Frames.byId(chosen)
    when {
        chosen == profile.frame -> Unit
        def == null || def.id in owned -> Pill(if (def == null) "شيل الإطار" else "لبّس ${def.name}", enabled = true, tag = "frame-wear", modifier = Modifier.fillMaxWidth()) { ProfileNow.wear(chosen) }
        def.how == "dinar" -> Pill("اشتري بـ ${def.price} دينار", enabled = (ProfileNow.dinars ?: 0) >= def.price, tag = "frame-buy", modifier = Modifier.fillMaxWidth()) { ProfileNow.buy(def.id) }
        else -> Text("ينفتح: ${def.hint}", color = Felt.Muted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun FrameTile(def: FrameDef?, selected: Boolean, owned: Boolean, onClick: () -> Unit) {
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
        if (!owned) CoinText(if (def?.how == "dinar") "🪙" else "🔒", fontSize = 12.sp, modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp))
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
        Text(text, color = if (enabled) Felt.Ink else Felt.Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
    }
}
