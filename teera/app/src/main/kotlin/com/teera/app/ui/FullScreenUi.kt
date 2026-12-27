package com.teera.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material3.Icon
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.teera.app.FullScreen
import com.teera.app.ui.theme.Felt
import kotlinx.coroutines.delay

/**
 * Item 17: full screen from every screen. The mouse at the very top of the game shows a small
 * pill there (full screen, or the way out of it), on any screen, then it goes again: nothing
 * of the game's own design moves or is covered while the mouse is elsewhere. Only where
 * [enabled] (a computer's window or a browser that can fill the screen). Touch screens have
 * no hover: the profile's line and the table's menu are theirs.
 */
@Composable
fun FullScreenEdge(enabled: Boolean = FullScreen.supported, content: @Composable () -> Unit) {
    var near by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val edge = with(density) { 10.dp.toPx() }
    // Once shown, the pill stays while the mouse is on it or just under it.
    val zone = with(density) { 64.dp.toPx() }
    LaunchedEffect(near) {
        if (near) shown = true else { delay(900); shown = false }
    }
    // The window's (or page's) own view of the mouse, under every menu and notice drawn over
    // the game; the watch below covers the rest.
    val currentShown by androidx.compose.runtime.rememberUpdatedState(shown)
    androidx.compose.runtime.DisposableEffect(enabled) {
        val stop = if (enabled) FullScreen.watchMouse { y -> near = y <= (if (currentShown) 64f else 10f) } else ({})
        onDispose { stop() }
    }
    Box(
        Modifier.fillMaxSize().let { box ->
            if (!enabled) box else box.pointerInput(Unit) {
                // Only watched, never taken: the game below gets every move and click as before.
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: continue
                        if (change.type != PointerType.Mouse) continue
                        near = when (event.type) {
                            PointerEventType.Exit -> false
                            else -> change.position.y <= (if (shown) zone else edge)
                        }
                    }
                }
            }
        },
    ) {
        content()
        if (enabled) {
            AnimatedVisibility(
                visible = shown,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp),
            ) { FullScreenPill() }
        }
    }
}

/** The pill itself: the café's walnut with a brass edge, as the table's own small buttons. */
@Composable
internal fun FullScreenPill(full: Boolean = FullScreen.on, onClick: () -> Unit = { FullScreen.toggle() }) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Felt.Rail.copy(alpha = 0.94f))
            .border(1.dp, Felt.Brass.copy(alpha = 0.8f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 14.dp, top = 6.dp, bottom = 6.dp)
            .testTag("fullscreen-pill"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (full) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen, contentDescription = null, tint = Felt.Brass, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            if (full) "اطلع من ملء الشاشة · Esc" else "ملء الشاشة · F11",
            color = Felt.Parchment,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
        )
    }
}

/**
 * The profile's line for full screen, beside the notifications: on or off, kept for next time.
 * Nothing where this device has no full screen of its own to give (the iPhone).
 */
@Composable
fun FullScreenSetting() {
    if (!FullScreen.supported) return
    val on = FullScreen.on
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, Felt.Brass.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .clickable { FullScreen.toggle() }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("fullscreen-row"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (on) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen, contentDescription = null, tint = Felt.Brass, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("ملء الشاشة", color = Felt.Parchment, style = MaterialTheme.typography.titleSmall)
            Text(FullScreen.note, color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.width(8.dp))
        // On: lit gold, as a chosen felt or frame is; off: only its brass edge.
        Box(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(if (on) Felt.GoldLit else androidx.compose.ui.graphics.Color.Transparent)
                .border(1.dp, if (on) Felt.GoldLit else Felt.Brass.copy(alpha = 0.6f), RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .testTag(if (on) "fullscreen-on" else "fullscreen-off"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (on) "شغّال" else "طافي",
                color = if (on) Felt.Rail else Felt.Muted,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
