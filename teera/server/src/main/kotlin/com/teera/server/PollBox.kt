package com.teera.server

import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Notifications for the Windows app. A computer has no Firebase: while Teera sits in the
 * tray (its window closed), it asks this box every few minutes (GET /push/poll?t=NAME) and
 * shows what waits as Windows' own notification. Kept in memory only: a reminder that
 * waited longer than [keepFor] is old news and goes.
 */
class PollBox(
    private val clock: () -> Long = System::currentTimeMillis,
    private val keepFor: Long = 6 * 60 * 60_000L,
    private val perComputer: Int = 20,
) {
    private class Note(val at: Long, val title: String, val body: String, val data: Map<String, String>)

    private val waiting = ConcurrentHashMap<String, ArrayDeque<Note>>()

    /** Where the computer was last heard from; a name silent for weeks is let go. */
    private val heard = ConcurrentHashMap<String, Long>()

    fun put(token: String, title: String, body: String, data: Map<String, String>): Sent {
        val now = clock()
        // Not heard of for two weeks (or never since a restart, once it has been running that long):
        // the app is gone from that computer, or it never starts any more.
        heard.putIfAbsent(token, now)
        if (now - (heard[token] ?: now) > 14 * 24 * 60 * 60_000L) {
            waiting.remove(token)
            return Sent.GONE
        }
        val queue = waiting.computeIfAbsent(token) { ArrayDeque() }
        synchronized(queue) {
            queue.addLast(Note(now, title, body, data))
            while (queue.size > perComputer) queue.removeFirst()
        }
        return Sent.OK
    }

    /** What waits for this computer, as JSON, and the box emptied for it. */
    fun take(token: String): String {
        val now = clock()
        heard[token] = now
        val queue = waiting.remove(token) ?: return "[]"
        val fresh = synchronized(queue) { queue.filter { now - it.at <= keepFor } }
        return JsonArray(
            fresh.map { note ->
                buildJsonObject {
                    put("title", note.title)
                    put("body", note.body)
                    note.data["code"]?.let { put("code", it) }
                    note.data["kind"]?.let { put("kind", it) }
                }
            },
        ).toString()
    }

    companion object {
        /** A computer's name, as the Windows app makes it: "poll:" and 32 hex letters. */
        val NAME = Regex("poll:[0-9a-f]{32}")
    }
}
