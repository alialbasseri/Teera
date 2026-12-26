package com.teera.server

import com.teera.room.ANDROID_PUSH
import com.teera.room.LIVE_ACTIVITY_PUSH
import com.teera.room.LIVE_TOO

import com.teera.room.Pusher
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.time.Duration
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.slf4j.LoggerFactory

private val log = LoggerFactory.getLogger("Fcm")

/**
 * Where the players' notification addresses are kept between restarts. A player may have
 * several (a phone, an iPhone, a browser, a computer): they are kept together, one a line,
 * newest first ([joinTokens]), so the books need only the one column.
 */
interface TokenStore {
    fun save(playerId: String, token: String?) {}
    fun load(playerId: String): String? = null
}

/**
 * Sends notifications through Firebase Cloud Messaging (its HTTP v1 interface), signed
 * in with the project's service account: the key Ali put in Render, never in the code.
 * Everything happens on one background thread, so a slow Google never holds a table up.
 */
class FcmPusher(
    serviceAccount: String,
    private val store: TokenStore = object : TokenStore {},
    /** Google's messaging address; a test points it at a stand-in. */
    private val fcmBase: String = "https://fcm.googleapis.com",
    /** Told how each notification went (its kind, and whether Google took it), for the page's numbers. */
    private val onResult: (playerId: String, kind: String, sent: Boolean) -> Unit = { _, _, _ -> },
    /** The iPhones' way ("apns:" addresses), straight to Apple; null until Ali's Apple key is in Render. */
    private val apns: ApnsSender? = null,
    /** The computers' way ("poll:" addresses): kept here until the Windows app asks for them. */
    private val box: PollBox? = null,
) : Pusher {
    private val account = Json.parseToJsonElement(serviceAccount).jsonObject
    private val email = account.text("client_email")
    private val project = account.text("project_id")
    private val tokenUri = account["token_uri"]?.jsonPrimitive?.content ?: "https://oauth2.googleapis.com/token"
    private val key = KeyFactory.getInstance("RSA").generatePrivate(
        PKCS8EncodedKeySpec(
            Base64.getDecoder().decode(
                account.text("private_key")
                    .replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "")
                    .replace("\\s".toRegex(), ""),
            ),
        ),
    )

    private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()
    private val sender = ThreadPoolExecutor(
        1, 1, 0, TimeUnit.MILLISECONDS, LinkedBlockingQueue(50_000),
        { task -> Thread(task, "push").apply { isDaemon = true } },
        ThreadPoolExecutor.DiscardPolicy(),
    )
    private val tokens = ConcurrentHashMap<String, List<String>>()

    @Volatile private var access: String? = null
    @Volatile private var accessUntil = 0L

    override fun remember(playerId: String, token: String) {
        val before = tokensOf(playerId)
        val bare = token.removePrefix(ANDROID_PUSH)
        val after = if (token.startsWith(LIVE_ACTIVITY_PUSH)) {
            // A Live Activity's address lasts one match: only the newest is kept, beside the devices.
            before.filter { !it.startsWith(LIVE_ACTIVITY_PUSH) } + token
        } else {
            // The same phone seen before item 22 without the Android mark is the same address, once.
            val devices = before.filter { !it.startsWith(LIVE_ACTIVITY_PUSH) && it != token && it != bare && it.removePrefix(ANDROID_PUSH) != bare }
            (listOf(token) + devices).take(MAX_TOKENS) + before.filter { it.startsWith(LIVE_ACTIVITY_PUSH) }
        }
        if (after != before) {
            tokens[playerId] = after
            sender.execute { runCatching { store.save(playerId, joinTokens(after)) } }
        }
    }

    override fun canReach(playerId: String): Boolean = tokensOf(playerId).any { reachable(it) }

    /** An address this server can use now: an iPhone's needs the Apple key, a computer's the box. */
    private fun reachable(token: String): Boolean = when {
        // A Live Activity's address takes no notification, only the table's state (live).
        token.startsWith(LIVE_ACTIVITY_PUSH) -> false
        token.startsWith(APNS) -> apns != null
        token.startsWith(POLL) -> box != null
        else -> true
    }

    private fun tokensOf(playerId: String): List<String> =
        tokens[playerId] ?: splitTokens(runCatching { store.load(playerId) }.getOrNull()).also {
            if (it.isNotEmpty()) tokens[playerId] = it
        }

    /** An address the service says is gone (the app removed, the browser cleared): never used again. */
    private fun forget(playerId: String, token: String) {
        val after = tokensOf(playerId) - token
        if (after.isEmpty()) tokens.remove(playerId) else tokens[playerId] = after
        runCatching { store.save(playerId, joinTokens(after)) }
    }

    /** Waits for every notification so far to go out. For tests. */
    fun flush() {
        sender.submit {}.get(30, TimeUnit.SECONDS)
    }

    override fun notify(playerId: String, title: String, body: String, data: Map<String, String>) {
        sender.execute {
            val kind = data["kind"] ?: "other"
            var sent = false
            var tried = false
            for (token in tokensOf(playerId)) {
                if (!reachable(token)) continue
                // Item 22: these phones show this one as the status bar's countdown already.
                if (data[LIVE_TOO] == "1" && token.startsWith(ANDROID_PUSH)) continue
                tried = true
                val result = try {
                    when {
                        token.startsWith(APNS) -> apns!!.send(token.removePrefix(APNS), title, body, data)
                        token.startsWith(POLL) -> box!!.put(token, title, body, data)
                        else -> sendToGoogle(token, title, body, data)
                    }
                } catch (e: Exception) {
                    log.warn("could not send a notification: {}", e.message)
                    Sent.FAILED
                }
                when (result) {
                    Sent.OK -> sent = true
                    Sent.GONE -> forget(playerId, token)
                    Sent.FAILED -> Unit
                }
            }
            if (tried) onResult(playerId, kind, sent)
        }
    }

    /**
     * Item 22: the table's state for the status bar of a player who left the app at a table.
     * Android phones get it as a quiet push (data only, no notification of its own; the app
     * draws the Live Update); an iPhone's Live Activity straight from Apple. Browsers and
     * computers get nothing: they have no status bar capsule.
     */
    override fun live(playerId: String, data: Map<String, String>) {
        sender.execute {
            for (token in tokensOf(playerId)) {
                val result = try {
                    when {
                        token.startsWith(ANDROID_PUSH) -> sendLiveToGoogle(token.removePrefix(ANDROID_PUSH), data)
                        token.startsWith(LIVE_ACTIVITY_PUSH) -> apns?.sendLive(token.removePrefix(LIVE_ACTIVITY_PUSH), data) ?: continue
                        else -> continue
                    }
                } catch (e: Exception) {
                    log.warn("could not send the table's state: {}", e.message)
                    Sent.FAILED
                }
                if (result == Sent.GONE) forget(playerId, token)
            }
        }
    }

    private fun sendLiveToGoogle(token: String, data: Map<String, String>): Sent {
        val message = buildJsonObject {
            putJsonObject("message") {
                put("token", token)
                putJsonObject("data") { data.forEach { (k, v) -> put(k, v) } }
                putJsonObject("android") {
                    // Wakes the phone's app for a moment, as a turn should; a newer state replaces an older one waiting.
                    put("priority", "HIGH")
                    put("collapse_key", "live")
                    put("ttl", "300s")
                }
            }
        }
        return postToGoogle(message.toString())
    }

    /** An Android phone or a browser, through Firebase. */
    private fun sendToGoogle(address: String, title: String, body: String, data: Map<String, String>): Sent {
        val token = address.removePrefix(ANDROID_PUSH)
        val message = buildJsonObject {
            putJsonObject("message") {
                put("token", token)
                putJsonObject("notification") {
                    put("title", title)
                    put("body", body)
                }
                putJsonObject("data") { data.forEach { (k, v) -> put(k, v) } }
                putJsonObject("android") {
                    put("priority", "HIGH")
                    putJsonObject("notification") {
                        put("channel_id", "teera")
                        put("sound", "default")
                    }
                }
                // A browser: the game's icon, and a tap opens the game's page.
                putJsonObject("webpush") {
                    putJsonObject("headers") { put("Urgency", "high") }
                    putJsonObject("notification") {
                        put("icon", "${WEB_PAGE}icon.png")
                        put("dir", "rtl")
                        put("lang", "ar")
                    }
                    putJsonObject("fcm_options") { put("link", WEB_PAGE + (data["code"]?.let { "?room=$it" } ?: "")) }
                }
            }
        }
        return postToGoogle(message.toString())
    }

    private fun postToGoogle(message: String): Sent {
        val response = http.send(
            HttpRequest.newBuilder(URI("$fcmBase/v1/projects/$project/messages:send"))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Bearer ${accessToken()}")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(message))
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        return when {
            response.statusCode() in 200..299 -> Sent.OK
            // The app was removed, or the address went stale: stop using it.
            response.statusCode() == 404 || "UNREGISTERED" in response.body() -> Sent.GONE
            else -> {
                log.warn("notification refused: {} {}", response.statusCode(), response.body().take(300))
                Sent.FAILED
            }
        }
    }

    /** A short-lived pass from Google, made from the service account and kept until near its end. */
    private fun accessToken(): String {
        val now = System.currentTimeMillis()
        access?.takeIf { now < accessUntil }?.let { return it }
        val seconds = now / 1000
        val header = encode("""{"alg":"RS256","typ":"JWT"}""")
        val claims = encode(
            buildJsonObject {
                put("iss", email)
                put("scope", "https://www.googleapis.com/auth/firebase.messaging")
                put("aud", tokenUri)
                put("iat", seconds)
                put("exp", seconds + 3600)
            }.toString(),
        )
        val signer = Signature.getInstance("SHA256withRSA").apply {
            initSign(key)
            update("$header.$claims".toByteArray())
        }
        val jwt = "$header.$claims.${Base64.getUrlEncoder().withoutPadding().encodeToString(signer.sign())}"
        val response = http.send(
            HttpRequest.newBuilder(URI(tokenUri))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(
                    HttpRequest.BodyPublishers.ofString(
                        "grant_type=" + URLEncoder.encode("urn:ietf:params:oauth:grant-type:jwt-bearer", Charsets.UTF_8) +
                            "&assertion=" + jwt,
                    ),
                )
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        check(response.statusCode() == 200) { "Google refused the service account: ${response.statusCode()}" }
        val answer = Json.parseToJsonElement(response.body()).jsonObject
        val token = answer.text("access_token")
        val lasts = answer["expires_in"]?.jsonPrimitive?.content?.toLongOrNull() ?: 3600
        access = token
        accessUntil = now + (lasts - 300) * 1000
        return token
    }

    /** A JWT with [JsonObject] parts, made by hand: base64url, no padding. */
    private fun encode(text: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(text.toByteArray())

    private fun JsonObject.text(name: String) =
        get(name)?.jsonPrimitive?.content ?: error("the service account has no $name")
}

/** How one notification to one address went. */
enum class Sent { OK, GONE, FAILED }

/** An iPhone's address, as its app sends it: "apns:" and Apple's device token in hex. */
const val APNS = "apns:"

/** A computer's address: "poll:" and a random name the Windows app made for itself. */
const val POLL = "poll:"

/** At most this many devices per player; the oldest goes first. */
const val MAX_TOKENS = 5

/** The game in a browser, where a tap on a browser's notification leads. */
const val WEB_PAGE = "https://teera.techvisi0n.com/play/"

fun joinTokens(tokens: List<String>): String? = tokens.takeIf { it.isNotEmpty() }?.joinToString("\n")

fun splitTokens(saved: String?): List<String> = saved?.split('\n')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
