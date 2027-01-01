package com.teera.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Hookah smoke drifting over the felt, from somebody behind the player: one soft breath now
 * and then, and one every time the café's hookah bubbles. Drawn on the felt under the bones
 * and the players, and see-through, so it never hides anything. It comes with the café's
 * sounds, like the tea glass and the coffee cup: with those turned off, the air is clear.
 */
@Composable
fun BoxScope.TableSmoke(on: Boolean) {
    if (!on) return
    val still = CafeSmoke.still
    if (still != null) {
        Canvas(Modifier.matchParentSize()) { drawBreath(still) }
        return
    }
    val breath = remember { Animatable(1f) }
    val hookah = CafeSmoke.puffs
    // Bubbling heard before this table opened sends nothing up here.
    val heardBefore = remember { hookah }
    LaunchedEffect(Unit) {
        // The first breath soon after sitting down, then every while.
        delay(Random.nextLong(SMOKE_FIRST_MIN_MS, SMOKE_FIRST_MAX_MS))
        while (isActive) {
            if (!breath.isRunning) {
                breath.snapTo(0f)
                breath.animateTo(1f, tween(SMOKE_BREATH_MS, easing = LinearEasing))
            }
            delay(Random.nextLong(SMOKE_GAP_MIN_MS, SMOKE_GAP_MAX_MS))
        }
    }
    // The hookah's bubbling in the café sounds: a breath goes up with it.
    LaunchedEffect(hookah) {
        if (hookah == heardBefore || breath.isRunning) return@LaunchedEffect
        delay(SMOKE_AFTER_BUBBLES_MS)
        breath.snapTo(0f)
        breath.animateTo(1f, tween(SMOKE_BREATH_MS, easing = LinearEasing))
    }
    // Read while drawing, so a moving breath only redraws the smoke, never the table.
    Canvas(Modifier.matchParentSize()) {
        val p = breath.value
        if (p < 1f) drawBreath(p)
    }
}

/** Tells the table when the café's hookah bubbles, so its smoke rises with the sound. */
object CafeSmoke {
    var puffs by mutableIntStateOf(0)
        private set

    /** For the render tests only: the breath held still at this point (0 to 1). */
    var still: Float? by mutableStateOf<Float?>(null)

    fun bubbled() { puffs++ }
}

/**
 * One breath of smoke at [p] (0 to 1): a stream of small soft puffs leaving the corner,
 * each one rising, slowing, curling, spreading and thinning out until it is gone.
 */
private fun DrawScope.drawBreath(p: Float) {
    val w = size.width
    val h = size.height
    // On a wide table the puffs keep a phone's size, so the smoke stays a thin trail, not a fog.
    val unit = minOf(w, h * 0.9f)
    // From behind the player, between the turn line and the cup in the corner, never out of the cup.
    val fromX = w * 0.64f
    val rise = h * 0.70f
    for (i in 0 until SMOKE_PUFFS) {
        val born = i * SMOKE_EXHALE / SMOKE_PUFFS
        val age = (p - born) / SMOKE_LIFE
        if (age <= 0f || age >= 1f) continue
        // Fast out of the mouth, slower as it climbs.
        val up = 1f - (1f - age) * (1f - age)
        val curl = sin(age * 3.4f + i * 0.9f) * unit * 0.035f * (0.25f + age)
        val x = fromX + unit * 0.16f * up + curl
        val y = h * 1.04f - rise * up
        val r = unit * (0.03f + 0.12f * age) * (0.85f + (i % 3) * 0.12f)
        // In softly, then thinner and thinner as it spreads.
        val fadeIn = (age / 0.18f).coerceAtMost(1f)
        val a = SMOKE_ALPHA * fadeIn * (1f - age).pow(1.3f)
        if (a <= 0.003f) continue
        val c = Offset(x, y)
        drawCircle(
            Brush.radialGradient(
                0f to SmokeWhite.copy(alpha = a),
                0.45f to SmokeWhite.copy(alpha = a * 0.55f),
                1f to Color.Transparent,
                center = c,
                radius = r,
            ),
            radius = r,
            center = c,
        )
    }
}

private val SmokeWhite = Color(0xFFEDE8DE)

/** How many little puffs make one breath, and how strong each is at its thickest. */
private const val SMOKE_PUFFS = 28
private const val SMOKE_ALPHA = 0.11f

/** The share of the breath spent breathing out, and how long each puff lives, of the whole. */
private const val SMOKE_EXHALE = 0.32f
private const val SMOKE_LIFE = 0.68f

private const val SMOKE_BREATH_MS = 9_000
private const val SMOKE_AFTER_BUBBLES_MS = 600L
private const val SMOKE_FIRST_MIN_MS = 4_000L
private const val SMOKE_FIRST_MAX_MS = 9_000L
private const val SMOKE_GAP_MIN_MS = 18_000L
private const val SMOKE_GAP_MAX_MS = 30_000L

/** A glass of tea on its saucer, set on the wood beside the table, never on the felt. */
@Composable
fun TeaGlass(modifier: Modifier = Modifier) {
    Canvas(modifier.size(40.dp, 47.dp)) { teaGlass() }
}

/** A small cup of coffee, set on the wood beside the table. */
@Composable
fun CoffeeCup(modifier: Modifier = Modifier) {
    Canvas(modifier.size(46.dp, 37.dp)) { coffeeCup() }
}

private val Saucer = Color(0xFFEDE6D6)
private val SaucerRim = Color(0xFFB8955A)
private val Tea = Color(0xFFB4431C)
private val Glass = Color(0x2EFFFFFF)
private val Coffee = Color(0xFF3B2414)
private val CupWhite = Color(0xFFF4EFE4)

/** An istikan: the waisted glass, dark red tea, a little spoon, on a white saucer. */
private fun DrawScope.teaGlass() {
    val w = size.width
    val h = size.height
    drawOval(Color(0x33000000), Offset(w * 0.02f, h * 0.76f), Size(w * 0.98f, h * 0.24f))
    drawOval(Saucer, Offset(0f, h * 0.72f), Size(w, h * 0.24f))
    drawOval(SaucerRim, Offset(0f, h * 0.72f), Size(w, h * 0.24f), style = Stroke(1.5f))

    // The glass narrows at its waist and opens again at the lip.
    val glass = Path().apply {
        moveTo(w * 0.22f, h * 0.06f)
        cubicTo(w * 0.26f, h * 0.32f, w * 0.38f, h * 0.38f, w * 0.34f, h * 0.56f)
        cubicTo(w * 0.30f, h * 0.70f, w * 0.30f, h * 0.80f, w * 0.34f, h * 0.84f)
        lineTo(w * 0.66f, h * 0.84f)
        cubicTo(w * 0.70f, h * 0.80f, w * 0.70f, h * 0.70f, w * 0.66f, h * 0.56f)
        cubicTo(w * 0.62f, h * 0.38f, w * 0.74f, h * 0.32f, w * 0.78f, h * 0.06f)
        close()
    }
    val tea = Path().apply {
        moveTo(w * 0.25f, h * 0.18f)
        cubicTo(w * 0.28f, h * 0.34f, w * 0.38f, h * 0.38f, w * 0.34f, h * 0.56f)
        cubicTo(w * 0.30f, h * 0.70f, w * 0.30f, h * 0.80f, w * 0.34f, h * 0.84f)
        lineTo(w * 0.66f, h * 0.84f)
        cubicTo(w * 0.70f, h * 0.80f, w * 0.70f, h * 0.70f, w * 0.66f, h * 0.56f)
        cubicTo(w * 0.62f, h * 0.38f, w * 0.72f, h * 0.34f, w * 0.75f, h * 0.18f)
        close()
    }
    drawPath(tea, Brush.verticalGradient(listOf(Tea.copy(alpha = 0.85f), Color(0xFF7A2A10)), startY = h * 0.18f, endY = h * 0.84f))
    drawPath(glass, Glass)
    drawPath(glass, Color(0xAAFFFFFF), style = Stroke(1.4f))
    drawLine(Color(0xCCFFFFFF), Offset(w * 0.30f, h * 0.12f), Offset(w * 0.33f, h * 0.40f), strokeWidth = 1.6f)
    // The spoon leaning out of it.
    drawLine(Color(0xFFC9CCD1), Offset(w * 0.60f, h * 0.60f), Offset(w * 0.86f, h * 0.0f), strokeWidth = 2.2f)
}

/** A small white coffee cup, from above, black coffee and a little handle. */
private fun DrawScope.coffeeCup() {
    val w = size.width
    val h = size.height
    val c = Offset(w * 0.5f, h * 0.5f)
    drawCircle(Color(0x33000000), radius = h * 0.48f, center = c + Offset(2f, 3f))
    drawCircle(Saucer, radius = h * 0.48f, center = c)
    drawCircle(SaucerRim, radius = h * 0.48f, center = c, style = Stroke(1.5f))
    drawRoundRect(CupWhite, Offset(w * 0.78f, h * 0.42f), Size(w * 0.16f, h * 0.16f), androidx.compose.ui.geometry.CornerRadius(6f))
    drawCircle(CupWhite, radius = h * 0.30f, center = c)
    drawCircle(Coffee, radius = h * 0.24f, center = c)
    drawCircle(Color(0x55C08A50), radius = h * 0.24f, center = c, style = Stroke(2f))
    drawCircle(Color(0x44FFFFFF), radius = h * 0.06f, center = c + Offset(-h * 0.08f, -h * 0.08f))
}
