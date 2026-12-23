package com.teera.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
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
 * Item 11: the ad card on the missions and store pages in each of its states (the full reward
 * with smaller ones after it, a smaller step, the last step, the day's used up) on every size,
 * and the game's own ad watched to its end with the reward's words after it.
 * gradlew :desktop:test --tests '*AdRewardRender*' -Pteera.screens=<dir>
 */
@OptIn(ExperimentalTestApi::class)
class AdRewardRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private fun DesktopComposeUiTest.shot(name: String) {
        ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
    }

    /** -Pteera.size=a,b: only these sizes (to finish a run that was cut short). */
    private val only = System.getProperty("teera.size")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()

    private val sizes get() = allSizes.filter { only.isEmpty() || it.first in only }

    private val allSizes = listOf(
        "ali-realme" to Triple(356, 690, 1f), "realme-1080x2400" to Triple(360, 800, 1f), "samsung-s24" to Triple(360, 780, 1f),
        "xiaomi-redmi" to Triple(393, 873, 1f), "fold-folded" to Triple(373, 840, 1f), "fold-unfolded" to Triple(841, 720, 1f),
        "iphone-se" to Triple(375, 667, 1f), "iphone-15" to Triple(393, 852, 1f), "iphone-pro-max" to Triple(430, 932, 1f),
        "ipad" to Triple(820, 1180, 1f), "windows-1366x768" to Triple(1366, 768, 1f), "small-320x568" to Triple(320, 568, 1f),
        "realme-big-text" to Triple(356, 690, 1.3f),
    )

    private fun view(left: Int, pays: Int, here: Int, then: Int) = ProgressView(
        missions = listOf(
            com.teera.core.MissionView("m1", "العب 3 جيمات", 3, 3, 50, false),
            com.teera.core.MissionView("m2", "اربح جيم ويا ناس", 0, 1, 80, false),
            com.teera.core.MissionView("m3", "سوّي طيرة", 1, 2, 100, false),
        ),
        weekDone = 5, chestDinars = 300, freezes = 1, stars = 18,
        adsLeft = left, adDinars = pays, adsAtThisPay = here, adThenDinars = then,
    )

    private val states = listOf(
        "a-full" to view(14, 100, 6, 50),
        "b-step50" to view(5, 50, 1, 25),
        "c-last25" to view(4, 25, 4, 0),
        "d-done" to view(0, 0, 0, 0),
    )

    private fun inSight(node: androidx.compose.ui.semantics.SemanticsNode, screen: androidx.compose.ui.geometry.Rect): Boolean {
        val b = node.boundsInRoot
        return node.layoutInfo.isPlaced && b.width > 0f && b.left >= screen.left - 1f && b.right <= screen.right + 1f
    }

    /** The ad card is on the page in sight (a pager keeps the pages beside it laid out too, off screen). */
    private fun DesktopComposeUiTest.cardShown(): Boolean {
        val screen = onNodeWithTag("screen").fetchSemanticsNode().boundsInRoot
        return onAllNodesWithTag("earn", useUnmergedTree = true).fetchSemanticsNodes().any { inSight(it, screen) }
    }

    private fun DesktopComposeUiTest.untilCard() {
        // The missions page goes in pages on a short screen: from its first page, turn them
        // until the ad card shows.
        repeat(4) {
            val back = onAllNodesWithTag("page-back")
            if (back.fetchSemanticsNodes().isNotEmpty()) { back[0].performClick(); mainClock.advanceTimeBy(700) }
        }
        repeat(4) {
            if (cardShown()) return
            val next = onAllNodesWithTag("page-next")
            if (next.fetchSemanticsNodes().isEmpty()) return
            next[0].performClick(); mainClock.advanceTimeBy(700)
        }
    }

    @Test
    fun cards() {
        if (out == null) return
        for ((name, size) in sizes) {
            val (w, h, font) = size
            val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-ads").toFile()))
            javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري"); model.hearForTest(ServerMessage.Wallet(1250)) }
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
                for ((state, v) in states) {
                    // The store shows the same card: once, in its first state.
                    for ((tab, n) in listOf("QUESTS" to 1, "SHOP" to 2).filter { it.first == "QUESTS" || state == "a-full" }) {
                        // A run cut short goes on from where it stopped.
                        if (File(out!!, "$name-$state-$n-${tab.lowercase()}.png").exists()) continue
                        onNodeWithTag("tab:$tab").performClick()
                        onNodeWithTag("screen").performMouseInput { moveTo(androidx.compose.ui.geometry.Offset(1f, 1f)) }
                        mainClock.advanceTimeBy(900)
                        javax.swing.SwingUtilities.invokeAndWait { model.hearForTest(ServerMessage.Progress(v)); model.walletNoteSeen() }
                        mainClock.advanceTimeBy(600)
                        if (tab == "QUESTS") untilCard()
                        shot("$name-$state-$n-${tab.lowercase()}")
                        onNodeWithTag("tab:HOME").performClick(); mainClock.advanceTimeBy(600)
                    }
                }
            }
            model.close()
        }
    }

    /** The game's own ad from the store's card: watched to its end, the reward, the words after it. */
    @Test
    fun watch() {
        if (out == null) return
        for ((name, size) in sizes.filter { it.first in setOf("ali-realme", "windows-1366x768") }) {
            val (w, h, font) = size
            val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-watch").toFile()))
            javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري"); model.hearForTest(ServerMessage.Wallet(1250)) }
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
                onNodeWithTag("tab:SHOP").performClick(); mainClock.advanceTimeBy(900)
                javax.swing.SwingUtilities.invokeAndWait { model.hearForTest(ServerMessage.Progress(states[0].second)) }
                mainClock.advanceTimeBy(600)
                val screen = onNodeWithTag("screen").fetchSemanticsNode().boundsInRoot
                val earn = onAllNodesWithTag("earn-ad", useUnmergedTree = true)
                val at = earn.fetchSemanticsNodes().indexOfFirst { inSight(it, screen) }.coerceAtLeast(0)
                earn[at].performClick(); mainClock.advanceTimeBy(2000)
                shot("$name-w1-ad-playing")
                // The ad runs to its end (its pictures, or the wait when they never come).
                // Its clock is the real one, so real time passes beside the test clock.
                for (i in 0 until 120) {
                    if (onAllNodesWithTag("ad-reward").fetchSemanticsNodes().isNotEmpty()) break
                    Thread.sleep(500); mainClock.advanceTimeBy(500)
                }
                shot("$name-w2-ad-reward-button")
                onNodeWithTag("ad-reward").performClick(); mainClock.advanceTimeBy(300)
                // The server's answer, as it sends it after the reward (AdRewardOnlineTest checks the words).
                javax.swing.SwingUtilities.invokeAndWait {
                    model.hearForTest(ServerMessage.Progress(view(13, 100, 5, 50), note = "أخذت 100 دينار 🪙"))
                    model.hearForTest(ServerMessage.Wallet(1350))
                }
                mainClock.advanceTimeBy(800)
                shot("$name-w3-reward-note")
                javax.swing.SwingUtilities.invokeAndWait {
                    model.hearForTest(ServerMessage.Progress(view(8, 50, 4, 25), note = "أخذت 100 دينار 🪙 · الإعلانات الجاية بـ50"))
                }
                mainClock.advanceTimeBy(800)
                shot("$name-w4-step-note")
            }
            model.close()
        }
    }
}
