package com.teera.core

import kotlin.random.Random
import kotlinx.serialization.Serializable

/** What a phone keeps about the ads it showed, to place the next one (point 16). */
@Serializable
data class AdMemory(
    /** The day these counts are for (the phone's own calendar, yyyy-mm-dd). */
    val day: String = "",
    val shownToday: Int = 0,
    /** Each of the game's own ads shown today, by id. */
    val seenToday: Map<String, Int> = emptyMap(),
    val lastShownAt: Long = 0,
    val lastId: String = "",
    /** Games ended since the last ad, games ended ever, and games this sitting. */
    val gamesSince: Int = 0,
    val gamesEver: Int = 0,
    val gamesThisSitting: Int = 0,
    /** Ads closed the moment they could be, lately (0 to 5): the more, the rarer the next. */
    val quickCloses: Int = 0,
    /** The design of each campaign shown last ([HouseAd.group] to its id), so its designs take turns (item 26). */
    val lastOf: Map<String, String> = emptyMap(),
)

/**
 * Where and when an ad goes. Never in the middle of a game: only between games and on cards.
 * The rules come from the admin page ([AdRules]); with [AdRules.smart] on, a player who keeps
 * closing ads at once sees fewer, the end of a match is preferred to a game in its middle, and
 * nobody sees one in the first games of a sitting or of their life with the game.
 */
object AdPlanner {
    /** A new day starts the day's counts again. */
    fun today(m: AdMemory, day: String): AdMemory =
        if (m.day == day) m else m.copy(day = day, shownToday = 0, seenToday = emptyMap())

    /** The app opened again: a new sitting. */
    fun newSitting(m: AdMemory): AdMemory = m.copy(gamesThisSitting = 0)

    fun gameEnded(m: AdMemory): AdMemory =
        m.copy(gamesSince = m.gamesSince + 1, gamesEver = m.gamesEver + 1, gamesThisSitting = m.gamesThisSitting + 1)

    /** Games between ads for this player now. */
    fun gap(rules: AdRules, m: AdMemory, matchOver: Boolean): Int {
        var games = rules.everyGames
        if (rules.smart) {
            games += when {
                m.quickCloses >= 4 -> 3
                m.quickCloses >= 2 -> 1
                else -> 0
            }
            if (matchOver) games -= 1 else games += 1
        }
        return games.coerceAtLeast(1)
    }

    /** Whether an ad should come now, as the next game is asked for. */
    fun due(rules: AdRules, m: AdMemory, now: Long, matchOver: Boolean): Boolean {
        if (rules.maxPerDay <= 0 || m.shownToday >= rules.maxPerDay) return false
        if (m.gamesEver < rules.freshGames) return false
        if (m.gamesThisSitting <= rules.sittingGames) return false
        val minutes = rules.minGapMinutes * (if (rules.smart && m.quickCloses >= 2) 2 else 1)
        if (m.lastShownAt > 0 && now - m.lastShownAt < minutes * 60_000L) return false
        return m.gamesSince >= gap(rules, m, matchOver)
    }

    /**
     * Whether this between-games ad tries Google's first ([AdRules.googleShare] out of 100) or
     * the game's own first; the other is the fallback.
     */
    fun googleFirst(rules: AdRules, random: Random = Random): Boolean = when {
        rules.googleShare >= 100 -> true
        rules.googleShare <= 0 -> false
        else -> random.nextInt(100) < rules.googleShare
    }

    fun shown(m: AdMemory, id: String, now: Long, group: String = ""): AdMemory = m.copy(
        shownToday = m.shownToday + 1,
        seenToday = m.seenToday + (id to (m.seenToday[id] ?: 0) + 1),
        lastShownAt = now, lastId = id, gamesSince = 0,
        lastOf = if (group.isEmpty()) m.lastOf else (m.lastOf + (group to id)).entries.toList().takeLast(12).associate { it.key to it.value },
    )

    /** The player closed it as soon as they could ([quick]), or watched it to its end. */
    fun closed(m: AdMemory, quick: Boolean): AdMemory =
        m.copy(quickCloses = if (quick) (m.quickCloses + 1).coerceAtMost(5) else (m.quickCloses - 1).coerceAtLeast(0))

    /**
     * One of the game's own ads for [spot], picked by weight among those live for this platform
     * and under their own day's limit. They take turns two ways (item 26): the campaign shown
     * last weighs less, so Silencer and TechVision alternate, and inside a campaign the design
     * shown last weighs half, so its designs rotate rather than one showing every time.
     */
    fun pick(
        ads: List<HouseAd>, platform: String, spot: String, now: Long, m: AdMemory, random: Random = Random,
        boost: Map<String, Float> = emptyMap(),
    ): HouseAd? {
        val live = ads.filter { it.liveAt(now, platform, spot) && (it.perDay == 0 || (m.seenToday[it.id] ?: 0) < it.perDay) }
        if (live.isEmpty()) return null
        val lastGroup = ads.firstOrNull { it.id == m.lastId }?.group
        val groups = live.map { it.group }.toSet()
        val weights = live.map { ad ->
            var w = ad.weight.toDouble() * (boost[ad.id] ?: 1f).coerceIn(0.5f, 2f)
            if (ad.id == m.lastId && live.size > 1) w /= 2.0
            if (groups.size > 1 && ad.group == lastGroup) w *= 0.6
            val designs = live.count { it.group == ad.group }
            if (designs > 1 && m.lastOf[ad.group] == ad.id) w /= 2.0
            w
        }
        var roll = random.nextDouble() * weights.sum()
        live.forEachIndexed { i, ad -> roll -= weights[i]; if (roll <= 0) return ad }
        return live.last()
    }

    /**
     * The video for «شوف إعلان» (dinars) when Google's has none: one of the game's own videos
     * live on this platform, wherever it is placed; null when there is none for it.
     */
    fun pickVideo(ads: List<HouseAd>, platform: String, now: Long, m: AdMemory, random: Random = Random, boost: Map<String, Float> = emptyMap()): HouseAd? {
        val videos = ads.filter { HouseKinds.isVideo(it.kind) }
            .map { if (it.spots.contains(AdSpot.BETWEEN)) it else it.copy(spots = it.spots + AdSpot.BETWEEN) }
        return pick(videos, platform, AdSpot.BETWEEN, now, m.copy(seenToday = emptyMap()), random, boost)
    }

    /**
     * Item 26: each design's boost from the developer's counts (taps on "house:ID|seen" and
     * "house:ID|click"): against the other designs of its campaign, a design tapped twice as
     * often is picked about twice as often, within 0.5 and 2. A design seen fewer than
     * [minSeen] times keeps 1, so a new one gets its chance before it is judged.
     */
    fun boosts(ads: List<HouseAd>, seen: Map<String, Long>, clicks: Map<String, Long>, minSeen: Long = 150): Map<String, Float> {
        val out = HashMap<String, Float>()
        ads.groupBy { it.group }.forEach { (_, designs) ->
            val judged = designs.filter { (seen[it.id] ?: 0) >= minSeen }
            if (judged.size < 2) return@forEach
            val allSeen = judged.sumOf { seen[it.id] ?: 0 }.toDouble()
            val allClicks = judged.sumOf { clicks[it.id] ?: 0 }.toDouble()
            val average = (allClicks + 1) / (allSeen + 100)
            judged.forEach { ad ->
                val rate = ((clicks[ad.id] ?: 0) + 1.0) / ((seen[ad.id] ?: 0) + 100.0)
                val b = (rate / average).coerceIn(0.5, 2.0).toFloat()
                if (kotlin.math.abs(b - 1f) >= 0.05f) out[ad.id] = (kotlin.math.round(b * 100) / 100f)
            }
        }
        return out
    }
}
