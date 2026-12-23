package com.teera.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.os.Looper
import org.robolectric.Shadows.shadowOf
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import com.teera.app.ui.LobbyScreen
import com.teera.app.ui.MenuScreen
import com.teera.app.ui.TableScreen
import androidx.compose.foundation.layout.padding
import com.teera.app.ui.theme.TeeraTheme
import com.teera.core.Arm
import com.teera.core.Board
import com.teera.core.Domino
import com.teera.core.GameEnd
import com.teera.core.GameEvent
import com.teera.core.GameResult
import com.teera.core.Move
import com.teera.core.Phase
import com.teera.core.PlayerView
import com.teera.core.RoomInfo
import com.teera.core.Rules
import com.teera.core.Seat
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the real screens to pictures, so the look can be reviewed without a phone.
 *
 * Not an assertion of taste: it writes PNGs to build/screenshots and checks only that a
 * screen drew something. What it is for is being looked at.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w392dp-h854dp-xxhdpi")
class Screenshots {

    @get:Rule
    val compose = createComposeRule()

    private val out = File(System.getProperty("teera.screenshots") ?: "build/screenshots").apply { mkdirs() }

    /**
     * Renders [content] and writes every window it opens: the screen itself, and a dialog
     * over it if there is one. The clock is driven by hand because the table has a
     * breathing ring that never stops, so "wait until idle" would wait forever.
     */
    private fun shoot(name: String, settleMillis: Long = 2_500, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent { TeeraTheme(dark = true) { content() } }
        repeat((settleMillis / 100).toInt()) {
            compose.mainClock.advanceTimeBy(100)
            shadowOf(Looper.getMainLooper()).idle()
        }

        // Every window on screen, oldest first: the activity, then any dialog over it.
        // Drawn straight into a bitmap rather than through captureToImage, which waits for
        // a redraw on the same thread Robolectric would need to produce it.
        val views = windowRoots()
        val screen = views.first()
        val bitmap = Bitmap.createBitmap(screen.width, screen.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        screen.draw(canvas)
        for (dialog in views.drop(1)) {
            canvas.drawColor(android.graphics.Color.argb(150, 0, 0, 0))
            canvas.save()
            canvas.translate(
                (screen.width - dialog.width) / 2f,
                (screen.height - dialog.height) / 2f,
            )
            dialog.draw(canvas)
            canvas.restore()
        }

        val file = File(out, "$name.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("SCREENSHOT=${file.absolutePath}")
    }

    @Suppress("UNCHECKED_CAST")
    private fun windowRoots(): List<View> {
        val global = Class.forName("android.view.WindowManagerGlobal")
        val instance = global.getMethod("getInstance").invoke(null)
        val field = global.getDeclaredField("mViews").apply { isAccessible = true }
        return (field.get(instance) as List<View>).filter { it.width > 0 && it.height > 0 }
    }

    private fun d(a: Int, b: Int) = Domino.of(a, b)

    private val seats = listOf(
        Seat(0, "me", "علي", avatar = "p:0"), Seat(1, "p1", "سارة", avatar = "p:6"),
        Seat(2, "p2", "عمر", avatar = "p:2"), Seat(3, "p3", "نور", avatar = "p:3"),
    )

    /** Seat pictures as the app draws them. */
    private val pictures: @Composable (PlayerView, Int, androidx.compose.ui.unit.Dp) -> Unit = { view, seat, size ->
        val info = view.seatInfo(seat)
        com.teera.app.ui.Avatar(info?.avatar.orEmpty(), info?.name.orEmpty(), size)
    }

    private fun midGame(): PlayerView {
        val board = Board().open(d(6, 6))
            .place(d(6, 3), Arm.NORTH).place(d(6, 2), Arm.EAST)
            .place(d(6, 1), Arm.SOUTH).place(d(6, 0), Arm.WEST)
            .place(d(3, 5), Arm.NORTH).place(d(5, 5), Arm.NORTH)
            .place(d(2, 4), Arm.EAST).place(d(1, 1), Arm.SOUTH).place(d(0, 4), Arm.WEST)
        return PlayerView(
            roomCode = "KHAN",
            rules = Rules.DEFAULT,
            seats = seats,
            yourSeat = 0,
            hand = listOf(d(5, 4), d(4, 3), d(3, 3), d(2, 0), d(1, 5), d(0, 0)),
            handCounts = listOf(6, 4, 5, 3),
            board = board,
            turn = 0,
            actingSeat = 0,
            phase = Phase.IN_PLAY,
            scores = listOf(37, 112),
            alerts = listOf(0, 0),
            gameNumber = 4,
            legalMoves = listOf(
                Move.Play(d(5, 4), Arm.NORTH), Move.Play(d(5, 4), Arm.EAST), Move.Play(d(5, 4), Arm.WEST),
                Move.Play(d(1, 5), Arm.NORTH), Move.Play(d(1, 5), Arm.SOUTH),
            ),
            events = listOf(GameEvent.Played(3, d(0, 4), Arm.WEST)),
        )
    }

    /**
     * A long game as on Ali's Realme (Dec 2026): a long north arm, the others well on. Shot in
     * each of the three table views, the same table, so the views can be put side by side.
     */
    private fun longGame(): PlayerView {
        var board = Board().open(d(6, 6))
            .place(d(6, 3), Arm.NORTH).place(d(6, 2), Arm.EAST).place(d(6, 1), Arm.SOUTH).place(d(6, 0), Arm.WEST)
        listOf(d(3, 3), d(3, 5), d(5, 2), d(2, 2), d(2, 1)).forEach { board = board.place(it, Arm.NORTH) }
        listOf(d(2, 4), d(4, 4), d(4, 5), d(5, 5)).forEach { board = board.place(it, Arm.EAST) }
        listOf(d(1, 3), d(3, 4), d(4, 1)).forEach { board = board.place(it, Arm.SOUTH) }
        listOf(d(0, 5), d(5, 1), d(1, 1)).forEach { board = board.place(it, Arm.WEST) }
        val laid = board.tiles().toSet()
        val hand = listOf(d(0, 1), d(0, 4), d(3, 6), d(0, 2)).filter { it !in laid }
        return PlayerView(
            roomCode = "KHAN", rules = Rules.DEFAULT,
            seats = listOf(
                Seat(0, "me", "علي", avatar = "p:0"), Seat(1, "p1", "hamza", avatar = "p:6"),
                Seat(2, "p2", "بدران", avatar = "p:2"), Seat(3, "p3", "نخلة", avatar = "p:3"),
            ),
            yourSeat = 0, hand = hand, handCounts = listOf(hand.size, 4, 3, 4),
            board = board, turn = 1, actingSeat = 1, phase = Phase.IN_PLAY,
            scores = listOf(-16, 46), alerts = listOf(0, 0), gameNumber = 6,
            legalMoves = emptyList(),
        )
    }

    private fun shootView(view: String, name: String) {
        val before = com.teera.app.ui.theme.Looks.felt
        com.teera.app.ui.theme.Looks.felt = com.teera.app.ui.theme.FeltStyle.RED
        com.teera.app.ui.TableViewNow.chosen = view
        try {
            shoot(name) {
                val v = longGame()
                TableScreen(
                    v, onMove = {}, onNextGame = {}, onLeave = {}, onRaiseAlert = {}, onChat = {},
                    talk = com.teera.app.ui.Talk(micOn = true), avatarFor = { seat, size -> pictures(v, seat, size) },
                )
            }
        } finally {
            com.teera.app.ui.TableViewNow.chosen = null
            com.teera.app.ui.theme.Looks.felt = before
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w393dp-h857dp-xxhdpi")
    fun tableViewRow() = shootView(com.teera.core.TableViews.ROW, "view-B-row")

    @Test
    @Config(sdk = [34], qualifiers = "w393dp-h857dp-xxhdpi")
    fun tableViewEdges() = shootView(com.teera.core.TableViews.EDGES, "view-A-edges")

    @Test
    @Config(sdk = [34], qualifiers = "w393dp-h857dp-xxhdpi")
    fun tableViewCamera() = shootView(com.teera.core.TableViews.CAMERA, "view-C-camera")

    @Test
    @Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
    fun tableViewRowIphone() = shootView(com.teera.core.TableViews.ROW, "view-B-row-iphone")

    @Test
    @Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
    fun tableViewEdgesIphone() = shootView(com.teera.core.TableViews.EDGES, "view-A-edges-iphone")

    @Test
    @Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
    fun tableViewCameraIphone() = shootView(com.teera.core.TableViews.CAMERA, "view-C-camera-iphone")

    @Test
    @Config(sdk = [34], qualifiers = "w1200dp-h800dp-mdpi")
    fun tableViewRowDesktop() = shootView(com.teera.core.TableViews.ROW, "view-B-row-desktop")

    @Test
    @Config(sdk = [34], qualifiers = "w1200dp-h800dp-mdpi")
    fun tableViewEdgesDesktop() = shootView(com.teera.core.TableViews.EDGES, "view-A-edges-desktop")

    @Test
    @Config(sdk = [34], qualifiers = "w1200dp-h800dp-mdpi")
    fun tableViewCameraDesktop() = shootView(com.teera.core.TableViews.CAMERA, "view-C-camera-desktop")

    @Test
    fun menu() = shoot("menu") {
        MenuScreen(
            "علي", {}, {}, {}, { _, _ -> }, connecting = false,
            wifiTables = listOf(com.teera.app.net.WifiTable("سارة", "192.168.1.7", 8765, "KHAN")),
            hasInternetServer = true,
            lastRoom = "KHAN",
        )
    }

    /** A narrower phone with its text turned up, which is where the menu wrapped before. */
    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h740dp-xxhdpi", fontScale = 1.3f)
    fun menuLargeText() = shoot("menu-large-text") {
        MenuScreen("علي", {}, {}, {}, { _, _ -> }, connecting = false, lastRoom = "KHAN")
    }

    private val sampleBoard = com.teera.core.Leaderboard(
        players = listOf(
            com.teera.core.RankedPlayer("p1", "عبود نفط", "p:0", 1084, 14, 10),
            com.teera.core.RankedPlayer("me", "علي", "p:1", 1047, 12, 8),
            com.teera.core.RankedPlayer("p3", "حسن", "p:7", 1012, 9, 5),
            com.teera.core.RankedPlayer("p4", "سيف", "p:5", 978, 11, 4),
            com.teera.core.RankedPlayer("p5", "Player", "", 941, 6, 1),
        ),
        pairs = listOf(
            com.teera.core.RankedPair(listOf("علي", "عبود نفط"), listOf("p:1", "p:0"), 8, 7),
            com.teera.core.RankedPair(listOf("حسن", "سيف"), listOf("p:7", "p:5"), 6, 3),
        ),
    )

    @Test
    fun ranking() = shoot("ranking") {
        com.teera.app.ui.RankingScreen(sampleBoard, loading = false, kept = true, myId = "me", onClose = {})
    }

    private val sampleMatch = com.teera.core.MatchDetail(
        id = "m1", roomCode = "QCNU", startedAtEpochMs = System.currentTimeMillis() - 3_600_000,
        names = listOf("علي", "حسن", "عبود نفط", "سيف"), scores = listOf(96, 205), target = 201, losingTeam = 1,
        games = listOf(
            com.teera.core.PlayedGame(1, GameEnd.X, 0, listOf(-25, 21), listOf(-25, 21), sampleSteps()),
            com.teera.core.PlayedGame(2, GameEnd.TEERA, 3, listOf(14, 1), listOf(-11, 22), sampleSteps()),
            com.teera.core.PlayedGame(3, GameEnd.BLOCKED, null, listOf(0, 0), listOf(-11, 22), sampleSteps()),
            com.teera.core.PlayedGame(4, GameEnd.X, 1, listOf(30, -25), listOf(19, -3), sampleSteps()),
        ),
    )

    @Test
    fun match() = shoot("match") {
        com.teera.app.ui.MatchScreen(sampleMatch, loading = false, mySeat = 0, onClose = {})
    }

    @Test
    fun tutorial() = shoot("tutorial") { com.teera.app.ui.TutorialScreen(onTry = {}, onClose = {}) }

    /** The same table in red felt and wooden bones, then black on black. */
    @Test
    fun tableStyles() {
        try {
            com.teera.app.ui.theme.Looks.felt = com.teera.app.ui.theme.FeltStyle.RED
            com.teera.app.ui.theme.Looks.bones = com.teera.app.ui.theme.BoneStyle.WOOD
            shoot("table-red-wood") {
                val v = midGame()
                TableScreen(v, onMove = {}, onNextGame = {}, onLeave = {}, avatarFor = { seat, size -> pictures(v, seat, size) })
            }
        } finally {
            com.teera.app.ui.theme.Looks.felt = com.teera.app.ui.theme.FeltStyle.GREEN
            com.teera.app.ui.theme.Looks.bones = com.teera.app.ui.theme.BoneStyle.IVORY
        }
    }

    @Test
    fun tableBlack() {
        try {
            com.teera.app.ui.theme.Looks.felt = com.teera.app.ui.theme.FeltStyle.BLUE
            com.teera.app.ui.theme.Looks.bones = com.teera.app.ui.theme.BoneStyle.BLACK
            shoot("table-blue-black") {
                val v = midGame()
                TableScreen(v, onMove = {}, onNextGame = {}, onLeave = {}, avatarFor = { seat, size -> pictures(v, seat, size) })
            }
        } finally {
            com.teera.app.ui.theme.Looks.felt = com.teera.app.ui.theme.FeltStyle.GREEN
            com.teera.app.ui.theme.Looks.bones = com.teera.app.ui.theme.BoneStyle.IVORY
        }
    }

    private val sampleTournament = com.teera.core.Tournament.create(
        "T7KQ", "بطولة الجمعة", "me", listOf("علي وعبود", "حسن وسيف", "عمر ونور", "سارة ومريم"), 0,
    )!!.withWinner(0, 0, 0)!!.withRoom(0, 1, "QCNU")!!

    @Test
    fun tournament() = shoot("tournament") {
        com.teera.app.ui.TournamentScreen(sampleTournament, myId = "me", onPlay = { _, _ -> }, onWinner = { _, _, _ -> }, onShare = {}, onClose = {})
    }

    @Test
    fun titles() = shoot("titles") {
        com.teera.app.ui.RankingScreen(
            sampleBoard.copy(
                titles = listOf(
                    com.teera.core.TitleHolder("ملك الطيرة", "p1", "عبود نفط", "p:0", "7 طيرة"),
                    com.teera.core.TitleHolder("ملك الاكس", "me", "علي", "p:1", "23 اكس"),
                    com.teera.core.TitleHolder("بطل الخاوات", "p3", "حسن", "p:7", "5 خاوة"),
                    com.teera.core.TitleHolder("الحديد", "p1", "عبود نفط", "p:0", "6 فوز ورا بعض"),
                    com.teera.core.TitleHolder("الملازم", "me", "علي", "p:1", "31 مباراة"),
                ),
            ),
            loading = false, kept = true, myId = "me", onClose = {},
        )
    }

    /** The games being played that anyone may watch. */
    @Test
    fun liveGames() = shoot("live-games") {
        com.teera.app.ui.LiveGamesScreen(
            listOf(
                com.teera.core.LiveGame("KHAN", listOf("علي", "سارة", "عمر", "نور"), listOf("p:0", "p:6", "p:2", "p:3"), listOf(88, 140), 201, 7, 2),
                com.teera.core.LiveGame("BGDD", listOf("حسن", "سيف", "عبود", "بوت"), listOf("p:7", "p:5", "", ""), listOf(12, -25), 251, 2, 0),
            ),
            onWatch = {}, onClose = {},
        )
    }

    /** Ali's phone, roughly, with a room to go back to and games to watch. */
    @Test
    @Config(sdk = [34], qualifiers = "w392dp-h780dp-xxhdpi")
    fun menuRejoin() = shoot("menu-rejoin") {
        MenuScreen("علي", {}, {}, {}, { _, _ -> }, connecting = false, lastRoom = "QCNU", liveCount = 2, friendsOnline = 1)
    }

    /** A short phone, text up a little, a room to go back to: still one screen, nothing scrolls. */
    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h680dp-xxhdpi", fontScale = 1.15f)
    fun menuShortPhone() = shoot("menu-short-phone") {
        MenuScreen("علي", {}, {}, {}, { _, _ -> }, connecting = false, lastRoom = "QCNU", liveCount = 2)
    }

    /** A "ناخذ خاوة" being voted on, this player not having answered yet. */
    @Test
    fun alertVote() = shoot("alert-vote") {
        val v = midGame().copy(
            alertVote = com.teera.core.AlertVote(
                raisedBy = 2, againstTeam = 1, voters = listOf(0, 1, 2, 3), yes = listOf(2), no = listOf(1),
                deadlineEpochMs = System.currentTimeMillis() + 21_000,
            ),
        )
        TableScreen(v, onMove = {}, onNextGame = {}, onLeave = {}, onRaiseAlert = {}, avatarFor = { seat, size -> pictures(v, seat, size) })
    }

    /**
     * The four sides being closed, seen from seat 1: seat 1 laid 6|2 on its own side, so
     * from its chair that tile lies at the bottom, nearest the player.
     */
    @Test
    fun openingFromSeatOne() = shoot("opening-seat-1") {
        val board = Board().open(d(6, 6)).place(d(6, 3), Arm.SOUTH).place(d(6, 2), Arm.EAST)
        val v = midGame().copy(
            board = board, yourSeat = 1, actingSeat = 2, legalMoves = emptyList(),
            events = listOf(GameEvent.Played(1, d(6, 2), Arm.EAST)),
        )
        TableScreen(v, onMove = {}, onNextGame = {}, onLeave = {}, avatarFor = { seat, size -> pictures(v, seat, size) })
    }

    /** Watching over Omar's shoulder, with a line of chat coming in. */
    @Test
    fun watching() = shoot("watching") {
        val v = midGame().copy(
            yourSeat = 2, spectating = true, hand = listOf(d(5, 5), d(2, 3), d(0, 6), d(4, 1), d(3, 3)),
            legalMoves = emptyList(), showingHands = listOf(2), actingSeat = 3,
            spectators = listOf(Seat(4, "w1", "حسن", avatar = "p:7"), Seat(5, "w2", "سيف", avatar = "p:5")),
        )
        TableScreen(
            v, onMove = {}, onNextGame = {}, onLeave = {},
            talk = com.teera.app.ui.Talk(speaking = setOf(4)),
            chat = listOf(com.teera.app.ChatLine("حسن", "عمر لا تفتح الخمسة!", 4, 1)),
            onChat = {},
            avatarFor = { seat, size -> pictures(v, seat, size) },
        )
    }

    /** A newer app is out. */
    @Test
    fun update() = shoot("update") {
        com.teera.app.ui.UpdateDialog(
            com.teera.core.ServerMessage.UpdateAvailable(20, "1.4.2", "https://example.com/teera.apk"),
            onDownload = {}, onLater = {},
        )
    }

    /** Somebody asked to play to 251: everyone has to agree. */
    @Test
    fun targetVote() = shoot("target-vote") {
        val v = midGame().copy(
            actingSeat = 1, legalMoves = emptyList(),
            targetVote = com.teera.core.TargetVote(2, 251, listOf(0, 1, 2, 3), listOf(2, 1), emptyList(), System.currentTimeMillis() + 20_000),
        )
        TableScreen(v, onMove = {}, onNextGame = {}, onLeave = {}, avatarFor = { seat, size -> pictures(v, seat, size) })
    }

    /** Two players showing their bones, one of them dropped: the watcher sees both and can sit in. */
    @Test
    fun watchingAll() = shoot("watching-all") {
        val hand0 = listOf(d(5, 4), d(4, 3), d(3, 3), d(2, 0), d(1, 5), d(0, 0))
        val hand1 = listOf(d(6, 5), d(2, 2), d(1, 3), d(0, 5))
        val v = midGame().copy(
            yourSeat = 2, spectating = true, hand = emptyList(),
            legalMoves = emptyList(), showingHands = listOf(0, 1), actingSeat = 0,
            seats = midGame().seats.map { if (it.seat == 0) it.copy(connected = false) else it },
            revealedHands = listOf(hand0, hand1, emptyList(), emptyList()),
            spectators = listOf(Seat(4, "w1", "حسن", avatar = "p:7")),
        )
        TableScreen(
            v, onMove = {}, onNextGame = {}, onLeave = {},
            chat = emptyList(), onChat = {},
            avatarFor = { seat, size -> pictures(v, seat, size) },
        )
    }

    @Test
    fun table() = shoot("table") {
        val v = midGame()
        TableScreen(v, onMove = {}, onNextGame = {}, onLeave = {}, avatarFor = { seat, size -> pictures(v, seat, size) })
    }

    /** The profile's record, as the server's books tell it. */
    @Test
    fun record() = shoot("record") {
        val day = 86_400_000L
        val now = 1_762_500_000_000L
        com.teera.app.ui.WalnutRoom {
            androidx.compose.foundation.layout.Box(
                androidx.compose.ui.Modifier.padding(androidx.compose.ui.unit.Dp(24f)),
            ) {
                com.teera.app.ui.RecordCard(
                    com.teera.core.PlayerRecord(
                        matches = 12, wins = 8, losses = 4, games = 97, finishes = 31, teeras = 6, rating = 1047, rank = 2,
                        badges = listOf("أول فوز", "أول طيرة", "5 طيرات", "50 گيم", "3 فوزات ورا بعض"), titles = listOf("ملك الاكس"),
                        firstSeenEpochMs = now - 3 * day,
                        recent = listOf(
                            com.teera.core.MatchSummary(now - 3_600_000, "KHAN", null, "عمر", listOf("سارة", "نور"), 88, 140, 7),
                            com.teera.core.MatchSummary(now - 5 * 3_600_000, "KHAN", true, "عمر", listOf("سارة", "نور"), 96, 205, 11),
                            com.teera.core.MatchSummary(now - day, "BGDD", false, "حسن", listOf("سيف", "بوت"), 212, 150, 13),
                            com.teera.core.MatchSummary(now - 3 * day, "TEST", true, "بوت", listOf("بوت", "بوت"), -40, 201, 9),
                        ),
                    ),
                    loading = false, kept = true, now = now,
                )
            }
        }
    }

    @Test
    fun profile() = shoot("profile") {
        com.teera.app.ui.ProfileScreen("علي", "p:1", null, {}, {}, {}, {})
    }

    @Test
    fun rescue() = shoot("rescue") {
        val v = midGame()
        TableScreen(
            v.copy(
                phase = Phase.RESCUE, stuckSeat = 1, rescuer = 0, actingSeat = 0,
                legalMoves = v.hand.map { Move.Give(it) } + Move.PlayFor(d(5, 4), Arm.NORTH),
                events = listOf(GameEvent.Stuck(1, 0)),
            ),
            onMove = {}, onNextGame = {}, onLeave = {},
        )
    }

    @Test
    fun teeraOffer() = shoot("teera-offer") {
        val v = midGame()
        TableScreen(
            v.copy(
                phase = Phase.TEERA_OFFER, teeraSeat = 0, actingSeat = 0,
                hand = listOf(d(0, 0), d(0, 1)), handCounts = listOf(2, 4, 5, 3),
                legalMoves = listOf(Move.Teera, Move.CarryOn), events = emptyList(),
            ),
            onMove = {}, onNextGame = {}, onLeave = {},
        )
    }

    @Test
    fun gameOver() = shoot("game-over", settleMillis = 2_600) {
        val v = midGame()
        TableScreen(
            v.copy(
                phase = Phase.GAME_OVER, actingSeat = null, legalMoves = emptyList(),
                lastGame = GameResult(4, GameEnd.X, 0, listOf(0, 9, 4, 12), listOf(-25, 21), 0),
                scores = listOf(12, 133),
                events = emptyList(),
            ),
            onMove = {}, onNextGame = {}, onLeave = {},
        )
    }

    /** A finished game told move by move, from the button on the sums. */
    @Test
    fun steps() = shoot("steps") {
        val v = midGame().copy(phase = Phase.GAME_OVER, actingSeat = null, legalMoves = emptyList())
        com.teera.app.ui.StepsDialog(v, sampleSteps(), onClose = {})
    }

    /** The updates page, from the menu's version line. */
    @Test
    fun changelog() = shoot("changelog") { com.teera.app.ui.ChangelogDialog(onClose = {}) }

    private fun sampleSteps() = listOf(
        GameEvent.Dealt(4, 0, null),
        GameEvent.Opened(0, d(6, 6)),
        GameEvent.Played(1, d(6, 3), Arm.NORTH),
        GameEvent.Played(2, d(6, 2), Arm.EAST),
        GameEvent.Stuck(3, 2),
        GameEvent.Gave(2, 3),
        GameEvent.Played(0, d(6, 1), Arm.SOUTH),
        GameEvent.PlayedFor(0, 1, d(6, 0), Arm.WEST),
        GameEvent.Played(2, d(3, 5), Arm.NORTH),
        GameEvent.TeeraCalled(3, 1),
        GameEvent.GameEnded(GameResult(4, GameEnd.X, 0, listOf(0, 9, 4, 12), listOf(-25, 21), 0)),
    )

    /** The moment a game ends, before the sums come up. */
    @Test
    fun celebration() = shoot("celebration", settleMillis = 700) {
        val v = midGame()
        TableScreen(
            v.copy(
                phase = Phase.GAME_OVER, actingSeat = null, legalMoves = emptyList(),
                lastGame = GameResult(4, GameEnd.TEERA, 0, listOf(1, 9, 4, 12), listOf(1, 21), 0),
                events = emptyList(),
            ),
            onMove = {}, onNextGame = {}, onLeave = {},
        )
    }

    /** A bot pushing a tile onto you, and saying so. */
    @Test
    fun emote() = shoot("emote") {
        val v = midGame()
        TableScreen(
            v.copy(
                actingSeat = 2, events = emptyList(),
                // Omar's line has dropped: the table waits for him, and says so.
                seats = v.seats.map { if (it.seat == 2) it.copy(connected = false) else it },
            ),
            onMove = {}, onNextGame = {}, onLeave = {},
            emotes = listOf(com.teera.app.ShownEmote(1, com.teera.core.Emote.GULP, 1)),
            // Sara is talking, and so is this player: mic open.
            talk = com.teera.app.ui.Talk(micOn = true, talking = true, speaking = setOf(1)),
        )
    }

    @Test
    fun rules() = shoot("rules") { com.teera.app.ui.RulesScreen(onClose = {}) }

    /** Ali's phone: an empty chair on the other team must still offer "حط بوت", and his own chair show. */
    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h740dp-xxhdpi", fontScale = 1.15f)
    fun lobbyLargeText() = shoot("lobby-large-text") {
        LobbyScreen(
            room = RoomInfo(
                code = "RV4K", hostId = "me", rules = Rules.DEFAULT,
                seats = listOf(seats[0], Seat(1, "bot-1", "Bot", isBot = true), Seat(2, "bot-2", "Bot", isBot = true), Seat(3, "", "")),
            ),
            myId = "me", isHost = true, offline = false,
            onTakeSeat = {}, onToggleBot = { _, _ -> }, onSetRules = {}, onStart = {}, onLeave = {},
            onShare = {}, talk = com.teera.app.ui.Talk(),
        )
    }

    @Test
    fun lobby() = shoot("lobby") {
        LobbyScreen(
            room = RoomInfo(
                code = "KHAN", hostId = "me", rules = Rules.DEFAULT,
                seats = listOf(seats[0], seats[1], Seat(2, "bot-2", "Bot 3", isBot = true), Seat(3, "", "")),
            ),
            myId = "me", isHost = true, offline = false,
            onTakeSeat = {}, onToggleBot = { _, _ -> }, onSetRules = {}, onStart = {}, onLeave = {},
            onShare = {},
            talk = com.teera.app.ui.Talk(speaking = setOf(1)),
            avatarFor = { seat, size -> com.teera.app.ui.Avatar(seat?.avatar.orEmpty(), seat?.name.orEmpty(), size) },
        )
    }

    /** Ali's phone, roughly: host, online, the lock line showing. It must fit without scrolling. */
    @Test
    @Config(sdk = [34], qualifiers = "w392dp-h780dp-xxhdpi")
    fun lobbyAli() = shoot("lobby-ali") {
        LobbyScreen(
            room = RoomInfo(
                code = "KHAN", hostId = "me", rules = Rules.DEFAULT,
                seats = listOf(seats[0], seats[1], Seat(2, "bot-2", "Bot 3", isBot = true), Seat(3, "", "")),
            ),
            myId = "me", isHost = true, offline = false,
            onTakeSeat = {}, onToggleBot = { _, _ -> }, onSetRules = {}, onStart = {}, onLeave = {},
            onShare = {},
            talk = com.teera.app.ui.Talk(speaking = setOf(1)),
            avatarFor = { seat, size -> com.teera.app.ui.Avatar(seat?.avatar.orEmpty(), seat?.name.orEmpty(), size) },
            onKick = {}, onLock = {},
        )
    }

    @Test
    fun publicProfile() {
        com.teera.app.ui.ProfileNow.myId = "me"
        com.teera.app.ui.ProfileNow.open = com.teera.app.ui.ProfileNow.Opened("p1", "سارة", "p:6")
        com.teera.app.ui.ProfileNow.profile = com.teera.core.PublicProfile(
            playerId = "p1", name = "سارة", avatar = "p:6", code = "K7Q2", frame = "aurora",
            record = com.teera.core.PlayerRecord(matches = 142, wins = 87, losses = 55, teeras = 31, rank = 4, titles = listOf("ملك الطيرة")),
            cups = 6, streak = 23,
            training = com.teera.core.Training.of(mapOf("EASY" to 24, "NORMAL" to 13, "HARD" to 7)),
            likes = 318, gifts = 1250,
        )
        shoot("public-profile") { com.teera.app.ui.ProfileLayer() }
        com.teera.app.ui.ProfileNow.close()
    }

    @Test
    fun ownProfileFrames() {
        com.teera.app.ui.ProfileNow.myId = "me"
        com.teera.app.ui.ProfileNow.dinars = 2400
        com.teera.app.ui.ProfileNow.open = com.teera.app.ui.ProfileNow.Opened("me", "علي", "p:0")
        com.teera.app.ui.ProfileNow.profile = com.teera.core.PublicProfile(
            playerId = "me", name = "علي", avatar = "p:0", code = "A1B2", frame = "gold", mine = true,
            record = com.teera.core.PlayerRecord(matches = 40, wins = 22, losses = 18, teeras = 9),
            frames = listOf("wood", "brass", "ivory", "lapis", "olive", "copper", "silver", "gold"),
        )
        shoot("own-profile-frames") { com.teera.app.ui.ProfileLayer() }
        com.teera.app.ui.ProfileNow.close()
    }

    @Test
    fun quickPlayChoice() {
        com.teera.app.ui.QuickPlayNow.asked = com.teera.core.ServerMessage.MatchPrice(price = 200, dinars = 60, adsLeft = 5)
        shoot("quick-play-choice") { com.teera.app.ui.QuickPlayChoice() }
        com.teera.app.ui.QuickPlayNow.asked = null
    }


    // -- «تحليل لعبك» and «شهرك بطيرة» (ui/Insight.kt), at the sizes Ali checks --

    private fun insightReport() = com.teera.core.InsightReport(
        games = 186, winRate = 57, matches = 21, matchWinRate = 62,
        skills = listOf(
            com.teera.core.SkillScore("BLOCK", "السد", 78, 9.1, 50), com.teera.core.SkillScore("SHED", "التخفيف", 64, 0.5, 50),
            com.teera.core.SkillScore("FINISH", "الإنهاء", 41, 0.2, 50), com.teera.core.SkillScore("HAND", "إدارة الأحجار", 55, -12.0, 50),
            com.teera.core.SkillScore("CLEAN", "الانضباط", 88, -0.02, 50), com.teera.core.SkillScore("STEADY", "الثبات", 35, -30.0, 50),
        ),
        style = "السدّاد", tips = com.teera.core.Skill.entries.take(3).map { it.tip },
        bestOpening = com.teera.core.OpeningRow("5|5", 14, 71), worstOpening = com.teera.core.OpeningRow("2|2", 9, 33),
        dayParts = listOf(listOf(12, 50), listOf(40, 55), listOf(98, 61), listOf(36, 47)),
        vsPeople = listOf(120, 54), vsBots = listOf(66, 63),
        partners = listOf(com.teera.core.PartnerRow("p2", "عبود نفط", 44, 64), com.teera.core.PartnerRow("p3", "حسن", 30, 50)),
        givesShare = 38, xs = 39, teeras = 12, favouriteEmote = "FEEMA_BAAD",
    )
    private fun insightMonth() = com.teera.core.MonthCard("2026-12", games = 64, winRate = 58, matches = 7, xs = 13, teeras = 5, favouriteEmote = "GHASHANA", topPartner = "عبود نفط")
    private fun shootInsight(name: String, opened: Boolean, dinars: Int = 4200) {
        com.teera.app.ui.InsightNow.open = true
        com.teera.app.ui.InsightNow.answer = com.teera.core.InsightAnswer(
            opened = opened, price = 3500, dinars = dinars, month = insightMonth(), report = if (opened) insightReport() else null,
        )
        shoot(name) { com.teera.app.ui.InsightLayer() }
        com.teera.app.ui.InsightNow.close()
    }

    @Test @Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
    fun insightRealme() {
        shootInsight("insight-open-realme", opened = true)
        shootInsight("insight-locked-realme", opened = false)
    }

    @Test @Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
    fun insightSamsungS24() {
        shootInsight("insight-open-samsung-s24", opened = true)
        shootInsight("insight-locked-samsung-s24", opened = false)
    }

    @Test @Config(sdk = [34], qualifiers = "w393dp-h873dp-xxhdpi")
    fun insightXiaomi() {
        shootInsight("insight-open-xiaomi", opened = true)
        shootInsight("insight-locked-xiaomi", opened = false)
    }

    @Test @Config(sdk = [34], qualifiers = "w320dp-h640dp-xhdpi")
    fun insightSmall320() {
        shootInsight("insight-open-small-320", opened = true)
        shootInsight("insight-locked-small-320", opened = false)
    }

    @Test @Config(sdk = [34], qualifiers = "w375dp-h667dp-xhdpi")
    fun insightIphoneSe() {
        shootInsight("insight-open-iphone-se", opened = true)
        shootInsight("insight-locked-iphone-se", opened = false)
    }

    @Test @Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
    fun insightIphone15() {
        shootInsight("insight-open-iphone-15", opened = true)
        shootInsight("insight-locked-iphone-15", opened = false)
    }

    @Test @Config(sdk = [34], qualifiers = "w430dp-h932dp-xxhdpi")
    fun insightIphoneProMax() {
        shootInsight("insight-open-iphone-pro-max", opened = true)
        shootInsight("insight-locked-iphone-pro-max", opened = false)
    }

    @Test @Config(sdk = [34], qualifiers = "w344dp-h882dp-xxhdpi")
    fun insightFoldFolded() {
        shootInsight("insight-open-fold-folded", opened = true)
        shootInsight("insight-locked-fold-folded", opened = false)
    }

    @Test @Config(sdk = [34], qualifiers = "w673dp-h841dp-xhdpi")
    fun insightFoldOpen() {
        shootInsight("insight-open-fold-open", opened = true)
        shootInsight("insight-locked-fold-open", opened = false)
    }

    @Test @Config(sdk = [34], qualifiers = "w820dp-h1180dp-xhdpi")
    fun insightIpad() {
        shootInsight("insight-open-ipad", opened = true)
        shootInsight("insight-locked-ipad", opened = false)
    }

    @Test @Config(sdk = [34], qualifiers = "w1200dp-h800dp-mdpi")
    fun insightWindows() {
        shootInsight("insight-open-windows", opened = true)
        shootInsight("insight-locked-windows", opened = false)
    }

    /** The whole sheet at once, on a tall screen, to read every line. */
    @Test @Config(sdk = [34], qualifiers = "w360dp-h2400dp-xxhdpi")
    fun insightWhole() {
        shootInsight("insight-open-whole", opened = true)
        shootInsight("insight-locked-whole", opened = false)
        shootInsight("insight-locked-short-whole", opened = false, dinars = 900)
    }

    @Test @Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 1.3f)
    fun insightBigFont() {
        shootInsight("insight-open-bigfont", opened = true)
    }
}
