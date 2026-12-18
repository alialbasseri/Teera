package com.teera.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.teera.app.ui.theme.Felt
import com.teera.core.REPORT_REASONS

/**
 * Reporting a player to the developer: why (one of [REPORT_REASONS]), a few words if
 * wanted, and blocking them on this phone at the same go. The stores ask that people who
 * talk to each other in a game can do both.
 */
@Composable
fun ReportDialog(
    name: String,
    blocked: Boolean,
    onSend: (reason: String, text: String, alsoBlock: Boolean) -> Unit,
    onClose: () -> Unit,
) {
    var reason by remember { mutableStateOf<String?>(null) }
    var text by remember { mutableStateOf("") }
    var alsoBlock by remember { mutableStateOf(!blocked) }
    Dialog(onDismissRequest = onClose) {
        Plaque {
            Text("بلّغ على $name", color = Felt.Brass, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(
                "يوصل للمطور ويشوفه بأقرب وقت. محد غيره يعرف إنك بلّغت.",
                color = Felt.Muted,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
            REPORT_REASONS.forEach { (key, words) ->
                val picked = reason == key
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (picked) Felt.Brass.copy(alpha = 0.25f) else Color(0x55120B05))
                        .border(1.dp, if (picked) Felt.GoldLit else Felt.Brass.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .clickable { reason = key }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("reason-$key"),
                ) {
                    Text(words, color = if (picked) Felt.GoldLit else Felt.Parchment, style = MaterialTheme.typography.titleSmall)
                }
            }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(300) },
                label = { Text("شنو صار؟ (إذا تحب)") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Felt.Brass,
                    unfocusedBorderColor = Felt.Brass.copy(alpha = 0.5f),
                    focusedLabelColor = Felt.Brass,
                    unfocusedLabelColor = Felt.Muted,
                    focusedTextColor = Felt.Parchment,
                    unfocusedTextColor = Felt.Parchment,
                    cursorColor = Felt.Brass,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            if (!blocked) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { alsoBlock = !alsoBlock }) {
                    Checkbox(
                        checked = alsoBlock,
                        onCheckedChange = { alsoBlock = it },
                        colors = CheckboxDefaults.colors(checkedColor = Felt.Brass, uncheckedColor = Felt.Muted, checkmarkColor = Felt.Ink),
                    )
                    Text("واحظره هم: ما تسمع صوته ولا تشوف كتابته", color = Felt.Parchment, style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onClose) { Text("رجوع", color = Felt.Parchment) }
                GoldButton("دزّ البلاغ", { reason?.let { onSend(it, text, alsoBlock && !blocked) }; onClose() }, enabled = reason != null)
            }
        }
    }
}

/** «حذف الحساب»: asked twice, since nothing of it comes back. */
@Composable
fun DeleteAccountDialog(onDelete: () -> Unit, onClose: () -> Unit) {
    var sure by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onClose) {
        Plaque {
            Text("تحذف حسابك؟", color = Felt.Brass, style = MaterialTheme.typography.headlineSmall)
            Text(
                "ينحذف حسابك من السيرفر نهائياً: اسمك وإيميلك ودخولك بـ Google أو Facebook أو Apple، " +
                    "سجلك وكؤوسك وأيامك وجماعتك. ما يرجع. المباريات اللي لعبتها ويا غيرك تبقى بسجلهم بدون اسمك.",
                color = Felt.Parchment,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { sure = !sure }) {
                Checkbox(
                    checked = sure,
                    onCheckedChange = { sure = it },
                    colors = CheckboxDefaults.colors(checkedColor = Felt.Brass, uncheckedColor = Felt.Muted, checkmarkColor = Felt.Ink),
                    modifier = Modifier.testTag("delete-sure"),
                )
                Text("أكيد، احذف كل شي", color = Felt.Parchment, style = MaterialTheme.typography.bodyMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onClose) { Text("لا، رجوع", color = Felt.Parchment) }
                OutlinedButton(
                    onClick = { onDelete(); onClose() },
                    enabled = sure,
                    modifier = Modifier.testTag("delete-account"),
                ) { Text("احذف حسابي", color = if (sure) Color(0xFFFF8A75) else Felt.Muted) }
            }
        }
    }
}
