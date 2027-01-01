package com.teera.room

import com.teera.core.NameRules
import com.teera.core.Names
import com.teera.core.ServerMessage
import com.teera.core.shortCodeOf
import kotlinx.serialization.Serializable

/**
 * One name, one player, on every platform (review item 16): who holds each name, kept in the
 * books. A name is checked as it is typed, taken when it is chosen, and a player whose name
 * another player held first keeps everything else of theirs (id, record, dinars, cups,
 * friends) under a name close to it, and is asked once to keep that or pick another.
 *
 * Nothing is checked until the developer switches it on ([NameRules.unique]), which putting
 * the names in order on the admin page does ([NamePlan]); nor where no books are kept.
 */
class NameBook(
    private val records: Records,
    private val now: () -> Long = System::currentTimeMillis,
    private val rules: () -> NameRules,
) {
    val on: Boolean get() = records.keepsNames && rules().unique

    private val extra: List<String> get() = rules().reserved

    /**
     * What [held]'s player is told if they change their own name before [NameRules.renameDays]
     * have passed since they last did; null when they may. Never for a player still choosing
     * after another was found to hold their name, nor before their first change.
     */
    private fun tooSoon(held: HeldName?): String? {
        val every = rules().renameDays
        if (every <= 0 || held == null || held.was != null || held.renamedAt <= 0) return null
        val left = held.renamedAt + every * DAY - now()
        return if (left > 0) Names.renameWait(every, ((left + DAY - 1) / DAY).toInt()) else null
    }

    /** When a change from [held] to a name read as [key] is the player's own change of name. */
    private fun ownChange(held: HeldName?, key: String): Long? =
        if (held != null && held.was == null && Names.key(held.name) != key) now() else null

    /** A name the app treats as "no name yet": the app asks for one before anything else. */
    private fun unnamed(name: String) = Names.clean(name).let { it.length < Names.MIN || Names.key(it) == Names.key("Player") || Names.key(it) == Names.key("لاعب") }

    suspend fun suggestions(wanted: String, seed: Int = 0): List<String> {
        val all = Names.candidates(wanted, seed, extra)
        val free = records.freeNames(all.map(Names::key))
        return all.filter { Names.key(it) in free }.take(SUGGESTIONS)
    }

    /** Whether [wanted] is free for [playerId] (theirs already counts as free). */
    suspend fun check(playerId: String, wanted: String): ServerMessage.NameCheck {
        val name = Names.clean(wanted).take(Names.MAX + 8)
        Names.problem(name, extra)?.let { return ServerMessage.NameCheck(name, false, it) }
        if (!on) return ServerMessage.NameCheck(name, true)
        val key = Names.key(name)
        val held = records.heldName(playerId)
        val mine = held?.let { Names.key(it.name) == key } == true
        if (!mine) tooSoon(held)?.let { return ServerMessage.NameCheck(name, false, it) }
        val free = mine || key in records.freeNames(listOf(key))
        return ServerMessage.NameCheck(name, free, if (free) "" else TAKEN, if (free) emptyList() else suggestions(name, playerId.hashCode()))
    }

    /** Makes [wanted] [playerId]'s, if it is free. */
    suspend fun claim(playerId: String, wanted: String, current: String): ServerMessage.NameSet {
        val name = Names.clean(wanted)
        Names.problem(name, extra)?.let { return ServerMessage.NameSet(false, current, it) }
        if (!on) return ServerMessage.NameSet(true, name)
        val held = records.heldName(playerId)
        val key = Names.key(name)
        if (held == null || Names.key(held.name) != key) tooSoon(held)?.let { return ServerMessage.NameSet(false, current, it) }
        return if (records.holdName(playerId, name, renamedAt = ownChange(held, key))) ServerMessage.NameSet(true, name)
        else ServerMessage.NameSet(false, current, TAKEN, suggestions(name, playerId.hashCode()))
    }

    /** What a hello settles: the name the player plays under, and what to tell their app. */
    data class Settled(val name: String, val tell: ServerMessage? = null)

    /**
     * The name [playerId] plays under, having said [said]. Their own name stays theirs; a name
     * changed on the phone while away is taken if it is free; a name somebody else holds
     * makes them a name close to it, and their app asks them once.
     */
    suspend fun hello(playerId: String, said: String): Settled {
        // Older apps let names run to 24 letters: those stay as they are.
        val name = Names.clean(said).take(HELLO_MAX)
        fun usable(n: String) = !Names.reserved(n, extra) && Names.key(n).length >= Names.MIN
        if (!on) return Settled(name)
        val held = records.heldName(playerId)
        // No name yet: the app is about to ask for one; keep the one held, if any.
        if (unnamed(name)) return Settled(held?.name ?: name)
        val key = Names.key(name)
        // Still to choose since another player was found to hold their name: ask again, unless
        // the app says a name of its own that is free (chosen on the phone while away).
        val waiting = held?.was
        if (held != null && waiting != null && (key == Names.key(held.name) || key == Names.key(waiting) || !usable(name) || !records.holdName(playerId, name))) {
            return Settled(held.name, ServerMessage.NameTaken(waiting, held.name, suggestions(waiting, playerId.hashCode())))
        }
        if (held != null && waiting != null) return Settled(name)
        if (held != null && key == Names.key(held.name)) {
            // The same name, spelled a little differently: theirs to spell.
            if (held.name != name && usable(name)) records.holdName(playerId, name)
            return Settled(if (usable(name)) name else held.name)
        }
        // A name changed on the phone while away counts as a change of their own.
        if (usable(name)) tooSoon(held)?.let { return Settled(held!!.name, ServerMessage.NameSet(false, held.name, it)) }
        if (usable(name) && records.holdName(playerId, name, renamedAt = ownChange(held, key))) return Settled(name)
        // Their name is somebody else's (or the game's).
        if (held != null) {
            // They had one already: keep it, and say the new one could not be.
            return Settled(held.name, ServerMessage.NameSet(false, held.name, TAKEN, suggestions(name, playerId.hashCode())))
        }
        val stand = standIn(name, playerId)
        records.holdName(playerId, stand, was = name)
        return Settled(stand, ServerMessage.NameTaken(name, stand, suggestions(name, playerId.hashCode())))
    }

    /** The name a player gets when theirs was another's first: theirs and the next number free. */
    private suspend fun standIn(name: String, playerId: String): String {
        val base = Names.clean(name).takeIf { Names.problem(it, extra) == null } ?: STAND_IN_BASE
        val tries = (2..60).map { n -> Names.clean(base.take(Names.MAX - " $n".length)) + " $n" }
        val free = records.freeNames(tries.map(Names::key))
        return tries.firstOrNull { Names.key(it) in free } ?: (STAND_IN_BASE + " " + shortCodeOf(playerId).take(4))
    }

    companion object {
        const val TAKEN = "هذا الاسم مأخوذ"
        /** As long as a name said in a hello may be (the server's limit before names were checked). */
        const val HELLO_MAX = 24
        const val SUGGESTIONS = 3
        /** The name to number when a player's own cannot be anybody's (reserved, or no letters). */
        const val STAND_IN_BASE = "طيار"
        const val DAY = 24L * 60 * 60 * 1000
    }
}

/** One player whose name changes when the names are put in order. */
@Serializable
data class NameChange(
    val id: String,
    val code: String,
    val from: String,
    val to: String,
    val firstSeen: Long,
    val lastSeen: Long,
    val matches: Int,
    val signedIn: Boolean,
    /** Who keeps the name, by name and short code; empty when the name is the game's own. */
    val keeper: String,
    val keeperCode: String,
    val keeperFirstSeen: Long,
)

/** What putting the names in order would do (or did), for the admin page. */
@Serializable
data class NamePlanView(
    val players: Int,
    /** Players who keep their name as it is. */
    val keep: Int,
    val changes: List<NameChange>,
    /** Players with no name yet ("Player"): the app asks them for one. */
    val unnamed: Int,
    /** Whether one name, one player is on. */
    val on: Boolean,
    /** Players holding a name in the books now. */
    val held: Int = 0,
)

/**
 * Putting the names in order, once, before one name, one player is switched on: of players
 * whose names read the same, the one who came first keeps it (the way Xbox and Discord did
 * theirs); ties go to more matches played. The others keep everything and get their name with
 * a number («علي 2»), and their app asks them once to keep it or pick another.
 */
object NamePlan {
    fun plan(players: List<NamedPlayer>, extra: List<String> = emptyList()): Pair<List<Pair<NamedPlayer, String>>, List<NameChange>> {
        val unnamed: (NamedPlayer) -> Boolean = { p ->
            Names.clean(p.name).let { it.length < Names.MIN || Names.key(it).length < Names.MIN || Names.key(it) == Names.key("Player") || Names.key(it) == Names.key("لاعب") }
        }
        val named = players.filterNot(unnamed)
            .sortedWith(compareBy<NamedPlayer> { it.firstSeen }.thenByDescending { it.matches }.thenBy { it.id })
        val taken = HashMap<String, NamedPlayer>()
        val holds = ArrayList<Pair<NamedPlayer, String>>()
        val changes = ArrayList<NameChange>()
        val later = ArrayList<NamedPlayer>()
        // First pass: whoever came first takes their own name.
        for (p in named) {
            val name = Names.clean(p.name)
            val key = Names.key(name)
            if (Names.reserved(name, extra) || key in taken) later += p
            else { taken[key] = p; holds += p to name }
        }
        // Then everyone else: their name and the next number nobody has, «علي 2».
        for (p in later) {
            val name = Names.clean(p.name)
            val keeper = taken[Names.key(name)]
            val base = name.takeIf { !Names.reserved(it, extra) && Names.problem(it, extra) == null } ?: NameBook.STAND_IN_BASE
            val to = (2..999).asSequence()
                .map { n -> Names.clean(base.take(Names.MAX - " $n".length)) + " $n" }
                .first { Names.key(it) !in taken }
            taken[Names.key(to)] = p
            holds += p to to
            changes += NameChange(
                p.id, shortCodeOf(p.id), p.name, to, p.firstSeen, p.lastSeen, p.matches, p.email.isNotEmpty(),
                keeper?.name.orEmpty(), keeper?.let { shortCodeOf(it.id) }.orEmpty(), keeper?.firstSeen ?: 0,
            )
        }
        return holds to changes
    }

    fun view(players: List<NamedPlayer>, rules: NameRules, held: Int): NamePlanView {
        val (holds, changes) = plan(players, rules.reserved)
        return NamePlanView(players.size, holds.size - changes.size, changes, players.size - holds.size, rules.unique, held)
    }
}
