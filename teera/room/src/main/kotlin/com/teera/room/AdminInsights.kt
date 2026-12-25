package com.teera.room

import com.teera.core.CallMode
import com.teera.core.Protocol
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject

/** One thing the admin page did, for its audit log. */
@Serializable
data class AuditRow(val at: Long, val what: String)

/** A notification's words the page can change: its key, what it is, and the game's own words. */
@Serializable
data class WordRow(val key: String, val about: String, val title: String, val body: String)

object Audit {
    const val KEY = "audit"
    private val list = ListSerializer(AuditRow.serializer())

    fun parse(saved: String?): List<AuditRow> = runCatching { Protocol.json.decodeFromString(list, saved.orEmpty()) }.getOrDefault(emptyList())
    fun encode(rows: List<AuditRow>): String = Protocol.json.encodeToString(list, rows)

    /** Which parts of the settings changed, by their names, for the log line. */
    fun changes(before: AdminSettings, after: AdminSettings): String {
        val a = Protocol.json.encodeToJsonElement(AdminSettings.serializer(), before) as JsonObject
        val b = Protocol.json.encodeToJsonElement(AdminSettings.serializer(), after) as JsonObject
        val top = (a.keys + b.keys).filter { it != "app" && a[it] != b[it] }
        val appA = a["app"] as? JsonObject
        val appB = b["app"] as? JsonObject
        val app = if (appA != null && appB != null) (appA.keys + appB.keys).filter { appA[it] != appB[it] } else emptyList()
        return (top + app).distinct().joinToString("، ")
    }
}

/** The day's summary on the dashboard: a line that says how it went, what moved, and what to try. */
@Serializable
data class DaySummary(
    val headline: String,
    val lines: List<String> = emptyList(),
    val suggestions: List<String> = emptyList(),
)

/**
 * Reads the numbers the way the developer would and says them in a few lines, with
 * suggestions from rules worked out for this game: built into the server, so no player's data
 * leaves it to make the summary.
 */
object Summary {
    private fun pct(part: Long, whole: Long) = if (whole <= 0) 0 else (part * 100 / whole).toInt()
    private fun change(now: Int, before: Int): String = when {
        before == 0 && now == 0 -> "مثل قبل"
        before == 0 -> "جديد"
        else -> {
            val d = (now - before) * 100 / before
            if (d >= 0) "+$d%" else "$d%"
        }
    }

    fun of(stats: AdminStats?, tallies: List<Tally>, settings: AdminSettings, live: LiveNow): DaySummary {
        val days = stats?.days.orEmpty()
        val today = days.lastOrNull()
        val yesterday = days.getOrNull(days.size - 2)
        fun tap(dim: String) = tallies.filter { it.name == Tallies.TAP && it.dim == dim }
        val testerClicks = tap("tester|click").sumOf { it.people }
        val testerSeen = tap("tester|seen").sumOf { it.people }
        val houseSeen = tallies.filter { it.name == Tallies.TAP && it.dim.startsWith("house:") && it.dim.endsWith("|seen") }.sumOf { it.times }
        val houseClicks = tallies.filter { it.name == Tallies.TAP && it.dim.startsWith("house:") && it.dim.endsWith("|click") }.sumOf { it.times }
        val minutes = tallies.filter { it.name == Tallies.MINUTES }
        val sessions = tallies.filter { it.name == Tallies.OPEN }.sumOf { it.times }
        val avgSitting = if (sessions > 0) minutes.sumOf { it.times } / sessions else 0

        val headline = when {
            stats == null -> "الأرقام ما وصلت: قاعدة البيانات نايمة أو مو مربوطة"
            today == null -> "ماكو أرقام اليوم بعد"
            yesterday != null && today.opened >= yesterday.opened -> "اليوم ماشي زين: ${today.opened} فتحوا اللعبة (${change(today.opened, yesterday.opened)} عن أمس)"
            else -> "اليوم ${today.opened} فتحوا اللعبة" + (yesterday?.let { " (${change(today.opened, it.opened)} عن أمس)" } ?: "")
        }
        val lines = buildList {
            add("هسه ${live.online} أونلاين، ${live.playing} طاولة تلعب، وأعلى عدد اليوم ${live.peakToday}")
            if (today != null) add("اليوم: ${today.newPlayers} جديد، ${today.matches} مباراة، ${today.minutes} دقيقة لعب")
            if (stats != null) add("يومي ${stats.dau} · أسبوعي ${stats.wau} · شهري ${stats.mau}؛ يرجعون باچر ${stats.retentionDay1}% وخلال أسبوع ${stats.retentionWeek}%")
            if (avgSitting > 0) add("القعدة الوحدة بالمعدل $avgSitting دقيقة")
            if (houseSeen > 0) add("إعلانات اللعبة: انشافت $houseSeen مرة وانضغطت $houseClicks (${pct(houseClicks, houseSeen)}%)")
            if (testerSeen > 0) add("دعوة الاختبار: شافوها $testerSeen، وضغطوا انضم $testerClicks")
        }
        val tips = buildList {
            val app = settings.app
            if (stats != null && stats.newToday + (yesterday?.newPlayers ?: 0) >= 10 && stats.retentionDay1 in 1..24) {
                add("أقل من ربع الجدد يرجعون باچر: خلي هدية اليوم الأول أكبر من صفحة الاقتصاد، أو مهمة أولى سهلة")
            }
            if (app.testers.mode == CallMode.BANNER && testerClicks < 12 && testerSeen >= 20) {
                add("دعوة الاختبار ما توصل 12 بعد ($testerClicks): خليها «تبقى لحد ما يضغط» من صفحة المتاجر")
            }
            if (app.testers.mode == CallMode.OFF && app.testers.androidUrl.isNotEmpty()) {
                add("رابط اختبار Play محطوط بس الدعوة مطفية: شغّلها حتى يتجمعون المختبرين")
            }
            if (houseSeen >= 200 && pct(houseClicks, houseSeen) < 1) {
                add("إعلانات اللعبة قليل ينضغط عليها (${pct(houseClicks, houseSeen)}%): جرّب صورة أوضح أو زر أقصر")
            }
            val peakHour = stats?.hours?.withIndex()?.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.index
            if (peakHour != null) add("أكثر وقت يلعبون بيه الساعة $peakHour: أي إشعار من اللوحة دزه قبلها بساعة")
            if (today != null && today.botMatches * 2 > today.matches && today.matches >= 10) {
                add("أكثر المباريات بيها بوتات: «العب سريع» يحتاج ناس أكثر بنفس الوقت؛ دز إشعار «تعال العب» بوقت الذروة")
            }
            if (avgSitting in 1..4) add("القعدة قصيرة ($avgSitting دقايق): خلي الإعلان أبعد (كل كم جيم) من صفحة الإعلانات")
            if (app.adsOn && listOf(app.androidRewarded, app.androidInterstitial, app.iosRewarded, app.iosInterstitial).any(com.teera.core.TestAds::isTest)) {
                add("إعلانات Google شغالة بس بأرقام التجربة: حط أرقام الإعلانات الحقيقية قبل ما تنزل للمتجر")
            }
        }
        return DaySummary(headline, lines, tips.take(6))
    }
}
