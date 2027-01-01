package com.teera.room

import com.teera.core.AppConfig
import com.teera.core.DEFAULT_INSIGHT_PRICE
import com.teera.core.INSIGHT_ITEM
import com.teera.core.InsightAnswer
import com.teera.core.InsightCounts
import com.teera.core.InsightMath
import com.teera.core.InsightReport
import com.teera.core.InsightReports
import com.teera.core.MonthCard
import com.teera.core.Skill
import com.teera.core.teamOf
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/**
 * «تحليل لعبك» on the server: every player's counts (online games from the books, games
 * against the bots from what the phones sent), the crowd they are scored against, and the
 * answers to the app and to the admin page.
 */
object Insights {
    /** How far back the analysis reads. */
    const val DAYS = 365L
    private const val CROWD_MS = 15 * 60_000L

    @Volatile private var crowdAt = 0L
    @Volatile private var crowd: List<Map<Skill, Double>> = emptyList()
    @Volatile private var crowdCounts: Map<String, InsightCounts> = emptyMap()
    private val names = ConcurrentHashMap<String, String>()

    fun priceOf(app: AppConfig): Int = app.price[INSIGHT_ITEM]?.takeIf { it > 0 } ?: DEFAULT_INSIGHT_PRICE

    private fun since(now: Long) = now - DAYS * 24 * 3600_000L

    /** Sums the online games' counts by player: a game counts for each person in it. */
    fun countOnline(games: List<InsightGame>, only: String? = null): Map<String, InsightCounts> {
        val out = HashMap<String, InsightCounts>()
        for (g in games) {
            g.seats.forEachIndexed { seat, id ->
                if (id == null || (only != null && id != only)) return@forEachIndexed
                val partner = g.seats.getOrNull((seat + 2) % 4)
                var c = InsightMath.ofGame(g.steps, g.result, seat, g.endedAt, partner)
                if (g.lastOfMatch && g.losingTeam != null) c += InsightCounts(matches = 1, matchWins = if (g.losingTeam != teamOf(seat)) 1 else 0)
                out[id] = (out[id] ?: InsightCounts()) + c
            }
        }
        return out
    }

    /** The emotes each player sent online, from the tallies. */
    fun emotesOf(tallies: List<RawTally>): Map<String, InsightCounts> =
        tallies.filter { it.what == Tallies.EMOTE }.groupBy { it.player }
            .mapValues { (_, rows) -> InsightCounts(emotes = rows.groupBy { it.dim }.mapValues { r -> r.value.sumOf { it.times }.toInt() }) }

    /** Everybody's counts and the crowd's raw values, read at most every quarter hour. */
    suspend fun crowd(records: Records, now: Long = System.currentTimeMillis()): Pair<Map<String, InsightCounts>, List<Map<Skill, Double>>> {
        if (now - crowdAt < CROWD_MS && crowdAt > 0) return crowdCounts to crowd
        val online = countOnline(records.insightGames(since(now)))
        val bots = records.soloInsights(GameClock.day(since(now)))
        val all = (online.keys + bots.keys).associateWith { (online[it] ?: InsightCounts()) + (bots[it] ?: InsightCounts()) }
        crowdCounts = all
        crowd = all.values.filter { it.games >= InsightReports.FOR_AVERAGE }.map { InsightReports.raw(it) }
        crowdAt = now
        return crowdCounts to crowd
    }

    fun rememberName(id: String, name: String) { if (id.isNotBlank() && name.isNotBlank()) names[id] = name }

    /** One player's report: online and bots apart (for «ضد الناس / ضد البوتات»), scored against the crowd. */
    suspend fun reportOf(records: Records, playerId: String, now: Long = System.currentTimeMillis()): Pair<InsightReport, InsightCounts> {
        val online = countOnline(records.insightGames(since(now), playerId), playerId)[playerId] ?: InsightCounts()
        val bots = records.soloInsights(GameClock.day(since(now)), playerId)[playerId] ?: InsightCounts()
        val emotes = emotesOf(records.playerTallies(playerId, GameClock.day(since(now))))[playerId] ?: InsightCounts()
        val (_, crowd) = crowd(records, now)
        val partnerNames = records.players(limit = 2000).associate { it.id to it.name }
        return InsightReports.of(online + emotes, bots, crowd, partnerNames + names) to (online + bots)
    }

    /** The month's free card, this calendar month (Baghdad). */
    suspend fun monthOf(records: Records, playerId: String, now: Long = System.currentTimeMillis()): MonthCard {
        val today = LocalDate.parse(GameClock.day(now))
        val first = today.withDayOfMonth(1)
        val start = first.atStartOfDay(GameClock.ZONE).toInstant().toEpochMilli()
        val online = countOnline(records.insightGames(start, playerId), playerId)[playerId] ?: InsightCounts()
        val bots = records.soloInsights(first.toString(), playerId)[playerId] ?: InsightCounts()
        val c = online + bots
        val top = online.partners.maxByOrNull { it.value.getOrElse(0) { 0 } }?.key
        val topName = top?.let { id -> names[id] ?: records.players(id, 1).firstOrNull()?.name }.orEmpty()
        return MonthCard(
            month = first.toString().take(7), games = c.games,
            winRate = if (c.games == 0) 0 else c.teamWins * 100 / c.games,
            matches = c.matches, xs = c.xs, teeras = c.teeras,
            favouriteEmote = c.emotes.maxByOrNull { it.value }?.key.orEmpty(), topPartner = topName,
        )
    }

    /** The answer to the app: the month's card always, the full analysis once it is opened. */
    suspend fun answer(records: Records, playerId: String, app: AppConfig): InsightAnswer {
        val wallet = records.wallet(playerId)
        val opened = wallet?.second?.contains(INSIGHT_ITEM) == true
        val off = !app.features.insight
        return InsightAnswer(
            opened = opened, price = priceOf(app), dinars = wallet?.first ?: 0,
            month = if (app.features.monthCard) runCatching { monthOf(records, playerId) }.getOrNull() else null,
            report = if (opened && !off) runCatching { reportOf(records, playerId).first }.getOrNull() else null,
            off = off,
        )
    }

    /** The settings every app has, for the answers sent out of the session's code. */
    @Volatile var app: () -> AppConfig = { AppConfig() }

    /** The phone's counts, if they could be true: a phone could send nonsense. */
    fun sane(counts: InsightCounts?): InsightCounts? = counts?.takeIf {
        !it.isEmpty && it.games in 0..200 && it.plays <= it.games * 14 + 14 && it.emotes.size <= 200
    }?.copy(partners = emptyMap())

    /** The phone's counts of its games against the bots, kept by the day they were played. */
    fun keepSolo(records: Records, playerId: String, startedAt: Long, counts: InsightCounts?) {
        val ok = sane(counts) ?: return
        records.saveSoloInsight(playerId, startedAt, GameClock.day(startedAt), ok)
        crowdAt = 0
    }
}
