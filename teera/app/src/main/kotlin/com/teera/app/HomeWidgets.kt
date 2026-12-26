package com.teera.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.teera.app.ui.WidgetFriend
import com.teera.app.ui.WidgetStyle
import com.teera.app.ui.drawFriendWidget
import com.teera.app.ui.drawTeeraWidget
import com.teera.app.ui.pictureOf
import com.teera.app.ui.widgetNews
import com.teera.app.ui.widgetStyleOf
import com.teera.core.BaghdadTime
import com.teera.core.Protocol
import com.teera.core.ServerMessage
import com.teera.core.WidgetFace
import com.teera.core.WidgetPal
import com.teera.core.WidgetState
import com.teera.core.afterVisit
import com.teera.core.widgetMoment

/*
 * Item 28 on Android: the home-screen widget that reacts to the player (Duolingo-style),
 * the friend's widget, the first-open ask with the launcher's own «add» window, the icon's
 * seasons, the long-press shortcuts and the number on the icon. The picture is drawn by
 * WidgetCanvas.kt (the same drawing as the update tour and Ali's pictures) into a bitmap;
 * the buttons are clickable places over it, and the last hour's countdown is the system's
 * own ticking chronometer, so it runs to the second with nothing redrawn.
 */

/** What the widgets know of the player, kept on the phone (the app writes, the widgets read). */
object WidgetStore {
    private const val KEY = "widgetState"
    private const val LOOK = "widgetLook_"
    private const val FRIEND = "widgetFriend_"
    const val KEY_ADDED = "widgetAdded"
    const val KEY_ASKED_AT = "widgetAskedAt"

    fun prefs(context: Context) = context.getSharedPreferences("dominoes", Context.MODE_PRIVATE)

    fun load(context: Context): WidgetState = prefs(context).getString(KEY, null)
        ?.let { runCatching { Protocol.json.decodeFromString(WidgetState.serializer(), it) }.getOrNull() } ?: WidgetState()

    /** Changes what the widgets know and redraws them, only when something did change. */
    fun update(context: Context, change: (WidgetState) -> WidgetState) {
        val before = load(context)
        val after = change(before)
        if (after == before) return
        prefs(context).edit().putString(KEY, Protocol.json.encodeToString(WidgetState.serializer(), after)).apply()
        HomeWidgets.refresh(context)
    }

    fun look(context: Context, id: Int): WidgetStyle =
        widgetStyleOf(prefs(context).getString(LOOK + id, null) ?: load(context).rules.look)

    fun setLook(context: Context, id: Int, look: String) = prefs(context).edit().putString(LOOK + id, look).apply()

    fun friend(context: Context, id: Int): String? = prefs(context).getString(FRIEND + id, null)

    fun setFriend(context: Context, id: Int, friendId: String) = prefs(context).edit().putString(FRIEND + id, friendId).apply()

    fun forget(context: Context, ids: IntArray) = prefs(context).edit().apply {
        ids.forEach { remove(LOOK + it); remove(FRIEND + it) }
    }.apply()
}

/** The main widget: the run of days, the evening, the last hour, wins, friends and the gift. */
class TeeraWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { HomeWidgets.drawMain(context, manager, it) }
        HomeWidgets.scheduleNext(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        HomeWidgets.drawMain(context, manager, id)

    override fun onDeleted(context: Context, ids: IntArray) = WidgetStore.forget(context, ids)

    override fun onEnabled(context: Context) {
        WidgetStore.prefs(context).edit().putBoolean(WidgetStore.KEY_ADDED, true).apply()
        HomeWidgets.added(context)
    }

    companion object {
        const val EXTRA_ACTION = "teera.action"
        const val ACTION_PEOPLE = "people"
        const val ACTION_MAIN = "widget"
        const val ACTION_FRIEND = "friend:"
    }
}

/** The friend's widget (extra 4): one friend, their run of days, online or not, and «تحداه». */
class FriendWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        ids.forEach { HomeWidgets.drawFriend(context, manager, it) }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        HomeWidgets.drawFriend(context, manager, id)

    override fun onDeleted(context: Context, ids: IntArray) = WidgetStore.forget(context, ids)
}

/** The clock's turn: the evening starting, an hour gone, the last hour's minutes, midnight. */
class WidgetTick : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_VISIT) return visit(context, goAsync())
        HomeWidgets.refresh(context)
    }

    /** «استلمها» (extra 5): the day's visit and its dinars from the widget, the game left closed. */
    private fun visit(context: Context, done: PendingResult) {
        Thread {
            runCatching {
                val id = WidgetStore.prefs(context).getString("playerId", null) ?: return@runCatching
                val base = HomeWidgets.serverHttp ?: return@runCatching
                val request = okhttp3.Request.Builder()
                    .url("$base/widget/visit/$id")
                    .post(with(okhttp3.RequestBody.Companion) { ByteArray(0).toRequestBody(null) })
                    .build()
                okhttp3.OkHttpClient().newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val daily = Protocol.json.decodeFromString(ServerMessage.Daily.serializer(), response.body?.string().orEmpty())
                    HomeWidgets.heardDaily(context, daily)
                }
            }
            done.finish()
        }.start()
    }

    companion object {
        const val ACTION_TICK = "com.teera.app.WIDGET_TICK"
        const val ACTION_VISIT = "com.teera.app.WIDGET_VISIT"
    }
}

object HomeWidgets {
    /** The room server's https address (the widget's own visit asks it): this build's server. */
    val serverHttp: String?
        get() = BuildConfig.SERVER_URL.takeIf { it.startsWith("wss://") }?.let { "https://" + it.removePrefix("wss://").substringBefore('/') }

    private fun manager(context: Context) = AppWidgetManager.getInstance(context)

    private fun ids(context: Context, provider: Class<*>): IntArray =
        runCatching { manager(context).getAppWidgetIds(ComponentName(context, provider)) }.getOrNull() ?: IntArray(0)

    /** How many of the main widgets are on the home screens now. */
    fun count(context: Context): Int = ids(context, TeeraWidget::class.java).size

    /** Everything redrawn from what is known now, and the next turn of the clock booked. */
    fun refresh(context: Context) {
        val m = manager(context)
        ids(context, TeeraWidget::class.java).forEach { drawMain(context, m, it) }
        ids(context, FriendWidget::class.java).forEach { drawFriend(context, m, it) }
        scheduleNext(context)
        Badge.apply(context)
    }

    /** The day's news from the server (the app's hello, or the widget's own visit). */
    fun heardDaily(context: Context, daily: ServerMessage.Daily) = WidgetStore.update(context) {
        it.afterVisit(daily, System.currentTimeMillis())
    }

    // -- drawing ----------------------------------------------------------------------------------

    /** The widget's size in dp as the launcher gives it (portrait: the least width, the most height). */
    private fun sizeOf(context: Context, id: Int, fallbackW: Int, fallbackH: Int): Pair<Int, Int> {
        val o = manager(context).getAppWidgetOptions(id)
        val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 40 } ?: fallbackW
        val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 40 } ?: fallbackH
        return w to h
    }

    /** The launcher's own corner (Android 12 and later), so the picture lines up with the widget's clip. */
    private fun cornerDp(context: Context): Float {
        if (Build.VERSION.SDK_INT < 31) return 16f
        val px = context.resources.getDimension(android.R.dimen.system_app_widget_background_radius)
        return px / context.resources.displayMetrics.density
    }

    private fun measurer(context: Context, density: Density) = TextMeasurer(createFontFamilyResolver(context), density, LayoutDirection.Rtl)

    private fun paint(context: Context, wDp: Int, hDp: Int, draw: androidx.compose.ui.graphics.drawscope.DrawScope.(TextMeasurer) -> Unit): Bitmap {
        val dm = context.resources.displayMetrics
        // Kept under the widget's bitmap limit (1.5 × the screen's own pixels across all widgets).
        val scale = minOf(dm.density, 3f)
        val w = (wDp * scale).toInt().coerceAtLeast(1)
        val h = (hDp * scale).toInt().coerceAtLeast(1)
        val image = ImageBitmap(w, h)
        val density = Density(scale, 1f)
        CanvasDrawScope().draw(density, LayoutDirection.Rtl, Canvas(image), Size(w.toFloat(), h.toFloat())) { draw(measurer(context, density)) }
        return image.asAndroidBitmap()
    }

    private fun open(context: Context, action: String, code: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(TeeraWidget.EXTRA_ACTION, action)
        }
        return PendingIntent.getActivity(context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun broadcast(context: Context, action: String, code: Int): PendingIntent =
        PendingIntent.getBroadcast(context, code, Intent(context, WidgetTick::class.java).setAction(action), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** A clickable place over the picture: [frame]'s padding leaves its child just over the button. */
    private fun RemoteViews.place(frame: Int, child: Int, dm: android.util.DisplayMetrics, l: Float, t: Float, r: Float, b: Float, w: Float, h: Float) {
        fun px(dp: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, dm).toInt()
        setViewPadding(frame, px(l), px(t), px(w - r), px(h - b))
        setViewVisibility(child, View.VISIBLE)
    }

    fun drawMain(context: Context, manager: AppWidgetManager, id: Int) {
        val state = WidgetStore.load(context)
        val now = System.currentTimeMillis()
        val moment = widgetMoment(state, now)
        val news = widgetNews(moment)
        val style = WidgetStore.look(context, id)
        val (w, h) = sizeOf(context, id, 338, 158)
        val corner = cornerDp(context)
        // The last hour's minutes tick live in the system's chronometer, laid over the line.
        val live = state.rules.countdown && moment.face == WidgetFace.LAST_HOUR
        var line: com.teera.app.ui.WidgetLine? = null
        val bitmap = paint(context, w, h) { m -> line = drawTeeraWidget(style, news, m, corner.dp, liveLine = !live) }
        val views = RemoteViews(context.packageName, R.layout.widget_teera).apply {
            setImageViewBitmap(R.id.widget_picture, bitmap)
            setContentDescription(R.id.widget_picture, com.teera.app.ui.widgetWords(news).let { "${it.first}. ${it.second}" })
            setOnClickPendingIntent(R.id.widget_root, open(context, TeeraWidget.ACTION_MAIN + ":" + moment.face.name.lowercase(), 1))
            val dm = context.resources.displayMetrics
            val wide = w.toFloat() / h >= 1.5f
            setViewVisibility(R.id.widget_main, View.GONE)
            setViewVisibility(R.id.widget_people, View.GONE)
            if (wide) {
                // The buttons' places, as WidgetCanvas lays them (the gold on the right, «ويا ناس» on the left).
                val pad = if (style == WidgetStyle.FELT) 22f else 14f
                val colLeft = pad
                val colRight = if (style == WidgetStyle.FELT) w - 22f else w - 14f - (if (style == WidgetStyle.CAFE) 96f else 100f) - 12f
                val top = if (style == WidgetStyle.FELT) h - 18f - 38f else (line?.let { it.top + it.height + 8f } ?: (h - 52f))
                val half = (colRight - colLeft - 8f) / 2f
                place(R.id.widget_main_frame, R.id.widget_main, dm, colLeft + half + 8f, top, colRight, top + 38f, w.toFloat(), h.toFloat())
                place(R.id.widget_people_frame, R.id.widget_people, dm, colLeft, top, colLeft + half, top + 38f, w.toFloat(), h.toFloat())
                val mainAction = when (moment.face) {
                    WidgetFace.GIFT -> broadcast(context, WidgetTick.ACTION_VISIT, 9)
                    WidgetFace.FRIENDS -> open(context, TeeraWidget.ACTION_PEOPLE, 4)
                    else -> open(context, TeeraWidget.ACTION_MAIN + ":" + moment.face.name.lowercase() + ":button", 2)
                }
                setOnClickPendingIntent(R.id.widget_main, mainAction)
                setOnClickPendingIntent(R.id.widget_people, open(context, TeeraWidget.ACTION_PEOPLE, 3))
            }
            val l = line
            if (live && l != null && Build.VERSION.SDK_INT >= 24) {
                setViewVisibility(R.id.widget_countdown, View.VISIBLE)
                fun px(dp: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, dm).toInt()
                setViewPadding(R.id.widget_countdown_frame, px(l.left), px(l.top), px(w - l.left - l.width), 0)
                val base = android.os.SystemClock.elapsedRealtime() + (moment.midnight - now)
                setChronometer(R.id.widget_countdown, base, "باقي %s على ${news.streak} يوم", true)
                setChronometerCountDown(R.id.widget_countdown, true)
            } else setViewVisibility(R.id.widget_countdown, View.GONE)
        }
        runCatching { manager.updateAppWidget(id, views) }
    }

    fun drawFriend(context: Context, manager: AppWidgetManager, id: Int) {
        val state = WidgetStore.load(context)
        val pal: WidgetPal = WidgetStore.friend(context, id)?.let { f -> state.pals.firstOrNull { it.id == f } }
            ?: state.pals.firstOrNull() ?: WidgetPal("", "صديقك", "p:0")
        val now = System.currentTimeMillis()
        val friend = WidgetFriend(
            name = pal.name, picture = pictureOf(pal.avatar), streak = pal.streak,
            online = now - pal.seenAt in 0 until state.rules.friendsMinutes * 60_000L,
            playedToday = pal.playedDay == BaghdadTime.day(now),
        )
        val (w, h) = sizeOf(context, id, 338, 158)
        val corner = cornerDp(context)
        val bitmap = paint(context, w, h) { m -> drawFriendWidget(friend, m, corner.dp) }
        val views = RemoteViews(context.packageName, R.layout.widget_teera).apply {
            setImageViewBitmap(R.id.widget_picture, bitmap)
            setContentDescription(R.id.widget_picture, "${friend.name}: ${friend.streak} يوم")
            setViewVisibility(R.id.widget_countdown, View.GONE)
            setViewVisibility(R.id.widget_people, View.GONE)
            val challenge = open(context, TeeraWidget.ACTION_FRIEND + pal.id, 100 + id)
            setOnClickPendingIntent(R.id.widget_root, challenge)
            setOnClickPendingIntent(R.id.widget_main, challenge)
            setViewVisibility(R.id.widget_main, View.GONE)
        }
        runCatching { manager.updateAppWidget(id, views) }
    }

    // -- the clock ---------------------------------------------------------------------------------------

    /** The next moment a widget changes by itself, booked (inexact, so it costs the battery nothing much). */
    fun scheduleNext(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = broadcast(context, WidgetTick.ACTION_TICK, 7)
        if (count(context) == 0 && ids(context, FriendWidget::class.java).isEmpty()) {
            alarms.cancel(pending)
            return
        }
        val now = System.currentTimeMillis()
        val next = widgetMoment(WidgetStore.load(context), now).nextChange
        val window = if (next - now < 5 * 60_000L) 30_000L else 5 * 60_000L
        runCatching { alarms.setWindow(AlarmManager.RTC, next, window, pending) }
    }

    // -- the ask, and its reward ---------------------------------------------------------------------------

    /** The launcher's own «add widget» window (Android 8 and later), or false where it has none. */
    fun askToPin(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 26) return false
        val m = manager(context)
        if (!m.isRequestPinAppWidgetSupported) return false
        val done = PendingIntent.getBroadcast(
            context, 11, Intent(context, WidgetPinned::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        return m.requestPinAppWidget(ComponentName(context, TeeraWidget::class.java), null, done)
    }

    /** A widget is on the home screen now: the app tells the server, which pays once. */
    var onAdded: (() -> Unit)? = null

    fun added(context: Context) {
        WidgetStore.prefs(context).edit().putBoolean(WidgetStore.KEY_ADDED, true).apply()
        onAdded?.invoke()
        refresh(context)
    }
}

/** The launcher says the widget asked for from the app was placed. */
class WidgetPinned : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = HomeWidgets.added(context)
}

/** Long-press on the icon (extra 2): play now, with friends, the day's gift; set from admin. */
object Shortcuts {
    fun apply(context: Context, on: Boolean) {
        if (Build.VERSION.SDK_INT < 25) return
        val sm = context.getSystemService(ShortcutManager::class.java) ?: return
        if (!on) return runCatching { sm.removeAllDynamicShortcuts() }.let { }
        fun shortcut(id: String, label: String, action: String) = ShortcutInfo.Builder(context, id)
            .setShortLabel(label)
            .setIcon(Icon.createWithResource(context, R.mipmap.ic_launcher))
            .setIntent(Intent(context, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra(TeeraWidget.EXTRA_ACTION, action))
            .build()
        runCatching {
            sm.dynamicShortcuts = listOf(
                shortcut("quick", "العب سريع", TeeraWidget.ACTION_PEOPLE),
                shortcut("friends", "ويا جماعتك", "friends"),
                shortcut("gift", "هديتي اليومية", TeeraWidget.ACTION_MAIN + ":gift"),
            )
        }
    }
}

/**
 * The number on the icon (extra 3): Android shows a dot or a number only beside a waiting
 * notification, so the run at risk and the gift waiting come as one quiet notification of
 * the widget's own (launchers that draw numbers show 1), gone once the day is visited.
 */
object Badge {
    private const val CHANNEL = "teera_badge"
    private const val ID = 4343

    fun apply(context: Context) {
        val state = WidgetStore.load(context)
        val nm = context.getSystemService(android.app.NotificationManager::class.java) ?: return
        val face = widgetMoment(state, System.currentTimeMillis()).face
        val waiting = state.rules.badge && face in setOf(WidgetFace.EVENING, WidgetFace.LAST_HOUR, WidgetFace.GIFT)
        if (!waiting || (Build.VERSION.SDK_INT >= 33 &&
                context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
        ) return nm.cancel(ID)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                android.app.NotificationChannel(CHANNEL, "رقم على الأيقونة", android.app.NotificationManager.IMPORTANCE_MIN).apply {
                    description = "سلسلتك بخطر أو هديتك تنتظر"
                    setShowBadge(true); setSound(null, null); enableVibration(false)
                },
            )
        }
        if (Build.VERSION.SDK_INT < 26) return
        val news = widgetNews(widgetMoment(state, System.currentTimeMillis()))
        val words = com.teera.app.ui.widgetWords(news)
        val n = android.app.Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(words.first)
            .setContentText(words.second)
            .setNumber(1)
            .setBadgeIconType(android.app.Notification.BADGE_ICON_SMALL)
            .setOnlyAlertOnce(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    context, 12, Intent(context, MainActivity::class.java).putExtra(TeeraWidget.EXTRA_ACTION, TeeraWidget.ACTION_MAIN + ":badge"),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .build()
        runCatching { nm.notify(ID, n) }
    }
}
