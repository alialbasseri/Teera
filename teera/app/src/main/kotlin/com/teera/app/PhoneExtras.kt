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
import com.teera.core.LiveState
import com.teera.core.PlayerView
import com.teera.core.liveState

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
 * The table in the status bar while the app is out of sight (point 19, review item 22):
 * the score, whose turn it is and the clock on this player's turn, kept up to date.
 *
 * On Android 16 it is a Live Update: Pixel's chip in the status bar, Samsung's Now Bar, and
 * Realme, OPPO and OnePlus's Live Alerts capsule (there the player turns Teera on once in
 * Live Alerts, see [LiveSetup]). Older phones show the same as an ongoing notification.
 *
 * It is drawn from the phone's own view of the table while the app still runs, and from
 * the server's quiet push ([TeeraMessaging]) once Android has put the app to sleep.
 */
object LiveTable {
    private const val CHANNEL = "teera_live"
    private const val ID = 4242
    private const val KEY_ON = "liveTableOn"
    private const val KEY_SEEN = "liveTableSeen"
    private var last = ""

    /** Whether the app is on screen: then the table needs no notification of its own. */
    @Volatile var appVisible = false

    /** The developer's switch (features.liveActivity), kept for pushes that wake the app with no screen. */
    fun remember(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_ON, on).apply()
        if (!on) clear(context)
    }

    private fun allowed(context: Context) = prefs(context).getBoolean(KEY_ON, true)

    /** Whether it has ever been shown on this phone (for the explanation in the profile). */
    fun seen(context: Context) = prefs(context).getBoolean(KEY_SEEN, false)

    fun show(context: Context, view: PlayerView, room: com.teera.core.RoomInfo? = null) {
        val state = view.liveState(room) ?: return clear(context)
        show(context, state)
    }

    fun show(context: Context, state: LiveState, sampleFor: Long = 0L) {
        // The run of days is the server's own reminder: it shows whatever the switch for tables says.
        val mayShow = sampleFor > 0L || state.kind == LiveState.STREAK || allowed(context)
        if (appVisible || !mayShow) return log("not now: visible=$appVisible")
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return log("no notification permission")
        // The turn's clock counts on its own in the capsule, so a new second is no new notification.
        val key = state.sameAs
        if (key == last) return
        last = key
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, tr("طاولتك هسه"), NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = tr("النتيجة ودور منو، وانت برا اللعبة")
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(false)
                },
            )
        }
        // A tap, or the button, opens the game at that table (MainActivity reads the room's code),
        // also when the app was closed and only the server's push drew this.
        val open = PendingIntent.getActivity(
            context, 7,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(Push.EXTRA_KIND, "live")
                .apply { if (state.room.isNotBlank()) putExtra(Push.EXTRA_CODE, state.room) },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val now = System.currentTimeMillis()
        val builder = (if (Build.VERSION.SDK_INT >= 26) Notification.Builder(context, CHANNEL) else @Suppress("DEPRECATION") Notification.Builder(context))
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(tr(state.title))
            .setContentText(tr(state.text))
            .setOngoing(state.ongoing)
            .setAutoCancel(!state.ongoing)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setCategory(if (state.kind == LiveState.LOBBY) Notification.CATEGORY_PROGRESS else Notification.CATEGORY_STATUS)
            .setColor(0xFFD9B166.toInt())
        when {
            // This player's turn on a table with a clock: the capsule counts the seconds down.
            state.kind == LiveState.MINE && state.left > 0 -> builder
                .setWhen(now + state.left).setShowWhen(true).setUsesChronometer(true)
                .also { if (Build.VERSION.SDK_INT >= 24) it.setChronometerCountDown(true) }
            // The run of days: how long until midnight, which the capsule says as "3h", "45min".
            state.kind == LiveState.STREAK && state.left > 0 -> builder
                .setWhen(now + state.left).setShowWhen(true)
            // Waiting for the table to fill: how long so far, like a queue's clock.
            state.kind == LiveState.LOBBY -> builder
                .setWhen(lobbySince(state.room, now)).setShowWhen(true).setUsesChronometer(true)
            else -> builder.setShowWhen(false)
        }
        // A match that ended stays a few minutes, then goes by itself.
        if (Build.VERSION.SDK_INT >= 26) {
            if (sampleFor > 0) builder.setTimeoutAfter(sampleFor)
            else if (!state.ongoing) builder.setTimeoutAfter(10 * 60_000L)
            // Past midnight the run is gone or kept either way: the reminder goes with it.
            else if (state.kind == LiveState.STREAK && state.left > 0) builder.setTimeoutAfter(state.left)
        }
        // One button: back to the table (or into the game, or to the final).
        if (state.action.isNotEmpty()) {
            @Suppress("DEPRECATION")
            builder.addAction(Notification.Action.Builder(R.drawable.ic_launcher_monochrome, tr(state.action), open).build())
        }
        if (state.ongoing) {
            // Android 16's Live Updates: asked for through the notification's extras, which
            // also reach the phone makers' capsules that follow Google's rules.
            builder.extras.putBoolean("android.requestPromotedOngoing", true)
            if (state.chip.isNotEmpty()) builder.extras.putCharSequence("android.shortCriticalText", tr(state.chip))
            if (Build.VERSION.SDK_INT >= 36 && state.kind != LiveState.STREAK) progress(context, state)?.let(builder::setStyle)
        }
        runCatching { manager.notify(ID, builder.build()) }
            .onSuccess { log("shown ${state.kind}") }
            .onFailure { log("could not show ${state.kind}: $it") }
        if (sampleFor == 0L) prefs(context).edit().putBoolean(KEY_SEEN, true).apply()
    }

    /**
     * The bar under the lines on Android 16: our score's way to the target, with a mark where
     * the other team is; in the lobby, four steps, one for each chair taken.
     */
    private fun progress(context: Context, state: LiveState): Notification.Style? = runCatching {
        if (Build.VERSION.SDK_INT < 36) return null
        val brass = 0xFFD9B166.toInt()
        val behind = 0xFFE8907F.toInt()
        val dim = 0xFF8A6A2A.toInt()
        if (state.kind == LiveState.LOBBY) {
            Notification.ProgressStyle()
                .setStyledByProgress(true)
                .setProgressSegments((1..4).map { Notification.ProgressStyle.Segment(1).setColor(if (it <= state.seated) brass else dim) })
                .setProgress(state.seated.coerceIn(0, 4))
        } else {
            val target = state.target.coerceAtLeast(1)
            Notification.ProgressStyle()
                .setStyledByProgress(true)
                .setProgressSegments(listOf(Notification.ProgressStyle.Segment(target).setColor(brass)))
                .setProgressPoints(
                    if (state.them in 1 until target) listOf(Notification.ProgressStyle.Point(state.them).setColor(behind)) else emptyList(),
                )
                .setProgress(state.us.coerceIn(0, target))
                .setProgressTrackerIcon(android.graphics.drawable.Icon.createWithResource(context, R.drawable.ic_launcher_monochrome))
        }
    }.getOrNull()

    private var lobbyRoom = ""
    private var lobbyAt = 0L

    private fun lobbySince(room: String, now: Long): Long {
        if (room != lobbyRoom || lobbyAt == 0L) { lobbyRoom = room; lobbyAt = now }
        return lobbyAt
    }

    /** A look at it from the profile ([LiveCapsule.tryIt]): this player's turn, gone in 30 seconds. */
    fun sample(context: Context) {
        val visible = appVisible
        appVisible = false
        last = ""
        show(context, LiveState(LiveState.MINE, us = 87, them = 60, target = 151, left = 30_000, room = ""), sampleFor = 30_000L)
        appVisible = visible
        last = ""
    }

    /**
     * For the emulator checks on GitHub (teera-item22-checks.yml), debug builds only: the state
     * to show the moment the app leaves the screen, in place of the table's own.
     */
    @Volatile var pendingCheck: String? = null

    private fun log(what: String) { android.util.Log.i("TeeraLive", what) }

    fun showCheck(context: Context, kind: String) {
        log("check $kind")
        val state = when (kind) {
            LiveState.WAIT -> LiveState(LiveState.WAIT, us = 87, them = 60, target = 151, name = "سارة", room = "KHAN")
            LiveState.LOBBY -> LiveState(LiveState.LOBBY, seated = 3, name = "طاولة علي", room = "KHAN")
            LiveState.OVER -> LiveState(LiveState.OVER, us = 151, them = 120, target = 151, won = true, room = "KHAN")
            LiveState.STREAK -> LiveState(LiveState.STREAK, us = 12, left = 3 * 3600_000L + 20 * 60_000L)
            LiveState.WATCH -> LiveState.watch("بطولة الأسبوع · النهائي", listOf("علي وسارة", "عمر ونور"), listOf(96, 74), 151, false, null, "KHAN")
            LiveState.WATCHED -> LiveState.watch("بطولة الأسبوع · النهائي", listOf("علي وسارة", "عمر ونور"), listOf(151, 112), 151, true, 1, "KHAN")
            else -> LiveState(LiveState.MINE, us = 87, them = 60, target = 151, left = 25_000, room = "KHAN")
        }
        last = ""
        show(context, state, sampleFor = 120_000L)
    }

    fun clear(context: Context) {
        last = ""
        runCatching { context.getSystemService(NotificationManager::class.java)?.cancel(ID) }
    }

    private fun prefs(context: Context) = context.getSharedPreferences("dominoes", Context.MODE_PRIVATE)
    private fun tr(text: String) = com.teera.app.ui.tr(text)
}

/**
 * What the profile says about the table in the status bar (item 22): whether this phone
 * shows it, the steps for this make of phone, and a way to its own settings.
 */
object LiveCapsule {
    const val supported = true
    const val canOpenSettings = true
    const val canTry = true

    private var app: Context? = null

    fun start(context: Context) { app = context.applicationContext }

    private val maker: String get() = Build.MANUFACTURER.orEmpty()

    /** "ready", "live-off" (Live Updates switched off for Teera), "notify-off", or "notify" (a phone before Android 16). */
    fun status(): String {
        val context = app ?: return "notify"
        val manager = context.getSystemService(NotificationManager::class.java) ?: return "notify"
        val notifyOn = if (Build.VERSION.SDK_INT >= 24) manager.areNotificationsEnabled() else true
        if (!notifyOn) return "notify-off"
        if (Build.VERSION.SDK_INT < 36) return "notify"
        // Android 16's own check (whether the player let Teera's Live Updates show), read by name
        // so a phone without it is simply taken as allowing them.
        val promoted = runCatching {
            NotificationManager::class.java.getMethod("canPostPromotedNotifications").invoke(manager) as Boolean
        }.getOrDefault(true)
        return if (promoted) "ready" else "live-off"
    }

    fun where(): String = com.teera.app.ui.LiveWords.where(maker, Build.VERSION.SDK_INT)

    fun steps(): List<String> = com.teera.app.ui.LiveWords.steps(maker, Build.VERSION.SDK_INT, status() == "notify-off")

    /** Opens the phone's settings for Teera's Live Updates, or its notifications. */
    fun openSettings() {
        val context = app ?: return
        val pkg = context.packageName
        val tries = buildList {
            if (Build.VERSION.SDK_INT >= 36) add(Intent("android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS").putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, pkg))
            if (Build.VERSION.SDK_INT >= 26) add(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, pkg))
            add(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$pkg")))
        }
        for (intent in tries) {
            if (runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        }
    }

    /** «جرّبها»: the table as it would look on this player's turn, for 30 seconds, now. */
    fun tryIt() {
        val context = app ?: return
        LiveTable.sample(context)
    }
}
