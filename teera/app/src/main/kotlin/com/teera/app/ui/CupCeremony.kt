package com.teera.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.Felt
import com.teera.app.ui.theme.Messiri
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.launch

/*
 * Item 29: the cup ceremony after a whole match (never mid-game). Each cup won in the match
 * gets its own page: the cup rises, gold leaf flies, its name in Ruq'ah, then «شارك» and
 * «كمّل». Three looks are drawn here for Ali to pick from (samples, 26 Dec):
 *   CAFE   the café table, dimmed, the cup rising in the lamp's light over the 8-petal rosette
 *   FELT   the cup on the green felt, the bones falling round it into a ring
 *   SPIN   the cup turns like a coin and shows the player's name engraved on its back
 * The cup is the game's own (PublicProfile's Cup shape), lit in its metal.
 */

/** The metal a cup is cast in: bronze, silver and gold are the training cups' colours. */
enum class CupMetal(val lit: Color, val mid: Color, val deep: Color, val word: String) {
    BRONZE(Color(0xFFF2C48F), Color(0xFFCD8B4E), Color(0xFF7E4A22), "برونز"),
    SILVER(Color(0xFFF4F6F9), Color(0xFFC9CED6), Color(0xFF7D8592), "فضة"),
    GOLD(Color(0xFFFFF0C2), Color(0xFFEBC56E), Color(0xFFA67C2E), "ذهب"),
}

/** One cup to celebrate: its metal, its name, the line under it, and how many the player has now. */
data class CupAward(
    val metal: CupMetal,
    val title: String,
    val line: String,
    val count: Int = 1,
    /** Words for the share's caption. */
    val shareWords: String = "",
)

enum class CeremonyLook { CAFE, FELT, SPIN }

/** How long one cup's page takes to play through, in seconds (a tap jumps to the end). */
const val CEREMONY_SECONDS = 3.2f

/** Where the cup's middle sits, as a share of the screen's height, and its size, of the narrow side. */
private const val CUP_Y = 0.33f
private const val CUP_SIZE = 0.46f

private fun ease(t: Float) = 1f - (1f - t) * (1f - t) * (1f - t)
private fun back(t: Float): Float { val c = 1.9f; val x = t - 1f; return 1f + (c + 1f) * x * x * x + c * x * x }
private fun span(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)

/**
 * The ceremony over everything. [awards] are shown one page each; [at] fixes the clock (seconds
 * into the current page) for pictures, otherwise it plays by itself and a tap jumps to the end.
 */
@Composable
fun CupCeremony(
    awards: List<CupAward>,
    look: CeremonyLook,
    playerName: String,
    onShare: (CupAward) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    page: Int? = null,
    at: Float? = null,
) {
    if (awards.isEmpty()) return
    var shown by remember { mutableIntStateOf(0) }
    val index = (page ?: shown).coerceIn(0, awards.lastIndex)
    val award = awards[index]
    val clock = remember(index) { Animatable(0f) }
    LaunchedEffect(index, at) {
        if (at == null) clock.animateTo(CEREMONY_SECONDS, tween((CEREMONY_SECONDS * 1000).toInt(), easing = LinearEasing))
    }
    val t = at ?: clock.value
    val finished = t >= CEREMONY_SECONDS - 0.01f
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    Box(
        modifier
            .fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                if (!finished) scope.launch { clock.snapTo(CEREMONY_SECONDS) }
            }
            .testTag("cup-ceremony"),
    ) {
        when (look) {
            CeremonyLook.CAFE -> CafeStage(award, t)
            CeremonyLook.FELT -> FeltStage(award, t, index)
            CeremonyLook.SPIN -> SpinStage(award, t, playerName)
        }
        CeremonyWords(
            award = award,
            t = t,
            look = look,
            index = index,
            total = awards.size,
            onShare = { onShare(award) },
            onNext = { if (index < awards.lastIndex) shown = index + 1 else onDone() },
        )
    }
}

// -- the three looks ------------------------------------------------------------------------

/** The café table, dim, the lamp over the cup and the 8-petal rosette turning slowly behind it. */
@Composable
private fun CafeStage(award: CupAward, t: Float) {
    CafeTable { }
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Color.Black.copy(alpha = 0.62f * span(t, 0f, 0.35f)))
        val c = Offset(size.width / 2f, size.height * CUP_Y)
        val cupH = size.minDimension * CUP_SIZE
        val glow = span(t, 0.5f, 1.3f)
        drawCircle(
            Brush.radialGradient(listOf(Color(0x66FFC46B), Color(0x1AFFC46B), Color.Transparent), center = c, radius = cupH * 0.9f),
            cupH * 0.9f, c, alpha = glow,
        )
        rotate(t * 9f, c) { drawRosette(c, radius = cupH * 0.6f, alpha = 0.10f * glow) }
        val rise = back(span(t, 0.2f, 1.05f))
        val y = c.y + (1f - rise) * size.height * 0.45f
        val s = 0.45f + 0.55f * rise
        scale(s, s, Offset(c.x, y)) { drawCup(award.metal, Offset(c.x, y), cupH, shine = span(t, 1.0f, 1.8f)) }
        goldLeaf(t - 0.9f, Offset(c.x, c.y - cupH * 0.1f), seed = award.title.hashCode())
    }
}

/** The green felt in its gold frame; six bones fall and settle in a ring round the cup. */
@Composable
private fun FeltStage(award: CupAward, t: Float, index: Int) {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.radialGradient(listOf(Felt.TableLight, Felt.Table, Felt.Deep), center = Offset(size.width / 2f, size.height * 0.38f), radius = size.maxDimension * 0.7f))
        drawWeave()
        drawFrame(inset = 14f)
        drawRect(Color.Black.copy(alpha = 0.25f * span(t, 0f, 0.4f)))
        val c = Offset(size.width / 2f, size.height * CUP_Y)
        val cupH = size.minDimension * CUP_SIZE * 0.87f
        val ring = cupH * 0.92f
        // The bones of the ring: each falls from above, turning, and lands on its place.
        val faces = listOf(6 to 6, 0 to 1, 5 to 5, 3 to 4, 4 to 4, 1 to 2, 2 to 2, 6 to 3)
        val n = 8
        for (i in 0 until n) {
            val angle = (i * 360f / n + 22.5f) * PI.toFloat() / 180f
            val home = Offset(c.x + cos(angle) * ring, c.y + sin(angle) * ring * 0.92f)
            val p = ease(span(t, 0.15f + i * 0.07f, 0.75f + i * 0.07f))
            val from = Offset(home.x + (if (i % 2 == 0) -1 else 1) * size.width * 0.15f, -size.height * 0.15f)
            val at = Offset(from.x + (home.x - from.x) * p, from.y + (home.y - from.y) * p)
            val turn = (1f - p) * 260f + (i * 360f / n + 112.5f)
            val w = cupH * 0.17f
            val (a, b) = faces[(i + index) % faces.size]
            drawDominoAt(a, b, at, w * 2f, w, rotationDegrees = turn)
        }
        val rise = back(span(t, 0.9f, 1.6f))
        scale(0.2f + 0.8f * rise, 0.2f + 0.8f * rise, c) {
            drawOval(Color.Black.copy(alpha = 0.3f), Offset(c.x - cupH * 0.28f, c.y + cupH * 0.40f), Size(cupH * 0.56f, cupH * 0.08f))
            drawCup(award.metal, c, cupH, shine = span(t, 1.4f, 2.2f))
        }
        goldLeaf(t - 1.3f, c, seed = award.title.hashCode())
    }
}

/** Walnut, and the cup turning like a coin: its back shows the player's name and the day. */
@Composable
private fun SpinStage(award: CupAward, t: Float, playerName: String) {
    val measurer = rememberTextMeasurer()
    WalnutRoom { }
    Canvas(Modifier.fillMaxSize()) {
        val c = Offset(size.width / 2f, size.height * CUP_Y)
        val cupH = size.minDimension * CUP_SIZE
        drawCircle(
            Brush.radialGradient(listOf(Color(0x55FFC46B), Color.Transparent), center = c, radius = cupH * 1.2f),
            cupH * 1.2f, c, alpha = span(t, 0f, 0.6f),
        )
        val rise = ease(span(t, 0f, 0.5f))
        // Two turns, slowing to a stop face on; its back (the name) passes twice.
        val turn = ease(span(t, 0.35f, 2.1f)) * 720f
        val face = cos(turn * PI.toFloat() / 180f)
        val y = c.y + (1f - rise) * size.height * 0.2f
        scale(abs(face).coerceAtLeast(0.04f), 1f, Offset(c.x, y)) {
            drawCup(award.metal, Offset(c.x, y), cupH, shine = if (face > 0) span(t, 1.9f, 2.6f) else 0f, back = face < 0)
            if (face < 0) engraving(measurer, playerName, Offset(c.x, y), cupH, award.metal)
        }
        drawOval(Color.Black.copy(alpha = 0.3f), Offset(c.x - cupH * 0.28f, c.y + cupH * 0.40f), Size(cupH * 0.56f, cupH * 0.08f))
        goldLeaf(t - 1.3f, c, seed = award.title.hashCode())
    }
}

// -- the words and buttons ------------------------------------------------------------------

@Composable
private fun CeremonyWords(award: CupAward, t: Float, look: CeremonyLook, index: Int, total: Int, onShare: () -> Unit, onNext: () -> Unit) {
    val start = when (look) { CeremonyLook.CAFE -> 1.0f; CeremonyLook.FELT -> 1.5f; CeremonyLook.SPIN -> 2.0f }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val short = maxHeight < 640.dp
        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp).padding(top = maxHeight * CUP_Y + minOf(maxWidth, maxHeight) * CUP_SIZE * (if (look == CeremonyLook.FELT) 0.82f else 0.5f) + 26.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val a1 = span(t, start, start + 0.4f)
            Box(Modifier.alpha(a1).graphicsLayer { translationY = (1f - a1) * 30f }) {
                MetalTitle(award.title, award.metal, if (short) 40.sp else 48.sp)
            }
            Spacer(Modifier.height(4.dp))
            val a2 = span(t, start + 0.35f, start + 0.75f)
            Text(
                award.line,
                color = Felt.Parchment,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                maxLines = 2,
                modifier = Modifier.alpha(a2),
            )
            if (award.count > 1) {
                Text(
                    "صار عندك ${award.count}",
                    color = Felt.GoldLit,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.alpha(a2).padding(top = 2.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            val a3 = span(t, start + 0.8f, start + 1.15f)
            Column(Modifier.alpha(a3).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (total > 1) PageDots(index, total)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GoldSlab(Modifier.weight(1f).height(54.dp).testTag("cup-share"), onClick = onShare) {
                        Text("شارك الكاس", color = Home3.GoldInk, style = MaterialTheme.typography.titleMedium)
                    }
                    BrassButton(
                        if (index < total - 1) "الكاس الجاي" else "كمّل",
                        onClick = onNext,
                        modifier = Modifier.weight(1f).padding(bottom = 5.dp).testTag("cup-next"),
                    )
                }
            }
        }
    }
}

/** The cup's name in Ruq'ah, cast in its own metal, with a dark copy under it as a shadow. */
@Composable
private fun MetalTitle(text: String, metal: CupMetal, size: androidx.compose.ui.unit.TextUnit) {
    val style = MaterialTheme.typography.displayLarge.copy(fontSize = size, lineHeight = size * 1.15f, textAlign = TextAlign.Center)
    Box(contentAlignment = Alignment.Center) {
        Text(text, style = style, color = Color(0xFF2E1C0C), modifier = Modifier.padding(top = 3.dp), maxLines = 1)
        Text(text, style = style.copy(brush = Brush.verticalGradient(listOf(metal.lit, metal.mid, metal.deep))), maxLines = 1)
    }
}

/** Where the player is among several cups: a gold dot for each, the current one long. */
@Composable
private fun PageDots(index: Int, total: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(total) { i ->
            Box(
                Modifier
                    .height(8.dp)
                    .width(if (i == index) 22.dp else 8.dp)
                    .clip(CircleShape)
                    .background(if (i == index) Felt.Brass else Felt.Brass.copy(alpha = 0.35f)),
            )
        }
    }
}

// -- drawing --------------------------------------------------------------------------------

/**
 * The game's cup (PublicProfile's shape: bowl, two handles, stem and foot), [height] tall with
 * its middle at [centre], cast in [metal]. [shine] runs a light across the bowl once (0..1).
 */
fun DrawScope.drawCup(metal: CupMetal, centre: Offset, height: Float, shine: Float = 0f, back: Boolean = false) {
    val w = height
    val h = height
    val left = centre.x - w / 2f
    val top = centre.y - h / 2f
    fun p(x: Float, y: Float) = Offset(left + w * x, top + h * y)
    val body = Brush.horizontalGradient(
        0f to metal.deep, 0.3f to metal.mid, 0.45f to metal.lit, 0.62f to metal.mid, 1f to metal.deep,
        startX = left + w * 0.2f, endX = left + w * 0.8f,
    )
    val ink = Color(0xFF2E1C0C).copy(alpha = 0.55f)
    val stroke = (h * 0.012f).coerceAtLeast(1f)
    // Handles first, so the bowl sits over their ends.
    val handle = Stroke(w * 0.05f)
    drawArc(metal.deep, 90f, 180f, false, topLeft = p(0.06f, 0.16f), size = Size(w * 0.28f, h * 0.26f), style = handle)
    drawArc(metal.deep, -90f, 180f, false, topLeft = p(0.66f, 0.16f), size = Size(w * 0.28f, h * 0.26f), style = handle)
    drawArc(metal.mid, 120f, 120f, false, topLeft = p(0.075f, 0.175f), size = Size(w * 0.25f, h * 0.23f), style = Stroke(w * 0.018f))
    drawArc(metal.mid, -60f, 120f, false, topLeft = p(0.675f, 0.175f), size = Size(w * 0.25f, h * 0.23f), style = Stroke(w * 0.018f))
    val bowl = Path().apply {
        moveTo(p(0.2f, 0.1f).x, p(0.2f, 0.1f).y); lineTo(p(0.8f, 0.1f).x, p(0.8f, 0.1f).y)
        quadraticBezierTo(p(0.78f, 0.6f).x, p(0.78f, 0.6f).y, p(0.5f, 0.62f).x, p(0.5f, 0.62f).y)
        quadraticBezierTo(p(0.22f, 0.6f).x, p(0.22f, 0.6f).y, p(0.2f, 0.1f).x, p(0.2f, 0.1f).y)
        close()
    }
    drawPath(bowl, body)
    drawPath(bowl, ink, style = Stroke(stroke))
    // The rim: a lit lip across the top.
    drawRoundRect(metal.lit, p(0.18f, 0.075f), Size(w * 0.64f, h * 0.05f), CornerRadius(h * 0.025f))
    drawRoundRect(ink, p(0.18f, 0.075f), Size(w * 0.64f, h * 0.05f), CornerRadius(h * 0.025f), style = Stroke(stroke))
    // Stem and foot.
    drawRect(Brush.horizontalGradient(listOf(metal.deep, metal.lit, metal.deep), startX = left + w * 0.45f, endX = left + w * 0.55f), p(0.45f, 0.6f), Size(w * 0.1f, h * 0.2f))
    drawRoundRect(Brush.horizontalGradient(listOf(metal.deep, metal.mid, metal.lit, metal.mid, metal.deep), startX = left + w * 0.28f, endX = left + w * 0.72f), p(0.28f, 0.8f), Size(w * 0.44f, h * 0.12f), CornerRadius(w * 0.04f))
    drawRoundRect(ink, p(0.28f, 0.8f), Size(w * 0.44f, h * 0.12f), CornerRadius(w * 0.04f), style = Stroke(stroke))
    // The 8-petal rosette pressed into the bowl's front (not on its back, where the name goes).
    if (!back) drawRosette(p(0.5f, 0.32f), radius = h * 0.085f, alpha = 0.9f)
    // A band of light passing once across the bowl.
    if (shine in 0.01f..0.99f) {
        val x = left + w * (0.1f + shine * 0.8f)
        clipPath(bowl) {
            drawRect(
                Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.7f), Color.Transparent), startX = x - w * 0.08f, endX = x + w * 0.08f),
                Offset(x - w * 0.08f, top), Size(w * 0.16f, h),
            )
        }
    }
}

/** The player's name and the day, engraved on the bowl's back. */
private fun DrawScope.engraving(measurer: TextMeasurer, name: String, centre: Offset, height: Float, metal: CupMetal) {
    val style = TextStyle(fontFamily = Messiri, fontWeight = FontWeight.Bold, fontSize = (height * 0.075f / density).sp, textAlign = TextAlign.Center)
    val layout = measurer.measure(tr(name), style = style, constraints = androidx.compose.ui.unit.Constraints.fixedWidth((height * 0.5f).toInt()), maxLines = 1)
    val at = Offset(centre.x - layout.size.width / 2f, centre.y - height * 0.22f)
    drawText(layout, Color.White.copy(alpha = 0.45f), at + Offset(0f, 1.5f))
    drawText(layout, metal.deep, at)
}

/** Gold leaf thrown up from [origin] and falling back, [t] seconds after it was thrown. */
private fun DrawScope.goldLeaf(t: Float, origin: Offset, seed: Int) {
    if (t <= 0f || t >= 1.8f) return
    val p = t / 1.8f
    val rng = Random(seed * 7919 + 11)
    val reach = size.minDimension * 0.62f
    repeat(52) {
        val angle = rng.nextFloat() * 360f
        val speed = 0.35f + rng.nextFloat() * 0.65f
        val shade = rng.nextFloat()
        val radians = angle * PI.toFloat() / 180f
        val distance = reach * speed * (1f - (1f - p) * (1f - p))
        val fall = size.height * 0.28f * p * p
        val at = Offset(origin.x + cos(radians) * distance, origin.y + sin(radians) * distance * 0.75f + fall)
        val colour = if (shade > 0.5f) Felt.GoldLit else Felt.Brass
        val s = 3.5f * density / 2f + shade * 5f * density / 2f
        rotate(angle + p * 540f * (shade - 0.5f), at) {
            drawRect(colour.copy(alpha = (1f - p).coerceIn(0f, 1f)), Offset(at.x - s, at.y - s / 2f), Size(s * 2f, s))
        }
    }
}

/** A sample of the cups the game gives, for pictures and for the admin's preview. */
object CupSamples {
    val trainingGold = CupAward(CupMetal.GOLD, "كاس الذهب", "عشر انتصارات على البوتات الصعبين", count = 2)
    val trainingSilver = CupAward(CupMetal.SILVER, "كاس الفضة", "عشر انتصارات على البوتات العاديين")
    val trainingBronze = CupAward(CupMetal.BRONZE, "كاس البرونز", "عشر انتصارات على البوتات السهلين")
    val weekly = CupAward(CupMetal.GOLD, "بطل الأسبوع", "فزت ببطولة الأسبوع ويا حمزة · 500 دينار")
    val days = CupAward(CupMetal.GOLD, "كاس الأيام", "سبعة أيام ورا بعض بطيرة", count = 3)
}
