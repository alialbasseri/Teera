package com.teera.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.teera.app.ui.theme.TeeraTheme
import com.teera.core.Phase
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Pictures of the 3.0 screens at phone size (390 x 852, drawn at 2x), only when asked:
 * gradlew :desktop:test --tests '*ScreensRender*' -Pteera.screens=D:/Teera/screens/3.0
 * Also a small and a large screen, to see that nothing scrolls or overlaps.
 */
@OptIn(ExperimentalTestApi::class)
class ScreensRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private fun DesktopComposeUiTest.pass(millis: Long) {
        var left = millis
        while (left > 0) { Thread.sleep(minOf(left, 50)); left -= 50; waitForIdle() }
    }

    private fun DesktopComposeUiTest.shot(name: String) {
        ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
    }

    private fun render(tag: String, w: Int, h: Int, steps: DesktopComposeUiTest.(GameViewModel) -> Unit) {
        val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-shots").toFile()))
        javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري") }
        runDesktopComposeUiTest(w * 2, h * 2) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f)) {
                    TeeraTheme(dark = true) {
                        androidx.compose.foundation.layout.Box(
                            androidx.compose.ui.Modifier.fillMaxSize().testTag("screen"),
                        ) { TeeraApp(sound = null, viewModel = model) }
                    }
                }
            }
            pass(600)
            steps(model)
        }
        model.close()
    }

    /**
     * The home and each page of the bottom bar on every size, to check the three play cards'
     * lines and which tab is lit: gradlew :desktop:test --tests '*ScreensRender.pages*' -Pteera.screens=<dir>
     */
    @Test
    fun pages() {
        if (out == null) return
        val sizes = listOf(
            "realme-1080x2400" to (360 to 800), "samsung-s24" to (360 to 780), "xiaomi-redmi" to (393 to 873),
            "fold-folded" to (373 to 840), "fold-unfolded" to (841 to 720), "iphone-se" to (375 to 667),
            "iphone-15" to (393 to 852), "iphone-pro-max" to (430 to 932), "ipad" to (820 to 1180),
            "windows-1366x768" to (1366 to 768), "small-320x568" to (320 to 568),
        )
        // The home never rests (its cups steam), so the clock is driven by hand: waiting for it
        // to go idle would cost minutes a picture.
        for ((name, size) in sizes) {
            val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-pages").toFile()))
            javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري") }
            runDesktopComposeUiTest(size.first * 2, size.second * 2) {
                mainClock.autoAdvance = false
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f)) {
                        TeeraTheme(dark = true) {
                            androidx.compose.foundation.layout.Box(
                                androidx.compose.ui.Modifier.fillMaxSize().testTag("screen"),
                            ) { TeeraApp(sound = null, viewModel = model) }
                        }
                    }
                }
                mainClock.advanceTimeBy(1500)
                shot("pages-$name-1-home")
                for ((tab, n) in listOf("QUESTS" to 2, "LEAGUE" to 3, "SHOP" to 4)) {
                    onNodeWithTag("tab:$tab").performClick(); mainClock.advanceTimeBy(900)
                    shot("pages-$name-$n-${tab.lowercase()}")
                }
            }
            model.close()
        }
    }

    /**
     * The home and its tabs as Ali's Realme shows them: 1183x2576 at its display size (356x776dp)
     * less the phone's own bars (status 40, buttons 46), signed in with dinars and the day's missions in hand.
     * gradlew :desktop:test --tests '*ScreensRender.asAli*' -Pteera.screens=<dir>
     */
    @Test
    fun asAli() {
        if (out == null) return
        val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-ali").toFile()))
        javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري") }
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
        javax.swing.SwingUtilities.invokeAndWait { flow.value = flow.value.copy(dinars = 1250, progress = progress) }
        runDesktopComposeUiTest(356 * 2, 690 * 2) {
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                    TeeraTheme(dark = true) {
                        androidx.compose.foundation.layout.Box(
                            androidx.compose.ui.Modifier.fillMaxSize().testTag("screen"),
                        ) { TeeraApp(sound = null, viewModel = model) }
                    }
                }
            }
            mainClock.advanceTimeBy(1500)
            shot("ali-1-home")
            for ((tab, n) in listOf("QUESTS" to 2, "LEAGUE" to 3, "SHOP" to 4)) {
                onNodeWithTag("tab:$tab").performClick()
                // A phone has no mouse resting on the tab: move it off, as a finger lifts.
                onNodeWithTag("screen").performMouseInput { moveTo(androidx.compose.ui.geometry.Offset(1f, 1f)) }
                mainClock.advanceTimeBy(900)
                javax.swing.SwingUtilities.invokeAndWait { flow.value = flow.value.copy(dinars = 1250, progress = progress) }
                mainClock.advanceTimeBy(600)
                shot("ali-$n-${tab.lowercase()}")
            }
        }
        model.close()
    }

    /**
     * Item 9: the missions and league pages while the server has not answered, then 40 s on
     * («السيرفر ما رد بعد» and «حاول مرة ثانية»), on every size.
     * gradlew :desktop:test --tests '*ScreensRender.waiting*' -Pteera.screens=<dir>
     */
    @Test
    fun waiting() {
        if (out == null) return
        val sizes = listOf(
            "realme-1080x2400" to (360 to 800), "samsung-s24" to (360 to 780), "xiaomi-redmi" to (393 to 873),
            "fold-folded" to (373 to 840), "fold-unfolded" to (841 to 720), "iphone-se" to (375 to 667),
            "iphone-15" to (393 to 852), "iphone-pro-max" to (430 to 932), "ipad" to (820 to 1180),
            "windows-1366x768" to (1366 to 768), "small-320x568" to (320 to 568), "ali-realme" to (356 to 690),
        )
        for ((name, size) in sizes) {
            val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-wait").toFile()))
            javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري") }
            runDesktopComposeUiTest(size.first * 2, size.second * 2) {
                mainClock.autoAdvance = false
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                        TeeraTheme(dark = true) {
                            androidx.compose.foundation.layout.Box(
                                androidx.compose.ui.Modifier.fillMaxSize().testTag("screen"),
                            ) { TeeraApp(sound = null, viewModel = model) }
                        }
                    }
                }
                mainClock.advanceTimeBy(1500)
                onNodeWithTag("tab:QUESTS").performClick()
                onNodeWithTag("screen").performMouseInput { moveTo(androidx.compose.ui.geometry.Offset(1f, 1f)) }
                mainClock.advanceTimeBy(900)
                shot("wait-$name-1-quests")
                mainClock.advanceTimeBy(41_000)
                shot("wait-$name-2-quests-late")
                onNodeWithTag("tab:LEAGUE").performClick()
                onNodeWithTag("screen").performMouseInput { moveTo(androidx.compose.ui.geometry.Offset(1f, 1f)) }
                mainClock.advanceTimeBy(41_900)
                shot("wait-$name-3-league-late")
            }
            model.close()
        }
    }

    /**
     * Item 9: the admin page's switches for missions, league, stars road and season pass, on
     * every size: the bottom bar with the league off, and with the missions' tab gone (all three
     * of its parts off); the missions page with the day's missions off, and with the road and pass off.
     * gradlew :desktop:test --tests '*ScreensRender.switches*' -Pteera.screens=<dir>
     */
    @Test
    fun switches() {
        if (out == null) return
        val sizes = listOf(
            "realme-1080x2400" to (360 to 800), "samsung-s24" to (360 to 780), "xiaomi-redmi" to (393 to 873),
            "fold-folded" to (373 to 840), "fold-unfolded" to (841 to 720), "iphone-se" to (375 to 667),
            "iphone-15" to (393 to 852), "iphone-pro-max" to (430 to 932), "ipad" to (820 to 1180),
            "windows-1366x768" to (1366 to 768), "small-320x568" to (320 to 568), "ali-realme" to (356 to 690),
        )
        val progress = com.teera.core.ProgressView(
            missions = listOf(
                com.teera.core.MissionView("m1", "العب 3 جيمات ويا البوتات", 3, 3, 30, false),
                com.teera.core.MissionView("m2", "اربح مباراة ويا ناس", 0, 1, 60, false),
                com.teera.core.MissionView("m3", "طيّرها مرة وحدة", 0, 1, 50, false),
            ),
            weekDone = 5, chestDinars = 400, freezes = 1, adsLeft = 4, adDinars = 100, stars = 18,
            road = com.teera.core.DEFAULT_ROAD.map { com.teera.core.StepView(it.at, it.text, false) },
            season = "شتاء 2026", seasonEnds = System.currentTimeMillis() + 40 * 86_400_000L, seasonXp = 120,
            pass = com.teera.core.DEFAULT_PASS.map { com.teera.core.StepView(it.at, it.text, false) },
        )
        val cases = listOf(
            Triple("1-bar-league-off", com.teera.core.Features(league = false), null),
            Triple("2-bar-missions-tab-off", com.teera.core.Features(missions = false, road = false, pass = false), null),
            Triple("3-page-missions-off", com.teera.core.Features(missions = false), "QUESTS"),
            Triple("4-page-road-pass-off", com.teera.core.Features(road = false, pass = false), "QUESTS"),
        )
        try {
            for ((name, size) in sizes) for ((case, features, tab) in cases) {
                com.teera.app.ui.HouseAdsNow.features = features
                val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-switch").toFile()))
                javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري") }
                val field = GameViewModel::class.java.getDeclaredField("_state").apply { isAccessible = true }
                @Suppress("UNCHECKED_CAST")
                val flow = field.get(model) as kotlinx.coroutines.flow.MutableStateFlow<UiState>
                javax.swing.SwingUtilities.invokeAndWait { flow.value = flow.value.copy(dinars = 1250, progress = progress) }
                runDesktopComposeUiTest(size.first * 2, size.second * 2) {
                    mainClock.autoAdvance = false
                    setContent {
                        CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                            TeeraTheme(dark = true) {
                                androidx.compose.foundation.layout.Box(
                                    androidx.compose.ui.Modifier.fillMaxSize().testTag("screen"),
                                ) { TeeraApp(sound = null, viewModel = model) }
                            }
                        }
                    }
                    mainClock.advanceTimeBy(1500)
                    if (tab != null) {
                        onNodeWithTag("tab:$tab").performClick()
                        onNodeWithTag("screen").performMouseInput { moveTo(androidx.compose.ui.geometry.Offset(1f, 1f)) }
                        mainClock.advanceTimeBy(900)
                        javax.swing.SwingUtilities.invokeAndWait { flow.value = flow.value.copy(dinars = 1250, progress = progress) }
                        mainClock.advanceTimeBy(600)
                    }
                    shot("switch-$name-$case")
                }
                model.close()
            }
        } finally {
            com.teera.app.ui.HouseAdsNow.features = com.teera.core.Features()
        }
    }

    @Test
    fun screens() {
        if (out == null) return
        var botView: com.teera.core.PlayerView? = null
        render("phone", 390, 852) { model ->
            shot("home")
            onNodeWithTag("playFriends").performClick(); pass(300)
            shot("friends")
            onNodeWithTag("back").performClick(); pass(200)
            onNodeWithTag("tab:QUESTS").performClick(); pass(200)
            shot("soon")
            onNodeWithTag("tab:HOME").performClick(); pass(200)
            onAllNodesWithText("القوانين").onFirst().performClick(); pass(400)
            shot("rules")
            onAllNodesWithTag("page-next").onFirst().performClick(); pass(500)
            shot("rules-2")
            onAllNodesWithContentDescription("رجوع").onFirst().performClick(); pass(300)
            onNodeWithTag("playBots").performClick(); pass(200)
            onNodeWithTag("level-NORMAL").performClick()
            repeat(80) {
                val view = model.state.value.view
                if (view != null && view.phase == Phase.IN_PLAY && view.board.size >= 3) return@repeat
                pass(250)
            }
            pass(800)
            shot("table")
            botView = model.state.value.view
        }
        // A table of people (long names, someone talking, the tray in full), and the same
        // table seen by a watcher: drawn straight from a view of the bots' game.
        val base = botView ?: return
        val long = listOf("عبدالرحمن الكبيسي البغدادي", "مصطفى", "أبو حيدر الحلاوي من الحلة", "زهراء")
        val people = base.copy(
            seats = base.seats.map { it.copy(name = long[it.seat], isBot = false, micOn = it.seat % 2 == 0) },
            spectators = listOf(
                com.teera.core.Seat(4, "w1", "سجاد"), com.teera.core.Seat(5, "w2", "نور"), com.teera.core.Seat(6, "w3", "كرار"),
            ),
        )
        fun table(name: String, view: com.teera.core.PlayerView) = runDesktopComposeUiTest(390 * 2, 852 * 2) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f)) {
                    TeeraTheme(dark = true) {
                        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().testTag("screen")) {
                            com.teera.app.ui.TableScreen(
                                view = view, onMove = {}, onNextGame = {}, onLeave = {},
                                talk = com.teera.app.ui.Talk(micOn = true, talking = true, speaking = setOf((view.yourSeat + 2) % 4)),
                                chat = emptyList(), onChat = {}, myId = "me",
                                onReport = { _, _, _, _, _ -> },
                            )
                        }
                    }
                }
            }
            pass(1200)
            shot(name)
        }
        table("table-people", people)
        table("spectator", people.copy(spectating = true, hand = emptyList()))
        render("small", 360, 640) { shot("home-small") }
        render("large", 430, 932) { shot("home-large") }
    }

    /** The winter look, into a folder of its own: ...\3.0\winter. */
    @Test
    fun winter() {
        val base = out ?: return
        val dir = File(base, "winter").apply { mkdirs() }
        fun DesktopComposeUiTest.snap(name: String) {
            ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(dir, "$name.png"))
        }
        var botView: com.teera.core.PlayerView? = null
        val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-winter").toFile()))
        javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري") }
        runDesktopComposeUiTest(390 * 2, 852 * 2) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f)) {
                    TeeraTheme(dark = true) {
                        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().testTag("screen")) {
                            TeeraApp(sound = null, viewModel = model)
                        }
                    }
                }
            }
            pass(600)
            onNodeWithTag("theme").performClick(); pass(400)
            snap("theme-picker")
            // Opened already (its ad is shown in ads()): here it is only put on.
            javax.swing.SwingUtilities.invokeAndWait {
                com.teera.app.ui.theme.Looks.opened = com.teera.app.ui.theme.Looks.opened + com.teera.app.ui.theme.Skin.WINTER
            }
            pass(200)
            onNodeWithTag("use-WINTER").performClick(); pass(400)
            snap("theme-picker-winter-on")
            onNodeWithTag("themeClose").performClick(); pass(400)
            snap("home")
            onNodeWithTag("event").performClick(); pass(400)
            snap("event")
            onNodeWithTag("back").performClick(); pass(300)
            onNodeWithTag("playBots").performClick(); pass(200)
            onNodeWithTag("level-NORMAL").performClick()
            repeat(80) {
                val view = model.state.value.view
                if (view != null && view.phase == Phase.IN_PLAY && view.board.size >= 3) return@repeat
                pass(250)
            }
            pass(800)
            snap("table-bots")
            onNodeWithTag("faces").performClick(); pass(400)
            snap("stickers-tray")
            botView = model.state.value.view
        }
        val base0 = botView
        if (base0 != null) {
            val long = listOf("عبدالرحمن الكبيسي البغدادي", "مصطفى", "أبو حيدر الحلاوي من الحلة", "زهراء")
            val people = base0.copy(
                seats = base0.seats.map { it.copy(name = long[it.seat], isBot = false, micOn = it.seat % 2 == 0) },
                spectators = listOf(com.teera.core.Seat(4, "w1", "سجاد"), com.teera.core.Seat(5, "w2", "نور")),
            )
            listOf("table" to people, "spectator" to people.copy(spectating = true, hand = emptyList())).forEach { (name, view) ->
                runDesktopComposeUiTest(390 * 2, 852 * 2) {
                    setContent {
                        CompositionLocalProvider(LocalDensity provides Density(2f)) {
                            TeeraTheme(dark = true) {
                                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().testTag("screen")) {
                                    com.teera.app.ui.TableScreen(
                                        view = view, onMove = {}, onNextGame = {}, onLeave = {},
                                        talk = com.teera.app.ui.Talk(micOn = true, talking = true, speaking = setOf((view.yourSeat + 2) % 4)),
                                        chat = emptyList(), onChat = {}, myId = "me",
                                        onReport = { _, _, _, _, _ -> },
                                        emotes = listOf(com.teera.app.ShownEmote((view.yourSeat + 1) % 4, com.teera.core.Emote.STK_SNOWMAN, 1, null)),
                                    )
                                }
                            }
                        }
                    }
                    pass(900)
                    snap(name)
                }
            }
        }
        model.close()
        com.teera.app.ui.theme.Looks.skin = com.teera.app.ui.theme.Skin.CLASSIC
        com.teera.app.ui.theme.Looks.opened = setOf(com.teera.app.ui.theme.Skin.CLASSIC)
    }

    /** Ads, unlocks, the store and inviting friends: into ...\\3.0\\ads. */
    @Test
    fun ads() {
        val base = out ?: return
        val dir = File(base, "ads").apply { mkdirs() }
        fun DesktopComposeUiTest.snap(name: String) {
            ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(dir, "$name.png"))
        }
        val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-ads").toFile()))
        javax.swing.SwingUtilities.invokeAndWait {
            model.setName("علي البصري")
            model.hearForTest(com.teera.core.ServerMessage.Config(com.teera.core.AppConfig(purchasesOn = true)))
            model.hearForTest(com.teera.core.ServerMessage.Wallet(1250))
        }
        runDesktopComposeUiTest(390 * 2, 852 * 2) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f)) {
                    TeeraTheme(dark = true) {
                        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().testTag("screen")) {
                            TeeraApp(sound = null, viewModel = model)
                        }
                    }
                }
            }
            pass(600)
            // The look opens with an ad: with Google's ads off, the game's own, watched to the end.
            onNodeWithTag("theme").performClick(); pass(400)
            onNodeWithTag("use-WINTER").performClick(); pass(1200)
            snap("unlock-house-ad")
            // The test's clock runs the ad to its end: the reward opens the look.
            onNodeWithTag("ad-reward").performClick(); pass(400)
            check(com.teera.app.ui.theme.Looks.skin == com.teera.app.ui.theme.Skin.WINTER) { "the ad's reward opened winter" }
            // Set to open with dinars from the admin page.
            javax.swing.SwingUtilities.invokeAndWait {
                com.teera.app.ui.theme.Looks.skin = com.teera.app.ui.theme.Skin.CLASSIC
                com.teera.app.ui.theme.Looks.opened = setOf(com.teera.app.ui.theme.Skin.CLASSIC)
                model.hearForTest(com.teera.core.ServerMessage.Config(com.teera.core.AppConfig(purchasesOn = true, unlock = mapOf("WINTER" to com.teera.core.UnlockMode.DINAR), price = mapOf("WINTER" to 800))))
            }
            pass(400)
            onNodeWithTag("theme").performClick(); pass(400)
            snap("theme-picker-dinars")
            onNodeWithTag("themeClose").performClick(); pass(300)
            javax.swing.SwingUtilities.invokeAndWait { model.hearForTest(com.teera.core.ServerMessage.Wallet(1450, note = "صديقك لعب أول لعبة! أخذت 200 دينار 🎉")) }
            pass(400)
            snap("home-wallet-note")
            onAllNodesWithText("المتجر").onFirst().performClick(); pass(400)
            snap("shop")
            onAllNodesWithText("الرئيسية").onFirst().performClick(); pass(300)
            onNodeWithTag("playFriends").performClick(); pass(400)
            snap("friends-invite-button")
            onNodeWithTag("invite").performClick(); pass(400)
            javax.swing.SwingUtilities.invokeAndWait { model.hearForTest(com.teera.core.ServerMessage.InviteAnswer(true, "تمام! من تلعب أول لعبة، صديقك ياخذ هديته")) }
            pass(300)
            snap("invite")
        }
        model.close()
        com.teera.app.ui.theme.Looks.skin = com.teera.app.ui.theme.Skin.CLASSIC
        com.teera.app.ui.theme.Looks.opened = setOf(com.teera.app.ui.theme.Skin.CLASSIC)
    }
}
