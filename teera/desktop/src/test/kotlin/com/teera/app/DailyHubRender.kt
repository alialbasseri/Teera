package com.teera.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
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
import com.teera.core.ProgressView
import com.teera.core.ServerMessage
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Item 8: the run of days back under the cup on the home, and the day's login first on the
 * missions page with the rest (missions, chest, ad, freezes, league, road, pass), on every size,
 * at three points of the week (day 1, day 5, the cup's day 7), each page of the missions page.
 * gradlew :desktop:test --tests '*DailyHubRender*' -Pteera.screens=<dir> [-Pteera.size=a,b]
 */
@OptIn(ExperimentalTestApi::class)
class DailyHubRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private fun DesktopComposeUiTest.shot(name: String) {
        ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
    }

    private val only = System.getProperty("teera.size")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()

    private val allSizes = listOf(
        "ali-realme" to Triple(356, 690, 1f), "realme-1080x2400" to Triple(360, 800, 1f), "samsung-s24" to Triple(360, 780, 1f),
        "xiaomi-redmi" to Triple(393, 873, 1f), "fold-folded" to Triple(373, 840, 1f), "fold-unfolded" to Triple(841, 720, 1f),
        "iphone-se" to Triple(375, 667, 1f), "iphone-15" to Triple(393, 852, 1f), "iphone-pro-max" to Triple(430, 932, 1f),
        "ipad" to Triple(820, 1180, 1f), "windows-1366x768" to Triple(1366, 768, 1f), "small-320x568" to Triple(320, 568, 1f),
        "realme-big-text" to Triple(356, 690, 1.3f),
    )

    private val progress = ProgressView(
        missions = listOf(
            com.teera.core.MissionView("m1", "العب 3 جيمات ويا البوتات", 3, 3, 30, false),
            com.teera.core.MissionView("m2", "اربح مباراة ويا ناس", 0, 1, 60, false),
            com.teera.core.MissionView("m3", "طيّرها مرة وحدة", 0, 1, 50, false),
        ),
        weekDone = 5, chestDinars = 400, freezes = 1, adsLeft = 6, adDinars = 100, adsAtThisPay = 6, adThenDinars = 50, stars = 18,
        road = com.teera.core.DEFAULT_ROAD.map { com.teera.core.StepView(it.at, it.text, false) },
        season = "شتاء 2026", seasonEnds = System.currentTimeMillis() + 40 * 86_400_000L, seasonXp = 120,
        pass = com.teera.core.DEFAULT_PASS.map { com.teera.core.StepView(it.at, it.text, false) },
        league = com.teera.core.LeagueView(tier = 1, xp = 140, rank = 4),
    )

    private val days = listOf(
        "day5" to ServerMessage.Daily(streak = 5, cups = 2, best = 12),
        "day7" to ServerMessage.Daily(streak = 14, cups = 2, best = 14),
        "day1" to ServerMessage.Daily(streak = 1, cups = 0, best = 3),
    )

    private fun inSight(tag: String, rule: DesktopComposeUiTest): Boolean = with(rule) {
        val screen = onNodeWithTag("screen").fetchSemanticsNode().boundsInRoot
        onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().any {
            val b = it.boundsInRoot
            it.layoutInfo.isPlaced && b.width > 0f && b.left >= screen.left - 1f && b.right <= screen.right + 1f
        }
    }

    @Test
    fun hub() {
        if (out == null) return
        for ((name, size) in allSizes.filter { only.isEmpty() || it.first in only }) for ((dayName, daily) in days) {
            val (w, h, font) = size
            // Day 5 on every size; the other two points of the week on Ali's Realme and the smallest.
            if (dayName != "day5" && name !in setOf("ali-realme", "small-320x568", "windows-1366x768")) continue
            val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-day").toFile()))
            javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري") }
            val field = GameViewModel::class.java.getDeclaredField("_state").apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val flow = field.get(model) as kotlinx.coroutines.flow.MutableStateFlow<UiState>
            fun put() = javax.swing.SwingUtilities.invokeAndWait {
                flow.value = flow.value.copy(dinars = 1250, progress = progress, streak = daily.streak, dayKept = daily, daily = null)
            }
            put()
            runDesktopComposeUiTest(w * 2, h * 2) {
                mainClock.autoAdvance = false
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f, font)) {
                        TeeraTheme(dark = true) {
                            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().testTag("screen")) {
                                TeeraApp(sound = null, viewModel = model)
                            }
                        }
                    }
                }
                mainClock.advanceTimeBy(1500)
                put(); mainClock.advanceTimeBy(300)
                if (dayName == "day5") shot("hub-$name-1-home")
                // The badge under the cup opens the missions page, the day's login first.
                onNodeWithTag("daily-badge").performClick()
                onNodeWithTag("screen").performMouseInput { moveTo(androidx.compose.ui.geometry.Offset(1f, 1f)) }
                mainClock.advanceTimeBy(900)
                put(); mainClock.advanceTimeBy(600)
                shot("hub-$name-2-$dayName-page1")
                if (dayName == "day5") {
                    // Every page after it, to see each card whole.
                    var n = 2
                    while (n < 6) {
                        val next = onAllNodesWithTag("page-next")
                        if (next.fetchSemanticsNodes().isEmpty()) break
                        next[0].performClick()
                        // Frame by frame, so the page turn ends before the picture.
                        repeat(30) { mainClock.advanceTimeBy(50); Thread.sleep(10) }
                        shot("hub-$name-2-$dayName-page$n")
                        n++
                    }
                }
            }
            model.close()
        }
    }

    /**
     * The cup's day (every seventh day running): the day's page as it opens, the gift box
     * popping in and shaking, then open on the badge with the coins out.
     * gradlew :desktop:test --tests '*DailyHubRender.cupDay*' -Pteera.screens=<dir>
     */
    @Test
    fun cupDay() {
        if (out == null) return
        val daily = ServerMessage.Daily(streak = 7, cups = 1, newCup = true, best = 7, dinars = 100, tomorrow = 100)
        for ((name, size) in allSizes.filter { (only.isEmpty() || it.first in only) && it.first in setOf("ali-realme", "small-320x568", "iphone-pro-max", "windows-1366x768", "ipad", "realme-big-text") }) {
            val (w, h, font) = size
            val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-cup").toFile()))
            javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري") }
            val field = GameViewModel::class.java.getDeclaredField("_state").apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val flow = field.get(model) as kotlinx.coroutines.flow.MutableStateFlow<UiState>
            runDesktopComposeUiTest(w * 2, h * 2) {
                mainClock.autoAdvance = false
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f, font)) {
                        TeeraTheme(dark = true) {
                            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().testTag("screen")) {
                                TeeraApp(sound = null, viewModel = model)
                            }
                        }
                    }
                }
                mainClock.advanceTimeBy(1500)
                javax.swing.SwingUtilities.invokeAndWait { flow.value = flow.value.copy(dinars = 1250, streak = 7, dayKept = daily, daily = daily) }
                repeat(5) { mainClock.advanceTimeBy(50); Thread.sleep(10) }
                shot("cup-$name-1-box")
                repeat(14) { mainClock.advanceTimeBy(50); Thread.sleep(10) }
                shot("cup-$name-2-shake")
                repeat(40) { mainClock.advanceTimeBy(50); Thread.sleep(10) }
                shot("cup-$name-3-open")
            }
            model.close()
        }
    }
}
