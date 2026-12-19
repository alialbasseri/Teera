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

    /** A table still filling, for this level, with a chair free; null when there is none. */
    fun openTable(registry: RoomRegistry, level: Int): RoomRegistry.Holder? =
        registry.all().firstOrNull { holder ->
            val room = holder.room
            room.matchmade && holder.matchLevel == level && !room.isStarted &&
                room.info().seats.any { it.playerId.isEmpty() && !it.isBot }
        }

    /** A new table for matchmaking, its clock started. */
    fun newTable(
        registry: RoomRegistry,
        host: String,
        level: Int,
        scope: CoroutineScope,
        records: Records,
        config: () -> AppConfig,
    ): RoomRegistry.Holder {
        val holder = registry.create(host, Rules.DEFAULT)
        holder.room.matchmade = true
        holder.matchLevel = level
        scope.launch { wait(holder, records, config) }
        return holder
    }

    /** People sitting at the table (not bots). */
    fun people(holder: RoomRegistry.Holder): Int =
        holder.room.info().seats.count { it.playerId.isNotEmpty() && !it.isBot }

    /** Starts the table if it is full of people. Call under the table's lock. */
    suspend fun startIfFull(holder: RoomRegistry.Holder, records: Records) {
        if (!holder.room.isStarted && people(holder) == 4) publish(holder, holder.room.start(holder.room.hostId), records)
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
        else -> null
    }
}
