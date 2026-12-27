package com.teera.room

import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.origin
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/** One try at the developer's door, for the «الدخول» tab: when, from where, how, as whom, and whether it opened. */
@Serializable
data class AdminLogin(
    val at: Long,
    val ok: Boolean,
    val ip: String,
    /** "google", "password", "key" (the old ADMIN_KEY) or "logout". */
    val method: String,
    val who: String = "",
    val note: String = "",
)

/**
 * Who may open the developer's page, without the password ever riding in the address.
 *
 * The door is Sign in with Google for the emails in Render's ADMIN_EMAILS, or a username and
 * password (ADMIN_USER, and ADMIN_PASSWORD_HASH made by `gradlew :server:adminPasswordHash`).
 * Either one hands the browser a random session token in an HttpOnly, Secure, SameSite=Strict
 * cookie; the server keeps only the token's SHA-256, for 30 days, in the books so a deploy
 * does not sign the developer out.
 *
 * Until either is set up the old ADMIN_KEY still opens the page ([keyMode]), so the live panel
 * never locks its owner out, and the page says in red to set them.
 */
class AdminAuth(
    emails: String? = null,
    user: String? = null,
    passwordHash: String? = null,
    legacyKey: String? = null,
    private val records: Records = Records.NONE,
    private val now: () -> Long = System::currentTimeMillis,
) {
    val emails: Set<String> = emails.orEmpty().split(',', ';', ' ', '\n')
        .map { it.trim().lowercase() }.filter { '@' in it && it.length <= 120 }.toSet()
    private val user = user?.trim().orEmpty()
    private val hash = passwordHash?.trim().orEmpty()
    val key = legacyKey?.trim().orEmpty()

    /** A username and a well-formed hash are both set. */
    val passwordReady: Boolean = this.user.isNotEmpty() && PasswordHash.isHash(hash)

    /** Neither Google nor a username is set up: the old ADMIN_KEY still opens the page. */
    val keyMode: Boolean = this.emails.isEmpty() && !passwordReady

    /** Token hash → when it ends. */
    private val sessions = ConcurrentHashMap<String, Long>()
    /** Token hash → who opened it (the Google email or the username), for the audit log. */
    private val whoOf = ConcurrentHashMap<String, String>()
    private val logins = java.util.concurrent.ConcurrentLinkedDeque<AdminLogin>()

    private class Tries(var count: Int, var since: Long, var lockedUntil: Long = 0)
    private val tries = ConcurrentHashMap<String, Tries>()
    /** Every wrong try from anywhere, so changing addresses does not get around the lock. */
    private val allWrong = java.util.concurrent.ConcurrentLinkedDeque<Long>()

    // -- sessions ---------------------------------------------------------------------

    /** A new session; the browser keeps the token, the server only its hash. */
    fun open(who: String = ""): String {
        val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        sweep()
        sessions[sha256(token)] = now() + SESSION_MS
        if (who.isNotBlank()) whoOf[sha256(token)] = who.trim().take(120)
        saveSessions()
        return token
    }

    fun valid(token: String?): Boolean {
        if (token.isNullOrBlank() || token.length > 100) return false
        val until = sessions[sha256(token)] ?: return false
        return until > now()
    }

    fun close(token: String?) {
        if (token.isNullOrBlank()) return
        whoOf.remove(sha256(token))
        if (sessions.remove(sha256(token)) != null) saveSessions()
    }

    /** Who is behind [call]'s session, for the audit log: their email or username; the old key; or "". */
    fun whoIs(call: ApplicationCall): String {
        val token = call.request.cookies[COOKIE]
        if (!token.isNullOrBlank() && token.length <= 100) whoOf[sha256(token)]?.let { return it }
        return if (keyMode && call.hasAdminKey(key)) "ADMIN_KEY" else ""
    }

    /** Whether [call] may use the developer's page: a live session, or the old key while nothing else is set. */
    fun allows(call: ApplicationCall): Boolean =
        valid(call.request.cookies[COOKIE]) || (keyMode && call.hasAdminKey(key))

    // -- checking -----------------------------------------------------------------------

    /** Seconds [ip] must still wait after too many wrong tries; 0 when it may try. */
    fun lockedFor(ip: String): Long {
        val t = now()
        val mine = tries[ip]?.lockedUntil ?: 0
        while (allWrong.peekFirst()?.let { t - it > LOCK_MS } == true) allWrong.pollFirst()
        val everyone = if (allWrong.size >= GLOBAL_LIMIT) (allWrong.peekFirst() ?: t) + LOCK_MS else 0
        return (maxOf(mine, everyone) - t).coerceAtLeast(0) / 1000
    }

    private fun wrong(ip: String) {
        val t = now()
        allWrong.addLast(t)
        val mine = tries.compute(ip) { _, old ->
            if (old == null || t - old.since > LOCK_MS) Tries(1, t) else old.apply { count++ }
        }!!
        if (mine.count >= MAX_TRIES) mine.lockedUntil = t + LOCK_MS
        if (tries.size > 5_000) tries.entries.removeIf { t - it.value.since > LOCK_MS }
    }

    /** The username and password; false when either is wrong (or they are not set up). */
    fun checkPassword(ip: String, name: String, password: String): Boolean {
        val ok = passwordReady &&
            MessageDigest.isEqual(name.trim().toByteArray(), user.toByteArray()) &&
            PasswordHash.verify(password, hash)
        if (ok) tries.remove(ip) else wrong(ip)
        log(AdminLogin(now(), ok, ip, "password", name.trim().take(60), if (ok) "" else "غلط"))
        return ok
    }

    /** A Google email checked by Google itself; false unless it is in ADMIN_EMAILS. */
    fun checkGoogle(ip: String, email: String?): Boolean {
        val clean = email?.trim()?.lowercase().orEmpty()
        val ok = clean.isNotEmpty() && clean in emails
        if (ok) tries.remove(ip) else wrong(ip)
        log(AdminLogin(now(), ok, ip, "google", clean.take(120), if (ok) "" else if (clean.isEmpty()) "Google ما أكّد" else "مو بالقائمة"))
        return ok
    }

    /** The old key, while nothing else is set up. */
    fun checkKey(ip: String, given: String): Boolean {
        val ok = keyMode && key.length >= 6 && given.isNotEmpty() &&
            MessageDigest.isEqual(given.toByteArray(), key.toByteArray())
        if (ok) tries.remove(ip) else wrong(ip)
        log(AdminLogin(now(), ok, ip, "key", "", if (ok) "" else "غلط"))
        return ok
    }

    fun loggedOut(ip: String) = log(AdminLogin(now(), true, ip, "logout"))

    // -- the log --------------------------------------------------------------------------

    /** Newest first. */
    fun logins(): List<AdminLogin> = logins.toList().sortedByDescending { it.at }

    private fun log(entry: AdminLogin) {
        logins.addFirst(entry)
        while (logins.size > LOG_SIZE) logins.pollLast()
        org.slf4j.LoggerFactory.getLogger("Admin").info(
            "admin login {} {} ip={} {}", if (entry.ok) "ok" else "FAILED", entry.method, entry.ip, entry.who,
        )
        runCatching {
            records.saveSetting(LOG_KEY, com.teera.core.Protocol.json.encodeToString(ListSerializer(AdminLogin.serializer()), logins()))
        }
    }

    // -- the books ------------------------------------------------------------------------

    private fun sweep() {
        val t = now()
        sessions.entries.removeIf { it.value <= t }
        whoOf.keys.removeIf { !sessions.containsKey(it) }
    }

    private fun saveSessions() {
        sweep()
        // hash:until, then :who in base64 when known (older saves have no third part).
        runCatching {
            records.saveSetting(SESSIONS_KEY, sessions.entries.joinToString(",") { (hash, until) ->
                "$hash:$until" + (whoOf[hash]?.let { ":" + Base64.getUrlEncoder().withoutPadding().encodeToString(it.toByteArray()) } ?: "")
            })
        }
    }

    /** Reads the sessions and the log back after a restart; false when the books said nothing. */
    suspend fun load(): Boolean {
        val saved = runCatching { records.loadSettings() }.getOrNull().orEmpty()
        if (saved.isEmpty()) return false
        saved[SESSIONS_KEY].orEmpty().split(',').forEach { pair ->
            val parts = pair.split(':')
            val hash = parts[0]
            val until = parts.getOrNull(1)?.toLongOrNull() ?: return@forEach
            if (hash.length == 64 && until > now()) {
                sessions.putIfAbsent(hash, until)
                parts.getOrNull(2)?.let { runCatching { String(Base64.getUrlDecoder().decode(it)) }.getOrNull() }
                    ?.takeIf { it.isNotBlank() }?.let { whoOf.putIfAbsent(hash, it) }
            }
        }
        saved[LOG_KEY]?.let { text ->
            runCatching { com.teera.core.Protocol.json.decodeFromString(ListSerializer(AdminLogin.serializer()), text) }
                .getOrNull()?.let { old ->
                    val known = logins.toSet()
                    old.filter { it !in known }.forEach { logins.addLast(it) }
                    while (logins.size > LOG_SIZE) logins.pollLast()
                }
        }
        return true
    }

    companion object {
        const val COOKIE = "teera_admin"
        const val SESSION_MS = 30L * 24 * 60 * 60 * 1000
        const val MAX_TRIES = 5
        const val LOCK_MS = 15L * 60 * 1000
        /** Wrong tries from all addresses together within [LOCK_MS] before every password try waits. */
        const val GLOBAL_LIMIT = 30
        const val LOG_SIZE = 150
        private const val SESSIONS_KEY = "adminSessions"
        private const val LOG_KEY = "adminLogins"

        fun sha256(text: String): String =
            MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

        /** The cookie that carries [token] (or clears it, with an empty one). */
        fun cookie(token: String): String {
            val age = if (token.isEmpty()) 0 else SESSION_MS / 1000
            return "$COOKIE=$token; Path=/admin; Max-Age=$age; HttpOnly; Secure; SameSite=Strict"
        }
    }
}

/** The caller's address: Render (behind Cloudflare) says it in a header; the socket's otherwise. */
internal fun ApplicationCall.clientIp(): String {
    val headers = request.headers
    val ip = headers["CF-Connecting-IP"]
        ?: headers["True-Client-IP"]
        ?: headers["X-Forwarded-For"]?.substringBefore(',')
        ?: request.origin.remoteHost
    return ip.trim().filter { it.isLetterOrDigit() || it == '.' || it == ':' }.take(45).ifEmpty { "?" }
}

/**
 * The developer's password as Render keeps it: PBKDF2 with SHA-256, never the password itself.
 * Written `pbkdf2-sha256$<iterations>$<salt>$<hash>` (base64), as `:server:adminPasswordHash` prints it.
 */
object PasswordHash {
    private const val PREFIX = "pbkdf2-sha256"
    private const val ITERATIONS = 210_000

    fun make(password: String, iterations: Int = ITERATIONS): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val b64 = Base64.getEncoder()
        return "$PREFIX\$$iterations\$${b64.encodeToString(salt)}\$${b64.encodeToString(derive(password, salt, iterations))}"
    }

    fun isHash(text: String): Boolean = parse(text) != null

    fun verify(password: String, stored: String): Boolean {
        val (iterations, salt, expected) = parse(stored) ?: return false
        if (password.isEmpty() || password.length > 200) return false
        return MessageDigest.isEqual(derive(password, salt, iterations), expected)
    }

    private fun parse(text: String): Triple<Int, ByteArray, ByteArray>? = runCatching {
        val parts = text.trim().split('$')
        if (parts.size != 4 || parts[0] != PREFIX) return null
        val iterations = parts[1].toInt().takeIf { it in 10_000..5_000_000 } ?: return null
        val decoder = Base64.getDecoder()
        Triple(iterations, decoder.decode(parts[2]), decoder.decode(parts[3]).takeIf { it.size == 32 } ?: return null)
    }.getOrNull()

    private fun derive(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }
}
