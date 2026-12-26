package com.teera.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Notifications that reach the phone with the app closed: an invitation to a table, or
 * the table waiting on this player. Firebase is set up here from the project's values
 * (Ali's "teera" project) rather than through the google-services plugin.
 */
object Push {
    const val CHANNEL = "teera"
    private const val KEY_TOKEN = "pushToken"

    /** Where a notification wants to take the player: a room's code, in the tap's extras. */
    const val EXTRA_CODE = "code"

    /** What kind of notification it was (turn, room, invite, reminder, admin, update). */
    const val EXTRA_KIND = "kind"

    /**
     * Firebase's id for each Android app in Ali's "teera" project: the test build
     * (com.teera.app.debug) and the store build (com.teera.app). An empty id means that
     * app is not added in Firebase yet, and that build goes without notifications.
     */
    private val appIds = mapOf(
        "com.teera.app.debug" to "1:825571352727:android:068965d404da5ee29e49d2",
        // Firebase console > Project settings > Add app > Android, package com.teera.app: its App ID here.
        "com.teera.app" to STORE_APP_ID,
    )

    private fun options(appId: String) = FirebaseOptions.Builder()
        .setApplicationId(appId)
        .setApiKey("AIzaSyDyhuwKIjZpEKfTvIA0BHvIjE2zRIGBnng")
        .setProjectId("teera-eb215")
        .setGcmSenderId("825571352727")
        .build()

    private fun appId(): String? = appIds[BuildConfig.APPLICATION_ID]?.takeIf { it.isNotBlank() }

    /** Only a build Firebase knows; tests and other builds go without. */
    private fun usable(): Boolean = appId() != null && System.getProperty("teera.noPresence") != "true"

    fun start(context: Context) {
        if (!usable()) return
        runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) FirebaseApp.initializeApp(context, options(appId()!!))
        }
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(
                NotificationChannel(CHANNEL, "العزايم ودورك", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "من جماعتك يعزمونك، أو الطاولة تنتظرك"
                },
            )
        }
    }

    /** This phone's address for notifications, once Firebase has one; [onToken] may run later. */
    fun token(context: Context, onToken: (String) -> Unit) {
        if (!usable()) return
        prefs(context).getString(KEY_TOKEN, null)?.let(onToken)
        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                if (token.isNullOrBlank()) return@addOnSuccessListener
                prefs(context).edit().putString(KEY_TOKEN, token).apply()
                onToken(token)
            }
        }
    }

    internal fun remember(context: Context, token: String) {
        prefs(context).edit().putString(KEY_TOKEN, token).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences("dominoes", Context.MODE_PRIVATE)
}

/** The store build's App ID in Firebase, once Ali has added com.teera.app there. */
private const val STORE_APP_ID = "1:825571352727:android:d86a8c90710b96e29e49d2"

/**
 * Firebase's side of it. With the app closed the phone shows the notification itself;
 * open, the app already hears invitations over its own connection, so nothing more is
 * shown here.
 */
class TeeraMessaging : FirebaseMessagingService() {
    override fun onNewToken(token: String) = Push.remember(applicationContext, token)

    /**
     * The server's quiet push (item 22): the table's score and turn for a player who left the
     * app at a table, once Android has put the app to sleep, so the status bar's capsule keeps
     * up. It carries no notification of its own; any other push is shown by the phone itself.
     */
    override fun onMessageReceived(message: RemoteMessage) {
        val state = com.teera.core.LiveState.fromMap(message.data) ?: return
        LiveTable.show(applicationContext, state)
    }
}
