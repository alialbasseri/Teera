package com.teera.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import com.teera.app.ui.NameDesk
import com.teera.app.ui.theme.TeeraTheme
import com.teera.core.AppConfig
import com.teera.core.NameRules
import com.teera.core.Names
import com.teera.room.AdminSettings
import com.teera.room.AdminState
import com.teera.room.HeldName
import com.teera.room.Records
import com.teera.room.gameServer
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import java.io.File
import javax.swing.SwingUtilities
import kotlin.test.Test
import org.jetbrains.skia.EncodedImageFormat

/**
 * Review item 16, seen: the name boxes against a real server with one name, one player on, on
 * every screen size the review names. Only when asked:
 * gradlew :desktop:test --tests '*NamesRender*' -Pteera.screens=/some/folder [-Pteera.size=realme]
 */
class NamesRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    /** The books' names only, in memory: enough for the server to check them. */
    private class NameBooks : Records {
        private val names = HashMap<String, Triple<String, String, String?>>()
        private val renamed = HashMap<String, Long>()
        override val keepsNames get() = true
        override suspend fun heldName(playerId: String) = synchronized(names) {
            names.values.firstOrNull { it.first == playerId }?.let { HeldName(it.second, it.third, renamed[playerId] ?: 0L) }
        }
        override suspend fun freeNames(keys: List<String>) = synchronized(names) { keys.filter { it !in names }.toSet() }
        override suspend fun holdName(playerId: String, name: String, was: String?, renamedAt: Long?) = synchronized(names) {
            val key = Names.key(name)
            val holder = names[key]
            if (holder != null && holder.first != playerId) return@synchronized false
            if (renamedAt != null) renamed[playerId] = renamedAt
            // Scene 5's player changed their name five days ago.
            if (name.startsWith("حيدر") && playerId !in renamed) renamed[playerId] = System.currentTimeMillis() - 5 * 24L * 60 * 60 * 1000
            names.entries.removeIf { it.value.first == playerId }
            names[key] = Triple(playerId, name, was)
            true
        }
    }

    private fun startServer(books: Records): Pair<io.ktor.server.engine.ApplicationEngine, Int> {
        val port = java.net.ServerSocket(0).use { it.localPort }
        val admin = AdminState().apply { settings = AdminSettings(app = AppConfig(names = NameRules(unique = true))) }
        val engine = embeddedServer(CIO, port = port) { gameServer(records = books, admin = admin) }.start(wait = false)
        return engine to port
    }

    private fun shoot(scene: ImageComposeScene, name: String, millis: Long) {
        val end = System.nanoTime() + millis * 1_000_000L
        while (System.nanoTime() < end) { Thread.sleep(40); onUi { scene.render(System.nanoTime()) } }
        val data = onUi { scene.render(System.nanoTime()).encodeToData(EncodedImageFormat.PNG) } ?: return
        File(out, "$name.png").writeBytes(data.bytes)
        onUi { auditScene(scene, File(out, "$name.png")) }
    }

    private fun model(port: Int, name: String): GameViewModel =
        GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-names").toFile())).also { m ->
            onUi {
                m.setName(name)
                m.setServer("ws://127.0.0.1:$port/ws")
                m.linkAsked()
                m.closeTutorial()
                m.setForeground(true)
            }
        }

    private fun scene(m: GameViewModel, w: Int, h: Int) = onUi {
        ImageComposeScene(w * 2, h * 2, Density(2f)) {
            TeeraTheme(dark = true) { Box(Modifier.fillMaxSize()) { TeeraApp(sound = null, viewModel = m) } }
        }
    }

    @Test
    fun nameBoxesOnEverySize() {
        val out = out ?: return
        // The game's own checks are on: presence, the sign-in page skipped by the test itself.
        System.setProperty("teera.noPresence", "false")
        val sizes = listOf(
            "realme-1080x2400" to (360 to 800), "samsung-s24" to (360 to 780), "xiaomi-redmi" to (393 to 873),
            "fold-folded" to (373 to 840), "fold-unfolded" to (841 to 720), "iphone-se" to (375 to 667),
            "iphone-15" to (393 to 852), "iphone-pro-max" to (430 to 932), "ipad" to (820 to 1180),
            "windows-1366x768" to (1366 to 768), "small-320x568" to (320 to 568),
        )
        val picked = System.getProperty("teera.size").orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val books = NameBooks()
        kotlinx.coroutines.runBlocking {
            books.holdName("first-ali", "علي")
            books.holdName("first-omar", "عمر")
        }
        val (server, port) = startServer(books)
        try {
            for ((label, size) in sizes.filter { (l, _) -> picked.isEmpty() || picked.any { l.startsWith(it) } }) {
                val (w, h) = size
                // 1, 2: somebody new types a name another player has, then a free one.
                run {
                    NameDesk.draft = "علي"
                    val m = model(port, "Player")
                    val s = scene(m, w, h)
                    shoot(s, "$label-1-new-name-taken", 2_500)
                    onUi { s.close() }
                    NameDesk.draft = "علي البصري"
                    val s2 = scene(m, w, h)
                    shoot(s2, "$label-2-new-name-free", 2_500)
                    onUi { s2.close(); m.close() }
                    NameDesk.check = null
                }
                // 3: a player whose name another held first, on opening the game.
                run {
                    val m = model(port, "عمر")
                    val s = scene(m, w, h)
                    shoot(s, "$label-3-name-was-taken", 3_000)
                    onUi { s.close(); m.close() }
                    NameDesk.taken = null
                    NameDesk.check = null
                }
                // 4: changing the name on the profile to one that is taken.
                run {
                    val m = model(port, "سجاد $label".take(16))
                    NameDesk.draft = "عَلي"
                    onUi { m.showProfile() }
                    val s = scene(m, w, h)
                    shoot(s, "$label-4-profile-name-taken", 2_500)
                    onUi { s.close(); m.close() }
                    NameDesk.check = null
                }
                // 5: changing the name again before two weeks have passed.
                run {
                    val m = model(port, "حيدر $label".take(16))
                    NameDesk.draft = "حيدر البغدادي"
                    onUi { m.showProfile() }
                    val s = scene(m, w, h)
                    shoot(s, "$label-5-rename-too-soon", 2_500)
                    onUi { s.close(); m.close() }
                    NameDesk.check = null
                }
            }
        } finally {
            server.stop(100, 500)
            System.setProperty("teera.noPresence", "true")
        }
        for (scene in 1..5) sheet(out, scene)
    }

    /** All sizes of one picture side by side, small, in one JPEG to look at quickly. */
    private fun sheet(out: File, scene: Int) {
        val shots = out.listFiles { f -> f.name.matches(Regex(".*-$scene-.*\\.png")) }.orEmpty().sortedBy { it.name }
        if (shots.isEmpty()) return
        val tall = 640
        val images = shots.map { f ->
            val img = javax.imageio.ImageIO.read(f)
            val w = img.width * tall / img.height
            val small = java.awt.image.BufferedImage(w, tall, java.awt.image.BufferedImage.TYPE_INT_RGB)
            small.createGraphics().apply {
                setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC)
                drawImage(img, 0, 0, w, tall, null); dispose()
            }
            f.name.substringBefore("-$scene-") to small
        }
        val perRow = 6
        val rows = images.chunked(perRow)
        val width = rows.maxOf { r -> r.sumOf { it.second.width + 12 } } + 12
        val height = rows.size * (tall + 40) + 12
        val sheet = java.awt.image.BufferedImage(width, height, java.awt.image.BufferedImage.TYPE_INT_RGB)
        val g = sheet.createGraphics()
        g.color = java.awt.Color(20, 17, 12); g.fillRect(0, 0, width, height)
        g.color = java.awt.Color.WHITE; g.font = java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 18)
        rows.forEachIndexed { r, row ->
            var x = 12
            row.forEach { (label, img) ->
                g.drawImage(img, x, 12 + r * (tall + 40) + 28, null)
                g.drawString(label, x, 12 + r * (tall + 40) + 20)
                x += img.width + 12
            }
        }
        g.dispose()
        javax.imageio.ImageIO.write(sheet, "jpg", File(out, "sheet-$scene.jpg"))
    }
}

/** Runs [block] on the window thread, where the app's view model and Compose expect to be. */
private fun <T> onUi(block: () -> T): T {
    if (SwingUtilities.isEventDispatchThread()) return block()
    var result: Result<T>? = null
    SwingUtilities.invokeAndWait { result = runCatching(block) }
    return result!!.getOrThrow()
}
