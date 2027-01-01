package com.teera.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.Felt
import com.teera.core.CupPhase
import com.teera.core.CupView

/** «بطولة الأسبوع» for the home page: where it stands, and what a tap does. */
data class CupCard(
    val view: CupView,
    val onSignUp: (partnerCode: String) -> Unit = {},
    val onLeave: () -> Unit = {},
    /** The bracket, once drawn. */
    val onOpen: () -> Unit = {},
) {
    /** The card shows while sign-up is open and while the cup is being played. */
    val shows: Boolean get() = view.phase == CupPhase.OPEN || view.phase == CupPhase.RUNNING
}

/** Baghdad keeps +3 all year (no summer time since 2008), so its clock needs no time-zone tables. */
private const val BAGHDAD_MS = 3 * 3_600_000L

/** «الجمعة 9 بالليل»: the cup's start as players say it. */
internal fun cupStartWords(startsAt: Long): String {
    val local = startsAt + BAGHDAD_MS
    val days = local.floorDiv(86_400_000L)
    // 1 January 1970 was a Thursday, ISO day 4.
    val iso = (days + 3).mod(7L).toInt() + 1
    val hour = (local.mod(86_400_000L) / 3_600_000L).toInt()
    val part = when (hour) {
        in 5..11 -> "الصبح"
        in 12..14 -> "الظهر"
        in 15..17 -> "العصر"
        in 18..20 -> "المسا"
        else -> "بالليل"
    }
    val twelve = if (hour % 12 == 0) 12 else hour % 12
    return "${com.teera.core.WeeklyCup.dayName(iso)} $twelve $part"
}

/**
 * The cup's card in the banner's place on the home page, the same height as the season's
 * banner so nothing round it moves: the trophy, when it starts and the prize, the pairs in,
 * and a gold button to sign up or leave (or to see the bracket once it is drawn).
 */
@Composable
internal fun WeeklyCupBanner(card: CupCard, modifier: Modifier = Modifier) {
    val v = card.view
    var details by remember { mutableStateOf(false) }
    val running = v.phase == CupPhase.RUNNING
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .goldCard(shape)
            .clickable { if (running) card.onOpen() else details = true }
            .padding(start = 12.dp, end = 6.dp)
            .testTag("weekly-cup"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = Home3.GoldMid, modifier = Modifier.size(24.dp))
        // On a narrow phone, a live cup that does not fit says only «🔴 مباشر» (item 30): never cut.
        val live = running && SocialNow.social.liveUrl() != null
        var narrow by remember(live) { mutableStateOf(false) }
        // Where the line does not fit, the prize goes first, then the time: what shows is always
        // whole, never cut with «…» (alignment round, Dec 27).
        var drop by remember(live, v.startsAt, v.winnerDinars, running) { mutableStateOf(0) }
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold, color = Home3.GoldTop))
                append(if (live && narrow) "🔴 مباشر" else "بطولة الأسبوع")
                pop()
                if (!(live && narrow)) {
                    if (drop < 2) append(if (running) (if (live) " · 🔴 مباشر" else " · تلعب هسه") else " · ${cupStartWords(v.startsAt)}")
                    // While it plays the prize is known; the room goes to «🔴 مباشر» (item 30).
                    if (drop < 1 && v.winnerDinars > 0 && !live) append(" · 🏆 ${grouped(v.winnerDinars)}")
                }
            },
            color = Home3.Cream,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = {
                if (it.hasVisualOverflow) {
                    if (live && !narrow) narrow = true
                    else if (!live && drop < 2) drop++
                }
            },
            modifier = Modifier.weight(1f),
        )
        Text(
            "${v.pairs}/${v.teams}",
            color = Home3.GoldInk,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(Home3.Cream).padding(horizontal = 7.dp, vertical = 1.dp),
        )
        val stream = SocialNow.social.liveUrl()
        val openUri = androidx.compose.ui.platform.LocalUriHandler.current
        val (label, act) = when {
            // Those not playing watch the stream (item 30); the row itself still opens the bracket.
            running && !v.mine && stream != null -> "البث" to { HouseAdsNow.tap("cup", "open"); runCatching { openUri.openUri(stream) }; Unit }
            running -> "الجدول" to card.onOpen
            v.mine -> "انسحب" to card.onLeave
            else -> "سجّل" to { card.onSignUp("") }
        }
        // The slab sizes itself by its modifier alone (its face fills it), so it is given its size.
        GoldSlab(Modifier.width(74.dp).height(36.dp).testTag("weekly-cup-go"), corner = 11.dp, onClick = act) {
            Text(label, color = Home3.GoldInk, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
    if (details) CupDetails(card, onClose = { details = false })
}

/** The cup's details before the draw: the prizes, who is in, and signing up beside a friend by their code. */
@Composable
private fun CupDetails(card: CupCard, onClose: () -> Unit) {
    val v = card.view
    var code by remember { mutableStateOf("") }
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose) {
        Plaque {
            Text("بطولة الأسبوع 🏆", color = Felt.Brass, style = MaterialTheme.typography.headlineSmall)
            val lines = buildList {
                add("تبدي ${cupStartWords(v.startsAt)}، والتسجيل يتسكّر وقتها")
                add("الفايزين: ${grouped(v.winnerDinars)} دينار لكل لاعب · الثانيين: ${grouped(v.runnerUpDinars)}")
                add("الفرق المسجّلة: ${v.pairs} من ${v.teams}" + if (v.waiting > 0) " · ${v.waiting} ينتظر شريك" else "")
                when {
                    v.partner.isNotEmpty() -> add("إنت مسجّل ويا ${v.partner} 🤝")
                    v.waitingFor.isNotEmpty() -> add("إنت مسجّل وتنتظر صاحبك (${v.waitingFor}) يسجّل")
                    v.mine -> add("إنت مسجّل، ننتظر لاعب ثاني نخليه شريكك")
                }
            }
            lines.forEach { Text(it, color = Felt.Parchment, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center) }
            SocialNow.social.liveUrl()?.let { stream ->
                val openUri = androidx.compose.ui.platform.LocalUriHandler.current
                Text(
                    "🔴 البطولة تنبث مباشر · تفرّج على البث",
                    color = Felt.GoldLit,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { runCatching { openUri.openUri(stream) } }.padding(8.dp).testTag("weekly-cup-live"),
                )
            }
            if (v.mine) {
                GoldButton("انسحب من البطولة", { card.onLeave(); onClose() }, Modifier.testTag("weekly-cup-leave"))
            } else {
                OutlinedTextField(
                    value = code,
                    onValueChange = { typed -> code = typed.uppercase().filter(Char::isLetterOrDigit).take(6) },
                    label = { Text("كود صاحبك (إذا تريد تلعب وياه)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Felt.Brass, unfocusedBorderColor = Felt.Brass.copy(alpha = 0.5f),
                        focusedLabelColor = Felt.Brass, unfocusedLabelColor = Felt.Muted,
                        focusedTextColor = Felt.Parchment, unfocusedTextColor = Felt.Parchment, cursorColor = Felt.Brass,
                        focusedContainerColor = Color(0x99120B05), unfocusedContainerColor = Color(0x99120B05),
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("weekly-cup-code"),
                )
                GoldButton(if (code.length == 6) "سجّل ويا صاحبك" else "سجّل", { card.onSignUp(code.takeIf { it.length == 6 }.orEmpty()); onClose() }, Modifier.testTag("weekly-cup-sign"))
            }
            Text(
                "سكّر",
                color = Felt.Parchment,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClose).padding(10.dp),
            )
        }
    }
}
