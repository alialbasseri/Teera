package com.teera.app.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.Felt
import com.teera.app.ui.theme.Messiri
import com.teera.app.ui.theme.Ruqaa
import com.teera.app.ui.theme.Winter
import com.teera.core.Emote

/*
 * Item 28: the widget as one drawing, with no layout behind it, so the very same picture is
 * made in a phone's widget (Android draws it into the widget's picture, the iPhone app saves
 * it for WidgetKit), in the update tour and in the pictures for Ali. Only the game's own
 * pieces: drawWalnut, drawFrame and drawWeave, drawRosetteMedallion, drawDomino,
 * drawTeaGlass, drawSticker, drawPresetAvatar, drawDinarCoin, the gold of GoldLogo and
 * GoldSlab, and El Messiri for the words. Sizes are the ones Ali saw in the designs (dp).
 */

/** Where the line of words sits, for a phone that lays a live countdown over it. */
data class WidgetLine(
    val left: Float, val top: Float, val width: Float, val height: Float, val centred: Boolean,
    /** Where the gold button and «ويا ناس» were drawn, in dp, for the phone's tap places (null when not drawn). */
    val main: Rect? = null, val people: Rect? = null,
)

/**
 * Draws one widget over this whole canvas: [style] and [news], the small layout when the
 * canvas is about square and the wide one otherwise. With [liveLine] false the line of words
 * is left out (the phone shows its own live countdown there) and its place is returned.
 */
fun DrawScope.drawTeeraWidget(
    style: WidgetStyle,
    news: WidgetNews,
    measurer: TextMeasurer,
    corner: Dp = 22.dp,
    liveLine: Boolean = true,
): WidgetLine {
    // The wide layout from 300 dp across (a 4×2, a 4×3, the Fold's 5×2) or when it is long and low.
    val wide = size.width >= 300.dp.toPx() || size.width / size.height >= 1.5f
    val r = corner.toPx()
    val card = RoundRect(Rect(Offset.Zero, size), CornerRadius(r))
    val clip = Path().apply { addRoundRect(card) }
    var line = WidgetLine(0f, 0f, 0f, 0f, false)
    clipPath(clip) {
        when (style) {
            WidgetStyle.CAFE -> cafeGround()
            WidgetStyle.FELT -> feltGround(news.mood)
            WidgetStyle.MEDALLION -> drawRect(Home3.card)
        }
        line = if (wide) drawWide(style, news, measurer, liveLine) else drawSmall(style, news, measurer, liveLine)
    }
    // The card's edge, as the design: brass on the walnut, gold on the medallion's card.
    when (style) {
        WidgetStyle.CAFE -> drawRoundRect(Felt.Brass.copy(alpha = 0.7f), cornerRadius = CornerRadius(r), style = Stroke(1.5.dp.toPx()), topLeft = Offset(0.75.dp.toPx(), 0.75.dp.toPx()), size = Size(size.width - 1.5.dp.toPx(), size.height - 1.5.dp.toPx()))
        WidgetStyle.MEDALLION -> drawRoundRect(Home3.GoldDeep, cornerRadius = CornerRadius(r), style = Stroke(1.dp.toPx()), topLeft = Offset(0.5.dp.toPx(), 0.5.dp.toPx()), size = Size(size.width - 1.dp.toPx(), size.height - 1.dp.toPx()))
        WidgetStyle.FELT -> Unit
    }
    return line
}

// -- grounds ----------------------------------------------------------------------------

private fun DrawScope.cafeGround() {
    drawWalnut()
    drawRect(Brush.radialGradient(listOf(Color(0x4DFFC46B), Color(0x14FFC46B), Color.Transparent), center = Offset(size.width * 0.75f, size.height * 0.2f), radius = size.maxDimension * 0.7f))
}

private fun feltColours(mood: WidgetMood): Triple<Color, Color, Color> = when (mood) {
    WidgetMood.LAST_HOUR -> Triple(Color(0xFF2E0A0E), Color(0xFF5A1620), Color(0xFF7E2430))
    WidgetMood.FROZEN -> Triple(Winter.FeltDeep, Winter.Felt, Winter.FeltLight)
    WidgetMood.LOST -> Triple(Color(0xFF0B0B0C), Color(0xFF1C1C1F), Color(0xFF2E2E33))
    else -> Triple(Color(0xFF07301C), Color(0xFF0F4A2A), Color(0xFF1A6B3C))
}

private fun DrawScope.feltGround(mood: WidgetMood) {
    val (deep, table, light) = feltColours(mood)
    drawRect(Brush.radialGradient(listOf(light, table, deep), center = Offset(size.width * 0.5f, size.height * 0.4f), radius = size.maxDimension * 0.75f))
    drawWeave()
    drawFrame(6.dp.toPx())
}

// -- words ------------------------------------------------------------------------------------


/**
 * Measures [text] for a box [width] wide, right to left, El Messiri (or [family]); the
 * dinar sign is swapped for the game's drawn coin, as CoinText does.
 */
private fun DrawScope.words(
    m: TextMeasurer, text: String, width: Float, sp: Float, bold: Boolean,
    family: FontFamily = Messiri, align: TextAlign = TextAlign.Start, lines: Int = 1, lineHeight: Float = 1.3f,
): TextLayoutResult {
    val coins = mutableListOf<AnnotatedString.Range<Placeholder>>()
    val sb = StringBuilder()
    var i = 0
    while (i < text.length) {
        if (text.startsWith(COIN, i)) {
            coins += AnnotatedString.Range(Placeholder(1.05.em, 1.05.em, PlaceholderVerticalAlign.TextCenter), sb.length, sb.length + 1)
            sb.append('\uFFFC'); i += COIN.length
        } else { sb.append(text[i]); i++ }
    }
    return m.measure(
        AnnotatedString(sb.toString()),
        style = TextStyle(
            fontFamily = family, fontSize = sp.sp, lineHeight = (sp * lineHeight).sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            textAlign = align, textDirection = TextDirection.Rtl,
        ),
        overflow = TextOverflow.Ellipsis, softWrap = lines > 1, maxLines = lines,
        placeholders = coins,
        constraints = Constraints.fixedWidth(width.toInt().coerceAtLeast(1)),
        layoutDirection = LayoutDirection.Rtl, density = this,
    )
}

private fun DrawScope.put(t: TextLayoutResult, left: Float, top: Float, color: Color) {
    drawText(t, color = color, topLeft = Offset(left, top))
    t.placeholderRects.forEach { rect ->
        rect ?: return@forEach
        drawDinarCoin(Offset(left + rect.center.x, top + rect.center.y), rect.minDimension / 2f * 0.95f)
    }
}

/** GoldLogo: «طيرة» in Ruqaa, its brown shadow 3 dp under, the gold run down it. */
private fun DrawScope.logo(m: TextMeasurer, rightEdge: Float, top: Float, sp: Float = 18f): Float {
    val t = m.measure(
        "طيرة",
        style = TextStyle(fontFamily = Ruqaa, fontWeight = FontWeight.Bold, fontSize = sp.sp, lineHeight = (sp * 1.1f).sp, textDirection = TextDirection.Rtl),
        maxLines = 1, layoutDirection = LayoutDirection.Rtl, density = this,
    )
    val left = rightEdge - t.size.width
    drawText(t, color = Color(0xFF4A2E16), topLeft = Offset(left, top + 3.dp.toPx()))
    drawText(t, brush = Brush.verticalGradient(listOf(Home3.GoldTop, Color(0xFFE8C06A), Home3.GoldDeep), startY = top, endY = top + t.size.height), topLeft = Offset(left, top))
    return t.size.height.toFloat()
}

// -- buttons ------------------------------------------------------------------------------------

/** GoldSlab at 38 dp (its foot showing 5 dp under it) and the quiet walnut button beside it. */
private fun DrawScope.buttons(m: TextMeasurer, main: String, left: Float, top: Float, width: Float, one: Boolean = false): Pair<Rect, Rect?> {
    val gap = 8.dp.toPx()
    val w = if (one) width else (width - gap) / 2f
    val h = 33.dp.toPx()
    val cr = CornerRadius(12.dp.toPx())
    // In right-to-left the first button (the main one) is on the right.
    val goldLeft = if (one) left else left + w + gap
    drawRoundRect(Home3.GoldFoot, Offset(goldLeft, top + 5.dp.toPx()), Size(w, h), cr)
    drawRoundRect(Brush.verticalGradient(0f to Home3.GoldTop, 0.38f to Home3.GoldMid, 0.78f to Home3.GoldLow, 1f to Home3.GoldDeep, startY = top, endY = top + h), Offset(goldLeft, top), Size(w, h), cr)
    drawRoundRect(Color(0x80FFF8DD), Offset(goldLeft, top), Size(w, h), cr, style = Stroke(1.dp.toPx()))
    val mt = words(m, main, w, 14f, true, align = TextAlign.Center)
    put(mt, goldLeft, top + (h - mt.size.height) / 2f, Home3.GoldInk)
    val dp = 1.dp.toPx()
    val gold = Rect(goldLeft / dp, top / dp, (goldLeft + w) / dp, (top + h + 5.dp.toPx()) / dp)
    if (one) return gold to null
    drawRoundRect(Color(0x991E1309), Offset(left, top), Size(w, h), cr)
    drawRoundRect(Felt.Brass.copy(alpha = 0.6f), Offset(left, top), Size(w, h), cr, style = Stroke(1.dp.toPx()))
    val qt = words(m, "ويا ناس", w, 14f, true, align = TextAlign.Center)
    put(qt, left, top + (h - qt.size.height) / 2f, Felt.GoldLit)
    return gold to Rect(left / dp, top / dp, (left + w) / dp, (top + h + 5.dp.toPx()) / dp)
}

// -- the mood's picture (look A) ---------------------------------------------------------------

private fun DrawScope.tile(a: Int?, b: Int?, centre: Offset, w: Float, h: Float, degrees: Float, faceUp: Boolean = true, vertical: Boolean = true) {
    rotate(degrees, centre) {
        translate(centre.x - w / 2f, centre.y - h / 2f) {
            drawDomino(faceA = a, faceB = b, width = w, height = h, vertical = vertical, faceUp = faceUp)
        }
    }
}

/** The picture for [news] in a square [box] wide whose top-left corner is ([x], [y]). */
fun DrawScope.drawWidgetMoodArt(news: WidgetNews, x: Float, y: Float, box: Float, measurer: TextMeasurer) {
    val c = Offset(x + box / 2f, y + box / 2f)
    when (news.mood) {
        WidgetMood.READY -> translate(x, y) { drawTeaGlass(box / 80f, steam = true) }
        WidgetMood.EVENING -> translate(x, y) { drawTeaGlass(box / 80f, steam = false) }
        WidgetMood.LAST_HOUR -> translate(x, y) { drawSticker(Emote.STK_COLD, box / 80f) }
        WidgetMood.WON -> translate(x, y) { drawSticker(Emote.STK_CROWN, box / 80f) }
        WidgetMood.CUP -> translate(x, y) { drawSticker(Emote.STK_FIREWORKS, box / 80f) }
        WidgetMood.GIFT -> translate(x, y) { drawSticker(Emote.STK_GIFT, box / 80f) }
        WidgetMood.PLAYED -> {
            tile(6, 6, c + Offset(-box * 0.12f, 0f), box * 0.3f, box * 0.6f, -10f)
            tile(5, 6, c + Offset(box * 0.14f, 0f), box * 0.3f, box * 0.6f, 8f)
        }
        WidgetMood.LOST -> {
            tile(null, null, c + Offset(-box * 0.22f, box * 0.08f), box * 0.26f, box * 0.52f, 78f, faceUp = false)
            tile(null, null, c + Offset(box * 0.2f, box * 0.12f), box * 0.26f, box * 0.52f, -70f, faceUp = false)
            tile(null, null, c + Offset(0f, -box * 0.08f), box * 0.26f, box * 0.52f, -6f, faceUp = false)
        }
        WidgetMood.FROZEN -> {
            val t = words(measurer, "❄️", box, box / density / fontScale * 0.55f, false, align = TextAlign.Center, lineHeight = 1.1f)
            drawText(t, topLeft = Offset(x, c.y - t.size.height / 2f))
        }
        WidgetMood.FRIENDS -> news.friends.take(2).forEachIndexed { i, (_, picture) ->
            val d = box * 0.6f
            // First friend top-left, second bottom-right (right to left, as the design).
            val left = if (i == 0) x else x + box - d
            val top = if (i == 0) y else y + box - d
            val cc = Offset(left + d / 2f, top + d / 2f)
            clipPath(Path().apply { addOval(Rect(cc, d / 2f)) }) {
                translate(left, top) { scale(d / 100f, d / 100f, pivot = Offset.Zero) { drawPresetAvatar(picture) } }
            }
            drawCircle(Home3.Edge, d / 2f - 1.dp.toPx(), cc, style = Stroke(2.dp.toPx()))
            val dot = d * 0.26f
            val dotC = if (i == 0) Offset(left + dot / 2f, top + d - dot / 2f) else Offset(left + d - dot / 2f, top + d - dot / 2f)
            drawCircle(Home3.Online, dot / 2f, dotC)
            drawCircle(Color(0xFF150D06), dot / 2f - 1.dp.toPx(), dotC, style = Stroke(2.dp.toPx()))
        }
    }
}

// -- look B's week and look C's ring ---------------------------------------------------------------

/** One bone a day, each matching the one before (0-1, 1-2 …); a missed day face down; today outlined. */
private fun DrawScope.weekChain(news: WidgetNews, right: Float, top: Float, tileW: Float, week: List<Boolean?> = news.week) {
    val accent = widgetAccent(news.mood)
    val gap = 3.dp.toPx()
    val h = tileW / 2f
    val firstOpen = week.indexOfFirst { it == null }
    val today = firstOpen.takeIf { it >= 0 && news.mood != WidgetMood.PLAYED } ?: -1
    val offset = news.week.size - week.size
    week.forEachIndexed { i, day ->
        val left = right - (i + 1) * tileW - i * gap
        val cr = CornerRadius(h * 0.17f)
        val n = i + offset
        when {
            news.mood == WidgetMood.LOST && day != null -> translate(left, top) { drawDomino(null, null, tileW, h, vertical = false, faceUp = false) }
            day == true || (news.mood == WidgetMood.PLAYED && i == firstOpen) ->
                translate(left, top) { drawDomino(minOf(n, 6), minOf(n + 1, 6), tileW, h, vertical = false) }
            day == false -> translate(left, top) { drawDomino(null, null, tileW, h, vertical = false, faceUp = false) }
            i == today -> drawRoundRect(
                accent, Offset(left, top), Size(tileW, h), cr,
                style = Stroke(1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
            )
            else -> drawRoundRect(Color.White.copy(alpha = 0.10f), Offset(left, top), Size(tileW, h), cr)
        }
    }
}

private fun DrawScope.ringedMedallion(news: WidgetNews, c: Offset, box: Float) {
    val left = when (news.mood) {
        WidgetMood.EVENING -> news.hoursLeft / 24f + 0.05f
        WidgetMood.LAST_HOUR -> 0.05f
        WidgetMood.LOST -> 0f
        else -> 1f
    }
    val ring = when (news.mood) {
        WidgetMood.LAST_HOUR -> Felt.Danger
        WidgetMood.EVENING -> Home3.GoldMid
        WidgetMood.FROZEN -> Winter.Ice
        else -> Home3.GoldTop
    }
    val w = box * 0.06f
    val tl = Offset(c.x - box / 2f + w / 2f, c.y - box / 2f + w / 2f)
    val sz = Size(box - w, box - w)
    drawArc(Color.White.copy(alpha = 0.10f), 0f, 360f, false, tl, sz, style = Stroke(w))
    if (left > 0f) drawArc(ring, -90f, -360f * left, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
    if (news.mood == WidgetMood.LOST) {
        drawIntoCanvas { it.saveLayer(Rect(c, box / 2f), Paint().apply { alpha = 0.45f }) }
        drawRosetteMedallion(c, box * 0.4f)
        drawIntoCanvas { it.restore() }
    } else drawRosetteMedallion(c, box * 0.4f)
}

// -- layouts ------------------------------------------------------------------------------------

private fun DrawScope.drawWide(style: WidgetStyle, news: WidgetNews, m: TextMeasurer, liveLine: Boolean): WidgetLine {
    val dp = 1.dp.toPx()
    // Under 300 dp across (a 3×2) the words are the short ones and only the gold button shows.
    val compact = size.width < 300 * dp
    val main = widgetWords(news).third
    val (title, lineText) = if (compact) widgetWordsShort(news) else widgetWords(news).let { it.first to it.second }
    val accent = widgetAccent(news.mood)
    var line = WidgetLine(0f, 0f, 0f, 0f, false)
    when (style) {
        WidgetStyle.CAFE, WidgetStyle.MEDALLION -> {
            val pad = 14 * dp
            val art = (if (compact) 72 else if (style == WidgetStyle.CAFE) 96 else 100) * dp
            val artLeft = size.width - pad - art
            val artTop = (size.height - art) / 2f
            if (style == WidgetStyle.CAFE) drawWidgetMoodArt(news, artLeft, artTop, art, m)
            else ringedMedallion(news, Offset(artLeft + art / 2f, artTop + art / 2f), art)
            val colRight = artLeft - 12 * dp
            // On a wide launcher (the Fold open) the words and buttons stay beside the picture, not stretched.
            val colW = minOf(colRight - pad, 300 * dp)
            val colLeft = colRight - colW
            val t = words(m, title, colW, 16f, true)
            val l = words(m, lineText, colW, 13f, false)
            val logoH = m.measure("طيرة", TextStyle(fontFamily = Ruqaa, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = (18 * 1.1f).sp), density = this).size.height
            val total = logoH + t.size.height + l.size.height + 8 * dp + 38 * dp
            var y = (size.height - total) / 2f
            logo(m, colRight, y); y += logoH
            put(t, colLeft, y, accent); y += t.size.height
            if (liveLine) put(l, colLeft, y, Home3.Cream)
            val lineAt = y
            y += l.size.height + 8 * dp
            val (gold, people) = buttons(m, main, colLeft, y, colW, one = compact)
            line = WidgetLine(colLeft / dp, lineAt / dp, colW / dp, l.size.height / dp, false, gold, people)
        }
        WidgetStyle.FELT -> {
            val padH = 22 * dp
            val innerW = size.width - 2 * padH
            val logoW = m.measure("طيرة", TextStyle(fontFamily = Ruqaa, fontWeight = FontWeight.Bold, fontSize = 18.sp), density = this).size.width
            val textW = innerW - logoW
            val t = words(m, title, textW, 16f, true)
            val l = words(m, lineText, textW, 13f, false)
            val headH = t.size.height + l.size.height
            val right = size.width - padH
            val tileW = minOf(38 * dp, (innerW - 6 * 3 * dp) / 7f)
            // The usual height keeps the agreed places; a taller widget (a 4×3) centres the whole block.
            val block = headH + 12 * dp + tileW / 2f + 10 * dp + 38 * dp
            val padV = if (size.height <= 200 * dp) 18 * dp else (size.height - block) / 2f
            put(t, padH + logoW, padV, accent)
            if (liveLine) put(l, padH + logoW, padV + t.size.height, Felt.Parchment.copy(alpha = 0.9f))
            val logoH = m.measure("طيرة", TextStyle(fontFamily = Ruqaa, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = (18 * 1.1f).sp), density = this).size.height
            logo(m, padH + logoW, padV + (headH - logoH) / 2f)
            val btnTop = if (size.height <= 200 * dp) size.height - padV - 38 * dp else padV + block - 38 * dp
            val chainTop = btnTop - 10 * dp - tileW / 2f
            weekChain(news, right, chainTop, tileW)
            val bw = minOf(innerW, 340 * dp)
            val (gold, people) = buttons(m, main, right - bw, btnTop, bw, one = compact)
            line = WidgetLine((padH + logoW) / dp, (padV + t.size.height) / dp, textW / dp, l.size.height / dp, false, gold, people)
        }
    }
    return line
}

private fun DrawScope.drawSmall(style: WidgetStyle, news: WidgetNews, m: TextMeasurer, liveLine: Boolean): WidgetLine {
    val (title, lineText) = widgetWordsShort(news)
    val accent = widgetAccent(news.mood)
    val dp = 1.dp.toPx()
    val line: WidgetLine
    when (style) {
        WidgetStyle.CAFE -> {
            val pad = 14 * dp
            val w = size.width - 2 * pad
            drawWidgetMoodArt(news, size.width - pad - 64 * dp, pad, 64 * dp, m)
            val logoW = m.measure("طيرة", TextStyle(fontFamily = Ruqaa, fontWeight = FontWeight.Bold, fontSize = 18.sp), density = this).size.width
            logo(m, pad + logoW, pad)
            val t = words(m, title, w, 15f, true)
            val l = words(m, lineText, w, 13f, false)
            val lTop = size.height - pad - l.size.height
            put(t, pad, lTop - t.size.height, accent)
            if (liveLine) put(l, pad, lTop, Home3.Cream)
            line = WidgetLine(pad / dp, lTop / dp, w / dp, l.size.height / dp, false)
        }
        WidgetStyle.FELT -> {
            val padH = 18 * dp
            val padV = 16 * dp
            val w = size.width - 2 * padH
            logo(m, size.width - padH, padV)
            val chainH = 13 * dp
            val chainTop = size.height - padV - chainH
            weekChain(news, size.width - padH, chainTop, 26 * dp, news.week.drop(3))
            val l = words(m, lineText, w, 13f, false)
            val t = words(m, title, w, 15f, true)
            val lTop = chainTop - 8 * dp - l.size.height
            put(t, padH, lTop - t.size.height, accent)
            if (liveLine) put(l, padH, lTop, Felt.Parchment.copy(alpha = 0.9f))
            line = WidgetLine(padH / dp, lTop / dp, w / dp, l.size.height / dp, false)
        }
        WidgetStyle.MEDALLION -> {
            val pad = 12 * dp
            val w = size.width - 2 * pad
            val box = 78 * dp
            ringedMedallion(news, Offset(size.width / 2f, pad + box / 2f), box)
            val t = words(m, title, w, 15f, true, align = TextAlign.Center)
            val l = words(m, lineText, w, 13f, false, align = TextAlign.Center)
            val lTop = size.height - pad - l.size.height
            put(t, pad, lTop - t.size.height, accent)
            if (liveLine) put(l, pad, lTop, Home3.Cream)
            line = WidgetLine(pad / dp, lTop / dp, w / dp, l.size.height / dp, true)
        }
    }
    return line
}

// -- the friend's widget (extra 4) ------------------------------------------------------------------

/** A friend the player picked for their own widget. */
data class WidgetFriend(val name: String, val picture: Int, val streak: Int, val online: Boolean, val playedToday: Boolean)

/**
 * The friend's widget: the friend's picture with the green dot when online, their run of
 * days, and «تحداه» to invite them to a table. Look A's walnut, as the main widget's default.
 */
fun DrawScope.drawFriendWidget(friend: WidgetFriend, measurer: TextMeasurer, corner: Dp = 22.dp) {
    val dp = 1.dp.toPx()
    val r = corner.toPx()
    clipPath(Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(r))) }) {
        cafeGround()
        val wide = size.width >= 300 * dp || size.width / size.height >= 1.5f
        val pad = 14 * dp
        val d = (if (wide) 92 else 64) * dp
        val left = size.width - pad - d
        val top = if (wide) (size.height - d) / 2f else pad
        val cc = Offset(left + d / 2f, top + d / 2f)
        clipPath(Path().apply { addOval(Rect(cc, d / 2f)) }) {
            translate(left, top) { scale(d / 100f, d / 100f, pivot = Offset.Zero) { drawPresetAvatar(friend.picture) } }
        }
        drawCircle(Home3.Edge, d / 2f - 1 * dp, cc, style = Stroke(2 * dp))
        if (friend.online) {
            val dot = d * 0.24f
            val dc = Offset(left + dot / 2f, top + d - dot / 2f)
            drawCircle(Home3.Online, dot / 2f, dc)
            drawCircle(Color(0xFF150D06), dot / 2f - 1 * dp, dc, style = Stroke(2 * dp))
        }
        val status = when {
            friend.online -> "أونلاين هسه"
            friend.playedToday -> "لعب اليوم"
            else -> "ما لعب اليوم"
        }
        if (wide) {
            val colRight = left - 12 * dp
            val colW = minOf(colRight - pad, 300 * dp)
            val colLeft = colRight - colW
            val n = words(measurer, friend.name, colW, 17f, true)
            val s = words(measurer, "🔥 ${friend.streak} يوم · $status", colW, 13f, false)
            val total = n.size.height + s.size.height + 8 * dp + 38 * dp
            var y = (size.height - total) / 2f
            put(n, colLeft, y, Felt.Parchment); y += n.size.height
            put(s, colLeft, y, if (friend.online) Home3.Online else Home3.Cream); y += s.size.height + 8 * dp
            buttons(measurer, "تحداه", colLeft, y, colW)
        } else {
            val w = size.width - 2 * pad
            val s = words(measurer, "🔥 ${friend.streak} · $status", w, 12f, false)
            val n = words(measurer, friend.name, w, 15f, true)
            val sTop = size.height - pad - s.size.height
            put(n, pad, sTop - n.size.height, Felt.Parchment)
            put(s, pad, sTop, if (friend.online) Home3.Online else Home3.Cream)
        }
    }
    drawRoundRect(Felt.Brass.copy(alpha = 0.7f), cornerRadius = CornerRadius(r), style = Stroke(1.5f * dp), topLeft = Offset(0.75f * dp, 0.75f * dp), size = Size(size.width - 1.5f * dp, size.height - 1.5f * dp))
}
