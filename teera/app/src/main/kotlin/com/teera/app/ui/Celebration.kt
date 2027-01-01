package com.teera.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.Felt
import com.teera.core.Celebration
import com.teera.core.LEAGUE_TIERS
import kotlinx.coroutines.launch

/*
 * Item 29, around the ceremony (CupCeremony.kt): which cups the game gives and how they read,
 * the queue that holds them for the match's end (never mid-game), the layer that shows them,
 * the shelf on the profile, and the share (a still picture, story-sized, and a moving one).
 */

/** The cups the game gives, with their words. */
object Cups {
    private val LEVEL_METAL = mapOf("EASY" to CupMetal.BRONZE, "NORMAL" to CupMetal.SILVER, "HARD" to CupMetal.GOLD)
    private val LEVEL_BOTS = mapOf("EASY" to "السهلين", "NORMAL" to "العاديين", "HARD" to "الصعبين")

    /** Ten wins against the bots at [level] make its cup; [count] is how many of it now. */
    fun training(level: String, count: Int, at: Long = 0) = CupAward(
        "${CupKinds.TRAINING}-$level", LEVEL_METAL[level] ?: CupMetal.BRONZE,
        "كاس ال${(LEVEL_METAL[level] ?: CupMetal.BRONZE).word}",
        "${count * com.teera.core.Training.PER_CUP} انتصار على البوتات ${LEVEL_BOTS[level].orEmpty()}",
        count = count, at = at,
    )

    /** «بطولة الأسبوع»: [place] 1 or 2, won with [partner], [dinars] each. */
    fun weekly(place: Int, partner: String, dinars: Int, at: Long = 0) = CupAward(
        "${CupKinds.WEEKLY}-$place", if (place == 1) CupMetal.GOLD else CupMetal.SILVER,
        if (place == 1) "بطل الأسبوع" else "ثاني الأسبوع",
        listOfNotNull(
            if (partner.isNotBlank()) "ويا شريكك $partner" else if (place == 1) "فزت بالبطولة" else "طلعت ثاني بالبطولة",
            if (dinars > 0) "$dinars دينار" else null,
        ).joinToString(" · "),
        partner = partner, at = at,
    )

    fun days(count: Int, at: Long = 0) = CupAward(CupKinds.DAYS, CupMetal.GOLD, "كاس الأيام", "سبعة أيام ورا بعض بطيرة", count = count, at = at)
    fun firstWin(at: Long = 0) = CupAward(CupKinds.FIRST_WIN, CupMetal.SILVER, "أول فوز", "أول مباراة تفوز بيها بطيرة", at = at)
    fun firstTeera(at: Long = 0) = CupAward(CupKinds.FIRST_TEERA, CupMetal.GOLD, "أول طيرة", "أول مرة تطيّر بيها", at = at)
    fun streak(run: Int, at: Long = 0) = CupAward(CupKinds.STREAK, CupMetal.GOLD, "$run فوز ورا بعض", "أطول سلسلة فوز إلك لحد هسه", count = run, at = at)
    fun league(tier: Int, at: Long = 0) = CupAward(
        CupKinds.LEAGUE, if (tier >= 2) CupMetal.GOLD else if (tier == 1) CupMetal.SILVER else CupMetal.BRONZE,
        "دوري ${LEAGUE_TIERS.getOrElse(tier) { "" }}", "صعدت بالدوري الأسبوعي", count = tier, at = at,
    )
}

/**
 * The ceremony's state, kept by the view model: the admin page's settings, the cups waiting for
 * the match's end, what is up now, the shelf's history and how often each kind was seen.
 */
object CelebrationNow {
    var config by mutableStateOf(Celebration())
    var playerName by mutableStateOf("")

    /** Cups won and not yet shown: they wait for the match's end. */
    var pending by mutableStateOf<List<CupAward>>(emptyList())
    /** The match's dinars, stars and missions, read when the match's result is closed. */
    var tally: () -> MatchTally? = { null }
    /** The pages up now, and what runs once they are done. */
    var showing by mutableStateOf<List<CeremonyPage>?>(null)
    /** The cup whose «شلون تشاركه؟» choice is up. */
    var sharing by mutableStateOf<CupAward?>(null)
    private var after: (() -> Unit)? = null

    /** Every cup celebrated, newest last (the shelf). */
    var history by mutableStateOf<List<CupAward>>(emptyList())
    /** How many times each kind's full ceremony was seen. */
    var seen by mutableStateOf<Map<String, Int>>(emptyMap())
    /** The training cups and days cups the server counts, for the shelf (own profile). */
    var serverCounts by mutableStateOf<Map<String, Int>>(emptyMap())

    /** Kept by the view model: the history and the seen counts, and the last cup for the widget. */
    var save: () -> Unit = {}
    /** Plays one of the game's sounds by its Cue name (each platform's own engine). */
    var cue: (String) -> Unit = {}
    /** Hands a file (the moving picture) to the platform's share sheet: bytes, words, type, name. */
    var shareFile: (ByteArray, String, String, String) -> Unit = { _, words, _, _ -> ProfileNow.share(words) }

    fun allows(kind: String): Boolean {
        val c = config
        if (!c.on) return false
        return when (CupKinds.family(kind)) {
            CupKinds.TRAINING -> c.training
            CupKinds.WEEKLY -> c.weekly
            CupKinds.DAYS -> c.days
            in CupKinds.RECORDS -> c.records
            else -> true
        }
    }

    /** A cup won: kept for the match's end, or shown at once when [now] (not at a table). */
    fun award(cup: CupAward, now: Boolean = false) {
        if (!allows(cup.kind)) return
        pending = pending + cup
        if (now && showing == null) matchClosed {}
    }

    /**
     * The match's result was closed: the tally and the cups waiting, then [action]. With nothing
     * to show (or all switched off), [action] runs at once.
     */
    fun matchClosed(action: () -> Unit) {
        val cups = pending.filter { allows(it.kind) }
        val tallied = if (config.on && config.summary) tally()?.takeUnless { it.empty } else null
        pending = emptyList()
        tally = { null }
        if (!config.on || (cups.isEmpty() && tallied == null)) { action(); return }
        val pages = buildList {
            if (tallied != null) add(CeremonyPage.Summary(tallied))
            cups.forEach { add(CeremonyPage.Cup(it, short = (seen[CupKinds.family(it.kind)] ?: 0) >= config.fullTimes)) }
        }
        if (cups.isNotEmpty()) {
            history = (history + cups).takeLast(200)
            seen = seen + cups.map { CupKinds.family(it.kind) }.distinct().associateWith { (seen[it] ?: 0) + 1 }
            save()
        }
        after = action
        showing = pages
    }

    /** A cup on the shelf tapped: its ceremony again, nothing counted. */
    fun replay(cup: CupAward) {
        if (showing != null) return
        after = null
        showing = listOf(CeremonyPage.Cup(cup))
    }

    fun done() {
        showing = null
        sharing = null
        val then = after
        after = null
        then?.invoke()
    }

    fun look(): CeremonyLook = when (config.look) { "felt" -> CeremonyLook.FELT; "spin" -> CeremonyLook.SPIN; else -> CeremonyLook.CAFE }

    // -- kept as plain lines (the app module has no serializer of its own) ----------------

    private const val FIELD = '\u001F'
    private const val ROW = '\u001E'

    fun encodeHistory(): String = history.joinToString(ROW.toString()) {
        listOf(it.kind, it.metal.name, it.title, it.line, it.count.toString(), it.partner, it.at.toString()).joinToString(FIELD.toString())
    }

    fun decodeHistory(text: String?): List<CupAward> = text.orEmpty().split(ROW).mapNotNull { row ->
        val f = row.split(FIELD)
        if (f.size < 7) return@mapNotNull null
        val metal = runCatching { CupMetal.valueOf(f[1]) }.getOrNull() ?: return@mapNotNull null
        CupAward(f[0], metal, f[2], f[3], f[4].toIntOrNull() ?: 1, f[5], f[6].toLongOrNull() ?: 0)
    }

    fun encodeSeen(): String = seen.entries.joinToString(",") { "${it.key}:${it.value}" }
    fun decodeSeen(text: String?): Map<String, Int> = text.orEmpty().split(',').mapNotNull {
        val (k, v) = it.split(':').takeIf { p -> p.size == 2 } ?: return@mapNotNull null
        v.toIntOrNull()?.let { n -> k to n }
    }.toMap()

    /** The newest cup, for the widget (item 28): "kind|metal|title|epoch", or "". */
    fun lastForWidget(): String = history.lastOrNull()?.let { "${it.kind}|${it.metal.name}|${it.title}|${it.at}" }.orEmpty()
}

/** The ceremony over every screen while it is up (each platform's TeeraApp puts it on top). */
@Composable
fun CelebrationLayer(modifier: Modifier = Modifier) {
    val pages = CelebrationNow.showing ?: return
    val config = CelebrationNow.config
    val haptics = LocalHapticFeedback.current
    val measurer = rememberTextMeasurer()
    Box(modifier.fillMaxSize().testTag("celebration-layer")) {
        CupCeremony(
            pages = pages,
            look = CelebrationNow.look(),
            playerName = CelebrationNow.playerName,
            onShare = { award -> if (config.shareMotion) CelebrationNow.sharing = award else shareStill(award, measurer) },
            onDone = { CelebrationNow.done() },
            spinTap = config.spinTap,
            share = config.share,
            onLand = { page ->
                if (config.sound) CelebrationNow.cue(if (page is CeremonyPage.Summary) "STK_COINS" else "STK_CROWN")
                if (config.buzz && page is CeremonyPage.Cup) runCatching { haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
            },
        )
        CelebrationNow.sharing?.let { award -> ShareChoice(award, measurer, onClose = { CelebrationNow.sharing = null }) }
    }
}

/** «صورة» or «صورة متحركة»: the two ways a cup goes to the group. */
@Composable
private fun ShareChoice(award: CupAward, measurer: TextMeasurer, onClose: () -> Unit) {
    var busy by remember(award) { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))
            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { if (!busy) onClose() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(16.dp).goldCard(RoundedCornerShape(22.dp)).padding(18.dp).testTag("cup-share-choice"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("شلون تشاركه؟", color = Felt.Brass, style = MaterialTheme.typography.titleLarge)
            GoldSlab(Modifier.fillMaxWidth().height(52.dp).testTag("cup-share-still"), enabled = !busy, onClick = { shareStill(award, measurer); onClose() }) {
                Text("صورة", color = Home3.GoldInk, style = MaterialTheme.typography.titleMedium)
            }
            BrassButton(
                if (busy) "دا نحضّرها…" else "صورة متحركة",
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().testTag("cup-share-motion"),
                onClick = {
                    busy = true
                    scope.launch {
                        // Made away from the screen's thread: thirty-odd frames take a moment.
                        val gif = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                            cupMotionGif(award, CelebrationNow.playerName, measurer)
                        }
                        if (gif != null) CelebrationNow.shareFile(gif, shareWords(award), "image/gif", "teera-cup.gif")
                        else shareStill(award, measurer)
                        busy = false
                        onClose()
                    }
                },
            )
            Text("تشتغل بالواتساب مثل فيديو قصير", color = Felt.Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
        }
    }
}

/** The words that go with a cup's picture. */
fun shareWords(award: CupAward): String =
    "🏆 ${award.title} بطيرة!\n${award.line}\nتعال العب ويانا: ${ProfileNow.link}" + SocialNow.channelLine()

private fun shareStill(award: CupAward, measurer: TextMeasurer) {
    val name = CelebrationNow.playerName
    val picture = if (CelebrationNow.config.story) cupStoryPicture(award, name, measurer) else cupPicture(award, name, measurer)
    if (picture != null) ProfileNow.sharePicture(picture, shareWords(award)) else ProfileNow.share(shareWords(award))
}

/**
 * «رف الكؤوس» (extra 5) on one's own profile: every cup celebrated, newest first, then the ones
 * the server counts from before; a tap plays its ceremony again.
 */
@Composable
fun CupShelf(modifier: Modifier = Modifier) {
    val config = CelebrationNow.config
    if (!config.on || !config.shelf) return
    val history = CelebrationNow.history.asReversed()
    val counted = CelebrationNow.serverCounts
    // Cups from before the ceremony existed: the server's counts, beyond what the history holds.
    val older = buildList {
        for (level in listOf("HARD", "NORMAL", "EASY")) {
            val n = counted["${CupKinds.TRAINING}-$level"] ?: 0
            if (n > 0 && history.none { it.kind == "${CupKinds.TRAINING}-$level" }) add(Cups.training(level, n))
        }
        val days = counted[CupKinds.DAYS] ?: 0
        if (days > 0 && history.none { it.kind == CupKinds.DAYS }) add(Cups.days(days))
    }
    val cups = history + older
    Column(modifier.fillMaxWidth().testTag("cup-shelf"), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("رف الكؤوس", color = Felt.Brass, style = MaterialTheme.typography.titleMedium)
        if (cups.isEmpty()) {
            Text("بعدك ما ربحت كاس. كل عشر انتصارات على البوتات كاس، وكل سبعة أيام ورا بعض كاس", color = Felt.Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
            return@Column
        }
        Text("دوس على أي كاس يرجع احتفاله", color = Felt.Muted, fontSize = 11.sp)
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 4.dp), modifier = Modifier.fillMaxWidth()) {
            items(cups) { cup -> ShelfCup(cup) }
        }
    }
}

@Composable
private fun ShelfCup(cup: CupAward) {
    Column(
        Modifier.width(86.dp).clip(RoundedCornerShape(14.dp)).background(Color(0x55120B05))
            .border(1.dp, Felt.Brass.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .clickable { CelebrationNow.replay(cup) }.padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag("shelf-${cup.kind}"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(44.dp)) { drawCup(cup.metal, Offset(size.width / 2f, size.height / 2f), size.minDimension) }
        Text(cup.title, color = Felt.Parchment, fontSize = 11.sp, maxLines = 1, textAlign = TextAlign.Center)
        val under = when {
            cup.at > 0 -> shortDate(cup.at)
            cup.count > 1 -> "×${cup.count}"
            else -> ""
        }
        if (under.isNotEmpty()) Text(under, color = Felt.Muted, fontSize = 10.sp, maxLines = 1)
    }
}

/** "26/12" in Baghdad's day. */
private fun shortDate(epoch: Long): String {
    val days = (epoch + 3 * 3_600_000L) / 86_400_000L
    // Civil date from days since 1970 (Howard Hinnant's algorithm), with no platform clock.
    val z = days + 719_468
    val era = (if (z >= 0) z else z - 146_096) / 146_097
    val doe = z - era * 146_097
    val yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = doy - (153 * mp + 2) / 5 + 1
    val m = if (mp < 10) mp + 3 else mp - 9
    return "$d/$m"
}
