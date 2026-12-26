package com.teera.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.teera.app.ui.theme.Felt
import com.teera.core.ServerMessage
import com.teera.core.Streaks
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A cup for every this many days running (the server gives it). */
private const val CUP_WEEK = 7

/**
 * The day's page, the first time each day the app opens: this player's run of days, its
 * badge and title, the marks on the way (close together up to a month, then further apart,
 * each with its own shape), the week's cup, and the players with the longest runs.
 */
@Composable
fun DailyPage(daily: ServerMessage.Daily, myId: String, onClose: () -> Unit) {
    val reachedToday = Streaks.reachedToday(daily.streak)
    val next = Streaks.next(daily.streak)
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        PagedColumn(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF1E130A), Color(0xFF0F2A1C))))
                
                .padding(horizontal = 18.dp, vertical = 20.dp)
                .testTag("daily-page"),
            horizontalAlignment = Alignment.CenterHorizontally,
            gap = (10.dp),
            blocks = listOf<@androidx.compose.runtime.Composable () -> Unit>(
                {
                Text(
                    when {
                        reachedToday != null -> "لقب جديد! 🎉"
                        daily.newCup -> "ربحت كاس! 🏆"
                        daily.streak <= 1 -> "هلا بيك 👋"
                        else -> "يومك الـ${daily.streak} بالتوالي 🔥"
                    },
                    color = Felt.Brass,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                },
                {
                // The cup's day (every seventh day running): a gift box pops up, shakes and opens
                // on the badge with coins flying out (item 8). Other days: the badge alone.
                if (daily.newCup) CupDayBox(daily.streak) else StreakBadge(Streaks.level(daily.streak), 112.dp, label = "${daily.streak}")
                },
                {
                // The day's dinars, more each day of the run, and what tomorrow brings.
                if (daily.dinars > 0) {
                    Box(
                        Modifier.clip(RoundedCornerShape(16.dp)).background(Brush.verticalGradient(listOf(Color(0xFFFFF0C2), Color(0xFFC99A45))))
                            .padding(horizontal = 22.dp, vertical = 8.dp).testTag("daily-dinars"),
                    ) {
                        CoinText("+${daily.dinars} 🪙 هدية اليوم", color = Color(0xFF2E1C0C), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    if (daily.tomorrow > 0) CoinText("باچر ${daily.tomorrow} 🪙 إذا رجعت", color = Felt.Muted, style = MaterialTheme.typography.labelMedium)
                }
                if (daily.froze > 0) {
                    Text("❄️ فاتك ${if (daily.froze == 1) "يوم" else "${daily.froze} أيام"} والتجميد حفظ سلسلتك", color = Color(0xFF9FD8FF), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                }
                },
                {
                Text(Streaks.titleOf(daily.streak), color = Felt.Parchment, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                },
                {
                Text(
                    buildString {
                        append(if (daily.streak == 1) "أول يوم بالسلسلة" else "${daily.streak} يوم ورا بعض")
                        if (daily.best > daily.streak) append(" · أطول سلسلة إلك ${daily.best}")
                    },
                    color = Felt.Muted,
                    style = MaterialTheme.typography.labelMedium,
                )
                },
                {
                Text(
                    when {
                        next == null -> "وصلت آخر لقب. انت سلطانها 👑"
                        else -> "باقيلك ${next.days - daily.streak} ${if (next.days - daily.streak == 1) "يوم" else "يوم"} وتصير «${next.title}». لا تقطعها!"
                    },
                    color = Felt.Parchment,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
                },
                {
                MarksPath(daily.streak)
                },
                {
                WeekCups(daily)
                },
                {
                if (daily.top.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text("أطول السلاسل هسه", color = Felt.Brass, style = MaterialTheme.typography.titleMedium)
                    daily.top.forEachIndexed { index, row -> StreakLine(index + 1, row, row.playerId == myId) }
                }
                },
                {
                Spacer(Modifier.height(6.dp))
                },
                {
                GoldButton("يلا نلعب", onClose, Modifier.testTag("daily-ok"))
                },
            ),
        )
    }
}

/**
 * The cup's day (item 8, Ali 26 Dec): the gift box pops in, shakes three times and opens on the
 * run's badge, coins flying out around it. Played once, as the page opens.
 */
@Composable
private fun CupDayBox(streak: Int) {
    val pop = remember { androidx.compose.animation.core.Animatable(0f) }
    val shake = remember { androidx.compose.animation.core.Animatable(0f) }
    var open by remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 300f))
        repeat(3) {
            shake.animateTo(9f, androidx.compose.animation.core.tween(90))
            shake.animateTo(-9f, androidx.compose.animation.core.tween(90))
        }
        shake.animateTo(0f, androidx.compose.animation.core.tween(80))
        open = true
    }
    val burst by androidx.compose.animation.core.animateFloatAsState(
        if (open) 1f else 0f, androidx.compose.animation.core.tween(900), label = "burst",
    )
    Box(Modifier.size(170.dp).testTag("cup-day-box"), contentAlignment = Alignment.Center) {
        if (open) {
            // Eight coins out from the middle, fading as they go.
            repeat(8) { i ->
                val angle = 2 * PI * i / 8 - PI / 2
                val reach = 70f * burst
                CoinText(
                    "🪙", fontSize = 18.sp,
                    modifier = Modifier
                        .offset(x = (reach * cos(angle)).toFloat().dp, y = (reach * sin(angle)).toFloat().dp)
                        .graphicsLayer { alpha = 1f - 0.65f * burst },
                )
            }
            Box(Modifier.graphicsLayer { val k = 0.6f + 0.4f * burst; scaleX = k; scaleY = k }) {
                StreakBadge(Streaks.level(streak), 112.dp, label = "$streak")
            }
        } else {
            Text(
                "🎁", fontSize = 76.sp,
                modifier = Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value; rotationZ = shake.value },
            )
        }
    }
}

/** The marks on the way, reached ones lit, the next one ringed. */
@Composable
private fun MarksPath(streak: Int) {
    val level = Streaks.level(streak)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Streaks.MARKS.chunked(4).forEachIndexed { row, marks ->
            Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                marks.forEachIndexed { i, mark ->
                    val index = row * 4 + i + 1
                    val lit = index <= level
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(76.dp)) {
                        StreakBadge(index, 46.dp, label = "${mark.days}", lit = lit, ringed = index == level + 1)
                        Text(mark.title, color = if (lit) Felt.Parchment else Felt.Muted, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** The seven days to the next cup. */
@Composable
private fun WeekCups(daily: ServerMessage.Daily) {
    val inWeek = if (daily.newCup) CUP_WEEK else daily.streak % CUP_WEEK
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(CUP_WEEK) { day ->
            val done = day < inWeek
            Box(
                Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (done) Felt.Brass else Color(0x99120B05))
                    .border(1.dp, Felt.Brass.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (day == CUP_WEEK - 1) "🏆" else "${day + 1}", color = if (done) Felt.Ink else Felt.Parchment, fontSize = 11.sp)
            }
        }
        Text(
            "  ${daily.cups} ${if (daily.cups == 1) "كاس" else "كؤوس"}",
            color = Felt.Parchment,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun StreakLine(place: Int, row: com.teera.core.StreakRow, mine: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (mine) Felt.Brass.copy(alpha = 0.18f) else Color(0x55000000))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("$place", color = Felt.Muted, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(20.dp))
        Avatar(row.avatar, row.name, 34.dp)
        Column(Modifier.weight(1f)) {
            Text(row.name, color = Felt.Parchment, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            Text(Streaks.titleOf(row.streak), color = Felt.Brass, fontSize = 11.sp, maxLines = 1)
        }
        StreakBadge(Streaks.level(row.streak), 30.dp, label = null)
        Text("${row.streak} 🔥", color = Felt.Parchment, style = MaterialTheme.typography.labelLarge)
    }
}

/** How each title's badge looks: its colours and its shape. */
private class BadgeLook(val fill: Color, val edge: Color, val points: Int, val star: Boolean)

private val LOOKS = listOf(
    BadgeLook(Color(0xFF5A4A3A), Color(0xFF8A7A6A), 0, false),   // before the first mark: a plain disc
    BadgeLook(Color(0xFFB0703A), Color(0xFFE0A060), 0, false),   // 3: a bronze disc
    BadgeLook(Color(0xFFA9B2BC), Color(0xFFE6ECF2), 6, false),   // 7: a silver hexagon
    BadgeLook(Color(0xFFD9A93A), Color(0xFFFFE08A), 8, false),   // 14: a gold octagon
    BadgeLook(Color(0xFFE8B83A), Color(0xFFFFF0A0), 5, true),    // 30: a gold star
    BadgeLook(Color(0xFF7A4FC0), Color(0xFFC6A8FF), 6, true),    // 60: a violet six-point star
    BadgeLook(Color(0xFFC0303A), Color(0xFFFF8A8A), 8, true),    // 100: a ruby eight-point star
    BadgeLook(Color(0xFF1E9A6A), Color(0xFF8AF0C0), 10, true),   // 180: an emerald sun
    BadgeLook(Color(0xFF3A8AE8), Color(0xFFBFE6FF), 12, true),   // 365: a diamond sun
)

/** The badge of [level] (Streaks.level): its shape and colours, dimmed when not [lit]. */
@Composable
fun StreakBadge(level: Int, size: Dp, label: String?, lit: Boolean = true, ringed: Boolean = false) {
    val look = LOOKS[level.coerceIn(0, LOOKS.lastIndex)]
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(this.size.width / 2, this.size.height / 2)
            val r = this.size.minDimension / 2 * 0.94f
            val fill = if (lit) look.fill else Color(0xFF2A2420)
            val edge = if (lit) look.edge else Color(0xFF4A4038)
            val shape = Path().apply {
                when {
                    look.points == 0 -> addOval(androidx.compose.ui.geometry.Rect(c, r))
                    else -> {
                        val corners = if (look.star) look.points * 2 else look.points
                        for (k in 0 until corners) {
                            val radius = if (look.star && k % 2 == 1) r * 0.62f else r
                            val angle = -PI / 2 + 2 * PI * k / corners
                            val x = c.x + radius * cos(angle).toFloat()
                            val y = c.y + radius * sin(angle).toFloat()
                            if (k == 0) moveTo(x, y) else lineTo(x, y)
                        }
                        close()
                    }
                }
            }
            if (lit && level > 0) drawCircle(look.edge.copy(alpha = 0.25f), radius = r * 1.06f, center = c)
            drawPath(shape, Brush.radialGradient(listOf(edge, fill), center = c - Offset(r * 0.3f, r * 0.3f), radius = r * 1.4f))
            drawPath(shape, edge, style = Stroke(width = r * 0.08f))
            if (ringed) drawCircle(Felt.Brass, radius = r * 1.0f, center = c, style = Stroke(width = 2.5f))
        }
        if (label != null) {
            Text(
                label,
                color = if (lit) Color(0xFF1A1008) else Felt.Muted,
                fontSize = (size.value * 0.28f).sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
