package com.teera.room

import com.teera.core.Economy
import com.teera.core.LEAGUE_TIERS
import com.teera.core.LeagueRow
import com.teera.core.LeagueView
import com.teera.core.MissionKind
import com.teera.core.MissionView
import com.teera.core.ProgressView
import com.teera.core.Protocol
import com.teera.core.RewardStep
import com.teera.core.StepView
import com.teera.core.adRun
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable

/*
 * The reasons to come back, kept by the server (a phone could say anything): the day's three
 * missions and the week's chest, freezes, the dinars for rewarded ads, the stars of the road,
 * the season's pass and the weekly league. Every number comes from the admin page (Economy).
 */

/** One player's progress, as kept in the books (JSON under "p:ID"). */
@Serializable
data class PlayerProgress(
    val day: String = "",
    val missions: List<String> = emptyList(),
    val counts: Map<String, Int> = emptyMap(),
    val claimed: Set<String> = emptySet(),
    val week: String = "",
    val weekDone: Int = 0,
    val chestClaimed: Boolean = false,
    val freezes: Int = 0,
    val adsDay: String = "",
    val ads: Int = 0,
    val stars: Int = 0,
    val road: Set<Int> = emptySet(),
    val season: String = "",
    val seasonXp: Int = 0,
    val pass: Set<Int> = emptySet(),
    /** The ticket's steps taken, by [com.teera.core.RewardStep.key] (the old ones by points stay in [pass]). */
    val passKeys: Set<String> = emptySet(),
    /** The season so far: games played, matches won (with people or the bots), won with people, «طيرة»s, days played, the special night. */
    val sPlayed: Int = 0,
    val sWon: Int = 0,
    val sPeople: Int = 0,
    val sTairas: Int = 0,
    val sDays: Int = 0,
    val sLastDay: String = "",
    val sNight: Boolean = false,
    /** The league: this player's tier, the week they last joined a group, and what to say once. */
    val tier: Int = 0,
    val leagueWeek: String = "",
    val leagueNote: String = "",
    /** «العب ويا ناس»: the day the free games were last counted, and how many were used that day. */
    val freeMatchDay: String = "",
    val freeMatches: Int = 0,
    /** The last day the app was opened, for the smart nudges. */
    val seen: String = "",
    /** «ضاعف ربحك»: when the last match with people was won, its dinars, and the day's doubles. */
    val winAt: Long = 0,
    val winDinars: Int = 0,
    val doubles: Int = 0,
)

/** A week's league: its groups by tier, each a list of players with their points. */
@Serializable
data class LeagueWeek(val groups: Map<Int, List<List<LeagueRow>>> = emptyMap())

/** Days and weeks in Baghdad's time, as the players live them. */
object GameClock {
    val ZONE: ZoneId = ZoneId.of("Asia/Baghdad")

    fun day(now: Long): String = Instant.ofEpochMilli(now).atZone(ZONE).toLocalDate().toString()

    /** The league's week, Saturday to Friday as weeks go in Iraq: "2026-W51". */
    fun week(now: Long): String {
        val date = Instant.ofEpochMilli(now).atZone(ZONE).toLocalDate().plusDays(2)
        return "%d-W%02d".format(date.get(IsoFields.WEEK_BASED_YEAR), date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR))
    }

    /** When this week's league ends: the coming Saturday's midnight. */
    fun weekEnds(now: Long): Long {
        val date = Instant.ofEpochMilli(now).atZone(ZONE).toLocalDate()
        return date.with(TemporalAdjusters.next(DayOfWeek.SATURDAY)).atStartOfDay(ZONE).toInstant().toEpochMilli()
    }
}

/** What happened that counts: a kind of [MissionKind] and how many. */
data class Deed(val kind: String, val times: Int = 1)

/** What counts for the season's ticket: games played, matches won, won with people, «طيرة»s. */
data class SeasonDeed(val played: Int = 0, val won: Int = 0, val people: Int = 0, val tairas: Int = 0) {
    fun isEmpty() = played <= 0 && won <= 0 && people <= 0 && tairas <= 0
}

/** The pure rules: given progress, a day and the developer's numbers, what follows. */
object ProgressRules {
    /** A new day, week or season starts what is kept for it afresh. */
    fun rolled(p: PlayerProgress, playerId: String, now: Long, e: Economy): PlayerProgress {
        var q = p
        val today = GameClock.day(now)
        if (q.day != today) q = q.copy(day = today, missions = pick(playerId, today, e), counts = emptyMap(), claimed = emptySet(), doubles = 0)
        val week = GameClock.week(now)
        if (q.week != week) q = q.copy(week = week, weekDone = 0, chestClaimed = false)
        if (q.season != e.season) q = q.copy(
            season = e.season, seasonXp = 0, pass = emptySet(), passKeys = emptySet(),
            sPlayed = 0, sWon = 0, sPeople = 0, sTairas = 0, sDays = 0, sLastDay = "", sNight = false,
        )
        if (q.adsDay != today) q = q.copy(adsDay = today, ads = 0)
        return q
    }

    /** «ضاعف ربحك»: the dinars a video would pay [now] for the match just won; 0 when none. */
    fun doubleWin(p: PlayerProgress, e: Economy, now: Long): Int = when {
        !e.doubleWinOn || p.winDinars <= 0 || p.doubles >= e.doubleWinPerDay -> 0
        now - p.winAt > com.teera.core.DOUBLE_WIN_MINUTES * 60_000L || now < p.winAt -> 0
        else -> p.winDinars
    }

    /** The day's missions: the same three all day for this player, different day to day. */
    fun pick(playerId: String, day: String, e: Economy): List<String> {
        val pool = e.missions.map { it.id }.distinct()
        if (pool.isEmpty()) return emptyList()
        val random = kotlin.random.Random((playerId + day).hashCode())
        return pool.shuffled(random).take(e.missionsPerDay.coerceIn(1, pool.size))
    }

    /** Counts [deed] toward the day's missions of its kind. */
    fun did(p: PlayerProgress, deed: Deed, e: Economy): PlayerProgress {
        val mine = e.missions.filter { it.id in p.missions && it.kind == deed.kind }
        if (mine.isEmpty()) return p
        val counts = p.counts.toMutableMap()
        for (m in mine) counts[m.id] = ((counts[m.id] ?: 0) + deed.times).coerceAtMost(m.target)
        return p.copy(counts = counts)
    }

    fun view(p: PlayerProgress, e: Economy, league: LeagueView): ProgressView = ProgressView(
        missions = p.missions.mapNotNull { id -> e.missions.firstOrNull { it.id == id } }.map { m ->
            MissionView(m.id, m.text, p.counts[m.id] ?: 0, m.target, m.reward, m.id in p.claimed)
        },
        weekDone = p.weekDone,
        chestNeeds = e.chestNeeds,
        chestDinars = e.chestDinars,
        chestClaimed = p.chestClaimed,
        freezes = p.freezes,
        freezeMax = e.freezeMax,
        freezePrice = e.freezePrice,
        adsLeft = e.adRun(p.ads).left,
        adDinars = e.adRun(p.ads).pays,
        adsAtThisPay = e.adRun(p.ads).atThisPay,
        adThenDinars = e.adRun(p.ads).thenPays,
        stars = p.stars,
        road = e.road.map { StepView(it.at, it.text, it.at in p.road, have = p.stars, words = "${it.at} ⭐", dinars = it.dinars, item = it.item) },
        season = e.season,
        seasonEnds = e.seasonEnds,
        seasonXp = p.seasonXp,
        pass = e.pass.map {
            StepView(
                it.at, it.text, taken(p, it), goal = it.goal, have = have(p, it.goal),
                words = com.teera.core.SeasonGoal.words(it.goal, it.at, e.nightName), dinars = it.dinars, item = it.item,
            )
        },
        starsWin = e.starsWin,
        starsLoss = e.starsLoss,
        starsBot = listOf("EASY", "NORMAL", "HARD").map { e.starsBotWin[it] ?: 1 },
        seasonStarts = e.seasonStarts,
        seasonPlayed = p.sPlayed,
        seasonWon = p.sWon,
        seasonDays = p.sDays,
        seasonNight = p.sNight,
        nightName = e.nightName,
        league = league,
    )

    /** How far [p] is toward a ticket step's [goal]. */
    fun have(p: PlayerProgress, goal: String): Int = when (goal) {
        com.teera.core.SeasonGoal.PLAY -> p.sPlayed
        com.teera.core.SeasonGoal.WIN -> p.sWon
        com.teera.core.SeasonGoal.PEOPLE -> p.sPeople
        com.teera.core.SeasonGoal.TAIRA -> p.sTairas
        com.teera.core.SeasonGoal.DAYS -> p.sDays
        com.teera.core.SeasonGoal.NIGHT -> if (p.sNight) 1 else 0
        else -> p.seasonXp
    }

    /** Was this ticket step taken: by its key, or (the old season-points steps) by its points. */
    fun taken(p: PlayerProgress, step: RewardStep): Boolean =
        step.key in p.passKeys || (step.goal.isEmpty() && step.at in p.pass)

    /**
     * The season's counts after [deed], when [now] is inside the season: a day played counts
     * once, and playing in the special night opens its step.
     */
    fun season(p: PlayerProgress, deed: SeasonDeed, now: Long, e: Economy): PlayerProgress {
        if (deed.isEmpty() || now < e.seasonStarts || now >= e.seasonEnds) return p
        val today = GameClock.day(now)
        val played = deed.played > 0 || deed.won > 0
        return p.copy(
            sPlayed = p.sPlayed + deed.played,
            sWon = p.sWon + deed.won,
            sPeople = p.sPeople + deed.people,
            sTairas = p.sTairas + deed.tairas,
            sDays = if (played && p.sLastDay != today) p.sDays + 1 else p.sDays,
            sLastDay = if (played) today else p.sLastDay,
            sNight = p.sNight || (played && now >= e.nightFrom && now < e.nightTo),
        )
    }

    /** The place a player finished at in a group, and where that takes them. */
    fun settle(tier: Int, rank: Int, size: Int, e: Economy): Pair<Int, String> {
        val top = LEAGUE_TIERS.size - 1
        val prize = e.leaguePrizes.getOrNull(rank - 1) ?: 0
        val prizeWords = if (prize > 0) " وأخذت $prize دينار" else ""
        return when {
            rank in 1..e.leagueUp && tier < top -> tier + 1 to "خلصت المركز $rank وطلعت لدوري ${LEAGUE_TIERS[tier + 1]}$prizeWords 🎉"
            // Only a group big enough to have a bottom sends anybody down.
            size > e.leagueUp + e.leagueDown && rank > size - e.leagueDown && tier > 0 ->
                tier - 1 to "نزلت لدوري ${LEAGUE_TIERS[tier - 1]}، هالأسبوع ترجع$prizeWords"
            else -> tier to "خلصت المركز $rank بدوري ${LEAGUE_TIERS[tier]}$prizeWords"
        }
    }
}

/**
 * Everyone's progress, kept in memory and written to the books after each change, with the
 * dinars and things given through the wallet. One lock: the changes are small and quick.
 */
class ProgressBook(private val records: Records, private val clock: () -> Long = System::currentTimeMillis) {
    private val lock = Mutex()
    private val players = HashMap<String, PlayerProgress>()
    private val weeks = HashMap<String, LeagueWeek>()

    private suspend fun load(id: String): PlayerProgress = players[id]
        ?: (records.loadBlob("p:$id")?.let { runCatching { Protocol.json.decodeFromString(PlayerProgress.serializer(), it) }.getOrNull() } ?: PlayerProgress())
            .also { players[id] = it }

    private fun keep(id: String, p: PlayerProgress) {
        players[id] = p
        records.saveBlob("p:$id", Protocol.json.encodeToString(PlayerProgress.serializer(), p))
    }

    private suspend fun week(id: String): LeagueWeek = weeks[id]
        ?: (records.loadBlob("league:$id")?.let { runCatching { Protocol.json.decodeFromString(LeagueWeek.serializer(), it) }.getOrNull() } ?: LeagueWeek())
            .also { weeks[id] = it }

    private fun keepWeek(id: String, w: LeagueWeek) {
        weeks[id] = w
        records.saveBlob("league:$id", Protocol.json.encodeToString(LeagueWeek.serializer(), w))
    }

    /** What the books hold for [id] now, as it is, for the public profile's numbers. */
    suspend fun peek(id: String): PlayerProgress = lock.withLock { load(id) }

    /** Where [id] stands now, with last week's ending settled first. */
    suspend fun view(id: String, e: Economy): ProgressView = lock.withLock {
        val p = current(id, e)
        ProgressRules.view(p, e, leagueOf(id, p, e)).copy(doubleWin = ProgressRules.doubleWin(p, e, clock()))
    }

    /** A match ended: won with people for [dinars], «ضاعف ربحك» may follow for a while; 0 ends any earlier one. */
    suspend fun won(id: String, dinars: Int, e: Economy) = lock.withLock {
        val p = current(id, e)
        if (dinars > 0 || p.winDinars > 0) keep(id, p.copy(winAt = clock(), winDinars = dinars))
    }

    /** «ضاعف ربحك» taken after its video: the match's dinars again, once; 0 when not due. */
    suspend fun doubleWin(id: String, e: Economy): Int = lock.withLock {
        val p = current(id, e)
        val got = ProgressRules.doubleWin(p, e, clock())
        if (got <= 0) return@withLock 0
        keep(id, ProgressRules.did(p.copy(winDinars = 0, doubles = p.doubles + 1), Deed(MissionKind.AD), e))
        records.addDinars(id, got)
        got
    }

    /** The app was opened today. */
    suspend fun seen(id: String, e: Economy) = lock.withLock {
        val p = current(id, e)
        if (p.seen != p.day) keep(id, p.copy(seen = p.day))
    }

    /** The last day [id] opened the app ("" never). */
    suspend fun seenDay(id: String): String = lock.withLock { load(id).seen }

    /** What was said once (last week's league) and is now said: it goes. */
    suspend fun takeNote(id: String): String = lock.withLock {
        val p = players[id] ?: return@withLock ""
        if (p.leagueNote.isEmpty()) "" else p.leagueNote.also { keep(id, p.copy(leagueNote = "")) }
    }

    private suspend fun current(id: String, e: Economy): PlayerProgress {
        val before = load(id)
        var p = ProgressRules.rolled(before, id, clock(), e)
        // A league week gone by: where this player finished, once.
        val thisWeek = GameClock.week(clock())
        if (p.leagueWeek.isNotEmpty() && p.leagueWeek != thisWeek) {
            val old = week(p.leagueWeek)
            val group = old.groups[p.tier]?.firstOrNull { g -> g.any { it.playerId == id } }
            if (group != null) {
                val ranked = group.sortedByDescending { it.xp }
                val rank = ranked.indexOfFirst { it.playerId == id } + 1
                val (tier, words) = ProgressRules.settle(p.tier, rank, ranked.size, e)
                e.leaguePrizes.getOrNull(rank - 1)?.takeIf { it > 0 }?.let { records.addDinars(id, it) }
                p = p.copy(tier = tier, leagueNote = words)
            }
            p = p.copy(leagueWeek = "")
        }
        if (p != before) keep(id, p)
        return p
    }

    private suspend fun leagueOf(id: String, p: PlayerProgress, e: Economy): LeagueView {
        val now = clock()
        val base = LeagueView(tier = p.tier, up = e.leagueUp, down = e.leagueDown, endsAt = GameClock.weekEnds(now), note = p.leagueNote)
        if (p.leagueWeek != GameClock.week(now)) return base
        val group = week(p.leagueWeek).groups[p.tier]?.firstOrNull { g -> g.any { it.playerId == id } } ?: return base
        val ranked = group.sortedByDescending { it.xp }
        val rank = ranked.indexOfFirst { it.playerId == id } + 1
        return base.copy(xp = ranked.getOrNull(rank - 1)?.xp ?: 0, rank = rank, rows = ranked)
    }

    /**
     * Counts what [id] did: missions, stars, season and league points. Answers true if
     * anything changed, so the app can be told.
     */
    suspend fun did(id: String, name: String, avatar: String, e: Economy, deeds: List<Deed>, stars: Int = 0, xp: Int = 0, season: SeasonDeed = SeasonDeed()): Boolean = lock.withLock {
        var p = current(id, e)
        val before = p
        for (deed in deeds) p = ProgressRules.did(p, deed, e)
        p = p.copy(stars = p.stars + stars, seasonXp = p.seasonXp + xp)
        p = ProgressRules.season(p, season, clock(), e)
        if (xp > 0) p = joinLeague(id, name, avatar, p, xp, e)
        if (p != before) keep(id, p)
        p != before
    }

    private suspend fun joinLeague(id: String, name: String, avatar: String, p: PlayerProgress, xp: Int, e: Economy): PlayerProgress {
        val weekId = GameClock.week(clock())
        val w = week(weekId)
        val tiers = w.groups.toMutableMap()
        val groups = tiers[p.tier].orEmpty().map { it.toMutableList() }.toMutableList()
        var at = groups.indexOfFirst { g -> g.any { it.playerId == id } }
        if (at < 0) {
            // Into the newest group of the tier that still has a chair, or a new one.
            at = groups.indexOfLast { it.size < e.leagueSize.coerceAtLeast(2) }
            if (at < 0) { groups += mutableListOf<LeagueRow>(); at = groups.size - 1 }
            groups[at] += LeagueRow(id, name.take(24), avatar.take(200), 0)
        }
        groups[at] = groups[at].map { if (it.playerId == id) it.copy(name = name.take(24), avatar = avatar.take(200), xp = it.xp + xp) else it }.toMutableList()
        tiers[p.tier] = groups
        keepWeek(weekId, w.copy(groups = tiers))
        return p.copy(leagueWeek = weekId)
    }

    /**
     * Takes a finished mission's dinars; the dinars given, or null. A mission done also counts
     * [Economy.xpMission] league and season points, as the league page tells the players.
     */
    suspend fun claimMission(id: String, missionId: String, e: Economy, name: String = "", avatar: String = ""): Int? = lock.withLock {
        val p = current(id, e)
        val m = e.missions.firstOrNull { it.id == missionId && it.id in p.missions } ?: return@withLock null
        if (m.id in p.claimed || (p.counts[m.id] ?: 0) < m.target) return@withLock null
        var done = p.copy(claimed = p.claimed + m.id, weekDone = p.weekDone + 1)
        if (e.xpMission > 0) done = joinLeague(id, name, avatar, done.copy(seasonXp = done.seasonXp + e.xpMission), e.xpMission, e)
        keep(id, done)
        records.addDinars(id, m.reward)
        m.reward
    }

    suspend fun claimChest(id: String, e: Economy): Int? = lock.withLock {
        val p = current(id, e)
        if (p.chestClaimed || p.weekDone < e.chestNeeds) return@withLock null
        keep(id, p.copy(chestClaimed = true))
        records.addDinars(id, e.chestDinars)
        e.chestDinars
    }

    /** A freeze bought: false when there is no room for another or too few dinars. */
    suspend fun buyFreeze(id: String, e: Economy): Boolean = lock.withLock {
        val p = current(id, e)
        if (p.freezes >= e.freezeMax) return@withLock false
        records.spendDinars(id, e.freezePrice) ?: return@withLock false
        keep(id, p.copy(freezes = p.freezes + 1))
        true
    }

    /** Uses up to [missed] freezes for days not come; the number used (all or none). */
    suspend fun useFreezes(id: String, missed: Int, e: Economy): Int = lock.withLock {
        val p = current(id, e)
        if (missed <= 0 || p.freezes < missed) return@withLock 0
        keep(id, p.copy(freezes = p.freezes - missed))
        missed
    }

    suspend fun freezes(id: String, e: Economy): Int = lock.withLock { current(id, e).freezes }

    /**
     * A step reached on the road ([pass] false) or the season's ticket, by its points and [goal]
     * (an app from before the ticket's goals sends none): what it gives, or null.
     */
    suspend fun claimStep(id: String, at: Int, pass: Boolean, e: Economy, goal: String = ""): RewardStep? = lock.withLock {
        val p = current(id, e)
        val step = (if (pass) e.pass.firstOrNull { it.at == at && it.goal == goal } else e.road.firstOrNull { it.at == at }) ?: return@withLock null
        val reached = if (pass) ProgressRules.have(p, step.goal) >= at && (clock() < e.seasonEnds) else p.stars >= at
        val taken = if (pass) ProgressRules.taken(p, step) else at in p.road
        if (!reached || taken) return@withLock null
        keep(id, if (pass) p.copy(passKeys = p.passKeys + step.key) else p.copy(road = p.road + at))
        if (step.dinars > 0) records.addDinars(id, step.dinars)
        if (step.item.isNotEmpty()) records.buyWithDinars(id, step.item, 0)
        step
    }

    /**
     * A rewarded ad watched: the dinars it pays (the full reward for the day's first ones, then
     * the smaller steps), or 0 once today's are all used up.
     */
    suspend fun adWatched(id: String, e: Economy): Int = lock.withLock {
        val p = current(id, e)
        val pays = e.adRun(p.ads).pays
        if (pays <= 0) return@withLock 0
        keep(id, ProgressRules.did(p.copy(ads = p.ads + 1), Deed(MissionKind.AD), e))
        records.addDinars(id, pays)
        pays
    }

    /** Where the day's rewarded ads stand now. */
    suspend fun adRun(id: String, e: Economy): com.teera.core.AdRun = lock.withLock { e.adRun(current(id, e).ads) }

    /** «العب ويا ناس» paid for by a rewarded ad: one of the day's ads. True when it may go. */
    suspend fun adMatch(id: String, e: Economy): Boolean = lock.withLock {
        val p = current(id, e)
        if (p.ads >= e.adsPerDay) return@withLock false
        keep(id, ProgressRules.did(p.copy(ads = p.ads + 1), Deed(MissionKind.AD), e))
        true
    }

    /** The day's full-reward ads still to watch: these may also pay for «العب ويا ناس». */
    suspend fun adsLeft(id: String, e: Economy): Int = lock.withLock { (e.adsPerDay - current(id, e).ads).coerceAtLeast(0) }

    /**
     * «العب ويا ناس»: [Economy.freeMatchesPerDay] free a day; after them it goes only when the
     * player chose to pay ([pay]) and has [Economy.matchPrice] dinars. True when it may go.
     */
    suspend fun payForMatch(id: String, e: Economy, pay: Boolean = false): Boolean = lock.withLock {
        if (e.matchPrice <= 0) return@withLock true
        val p = current(id, e)
        val used = if (p.freeMatchDay == p.day) p.freeMatches.coerceAtLeast(1) else 0
        if (used < e.freeMatchesPerDay) { keep(id, p.copy(freeMatchDay = p.day, freeMatches = used + 1)); return@withLock true }
        pay && records.spendDinars(id, e.matchPrice) != null
    }

    /** The day's free games of «العب ويا ناس» still to play. */
    suspend fun freeMatchesLeft(id: String, e: Economy): Int = lock.withLock {
        if (e.matchPrice <= 0) return@withLock Int.MAX_VALUE
        val p = current(id, e)
        val used = if (p.freeMatchDay == p.day) p.freeMatches.coerceAtLeast(1) else 0
        (e.freeMatchesPerDay - used).coerceAtLeast(0)
    }
}

/** What a finished game or match at a table with people earns each person at it. */
internal suspend fun countHappening(
    book: ProgressBook,
    registry: RoomRegistry,
    records: Records,
    e: Economy,
    seats: List<com.teera.core.Seat>,
    happening: com.teera.core.Room.Happening,
) {
    val people = seats.filter { !it.isBot }
    if (people.isEmpty()) return
    // Missions «ويا ناس» need somebody else at the table, not only bots.
    val withPeople = people.size >= 2
    for (seat in people) {
        val deeds = ArrayList<Deed>()
        var stars = 0
        var xp = 0
        var dinars = 0
        // The season's ticket counts every game at a table, with people or the bots beside them.
        var season = SeasonDeed()
        when (happening) {
            is com.teera.core.Room.Happening.GameFinished -> {
                xp = e.xpGame
                if (withPeople) deeds += Deed(MissionKind.GAME)
                val teera = happening.result.end == com.teera.core.GameEnd.TEERA && happening.result.winnerSeat == seat.seat
                if (withPeople && teera) deeds += Deed(MissionKind.TAIRA)
                season = SeasonDeed(played = 1, tairas = if (teera) 1 else 0)
            }
            is com.teera.core.Room.Happening.MatchFinished -> {
                val won = com.teera.core.teamOf(seat.seat) != happening.losingTeam
                deeds += Deed(MissionKind.MATCH)
                if (won && withPeople) { deeds += Deed(MissionKind.WIN); dinars = e.winDinars }
                if (withPeople) stars = if (won) e.starsWin else e.starsLoss
                xp = if (won) e.xpWin else 0
                if (won) season = SeasonDeed(won = 1, people = if (withPeople) 1 else 0)
            }
            else -> {}
        }
        val changed = book.did(seat.playerId, seat.name, seat.avatar, e, deeds, stars = stars, xp = xp, season = season)
        if (dinars > 0) records.addDinars(seat.playerId, dinars)
        if (happening is com.teera.core.Room.Happening.MatchFinished) book.won(seat.playerId, dinars, e)
        if (changed || dinars > 0) tellProgress(book, registry, records, seat.playerId, e, wallet = dinars > 0)
    }
}

/** Sends [id] where they stand now, on every open app of theirs (and the wallet when it changed). */
internal suspend fun tellProgress(book: ProgressBook, registry: RoomRegistry, records: Records, id: String, e: Economy, wallet: Boolean = false, note: String = "") {
    val sessions = registry.online[id]?.sessions?.toList().orEmpty()
    if (sessions.isEmpty()) return
    val message = com.teera.core.ServerMessage.Progress(book.view(id, e), note)
    val money = if (wallet) records.wallet(id)?.let { registry.opened[id] = it.second.toSet(); com.teera.core.ServerMessage.Wallet(it.first, it.second) } else null
    for (s in sessions) {
        s.trySend(message)
        money?.let { s.trySend(it) }
    }
}

/** A rewarded ad watched to its end: pay it (the day's ladder) and tell the player's open apps. */
internal suspend fun payAdWatched(book: ProgressBook, registry: RoomRegistry, records: Records, id: String, e: Economy) {
    val got = book.adWatched(id, e)
    tellProgress(book, registry, records, id, e, wallet = true, note = adNote(got, book.adRun(id, e)))
}

/**
 * What the player reads after a rewarded ad: what it paid and what the next ones pay, or that
 * the day's are used up.
 */
fun adNote(got: Int, next: com.teera.core.AdRun): String = when {
    got <= 0 -> "خلصت إعلانات اليوم، ترجع باچر"
    next.pays <= 0 -> "أخذت $got دينار 🪙 · هذا آخر إعلان اليوم"
    next.pays < got -> "أخذت $got دينار 🪙 · الإعلانات الجاية بـ${next.pays}"
    else -> "أخذت $got دينار 🪙"
}

/** The day's dinars for the [streak]th day running. */
fun dailyDinars(streak: Int, e: Economy): Int =
    if (e.dailyDinars.isEmpty() || streak <= 0) 0 else e.dailyDinars[(streak - 1).coerceAtMost(e.dailyDinars.size - 1)]
