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
        repair(context)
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

    /**
     * Never no icon and never two (item 21): an entry left off or doubled by an older build,
     * a phone's cleaner or a game center is put right, back to the usual icon. Game centers
     * (Realme's Game Space, Samsung's Gaming Hub, Xiaomi's Game Turbo) keep the game by its
     * launcher entry, so there must always be exactly one.
     */
    fun repair(context: Context) {
        val pm = context.packageManager
        runCatching {
            val default = ComponentName(context.packageName, DEFAULT)
            val winter = ComponentName(context.packageName, WINTER)
            val defaultOn = pm.getComponentEnabledSetting(default).let {
                it == PackageManager.COMPONENT_ENABLED_STATE_ENABLED || it == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
            }
            val winterOn = pm.getComponentEnabledSetting(winter) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            if (defaultOn != winterOn) return
            pm.setComponentEnabledSetting(default, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            pm.setComponentEnabledSetting(winter, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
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
                NotificationChannel(CHANNEL, "طاولتك هسه", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "النتيجة ودور منو، وانت برا اللعبة"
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
            .setContentTitle(turn)
            .setContentText(text)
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

/**
 * The screen stays lit while a game is on (item 21), opened from the home screen or from a
 * game center (Realme's Game Space, Samsung's Game Launcher, Xiaomi's Game Turbo): set on
 * the activity's own window, as every game engine does, and set again each time the window
 * comes back or gets its focus back, since a game center's panel over the table can take it.
 * It also tells Android 13+ what the game is doing (Game State API), which game centers and
 * the system use to keep a game undisturbed.
 */
object GameAwake {
    /** What is on the screen, as far as staying lit goes. */
    enum class Kind { NONE, WAITING, PLAYING_OFFLINE, PLAYING_ONLINE, WATCHING, AD }

    fun kindOf(s: UiState): Kind = when {
        s.screen == Screen.Table && s.adShowing -> Kind.AD
        s.screen == Screen.Table && s.view?.spectating == true -> Kind.WATCHING
        s.screen == Screen.Table && s.offline -> Kind.PLAYING_OFFLINE
        s.screen == Screen.Table -> Kind.PLAYING_ONLINE
        // The waiting room: friends coming, or the server finding people.
        s.screen == Screen.Lobby -> Kind.WAITING
        else -> Kind.NONE
    }

    /** The screen kept lit for [kind], and Android told. Main thread only. */
    fun apply(activity: android.app.Activity, kind: Kind) {
        val flag = android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        if (kind == Kind.NONE) activity.window.clearFlags(flag) else activity.window.addFlags(flag)
        if (Build.VERSION.SDK_INT >= 33) runCatching {
            val mode = when (kind) {
                Kind.NONE, Kind.WAITING -> android.app.GameState.MODE_NONE
                Kind.PLAYING_OFFLINE -> android.app.GameState.MODE_GAMEPLAY_INTERRUPTIBLE
                Kind.PLAYING_ONLINE -> android.app.GameState.MODE_GAMEPLAY_UNINTERRUPTIBLE
                Kind.WATCHING, Kind.AD -> android.app.GameState.MODE_CONTENT
            }
            activity.getSystemService(android.app.GameManager::class.java)
                ?.setGameState(android.app.GameState(false, mode))
        }
    }
}

/**
 * Which game center opened Teera (item 21, Ali's pick 1), for the developer's numbers: the
 * page counts how many open the game from Realme's Game Space, Samsung's Game Launcher,
 * Xiaomi's Game Turbo and the rest. Only the maker's name is sent, nothing about the player.
 */
object GameCenters {
    /** The packages known to be a game center, whatever their name says. */
    private val KNOWN = mapOf(
        "com.miui.securitycenter" to "xiaomi", // Game Turbo lives in Xiaomi's security app.
        "com.samsung.android.game.gamehome" to "samsung",
        "com.samsung.android.game.gametools" to "samsung",
        "com.samsung.android.game.gos" to "samsung",
        "com.google.android.play.games" to "google",
    )

    /**
     * The game center's maker for the app that opened Teera ([referrer], a package name), or
     * null when it was not a game center (the home screen, a link, a notification). [maker]
     * is the phone's maker, which tells Realme, Oppo and OnePlus apart: they share one game center.
     */
    fun brandOf(referrer: String?, maker: String): String? {
        val p = referrer?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        if (p.startsWith("com.teera")) return null
        KNOWN[p]?.let { return it }
        if (!p.contains("game")) return null
        val shared = maker.trim().lowercase().filter { it.isLetterOrDigit() }.take(12)
        return when {
            p.startsWith("com.oplus") || p.startsWith("com.coloros") || p.startsWith("com.heytap") ||
                p.startsWith("com.oneplus") || p.startsWith("com.realme") ->
                shared.takeIf { it in setOf("realme", "oppo", "oneplus") } ?: "oppo"
            p.startsWith("com.samsung") || p.startsWith("com.sec.") -> "samsung"
            p.startsWith("com.miui") || p.startsWith("com.xiaomi") -> "xiaomi"
            p.startsWith("com.huawei") -> "huawei"
            p.startsWith("com.hihonor") -> "honor"
            p.startsWith("com.vivo") || p.startsWith("com.iqoo") -> "vivo"
            p.startsWith("com.transsion") || p.startsWith("com.infinix") || p.startsWith("com.tecno") -> "transsion"
            p.startsWith("com.asus") -> "asus"
            p.startsWith("cn.nubia") || p.startsWith("com.nubia") || p.startsWith("com.zte") -> "redmagic"
            p.startsWith("com.motorola") -> "motorola"
            p.startsWith("com.google") -> "google"
            else -> "other"
        }
    }
}
