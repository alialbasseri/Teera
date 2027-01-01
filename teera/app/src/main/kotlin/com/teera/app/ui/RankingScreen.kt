package com.teera.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.Felt
import com.teera.core.Leaderboard

/**
 * The ranking: everybody who has played a match against people, strongest first, and
 * the partnerships that win most. This player's own line stands out.
 */
@Composable
fun RankingScreen(
    board: Leaderboard?,
    loading: Boolean,
    kept: Boolean,
    myId: String,
    onClose: () -> Unit,
    /** Tournaments this phone knows, and making or opening one. */
    tournaments: List<com.teera.core.Tournament> = emptyList(),
    onOpenTournament: (String) -> Unit = {},
    onCreateTournament: (String, List<String>) -> Unit = { _, _ -> },
) {
    var tab by rememberSaveable { mutableStateOf(0) }
    val pairs = tab == 1
    var creating by remember { mutableStateOf(false) }
    if (creating) {
        CreateTournamentDialog(onCreate = { name, teams -> creating = false; onCreateTournament(name, teams) }, onClose = { creating = false })
    }
    Box(Modifier.fillMaxSize()) {
    WalnutRoom {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع", tint = Felt.Brass)
                }
            }
            Text(
                "الترتيب",
                color = Felt.Brass,
                fontSize = 44.sp,
                style = MaterialTheme.typography.displayLarge,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            // The four words share one size, the largest at which all four fit the row in the
            // player's language at their text size: a long Kurdish word is never cut (alignment round, Dec 27).
            val words = listOf("اللاعبين", "الثنائيات", "الألقاب", "البطولات")
            val base = MaterialTheme.typography.labelLarge
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                val measurer = androidx.compose.ui.text.rememberTextMeasurer()
                val pad = with(androidx.compose.ui.platform.LocalDensity.current) { (TAB_PAD * 2 * words.size + 2.dp).roundToPx() }
                val room = constraints.maxWidth - pad
                val k = androidx.compose.runtime.remember(room, base, Lang.current) {
                    val natural = words.sumOf { measurer.measure(tr(it), base, maxLines = 1, softWrap = false).size.width }
                    if (natural <= room) 1f else (room.toFloat() / natural * 0.98f).coerceIn(0.55f, 1f)
                }
                val style = base.copy(fontSize = base.fontSize * k, lineHeight = if (base.lineHeight.isSpecified) base.lineHeight * k else base.lineHeight)
                Row(
                    Modifier
                        .align(Alignment.Center)
                        .padding(vertical = 10.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, Felt.Brass.copy(alpha = 0.6f), RoundedCornerShape(20.dp)),
                ) {
                    Tab(words[0], tab == 0, "tab-players", style) { tab = 0 }
                    Tab(words[1], tab == 1, "tab-pairs", style) { tab = 1 }
                    Tab(words[2], tab == 2, "tab-titles", style) { tab = 2 }
                    Tab(words[3], tab == 3, "tab-tournaments", style) { tab = 3 }
                }
            }

            if (tab == 3) {
                Tournaments(tournaments, onOpenTournament) { creating = true }
                return@Column
            }
            if (tab == 2) {
                val titles = board?.titles.orEmpty()
                if (titles.isEmpty()) {
                    Note(if (board == null && loading) "دا نجيب الألقاب…" else "بعد محد أخذ لقب. العبوا وشوفوا منو ياخذها")
                    return@Column
                }
                PagedLazy(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("titles")) {
                    itemsIndexed(titles, key = { _, it -> it.title }) { _, title ->
                        Line(
                            place = 0,
                            avatars = listOf(title.avatar),
                            names = listOf(title.title + " · " + title.name),
                            mine = title.playerId == myId,
                            onOpen = { ProfileNow.show(title.playerId, title.name, title.avatar) },
                            big = "👑",
                            small = title.value,
                        )
                    }
                }
                return@Column
            }

            val empty = when {
                board == null && loading -> "دا نجيب الترتيب…"
                board == null && !kept -> "السيرفر بعد ما يحفظ الگيمات"
                board == null -> "الترتيب يبين من تكون متصل بالنت"
                !pairs && board.players.isEmpty() -> "بعد ماكو مباريات بالترتيب"
                pairs && board.pairs.isEmpty() -> "بعد ماكو ثنائي لعب ويا بعض"
                else -> null
            }
            if (empty != null) {
                Note(empty)
                Note("تنحسب المباراة إذا بكل فريق لاعب واحد على الأقل، مو بوتات بس")
                return@Column
            }
            // Each player's line opens their profile (review item 12: say so, it was not found).
            if (!pairs && HouseAdsNow.features.likes) {
                Text(
                    "دوس على أي لاعب حتى تشوف بروفايله",
                    color = Felt.Muted, style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 6.dp).testTag("ranking-hint"),
                )
            }
            PagedLazy(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("ranking")) {
                if (!pairs) {
                    itemsIndexed(board!!.players, key = { _, it -> it.playerId }) { index, player ->
                        Line(
                            place = index + 1,
                            avatars = listOf(player.avatar),
                            names = listOf(player.name),
                            mine = player.playerId == myId,
                            onOpen = { ProfileNow.show(player.playerId, player.name, player.avatar) },
                            big = "${player.rating}",
                            small = "${player.matches} مباراة · ${player.wins} فوز" +
                                if (player.matches < com.teera.core.Ranking.MIN_MATCHES) {
                                    " · باقيله ${com.teera.core.Ranking.MIN_MATCHES - player.matches} حتى يدخل الترتيب"
                                } else "",
                        )
                    }
                } else {
                    itemsIndexed(board!!.pairs, key = { index, it -> "$index:" + it.names.joinToString() }) { index, pair ->
                        Line(
                            place = index + 1,
                            avatars = pair.avatars,
                            names = pair.names,
                            mine = false,
                            big = "${pair.wins * 100 / pair.matches.coerceAtLeast(1)}٪",
                            small = "${pair.matches} مباراة · ${pair.wins} فوز",
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun Tab(text: String, chosen: Boolean, tag: String, style: androidx.compose.ui.text.TextStyle, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Box(
        Modifier
            .background(if (chosen) Felt.Brass else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = TAB_PAD, vertical = 8.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (chosen) Felt.Ink else Felt.Parchment, style = style, maxLines = 1, softWrap = false)
    }
}

/** The room each side of a tab's word. */
private val TAB_PAD = 10.dp

@Composable
private fun Note(text: String) = Text(
    text,
    color = Felt.Muted,
    style = MaterialTheme.typography.bodyMedium,
    textAlign = TextAlign.Center,
    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
)

/** One place in the ranking: its number (gold, silver, bronze for the first three). */
@Composable
private fun Line(place: Int, avatars: List<String>, names: List<String>, mine: Boolean, big: String, small: String, onOpen: (() -> Unit)? = null) {
    val medal = when (place) {
        1 -> Felt.GoldLit
        2 -> Color(0xFFC9CED6)
        3 -> Color(0xFFCD8B4E)
        else -> Felt.Muted
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (mine) Felt.Brass.copy(alpha = 0.22f) else Color(0x99120B05))
            .border(1.dp, if (mine) Felt.Brass else Felt.Brass.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
            .then(if (onOpen != null) Modifier.clickable(onClickLabel = "البروفايل", onClick = onOpen) else Modifier)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (place > 0) {
            Text("$place", color = medal, style = MaterialTheme.typography.titleLarge, modifier = Modifier.width(30.dp), textAlign = TextAlign.Center)
        }
        Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
            avatars.forEachIndexed { index, avatar ->
                Box(Modifier.size(36.dp).clip(CircleShape).border(1.dp, Felt.Brass, CircleShape)) {
                    Avatar(avatar, names.getOrElse(index) { "" }, 36.dp)
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                names.joinToString(" و"),
                color = Felt.Parchment,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(small, color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
        }
        Text(big, color = if (mine) Felt.GoldLit else Felt.Brass, style = MaterialTheme.typography.titleLarge)
    }
}

/** The tournaments tab: make one, open one by its code, or open one already known. */
@Composable
private fun Tournaments(known: List<com.teera.core.Tournament>, onOpen: (String) -> Unit, onCreate: () -> Unit) {
    var code by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GoldButton("سوّي بطولة", onCreate, Modifier.testTag("new-tournament"))
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.OutlinedTextField(
                value = code,
                onValueChange = { code = it.uppercase().filter(Char::isLetterOrDigit).take(6) },
                label = { Text("كود بطولة") },
                singleLine = true,
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Felt.Brass, unfocusedBorderColor = Felt.Brass.copy(alpha = 0.5f),
                    focusedLabelColor = Felt.Brass, unfocusedLabelColor = Felt.Muted,
                    focusedTextColor = Felt.Parchment, unfocusedTextColor = Felt.Parchment, cursorColor = Felt.Brass,
                ),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            BrassButton("افتح", { onOpen(code) }, enabled = code.length >= 4)
        }
        if (known.isEmpty()) Note("سوّي بطولة لجماعتك، أو افتح وحدة بكودها")
        PagedLazy(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(known, key = { _, it -> it.id }) { _, t ->
                val status = t.champion?.let { "🏆 ${t.teams[it]}" }
                    ?: t.rounds.indexOfFirst { round -> round.any { it.winner == null } }.takeIf { it >= 0 }?.let { t.roundName(it) }
                    ?: ""
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x99120B05))
                        .border(1.dp, Felt.Brass.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                        .clickable { onOpen(t.id) }
                        .padding(12.dp)
                        .testTag("tournament-${t.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(t.name, color = Felt.Parchment, style = MaterialTheme.typography.titleSmall)
                        Text("${t.teams.size} فرق · ${t.id}", color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
                    }
                    Text(status, color = Felt.Brass, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
