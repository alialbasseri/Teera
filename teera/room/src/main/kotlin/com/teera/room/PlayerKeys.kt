package com.teera.room

import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Who may say hello as a player (item 25).
 *
 * A player's id is no secret: it rides in every seat, ranking line and invite, so it cannot
 * prove who is talking. Each device therefore keeps a key of its own, made on the device and
 * never shown to anybody, and sends it with every hello. The first device to say hello with a
 * key for an id that has none keeps that id from then on; after that the id opens only for a
 * key it already knows. Signing in to an account (Google, Facebook, Apple, e-mail) proves the
 * person, so it adds the device's key to the account's player: a phone and a computer can
 * both be the same player.
 *
 * Only the keys' SHA-256 is kept, in the books (blob "pkey:<id>"), with a copy in memory.
 * An app from before 3.0 says hello with no key: it may still play as an id that no device
 * has claimed yet, and is told to update once one has.
 */
class PlayerKeys(private val records: Records = Records.NONE) {

    /** Player id → the hashes of the keys that open it, oldest first. */
    private val known = ConcurrentHashMap<String, List<String>>()

    enum class Verdict { OPEN, CLAIMED, NEEDS_UPDATE, WRONG_KEY }

    /** Whether [key] may be [playerId]; claims the id for [key] when nobody has yet. */
    suspend fun admit(playerId: String, key: String): Verdict {
        val clean = key.trim()
        val hashes = hashesOf(playerId)
        if (!isKey(clean)) return if (hashes.isEmpty()) Verdict.OPEN else Verdict.NEEDS_UPDATE
        val hash = sha256(clean)
        return when {
            hashes.isEmpty() -> { store(playerId, listOf(hash)); Verdict.CLAIMED }
            hash in hashes -> Verdict.OPEN
            else -> Verdict.WRONG_KEY
        }
    }

    /** A sign-in proved the person: this device's [key] opens [playerId] from now on too. */
    suspend fun addDevice(playerId: String, key: String) {
        val clean = key.trim()
        if (!isKey(clean)) return
        val hash = sha256(clean)
        val hashes = hashesOf(playerId)
        if (hash in hashes) return
        store(playerId, (hashes + hash).takeLast(MAX_DEVICES))
    }

    /** The player is gone (account deleted): no key opens the id any more, and none is kept. */
    fun forget(playerId: String) {
        known[playerId] = emptyList()
        runCatching { records.saveBlob(blobKey(playerId), "") }
    }

    private suspend fun hashesOf(playerId: String): List<String> =
        known[playerId] ?: run {
            val saved = runCatching { records.loadBlob(blobKey(playerId)) }.getOrNull().orEmpty()
            val hashes = saved.split(',').map { it.trim() }.filter { it.length == 64 }
            known.putIfAbsent(playerId, hashes) ?: hashes
        }

    private fun store(playerId: String, hashes: List<String>) {
        known[playerId] = hashes
        runCatching { records.saveBlob(blobKey(playerId), hashes.joinToString(",")) }
    }

    companion object {
        /** A phone, a tablet, a computer, the web...: more than anybody plays on. */
        const val MAX_DEVICES = 8

        /** What a refused hello hears: the app shows these words. */
        const val WRONG_KEY_WORDS = "هذا الحساب مربوط بجهاز ثاني. سجّل دخول بحسابك حتى يرجعلك"
        const val NEEDS_UPDATE_WORDS = "حسابك صار محمي بالنسخة الجديدة. حدّث اللعبة حتى تكمل"

        /** A device's key: 32 to 100 letters, digits, '-' or '_' (the app makes 43). */
        fun isKey(key: String): Boolean =
            key.length in 32..100 && key.all { it.isLetterOrDigit() || it == '-' || it == '_' }

        /** An id as the server accepts it from a hello: what the app makes, nothing longer. */
        fun cleanId(id: String?): String? =
            id?.trim()?.takeIf { it.isNotEmpty() && it.length <= 64 && it.all { c -> c.isLetterOrDigit() || c == '-' || c == '_' } }

        /**
         * The guest a device becomes when its key does not open the id it asked for: made from
         * the key and that id, so every connection of the device lands on the same one.
         */
        fun guestIdFor(key: String, asked: String): String {
            val h = sha256("teera-guest:$key:$asked")
            return "${h.substring(0, 8)}-${h.substring(8, 12)}-${h.substring(12, 16)}-${h.substring(16, 20)}-${h.substring(20, 32)}"
        }

        private fun blobKey(playerId: String) = "pkey:" + playerId.take(64)

        fun sha256(text: String): String =
            MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
