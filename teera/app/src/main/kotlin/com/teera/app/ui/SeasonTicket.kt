package com.teera.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.teera.core.ProgressView
import com.teera.core.SeasonGoal
import com.teera.core.StepView

/*
 * Review item 6 (Ali, 20 Dec): the road of stars and the season's ticket («تذكرة الموسم», no
 * longer «باس») made plain. On the road the stars are not a price: they gather and stay, and
 * each number reached opens its prize. Ali read «⭐ 50 · إطار نحاسي · 🔒 باقي 50» as "costs 50
 * stars", so every stop now says what it asks, what it gives and how far along it is, and a
 * card above the road says where stars come from. The cards grow with the phone's text size
 * instead of cutting their words (item 8 found them cut at big text).
 */

private val done = Color(0xFF5FD07A)

/** How far a step is along; servers from before the ticket's goals sent no [StepView.have]. */
internal fun StepView.progress(fallback: Int): Int = if (have == 0 && goal.isEmpty()) fallback else have

/**
 * Prizes reached and not yet taken, on the stars road and the ticket (item 6, Ali's pick of the
 * extra ideas, 26 Dec): the 🎁 on the season's banner and on the missions tab.
 */
fun prizesReady(v: ProgressView, ticket: Boolean = true, road: Boolean = true): Int =
    (if (road) v.road.count { !it.claimed && it.progress(v.stars) >= it.at } else 0) +
        (if (ticket && v.seasonEnds > com.teera.app.nowMillis()) v.pass.count { !it.claimed && it.progress(v.seasonXp) >= it.at } else 0)

/** «وصلت 3 من 16»: the ticket's stops reached so far. */
internal fun ticketReached(v: ProgressView): Int = v.pass.count { it.claimed || it.progress(v.seasonXp) >= it.at }

/** The ticket's heading: its name and the season's days left. */
internal fun ticketTitle(v: ProgressView): String = "تذكرة ${v.season.ifBlank { "الموسم" }}"

internal fun ticketSub(v: ProgressView, now: Long = com.teera.app.nowMillis()): String {
    val days = ((v.seasonEnds - now) / 86_400_000L).coerceAtLeast(0)
    val reached = "وصلت ${ticketReached(v)} من ${v.pass.size}"
    return if (days > 0) "مجانية للكل · $reached · تخلص بعد $days يوم" else "خلص الموسم · $reached"
}

/** Where stars come from, in the game's own numbers (the admin page's). */
internal fun starsWays(v: ProgressView): String {
    val win = v.starsWin.takeIf { it > 0 } ?: 10
    val loss = v.starsLoss.takeIf { it > 0 } ?: 2
    val bots = v.starsBot.takeIf { it.size == 3 } ?: listOf(1, 2, 3)
    // Words, not "+10": a plus sign beside a number turns round in right-to-left text.
    val botWords = if (bots.distinct().size == 1) "${bots[0]}" else "من ${bots.min()} لـ ${bots.max()}"
    return "الفوز ويا ناس يجيب $win، الخسارة ويا ناس $loss، والفوز على البوتات $botWords حسب صعوبتها."
}

/** Above the road: how many stars, that they stay, and how they come. */
@Composable
internal fun StarsHowCard(v: ProgressView) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 78.dp).goldCard(shape).padding(horizontal = 14.dp, vertical = 10.dp).testTag("starsHow"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("⭐", fontSize = 26.sp)
            Text("${v.stars}", color = Home3.GoldMid, fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 22.sp)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("نجومك تتجمع وما تنصرف", color = Felt.Parchment, fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp)
            Text("كل رقم توصله تاخذ جائزته ببلاش.", color = Felt.Muted, fontSize = 12.sp, lineHeight = 17.sp)
            Text(starsWays(v), color = Home3.Cream, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

/** The road's stops sideways: the stars each asks, its prize, and how far along. */
@Composable
internal fun StarsRoadRow(v: ProgressView, onTake: (Int) -> Unit) {
    StepCards(v.road, "road") { step ->
        StepCard(
            ask = "${step.at} ⭐",
            prize = step.text,
            have = step.progress(v.stars),
            step = step,
            tag = "road-${step.at}",
            onTake = { onTake(step.at) },
        )
    }
}

/** The season's ticket on the missions page: each stop's goal, prize and progress. */
@Composable
internal fun TicketRow(v: ProgressView, onTake: (StepView) -> Unit) {
    StepCards(v.pass, "pass") { step ->
        StepCard(
            ask = step.words.ifBlank { SeasonGoal.words(step.goal, step.at, v.nightName.ifBlank { "ليلة راس السنة" }) },
            prize = step.text,
            have = step.progress(v.seasonXp),
            step = step,
            tag = "pass-${step.key}",
            onTake = { onTake(step) },
        )
    }
}

@Composable
private fun StepCards(steps: List<StepView>, tag: String, card: @Composable (StepView) -> Unit) {
    // Opens on the first stop still to take, so the next prize is in sight.
    val scroll = rememberScrollState()
    Row(
        Modifier.fillMaxWidth().horizontalScroll(scroll).testTag(tag),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        steps.forEach { card(it) }
    }
}

/** One stop: what it asks on top, its prize, then a bar, «خذ» or ✓. Taller with big text. */
@Composable
private fun StepCard(ask: String, prize: String, have: Int, step: StepView, tag: String, onTake: () -> Unit) {
    val reached = have >= step.at
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.width(118.dp).heightIn(min = 128.dp).goldCard(shape)
            .then(if (reached && !step.claimed) Modifier.border(2.dp, Home3.GoldMid, shape) else Modifier)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            ask, color = if (reached) Home3.GoldMid else Home3.Cream, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center, lineHeight = 16.sp,
        )
        CoinText(prize, color = Felt.Parchment, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
        when {
            step.claimed -> Text("✓ أخذتها", color = done, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            reached -> GoldSlab(Modifier.fillMaxWidth().height(32.dp).testTag(tag), corner = 9.dp, onClick = onTake) {
                Text("خذ", color = Home3.GoldInk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            else -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                StepBar(have, step.at, Modifier.fillMaxWidth())
                Text(ofWords(have, step.at), color = Felt.Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Clip)
            }
        }
    }
}

/** «7 من 20»: how far along, read the right way round (Ali read «20 / 7» backwards). */
internal fun ofWords(have: Int, target: Int): String = "${have.coerceAtMost(target)} من $target"

/** How far along: gold, green once full. */
@Composable
internal fun StepBar(have: Int, target: Int, modifier: Modifier = Modifier, track: Color = Color(0x55000000), fill: Color = Home3.GoldMid) {
    val part = if (target <= 0) 1f else (have.toFloat() / target).coerceIn(0f, 1f)
    Box(modifier.widthIn(max = 110.dp).height(7.dp).clip(RoundedCornerShape(4.dp)).background(track)) {
        if (part > 0f) Box(Modifier.fillMaxHeight().fillMaxWidth(part).clip(RoundedCornerShape(4.dp)).background(if (part >= 1f) done else fill))
    }
}
