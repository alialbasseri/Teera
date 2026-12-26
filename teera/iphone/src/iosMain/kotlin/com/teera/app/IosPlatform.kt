package com.teera.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontWeight
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKString
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import platform.Foundation.NSBundle
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarUnitDay
import platform.Foundation.NSCalendarUnitMonth
import platform.Foundation.NSCalendarUnitYear
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSRecursiveLock
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dataWithBytes
import platform.Foundation.NSLocale
import platform.Foundation.NSLocaleCountryCode
import platform.Foundation.currentLocale
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToFile
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIImage
import platform.UIKit.popoverPresentationController

/*
 * What an iPhone does its own way: the iOS answers to the questions the phone's Platform.kt
 * answers for Android. Everything else is the phone's code, shared.
 */

/** A picture taken or picked on this device. */
typealias Picture = ImageBitmap

/** The app as a whole: where it keeps its files and settings. */
class IosApp {
    val prefs = IosPrefs()

    /** The app's own documents folder. */
    val dataDir: String = (NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).firstOrNull() as? String)
        ?: NSProcessInfo.processInfo.environment["HOME"] as? String ?: "."
}

typealias PlatformApp = IosApp

/** A picked photo: its encoded bytes (JPEG or PNG). */
typealias PhotoSource = ByteArray

object AppInfo {
    /** The iPhone build number the server books (as 10000 + this). Up by one each release. */
    const val VERSION_CODE = 6
    const val VERSION_NAME = "3.0"
    /** teera-test unless the build came from the live branch (iphone/build.gradle.kts). */
    const val SERVER_URL = IosBuildInfo.SERVER_URL
    const val PLATFORM = "ios"

    /**
     * Installed from the store itself, so the call to move to the store's version never shows
     * here (Ali, 24 Dec), whatever the admin page's «بس للنسخ الأقدم من» says.
     */
    val FROM_STORE: Boolean by lazy {
        platform.Foundation.NSBundle.mainBundle.appStoreReceiptURL?.lastPathComponent == "receipt"
    }
    /** From TestFlight: its receipt is the sandbox one, and only a store build has it on the phone. */
    val FROM_STORE_TEST: Boolean by lazy {
        val url = platform.Foundation.NSBundle.mainBundle.appStoreReceiptURL
        url?.lastPathComponent == "sandboxReceipt" &&
            url.path?.let { platform.Foundation.NSFileManager.defaultManager.fileExistsAtPath(it) } == true
    }

    /** Whether this app can play a table on the Wi-Fi (the menu's «وايفاي»). */
    const val HAS_WIFI = true
}

/** Shared state read from more than one thread. */
typealias SharedVolatile = kotlin.concurrent.Volatile

/** The iPhone's voice touches its packets under its own lock (IosVoice.kt). */
@Target(AnnotationTarget.FUNCTION)
annotation class SharedSynchronized

fun nowMillis(): Long = (NSDate().timeIntervalSince1970 * 1000).toLong()

fun uptimeMillis(): Long = (NSProcessInfo.processInfo.systemUptime * 1000).toLong()

val ioDispatcher: CoroutineDispatcher get() = Dispatchers.IO

fun testMode(): Boolean = false

fun dateParts(ms: Long): IntArray {
    val date = NSDate.dateWithTimeIntervalSince1970(ms / 1000.0)
    val calendar = NSCalendar.currentCalendar
    val parts = calendar.components(NSCalendarUnitYear or NSCalendarUnitMonth or NSCalendarUnitDay, fromDate = date)
    val dayOfYear = calendar.ordinalityOfUnit(NSCalendarUnitDay, inUnit = NSCalendarUnitYear, forDate = date)
    return intArrayOf(parts.year.toInt(), dayOfYear.toInt(), parts.day.toInt(), parts.month.toInt())
}

/** A lock the shared code takes around state its callbacks share across threads. */
class Lock {
    val lock = NSRecursiveLock()
}

inline fun <T> Lock.locked(block: () -> T): T {
    lock.lock()
    try {
        return block()
    } finally {
        lock.unlock()
    }
}

/** An iPhone has no back button: every screen has its own way out. */
@Suppress("UNUSED_PARAMETER")
@Composable
fun BackPress(enabled: Boolean, onBack: () -> Unit) = Unit

/**
 * A file shipped in the app, under GameFiles/ in the Xcode project. (Not "Resources": iOS
 * takes a folder of that name at the top of an app for a Mac-style bundle and cannot read it.)
 */
fun bundled(folder: String, name: String, type: String): ByteArray? {
    val path = NSBundle.mainBundle.pathForResource(name, ofType = type, inDirectory = "GameFiles/$folder")
        ?: return null
    return NSData.dataWithContentsOfFile(path)?.toByteArray()
}

fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    if (size == 0) return ByteArray(0)
    return bytes!!.readBytes(size)
}

fun ByteArray.toNSData(): NSData = usePinned { pinned ->
    NSData.dataWithBytes(pinned.addressOf(0), size.toULong())
}

fun appFont(name: String, weight: FontWeight): Font =
    androidx.compose.ui.text.platform.Font(
        identity = name,
        data = bundled("Fonts", name, "ttf") ?: ByteArray(0),
        weight = weight,
    )

private val faces = HashMap<String, ImageBitmap?>()

@Composable
fun facePainter(name: String): Painter = remember(name) {
    val picture = faces.getOrPut(name) {
        bundled("Emotes", name, "png")?.let { runCatching { Image.makeFromEncoded(it).toComposeImageBitmap() }.getOrNull() }
    }
    if (picture != null) BitmapPainter(picture) else ColorPainter(androidx.compose.ui.graphics.Color.Transparent)
}

/** Not on the iPhone yet: a report goes without the screen. */
@Composable
fun rememberScreenshot(): Picture? = null

@Composable
fun rememberPicturePicker(onPicked: (Picture) -> Unit): () -> Unit {
    val latest = rememberUpdatedState(onPicked)
    return remember {
        {
            PhotoPicker.pick { bytes ->
                runCatching { Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()?.let { latest.value(it) }
            }
        }
    }
}

/** The view model's footing on an iPhone. */
abstract class PlatformViewModel(app: PlatformApp) {
    /** The home-screen widget's news (item 28): what it knows of the player, changed by [change]. */
    protected fun widgetFeed(change: (com.teera.core.WidgetState) -> com.teera.core.WidgetState) { runCatching { IosWidgets.update(change) } }
    /** How many of the game's widgets are on the home screens (item 28), as WidgetKit last said. */
    protected fun widgetsOnScreen(): Int = IosWidgets.count
    /** The launcher's own «add widget» window, where the phone has one. */
    protected fun askToPinWidget(): Boolean = false
    /** Which phone this is for the widget ("android", "ios"), or null where there are no widgets. */
    protected val widgetPlatform: String? = "ios"

    protected val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    protected val prefs: IosPrefs = app.prefs
    protected val platformApp: PlatformApp = app
    private val dataDir = app.dataDir

    protected fun readData(name: String): ByteArray? {
        val path = "$dataDir/$name"
        if (!NSFileManager.defaultManager.fileExistsAtPath(path)) return null
        return NSData.dataWithContentsOfFile(path)?.toByteArray()
    }

    protected fun writeData(name: String, bytes: ByteArray) {
        bytes.toNSData().writeToFile("$dataDir/$name", atomically = true)
    }

    /** Apple's device token, as the Swift app hands it over (IosPush); asked for once at start. */
    protected fun pushToken(onToken: (String) -> Unit) = IosPush.token(prefs, onToken)

    protected open fun onCleared() = Unit

    /**
     * A shared picture ([png]) through the iPhone's own share sheet, with [caption] as its
     * words. Gives "" once the sheet is up, or null if it could not be (the caller then
     * shares the words alone).
     */
    fun sharePicture(png: ByteArray, caption: String): String? {
        if (png.isEmpty()) return null
        val image = runCatching { UIImage(data = png.toNSData()) }.getOrNull() ?: return null
        val top = topController() ?: return null
        val sheet = UIActivityViewController(activityItems = listOf(image, caption), applicationActivities = null)
        // On an iPad the sheet needs somewhere to point from.
        sheet.popoverPresentationController?.sourceView = top.view
        top.presentViewController(sheet, animated = true, completion = null)
        return ""
    }
}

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
        val left = (full.width - side) / 2f
        val top = (full.height - side) / 2f
        surface.canvas.drawImageRect(
            full,
            Rect.makeXYWH(left, top, side.toFloat(), side.toFloat()),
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

/** The iPhone's game is always the whole screen; no line for it is offered (item 17). */
object FullScreen {
    const val supported = false
    const val note = ""
    val on = false
    fun toggle() = Unit
    fun watchMouse(onMove: (Float) -> Unit): () -> Unit = {}
}

/** The screen stays lit while this is shown (the table): a turn can take a while to come round. */
@Composable
fun KeepScreenOn() {
    androidx.compose.runtime.DisposableEffect(Unit) {
        platform.UIKit.UIApplication.sharedApplication.idleTimerDisabled = true
        onDispose { platform.UIKit.UIApplication.sharedApplication.idleTimerDisabled = false }
    }
}

/** The country the iPhone is set to, two letters, for the developer's coarse numbers; "" if none. */
fun regionCode(): String = runCatching {
    (NSLocale.currentLocale.objectForKey(NSLocaleCountryCode) as? String).orEmpty()
}.getOrDefault("")

/** The iPhone's model and iOS version, for the developer's numbers. */
fun deviceName(): String = runCatching {
    val machine = memScoped {
        val info = alloc<platform.posix.utsname>()
        platform.posix.uname(info.ptr)
        info.machine.toKString()
    }
    "$machine · iOS ${platform.UIKit.UIDevice.currentDevice.systemVersion}"
}.getOrDefault("iPhone")

/** The ad's frames (ui/AdOverlay.kt), read from the app once it is shown; null while loading. */
@Composable
fun rememberAdFrames(): ByteArray? = androidx.compose.runtime.produceState<ByteArray?>(null) {
    value = kotlinx.coroutines.withContext(Dispatchers.IO) { bundled("Ad", "ad_frames", "bin") }
}.value

/** «Reduce Motion» in the iPhone's settings: no falling snow then. */
@Composable
fun reducedMotion(): Boolean = remember { platform.UIKit.UIAccessibilityIsReduceMotionEnabled() }

/**
 * Notifications on the iPhone, straight from Apple (no Firebase): the Swift app asks the
 * player once (Apple's own question), registers with Apple and hands the device token
 * over here; it goes to the server as "apns:" and the token in hex, and the server sends
 * through Apple with Ali's key (ApnsSender).
 */
object IosPush {
    private const val KEY = "pushToken"
    private var starter: PushStarter? = null
    private var waiting: ((String) -> Unit)? = null
    private var prefs: IosPrefs? = null

    fun use(push: PushStarter) {
        starter = push
    }

    fun token(prefs: IosPrefs, onToken: (String) -> Unit) {
        this.prefs = prefs
        waiting = onToken
        prefs.getString(KEY, null)?.let(onToken)
        // Apple's question the first time, then only a fresh token (it can change).
        starter?.register()
    }

    fun arrived(hex: String) {
        if (hex.isBlank()) return
        val token = "apns:" + hex.lowercase()
        prefs?.edit()?.putString(KEY, token)?.apply()
        waiting?.invoke(token)
    }

    /** Item 22: a Live Activity's own push address, for the server; kept only for that match. */
    fun liveArrived(hex: String) {
        if (hex.isBlank()) return
        waiting?.invoke("apnsla:" + hex.lowercase())
    }
}

/** Done by the Swift app (TeeraApp.swift, PushBridge): Apple's question and registration. */
interface PushStarter {
    fun register()
}

/**
 * Item 22: what the profile says about the iPhone's Live Activity (lock screen and Dynamic
 * Island): whether it is on for Teera, and the steps to switch it on.
 */
object LiveCapsule {
    const val supported = true
    const val canOpenSettings = true
    const val canTry = false

    fun status(): String = if (IosLive.bridge?.enabled() == true) "ready" else "live-off"

    fun where(): String = "على شاشة القفل والـ Dynamic Island"

    fun steps(): List<String> = if (status() == "ready") {
        listOf(
            "تطلع لوحدها من تطلع من اللعبة وانت بطاولة",
            "على آيفون بلا Dynamic Island تطلع على شاشة القفل",
        )
    } else {
        listOf("الإعدادات ‹ طيرة ‹ الأنشطة المباشرة، شغّلها")
    }

    fun openSettings() { IosLive.bridge?.openSettings() }

    fun tryIt() = Unit
}
