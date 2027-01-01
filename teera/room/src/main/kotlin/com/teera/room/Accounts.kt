package com.teera.room

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Players kept under an email and a password, so a phone lost or changed, or the game on
 * a computer, finds the same player: name, record, ranking, cups. Only a slow salted hash
 * of the password is kept (PBKDF2), never the password.
 */
object Accounts {
    private const val ITERATIONS = 120_000
    private const val BITS = 256
    private val random = SecureRandom()

    /** A plausible email: something, an @, a dotted domain. */
    fun cleanEmail(email: String): String? =
        email.trim().lowercase().takeIf { it.length in 6..120 && Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(it) }

    fun passwordProblem(password: String): String? = when {
        password.length < 6 -> "الرمز لازم يكون 6 حروف أو أكثر"
        password.length > 64 -> "الرمز طويل هواية"
        else -> null
    }

    /** "pbkdf2$iterations$salt$hash", base64. */
    fun secretOf(password: String): String {
        val salt = ByteArray(16).also(random::nextBytes)
        return "pbkdf2$" + ITERATIONS + "$" + b64(salt) + "$" + b64(hash(password, salt, ITERATIONS))
    }

    fun matches(password: String, secret: String): Boolean {
        val parts = secret.split('$')
        if (parts.size != 4 || parts[0] != "pbkdf2") return false
        val iterations = parts[1].toIntOrNull() ?: return false
        val salt = runCatching { Base64.getDecoder().decode(parts[2]) }.getOrNull() ?: return false
        val expected = runCatching { Base64.getDecoder().decode(parts[3]) }.getOrNull() ?: return false
        return java.security.MessageDigest.isEqual(hash(password, salt, iterations), expected)
    }

    private fun hash(password: String, salt: ByteArray, iterations: Int): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(password.toCharArray(), salt, iterations, BITS)).encoded

    private fun b64(bytes: ByteArray) = Base64.getEncoder().encodeToString(bytes)
}
