package com.teera.server

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.KeyFactory
import java.security.Signature
import java.security.interfaces.ECPrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import java.time.Duration
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.slf4j.LoggerFactory

private val log = LoggerFactory.getLogger("Apns")

/**
 * Notifications to iPhones, straight to Apple (APNs, its HTTP/2 interface), signed with
 * Ali's Apple key (the .p8 file from the developer account, kept in Render, never in the
 * code). No Firebase on the iPhone: the Swift app hands over Apple's own device token.
 *
 * A build from Xcode talks to Apple's test service and a TestFlight or App Store build to
 * the real one; the same key works for both, so a token the real one does not know is
 * tried once on the test one, and remembered there.
 */
class ApnsSender(
    /** The .p8 file's text: "-----BEGIN PRIVATE KEY-----" and the rest. */
    p8: String,
    private val keyId: String,
    private val teamId: String,
    /** The iPhone app's bundle id. */
    private val topic: String = "com.teera.ios",
    /** Apple's two addresses; a test points them at a stand-in. */
    private val live: String = "https://api.push.apple.com",
    private val sandbox: String = "https://api.sandbox.push.apple.com",
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val key = KeyFactory.getInstance("EC").generatePrivate(
        PKCS8EncodedKeySpec(
            Base64.getDecoder().decode(
                p8.replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "")
                    .replace("\\s".toRegex(), ""),
            ),
        ),
    ) as ECPrivateKey

    private val http = HttpClient.newBuilder()
        .version(HttpClient.Version.HTTP_2)
        .connectTimeout(Duration.ofSeconds(10))
        .build()

    /** Tokens that only Apple's test service knows (builds straight from Xcode). */
    private val onSandbox: MutableSet<String> = ConcurrentHashMap.newKeySet()

    @Volatile private var jwt: String? = null
    @Volatile private var jwtMadeAt = 0L

    fun send(device: String, title: String, body: String, data: Map<String, String>): Sent {
        val payload = buildJsonObject {
            putJsonObject("aps") {
                putJsonObject("alert") {
                    put("title", title)
                    put("body", body)
                }
                put("sound", "default")
            }
            // The tap's way in: the room's code and the kind, as on Android.
            data.forEach { (k, v) -> if (k != "aps") put(k, v) }
        }.toString()
        val first = if (device in onSandbox) sandbox else live
        val (status, reason) = post(first, device, payload)
        if (status in 200..299) return Sent.OK
        if (first == live && reason == "BadDeviceToken") {
            val (again, why) = post(sandbox, device, payload)
            if (again in 200..299) {
                onSandbox += device
                return Sent.OK
            }
            return verdict(again, why)
        }
        return verdict(status, reason)
    }

    /**
     * Item 22: the iPhone's Live Activity (lock screen and Dynamic Island) told the table's
     * state, through the activity's own push address. "end" for a match that is over: it stays
     * on the lock screen ten minutes with the result, then goes. Keys as TeeraLive.swift reads them.
     */
    fun sendLive(activity: String, data: Map<String, String>): Sent {
        val state = com.teera.core.LiveState.fromMap(data) ?: return Sent.FAILED
        val now = clock() / 1000
        val over = !state.ongoing
        val payload = buildJsonObject {
            putJsonObject("aps") {
                put("timestamp", now)
                put("event", if (over) "end" else "update")
                putJsonObject("content-state") {
                    put("kind", state.kind)
                    put("us", state.us)
                    put("them", state.them)
                    put("target", state.target)
                    put("name", state.name)
                    put("endsAt", if (state.left > 0) (clock() + state.left) / 1000.0 else 0.0)
                    put("seated", state.seated)
                    put("won", state.won)
                    if (state.label.isNotBlank()) put("label", state.label)
                    if (state.teamA.isNotBlank()) put("teamA", state.teamA)
                    if (state.teamB.isNotBlank()) put("teamB", state.teamB)
                }
                put("stale-date", now + 15 * 60)
                if (over) put("dismissal-date", now + 10 * 60)
            }
        }.toString()
        // Apple lets few loud ones through: this player's turn and the result, at once; the rest when it suits.
        val urgent = state.kind == com.teera.core.LiveState.MINE || over
        val type = "liveactivity"
        val liveTopic = "$topic.push-type.liveactivity"
        val first = if (activity in onSandbox) sandbox else live
        val (status, reason) = post(first, activity, payload, type, liveTopic, if (urgent) "10" else "5")
        if (status in 200..299) return Sent.OK
        if (first == live && reason == "BadDeviceToken") {
            val (again, why) = post(sandbox, activity, payload, type, liveTopic, if (urgent) "10" else "5")
            if (again in 200..299) {
                onSandbox += activity
                return Sent.OK
            }
            return verdict(again, why)
        }
        return verdict(status, reason)
    }

    private fun verdict(status: Int, reason: String): Sent = when {
        // The app was removed, or notifications for it switched off for good.
        status == 410 || reason == "Unregistered" || reason == "BadDeviceToken" -> Sent.GONE
        else -> {
            log.warn("Apple refused a notification: {} {}", status, reason)
            Sent.FAILED
        }
    }

    private fun post(
        base: String, device: String, payload: String,
        type: String = "alert", pushTopic: String = topic, priority: String = "10",
    ): Pair<Int, String> {
        val response = http.send(
            HttpRequest.newBuilder(URI("$base/3/device/$device"))
                .timeout(Duration.ofSeconds(15))
                .header("authorization", "bearer ${token()}")
                .header("apns-topic", pushTopic)
                .header("apns-push-type", type)
                .header("apns-priority", priority)
                .POST(HttpRequest.BodyPublishers.ofString(payload))
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        val reason = Regex("\"reason\"\\s*:\\s*\"([A-Za-z]+)\"").find(response.body())?.groupValues?.get(1).orEmpty()
        return response.statusCode() to reason
    }

    /** Apple's pass: ES256, made again every 50 minutes (Apple wants 20 to 60). */
    internal fun token(): String {
        val now = clock()
        jwt?.takeIf { now - jwtMadeAt < 50 * 60_000 }?.let { return it }
        val header = encode("""{"alg":"ES256","kid":"$keyId"}""")
        val claims = encode("""{"iss":"$teamId","iat":${now / 1000}}""")
        val der = Signature.getInstance("SHA256withECDSA").apply {
            initSign(key)
            update("$header.$claims".toByteArray())
        }.sign()
        val made = "$header.$claims.${Base64.getUrlEncoder().withoutPadding().encodeToString(rawSignature(der))}"
        jwt = made
        jwtMadeAt = now
        return made
    }

    private fun encode(text: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(text.toByteArray())

    companion object {
        /**
         * Java signs ECDSA as DER (a sequence of two integers); a JWT wants the two numbers
         * side by side, 32 bytes each.
         */
        internal fun rawSignature(der: ByteArray): ByteArray {
            var at = 2
            if (der[1].toInt() and 0x80 != 0) at += der[1].toInt() and 0x7f
            fun integer(): ByteArray {
                check(der[at].toInt() == 0x02) { "not a DER signature" }
                val length = der[at + 1].toInt() and 0xff
                val bytes = der.copyOfRange(at + 2, at + 2 + length)
                at += 2 + length
                val trimmed = bytes.dropWhile { it.toInt() == 0 }.toByteArray()
                return ByteArray(32 - trimmed.size) + trimmed
            }
            return integer() + integer()
        }
    }
}
