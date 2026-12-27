package com.teera.app.ui

import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.Felt
import kotlinx.coroutines.launch

/*
 * The pieces of the 3.0 home and its pages (design/3.0, Home3 and Friends3), drawn to the
 * mockups' sizes and colours: a raised gold slab for the main action, chunky walnut tiles,
 * dark cards edged in gold, and a floating pill of a menu along the bottom.
 */

internal object Home3 {
    val GoldTop = Color(0xFFFFF0C2)
    val GoldMid = Color(0xFFEBC56E)
    val GoldLow = Color(0xFFC99A45)
    val GoldDeep = Color(0xFFA67C2E)
    val GoldInk = Color(0xFF2E1C0C)
    val GoldFoot = Color(0xFF5A3B1C)
    val Edge = Color(0xFFC4923F)
    val Cream = Color(0xFFE2C88E)
    val Soft = Color(0xFFD9C29A)
    val Lapis = Color(0xFF16355F)
    val LapisLit = Color(0xFF2B5DA8)
    val Online = Color(0xFF5FD07A)

    val gold = Brush.verticalGradient(0f to GoldTop, 0.38f to GoldMid, 0.78f to GoldLow, 1f to GoldDeep)
    val card = Brush.verticalGradient(listOf(Color(0xF02A1B0E), Color(0xF0150D06)))
    val chunk = Brush.verticalGradient(listOf(Color(0xFF4A2E16), Color(0xFF2E1C0C)))
    val disc = Brush.radialGradient(listOf(GoldTop, Color(0xFFE8C06A), GoldDeep))
}

/** A dark card edged in gold: the profile strip, small round buttons, the code box. */
internal fun Modifier.goldCard(shape: androidx.compose.ui.graphics.Shape): Modifier =
    this.shadow(10.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
        .clip(shape)
        .background(Home3.card)
        .border(1.dp, Home3.GoldDeep, shape)

/** The raised gold of the main action, with its darker foot showing under it. */
@Composable
internal fun GoldSlab(
    modifier: Modifier = Modifier,
    corner: Dp = 18.dp,
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(corner)
    Box(modifier.padding(bottom = 5.dp)) {
        // The foot: the slab's own thickness, a shade down.
        Box(Modifier.matchParentSize().offset(y = 5.dp).clip(shape).background(Home3.GoldFoot))
        Box(
            Modifier
                .matchParentSize()
                .clip(shape)
                .background(if (enabled) Home3.gold else Brush.verticalGradient(listOf(Color(0xFF9C8866), Color(0xFF6E5A3A))))
                .border(1.dp, Color(0x80FFF8DD), shape)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}

/** A chunky walnut tile: one of the three ways to play under the gold button. */
@Composable
internal fun ChunkTile(
    title: String,
    sub: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    height: Dp = 100.dp,
    tag: String = title,
) {
    val shape = RoundedCornerShape(16.dp)
    Box(modifier.padding(bottom = 4.dp)) {
        Box(Modifier.matchParentSize().offset(y = 4.dp).clip(shape).background(Color(0xFF120B05)))
        Column(
            Modifier
                .fillMaxWidth()
                .height(height)
                .clip(shape)
                .background(Home3.chunk)
                .border(1.5.dp, Home3.Edge, shape)
                .clickable(onClick = onClick)
                .testTag(tag)
                // Clear of the gold edge on every side, whatever the phone's text size.
                .padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // The two lines take what they really need, whatever the phone's font and text size,
            // and the disc gets what is left: the words are never cut.
            androidx.compose.foundation.layout.BoxWithConstraints(
                Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val disc = minOf(maxHeight - 4.dp, 42.dp)
                if (disc >= 20.dp) GoldDisc(icon, disc)
            }
            // Each a line that gets a little smaller in a long translation rather than end in «…» (alignment round, Dec 27).
            FitLine(title, color = Felt.Parchment, style = androidx.compose.material3.LocalTextStyle.current.copy(fontSize = 14.5.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold))
            if (sub.isNotEmpty()) FitLine(sub, color = Home3.Soft, style = androidx.compose.material3.LocalTextStyle.current.copy(fontSize = 11.sp, lineHeight = 15.sp))
        }
        if (badge != null) {
            Text(
                badge,
                color = Color.White,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF1F7A3A))
                    .padding(horizontal = 6.dp),
            )
        }
    }
}

/** A gold coin with an icon pressed into it. */
@Composable
internal fun GoldDisc(icon: ImageVector, size: Dp, ink: Color = Color(0xFF3A2616)) {
    Box(
        Modifier
            .size(size)
            .shadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(Home3.disc)
            .border(1.5.dp, Home3.GoldFoot, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(size * 0.52f))
    }
}

/** A small round button in the corner: the trophy, the theme. */
@Composable
internal fun CornerButton(icon: ImageVector, label: String, tag: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(44.dp)
            .goldCard(CircleShape)
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = Felt.GoldLit, modifier = Modifier.size(22.dp))
    }
}

/**
 * The run of days under the cup (item 8; 2.0 had it there): the fire in the same gold round
 * button, and the days in a gold tag at its foot, like the level on the picture.
 */
@Composable
internal fun DayBadge(days: Int?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shown = days != null && days > 0
    Box(modifier.size(44.dp)) {
        Box(
            Modifier.size(44.dp).goldCard(CircleShape).clickable(onClick = onClick).testTag("daily-badge"),
            contentAlignment = Alignment.Center,
        ) {
            // The fire sits a little higher while the days' tag is under it.
            Icon(
                Icons.Rounded.LocalFireDepartment, contentDescription = "أيامي", tint = Color(0xFFFF9F43),
                modifier = Modifier.size(22.dp).offset(y = if (shown) (-4).dp else 0.dp),
            )
        }
        if (shown) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = 5.dp)
                    .height(17.dp)
                    .widthIn(min = 20.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Home3.gold)
                    .padding(horizontal = 5.dp)
                    .testTag("daily-days"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "$days",
                    color = Home3.GoldInk,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(
                        // The tag keeps its 17dp height, so its number grows only a little at big text.
                        fontSize = 11.sp.capped(),
                        lineHeight = 12.sp.capped(),
                        lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                            androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                            androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
                        ),
                    ),
                )
            }
        }
    }
}

/**
 * The game's medallion: a lapis disc rimmed in gold and the twelve-petalled Assyrian
 * rosette on it, alone, nothing laid behind it (Ali, 18 Dec).
 */
@Composable
internal fun RosetteMedallion(size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) { drawRosetteMedallion() }
}

/** The medallion filling this canvas's square, for a canvas of one's own (the widget). */
internal fun DrawScope.drawRosetteMedallion(
    c: Offset = Offset(this.size.width / 2f, this.size.height / 2f),
    outer: Float = this.size.minDimension / 2f,
) {
    drawCircle(Color.Black.copy(alpha = 0.45f), outer, c + Offset(2f, outer * 0.06f))
    drawCircle(Home3.Lapis, outer * 0.97f, c)
    // Winter: an icy rim in place of the gold (gen5.py).
    val rim = if (com.teera.app.ui.theme.Looks.winter) {
        Brush.sweepGradient(listOf(Color.White, Color(0xFF9CC4FF), Color(0xFFE8F3FF), Color(0xFF5E8FD6), Color.White), c)
    } else Brush.verticalGradient(0f to Home3.GoldTop, 0.38f to Home3.GoldMid, 0.78f to Home3.GoldLow, 1f to Home3.GoldDeep, startY = c.y - outer, endY = c.y + outer)
    drawCircle(rim, outer * 0.97f, c, style = Stroke(outer * 0.045f))
    drawCircle(
        Color(0xFFE8C06A), outer * 0.88f, c,
        style = Stroke(outer * 0.008f + 0.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(outer * 0.02f, outer * 0.035f))),
    )
    drawAssyrianRosette(c, outer * 0.80f)
}

/** design/3.0 gen4.py rosette2: twelve gold petals, twelve pale ones between, a lapis eye. */
internal fun DrawScope.drawAssyrianRosette(c: Offset, r: Float) {
    // Deep gold at the heart, lit towards the tips, as the mockup's petals catch the lamp.
    val gold = Brush.radialGradient(0.25f to Home3.GoldDeep, 0.6f to Color(0xFFE2B45A), 1f to Color(0xFFFFE6A8), center = c, radius = r)
    val big = Path().apply {
        moveTo(c.x, c.y - r * 0.30f)
        cubicTo(c.x - r * 0.20f, c.y - r * 0.45f, c.x - r * 0.16f, c.y - r * 0.86f, c.x, c.y - r)
        cubicTo(c.x + r * 0.16f, c.y - r * 0.86f, c.x + r * 0.20f, c.y - r * 0.45f, c.x, c.y - r * 0.30f)
        close()
    }
    val small = Path().apply {
        moveTo(c.x, c.y - r * 0.22f)
        cubicTo(c.x - r * 0.10f, c.y - r * 0.30f, c.x - r * 0.08f, c.y - r * 0.52f, c.x, c.y - r * 0.58f)
        cubicTo(c.x + r * 0.08f, c.y - r * 0.52f, c.x + r * 0.10f, c.y - r * 0.30f, c.x, c.y - r * 0.22f)
        close()
    }
    val line = (r * 0.012f).coerceAtLeast(0.8f)
    for (i in 0 until 12) rotate(i * 30f, c) {
        drawPath(big, gold)
        drawPath(big, Color(0xFF6E4A18), style = Stroke(line))
        drawLine(Color(0xFF8A6420), Offset(c.x, c.y - r * 0.36f), Offset(c.x, c.y - r * 0.82f), line)
    }
    for (i in 0 until 12) rotate(i * 30f + 15f, c) {
        drawPath(small, Home3.GoldTop.copy(alpha = 0.9f))
        drawPath(small, Color(0xFF8A6420), style = Stroke(line * 0.8f))
    }
    drawCircle(gold, r * 0.24f, c)
    drawCircle(Color(0xFF6E4A18), r * 0.24f, c, style = Stroke(line))
    drawCircle(Color(0xFF1E3F73), r * 0.15f, c)
    drawCircle(Home3.GoldTop, r * 0.15f, c, style = Stroke(line * 1.4f))
    drawCircle(Color(0xFFE8C06A), r * 0.06f, c)
}

/** طيرة in Ruq'ah, gold, with its shadow under it like the mockup's. */
@Composable
internal fun GoldLogo(size: androidx.compose.ui.unit.TextUnit) {
    val style = MaterialTheme.typography.displayLarge.copy(fontSize = size, lineHeight = size * 1.1f)
    Box {
        Text("طيرة", style = style, color = Color(0xFF4A2E16), modifier = Modifier.offset(y = 3.dp))
        Text("طيرة", style = style.copy(brush = Brush.verticalGradient(listOf(Home3.GoldTop, Color(0xFFE8C06A), Home3.GoldDeep))))
    }
}

/** Who you are: picture, name, title, run of days and dinars. The whole strip opens the profile. */
@Composable
internal fun ProfileStrip(
    name: String,
    title: String?,
    level: Int?,
    streak: Int?,
    dinars: Int?,
    avatar: @Composable (Dp) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onStreak: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier
            .fillMaxWidth()
            .height(64.dp)
            .goldCard(shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag("profile"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(50.dp)) {
            Box(
                Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(Brush.sweepGradient(listOf(Home3.GoldTop, Home3.GoldLow, Color(0xFFFFF8DD), Home3.GoldDeep, Home3.GoldTop)))
                    .padding(3.dp)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center,
            ) { avatar(44.dp) }
            if (level != null && level > 0) {
                Text(
                    "$level",
                    color = Home3.GoldInk,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 5.dp, y = 3.dp)
                        .widthIn(min = 20.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Home3.gold)
                        .padding(horizontal = 4.dp),
                )
            }
        }
        Column(Modifier.weight(1f)) {
            // A little smaller, then the first name alone, rather than cut with «…» (alignment round, Dec 27).
            val shownName = name.trim().ifEmpty { "لاعب" }
            FitLine(
                shownName, color = Felt.Parchment, textAlign = TextAlign.Start,
                style = androidx.compose.material3.LocalTextStyle.current.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                short = shownName.substringBefore(' ').takeIf { it != shownName },
            )
            if (!title.isNullOrBlank()) FitLine(title, color = Home3.Cream, textAlign = TextAlign.Start, style = androidx.compose.material3.LocalTextStyle.current.copy(fontSize = 12.sp))
        }
        if (streak != null) Chip("🔥", "$streak", onStreak)
        if (dinars != null) Chip("🪙", grouped(dinars))
    }
}

@Composable
private fun Chip(mark: String, value: String, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .let { if (onClick != null) it.clickable(onClick = onClick).testTag("daily") else it }
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x8C000000))
            .border(1.dp, Home3.GoldDeep.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        CoinText(mark, fontSize = 14.sp)
        Text(value, color = Felt.Parchment, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** A thin banner for the season or an event; a tap opens its page. */
@Composable
internal fun EventBanner(title: String, line: String, progress: String?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .shadow(8.dp, shape)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Color(0xF21E3F73), Color(0xF216355F))))
            .border(1.dp, Color(0x669CC4FF), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag("event"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Rounded.AcUnit, contentDescription = null, tint = Color(0xFFDDEBFF), modifier = Modifier.size(24.dp))
        Text(
            buildAnnotated(title, line),
            color = Color(0xFFEAF2FF),
            fontSize = 13.sp,
            // Two lines where one is too short (an open Fold folded, big text) rather than «…» (item 20).
            lineHeight = 16.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (progress != null) {
            Text(
                progress,
                color = Home3.Lapis,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(Color(0xFFDDEBFF)).padding(horizontal = 8.dp, vertical = 1.dp),
            )
        }
    }
}

private fun buildAnnotated(bold: String, rest: String) = androidx.compose.ui.text.buildAnnotatedString {
    pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold))
    append(bold)
    pop()
    if (rest.isNotEmpty()) append(" · $rest")
}

/** The quiet links, POWERED BY TECH VISION and the version: the foot of the home. */
@Composable
internal fun HomeFooter(links: List<Pair<String, () -> Unit>>, compact: Boolean = false, dotOn: String? = null) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            links.forEachIndexed { i, (text, open) ->
                if (i > 0) Text("◆", color = Felt.BrassDim, fontSize = 9.sp)
                Row(
                    Modifier.clickable(onClick = open).padding(vertical = 4.dp).testTag("link:$text"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(text, color = Home3.Cream, fontSize = 13.sp, maxLines = 1)
                    // «جديد»: the menu's own badge colour, until the player opens it (item 7 idea 3).
                    if (text == dotOn) {
                        Box(
                            Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFC4501C))
                                .border(1.5.dp, Color(0xFF1E1309), CircleShape).testTag("news-dot"),
                        )
                    }
                }
            }
        }
        PoweredBy()
        Text("نسخة ${com.teera.app.AppInfo.VERSION_NAME}", color = Color(0xFF9C8866), fontSize = 11.sp)
    }
}

/** POWERED BY TECH VISION, set in gold capitals between two hairlines; a tap opens the store. */
@Composable
internal fun PoweredBy() {
    val links = androidx.compose.ui.platform.LocalUriHandler.current
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.clickable { runCatching { links.openUri(TECH_VISION_URL) } }.testTag("techVision"),
        ) {
            Box(Modifier.width(34.dp).height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, Home3.GoldLow))))
            Text("POWERED BY", color = Color(0xFFBFA982), fontSize = 10.sp, letterSpacing = 2.5.sp, maxLines = 1, softWrap = false)
            Text(
                "TECH VISION",
                maxLines = 1,
                softWrap = false,
                style = TextStyle(
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    letterSpacing = 1.5.sp,
                    brush = Brush.verticalGradient(listOf(Home3.GoldTop, Color(0xFFE8C06A), Home3.GoldDeep)),
                ),
            )
            Box(Modifier.width(34.dp).height(1.dp).background(Brush.horizontalGradient(listOf(Home3.GoldLow, Color.Transparent))))
        }
    }
}

/** What the floating menu takes from the foot of the screen, its raised coin included. */
internal val NAV_HEIGHT = 118.dp

/** The places the bottom menu goes to. */
enum class HomeTab(val label: String) { QUESTS("المهام"), LEAGUE("الدوري"), HOME("الرئيسية"), SHOP("المتجر"), PROFILE("البروفايل") }

/** The floating pill along the bottom, the home raised in the middle as a gold coin. */
@Composable
internal fun PillNav(
    active: HomeTab?,
    onTab: (HomeTab) -> Unit,
    modifier: Modifier = Modifier,
    badges: Map<HomeTab, Int> = emptyMap(),
    /** Tabs the admin page has switched off: the rest of their side shares its half, the home stays in the middle. */
    hidden: Set<HomeTab> = emptySet(),
) {
    val shape = RoundedCornerShape(33.dp)
    val homeOpen = active == null || active == HomeTab.HOME
    Box(modifier.fillMaxWidth().height(NAV_HEIGHT).padding(horizontal = 14.dp).padding(bottom = 14.dp), contentAlignment = Alignment.BottomCenter) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(66.dp)
                .then(if (com.teera.app.ui.theme.Looks.winter) Modifier.snowCap(9.dp, 30.dp) else Modifier)
                .shadow(14.dp, shape)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(Color(0xF52E1E10), Color(0xF5120B05))))
                .border(1.5.dp, Home3.Edge, shape),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Two tabs each side of the home coin, each side its own half, so a tab switched off
            // leaves its neighbour centred on that side and the coin where it always is.
            val home = HomeTab.entries.indexOf(HomeTab.HOME)
            val sides = listOf(HomeTab.entries.take(home), HomeTab.entries.drop(home + 1))
            sides.forEachIndexed { side, tabs ->
                if (side == 1) Spacer(Modifier.weight(1f))
                Row(Modifier.weight(tabs.size.toFloat()).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
                tabs.filter { it !in hidden }.forEach { tab ->
                    Column(
                        Modifier.weight(1f).height(60.dp).clip(RoundedCornerShape(20.dp)).clickable { onTab(tab) }.testTag("tab:${tab.name}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box {
                            Icon(iconOf(tab), contentDescription = null, tint = if (active == tab) Home3.GoldTop else Color(0xFFE8CF98), modifier = Modifier.size(23.dp))
                            badges[tab]?.takeIf { it > 0 }?.let {
                                Text(
                                    "$it", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 10.dp, y = (-4).dp).size(18.dp)
                                        .clip(CircleShape).background(Color(0xFFC4501C)).border(2.dp, Color(0xFF1E1309), CircleShape),
                                )
                            }
                        }
                        // Five names share the bar: each a line that gets a little smaller rather than
                        // touch its neighbour in a long translation at big text (alignment round, Dec 27).
                        FitLine(
                            tab.label, color = if (active == tab) Home3.GoldTop else Color(0xFFE2D2B2),
                            style = androidx.compose.material3.LocalTextStyle.current.copy(
                                fontSize = 11.5.sp, fontWeight = if (active == tab) FontWeight.Bold else FontWeight.Normal,
                            ),
                            modifier = Modifier.padding(horizontal = 2.dp),
                        )
                        // The open page's mark: a short gold bar under its name.
                        Box(
                            Modifier.padding(top = 2.dp).size(18.dp, 3.dp).clip(RoundedCornerShape(2.dp))
                                .background(if (active == tab) Home3.GoldTop else Color.Transparent),
                        )
                    }
                }
                }
            }
        }
        // The home: a gold coin standing up out of the pill.
        Column(
            Modifier.align(Alignment.BottomCenter).offset(y = (-6).dp).clickable { onTab(HomeTab.HOME) }.testTag("tab:HOME"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .size(66.dp)
                    .shadow(10.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Home3.Edge)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2E1E10))
                    .padding(3.dp)
                    .clip(CircleShape)
                    // Gold when the home is the page open; walnut with a gold house on any other.
                    .background(if (homeOpen) Home3.gold else Brush.verticalGradient(listOf(Color(0xFF3A2614), Color(0xFF1E1309)))),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Home, contentDescription = null, tint = if (homeOpen) Home3.GoldInk else Color(0xFFE8CF98), modifier = Modifier.size(30.dp)) }
            Spacer(Modifier.height(2.dp))
            Text(
                HomeTab.HOME.label, color = if (homeOpen) Color(0xFFF6DE9C) else Color(0xFFE2D2B2), fontSize = 12.sp, lineHeight = 14.sp,
                fontWeight = if (homeOpen) FontWeight.Bold else FontWeight.Normal,
            )
        }
    }
}

private fun iconOf(tab: HomeTab): ImageVector = when (tab) {
    HomeTab.QUESTS -> Icons.Rounded.TaskAlt
    HomeTab.LEAGUE -> Icons.Rounded.EmojiEvents
    HomeTab.HOME -> Icons.Rounded.Home
    HomeTab.SHOP -> Icons.Rounded.ShoppingBag
    HomeTab.PROFILE -> Icons.Rounded.Person
}

/** A page's head: the round back button and its title. */
@Composable
internal fun PageHead(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(70.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CornerButton(Icons.AutoMirrored.Rounded.ArrowBack, "رجوع", "back", onBack)
        Text(title, color = Felt.Parchment, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** One of this player's people, for the friends page's row of cards. */
data class FriendCard(val id: String, val name: String, val online: Boolean, val avatar: @Composable (Dp) -> Unit)

/**
 * «العب ويا جماعتك» (design/3.0 Friends3): back to your room, a new room, the same Wi-Fi, a
 * room's code, and your people as cards in a row that pages sideways (nothing scrolls down).
 */
@Composable
internal fun FriendsPlayPage(
    lastRoom: String?,
    connecting: Boolean,
    waking: Boolean,
    hasInternetServer: Boolean,
    friends: List<FriendCard>,
    onBack: () -> Unit,
    onRejoin: (String) -> Unit,
    onHost: () -> Unit,
    onWifi: (() -> Unit)?,
    onJoin: (String) -> Unit,
    onManageFriends: () -> Unit,
    onInvite: (() -> Unit)? = null,
) {
    var code by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    Box(Modifier.fillMaxSize().background(Color(0xB8120A04))) {
        Column(Modifier.fillMaxSize()) {
            PageHead("العب ويا جماعتك", onBack)
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 20.dp).padding(bottom = NAV_HEIGHT)) {
                val tight = maxHeight < 520.dp
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(if (tight) 8.dp else 12.dp)) {
                    if (lastRoom != null) {
                        GoldSlab(Modifier.fillMaxWidth().height(if (tight) 62.dp else 76.dp), onClick = { onRejoin(lastRoom) }) {
                            Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                androidx.compose.runtime.CompositionLocalProvider(
                                    androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        lastRoom.forEach { ch ->
                                            Box(Modifier.size(20.dp, 28.dp).clip(RoundedCornerShape(5.dp)).background(Home3.GoldInk), contentAlignment = Alignment.Center) {
                                                Text("$ch", color = Color(0xFFF6DE9C), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                                Column(Modifier.weight(1f)) {
                                    Text("ارجع لغرفتك", color = Home3.GoldInk, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                    Text("الغرفة $lastRoom", color = Home3.GoldFoot, fontSize = 12.sp)
                                }
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = Home3.GoldInk)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ChunkTile(
                            when {
                                connecting && waking -> "السيرفر يحمى…"
                                connecting -> "يتصل…"
                                else -> "افتح غرفة جديدة"
                            },
                            "", Icons.Rounded.Add,
                            onClick = { if (!connecting && hasInternetServer) onHost() },
                            modifier = Modifier.weight(1f), height = if (tight) 76.dp else 96.dp, tag = "host",
                        )
                        if (onWifi != null) ChunkTile("بنفس الواي فاي", "", Icons.Rounded.Wifi, onWifi, Modifier.weight(1f), height = if (tight) 76.dp else 96.dp, tag = "wifi")
                    }
                    Section("عندك كود غرفة؟")
                    val box = RoundedCornerShape(16.dp)
                    Row(Modifier.fillMaxWidth().height(56.dp).goldCard(box), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.foundation.text.BasicTextField(
                            value = code,
                            onValueChange = { code = it.uppercase().filter(Char::isLetterOrDigit).take(4) },
                            singleLine = true,
                            textStyle = TextStyle(color = Felt.Parchment, fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = 6.sp),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(Felt.Brass),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters,
                                imeAction = androidx.compose.ui.text.input.ImeAction.Go,
                            ),
                            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onGo = { if (code.length == 4) onJoin(code) }),
                            modifier = Modifier.weight(1f).padding(horizontal = 14.dp).testTag("code"),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (code.isEmpty()) Text("اكتب الكود هنا", color = Felt.Muted, fontSize = 15.sp)
                                    inner()
                                }
                            },
                        )
                        Box(
                            Modifier.width(92.dp).fillMaxSize()
                                .background(if (code.length == 4 && !connecting) Home3.gold else Brush.verticalGradient(listOf(Color(0xFF6E5A3A), Color(0xFF4A3A22))))
                                .clickable(enabled = code.length == 4 && !connecting) { onJoin(code) }
                                .testTag("join"),
                            contentAlignment = Alignment.Center,
                        ) { Text("ادخل", color = Home3.GoldInk, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                    }
                    val online = friends.count { it.online }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { Section(if (friends.isEmpty()) "جماعتك" else "جماعتك · $online أونلاين") }
                        if (onInvite != null) {
                            Row(
                                Modifier.clip(RoundedCornerShape(14.dp)).background(Home3.gold).clickable(onClick = onInvite)
                                    .padding(horizontal = 12.dp, vertical = 6.dp).testTag("invite"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) { Text("🎁 ادعي صديق", color = Home3.GoldInk, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                    FriendsRow(friends, onManageFriends)
                }
            }
        }
    }
}

@Composable
private fun Section(text: String) {
    Text(text, color = Home3.Cream, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp, start = 2.dp))
}

/** People as cards in one row: it pages sideways, with an arrow and dots saying there is more. */
@Composable
private fun FriendsRow(friends: List<FriendCard>, onManage: () -> Unit) {
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val sorted = remember(friends) { friends.sortedByDescending { it.online } }
    val more by remember { derivedStateOf { list.canScrollForward } }
    val pages = ((sorted.size + 1) + 2) / 3
    val page by remember { derivedStateOf { (list.firstVisibleItemIndex + 2) / 3 } }
    Box(Modifier.fillMaxWidth()) {
        LazyRow(state = list, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().testTag("friendsRow")) {
            items(sorted, key = { it.id }) { friend -> FriendTile(friend, onManage) }
            item("add") {
                Column(
                    Modifier.width(104.dp).height(150.dp).goldCard(RoundedCornerShape(16.dp)).clickable(onClick = onManage).testTag("manageFriends"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    GoldDisc(Icons.Rounded.Groups, 48.dp)
                    Spacer(Modifier.height(8.dp))
                    Text("ضيف أو رتّب جماعتك", color = Felt.Parchment, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 6.dp))
                }
            }
        }
        if (more) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = 10.dp)
                    .size(36.dp)
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Home3.gold)
                    .border(1.5.dp, Home3.Edge, CircleShape)
                    .clickable { scope.launch { list.animateScrollToItem((list.firstVisibleItemIndex + 3).coerceAtMost(sorted.size)) } }
                    .testTag("moreFriends"),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.ChevronLeft, contentDescription = "جماعة أكثر", tint = Home3.GoldInk, modifier = Modifier.size(20.dp)) }
        }
    }
    if (pages > 1) {
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.Center) {
            repeat(pages) { i ->
                Box(
                    Modifier.padding(horizontal = 2.5.dp).height(5.dp).width(if (i == page) 16.dp else 5.dp)
                        .clip(RoundedCornerShape(3.dp)).background(if (i == page) Color(0xFFE8C06A) else Felt.BrassDim),
                )
            }
        }
    }
}

@Composable
private fun FriendTile(friend: FriendCard, onOpen: () -> Unit) {
    Column(
        Modifier.width(104.dp).height(150.dp).goldCard(RoundedCornerShape(16.dp)).clickable(onClick = onOpen).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(48.dp)) {
            Box(Modifier.size(48.dp).clip(CircleShape).border(2.dp, Home3.Edge, CircleShape).padding(2.dp).clip(CircleShape)) { friend.avatar(44.dp) }
            if (friend.online) Box(
                Modifier.align(Alignment.BottomStart).size(12.dp).clip(CircleShape).background(Home3.Online).border(2.dp, Color(0xFF150D06), CircleShape),
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(friend.name, color = Felt.Parchment, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(if (friend.online) "أونلاين" else "مو أونلاين", color = if (friend.online) Color(0xFF9FD9AE) else Color(0xFF9C8866), fontSize = 11.sp)
    }
}

/** The home's three ways to play, the profile and the rest, sized to fit any height without scrolling. */
@Composable
internal fun Home3Body(
    maxHeight: Dp,
    profile: @Composable (Modifier) -> Unit,
    playPeople: @Composable (Modifier) -> Unit,
    tiles: @Composable (Modifier, Dp) -> Unit,
    banner: (@Composable (Modifier) -> Unit)?,
    footer: @Composable (Boolean) -> Unit,
) {
    // design/3.0: medallion 160, logo 66sp, then fixed blocks; small screens shrink the top first.
    val tall = maxHeight >= 780.dp
    val roomy = maxHeight >= 680.dp
    // A phone set to big text (Realme's default is a step up) keeps the home's sizes, near enough.
    val density = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, density.fontScale.coerceAtMost(1.15f)),
    ) {
    // Item 20: the name «طيرة» always shows. Where the card under the tiles would leave it no room
    // (Ali's Realme), the card gives way for this sitting; the name comes before the card.
    var cardGivesWay by androidx.compose.runtime.remember(maxHeight) { androidx.compose.runtime.mutableStateOf(false) }
    val showBanner = banner != null && roomy && !cardGivesWay
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val room = this.maxHeight
            if (room < LOGO_ROOM && showBanner) androidx.compose.runtime.SideEffect { cardGivesWay = true }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // The name and the line under it take 120dp at the usual text size and more at a
                // bigger one, so the medallion leaves them that room (alignment round, Dec 27).
                val words = 120.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
                val medal = (room - words).coerceIn(0.dp, 156.dp)
                if (medal >= 64.dp) RosetteMedallion(medal)
                if (room >= 44.dp) GoldLogo(if (room >= 200.dp) 62.sp else if (room >= 120.dp) 50.sp else if (room >= 70.dp) 36.sp else 28.sp)
                if (room >= 150.dp) FitLine(
                    "دومينا عراقية · أربعة · فريقين", color = Home3.Cream,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(fontSize = 14.sp),
                )
            }
        }
        profile(Modifier)
        Spacer(Modifier.height(if (tall) 22.dp else 12.dp))
        playPeople(Modifier.fillMaxWidth().height(if (roomy) 64.dp else 56.dp))
        Spacer(Modifier.height(if (tall) 18.dp else 10.dp))
        tiles(Modifier.fillMaxWidth(), if (tall) 100.dp else if (roomy) 88.dp else 76.dp)
        if (showBanner) {
            Spacer(Modifier.height(if (tall) 14.dp else 10.dp))
            banner!!(Modifier)
        }
        Spacer(Modifier.height(if (tall) 14.dp else 8.dp))
        footer(!tall)
        // Room for the floating menu.
        Spacer(Modifier.height(NAV_HEIGHT - 8.dp))
    }
    }
}

/** The least room the name «طيرة» needs at its 36 sp size, with its shadow. */
private val LOGO_ROOM = 70.dp

/** The tile row's three buttons; RTL puts friends on the right as in the mockup. */
@Composable
internal fun HomeTiles(
    modifier: Modifier,
    height: Dp,
    friendsOnline: Int,
    liveCount: Int,
    onFriends: () -> Unit,
    onBots: () -> Unit,
    onWatch: () -> Unit,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ChunkTile("ويا جماعتك", "غرفة أو كود", Icons.Rounded.Groups, onFriends, Modifier.weight(1f), badge = friendsOnline.takeIf { it > 0 }?.toString(), height = height, tag = "playFriends")
        ChunkTile("ويا البوتات", "تدرّب", Icons.Rounded.SmartToy, onBots, Modifier.weight(1f), height = height, tag = "playBots")
        ChunkTile("تفرّج", if (liveCount > 0) "$liveCount طاولات" else "الطاولات", Icons.Rounded.Visibility, onWatch, Modifier.weight(1f), height = height, tag = "live")
    }
}

/** 1250 → "1,250", the same on every platform (String.format is not on all of them). */
internal fun grouped(n: Int): String {
    val digits = kotlin.math.abs(n).toString()
    val out = StringBuilder()
    digits.forEachIndexed { i, ch -> if (i > 0 && (digits.length - i) % 3 == 0) out.append(','); out.append(ch) }
    return (if (n < 0) "-" else "") + out
}
