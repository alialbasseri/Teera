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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import com.teera.app.ui.theme.Felt
import kotlinx.coroutines.delay

/** Where the ad's «نزّله هسه» goes. */
const val AD_URL = "https://silencer.techvisi0n.com"

/** The ad shows after this many games, counted across matches. */
const val AD_EVERY_GAMES = 3

/** How long before the ad may be skipped. */
private const val SKIP_AFTER_MS = 5_000L

/** The ad's pictures never came: it counts as seen after this long, rather than hold the player. */
private const val NO_PICTURES_AFTER_MS = 15_000L

/**
 * The ad between games: Messenger Silencer, a vertical video played as its frames (JPEGs at
 * 12 a second, packed by the build into ad_frames.bin) with its sound beside them, so the
 * same few lines play it on a phone, an iPhone, a computer and in a browser. It can be
 * skipped after five seconds, and ends by itself.
 *
 * [audio] starts (true) and stops (false) the ad's sound on this device.
 */
@Composable
fun AdOverlay(
    onDone: () -> Unit,
    audio: (Boolean) -> Unit,
    onStep: (String) -> Unit = {},
    /**
     * Set when the ad opens something (a look): it is watched to its end for that, and this
     * closes it early without it. [onDone] then means it was watched.
     */
    onSkip: (() -> Unit)? = null,
) {
    // Between games: the admin page's pick (HouseAdsNow); without one, every other time it is
    // the game's own word about inviting friends. For dinars ([onSkip]): one of the game's own
    // videos or posters live on this device (item 26), else the Silencer video as before.
    val picked = if (onSkip == null) HouseAdsNow.between else remember { HouseAdsNow.reward() }
    if (onSkip == null) {
        when {
            picked?.kind == com.teera.core.HouseKinds.INVITE -> return InviteAd(onDone)
            picked != null && picked.kind == com.teera.core.HouseKinds.IMAGE -> return ImageAd(picked, onDone)
            picked == null -> {
                val turn = remember { houseAdTurn++ }
                if (turn % 2 == 1) return InviteAd(onDone)
            }
        }
    }
    if (picked != null && isDesignCard(picked.kind)) return HousePoster(picked, onDone = onDone, onSkip = onSkip, onStep = onStep)
    // An uploaded video plays its own frames, without sound; the Silencer one is in the app with its sound.
    val uploaded = picked?.kind == com.teera.core.HouseKinds.VIDEO
    val adUrl = picked?.link?.ifEmpty { null } ?: AD_URL
    val packed = if (uploaded) HouseAdsNow.pictures[picked!!.id] else com.teera.app.rememberAdFrames()
    val frames = remember(packed) { packed?.let(::unpackFrames) }
    val shape = if (uploaded) picked!!.ratio.coerceIn(0.4f, 2.4f) else 9f / 16f
    // Its sound, when the page took one from the file (item 26), with the player's way to turn it off.
    val wav = remember(packed) { if (uploaded) packed?.let(::unpackAudio) else null }
    val sound: (Boolean) -> Unit = if (uploaded) { on -> HouseAdsNow.houseAudio(if (on && wav != null && !HouseAdsNow.houseMuted) wav else null, 0) } else audio
    var frame by remember { mutableStateOf<ImageBitmap?>(null) }
    var elapsed by remember { mutableStateOf(0L) }
    var ended by remember { mutableStateOf(false) }
    val openUri = LocalUriHandler.current

    DisposableEffect(Unit) {
        onDispose { sound(false) }
    }
    // The clock runs from the moment the ad is up, whether or not its pictures have come: a
    // phone slow to read them (or without them) still gets its way on after the wait.
    val opened = remember { com.teera.app.uptimeMillis() }
    val framesNow by androidx.compose.runtime.rememberUpdatedState(frames)
    LaunchedEffect(Unit) {
        while (!ended) {
            if (framesNow == null) elapsed = com.teera.app.uptimeMillis() - opened
            if (framesNow == null && elapsed >= NO_PICTURES_AFTER_MS) { ended = true; break }
            delay(250)
        }
    }
    LaunchedEffect(frames) {
        val all = frames ?: return@LaunchedEffect
        if (all.frames.isEmpty()) { ended = true; return@LaunchedEffect }
        sound(true)
        onStep("seen")
        val start = com.teera.app.uptimeMillis()
        val length = all.frames.size * 1000L / all.fps
        while (true) {
            elapsed = com.teera.app.uptimeMillis() - start
            if (elapsed >= length) break
            val index = (elapsed * all.fps / 1000).toInt().coerceIn(0, all.frames.size - 1)
            com.teera.app.Pictures.decode(all.frames[index])?.let { frame = it }
            delay(1000L / all.fps / 2)
        }
        // The last picture stays, with the way to the app and the way on: it never just vanishes.
        com.teera.app.Pictures.decode(all.frames.last())?.let { frame = it }
        ended = true
        onStep("full")
    }

    // Inside the system bars and the cut-out: on a phone drawn edge to edge (a Realme with its
    // own buttons at the bottom) the buttons would otherwise sit under them, out of reach.
    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color(0xF2000000))
            // Taps on the dimmed table do nothing while the ad is up.
            .clickable(enabled = true, onClick = {})
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("ad"),
        contentAlignment = Alignment.Center,
    ) {
        val left = ((SKIP_AFTER_MS - elapsed + 999) / 1000).coerceAtLeast(0)
        // The buttons keep their room at the bottom whatever size the window says it is; the
        // picture takes only what is left, in the video's shape. A phone whose window reports
        // more height than it shows (a Realme, drawn edge to edge) shrinks the picture, never
        // pushes the buttons off the screen.
        Column(
            Modifier.fillMaxSize().padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("إعلان", color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                val videoHeight = minOf(maxHeight, maxWidth / shape)
                Box(
                    Modifier
                        .height(videoHeight)
                        .width(videoHeight * shape)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black)
                        .clickable { onStep("click"); openUri.openUri(adUrl) },
                ) {
                    frame?.let { Image(it, contentDescription = picked?.name?.ifEmpty { null } ?: "إعلان Messenger Silencer", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
                }
            }
            Row(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                AdButton(picked?.button ?: "نزّله هسه", lit = true, tag = "ad-open") { onStep("click"); openUri.openUri(adUrl) }
                when {
                    onSkip != null && ended -> AdButton("خذ جائزتك", lit = true, tag = "ad-reward") { onDone() }
                    onSkip != null && left > 0 -> AdButton("الجائزة بعد $left", lit = false, tag = "ad-wait") {}
                    onSkip != null -> AdButton("سكّر بدون الجائزة", lit = false, tag = "ad-skip") { onSkip() }
                    ended -> AdButton("كمّل", lit = false, tag = "ad-skip") { onDone() }
                    left > 0 -> AdButton("تخطّى بعد $left", lit = false, tag = "ad-wait") {}
                    else -> AdButton("تخطّى", lit = false, tag = "ad-skip") { onDone() }
                }
            }
        }
        // The uploaded video's sound on or off, in the other corner, while it plays.
        if (uploaded && wav != null && !ended) {
            val muted = HouseAdsNow.houseMuted
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(36.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(Color(0xCC120B05))
                    .border(1.dp, Felt.Brass.copy(alpha = 0.7f), androidx.compose.foundation.shape.CircleShape)
                    .clickable {
                        HouseAdsNow.houseMuted = !muted
                        HouseAdsNow.houseAudio(if (muted) wav else null, elapsed)
                    }
                    .testTag("ad-sound"),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Icon(
                    if (muted) androidx.compose.material.icons.Icons.Rounded.VolumeOff else androidx.compose.material.icons.Icons.Rounded.VolumeUp,
                    contentDescription = if (muted) "شغّل الصوت" else "سكّت الصوت", tint = Felt.Parchment, modifier = Modifier.size(20.dp),
                )
            }
        }
        // A way out in the corner once the wait is over, whatever happens to the video.
        if (left == 0L || ended) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .size(36.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(Color(0xCC120B05))
                    .border(1.dp, Felt.Brass.copy(alpha = 0.7f), androidx.compose.foundation.shape.CircleShape)
                    .clickable { if (onSkip != null && !ended) onSkip() else onDone() }
                    .testTag("ad-close"),
                contentAlignment = Alignment.Center,
            ) { Text("✕", color = Felt.Parchment, style = MaterialTheme.typography.titleMedium) }
        }
    }
}

/** Which of the game's own ads comes next between games. */
private var houseAdTurn = 0

/** The game's own ad for inviting friends: a card, gone with one tap. */
@Composable
private fun InviteAd(onDone: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0xF2000000)).clickable(enabled = true, onClick = {}).testTag("ad-invite"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(28.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF2E1E10))
                .border(1.5.dp, Felt.Brass, RoundedCornerShape(22.dp)).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("🎁", style = MaterialTheme.typography.displayMedium)
            Text("ادعي أصدقائك لطيرة", color = Felt.Parchment, style = MaterialTheme.typography.titleLarge)
            Text(
                "من صفحة الأصدقاء ابعث رابطك. كل صديق يلعب أول لعبة، تاخذ دنانير.",
                color = Felt.Muted, style = MaterialTheme.typography.bodyMedium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            AdButton("كمّل", lit = true, tag = "ad-skip") { onDone() }
        }
    }
}

@Composable
private fun AdButton(text: String, lit: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (lit) Felt.Brass else Color(0x99120B05))
            .border(1.dp, Felt.Brass.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp)
            .testTag(tag),
    ) {
        Text(text, color = if (lit) Felt.Ink else Felt.Parchment, style = MaterialTheme.typography.labelLarge)
    }
}

/** The packed ad: "TEAD", frames a second, frame count, then each JPEG after its length. */
private class AdFrames(val fps: Int, val frames: List<ByteArray>)

private fun unpackFrames(bytes: ByteArray): AdFrames? = runCatching {
    fun u16(at: Int) = ((bytes[at].toInt() and 0xFF) shl 8) or (bytes[at + 1].toInt() and 0xFF)
    fun u32(at: Int) = (u16(at) shl 16) or u16(at + 2)
    if (bytes.size < 10 || bytes.decodeToString(0, 4) != "TEAD") return null
    val fps = u16(4).coerceIn(1, 60)
    val count = u16(6)
    var at = 10
    val frames = ArrayList<ByteArray>(count)
    repeat(count) {
        val length = u32(at)
        at += 4
        frames += bytes.copyOfRange(at, at + length)
        at += length
    }
    AdFrames(fps, frames)
}.getOrNull()

/**
 * The sound packed after an uploaded video's frames (item 26): "AUD1", its length, then a WAV
 * the admin page took from the file; null when the video has none. Older apps read only the frames.
 */
private fun unpackAudio(bytes: ByteArray): ByteArray? = runCatching {
    fun u16(at: Int) = ((bytes[at].toInt() and 0xFF) shl 8) or (bytes[at + 1].toInt() and 0xFF)
    fun u32(at: Int) = (u16(at) shl 16) or u16(at + 2)
    if (bytes.size < 10 || bytes.decodeToString(0, 4) != "TEAD") return null
    var at = 10
    repeat(u16(6)) { at += 4 + u32(at) }
    if (at + 8 > bytes.size || bytes.decodeToString(at, at + 4) != "AUD1") return null
    val length = u32(at + 4)
    bytes.copyOfRange(at + 8, at + 8 + length).takeIf { it.size > 44 }
}.getOrNull()
