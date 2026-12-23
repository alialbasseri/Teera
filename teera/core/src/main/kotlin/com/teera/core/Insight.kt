package com.teera.core

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * «تحليل لعبك»: what one player does at the table, counted from the games' own steps.
 *
 * Every number here only adds up, so the server can sum a player's online games, the phone
 * can sum its games against the bots and send the sum ([SoloGame.insight]), and both are
 * added together without ever sending a game's moves twice.
 */
@Serializable
data class InsightCounts(
    val games: Int = 0,
    /** Games this player's team won: they finished, declared, or carried fewer spots when it blocked. */
    val teamWins: Int = 0,
    val matches: Int = 0,
    val matchWins: Int = 0,
    /** Tiles this player put down, and the first three of each game's among them. */
    val plays: Int = 0,
    val earlyPlays: Int = 0,
    /** Of those first three, the heavy ones (8 spots or more). */
    val heavyEarly: Int = 0,
    /** The player after them was stuck right after their tile: a block. */
    val blocks: Int = 0,
    /** Being the one before a stuck player: gave them a tile, or played for them. */
    val gave: Int = 0,
    val playedFor: Int = 0,
    /** Games this player ended themselves: with an X, or a «طيرة». */
    val xs: Int = 0,
    val teeras: Int = 0,
    /** Spots left in their hand when someone else ended the game, and how many such games. */
    val leftover: Int = 0,
    val leftoverGames: Int = 0,
    /** Alerts upheld against their team, and the points they cost. */
    val alerts: Int = 0,
    val alertPoints: Int = 0,
    /** Their team's points from each game, summed and squared, for how steady they are. */
    val scored: Long = 0,
    val scoredSq: Long = 0,
    /** Games they opened, by the double ("6|6"): [games, wins]. */
    val openings: Map<String, List<Int>> = emptyMap(),
    /** Games by the hour they ended (Baghdad), and the wins among them. */
    val hourGames: List<Int> = emptyList(),
    val hourWins: List<Int> = emptyList(),
    /** Online partners by player id: [games, wins]. Empty for games against the bots. */
    val partners: Map<String, List<Int>> = emptyMap(),
    /** Sounds and stickers sent, by name. */
    val emotes: Map<String, Int> = emptyMap(),
) {
    operator fun plus(o: InsightCounts): InsightCounts = InsightCounts(
        games + o.games, teamWins + o.teamWins, matches + o.matches, matchWins + o.matchWins,
        plays + o.plays, earlyPlays + o.earlyPlays, heavyEarly + o.heavyEarly, blocks + o.blocks,
        gave + o.gave, playedFor + o.playedFor, xs + o.xs, teeras + o.teeras,
        leftover + o.leftover, leftoverGames + o.leftoverGames, alerts + o.alerts, alertPoints + o.alertPoints,
        scored + o.scored, scoredSq + o.scoredSq,
        mergePairs(openings, o.openings), addLists(hourGames, o.hourGames), addLists(hourWins, o.hourWins),
        mergePairs(partners, o.partners).let { all -> if (all.size <= MAX_PARTNERS) all else all.entries.sortedByDescending { it.value[0] }.take(MAX_PARTNERS).associate { it.key to it.value } },
        (emotes.keys + o.emotes.keys).associateWith { (emotes[it] ?: 0) + (o.emotes[it] ?: 0) },
    )

    val isEmpty: Boolean get() = games == 0 && emotes.isEmpty()

    companion object {
        const val MAX_PARTNERS = 40
        private fun addLists(a: List<Int>, b: List<Int>): List<Int> =
            if (a.isEmpty()) b else if (b.isEmpty()) a else List(maxOf(a.size, b.size)) { a.getOrElse(it) { 0 } + b.getOrElse(it) { 0 } }
        private fun mergePairs(a: Map<String, List<Int>>, b: Map<String, List<Int>>): Map<String, List<Int>> =
            if (a.isEmpty()) b else if (b.isEmpty()) a else (a.keys + b.keys).associateWith { addLists(a[it].orEmpty(), b[it].orEmpty()) }
    }
}

object InsightMath {
    /** A tile is heavy from this many spots. */
    const val HEAVY = 8
    /** The first this many of a player's tiles in a game count as "early". */
    const val EARLY = 3

    /** Baghdad is three hours ahead of UTC all year. */
    fun baghdadHour(millis: Long): Int = (((millis / 3_600_000L) + 3) % 24).toInt()

    fun key(d: Domino): String = "${d.high}|${d.low}"

    /**
     * One finished game, as the player in [seat] lived it. [partnerId] is the person across,
     * if a person; [endedAt] picks the hour.
     */
    fun ofGame(steps: List<GameEvent>, result: GameResult, seat: Int, endedAt: Long, partnerId: String? = null): InsightCounts {
        val team = teamOf(seat)
        val next = (seat + 1) % Pack.PLAYERS
        var plays = 0; var heavy = 0; var early = 0; var blocks = 0; var gave = 0; var playedFor = 0
        var alerts = 0; var alertPoints = 0
        var opened: Domino? = null
        var lastWasMine = false
        for (step in steps) {
            when (step) {
                is GameEvent.Opened -> if (step.seat == seat) { opened = step.domino; plays++; if (plays <= EARLY) { early++; if (step.domino.pips() >= HEAVY) heavy++ } ; lastWasMine = true } else lastWasMine = false
                is GameEvent.Played -> if (step.seat == seat) { plays++; if (plays <= EARLY) { early++; if (step.domino.pips() >= HEAVY) heavy++ }; lastWasMine = true } else lastWasMine = false
                is GameEvent.PlayedFor -> if (step.rescuer == seat) { playedFor++; lastWasMine = true } else lastWasMine = false
                is GameEvent.Gave -> if (step.from == seat) gave++
                is GameEvent.Stuck -> if (step.seat == next && step.rescuer == seat && lastWasMine) blocks++
                is GameEvent.AlertUpheld -> if (step.againstTeam == team) { alerts += step.count; alertPoints += step.penalty }
                else -> Unit
            }
        }
        val mine = result.scored.getOrElse(team) { 0 }
        val theirs = result.scored.getOrElse(1 - team) { 0 }
        val won = result.winnerSeat?.let { teamOf(it) == team } ?: (mine < theirs)
        val w = if (won) 1 else 0
        val hour = baghdadHour(endedAt)
        val finishedByMe = result.winnerSeat == seat
        return InsightCounts(
            games = 1, teamWins = w, plays = plays, earlyPlays = early, heavyEarly = heavy, blocks = blocks,
            gave = gave, playedFor = playedFor,
            xs = if (finishedByMe && result.end == GameEnd.X) 1 else 0,
            teeras = if (finishedByMe && result.end == GameEnd.TEERA) 1 else 0,
            leftover = if (finishedByMe) 0 else result.handPips.getOrElse(seat) { 0 },
            leftoverGames = if (finishedByMe) 0 else 1,
            alerts = alerts, alertPoints = alertPoints,
            scored = mine.toLong(), scoredSq = mine.toLong() * mine,
            openings = opened?.let { mapOf(key(it) to listOf(1, w)) }.orEmpty(),
            hourGames = List(24) { if (it == hour) 1 else 0 },
            hourWins = List(24) { if (it == hour) w else 0 },
            partners = partnerId?.takeIf { it.isNotBlank() }?.let { mapOf(it to listOf(1, w)) }.orEmpty(),
        )
    }

}

/**
 * Keeps one player's counts from a [Room]'s happenings: the phone runs one at the table of
 * bots, so its games reach the server already counted.
 */
class InsightTracker(private val playerId: String, private val clock: () -> Long) {
    var counts = InsightCounts()
        private set
    private var seat = -1

    fun take(happenings: List<Room.Happening>) {
        for (h in happenings) when (h) {
            is Room.Happening.MatchStarted -> seat = h.seats.firstOrNull { it.playerId == playerId }?.seat ?: -1
            is Room.Happening.GameFinished -> if (seat >= 0) counts += InsightMath.ofGame(h.steps, h.result, seat, clock())
            is Room.Happening.MatchFinished -> if (seat >= 0) counts += InsightCounts(matches = 1, matchWins = if (h.losingTeam != teamOf(seat)) 1 else 0)
        }
    }

    fun emote(name: String) { counts += InsightCounts(emotes = mapOf(name to 1)) }

    /** Hands over what was counted and starts again. */
    fun drain(): InsightCounts = counts.also { counts = InsightCounts() }
}

/** The six things the analysis scores, 0 to 100, with the words the player sees. */
enum class Skill(val title: String, val style: String, val tip: String) {
    BLOCK("السد", "السدّاد", "العب الحجر اللي يقفل على اللي بعدك، حتى ينحبس ويحتاجك"),
    SHED("التخفيف", "الحذِر", "طلّع الأحجار الثقيلة (8 وفوق) بأول الجيم، حتى ما تنحسب عليك إذا انقفل"),
    FINISH("الإنهاء", "القنّاص", "انتبه لفرصة الاكس أو «طيرة»، جيمات هواية تخلص بإيد غيرك"),
    HAND("إدارة الأحجار", "الحاسب", "لا تخلّي بإيدك مجموع كبير لآخر الجيم"),
    CLEAN("الانضباط", "النظيف", "ركّز بالقوانين، التنبيهات على فريقك تكلفكم نقاط"),
    STEADY("الثبات", "الثابت", "نتايجك تتقلب هواية، العب بنفس الهدوء بكل جيم"),
}

@Serializable
data class SkillScore(val skill: String, val title: String, val score: Int, val raw: Double, val average: Int = 50)

@Serializable
data class OpeningRow(val tile: String, val games: Int, val winRate: Int)

@Serializable
data class PartnerRow(val playerId: String, val name: String, val games: Int, val winRate: Int)

/** The analysis as the player (and, with more, the developer) reads it. */
@Serializable
data class InsightReport(
    val games: Int,
    val winRate: Int,
    val matches: Int,
    val matchWinRate: Int,
    val skills: List<SkillScore>,
    /** «السدّاد», or «المتوازن» when no skill stands out. */
    val style: String,
    val tips: List<String>,
    val bestOpening: OpeningRow? = null,
    val worstOpening: OpeningRow? = null,
    val openings: List<OpeningRow> = emptyList(),
    /** Win rate by part of the day: morning, afternoon, evening, night ([games, %]). */
    val dayParts: List<List<Int>> = emptyList(),
    val vsPeople: List<Int> = emptyList(),
    val vsBots: List<Int> = emptyList(),
    val partners: List<PartnerRow> = emptyList(),
    /** When the one before is stuck: share (%) of times they gave a tile rather than played for them. */
    val givesShare: Int = 0,
    val xs: Int = 0,
    val teeras: Int = 0,
    val favouriteEmote: String = "",
    /** Too few games to say much: the scores are a first look. */
    val early: Boolean = false,
)

object InsightReports {
    /** Fewer games than this and the report says it is a first look. */
    const val ENOUGH = 20
    /** A player counts in the averages from this many games. */
    const val FOR_AVERAGE = 10
    /** With fewer such players, scores use the fixed scale below instead of the others. */
    const val CROWD = 8

    /** Each skill's raw value, where bigger is better (lower-is-better ones are negated). */
    fun raw(c: InsightCounts): Map<Skill, Double> {
        val g = c.games.coerceAtLeast(1).toDouble()
        val mean = c.scored / g
        val variance = (c.scoredSq / g - mean * mean).coerceAtLeast(0.0)
        return mapOf(
            Skill.BLOCK to c.blocks * 100.0 / c.plays.coerceAtLeast(1),
            Skill.SHED to c.heavyEarly.toDouble() / c.earlyPlays.coerceAtLeast(1),
            Skill.FINISH to (c.xs + c.teeras) / g,
            Skill.HAND to -(c.leftover.toDouble() / c.leftoverGames.coerceAtLeast(1)),
            Skill.CLEAN to -(c.alerts / g),
            Skill.STEADY to -sqrt(variance),
        )
    }

    /** The fixed scale (raw value at 0 and at 100) used until enough players play. */
    private val SCALE = mapOf(
        Skill.BLOCK to (0.0 to 12.0),
        Skill.SHED to (0.15 to 0.7),
        Skill.FINISH to (0.05 to 0.4),
        Skill.HAND to (-28.0 to -4.0),
        Skill.CLEAN to (-0.3 to 0.0),
        Skill.STEADY to (-45.0 to -8.0),
    )

    fun score(skill: Skill, value: Double, crowd: List<Double>): Int =
        if (crowd.size >= CROWD) {
            val worse = crowd.count { it < value }
            val same = crowd.count { it == value }
            ((worse + same / 2.0) * 100 / crowd.size).roundToInt().coerceIn(0, 100)
        } else {
            val (lo, hi) = SCALE.getValue(skill)
            ((value - lo) * 100 / (hi - lo)).roundToInt().coerceIn(0, 100)
        }

    private fun pct(part: Int, whole: Int) = if (whole <= 0) 0 else (part * 100.0 / whole).roundToInt()

    /**
     * The report for [online] + [bots], scored against [crowd] (every counted player's raw
     * values). [names] turns partners' ids into names.
     */
    fun of(online: InsightCounts, bots: InsightCounts, crowd: List<Map<Skill, Double>>, names: Map<String, String> = emptyMap()): InsightReport {
        val c = online + bots
        val mine = raw(c)
        val skills = Skill.entries.map { s ->
            val others = crowd.mapNotNull { it[s] }
            val avg = if (others.size >= CROWD || others.isEmpty()) 50 else score(s, others.average(), emptyList())
            SkillScore(s.name, s.title, score(s, mine.getValue(s), others), mine.getValue(s), avg)
        }
        val sorted = skills.sortedByDescending { it.score }
        val style = if (sorted.first().score - sorted.last().score < 15) "المتوازن"
            else Skill.valueOf(sorted.first().skill).style
        val tips = skills.sortedBy { it.score }.take(3).map { Skill.valueOf(it.skill).tip }
        val openings = c.openings.entries.map { (k, v) -> OpeningRow(k, v.getOrElse(0) { 0 }, pct(v.getOrElse(1) { 0 }, v.getOrElse(0) { 0 })) }
            .sortedByDescending { it.games }
        val fair = openings.filter { it.games >= 3 }
        val parts = listOf(6..11, 12..16, 17..21, (22..23) + (0..5)).map { hours ->
            val g = hours.sumOf { c.hourGames.getOrElse(it) { 0 } }
            val w = hours.sumOf { c.hourWins.getOrElse(it) { 0 } }
            listOf(g, pct(w, g))
        }
        return InsightReport(
            games = c.games, winRate = pct(c.teamWins, c.games),
            matches = c.matches, matchWinRate = pct(c.matchWins, c.matches),
            skills = skills, style = style, tips = tips,
            bestOpening = fair.maxByOrNull { it.winRate }, worstOpening = fair.minByOrNull { it.winRate }.takeIf { fair.size > 1 },
            openings = openings,
            dayParts = parts,
            vsPeople = listOf(online.games, pct(online.teamWins, online.games)),
            vsBots = listOf(bots.games, pct(bots.teamWins, bots.games)),
            partners = online.partners.entries.sortedByDescending { it.value.getOrElse(0) { 0 } }.take(5).map { (id, v) ->
                PartnerRow(id, names[id] ?: "لاعب", v.getOrElse(0) { 0 }, pct(v.getOrElse(1) { 0 }, v.getOrElse(0) { 0 }))
            },
            givesShare = pct(c.gave, c.gave + c.playedFor),
            xs = c.xs, teeras = c.teeras,
            favouriteEmote = c.emotes.maxByOrNull { it.value }?.key.orEmpty(),
            early = c.games < ENOUGH,
        )
    }
}

/** «شهرك بطيرة»: the free card of the month, to share. */
@Serializable
data class MonthCard(
    val month: String,
    val games: Int,
    val winRate: Int,
    val matches: Int,
    val xs: Int,
    val teeras: Int,
    val favouriteEmote: String = "",
    val topPartner: String = "",
)

/** The answer to [ClientMessage.AskInsight]: the month's card always; the analysis once opened. */
@Serializable
data class InsightAnswer(
    val opened: Boolean,
    val price: Int,
    val dinars: Int,
    val month: MonthCard? = null,
    val report: InsightReport? = null,
    /** Shown when the analysis is switched off from the admin page. */
    val off: Boolean = false,
)

/** The store's name for the analysis, as [AppConfig.price] and the wallet's opened list know it. */
const val INSIGHT_ITEM = "INSIGHT"

/** About four and a half days of a keen player's dinars, until the developer sets a price. */
const val DEFAULT_INSIGHT_PRICE = 3500
