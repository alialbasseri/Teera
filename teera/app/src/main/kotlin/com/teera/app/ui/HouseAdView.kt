package com.teera.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.teera.app.ShownCall
import com.teera.app.ui.theme.Felt
import com.teera.core.HouseAd
import kotlinx.coroutines.delay

/**
 * The game's own ads and calls as the admin page set them, for every screen at once (like
 * [com.teera.app.ui.theme.Looks]): the view model keeps these in step with what the server said.
 */
object HouseAdsNow {
    /** The ad between games, while it is up. */
    var between by mutableStateOf<HouseAd?>(null)
    /** The home page's card for this sitting. */
    var home by mutableStateOf<HouseAd?>(null)
    /** Uploaded pictures that came, by ad id. */
    var pictures by mutableStateOf<Map<String, ByteArray>>(emptyMap())
    /** The store tester call or the store move, when it shows. */
    var call by mutableStateOf<ShownCall?>(null)
    /** Counts a look or a tap for the developer's numbers. */
    var tap: (what: String, step: String) -> Unit = { _, _ -> }
    var onCall: () -> Unit = {}
    var onCallClosed: () -> Unit = {}
    /** The tester call's first step (Google's group) was tapped. */
    var onCallGroup: () -> Unit = {}
    /** Plays (or with null stops) an uploaded video's sound on this device, from a point in it (item 26). */
    var houseAudio: (wav: ByteArray?, fromMs: Long) -> Unit = { _, _ -> }
    /** The player turned the uploaded videos' sound off, for this sitting. */
    var houseMuted by mutableStateOf(false)
    /** For the dinars video when Google's has none: one of the game's own videos or posters for this device (item 26). */
    var reward: () -> HouseAd? = { null }
    /** The card under a match's result, picked when the result shows. */
    var afterMatch: () -> HouseAd? = { null }
    /** The home card was closed for this sitting. */
    var onHomeClosed: () -> Unit = {}
    /** The admin page's switches for this version's additions. */
    var features by mutableStateOf(com.teera.core.Features())
}

/**
 * «ضاعف ربحك» (Ali, 25 Dec): after a match won with people, a video the player chooses to
 * watch pays the match's dinars once more. The view model keeps these in step with the server.
 */
object DoubleWinNow {
    /** The dinars a video would pay now; 0 hides the card. */
    var dinars by mutableStateOf(0)
    /** The game's own video is playing for it (Google's plays by itself). */
    var playing by mutableStateOf(false)
    /** What the server said once it was asked, shown in the card's place. */
    var said by mutableStateOf("")
    var onDouble: () -> Unit = {}
    /** The game's own video ended: watched to its end or not. */
    var onPlayed: (Boolean) -> Unit = {}
}

/** The card under a won match's result: watch a video, take the win's dinars again. */
@Composable
fun DoubleWinCard(modifier: Modifier = Modifier) {
    val said = DoubleWinNow.said
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { DoubleWinNow.said = "" } }
    if (said.isNotEmpty()) {
        Text(said, color = Felt.GoldLit, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
            modifier = modifier.fillMaxWidth().testTag("double-said"))
        return
    }
    val dinars = DoubleWinNow.dinars
    if (dinars <= 0) return
    LaunchedEffect(Unit) { HouseAdsNow.tap("double:offer", "seen") }
    val go = { HouseAdsNow.tap("double:offer", "click"); DoubleWinNow.onDouble() }
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0x66120B05))
            .border(1.dp, Felt.Brass, RoundedCornerShape(14.dp))
            .clickable(onClick = go).padding(horizontal = 12.dp, vertical = 8.dp).testTag("double-win"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("ضاعف ربحك", color = Felt.GoldLit, style = MaterialTheme.typography.titleSmall)
            Text("شوف فيديو وخذ $dinars دينار ثانية", color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
        }
        // The amount kept left to right ("+30", not "30+") inside the Arabic line.
        HousePill("🎬 \u2066+$dinars\u2069", lit = true, tag = "double-go", onClick = go)
    }
}

private const val IMAGE_SKIP_AFTER_MS = 4_000L

/** An uploaded ad between games: its picture, its button to the link, and the way on. */
@Composable
internal fun ImageAd(ad: HouseAd, onDone: () -> Unit) {
    val bytes = HouseAdsNow.pictures[ad.id]
    val picture = remember(bytes) { bytes?.let { com.teera.app.Pictures.decode(it) } }
    val openUri = LocalUriHandler.current
    var left by remember { mutableStateOf(IMAGE_SKIP_AFTER_MS / 1000) }
    LaunchedEffect(Unit) {
        while (left > 0) { delay(1000); left-- }
    }
    // A picture that never comes does not hold the player: the way on is there all the same.
    Box(
        Modifier.fillMaxSize().background(Color(0xF2000000)).clickable(enabled = true, onClick = {})
            .windowInsetsPadding(WindowInsets.safeDrawing).testTag("ad-image"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        ) {
            Text("إعلان", color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
            Box(
                Modifier.weight(1f, fill = false).widthIn(max = 520.dp).fillMaxWidth()
                    .aspectRatio(ad.ratio.coerceIn(0.3f, 8f))
                    .clip(RoundedCornerShape(16.dp)).background(Color(0xFF1C130B))
                    .border(1.dp, Felt.Brass.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .clickable(enabled = ad.link.isNotEmpty()) { HouseAdsNow.tap("house:${ad.id}", "click"); openUri.openUri(ad.link) },
                contentAlignment = Alignment.Center,
            ) {
                if (picture != null) Image(picture, contentDescription = ad.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                else Text(ad.name, color = Felt.Parchment, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (ad.link.isNotEmpty()) HousePill(ad.button, lit = true, tag = "ad-open") {
                    HouseAdsNow.tap("house:${ad.id}", "click"); openUri.openUri(ad.link)
                }
                if (left > 0) HousePill("تخطّى بعد $left", lit = false, tag = "ad-wait") {}
                else HousePill("كمّل", lit = false, tag = "ad-skip") { onDone() }
            }
        }
        // A way out in the corner too once the wait is over, as on the video ad.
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

/** The home page's card from the game's own ads: a short strip, closed with one tap. */
@Composable
fun HomeAdCard(modifier: Modifier = Modifier, shown: HouseAd? = HouseAdsNow.home) {
    val ad = shown ?: return
    val bytes = HouseAdsNow.pictures[ad.id]
    val picture = remember(bytes) { bytes?.let { com.teera.app.Pictures.decode(it) } }
    val openUri = LocalUriHandler.current
    LaunchedEffect(ad.id) { HouseAdsNow.tap("house:${ad.id}", "seen") }
    Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF3A2616), Color(0xFF2A1A0E))))
            .border(1.dp, Felt.Brass.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .clickable(enabled = ad.link.isNotEmpty()) { HouseAdsNow.tap("house:${ad.id}", "click"); openUri.openUri(ad.link) }
            .testTag("home-ad"),
    ) {
        if (picture != null && ad.kind == "image") {
            Image(picture, contentDescription = ad.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(ad.ratio.coerceIn(2f, 8f)))
        } else if (isDesignCard(ad.kind)) {
            HouseDesignCard(ad, onOpen = { HouseAdsNow.tap("house:${ad.id}", "click"); openUri.openUri(ad.link) },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), closeRoom = true)
        } else {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (ad.kind == "builtin:invite") "🎁" else "📣", style = MaterialTheme.typography.titleLarge)
                Column(Modifier.weight(1f)) {
                    Text(if (ad.kind == "builtin:invite") "ادعي أصدقائك لطيرة" else ad.name, color = Felt.Parchment, style = MaterialTheme.typography.titleSmall)
                    Text(if (ad.kind == "builtin:invite") "كل صديق يلعب أول لعبة، تاخذ دنانير" else "إعلان", color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
                }
                if (ad.link.isNotEmpty()) HousePill(ad.button, lit = true, tag = "home-ad-open") { HouseAdsNow.tap("house:${ad.id}", "click"); openUri.openUri(ad.link) }
            }
        }
        Box(
            Modifier.align(Alignment.TopStart).padding(6.dp).size(22.dp).clip(CircleShape).background(Color(0xAA120B05))
                .clickable { HouseAdsNow.tap("house:${ad.id}", "close"); HouseAdsNow.onHomeClosed() }.testTag("home-ad-close"),
            contentAlignment = Alignment.Center,
        ) { Text("✕", color = Felt.Parchment, style = MaterialTheme.typography.labelSmall) }
    }
}

/** The card under a match's result, when the admin page has one for that place. */
@Composable
fun AfterMatchAdCard(modifier: Modifier = Modifier, shown: HouseAd? = null) {
    val ad = shown ?: remember { HouseAdsNow.afterMatch() } ?: return
    val bytes = HouseAdsNow.pictures[ad.id]
    val picture = remember(bytes) { bytes?.let { com.teera.app.Pictures.decode(it) } }
    val openUri = LocalUriHandler.current
    LaunchedEffect(ad.id) { HouseAdsNow.tap("house:${ad.id}", "seen") }
    if (isDesignCard(ad.kind)) {
        Box(
            modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0x66120B05))
                .border(1.dp, Felt.Brass.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                .clickable(enabled = ad.link.isNotEmpty()) { HouseAdsNow.tap("house:${ad.id}", "click"); openUri.openUri(ad.link) }
                .padding(8.dp).testTag("after-ad"),
        ) { HouseDesignCard(ad, onOpen = { HouseAdsNow.tap("house:${ad.id}", "click"); openUri.openUri(ad.link) }) }
        return
    }
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0x66120B05))
            .border(1.dp, Felt.Brass.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .clickable(enabled = ad.link.isNotEmpty()) { HouseAdsNow.tap("house:${ad.id}", "click"); openUri.openUri(ad.link) }
            .padding(8.dp).testTag("after-ad"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (picture != null) Image(picture, contentDescription = ad.name, contentScale = ContentScale.Crop, modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)))
        Column(Modifier.weight(1f)) {
            Text(ad.name.ifEmpty { "إعلان" }, color = Felt.Parchment, style = MaterialTheme.typography.titleSmall)
            Text("إعلان", color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
        }
        if (ad.link.isNotEmpty()) HousePill(ad.button, lit = true, tag = "after-ad-open") { HouseAdsNow.tap("house:${ad.id}", "click"); openUri.openUri(ad.link) }
    }
}

/**
 * The store tester call or the store move (admin page): a card that can be closed, or, when
 * the page says so, over the home page until the player taps through. Never over a table.
 */
@Composable
fun CallLayer() {
    val call = HouseAdsNow.call ?: return
    val openUri = LocalUriHandler.current
    val go = { HouseAdsNow.onCall(); openUri.openUri(call.url) }
    val group = { HouseAdsNow.onCallGroup(); openUri.openUri(call.groupUrl) }
    if (call.mode == com.teera.core.CallMode.BLOCK) {
        Box(
            Modifier.fillMaxSize().background(Color(0xF0100A05)).clickable(enabled = true, onClick = {})
                .windowInsetsPadding(WindowInsets.safeDrawing).testTag("call-block"),
            contentAlignment = Alignment.Center,
        ) { CallCard(call, onGo = go, onGroup = group, onClose = null, modifier = Modifier.padding(24.dp)) }
    }
}

/** The same call as a card on the home page, when it can be closed. */
@Composable
fun CallBanner(modifier: Modifier = Modifier) {
    val call = HouseAdsNow.call ?: return
    if (call.mode != com.teera.core.CallMode.BANNER) return
    val openUri = LocalUriHandler.current
    CallCard(
        call, onGo = { HouseAdsNow.onCall(); openUri.openUri(call.url) },
        onGroup = { HouseAdsNow.onCallGroup(); openUri.openUri(call.groupUrl) },
        onClose = HouseAdsNow.onCallClosed, modifier = modifier, compact = true,
    )
}

@Composable
private fun CallCard(call: ShownCall, onGo: () -> Unit, onGroup: () -> Unit, onClose: (() -> Unit)?, modifier: Modifier = Modifier, compact: Boolean = false) {
    Box(
        modifier.widthIn(max = 460.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF4A3019), Color(0xFF2A1A0E))))
            .border(1.5.dp, Felt.Brass, RoundedCornerShape(20.dp))
            .testTag("call-${call.what}"),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(if (compact) 14.dp else 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 12.dp),
        ) {
            if (!compact) Text(if (call.what == "tester") "🧪" else "🏪", style = MaterialTheme.typography.displaySmall)
            Text(call.title, color = Felt.Brass, style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Text(call.text, color = Felt.Parchment, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            if (call.groupUrl.isEmpty()) HousePill(call.button, lit = true, tag = "call-go", onClick = onGo)
            else {
                // Google Play takes only the group's members: the group first, then the test.
                HousePill((if (call.groupDone) "✓ " else "1 · ") + call.groupButton, lit = !call.groupDone, tag = "call-group", onClick = onGroup)
                HousePill("2 · " + call.button, lit = call.groupDone, tag = "call-go", onClick = onGo)
            }
        }
        if (onClose != null) {
            Box(
                Modifier.align(Alignment.TopStart).padding(8.dp).size(26.dp).clip(CircleShape).background(Color(0xAA120B05))
                    .clickable(onClick = onClose).testTag("call-close"),
                contentAlignment = Alignment.Center,
            ) { Text("✕", color = Felt.Parchment, style = MaterialTheme.typography.labelMedium) }
        }
    }
}

@Composable
private fun HousePill(text: String, lit: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(20.dp)).background(if (lit) Felt.Brass else Color(0x99120B05))
            .border(1.dp, Felt.Brass.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 8.dp).testTag(tag),
    ) { Text(text, color = if (lit) Felt.Ink else Felt.Parchment, style = MaterialTheme.typography.labelLarge) }
}
