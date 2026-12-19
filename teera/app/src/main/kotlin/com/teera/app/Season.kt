package com.teera.app

/**
 * The winter season of 2026-27, in Baghdad time: from 20 December to 20 January, with
 * New Year's night in the middle. Kept as plain numbers so it can be tested anywhere.
 */
object WinterSeason {
    /** 20 Dec 2026 00:00 Baghdad. */
    const val STARTS = 1_797_714_000_000L
    /** 21 Jan 2027 00:00 Baghdad: the season is over. */
    const val ENDS = 1_800_478_800_000L
    /** 1 Jan 2027 00:00 Baghdad. */
    const val NEW_YEAR = 1_798_750_800_000L
    /** New Year's night: from 8 in the evening to 4 in the morning, Baghdad time. */
    const val NIGHT_FROM = 1_798_736_400_000L
    const val NIGHT_TO = 1_798_765_200_000L

    fun on(now: Long): Boolean = now in STARTS until ENDS
    fun newYearNight(now: Long): Boolean = now in NIGHT_FROM until NIGHT_TO

    /** Days, hours and minutes to midnight on New Year's Eve; all zero once it has come. */
    fun countdown(now: Long): Triple<Int, Int, Int> {
        val left = (NEW_YEAR - now).coerceAtLeast(0) / 60_000
        return Triple((left / (24 * 60)).toInt(), ((left / 60) % 24).toInt(), (left % 60).toInt())
    }
}

/** What this phone has done in the season, kept on it. */
data class SeasonProgress(val played: Int = 0, val won: Int = 0, val newYearNight: Boolean = false)

/** One stop on the road of rewards. */
data class RewardStop(val task: String, val reward: String, val done: Boolean)

/** The road of rewards, in order. Every reward on it is one the game really gives. */
fun rewardRoad(p: SeasonProgress): List<RewardStop> = listOf(
    RewardStop("العب لعبة", "ثلج على صورتك", p.played >= 1),
    RewardStop("اربح 10", "إطار الثلج", p.won >= 10),
    RewardStop("العب ليلة راس السنة", "إطار راس السنة", p.newYearNight),
    RewardStop("اربح 15", "لقب بطل الشتاء", p.won >= 15),
)

/**
 * Whether a finished game counts for this player: a game they sat in (not watched), and
 * whether their side came out on top (the side the points did not go to).
 */
fun seasonGame(view: com.teera.core.PlayerView): Pair<Boolean, Boolean>? {
    if (view.spectating) return null
    val ended = view.events.filterIsInstance<com.teera.core.GameEvent.GameEnded>().lastOrNull() ?: return null
    val winner = ended.result.winnerSeat ?: return true to false
    return true to (com.teera.core.teamOf(winner) == view.yourTeam)
}

/** Opens a skin after the ad is watched to the end; AdMob comes in its own phase. */
fun interface RewardedAds {
    fun show(onReward: () -> Unit)

    companion object {
        /** Until AdMob is wired in: the skin opens straight away. */
        val NotYet = RewardedAds { onReward -> onReward() }
    }
}
