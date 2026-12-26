package com.teera.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.teera.app.ui.theme.Felt
import com.teera.core.CHANGELOG

/**
 * The updates page: every version and what it brought, newest first ([CHANGELOG], the same list
 * the website shows). [onTour] puts a way back to this version's pictures under it.
 */
@Composable
fun ChangelogDialog(onClose: () -> Unit, onTour: (() -> Unit)? = null) {
    Dialog(onDismissRequest = onClose) {
        Plaque {
            Text("تاريخ التحديثات", color = Felt.Brass, style = MaterialTheme.typography.headlineSmall)
            PagedLazy(
                Modifier.fillMaxWidth().heightIn(max = 460.dp).testTag("changelog"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(CHANGELOG) { release ->
                    Column(Modifier.fillMaxWidth()) {
                        Row {
                            Text(
                                "نسخة ${release.version}",
                                color = Felt.Brass,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(release.date, color = Felt.Muted, style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(top = 4.dp))
                        }
                        release.notes.forEach { note ->
                            Text(
                                "• $note",
                                color = Felt.Parchment,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        HorizontalDivider(Modifier.padding(top = 8.dp), color = Felt.Brass.copy(alpha = 0.25f))
                    }
                }
            }
            if (onTour != null) {
                Button(
                    onClick = onTour,
                    colors = ButtonDefaults.buttonColors(containerColor = Felt.Ink, contentColor = Felt.Brass),
                    modifier = Modifier.fillMaxWidth().testTag("changelog-tour"),
                ) { Text("شوف الجديد بالصور", style = MaterialTheme.typography.labelLarge) }
            }
            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(containerColor = Felt.Brass, contentColor = Felt.Ink),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("رجوع", style = MaterialTheme.typography.labelLarge) }
        }
    }
}
