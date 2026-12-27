package com.teera.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.teera.app.ui.theme.Felt
import com.teera.core.CHANGELOG

/** The «جديد» dot on «شنو الجديد»: on until this version's list is opened (the view model keeps it). */
object NewsDot {
    var on by androidx.compose.runtime.mutableStateOf(false)
    var onSeen: () -> Unit = { on = false }
}

/**
 * The updates page: every version and what it brought, newest first ([CHANGELOG], the same list
 * the website shows). [onTour] puts a way back to this version's pictures under it.
 */
@Composable
fun ChangelogDialog(onClose: () -> Unit, onTour: (() -> Unit)? = null) {
    // Opening the list once takes the «جديد» dot off «شنو الجديد» for this version.
    androidx.compose.runtime.LaunchedEffect(Unit) { NewsDot.onSeen() }
    Dialog(onDismissRequest = onClose) {
      // The list takes what the window leaves after the title and the buttons, at most 460dp,
      // so on a short phone (320x568) «رجوع» stays on the screen (alignment round, Dec 27).
      androidx.compose.foundation.layout.BoxWithConstraints {
        val listMax = if (maxHeight == androidx.compose.ui.unit.Dp.Infinity) 460.dp
            else (maxHeight - (if (onTour != null) 240.dp else 180.dp)).coerceIn(160.dp, 460.dp)
        Plaque {
            Text("تاريخ التحديثات", color = Felt.Brass, style = MaterialTheme.typography.headlineSmall)
            // Each line is its own block, so a long version goes on over the pages a line at a
            // time instead of running under the page arrows (alignment round, Dec 27).
            PagedLazy(
                Modifier.fillMaxWidth().heightIn(max = listMax).testTag("changelog"),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                CHANGELOG.forEachIndexed { r, release ->
                    item {
                        Row(Modifier.padding(top = if (r == 0) 0.dp else 8.dp)) {
                            Text(
                                "نسخة ${release.version}",
                                color = Felt.Brass,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(release.date, color = Felt.Muted, style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                    release.notes.forEachIndexed { i, note ->
                        item {
                            Column(Modifier.fillMaxWidth()) {
                                Text(
                                    "• $note",
                                    color = Felt.Parchment,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                if (i == release.notes.lastIndex) {
                                    HorizontalDivider(Modifier.padding(top = 8.dp), color = Felt.Brass.copy(alpha = 0.25f))
                                }
                            }
                        }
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
}
