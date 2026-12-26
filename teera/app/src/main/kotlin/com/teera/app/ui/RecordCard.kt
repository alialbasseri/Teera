package com.teera.app.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.teera.app.ui.theme.Felt
import com.teera.core.MatchSummary
import com.teera.core.PlayerRecord

/**
 * "سجلّي": what the server's books say about this player — matches won and lost, games,
 * and their latest matches with who they played with and against.
 */
@Composable
fun RecordCard(
    record: PlayerRecord?,
    loading: Boolean,
    kept: Boolean,
    modifier: Modifier = Modifier,
    now: Long = com.teera.app.nowMillis(),
    onOpenMatch: (String, Int) -> Unit = { _, _ -> },
    onRanking: () -> Unit = {},
    /** The latest matches inside this card; the profile shows them in a card of their own ([RecentMatchesCard]). */
    withRecent: Boolean = true,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, Felt.Brass.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("record"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Item 20: the name of the card and the player's place share one line, and the six numbers
        // one row where the phone is wide enough, so «سجلّي» fits on the profile's first page with
        // the name over it, loaded or not, rather than jumping to the next page once it fills.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("سجلّي", color = Felt.Brass, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (record != null) RankPill(record, onRanking)
        }
        when {
            record != null -> Filled(record, now, onOpenMatch, withRecent)
            loading -> Note("دا نجيب سجلّك من السيرفر…")
            !kept -> Note("السيرفر بعد ما يحفظ الگيمات")
            else -> Note("سجلّك يبين هنا من تكون متصل بالنت")
        }
    }
}

/** The latest matches, in a card of their own under «سجلّي» on the profile. */
@Composable
fun RecentMatchesCard(record: PlayerRecord?, modifier: Modifier = Modifier, now: Long = com.teera.app.nowMillis(), onOpenMatch: (String, Int) -> Unit = { _, _ -> }) {
    if (record == null) return
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, Felt.Brass.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("recent-matches"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("آخر المباريات", color = Felt.Brass, style = MaterialTheme.typography.titleSmall)
        if (record.recent.isEmpty()) Note("بعدك ما لعبت أونلاين. أول مباراة تلعبها تنحفظ هنا")
        else record.recent.forEach { match -> MatchLine(match, now) { onOpenMatch(match.id, match.seat) } }
    }
}

@Composable
private fun Note(text: String) =
    Text(text, color = Felt.Muted, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)

/** Their place in the ranking, which opens it. */
@Composable
private fun RankPill(record: PlayerRecord, onRanking: () -> Unit) {
    Text(
        if (record.rank != null) "المركز ${record.rank} · ${record.rating} نقطة" else "الترتيب",
        color = Felt.GoldLit,
        style = MaterialTheme.typography.labelLarge,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, Felt.Brass.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .clickable(onClick = onRanking)
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .testTag("my-rank"),
    )
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun Filled(record: PlayerRecord, now: Long, onOpenMatch: (String, Int) -> Unit, withRecent: Boolean) {
    val stats = listOf(
        Triple("${record.matches}", "مباريات", Felt.Parchment),
        Triple("${record.wins}", "فزت", Felt.Playable),
        Triple("${record.losses}", "خسرت", Felt.Danger),
        Triple("${record.games}", "گيمات", Felt.Parchment),
        Triple("${record.finishes}", "خلّصت", Felt.Parchment),
        Triple("${record.teeras}", "طيّرت", Felt.Parchment),
    )
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Six across when each has room for its word; else two rows of three, as before.
        val perRow = if (maxWidth / 6 >= STAT_ROOM) 6 else 3
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            stats.chunked(perRow).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    row.forEach { (value, label, colour) -> Stat(value, label, colour, small = perRow == 6) }
                }
            }
        }
    }
    // Titles held, then badges earned.
    if (record.titles.isNotEmpty() || record.badges.isNotEmpty()) {
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().testTag("badges"),
        ) {
            record.titles.forEach { Badge("👑 $it", Felt.GoldLit) }
            record.badges.forEach { Badge(it, Felt.Parchment) }
        }
    }
    if (!withRecent) return
    if (record.recent.isEmpty()) {
        Note("بعدك ما لعبت أونلاين. أول مباراة تلعبها تنحفظ هنا")
        return
    }
    HorizontalDivider(color = Felt.Brass.copy(alpha = 0.3f))
    Text("آخر المباريات", color = Felt.Brass, style = MaterialTheme.typography.titleSmall)
    record.recent.forEach { match -> MatchLine(match, now) { onOpenMatch(match.id, match.seat) } }
}

/** The width one number and its word need, side by side with five more. */
private val STAT_ROOM = 50.dp

@Composable
private fun Stat(value: String, label: String, colour: Color = Felt.Parchment, small: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = colour, style = if (small) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall, maxLines = 1)
        Text(label, color = Felt.Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun MatchLine(match: MatchSummary, now: Long, onOpen: () -> Unit) {
    val (verdict, colour) = when (match.won) {
        true -> "فزتوا" to Felt.Playable
        false -> "خسرتوا" to Felt.Danger
        null -> "ما خلصت" to Felt.Muted
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(enabled = match.id.isNotBlank(), onClick = onOpen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "ويا ${match.partner.ifBlank { "؟" }} ضد ${match.opponents.joinToString(" و")}",
                color = Felt.Parchment,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "${whenPlayed(match.startedAtEpochMs, now)} · ${match.games} گيم",
                color = Felt.Muted,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(verdict, color = colour, style = MaterialTheme.typography.labelLarge)
            Text(
                "نحن ${number(match.ourScore)} · هم ${number(match.theirScore)}",
                color = Felt.Muted,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

/** A score kept left to right, so a minus stays in front of its number in Arabic text. */
private fun number(value: Int) = "\u2066$value\u2069"

/** "اليوم", "البارحة", or the date. */
internal fun whenPlayed(at: Long, now: Long): String {
    // year, day of the year, day of the month, month: in this device's own time zone.
    fun day(ms: Long) = com.teera.app.dateParts(ms).let { it[0] * 400 + it[1] }
    val date = com.teera.app.dateParts(at)
    return when (day(now) - day(at)) {
        0 -> "اليوم"
        1 -> "البارحة"
        else -> "${date[2]}/${date[3]}"
    }
}

@Composable
private fun Badge(text: String, colour: Color) {
    Text(
        text,
        color = colour,
        style = MaterialTheme.typography.labelSmall,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, Felt.Brass.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}
