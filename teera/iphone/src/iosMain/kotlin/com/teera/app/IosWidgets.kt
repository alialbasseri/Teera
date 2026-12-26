@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.teera.app

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.teera.app.ui.WidgetFriend
import com.teera.app.ui.WidgetLine
import com.teera.app.ui.WidgetSize
import com.teera.app.ui.WidgetStyle
import com.teera.app.ui.drawFriendWidget
import com.teera.app.ui.drawTeeraWidget
import com.teera.app.ui.pictureOf
import com.teera.app.ui.widgetNews
import com.teera.app.ui.widgetWords
import com.teera.core.BaghdadTime
import com.teera.core.Protocol
import com.teera.core.WidgetFace
import com.teera.core.WidgetPal
import com.teera.core.WidgetState
import com.teera.core.widgetMoment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import platform.Foundation.NSDate
import platform.Foundation.NSFileManager
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToFile

/**
 * Item 28 on the iPhone: Teera's home-screen widget. WidgetKit cannot run the game's code, so
 * the app draws the widget's pictures itself, with the very drawing Android uses
 * (WidgetCanvas.kt), for each face the day will bring (the gift, the evening, the last hour,
 * midnight), and leaves them with a list in the app group's folder. The widget extension
 * (TeeraHomeWidget.swift) shows each picture at its time, and ticks the last hour's minutes
 * live over the picture with the system's own timer. The Swift app hands its WidgetKit part
 * over at start (TeeraWidgets in WidgetKitBridge.swift).
 */
interface WidgetKitBridge {
    /** The app group's folder for the widget, or "" when this build has no app group (unsigned). */
    fun folder(): String

    /** Asks WidgetKit to read the pictures again. */
    fun reload()
}

/** The pictures and words of one face, for the extension. Sizes and places are in points. */
@Serializable
data class WkRect(val l: Float, val t: Float, val w: Float, val h: Float, val centred: Boolean = false)

@Serializable
data class WkPicture(val file: String, val w: Float, val h: Float, val line: WkRect? = null, val main: WkRect? = null, val people: WkRect? = null)

@Serializable
data class WkEntry(
    /** From when this face shows, in seconds since 1970. */
    val at: Double,
    val face: String,
    /** The last hour and the evening: midnight, for the live timer (0: none). */
    val countdownTo: Double = 0.0,
    val streak: Int,
    /** The words, for the lock screen's own widgets and for VoiceOver. */
    val title: String,
    val line: String,
    /** How full the lock screen's ring is: the day left when the run is at risk, else full or empty. */
    val ring: Float,
    /** "cafe-medium", "felt-small", ... */
    val pictures: Map<String, WkPicture>,
)

@Serializable
data class WkFriend(val id: String, val name: String, val pictures: Map<String, WkPicture>)

@Serializable
data class WkManifest(val written: Double, val entries: List<WkEntry>, val friend: WkFriend? = null, val lookDefault: String)

/** Teera widgets on this iPhone's home and lock screens now, as WidgetKit last said. */
@Suppress("unused")
fun widgetsChanged(count: Int) = onMain { IosWidgets.changed(count) }

@Suppress("unused")
fun useWidgetKit(bridge: WidgetKitBridge) {
    IosWidgets.bridge = bridge
}

/**
 * The checks (-teeraWidgetCheck): a set day drawn at once, so the build's machine can show the
 * pictures the iPhone would get, from the app's own drawing on iOS.
 */
@Suppress("unused")
fun widgetCheck() = onMain {
    val now = (NSDate().timeIntervalSince1970 * 1000).toLong()
    IosWidgets.publish(
        WidgetState(
            streak = 12, best = 30, visitDay = BaghdadTime.day(now) - 1, nextDinars = 60,
            pals = listOf(WidgetPal("a", "أحمد", "p:5", 21, seenAt = now), WidgetPal("b", "سارة", "p:2", 8)),
        ),
        now,
    )
}

internal object IosWidgets {
    var bridge: WidgetKitBridge? = null
    private val prefs = IosPrefs()
    private const val KEY = "widgetState"
    private const val KEY_SENT = "widgetAddedSent"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    var count = 0
        private set

    fun load(): WidgetState = prefs.getString(KEY, null)
        ?.let { runCatching { Protocol.json.decodeFromString(WidgetState.serializer(), it) }.getOrNull() } ?: WidgetState()

    /** What the widget knows, changed; the pictures are drawn again when something did change. */
    fun update(change: (WidgetState) -> WidgetState) {
        val before = load()
        val after = change(before)
        if (after == before) return
        prefs.edit().putString(KEY, Protocol.json.encodeToString(WidgetState.serializer(), after)).apply()
        publish(after, (NSDate().timeIntervalSince1970 * 1000).toLong())
    }

    /** The app went out of sight: the faces from now on, drawn fresh (the hours have moved). */
    fun refresh() = publish(load(), (NSDate().timeIntervalSince1970 * 1000).toLong())

    /** WidgetKit counted the widgets: the first one pays the admin page's dinars, once (the server keeps it once too). */
    fun changed(n: Int) {
        count = n
        if (n > 0 && !prefs.getBoolean(KEY_SENT, false) && model.state.value.config.features.widget) {
            model.widgetAdded("ios")
            prefs.edit().putBoolean(KEY_SENT, true).apply()
        }
    }

    fun publish(state: WidgetState, now: Long) {
        val bridge = bridge ?: return
        val folder = bridge.folder().ifEmpty { return }
        job?.cancel()
        job = scope.launch {
            runCatching { write(folder, state, now) }
            onMain { bridge.reload() }
        }
    }

    private val looks = listOf(WidgetStyle.CAFE to "cafe", WidgetStyle.FELT to "felt", WidgetStyle.MEDALLION to "medallion")

    private fun write(folder: String, state: WidgetState, now: Long) {
        val files = NSFileManager.defaultManager
        files.createDirectoryAtPath(folder, withIntermediateDirectories = true, attributes = null, error = null)
        // Each drawing gets its own names, so WidgetKit never shows yesterday's picture from its cache.
        val stamp = now.toString(36)
        val written = mutableSetOf("widget.json")
        val entries = mutableListOf<WkEntry>()
        var t = now
        var lastFace: WidgetFace? = null
        // The faces of the next day and a half: one picture each (the evening's and the last hour's
        // minutes tick live over theirs), at most eight.
        while (entries.size < 8 && t < now + 36 * 3_600_000L) {
            val m = widgetMoment(state, t)
            if (m.face != lastFace) {
                val news = widgetNews(m)
                val live = m.face == WidgetFace.EVENING || m.face == WidgetFace.LAST_HOUR
                val pictures = mutableMapOf<String, WkPicture>()
                looks.forEach { (style, name) ->
                    listOf(WidgetSize.MEDIUM to "medium", WidgetSize.SMALL to "small").forEach { (size, sizeName) ->
                        val file = "w$stamp-${entries.size}-$name-$sizeName.png"
                        var line: WidgetLine? = null
                        save("$folder/$file", size.w.value, size.h.value) { measurer ->
                            line = drawTeeraWidget(style, news, measurer, 22.dp, liveLine = !live)
                        }
                        written += file
                        pictures["$name-$sizeName"] = picture(file, size, line)
                    }
                }
                val words = widgetWords(news)
                val eveningMinutes = (24 - state.rules.eveningHour).coerceIn(1, 24) * 60f
                entries += WkEntry(
                    at = t / 1000.0,
                    face = m.face.name.lowercase(),
                    countdownTo = if (live) m.midnight / 1000.0 else 0.0,
                    streak = m.streak,
                    title = words.first,
                    line = words.second,
                    ring = when (m.face) {
                        WidgetFace.EVENING, WidgetFace.LAST_HOUR -> ((m.hoursLeft * 60 + m.minutesLeft) / eveningMinutes).coerceIn(0.04f, 1f)
                        WidgetFace.LOST -> 0f
                        else -> 1f
                    },
                    pictures = pictures,
                )
                lastFace = m.face
            }
            if (m.nextChange <= t) break
            t = m.nextChange
        }
        // The friend's widget: the friend seen online last, as on Android before one is picked.
        val pal = state.pals.maxByOrNull { it.seenAt }
        val friend = pal?.let { p ->
            val f = WidgetFriend(
                name = p.name, picture = pictureOf(p.avatar), streak = p.streak,
                online = now - p.seenAt in 0 until state.rules.friendsMinutes * 60_000L,
                playedToday = p.playedDay == BaghdadTime.day(now),
            )
            val pictures = mutableMapOf<String, WkPicture>()
            listOf(WidgetSize.MEDIUM to "medium", WidgetSize.SMALL to "small").forEach { (size, sizeName) ->
                val file = "f$stamp-$sizeName.png"
                save("$folder/$file", size.w.value, size.h.value) { measurer -> drawFriendWidget(f, measurer, 22.dp) }
                written += file
                pictures[sizeName] = WkPicture(file, size.w.value, size.h.value)
            }
            WkFriend(p.id, p.name, pictures)
        }
        val manifest = WkManifest(now / 1000.0, entries, friend, state.rules.look)
        Protocol.json.encodeToString(WkManifest.serializer(), manifest).encodeToByteArray().toNSData()
            .writeToFile("$folder/widget.json", atomically = true)
        // Yesterday's pictures go.
        files.contentsOfDirectoryAtPath(folder, error = null)?.forEach { name ->
            val n = name as? String ?: return@forEach
            if (n !in written) files.removeItemAtPath("$folder/$n", error = null)
        }
    }

    private fun picture(file: String, size: WidgetSize, line: WidgetLine?): WkPicture = WkPicture(
        file, size.w.value, size.h.value,
        line = line?.takeIf { it.width > 0f }?.let { WkRect(it.left, it.top, it.width, it.height, it.centred) },
        main = line?.main?.let { WkRect(it.left, it.top, it.width, it.height) },
        people = line?.people?.let { WkRect(it.left, it.top, it.width, it.height) },
    )

    /** Draws [wPt] × [hPt] points at three pixels a point (the iPhone's own) and saves it as a PNG. */
    private fun save(path: String, wPt: Float, hPt: Float, draw: DrawScope.(TextMeasurer) -> Unit) {
        val scale = 3f
        val w = (wPt * scale).toInt()
        val h = (hPt * scale).toInt()
        val image = ImageBitmap(w, h)
        val density = Density(scale, 1f)
        val measurer = TextMeasurer(createFontFamilyResolver(), density, LayoutDirection.Rtl)
        CanvasDrawScope().draw(density, LayoutDirection.Rtl, Canvas(image), Size(w.toFloat(), h.toFloat())) { draw(measurer) }
        val png = Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)?.bytes ?: return
        png.toNSData().writeToFile(path, atomically = true)
    }
}
