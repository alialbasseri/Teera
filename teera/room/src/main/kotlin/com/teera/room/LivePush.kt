package com.teera.room

import com.teera.core.LiveState
import com.teera.core.liveState

/**
 * Item 22: the table in the status bar of a player who left the app at a table. A phone
 * puts a game it cannot see to sleep within moments, so its own view stops; the server
 * then sends the score and the turn in a quiet push (no sound, nothing shown by the push
 * itself), and the phone updates its Live Update (Android) or Live Activity (iPhone).
 *
 * Called once a tick for every room, under its lock, from the server's ticker.
 */
fun livePushes(holder: RoomRegistry.Holder, pusher: Pusher, on: Boolean) {
    val away = if (on) holder.room.absentSeated() else emptyList()
    // Back at the table (or gone home): their next absence starts afresh.
    holder.liveSent.keys.retainAll(away.toSet())
    for (playerId in away) {
        val state = holder.room.viewFor(playerId)?.liveState() ?: continue
        val key = state.sameAs
        if (holder.liveSent[playerId] == key) continue
        // Nothing to say about a table that was already over before they left.
        if (state.kind == LiveState.OVER && holder.liveSent[playerId] == null) {
            holder.liveSent[playerId] = key
            continue
        }
        holder.liveSent[playerId] = key
        pusher.live(playerId, state.toMap())
    }
}

/**
 * Item 22: the weekly cup's final, for the cup's players who are not at that table: the two
 * pairs' score in their status bar while it is played, and who won once it is over. Sent when
 * the score changes, not at every move. Called once a tick, under the room's lock.
 */
suspend fun liveFinal(holder: RoomRegistry.Holder, pusher: Pusher, on: Boolean, followersOf: suspend (String) -> List<String>) {
    val room = holder.room
    if (!on || !LiveState.isFinal(room.tournamentLabel)) return
    val state = room.game ?: return
    val followers = holder.finalFollowers ?: followersOf(room.code).also { holder.finalFollowers = it }
    if (followers.isEmpty()) return
    val seated = room.info().seats.map { it.playerId }.toSet()
    val live = LiveState.watch(
        room.tournamentLabel.orEmpty(), room.teamNames, state.scores, room.rules.target,
        state.phase == com.teera.core.Phase.MATCH_OVER, state.losingTeam, room.code,
    )
    val key = "${live.kind}|${live.us}|${live.them}"
    if (holder.finalSent == key) return
    holder.finalSent = key
    for (id in followers) if (id !in seated) pusher.live(id, live.toMap())
}

/**
 * How the server keeps a phone's address (item 22). An Android app that can draw the table
 * in the status bar says so by sending its Firebase address as "fcmlive:" and the address;
 * the server keeps that as [ANDROID_PUSH] and the address, so the quiet push goes to those
 * phones only: never to an older app, nor to a browser, where a push with nothing to show
 * would make the browser show a note of its own.
 */
fun pushAddress(token: String, platform: String): String = when {
    token.startsWith(LIVE_CAPABLE) -> ANDROID_PUSH + token.removePrefix(LIVE_CAPABLE)
    else -> token
}

/** How an Android app that draws the status bar's table sends its address. */
const val LIVE_CAPABLE = "fcmlive:"

/** An Android phone's Firebase address, as the server keeps it (from [LIVE_CAPABLE]). */
const val ANDROID_PUSH = "android:"

/**
 * In a notification's data: the phones that take the quiet push drew this already (the run
 * of days), so they get no notification of it; every other address still does.
 */
const val LIVE_TOO = "liveToo"

/** An iPhone Live Activity's own push address: "apnsla:" and Apple's token in hex. */
const val LIVE_ACTIVITY_PUSH = "apnsla:"

