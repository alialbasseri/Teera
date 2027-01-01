package com.teera.core

import kotlinx.serialization.Serializable

/**
 * Item 28: what the app last knew of the player, kept on the phone for the home-screen
 * widget, which draws itself with the app closed. Times are milliseconds since 1970; days
 * are counted in Baghdad time, as the server counts the run of days (Progress.ZONE).
 */
@Serializable
data class WidgetState(
    /** The run of days and the longest ever, from the day's visit. */
    val streak: Int = 0,
    val best: Int = 0,
    /** The Baghdad day of the last visit the server counted (-1: none yet). */
    val visitDay: Long = -1,
    /** Freezes left to keep the run over a missed day. */
    val freezes: Int = 0,
    /** Dinars waiting for the next visit. */
    val nextDinars: Int = 0,
    /** The last match won, and its dinars. */
    val winAt: Long = 0,
    val winDinars: Int = 0,
    /** Cups this week, and the last cup won (the week's cup or a tournament). */
    val cups: Int = 0,
    val cupAt: Long = 0,
    val cupName: String = "",
    val cupDinars: Int = 0,
    /** Friends seen online, and when. */
    val online: List<WidgetPal> = emptyList(),
    val onlineAt: Long = 0,
    /** The player's friends, for the friend's widget. */
    val pals: List<WidgetPal> = emptyList(),
    /** The admin page's rules, as last heard. */
    val rules: WidgetRules = WidgetRules(),
)

/** A friend as the widget shows them: name, picture ("p:3"), run of days and when last seen online. */
@Serializable
data class WidgetPal(val id: String, val name: String, val avatar: String = "", val streak: Int = 0, val seenAt: Long = 0, val playedDay: Long = -1)

object BaghdadTime {
    private const val OFFSET_MINUTES = 180L

    /** The Baghdad day number (days since 1970) at [millis]. */
    fun day(millis: Long): Long = (millis / 60_000L + OFFSET_MINUTES).floorDiv(1440L)

    /** Minutes since Baghdad's midnight at [millis]. */
    fun minute(millis: Long): Int = (millis / 60_000L + OFFSET_MINUTES).mod(1440L).toInt()

    /** The time (millis) at Baghdad [minute] of Baghdad [day]. */
    fun at(day: Long, minute: Int): Long = (day * 1440L + minute - OFFSET_MINUTES) * 60_000L

    /** MM-DD in Baghdad at [millis], for the icon's seasons. */
    fun monthDay(millis: Long): String {
        // Civil date from a day number (Howard Hinnant's days_from_civil, inverted).
        val z = day(millis) + 719468
        val era = z.floorDiv(146097L)
        val doe = z - era * 146097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = if (mp < 10) mp + 3 else mp - 9
        return "${m.toString().padStart(2, '0')}-${d.toString().padStart(2, '0')}"
    }
}

/** How the player stands for the widget at a moment (the faces, in the app's WidgetArt.kt). */
enum class WidgetFace { READY, PLAYED, EVENING, LAST_HOUR, FROZEN, LOST, WON, CUP, FRIENDS, GIFT }

/** The face, the numbers it shows, and when it next changes by itself. */
data class WidgetMoment(
    val face: WidgetFace,
    val streak: Int,
    /** Hours and minutes left to midnight (Baghdad). */
    val hoursLeft: Int,
    val minutesLeft: Int,
    /** The last seven days, oldest first, today last: true visited, false missed, null today not yet. */
    val week: List<Boolean?>,
    val dinars: Int,
    val cups: Int,
    val cupName: String,
    val friends: List<WidgetPal>,
    /** The next visit's day number (for «اليوم 5»). */
    val day: Int,
    /** When the face or its numbers change with nothing new heard: the widget redraws then. */
    val nextChange: Long,
    /** Midnight (Baghdad) tonight, for a live countdown. */
    val midnight: Long,
)

/**
 * Item 28's moods, the same on every phone. A visit today: a cup or a win just now, friends
 * online, else «محفوظة». No visit yet: a missed day the freezes cover, a run broken, the
 * evening and the last hour as midnight comes, the gift for the visit, or the table ready.
 */
fun widgetMoment(s: WidgetState, now: Long): WidgetMoment {
    val r = s.rules
    val today = BaghdadTime.day(now)
    val minute = BaghdadTime.minute(now)
    val midnight = BaghdadTime.at(today + 1, 0)
    val left = 1440 - minute
    val visited = s.visitDay == today
    val missed = if (s.visitDay < 0) 0L else today - s.visitDay - 1
    val friendsFresh = r.friendsFace && s.online.isNotEmpty() && now - s.onlineAt in 0 until r.friendsMinutes * 60_000L
    val winFresh = r.winFace && s.winAt > 0 && now - s.winAt in 0 until r.winHours * 3_600_000L
    val cupFresh = r.winFace && s.cupAt > 0 && now - s.cupAt in 0 until r.winHours * 3_600_000L
    val evening = r.eveningHour * 60
    val last = 1440 - r.lastMinutes
    // A run broken: the days missed are more than the freezes left (and there was a run to lose).
    val lost = !visited && s.streak >= 2 && missed > s.freezes
    val frozen = !visited && !lost && missed >= 1 && s.streak >= 1
    val face = when {
        visited && cupFresh -> WidgetFace.CUP
        visited && winFresh -> WidgetFace.WON
        friendsFresh && (visited || minute < evening) -> WidgetFace.FRIENDS
        visited -> WidgetFace.PLAYED
        lost -> WidgetFace.LOST
        frozen -> WidgetFace.FROZEN
        s.streak >= 1 && minute >= last -> WidgetFace.LAST_HOUR
        s.streak >= 1 && minute >= evening -> WidgetFace.EVENING
        r.giftFace && s.nextDinars > 0 -> WidgetFace.GIFT
        else -> WidgetFace.READY
    }
    // The next moment the picture changes by the clock alone.
    val candidates = mutableListOf(midnight)
    if (!visited) {
        if (minute < evening) candidates += BaghdadTime.at(today, evening)
        if (minute < last) candidates += BaghdadTime.at(today, last)
        // Through the evening the hours left are redrawn each hour; in the last hour, each minute.
        if (face == WidgetFace.EVENING) candidates += now + (60 - minute % 60) * 60_000L
        if (face == WidgetFace.LAST_HOUR) candidates += now + 60_000L - now % 60_000L
    }
    if (winFresh) candidates += s.winAt + r.winHours * 3_600_000L
    if (cupFresh) candidates += s.cupAt + r.winHours * 3_600_000L
    if (friendsFresh) candidates += s.onlineAt + r.friendsMinutes * 60_000L
    val streakShown = when {
        lost -> 0
        visited -> s.streak
        else -> s.streak
    }
    val week = (6 downTo 0).map { back ->
        val d = today - back
        when {
            back == 0 -> if (visited) true else null
            s.visitDay >= 0 && d <= s.visitDay && d > s.visitDay - s.streak -> true
            else -> false
        }
    }
    return WidgetMoment(
        face = face,
        streak = streakShown,
        hoursLeft = (left + 59) / 60,
        minutesLeft = left,
        week = week,
        dinars = when (face) {
            WidgetFace.CUP -> s.cupDinars
            WidgetFace.WON -> s.winDinars
            else -> s.nextDinars
        },
        cups = s.cups,
        cupName = s.cupName,
        friends = s.online,
        day = (if (missed == 0L || frozen) s.streak else 0) + 1,
        nextChange = candidates.filter { it > now }.minOrNull() ?: midnight,
        midnight = midnight,
    )
}

/** The icon the launcher should show now: a season's, the red-felt one while the run is at risk, or the usual (null). */
fun widgetIconNow(s: WidgetState, now: Long, seasonOn: Boolean, stateOn: Boolean): String? {
    if (stateOn && s.rules.stateIcon) {
        val m = widgetMoment(s, now)
        if (m.face == WidgetFace.EVENING || m.face == WidgetFace.LAST_HOUR) return "risk"
    }
    return if (seasonOn) seasonIconOn(BaghdadTime.monthDay(now), s.rules.seasons) else null
}

/** The day's visit heard from the server (the app's hello or the widget's own «استلمها»). */
fun WidgetState.afterVisit(daily: ServerMessage.Daily, now: Long): WidgetState = copy(
    streak = daily.streak,
    best = maxOf(daily.best, best),
    visitDay = BaghdadTime.day(now),
    freezes = daily.freezes,
    nextDinars = daily.tomorrow,
    cups = daily.cups,
)
