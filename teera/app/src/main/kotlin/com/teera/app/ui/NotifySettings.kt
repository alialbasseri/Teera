package com.teera.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.Felt
import com.teera.core.DayBlock
import com.teera.core.NotifyKind
import com.teera.core.NotifyPrefs

/**
 * The admin page's hours and cap for players who have not set their own (AppConfig.notifyDefault),
 * kept in step with the server by the view model; the profile shows a player's hours through it.
 */
object NotifyNow {
    var adminDefault by mutableStateOf(com.teera.core.NotifyDefault())
}

/** One line for the profile: what comes and when. */
internal fun NotifySummary(p: NotifyPrefs): String {
    val on = NotifyKind.CHOICES.count { p.allows(it.first) }
    val hours = when (p.blocks) {
        DayBlock.DEFAULT -> "طول اليوم"
        DayBlock.EVENING -> "بس بالمسا"
        else -> DayBlock.ALL.filter { it.first in p.blocks }.joinToString("، ") { it.second.substringBefore(" ") }
    }
    return if (on == 0) "كلها طافية" else "$on من ${NotifyKind.CHOICES.size} · ${hours.ifEmpty { "ولا وقت" }} · ${p.cap} باليوم"
}

/**
 * The player's say over notifications (point 14): each kind on or off, the parts of the day
 * nudges may come in, and how many nudges a day at most. Fits on one screen, nothing scrolls.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NotifyDialog(
    current: NotifyPrefs,
    onSave: (NotifyPrefs) -> Unit,
    onClose: () -> Unit,
    /** «جرّب إشعار», where this device can get notifications (Android). */
    onTest: (() -> Unit)? = null,
) {
    var p by remember { mutableStateOf(current) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose) {
        Column(
            // Scrolls on short screens (iPhone SE, 320 x 568), where it no longer fits whole.
            Modifier.fillMaxWidth().testTag("notifyDialog").goldCard(RoundedCornerShape(22.dp))
                .verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("الإشعارات", color = Felt.Parchment, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            NotifyKind.CHOICES.forEach { (kind, words) ->
                val on = p.allows(kind)
                Row(
                    Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(10.dp))
                        .clickable { p = p.copy(off = if (on) p.off + kind else p.off - kind) }
                        .padding(horizontal = 4.dp).testTag("notify-$kind"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(words, color = if (on) Felt.Parchment else Felt.Muted, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Tick(on)
                }
            }
            Text("أوقات التذكيرات", color = Felt.Brass, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
            Text("الدور والعزايم توصل بأي وقت إذا شغّالة", color = Felt.Muted, fontSize = 11.sp)
            // All day, or the evening alone: one tap each; the blocks under them for anything else.
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip("طول اليوم", p.blocks == DayBlock.DEFAULT, "hours-allDay") { p = p.copy(blocks = DayBlock.DEFAULT) }
                Chip("بس بالمسا", p.blocks == DayBlock.EVENING, "hours-evening") { p = p.copy(blocks = DayBlock.EVENING) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DayBlock.ALL.forEach { (id, words, _) ->
                    val on = id in p.blocks
                    Chip(words, on, "block-$id") { p = p.copy(blocks = if (on) p.blocks - id else p.blocks + id) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                Text("أكثر شي باليوم", color = Felt.Brass, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                listOf(1, 2, 3, 5).forEach { n -> Chip("$n", p.cap == n, "cap-$n") { p = p.copy(cap = n) } }
            }
            if (onTest != null) {
                Row(
                    Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(10.dp))
                        .clickable { onClose(); onTest() }.padding(horizontal = 4.dp).testTag("notifyTest"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("توصلك الإشعارات؟", color = Felt.Parchment, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text("جرّب إشعار ‹", color = Felt.Brass, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                GoldSlab(Modifier.weight(1f).height(46.dp).testTag("notifySave"), corner = 12.dp, onClick = { onSave(p.copy(chosen = true)); onClose() }) {
                    Text("احفظ", color = Home3.GoldInk, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, Felt.Brass, RoundedCornerShape(12.dp)).clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) { Text("رجوع", color = Felt.Parchment, fontSize = 15.sp) }
            }
        }
    }
}

@Composable
private fun Tick(on: Boolean) {
    Box(
        Modifier.size(24.dp).clip(CircleShape).background(if (on) Felt.Brass else Color.Transparent).border(1.5.dp, Felt.Brass, CircleShape),
        contentAlignment = Alignment.Center,
    ) { if (on) Text("✓", color = Felt.Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun Chip(text: String, on: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(16.dp)).background(if (on) Felt.Brass else Color(0x33000000))
            .border(1.dp, Felt.Brass, RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp).testTag(tag),
    ) { Text(text, color = if (on) Felt.Ink else Felt.Parchment, fontSize = 13.sp) }
}
