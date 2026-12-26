package com.teera.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.LiveCapsule
import com.teera.app.ui.theme.Felt

/**
 * Item 22: the profile's line for the table in the status bar (Android's Live Update and
 * Realme's capsule, the iPhone's Live Activity): whether this phone shows it, and a card
 * that says how, with the steps for this make of phone and a way to its settings.
 * Nothing on a computer or in a browser, which have no such bar.
 */
@Composable
fun LiveCapsuleSetting() {
    if (!LiveCapsule.supported) return
    var open by remember { mutableStateOf(false) }
    // Read again each time the card closes: the player may have just switched it on.
    var looked by remember { mutableIntStateOf(0) }
    val status = remember(looked) { LiveCapsule.status() }
    val ready = status == "ready"
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, Felt.Brass.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .clickable { open = true }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("live-capsule-row"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(tr("الطاولة بشريط الحالة"), color = Felt.Parchment, style = MaterialTheme.typography.titleSmall)
            Text(tr(LiveCapsule.where()), color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.width(8.dp))
        // Ready: lit gold, as a chosen felt or frame is; otherwise only its brass edge.
        Box(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(if (ready) Felt.GoldLit else Color.Transparent)
                .border(1.dp, if (ready) Felt.GoldLit else Felt.Brass.copy(alpha = 0.6f), RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .testTag("live-capsule-$status"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                tr(pillWords(status)),
                color = if (ready) Felt.Rail else Felt.Brass,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
    if (open) LiveCapsuleCard(status, onClose = { open = false; looked++ })
}

private fun pillWords(status: String) = when (status) {
    "ready" -> "شغّالة"
    "notify" -> "إشعار"
    else -> "شغّلها"
}

/** What it is, in three lines, the steps for this phone, and the buttons. */
@Composable
internal fun LiveCapsuleCard(status: String, onClose: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose) {
        Column(
            // Scrolls only on the shortest screens (320 x 568), where it no longer fits whole.
            // A solid backing under the card's own dark gold, so nothing of the profile shows through it.
            Modifier.fillMaxWidth().testTag("liveCapsuleCard")
                .clip(RoundedCornerShape(22.dp)).background(Color(0xFF150D06))
                .goldCard(RoundedCornerShape(22.dp))
                .verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(tr("الطاولة بشريط الحالة"), color = Felt.Parchment, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(
                tr("من تطلع من طيرة وانت بطاولة، تبقى النتيجة ودور منو فوق بشريط الحالة. من يجي دورك تشوف الوقت الباقي، وتكدر ترجع للطاولة بضغطة."),
                color = Felt.Parchment, fontSize = 14.sp, lineHeight = 22.sp,
            )
            Text(
                tr("وانت تنتظر اللاعبين، تبين الكراسي اللي انملت وشكد صارلك تنتظر."),
                color = Felt.Muted, fontSize = 13.sp, lineHeight = 20.sp,
            )
            Text(tr(statusLine(status)), color = if (status == "ready") Felt.Playable else Felt.Brass, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            LiveCapsule.steps().forEachIndexed { i, step ->
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        Modifier.padding(top = 2.dp).size(20.dp).clip(RoundedCornerShape(50)).background(Felt.Brass.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center,
                    ) { Text("${i + 1}", color = Felt.GoldLit, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
                    Spacer(Modifier.width(8.dp))
                    Text(tr(step), color = Felt.Parchment, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.size(4.dp))
            if (LiveCapsule.canOpenSettings) {
                GoldButton(tr("افتح الإعدادات"), { LiveCapsule.openSettings() }, Modifier.fillMaxWidth().testTag("live-open-settings"))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)) {
                if (LiveCapsule.canTry) {
                    var tried by remember { mutableStateOf(false) }
                    Text(
                        tr(if (tried) "اطلع للشاشة الرئيسية وشوف فوق" else "جرّبها"),
                        color = Felt.Brass,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { LiveCapsule.tryIt(); tried = true }
                            .padding(8.dp).testTag("live-try"),
                    )
                }
                Text(
                    tr("تمام"),
                    color = Felt.Muted,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClose).padding(8.dp).testTag("live-close"),
                )
            }
        }
    }
}

private fun statusLine(status: String) = when (status) {
    "ready" -> "✓ مسموحة لطيرة بتلفونك"
    "notify-off" -> "إشعارات طيرة طافية، شغّلها حتى تطلع"
    "live-off" -> "التحديثات المباشرة طافية لطيرة"
    "notify" -> "بتلفونك تطلع إشعار ثابت"
    else -> ""
}

/**
 * The card's words for an Android phone, by its maker and its Android (36 is Android 16, the
 * first with Live Updates). Realme, OPPO and OnePlus show them in their Live Alerts capsule
 * only once Teera is switched on there; Samsung in its Now Bar.
 */
object LiveWords {
    private fun bbk(maker: String) = maker.lowercase() in setOf("realme", "oppo", "oneplus")
    private fun samsung(maker: String) = maker.lowercase() == "samsung"

    fun where(maker: String, sdk: Int): String = when {
        sdk < 36 -> "إشعار ثابت فيه النتيجة ودورك"
        bbk(maker) -> "بكبسولة التنبيهات الحية"
        samsung(maker) -> "بالـ Now Bar وشريط الحالة"
        else -> "بشريط الحالة وشاشة القفل"
    }

    fun steps(maker: String, sdk: Int, notificationsOff: Boolean): List<String> = buildList {
        if (notificationsOff) add("شغّل إشعارات طيرة من الإعدادات")
        when {
            sdk < 36 && bbk(maker) -> {
                add("بتلفونك هسه تطلع إشعار ثابت فيه النتيجة ودورك")
                add("الكبسولة تشتغل ويا realme UI 7 وأندرويد 16 وفوق")
            }
            sdk < 36 -> {
                add("بتلفونك هسه تطلع إشعار ثابت فيه النتيجة ودورك")
                add("على أندرويد 16 تصير تحديث مباشر بشريط الحالة")
            }
            bbk(maker) -> {
                add("الإعدادات ‹ الإشعارات وشريط الحالة ‹ التنبيهات الحية")
                add("من «تنبيهات التطبيقات» شغّل طيرة")
                add("أو بإشعارات طيرة شغّل «التحديثات المباشرة بالتنبيهات الحية»")
            }
            samsung(maker) -> {
                add("الإعدادات ‹ الإشعارات ‹ الإشعارات الحية")
                add("شغّل طيرة حتى تطلع بالـ Now Bar")
            }
            else -> add("بإشعارات طيرة خلي «التحديثات المباشرة» شغّالة")
        }
    }
}
