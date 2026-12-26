package com.teera.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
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
 * Item 20 (Android and the Galaxy Fold): the screens on the phones as they really are, the app's
 * own area less the phone's bars, at the text sizes people set. Only when asked:
 * gradlew :desktop:test --tests '*AndroidLayoutRender*' -Pteera.screens=<dir>
 *
 * Fold 4: cover 904x2316 at 420 dpi = 344x882 dp, inner 1812x2176 = 690x829 dp (Samsung's
 * figures), each less about 24 dp of status bar and 48 dp of buttons. Ali's Realme: 356x776 dp
 * less 40 + 46 (from his own screenshots).
 */
@OptIn(ExperimentalTestApi::class)
class AndroidLayoutRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    /** name, width, height (dp), text size. */
    private val phones = listOf(
        Phone("realme-ali", 356, 690, 1f), Phone("realme-ali-text115", 356, 690, 1.15f), Phone("realme-ali-text130", 356, 690, 1.3f),
        Phone("fold4-folded", 344, 810, 1f), Phone("fold4-folded-text115", 344, 810, 1.15f),
        Phone("fold4-open", 690, 757, 1f), Phone("fold4-open-land", 829, 618, 1f),
        Phone("samsung-s24", 360, 708, 1f), Phone("xiaomi-redmi", 393, 800, 1f), Phone("small-320x568", 320, 568, 1f),
    )
    private val only = System.getProperty("teera.size")?.takeIf { it.isNotBlank() }?.split(',')
    private fun chosen() = phones.filter { only == null || it.name in only }

    data class Phone(val name: String, val w: Int, val h: Int, val text: Float)

    private fun DesktopComposeUiTest.shot(file: File) {
        ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", file)
    }

    private fun <T> onUi(block: () -> T): T {
        var result: Result<T>? = null
        javax.swing.SwingUtilities.invokeAndWait { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    private fun DesktopComposeUiTest.lift() =
        onNodeWithTag("screen").performMouseInput { moveTo(androidx.compose.ui.geometry.Offset(1f, 1f)) }

    /** Home, the three tabs, «ويا جماعتك», the Wi-Fi box and the profile (with «سجلّي» filled), on every phone. */
    @Test
    fun app() {
        val dir = out ?: return
        for (p in chosen()) {
            val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-i20").toFile()))
            onUi { model.setName("علي البصري") }
            val field = GameViewModel::class.java.getDeclaredField("_state").apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val flow = field.get(model) as kotlinx.coroutines.flow.MutableStateFlow<UiState>
            val league = com.teera.core.LeagueView(
                tier = 1, xp = 340, rank = 3, endsAt = System.currentTimeMillis() + 3 * 86_400_000L,
                rows = listOf(
                    com.teera.core.LeagueRow("a", "مصطفى", "", 520), com.teera.core.LeagueRow("b", "زهراء", "", 410),
                    com.teera.core.LeagueRow("me", "علي البصري", "", 340), com.teera.core.LeagueRow("c", "حيدر", "", 220),
                ),
            )
            val progress = com.teera.core.ProgressView(
                missions = listOf(
                    com.teera.core.MissionView("m1", "العب 3 جيمات", 3, 3, 50, false),
                    com.teera.core.MissionView("m2", "اربح جيم ويا ناس", 0, 1, 80, false),
                    com.teera.core.MissionView("m3", "سوّي طيرة", 1, 2, 100, false),
                ),
                weekDone = 5, chestDinars = 300, freezes = 1, adsLeft = 4, adDinars = 100, stars = 18, league = league,
            )
            val now = System.currentTimeMillis()
            val record = com.teera.core.PlayerRecord(
                matches = 42, wins = 25, losses = 17, games = 310, finishes = 96, teeras = 7, firstSeenEpochMs = now - 40L * 86_400_000L,
                recent = listOf(
                    com.teera.core.MatchSummary(now - 3_600_000L, "K7Q2", true, "مصطفى", listOf("حيدر", "زهراء"), 101, 64, 9, "m1", 0),
                    com.teera.core.MatchSummary(now - 86_400_000L, "P3D8", false, "سارة", listOf("عمر", "كرار"), 72, 101, 11, "m2", 0),
                    com.teera.core.MatchSummary(now - 2 * 86_400_000L, "Z9A1", true, "نور", listOf("سجاد", "حسن"), 101, 88, 12, "m3", 0),
                ),
                rating = 1240, rank = 18,
            )
            fun fill() = onUi { flow.value = flow.value.copy(dinars = 1250, progress = progress, record = record, recordLoading = false) }
            fill()
                        runDesktopComposeUiTest(p.w * 2, p.h * 2) {
                mainClock.autoAdvance = false
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f, p.text)) {
                        TeeraTheme(dark = true) {
                            Box(Modifier.fillMaxSize().testTag("screen")) { TeeraApp(sound = null, viewModel = model) }
                        }
                    }
                }
                mainClock.advanceTimeBy(1500)
                shot(File(dir, "1-home-${p.name}.png"))
                for ((tab, n) in listOf("QUESTS" to 2, "LEAGUE" to 3, "SHOP" to 4)) {
                    onNodeWithTag("tab:$tab").performClick(); lift()
                    mainClock.advanceTimeBy(900); fill(); mainClock.advanceTimeBy(600)
                    shot(File(dir, "$n-${tab.lowercase()}-${p.name}.png"))
                    // The missions' later pages too (the freeze card, the ad card).
                    if (tab == "QUESTS") for (more in listOf("b", "c")) {
                        val next = onAllNodesWithTag("page-next").fetchSemanticsNodes()
                        if (next.isEmpty() || androidx.compose.ui.semantics.SemanticsProperties.Disabled in next.first().config) break
                        onAllNodesWithTag("page-next")[0].performClick(); lift(); mainClock.advanceTimeBy(900)
                        shot(File(dir, "$n$more-quests-${p.name}.png"))
                    }
                }
                onNodeWithTag("tab:HOME").performClick(); lift(); mainClock.advanceTimeBy(900)
                onNodeWithTag("playFriends").performClick(); lift(); mainClock.advanceTimeBy(900)
                shot(File(dir, "5-friends-${p.name}.png"))
                if (onAllNodesWithTag("wifi").fetchSemanticsNodes().isNotEmpty()) {
                    onNodeWithTag("wifi").performClick(); lift(); mainClock.advanceTimeBy(900)
                    shot(File(dir, "6-wifi-box-${p.name}.png"))
                }
                onUi { model.showProfile() }
                mainClock.advanceTimeBy(900); fill(); mainClock.advanceTimeBy(900)
                shot(File(dir, "7-profile-1-${p.name}.png"))
                var page = 2
                while (page <= 6 && onAllNodesWithTag("page-next").fetchSemanticsNodes().isNotEmpty()) {
                    val enabled = androidx.compose.ui.semantics.SemanticsProperties.Disabled !in
                        onAllNodesWithTag("page-next").fetchSemanticsNodes().first().config
                    if (!enabled) break
                    onAllNodesWithTag("page-next")[0].performClick(); lift(); mainClock.advanceTimeBy(900)
                    shot(File(dir, "7-profile-$page-${p.name}.png"))
                    page++
                }
            }
            model.close()
        }
    }

    /** A table of the three bots as the game seats them, [minBoard] bones in. */
    private fun botsTable(minBoard: Int): PlayerView {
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

    private fun people(v: PlayerView) = v.copy(
        seats = listOf(
            com.teera.core.Seat(0, "me", "علي", avatar = "p:1", micOn = true),
            com.teera.core.Seat(1, "s", "سارة", avatar = "p:4"),
            com.teera.core.Seat(2, "o", "عمر", avatar = "p:6", micOn = true),
            com.teera.core.Seat(3, "n", "عبدالرحمن البغدادي", avatar = "p:2"),
        ),
    )

    /** The table in each view with its ⋮ menu open, and the watcher's table, on every phone. */
    @Test
    fun table() {
        val dir = out ?: return
        val view = people(botsTable(5))
        val late = people(botsTable(16))
        val watching = late.copy(
            spectating = true, hand = emptyList(), legalMoves = emptyList(),
            spectators = listOf(com.teera.core.Seat(4, "w1", "حسن", avatar = "p:7")),
        )
        // The table also on a tablet and Windows: view C must stay its own (side players, camera close) everywhere.
        val sizes = chosen() + listOf(Phone("ipad", 820, 1180, 1f), Phone("windows-1366x768", 1366, 768, 1f)).filter { only == null || it.name in only }
        for (p in sizes) for ((tag, look) in listOf("row" to com.teera.core.TableViews.ROW, "edges" to com.teera.core.TableViews.EDGES, "camera" to com.teera.core.TableViews.CAMERA)) {
            com.teera.app.ui.TableViewNow.chosen = look
            for ((what, v) in listOf("menu" to view, "late" to late, "watch" to watching)) {
                com.teera.app.ui.NoticeSpot.message = null
                runDesktopComposeUiTest(p.w * 2, p.h * 2) {
                    setContent {
                        CompositionLocalProvider(LocalDensity provides Density(2f, p.text)) {
                            TeeraTheme(dark = true) {
                                Box(Modifier.fillMaxSize().testTag("screen")) {
                                    com.teera.app.ui.TableScreen(
                                        view = v, onMove = {}, onNextGame = {}, onLeave = {},
                                        talk = com.teera.app.ui.Talk(micOn = true, talking = false, hearing = true),
                                        chat = emptyList(), onChat = {}, myId = "me",
                                        onReport = { _, _, _, _, _ -> },
                                        onRaiseAlert = {},
                                        avatarFor = { seat, size -> com.teera.app.ui.Avatar(v.seatInfo(seat)?.avatar.orEmpty(), v.seatInfo(seat)?.name.orEmpty(), size) },
                                    )
                                }
                            }
                        }
                    }
                    Thread.sleep(300); waitForIdle()
                    mainClock.advanceTimeBy(6000)
                    if (what == "menu") {
                        onNodeWithTag("table-menu").performClick()
                        mainClock.advanceTimeBy(800)
                    }
                    shot(File(dir, "table-$tag-$what-${p.name}.png"))
                }
            }
        }
        com.teera.app.ui.TableViewNow.chosen = null
    }

    /** The room on the Wi-Fi as the host sees it, four chairs, on every phone. */
    @Test
    fun wifiRoom() {
        val dir = out ?: return
        val seats = listOf(
            com.teera.core.Seat(0, "me", "علي البصري", avatar = "p:1"),
            com.teera.core.Seat(1, "s", "سارة", avatar = "p:4"),
            com.teera.core.Seat(2, "o", "عمر", avatar = "p:6"),
            com.teera.core.Seat(3, "", ""),
        )
        val room = com.teera.core.RoomInfo("4821", "me", Rules.DEFAULT, seats, name = "طاولة علي")
        for (p in chosen()) for ((what, wifi) in listOf("wifi" to "192.168.1.5:8765", "online" to null)) {
            runDesktopComposeUiTest(p.w * 2, p.h * 2) {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f, p.text)) {
                        TeeraTheme(dark = true) {
                            Box(Modifier.fillMaxSize().testTag("screen")) {
                                com.teera.app.ui.LobbyScreen(
                                    room = room, myId = "me", isHost = true, offline = wifi != null, wifiAddress = wifi,
                                    onTakeSeat = {}, onToggleBot = { _, _ -> }, onSetRules = {}, onStart = {}, onLeave = {},
                                    onShare = if (wifi == null) ({ _ -> }) else null,
                                    talk = com.teera.app.ui.Talk(micOn = false, talking = false, hearing = true),
                                    avatarFor = { seat, size -> com.teera.app.ui.Avatar(seat?.avatar.orEmpty(), seat?.name.orEmpty(), size) },
                                    onLock = if (wifi == null) ({ _ -> }) else null,
                                )
                            }
                        }
                    }
                }
                mainClock.advanceTimeBy(1500)
                shot(File(dir, "lobby-$what-${p.name}.png"))
            }
        }
    }
}
