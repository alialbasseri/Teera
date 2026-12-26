package com.teera.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.Felt
import com.teera.app.ui.theme.Messiri
import com.teera.core.WidgetLooks
import com.teera.core.WidgetPal
import com.teera.core.WidgetState
import com.teera.core.widgetMoment

/**
 * Item 28: what a phone shows on adding a widget (WidgetSetupActivity on Android): the main
 * widget's look (Ali, 26 Dec: all three, the player picks) or, for the friend's widget, which
 * friend. In the café, with the real widgets to tap.
 */
@Composable
fun WidgetSetupScreen(friendWidget: Boolean, state: WidgetState, now: Long, onLook: (String) -> Unit, onFriend: (String) -> Unit) {
    CafeTable {
        Box(Modifier.fillMaxSize().background(Color(0x99000000)))
        BoxWithConstraints(Modifier.fillMaxSize().padding(20.dp)) {
        // Three widgets one under the other must fit the smallest phone with nothing scrolled (Ali's rule).
        val k = minOf(1f, maxWidth / WidgetSize.MEDIUM.w, (maxHeight - 60.dp - 46.dp * 3) / (WidgetSize.MEDIUM.h * 3))
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (friendWidget) "اختار الصديق" else "اختار شكل الودجت",
                color = Felt.Parchment, fontSize = 24.sp, fontFamily = Messiri, fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(16.dp))
            if (friendWidget) FriendPicker(state.pals, k, onFriend) else LookPicker(state, now, k, onLook)
        }
        }
    }
}

@Composable
private fun LookPicker(state: com.teera.core.WidgetState, now: Long, k: Float, onPick: (String) -> Unit) {
    val news = widgetNews(widgetMoment(state, now))
    listOf(WidgetLooks.CAFE to WidgetStyle.CAFE, WidgetLooks.FELT to WidgetStyle.FELT, WidgetLooks.MEDALLION to WidgetStyle.MEDALLION).forEach { (look, style) ->
        Box(Modifier.padding(vertical = 6.dp).clip(RoundedCornerShape(22.dp)).clickable { onPick(look) }) {
            Fit(k) { TeeraWidgetFace(style, WidgetSize.MEDIUM, news, it) }
        }
        Text(style.label, color = Felt.GoldLit, fontSize = 14.sp, fontFamily = Messiri)
    }
}

/** A widget at its own size, made smaller to fit a narrow phone. */
@Composable
private fun Fit(k: Float, content: @Composable (Modifier) -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(WidgetSize.MEDIUM.w * k, WidgetSize.MEDIUM.h * k), contentAlignment = Alignment.Center) {
            content(Modifier.requiredSize(WidgetSize.MEDIUM.w, WidgetSize.MEDIUM.h).graphicsLayer(scaleX = k, scaleY = k))
        }
    }
}

@Composable
private fun FriendPicker(pals: List<WidgetPal>, k: Float, onPick: (String) -> Unit) {
    if (pals.isEmpty()) {
        Text("ما عندك أصحاب بعد. ضيف صديق من «ويا جماعتك» باللعبة وارجع حطه.", color = Felt.Parchment, fontSize = 16.sp, fontFamily = Messiri)
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier.clip(RoundedCornerShape(14.dp)).background(Brush.verticalGradient(listOf(Color(0xFFFFF0C2), Color(0xFFA67C2E))))
                .clickable { onPick("") }.padding(horizontal = 24.dp, vertical = 10.dp),
        ) { Text("تمام", color = Color(0xFF2E1C0C), fontSize = 17.sp, fontFamily = Messiri, fontWeight = FontWeight.Bold) }
        return
    }
    val first = pals.first()
    Fit(k) { FriendWidgetFace(WidgetFriend(first.name, pictureOf(first.avatar), first.streak, online = false, playedToday = false), WidgetSize.MEDIUM, it) }
    Spacer(Modifier.height(16.dp))
    // The friends in a row that pages sideways (nothing scrolls down, Ali's rule).
    // Whole friends only: as many as fit side by side, each in an equal share, the rest one swipe away.
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    val fit = maxOf(1, (maxWidth / 84.dp).toInt())
    val share = if (pals.size > fit) maxWidth / fit else 84.dp
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        pals.forEach { pal ->
            Column(
                Modifier.width(share).clip(RoundedCornerShape(16.dp)).clickable { onPick(pal.id) }.padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(64.dp).clip(CircleShape).border(2.dp, Color(0xFFC4923F), CircleShape)) {
                    PresetAvatar(pictureOf(pal.avatar), Modifier.fillMaxSize())
                }
                Text(pal.name, color = Felt.Parchment, fontSize = 14.sp, fontFamily = Messiri, maxLines = 1)
            }
        }
    }
    }
}
