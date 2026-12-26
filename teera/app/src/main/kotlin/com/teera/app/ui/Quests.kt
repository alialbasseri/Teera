package com.teera.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.core.LEAGUE_TIERS
import com.teera.core.MissionView
import com.teera.core.ProgressView
import com.teera.core.StepView
import com.teera.app.ui.theme.Felt
import kotlinx.coroutines.delay

/*
 * المهام والدوري والمتجر (points 3, 11, 12): the day's three missions, the week's chest, a
 * rewarded ad for dinars, freezes for the run of days, the road of stars and the season's
 * pass; the weekly league in its group; and the store's things bought with dinars. Nothing
 * scrolls up and down: what does not fit goes on the next page sideways.
 */

/** What these pages need from the game, the same on every platform (GameViewModel.quests). */
data class Quests(
    val view: ProgressView? = null,
    /** The game's own ad is playing to earn dinars. */
    val earning: Boolean = false,
    val onClaim: (String) -> Unit = {},
    val onChest: () -> Unit = {},
    val onFreeze: () -> Unit = {},
    val onStep: (at: Int, pass: Boolean) -> Unit = { _, _ -> },
    val onEarn: () -> Unit = {},
    val onEarnDone: (Boolean) -> Unit = {},
    /** A page opened: ask the server where things stand. */
    val onOpen: () -> Unit = {},
    /** «بطولة الأسبوع» for the home card; null when there is none or it is switched off. */
    val cup: CupCard? = null,
    /** The run of days for the badge by the cup and the missions page; null before the server says it. */
    val day: DayCard? = null,
) {
    /** Missions finished and not yet taken, for the badge on the tab. */
    val ready: Int get() = view?.takeIf { HouseAdsNow.features.missions }?.let { v ->
        v.missions.count { it.done && !it.claimed } + (if (!v.chestClaimed && v.weekDone >= v.chestNeeds) 1 else 0)
    } ?: 0
}

/**
 * The run of days (item 8): days in a row, the longest, the week's cups won, and the day's
 * dinars by the day of the run as the admin page sets them; [onOpen] opens the day's page.
 */
data class DayCard(
    val streak: Int,
    val best: Int,
    val cups: Int,
    val gifts: List<Int>,
    val onOpen: () -> Unit,
) {
    /** The dinars of the run's [day]: day 1 the first, the last for every day after (as the server's dailyDinars). */
    fun giftOf(day: Int): Int = if (gifts.isEmpty() || day <= 0) 0 else gifts[(day - 1).coerceAtMost(gifts.size - 1)]
}

/** A cup for every this many days running. */
private const val DAYS_TO_CUP = 7

private val green = Color(0xFF5FD07A)
private val pageBack = Brush.verticalGradient(listOf(Color(0xFF2A1A0C), Color(0xFF120A04)))

/** The page under a tab: its head, its paged body, room left for the floating menu. */
@Composable
private fun TabPage(title: String, tag: String, onBack: () -> Unit, body: @Composable (Modifier) -> Unit) {
    Box(Modifier.fillMaxSize().background(pageBack).clickable(enabled = false) {}.testTag(tag)) {
        Column(Modifier.fillMaxSize()) {
            PageHead(title, onBack)
            body(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 18.dp).padding(bottom = NAV_HEIGHT + 4.dp))
        }
    }
}

/** How long the pages wait on the server before saying so: long enough for a sleeping server to wake. */
private const val WAIT_MS = 40_000L

/**
 * The server has not answered yet. It used to say «نجيب مهامك» for ever (the iPhone and the
 * Fold in December 2026, talking to a server too old to know the missions); after a while it
 * now says so plainly and offers to ask again.
 */
@Composable
private fun Waiting(modifier: Modifier, onRetry: () -> Unit, what: String = "مهامك") {
    var tries by remember { mutableIntStateOf(0) }
    var late by remember { mutableStateOf(false) }
    LaunchedEffect(tries) {
        late = false
        delay(WAIT_MS)
        late = true
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        if (!late) {
            Text("نجيب $what من السيرفر…", color = Felt.Muted, fontSize = 15.sp)
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    "السيرفر ما رد بعد.\nتأكد من الإنترنت وحاول مرة ثانية.",
                    color = Home3.Cream, fontSize = 15.sp, textAlign = TextAlign.Center,
                )
                GoldSlab(
                    Modifier.width(150.dp).height(42.dp).testTag("askAgain"), corner = 12.dp,
                    onClick = { tries++; onRetry() },
                ) {
                    Text("حاول مرة ثانية", color = Home3.GoldInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** «يومي» (was المهام): the run of days, the day's missions, the chest, the ad for dinars, freezes, the road and the pass. */
@Composable
internal fun QuestsPage(quests: Quests, dinars: Int?, onBack: () -> Unit, onLeague: (() -> Unit)? = null) {
    LaunchedEffect(Unit) { quests.onOpen() }
    TabPage("يومي", "questsPage", onBack) { m ->
        val v = quests.view ?: return@TabPage Waiting(m, quests.onOpen)
        PagedColumn(
            m,
            gap = 10.dp,
            blocks = buildList<@Composable () -> Unit> {
                // Each part shows only while the admin page has it on (Features).
                val on = HouseAdsNow.features
                // The run of days first, in one place with the rest (item 8).
                // A heading goes with the card under it, so a page never ends on a heading alone.
                quests.day?.let { day ->
                    add { Headed("يومك 🔥", "ادخل كل يوم وهديتك تكبر") { DayLoginCard(day) } }
                }
                if (on.missions) {
                    v.missions.forEachIndexed { i, mission ->
                        if (i == 0) add { Headed("مهام اليوم", "تتجدد كل يوم بنص الليل") { MissionCard(mission, quests.onClaim) } }
                        else add { MissionCard(mission, quests.onClaim) }
                    }
                    if (v.missions.isEmpty()) add { Heading("مهام اليوم", "تتجدد كل يوم بنص الليل") }
                    add { ChestCard(v, quests.onChest) }
                }
                add { EarnCard(v, quests.onEarn, dinars ?: 0) }
                add { FreezeCard(v, quests.onFreeze) }
                // The league has its own tab; here a line of where you stand, to open it.
                if (on.league && onLeague != null) add { LeagueLine(v, onLeague) }
                if (on.road) {
                    add { Heading("طريق النجوم ⭐ ${v.stars}", "النجوم من الفوز ويا ناس وعلى البوتات") }
                    add { StepsRow(v.road, v.stars, "⭐", "road") { quests.onStep(it, false) } }
                }
                if (on.pass) {
                    add {
                        val days = ((v.seasonEnds - com.teera.app.nowMillis()) / 86_400_000L).coerceAtLeast(0)
                        Heading("باس ${v.season} · ${v.seasonXp} نقطة", if (days > 0) "مجاني للكل · يخلص بعد $days يوم" else "خلص الموسم")
                    }
                    add { StepsRow(v.pass, v.seasonXp, "✦", "pass") { quests.onStep(it, true) } }
                }
            },
        )
    }
}

/** A heading and the first card under it, kept together on one page. */
@Composable
private fun Headed(title: String, sub: String, card: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Heading(title, sub)
        card()
    }
}

@Composable
private fun Heading(title: String, sub: String) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        CoinText(title, color = Felt.Parchment, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        CoinText(sub, color = Felt.Muted, fontSize = 12.sp)
    }
}

/** A bar of how far along: gold, green once full. */
@Composable
private fun Bar(count: Int, target: Int, modifier: Modifier = Modifier) {
    val part = if (target <= 0) 1f else (count.toFloat() / target).coerceIn(0f, 1f)
    Box(modifier.height(9.dp).clip(RoundedCornerShape(5.dp)).background(Color(0x55000000))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(part).clip(RoundedCornerShape(5.dp)).background(if (part >= 1f) green else Home3.GoldMid))
    }
}

@Composable
private fun MissionCard(m: MissionView, onClaim: (String) -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).goldCard(shape).padding(horizontal = 14.dp, vertical = 10.dp).testTag("mission-${m.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Whole words on a narrow phone or with big text: two lines rather than «…».
            Text(m.text, color = Felt.Parchment, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bar(m.count, m.target, Modifier.weight(1f))
                Text("${m.count}/${m.target}", color = Home3.Cream, fontSize = 12.sp)
            }
        }
        when {
            m.claimed -> Text("✓", color = green, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(84.dp), textAlign = TextAlign.Center)
            m.done -> GoldSlab(Modifier.width(84.dp).height(40.dp).testTag("claim-${m.id}"), corner = 12.dp, onClick = { onClaim(m.id) }) {
                CoinText("خذ ${m.reward} 🪙", color = Home3.GoldInk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            else -> CoinText("${m.reward} 🪙", color = Home3.Cream, fontSize = 14.sp, modifier = Modifier.width(84.dp), textAlign = TextAlign.Center)
        }
    }
}

/** A card with a mark on the side, words, and an action (or its state) at the end. */
@Composable
private fun ActionCard(mark: String, title: String, sub: String, tag: String, action: @Composable () -> Unit, extra: @Composable () -> Unit = {}, subLines: Int = 1, titleLines: Int = 1) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 78.dp).goldCard(shape).padding(horizontal = 14.dp, vertical = 10.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(mark, fontSize = 28.sp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            CoinText(title, color = Felt.Parchment, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = titleLines, overflow = TextOverflow.Ellipsis)
            // A line that may wrap (the ad card's) keeps its lines close, as one sentence.
            CoinText(
                sub, color = Felt.Muted, fontSize = 12.sp, maxLines = subLines, overflow = TextOverflow.Ellipsis,
                style = if (subLines > 1) androidx.compose.material3.LocalTextStyle.current.copy(lineHeight = 17.sp) else androidx.compose.material3.LocalTextStyle.current,
            )
            extra()
        }
        action()
    }
}

@Composable
private fun ActionButton(text: String, tag: String, onClick: () -> Unit) {
    GoldSlab(Modifier.width(88.dp).height(42.dp).testTag(tag), corner = 12.dp, onClick = onClick) {
        CoinText(text, color = Home3.GoldInk, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun ActionState(text: String, color: Color = Home3.Cream) {
    CoinText(text, color = color, fontSize = 13.sp, modifier = Modifier.width(88.dp), textAlign = TextAlign.Center)
}

@Composable
private fun ChestCard(v: ProgressView, onChest: () -> Unit) {
    val ready = v.weekDone >= v.chestNeeds
    ActionCard(
        "🎁", "صندوق الأسبوع", "${v.chestNeeds} مهمة بالأسبوع = ${v.chestDinars} 🪙", "chest",
        action = {
            when {
                v.chestClaimed -> ActionState("✓ انفتح", green)
                ready -> ActionButton("افتحه", "chest-open", onChest)
                else -> ActionState("${v.weekDone}/${v.chestNeeds}")
            }
        },
        extra = { if (!v.chestClaimed) Bar(v.weekDone, v.chestNeeds, Modifier.fillMaxWidth()) },
        subLines = 2,
        titleLines = 2,
    )
}

@Composable
internal fun EarnCard(v: ProgressView?, onEarn: () -> Unit, dinars: Int? = null) {
    val left = v?.adsLeft ?: 1
    ActionCard(
        "📺", earnTitle(v), earnLine(v), "earn",
        action = { if (left > 0) ActionButton("اتفرج", "earn-ad", onEarn) else ActionState("باچر") },
        // The wallet on its own line where the page shows it nowhere else (the missions page).
        extra = { if (dinars != null) CoinText("عندك $dinars $COIN", color = Felt.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        // Whole words on every screen: the lines wrap rather than end in «…».
        subLines = 4,
        titleLines = 2,
    )
}

/** The ad card's title: what one ad pays now (Ali, 20 Dec: «إعلان = 100» was unclear). */
internal fun earnTitle(v: ProgressView?): String =
    if (v != null && v.adsLeft == 0) "إعلانات اليوم خلصت" else "${v?.adDinars ?: 100}\u00A0$COIN\u00A0للإعلان"

/** The ad card's line: how many ads are left at this reward today, and what comes after. */
internal fun earnLine(v: ProgressView?): String {
    if (v == null) return "اتفرج إعلان للآخر وتاخذ الدنانير"
    if (v.adsLeft == 0) return "ترجع بنص الليل"
    // Older servers send only the total left, all at one reward.
    val here = v.adsAtThisPay.takeIf { it > 0 } ?: v.adsLeft
    val now = "باقيلك ${adsCount(here)} اليوم"
    // No break between the number, its coin and «للإعلان»: they go to a new line together.
    return if (v.adThenDinars in 1 until v.adDinars) "$now، بعدها ${v.adThenDinars}\u00A0$COIN\u00A0للإعلان" else now
}

/** "إعلان واحد", "إعلانين", "3 إعلانات", "11 إعلان": the count as it is said. */
internal fun adsCount(n: Int): String = when {
    n == 1 -> "إعلان واحد"
    n == 2 -> "إعلانين"
    n in 3..10 -> "$n إعلانات"
    else -> "$n إعلان"
}

@Composable
private fun FreezeCard(v: ProgressView, onFreeze: () -> Unit) {
    ActionCard(
        "❄️", "تجميد ${v.freezes}/${v.freezeMax}", "يحفظ سلسلتك إذا فاتك يوم", "freeze",
        action = { if (v.freezes < v.freezeMax) ActionButton("${v.freezePrice} 🪙", "freeze-buy", onFreeze) else ActionState("مليان") },
        // Whole words on a narrow phone: the line wraps rather than ends in «…».
        subLines = 2,
    )
}

/**
 * The day's login (item 8): the run's badge and days, today's dinars (taken by coming in) and
 * tomorrow's, and the seven days to the week's cup with each day's dinars. A tap opens the
 * day's page (titles on the way, the longest runs).
 */
@Composable
private fun DayLoginCard(day: DayCard) {
    val shape = RoundedCornerShape(16.dp)
    val streak = day.streak.coerceAtLeast(0)
    // Where today is in its week of seven (1..7), and the run's day of each circle.
    val inWeek = if (streak <= 0) 0 else (streak - 1) % DAYS_TO_CUP + 1
    val weekStart = streak - inWeek + 1
    Column(
        Modifier.fillMaxWidth().goldCard(shape).clickable(onClick = day.onOpen).padding(horizontal = 14.dp, vertical = 10.dp).testTag("day-card"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StreakBadge(com.teera.core.Streaks.level(streak), 46.dp, label = "$streak")
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (streak <= 1) "أول يوم بالسلسلة" else "$streak يوم ورا بعض",
                    color = Felt.Parchment, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                CoinText(
                    "اليوم ${day.giftOf(streak)}\u00A0$COIN · باچر ${day.giftOf(streak + 1)}\u00A0$COIN",
                    color = Home3.Cream, fontSize = 12.sp, maxLines = 2,
                )
            }
            Text("🏆 ${day.cups}", color = Home3.GoldMid, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        // The seven days to the cup: taken ones gold, today ringed, each with its dinars. On a
        // wide screen they keep a phone's spacing, in the middle, rather than spread far apart.
        Row(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 460.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            repeat(DAYS_TO_CUP) { i ->
                val n = weekStart + i
                val taken = i < inWeek
                val today = i == inWeek - 1
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.testTag("day-$i")) {
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (taken) Home3.gold else Brush.verticalGradient(listOf(Color(0x99120B05), Color(0x99120B05))))
                            .border(if (today) 2.dp else 1.dp, if (today) Home3.GoldTop else Felt.Brass.copy(alpha = 0.6f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(if (i == DAYS_TO_CUP - 1) "🏆" else "${i + 1}", color = if (taken) Home3.GoldInk else Felt.Parchment, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("${day.giftOf(n.coerceAtLeast(i + 1))}", color = if (taken) Home3.GoldMid else Felt.Muted, fontSize = 11.sp, maxLines = 1)
                }
            }
        }
    }
}

/** Where you stand in the week's league, one line; a tap opens the league's tab. */
@Composable
private fun LeagueLine(v: ProgressView, onLeague: () -> Unit) {
    val league = v.league
    ActionCard(
        "🏅", "دوري ${LEAGUE_TIERS.getOrElse(league.tier) { "" }}",
        if (league.rank > 0) "مركزك ${league.rank} · ${league.xp} نقطة" else "العب جيم ويا ناس وتدخل مجموعة", "league-line",
        action = { ActionButton("افتح", "league-open", onLeague) },
        subLines = 2,
    )
}

/** A road of steps sideways (Clash-like): each reached step to take, the next to aim for. */
@Composable
private fun StepsRow(steps: List<StepView>, have: Int, mark: String, tag: String, onTake: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag(tag),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        steps.forEach { step ->
            val reached = have >= step.at
            val shape = RoundedCornerShape(14.dp)
            Column(
                Modifier.width(104.dp).height(112.dp).goldCard(shape)
                    .then(if (reached && !step.claimed) Modifier.border(2.dp, Home3.GoldMid, shape) else Modifier)
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("$mark ${step.at}", color = if (reached) Home3.GoldMid else Felt.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(step.text, color = Felt.Parchment, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                when {
                    step.claimed -> Text("✓", color = green, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    reached -> GoldSlab(Modifier.fillMaxWidth().height(30.dp).testTag("$tag-${step.at}"), corner = 9.dp, onClick = { onTake(step.at) }) {
                        Text("خذ", color = Home3.GoldInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    else -> Text("🔒 باقي ${step.at - have}", color = Felt.Muted, fontSize = 11.sp)
                }
            }
        }
    }
}

/** الدوري: this week's group, best first; the top go up, the bottom down, Saturday at midnight. */
@Composable
internal fun LeaguePage(quests: Quests, myId: String, onRanking: () -> Unit, onBack: () -> Unit) {
    LaunchedEffect(Unit) { quests.onOpen() }
    TabPage("الدوري", "leaguePage", onBack) { m ->
        val v = quests.view ?: return@TabPage Waiting(m, quests.onOpen, "الدوري")
        val league = v.league
        Column(m, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val left = (league.endsAt - com.teera.app.nowMillis()).coerceAtLeast(0)
            val days = left / 86_400_000L
            val hours = (left / 3_600_000L) % 24
            val shape = RoundedCornerShape(18.dp)
            Row(
                Modifier.fillMaxWidth().height(76.dp).goldCard(shape).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TierMedal(league.tier, 50.dp)
                Column(Modifier.weight(1f)) {
                    Text("دوري ${LEAGUE_TIERS.getOrElse(league.tier) { "" }}", color = Felt.Parchment, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (league.rank > 0) "مركزك ${league.rank} · ${league.xp} نقطة" else "العب جيم ويا ناس وتدخل مجموعة",
                        color = Home3.Cream, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text("يخلص بعد $days يوم و$hours ساعة", color = Felt.Muted, fontSize = 11.sp, maxLines = 1)
                }
                GoldSlab(Modifier.width(76.dp).height(40.dp).testTag("ranking"), corner = 12.dp, onClick = onRanking) {
                    Text("الترتيب", color = Home3.GoldInk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (league.rows.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        "كل أسبوع تلعب بمجموعة ${league.rows.size.coerceAtLeast(30)} لاعب.\nأول ${league.up} يصعدون، وآخر ${league.down} ينزلون.\nالنقاط من كل جيم ومهمة ومباراة تربحها.",
                        color = Home3.Cream, fontSize = 14.sp, textAlign = TextAlign.Center,
                    )
                }
            } else {
                val size = league.rows.size
                PagedList(league.rows.withIndex().toList(), 46.dp, Modifier.fillMaxWidth().weight(1f), gap = 6.dp) { (i, row) ->
                    val rank = i + 1
                    val zone = when {
                        rank <= league.up && league.tier < LEAGUE_TIERS.size - 1 -> green
                        size > league.up + league.down && rank > size - league.down && league.tier > 0 -> Color(0xFFE07A5F)
                        else -> Color.Transparent
                    }
                    val me = row.playerId == myId
                    Row(
                        Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (me) Color(0x55EBC56E) else Color(0x33000000))
                            .border(1.dp, if (zone == Color.Transparent) Color(0x22FFFFFF) else zone.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("$rank", color = if (zone == Color.Transparent) Home3.Cream else zone, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(26.dp))
                        Text(row.name.ifBlank { "لاعب" }, color = Felt.Parchment, fontSize = 15.sp, fontWeight = if (me) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${row.xp}", color = Home3.GoldMid, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** A round medal in the tier's metal. */
@Composable
internal fun TierMedal(tier: Int, size: Dp) {
    val metal = when (tier) {
        0 -> listOf(Color(0xFFE3A56B), Color(0xFF8A4F24))
        1 -> listOf(Color(0xFFF1F1F1), Color(0xFF8E9399))
        2 -> listOf(Color(0xFFFFE9A6), Color(0xFFB8862E))
        3 -> listOf(Color(0xFFFF8FA3), Color(0xFF9B1B36))
        else -> listOf(Color(0xFFD7F6FF), Color(0xFF3AA0C8))
    }
    Box(
        Modifier.size(size).clip(CircleShape).background(Brush.radialGradient(metal)).border(2.dp, Color(0x88000000), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Text("${tier + 1}", color = Color(0xFF2E1C0C), fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.Bold) }
}

/**
 * المتجر: what dinars buy (the looks, freezes) and how to earn them, always open; the dinar
 * packs and «بلا إعلانات» for real money only once the developer switches the store on.
 */
@Composable
internal fun StorePage(money: Money, quests: Quests, onLooks: () -> Unit, onBack: () -> Unit) {
    LaunchedEffect(Unit) { quests.onOpen() }
    TabPage("المتجر", "shopPage", onBack) { m ->
        val v = quests.view
        PagedColumn(
            m,
            gap = 10.dp,
            blocks = buildList<@Composable () -> Unit> {
                add { Heading("دنانيرك: ${money.dinars ?: 0} 🪙", "تجمعها من الدخول اليومي والمهام والإعلانات والفوز") }
                add { EarnCard(v, quests.onEarn) }
                add {
                    val winter = "WINTER"
                    val owned = com.teera.app.ui.theme.Skin.entries.firstOrNull { it.name == winter }?.let { it in com.teera.app.ui.theme.Looks.opened } == true
                    ActionCard(
                        "⛄", "ثيم الشتاء", if (owned) "عندك، اختاره من «غيّر الثيم»" else "ثلج وأضوية وموسيقى", "shop-winter",
                        action = { if (owned) ActionState("✓ عندك", green) else ActionButton("${money.config.priceOf(winter)} 🪙", "shop-winter-buy", onLooks) },
                    )
                }
                if (v != null) add { FreezeCard(v, quests.onFreeze) }
                if (money.config.purchasesOn) {
                    add { Heading("بفلوس حقيقية", "من خلال Google Play أو App Store") }
                    add { ShopRow("1,000 دينار", "تفتح بيها الثيمات والإطارات", money.prices[com.teera.core.Products.DINARS_SMALL], "buy-small") { money.onBuy(com.teera.core.Products.DINARS_SMALL) } }
                    add { ShopRow("5,000 دينار", "الأوفر", money.prices[com.teera.core.Products.DINARS_BIG], "buy-big") { money.onBuy(com.teera.core.Products.DINARS_BIG) } }
                    add {
                        if (money.noAds) Text("✓ اشتريت «بلا إعلانات»", color = green, fontSize = 15.sp)
                        else ShopRow("بلا إعلانات", "ماكو إعلانات بين الگيمات، للأبد", money.prices[com.teera.core.Products.NO_ADS], "buy-noads") { money.onBuy(com.teera.core.Products.NO_ADS) }
                    }
                }
            },
        )
    }
}
