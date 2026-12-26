package com.teera.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.Felt
import com.teera.core.Domino
import com.teera.core.HouseAd
import com.teera.core.HouseKinds
import kotlinx.coroutines.delay

/*
 * Item 26: the game's own designs for the developer's other things, drawn only from the game's
 * own pieces (walnut, the gold frame with its rosettes, the bones, the gold disc, El Messiri and
 * the TECH VISION mark the home already shows), so no picture is needed for them to show. Each
 * thing has a poster (between games, or as the video for dinars) and a card (home, result).
 */

/** What one design says. */
internal class HouseWords(
    val brand: String,
    val headline: String,
    val line: String,
    val points: List<String>,
    val cardTitle: String,
    val cardLine: String,
)

internal fun houseWords(kind: String): HouseWords = if (kind.startsWith("builtin:silencer")) HouseWords(
    brand = "Messenger Silencer",
    headline = "زر الصوت ما يسكّت مسنجر؟",
    line = "سكّتها بلمسة وحدة وانت تلعب، بدون ما تقطع المكالمة.",
    points = listOf("مجاني", "بدون روت", "بلمسة وحدة"),
    cardTitle = "Messenger Silencer",
    cardLine = "سكّت مكالمات مسنجر بلمسة",
) else HouseWords(
    brand = "TECH VISION",
    headline = "تريد تطبيق مثل طيرة؟",
    line = "اللي سوّوا طيرة يسوّولك موقعك وتطبيقك، والتصميم والإعلانات.",
    points = listOf("مواقع", "تطبيقات", "تصميم", "حملات إعلانية"),
    cardTitle = "TECH VISION",
    cardLine = "تريد تطبيق مثل طيرة؟",
)

/** How long a poster waits before it may be skipped, and before it pays as the dinars video. */
private const val POSTER_SKIP_MS = 4_000L
private const val POSTER_REWARD_MS = 8_000L

/**
 * A poster of the game's own over the table between games, or as the video that pays dinars
 * ([onSkip] set: watched to its wait for the reward, or closed without it).
 */
@Composable
internal fun HousePoster(ad: HouseAd, onDone: () -> Unit, onSkip: (() -> Unit)? = null, onStep: (String) -> Unit = {}) {
    val words = houseWords(ad.kind)
    val silencer = ad.kind.startsWith("builtin:silencer")
    val openUri = LocalUriHandler.current
    val wait = if (onSkip != null) POSTER_REWARD_MS else POSTER_SKIP_MS
    var left by remember { mutableStateOf(wait / 1000) }
    LaunchedEffect(Unit) {
        onStep("seen")
        while (left > 0) { delay(1000); left-- }
        onStep("full")
    }
    val open = { onStep("click"); runCatching { openUri.openUri(ad.link) }; Unit }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color(0xF2000000)).clickable(enabled = true, onClick = {})
            .windowInsetsPadding(WindowInsets.safeDrawing).testTag("ad-poster"),
        contentAlignment = Alignment.Center,
    ) {
        // Short windows (a phone on its side, a small laptop) drop the bones and the points.
        val short = maxHeight < 520.dp
        val narrow = maxWidth < 360.dp
        // The bones beside the mark need room: not with big letters or on the narrowest phones.
        val bones = !short && !narrow && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.1f
        Column(
            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        ) {
            Text("إعلان", color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
            Box(
                Modifier.widthIn(max = 420.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .border(1.dp, Felt.Brass.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                    .clickable(onClick = open).testTag("poster-${ad.id}"),
            ) {
                WalnutRoom(Modifier.matchParentSize()) {}
                Canvas(Modifier.matchParentSize()) { drawFrame(inset = 8.dp.toPx()) }
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = if (narrow) 22.dp else 30.dp, vertical = if (short) 22.dp else 30.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (short) 8.dp else 12.dp),
                ) {
                    if (silencer) {
                        GoldDisc(Icons.Rounded.NotificationsOff, if (short) 48.dp else 64.dp)
                        LtrText(words.brand) {
                            Text(it, color = Felt.GoldLit, style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false)
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            if (bones) DominoTile(Domino(6, 6), Modifier.width(20.dp).height(40.dp))
                            TechVisionMark(if (narrow) 22 else 26)
                            if (bones) DominoTile(Domino(5, 5), Modifier.width(20.dp).height(40.dp))
                        }
                    }
                    RosetteRule(Modifier.widthIn(max = 220.dp))
                    Text(words.headline, color = Felt.Parchment, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    Text(words.line, color = Home3.Cream, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    if (!short) HousePoints(words.points)
                    GoldButton(ad.button.ifEmpty { "افتح" }, onClick = open, modifier = Modifier.padding(top = 4.dp).testTag("ad-open"))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                when {
                    onSkip != null && left == 0L -> PosterPill("خذ جائزتك", lit = true, tag = "ad-reward") { onDone() }
                    onSkip != null -> {
                        PosterPill("الجائزة بعد $left", lit = false, tag = "ad-wait") {}
                        PosterPill("سكّر بدون الجائزة", lit = false, tag = "ad-skip") { onSkip() }
                    }
                    left > 0 -> PosterPill("تخطّى بعد $left", lit = false, tag = "ad-wait") {}
                    else -> PosterPill("كمّل", lit = false, tag = "ad-skip") { onDone() }
                }
            }
        }
        if (left == 0L) {
            Box(
                Modifier.align(Alignment.TopStart).padding(10.dp).size(36.dp).clip(CircleShape)
                    .background(Color(0xCC120B05)).border(1.dp, Felt.Brass.copy(alpha = 0.7f), CircleShape)
                    .clickable { onDone() }.testTag("ad-close"),
                contentAlignment = Alignment.Center,
            ) { Text("✕", color = Felt.Parchment, style = MaterialTheme.typography.titleMedium) }
        }
    }
}

/** A card of the game's own on the home page or under a match's result: a disc, two lines, a button. */
@Composable
internal fun HouseDesignCard(ad: HouseAd, onOpen: () -> Unit, modifier: Modifier = Modifier, closeRoom: Boolean = false) {
    val words = houseWords(ad.kind)
    val silencer = ad.kind.startsWith("builtin:silencer")
    BoxWithConstraints(modifier.fillMaxWidth().padding(start = if (closeRoom) 26.dp else 0.dp)) {
        // A narrow card (a 320 phone, big letters) takes a smaller disc, mark and button, so nothing is cut.
        val tight = maxWidth < 300.dp || androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (tight) 8.dp else 10.dp),
        ) {
            GoldDisc(if (silencer) Icons.Rounded.NotificationsOff else Icons.Rounded.Language, if (tight) 32.dp else 40.dp)
            Column(Modifier.weight(1f)) {
                if (silencer) LtrText(words.cardTitle) {
                    Text(it, color = Felt.Parchment, style = if (tight) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                        maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                } else TechVisionMark(if (tight) 11 else 15)
                Text(words.cardLine, color = Felt.Muted, style = MaterialTheme.typography.labelSmall, maxLines = if (tight) 2 else 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            PosterPill(ad.button.ifEmpty { "افتح" }, lit = true, tag = "house-card-open", tight = tight, onClick = onOpen)
        }
    }
}

/** The TECH VISION mark as the home's «POWERED BY» line draws it, left to right. */
@Composable
internal fun TechVisionMark(sizeSp: Int) {
    LtrText("TECH VISION") {
        Text(
            it, maxLines = 1, softWrap = false,
            style = TextStyle(
                fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = sizeSp.sp, letterSpacing = (sizeSp / 9f).sp,
                brush = Brush.verticalGradient(listOf(Home3.GoldTop, Color(0xFFE8C06A), Home3.GoldDeep)),
            ),
        )
    }
}

@Composable
private fun LtrText(text: String, content: @Composable (String) -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { content(text) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HousePoints(points: List<String>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        points.forEach { point ->
            Box(
                Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0x66120B05))
                    .border(1.dp, Felt.Brass.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            ) { Text(point, color = Felt.GoldLit, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
        }
    }
}

@Composable
private fun PosterPill(text: String, lit: Boolean, tag: String, tight: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(20.dp)).background(if (lit) Felt.Brass else Color(0x99120B05))
            .border(1.dp, Felt.Brass.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick).padding(horizontal = if (tight) 12.dp else 18.dp, vertical = 8.dp).testTag(tag),
    ) { Text(text, color = if (lit) Felt.Ink else Felt.Parchment, style = MaterialTheme.typography.labelLarge, maxLines = 1) }
}

/** Whether [kind] is one of the posters above. */
internal fun isPoster(kind: String) = kind == HouseKinds.SILENCER_POSTER || kind == HouseKinds.TECHVISION_POSTER

/** Whether [kind] is one of the cards above. */
internal fun isDesignCard(kind: String) = kind == HouseKinds.SILENCER_CARD || kind == HouseKinds.TECHVISION_CARD ||
    kind == HouseKinds.SILENCER_POSTER || kind == HouseKinds.TECHVISION_POSTER

/**
 * «عن طيرة» from the profile (item 26): the game's name and line as the home has them, its
 * version, and «صُنعت بواسطة» with the TECH VISION mark and the way to its store.
 */
@Composable
fun AboutDialog(onClose: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose) { AboutPlaque(onClose) }
}

/** What «عن طيرة» shows, on its walnut plaque. */
@Composable
fun AboutPlaque(onClose: () -> Unit) {
    val openUri = LocalUriHandler.current
    val store = {
        HouseAdsNow.tap("about:techvision", "click")
        runCatching { openUri.openUri(com.teera.core.TECHVISION_URL) }
        Unit
    }
    BoxWithConstraints(Modifier.widthIn(max = 420.dp)) {
        // A short window (a phone on its side) keeps it all in sight without scrolling: a smaller
        // name, no rule or line under the mark, and the two buttons side by side.
        val short = maxHeight < 480.dp
        Plaque {
            GoldLogo(if (short) 34.sp else 48.sp)
            Text(
                "دومينا عراقية · أربعة · فريقين" + if (short) " · نسخة ${com.teera.app.AppInfo.VERSION_NAME}" else "",
                color = Home3.Cream, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
            )
            if (!short) {
                Text("نسخة ${com.teera.app.AppInfo.VERSION_NAME}", color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
                RosetteRule(Modifier.widthIn(max = 220.dp).padding(vertical = 4.dp))
            }
            Text("صُنعت بواسطة", color = Felt.Muted, style = MaterialTheme.typography.labelLarge)
            TechVisionMark(if (short) 18 else 22)
            if (!short) Text(
                "مواقع وتطبيقات وتصميم وحملات إعلانية، من نفس الناس اللي سوّوا طيرة.",
                color = Felt.Parchment, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
            )
            if (short) {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    GoldButton("شوف المتجر", onClick = store, modifier = Modifier.weight(1f).testTag("about-store"))
                    BrassButton("رجوع", onClick = onClose, modifier = Modifier.weight(1f))
                }
            } else {
                GoldButton("شوف المتجر", onClick = store, modifier = Modifier.padding(top = 6.dp).testTag("about-store"))
                BrassButton("رجوع", onClick = onClose, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
