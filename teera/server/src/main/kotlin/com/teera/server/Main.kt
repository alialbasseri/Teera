package com.teera.server

import kotlinx.coroutines.launch
import com.teera.room.Records
import com.teera.room.gameServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.routing.routing
import org.slf4j.LoggerFactory

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    // The books are kept only when a database has been given (DEPLOY.md says how).
    val records: Records = System.getenv("DATABASE_URL")?.takeIf { it.isNotBlank() }?.let { address ->
        try {
            SqlRecords.connect(address)
        } catch (e: Exception) {
            LoggerFactory.getLogger("Main").warn("DATABASE_URL could not be used: {}", e.message)
            null
        }
    } ?: Records.NONE
    LoggerFactory.getLogger("Main").info("records: {}", if (records === Records.NONE) "not kept" else "kept")

    // Notifications: the Firebase service account, as a Render secret file or a variable.
    val account = sequenceOf(
        System.getenv("FIREBASE_SERVICE_ACCOUNT"),
        runCatching { java.io.File("/etc/secrets/firebase.json").readText() }.getOrNull(),
    ).firstOrNull { !it.isNullOrBlank() }?.trim()?.let { text ->
        if (text.startsWith("{")) text else runCatching { String(java.util.Base64.getDecoder().decode(text)) }.getOrNull()
    }
    // Who is barred and what the developer set on the page, from the books.
    val admin = com.teera.room.AdminState()
    // iPhones: Apple's key (APNS_KEY, the .p8 file's text, or /etc/secrets/apns.p8), its id and Ali's team id.
    val apns = run {
        val p8 = System.getenv("APNS_KEY")?.takeIf { it.isNotBlank() }
            ?: runCatching { java.io.File("/etc/secrets/apns.p8").readText() }.getOrNull()
        val keyId = System.getenv("APNS_KEY_ID")
        val teamId = System.getenv("APNS_TEAM_ID")
        if (p8 == null || keyId.isNullOrBlank() || teamId.isNullOrBlank()) null
        else runCatching { ApnsSender(p8, keyId.trim(), teamId.trim(), System.getenv("APNS_TOPIC")?.trim() ?: "com.teera.ios") }
            .onFailure { LoggerFactory.getLogger("Main").warn("the Apple key could not be used: {}", it.message) }
            .getOrNull()
    }
    LoggerFactory.getLogger("Main").info("iPhone notifications: {}", if (apns == null) "off" else "on")
    // Computers: kept here until the Windows app in the tray asks.
    val pollBox = PollBox()
    val pusher: com.teera.room.Pusher = account?.let { json ->
        try {
            FcmPusher(json, records as? SqlRecords ?: object : TokenStore {}, onResult = { id, kind, sent ->
                // Counted with the ads' events: campaign p-KIND, sent or failed.
                records.adEvent(if (sent) "sent" else "failed", "p-" + kind.take(10), id, "push", id)
            }, apns = apns, box = pollBox)
        } catch (e: Exception) {
            LoggerFactory.getLogger("Main").warn("the Firebase key could not be used: {}", e.message)
            null
        }
    }?.let { fcm ->
        // Every notification passes the player's own choices first: kinds, hours, a day's cap.
        com.teera.room.NotifyGate(
            fcm, records, kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO),
            words = { admin.settings.app.words },
            defaults = { admin.settings.app.notifyDefault },
        )
    } ?: com.teera.room.Pusher.NONE
    LoggerFactory.getLogger("Main").info("notifications: {}", if (pusher === com.teera.room.Pusher.NONE) "off" else "on")
    // Every turn at the server's tables gets 30 seconds; then a bot plays it for them.
    val registry = com.teera.room.RoomRegistry(turnSeconds = TURN_SECONDS)
    kotlinx.coroutines.runBlocking { runCatching { admin.load(records) } }
    // Item 4: the admin page's lists of words, and who writes new ones for «ولّد».
    ReminderLines.register()
    com.teera.room.TextLists.writers = textWriters()
    kotlinx.coroutines.runBlocking { runCatching { com.teera.room.TextLists.load(records, admin.settings.app.words) } }
    // A free database may be asleep at boot and answer nothing: read the bars and the
    // settings again once it has woken, so a restart never lets a barred player back in.
    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO).launch {
        repeat(3) {
            kotlinx.coroutines.delay(60_000)
            runCatching { admin.load(records) }
            runCatching { com.teera.room.TextLists.load(records, admin.settings.app.words) }
            // A new version deployed: everybody hears of it once, as soon as the books are awake.
            runCatching { com.teera.room.ReleaseNews.announce(records, pusher, admin) }
                .getOrNull()?.let { LoggerFactory.getLogger("Main").info("new version announced to {}", it) }
        }
    }
    // The «يلا نلعب» reminders need the books (who to reach, what they were sent) and notifications.
    // Item 4's extras: which line brings players back, and notifications at a set hour.
    com.teera.room.TextStats.start(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob()), records) { registry.online.keys.toSet() }
    if (pusher !== com.teera.room.Pusher.NONE)
        com.teera.room.PushSchedule.start(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob()), records, pusher) { admin.isBanned(it) }
    if (records is SqlRecords && pusher !== com.teera.room.Pusher.NONE) {
        Reminders(records, pusher, registry, switchedOn = { admin.settings.remindersOn })
            .start(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob()))
        LoggerFactory.getLogger("Main").info("reminders: on")
    }
    embeddedServer(Netty, port = port, host = "0.0.0.0") {
        gameServer(
            registry = registry,
            records = records,
            latestFrom = com.teera.room.VERSION_URL,
            pusher = pusher,
            adminKey = System.getenv("ADMIN_KEY"),
            // The developer's door: Google for ADMIN_EMAILS, or ADMIN_USER + ADMIN_PASSWORD_HASH;
            // ADMIN_KEY only while neither is set.
            adminAuth = com.teera.room.AdminAuth(
                emails = System.getenv("ADMIN_EMAILS"),
                user = System.getenv("ADMIN_USER"),
                passwordHash = System.getenv("ADMIN_PASSWORD_HASH"),
                legacyKey = System.getenv("ADMIN_KEY"),
                records = records,
            ),
            admin = admin,
            // Google and Facebook sign-in; Facebook's needs its client token in Render.
            identities = SocialIdentities(
                facebookClientToken = System.getenv("FACEBOOK_CLIENT_TOKEN"),
                facebookPermissions = System.getenv("FACEBOOK_PERMISSIONS"),
            ),
        )
        routing { pollPoint(pollBox) }
    }.start(wait = true)
}

/** How long a player has for each turn before a bot plays it for them. */
const val TURN_SECONDS = 30
