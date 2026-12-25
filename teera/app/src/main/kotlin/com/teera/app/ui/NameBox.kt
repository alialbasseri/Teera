package com.teera.app.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.teera.app.ui.theme.Felt
import com.teera.core.Names
import com.teera.core.ServerMessage

/**
 * One name, one player (review item 16): what the server said of the name being typed, and the
 * hands to ask it, set by the app's model. Without a server (the Wi-Fi, no internet) nothing is
 * checked and a name is kept on the phone, as before.
 */
object NameDesk {
    /** The server's answer about the last name asked about. */
    var check by mutableStateOf<ServerMessage.NameCheck?>(null)
    /** Another player held this player's name first: the choice to make, once. */
    var taken by mutableStateOf<ServerMessage.NameTaken?>(null)
    /** Waiting on the server to take a name. */
    var busy by mutableStateOf(false)
    /** Whether a server can be asked at all. */
    var online by mutableStateOf(false)

    /** Words to start a name box with, once (the pictures of these screens); empty in the game. */
    var draft = ""

    var ask: (String) -> Unit = {}
    var choose: (String) -> Unit = {}
    var keep: () -> Unit = {}

    /** The answer, if it is about [typed]. */
    fun answerFor(typed: String): ServerMessage.NameCheck? =
        check?.takeIf { Names.key(it.name) == Names.key(typed) && Names.clean(it.name).length == Names.clean(typed).length }

    /** Whether [typed] may be chosen now: free by the server's word, or nobody to ask. */
    fun mayChoose(typed: String): Boolean {
        Names.problem(typed)?.let { return false }
        if (!online) return true
        return answerFor(typed)?.free == true
    }
}

/** Asks about [typed] a moment after the typing stops, not at every letter. */
@Composable
internal fun AskAboutName(typed: String, skip: Boolean = false) {
    LaunchedEffect(typed, skip) {
        if (skip || Names.problem(typed) != null) return@LaunchedEffect
        kotlinx.coroutines.delay(450)
        NameDesk.ask(Names.clean(typed))
    }
}

/**
 * Under a name box: whether the name is free, why it cannot be, and free names close to it to
 * tap. Nothing while the name is still too short to say anything about.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NameAnswer(typed: String, onPick: (String) -> Unit, mine: Boolean = false) {
    val clean = Names.clean(typed)
    if (clean.isEmpty() || mine) return
    val local = Names.problem(clean)
    val answer = NameDesk.answerFor(clean)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when {
            local != null && Names.key(clean).length >= Names.MIN -> Text(local, color = Felt.Danger, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, modifier = Modifier.testTag("name-problem"))
            local != null -> Unit
            !NameDesk.online -> Unit
            answer == null -> Text("نشوف إذا الاسم متوفر…", color = Felt.Muted, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
            answer.free -> Text("✓ الاسم متوفر", color = Felt.Playable, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, modifier = Modifier.testTag("name-free"))
            else -> Text(
                if (answer.suggestions.isEmpty()) answer.problem else "${answer.problem}، هذني فاضية:",
                color = Felt.Danger, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, modifier = Modifier.testTag("name-problem"),
            )
        }
        NamePicks(answer?.takeIf { !it.free }?.suggestions.orEmpty(), onPick)
    }
}

/** Free names to tap, in a row that wraps. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NamePicks(picks: List<String>, onPick: (String) -> Unit) {
    if (picks.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) { picks.forEach { NameChip(it) { onPick(it) } } }
}

@Composable
private fun NameChip(name: String, onClick: () -> Unit) {
    Box(
        Modifier
            .border(1.dp, Felt.Brass.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("name-pick"),
        contentAlignment = Alignment.Center,
    ) {
        Text(name, color = Felt.Parchment, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
internal fun nameFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Felt.Brass,
    unfocusedBorderColor = Felt.Brass.copy(alpha = 0.5f),
    focusedLabelColor = Felt.Brass,
    unfocusedLabelColor = Felt.Muted,
    focusedTextColor = Felt.Parchment,
    unfocusedTextColor = Felt.Parchment,
    cursorColor = Felt.Brass,
)

/**
 * Another player held this player's name first (NameBook on the server): everything of theirs
 * stays, under a name close to it. Keep that name, or pick another; asked until they choose.
 */
@Composable
internal fun NameTakenDialog(taken: ServerMessage.NameTaken) {
    var typed by remember(taken) { mutableStateOf(NameDesk.draft.ifEmpty { taken.now }.also { NameDesk.draft = "" }) }
    val keeping = Names.key(typed) == Names.key(taken.now)
    AskAboutName(typed, skip = keeping)
    androidx.compose.ui.window.Dialog(
        onDismissRequest = {},
        properties = androidx.compose.ui.window.DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Plaque {
            Text("اسمك تغيّر", color = Felt.Brass, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(
                "لاعب ثاني دخل باسم «${taken.was}» قبلك، فصار اسمك «${taken.now}».",
                color = Felt.Parchment,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                "سجلك ودنانيرك وكؤوسك وجماعتك كلها باقية. خليه أو اختار غيره:",
                color = Felt.Muted,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it.take(Names.MAX) },
                label = { Text("اسمك") },
                singleLine = true,
                colors = nameFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("name-taken-field"),
            )
            if (!keeping) NameAnswer(typed, onPick = { typed = it })
            else NamePicks(taken.suggestions, onPick = { typed = it })
            val ok = if (keeping) true else NameDesk.mayChoose(typed)
            GoldButton(
                when {
                    NameDesk.busy -> "لحظة…"
                    keeping -> "خلي «${taken.now}»"
                    else -> "خلي «${Names.clean(typed)}»"
                },
                { if (!NameDesk.busy && ok) { if (keeping) NameDesk.keep() else NameDesk.choose(typed) } },
                Modifier.testTag("name-taken-ok"),
                enabled = ok && !NameDesk.busy,
            )
        }
    }
}

/**
 * «غيّر اسمك», from the profile: the new name is checked as it is typed, and kept only once the
 * server says it is free (or with no server, on the phone). Closes once the name has changed.
 */
@Composable
internal fun RenameDialog(current: String, onClose: () -> Unit) {
    var typed by remember { mutableStateOf(NameDesk.draft.ifEmpty { current }.also { NameDesk.draft = "" }) }
    val same = Names.clean(typed) == Names.clean(current)
    AskAboutName(typed, skip = same)
    // The server took it: the profile shows the new name.
    var asked by remember { mutableStateOf(false) }
    LaunchedEffect(current) { if (asked) onClose() }
    val ok = !same && Names.problem(typed) == null && NameDesk.mayChoose(typed)
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose) {
        Plaque {
            Text("غيّر اسمك", color = Felt.Brass, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it.take(Names.MAX) },
                label = { Text("اسمك") },
                singleLine = true,
                colors = nameFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("rename-field"),
            )
            if (!same) NameAnswer(typed, onPick = { typed = it })
            GoldButton(
                if (NameDesk.busy) "لحظة…" else "احفظ الاسم",
                { if (ok && !NameDesk.busy) { asked = true; NameDesk.choose(typed) } },
                Modifier.testTag("rename-save"),
                enabled = ok && !NameDesk.busy,
            )
            Text(
                "رجوع",
                color = Felt.Muted,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clickable(onClick = onClose).padding(horizontal = 16.dp, vertical = 6.dp).testTag("rename-close"),
            )
        }
    }
}
