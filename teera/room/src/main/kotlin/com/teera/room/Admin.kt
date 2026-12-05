package com.teera.room

import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.Serializable

/** A problem or suggestion sent from the app. */
@Serializable
data class FeedbackItem(
    val id: String,
    val playerId: String,
    val name: String,
    /** "problem" or "idea". */
    val kind: String,
    val text: String,
    val appVersion: Int,
    val roomCode: String? = null,
    val atEpochMs: Long,
    val done: Boolean = false,
    /** A picture came with it; the page fetches it separately. */
    val hasImage: Boolean = false,
    /** The device it was sent from. */
    val device: String = "",
)

/** A player as the developer's page lists them. */
@Serializable
data class PlayerRow(
    val id: String,
    val code: String,
    val name: String,
    val firstSeen: Long,
    val lastSeen: Long,
    val appVersion: Int,
    val matches: Int,
    val banned: Boolean,
    val banReason: String = "",
    val reachable: Boolean = false,
    val device: String = "",
    val cups: Int = 0,
    val streak: Int = 0,
    val email: String = "",
    /** Gender, age range and home town from Facebook, when the player allowed them. */
    val profile: String = "",
)

/** A room as the developer's page shows it, live. */
@Serializable
data class RoomRow(
    val code: String,
    val players: List<String>,
    val bots: Int,
    val watchers: Int,
    val started: Boolean,
    val phase: String,
    val scores: List<Int>,
    val target: Int,
    val game: Int,
    val listed: Boolean,
    val locked: Boolean,
    val idleSeconds: Long,
)

/** What the developer set on the page; kept in the books so a restart keeps it. */
@Serializable
data class AdminSettings(
    /** Apps older than this build are told they must update. 0 leaves it to version.json. */
    val minAppVersion: Int = 0,
    /** Whether the evening reminders go out at all. */
    val remindersOn: Boolean = true,
)

/** The live part of the developer's controls: who is barred, and the settings. */
class AdminState {
    /** Player id → why. */
    val banned = ConcurrentHashMap<String, String>()

    @Volatile var settings = AdminSettings()

    fun isBanned(playerId: String?): Boolean = playerId != null && banned.containsKey(playerId)

    /** The build below which an app must update: the page's choice or version.json's, whichever is higher. */
    fun minimumApp(): Int = maxOf(LatestApp.minimum, settings.minAppVersion)

    suspend fun load(records: Records) {
        banned.putAll(records.bannedPlayers())
        val saved = records.loadSettings()
        // Nothing read (a database asleep, or none): keep what is set, rather than wipe it.
        if (saved.isEmpty()) return
        settings = AdminSettings(
            minAppVersion = saved["minAppVersion"]?.toIntOrNull() ?: 0,
            remindersOn = saved["remindersOn"]?.toBooleanStrictOrNull() ?: true,
        )
    }
}

/**
 * Tells every phone that can be reached that a new version is out, once per version: the
 * first time a server running it starts with the books awake. Nothing is sent without the
 * books (no way to remember it was sent), so a restart never sends it twice.
 */
object ReleaseNews {
    const val KEY = "announcedVersion"

    /** The words of the notification for [version]. */
    fun words(version: String): Pair<String, String> =
        "طيرة $version نزلت! 🎉" to "حدّث هسه: صوت مصلاوي، جو المقهى، الطيرة بثلاثة، وأشياء هواية جديدة"

    /** Sends it if this version was not announced yet; how many it went to, or null if not now. */
    suspend fun announce(records: Records, pusher: Pusher, admin: AdminState, version: String = LATEST_APP_NAME): Int? {
        val saved = records.loadSettings()
        if (saved.isEmpty() || saved[KEY] == version) return null
        records.saveSetting(KEY, version)
        val (title, body) = words(version)
        val everyone = records.pushable().filter { !admin.isBanned(it) }
        everyone.forEach { pusher.notify(it, title, body, mapOf("update" to version)) }
        return everyone.size
    }
}
