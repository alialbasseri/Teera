package com.teera.app.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.Felt
import com.teera.app.ui.theme.Messiri
import com.teera.app.ui.theme.Ruqaa
import com.teera.core.Board
import com.teera.core.BoardLayout
import com.teera.core.Frames
import com.teera.core.PublicProfile

/*
 * The pictures sent with a share: the profile's card and «لقطة الضربة». A group chat shows
 * a picture where it would only show a line of words, so a share reads as the game itself.
 * Both are drawn here once, for every platform, on a canvas of their own at a fixed size
 * (1080 by 1350, the upright picture WhatsApp and Instagram show whole); each platform
 * only turns the result into a PNG and hands it to its own share sheet.
 */

const val SHARE_WIDTH = 1080
const val SHARE_HEIGHT = 1350

/** The table's look on the picture: maroon felt, a gold rail, parchment words. */
private val FeltLit = Color(0xFF7E2430)
private val FeltDark = Color(0xFF5A1620)
private val RailGold = Color(0xFFE3C27A)
private val RailLit = Color(0xFFF6E3AE)
private val RailDeep = Color(0xFFA67C2E)
private val Walnut = Color(0xFF3A2616)

/** One pixel to a unit: the picture is the same size whatever screen drew it. */
private val PictureDensity = Density(1f, 1f)

private const val RAIL = 26f
private const val LIP = 10f

/**
 * The profile's card: their picture in its frame, their name, what they have done, and the
 * game's mark. [photo] is their own photo where they use one. Null if it could not be drawn,
 * so the share falls back to words.
 */
fun profilePicture(profile: PublicProfile, photo: ImageBitmap?, measurer: TextMeasurer): ImageBitmap? = picture {
    tableGround()
    // Each part sits under the one before it: fonts measure a little differently on each platform.
    var y = teeraMark(measurer, top = 56f)

    val disc = 340f
    avatarDisc(profile.avatar, profile.name, photo, profile.frame, Offset(size.width / 2f, y + 24f + disc / 2f), disc, measurer)
    y += 24f + disc + 20f

    y = words(measurer, profile.name.ifBlank { "لاعب" }, style(76f, bold = true), top = y, colour = Felt.Parchment)
    val record = profile.record
    val under = record?.titles?.takeIf { it.isNotEmpty() }?.joinToString(" · ")
        ?: record?.rank?.let { "المرتبة $it" }
    if (under != null) y = words(measurer, under, style(36f), top = y, colour = Felt.GoldLit)
    if (record != null) {
        val rate = if (record.matches > 0) " (${(record.wins * 100 + record.matches / 2) / record.matches}%)" else ""
        val line = "${record.wins} فوز من ${record.matches} مباراة$rate" + if (record.teeras > 0) " · ${record.teeras} طيرة" else ""
        y = words(measurer, line, style(46f, bold = true), top = y + 8f, colour = RailGold)
    }

    // Three tiles across: cups, the run of days, the likes.
    val tiles = listOf("${profile.cups}" to "كاس الأيام", "${profile.streak}" to "يوم ورا يوم", "${profile.likes}" to "لايك")
    val gap = 26f
    val tileWidth = (size.width - 2 * 100f - gap * 2) / 3f
    val tileTop = y + 28f
    var tileBottom = tileTop
    tiles.forEachIndexed { i, (value, label) ->
        // Read from the right, as the words are.
        val left = size.width - 100f - (i + 1) * tileWidth - i * gap
        tileBottom = statTile(measurer, value, label, left, tileTop, tileWidth)
    }

    y = tileBottom + 34f
    if (profile.code.isNotBlank()) y = words(measurer, "ضيفني برمز: ${profile.code}", style(40f, bold = true), top = y, colour = Felt.Parchment)
    words(measurer, ProfileNow.link, style(30f), top = y + 4f, colour = Felt.Muted)
}

/**
 * «لقطة الضربة»: the finished table as this player saw it from their chair ([quarterTurns],
 * as the table turns it), who won it and how, and the score. Null if it could not be drawn.
 */
fun finishShotPicture(board: Board, quarterTurns: Int, winnerLine: String, scoreLine: String, measurer: TextMeasurer): ImageBitmap? = picture {
    tableGround()
    val markBottom = teeraMark(measurer, top = 50f)

    // The bones on a felt of their own, set into the card like the table into its rail.
    val area = Rect(76f, markBottom + 18f, size.width - 76f, 1010f)
    val shape = RoundRect(area, CornerRadius(30f))
    drawRoundRect(Walnut, Offset(area.left - 8f, area.top - 8f), Size(area.width + 16f, area.height + 16f), CornerRadius(36f))
    clipPath(Path().apply { addRoundRect(shape) }) {
        drawRect(
            Brush.radialGradient(listOf(FeltLit, FeltDark), center = area.center, radius = area.maxDimension * 0.7f),
            topLeft = area.topLeft, size = area.size,
        )
        drawRect(
            Brush.radialGradient(listOf(Color(0x33FFC46B), Color.Transparent), center = Offset(area.center.x, area.top + area.height * 0.42f), radius = area.maxDimension * 0.55f),
            topLeft = area.topLeft, size = area.size,
        )
        drawRosette(area.center, area.minDimension * 0.30f, alpha = 0.08f)
        boardBones(board, quarterTurns, Rect(area.left + 20f, area.top + 20f, area.right - 20f, area.bottom - 20f))
    }
    drawRoundRect(RailGold.copy(alpha = 0.8f), area.topLeft, area.size, CornerRadius(30f), style = Stroke(3f))

    var y = words(measurer, winnerLine, style(58f, bold = true), top = area.bottom + 26f, colour = Felt.GoldLit)
    y = words(measurer, scoreLine, style(50f, bold = true), top = y + 4f, colour = Felt.Parchment)
    words(measurer, ProfileNow.link, style(30f), top = y + 8f, colour = Felt.Muted)
}

/** Draws [draw] on a new picture of the share's size; null if anything on the way failed. */
private fun picture(draw: DrawScope.() -> Unit): ImageBitmap? = runCatching {
    val bitmap = ImageBitmap(SHARE_WIDTH, SHARE_HEIGHT)
    CanvasDrawScope().draw(PictureDensity, Lang.current.direction, Canvas(bitmap), Size(SHARE_WIDTH.toFloat(), SHARE_HEIGHT.toFloat()), draw)
    bitmap
}.getOrNull()

private fun style(size: Float, bold: Boolean = false, family: FontFamily = Messiri) =
    TextStyle(fontFamily = family, fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.Center)

/**
 * One line of words across the card between [left] and [right], right to left, cut short
 * with an ellipsis rather than wrapped. Gives the bottom of the line.
 */
private fun DrawScope.words(
    measurer: TextMeasurer,
    text: String,
    style: TextStyle,
    top: Float,
    colour: Color,
    left: Float = 80f,
    right: Float = size.width - 80f,
    brush: Brush? = null,
): Float {
    val layout = measurer.measure(
        AnnotatedString(tr(text)),
        style = style,
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
        constraints = Constraints.fixedWidth((right - left).toInt().coerceAtLeast(1)),
        layoutDirection = Lang.current.direction,
        density = PictureDensity,
    )
    if (brush != null) drawText(layout, brush, Offset(left, top)) else drawText(layout, colour, Offset(left, top))
    return top + layout.size.height
}

/** The rail and the felt in it, with the lamp's light, the weave and the dotted gold line. */
private fun DrawScope.tableGround() {
    drawRect(Brush.verticalGradient(listOf(RailLit, RailGold, RailDeep)))
    // A hairline of light along the rail's top edge, as on the table.
    drawRect(Color.White.copy(alpha = 0.25f), Offset(0f, 0f), Size(size.width, 3f))
    drawRoundRect(Walnut, Offset(RAIL, RAIL), Size(size.width - RAIL * 2, size.height - RAIL * 2), CornerRadius(46f))
    val inset = RAIL + LIP
    val felt = Rect(inset, inset, size.width - inset, size.height - inset)
    clipPath(Path().apply { addRoundRect(RoundRect(felt, CornerRadius(38f))) }) {
        drawRect(Brush.radialGradient(listOf(FeltLit, FeltDark), center = Offset(size.width / 2f, size.height * 0.42f), radius = size.maxDimension * 0.72f))
        drawWeave(step = 12f)
        drawRect(Brush.radialGradient(listOf(Color(0x2EFFC46B), Color.Transparent), center = Offset(size.width / 2f, size.height * 0.36f), radius = size.maxDimension * 0.55f))
        drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.4f)), center = Offset(size.width / 2f, size.height * 0.45f), radius = size.maxDimension * 0.78f))
    }
    val dotted = 24f
    drawRoundRect(
        RailGold.copy(alpha = 0.6f),
        Offset(felt.left + dotted, felt.top + dotted),
        Size(felt.width - dotted * 2, felt.height - dotted * 2),
        CornerRadius(22f),
        style = Stroke(4f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f, 14f))),
    )
    listOf(
        Offset(felt.left + dotted, felt.top + dotted),
        Offset(felt.right - dotted, felt.top + dotted),
        Offset(felt.left + dotted, felt.bottom - dotted),
        Offset(felt.right - dotted, felt.bottom - dotted),
    ).forEach { drawRosette(it, radius = 16f, alpha = 0.9f) }
}

/**
 * The game's mark: طيرة in gold Ruq'ah over its shadow, with the zero-one that flies a game
 * either side. Gives its bottom.
 */
private fun DrawScope.teeraMark(measurer: TextMeasurer, top: Float): Float {
    val mark = style(110f, bold = true, family = Ruqaa)
    words(measurer, "طيرة", mark, top = top + 5f, colour = Color(0xFF2A0A0F))
    val bottom = words(
        measurer, "طيرة", mark, top = top, colour = RailGold,
        brush = Brush.verticalGradient(listOf(RailLit, Color(0xFFE8C06A), RailDeep), startY = top + 20f, endY = top + 150f),
    )
    val middle = (top + bottom) / 2f
    for (side in listOf(-1f, 1f)) {
        drawDominoAt(0, 1, Offset(size.width / 2f + side * 230f, middle), 92f, 46f, rotationDegrees = side * 72f)
    }
    return bottom
}

/** A picture in its frame (or a plain gold ring with none), as on the profile. */
private fun DrawScope.avatarDisc(avatar: String, name: String, photo: ImageBitmap?, frame: String, centre: Offset, diameter: Float, measurer: TextMeasurer) {
    val def = Frames.byId(frame)?.takeIf { HouseAdsNow.features.frames }
    val inner = if (def != null) diameter * 0.8f else diameter * 0.84f
    // A soft shadow under the picture, so it sits on the felt.
    drawCircle(Color.Black.copy(alpha = 0.35f), inner / 2f + 18f, centre.copy(y = centre.y + 10f))
    if (def == null) {
        drawCircle(
            Brush.sweepGradient(listOf(RailLit, RailDeep, Color(0xFFFFF8DD), RailGold, RailLit), centre),
            radius = inner / 2f + 14f, center = centre,
        )
    }
    val left = centre.x - inner / 2f
    val top = centre.y - inner / 2f
    clipPath(Path().apply { addOval(Rect(left, top, left + inner, top + inner)) }) {
        val preset = avatar.removePrefix("p:").toIntOrNull()?.takeIf { avatar.startsWith("p:") && it in PRESET_AVATARS.indices }
        when {
            avatar == "photo" && photo != null -> {
                // Cropped to a square from the middle, as the app shows it.
                val side = minOf(photo.width, photo.height)
                drawImage(
                    photo,
                    srcOffset = IntOffset((photo.width - side) / 2, (photo.height - side) / 2),
                    srcSize = IntSize(side, side),
                    dstOffset = IntOffset(left.toInt(), top.toInt()),
                    dstSize = IntSize(inner.toInt(), inner.toInt()),
                )
            }
            preset != null -> translate(left, top) { scale(inner / 100f, pivot = Offset.Zero) { drawPresetAvatar(preset) } }
            else -> {
                drawCircle(Felt.Lapis, inner / 2f, centre)
                val letter = name.trim().take(1).ifEmpty { "؟" }
                val layout = measurer.measure(
                    AnnotatedString(letter),
                    style = style(inner * 0.45f, bold = true),
                    layoutDirection = Lang.current.direction,
                    density = PictureDensity,
                )
                drawText(layout, Felt.Parchment, Offset(centre.x - layout.size.width / 2f, centre.y - layout.size.height / 2f))
            }
        }
    }
    if (def != null) {
        // The ring is drawn for a square of its own size, as FrameRing draws it.
        inset(centre.x - diameter / 2f, centre.y - diameter / 2f, size.width - centre.x - diameter / 2f, size.height - centre.y - diameter / 2f) {
            drawFrame(def, 0f)
        }
    }
}

/** A figure and what it counts, on a dark tile with a gold edge, [width] wide from [left]. Gives its bottom. */
private fun DrawScope.statTile(measurer: TextMeasurer, value: String, label: String, left: Float, top: Float, width: Float): Float {
    // The words are measured first, so the tile is as tall as they need.
    val inner = Rect(left + 8f, top, left + width - 8f, top)
    val valueLayout = measurer.measure(AnnotatedString(tr(value)), style(66f, bold = true), overflow = TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints.fixedWidth(inner.width.toInt()), layoutDirection = Lang.current.direction, density = PictureDensity)
    val labelLayout = measurer.measure(AnnotatedString(tr(label)), style(30f), overflow = TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints.fixedWidth(inner.width.toInt()), layoutDirection = Lang.current.direction, density = PictureDensity)
    val height = 14f + valueLayout.size.height + labelLayout.size.height + 14f
    drawRoundRect(Color(0x66120B05), Offset(left, top), Size(width, height), CornerRadius(28f))
    drawRoundRect(RailGold.copy(alpha = 0.45f), Offset(left, top), Size(width, height), CornerRadius(28f), style = Stroke(2.5f))
    drawText(valueLayout, Felt.Parchment, Offset(inner.left, top + 14f))
    drawText(labelLayout, Felt.Muted, Offset(inner.left, top + 14f + valueLayout.size.height))
    return top + height
}

/** The bones as BoardView lays them, fitted into [area]. */
private fun DrawScope.boardBones(board: Board, quarterTurns: Int, area: Rect) {
    if (board.isEmpty) return
    val (reachAcross, reachDown) = snakeReach(area.width, area.height, SNAKE_UNITS_ACROSS)
    val (reachX, reachY) = if (quarterTurns % 2 == 0) reachAcross to reachDown else reachDown to reachAcross
    val layout = BoardLayout.compute(board, reachX, reachY).turned(quarterTurns)
    val frame = frameFor(layout, area.width, area.height)
    translate(area.left, area.top) {
        for (placement in layout.placements) {
            // The face nearer the middle points inwards, as on the table.
            val inward = placement.dirX < 0 || placement.dirY < 0
            drawDominoAt(
                leftFace = if (inward) placement.outer else placement.inner,
                rightFace = if (inward) placement.inner else placement.outer,
                centre = frame.pointOf(placement.centreX, placement.centreY),
                width = BoardLayout.TILE_LENGTH * frame.unit * 0.97f,
                height = BoardLayout.TILE_WIDTH * frame.unit * 0.97f,
                rotationDegrees = placement.rotationDegrees + frame.twist,
                highlight = if (placement.isCentre) Felt.Brass.copy(alpha = 0.75f) else null,
            )
        }
    }
}

/**
 * «شهرك بطيرة»: the month's card to share, on the same felt and rail as the profile's card:
 * the game's mark, the month, its four numbers, what the player said most and the link.
 */
fun monthPicture(card: com.teera.core.MonthCard, measurer: TextMeasurer): ImageBitmap? = picture {
    tableGround()
    var y = teeraMark(measurer, top = 56f)
    y = words(measurer, "شهري بطيرة", style(70f, bold = true), top = y + 30f, colour = Felt.Parchment)
    y = words(measurer, InsightNow.monthName(card.month), style(44f), top = y, colour = Felt.GoldLit)
    val tiles = listOf("${card.games}" to "جيم", "${card.winRate}%" to "فوز", "${card.teeras}" to "طيرة")
    val gap = 26f
    val tileWidth = (size.width - 2 * 100f - gap * 2) / 3f
    val tileTop = y + 50f
    var tileBottom = tileTop
    tiles.forEachIndexed { i, (value, label) ->
        val left = size.width - 100f - (i + 1) * tileWidth - i * gap
        tileBottom = statTile(measurer, value, label, left, tileTop, tileWidth)
    }
    y = tileBottom + 40f
    y = words(measurer, "${card.matches} مباراة · ${card.xs} اكس", style(44f, bold = true), top = y, colour = RailGold)
    InsightNow.emoteWords(card.favouriteEmote).takeIf { it.isNotBlank() }?.let { y = words(measurer, "أكثر شي گلته: «$it»", style(40f), top = y + 10f, colour = Felt.Parchment) }
    words(measurer, ProfileNow.link, style(30f), top = y + 24f, colour = Felt.Muted)
}

/**
 * Item 29: a cup won, for the group. The game's mark, the cup in its metal under the lamp,
 * its name in Ruq'ah, what it was for, and who won it. Null if it could not be drawn.
 */
fun cupPicture(award: CupAward, playerName: String, measurer: TextMeasurer): ImageBitmap? = picture {
    tableGround()
    val markBottom = teeraMark(measurer, top = 50f)
    val c = Offset(size.width / 2f, markBottom + 300f)
    drawCircle(Brush.radialGradient(listOf(Color(0x66FFC46B), Color(0x14FFC46B), Color.Transparent), center = c, radius = 360f), 360f, c)
    drawRosette(c, radius = 300f, alpha = 0.12f)
    drawOval(Color.Black.copy(alpha = 0.3f), Offset(c.x - 130f, c.y + 205f), Size(260f, 34f))
    drawCup(award.metal, c, 440f)
    var y = c.y + 262f
    val title = style(104f, bold = true, family = Ruqaa)
    words(measurer, award.title, title, top = y + 5f, colour = Color(0xFF2A0A0F))
    y = words(
        measurer, award.title, title, top = y, colour = RailGold,
        brush = Brush.verticalGradient(listOf(award.metal.lit, award.metal.mid, award.metal.deep), startY = y + 20f, endY = y + 140f),
    )
    y = words(measurer, award.line, style(44f, bold = true), top = y + 30f, colour = Felt.Parchment)
    y = words(measurer, playerName.ifBlank { "لاعب" }, style(40f), top = y + 10f, colour = Felt.GoldLit)
    words(measurer, ProfileNow.link, style(30f), top = y + 10f, colour = Felt.Muted)
}
