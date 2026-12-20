package com.teera.core

import kotlinx.serialization.Serializable

/** One match in a tournament's bracket: two teams by their place in [Tournament.teams]. */
@Serializable
data class TMatch(
    /** Null until the match before it is decided. */
    val a: Int? = null,
    val b: Int? = null,
    val winner: Int? = null,
    /** The room it is being played in, once somebody starts it. */
    val roomCode: String? = null,
)

/**
 * A knockout of pairs: 4, 8 or 16 teams, drawn in the order they were entered, the
 * winner of each match going on to the next round until one is left.
 */
@Serializable
data class Tournament(
    val id: String,
    val name: String,
    val creatorId: String,
    val teams: List<String>,
    val rounds: List<List<TMatch>>,
    val createdAtEpochMs: Long = 0,
) {
    val champion: Int? get() = rounds.lastOrNull()?.singleOrNull()?.winner

    /** [team] won match [index] of [round]: they go through to their place in the next. */
    fun withWinner(round: Int, index: Int, team: Int): Tournament? {
        val match = rounds.getOrNull(round)?.getOrNull(index) ?: return null
        if (team != match.a && team != match.b) return null
        // A result the next round has already played on cannot change.
        val next = rounds.getOrNull(round + 1)?.getOrNull(index / 2)
        if (next?.winner != null) return null
        val updated = rounds.mapIndexed { r, matches ->
            matches.mapIndexed { i, m ->
                when {
                    r == round && i == index -> m.copy(winner = team)
                    r == round + 1 && i == index / 2 -> if (index % 2 == 0) m.copy(a = team) else m.copy(b = team)
                    else -> m
                }
            }
        }
        return copy(rounds = updated)
    }

    fun withRoom(round: Int, index: Int, code: String): Tournament? {
        rounds.getOrNull(round)?.getOrNull(index) ?: return null
        return copy(rounds = rounds.mapIndexed { r, ms -> ms.mapIndexed { i, m -> if (r == round && i == index) m.copy(roomCode = code) else m } })
    }

    /** What a round is called at the table. */
    fun roundName(round: Int): String = when (rounds.size - round) {
        1 -> "النهائي"
        2 -> "نص النهائي"
        3 -> "ربع النهائي"
        else -> "الدور ${round + 1}"
    }

    companion object {
        val SIZES = listOf(4, 8, 16)

        /** The week's cup may also be a final alone, when only two or three pairs came. */
        val CUP_SIZES = listOf(2) + SIZES

        fun create(id: String, name: String, creatorId: String, teams: List<String>, now: Long, sizes: List<Int> = SIZES): Tournament? {
            if (teams.size !in sizes || teams.any { it.isBlank() }) return null
            val first = teams.indices.chunked(2).map { (a, b) -> TMatch(a, b) }
            val rounds = generateSequence(first) { previous -> List(previous.size / 2) { TMatch() }.takeIf { it.isNotEmpty() } }.toList()
            return Tournament(id, name.trim().take(40).ifEmpty { "بطولة" }, creatorId, teams.map { it.trim().take(30) }, rounds, now)
        }
    }
}

/** Where the week's cup stands: signing up, being played, won, or called off for want of pairs. */
object CupPhase {
    const val OPEN = "open"
    const val RUNNING = "running"
    const val DONE = "done"
    const val CANCELLED = "cancelled"
}

/** «بطولة الأسبوع» as one player sees it, for the home page's card. */
@Serializable
data class CupView(
    val id: String,
    val name: String,
    val phase: String,
    /** When it is drawn and starts; sign-up closes then. */
    val startsAt: Long,
    /** Pairs made so far, and players still waiting for a partner. */
    val pairs: Int = 0,
    val waiting: Int = 0,
    /** The most pairs it takes. */
    val teams: Int = 8,
    val winnerDinars: Int = 0,
    val runnerUpDinars: Int = 0,
    /** This player is signed up, and with whom once paired. */
    val mine: Boolean = false,
    val partner: String = "",
    /** Signed up with a friend's code who has not signed up yet: their code. */
    val waitingFor: String = "",
    /** The bracket, once drawn: open it with [ClientMessage.AskTournament]. */
    val tournamentId: String? = null,
    /** The winning pair, once it is over. */
    val champion: String = "",
)

/** A title the books give one player: the most teeras, and the like. */
@Serializable
data class TitleHolder(val title: String, val playerId: String, val name: String, val avatar: String, val value: String)
