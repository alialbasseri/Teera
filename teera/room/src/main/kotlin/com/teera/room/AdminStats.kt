package com.teera.room

import kotlinx.serialization.Serializable

/** One day's numbers, by Baghdad's calendar. */
@Serializable
data class DayStat(
    val day: String,
    /** People who opened the app that day. */
    val opened: Int,
    /** People who sat in a match started that day. */
    val played: Int,
    val matches: Int,
    val games: Int,
    val minutes: Int,
    /** People seen for the first time that day. */
    val newPlayers: Int = 0,
    /** Sittings at the bots on people's own phones, the people at them, and their minutes. */
    val soloRuns: Int = 0,
    val soloPlayers: Int = 0,
    val soloMinutes: Int = 0,
    /** Of those, matches the player won and lost against the bots (newer apps tell). */
    val soloWon: Int = 0,
    val soloLost: Int = 0,
    /** Matches at the server's tables with at least one bot seated. */
    val botMatches: Int = 0,
)

/** What the developer wants to know: who comes, who plays, for how long, on which app. */
@Serializable
data class AdminStats(
    val totalPlayers: Int,
    val newToday: Int,
    val openedToday: Int,
    val playedToday: Int,
    val matchesToday: Int,
    val finishedToday: Int,
    val gamesToday: Int,
    val minutesToday: Int,
    val totalMatches: Int,
    val totalGames: Int,
    val averageMatchMinutes: Int,
    /** Oldest first. */
    val days: List<DayStat>,
    /** App build → people seen in the last 30 days on it. */
    val versions: Map<Int, Int>,
    /** Name → matches in the last 30 days. */
    val topPlayers: List<Pair<String, Int>>,
    /** People a reminder can reach (a phone address, reminders on). */
    val reachable: Int,
    val remindersToday: Int,
    val tournaments: Int,
    /** Matches started today in each hour, midnight first (Baghdad). */
    val hours: List<Int> = emptyList(),
    /** Matches started in the last 30 days by weekday (Saturday first) and hour: 7 × 24. */
    val heat: List<Int> = emptyList(),
    /** People seen in the last 30 days, by platform: android, ios, windows, web. */
    val platforms: Map<String, Int> = emptyMap(),
    /** The commonest devices among people seen in the last 30 days. */
    val devices: List<Pair<String, Int>> = emptyList(),
    /** How the games of the last 30 days ended: X, TEERA, BLOCKED. */
    val ends: Map<String, Int> = emptyMap(),
    /** Distinct people who opened the app today, in the last 7 days and in the last 30. */
    val dau: Int = 0,
    val wau: Int = 0,
    val mau: Int = 0,
    /** Of the people new in the last 30 days, the share (%) back the next day, and within a week. */
    val retentionDay1: Int = 0,
    val retentionWeek: Int = 0,
    /** Of those new 30 to 60 days ago, the share back in their fifth week. */
    val retentionMonth: Int = 0,
    /** Newcomers of the last 30 days: how many came, played a game (bots or people), played people. */
    val funnel: List<Int> = emptyList(),
    /** Players kept under an email, and cups won by everybody. */
    val accounts: Int = 0,
    val cups: Int = 0,
    /** The longest runs of days going on now: name → days. */
    val streaks: List<Pair<String, Int>> = emptyList(),
    /** Sittings at the bots in all, and their minutes in all. */
    val totalSoloRuns: Int = 0,
    val totalSoloMinutes: Int = 0,
    /** Name → minutes at the bots in the last 30 days. */
    val topSolo: List<Pair<String, Int>> = emptyList(),
    /** Play time, notifications, rating, invites and ads over the last 30 days. */
    val engagement: Engagement = Engagement(),
)

/** One kind of notification over the last 30 days: sent (Google took it), failed, and opened. */
@Serializable
data class PushStat(val kind: String, val sent: Int = 0, val failed: Int = 0, val opened: Int = 0)

/** The last 30 days, for the developer's page. */
@Serializable
data class Engagement(
    /** Minutes played at the server's tables (each person's own time), and at the bots on phones. */
    val onlineMinutes: Int = 0,
    val soloMinutes: Int = 0,
    /** People who played at all, and the minutes each played on average. */
    val players: Int = 0,
    val minutesPerPlayer: Int = 0,
    val pushes: List<PushStat> = emptyList(),
    /** Times the app asked for a rating (Play or the App Store decides whether it shows). */
    val ratingAsked: Int = 0,
    val ratingPeople: Int = 0,
    /** Invites: links shared, link clicks, friends who came by one, and who earned their inviter dinars. */
    val invitesShared: Int = 0,
    val inviteClicks: Int = 0,
    val invitesJoined: Int = 0,
    val invitesRewarded: Int = 0,
    /** All the ads' links together: clicks, downloads, installs and new players who played (leads). */
    val adClicks: Int = 0,
    val adDownloads: Int = 0,
    val adInstalls: Int = 0,
    val adLeads: Int = 0,
    /** The ad inside the game: seen, watched to the end, tapped. */
    val inGameSeen: Int = 0,
    val inGameFull: Int = 0,
    val inGameClicks: Int = 0,
)

/** One day's count of one thing (Records.track): how many people, and how many times (or minutes). */
@Serializable
data class Tally(val day: String, val name: String, val dim: String, val people: Int, val times: Long)
