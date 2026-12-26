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
 * How the server keeps a phone's address (item 22): an Android phone's Firebase address is
 * kept with [ANDROID_PUSH] in front, so the quiet push goes to phones and never to a browser,
 * where a push with nothing to show would make the browser show a note of its own.
 */
fun pushAddress(token: String, platform: String): String = when {
    platform != "android" -> token
    KNOWN_PREFIXES.any { token.startsWith(it) } -> token
    else -> ANDROID_PUSH + token
}

/** An Android phone's Firebase address, as the server keeps it. */
const val ANDROID_PUSH = "android:"

/** An iPhone Live Activity's own push address: "apnsla:" and Apple's token in hex. */
const val LIVE_ACTIVITY_PUSH = "apnsla:"

private val KNOWN_PREFIXES = listOf(ANDROID_PUSH, LIVE_ACTIVITY_PUSH, "apns:", "poll:")
