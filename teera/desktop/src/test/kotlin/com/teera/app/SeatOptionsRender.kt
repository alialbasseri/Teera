package com.teera.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.teera.app.ui.theme.TeeraTheme
import com.teera.core.Difficulty
import com.teera.core.Phase
import com.teera.core.PlayerView
import com.teera.core.Room
import com.teera.core.Rules
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * The seats (a card with the picture set in its top edge), «خاوة» and the notice, in each of the
 * table's views and on a phone, a small phone and a computer, only when asked:
 * gradlew :desktop:test --tests '*SeatOptionsRender*' -Pteera.options=D:/Teera-build/i15-options
 */
@OptIn(ExperimentalTestApi::class)
class SeatOptionsRender {
    private val out = System.getProperty("teera.options")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    /** A table [minBoard] bones in, seen from seat 0, with people round it. */
    /** A table of the three bots as the game seats them, with no names put in. */
    private fun botsTable(minBoard: Int = 5): PlayerView {
        val room = Room("BOTS", "me", Rules.DEFAULT, clock = { 0L })
        room.join("me", "علي")
        (1..3).forEach { room.setBot("me", it, true, Difficulty.NORMAL) }
        room.start("me", seed = 11)
        for (step in 0 until 400) {
            val v = room.viewFor("me")!!
            if (v.board.size >= minBoard && v.actingSeat == 0) break
            val game = room.game ?: break
            if (game.phase != Phase.IN_PLAY) break
            if (room.awaitingBot()) room.stepBot() else v.legalMoves.firstOrNull()?.let { room.move("me", it) }
        }
        return room.viewFor("me")!!
    }

    private fun table(minBoard: Int = 5): PlayerView {
        val room = Room("LOOK", "me", Rules.DEFAULT, clock = { 0L })
        room.join("me", "علي")
        (1..3).forEach { room.setBot("me", it, true, Difficulty.NORMAL) }
        room.start("me", seed = 11)
        // Played on until this player's turn with [minBoard] bones down; failing that, the
        // longest table seen on this player's own turn.
        var best: PlayerView? = null
        for (step in 0 until 400) {
            val v = room.viewFor("me")!!
            if (v.actingSeat == 0 && v.phase == Phase.IN_PLAY && v.board.size >= (best?.board?.size ?: 0)) best = v
            if (v.board.size >= minBoard && v.actingSeat == 0) break
            val game = room.game ?: break
            if (game.phase != Phase.IN_PLAY) break
            if (room.awaitingBot()) room.stepBot() else v.legalMoves.firstOrNull()?.let { room.move("me", it) }
        }
        val now = room.viewFor("me")!!
        val v = if (now.actingSeat == 0 && now.phase == Phase.IN_PLAY) now else best ?: now
        val people = listOf(
            com.teera.core.Seat(0, "me", "علي", avatar = "p:1", micOn = true),
            com.teera.core.Seat(1, "s", "سارة", avatar = "p:4"),
            com.teera.core.Seat(2, "o", "عمر", avatar = "p:6", micOn = true),
            com.teera.core.Seat(3, "n", "عبدالرحمن البغدادي", avatar = "p:2", connected = false),
        )
        return v.copy(seats = people)
    }

    private fun <T> onUi(block: () -> T): T {
        var result: Result<T>? = null
        javax.swing.SwingUtilities.invokeAndWait { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    private fun shot(view: PlayerView, w: Int, h: Int, file: File, scale: Float = 2f, notice: Boolean = true, settleSeconds: Long? = null) {
        // The word that comes when a player leaves, as the app shows it while the table is up.
        com.teera.app.ui.NoticeSpot.message = if (notice) "عبدالرحمن طلع من الطاولة، يلعب بوت بكرسيه لحد ما يرجع" else null
        println("SHOT start ${file.name} ${System.currentTimeMillis()}")
        val watch = Thread {
            try {
                Thread.sleep(45_000)
                println("SHOT STUCK ${file.name}")
                Thread.getAllStackTraces().forEach { (t, st) ->
                    if (t.name.contains("AWT") || t.name.contains("Test worker") || t.name.contains("main")) {
                        println("THREAD ${t.name} ${t.state}")
                        st.take(60).forEach { println("    at $it") }
                    }
                }
                System.out.flush()
                Runtime.getRuntime().halt(3)
            } catch (_: InterruptedException) {}
        }.apply { isDaemon = true; start() }
        val scene = onUi {
            androidx.compose.ui.ImageComposeScene((w * scale).toInt(), (h * scale).toInt(), Density(scale)) {
                TeeraTheme(dark = true) {
                    Box(Modifier.fillMaxSize()) {
                        com.teera.app.ui.TableScreen(
                            view = view, onMove = {}, onNextGame = {}, onLeave = {},
                            talk = com.teera.app.ui.Talk(micOn = true, talking = false, hearing = true),
                            chat = emptyList(), onChat = {}, myId = "me",
                            onReport = { _, _, _, _, _ -> },
                            onRaiseAlert = {},
                            avatarFor = { seat, size -> com.teera.app.ui.Avatar(view.seatInfo(seat)?.avatar.orEmpty(), view.seatInfo(seat)?.name.orEmpty(), size) },
                        )
                    }
                }
            }
        }
        // The scene only moves on when drawn: draw it for six seconds (the deal and the last bone landing), then keep the last.
        val end = System.nanoTime() + (settleSeconds?.let { it * 1_000_000_000L } ?: if (w >= 800) 10_000_000_000L else 6_000_000_000L)
        while (System.nanoTime() < end) { Thread.sleep(40); onUi { scene.render(System.nanoTime()) } }
        val image = onUi { scene.render(System.nanoTime()) }
        file.writeBytes(image.encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes)
        onUi { scene.close() }
        watch.interrupt()
        println("SHOT done ${file.name} ${System.currentTimeMillis()}")
    }

    @Test
    fun options() {
        val dir = out ?: return
        val view = table()
        val sizes = listOf("phone-390x844" to (390 to 844), "realme-360x800" to (360 to 800), "small-320x568" to (320 to 568), "windows-1366x768" to (1366 to 768))
        for ((tag, look) in listOf("1-row" to com.teera.core.TableViews.ROW, "2-edges" to com.teera.core.TableViews.EDGES, "3-camera" to com.teera.core.TableViews.CAMERA, "4-old" to com.teera.core.TableViews.OLD)) {
            com.teera.app.ui.TableViewNow.chosen = look
            for ((name, size) in sizes) shot(view, size.first, size.second, File(dir, "view$tag-$name.png"), if (size.first > 1000) 1f else 2f)
        }
        com.teera.app.ui.TableViewNow.chosen = null
    }

    /**
     * Every view on the eleven sizes of the review, early in a game and late in one (where the
     * rows run to the felt's edge and turn), only when asked:
     * gradlew :desktop:test --tests '*SeatOptionsRender.everyView*' -Pteera.options=<dir>
     */
    @Test
    fun everyView() {
        val dir = out ?: return
        val sizes = listOf(
            "realme-1080x2400" to (360 to 800), "samsung-s24" to (360 to 780), "xiaomi-redmi" to (393 to 873),
            "fold-folded" to (373 to 840), "fold-unfolded" to (841 to 720), "iphone-se" to (375 to 667),
            "iphone-15" to (393 to 852), "iphone-pro-max" to (430 to 932), "ipad" to (820 to 1180),
            "windows-1366x768" to (1366 to 768), "small-320x568" to (320 to 568),
        )
        val games = listOf("early" to table(5), "late" to table(16))
        for ((tag, look) in listOf("row" to com.teera.core.TableViews.ROW, "edges" to com.teera.core.TableViews.EDGES, "camera" to com.teera.core.TableViews.CAMERA, "old" to com.teera.core.TableViews.OLD)) {
            com.teera.app.ui.TableViewNow.chosen = look
            for ((when_, view) in games) for ((name, size) in sizes) {
                // Early in the game the table is quiet (tea and coffee in the corners); late, a
                // player has left and the word about it shows. One folder, named for the sheets.
                shot(view, size.first, size.second, File(dir, "$tag-$when_-$name.png"), if (size.first > 1000) 1f else 2f, notice = when_ == "late")
            }
        }
        com.teera.app.ui.TableViewNow.chosen = null
    }

    /**
     * Ali's Realme as he has it: 360x800 less the phone's bars, the maroon felt; the bots' table in
     * each view and the late table with the notice. -Pteera.options=<dir>
     */
    @Test
    fun asAli() {
        val dir = out ?: return
        val felt = com.teera.app.ui.theme.Looks.felt
        com.teera.app.ui.theme.Looks.felt = com.teera.app.ui.theme.FeltStyle.RED
        val bots = botsTable(5)
        val late = table(16)
        for ((tag, look) in listOf("row" to com.teera.core.TableViews.ROW, "edges" to com.teera.core.TableViews.EDGES, "camera" to com.teera.core.TableViews.CAMERA, "old" to com.teera.core.TableViews.OLD)) {
            com.teera.app.ui.TableViewNow.chosen = look
            shot(bots, 356, 690, File(dir, "ali-$tag-bots.png"), 2f, notice = false)
            shot(late, 356, 690, File(dir, "ali-$tag-late.png"), 2f, notice = true)
        }
        com.teera.app.ui.TableViewNow.chosen = null
        com.teera.app.ui.theme.Looks.felt = felt
    }

    /**
     * A game against the bots, as Ali plays it, in every view on every size: each bot its own
     * name and picture. gradlew :desktop:test --tests '*SeatOptionsRender.botsView*' -Pteera.options=<dir>
     */
    @Test
    fun botsView() {
        val dir = out ?: return
        val sizes = listOf(
            "realme-1080x2400" to (360 to 800), "samsung-s24" to (360 to 780), "xiaomi-redmi" to (393 to 873),
            "fold-folded" to (373 to 840), "fold-unfolded" to (841 to 720), "iphone-se" to (375 to 667),
            "iphone-15" to (393 to 852), "iphone-pro-max" to (430 to 932), "ipad" to (820 to 1180),
            "windows-1366x768" to (1366 to 768), "small-320x568" to (320 to 568),
        )
        val bots = botsTable(5)
        for ((tag, look) in listOf("row" to com.teera.core.TableViews.ROW, "edges" to com.teera.core.TableViews.EDGES, "camera" to com.teera.core.TableViews.CAMERA, "old" to com.teera.core.TableViews.OLD)) {
            com.teera.app.ui.TableViewNow.chosen = look
            for ((name, size) in sizes) {
                val folder = File(dir, "$tag-bots").apply { mkdirs() }
                shot(bots, size.first, size.second, File(folder, "$name.png"), if (size.first > 1000) 1f else 2f, notice = false)
            }
        }
        com.teera.app.ui.TableViewNow.chosen = null
    }

    /**
     * The same long game as a watcher sees it, in every view on every size:
     * gradlew :desktop:test --tests '*SeatOptionsRender.watcherView*' -Pteera.options=<dir>
     */
    @Test
    fun watcherView() {
        val dir = out ?: return
        val sizes = listOf(
            "realme-1080x2400" to (360 to 800), "samsung-s24" to (360 to 780), "xiaomi-redmi" to (393 to 873),
            "fold-folded" to (373 to 840), "fold-unfolded" to (841 to 720), "iphone-se" to (375 to 667),
            "iphone-15" to (393 to 852), "iphone-pro-max" to (430 to 932), "ipad" to (820 to 1180),
            "windows-1366x768" to (1366 to 768), "small-320x568" to (320 to 568),
        )
        val played = table(16)
        val watching = played.copy(
            spectating = true, hand = emptyList(), legalMoves = emptyList(),
            spectators = listOf(com.teera.core.Seat(4, "w1", "حسن", avatar = "p:7")),
        )
        for ((tag, look) in listOf("row" to com.teera.core.TableViews.ROW, "edges" to com.teera.core.TableViews.EDGES, "camera" to com.teera.core.TableViews.CAMERA, "old" to com.teera.core.TableViews.OLD)) {
            com.teera.app.ui.TableViewNow.chosen = look
            for ((name, size) in sizes) {
                val folder = File(dir, "$tag-watch").apply { mkdirs() }
                shot(watching, size.first, size.second, File(folder, "$name.png"), if (size.first > 1000) 1f else 2f)
            }
        }
        com.teera.app.ui.TableViewNow.chosen = null
    }

    /**
     * Games laid out to test where the bones land (item 23): the longest table a game makes, the
     * one with the most doubles, doubles at the ends being played on, and a double just landed
     * at the felt's edge where a row turns; in all four views on the eleven sizes:
     * gradlew :desktop:test --tests '*SeatOptionsRender.doublesView*' -Pteera.options=<dir>
     */
    @Test
    fun doublesView() {
        val dir = out ?: return
        val sizes = listOf(
            "realme-1080x2400" to (360 to 800), "samsung-s24" to (360 to 780), "xiaomi-redmi" to (393 to 873),
            "fold-folded" to (373 to 840), "fold-unfolded" to (841 to 720), "iphone-se" to (375 to 667),
            "iphone-15" to (393 to 852), "iphone-pro-max" to (430 to 932), "ipad" to (820 to 1180),
            "windows-1366x768" to (1366 to 768), "small-320x568" to (320 to 568),
        )
        val base = table(5)
        val looks = listOf("row" to com.teera.core.TableViews.ROW, "edges" to com.teera.core.TableViews.EDGES, "camera" to com.teera.core.TableViews.CAMERA, "old" to com.teera.core.TableViews.OLD)
        // TEERA_GAMES and TEERA_VIEWS (comma lists) split the pictures over several runs.
        val onlyGames = System.getenv("TEERA_GAMES")?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        val onlyViews = System.getenv("TEERA_VIEWS")?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        for ((game, laid) in testBoards()) {
            if (onlyGames.isNotEmpty() && game !in onlyGames) continue
            val (board, last) = laid
            // The last bone just laid, by the player across, so it is seen arriving and lit.
            val view = base.copy(board = board, events = listOf(com.teera.core.GameEvent.Played(2, last.first, last.second)), legalMoves = emptyList())
            for ((tag, look) in looks) {
                if (onlyViews.isNotEmpty() && tag !in onlyViews) continue
                com.teera.app.ui.TableViewNow.chosen = look
                for ((name, size) in sizes) {
                    // Three seconds: the last bone has flown in, knocked and the table glided to fit.
                    shot(view, size.first, size.second, File(dir, "$tag-$game-$name.png"), if (size.first > 1000) 1f else 2f, notice = false, settleSeconds = 3)
                }
            }
        }
        com.teera.app.ui.TableViewNow.chosen = null
    }

    /**
     * The ⋮ menu's choice of views, each drawn small (item 23), on the eleven sizes; and the view a
     * tablet or a computer starts with when the admin page gives them their own (D here) while a
     * phone keeps B: gradlew :desktop:test --tests '*SeatOptionsRender.pickerView*' -Pteera.options=<dir>
     */
    @Test
    fun pickerView() {
        val dir = out ?: return
        val sizes = listOf(
            "realme-1080x2400" to (360 to 800), "samsung-s24" to (360 to 780), "xiaomi-redmi" to (393 to 873),
            "fold-folded" to (373 to 840), "fold-unfolded" to (841 to 720), "iphone-se" to (375 to 667),
            "iphone-15" to (393 to 852), "iphone-pro-max" to (430 to 932), "ipad" to (820 to 1180),
            "windows-1366x768" to (1366 to 768), "small-320x568" to (320 to 568),
        )
        for ((name, size) in sizes) {
            val (w, h) = size
            val scale = if (w > 1000) 1f else 2f
            val scene = onUi {
                androidx.compose.ui.ImageComposeScene((w * scale).toInt(), (h * scale).toInt(), Density(scale)) {
                    TeeraTheme(dark = true) {
                        // The dialog as the app shows it: the table dimmed behind, the plaque in the middle.
                        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF0E0906)), contentAlignment = Alignment.Center) {
                            Box(Modifier.padding(24.dp)) { com.teera.app.ui.TableViewPicker(current = com.teera.core.TableViews.ROW, onPick = {}) }
                        }
                    }
                }
            }
            val end = System.nanoTime() + 2_000_000_000L
            while (System.nanoTime() < end) { Thread.sleep(40); onUi { scene.render(System.nanoTime()) } }
            val image = onUi { scene.render(System.nanoTime()) }
            File(dir, "picker-$name.png").writeBytes(image.encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes)
            onUi { scene.close() }
        }
        // Each screen with no pick of its own: the admin page's B for phones, D for tablets and computers.
        val view = table(16)
        com.teera.app.ui.TableViewNow.chosen = null
        com.teera.app.ui.TableViewNow.adminDefault = com.teera.core.TableViews.ROW
        com.teera.app.ui.TableViewNow.adminDefaultBig = com.teera.core.TableViews.OLD
        for ((name, size) in sizes) shot(view, size.first, size.second, File(dir, "startview-$name.png"), if (size.first > 1000) 1f else 2f, notice = false, settleSeconds = 3)
        com.teera.app.ui.TableViewNow.adminDefaultBig = ""
    }

    /**
     * The old table (D) in long games, where it now bends once its bones would get too small
     * (AppConfig.oldBendUnits), on the eleven sizes:
     * gradlew :desktop:test --tests '*SeatOptionsRender.oldBendView*' -Pteera.options=<dir>
     */
    @Test
    fun oldBendView() {
        val dir = out ?: return
        val sizes = listOf(
            "realme-1080x2400" to (360 to 800), "samsung-s24" to (360 to 780), "xiaomi-redmi" to (393 to 873),
            "fold-folded" to (373 to 840), "fold-unfolded" to (841 to 720), "iphone-se" to (375 to 667),
            "iphone-15" to (393 to 852), "iphone-pro-max" to (430 to 932), "ipad" to (820 to 1180),
            "windows-1366x768" to (1366 to 768), "small-320x568" to (320 to 568),
        )
        val base = table(5)
        println("SHOT boards ${System.currentTimeMillis()}")
        val games = testBoards().filter { it.first in setOf("longest", "doubles", "turn-double") }
        // One table drawn first and thrown away, as the other renders start with B.
        com.teera.app.ui.TableViewNow.chosen = com.teera.core.TableViews.ROW
        shot(base, 360, 800, File(dir, "warmup.png"), 2f, notice = false, settleSeconds = 2)
        File(dir, "warmup.png").delete()
        com.teera.app.ui.TableViewNow.chosen = com.teera.core.TableViews.OLD
        for ((game, laid) in games) {
            val (board, last) = laid
            val view = base.copy(board = board, events = listOf(com.teera.core.GameEvent.Played(2, last.first, last.second)), legalMoves = emptyList())
            for ((name, size) in sizes) shot(view, size.first, size.second, File(dir, "oldbend-$game-$name.png"), if (size.first > 1000) 1f else 2f, notice = false, settleSeconds = 3)
        }
        com.teera.app.ui.TableViewNow.chosen = null
    }

    /** Whole games laid at random, every bone of each in turn, and the tables picked from them. */
    private fun testBoards(): List<Pair<String, Pair<com.teera.core.Board, Pair<com.teera.core.Domino, com.teera.core.Arm>>>> {
        data class Laid(val board: com.teera.core.Board, val last: com.teera.core.Domino, val arm: com.teera.core.Arm, val seed: Int)
        val all = mutableListOf<Laid>()
        for (seed in 0 until 400) {
            val random = kotlin.random.Random(seed)
            val pool = (0..6).flatMap { a -> (a..6).map { b -> com.teera.core.Domino.of(a, b) } }.toMutableList()
            pool.remove(com.teera.core.Domino.of(6, 6))
            var board = com.teera.core.Board().open(com.teera.core.Domino.of(6, 6))
            repeat(200) {
                val arm = com.teera.core.Arm.ALL[random.nextInt(4)]
                val fits = pool.filter { board.accepts(it, arm) }
                if (fits.isNotEmpty()) {
                    val pick = fits[random.nextInt(fits.size)]
                    board = board.place(pick, arm)
                    pool.remove(pick)
                    all += Laid(board, pick, arm, seed)
                }
            }
        }
        fun doubles(b: com.teera.core.Board) = com.teera.core.Arm.ALL.sumOf { a -> b.tilesOn(a).count { it.isDouble } }
        fun endDoubles(b: com.teera.core.Board) = com.teera.core.Arm.ALL.count { a -> b.tilesOn(a).lastOrNull()?.isDouble == true }
        val longest = all.maxBy { it.board.size * 10 + doubles(it.board) }
        val mostDoubles = all.filter { it.board.size >= 18 }.maxBy { doubles(it.board) * 100 + it.board.size }
        val endsDoubles = all.filter { it.last.isDouble }.maxBy { endDoubles(it.board) * 100 + it.board.size }
        // A double just laid on the longest arm, far enough out for that row to have turned.
        val turnDouble = all.filter { it.last.isDouble && it.board.tilesOn(it.arm).size >= 7 }.maxBy { it.board.tilesOn(it.arm).size * 100 + it.board.size }
        // A table where the camera used to show the double just laid off a wide screen (game 37, 12 bones).
        val wide = all.first { it.seed == 37 && it.board.size == 12 }
        return listOf(
            "camera-wide" to (wide.board to (wide.last to wide.arm)),
            "longest" to (longest.board to (longest.last to longest.arm)),
            "doubles" to (mostDoubles.board to (mostDoubles.last to mostDoubles.arm)),
            "end-doubles" to (endsDoubles.board to (endsDoubles.last to endsDoubles.arm)),
            "turn-double" to (turnDouble.board to (turnDouble.last to turnDouble.arm)),
        )
    }
}
