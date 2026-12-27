package com.teera.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import com.teera.app.ui.theme.Felt

/**
 * The pictures a player can choose instead of a photo: things from an Iraqi evening of
 * dominoes. The first eight were always there; the eight after them came with the store
 * (item 10), drawn the same way (their Python twin is teera/tools/store/new.py).
 * Each is drawn on a 100 by 100 square and scaled, so they are crisp at any
 * size and cost nothing to send - a seat only carries "p:3".
 */
val PRESET_AVATARS: List<String> = com.teera.core.Store.AVATAR_NAMES

/**
 * Whatever picture a player has: one of the drawn ones, their own photo, or failing
 * both the first letter of their name.
 */
@Composable
fun Avatar(ref: String, name: String, size: Dp, photo: ImageBitmap? = null) {
    val preset = ref.removePrefix("p:").toIntOrNull()?.takeIf { ref.startsWith("p:") && it in PRESET_AVATARS.indices }
    when {
        ref == "photo" && photo != null ->
            Image(photo, contentDescription = name, contentScale = ContentScale.Crop, modifier = Modifier.size(size))
        preset != null -> PresetAvatar(preset, Modifier.size(size))
        else -> Initial(name, size)
    }
}

@Composable
fun PresetAvatar(index: Int, modifier: Modifier = Modifier) {
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            scale(size.minDimension / 100f, pivot = Offset.Zero) { drawPresetAvatar(index) }
        }
    }
}

/** One of the drawn pictures on its 100 by 100 square, for a canvas of one's own (the share card). */
internal fun DrawScope.drawPresetAvatar(index: Int) {
    when (index) {
        0 -> rosette()
        1 -> teeraTile()
        2 -> teaGlass()
        3 -> palm()
        4 -> crescent()
        5 -> ziggurat()
        6 -> blueBead()
        7 -> fish()
        8 -> dallah()
        9 -> hookah()
        10 -> lantern()
        11 -> samovar()
        12 -> malwiya()
        13 -> mashoof()
        14 -> lyre()
        else -> ishtar()
    }
}

private val Gold = Color(0xFFE2B85C)
private val GoldDark = Color(0xFFA67C2E)
private val Ivory = Color(0xFFFBF6EC)

private fun DrawScope.ground(top: Color, bottom: Color) =
    drawRect(Brush.verticalGradient(listOf(top, bottom), startY = 0f, endY = 100f), size = Size(100f, 100f))

/** The Ishtar gate's eight-petalled rosette, gold on glazed lapis. */
private fun DrawScope.rosette() {
    ground(Color(0xFF2C5E9C), Color(0xFF12305A))
    for (i in 0 until 8) {
        rotate(i * 45f, Offset(50f, 50f)) {
            drawOval(Gold, topLeft = Offset(43f, 16f), size = Size(14f, 34f))
        }
    }
    drawCircle(GoldDark, 9f, Offset(50f, 50f))
    drawCircle(Gold, 5f, Offset(50f, 50f))
}

/** The zero-one: the tile a teera is flown with. */
private fun DrawScope.teeraTile() {
    ground(Color(0xFF1A6B3C), Color(0xFF0B3A20))
    rotate(-14f, Offset(50f, 50f)) {
        drawRoundRect(Color(0x55000000), Offset(33f, 17f), Size(36f, 70f), CornerRadius(7f))
        drawRoundRect(Ivory, Offset(31f, 14f), Size(36f, 70f), CornerRadius(7f))
        drawLine(Color(0xFFB3A487), Offset(36f, 49f), Offset(62f, 49f), 2f)
        drawCircle(Color(0xFF35A8DE), 5f, Offset(49f, 67f))
    }
}

/** An istikan of tea on its saucer, seen from the side. */
private fun DrawScope.teaGlass() {
    ground(Color(0xFF9C2F1E), Color(0xFF581409))
    drawOval(Color(0xFFF2EEE6), Offset(18f, 74f), Size(64f, 14f))
    drawOval(Color(0xFF2B4C9B), Offset(24f, 76f), Size(52f, 9f), style = Stroke(1.6f))
    // The glass narrows at the waist, the way an istikan does.
    val glass = Path().apply {
        moveTo(32f, 20f); lineTo(68f, 20f)
        cubicTo(68f, 34f, 58f, 40f, 58f, 50f)
        cubicTo(58f, 60f, 66f, 66f, 64f, 78f)
        lineTo(36f, 78f)
        cubicTo(34f, 66f, 42f, 60f, 42f, 50f)
        cubicTo(42f, 40f, 32f, 34f, 32f, 20f)
        close()
    }
    drawPath(glass, Color(0x44FFFFFF))
    val tea = Path().apply {
        moveTo(34.5f, 28f); lineTo(65.5f, 28f)
        cubicTo(64f, 37f, 57f, 41f, 57f, 50f)
        cubicTo(57f, 60f, 64.5f, 66f, 63f, 77f)
        lineTo(37f, 77f)
        cubicTo(35.5f, 66f, 43f, 60f, 43f, 50f)
        cubicTo(43f, 41f, 36f, 37f, 34.5f, 28f)
        close()
    }
    drawPath(tea, Brush.verticalGradient(listOf(Color(0xFFD06A24), Color(0xFF6E1E06)), startY = 28f, endY = 77f))
    drawPath(glass, Gold, style = Stroke(1.8f))
    drawLine(Color(0x99FFFFFF), Offset(38f, 31f), Offset(41f, 44f), 2.2f)
}

/** A date palm against a dusk sky. */
private fun DrawScope.palm() {
    ground(Color(0xFFE59A4E), Color(0xFF7A3B1E))
    drawCircle(Color(0x66FFE2A0), 16f, Offset(70f, 34f))
    val trunk = Path().apply {
        moveTo(46f, 95f); cubicTo(48f, 75f, 52f, 55f, 55f, 38f)
        lineTo(59f, 38f); cubicTo(57f, 55f, 54f, 75f, 54f, 95f); close()
    }
    drawPath(trunk, Color(0xFF3B2412))
    for (k in 0 until 6) {
        drawLine(Color(0xFF2A190B), Offset(48.5f + k * 1.1f, 88f - k * 9f), Offset(53.5f + k * 0.9f, 86f - k * 9f), 1.4f)
    }
    val crown = Offset(57f, 37f)
    for (angle in listOf(-160f, -125f, -95f, -60f, -25f, 10f, 40f)) {
        rotate(angle, crown) {
            val frond = Path().apply {
                moveTo(crown.x, crown.y)
                quadraticBezierTo(crown.x + 16f, crown.y - 9f, crown.x + 33f, crown.y + 4f)
                quadraticBezierTo(crown.x + 16f, crown.y - 2f, crown.x, crown.y)
                close()
            }
            drawPath(frond, Color(0xFF1F4D24))
        }
    }
    drawCircle(Color(0xFF8E3B12), 3f, Offset(55f, 44f))
    drawCircle(Color(0xFF8E3B12), 3f, Offset(60f, 45f))
}

/** A crescent and a star over a night sky. */
private fun DrawScope.crescent() {
    ground(Color(0xFF16355F), Color(0xFF07152A))
    drawCircle(Gold, 26f, Offset(46f, 50f))
    drawCircle(Color(0xFF10284A), 23f, Offset(57f, 45f))
    val star = Path()
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) 9f else 3.8f
        val a = (-90.0 + i * 36.0) * kotlin.math.PI / 180.0
        val p = Offset(70f + r * kotlin.math.cos(a).toFloat(), 48f + r * kotlin.math.sin(a).toFloat())
        if (i == 0) star.moveTo(p.x, p.y) else star.lineTo(p.x, p.y)
    }
    star.close()
    drawPath(star, Gold)
}

/** The ziggurat of Ur, stepped against a pale sky. */
private fun DrawScope.ziggurat() {
    ground(Color(0xFFF1D9A6), Color(0xFFC79A55))
    drawRect(Color(0xFFB07A3A), Offset(0f, 82f), Size(100f, 18f))
    val tiers = listOf(Triple(14f, 70f, 72f), Triple(24f, 56f, 52f), Triple(34f, 42f, 32f))
    tiers.forEach { (x, y, w) ->
        drawRect(Color(0xFF8C5A2B), Offset(x, y), Size(w, 14f))
        drawRect(Color(0xFF6B421E), Offset(x, y + 11f), Size(w, 3f))
    }
    drawRect(Color(0xFF8C5A2B), Offset(44f, 32f), Size(12f, 10f))
    // The stair up the middle.
    drawRect(Color(0xFFA9763F), Offset(46f, 42f), Size(8f, 40f))
}

/** The blue bead against the evil eye. */
private fun DrawScope.blueBead() {
    ground(Color(0xFFF4EFE6), Color(0xFFD9CFBF))
    drawCircle(Color(0xFF1F4FA8), 34f, Offset(50f, 50f))
    drawCircle(Color(0xFFFFFFFF), 22f, Offset(50f, 50f))
    drawCircle(Color(0xFF6BC3F0), 14f, Offset(50f, 50f))
    drawCircle(Color(0xFF0C1C3A), 7f, Offset(50f, 50f))
    drawCircle(Color(0x99FFFFFF), 4f, Offset(41f, 39f))
}

/** Masgouf: the Tigris carp, split and grilled by the river. */
private fun DrawScope.fish() {
    ground(Color(0xFF2E7F86), Color(0xFF134247))
    val body = Path().apply {
        moveTo(14f, 50f)
        cubicTo(28f, 26f, 62f, 24f, 74f, 46f)
        lineTo(90f, 32f); lineTo(86f, 50f); lineTo(90f, 68f); lineTo(74f, 54f)
        cubicTo(62f, 76f, 28f, 74f, 14f, 50f)
        close()
    }
    drawPath(body, Brush.verticalGradient(listOf(Gold, Color(0xFFC0561B)), startY = 28f, endY = 72f))
    for (k in 0 until 4) drawLine(Color(0x553B1A06), Offset(34f + k * 9f, 38f), Offset(30f + k * 9f, 62f), 2f)
    drawCircle(Color(0xFF1B0F05), 3f, Offset(25f, 46f))
    drawPath(body, Color(0xFF6E2C08), style = Stroke(1.5f))
}

// The store's pictures (item 10), generated from teera/tools/store/new.py.

/** Dallah: the brass coffee pot with its beak. */
private fun DrawScope.dallah() {
    ground(Color(0xFF7A2418), Color(0xFF3E0D07))
    drawPath(Path().apply { moveTo(60f, 58f); cubicTo(70f, 52f, 76f, 40f, 86f, 28f); lineTo(89f, 30f); cubicTo(82f, 42f, 76f, 58f, 64f, 66f); close() }, Brush.verticalGradient(listOf(Color(0xFFE2B85C), Color(0xFFA67C2E)), startY = 30f, endY = 70f))
    drawArc(Color(0xFFA67C2E), 100f, 170f, false, Offset(14f, 38f), Size(22f, 34f), style = Stroke(3.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(Path().apply { moveTo(40f, 40f); lineTo(58f, 40f); cubicTo(58f, 48f, 70f, 54f, 70f, 68f); cubicTo(70f, 80f, 62f, 86f, 49f, 86f); cubicTo(36f, 86f, 28f, 80f, 28f, 68f); cubicTo(28f, 54f, 40f, 48f, 40f, 40f); close() }, Brush.linearGradient(listOf(Color(0xFFFFF0C2), Color(0xFFE2B85C), Color(0xFFA67C2E)), Offset(30f, 40f), Offset(70f, 86f)))
    drawRect(Color(0xFF8A5A22), Offset(28f, 66f), Size(42f, 2.2f))
    drawRect(Brush.verticalGradient(listOf(Color(0xFFE2B85C), Color(0xFFA67C2E)), startY = 34f, endY = 42f), Offset(40f, 34f), Size(18f, 6f))
    drawPath(Path().apply { moveTo(38f, 34f); lineTo(60f, 34f); lineTo(52f, 20f); lineTo(46f, 20f); close() }, Brush.verticalGradient(listOf(Color(0xFFFFF0C2), Color(0xFFA67C2E)), startY = 18f, endY = 34f))
    drawCircle(Color(0xFFE2B85C), 3.4f, Offset(49f, 17f))
    drawCircle(Color(0xFFFFF0C2), 1.2f, Offset(48f, 16f))
    drawLine(Color(0x88FFFFFF), Offset(36f, 58f), Offset(38f, 74f), 2.2f, cap = StrokeCap.Round)
    drawPath(Path().apply { moveTo(40f, 40f); lineTo(58f, 40f); cubicTo(58f, 48f, 70f, 54f, 70f, 68f); cubicTo(70f, 80f, 62f, 86f, 49f, 86f); cubicTo(36f, 86f, 28f, 80f, 28f, 68f); cubicTo(28f, 54f, 40f, 48f, 40f, 40f); close() }, Color(0xFFA67C2E), style = Stroke(1.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Narghile: a glass base, a brass stem, the bowl with its coal, the hose. */
private fun DrawScope.hookah() {
    ground(Color(0xFF3A1F3C), Color(0xFF170A18))
    drawPath(Path().apply { moveTo(56f, 62f); cubicTo(76f, 60f, 86f, 72f, 80f, 86f) }, Color(0xFF8E2727), style = Stroke(3.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(Path().apply { moveTo(56f, 62f); cubicTo(76f, 60f, 86f, 72f, 80f, 86f) }, Color(0xFFE2B85C), style = Stroke(1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(Color(0xFFA67C2E), 3f, Offset(80f, 87f))
    drawPath(Path().apply { moveTo(44f, 62f); lineTo(56f, 62f); cubicTo(56f, 70f, 70f, 74f, 70f, 84f); cubicTo(70f, 92f, 62f, 95f, 50f, 95f); cubicTo(38f, 95f, 30f, 92f, 30f, 84f); cubicTo(30f, 74f, 44f, 70f, 44f, 62f); close() }, Brush.verticalGradient(listOf(Color(0x6635A8DE), Color(0x992B4C9B)), startY = 62f, endY = 94f))
    drawPath(Path().apply { moveTo(31f, 82f); lineTo(69f, 82f); cubicTo(69f, 91f, 62f, 95f, 50f, 95f); cubicTo(38f, 95f, 31f, 91f, 31f, 82f); close() }, Brush.verticalGradient(listOf(Color(0xAA1B4C7A), Color(0xCC16355F)), startY = 78f, endY = 95f))
    drawPath(Path().apply { moveTo(44f, 62f); lineTo(56f, 62f); cubicTo(56f, 70f, 70f, 74f, 70f, 84f); cubicTo(70f, 92f, 62f, 95f, 50f, 95f); cubicTo(38f, 95f, 30f, 92f, 30f, 84f); cubicTo(30f, 74f, 44f, 70f, 44f, 62f); close() }, Color(0xAAE2B85C), style = Stroke(1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawLine(Color(0x88FFFFFF), Offset(37f, 78f), Offset(38f, 88f), 2f, cap = StrokeCap.Round)
    drawRect(Brush.linearGradient(listOf(Color(0xFFA67C2E), Color(0xFFFFF0C2), Color(0xFFA67C2E)), Offset(46f, 0f), Offset(54f, 0f)), Offset(46.5f, 26f), Size(7f, 36f))
    drawRoundRect(Brush.linearGradient(listOf(Color(0xFFA67C2E), Color(0xFFFFF0C2), Color(0xFFA67C2E)), Offset(42f, 0f), Offset(58f, 0f)), Offset(42f, 32f), Size(16f, 4f), CornerRadius(2f))
    drawRoundRect(Brush.linearGradient(listOf(Color(0xFFA67C2E), Color(0xFFFFF0C2), Color(0xFFA67C2E)), Offset(42f, 0f), Offset(58f, 0f)), Offset(42f, 42f), Size(16f, 4f), CornerRadius(2f))
    drawRoundRect(Brush.linearGradient(listOf(Color(0xFFA67C2E), Color(0xFFFFF0C2), Color(0xFFA67C2E)), Offset(42f, 0f), Offset(58f, 0f)), Offset(42f, 52f), Size(16f, 4f), CornerRadius(2f))
    drawOval(Brush.linearGradient(listOf(Color(0xFFA67C2E), Color(0xFFE2B85C), Color(0xFFA67C2E)), Offset(30f, 0f), Offset(70f, 0f)), Offset(30f, 24f), Size(40f, 6f))
    drawPath(Path().apply { moveTo(42f, 24f); lineTo(58f, 24f); lineTo(55f, 15f); lineTo(45f, 15f); close() }, Color(0xFF9C4A22))
    drawOval(Color(0xFF2E1C0C), Offset(43f, 12f), Size(14f, 5f))
    drawCircle(Color(0xFFFF7A2A), 2.6f, Offset(47f, 13.5f))
    drawCircle(Color(0xFFFFC23A), 1.6f, Offset(52f, 13f))
    drawPath(Path().apply { moveTo(50f, 10f); cubicTo(44f, 6f, 56f, 2f, 50f, -2f) }, Color(0x55FFFFFF), style = Stroke(2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Ramadan lantern: a brass cage with glowing glass under a dome. */
private fun DrawScope.lantern() {
    ground(Color(0xFF16355F), Color(0xFF07152A))
    drawPath(Path().apply { moveTo(22f, 18f); lineTo(23f, 20.62f); lineTo(25.8f, 20.76f); lineTo(23.62f, 22.53f); lineTo(24.35f, 25.24f); lineTo(22f, 23.7f); lineTo(19.65f, 25.24f); lineTo(20.38f, 22.53f); lineTo(18.2f, 20.76f); lineTo(21f, 20.62f); close() }, Color(0xFFE2B85C))
    drawPath(Path().apply { moveTo(80f, 27f); lineTo(80.76f, 28.95f); lineTo(82.85f, 29.07f); lineTo(81.24f, 30.4f); lineTo(81.76f, 32.43f); lineTo(80f, 31.3f); lineTo(78.24f, 32.43f); lineTo(78.76f, 30.4f); lineTo(77.15f, 29.07f); lineTo(79.24f, 28.95f); close() }, Color(0xCCE2B85C))
    drawPath(Path().apply { moveTo(18f, 67.4f); lineTo(18.65f, 69.11f); lineTo(20.47f, 69.2f); lineTo(19.05f, 70.34f); lineTo(19.53f, 72.1f); lineTo(18f, 71.1f); lineTo(16.47f, 72.1f); lineTo(16.95f, 70.34f); lineTo(15.53f, 69.2f); lineTo(17.35f, 69.11f); close() }, Color(0x99E2B85C))
    drawLine(Color(0xFFA67C2E), Offset(50f, 4f), Offset(50f, 12f), 1.6f, cap = StrokeCap.Round)
    drawCircle(Color(0xFFE2B85C), 4f, Offset(50f, 12f), style = Stroke(1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(Path().apply { moveTo(34f, 32f); cubicTo(34f, 22f, 42f, 16f, 50f, 15f); cubicTo(58f, 16f, 66f, 22f, 66f, 32f); close() }, Brush.verticalGradient(listOf(Color(0xFFFFF0C2), Color(0xFFA67C2E)), startY = 14f, endY = 32f))
    drawRect(Color(0xFFA67C2E), Offset(30f, 32f), Size(40f, 4f))
    drawPath(Path().apply { moveTo(33f, 36f); lineTo(67f, 36f); lineTo(72f, 50f); lineTo(66f, 78f); lineTo(34f, 78f); lineTo(28f, 50f); close() }, Brush.radialGradient(listOf(Color(0xFFFFE9A8), Color(0xFFE8A030), Color(0xFF8E4A10)), Offset(50f, 56f), 26f))
    drawLine(Color(0xFFA67C2E), Offset(44f, 36f), Offset(42f, 78f), 2f, cap = StrokeCap.Round)
    drawLine(Color(0xFFA67C2E), Offset(56f, 36f), Offset(58f, 78f), 2f, cap = StrokeCap.Round)
    drawPath(Path().apply { moveTo(28f, 50f); lineTo(72f, 50f) }, Color(0xFFA67C2E), style = Stroke(1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(Path().apply { moveTo(33f, 36f); lineTo(67f, 36f); lineTo(72f, 50f); lineTo(66f, 78f); lineTo(34f, 78f); lineTo(28f, 50f); close() }, Color(0xFFE2B85C), style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawRect(Brush.verticalGradient(listOf(Color(0xFFE2B85C), Color(0xFFA67C2E)), startY = 78f, endY = 84f), Offset(32f, 78f), Size(36f, 5f))
    drawPath(Path().apply { moveTo(38f, 83f); lineTo(62f, 83f); lineTo(57f, 92f); lineTo(43f, 92f); close() }, Brush.verticalGradient(listOf(Color(0xFFE2B85C), Color(0xFFA67C2E)), startY = 83f, endY = 92f))
    drawCircle(Color(0x66FFF0C2), 10f, Offset(50f, 58f))
}

/** Samovar: the brass urn the café keeps hot, with its teapot on top and its tap. */
private fun DrawScope.samovar() {
    ground(Color(0xFF2E7F86), Color(0xFF123D42))
    drawPath(Path().apply { moveTo(40f, 26f); cubicTo(38f, 16f, 44f, 12f, 50f, 12f); cubicTo(56f, 12f, 62f, 16f, 60f, 26f); close() }, Brush.verticalGradient(listOf(Color(0xFFF4EFE6), Color(0xFFD9CFBF)), startY = 10f, endY = 26f))
    drawPath(Path().apply { moveTo(60f, 20f); cubicTo(66f, 18f, 68f, 14f, 70f, 12f) }, Color(0xFFD9CFBF), style = Stroke(2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(Color(0xFF8E2727), 2.2f, Offset(50f, 10f))
    drawRect(Color(0xFF2B4C9B), Offset(41f, 20f), Size(18f, 2f))
    drawRoundRect(Brush.linearGradient(listOf(Color(0xFFA67C2E), Color(0xFFFFF0C2), Color(0xFFA67C2E)), Offset(38f, 0f), Offset(62f, 0f)), Offset(38f, 26f), Size(24f, 5f), CornerRadius(2f))
    drawPath(Path().apply { moveTo(36f, 31f); lineTo(64f, 31f); cubicTo(72f, 40f, 72f, 62f, 64f, 72f); lineTo(36f, 72f); cubicTo(28f, 62f, 28f, 40f, 36f, 31f); close() }, Brush.linearGradient(listOf(Color(0xFFFFF0C2), Color(0xFFE2B85C), Color(0xFFA67C2E), Color(0xFF7A5420)), Offset(30f, 30f), Offset(72f, 72f)))
    drawLine(Color(0xFF8A5A22), Offset(31f, 40f), Offset(69f, 40f), 1.6f, cap = StrokeCap.Round)
    drawLine(Color(0xFF8A5A22), Offset(31f, 62f), Offset(69f, 62f), 1.6f, cap = StrokeCap.Round)
    drawPath(Path().apply { moveTo(36f, 31f); lineTo(64f, 31f); cubicTo(72f, 40f, 72f, 62f, 64f, 72f); lineTo(36f, 72f); cubicTo(28f, 62f, 28f, 40f, 36f, 31f); close() }, Color(0xFF7A5420), style = Stroke(1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawArc(Color(0xFFA67C2E), 90f, 180f, false, Offset(22f, 36f), Size(12f, 18f), style = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawArc(Color(0xFFA67C2E), 270f, 180f, false, Offset(66f, 36f), Size(12f, 18f), style = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawRect(Color(0xFFA67C2E), Offset(64f, 54f), Size(10f, 3.4f))
    drawRect(Color(0xFFA67C2E), Offset(72f, 54f), Size(3f, 7f))
    drawPath(Path().apply { moveTo(40f, 72f); lineTo(60f, 72f); lineTo(56f, 82f); lineTo(66f, 90f); lineTo(34f, 90f); lineTo(44f, 82f); close() }, Brush.verticalGradient(listOf(Color(0xFFE2B85C), Color(0xFFA67C2E)), startY = 72f, endY = 90f))
    drawLine(Color(0x88FFFFFF), Offset(36f, 40f), Offset(36f, 60f), 2.2f, cap = StrokeCap.Round)
}

/** The spiral minaret of Samarra, ramps winding up a cone. */
private fun DrawScope.malwiya() {
    ground(Color(0xFFF0C27A), Color(0xFFC07A3A))
    drawCircle(Color(0x66FFF6D8), 14f, Offset(74f, 24f))
    drawRect(Color(0xFFA8662E), Offset(0f, 86f), Size(100f, 14f))
    drawPath(Path().apply { moveTo(24f, 86f); lineTo(76f, 86f); lineTo(74f, 74f); lineTo(26f, 74f); close() }, Brush.linearGradient(listOf(Color(0xFFB9783A), Color(0xFF8C5A2B)), Offset(24f, 0f), Offset(76f, 0f)))
    drawPath(Path().apply { moveTo(25f, 84f); lineTo(75f, 76.5f) }, Color(0xFF6B421E), style = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(Path().apply { moveTo(25f, 82f); lineTo(75f, 74.5f) }, Color(0x55FFE2A0), style = Stroke(1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(Path().apply { moveTo(28f, 74f); lineTo(72f, 74f); lineTo(70f, 62f); lineTo(30f, 62f); close() }, Brush.linearGradient(listOf(Color(0xFFB9783A), Color(0xFF8C5A2B)), Offset(28f, 0f), Offset(72f, 0f)))
    drawPath(Path().apply { moveTo(29f, 72f); lineTo(71f, 64.5f) }, Color(0xFF6B421E), style = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(Path().apply { moveTo(29f, 70f); lineTo(71f, 62.5f) }, Color(0x55FFE2A0), style = Stroke(1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(Path().apply { moveTo(32f, 62f); lineTo(68f, 62f); lineTo(66f, 50f); lineTo(34f, 50f); close() }, Brush.linearGradient(listOf(Color(0xFFB9783A), Color(0xFF8C5A2B)), Offset(32f, 0f), Offset(68f, 0f)))
    drawPath(Path().apply { moveTo(33f, 60f); lineTo(67f, 52.5f) }, Color(0xFF6B421E), style = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(Path().apply { moveTo(33f, 58f); lineTo(67f, 50.5f) }, Color(0x55FFE2A0), style = Stroke(1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(Path().apply { moveTo(35.5f, 50f); lineTo(64.5f, 50f); lineTo(62.5f, 39f); lineTo(37.5f, 39f); close() }, Brush.linearGradient(listOf(Color(0xFFB9783A), Color(0xFF8C5A2B)), Offset(35.5f, 0f), Offset(64.5f, 0f)))
    drawPath(Path().apply { moveTo(36.5f, 48f); lineTo(63.5f, 41.5f) }, Color(0xFF6B421E), style = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(Path().apply { moveTo(36.5f, 46f); lineTo(63.5f, 39.5f) }, Color(0x55FFE2A0), style = Stroke(1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(Path().apply { moveTo(39f, 39f); lineTo(61f, 39f); lineTo(59f, 29f); lineTo(41f, 29f); close() }, Brush.linearGradient(listOf(Color(0xFFB9783A), Color(0xFF8C5A2B)), Offset(39f, 0f), Offset(61f, 0f)))
    drawPath(Path().apply { moveTo(40f, 37f); lineTo(60f, 31.5f) }, Color(0xFF6B421E), style = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(Path().apply { moveTo(40f, 35f); lineTo(60f, 29.5f) }, Color(0x55FFE2A0), style = Stroke(1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(Path().apply { moveTo(42f, 29f); lineTo(58f, 29f); lineTo(56f, 21f); lineTo(44f, 21f); close() }, Brush.linearGradient(listOf(Color(0xFFB9783A), Color(0xFF8C5A2B)), Offset(42f, 0f), Offset(58f, 0f)))
    drawPath(Path().apply { moveTo(43f, 27f); lineTo(57f, 23.5f) }, Color(0xFF6B421E), style = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(Path().apply { moveTo(43f, 25f); lineTo(57f, 21.5f) }, Color(0x55FFE2A0), style = Stroke(1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawRect(Color(0xFF8C5A2B), Offset(44f, 13f), Size(12f, 8f))
    drawPath(Path().apply { moveTo(43f, 13f); lineTo(57f, 13f); lineTo(50f, 8f); close() }, Color(0xFF8C5A2B))
    drawRect(Color(0xFF3B2412), Offset(48.5f, 15f), Size(3f, 6f))
}

/** Mashoof: the marsh boat, long and curved, among the reeds at dusk. */
private fun DrawScope.mashoof() {
    ground(Color(0xFFE59A4E), Color(0xFF8E3B12))
    drawCircle(Color(0x99FFE2A0), 13f, Offset(64f, 40f))
    drawRect(Brush.verticalGradient(listOf(Color(0xFF2E7F86), Color(0xFF134247)), startY = 62f, endY = 100f), Offset(0f, 62f), Size(100f, 38f))
    drawLine(Color(0xFF3B2412), Offset(10f, 62f), Offset(12f, 32f), 1.6f, cap = StrokeCap.Round)
    drawOval(Color(0xFF5A3B1C), Offset(10.5f, 26f), Size(3f, 8f))
    drawLine(Color(0xFF3B2412), Offset(16f, 62f), Offset(18f, 34f), 1.6f, cap = StrokeCap.Round)
    drawOval(Color(0xFF5A3B1C), Offset(16.5f, 28f), Size(3f, 8f))
    drawLine(Color(0xFF3B2412), Offset(22f, 62f), Offset(24f, 36f), 1.6f, cap = StrokeCap.Round)
    drawOval(Color(0xFF5A3B1C), Offset(22.5f, 30f), Size(3f, 8f))
    drawLine(Color(0xFF3B2412), Offset(82f, 62f), Offset(84f, 28f), 1.6f, cap = StrokeCap.Round)
    drawOval(Color(0xFF5A3B1C), Offset(82.5f, 22f), Size(3f, 8f))
    drawLine(Color(0xFF3B2412), Offset(88f, 62f), Offset(90f, 30f), 1.6f, cap = StrokeCap.Round)
    drawOval(Color(0xFF5A3B1C), Offset(88.5f, 24f), Size(3f, 8f))
    drawLine(Color(0xFF3B2412), Offset(94f, 62f), Offset(96f, 32f), 1.6f, cap = StrokeCap.Round)
    drawOval(Color(0xFF5A3B1C), Offset(94.5f, 26f), Size(3f, 8f))
    drawPath(Path().apply { moveTo(12f, 58f); cubicTo(26f, 70f, 74f, 70f, 90f, 54f); lineTo(92f, 52f); cubicTo(80f, 74f, 22f, 78f, 10f, 56f); close() }, Brush.verticalGradient(listOf(Color(0xFF3A2616), Color(0xFF1E1309)), startY = 56f, endY = 76f))
    drawPath(Path().apply { moveTo(14f, 60f); cubicTo(28f, 69f, 72f, 69f, 88f, 56f) }, Color(0xFFC99A45), style = Stroke(1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawLine(Color(0xFF1E1309), Offset(58f, 22f), Offset(70f, 72f), 1.8f, cap = StrokeCap.Round)
    drawCircle(Color(0xFF1E1309), 3.6f, Offset(52f, 44f))
    drawPath(Path().apply { moveTo(48f, 48f); lineTo(56f, 48f); lineTo(58f, 64f); lineTo(46f, 64f); close() }, Color(0xFF1E1309))
    drawPath(Path().apply { moveTo(18f, 80f); lineTo(40f, 80f) }, Color(0x66FFFFFF), style = Stroke(1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(Path().apply { moveTo(56f, 84f); lineTo(82f, 84f) }, Color(0x55FFFFFF), style = Stroke(1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** The golden lyre of Ur: the bull's head, a lapis beard, the strings. */
private fun DrawScope.lyre() {
    ground(Color(0xFF16355F), Color(0xFF07152A))
    drawRect(Brush.verticalGradient(listOf(Color(0xFF6B4423), Color(0xFF3A2616)), startY = 70f, endY = 90f), Offset(24f, 70f), Size(58f, 16f))
    drawRect(Color(0xFFC99A45), Offset(24f, 70f), Size(58f, 2.4f))
    drawPath(Path().apply { moveTo(78f, 70f); lineTo(84f, 18f); lineTo(88f, 18f); lineTo(82f, 70f); close() }, Color(0xFF4A2E17))
    drawPath(Path().apply { moveTo(56f, 70f); lineTo(58f, 22f); lineTo(62f, 22f); lineTo(60f, 70f); close() }, Color(0xFF4A2E17))
    drawRect(Color(0xFF6B4423), Offset(54f, 16f), Size(38f, 5f))
    drawLine(Color(0xCCFBF6EC), Offset(63f, 20f), Offset(62.4f, 70f), 0.8f, cap = StrokeCap.Round)
    drawLine(Color(0xCCFBF6EC), Offset(66.8f, 20f), Offset(66.2f, 70f), 0.8f, cap = StrokeCap.Round)
    drawLine(Color(0xCCFBF6EC), Offset(70.6f, 20f), Offset(70f, 70f), 0.8f, cap = StrokeCap.Round)
    drawLine(Color(0xCCFBF6EC), Offset(74.4f, 20f), Offset(73.8f, 70f), 0.8f, cap = StrokeCap.Round)
    drawLine(Color(0xCCFBF6EC), Offset(78.2f, 20f), Offset(77.6f, 70f), 0.8f, cap = StrokeCap.Round)
    drawPath(Path().apply { moveTo(20f, 40f); cubicTo(20f, 30f, 28f, 26f, 34f, 26f); cubicTo(40f, 26f, 48f, 30f, 48f, 40f); cubicTo(48f, 50f, 42f, 58f, 34f, 60f); cubicTo(26f, 58f, 20f, 50f, 20f, 40f); close() }, Brush.linearGradient(listOf(Color(0xFFFFF0C2), Color(0xFFE2B85C), Color(0xFFA67C2E)), Offset(20f, 26f), Offset(48f, 60f)))
    drawPath(Path().apply { moveTo(22f, 32f); cubicTo(14f, 26f, 12f, 18f, 16f, 12f) }, Color(0xFFE2B85C), style = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(Path().apply { moveTo(46f, 32f); cubicTo(54f, 26f, 56f, 18f, 52f, 12f) }, Color(0xFFE2B85C), style = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(Color(0xFF16355F), 2.2f, Offset(28f, 38f))
    drawCircle(Color(0xFF16355F), 2.2f, Offset(40f, 38f))
    drawPath(Path().apply { moveTo(26f, 56f); lineTo(42f, 56f); lineTo(40f, 80f); lineTo(28f, 80f); close() }, Brush.verticalGradient(listOf(Color(0xFF2B5DA8), Color(0xFF0B1830)), startY = 56f, endY = 80f))
    drawLine(Color(0xFF6FA8FF), Offset(28f, 62f), Offset(40f, 62f), 1f, cap = StrokeCap.Round)
    drawLine(Color(0xFF6FA8FF), Offset(28f, 68f), Offset(40f, 68f), 1f, cap = StrokeCap.Round)
    drawLine(Color(0xFF6FA8FF), Offset(28f, 74f), Offset(40f, 74f), 1f, cap = StrokeCap.Round)
    drawPath(Path().apply { moveTo(20f, 40f); cubicTo(20f, 30f, 28f, 26f, 34f, 26f); cubicTo(40f, 26f, 48f, 30f, 48f, 40f); cubicTo(48f, 50f, 42f, 58f, 34f, 60f); cubicTo(26f, 58f, 20f, 50f, 20f, 40f); close() }, Color(0xFFA67C2E), style = Stroke(1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** The Ishtar gate: glazed lapis bricks, gold rosettes, the arch. */
private fun DrawScope.ishtar() {
    ground(Color(0xFFF1D9A6), Color(0xFFE0B878))
    drawPath(Path().apply { moveTo(10f, 96f); lineTo(10f, 28f); lineTo(90f, 28f); lineTo(90f, 96f); close() }, Brush.verticalGradient(listOf(Color(0xFF2B5DA8), Color(0xFF16355F)), startY = 28f, endY = 96f))
    drawPath(Path().apply { moveTo(11f, 28f); lineTo(11f, 22f); lineTo(14f, 19f); lineTo(16f, 19f); lineTo(19f, 22f); lineTo(19f, 28f); close() }, Brush.verticalGradient(listOf(Color(0xFF2B5DA8), Color(0xFF16355F)), startY = 18f, endY = 28f))
    drawPath(Path().apply { moveTo(21f, 28f); lineTo(21f, 22f); lineTo(24f, 19f); lineTo(26f, 19f); lineTo(29f, 22f); lineTo(29f, 28f); close() }, Brush.verticalGradient(listOf(Color(0xFF2B5DA8), Color(0xFF16355F)), startY = 18f, endY = 28f))
    drawPath(Path().apply { moveTo(31f, 28f); lineTo(31f, 22f); lineTo(34f, 19f); lineTo(36f, 19f); lineTo(39f, 22f); lineTo(39f, 28f); close() }, Brush.verticalGradient(listOf(Color(0xFF2B5DA8), Color(0xFF16355F)), startY = 18f, endY = 28f))
    drawPath(Path().apply { moveTo(41f, 28f); lineTo(41f, 22f); lineTo(44f, 19f); lineTo(46f, 19f); lineTo(49f, 22f); lineTo(49f, 28f); close() }, Brush.verticalGradient(listOf(Color(0xFF2B5DA8), Color(0xFF16355F)), startY = 18f, endY = 28f))
    drawPath(Path().apply { moveTo(51f, 28f); lineTo(51f, 22f); lineTo(54f, 19f); lineTo(56f, 19f); lineTo(59f, 22f); lineTo(59f, 28f); close() }, Brush.verticalGradient(listOf(Color(0xFF2B5DA8), Color(0xFF16355F)), startY = 18f, endY = 28f))
    drawPath(Path().apply { moveTo(61f, 28f); lineTo(61f, 22f); lineTo(64f, 19f); lineTo(66f, 19f); lineTo(69f, 22f); lineTo(69f, 28f); close() }, Brush.verticalGradient(listOf(Color(0xFF2B5DA8), Color(0xFF16355F)), startY = 18f, endY = 28f))
    drawPath(Path().apply { moveTo(71f, 28f); lineTo(71f, 22f); lineTo(74f, 19f); lineTo(76f, 19f); lineTo(79f, 22f); lineTo(79f, 28f); close() }, Brush.verticalGradient(listOf(Color(0xFF2B5DA8), Color(0xFF16355F)), startY = 18f, endY = 28f))
    drawPath(Path().apply { moveTo(81f, 28f); lineTo(81f, 22f); lineTo(84f, 19f); lineTo(86f, 19f); lineTo(89f, 22f); lineTo(89f, 28f); close() }, Brush.verticalGradient(listOf(Color(0xFF2B5DA8), Color(0xFF16355F)), startY = 18f, endY = 28f))
    drawLine(Color(0x5507152A), Offset(10f, 34f), Offset(90f, 34f), 0.8f, cap = StrokeCap.Round)
    drawLine(Color(0x5507152A), Offset(10f, 40f), Offset(90f, 40f), 0.8f, cap = StrokeCap.Round)
    drawLine(Color(0x5507152A), Offset(10f, 46f), Offset(90f, 46f), 0.8f, cap = StrokeCap.Round)
    drawLine(Color(0x5507152A), Offset(10f, 52f), Offset(90f, 52f), 0.8f, cap = StrokeCap.Round)
    drawLine(Color(0x5507152A), Offset(10f, 58f), Offset(90f, 58f), 0.8f, cap = StrokeCap.Round)
    drawLine(Color(0x5507152A), Offset(10f, 64f), Offset(90f, 64f), 0.8f, cap = StrokeCap.Round)
    drawLine(Color(0x5507152A), Offset(10f, 70f), Offset(90f, 70f), 0.8f, cap = StrokeCap.Round)
    drawLine(Color(0x5507152A), Offset(10f, 76f), Offset(90f, 76f), 0.8f, cap = StrokeCap.Round)
    drawLine(Color(0x5507152A), Offset(10f, 82f), Offset(90f, 82f), 0.8f, cap = StrokeCap.Round)
    drawLine(Color(0x5507152A), Offset(10f, 88f), Offset(90f, 88f), 0.8f, cap = StrokeCap.Round)
    drawLine(Color(0x5507152A), Offset(10f, 94f), Offset(90f, 94f), 0.8f, cap = StrokeCap.Round)
    rotate(0f, Offset(20f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(18.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(45f, Offset(20f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(18.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(90f, Offset(20f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(18.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(135f, Offset(20f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(18.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(180f, Offset(20f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(18.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(225f, Offset(20f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(18.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(270f, Offset(20f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(18.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(315f, Offset(20f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(18.4f, 34.6f), Size(3.2f, 5.4f))
    }
    drawCircle(Color(0xFFFFF0C2), 1.6f, Offset(20f, 40f))
    rotate(0f, Offset(38f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(36.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(45f, Offset(38f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(36.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(90f, Offset(38f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(36.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(135f, Offset(38f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(36.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(180f, Offset(38f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(36.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(225f, Offset(38f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(36.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(270f, Offset(38f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(36.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(315f, Offset(38f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(36.4f, 34.6f), Size(3.2f, 5.4f))
    }
    drawCircle(Color(0xFFFFF0C2), 1.6f, Offset(38f, 40f))
    rotate(0f, Offset(62f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(60.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(45f, Offset(62f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(60.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(90f, Offset(62f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(60.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(135f, Offset(62f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(60.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(180f, Offset(62f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(60.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(225f, Offset(62f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(60.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(270f, Offset(62f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(60.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(315f, Offset(62f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(60.4f, 34.6f), Size(3.2f, 5.4f))
    }
    drawCircle(Color(0xFFFFF0C2), 1.6f, Offset(62f, 40f))
    rotate(0f, Offset(80f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(78.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(45f, Offset(80f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(78.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(90f, Offset(80f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(78.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(135f, Offset(80f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(78.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(180f, Offset(80f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(78.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(225f, Offset(80f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(78.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(270f, Offset(80f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(78.4f, 34.6f), Size(3.2f, 5.4f))
    }
    rotate(315f, Offset(80f, 40f)) {
        drawOval(Color(0xFFE2B85C), Offset(78.4f, 34.6f), Size(3.2f, 5.4f))
    }
    drawCircle(Color(0xFFFFF0C2), 1.6f, Offset(80f, 40f))
    drawPath(Path().apply { moveTo(34f, 96f); lineTo(34f, 64f); cubicTo(34f, 52f, 42f, 48f, 50f, 48f); cubicTo(58f, 48f, 66f, 52f, 66f, 64f); lineTo(66f, 96f); close() }, Brush.verticalGradient(listOf(Color(0xFF0B1830), Color(0xFF050A14)), startY = 48f, endY = 96f))
    drawPath(Path().apply { moveTo(34f, 96f); lineTo(34f, 64f); cubicTo(34f, 52f, 42f, 48f, 50f, 48f); cubicTo(58f, 48f, 66f, 52f, 66f, 64f); lineTo(66f, 96f) }, Color(0xFFE2B85C), style = Stroke(2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawRoundRect(Color(0xFFE2B85C), Offset(15f, 74f), Size(14f, 7f), CornerRadius(3f))
    drawRect(Color(0xFFE2B85C), Offset(16f, 80f), Size(1.6f, 5f))
    drawRect(Color(0xFFE2B85C), Offset(26f, 80f), Size(1.6f, 5f))
    drawCircle(Color(0xFFE2B85C), 2.6f, Offset(29.5f, 73f))
    drawRoundRect(Color(0xFFE2B85C), Offset(71f, 74f), Size(14f, 7f), CornerRadius(3f))
    drawRect(Color(0xFFE2B85C), Offset(72f, 80f), Size(1.6f, 5f))
    drawRect(Color(0xFFE2B85C), Offset(82f, 80f), Size(1.6f, 5f))
    drawCircle(Color(0xFFE2B85C), 2.6f, Offset(85.5f, 73f))
}
