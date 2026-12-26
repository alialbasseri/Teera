package com.teera.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.RemoteViews
import com.teera.core.Phase
import com.teera.core.PlayerView
import com.teera.core.teamOf

/**
 * The launcher's icon (point 13, item 28): the usual one, a season's (winter, Ramadan) on
 * the admin page's dates, or the red-felt one while the run of days is at risk when the
 * admin page turns that on. Switched only when the app goes out of sight, so the open
 * window is never touched; each is an activity-alias in the manifest.
 */
object SeasonIcon {
    private const val DEFAULT = "com.teera.app.DefaultIcon"
    private val ICONS = mapOf(
        "winter" to "com.teera.app.WinterIcon",
        "ramadan" to "com.teera.app.RamadanIcon",
        "risk" to "com.teera.app.RiskIcon",
    )

    /** [icon]: "winter", "ramadan", "risk" or null for the usual. */
    fun apply(context: Context, icon: String?) {
        val pm = context.packageManager
        val want = ICONS[icon] ?: DEFAULT
        runCatching {
            fun on(name: String) = pm.getComponentEnabledSetting(ComponentName(context.packageName, name)).let {
                it == PackageManager.COMPONENT_ENABLED_STATE_ENABLED || (name == DEFAULT && it == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            }
            val all = listOf(DEFAULT) + ICONS.values
            if (on(want) && all.none { it != want && on(it) }) return
            // The wanted one on first, so the launcher never sees the app with no icon at all.
            pm.setComponentEnabledSetting(ComponentName(context.packageName, want), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            all.filter { it != want }.forEach {
                pm.setComponentEnabledSetting(ComponentName(context.packageName, it), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
            }
        }
    }
}

/**
 * The table in the notifications while the app is out of sight (point 19): the score and
 * whose turn it is, kept up to date. On Android 16 it asks to be a Live Update (shown on
 * the lock screen and the status bar); older phones show it as an ongoing notification.
 */
object LiveTable {
    private const val CHANNEL = "teera_live"
    private const val ID = 4242
    private var last = ""

    fun show(context: Context, view: PlayerView) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        if (view.phase == Phase.MATCH_OVER) return clear(context)
        val mine = teamOf(view.yourSeat)
        val us = view.scores.getOrElse(mine) { 0 }
        val them = view.scores.getOrElse(1 - mine) { 0 }
        val acting = view.actingSeat
        val turn = when {
            acting == null -> "بين اللعبات"
            acting == view.yourSeat -> "دورك هسه!"
            else -> "دور ${view.seats.getOrNull(acting)?.name?.ifBlank { null } ?: "اللاعب"}"
        }
        val text = "إحنا $us · هم $them · لـ ${view.rules.target}"
        val key = "$text|$turn"
        if (key == last) return
        last = key
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, com.teera.app.ui.tr("طاولتك هسه"), NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = com.teera.app.ui.tr("النتيجة ودور منو، وانت برا اللعبة")
                    setSound(null, null)
                    enableVibration(false)
                },
            )
        }
        val open = PendingIntent.getActivity(
            context, 7,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = (if (Build.VERSION.SDK_INT >= 26) Notification.Builder(context, CHANNEL) else @Suppress("DEPRECATION") Notification.Builder(context))
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(com.teera.app.ui.tr(turn))
            .setContentText(com.teera.app.ui.tr(text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(open)
            .setCategory(Notification.CATEGORY_STATUS)
            .setColor(0xFFD9B166.toInt())
        // Android 16's Live Updates: asked for through the notification's extras.
        builder.extras.putBoolean("android.requestPromotedOngoing", true)
        if (Build.VERSION.SDK_INT >= 36) builder.extras.putCharSequence("android.shortCriticalText", "$us-$them")
        runCatching { manager.notify(ID, builder.build()) }
    }

    fun clear(context: Context) {
        last = ""
        runCatching { context.getSystemService(NotificationManager::class.java)?.cancel(ID) }
    }
}
