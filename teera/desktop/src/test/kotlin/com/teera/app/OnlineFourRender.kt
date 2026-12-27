package com.teera.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.teera.app.ui.theme.TeeraTheme
import com.teera.core.AppConfig
import com.teera.core.Emote
import com.teera.core.Phase
import com.teera.room.AdminSettings
import com.teera.room.AdminState
import com.teera.room.gameServer
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import java.io.File
import javax.swing.SwingUtilities
import kotlin.test.Test
import org.jetbrains.skia.EncodedImageFormat

/**
 * Review item 15, seen rather than asserted: four players on one server through «العب ويا ناس»,
 * side by side, one phone-sized screen each, plus the case with nobody else looking, and the
 * new table line on every screen size. Only when asked:
 * gradlew :desktop:test --tests '*OnlineFourRender*' -Pteera.screens=/some/folder
 * Writes named pictures and numbered frames (frames-four/, frames-alone/) for a video. Drawn
 * straight from a scene at real time, so the waiting spinner and the animations keep moving.
 */
class OnlineFourRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    /** One picture of the app's own screens, drawn at 2x like a phone. */
    private class Film(w: Int, h: Int, private val dir: File?, private val out: File, content: @Composable () -> Unit) {
        private var frame = 0
        private val times = mutableListOf<Pair<String, Long>>()
        private val scene: ImageComposeScene = onUi { ImageComposeScene(w * 2, h * 2, Density(2f), content = content) }
        private fun image() = onUi { scene.render(System.nanoTime()) }

        fun frame() {
            // Drawn every time, kept or not: the scene only moves on when it is drawn, so a
            // screen that is not being filmed still deals its hand and lands its bones.
            val dir = dir ?: run { image(); return }
            val at = System.nanoTime()
            val data = image().encodeToData(EncodedImageFormat.JPEG, 85) ?: return
            val name = "%05d.jpg".format(frame++)
            File(dir, name).writeBytes(data.bytes)
            times += name to at
        }

        /** The frames at the moments they were drawn, for ffmpeg's concat: the video runs at real speed. */
        private fun writeTimes() {
            val dir = dir ?: return
            if (times.isEmpty()) return
            val lines = StringBuilder()
            times.forEachIndexed { i, (name, at) ->
                val next = times.getOrNull(i + 1)?.second ?: (at + 1_000_000_000L)
                lines.append("file '").append(name).append("'\n")
                lines.append("duration ").append("%.3f".format(java.util.Locale.ROOT, (next - at) / 1e9)).append('\n')
            }
            lines.append("file '").append(times.last().first).append("'\n")
            File(dir, "frames.txt").writeText(lines.toString())
        }

        /**
         * Lets [millis] pass with the scene drawn all along, as a screen would, so the
         * animations run to their end; a scene drawn once after a wait starts them there.
         */
        fun settle(millis: Long) {
            val end = System.nanoTime() + millis * 1_000_000L
            while (System.nanoTime() < end) { Thread.sleep(40); image() }
        }

        fun shot(name: String) {
            val data = image().encodeToData(EncodedImageFormat.PNG) ?: return
            File(out, "$name.png").writeBytes(data.bytes)
            onUi { auditScene(scene, File(out, "$name.png")) }
            frame()
        }

        fun close() {
            writeTimes()
            onUi { scene.close() }
        }
    }

    /**
     * [millis] of real time (or until [until]), drawing frames as fast as they come and letting
     * the people play their turns. Real time, so the server's waits are the ones a player sees.
     */
    private fun Film.run(models: List<GameViewModel>, millis: Long, autoplay: Boolean = true, until: () -> Boolean = { false }) {
        val end = System.nanoTime() + millis * 1_000_000L
        while (System.nanoTime() < end && !until()) {
            // Room between frames for the app itself: its messages are handled on the same
            // window thread the pictures are drawn on.
            Thread.sleep(350)
            if (autoplay) models.forEach { m ->
                val view = m.state.value.view ?: return@forEach
                if (view.phase != Phase.GAME_OVER && view.phase != Phase.MATCH_OVER && view.actingSeat == view.yourSeat &&
                    view.legalMoves.isNotEmpty() && Math.random() < 0.35
                ) onUi { m.play(view.legalMoves.random()) }
                if (view.phase == Phase.GAME_OVER && Math.random() < 0.2) onUi { m.nextGame() }
            }
            frame()
        }
    }

    private fun startServer(): Pair<io.ktor.server.engine.ApplicationEngine, Int> {
        val port = java.net.ServerSocket(0).use { it.localPort }
        val admin = AdminState().apply { settings = AdminSettings(app = AppConfig(matchWaitSeconds = 8)) }
        val engine = embeddedServer(CIO, port = port) { gameServer(admin = admin) }.start(wait = false)
        return engine to port
    }

    private fun players(names: List<String>, port: Int): List<GameViewModel> = names.map { name ->
        GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-four").toFile())).also { m ->
            onUi { m.setName(name); m.setServer("ws://127.0.0.1:$port/ws") }
        }
    }

    @Composable
    private fun Phones(models: List<GameViewModel>, w: Int, h: Int) = TeeraTheme(dark = true) {
        Row(Modifier.fillMaxSize().background(Color.Black)) {
            models.forEachIndexed { i, m ->
                if (i > 0) Spacer(Modifier.width(6.dp))
                Box(Modifier.size(w.dp, h.dp)) { TeeraApp(sound = null, viewModel = m) }
            }
        }
    }

    @Test
    fun fourPlayers() {
        val out = out ?: return
        val (server, port) = startServer()
        val models = players(listOf("علي", "سارة", "عمر", "نور"), port)
        val (w, h) = 390 to 852
        val film = Film(models.size * (w + 6) - 6, h, File(out, "frames-four").apply { mkdirs() }, out) { Phones(models, w, h) }
        film.run(models, 1500, autoplay = false); film.shot("01-home")
        fun people(m: GameViewModel) = m.state.value.room?.seats?.count { it.playerId.isNotEmpty() && !it.isBot } ?: 0
        // The first asks: waiting, alone at a table the server opened for them.
        onUi { models[0].playPeople() }
        film.run(models, 6000, autoplay = false) { people(models[0]) >= 1 }
        film.run(models, 600, autoplay = false); film.shot("02-waiting-one")
        // A second comes: two waiting.
        onUi { models[1].playPeople() }
        film.run(models, 4000, autoplay = false) { people(models[0]) >= 2 }
        film.run(models, 400, autoplay = false); film.shot("03-waiting-two")
        // The third and fourth: four people, the deal starts at once, no bots.
        onUi { models[2].playPeople(); models[3].playPeople() }
        film.run(models, 6000, autoplay = false) { models.all { it.state.value.view != null } }
        film.run(models, 1500, autoplay = false); film.shot("04-match-found-started")
        println("START: ${models[0].state.value.view?.seats?.map { Triple(it.name, it.isBot, it.standIn) }}")
        film.run(models, 14_000); film.shot("05-playing")
        onUi { models[1].sendEmote(Emote.FEEMA_BAAD) }
        film.run(models, 1200); film.shot("06-feema-baad")
        // نور walks away: a bot keeps the chair and the other three are told.
        println("SEATS before leave: ${models[0].state.value.view?.seats?.map { Triple(it.name, it.isBot, it.standIn) }}")
        onUi { models[3].leave() }
        val heard = HashSet<String>()
        film.run(models, 5000) { models.take(3).forEach { m -> m.state.value.notice?.let(heard::add) }; heard.isNotEmpty() }
        film.run(models, 900)
        println("HEARD after leave: $heard")
        film.shot("07-bot-took-over")
        film.run(models, 8_000); film.shot("08-bot-playing")
        // نور comes back to the same table: the others hear it, and the chair is theirs again.
        val code = models[0].state.value.room?.code ?: models[0].state.value.view?.roomCode
        onUi { code?.let { models[3].rejoin(it) } }
        val back = HashSet<String>()
        film.run(models, 6000) { models.take(3).forEach { m -> m.state.value.notice?.let(back::add) }; back.any { "رجع" in it } }
        film.run(models, 900); film.shot("09-back")
        println("HEARD after back: $back")
        println("FOUR: ${models.map { it.state.value.screen to it.state.value.notice }}")
        film.close()
        onUi { models.forEach { it.leave(); it.close() } }
        server.stop(100, 500)
    }

    @Test
    fun alone() {
        val out = out ?: return
        val (server, port) = startServer()
        val models = players(listOf("علي"), port)
        val film = Film(390, 852, File(out, "frames-alone").apply { mkdirs() }, out) { Phones(models, 390, 852) }
        film.run(models, 1000, autoplay = false); film.shot("11-alone-home")
        onUi { models[0].playPeople() }
        film.run(models, 4000, autoplay = false); film.shot("12-alone-waiting")
        // Alone, the table waits twice the developer's wait (8 s here), then bots sit down.
        film.run(models, 30_000, autoplay = false) { models[0].state.value.view != null }
        film.run(models, 1500, autoplay = false); film.shot("13-alone-bots-filled")
        film.run(models, 8000); film.shot("14-alone-playing")
        println("ALONE: ${models[0].state.value.view?.seats?.map { it.name to it.isBot }}")
        film.close()
        onUi { models.forEach { it.leave(); it.close() } }
        server.stop(100, 500)
    }

    /**
     * The new table line on every screen size the review names: the table as the first
     * player sees it the moment a bot takes the fourth player's chair.
     */
    @Test
    fun botLineOnEverySize() {
        val out = out ?: return
        val sizes = listOf(
            "realme-1080x2400" to (360 to 800), "samsung-s24" to (360 to 780), "xiaomi-redmi" to (393 to 873),
            "fold-folded" to (373 to 840), "fold-unfolded" to (841 to 720), "iphone-se" to (375 to 667),
            "iphone-15" to (393 to 852), "iphone-pro-max" to (430 to 932), "ipad" to (820 to 1180),
            "windows-1366x768" to (1366 to 768), "small-320x568" to (320 to 568),
        )
        // -Pteera.size=ipad,small draws only those sizes, for a quick look.
        val only = System.getProperty("teera.size").orEmpty()
        val picked = only.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        for ((label, size) in sizes.filter { (l, _) -> picked.isEmpty() || picked.any { l.startsWith(it) } }) {
            val (w, h) = size
            val (server, port) = startServer()
            val models = players(listOf("علي", "سارة", "عمر", "نور"), port)
            val frames = if (label.startsWith("realme")) File(out, "frames-realme").apply { mkdirs() } else null
            val film = Film(w, h, frames, out) { Phones(listOf(models[0]), w, h) }
            onUi { models.forEach { it.playPeople() } }
            var waited = 0
            film.frame()
            // Not drawn while the four find each other: drawing holds up the window thread the
            // app hears the server on, and a slow phone is left at a table of bots.
            while (waited < 15_000 && models.any { it.state.value.view == null }) { Thread.sleep(250); waited += 250 }
            repeat(6) { Thread.sleep(250); film.frame() }
            onUi { models[3].leave() }
            waited = 0
            while (waited < 8_000 && models[0].state.value.notice == null) { Thread.sleep(300); waited += 300; film.frame() }
            // The line slides in at the top for a few seconds: draw it settled, at real speed.
            val shown = System.nanoTime() + 1_500_000_000L
            while (System.nanoTime() < shown) { Thread.sleep(300); film.frame() }
            film.settle(1_500)
            film.shot("size-$label")
            println("SIZE $label notice=${models[0].state.value.notice}")
            // A few turns played, then still: every bone where it landed, at this size. Taken
            // on this player's own turn, so nothing is in the air and the table has settled.
            // Long enough for the bot to take the empty chair (the table waits for the one who
            // left before it does), so the game goes on.
            film.run(models.take(3), 32_000)
            fun mine() = models[0].state.value.view?.let { it.actingSeat == it.yourSeat && it.legalMoves.isNotEmpty() } == true
            film.run(models.subList(1, 3), 15_000) { mine() }
            film.settle(2_000)
            film.shot("play-$label")
            if (only.isNotBlank()) {
                val v = models[0].state.value.view
                println("PLAY $label board=${v?.board?.size} hand=${v?.hand?.size} events=${v?.events}")
                film.settle(3_000)
                film.shot("play-$label-later")
            }
            film.close()
            onUi { models.forEach { it.leave(); it.close() } }
            server.stop(100, 500)
        }
    }
}

/** Runs [block] on the window thread, where the app's view model and Compose expect to be. */
private fun <T> onUi(block: () -> T): T {
    if (SwingUtilities.isEventDispatchThread()) return block()
    var result: Result<T>? = null
    SwingUtilities.invokeAndWait { result = runCatching(block) }
    return result!!.getOrThrow()
}
