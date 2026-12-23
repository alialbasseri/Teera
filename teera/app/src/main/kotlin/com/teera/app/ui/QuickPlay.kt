package com.teera.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.Felt
import com.teera.core.ServerMessage

/**
 * «العب ويا ناس» when the day's free game is used and the dinars do not cover the price
 * (point 12): an ad pays for this one, or the player earns dinars first.
 */
object QuickPlayNow {
    var asked by mutableStateOf<ServerMessage.MatchPrice?>(null)
    var onAd: () -> Unit = {}
    var onEarn: () -> Unit = {}
}

@Composable
fun QuickPlayChoice() {
    val asked = QuickPlayNow.asked ?: return
    com.teera.app.BackPress(true) { QuickPlayNow.asked = null }
    Box(
        Modifier.fillMaxSize().background(Color(0xCC000000))
            .clickable(remember { MutableInteractionSource() }, indication = null) { QuickPlayNow.asked = null }
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 380.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF3A2616), Color(0xFF1E1309))))
                .border(1.5.dp, Felt.Brass.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
                .padding(20.dp)
                .testTag("quick-play-choice"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("العب ويا ناس", color = Felt.GoldLit, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(
                "لعبة اليوم المجانية خلصت. اللعبة بـ ${asked.price} دينار وعندك ${asked.dinars}.",
                color = Felt.Parchment, fontSize = 15.sp, textAlign = TextAlign.Center,
            )
            if (asked.adsLeft > 0) {
                Choice("🎬 اتفرج إعلان والعب ببلاش", primary = true, tag = "quick-ad") { QuickPlayNow.asked = null; QuickPlayNow.onAd() }
            } else {
                Text("خلصت إعلانات اليوم", color = Felt.Muted, fontSize = 13.sp)
            }
            Choice("🪙 اربح دنانير", primary = asked.adsLeft == 0, tag = "quick-earn") { QuickPlayNow.asked = null; QuickPlayNow.onEarn() }
            Text("ارجع باچر وأول لعبة ببلاش", color = Felt.Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun Choice(text: String, primary: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(50))
            .background(if (primary) Brush.verticalGradient(listOf(Color(0xFFF0D79A), Color(0xFFD9B166), Color(0xFFA67C2E))) else Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x22FFFFFF))))
            .clickable(onClick = onClick).padding(vertical = 12.dp).testTag(tag),
        contentAlignment = Alignment.Center,
    ) { CoinText(text, color = if (primary) Felt.Ink else Felt.Parchment, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
}
