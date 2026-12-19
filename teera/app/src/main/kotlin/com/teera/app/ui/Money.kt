package com.teera.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.Invites
import com.teera.core.AppConfig
import com.teera.core.Products
import com.teera.core.ServerMessage
import com.teera.app.ui.theme.Felt

/** Dinars, the store and inviting friends, as the home's pages need them. */
data class Money(
    /** This player's short code, the one a friend types in. */
    val myCode: String = "",
    val dinars: Int? = null,
    val config: AppConfig = AppConfig(),
    val inviteAnswer: ServerMessage.InviteAnswer? = null,
    val walletNote: String? = null,
    /** The game's own ad is playing to open this look. */
    val houseUnlock: com.teera.app.ui.theme.Skin? = null,
    val prices: Map<String, String> = emptyMap(),
    val noAds: Boolean = false,
    val onShare: (String) -> Unit = {},
    val onUseInvite: (String) -> Unit = {},
    val onAnswerSeen: () -> Unit = {},
    val onNoteSeen: () -> Unit = {},
    val onHouseUnlockDone: (Boolean) -> Unit = {},
    val onBuy: (String) -> Unit = {},
    val onAdAudio: (Boolean) -> Unit = {},
)

/**
 * «ادعي صديق»: your code and a link to send; a friend who installs and plays a game earns you
 * dinars. Somebody new types the code of the friend who sent them.
 */
@Composable
internal fun InvitePage(money: Money, onBack: () -> Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF2A1A0C), Color(0xFF120A04)))).clickable(enabled = false) {}.testTag("invitePage")) {
        Column(Modifier.fillMaxSize()) {
            PageHead("ادعي صديق", onBack)
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 20.dp).padding(bottom = NAV_HEIGHT)) {
                val tight = maxHeight < 560.dp
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(if (tight) 10.dp else 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🎁", fontSize = if (tight) 40.sp else 56.sp)
                    Text(
                        "كل صديق ينزّل طيرة ويلعب أول لعبة، تاخذ ${money.config.inviteReward} دينار",
                        color = Felt.Parchment, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                    )
                    // The code, big, in its own letters left to right.
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("myInviteCode")) {
                            money.myCode.forEach { ch ->
                                Box(
                                    Modifier.size(40.dp, 52.dp).clip(RoundedCornerShape(10.dp)).background(Home3.gold),
                                    contentAlignment = Alignment.Center,
                                ) { Text("$ch", color = Home3.GoldInk, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                    GoldSlab(Modifier.fillMaxWidth().height(58.dp).testTag("shareInvite"), onClick = { money.onShare(Invites.message(money.myCode)) }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Share, contentDescription = null, tint = Home3.GoldInk)
                            Text("ابعث الرابط لصديقك", color = Home3.GoldInk, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(if (tight) 0.dp else 6.dp))
                    Text("جديد باللعبة؟ اكتب كود الصديق اللي دعاك", color = Home3.Cream, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    val box = RoundedCornerShape(16.dp)
                    Row(Modifier.fillMaxWidth().height(54.dp).goldCard(box), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.foundation.text.BasicTextField(
                            value = code,
                            onValueChange = { code = it.uppercase().filter(Char::isLetterOrDigit).take(6) },
                            singleLine = true,
                            textStyle = TextStyle(color = Felt.Parchment, fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = 5.sp),
                            cursorBrush = SolidColor(Felt.Brass),
                            modifier = Modifier.weight(1f).padding(horizontal = 14.dp).testTag("friendCode"),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (code.isEmpty()) Text("كود صديقك", color = Felt.Muted, fontSize = 15.sp)
                                    inner()
                                }
                            },
                        )
                        Box(
                            Modifier.width(92.dp).fillMaxSize()
                                .background(if (code.length == 6) Home3.gold else Brush.verticalGradient(listOf(Color(0xFF6E5A3A), Color(0xFF4A3A22))))
                                .clickable(enabled = code.length == 6) { money.onUseInvite(code) }
                                .testTag("useInvite"),
                            contentAlignment = Alignment.Center,
                        ) { Text("تمام", color = Home3.GoldInk, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                    }
                    money.inviteAnswer?.let { answer ->
                        Text(
                            answer.words, color = if (answer.ok) Color(0xFF8FE3A0) else Color(0xFFFFB4A0),
                            fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.clickable { money.onAnswerSeen() },
                        )
                    }
                }
            }
        }
    }
}

/**
 * The store: dinar packs and «بلا إعلانات», at the store's own prices. Shown only once the
 * developer switches the store on; until then the tab says «قريباً».
 */
@Composable
internal fun ShopPage(money: Money, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF2A1A0C), Color(0xFF120A04)))).clickable(enabled = false) {}.testTag("shopPage")) {
        Column(Modifier.fillMaxSize()) {
            PageHead("المتجر", onBack)
            Column(
                Modifier.fillMaxWidth().weight(1f).padding(horizontal = 20.dp).padding(bottom = NAV_HEIGHT),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("دنانيرك: ${money.dinars ?: 0} 🪙", color = Felt.Parchment, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                ShopRow("1,000 دينار", "تفتح بيها الثيمات والإطارات", money.prices[Products.DINARS_SMALL], "buy-small") { money.onBuy(Products.DINARS_SMALL) }
                ShopRow("5,000 دينار", "الأوفر", money.prices[Products.DINARS_BIG], "buy-big") { money.onBuy(Products.DINARS_BIG) }
                if (money.noAds) {
                    Text("✓ اشتريت «بلا إعلانات»", color = Color(0xFF8FE3A0), fontSize = 15.sp)
                } else {
                    ShopRow("بلا إعلانات", "ماكو إعلانات بين الگيمات، للأبد", money.prices[Products.NO_ADS], "buy-noads") { money.onBuy(Products.NO_ADS) }
                }
                Text(
                    "الشراء من خلال Google Play أو App Store. الدنانير توصلك بعد ما يتأكد السيرفر من الشراء.",
                    color = Felt.Muted, fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun ShopRow(title: String, sub: String, price: String?, tag: String, onBuy: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().height(78.dp).goldCard(shape).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Felt.Parchment, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = Felt.Muted, fontSize = 12.sp)
        }
        GoldSlab(Modifier.width(104.dp).height(44.dp).testTag(tag), corner = 12.dp, onClick = onBuy) {
            Text(price ?: "اشتري", color = Home3.GoldInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** A word from the server about the dinars, over the bottom of the home, gone with a tap. */
@Composable
internal fun WalletNote(text: String, onSeen: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.padding(horizontal = 24.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xF02E1E10))
            .border(1.dp, Felt.Brass, RoundedCornerShape(16.dp)).clickable(onClick = onSeen).padding(14.dp).testTag("walletNote"),
    ) { Text(text, color = Felt.Parchment, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
    androidx.compose.runtime.LaunchedEffect(text) {
        kotlinx.coroutines.delay(5_000)
        onSeen()
    }
}
