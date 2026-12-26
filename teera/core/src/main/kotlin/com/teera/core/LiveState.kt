package com.teera.core

import kotlinx.serialization.Serializable

/**
 * The table as the phone's status bar shows it while the game is out of sight (item 22):
 * Android's Live Update (Realme's and OnePlus's Live Alerts capsule, Samsung's Now Bar,
 * Pixel's status chip) and the iPhone's Live Activity (lock screen and Dynamic Island).
 *
 * One shape for every place it comes from: the phone's own view of the table, the
 * server's push to a phone the system has put to sleep, and Apple's Live Activity push.
 * The words are made here too, so every platform says the same thing.
 */
@Serializable
data class LiveState(
    /** [MINE], [WAIT], [BETWEEN], [OVER] or [LOBBY]. */
    val kind: String,
    /** This player's team. */
    val us: Int = 0,
    /** The other team. */
    val them: Int = 0,
    /** The match is played to this. */
    val target: Int = 0,
    /** Whose turn it is ([WAIT]) or the room's name ([LOBBY]). */
    val name: String = "",
    /** [MINE]: how long this player has left to play, in milliseconds (0: no clock at this table). */
    val left: Long = 0,
    /** [LOBBY]: players at the table so far, out of four. */
    val seated: Int = 0,
    /** [OVER]: whether this player's team won. */
    val won: Boolean = false,
    /** The room's code, so a tap opens that table. */
    val room: String = "",
    /** [WATCH] and [WATCHED]: the cup and its round ("بطولة الأسبوع · النهائي"). */
    val label: String = "",
    /** [WATCH] and [WATCHED]: the two pairs' names, team 0's first ([us] is theirs). */
    val teamA: String = "",
    val teamB: String = "",
) {
    /** The line in bold: what the player needs to know at a glance. */
    val title: String
        get() = when (kind) {
            MINE -> "دورك هسه!"
            WAIT -> if (name.isBlank()) "دور اللاعب" else "دور $name"
            BETWEEN -> "بين اللعبات"
            OVER -> if (won) "فزنا! مبروك" else "خلصت اللعبة"
            LOBBY -> "ننتظر اللاعبين · $seated من 4"
            STREAK -> "سلسلتك $us يوم بخطر 🔥"
            WATCH -> label.ifBlank { "النهائي" } + " · لايف"
            WATCHED -> (if (won) teamA else teamB).ifBlank { "الفائزين" } + " فازوا بالنهائي 🏆"
            else -> "طيرة"
        }

    /** The line under it. */
    val text: String
        get() = when (kind) {
            LOBBY -> "أول ما تكمل الطاولة تبدي اللعبة"
            OVER -> "إحنا $us · هم $them"
            STREAK -> "ادخل قبل نص الليل حتى ما تنقطع"
            WATCH -> "${teamA.ifBlank { "الأولى" }} $us · ${teamB.ifBlank { "الثانية" }} $them · لـ $target"
            WATCHED -> "${teamA.ifBlank { "الأولى" }} $us · ${teamB.ifBlank { "الثانية" }} $them"
            else -> "إحنا $us · هم $them · لـ $target"
        }

    /**
     * The few letters beside the icon in the status bar's capsule. Android shows them whole
     * up to six letters, so they stay that short. Empty: the capsule shows the clock instead.
     */
    val chip: String
        get() = when (kind) {
            MINE -> if (left > 0) "" else "دورك"
            OVER -> if (won) "فزنا" else "خلصت"
            LOBBY -> "$seated/4"
            STREAK -> ""
            WATCHED -> "🏆"
            else -> "$us-$them"
        }

    /** Whether this is still going (an ongoing notification), not a last word about a match. */
    val ongoing: Boolean get() = kind != OVER && kind != WATCHED

    /** The button in the notification, which opens the game (at the table, where there is one). */
    val action: String
        get() = when (kind) {
            STREAK -> "ادخل هسه"
            WATCH -> "تابع النهائي"
            OVER, WATCHED -> ""
            else -> "ارجع للطاولة"
        }

    /** The same thing as a push's data: strings only, as Firebase and Apple carry them. */
    fun toMap(): Map<String, String> = buildMap {
        put("kind", "live")
        put("live", kind)
        put("us", us.toString())
        put("them", them.toString())
        put("target", target.toString())
        if (name.isNotBlank()) put("name", name.take(40))
        if (left > 0) put("left", left.toString())
        if (seated > 0) put("seated", seated.toString())
        if (won) put("won", "1")
        if (room.isNotBlank()) put("code", room)
        if (label.isNotBlank()) put("label", label.take(60))
        if (teamA.isNotBlank()) put("teamA", teamA.take(40))
        if (teamB.isNotBlank()) put("teamB", teamB.take(40))
    }

    /** What decides whether a new push is worth sending: the clock alone is not. */
    val sameAs: String get() = "$kind|$us|$them|$target|$name|$seated|$won|${left > 0}"

    companion object {
        const val MINE = "mine"
        const val WAIT = "wait"
        const val BETWEEN = "between"
        const val OVER = "over"
        const val LOBBY = "lobby"

        /** The run of days breaks at midnight: [us] days, [left] milliseconds to midnight. */
        const val STREAK = "streak"

        /** The weekly cup's final, for its players who are not at that table; [WATCHED] once it is over. */
        const val WATCH = "watch"
        const val WATCHED = "watched"

        private val KINDS = setOf(MINE, WAIT, BETWEEN, OVER, LOBBY, STREAK, WATCH, WATCHED)

        /** A push's data back into the table's state; null for any other push. */
        fun fromMap(data: Map<String, String>): LiveState? {
            if (data["kind"] != "live") return null
            val kind = data["live"]?.takeIf { it in KINDS } ?: return null
            return LiveState(
                kind = kind,
                us = data["us"]?.toIntOrNull() ?: 0,
                them = data["them"]?.toIntOrNull() ?: 0,
                target = data["target"]?.toIntOrNull() ?: 0,
                name = data["name"].orEmpty().take(40),
                left = data["left"]?.toLongOrNull()?.coerceIn(0, 24 * 3600_000L) ?: 0,
                seated = data["seated"]?.toIntOrNull()?.coerceIn(0, 4) ?: 0,
                won = data["won"] == "1",
                room = data["code"].orEmpty().take(12),
                label = data["label"].orEmpty().take(60),
                teamA = data["teamA"].orEmpty().take(40),
                teamB = data["teamB"].orEmpty().take(40),
            )
        }

        /**
         * A cup final as its followers see it: [scores] by team, [over] once the match ended,
         * [losingTeam] then which pair lost. [won] means team 0 ([teamA]) won.
         */
        fun watch(label: String, teams: List<String>, scores: List<Int>, target: Int, over: Boolean, losingTeam: Int?, room: String): LiveState =
            LiveState(
                kind = if (over) WATCHED else WATCH,
                us = scores.getOrElse(0) { 0 },
                them = scores.getOrElse(1) { 0 },
                target = target,
                won = over && losingTeam == 1,
                room = room,
                label = label,
                teamA = teams.getOrElse(0) { "" },
                teamB = teams.getOrElse(1) { "" },
            )

        /** Whether a table's label is a cup's final, as Tournament.roundName writes it. */
        fun isFinal(label: String?): Boolean = label?.endsWith("النهائي") == true && !label.endsWith("نص النهائي") && !label.endsWith("ربع النهائي")

        /** Waiting for the table to fill (a room not started yet). */
        fun lobby(room: RoomInfo): LiveState = LiveState(
            kind = LOBBY,
            name = room.name,
            seated = room.seats.size.coerceIn(0, 4),
            room = room.code,
        )
    }
}

/**
 * The table as this player sees it, for the status bar. A watcher gets one only at a cup's
 * final ([room] says which), as the cup's followers do; otherwise null.
 */
fun PlayerView.liveState(room: RoomInfo? = null): LiveState? {
    if (spectating) {
        if (room == null || !LiveState.isFinal(room.tournament)) return null
        return LiveState.watch(room.tournament.orEmpty(), room.teamNames, scores, rules.target, phase == Phase.MATCH_OVER, losingTeam, roomCode)
    }
    val mine = teamOf(yourSeat)
    val us = scores.getOrElse(mine) { 0 }
    val them = scores.getOrElse(1 - mine) { 0 }
    val acting = actingSeat
    val kind = when {
        phase == Phase.MATCH_OVER -> LiveState.OVER
        acting == null -> LiveState.BETWEEN
        acting == yourSeat -> LiveState.MINE
        else -> LiveState.WAIT
    }
    val name = if (kind == LiveState.WAIT) seats.getOrNull(acting ?: -1)?.name.orEmpty() else ""
    return LiveState(
        kind = kind,
        us = us,
        them = them,
        target = rules.target,
        name = name,
        left = if (kind == LiveState.MINE) turnMillisLeft ?: 0 else 0,
        won = kind == LiveState.OVER && losingTeam != null && losingTeam != mine,
        room = roomCode,
    )
}
