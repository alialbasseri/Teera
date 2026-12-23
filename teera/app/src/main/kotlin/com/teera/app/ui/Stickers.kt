package com.teera.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.Felt
import com.teera.core.Emote
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * The café stickers (point 25): drawn here like the winter ones, so there are no picture
 * files to fetch, in the coffee house's brass, walnut and ivory. Each comes with its own sound.
 */

private val Gold = Color(0xFFE8C06A)
private val GoldDeep = Color(0xFFA67C2E)
private val Walnut = Color(0xFF4A2E17)
private val Ivory = Color(0xFFF8F1E2)
private val Ruby = Color(0xFFD8433B)

/** Draws a café sticker on an 80 by 80 grid scaled by [s]. */
internal fun DrawScope.drawCafeSticker(emote: Emote, s: Float, p: (Float, Float) -> Offset) {
    when (emote) {
        Emote.STK_SLAM -> {
            // A tile coming down hard, with the bang lines round it.
            drawRoundRect(Walnut, p(14f, 56f), Size(52 * s, 8 * s), CornerRadius(3 * s))
            drawRoundRect(Ivory, p(26f, 22f), Size(28 * s, 36 * s), CornerRadius(5 * s))
            drawLine(Color(0xFF2F2A24), p(28f, 40f), p(52f, 40f), 2f * s)
            listOf(p(35f, 30f), p(45f, 30f), p(40f, 48f)).forEach { drawCircle(Color(0xFF2F2A24), 2.6f * s, it) }
            listOf(Triple(18f, 30f, 200f), Triple(62f, 30f, -20f), Triple(14f, 46f, 180f), Triple(66f, 46f, 0f)).forEach { (x, y, a) ->
                val r = a * PI.toFloat() / 180f
                drawLine(Gold, p(x, y), p(x + 8 * cos(r), y + 8 * sin(r)), 3f * s, StrokeCap.Round)
            }
        }
        Emote.STK_CROWN -> {
            val crown = Path().apply {
                moveTo(16 * s, 56 * s); lineTo(14 * s, 26 * s); lineTo(28 * s, 40 * s); lineTo(40 * s, 18 * s)
                lineTo(52 * s, 40 * s); lineTo(66 * s, 26 * s); lineTo(64 * s, 56 * s); close()
            }
            drawPath(crown, Brush.verticalGradient(listOf(Color(0xFFF6DE9C), GoldDeep), 18 * s, 56 * s))
            drawPath(crown, Color(0xFF6B4A14), style = Stroke(1.6f * s))
            drawRoundRect(GoldDeep, p(15f, 56f), Size(50 * s, 8 * s), CornerRadius(3 * s))
            drawCircle(Ruby, 3.6f * s, p(40f, 46f))
            listOf(p(14f, 26f), p(40f, 18f), p(66f, 26f)).forEach { drawCircle(Ivory, 3f * s, it) }
        }
        Emote.STK_ROCKET -> {
            val body = Path().apply {
                moveTo(56 * s, 14 * s); quadraticBezierTo(66 * s, 30 * s, 48 * s, 46 * s)
                lineTo(34 * s, 32 * s); quadraticBezierTo(42 * s, 14 * s, 56 * s, 14 * s); close()
            }
            drawPath(body, Ivory)
            drawCircle(Color(0xFF2B5DA8), 4.5f * s, p(51f, 27f))
            drawPath(Path().apply { moveTo(34 * s, 32 * s); lineTo(26 * s, 34 * s); lineTo(36 * s, 42 * s); close() }, Ruby)
            drawPath(Path().apply { moveTo(48 * s, 46 * s); lineTo(46 * s, 54 * s); lineTo(38 * s, 44 * s); close() }, Ruby)
            drawLine(Gold, p(36f, 44f), p(22f, 58f), 5f * s, StrokeCap.Round)
            drawLine(Color(0xFFFF9A3C), p(32f, 48f), p(16f, 64f), 3f * s, StrokeCap.Round)
            listOf(p(20f, 22f), p(64f, 62f), p(12f, 46f)).forEach { drawCircle(Gold.copy(alpha = 0.8f), 1.8f * s, it) }
        }
        Emote.STK_HEART -> {
            val heart = Path().apply {
                moveTo(40 * s, 64 * s)
                cubicTo(10 * s, 44 * s, 12 * s, 16 * s, 30 * s, 18 * s)
                cubicTo(36 * s, 19 * s, 39 * s, 23 * s, 40 * s, 27 * s)
                cubicTo(41 * s, 23 * s, 44 * s, 19 * s, 50 * s, 18 * s)
                cubicTo(68 * s, 16 * s, 70 * s, 44 * s, 40 * s, 64 * s); close()
            }
            drawPath(heart, Brush.radialGradient(listOf(Color(0xFFFF8A8A), Ruby), p(32f, 28f), 40 * s))
            drawPath(heart, Color(0xFF8E1E1A), style = Stroke(1.4f * s))
            drawCircle(Color.White.copy(alpha = 0.6f), 3.5f * s, p(28f, 28f))
        }
        Emote.STK_SHH -> {
            drawCircle(Gold, 24 * s, p(40f, 42f))
            drawCircle(Walnut, 3f * s, p(31f, 36f))
            drawCircle(Walnut, 3f * s, p(49f, 36f))
            drawOval(Walnut, p(34f, 50f), Size(12 * s, 5 * s))
            drawRoundRect(Ivory, p(37.5f, 34f), Size(5 * s, 26 * s), CornerRadius(2.5f * s))
            listOf(56f, 62f, 68f).forEachIndexed { i, x ->
                drawArc(Ivory.copy(alpha = 0.8f - i * 0.2f), -50f, 100f, false, p(x - 6, 30f), Size(10 * s, 20 * s), style = Stroke(2.2f * s, cap = StrokeCap.Round))
            }
        }
        Emote.STK_COINS -> {
            listOf(Triple(28f, 52f, 1f), Triple(48f, 54f, 1f), Triple(38f, 40f, 1.1f), Triple(52f, 30f, 0.9f)).forEach { (x, y, k) ->
                drawOval(GoldDeep, p(x - 12 * k, y - 6 * k + 3), Size(24 * k * s, 12 * k * s))
                drawOval(Brush.verticalGradient(listOf(Color(0xFFF6DE9C), Gold)), p(x - 12 * k, y - 6 * k), Size(24 * k * s, 12 * k * s))
                drawOval(GoldDeep, p(x - 7 * k, y - 3.5f * k), Size(14 * k * s, 7 * k * s), style = Stroke(1.2f * s))
            }
            listOf(p(18f, 22f), p(62f, 18f)).forEach { c ->
                drawLine(Ivory, Offset(c.x - 4 * s, c.y), Offset(c.x + 4 * s, c.y), 1.8f * s, StrokeCap.Round)
                drawLine(Ivory, Offset(c.x, c.y - 4 * s), Offset(c.x, c.y + 4 * s), 1.8f * s, StrokeCap.Round)
            }
        }
        // The store's new stickers (Ali, 23 Dec), in the same brass, walnut and ivory.
        Emote.STK_KAAK -> {
            // كعك السيد: a ring biscuit with sesame.
            drawCircle(GoldDeep, 25 * s, p(40f, 43f))
            drawCircle(Color(0xFFD9A54E), 24 * s, p(40f, 41f))
            drawCircle(Color(0xFF3A2414), 9 * s, p(40f, 41f))
            drawCircle(Color(0xB3F2CC7E), 17 * s, p(40f, 40f), style = Stroke(3 * s))
            for (i in 0 until 14) {
                val a = i * 2 * PI.toFloat() / 14 + 0.2f
                val r = 16.5f + if (i % 2 == 1) 3f else -3f
                val cx = 40 + r * cos(a)
                val cy = 41 + r * sin(a)
                val t = a + 1f
                drawLine(Ivory, p(cx - 1.4f * cos(t), cy - 1.4f * sin(t)), p(cx + 1.4f * cos(t), cy + 1.4f * sin(t)), 1.8f * s, StrokeCap.Round)
            }
        }
        Emote.STK_NOOMI -> {
            // نومي بصرة: a dried lime, its lines and its little stalk.
            drawCircle(Color(0xFF5B3A1C), 22 * s, p(40f, 44f))
            drawCircle(Color(0xFF8C5A2B), 21 * s, p(40f, 42f))
            listOf(
                floatArrayOf(200f, 80f, 24f, 26f, 32f, 34f), floatArrayOf(-20f, 80f, 24f, 26f, 32f, 34f),
                floatArrayOf(240f, 60f, 30f, 24f, 20f, 38f), floatArrayOf(-60f, 60f, 30f, 24f, 20f, 38f), floatArrayOf(100f, 70f, 22f, 30f, 36f, 30f),
            ).forEach { v ->
                drawArc(Color(0xCC5B3A1C), v[0], v[1], false, p(v[2], v[3]), Size(v[4] * s, v[5] * s), style = Stroke(1.4f * s, cap = StrokeCap.Round))
            }
            drawOval(Color(0x8CB98247), p(27f, 28f), Size(13 * s, 8 * s))
            drawCircle(Color(0xFF3D2410), 3 * s, p(40f, 21f))
            drawLine(Color(0xFF6B8E3A), p(41f, 21f), p(48f, 15f), 2.4f * s, StrokeCap.Round)
        }
        Emote.STK_GAHWA -> {
            // فنجان قهوة: a small cup without a handle, its gold band, the coffee and its steam.
            drawOval(GoldDeep, p(22f, 62f), Size(36 * s, 8 * s))
            val cup = Path().apply {
                moveTo(24 * s, 36 * s); lineTo(56 * s, 36 * s)
                cubicTo(55 * s, 52 * s, 50 * s, 62 * s, 40 * s, 62 * s)
                cubicTo(30 * s, 62 * s, 25 * s, 52 * s, 24 * s, 36 * s); close()
            }
            drawPath(cup, Ivory)
            drawOval(Color(0xFF3A2414), p(24f, 32f), Size(32 * s, 8 * s))
            drawLine(Gold, p(26f, 44f), p(54f, 44f), 3f * s)
            listOf(34f, 42f).forEachIndexed { i, x ->
                val steam = Path().apply { moveTo(x * s, 28 * s); cubicTo((x - 5) * s, 22 * s, (x + 5) * s, 18 * s, x * s, 12 * s) }
                drawPath(steam, Ivory.copy(alpha = 0.7f - 0.2f * i), style = Stroke(2.2f * s, cap = StrokeCap.Round))
            }
        }
        Emote.STK_MIHBAS -> {
            // محبس: a gold ring with a ruby, shining.
            drawOval(GoldDeep, p(18f, 40f), Size(44 * s, 26 * s))
            drawOval(Color(0xFF3A2414), p(24f, 45f), Size(32 * s, 16 * s))
            drawOval(Gold, p(18f, 38f), Size(44 * s, 26 * s), style = Stroke(6 * s))
            drawOval(Color(0xCCF6DE9C), p(20f, 39f), Size(40 * s, 23 * s), style = Stroke(1.6f * s))
            drawPath(Path().apply { moveTo(40 * s, 18 * s); lineTo(49 * s, 27 * s); lineTo(40 * s, 39 * s); lineTo(31 * s, 27 * s); close() }, Ruby)
            drawPath(Path().apply { moveTo(40 * s, 18 * s); lineTo(44 * s, 27 * s); lineTo(40 * s, 39 * s); close() }, Color(0x99FF8A80))
            listOf(p(24f, 20f), p(58f, 18f), p(62f, 32f)).forEach { c ->
                drawLine(Ivory, Offset(c.x - 3 * s, c.y), Offset(c.x + 3 * s, c.y), 1.6f * s, StrokeCap.Round)
                drawLine(Ivory, Offset(c.x, c.y - 3 * s), Offset(c.x, c.y + 3 * s), 1.6f * s, StrokeCap.Round)
            }
        }
        Emote.STK_KNOCK -> {
            // دگّة: a fist coming down on the table.
            drawRoundRect(GoldDeep, p(10f, 60f), Size(60 * s, 8 * s), CornerRadius(3 * s))
            drawRoundRect(Color(0xFF6B4422), p(10f, 64f), Size(60 * s, 4 * s), CornerRadius(2 * s))
            drawRoundRect(Color(0xFFC98B5A), p(33f, 8f), Size(16 * s, 16 * s), CornerRadius(4 * s))
            drawRoundRect(Color(0xFFC98B5A), p(25f, 20f), Size(32 * s, 26 * s), CornerRadius(10 * s))
            for (i in 0 until 4) drawRoundRect(Color(0xFFE0A472), p(26f + i * 7.5f, 40f), Size(7.5f * s, 15 * s), CornerRadius(3.7f * s))
            for (i in 1 until 4) drawLine(Color(0xFF8A5A34), p(26f + i * 7.5f, 44f), p(26f + i * 7.5f, 52f), 1f * s)
            drawRoundRect(Color(0xFFE0A472), p(52f, 26f), Size(9 * s, 16 * s), CornerRadius(4.5f * s))
            listOf(Triple(18f, 54f, 200f), Triple(62f, 54f, -20f), Triple(14f, 62f, 180f), Triple(66f, 62f, 0f)).forEach { (x, y, a) ->
                val r = a * PI.toFloat() / 180f
                drawLine(Gold, p(x, y), p(x + 7 * cos(r), y + 7 * sin(r)), 3f * s, StrokeCap.Round)
            }
        }
        Emote.STK_ZAALAN -> {
            // زعلان: a cross face.
            drawCircle(GoldDeep, 25 * s, p(40f, 43f))
            drawCircle(Gold, 24 * s, p(40f, 41f))
            drawCircle(Walnut, 3f * s, p(31f, 40f))
            drawCircle(Walnut, 3f * s, p(49f, 40f))
            drawLine(Walnut, p(25f, 31f), p(35f, 35f), 3f * s, StrokeCap.Round)
            drawLine(Walnut, p(55f, 31f), p(45f, 35f), 3f * s, StrokeCap.Round)
            drawArc(Walnut, 200f, 140f, false, p(30f, 52f), Size(20 * s, 12 * s), style = Stroke(3f * s, cap = StrokeCap.Round))
            drawOval(Ruby.copy(alpha = 0.35f), p(22f, 44f), Size(8 * s, 5 * s))
            drawOval(Ruby.copy(alpha = 0.35f), p(50f, 44f), Size(8 * s, 5 * s))
        }
        else -> Unit
    }
}

/** The café stickers in the faces tray, in a row of their own under a heading. */
@Composable
internal fun CafeStickerRow(onPick: (Emote) -> Unit) {
    if (!HouseAdsNow.features.stickers) return
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("ستيكرات القهوة", color = Felt.Brass, fontSize = 12.sp)
        // Six to a row: the first six, then the store's new ones.
        Emote.CAFE_STICKERS.chunked(6).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
            row.forEach { sticker ->
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.radialGradient(listOf(Color(0xFF5A3A1E), Color(0xFF2A1A0E))))
                        .border(1.dp, Felt.Brass.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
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
}
