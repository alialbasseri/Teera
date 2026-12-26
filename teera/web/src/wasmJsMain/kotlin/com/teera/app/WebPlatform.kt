package com.teera.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontWeight
import kotlin.js.JsString
import kotlinx.browser.localStorage
import kotlinx.browser.window
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.await
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.Int16Array
import org.khronos.webgl.Int8Array
import org.khronos.webgl.get
import org.khronos.webgl.set
import org.w3c.fetch.Response

/*
 * What a browser does its own way: the web's answers to the questions the phone's
 * Platform.kt answers for Android. Everything else is the phone's code, shared.
 */

typealias Picture = ImageBitmap

/** The game in this browser tab: its settings live in the browser's own storage. */
class WebApp {
    val prefs = WebPrefs()
}

typealias PlatformApp = WebApp

/** A picked photo: its encoded bytes. */
typealias PhotoSource = ByteArray

private fun pageHost(): String = js("location.host")
private fun pageSecure(): Boolean = js("location.protocol === 'https:'")

object AppInfo {
    /** The web build number the server books (as 30000 + this). Up by one each release. */
    const val VERSION_CODE = 6
    const val VERSION_NAME = "3.0"
    /** The web has no store version: the store calls never show here anyway (no link). */
    const val FROM_STORE = false
    const val FROM_STORE_TEST = false

    /**
     * The game's own server when the page comes from it (/play); the live one when it is
     * opened from anywhere else (a local test).
     */
    val SERVER_URL: String by lazy {
        val host = pageHost()
        val local = host.isEmpty() || host.startsWith("localhost") || host.startsWith("127.")
        if (local) "wss://teera.techvisi0n.com/ws" else (if (pageSecure()) "wss://" else "ws://") + host + "/ws"
    }
    const val PLATFORM = "web"

    /** Whether this app can play a table on the Wi-Fi (the menu's «وايفاي»). */
    const val HAS_WIFI = false
}

private fun jsNow(): Double = js("Date.now()")
private fun jsUptime(): Double = js("performance.now()")

/** year,dayOfYear,day,month for [ms] in the browser's own time zone. */
private fun jsDateParts(ms: Double): String = js(
    "(() => { const d = new Date(ms); const start = new Date(d.getFullYear(), 0, 0); " +
        "return d.getFullYear() + ',' + Math.floor((d - start) / 86400000) + ',' + d.getDate() + ',' + (d.getMonth() + 1); })()",
)

/** One thread in a browser: these mark what other platforms share between threads. */
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.FIELD)
annotation class SharedVolatile

@Target(AnnotationTarget.FUNCTION)
annotation class SharedSynchronized

fun nowMillis(): Long = jsNow().toLong()

fun uptimeMillis(): Long = jsUptime().toLong()

/** A browser runs everything on one thread; there is no separate pool for blocking work. */
val ioDispatcher: CoroutineDispatcher get() = Dispatchers.Default

fun testMode(): Boolean = false

fun dateParts(ms: Long): IntArray = jsDateParts(ms.toDouble()).split(',').map { it.toInt() }.toIntArray()

/** One thread: nothing to lock against. */
class Lock

inline fun <T> Lock.locked(block: () -> T): T = block()

/** Esc does what the phone's back button does: the innermost screen that wants it, first. */
object BackStack {
    class Entry(var enabled: Boolean, var onBack: () -> Unit)

    private val entries = mutableStateListOf<Entry>()

    fun add(entry: Entry) = entries.add(entry)
    fun remove(entry: Entry) = entries.remove(entry)

    fun back(): Boolean {
        val entry = entries.lastOrNull { it.enabled } ?: return false
        entry.onBack()
        return true
    }
}

@Composable
fun BackPress(enabled: Boolean, onBack: () -> Unit) {
    val latest = rememberUpdatedState(onBack)
    val entry = remember { BackStack.Entry(enabled) { latest.value() } }
    entry.enabled = enabled
    DisposableEffect(entry) {
        BackStack.add(entry)
        onDispose { BackStack.remove(entry) }
    }
}

// -- files the page fetches before the game starts -----------------------------------

fun Int8Array.toByteArray(): ByteArray = ByteArray(length) { this[it] }

fun ByteArray.toInt8Array(): Int8Array {
    val array = Int8Array(size)
    for (i in indices) array[i] = this[i]
    return array
}

fun Int16Array.toShortArray(): ShortArray = ShortArray(length) { this[it] }

fun ShortArray.toInt16Array(): Int16Array {
    val array = Int16Array(size)
    for (i in indices) array[i] = this[i]
    return array
}

/** A file next to the page, or null. */
suspend fun fetchBytes(path: String): ByteArray? = runCatching {
    val response = window.fetch(path).await<Response>()
    if (!response.ok) return null
    Int8Array(response.arrayBuffer().await<ArrayBuffer>()).toByteArray()
}.getOrNull()

/**
 * Skia in the browser has no fonts of its own, so the game's are fetched before the first
 * screen is drawn, and the faces with them.
 */
object WebAssets {
    val fonts = HashMap<String, ByteArray>()
    val faces = HashMap<String, ImageBitmap>()

    // Noto Emoji (SIL OFL) stands in for the emoji in the game's words: Skia here has none.
    private val fontNames = listOf(
        "el_messiri_medium", "el_messiri_bold", "aref_ruqaa_regular", "aref_ruqaa_bold",
        "noto_emoji", "symbols_a", "symbols_b", "symbols_c",
    )

    /** Fonts that only stand in for characters the game's own fonts lack. */
    val fallbacks = listOf("noto_emoji", "symbols_a", "symbols_b", "symbols_c")
    private val faceNames = listOf(
        "face_joy", "face_rofl", "face_smirk", "face_cool", "face_think", "face_eyes",
        "face_scream", "face_cry", "face_steam", "face_clap", "face_muscle", "face_fire",
    )

    suspend fun load() {
        fontNames.forEach { name -> fetchBytes("fonts/$name.ttf")?.let { fonts[name] = it } }
        faceNames.forEach { name ->
            fetchBytes("faces/$name.png")?.let { bytes -> Pictures.decode(bytes)?.let { faces[name] = it } }
        }
    }
}

fun appFont(name: String, weight: FontWeight): Font =
    androidx.compose.ui.text.platform.Font(identity = name, data = WebAssets.fonts[name] ?: ByteArray(0), weight = weight)

@Composable
fun facePainter(name: String): Painter = remember(name) {
    WebAssets.faces[name]?.let { BitmapPainter(it) } ?: ColorPainter(Color.Transparent)
}

private fun jsPushToken(onToken: (JsString) -> Unit): Unit =
    js("{ if (window.teeraPush) window.teeraPush.token((t) => onToken(t)); }")

/** A browser cannot photograph its own page; a report goes without the screen. */
@Composable
fun rememberScreenshot(): Picture? = null

private fun jsPickImage(onPicked: (Int8Array) -> Unit): Unit = js(
    "{ const input = document.createElement('input'); input.type = 'file'; input.accept = 'image/*';" +
        " input.onchange = () => { const f = input.files && input.files[0]; if (f) f.arrayBuffer().then(b => onPicked(new Int8Array(b))); };" +
        " input.click(); }",
)

/** The computer's or phone's own file picker, for a picture; [onPicked] gets its bytes. */
fun pickImage(onPicked: (ByteArray) -> Unit) = jsPickImage { array -> onPicked(array.toByteArray()) }

@Composable
fun rememberPicturePicker(onPicked: (Picture) -> Unit): () -> Unit {
    val latest = rememberUpdatedState(onPicked)
    return remember {
        { pickImage { bytes -> Pictures.decode(bytes)?.let { latest.value(it) } } }
    }
}

/** The view model's footing in a browser: storage is the browser's own. */
abstract class PlatformViewModel(app: PlatformApp) {
    /** The home-screen widget's news (item 28): what it knows of the player, changed by [change]. */
    protected fun widgetFeed(change: (com.teera.core.WidgetState) -> com.teera.core.WidgetState) { Unit }
    /** How many of the game's widgets are on the home screens (item 28). */
    protected fun widgetsOnScreen(): Int = 0
    /** The launcher's own «add widget» window, where the phone has one. */
    protected fun askToPinWidget(): Boolean = false
    /** Which phone this is for the widget ("android", "ios"), or null where there are no widgets. */
    protected val widgetPlatform: String? = null

    protected val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    protected val prefs: WebPrefs = app.prefs
    protected val platformApp: PlatformApp = app

    protected fun readData(name: String): ByteArray? =
        localStorage.getItem("teera.file.$name")?.let { unbase64(it) }

    protected fun writeData(name: String, bytes: ByteArray) {
        runCatching { localStorage.setItem("teera.file.$name", base64(bytes)) }
    }

    /** The browser's address for notifications, once the player allowed them (index.html, teeraPush). */
    protected fun pushToken(onToken: (String) -> Unit) = jsPushToken { token -> onToken(token.toString()) }

    protected open fun onCleared() = Unit

    /**
     * A shared picture ([png]) from a browser: the phone's share sheet with [caption] where
     * the browser can share files (most phones' browsers), else a download of the PNG.
     * Gives "" once the sheet is up; after a download, the line to show while the caller
     * copies [caption] to the clipboard; null if neither worked (the caller shares the words).
     */
    fun sharePicture(png: ByteArray, caption: String): String? = when (jsSharePicture(base64(png), caption, "teera-${jsNow().toLong()}.png")) {
        "shared" -> ""
        "saved" -> "نزلت الصورة، والكلام انسخ. الصقه وياها"
        else -> null
    }
}

/** "shared" if the share sheet took the picture, "saved" if it was downloaded instead, "" if neither. */
private fun jsSharePicture(data: String, caption: String, name: String): String = js(
    "(() => { try { const raw = atob(data); const bytes = new Uint8Array(raw.length); for (let i = 0; i < raw.length; i++) bytes[i] = raw.charCodeAt(i); const blob = new Blob([bytes], { type: 'image/png' }); const file = new File([blob], name, { type: 'image/png' }); if (navigator.canShare && navigator.share && navigator.canShare({ files: [file] })) { navigator.share({ files: [file], text: caption }).catch(() => {}); return 'shared'; } const url = URL.createObjectURL(blob); const a = document.createElement('a'); a.href = url; a.download = name; document.body.appendChild(a); a.click(); a.remove(); setTimeout(() => URL.revokeObjectURL(url), 30000); return 'saved'; } catch (e) { return ''; } })()",
)

internal object Pictures {
    fun jpegBase64(picture: Picture, maxWidth: Int, maxHeight: Int, quality: Int): String? = runCatching {
        val scale = minOf(1f, maxWidth.toFloat() / picture.width, maxHeight.toFloat() / picture.height)
        val image = Image.makeFromBitmap(picture.asSkiaBitmap())
        val bytes = encode(image, (picture.width * scale).toInt().coerceAtLeast(1), (picture.height * scale).toInt().coerceAtLeast(1), quality)
            ?: return null
        base64(bytes)
    }.getOrNull()

    fun show(picture: Picture): ImageBitmap = picture

    /** A picture drawn in the app (a share card) as PNG bytes; null if it cannot be. */
    fun png(picture: ImageBitmap): ByteArray? = runCatching {
        Image.makeFromBitmap(picture.asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)?.bytes
    }.getOrNull()

    fun decode(bytes: ByteArray): ImageBitmap? = runCatching { Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()

    fun squareJpeg(app: PlatformApp, source: PhotoSource, size: Int, quality: Int): ByteArray? = runCatching {
        val full = Image.makeFromEncoded(source)
        val side = minOf(full.width, full.height)
        val surface = Surface.makeRasterN32Premul(size, size)
        surface.canvas.drawImageRect(
            full,
            Rect.makeXYWH((full.width - side) / 2f, (full.height - side) / 2f, side.toFloat(), side.toFloat()),
            Rect.makeWH(size.toFloat(), size.toFloat()),
        )
        surface.makeImageSnapshot().encodeToData(EncodedImageFormat.JPEG, quality)?.bytes
    }.getOrNull()

    private fun encode(image: Image, width: Int, height: Int, quality: Int): ByteArray? {
        val surface = Surface.makeRasterN32Premul(width, height)
        surface.canvas.drawImageRect(image, Rect.makeWH(width.toFloat(), height.toFloat()))
        return surface.makeImageSnapshot().encodeToData(EncodedImageFormat.JPEG, quality)?.bytes
    }
}

private fun jsCanFill(): Boolean = js("!!(document.fullscreenEnabled || document.webkitFullscreenEnabled)")
private fun jsIsFull(): Boolean = js("!!(document.fullscreenElement || document.webkitFullscreenElement)")
private fun jsHidden(): Boolean = js("!!document.hidden")
private fun jsTouchOnly(): Boolean = js("(() => { try { return window.matchMedia('(hover: none)').matches; } catch (e) { return false; } })()")

/** Asks the browser for full screen; [done] hears whether it was given (a browser only gives it after a tap or a key). */
private fun jsEnter(done: (Boolean) -> Unit): Unit = js(
    """{ try {
        const e = document.documentElement;
        const p = e.requestFullscreen ? e.requestFullscreen({ navigationUI: 'hide' }) : (e.webkitRequestFullscreen ? e.webkitRequestFullscreen() : null);
        if (p && p.then) p.then(() => done(true)).catch(() => done(false));
        else setTimeout(() => done(!!(document.fullscreenElement || document.webkitFullscreenElement)), 300);
    } catch (err) { done(false); } }""",
)
private fun jsExit(): Unit = js(
    "{ try { if (document.exitFullscreen) document.exitFullscreen().catch(() => {}); else if (document.webkitExitFullscreen) document.webkitExitFullscreen(); } catch (e) {} }",
)
private fun jsOnFullChange(onChange: () -> Unit): Unit = js(
    "{ document.addEventListener('fullscreenchange', () => onChange()); document.addEventListener('webkitfullscreenchange', () => onChange()); }",
)

/** F11 on any screen: the game's own full screen rather than the browser's, so Esc and the game agree. */
private fun jsOnF11(onKey: () -> Unit): Unit = js(
    "{ window.addEventListener('keydown', (e) => { if (e.key === 'F11' && !e.repeat) { e.preventDefault(); onKey(); } }, true); }",
)

/** Waits for the player's next tap, click or key, the only moment a browser allows full screen. */
private fun jsOnNextGesture(onGesture: () -> Unit): Unit = js(
    """{ const names = ['pointerup', 'mousedown', 'touchend', 'keydown'];
        const once = (e) => { if (e.type === 'keydown' && (e.key === 'Escape' || e.key === 'F11')) return; names.forEach(n => window.removeEventListener(n, once, true)); onGesture(); };
        names.forEach(n => window.addEventListener(n, once, true)); }""",
)
private fun jsWatchMouse(onMove: (Double) -> Unit): JsAny = js(
    "(() => { const f = (e) => { if (e.pointerType === 'mouse') onMove(e.clientY); }; window.addEventListener('pointermove', f, true); return f; })()",
)
private fun jsUnwatchMouse(f: JsAny): Unit = js("{ window.removeEventListener('pointermove', f, true); }")

private fun jsOnVisible(onVisible: () -> Unit): Unit =
    js("{ document.addEventListener('visibilitychange', () => { if (!document.hidden) onVisible(); }); }")

/**
 * The browser's own full screen, with nothing of the browser around the game: from the table's
 * menu, the profile's line, the pill at the top edge (any screen) or F11. The player's last
 * choice is kept in this browser; a browser only fills the screen after a tap or a key, so a
 * game left in full screen goes back to it with the player's first tap after it opens.
 * The iPhone's Safari has no full screen for pages: nothing is offered there.
 */
object FullScreen {
    val supported: Boolean = runCatching { jsCanFill() }.getOrDefault(false)

    /** Words for the settings line (ProfileScreen). */
    val note: String
        get() = if (touchOnly) "يخفي شريط المتصفح. اللعبة تتذكر اختيارك" else "اضغط \u2066F11\u2069 من أي شاشة، و\u2066Esc\u2069 يطلعك. اللعبة تتذكر اختيارك"

    private val touchOnly: Boolean = runCatching { jsTouchOnly() }.getOrDefault(false)

    var on by androidx.compose.runtime.mutableStateOf(false)
        private set

    private var prefs: WebPrefs? = null
    private var wanted = false
    private var waiting = false

    /** At start: watch the browser's full screen, take F11, and go back to the player's last choice. */
    fun start(prefs: WebPrefs) {
        if (!supported) return
        this.prefs = prefs
        wanted = prefs.getBoolean(KEY, false)
        jsOnFullChange {
            on = jsIsFull()
            // Leaving with Esc is the player's choice; a phone's browser leaving it on its own
            // as the game goes to the background is not.
            if (!on && !jsHidden()) keep(false)
        }
        jsOnF11 { toggle() }
        jsOnVisible { if (wanted && !jsIsFull()) armNextGesture() }
        if (wanted) armNextGesture()
    }

    fun toggle() = set(!jsIsFull())

    fun set(full: Boolean) {
        keep(full)
        if (full) jsEnter { given -> if (!given) armNextGesture() } else jsExit()
    }

    private fun armNextGesture() {
        if (waiting) return
        waiting = true
        jsOnNextGesture {
            waiting = false
            if (wanted && !jsIsFull()) jsEnter { }
        }
    }

    private fun keep(full: Boolean) {
        wanted = full
        prefs?.edit()?.putBoolean(KEY, full)?.apply()
    }

    /** Every move of the mouse over the page, its height from the top in dp (CSS pixels); returns how to stop. */
    fun watchMouse(onMove: (Float) -> Unit): () -> Unit {
        if (!supported) return {}
        val f = jsWatchMouse { y -> onMove(y.toFloat()) }
        return { jsUnwatchMouse(f) }
    }

    private const val KEY = "fullScreen"
}

private fun jsWakeLock(): JsAny? = js(
    "(() => { const h = { lock: null }; try { if (navigator.wakeLock) navigator.wakeLock.request('screen').then(l => { h.lock = l; }).catch(() => {}); } catch (e) {} return h; })()",
)
private fun jsWakeRelease(holder: JsAny): Unit = js("{ try { if (holder.lock) holder.lock.release(); } catch (e) {} }")

/** The phone or computer keeps its screen lit while the table is shown, where the browser allows it. */
@Composable
fun KeepScreenOn() {
    DisposableEffect(Unit) {
        val holder = jsWakeLock()
        onDispose { holder?.let(::jsWakeRelease) }
    }
}

private fun jsUserAgent(): String = js("navigator.userAgent || ''")

private fun jsLanguage(): String = js("navigator.language || ''")

/** The country the browser is set to ("ar-IQ" gives "IQ"), for the developer's coarse numbers; "" if none. */
fun regionCode(): String = jsLanguage().substringAfter('-', "").take(2).uppercase()

/** The browser and the system it runs on, for the developer's numbers. */
fun deviceName(): String {
    val agent = jsUserAgent()
    val browser = listOf("Edg/" to "Edge", "OPR/" to "Opera", "Firefox/" to "Firefox", "CriOS/" to "Chrome", "Chrome/" to "Chrome", "Safari/" to "Safari")
        .firstOrNull { agent.contains(it.first) }?.second ?: "متصفح"
    val system = listOf("iPhone" to "iPhone", "iPad" to "iPad", "Android" to "Android", "Windows" to "Windows", "Mac OS" to "Mac", "Linux" to "Linux")
        .firstOrNull { agent.contains(it.first) }?.second ?: ""
    return "$browser · $system".trim(' ', '·')
}

/** The ad's frames (ui/AdOverlay.kt), fetched once it is shown; null while loading. */
@Composable
fun rememberAdFrames(): ByteArray? = androidx.compose.runtime.produceState<ByteArray?>(null) {
    value = fetchBytes("ad/ad_frames.bin")
}.value

private fun jsReducedMotion(): Boolean = js("!!(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches)")

/** The browser says the person asked for less movement: no falling snow then. */
@androidx.compose.runtime.Composable
fun reducedMotion(): Boolean = androidx.compose.runtime.remember { jsReducedMotion() }


/** Item 22: no status bar capsule on a computer or in a browser; the profile shows no line for it. */
object LiveCapsule {
    const val supported = false
    const val canOpenSettings = false
    const val canTry = false
    fun status(): String = ""
    fun where(): String = ""
    fun steps(): List<String> = emptyList()
    fun openSettings() = Unit
    fun tryIt() = Unit
}
