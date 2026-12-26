package com.teera.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.Icons
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.theme.Felt
import com.teera.core.Domino
import com.teera.core.InsightAnswer
import com.teera.core.InsightReport
import com.teera.core.MonthCard
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * «تحليل لعبك» and «شهرك بطيرة»: the player's own analysis, opened with dinars, and the free
 * card of the month. Opened from the profile; the answers come from the server (Insights.kt).
 */
object InsightNow {
    var open by mutableStateOf(false)
    var answer by mutableStateOf<InsightAnswer?>(null)
    var note by mutableStateOf("")
    var buying by mutableStateOf(false)

    var ask: () -> Unit = {}
    var buy: () -> Unit = {}

    fun show() { open = true; note = ""; ask() }
    fun close() { open = false; buying = false }

    fun heard(a: InsightAnswer) { answer = a; buying = false }

    /** The wallet's answer: if the analysis was just opened, ask for it; a note says why not. */
    fun wallet(dinars: Int, opened: Boolean, walletNote: String) {
        val now = answer ?: return
        answer = now.copy(dinars = dinars)
        if (!buying) return
        if (opened && !now.opened) { note = "انفتح تحليل لعبك ✨"; ask() } else if (walletNote.isNotEmpty()) { note = walletNote; buying = false }
    }

    /** The sound or sticker as the table shows it. */
    fun emoteWords(name: String): String = EMOTE_WORDS[name] ?: ""

    private val EMOTE_WORDS = mapOf(
        "GULP" to "ابلع!", "SLAP" to "خذ!", "NO_WAY" to "بالله ما طيغ!", "SHEEL" to "شيل!", "SPLOOSH" to "سبلوش!",
        "GHASHANA" to "غشعنا على وجه الخير", "KHATLA" to "خاتلة!", "MALYAN" to "مليان مليان", "BAS_QALEEL" to "بس قليييل",
        "MUKHRIJ" to "مخرج جيبلي النعال", "LAW_ATEEQ" to "لو اطيق اقوم دقوم", "AFYA" to "عفية!", "MAQAMAT" to "وحّد المقامات",
        "FEEMA_BAAD" to "فيما بعد", "CHAT" to "يلا شباب خلي نسولف", "DRUMROLL" to "طبول…", "SAD" to "راحت عليك",
    )

    val MONTHS = listOf("كانون الثاني", "شباط", "آذار", "نيسان", "أيار", "حزيران", "تموز", "آب", "أيلول", "تشرين الأول", "تشرين الثاني", "كانون الأول")
    fun monthName(month: String): String = month.substringAfter('-').toIntOrNull()?.let { MONTHS.getOrNull(it - 1) } ?: month
}

/** The analysis over whatever screen is showing, while it is open. */
@Composable
fun InsightLayer(modifier: Modifier = Modifier) {
    if (!InsightNow.open) return
    val answer = InsightNow.answer
    val measurer = rememberTextMeasurer()
    com.teera.app.BackPress(true) { InsightNow.close() }
    Box(
        modifier
            .fillMaxSize()
            .background(Color(0xD9000000))
            .clickable(remember { MutableInteractionSource() }, indication = null) { InsightNow.close() }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("insight-layer"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.verticalGradient(listOf(Felt.RailTop, Felt.Rail, Felt.RailFoot)))
                .border(1.5.dp, Felt.Brass.copy(alpha = 0.7f), RoundedCornerShape(26.dp))
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("تحليل لعبك", color = Felt.Brass, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            if (answer == null) {
                Text("لحظة…", color = Felt.Muted, style = MaterialTheme.typography.bodyMedium)
                return@Column
            }
            answer.month?.let { MonthSection(it, measurer) }
            if (!answer.off) {
                RuleLine()
                val report = answer.report
                if (answer.opened && report != null) Analysis(report) else if (answer.opened) {
                    Text("العب كم جيم ويا ناس أو ويا البوتات حتى يطلع تحليلك", color = Felt.Muted, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                } else Locked(answer)
            }
            if (InsightNow.note.isNotBlank()) Text(InsightNow.note, color = Felt.Playable, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            // Before it is opened the price button is the gold one, so closing steps back.
            if (!answer.off && !answer.opened) BrassButton("تمام", { InsightNow.close() }, Modifier.fillMaxWidth().testTag("insight-close"))
            else GoldButton("تمام", { InsightNow.close() }, Modifier.testTag("insight-close"))
        }
    }
}

/** A thin gold rule with the small rosette in its middle, as between the profile's parts. */
@Composable
private fun RuleLine() {
    Canvas(Modifier.fillMaxWidth().height(14.dp)) {
        val y = size.height / 2
        drawLine(Felt.Brass.copy(alpha = 0.45f), Offset(0f, y), Offset(size.width / 2 - 14.dp.toPx(), y), 1.dp.toPx())
        drawLine(Felt.Brass.copy(alpha = 0.45f), Offset(size.width / 2 + 14.dp.toPx(), y), Offset(size.width, y), 1.dp.toPx())
        drawRosette(Offset(size.width / 2, y), 6.dp.toPx())
    }
}

@Composable
private fun MonthSection(card: MonthCard, measurer: androidx.compose.ui.text.TextMeasurer) {
    Text("شهرك بطيرة · ${InsightNow.monthName(card.month)}", color = Felt.GoldLit, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        Stat("${card.games}", "جيم", Modifier.weight(1f))
        Stat("${card.winRate}%", "فوز", Modifier.weight(1f))
        Stat("${card.matches}", "مباراة", Modifier.weight(1f))
        Stat("${card.teeras}", "طيرة", Modifier.weight(1f))
    }
    val extra = listOfNotNull(
        InsightNow.emoteWords(card.favouriteEmote).takeIf { it.isNotBlank() }?.let { "أكثر شي تگوله: «$it»" },
        card.topPartner.takeIf { it.isNotBlank() }?.let { "أكثر شريك لعبت وياه: $it" },
    )
    extra.forEach { Text(it, color = Felt.Parchment, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    if (card.games > 0) {
        BrassButton("شارك بطاقة شهرك", {
            val words = "شهري بطيرة: ${card.games} جيم وفزت بـ ${card.winRate}% منها" + (if (card.teeras > 0) " و${card.teeras} طيرة" else "") + " ${ProfileNow.link}"
            val picture = monthPicture(card, measurer)
            if (picture != null) ProfileNow.sharePicture(picture, words) else ProfileNow.share(words)
            HouseAdsNow.tap("monthcard", "share")
        }, Modifier.fillMaxWidth().testTag("insight-share-month"))
    } else {
        Text("بعدك ما لعبت هالشهر، العب وارجع شوف بطاقتك", color = Felt.Muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
    }
}

/** A share kept whole ("54%") inside a right-to-left line. */
private fun pct(n: Int) = "\u2066$n%\u2069"

private val RTL = TextStyle(textDirection = TextDirection.Rtl)

@Composable
private fun Stat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Felt.GoldLit, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = Felt.Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

/** Before it is opened: a faint look at the analysis, what is in it, and its price. */
@Composable
private fun Locked(answer: InsightAnswer) {
    Box(Modifier.fillMaxWidth().aspectRatio(1.25f), contentAlignment = Alignment.Center) {
        Radar(listOf(62, 48, 71, 55, 66, 52), listOf(50, 50, 50, 50, 50, 50), SKILL_TITLES, Modifier.fillMaxSize().alpha(0.28f))
        Icon(Icons.Rounded.Lock, contentDescription = null, tint = Felt.GoldLit, modifier = Modifier.size(46.dp))
    }
    Text("اعرف شلون تلعب بالضبط", color = Felt.Parchment, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(
            "6 مهارات من 100، مقارنة بباقي اللاعبين",
            "أسلوب لعبك: السدّاد، الحذِر، القنّاص…",
            "أحسن وأضعف فتحة إلك",
            "فوزك حسب الوقت والشريك، وضد الناس والبوتات",
            "3 نصايح تخليك تلعب أحسن",
        ).forEach {
            Row(Modifier.fillMaxWidth()) {
                Text("•", color = Felt.Brass, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(16.dp))
                Text(it, color = Felt.Parchment, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            }
        }
    }
    val enough = answer.dinars >= answer.price
    Text(
        "عندك ${answer.dinars} دينار",
        color = Felt.Muted, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
    )
    if (enough) {
        GoldButton("افتحه بـ ${answer.price} دينار", { InsightNow.buying = true; InsightNow.buy() }, Modifier.testTag("insight-buy"), enabled = !InsightNow.buying)
    } else {
        BrassButton("تحتاج ${answer.price - answer.dinars} دينار بعد", {}, Modifier.fillMaxWidth().testTag("insight-buy"), enabled = false)
        Text("اجمعها من المهمات والدخول اليومي والإعلانات", color = Felt.Muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
    }
    Text("تفتحه مرة وحدة ويبقى إلك، ويتحدّث وياك كل ما تلعب", color = Felt.Muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
}

private val SKILL_TITLES = listOf("السد", "التخفيف", "الإنهاء", "إدارة الأحجار", "الانضباط", "الثبات")

@Composable
private fun Analysis(r: InsightReport) {
    Text("أسلوبك", color = Felt.Muted, style = MaterialTheme.typography.labelLarge)
    Text(r.style, color = Felt.GoldLit, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.testTag("insight-style"))
    if (r.early) Text("نظرة أولى: بعد ${r.games} جيم بس، يصير أدق كل ما تلعب", color = Felt.Muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
    Radar(r.skills.map { it.score }, r.skills.map { it.average }, r.skills.map { it.title }, Modifier.fillMaxWidth().aspectRatio(1.25f))
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        r.skills.forEach { s -> SkillRow(s.title, s.score, s.average) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = 14.dp, height = 3.dp).background(Felt.Parchment.copy(alpha = 0.7f)))
            Spacer(Modifier.width(6.dp))
            Text("معدل اللاعبين", color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
        }
    }
    RuleLine()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        Stat("${r.games}", "جيم", Modifier.weight(1f))
        Stat("${r.winRate}%", "فوز بالجيمات", Modifier.weight(1f))
        Stat("${r.matchWinRate}%", "فوز بالمباريات", Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        Stat("${r.xs}", "اكس", Modifier.weight(1f))
        Stat("${r.teeras}", "طيرة", Modifier.weight(1f))
        Stat("${r.givesShare}%", "تعطي حجر", Modifier.weight(1f))
    }
    Text("«تعطي حجر»: من اللي بعدك ينحبس، كم مرة تعطيه بدل ما تلعب بداله", color = Felt.Muted, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
    if (r.bestOpening != null || r.worstOpening != null) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            r.bestOpening?.let { OpeningTile(it.tile, "أحسن فتحة", "${pct(it.winRate)} فوز") }
            r.worstOpening?.let { OpeningTile(it.tile, "أضعف فتحة", "${pct(it.winRate)} فوز") }
        }
    }
    Detail("ضد الناس", if (r.vsPeople.getOrElse(0) { 0 } > 0) "${r.vsPeople[0]} جيم · ${pct(r.vsPeople[1])} فوز" else "بعد ما لعبت")
    Detail("ضد البوتات", if (r.vsBots.getOrElse(0) { 0 } > 0) "${r.vsBots[0]} جيم · ${pct(r.vsBots[1])} فوز" else "بعد ما لعبت")
    val parts = listOf("الصبح", "الظهر", "المسا", "الليل")
    r.dayParts.forEachIndexed { i, d -> if (d.getOrElse(0) { 0 } > 0) Detail("لعبك ب${parts[i]}", "${d[0]} جيم · ${pct(d[1])} فوز") }
    r.partners.take(3).forEach { p -> Detail("ويا ${p.name}", "${p.games} جيم · ${pct(p.winRate)} فوز") }
    InsightNow.emoteWords(r.favouriteEmote).takeIf { it.isNotBlank() }?.let { Detail("أكثر شي تگوله", "«$it»") }
    RuleLine()
    Text("شلون تتحسن", color = Felt.GoldLit, style = MaterialTheme.typography.titleMedium)
    r.tips.forEach { tip ->
        Text(
            tip, color = Felt.Parchment, style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF120B05).copy(alpha = 0.45f))
                .border(1.dp, Felt.Brass.copy(alpha = 0.35f), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun SkillRow(title: String, score: Int, average: Int) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Felt.Parchment, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(104.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Canvas(Modifier.weight(1f).height(12.dp)) {
            val r = size.height / 2
            drawRoundRect(Felt.RailFoot, cornerRadius = androidx.compose.ui.geometry.CornerRadius(r))
            drawRoundRect(Felt.BrassDim.copy(alpha = 0.6f), style = Stroke(1f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(r))
            // Right to left: the bar grows from the right, as the words read.
            val w = size.width * score.coerceIn(0, 100) / 100f
            drawRoundRect(
                Brush.horizontalGradient(listOf(Felt.GoldDeep, Felt.Brass, Felt.GoldLit), startX = size.width, endX = size.width - w),
                topLeft = Offset(size.width - w, 0f), size = androidx.compose.ui.geometry.Size(w, size.height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(r),
            )
            val ax = size.width - size.width * average.coerceIn(0, 100) / 100f
            drawLine(Felt.Parchment.copy(alpha = 0.7f), Offset(ax, -2f), Offset(ax, size.height + 2f), 2.dp.toPx())
        }
        Text("$score", color = Felt.GoldLit, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(36.dp), textAlign = TextAlign.Center)
    }
}

@Composable
private fun Detail(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Felt.Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, color = Felt.Parchment, style = MaterialTheme.typography.bodyMedium.merge(RTL), maxLines = 1)
    }
}

/** An opening double drawn as the game's own bone, with what it brought. */
@Composable
private fun OpeningTile(tile: String, label: String, value: String) {
    val faces = tile.split("|").mapNotNull { it.toIntOrNull() }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = Felt.Muted, style = MaterialTheme.typography.labelSmall)
        if (faces.size == 2) DominoTile(Domino.of(faces[0], faces[1]), Modifier.size(width = 30.dp, height = 60.dp))
        Text(value, color = Felt.GoldLit, style = MaterialTheme.typography.labelLarge.merge(RTL))
    }
}

/** The six skills on a hexagon: the player in gold, the others' average as a pale line. */
@Composable
private fun Radar(scores: List<Int>, average: List<Int>, titles: List<String>, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.typography.labelSmall.copy(color = Felt.Parchment, textAlign = TextAlign.Center)
    Canvas(modifier.testTag("insight-radar")) {
        val n = scores.size.coerceAtLeast(3)
        val c = Offset(size.width / 2, size.height / 2)
        val room = 34.dp.toPx()
        val radius = (minOf(size.width / 2 - room * 1.6f, size.height / 2 - room)).coerceAtLeast(10f)
        fun at(i: Int, f: Float): Offset {
            val a = -PI / 2 + 2 * PI * i / n
            return Offset(c.x + (radius * f * cos(a)).toFloat(), c.y + (radius * f * sin(a)).toFloat())
        }
        fun poly(values: List<Float>) = Path().apply {
            values.forEachIndexed { i, v -> val p = at(i, v); if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            close()
        }
        for (ring in 1..4) drawPath(poly(List(n) { ring / 4f }), Felt.Brass.copy(alpha = if (ring == 4) 0.55f else 0.2f), style = Stroke(1.dp.toPx()))
        for (i in 0 until n) drawLine(Felt.Brass.copy(alpha = 0.2f), c, at(i, 1f), 1.dp.toPx())
        drawPath(poly(average.map { it / 100f }), Felt.Parchment.copy(alpha = 0.55f), style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
        val mine = poly(scores.map { (it.coerceIn(4, 100)) / 100f })
        drawPath(mine, Felt.Brass.copy(alpha = 0.35f))
        drawPath(mine, Felt.GoldLit, style = Stroke(2.dp.toPx()))
        scores.forEachIndexed { i, v -> drawCircle(Felt.GoldLit, 3.dp.toPx(), at(i, v.coerceIn(4, 100) / 100f)) }
        titles.forEachIndexed { i, t ->
            val layout = measurer.measure(t, label as TextStyle, constraints = androidx.compose.ui.unit.Constraints(maxWidth = (room * 3).toInt()))
            val p = at(i, 1f)
            val dx = p.x - c.x; val dy = p.y - c.y
            val x = p.x + (if (dx > 1) 6.dp.toPx() else if (dx < -1) -6.dp.toPx() - layout.size.width else -layout.size.width / 2f)
            val y = p.y + (if (dy < -1) -layout.size.height - 4.dp.toPx() else if (dy > 1) 4.dp.toPx() else -layout.size.height / 2f)
            drawText(layout, topLeft = Offset(x.coerceIn(0f, size.width - layout.size.width), y.coerceIn(0f, size.height - layout.size.height)))
        }
    }
}
