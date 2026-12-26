@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.WinterSeason
import com.teera.app.ui.theme.Felt
import com.teera.app.ui.theme.Looks
import com.teera.app.ui.theme.Skin
import com.teera.app.ui.theme.Winter
import com.teera.core.Emote
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * The winter look (design/3.0, Winter*.dc.html): snow falling, a string of lights along
 * the top, snow lying on the gold button and the menu, ice where the walnut was.
 */

// -- snow ---------------------------------------------------------------------

/**
 * Snow falling over whatever is under it; it takes no touches. With the phone asking for
 * less movement it lies still in the air instead.
 */
@Composable
fun FallingSnow(modifier: Modifier = Modifier, flakes: Int = 46, seed: Int = 3, alpha: Float = 1f) {
    val still = com.teera.app.reducedMotion()
    val specks = remember(flakes, seed) {
        val r = kotlin.random.Random(seed)
        List(flakes) { Flake(r.nextFloat(), r.nextFloat(), 1.2f + r.nextFloat() * 2.6f, 0.5f + r.nextFloat(), r.nextFloat() * 6.28f) }
    }
    val time = if (still) 0f else {
        val clock = rememberInfiniteTransition(label = "snow")
        val t by clock.animateFloat(0f, 1f, infiniteRepeatable(tween(14_000, easing = LinearEasing)), label = "fall")
        t
    }
    Canvas(modifier.fillMaxSize().clearAndSetSemantics {}) {
        specks.forEach { f ->
            val y = ((f.y + time * f.speed * 2f) % 1f) * (size.height + 20f) - 10f
            val x = f.x * size.width + sin(time * 6.28f * 2f + f.phase) * 10f * f.speed
            drawCircle(Winter.Snow.copy(alpha = (0.35f + 0.5f * f.speed / 1.5f).coerceAtMost(0.9f) * alpha), f.r * density / 2f, Offset(x, y))
        }
    }
}

private class Flake(val x: Float, val y: Float, val r: Float, val speed: Float, val phase: Float)

/** The string of coloured lights along the top of a winter screen; they twinkle. */
@Composable
fun Garland(modifier: Modifier = Modifier, bulbs: Int = 11) {
    val still = com.teera.app.reducedMotion()
    val glow = if (still) 0.5f else {
        val clock = rememberInfiniteTransition(label = "lights")
        val g by clock.animateFloat(0f, 1f, infiniteRepeatable(tween(1_600, easing = LinearEasing), RepeatMode.Reverse), label = "twinkle")
        g
    }
    val colours = listOf(Color(0xFFFFC94A), Color(0xFFFF5A4E), Color(0xFF5FD0FF), Color(0xFF7BE08A), Color(0xFFFF8AD0))
    Canvas(modifier.fillMaxWidth().height(34.dp).clearAndSetSemantics {}.testTag("garland")) {
        val w = size.width
        val dip = 10.dp.toPx()
        val wire = Path().apply {
            moveTo(-10f, 4f)
            val seg = (w + 20f) / 3f
            repeat(3) { i -> quadraticBezierTo(-10f + seg * i + seg / 2, 4f + dip * 2, -10f + seg * (i + 1), 4f) }
        }
        drawPath(wire, Color(0xFF14201A), style = Stroke(2.2.dp.toPx()))
        drawPath(wire, Color(0xFF3B5446), style = Stroke(0.8.dp.toPx()))
        repeat(bulbs) { i ->
            val t = (i + 0.5f) / bulbs
            val x = -10f + (w + 20f) * t
            val local = (t * 3f) % 1f
            val y = 4f + dip * 2 * 4 * local * (1 - local) * 0.5f + 2.dp.toPx()
            val c = colours[i % colours.size]
            val on = if ((i % 2 == 0)) glow else 1f - glow
            drawCircle(c.copy(alpha = 0.12f + 0.25f * on), 9.dp.toPx(), Offset(x, y + 9.dp.toPx()))
            drawRect(Color(0xFF55605A), Offset(x - 2.5f, y), Size(5f, 4.dp.toPx()))
            drawOval(c, Offset(x - 3.6.dp.toPx(), y + 3.dp.toPx()), Size(7.2.dp.toPx(), 11.dp.toPx()))
            drawOval(Color.White.copy(alpha = 0.6f), Offset(x - 2.dp.toPx(), y + 5.dp.toPx()), Size(2.dp.toPx(), 4.dp.toPx()))
        }
    }
}

/** Snow lying along the top edge of whatever this is on (the gold button, the menu). */
fun Modifier.snowCap(thick: Dp = 9.dp, inset: Dp = 10.dp): Modifier = drawWithContent {
    drawContent()
    val t = thick.toPx()
    val left = inset.toPx()
    val right = size.width - inset.toPx()
    if (right <= left) return@drawWithContent
    val bumps = ((right - left) / (26.dp.toPx())).toInt().coerceAtLeast(2)
    val step = (right - left) / bumps
    val path = Path().apply {
        moveTo(left - 4f, t * 0.35f)
        for (i in 0 until bumps) {
            val x0 = left + step * i
            val up = if (i % 2 == 0) 1f else 0.7f
            quadraticBezierTo(x0 + step / 2, -t * up, x0 + step, -t * 0.15f)
        }
        lineTo(right + 4f, t * 0.35f)
        // The underside hangs a little, in drips.
        for (i in bumps - 1 downTo 0) {
            val x0 = left + step * i
            quadraticBezierTo(x0 + step / 2, t * (if (i % 3 == 1) 1.1f else 0.55f), x0, t * 0.3f)
        }
        close()
    }
    drawPath(path, Brush.verticalGradient(listOf(Color.White, Color(0xFFF3F8FF), Color(0xFFC9DAF0)), startY = -t, endY = t))
}

// -- the table ----------------------------------------------------------------

/** Gold corner flourishes and frost on the felt's four corners (gen5.py _corner, _frost). */
fun DrawScope.drawWinterFelt(inset: Float) {
    val frost = 70.dp.toPx()
    listOf(Offset(inset, inset), Offset(size.width - inset, inset), Offset(inset, size.height - inset), Offset(size.width - inset, size.height - inset)).forEach { c ->
        drawCircle(Brush.radialGradient(listOf(Color(0x59EAF4FF), Color(0x00EAF4FF)), center = c, radius = frost), frost, c)
        // A few frost needles out from the corner.
        repeat(5) { i ->
            val a = (i * 18f + 4f) * PI.toFloat() / 180f
            val dx = if (c.x < size.width / 2) 1f else -1f
            val dy = if (c.y < size.height / 2) 1f else -1f
            val len = frost * (0.35f + 0.1f * (i % 3))
            drawLine(
                Color(0x8CF4F9FF), c, c + Offset(dx * cos(a) * len, dy * sin(a) * len),
                strokeWidth = 0.9.dp.toPx(), cap = StrokeCap.Round,
            )
        }
    }
    val g = 26.dp.toPx()
    val pad = inset + 6.dp.toPx()
    listOf(Offset(pad, pad) to Offset(1f, 1f), Offset(size.width - pad, pad) to Offset(-1f, 1f), Offset(pad, size.height - pad) to Offset(1f, -1f), Offset(size.width - pad, size.height - pad) to Offset(-1f, -1f)).forEach { (o, s) ->
        val curve = Path().apply { moveTo(o.x, o.y + s.y * g); quadraticBezierTo(o.x, o.y, o.x + s.x * g, o.y) }
        drawPath(curve, Winter.Corner, style = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round))
        val inner = Path().apply { moveTo(o.x + s.x * 6.dp.toPx(), o.y + s.y * g); quadraticBezierTo(o.x + s.x * 6.dp.toPx(), o.y + s.y * 6.dp.toPx(), o.x + s.x * g, o.y + s.y * 6.dp.toPx()) }
        drawPath(inner, Winter.Corner.copy(alpha = 0.6f), style = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(Winter.Corner, 2.2.dp.toPx(), Offset(o.x + s.x * 10.dp.toPx(), o.y + s.y * 10.dp.toPx()))
    }
}

// -- frames -------------------------------------------------------------------

/** What is round the player's picture on the home: earned on the winter road. */
enum class AvatarFrame { NONE, SNOW_CAP, SNOW, NEW_YEAR }

fun frameFor(progress: com.teera.app.SeasonProgress): AvatarFrame = when {
    progress.newYearNight -> AvatarFrame.NEW_YEAR
    progress.won >= 10 -> AvatarFrame.SNOW
    progress.played >= 1 -> AvatarFrame.SNOW_CAP
    else -> AvatarFrame.NONE
}

/** The picture with its frame: an icy ring, a rainbow ring with a hat, or snow on top. */
@Composable
fun FramedAvatar(frame: AvatarFrame, size: Dp, avatar: @Composable (Dp) -> Unit) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        val ring = when (frame) {
            AvatarFrame.SNOW -> Brush.sweepGradient(listOf(Color.White, Winter.Ice, Color(0xFFE8F3FF), Color(0xFF5E8FD6), Color.White))
            AvatarFrame.NEW_YEAR -> Brush.sweepGradient(listOf(Color(0xFFFFD36B), Color(0xFFE0662A), Color(0xFFFF7FB0), Color(0xFF6FD3FF), Color(0xFF7BE08A), Color(0xFFFFD36B)))
            else -> null
        }
        if (ring != null) Box(Modifier.size(size).clip(CircleShape).background(ring))
        Box(Modifier.size(if (ring != null) size - 6.dp else size).clip(CircleShape), contentAlignment = Alignment.Center) {
            avatar(if (ring != null) size - 6.dp else size)
        }
        when (frame) {
            AvatarFrame.SNOW_CAP, AvatarFrame.SNOW -> Box(Modifier.size(size).clearAndSetSemantics {}.snowCap(size * 0.16f, size * 0.18f))
            AvatarFrame.NEW_YEAR -> Canvas(Modifier.size(size).clearAndSetSemantics {}) {
                // The red hat with its white trim, tipped over the corner.
                val s = this.size.width / 40f
                rotate(18f, Offset(this.size.width * 0.85f, 0f)) {
                    val hat = Path().apply {
                        moveTo(this@Canvas.size.width * 0.55f, 2 * s); quadraticBezierTo(this@Canvas.size.width * 0.75f, -18 * s, this@Canvas.size.width * 1.05f, -6 * s)
                        lineTo(this@Canvas.size.width * 0.98f, 4 * s); close()
                    }
                    drawPath(hat, Color(0xFFC0302A))
                    drawRoundRect(Winter.Snow, Offset(this@Canvas.size.width * 0.5f, 0f), Size(this@Canvas.size.width * 0.5f, 6 * s), CornerRadius(3 * s))
                    drawCircle(Winter.Snow, 3.5f * s, Offset(this@Canvas.size.width * 1.05f, -6 * s))
                }
            }
            AvatarFrame.NONE -> Unit
        }
    }
}

// -- stickers -----------------------------------------------------------------

/** What each winter sticker is called. */
fun Emote.stickerName(): String = when (this) {
    Emote.STK_SNOWBALL -> "طيرة ثلج"
    Emote.STK_TEA -> "چاي حار"
    Emote.STK_COLD -> "بردا!"
    Emote.STK_FIREWORKS -> "سنة حلوة"
    Emote.STK_SNOWMAN -> "رجل الثلج"
    Emote.STK_GIFT -> "هدية"
    Emote.STK_SLAM -> "طاخ!"
    Emote.STK_CROWN -> "ملك الطاولة"
    Emote.STK_ROCKET -> "طارت!"
    Emote.STK_HEART -> "حبيبي"
    Emote.STK_SHH -> "هسّ!"
    Emote.STK_COINS -> "دنانير"
    Emote.STK_KAAK -> "كعك السيد"
    Emote.STK_NOOMI -> "نومي بصرة"
    Emote.STK_GAHWA -> "فنجان قهوة"
    Emote.STK_MIHBAS -> "محبس"
    Emote.STK_KNOCK -> "دگّة!"
    Emote.STK_ZAALAN -> "زعلان"
    else -> ""
}

/** A winter sticker, drawn (gen5.py): no picture files to download. */
@Composable
fun StickerArt(emote: Emote, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension / 80f
        fun p(x: Float, y: Float) = Offset(x * s, y * s)
        when (emote) {
            Emote.STK_SNOWBALL -> {
                drawCircle(Winter.Snow, 18 * s, p(34f, 44f))
                drawArc(Winter.Ice, 180f, 70f, false, p(20f, 30f), Size(28 * s, 28 * s), style = Stroke(3 * s, cap = StrokeCap.Round))
                listOf(p(54f, 30f) to p(68f, 22f), p(56f, 40f) to p(72f, 40f), p(54f, 50f) to p(68f, 58f)).forEach { (a, b) ->
                    drawLine(Winter.IceLit, a, b, 3 * s, StrokeCap.Round)
                }
            }
            Emote.STK_TEA -> {
                drawOval(Color(0xFFE8C06A), p(20f, 66f), Size(40 * s, 8 * s))
                val glass = Path().apply { moveTo(28 * s, 30 * s); lineTo(52 * s, 30 * s); lineTo(49 * s, 64 * s); lineTo(31 * s, 64 * s); close() }
                drawPath(glass, Color(0x66FFFFFF))
                val tea = Path().apply { moveTo(29.5f * s, 38 * s); lineTo(50.5f * s, 38 * s); lineTo(48 * s, 64 * s); lineTo(32 * s, 64 * s); close() }
                drawPath(tea, Color(0xFFB3471A))
                drawPath(glass, Color(0xFFE8F3FF), style = Stroke(1.5f * s))
                listOf(34f, 40f, 46f).forEach { x ->
                    val steam = Path().apply { moveTo(x * s, 24 * s); quadraticBezierTo((x - 4) * s, 18 * s, x * s, 12 * s) }
                    drawPath(steam, Winter.Snow.copy(alpha = 0.9f), style = Stroke(2.2f * s, cap = StrokeCap.Round))
                }
            }
            Emote.STK_COLD -> {
                drawCircle(Winter.Ice, 24 * s, p(40f, 42f))
                drawCircle(Winter.Night, 3.5f * s, p(31f, 38f))
                drawCircle(Winter.Night, 3.5f * s, p(49f, 38f))
                drawLine(Winter.Night, p(28f, 52f), p(52f, 52f), 3 * s, StrokeCap.Round)
                for (x in 30..50 step 5) drawRect(Winter.Snow, p(x.toFloat(), 49f), Size(3 * s, 6 * s))
                drawArc(Winter.Snow, 200f, 140f, false, p(18f, 8f), Size(44 * s, 30 * s), style = Stroke(6 * s, cap = StrokeCap.Round))
            }
            Emote.STK_FIREWORKS -> {
                listOf(Triple(30f, 30f, 18f) to Color(0xFFFFD36B), Triple(54f, 46f, 14f) to Color(0xFFFF7FB0), Triple(28f, 60f, 10f) to Color(0xFF6FD3FF)).forEach { (c, colour) ->
                    repeat(12) { i ->
                        val a = i * PI.toFloat() / 6f
                        drawLine(colour, p(c.first, c.second), p(c.first + c.third * cos(a), c.second + c.third * sin(a)), 2.4f * s, StrokeCap.Round)
                    }
                }
            }
            Emote.STK_SNOWMAN -> {
                drawCircle(Winter.Snow, 20 * s, p(40f, 54f))
                drawCircle(Winter.Snow, 14 * s, p(40f, 28f))
                val hat = Path().apply { moveTo(28 * s, 18 * s); lineTo(52 * s, 18 * s); lineTo(49 * s, 6 * s); lineTo(31 * s, 6 * s); close() }
                drawPath(hat, Color(0xFF2E1C0C))
                drawRect(Color(0xFFC0302A), p(26f, 16f), Size(28 * s, 4 * s))
                drawCircle(Color(0xFF222222), 1.8f * s, p(35f, 27f))
                drawCircle(Color(0xFF222222), 1.8f * s, p(45f, 27f))
                val nose = Path().apply { moveTo(40 * s, 31 * s); lineTo(48 * s, 33 * s); lineTo(40 * s, 35 * s); close() }
                drawPath(nose, Color(0xFFE0662A))
                drawArc(Color(0xFFC0302A), 20f, 140f, false, p(30f, 34f), Size(20 * s, 10 * s), style = Stroke(5 * s, cap = StrokeCap.Round))
            }
            Emote.STK_GIFT -> {
                drawRoundRect(Color(0xFFC0302A), p(16f, 32f), Size(48 * s, 36 * s), CornerRadius(4 * s))
                drawRoundRect(Color(0xFFE0463F), p(12f, 24f), Size(56 * s, 12 * s), CornerRadius(3 * s))
                drawRect(Color(0xFFE8C06A), p(36f, 24f), Size(8 * s, 44 * s))
                drawArc(Color(0xFFE8C06A), 180f, 180f, false, p(26f, 14f), Size(14 * s, 20 * s), style = Stroke(4 * s))
                drawArc(Color(0xFFE8C06A), 180f, 180f, false, p(40f, 14f), Size(14 * s, 20 * s), style = Stroke(4 * s))
            }
            else -> drawCafeSticker(emote, s, ::p)
        }
    }
}

/** The stickers in the faces tray, in a row of their own under a heading. */
@Composable
internal fun StickerRow(onPick: (Emote) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("ستيكرات الشتاء", color = Winter.IceText, fontSize = 12.sp)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
            Emote.STICKERS.forEach { sticker ->
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.radialGradient(listOf(Color(0xFF2B5DA8), Color(0xFF0F3256))))
                        .border(1.dp, Winter.Ice.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .clickable { if (Shelf.hasSticker(sticker)) onPick(sticker) else Shelf.ask(com.teera.core.Store.stickerId(sticker)) }
                        .testTag("sticker-${sticker.name}"),
                    contentAlignment = Alignment.Center,
                ) {
                    // A sticker not opened yet shows dimmed with a lock; a tap opens its buy card.
                    val mine = Shelf.hasSticker(sticker)
                    StickerArt(sticker, Modifier.size(40.dp).alpha(if (mine) 1f else 0.45f))
                    if (!mine) LockMark(Modifier.align(Alignment.BottomEnd).padding(2.dp), size = 15.dp)
                }
            }
        }
    }
}

// -- the theme picker ------------------------------------------------------------

/**
 * From the palette button: every finished look side by side, sliding sideways. The classic
 * is free; the others are bought with dinars (earned by a rewarded ad right here, missions
 * and the day's visit), or open with one ad where the developer set that.
 */
@Composable
fun ThemePicker(
    onPick: (Skin) -> Unit,
    onClose: () -> Unit,
    config: com.teera.core.AppConfig = com.teera.core.AppConfig(),
    dinars: Int? = null,
    onEarn: (() -> Unit)? = null,
) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onClose() } }, contentAlignment = Alignment.BottomCenter) {
            val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(Brush.verticalGradient(listOf(Color(0xFF2E1E10), Color(0xFF140C06))))
                    .border(1.5.dp, Home3.Edge, shape)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(bottom = 22.dp)
                    .testTag("themePicker"),
            ) {
                Box(Modifier.padding(top = 10.dp).size(44.dp, 5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF6B5333)).align(Alignment.CenterHorizontally))
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("اختار الثيم", color = Felt.Parchment, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Box(
                        Modifier.size(38.dp).clip(CircleShape).background(Color(0xFF1E1309)).border(1.dp, Color(0xFF6B5333), CircleShape)
                            .clickable(onClick = onClose).testTag("themeClose"),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Close, contentDescription = "سكّر", tint = Felt.GoldLit, modifier = Modifier.size(18.dp)) }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    CoinText("الثيمات تنشترى بالدنانير · عندك ${dinars ?: 0} 🪙", color = Color(0xFFBFA67A), fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                    if (onEarn != null) GoldSlab(Modifier.height(32.dp).testTag("themeEarn"), corner = 10.dp, onClick = onEarn) {
                        Text("📺 اربح دنانير", color = Home3.GoldInk, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp))
                    }
                }
                val list = rememberLazyListState()
                LazyRow(
                    state = list,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp).testTag("themes"),
                ) {
                    items(Skin.entries.filter { it.ready }) { skin -> ThemeCard(skin, onPick, config) }
                    if (config.cityThemes.on) item { CitiesSoonCard(config.cityThemes) }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val first = list.firstVisibleItemIndex
                    val cards = Skin.entries.count { it.ready } + if (config.cityThemes.on) 1 else 0
                    (0 until cards).forEach { i ->
                        Box(Modifier.size(if (i == first) 18.dp else 5.dp, 5.dp).clip(RoundedCornerShape(3.dp)).background(if (i == first) Winter.Corner else Color(0xFF6B5333)))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("اسحب للباقي", color = Color(0xFFBFA67A), fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun ThemeCard(skin: Skin, onPick: (Skin) -> Unit, config: com.teera.core.AppConfig) {
    val byDinars = config.unlockOf(skin.name) == com.teera.core.UnlockMode.DINAR
    val using = Looks.skin == skin
    val opened = skin in Looks.opened
    val edge = when {
        using -> Color(0xFFFFD36B)
        skin.ready -> Home3.Edge
        else -> Color(0xFF6B5333)
    }
    Column(
        Modifier
            .width(150.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF3A2614), Color(0xFF1E1309))))
            .border(1.5.dp, edge, RoundedCornerShape(18.dp))
            .padding(11.dp)
            .testTag("theme-${skin.name}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ThemePreview(skin, Modifier.fillMaxWidth().height(156.dp))
        Text(skin.label, color = Felt.Parchment, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(skin.sub, color = Color(0xFFBFA67A), fontSize = 11.sp, maxLines = 1)
        val shape = RoundedCornerShape(12.dp)
        when {
            using -> Box(Modifier.fillMaxWidth().height(34.dp).clip(shape).background(Color(0xFF1F7A3A)), contentAlignment = Alignment.Center) {
                Text("✓ مستخدم", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            else -> GoldSlab(Modifier.fillMaxWidth().height(34.dp).testTag("use-${skin.name}"), corner = 12.dp, onClick = { onPick(skin) }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (!opened && !byDinars) Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Home3.GoldInk, modifier = Modifier.size(15.dp))
                    CoinText(when {
                        opened -> "استخدمه"
                        byDinars -> "🪙 ${config.priceOf(skin.name)}"
                        else -> "افتحه بإعلان"
                    }, color = Home3.GoldInk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Item 31: the city themes on their way, as the last card of the picker. It is a theme card
 * as the game draws one that is not ready yet (the classic's picture under the dark veil and
 * the lock), with «قريباً» where the button would be; nothing to tap.
 */
@Composable
private fun CitiesSoonCard(soon: com.teera.core.ComingSoon) {
    val edge = Color(0xFF6B5333)
    Column(
        Modifier
            .width(150.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF3A2614), Color(0xFF1E1309))))
            .border(1.5.dp, edge, RoundedCornerShape(18.dp))
            .padding(11.dp)
            .testTag("theme-cities-soon"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ThemePreview(Skin.CLASSIC, Modifier.fillMaxWidth().height(156.dp), locked = true)
        Text(soon.titleIn(Lang.current.code), color = Felt.Parchment, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        // A longer line (English, or the admin's own words) steps its size down a little to fit, never under 9 sp.
        val line = soon.lineIn(Lang.current.code)
        var lineSize by androidx.compose.runtime.remember(line, Lang.current) { androidx.compose.runtime.mutableFloatStateOf(11f) }
        Text(
            line, color = Color(0xFFBFA67A), fontSize = lineSize.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (it.hasVisualOverflow && lineSize > 9f) lineSize -= 0.5f },
        )
        val shape = RoundedCornerShape(12.dp)
        Box(
            Modifier.fillMaxWidth().height(34.dp).clip(shape).background(Color(0xFF1E1309)).border(1.dp, edge, shape),
            contentAlignment = Alignment.Center,
        ) { Text(com.teera.core.ComingSoon.SOON, color = Winter.Corner, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
    }
}

/** A small picture of a look: its wall, the rosette, a little table. */
@Composable
private fun ThemePreview(skin: Skin, modifier: Modifier, locked: Boolean = !skin.ready) {
    val (wall, accent, felt) = when (skin) {
        Skin.CLASSIC -> Triple(Color(0xFF4A2E16), Color(0xFFC4923F), Color(0xFF1F5C3A))
        Skin.WINTER -> Triple(Color(0xFF16233A), Winter.Ice, Winter.Felt)
        Skin.RAMADAN -> Triple(Color(0xFF2A1A3A), Winter.Corner, Color(0xFF3A2458))
    }
    Box(modifier.clip(RoundedCornerShape(12.dp))) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(wall, Color.Black.copy(alpha = 0.9f).compositeOver(wall))))
            val c = Offset(size.width / 2, size.height * 0.25f)
            drawCircle(Home3.Lapis, size.width * 0.17f, c)
            drawCircle(Winter.Corner, size.width * 0.17f, c, style = Stroke(1.5.dp.toPx()))
            drawAssyrianRosette(c, size.width * 0.14f)
            val tw = size.width * 0.66f
            val th = size.height * 0.36f
            val top = Offset((size.width - tw) / 2, size.height * 0.52f)
            drawRoundRect(accent, top - Offset(4f, 4f), Size(tw + 8f, th + 8f), CornerRadius(10f))
            drawRoundRect(felt, top, Size(tw, th), CornerRadius(8f))
            repeat(3) { i ->
                drawRoundRect(Color(0xFFF7F0E1), top + Offset(tw * (0.22f + i * 0.2f), th * 0.3f), Size(tw * 0.14f, th * 0.42f), CornerRadius(3f))
            }
            if (skin == Skin.WINTER) {
                val r = kotlin.random.Random(4)
                repeat(22) { drawCircle(Winter.Snow.copy(alpha = 0.75f), 1.2.dp.toPx(), Offset(r.nextFloat() * size.width, r.nextFloat() * size.height)) }
            }
            if (locked) drawRect(Color.Black.copy(alpha = 0.45f))
        }
        if (skin == Skin.WINTER) Box(Modifier.fillMaxWidth().padding(top = 0.dp).snowCap(6.dp, 6.dp).height(4.dp))
        if (locked) Icon(Icons.Rounded.Lock, contentDescription = null, tint = Winter.Corner, modifier = Modifier.align(Alignment.Center).size(28.dp))
    }
}

private fun Color.compositeOver(under: Color): Color {
    val a = alpha
    return Color(red * a + under.red * (1 - a), green * a + under.green * (1 - a), blue * a + under.blue * (1 - a), 1f)
}

// -- the season's page ---------------------------------------------------------

/**
 * One stop of the season's road as the page draws it: what to do, what it gives, how far
 * along, and whether it was taken. From the server's ticket, or the phone's own four stops
 * when there is no internet server.
 */
data class SeasonStop(
    val task: String,
    val reward: String,
    val have: Int,
    val target: Int,
    val claimed: Boolean,
    /** The server's step, to take it; null for the phone's own stops (nothing to take). */
    val step: com.teera.core.StepView? = null,
) {
    val reached: Boolean get() = have >= target
    /** Done: taken, or reached where there is nothing to take. */
    val done: Boolean get() = claimed || (step == null && reached)
}

/** The stops: the server's ticket when it sent one, else the phone's own road. */
fun seasonStops(progress: com.teera.app.SeasonProgress, ticket: com.teera.core.ProgressView?): List<SeasonStop> {
    val pass = ticket?.pass.orEmpty()
    if (pass.isNotEmpty() && ticket != null) return pass.map { s ->
        SeasonStop(
            task = s.words.ifBlank { com.teera.core.SeasonGoal.words(s.goal, s.at, ticket.nightName.ifBlank { "ليلة راس السنة" }) },
            reward = s.text, have = s.progress(ticket.seasonXp).coerceAtMost(s.at), target = s.at, claimed = s.claimed, step = s,
        )
    }
    val night = if (progress.newYearNight) 1 else 0
    return com.teera.app.rewardRoad(progress).mapIndexed { i, r ->
        val (have, target) = when (i) { 0 -> progress.played to 1; 1 -> progress.won to 10; 2 -> night to 1; else -> progress.won to 15 }
        SeasonStop(r.task, r.reward, have.coerceAtMost(target), target, claimed = false)
    }
}

/**
 * The winter season (item 6): the count to New Year's midnight, then «تذكرة الموسم», its stops
 * sideways a few at a time, each with what it asks, what it gives and a bar of how far along;
 * «شلون؟» swaps the stops for a few lines on how the ticket works. Nothing scrolls up and down.
 */
@Composable
fun WinterEventPage(
    progress: com.teera.app.SeasonProgress,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
    ticket: com.teera.core.ProgressView? = null,
    onTake: (com.teera.core.StepView) -> Unit = {},
    explainFirst: Boolean = false,
) {
    var now by remember { mutableLongStateOf(com.teera.app.nowMillis()) }
    var explain by remember { mutableStateOf(explainFirst) }
    LaunchedEffect(Unit) {
        // A test's clock runs on through every wait, so this would never let it rest.
        if (com.teera.app.testMode()) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(30_000)
            now = com.teera.app.nowMillis()
        }
    }
    val stops = seasonStops(progress, ticket)
    Box(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Winter.Navy, Winter.Night))).pointerInput(Unit) { detectTapGestures { } }.testTag("eventPage")) {
        FallingSnow(flakes = 40)
        Garland(Modifier.padding(top = 0.dp))
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 30.dp, bottom = NAV_HEIGHT)) {
            // Short screens (the 320 wide phone, phones on their side) get the one-line count.
            val roomy = maxHeight >= 560.dp
            val narrow = maxWidth < 300.dp
            // Room for words at the phone's text size: the 320 phone, or big text on a small phone.
            val wordsRoom = maxWidth / androidx.compose.ui.platform.LocalDensity.current.fontScale
            val cramped = wordsRoom < 300.dp
            // Big text on a small phone: every line counts, so the dates line goes (the count says it).
            val bigSmall = cramped && androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f && !roomy
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(42.dp).clip(CircleShape).background(Winter.Navy).border(1.5.dp, Winter.Ice, CircleShape)
                            .clickable(onClick = onBack).testTag("back"),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع", tint = Winter.IceLit) }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("موسم الشتاء", color = Winter.Snow, fontSize = if (roomy) 26.sp else 22.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp)
                        if (!bigSmall) Text(if (cramped) "لحد 20 كانون الثاني" else "20 كانون الأول إلى 20 كانون الثاني", color = Winter.IceText, fontSize = 13.sp, maxLines = 1)
                    }
                    Spacer(Modifier.width(42.dp))
                }
                Spacer(Modifier.height(if (roomy) 14.dp else 6.dp))
                Countdown(now, roomy, narrow = narrow || cramped)
                Spacer(Modifier.height(if (roomy) 16.dp else 8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("تذكرة الموسم", color = Winter.Snow, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    val reached = stops.count { it.claimed || it.reached }
                    Text(
                        if (cramped) "$reached من ${stops.size}" else "وصلت $reached من ${stops.size}",
                        color = Color(0xFFFFE9A8), fontSize = 12.5.sp, maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Winter.Night.copy(alpha = 0.7f))
                            .border(1.dp, Winter.Ice.copy(alpha = 0.45f), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 2.dp)
                            .testTag("ticketCount"),
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (explain) (if (cramped) "✕" else "الجوائز") else (if (cramped) "؟" else "شلون؟"),
                        color = Winter.IceLit, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).border(1.dp, Winter.Ice, RoundedCornerShape(12.dp))
                            .clickable { explain = !explain }.padding(horizontal = 10.dp, vertical = 4.dp).testTag("ticketHow"),
                    )
                }
                if (explain) TicketExplain(ticket, Modifier.fillMaxWidth().weight(1f), short = cramped)
                else RewardRoad(stops, onTake, Modifier.fillMaxWidth().weight(1f), oneLinePrize = cramped && androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f)
                GoldSlab(Modifier.fillMaxWidth().height(if (roomy) 58.dp else 52.dp).snowCap().testTag("eventPlay"), onClick = onPlay) {
                    Text("العب هسه وكمّل الطريق", color = Home3.GoldInk, fontSize = if (roomy) 19.sp else 17.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun Countdown(now: Long, roomy: Boolean, narrow: Boolean = false) {
    val (days, hours, minutes) = WinterSeason.countdown(now)
    val past = now >= WinterSeason.NEW_YEAR
    val shape = RoundedCornerShape(if (roomy) 20.dp else 16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(8.dp, shape)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF2B4C9B), Home3.Lapis)))
            .border(1.5.dp, Winter.Ice, shape)
            .padding(horizontal = 12.dp, vertical = if (roomy) 14.dp else 8.dp)
            .testTag("countdown"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (past) {
            Text("سنة حلوة! 🎆 الجوائز لحد 20 كانون الثاني", color = Winter.IceLit, fontSize = 14.sp, textAlign = TextAlign.Center)
            return@Column
        }
        if (!roomy && narrow) {
            // The narrowest phones (320 wide): one line of words, the numbers in gold.
            val words = androidx.compose.ui.text.buildAnnotatedString {
                append("راس السنة بعد ")
                val gold = androidx.compose.ui.text.SpanStyle(color = Color(0xFFFFE9A8), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                withStyle(gold) { append("$days") }; append(" يوم و")
                withStyle(gold) { append("$hours") }; append(" ساعة")
            }
            Text(words, color = Winter.IceLit, fontSize = 13.sp, maxLines = 1, textAlign = TextAlign.Center)
            return@Column
        }
        if (!roomy) {
            // One line: the words, then the three numbers small.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("باقي على راس السنة", color = Winter.IceLit, fontSize = 13.sp, maxLines = 1)
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf(days to "يوم", hours to "س", minutes to "د").forEach { (v, l) ->
                            Row(
                                Modifier.clip(RoundedCornerShape(8.dp)).background(Winter.Night).border(1.dp, Winter.Ice.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                Text(v.toString().padStart(2, '0'), color = Color(0xFFFFE9A8), fontSize = 18.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp)
                                Text(" $l", color = Winter.IceText, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
            return@Column
        }
        Text("باقي على راس السنة", color = Winter.IceLit, fontSize = 14.sp)
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(days to "يوم", hours to "ساعة", minutes to "دقيقة").forEach { (v, l) ->
                    Column(
                        Modifier.width(62.dp).clip(RoundedCornerShape(12.dp)).background(Winter.Night)
                            .border(1.dp, Winter.Ice.copy(alpha = 0.4f), RoundedCornerShape(12.dp)).padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(v.toString().padStart(2, '0'), color = Color(0xFFFFE9A8), fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp)
                        Text(l, color = Winter.IceText, fontSize = 11.sp)
                    }
                }
            }
        }
        Text(
            "اللي يلعب ليلة راس السنة ياخذ إطار راس السنة",
            color = Winter.IceLit, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/** «شلون؟»: how the ticket works, in a few short lines, in the stops' place. */
@Composable
private fun TicketExplain(ticket: com.teera.core.ProgressView?, modifier: Modifier, short: Boolean = false) {
    val night = ticket?.nightName?.ifBlank { null } ?: "ليلة راس السنة"
    // Small screens (and big text) get the same in four lines.
    val lines = if (short) listOf(
        "🎯" to "كل محطة إلها شغلة، والشريط يبين وين وصلت.",
        "🎁" to "توصل للرقم؟ دوس «خذ» وتجيك الجايزة.",
        "📱" to "يحسب لعبك ويا ناس والبوتات، من أي جهاز.",
        "🎆" to "$night: من 8 بالليل لـ 4 الصبح.",
    ) else listOf(
        "🎟️" to "التذكرة مجانية للكل، وتخلص ب20 كانون الثاني.",
        "🎯" to "كل محطة إلها شغلة: العب، اربح، أو العب بأيام مختلفة.",
        "📊" to "الشريط تحت كل جايزة يبين وين وصلت.",
        "🎁" to "توصل للرقم؟ دوس «خذ» وتجيك الجايزة.",
        "📱" to "يحسب لعبك ويا ناس وويا البوتات، من أي جهاز.",
        "🎆" to "$night: من 8 بالليل لـ 4 الصبح بتوقيت بغداد.",
    )
    Column(modifier.padding(vertical = 10.dp).testTag("ticketExplain"), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
        lines.forEach { (mark, line) ->
            Row(Modifier.testTag("how-line"), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(mark, fontSize = 14.sp)
                Text(line, color = Winter.IceLit, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
    }
}

/**
 * The stops sideways, as many to a page as fit (three on a phone, more on wide screens), with
 * the arrows and dots well under them. Opens on the first stop still to reach or take.
 */
@Composable
private fun RewardRoad(stops: List<SeasonStop>, onTake: (com.teera.core.StepView) -> Unit, modifier: Modifier, oneLinePrize: Boolean = false) {
    BoxWithConstraints(modifier.testTag("road")) {
        val perPage = (maxWidth / 116.dp).toInt().coerceIn(3, 6)
        // Little height (the 320 wide phone): smaller circles, one line for the prize.
        val tight = maxHeight < 250.dp
        // Much room (a tablet, a big phone standing): bigger stops, so the page is not empty.
        val large = maxHeight >= 400.dp && maxWidth >= 560.dp
        // A tall tablet takes two rows of stops a page, so the ticket fills its page.
        val rows = if (large && maxHeight >= 600.dp) 2 else 1
        val pages = stops.chunked(perPage * rows)
        val current = stops.indexOfFirst { !it.done }.let { if (it < 0) stops.lastIndex else it }
        val state = rememberPagerState(initialPage = (current / (perPage * rows)).coerceAtLeast(0)) { pages.size }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            HorizontalPager(state, Modifier.fillMaxWidth().padding(top = if (tight) 4.dp else 10.dp)) { page ->
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(28.dp)) {
                    pages[page].chunked(perPage).forEachIndexed { r, line ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Top) {
                            line.forEachIndexed { i, stop ->
                                val index = page * perPage * rows + r * perPage + i
                                RoadStop(stop, number = index + 1, now = index == current && !stop.done, tight = tight, large = large, prizeLines = if (oneLinePrize && tight) 1 else 2, onTake = onTake, modifier = Modifier.weight(1f))
                            }
                            repeat(perPage - line.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            // Clear room between the stops and the switcher (Ali, 20 Dec).
            Spacer(Modifier.height(if (tight) 8.dp else 16.dp))
            PageDots(state)
        }
    }
}

@Composable
private fun RoadStop(stop: SeasonStop, number: Int, now: Boolean, tight: Boolean, large: Boolean, prizeLines: Int, onTake: (com.teera.core.StepView) -> Unit, modifier: Modifier) {
    val canTake = stop.step != null && stop.reached && !stop.claimed
    Column(modifier.padding(horizontal = 3.dp).testTag("stop-$number"), horizontalAlignment = Alignment.CenterHorizontally) {
        val size = when {
            tight -> if (now || canTake) 44.dp else 40.dp
            large -> if (now || canTake) 80.dp else 70.dp
            else -> if (now || canTake) 58.dp else 50.dp
        }
        val fill = when {
            stop.done -> Brush.radialGradient(listOf(Color.White, Winter.Ice, Color(0xFF3D6FB8)))
            now || canTake -> Brush.radialGradient(listOf(Home3.GoldTop, Color(0xFFE8C06A), Home3.GoldDeep))
            else -> Brush.linearGradient(listOf(Winter.Navy, Winter.Navy))
        }
        Box(Modifier.height(if (tight) 48.dp else if (large) 86.dp else 62.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(size).shadow(if (now || canTake) 12.dp else 4.dp, CircleShape).clip(CircleShape).background(fill)
                    .border(2.dp, if (now || canTake) Color(0xFFFFD36B) else Winter.Ice, CircleShape)
                    .then(if (canTake) Modifier.clickable { stop.step?.let(onTake) } else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    when { stop.done -> "✓"; canTake -> "🎁"; else -> "$number" },
                    color = if (stop.done || now || canTake) Winter.Night else Winter.IceText, fontSize = if (tight) 18.sp else if (large) 28.sp else 21.sp, fontWeight = FontWeight.Bold,
                )
            }
        }
        Text(stop.task, color = Winter.Snow, fontSize = if (large) 16.sp else 12.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, lineHeight = if (large) 21.sp else 16.sp, modifier = Modifier.padding(top = 4.dp))
        Text(
            stop.reward, color = if (now || canTake) Color(0xFFFFE9A8) else Winter.IceText, fontSize = if (large) 14.sp else 11.sp, textAlign = TextAlign.Center,
            maxLines = prizeLines, overflow = TextOverflow.Ellipsis, lineHeight = if (large) 19.sp else 14.sp,
        )
        Spacer(Modifier.height(5.dp))
        when {
            stop.claimed -> Text("أخذتها ✓", color = Color(0xFF8DE8A8), fontSize = if (large) 14.sp else 11.sp, fontWeight = FontWeight.Bold)
            canTake -> Box(
                Modifier.clip(RoundedCornerShape(10.dp)).background(Brush.verticalGradient(listOf(Home3.GoldTop, Home3.GoldDeep)))
                    .clickable { stop.step?.let(onTake) }.padding(horizontal = if (large) 20.dp else 14.dp, vertical = if (large) 6.dp else 3.dp).testTag("take-$number"),
                contentAlignment = Alignment.Center,
            ) { Text("خذ", color = Home3.GoldInk, fontSize = if (large) 16.sp else 13.sp, fontWeight = FontWeight.Bold) }
            stop.done -> Text("وصلتها ✓", color = Color(0xFF8DE8A8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            else -> Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                StepBar(stop.have, stop.target, Modifier.fillMaxWidth(), track = Winter.Night, fill = Color(0xFFE8C06A))
                Text(ofWords(stop.have, stop.target), color = Winter.IceText, fontSize = if (large) 13.sp else 10.5.sp, maxLines = 1)
            }
        }
    }
}

/** The banner's line on the home while the season is on: the count, and how far along. */
fun seasonBanner(now: Long): String {
    val (d, h, _) = WinterSeason.countdown(now)
    return if (now < WinterSeason.NEW_YEAR) if (d > 0) "راس السنة بعد $d يوم" else "راس السنة بعد $h ساعة" else "الجوائز لحد 20 كانون الثاني"
}
