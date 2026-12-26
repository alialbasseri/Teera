package com.teera.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.Felt
import com.teera.core.Domino
import com.teera.core.Emote
import com.teera.core.TourPage
import com.teera.core.TourPicture
import com.teera.core.UpdateTour
import com.teera.core.tourTiles

/** The update tour while it is up (the game's view model sets it), and what ends it. */
object UpdateTourNow {
    var tour by mutableStateOf<UpdateTour?>(null)
    /** [read] is true when the player went through to the last page, false when they skipped. */
    var onDone: (read: Boolean) -> Unit = { tour = null }
    /** Phones have home-screen widgets (item 28); Windows and the browser do not. */
    val HAS_WIDGETS: Boolean get() = com.teera.app.AppInfo.PLATFORM == "android" || com.teera.app.AppInfo.PLATFORM == "ios"
}

/**
 * What the new version brought, once, the first time it opens (item 7, Ali 20 Dec): the same
 * room, dots, heading, drawn picture, lines and buttons as the lesson for somebody new
 * ([TutorialScreen]), with each page's picture coming in as the page turns. Skippable at any
 * page; the last one can open the whole list of what is new.
 */
@Composable
fun UpdateTourScreen(tour: UpdateTour, onDone: (read: Boolean) -> Unit) {
    val pages = tour.pages
    if (pages.isEmpty()) return
    var page by rememberSaveable { mutableIntStateOf(0) }
    var forward by remember { mutableStateOf(true) }
    var listOpen by remember { mutableStateOf(false) }
    val last = page >= pages.lastIndex
    WalnutRoom(Modifier.testTag("update-tour")) {
      // On a wide screen (a tablet, Windows, the browser) the pages keep a phone's width in the
      // middle, so the buttons and lines do not stretch across it (item 7 idea 5).
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.fillMaxHeight().widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "تخطّى",
                    color = Felt.Muted,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(CircleShape).clickable { onDone(false) }.padding(8.dp).testTag("tour-skip"),
                )
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    pages.indices.forEach { i ->
                        Box(
                            Modifier.size(if (i == page) 10.dp else 7.dp).clip(CircleShape)
                                .background(if (i == page) Felt.GoldLit else Felt.Muted.copy(alpha = 0.5f)),
                        )
                    }
                }
            }
            // A page turns sideways the way the game reads, right to left: the next one comes
            // in from the left, the one before from the right.
            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    val w = { full: Int -> if (forward) -full / 3 else full / 3 }
                    (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { w(it) } + fadeIn(tween(320)))
                        .togetherWith(slideOutHorizontally(tween(260)) { -w(it) } + fadeOut(tween(200)))
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "tour-page",
            ) { shown ->
                TourPageBody(pages[shown.coerceIn(0, pages.lastIndex)], tour.forVersion)
            }
            if (last) {
                Text(
                    "شوف كل الجديد",
                    color = Felt.GoldLit,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(CircleShape).clickable { listOpen = true }.padding(horizontal = 14.dp, vertical = 8.dp).testTag("tour-list"),
                )
                Spacer(Modifier.height(6.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (page > 0) BrassButton("رجوع", { forward = false; page-- }, modifier = Modifier.weight(1f))
                if (last) GoldButton("يلا نلعب", { onDone(true) }, Modifier.weight(1f).testTag("tour-done"))
                else GoldButton("التالي", { forward = true; page++ }, Modifier.weight(1f).testTag("tour-next"))
            }
        }
      }
    }
    if (listOpen) ChangelogDialog(onClose = { listOpen = false })
}

/** One page: the version over the heading, the heading, the picture, then the lines. */
@Composable
private fun TourPageBody(page: TourPage, version: String) {
    // The words follow the picture in, a moment after it.
    val words = remember(page) { Animatable(0f) }
    LaunchedEffect(page) { words.animateTo(1f, tween(380, delayMillis = 260)) }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        Text("الجديد بطيرة $version", color = Felt.Muted, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(4.dp))
        Text(page.title, color = Felt.Brass, fontSize = 40.sp, style = MaterialTheme.typography.displayLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        TourArt(page, Modifier.padding(bottom = 18.dp))
        page.lines.forEach { line ->
            Text(
                line,
                color = Felt.Parchment,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 5.dp).graphicsLayer { alpha = words.value; translationY = (1f - words.value) * 12.dp.toPx() },
            )
        }
        Spacer(Modifier.weight(1f))
    }
}

/**
 * The page's picture, drawn by the game's own code (DESIGN-RULES.md): pieces come in one after
 * another, each dropping a little and settling, as bones are put down on the table.
 */
@Composable
private fun TourArt(page: TourPage, modifier: Modifier = Modifier) {
    when (page.picture) {
        TourPicture.NONE -> return
        TourPicture.MEDALLION -> Settling(0, modifier) { RosetteMedallion(120.dp) }
        TourPicture.TILES -> {
            val tiles = tourTiles(page.tiles).ifEmpty { listOf(6 to 3, 6 to 6, 6 to 1) }
            Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                tiles.forEachIndexed { i, (a, b) -> Settling(i) { DominoTile(Domino.of(a, b), Modifier.size(40.dp, 80.dp)) } }
            }
        }
        TourPicture.PEOPLE -> Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(0, 2, 4, 6).forEachIndexed { i, avatar ->
                Settling(i) { Box(Modifier.size(56.dp).clip(CircleShape)) { PresetAvatar(avatar, Modifier.fillMaxSize()) } }
            }
        }
        TourPicture.COIN -> Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            listOf(52.dp, 72.dp, 52.dp).forEachIndexed { i, s -> Settling(i) { DinarCoin(Modifier.size(s)) } }
        }
        TourPicture.MEDALS -> Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            (0..4).forEach { tier -> Settling(tier) { TierMedal(tier, 48.dp) } }
        }
        TourPicture.FRAME -> Settling(0, modifier) {
            FramedAvatar(AvatarFrame.NEW_YEAR, 104.dp) { s -> Box(Modifier.size(s).clip(CircleShape)) { PresetAvatar(0, Modifier.fillMaxSize()) } }
        }
        TourPicture.STICKERS -> Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(Emote.STK_SNOWBALL, Emote.STK_TEA, Emote.STK_SNOWMAN).forEachIndexed { i, e -> Settling(i) { StickerArt(e, Modifier.size(68.dp)) } }
        }
        TourPicture.WIDGET -> Settling(0, modifier) { WidgetCard() }
        else -> return
    }
}

/**
 * The widget's page picture (item 28): a home-screen card in the game's own walnut and brass,
 * with the rose, the dinar and three friends' pictures. Only the game's drawn pieces are used;
 * item 28 can swap in a picture of its real widget once it is built.
 */
@Composable
private fun WidgetCard() {
    Row(
        Modifier.width(236.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(26.dp))
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0xFF3A2616), androidx.compose.ui.graphics.Color(0xFF1E1309))))
            .border(1.5.dp, Felt.Brass.copy(alpha = 0.7f), androidx.compose.foundation.shape.RoundedCornerShape(26.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RosetteMedallion(64.dp)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DinarCoin(Modifier.size(22.dp))
                Text("٥ أيام", color = Felt.GoldLit, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            }
            Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                listOf(1, 3, 5).forEach { a ->
                    Box(Modifier.size(28.dp).clip(CircleShape).border(1.5.dp, androidx.compose.ui.graphics.Color(0xFF1E1309), CircleShape)) { PresetAvatar(a, Modifier.fillMaxSize()) }
                }
            }
        }
    }
}

/** A piece of the picture coming in: the [order]th one waits its turn, drops in and settles. */
@Composable
private fun Settling(order: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(90L + order * 110L)
        t.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
    }
    Box(
        modifier.graphicsLayer {
            val v = t.value
            alpha = v.coerceIn(0f, 1f)
            scaleX = 0.82f + 0.18f * v
            scaleY = 0.82f + 0.18f * v
            translationY = (1f - v) * -22.dp.toPx()
        },
    ) { content() }
}
