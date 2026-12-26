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
import com.teera.core.DEFAULT_PASS
import com.teera.core.DEFAULT_ROAD
import com.teera.core.ProgressView
import com.teera.core.SeasonGoal
import com.teera.core.ServerMessage
import com.teera.core.StepView
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Item 6: the winter page with «تذكرة الموسم» (sixteen stops, each with its goal, prize and bar,
 * «شلون؟» explaining it) and the missions page's stars road (explained) and ticket, on every
 * size and with big text. A player part way: 7 games, 3 wins, 2 days, 34 stars.
 * gradlew :desktop:test --tests '*SeasonRender*' -Pteera.screens=<dir>
 */
@OptIn(ExperimentalTestApi::class)
class SeasonRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private val sizes = listOf(
        "ali-realme" to Triple(356, 690, 1f), "realme-1080x2400" to Triple(360, 800, 1f), "samsung-s24" to Triple(360, 780, 1f),
        "xiaomi-redmi" to Triple(393, 873, 1f), "fold-folded" to Triple(373, 840, 1f), "fold-unfolded" to Triple(841, 720, 1f),
        "iphone-se" to Triple(375, 667, 1f), "iphone-15" to Triple(393, 852, 1f), "iphone-pro-max" to Triple(430, 932, 1f),
        "ipad" to Triple(820, 1180, 1f), "windows-1366x768" to Triple(1366, 768, 1f), "web-1280x800" to Triple(1280, 800, 1f),
        "small-320x568" to Triple(320, 568, 1f), "realme-big-text" to Triple(356, 690, 1.3f), "small-big-text" to Triple(320, 568, 1.3f),
    )

    private val played = 7
    private val won = 3
    private val days = 2
    private val stars = 34

    private fun have(goal: String): Int = when (goal) {
        SeasonGoal.PLAY -> played; SeasonGoal.WIN -> won; SeasonGoal.PEOPLE -> 1; SeasonGoal.DAYS -> days
        SeasonGoal.TAIRA -> 1; SeasonGoal.NIGHT -> 0; else -> 180
    }

    private val ticket = ProgressView(
        missions = listOf(
            com.teera.core.MissionView("m1", "العب 3 جيمات ويا البوتات", 3, 3, 30, false),
            com.teera.core.MissionView("m2", "اربح مباراة ويا ناس", 0, 1, 60, false),
            com.teera.core.MissionView("m3", "طيّرها مرة وحدة", 0, 1, 50, false),
        ),
        weekDone = 5, chestDinars = 400, freezes = 1, adsLeft = 6, adDinars = 100, adsAtThisPay = 6, adThenDinars = 50,
        stars = stars,
        road = DEFAULT_ROAD.mapIndexed { i, s -> StepView(s.at, s.text, claimed = i == 0, have = stars, words = "${s.at} ⭐", dinars = s.dinars, item = s.item) },
        season = "شتاء 2026", seasonEnds = WinterSeason.ENDS, seasonXp = 180,
        // The first two taken, the next ones reached or on their way.
        pass = DEFAULT_PASS.mapIndexed { i, s ->
            StepView(s.at, s.text, claimed = i < 2, goal = s.goal, have = have(s.goal), words = SeasonGoal.words(s.goal, s.at), dinars = s.dinars, item = s.item)
        },
        starsWin = 10, starsLoss = 2, starsBot = listOf(1, 2, 3),
        seasonStarts = WinterSeason.STARTS, seasonPlayed = played, seasonWon = won, seasonDays = days, nightName = "ليلة راس السنة",
        league = com.teera.core.LeagueView(tier = 1, xp = 140, rank = 4),
    )

    private fun DesktopComposeUiTest.shot(name: String) {
        ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
    }

    private fun DesktopComposeUiTest.frames(n: Int = 30) = repeat(n) { mainClock.advanceTimeBy(50); Thread.sleep(10) }

    /** Nothing of the stops may sit under the play button (Ali's 320 phone, 26 Dec). */
    private fun DesktopComposeUiTest.clearOfButton(name: String) {
        val button = onNodeWithTag("eventPlay").fetchSemanticsNode().boundsInRoot
        // The switcher under the stops is the lowest thing of the road: it must end above the button.
        val dots = onAllNodesWithTag("pages", useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }
        // Drawn whole: the switcher's row is 40 tall (a squeezed one shows only its middle).
        assertTrue(dots.any { it.height >= 39f * 2f }, "$name: the switcher is squeezed or not drawn")
        dots.forEach { assertTrue(it.bottom <= button.top + 1f, "$name: the switcher reaches under the play button (${it.bottom} > ${button.top})") }
        // And the stops end above the switcher.
        val dotsTop = dots.filter { it.height > 0f }.minOf { it.top }
        (1..6).flatMap { onAllNodesWithTag("stop-$it", useUnmergedTree = true).fetchSemanticsNodes() }.filter { it.layoutInfo.isPlaced && it.boundsInRoot.width > 0f }
            .forEach { assertTrue(it.boundsInRoot.bottom <= dotsTop + 1f, "$name: a stop runs into the switcher (${it.boundsInRoot.bottom} > $dotsTop)") }
        val top = onNodeWithTag("ticketCount", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val stops = onAllNodesWithTag("stop-1", useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot } +
            onAllNodesWithTag("stop-4", useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }
        stops.filter { it.width > 0f }.forEach { assertTrue(it.top >= top.bottom - 1f, "$name: a stop rides up over the heading") }
    }

    @Test
    fun winter() {
        if (out == null) return
        for ((name, size) in sizes) {
            val (w, h, font) = size
            for (explain in listOf(false, true)) {
                if (explain && name !in setOf("ali-realme", "small-320x568", "windows-1366x768", "iphone-15", "realme-big-text", "small-big-text", "fold-unfolded")) continue
                runDesktopComposeUiTest(w * 2, h * 2) {
                    mainClock.autoAdvance = false
                    setContent {
                        CompositionLocalProvider(LocalDensity provides Density(2f, font)) {
                            TeeraTheme(dark = true) {
                                Box(Modifier.fillMaxSize().testTag("screen")) {
                                    com.teera.app.ui.WinterEventPage(
                                        SeasonProgress(played, won, false), onBack = {}, onPlay = {}, ticket = ticket, explainFirst = explain,
                                    )
                                }
                            }
                        }
                    }
                    mainClock.advanceTimeBy(1500)
                    if (explain) {
                        val button = onNodeWithTag("eventPlay").fetchSemanticsNode().boundsInRoot
                        onAllNodesWithTag("how-line", useUnmergedTree = true).fetchSemanticsNodes().forEach {
                            assertTrue(it.boundsInRoot.bottom <= button.top + 1f, "$name: a line of «شلون؟» runs under the play button")
                        }
                        shot("winter-$name-3-how"); return@runDesktopComposeUiTest
                    }
                    clearOfButton(name)
                    shot("winter-$name-1-ticket")
                    // The next page of stops, through the switcher.
                    val next = onAllNodesWithTag("page-next")
                    if (next.fetchSemanticsNodes().isNotEmpty()) {
                        next[0].performClick(); frames()
                        shot("winter-$name-2-next")
                    }
                }
            }
        }
    }

    /** The missions page, every page of it, to see the stars explained, the road and the ticket. */
    @Test
    fun missions() {
        if (out == null) return
        for ((name, size) in sizes) {
            if (name !in setOf("ali-realme", "small-320x568", "iphone-15", "fold-unfolded", "ipad", "windows-1366x768", "realme-big-text", "small-big-text")) continue
            val (w, h, font) = size
            val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-season").toFile()))
            javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري") }
            val field = GameViewModel::class.java.getDeclaredField("_state").apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val flow = field.get(model) as kotlinx.coroutines.flow.MutableStateFlow<UiState>
            val daily = ServerMessage.Daily(streak = 5, cups = 2, best = 12)
            fun put() = javax.swing.SwingUtilities.invokeAndWait {
                flow.value = flow.value.copy(dinars = 1250, progress = ticket, streak = daily.streak, dayKept = daily, daily = null)
            }
            put()
            runDesktopComposeUiTest(w * 2, h * 2) {
                mainClock.autoAdvance = false
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f, font)) {
                        TeeraTheme(dark = true) {
                            Box(Modifier.fillMaxSize().testTag("screen")) { TeeraApp(sound = null, viewModel = model) }
                        }
                    }
                }
                mainClock.advanceTimeBy(1500)
                put(); mainClock.advanceTimeBy(300)
                onNodeWithTag("daily-badge").performClick()
                onNodeWithTag("screen").performMouseInput { moveTo(androidx.compose.ui.geometry.Offset(1f, 1f)) }
                mainClock.advanceTimeBy(900)
                put(); mainClock.advanceTimeBy(600)
                var n = 1
                while (n < 9) {
                    val here = onAllNodesWithTag("starsHow", useUnmergedTree = true).fetchSemanticsNodes().any { it.layoutInfo.isPlaced } ||
                        onAllNodesWithTag("pass", useUnmergedTree = true).fetchSemanticsNodes().any { it.layoutInfo.isPlaced } ||
                        onAllNodesWithTag("road", useUnmergedTree = true).fetchSemanticsNodes().any { it.layoutInfo.isPlaced }
                    if (here || n == 1) shot("missions-$name-page$n")
                    val next = onAllNodesWithTag("page-next")
                    if (next.fetchSemanticsNodes().isEmpty()) break
                    next[0].performClick(); frames()
                    n++
                }
            }
            model.close()
        }
    }

    /**
     * The home page: the stars beside the dinars (stacked on a narrow phone) and the season's
     * banner with «🎁 N» for the ticket's prizes waiting. Every size; the name keeps its room.
     */
    @Test
    fun home() {
        if (out == null) return
        for ((name, size) in sizes) {
            val (w, h, font) = size
            val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-home").toFile()))
            javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري") }
            val field = GameViewModel::class.java.getDeclaredField("_state").apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val flow = field.get(model) as kotlinx.coroutines.flow.MutableStateFlow<UiState>
            val daily = ServerMessage.Daily(streak = 5, cups = 2, best = 12)
            fun put() = javax.swing.SwingUtilities.invokeAndWait {
                flow.value = flow.value.copy(dinars = 12500, progress = ticket, streak = daily.streak, dayKept = daily, daily = null)
            }
            put()
            runDesktopComposeUiTest(w * 2, h * 2) {
                mainClock.autoAdvance = false
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f, font)) {
                        TeeraTheme(dark = true) {
                            Box(Modifier.fillMaxSize().testTag("screen")) { TeeraApp(sound = null, viewModel = model) }
                        }
                    }
                }
                mainClock.advanceTimeBy(1500)
                put(); mainClock.advanceTimeBy(900)
                shot("home-$name")
                val star = onAllNodesWithTag("stars", useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }
                assertTrue(star.any { it.width > 0f }, "$name: no stars beside the dinars")
                val screen = onNodeWithTag("screen").fetchSemanticsNode().boundsInRoot
                star.forEach { assertTrue(it.left >= screen.left - 1f && it.right <= screen.right + 1f, "$name: the stars run off the screen") }
                val badge = onAllNodesWithTag("eventBadge", useUnmergedTree = true).fetchSemanticsNodes()
                if (badge.isNotEmpty()) assertTrue(badge.any { it.config.toString().contains("🎁") }, "$name: the waiting prizes are not on the banner")
            }
            model.close()
        }
    }
}
