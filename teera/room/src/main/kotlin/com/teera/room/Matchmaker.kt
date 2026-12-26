package com.teera.room

import com.teera.core.AppConfig
import com.teera.core.Difficulty
import com.teera.core.Rules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

/**
 * «العب ويا ناس»: the server seats people together at tables it fills itself.
 *
 * A player asking is put at a table still filling (of their level, when the developer's
 * page says so), or a new one. Four people start at once. Otherwise, once the table has
 * waited [AppConfig.matchWaitSeconds] with two or more people at it, bots take the empty
 * chairs and it starts; somebody alone waits twice that long, then plays with bots, so
 * nobody is left looking at an empty table.
 */
internal object Matchmaker {

    /** Which tables a player may be put at: one pool, or by cups when [AppConfig.matchByLevel]. */
    fun levelOf(cups: Int, config: AppConfig): Int = if (!config.matchByLevel) 0 else when {
        cups < 10 -> 0
        cups < 50 -> 1
        else -> 2
    }

    /**
     * A table for this level with room: one still filling first, else one already playing
     * where a bot keeps a chair (the newcomer takes it over). Null when there is none.
     */
    fun openTable(registry: RoomRegistry, level: Int): RoomRegistry.Holder? {
        val mine = registry.all().filter { it.room.matchmade && it.matchLevel == level }
        return mine.firstOrNull { !it.room.isStarted && it.room.info().seats.any { s -> s.playerId.isEmpty() && !s.isBot } }
            ?: mine.firstOrNull { it.room.isStarted && it.room.game?.phase != com.teera.core.Phase.MATCH_OVER && it.room.botChairsFree() > 0 }
    }

    /** After someone joined: into a bot's chair if the table is playing, or the deal if it is full. Under the lock. */
    suspend fun seat(holder: RoomRegistry.Holder, playerId: String, records: Records) {
        if (holder.room.isStarted) publish(holder, holder.room.takeBotChair(playerId), records) else startIfFull(holder, records)
    }

    /** A new table for matchmaking, its clock started. */
    fun newTable(
        registry: RoomRegistry,
        host: String,
        level: Int,
        scope: CoroutineScope,
        records: Records,
        pusher: Pusher,
        config: () -> AppConfig,
    ): RoomRegistry.Holder {
        val holder = registry.create(host, Rules.DEFAULT)
        holder.room.matchmade = true
        holder.matchLevel = level
        scope.launch { wait(holder, records, config) }
        // Halfway through the wait, if the table is still short, others are called to it.
        scope.launch {
            delay(config().matchWaitSeconds.coerceIn(5, 300) * 500L)
            if (!holder.room.isStarted || holder.room.botChairsFree() > 0) {
                if (people(holder) in 1..3) callOthers(holder, registry, records, pusher)
            }
        }
        return holder
    }

    /** People sitting at the table (not bots). */
    fun people(holder: RoomRegistry.Holder): Int =
        holder.room.info().seats.count { it.playerId.isNotEmpty() && !it.isBot }

    /** Starts the table if it is full of people. Call under the table's lock. */
    suspend fun startIfFull(holder: RoomRegistry.Holder, records: Records) {
        if (!holder.room.isStarted && people(holder) == 4) publish(holder, holder.room.start(holder.room.hostId), records)
    }

    /** When each player was last called to a table, so nobody is called more than every few hours. */
    private val lastCalled = java.util.concurrent.ConcurrentHashMap<String, Long>()

    /** Hours between two calls to the same player. */
    private const val CALL_GAP_MS = 3 * 3600 * 1000L

    /** At most this many people called for one table. */
    private const val CALLS_PER_TABLE = 25

    /**
     * «تعال العب»: people who can get a notification and are not at a table now hear that
     * a table is waiting for them; tapping it brings them to that table (a bot's chair, if
     * it has started). Their quiet hours and their own switch for this kind are kept by the pusher.
     */
    suspend fun callOthers(holder: RoomRegistry.Holder, registry: RoomRegistry, records: Records, pusher: Pusher) {
        val now = System.currentTimeMillis()
        val busy = registry.all().flatMap { it.sessions.keys }.toSet()
        val waiting = people(holder)
        val candidates = records.pushable().filter { it !in busy && now - (lastCalled[it] ?: 0L) >= CALL_GAP_MS }.shuffled().take(CALLS_PER_TABLE)
        for (id in candidates) {
            lastCalled[id] = now
            pusher.notify(id, "تعال العب طيرة!", "اكو $waiting ينتظرون رابع، تعال كمّل الطاولة", mapOf("code" to holder.room.code, "kind" to "match", "say" to "match", "w_waiting" to "$waiting"))
        }
    }

    private suspend fun wait(holder: RoomRegistry.Holder, records: Records, config: () -> AppConfig) {
        val step = config().matchWaitSeconds.coerceIn(5, 300) * 1000L
        var waited = 0L
        while (true) {
            delay(step)
            waited += step
            val done = holder.lock.withLock {
                val room = holder.room
                val people = people(holder)
                when {
                    room.isStarted -> true
                    // Everybody went: the table is left for the registry to clear away.
                    people == 0 -> true
                    people >= 2 || waited >= step * 2 -> {
                        fillAndStart(holder, records)
                        true
                    }
                    else -> false
                }
            }
            if (done) return
        }
    }

    /** Bots in the empty chairs, and the deal. Call under the table's lock. */
    suspend fun fillAndStart(holder: RoomRegistry.Holder, records: Records) {
        val room = holder.room
        room.info().seats.filter { it.playerId.isEmpty() && !it.isBot }.forEach { seat ->
            room.setBot(room.hostId, seat.seat, true, Difficulty.NORMAL)
        }
        publish(holder, room.start(room.hostId), records)
    }
}

/** The app events the developer's page counts; anything else an app sends is dropped. */
internal fun appEventCampaign(name: String): Pair<String, String>? {
    val clean = name.trim().lowercase()
    return when {
        clean.startsWith("push_opened:") ->
            "opened" to "p-" + clean.removePrefix("push_opened:").filter { it.isLetterOrDigit() }.take(10)
        clean == "review_asked" -> "asked" to "review"
        clean == "invite_ad" -> "click" to "invite-ad"
        clean == "invite_shared" -> "shared" to "invite"
        // The update tour (item 7): watched to its last page, or skipped; by tour, so the page
        // can count each one (an app from before this sends no id: it counts under "tour").
        clean == "tour_done" -> "seen" to "tour"
        clean == "tour_skipped" -> "skip" to "tour"
        clean.startsWith("tour_done:") -> "seen" to com.teera.core.tourCampaign(name.trim().substringAfter(':'))
        clean.startsWith("tour_skipped:") -> "skip" to com.teera.core.tourCampaign(name.trim().substringAfter(':'))
        else -> null
    }
}
