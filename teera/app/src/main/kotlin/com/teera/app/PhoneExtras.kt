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
 * The home-screen widget (point 13): Teera's mark, the run of days, and two buttons, the
 * game and «ويا ناس». It reads what the app last wrote ([TeeraWidget.news]) and needs no
 * connection of its own.
 */
class TeeraWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, views(context)) }
    }

    companion object {
        private const val KEY_STREAK = "widgetStreak"
        private const val KEY_CUPS = "widgetCups"
        const val EXTRA_ACTION = "teera.action"
        const val ACTION_PEOPLE = "people"

        private fun prefs(context: Context) = context.getSharedPreferences("dominoes", Context.MODE_PRIVATE)

        /** What the widget shows: the run of days and the cups, written by the app. */
        fun news(context: Context, streak: Int, cups: Int) {
            val p = prefs(context)
            if (p.getInt(KEY_STREAK, -1) == streak && p.getInt(KEY_CUPS, -1) == cups) return
            p.edit().putInt(KEY_STREAK, streak).putInt(KEY_CUPS, cups).apply()
            val manager = AppWidgetManager.getInstance(context)
            val ids = runCatching { manager.getAppWidgetIds(ComponentName(context, TeeraWidget::class.java)) }.getOrNull() ?: return
            ids.forEach { manager.updateAppWidget(it, views(context)) }
        }

        private fun open(context: Context, action: String?, code: Int): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (action != null) putExtra(EXTRA_ACTION, action)
            }
            return PendingIntent.getActivity(context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        private fun views(context: Context): RemoteViews {
            val streak = prefs(context).getInt(KEY_STREAK, 0)
            val cups = prefs(context).getInt(KEY_CUPS, 0)
            return RemoteViews(context.packageName, R.layout.widget_teera).apply {
                setTextViewText(
                    R.id.widget_streak,
                    when {
                        streak > 0 -> "🔥 $streak يوم ورا يوم" + if (cups > 0) " · 🏆 $cups" else ""
                        else -> "تعال العب، الطاولة تنتظرك"
                    },
                )
                setOnClickPendingIntent(R.id.widget_root, open(context, null, 1))
                setOnClickPendingIntent(R.id.widget_play, open(context, null, 2))
                setOnClickPendingIntent(R.id.widget_people, open(context, ACTION_PEOPLE, 3))
            }
        }
    }
}

/**
 * The season's icon (point 13): the launcher shows the winter Teera through the winter
 * season, and the usual one the rest of the year. Switched only when the app goes out of
 * sight, so the open window is never touched.
 */
object SeasonIcon {
    private const val DEFAULT = "com.teera.app.DefaultIcon"
    private const val WINTER = "com.teera.app.WinterIcon"

    fun apply(context: Context, winter: Boolean) {
        val pm = context.packageManager
        val want = if (winter) WINTER else DEFAULT
        val other = if (winter) DEFAULT else WINTER
        runCatching {
            val wanted = ComponentName(context.packageName, want)
            if (pm.getComponentEnabledSetting(wanted) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) return
            if (!winter && pm.getComponentEnabledSetting(wanted) == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT &&
                pm.getComponentEnabledSetting(ComponentName(context.packageName, WINTER)) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            ) return
            pm.setComponentEnabledSetting(wanted, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            pm.setComponentEnabledSetting(ComponentName(context.packageName, other), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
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
