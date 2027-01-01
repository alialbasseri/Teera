package com.teera.app

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.SecureRandom
import java.time.Duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Notifications on a computer. Windows has no Firebase for an app like this one, so the
 * server keeps a computer's notifications in a box (PollBox) under a name the app makes
 * for itself ("poll:" and 32 hex letters), and while Teera sits in the tray with its window
 * closed it asks for them every few minutes and shows each as Windows' own notification.
 */
object DesktopPush {
    private const val KEY = "pushPoll"

    /** How often the tray asks. */
    const val EVERY_MS = 3 * 60_000L

    data class Note(val title: String, val body: String, val code: String?)

    /** This computer's name for its notifications, made once and kept. */
    fun token(prefs: DesktopPrefs): String {
        prefs.getString(KEY, null)?.takeIf { NAME.matches(it) }?.let { return it }
        val bytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val made = "poll:" + bytes.joinToString("") { "%02x".format(it) }
        prefs.edit().putString(KEY, made).apply()
        return made
    }

    /** The box's address on the game's server: wss://host/ws becomes https://host/push/poll. */
    fun pollUrl(serverWs: String, token: String): String? {
        val secure = serverWs.startsWith("wss://")
        if (!secure && !serverWs.startsWith("ws://")) return null
        val host = serverWs.substringAfter("://").substringBefore('/')
        if (host.isBlank()) return null
        return (if (secure) "https://" else "http://") + host + "/push/poll?t=" + token
    }

    private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()

    /** What waits for this computer; nothing when the server can't be reached. */
    suspend fun take(serverWs: String, token: String): List<Note> = withContext(Dispatchers.IO) {
        val url = pollUrl(serverWs, token) ?: return@withContext emptyList()
        runCatching {
            val response = http.send(
                HttpRequest.newBuilder(URI(url)).timeout(Duration.ofSeconds(20)).GET().build(),
                HttpResponse.BodyHandlers.ofString(),
            )
            if (response.statusCode() != 200) return@runCatching emptyList()
            parse(response.body())
        }.getOrDefault(emptyList())
    }

    fun parse(json: String): List<Note> = runCatching {
        Json.parseToJsonElement(json).jsonArray.mapNotNull { item ->
            val note = item.jsonObject
            val title = note["title"]?.jsonPrimitive?.content ?: return@mapNotNull null
            Note(title, note["body"]?.jsonPrimitive?.content.orEmpty(), note["code"]?.jsonPrimitive?.content)
        }
    }.getOrDefault(emptyList())

    /** Whether staying in the tray is worth it: the player wants at least one kind of notification. */
    fun wanted(notify: com.teera.core.NotifyPrefs): Boolean =
        com.teera.core.NotifyKind.CHOICES.any { (kind, _) -> notify.allows(kind) }

    private val NAME = Regex("poll:[0-9a-f]{32}")
}
