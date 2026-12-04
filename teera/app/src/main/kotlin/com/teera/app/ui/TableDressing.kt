package com.teera.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import kotlin.math.sin

/**
 * Now and then a breath of hookah smoke drifting across the table. Drawn under the board,
 * and see-through, so it never hides a bone.
 */
@Composable
fun BoxScope.TableDressing() {
    Smoke(Modifier.matchParentSize())
}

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

/**
 * Hookah smoke from somebody behind the player: a soft grey breath that rises from the
 * bottom corner, drifts and fades, then the air stays clear for a while.
 */
@Composable
private fun Smoke(modifier: Modifier) {
    val time = rememberInfiniteTransition(label = "smoke")
    val t by time.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(SMOKE_CYCLE_MS, easing = LinearEasing), RepeatMode.Restart),
        label = "smoke-cycle",
    )
    Canvas(modifier) {
        // Only the first part of each cycle has smoke in it.
        val p = t / SMOKE_SHARE
        if (p >= 1f) return@Canvas
        val fade = sin(p * kotlin.math.PI).toFloat()
        repeat(5) { i ->
            val lag = i * 0.09f
            val q = (p - lag).coerceIn(0f, 1f)
            if (q <= 0f) return@repeat
            val x = size.width * (0.94f - 0.30f * q) + sin((q * 5 + i) * 1.3f) * 14f
            val y = size.height * (1.02f - 0.55f * q)
            val r = 18f + 60f * q + i * 6f
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFFE8E4DC).copy(alpha = 0.16f * fade * (1f - q * 0.6f)), Color.Transparent),
                    center = Offset(x, y),
                    radius = r,
                ),
                radius = r,
                center = Offset(x, y),
            )
        }
    }
}

private const val SMOKE_CYCLE_MS = 26_000

/** The share of each cycle that has smoke drifting; the rest is clear air. */
private const val SMOKE_SHARE = 0.32f
