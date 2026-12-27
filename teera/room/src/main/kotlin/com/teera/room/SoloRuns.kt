package com.teera.room

import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.Serializable

/**
 * One sitting at the bots on a player's own phone: from when they sat down to when they
 * got up, for the developer's page. The game itself is played on the phone; the server
 * only hears "sat down" and "got up" (ClientMessage.PlayingSolo).
 */
@Serializable
data class SoloRun(
    val playerId: String,
    val name: String,
    /** The build as the books keep it, platform included (10000+ iPhone, 20000+ Windows, 30000+ web). */
    val appVersion: Int,
    val device: String,
    val startedAt: Long,
    val endedAt: Long,
    /**
     * What the phone told of it, from apps that keep their own books (else the defaults):
     * games played, "won", "lost" or "left", the scores (player's team, bots across), the
     * bots' difficulty and the target.
     */
    val games: Int = 0,
    val result: String = "",
    val myScore: Int = 0,
    val theirScore: Int = 0,
    val difficulty: String = "",
    val target: Int = 0,
    /** When the server heard of it: well after [endedAt], it was played with no internet. */
    val sentAt: Long = 0,
    /** What the phone counted at the match («تحليل لعبك»), kept with it once (Insights.sane). */
    val insight: com.teera.core.InsightCounts? = null,
) {
    val minutes: Int get() = ((endedAt - startedAt) / 60_000).toInt()
}

/**
 * The sittings at the bots going on now. A phone whose line drops (or that goes into the
 * background) keeps its sitting for [graceMs]: if it says "sat down" again by then, it is
 * the same sitting; if not, the sitting ended when the line dropped.
 */
class SoloRuns(
    private val clock: () -> Long = System::currentTimeMillis,
    private val graceMs: Long = 10 * 60 * 1000L,
) {
    private class Open(val name: String, val appVersion: Int, val device: String, val startedAt: Long) {
        @Volatile var goneSince: Long? = null
    }

    private val open = ConcurrentHashMap<String, Open>()

    fun satDown(playerId: String, name: String, appVersion: Int, device: String) {
        open.compute(playerId) { _, was -> was?.apply { goneSince = null } ?: Open(name, appVersion, device, clock()) }
    }

    /** They left the table; the finished sitting, if it is long enough to count. */
    fun gotUp(playerId: String): SoloRun? = open.remove(playerId)?.let { finish(playerId, it, it.goneSince ?: clock()) }

    /** Their connection went; the sitting waits for them for a while. */
    fun lostTouch(playerId: String) {
        open[playerId]?.let { if (it.goneSince == null) it.goneSince = clock() }
    }

    /** The sittings going on now, as they stand (ended = now). */
    fun goingOn(): List<SoloRun> {
        val now = clock()
        return open.entries.map { (id, run) -> SoloRun(id, run.name, run.appVersion, run.device, run.startedAt, now) }
    }

    /** Sittings whose player has not come back in time, or that have gone on far too long. */
    fun expired(): List<SoloRun> {
        val now = clock()
        val done = ArrayList<SoloRun>()
        for ((id, run) in open.entries) {
            val gone = run.goneSince
            val end = when {
                gone != null && now - gone >= graceMs -> gone
                now - run.startedAt >= MAX_MS -> now
                else -> continue
            }
            if (open.remove(id, run)) finish(id, run, end)?.let(done::add)
        }
        return done
    }

    private fun finish(playerId: String, run: Open, end: Long): SoloRun? {
        val ended = end.coerceAtMost(run.startedAt + MAX_MS)
        if (ended - run.startedAt < MIN_MS) return null
        return SoloRun(playerId, run.name, run.appVersion, run.device, run.startedAt, ended)
    }

    companion object {
        /** Shorter than this is a tap in and out, not a game. */
        const val MIN_MS = 20_000L
        const val MAX_MS = 8 * 60 * 60 * 1000L
    }
}
