package com.teera.room

import com.teera.core.GameEnd
import com.teera.core.GameEvent
import com.teera.core.GameResult
import com.teera.core.InsightCounts
import com.teera.core.InsightMath
import com.teera.core.teamOf
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** One finished game with its seats: null for a bot's chair. */
data class InsightGame(
    val matchId: String,
    val gameNumber: Int,
    val endedAt: Long,
    val seats: List<String?>,
    val result: GameResult,
    val steps: List<GameEvent>,
    /** The match's losing team once it is over, and whether this was its last game. */
    val losingTeam: Int? = null,
    val lastOfMatch: Boolean = false,
)

data class RawPlayer(val id: String, val name: String, val firstSeen: Long, val lastSeen: Long, val appVersion: Int, val device: String)
data class RawTally(val day: String, val what: String, val dim: String, val player: String, val times: Long)
data class RawSolo(val player: String, val day: String, val games: Int, val minutes: Int, val result: String)

/** Everything the analytics page reads for a period. */
data class AnalyticsRaw(
    val today: String,
    val players: List<RawPlayer>,
    /** The period's tallies, and the one before it of the same length (for the arrows). */
    val tallies: List<RawTally>,
    val games: List<InsightGame>,
    val solos: List<RawSolo>,
    /** Days each player opened the app over the last 120 days, for the cohorts. */
    val opens: List<Pair<String, String>>,
    /** The country each player's phone is set to (latest). */
    val regions: Map<String, String>,
    val wallets: Map<String, Int>,
)

/** What the page filters by; empty is everyone. */
@Serializable
data class AnalyticsFilter(
    val from: String,
    val to: String,
    val platform: String = "",
    val build: Int = 0,
    val region: String = "",
    /** "new" (first seen in the period) or "old". */
    val who: String = "",
    /** "people" (online games) or "bots" (the phone's games against the bots). */
    val mode: String = "",
    val player: String = "",
)

@Serializable
data class Kpi(val key: String, val title: String, val value: Double, val prev: Double, val unit: String = "", val group: String = "")

/** A number broken down the ways the page can drill into it. */
@Serializable
data class Drill(
    val byDay: List<Pair<String, Double>> = emptyList(),
    val byHour: List<Double> = emptyList(),
    val byPlatform: List<Pair<String, Double>> = emptyList(),
    val byBuild: List<Pair<String, Double>> = emptyList(),
    val byRegion: List<Pair<String, Double>> = emptyList(),
    val byDevice: List<Pair<String, Double>> = emptyList(),
    val players: List<PlayerValue> = emptyList(),
)

@Serializable
data class PlayerValue(val id: String, val name: String, val value: Double)

@Serializable
data class ActionRow(val key: String, val group: String, val title: String, val people: Int, val times: Long, val prev: Long, val top: List<PlayerValue> = emptyList())

@Serializable
data class CohortRow(val week: String, val size: Int, val back: List<Int>)

@Serializable
data class FunnelStep(val title: String, val people: Int)

@Serializable
data class EconomyView(
    val earned: Long,
    val spent: Long,
    val byDay: List<List<String>> = emptyList(),
    val spentBy: List<Pair<String, Long>> = emptyList(),
    val earnedBy: List<Pair<String, Long>> = emptyList(),
    /** Dinars an active player earns on a day they play, on average: the analysis is priced in these. */
    val perActiveDay: Int = 0,
    val heldMedian: Int = 0,
    val heldTop: Int = 0,
    val holders: Int = 0,
)

@Serializable
data class CheatSignal(val kind: String, val title: String, val players: List<PlayerValue>, val detail: String)

@Serializable
data class PlayerLine(
    val id: String, val name: String, val platform: String, val build: Int, val region: String, val device: String,
    val firstSeen: String, val lastSeen: String, val days: Int, val games: Int, val botGames: Int, val minutes: Long,
    val earned: Long, val spent: Long, val dinars: Int,
)

@Serializable
data class AnalyticsReport(
    val filter: AnalyticsFilter,
    val prevFrom: String,
    val prevTo: String,
    val kpis: List<Kpi>,
    val drill: Map<String, Drill>,
    val actions: List<ActionRow>,
    val cohorts: List<CohortRow>,
    val funnel: List<FunnelStep>,
    val economy: EconomyView,
    val cheats: List<CheatSignal>,
    val weekly: List<String>,
    val players: List<PlayerLine>,
    /** The values the filters can take, for the page's lists. */
    val platforms: List<String> = emptyList(),
    val builds: List<Int> = emptyList(),
    val regions: List<String> = emptyList(),
)

/** One player's page: their days, matches, what they did, and their analysis in full. */
@Serializable
data class PlayerAnalytics(
    val line: PlayerLine?,
    val days: List<List<String>>,
    val actions: List<ActionRow>,
    val recent: List<List<String>>,
    val report: com.teera.core.InsightReport?,
    val counts: InsightCounts?,
    val opened: Boolean,
)

object Analytics {
    const val CHEAT_MIN_GAMES = 10
    private val PLATFORM = mapOf("android" to "أندرويد", "ios" to "آيفون", "windows" to "ويندوز", "web" to "ويب")

    fun platformOf(build: Int) = when {
        build >= 30000 -> "web"
        build >= 20000 -> "windows"
        build >= 10000 -> "ios"
        else -> "android"
    }

    fun hourOf(millis: Long) = InsightMath.baghdadHour(millis)
    fun dayOf(millis: Long) = GameClock.day(millis)

    fun previous(from: String, to: String): Pair<String, String> {
        val f = LocalDate.parse(from); val t = LocalDate.parse(to)
        val len = ChronoUnit.DAYS.between(f, t) + 1
        return f.minusDays(len).toString() to f.minusDays(1).toString()
    }

    /** The words the page shows for a tally ("tap", "tester|click") or a game's action. */
    fun titleOf(what: String, dim: String): String = if (dim.isBlank() || dim == "all") titleAll(what) else when (what) {
        Tallies.OPEN -> "فتح اللعبة · ${PLATFORM[dim] ?: dim}"
        Tallies.BUILD -> "النسخة $dim"
        Tallies.REGION -> "الدولة $dim"
        Tallies.MINUTES -> "دقايق اللعب · ${PLATFORM[dim] ?: dim}"
        Tallies.TAP -> if (dim.startsWith("gamecenter:")) "فتحوا طيرة من مركز الألعاب · " + gameCenterName(dim.substringAfter(':').substringBefore('|'))
            else "ضغطة: " + dim.replace("|", " · ")
        Tallies.PUSHED -> "إشعار مرسول: $dim"
        Tallies.EARNED -> "دنانير ربحوها: $dim"
        Tallies.SPENT -> "دنانير صرفوها: $dim"
        Tallies.PLAYED -> "لعبوا: $dim"
        Tallies.EMOTE -> "صوت/ملصق: ${EMOTE_WORDS[dim] ?: dim}"
        else -> "$what · $dim"
    }

    /** The maker of a game center the app reported (item 21), as the page says it. */
    fun gameCenterName(brand: String): String = GAME_CENTERS[brand] ?: brand

    val GAME_CENTERS = mapOf(
        "realme" to "ريلمي (Game Space)", "oppo" to "أوبو (Game Space)", "oneplus" to "ون بلس (Game Space)",
        "samsung" to "سامسونگ (Game Launcher)", "xiaomi" to "شاومي (Game Turbo)", "huawei" to "هواوي (Game Center)",
        "honor" to "هونر (Game Center)", "vivo" to "ڤيڤو (Game Cube)", "transsion" to "إنفينكس / تكنو", "asus" to "أسوس (Game Genie)",
        "redmagic" to "ريد ماجك", "motorola" to "موتورولا (Moto Gametime)", "google" to "Google Play Games", "other" to "مركز ألعاب ثاني",
    )

    /** A tally kept for everyone at once has no second word. */
    private fun titleAll(what: String): String = when (what) {
        Tallies.OPEN -> "فتح اللعبة"
        Tallies.MINUTES -> "دقايق اللعب"
        Tallies.EARNED -> "دنانير ربحوها"
        Tallies.SPENT -> "دنانير صرفوها"
        Tallies.PLAYED -> "لعبوا"
        Tallies.PUSHED -> "إشعارات مرسولة"
        else -> what
    }

    val EMOTE_WORDS = mapOf(
        "GULP" to "ابلع!", "DRUMROLL" to "طبول…", "SAD" to "راحت عليك", "SLAP" to "خذ!", "NO_WAY" to "بالله ما طيغ!",
        "CHAT" to "يلا شباب خلي نسولف", "SHEEL" to "شيل!", "SPLOOSH" to "سبلوش!", "WALLAH" to "والله",
        "GHASHANA" to "غشعنا على وجه الخير", "KHATLA" to "خاتلة!", "MALYAN" to "مليان مليان", "BAS_QALEEL" to "بس قليييل",
        "MUKHRIJ" to "مخرج جيبلي النعال", "LAW_ATEEQ" to "لو اطيق اقوم دقوم", "AFYA" to "عفية!", "MAQAMAT" to "وحّد المقامات",
        "FEEMA_BAAD" to "فيما بعد", "FACE_JOY" to "وجه يضحك", "FACE_SCREAM" to "وجه مصدوم",
        "STK_SNOWBALL" to "ملصق كرة ثلج", "STK_TEA" to "ملصق چاي", "STK_COLD" to "ملصق برد", "STK_FIREWORKS" to "ملصق ألعاب نارية",
        "STK_SNOWMAN" to "ملصق رجل الثلج", "STK_GIFT" to "ملصق هدية", "STK_SLAM" to "ملصق دگّة", "STK_CROWN" to "ملصق تاج",
        "STK_ROCKET" to "ملصق صاروخ", "STK_HEART" to "ملصق قلب", "STK_SHH" to "ملصق اسكت", "STK_COINS" to "ملصق فلوس",
    )

    /** The actions counted from the games' own steps. */
    private val GAME_ACTIONS = listOf(
        "g:tiles" to "حجر انلعب", "g:gave" to "بول: عطاه حجر", "g:playedFor" to "بول: لعب بداله", "g:stuck" to "انحبس (ما عنده حجر)",
        "g:x" to "اكس (خلّص أحجاره)", "g:teera" to "«طيرة»", "g:blocked" to "جيم انقفل", "g:alerts" to "تنبيه انحسب",
        "g:games" to "جيم خلص", "g:matches" to "مباراة خلصت",
    )

    private class Who(val p: RawPlayer?, val id: String) {
        val build = p?.appVersion ?: 0
        val platform = platformOf(build)
    }

    fun report(raw: AnalyticsRaw, filter: AnalyticsFilter): AnalyticsReport {
        val (prevFrom, prevTo) = previous(filter.from, filter.to)
        val byId = raw.players.associateBy { it.id }
        fun who(id: String) = Who(byId[id], id)
        fun nameOf(id: String) = byId[id]?.name ?: "لاعب"
        fun regionOf(id: String) = raw.regions[id].orEmpty()
        val fromMs = java.time.LocalDate.parse(filter.from).atStartOfDay(GameClock.ZONE).toInstant().toEpochMilli()
        fun keep(id: String, inPrev: Boolean = false): Boolean {
            if (filter.player.isNotEmpty() && id != filter.player) return false
            val w = who(id)
            if (filter.platform.isNotEmpty() && w.platform != filter.platform) return false
            if (filter.build != 0 && w.build != filter.build) return false
            if (filter.region.isNotEmpty() && regionOf(id) != filter.region) return false
            if (filter.who.isNotEmpty()) {
                val first = w.p?.firstSeen?.let(::dayOf) ?: return false
                val start = if (inPrev) prevFrom else filter.from
                val isNew = first >= start
                if ((filter.who == "new") != isNew) return false
            }
            return true
        }
        fun inNow(day: String) = day >= filter.from && day <= filter.to
        fun inPrev(day: String) = day >= prevFrom && day <= prevTo

        // -- facts: (kpi, player, day, hour, value); hour -1 where the books keep no hour --
        data class Fact(val kpi: String, val player: String, val day: String, val hour: Int, val v: Double, val unit: String)
        val now = ArrayList<Fact>(); val before = ArrayList<Fact>()
        fun add(kpi: String, player: String, day: String, hour: Int, v: Double, unit: String = player) {
            when {
                inNow(day) && keep(player) -> now += Fact(kpi, player, day, hour, v, unit)
                inPrev(day) && keep(player, true) -> before += Fact(kpi, player, day, hour, v, unit)
            }
        }
        val actionsNow = HashMap<String, HashMap<String, Long>>()
        val actionsPrev = HashMap<String, Long>()
        fun action(key: String, player: String, day: String, times: Long) {
            if (times <= 0) return
            if (inNow(day) && keep(player)) {
                val slot = actionsNow.getOrPut(key) { HashMap() }
                slot[player] = (slot[player] ?: 0) + times
            } else if (inPrev(day) && keep(player, true)) actionsPrev[key] = (actionsPrev[key] ?: 0) + times
        }
        val online = filter.mode != "bots"; val bots = filter.mode != "people"

        for (t in raw.tallies) {
            when (t.what) {
                Tallies.OPEN -> { add("opened", t.player, t.day, -1, 1.0); add("sessions", t.player, t.day, -1, t.times.toDouble()) }
                Tallies.MINUTES -> add("minutes", t.player, t.day, -1, t.times.toDouble())
                Tallies.EARNED -> if (t.dim == "all") add("earned", t.player, t.day, -1, t.times.toDouble())
                Tallies.SPENT -> if (t.dim == "all") add("spent", t.player, t.day, -1, t.times.toDouble())
                Tallies.EMOTE -> add("emotes", t.player, t.day, -1, t.times.toDouble())
            }
            if (t.what == Tallies.TAP && t.dim.endsWith("|full") && t.dim.contains("reward")) add("ads", t.player, t.day, -1, t.times.toDouble())
            action("t:${t.what}|${t.dim}", t.player, t.day, t.times)
        }
        for (p in raw.players) add("new", p.id, dayOf(p.firstSeen), -1, 1.0)
        if (online) for (g in raw.games) {
            val day = dayOf(g.endedAt); val hour = hourOf(g.endedAt)
            val gameKey = g.matchId + "#" + g.gameNumber
            g.seats.forEachIndexed { seat, id ->
                if (id == null) return@forEachIndexed
                add("games", id, day, hour, 1.0, gameKey)
                add("people", id, day, hour, 1.0)
                if (g.lastOfMatch) add("matches", id, day, hour, 1.0, g.matchId)
                val c = InsightMath.ofGame(g.steps, g.result, seat, g.endedAt)
                if (c.xs > 0) add("xs", id, day, hour, 1.0, gameKey)
                if (c.teeras > 0) add("teeras", id, day, hour, 1.0, gameKey)
                if (g.result.end == GameEnd.BLOCKED) add("blocked", id, day, hour, 1.0, gameKey)
                // An alert is against a team: booked once, on its first person.
                val firstOfTeam = g.seats.indices.firstOrNull { teamOf(it) == teamOf(seat) && g.seats[it] != null } == seat
                if (c.alerts > 0 && firstOfTeam) add("alerts", id, day, hour, c.alerts.toDouble(), gameKey + "/" + teamOf(seat))
                action("g:games", id, day, 1); if (g.lastOfMatch) action("g:matches", id, day, 1)
                action("g:tiles", id, day, c.plays.toLong()); action("g:gave", id, day, c.gave.toLong()); action("g:playedFor", id, day, c.playedFor.toLong())
                action("g:x", id, day, c.xs.toLong()); action("g:teera", id, day, c.teeras.toLong())
                if (g.result.end == GameEnd.BLOCKED) action("g:blocked", id, day, 1)
                if (firstOfTeam) action("g:alerts", id, day, c.alerts.toLong())
                val stuck = g.steps.count { it is GameEvent.Stuck && it.seat == seat }
                action("g:stuck", id, day, stuck.toLong())
            }
        }
        if (bots) for (s in raw.solos) {
            add("botGames", s.player, s.day, -1, s.games.toDouble())
            add("botPlayers", s.player, s.day, -1, 1.0)
        }

        val kpiDefs = listOf(
            Triple("opened", "فتحوا اللعبة", true), Triple("new", "لاعبين جدد", true), Triple("sessions", "مرات الفتح", false),
            Triple("minutes", "دقايق اللعب", false), Triple("people", "لعبوا ويا ناس", true), Triple("games", "جيمات أونلاين", false),
            Triple("matches", "مباريات أونلاين", false), Triple("botPlayers", "لعبوا ويا البوتات", true), Triple("botGames", "جيمات ويا البوتات", false),
            Triple("xs", "اكس", false), Triple("teeras", "«طيرة»", false), Triple("blocked", "جيمات انقفلت", false),
            Triple("alerts", "تنبيهات انحسبت", false), Triple("emotes", "أصوات وملصقات", false), Triple("ads", "إعلانات انشافت للآخر", false),
            Triple("earned", "دنانير انربحت", false), Triple("spent", "دنانير انصرفت", false),
        )
        val distinct = kpiDefs.filter { it.third }.map { it.first }.toSet() + setOf("games", "matches", "xs", "teeras", "blocked")
        val nowBy = now.groupBy { it.kpi }; val prevBy = before.groupBy { it.kpi }
        // People and games count once each, however many facts book them; the rest add up.
        fun value(kpi: String, facts: List<Fact>): Double =
            if (kpi in distinct) facts.map { it.unit }.toSet().size.toDouble() else facts.sumOf { it.v }
        val kpis = kpiDefs.map { (k, title, _) ->
            Kpi(k, title, value(k, nowBy[k].orEmpty()), value(k, prevBy[k].orEmpty()))
        }
        val drill = kpiDefs.associate { (k, _, _) ->
            val facts = nowBy[k].orEmpty()
            fun group(by: (Fact) -> String): List<Pair<String, Double>> =
                facts.groupBy(by).map { (key, list) -> key to value(k, list) }.sortedByDescending { it.second }
            val days = facts.groupBy { it.day }.mapValues { value(k, it.value) }
            k to Drill(
                byDay = daysOf(filter.from, filter.to).map { it to (days[it] ?: 0.0) },
                byHour = if (facts.any { it.hour >= 0 }) List(24) { h -> value(k, facts.filter { it.hour == h }) } else emptyList(),
                byPlatform = group { who(it.player).platform },
                byBuild = group { who(it.player).build.toString() }.take(15),
                byRegion = group { regionOf(it.player).ifEmpty { "؟" } }.take(15),
                byDevice = group { byId[it.player]?.device?.ifEmpty { "؟" } ?: "؟" }.take(15),
                players = facts.groupBy { it.player }.map { (id, list) -> PlayerValue(id, nameOf(id), list.sumOf { it.v }) }
                    .sortedByDescending { it.value }.take(25),
            )
        }

        val titles = GAME_ACTIONS.toMap()
        val actions = actionsNow.map { (key, slot) ->
            val title = titles[key] ?: key.removePrefix("t:").let { titleOf(it.substringBefore('|'), it.substringAfter('|')) }
            val group = when {
                key.startsWith("g:") -> "اللعب"
                key.startsWith("t:${Tallies.EMOTE}|") -> "الأصوات والملصقات"
                key.startsWith("t:${Tallies.EARNED}|") || key.startsWith("t:${Tallies.SPENT}|") -> "الدنانير"
                key.startsWith("t:${Tallies.TAP}|gamecenter:") -> "مراكز الألعاب"
                key.startsWith("t:${Tallies.TAP}|") -> "الضغطات"
                else -> "التطبيق"
            }
            ActionRow(key, group, title, slot.size, slot.values.sum(), actionsPrev[key] ?: 0,
                slot.entries.sortedByDescending { it.value }.take(10).map { PlayerValue(it.key, nameOf(it.key), it.value.toDouble()) })
        }.filter { it.times > 0 }.sortedWith(compareBy<ActionRow> { it.group }.thenByDescending { it.times })

        val kept = raw.players.filter { keep(it.id) }.map { it.id }.toSet()
        return AnalyticsReport(
            filter = filter, prevFrom = prevFrom, prevTo = prevTo, kpis = kpis, drill = drill, actions = actions,
            cohorts = cohorts(raw, kept), funnel = funnel(raw, filter, kept), economy = economy(raw, filter, ::keep),
            cheats = cheats(raw, filter, ::nameOf, ::keep), weekly = weekly(kpis),
            players = lines(raw, filter, ::keep, ::regionOf),
            platforms = raw.players.map { platformOf(it.appVersion) }.distinct(),
            builds = raw.players.map { it.appVersion }.filter { it > 0 }.distinct().sortedDescending().take(30),
            regions = raw.regions.values.distinct().sorted(),
        )
    }

    fun daysOf(from: String, to: String): List<String> {
        val f = LocalDate.parse(from); val t = LocalDate.parse(to)
        val n = ChronoUnit.DAYS.between(f, t).coerceIn(0, 400)
        return (0..n).map { f.plusDays(it).toString() }
    }

    /** Weekly cohorts by the week a player was first seen: how many came back after 1, 3, 7, 14, 30 days. */
    fun cohorts(raw: AnalyticsRaw, kept: Set<String>): List<CohortRow> {
        val opened = raw.opens.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }
        val today = LocalDate.parse(raw.today)
        val marks = listOf(1, 3, 7, 14, 30)
        return raw.players.filter { it.id in kept }
            .groupBy { LocalDate.parse(dayOf(it.firstSeen)).let { d -> d.minusDays(((d.dayOfWeek.value + 1) % 7).toLong()) } }
            .filterKeys { ChronoUnit.WEEKS.between(it, today) < 12 }
            .toSortedMap(compareByDescending { it })
            .map { (week, people) ->
                CohortRow(week.toString(), people.size, marks.map { m ->
                    val due = people.filter { !LocalDate.parse(dayOf(it.firstSeen)).plusDays(m.toLong()).isAfter(today) }
                    if (due.isEmpty()) -1 else {
                        val back = due.count { p ->
                            val first = LocalDate.parse(dayOf(p.firstSeen))
                            val days = opened[p.id].orEmpty()
                            // Came back on that day or the two after it (a day of slack, as games count it).
                            (0..2).any { days.contains(first.plusDays(m.toLong() + it).toString()) }
                        }
                        (back * 100.0 / due.size).roundToInt()
                    }
                })
            }
    }

    /** The newcomers of the period, step by step, and where they stop. */
    fun funnel(raw: AnalyticsRaw, filter: AnalyticsFilter, kept: Set<String>): List<FunnelStep> {
        val fresh = raw.players.filter { it.id in kept && dayOf(it.firstSeen) in filter.from..filter.to }
        val ids = fresh.map { it.id }.toSet()
        val bots = raw.solos.filter { it.player in ids }.map { it.player }.toSet()
        val people = raw.games.flatMap { g -> g.seats.filterNotNull() }.filter { it in ids }.groupingBy { it }.eachCount()
        val opened = raw.opens.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }
        fun back(id: String, after: Int): Boolean {
            val first = LocalDate.parse(dayOf(fresh.first { it.id == id }.firstSeen))
            return opened[id].orEmpty().any { LocalDate.parse(it).isAfter(first.plusDays(after - 1L)) }
        }
        return listOf(
            FunnelStep("فتحوا اللعبة أول مرة", ids.size),
            FunnelStep("لعبوا ويا البوتات", bots.size),
            FunnelStep("لعبوا ويا ناس", people.size),
            FunnelStep("رجعوا بعد يوم", ids.count { back(it, 1) }),
            FunnelStep("رجعوا بعد أسبوع", ids.count { back(it, 7) }),
            FunnelStep("لعبوا 20 جيم أو أكثر ويا ناس", people.count { it.value >= 20 }),
        )
    }

    fun economy(raw: AnalyticsRaw, filter: AnalyticsFilter, keep: (String, Boolean) -> Boolean): EconomyView {
        val rows = raw.tallies.filter { it.day in filter.from..filter.to && keep(it.player, false) }
        val earned = rows.filter { it.what == Tallies.EARNED && it.dim == "all" }
        val spent = rows.filter { it.what == Tallies.SPENT && it.dim == "all" }
        val days = daysOf(filter.from, filter.to)
        val e = earned.groupBy { it.day }.mapValues { r -> r.value.sumOf { it.times } }
        val s = spent.groupBy { it.day }.mapValues { r -> r.value.sumOf { it.times } }
        // A day a player opened the app and earned anything: what such a day brings, on average.
        val perDay = earned.groupBy { it.player to it.day }.values.map { r -> r.sumOf { it.times } }
        val held = raw.wallets.filterKeys { keep(it, false) }.values.sorted()
        return EconomyView(
            earned = earned.sumOf { it.times }, spent = spent.sumOf { it.times },
            byDay = days.map { listOf(it, (e[it] ?: 0).toString(), (s[it] ?: 0).toString()) },
            spentBy = rows.filter { it.what == Tallies.SPENT && it.dim != "all" }.groupBy { it.dim }.map { (k, v) -> k to v.sumOf { it.times } }.sortedByDescending { it.second },
            earnedBy = rows.filter { it.what == Tallies.EARNED && it.dim != "all" }.groupBy { it.dim }.map { (k, v) -> k to v.sumOf { it.times } }.sortedByDescending { it.second },
            perActiveDay = if (perDay.isEmpty()) 0 else perDay.average().roundToInt(),
            heldMedian = held.getOrElse(held.size / 2) { 0 },
            heldTop = if (held.isEmpty()) 0 else held[(held.size * 9 / 10).coerceAtMost(held.size - 1)],
            holders = held.size,
        )
    }

    /**
     * Signs to look at, never a verdict: two who win far more together than apart, the same
     * four meeting again and again with one side always winning, and players who lose most
     * of their games with heavy hands and alerts against them.
     */
    fun cheats(raw: AnalyticsRaw, filter: AnalyticsFilter, nameOf: (String) -> String, keep: (String, Boolean) -> Boolean): List<CheatSignal> {
        val games = raw.games
        data class Pair2(val a: String, val b: String)
        val together = HashMap<Pair2, IntArray>()
        val alone = HashMap<String, IntArray>()
        val tables = HashMap<String, IntArray>()
        val lose = HashMap<String, IntArray>()
        for (g in games) {
            val people = g.seats
            for (seat in 0 until 2) {
                val a = people.getOrNull(seat); val b = people.getOrNull(seat + 2)
                val won = g.result.winnerSeat?.let { teamOf(it) == seat % 2 } ?: (g.result.scored.getOrElse(seat % 2) { 0 } < g.result.scored.getOrElse(1 - seat % 2) { 0 })
                listOfNotNull(a, b).forEach { id -> alone.getOrPut(id) { IntArray(2) }.also { it[0]++; if (won) it[1]++ } }
                if (a != null && b != null) {
                    val k = if (a < b) Pair2(a, b) else Pair2(b, a)
                    together.getOrPut(k) { IntArray(2) }.also { it[0]++; if (won) it[1]++ }
                }
                listOfNotNull(a, b).forEach { id ->
                    val c = InsightMath.ofGame(g.steps, g.result, if (id == a) seat else seat + 2, g.endedAt)
                    lose.getOrPut(id) { IntArray(4) }.also { it[0]++; if (!won) it[1]++; it[2] += c.leftover; it[3] += c.alerts }
                }
            }
            if (people.all { it != null }) {
                val key = people.filterNotNull().sorted().joinToString(",")
                val side0Won = g.result.winnerSeat?.let { teamOf(it) == 0 } ?: (g.result.scored[0] < g.result.scored[1])
                tables.getOrPut(key + "|" + listOf(people[0]!!, people[2]!!).sorted().joinToString(",")) { IntArray(2) }.also { it[0]++; if (side0Won) it[1]++ }
            }
        }
        val out = ArrayList<CheatSignal>()
        for ((k, v) in together) {
            if (v[0] < CHEAT_MIN_GAMES || !keep(k.a, false) && !keep(k.b, false)) continue
            val rate = v[1] * 100 / v[0]
            val apart = listOf(k.a, k.b).map { id ->
                val all = alone[id] ?: IntArray(2); val t = v
                val g = all[0] - t[0]; val w = all[1] - t[1]
                if (g <= 0) -1 else w * 100 / g
            }
            if (rate >= 85 && apart.all { it in 0..55 }) out += CheatSignal(
                "pair", "شريكين يفوزون سوا أكثر بهواية",
                listOf(PlayerValue(k.a, nameOf(k.a), rate.toDouble()), PlayerValue(k.b, nameOf(k.b), rate.toDouble())),
                "${v[0]} جيم سوا بفوز $rate%، وبعيد عن بعض ${apart.joinToString(" و ")}%",
            )
        }
        for ((k, v) in tables) {
            if (v[0] < CHEAT_MIN_GAMES) continue
            val oneSided = v[1] * 100 / v[0]
            if (oneSided >= 90 || oneSided <= 10) {
                val ids = k.substringBefore('|').split(",")
                if (ids.none { keep(it, false) }) continue
                out += CheatSignal("table", "نفس الأربعة يتلاقون وطرف واحد يفوز دايماً",
                    ids.map { PlayerValue(it, nameOf(it), v[0].toDouble()) }, "${v[0]} جيم بنفس الطاولة، وطرف واحد فاز ${maxOf(oneSided, 100 - oneSided)}%")
            }
        }
        for ((id, v) in lose) {
            if (v[0] < CHEAT_MIN_GAMES * 2 || !keep(id, false)) continue
            val lossRate = v[1] * 100 / v[0]
            val leftover = v[2] / v[0]
            if (lossRate >= 85 && leftover >= 25) out += CheatSignal("lose", "يخسر هواية وإيده تبقى ثقيلة",
                listOf(PlayerValue(id, nameOf(id), lossRate.toDouble())), "${v[0]} جيم، خسر $lossRate%، ويبقى بإيده $leftover نقطة بالمعدل، وتنبيهات ${v[3]}")
        }
        return out.take(50)
    }

    /** The week's lines, as the report sends them: what moved most. */
    fun weekly(kpis: List<Kpi>): List<String> = kpis.filter { it.value > 0 || it.prev > 0 }.map { k ->
        if (k.prev <= 0) "${k.title}: ${fmt(k.value)} (جديد)"
        else ((k.value - k.prev) * 100 / k.prev).roundToInt().let { d -> "${k.title}: ${fmt(k.value)} (${if (d >= 0) "+" else ""}$d%)" }
    }

    fun fmt(v: Double): String = if (v == v.toLong().toDouble()) v.toLong().toString() else "%.1f".format(v)

    fun lines(raw: AnalyticsRaw, filter: AnalyticsFilter, keep: (String, Boolean) -> Boolean, regionOf: (String) -> String): List<PlayerLine> {
        val inRange = raw.tallies.filter { it.day in filter.from..filter.to }
        val opens = inRange.filter { it.what == Tallies.OPEN }.groupBy { it.player }.mapValues { r -> r.value.map { it.day }.toSet().size }
        val minutes = inRange.filter { it.what == Tallies.MINUTES }.groupBy { it.player }.mapValues { r -> r.value.sumOf { it.times } }
        val earned = inRange.filter { it.what == Tallies.EARNED && it.dim == "all" }.groupBy { it.player }.mapValues { r -> r.value.sumOf { it.times } }
        val spent = inRange.filter { it.what == Tallies.SPENT && it.dim == "all" }.groupBy { it.player }.mapValues { r -> r.value.sumOf { it.times } }
        val games = raw.games.filter { dayOf(it.endedAt) in filter.from..filter.to }.flatMap { it.seats.filterNotNull() }.groupingBy { it }.eachCount()
        val bots = raw.solos.filter { it.day in filter.from..filter.to }.groupBy { it.player }.mapValues { r -> r.value.sumOf { it.games } }
        val active = opens.keys + games.keys + bots.keys
        return raw.players.filter { (it.id in active || filter.who == "new") && keep(it.id, false) }.map { p ->
            PlayerLine(
                p.id, p.name, platformOf(p.appVersion), p.appVersion, regionOf(p.id), p.device,
                dayOf(p.firstSeen), dayOf(p.lastSeen), opens[p.id] ?: 0, games[p.id] ?: 0, bots[p.id] ?: 0,
                minutes[p.id] ?: 0, earned[p.id] ?: 0, spent[p.id] ?: 0, raw.wallets[p.id] ?: 0,
            )
        }.sortedByDescending { it.days * 1000 + it.games }.take(1000)
    }
}
