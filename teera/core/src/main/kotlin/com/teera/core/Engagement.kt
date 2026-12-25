package com.teera.core

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/**
 * The reasons to come back, all set by the developer from the admin page (point J): the day's
 * dinars, three missions a day and the week's chest, freezes that keep a run of days, the
 * weekly league in groups, the road of stars and the season's pass. The server keeps each
 * player's progress; the app only shows it.
 */
@Serializable
data class Economy(
    /** Dinars for coming in, by the day of the run: day 1 the first, the last for every day after. */
    val dailyDinars: List<Int> = listOf(20, 25, 30, 35, 40, 50, 100),
    /** The missions to pick the day's from, and how many each day. */
    val missions: List<MissionDef> = DEFAULT_MISSIONS,
    val missionsPerDay: Int = 3,
    /** The week's chest: opens once this many missions are done in the week. */
    val chestNeeds: Int = 12,
    val chestDinars: Int = 400,
    /** A freeze keeps the run of days over one missed day; bought with dinars, a few at most. */
    val freezePrice: Int = 200,
    val freezeMax: Int = 2,
    /** A rewarded ad watched to its end pays this, so many times a day at the full reward. */
    val adDinars: Int = 100,
    val adsPerDay: Int = 8,
    /**
     * After the day's full ones, more ads at a smaller reward, step by step (Ali, 20 Dec: 50,
     * then 25). Each step: so many ads at so many dinars. Empty: no ads after the full ones.
     */
    val adLater: List<AdStep> = DEFAULT_AD_LATER,
    /** Dinars for winning a match with people. */
    val winDinars: Int = 30,
    /** League points: a game played, a match won, a mission done. */
    val xpGame: Int = 10,
    val xpWin: Int = 30,
    val xpMission: Int = 20,
    /** The weekly league: groups this big, so many go up and down, dinars by finishing place. */
    val leagueSize: Int = 30,
    val leagueUp: Int = 5,
    val leagueDown: Int = 5,
    val leaguePrizes: List<Int> = listOf(500, 300, 200),
    /** Stars for the road: a match won with people, a game won against the bots (by level). */
    val starsWin: Int = 10,
    val starsLoss: Int = 2,
    val starsBotWin: Map<String, Int> = mapOf("EASY" to 1, "NORMAL" to 2, "HARD" to 3),
    val road: List<RewardStep> = DEFAULT_ROAD,
    /** The season's free pass: its name, when it ends, and its steps by season points. */
    val season: String = "شتاء 2026",
    val seasonEnds: Long = 1_800_478_800_000L, // as WinterSeason.ENDS
    val pass: List<RewardStep> = DEFAULT_PASS,
    /**
     * «العب ويا ناس» (Ali, 20 Dec: "very important"): [freeMatchesPerDay] free a day, then each
     * one a full rewarded ad or this many dinars (0: always free). Friends' tables and the bots
     * are always free.
     */
    val matchPrice: Int = 100,
    val freeMatchesPerDay: Int = 1,
    /**
     * «ضاعف ربحك»: after a match won with people, a rewarded video the player chooses to watch
     * pays the match's dinars once more, within [DOUBLE_WIN_MINUTES], so many times a day at most.
     */
    val doubleWinOn: Boolean = true,
    val doubleWinPerDay: Int = 3,
)

/** [count] rewarded ads at [dinars] each, after the ones before them in the day. */
@Serializable
data class AdStep(val dinars: Int, val count: Int)

val DEFAULT_AD_LATER: List<AdStep> = listOf(AdStep(50, 4), AdStep(25, 4))

/** Where the day's rewarded ads stand after [watched] of them. */
data class AdRun(
    /** What the next ad pays; 0 once the day's ads are all used up. */
    val pays: Int,
    /** How many more ads pay [pays]. */
    val atThisPay: Int,
    /** What the ads after these pay; 0 when none come after them. */
    val thenPays: Int,
    /** Every ad still left today, at any reward. */
    val left: Int,
)

/** The day's rewarded ads as one ladder: the full ones, then [Economy.adLater], in order. */
fun Economy.adLadder(): List<AdStep> =
    (listOf(AdStep(adDinars, adsPerDay)) + adLater).filter { it.dinars > 0 && it.count > 0 }

/** Where the day's rewarded ads stand once [watched] were seen today. */
fun Economy.adRun(watched: Int): AdRun {
    val ladder = adLadder()
    var before = 0
    ladder.forEachIndexed { i, step ->
        val end = before + step.count
        if (watched < end) {
            val left = ladder.drop(i + 1).sumOf { it.count } + (end - watched)
            return AdRun(step.dinars, end - watched, ladder.getOrNull(i + 1)?.dinars ?: 0, left)
        }
        before = end
    }
    return AdRun(0, 0, 0, 0)
}

/** How long after a won match «ضاعف ربحك» can still be taken. */
const val DOUBLE_WIN_MINUTES = 15

/**
 * A mission: do [kind] [target] times in a day for [reward] dinars. Kinds: [MissionKind].
 */
@Serializable
data class MissionDef(val id: String, val kind: String, val target: Int, val reward: Int, val text: String)

object MissionKind {
    /** A game (a round) played to its end with people. */
    const val GAME = "game"
    /** A match won with people. */
    const val WIN = "win"
    /** A match played to its end with people. */
    const val MATCH = "match"
    /** A game played against the bots. */
    const val BOTS = "bots"
    /** A match won against the bots. */
    const val BOT_WIN = "botwin"
    /** A game finished by playing out the hand («طيرة»), with people. */
    const val TAIRA = "taira"
    /** A friend's link shared. */
    const val INVITE = "invite"
    /** A game watched from the side. */
    const val WATCH = "watch"
    /** A rewarded ad watched. */
    const val AD = "ad"
}

val DEFAULT_MISSIONS: List<MissionDef> = listOf(
    MissionDef("g3", MissionKind.GAME, 3, 40, "العب 3 جيمات ويا ناس"),
    MissionDef("g6", MissionKind.GAME, 6, 70, "العب 6 جيمات ويا ناس"),
    MissionDef("w1", MissionKind.WIN, 1, 60, "اربح مباراة ويا ناس"),
    MissionDef("m1", MissionKind.MATCH, 1, 50, "كمّل مباراة لآخرها"),
    MissionDef("b3", MissionKind.BOTS, 3, 30, "العب 3 جيمات ويا البوتات"),
    MissionDef("bw1", MissionKind.BOT_WIN, 1, 40, "اربح مباراة على البوتات"),
    MissionDef("t1", MissionKind.TAIRA, 1, 50, "طيّرها مرة وحدة"),
    MissionDef("i1", MissionKind.INVITE, 1, 30, "ابعث رابطك لصديق"),
    MissionDef("v1", MissionKind.WATCH, 1, 20, "تفرّج على طاولة"),
)

/** A step on the road or the pass: reached at [at] (stars or season points), gives dinars and/or a thing. */
@Serializable
data class RewardStep(val at: Int, val dinars: Int = 0, val item: String = "", val text: String = "")

val DEFAULT_ROAD: List<RewardStep> = listOf(
    RewardStep(20, dinars = 100, text = "100 دينار"),
    RewardStep(50, item = "frame:copper", text = "إطار نحاسي"),
    RewardStep(100, dinars = 200, text = "200 دينار"),
    RewardStep(160, item = "sticker:tea", text = "ستيكر الچاي"),
    RewardStep(250, item = "frame:silver", text = "إطار فضي"),
    RewardStep(350, dinars = 400, text = "400 دينار"),
    RewardStep(500, item = "frame:gold", text = "إطار ذهبي"),
    RewardStep(700, item = "sticker:crown", text = "ستيكر التاج"),
    RewardStep(1000, item = "frame:diamond", text = "إطار ألماس متحرك"),
)

val DEFAULT_PASS: List<RewardStep> = listOf(
    RewardStep(50, dinars = 50, text = "50 دينار"),
    RewardStep(150, item = "sticker:snowman", text = "ستيكر رجل الثلج"),
    RewardStep(300, dinars = 100, text = "100 دينار"),
    RewardStep(500, item = "frame:snow", text = "إطار الثلج"),
    RewardStep(800, dinars = 200, text = "200 دينار"),
    RewardStep(1200, item = "frame:fireworks", text = "إطار الألعاب النارية"),
)

/** The weekly league's tiers, lowest first. */
val LEAGUE_TIERS: List<String> = listOf("برونز", "فضة", "ذهب", "ياقوت", "ألماس")

/** Where a player stands, as the server sends it after any change. */
@Serializable
data class ProgressView(
    val missions: List<MissionView> = emptyList(),
    val weekDone: Int = 0,
    val chestNeeds: Int = 12,
    val chestDinars: Int = 0,
    val chestClaimed: Boolean = false,
    val freezes: Int = 0,
    val freezeMax: Int = 2,
    val freezePrice: Int = 200,
    /** Every rewarded ad still left today, at any reward. */
    val adsLeft: Int = 0,
    /** What the next rewarded ad pays. */
    val adDinars: Int = 0,
    /** How many of [adsLeft] pay [adDinars]; then [adThenDinars] each (0: none after them). */
    val adsAtThisPay: Int = 0,
    val adThenDinars: Int = 0,
    val stars: Int = 0,
    val road: List<StepView> = emptyList(),
    val season: String = "",
    val seasonEnds: Long = 0,
    val seasonXp: Int = 0,
    val pass: List<StepView> = emptyList(),
    val league: LeagueView = LeagueView(),
    /** «ضاعف ربحك»: the dinars a video would pay now for the match just won; 0 none. */
    val doubleWin: Int = 0,
)

@Serializable
data class MissionView(val id: String, val text: String, val count: Int, val target: Int, val reward: Int, val claimed: Boolean) {
    val done: Boolean get() = count >= target
}

@Serializable
data class StepView(val at: Int, val text: String, val claimed: Boolean)

@Serializable
data class LeagueView(
    val tier: Int = 0,
    val xp: Int = 0,
    val rank: Int = 0,
    /** The group, best first. */
    val rows: List<LeagueRow> = emptyList(),
    val up: Int = 5,
    val down: Int = 5,
    /** When the week ends (Baghdad, Friday midnight), for the countdown. */
    val endsAt: Long = 0,
    /** Last week's ending, said once: «طلعت لـ فضة» and the dinars it gave. */
    val note: String = "",
)

@Serializable
data class LeagueRow(val playerId: String, val name: String, val avatar: String, val xp: Int)

/**
 * The player's own say over notifications (point 14): which kinds come, in which hours of
 * the day (Baghdad time), and how many nudges a day at most. Turns and invitations from
 * people waiting at a table come whatever the hour, unless switched off.
 */
@Serializable
data class NotifyPrefs(
    /** Kinds switched off ([NotifyKind]). */
    val off: Set<String> = emptySet(),
    /** Blocks of the day nudges may come in ([DayBlock] ids). */
    val blocks: Set<String> = DayBlock.DEFAULT,
    /** Nudges a day at most (reminders, missions, «تعال العب», friends). */
    val cap: Int = 3,
    /** The player set the hours and the cap themselves; until then the page's default holds ([NotifyDefault]). */
    val chosen: Boolean = false,
) {
    fun allows(kind: String): Boolean = kind !in off

    /**
     * Whether the hours and the cap are the player's own. An app from before [chosen] sent the
     * old default when nobody had touched it, so that one counts as not chosen too.
     */
    fun ownHours(): Boolean = chosen || cap != 3 || (blocks != DayBlock.DEFAULT && blocks != DayBlock.OLD_DEFAULT)

    /** What holds for this player: their own hours and cap, or the page's default until they set any. */
    fun withDefault(default: NotifyDefault): NotifyPrefs =
        if (ownHours()) this else copy(blocks = default.blocks, cap = default.cap)
}

/**
 * The hours and the day's cap of every player who has not set their own, from the admin page
 * (AppConfig.notifyDefault). Out of the box: all day, morning to midnight, three a day.
 */
@Serializable
data class NotifyDefault(
    val blocks: Set<String> = DayBlock.DEFAULT,
    val cap: Int = 3,
)

object NotifyKind {
    const val TURN = "turn"
    const val INVITE = "invite"
    const val ROOM = "room"
    const val MATCH = "match"
    const val REMINDER = "reminder"
    const val MISSIONS = "missions"
    const val FRIEND = "friend"

    /** What the player can switch, with its words. */
    val CHOICES: List<Pair<String, String>> = listOf(
        TURN to "دورك باللعب",
        INVITE to "عزايم الأصدقاء",
        MATCH to "«تعال العب» من ناس يدورون رابع",
        MISSIONS to "المهام والسلسلة والدوري",
        FRIEND to "صديقك صار أونلاين",
        REMINDER to "تذكير «يلا نلعب»",
    )

    /** Nudges: kept to the player's hours and the day's cap. The others are people at a table. */
    val NUDGES: Set<String> = setOf(MATCH, REMINDER, MISSIONS, FRIEND)
}

/** The day in blocks, Baghdad time, for when nudges may come. */
object DayBlock {
    val ALL: List<Triple<String, String, IntRange>> = listOf(
        Triple("morning", "الصبح 6–12", 6 until 12),
        Triple("noon", "الظهر 12–4", 12 until 16),
        Triple("asr", "العصر 4–8", 16 until 20),
        Triple("evening", "الليل 8–12", 20 until 24),
        Triple("late", "بعد نص الليل", 0 until 6),
    )
    /** All day, morning to midnight: reminders come at any time of the day unless the player chose fewer hours. */
    val DEFAULT: Set<String> = setOf("morning", "noon", "asr", "evening")

    /** The evening only, after the afternoon prayer to midnight: the player's own choice («بس بالمسا»). */
    val EVENING: Set<String> = setOf("asr", "evening")

    /** What the apps kept as the default before 3.0's all-day default. */
    internal val OLD_DEFAULT: Set<String> = setOf("noon", "asr", "evening")

    fun of(hour: Int): String = ALL.firstOrNull { hour in it.third }?.first ?: "late"

    /**
     * The blocks a day's «يلا نلعب» reminders go in, for a player allowing [blocks] and [cap] a
     * day: spread over the day, from the first block to the last (all day, three a day: the
     * morning, after the afternoon prayer, the night). One a day goes at night when allowed.
     */
    fun spread(blocks: Set<String>, cap: Int): List<String> {
        val open = ALL.map { it.first }.filter { it in blocks }
        val n = open.size
        return when {
            n == 0 || cap <= 0 -> emptyList()
            cap >= n -> open
            cap == 1 -> listOf(if ("evening" in open) "evening" else open.last())
            else -> (0 until cap).map { open[(it * (n - 1).toDouble() / (cap - 1)).roundToInt()] }.distinct()
        }
    }
}
