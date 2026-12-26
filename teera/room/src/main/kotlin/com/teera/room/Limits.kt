package com.teera.room

import java.util.concurrent.ConcurrentHashMap

/** The biggest frame a connection may send (item 25): a feedback picture is the largest real one, under 1 MB. */
const val MAX_FRAME_BYTES: Long = 2L * 1024 * 1024

/**
 * How fast one connection may talk (item 25). The apps send a few messages a second at most,
 * a burst when they connect; a flood is somebody trying to tire the server out. A message
 * over the allowance is dropped; a connection that keeps flooding is closed.
 */
class MessageAllowance(
    private val perSecond: Double = 20.0,
    private val burst: Double = 120.0,
    private val dropsBeforeClose: Int = 400,
    private val now: () -> Long = System::nanoTime,
) {
    private var tokens = burst
    private var last = now()
    private var dropped = 0

    /** True when the connection has flooded for long enough to be closed. */
    val flooding: Boolean get() = dropped >= dropsBeforeClose

    /** Whether one more message may be read now. */
    fun take(): Boolean {
        val t = now()
        tokens = minOf(burst, tokens + (t - last) / 1e9 * perSecond)
        last = t
        if (tokens >= 1.0) {
            tokens -= 1.0
            return true
        }
        dropped++
        return false
    }
}

/**
 * Wrong passwords for each e-mail across every connection (item 25): a connection already
 * stops after a few, but a new connection is cheap, so the e-mail itself waits after
 * [maxWrong] wrong tries within [windowMs].
 */
class SignInGuard(
    private val maxWrong: Int = 10,
    private val windowMs: Long = 60L * 60 * 1000,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private class Tries(var count: Int, val since: Long)

    private val tries = ConcurrentHashMap<String, Tries>()

    fun locked(email: String): Boolean {
        val entry = tries[email.lowercase()] ?: return false
        if (now() - entry.since > windowMs) {
            tries.remove(email.lowercase())
            return false
        }
        return entry.count >= maxWrong
    }

    fun wrong(email: String) {
        val t = now()
        tries.compute(email.lowercase()) { _, old -> if (old == null || t - old.since > windowMs) Tries(1, t) else old.apply { count++ } }
        if (tries.size > 20_000) tries.entries.removeIf { t - it.value.since > windowMs }
    }

    fun right(email: String) {
        tries.remove(email.lowercase())
    }
}

/** What [helloIdentity] decided: the id this connection is, and words for the player, if any. */
data class HelloId(val id: String, val words: String? = null, val close: Boolean = false)

/**
 * The player a hello may be (item 25). An id that this device's key does not open is not
 * given: an app from before 3.0 is told to update; a 3.0 app becomes a new guest of its own,
 * the same one on every connection of that device, and can sign in to get its account back.
 */
suspend fun helloIdentity(keys: PlayerKeys, asked: String?, key: String): HelloId {
    val id = PlayerKeys.cleanId(asked) ?: java.util.UUID.randomUUID().toString()
    return when (keys.admit(id, key)) {
        PlayerKeys.Verdict.OPEN, PlayerKeys.Verdict.CLAIMED -> HelloId(id)
        PlayerKeys.Verdict.NEEDS_UPDATE -> HelloId(id, PlayerKeys.NEEDS_UPDATE_WORDS, close = true)
        PlayerKeys.Verdict.WRONG_KEY -> {
            val guest = PlayerKeys.guestIdFor(key.trim(), id)
            keys.admit(guest, key)
            HelloId(guest, PlayerKeys.WRONG_KEY_WORDS)
        }
    }
}
