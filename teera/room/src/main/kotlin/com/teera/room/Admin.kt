package com.teera.room

import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.Serializable

/** A problem or suggestion sent from the app. */
@Serializable
data class FeedbackItem(
    val id: String,
    val playerId: String,
    val name: String,
    /** "problem", "idea", or "player" (a player reported: [about] and [aboutName]). */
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
    /** The player reported, for kind "player". */
    val about: String = "",
    val aboutName: String = "",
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
    /** Sittings at the bots on their own phone, and the minutes they took. */
    val soloRuns: Int = 0,
    val soloMinutes: Int = 0,
)

/**
 * One sign-in or try, for the developer's sign-in page: when, who, how ([method]: google,
 * facebook or email), under which account, whether it worked, and from what.
 */
@Serializable
data class SignInRow(
    val at: Long,
    val playerId: String,
    val name: String,
    val method: String,
    val account: String,
    val ok: Boolean,
    val platform: String = "",
    val device: String = "",
    val note: String = "",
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
    /** Whether the «يلا نلعب» reminders (and the smart nudges) go out at all. */
    val remindersOn: Boolean = true,
    /**
     * The old address (teera-xfvr.onrender.com) closed to everyone but the developer's page
     * (item 27). Off until no app still plays through it (Seo.kt, OldHostTraffic).
     */
    val oldHostLocked: Boolean = false,
    /** Every app's switches: ads, how things open, ratings, the store, invites (Wallet.kt). */
    val app: com.teera.core.AppConfig = com.teera.core.AppConfig(),
)

/** The live part of the developer's controls: who is barred, and the settings. */
class AdminState {
    /** Player id → why. */
    val banned = ConcurrentHashMap<String, String>()

    @Volatile var settings = AdminSettings()

    fun isBanned(playerId: String?): Boolean = playerId != null && banned.containsKey(playerId)

    /** The build below which an app must update: the page's choice or version.json's, whichever is higher. */
    fun minimumApp(): Int = maxOf(LatestApp.minimum, settings.minAppVersion, settings.app.minBuilds.android)

    /** The oldest iPhone and Windows builds that may play: the game's own, or the page's if higher. */
    fun minimumIos(): Int = maxOf(MIN_IOS_BUILD, settings.app.minBuilds.ios)
    fun minimumWindows(): Int = maxOf(MIN_WINDOWS_BUILD, settings.app.minBuilds.windows)

    suspend fun load(records: Records) {
        banned.putAll(records.bannedPlayers())
        val saved = records.loadSettings()
        // Nothing read (a database asleep, or none): keep what is set, rather than wipe it.
        if (saved.isEmpty()) return
        settings = AdminSettings(
            minAppVersion = saved["minAppVersion"]?.toIntOrNull() ?: 0,
            remindersOn = saved["remindersOn"]?.toBooleanStrictOrNull() ?: true,
            oldHostLocked = saved["oldHostLocked"]?.toBooleanStrictOrNull() ?: false,
            app = AppSettings.parse(saved[AppSettings.KEY]),
        )
    }
}

/**
 * Tells every phone that can be reached that a new version is out, once per version: the
 * first time a server running it starts with the books awake. Nothing is sent without the
 * books (no way to remember it was sent), so a restart never sends it twice. The books count
 * as awake once they name anybody to reach: a database where nothing was ever set on the
 * developer's page has no settings at all, and must still hear of the new version.
 */
object ReleaseNews {
    const val KEY = "announcedVersion"

    /** The words of the notification for [version]: the first of its notes, from the game's list or version.json. */
    fun words(version: String, notes: List<String> = com.teera.core.releaseOf(version)?.notes ?: LatestApp.notes): Pair<String, String> {
        val news = notes.firstOrNull()?.let { "، وبيها: $it" }.orEmpty().take(140)
        return "طيرة $version نزلت! 🎉" to "حدّث هسه من اللعبة$news"
    }

    /** Sends it if this version was not announced yet; how many it went to, or null if not now. */
    suspend fun announce(records: Records, pusher: Pusher, admin: AdminState, version: String = LATEST_APP_NAME): Int? {
        val saved = records.loadSettings()
        if (saved[KEY] == version) return null
        val reachable = records.pushable()
        // Neither settings nor anybody to reach: the books are asleep, or there is nobody to tell.
        if (saved.isEmpty() && reachable.isEmpty()) return null
        records.saveSetting(KEY, version)
        val (title, body) = words(version)
        val everyone = reachable.filter { !admin.isBanned(it) }
        everyone.forEach { pusher.notify(it, title, body, mapOf("update" to version, "kind" to "update")) }
        return everyone.size
    }
}
