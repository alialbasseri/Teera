package com.teera.server

import com.teera.core.ServerMessage
import com.teera.room.Identities
import com.teera.room.Identity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.slf4j.LoggerFactory
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/** The game's Google sign-in client (Firebase project teera-eb215). Public. */
const val GOOGLE_CLIENT_ID = "825571352727-r83q4e8edtt9qtefi5qh845pi8d33que.apps.googleusercontent.com"

/** The iPhone app's bundle id: what Apple's sign-in tokens are made for. Public. */
const val APPLE_BUNDLE_ID = "com.teera.ios"

/** The game's Facebook app ("Teera"). Public. */
const val FACEBOOK_APP_ID = "1052862467842734"

/**
 * Checks Google and Facebook sign-ins with Google and Facebook themselves.
 *
 * Google: the phone sends the ID token; Google's tokeninfo says whether it is real, which app
 * it was made for (it must be ours) and the verified email.
 *
 * Facebook: the phone sends the access token; Facebook says which app it belongs to (it must
 * be ours), then who it is. Facebook only offers its login on a phone that has the client
 * token, which lives in Render (FACEBOOK_CLIENT_TOKEN) and reaches phones from here.
 */
class SocialIdentities(
    private val googleClientId: String = GOOGLE_CLIENT_ID,
    private val facebookAppId: String = FACEBOOK_APP_ID,
    facebookClientToken: String?,
    private val appleAudience: String = APPLE_BUNDLE_ID,
    /**
     * What Facebook's login asks for besides public_profile and email, from Render's
     * FACEBOOK_PERMISSIONS (e.g. "user_age_range,user_gender,user_hometown"). Only ask for
     * what Meta lets the app have, or the login fails: blank asks for nothing more.
     */
    facebookPermissions: String? = null,
    /** Fetches a URL and gives back its body when the answer was 200; replaced in tests. */
    private val fetch: suspend (String) -> String? = ::get,
) : Identities {

    override val keys = ServerMessage.SignInKeys(
        googleClientId = googleClientId,
        // Without the client token Facebook's login cannot start on the phone: offer only Google.
        facebookAppId = if (facebookClientToken.isNullOrBlank()) "" else facebookAppId,
        facebookClientToken = facebookClientToken.orEmpty(),
        facebookPermissions = facebookPermissions.orEmpty().split(',', ' ')
            .map { it.trim() }.filter { it.matches(Regex("[a-z_]{3,40}")) }.distinct().take(10),
    )

    override suspend fun check(provider: String, token: String): Identity? = runCatching {
        when (provider) {
            "google" -> google(token)
            "facebook" -> if (keys.facebookAppId.isEmpty()) null else facebook(token)
            "apple" -> apple(token)
            else -> null
        }
    }.onFailure { log.warn("{} sign-in not checked: {}", provider, it.message) }.getOrNull()

    private suspend fun google(idToken: String): Identity? {
        val info = fetch("https://oauth2.googleapis.com/tokeninfo?id_token=" + enc(idToken))?.let(::json) ?: return null
        if (info.text("aud") != googleClientId) return null
        if (info.text("iss") !in setOf("accounts.google.com", "https://accounts.google.com")) return null
        if ((info.text("exp")?.toLongOrNull() ?: 0) * 1000 < System.currentTimeMillis()) return null
        if (info.text("email_verified") != "true") return null
        val email = info.text("email")?.trim()?.lowercase()?.takeIf { '@' in it && it.length <= 120 } ?: return null
        return Identity(key = email, name = info.text("name").orEmpty(), shown = email)
    }

    private suspend fun facebook(accessToken: String): Identity? {
        val app = fetch("https://graph.facebook.com/app?access_token=" + enc(accessToken))?.let(::json) ?: return null
        if (app.text("id") != facebookAppId) return null
        // Gender, age range and home town come only when the player allowed them; if asking
        // for them is refused, ask again for the plain fields.
        val me = (fetch(ME + ",gender,age_range,hometown&access_token=" + enc(accessToken)) ?: fetch(ME + "&access_token=" + enc(accessToken)))
            ?.let(::json) ?: return null
        val id = me.text("id")?.takeIf { it.isNotBlank() && it.length <= 40 } ?: return null
        val name = me.text("name").orEmpty()
        // Facebook only hands over an email it has confirmed.
        val email = me.text("email")?.trim()?.lowercase()?.takeIf { '@' in it && it.length <= 120 }
        val profile = facebookProfile(me)
        return if (email != null) Identity(email, name, email, profile) else Identity("facebook:$id", name, "فيسبوك ($name)", profile)
    }

    /**
     * Sign in with Apple (the iPhone): the phone sends Apple's identity token, a JWT signed
     * with one of Apple's published keys. It must be signed by Apple, made by Apple for this
     * app, and not expired. Apple's email may be a private relay address; it is still the
     * same for this person every time, so it keeps the account. Without one: "apple:<id>".
     */
    private suspend fun apple(idToken: String): Identity? {
        val parts = idToken.split('.')
        if (parts.size != 3) return null
        val header = json(String(b64url(parts[0]))) ?: return null
        if (header.text("alg") != "RS256") return null
        val kid = header.text("kid") ?: return null
        val keys = fetch(APPLE_KEYS)?.let(::json)?.get("keys") as? kotlinx.serialization.json.JsonArray ?: return null
        val jwk = keys.mapNotNull { it as? JsonObject }.firstOrNull { it.text("kid") == kid } ?: return null
        val publicKey = java.security.KeyFactory.getInstance("RSA").generatePublic(
            java.security.spec.RSAPublicKeySpec(
                java.math.BigInteger(1, b64url(jwk.text("n") ?: return null)),
                java.math.BigInteger(1, b64url(jwk.text("e") ?: return null)),
            ),
        )
        val signed = java.security.Signature.getInstance("SHA256withRSA").apply {
            initVerify(publicKey)
            update("${parts[0]}.${parts[1]}".toByteArray(Charsets.US_ASCII))
        }.verify(b64url(parts[2]))
        if (!signed) return null
        val claims = json(String(b64url(parts[1]))) ?: return null
        if (claims.text("iss") != "https://appleid.apple.com") return null
        if (claims.text("aud") != appleAudience) return null
        if ((claims.text("exp")?.toLongOrNull() ?: 0) * 1000 < System.currentTimeMillis()) return null
        val sub = claims.text("sub")?.takeIf { it.isNotBlank() && it.length <= 80 } ?: return null
        val email = claims.text("email")?.trim()?.lowercase()
            ?.takeIf { '@' in it && it.length <= 120 && claims.text("email_verified") != "false" }
        return if (email != null) Identity(email, "", email) else Identity("apple:$sub".take(120), "", "Apple")
    }

    private fun b64url(text: String): ByteArray = java.util.Base64.getUrlDecoder().decode(text.trimEnd('='))

    /** "ذكر · 18–20 · Baghdad, Iraq", from whatever of the three Facebook gave; blank if none. */
    private fun facebookProfile(me: JsonObject): String {
        val gender = when (me.text("gender")) {
            "male" -> "ذكر"
            "female" -> "أنثى"
            null, "" -> null
            else -> "جنس آخر"
        }
        val range = me["age_range"] as? JsonObject
        val min = range?.text("min")?.toIntOrNull()
        val max = range?.text("max")?.toIntOrNull()
        val age = when {
            min != null && max != null -> "$min–$max"
            min != null -> "$min+"
            max != null -> "أقل من ${max + 1}"
            else -> null
        }
        val town = (me["hometown"] as? JsonObject)?.text("name")?.trim()?.takeIf { it.isNotEmpty() }?.take(80)
        return listOfNotNull(gender, age, town).joinToString(" · ")
    }

    private fun json(text: String): JsonObject? = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull()

    private fun JsonObject.text(key: String): String? = runCatching { this[key]?.jsonPrimitive?.content }.getOrNull()

    private fun enc(value: String) = URLEncoder.encode(value, Charsets.UTF_8)

    companion object {
        private const val ME = "https://graph.facebook.com/me?fields=id,name,email"
        private const val APPLE_KEYS = "https://appleid.apple.com/auth/keys"
        private val log = LoggerFactory.getLogger(SocialIdentities::class.java)
        private val client: HttpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build()

        private suspend fun get(url: String): String? = withContext(Dispatchers.IO) {
            val request = HttpRequest.newBuilder(URI(url)).timeout(Duration.ofSeconds(10)).GET().build()
            val response = client.send(request, HttpResponse.BodyHandlers.ofString())
            response.body().takeIf { response.statusCode() == 200 }
        }
    }
}
