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
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.teera.app.ui.DoubleWinNow
import com.teera.app.ui.theme.TeeraTheme
import com.teera.core.GameEnd
import com.teera.core.GameResult
import com.teera.core.Phase
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Item 1, idea 5: «ضاعف ربحك» under a won match's result, at every size (Realme first), and
 * what it says once taken. Only when asked:
 * gradlew :desktop:test --tests '*DoubleWinRender*' -Pteera.screens=D:/Teera/logs/i1x
 */
@OptIn(ExperimentalTestApi::class)
class DoubleWinRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it, "double").apply { mkdirs() } }

    private fun DesktopComposeUiTest.pass(millis: Long) {
        var left = millis
        while (left > 0) { Thread.sleep(minOf(left, 50)); left -= 50; waitForIdle() }
    }

    /** A real table's view from a game against the bots, made a won match with people. */
    private fun wonMatch(): com.teera.core.PlayerView {
        val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-double").toFile()))
        var view: com.teera.core.PlayerView? = null
        runDesktopComposeUiTest(390 * 2, 852 * 2) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f)) {
                    TeeraTheme(dark = true) { TeeraApp(sound = null, viewModel = model) }
                }
            }
            pass(600)
            onNodeWithTag("playBots").performClick(); pass(200)
            onNodeWithTag("level-NORMAL").performClick()
            repeat(80) {
                val v = model.state.value.view
                if (v != null && v.phase == Phase.IN_PLAY && v.board.size >= 1) { view = v; return@repeat }
                pass(250)
            }
            view = view ?: model.state.value.view
        }
        model.close()
        val base = view ?: error("no table")
        val names = listOf("علي البصري", "عبدالرحمن الكبيسي البغدادي", "مصطفى", "أبو حيدر الحلاوي")
        val us = base.yourTeam
        val scored = if (us == 0) listOf(0, 19) else listOf(19, 0)
        val result = GameResult(base.gameNumber, GameEnd.TEERA, base.yourSeat, List(4) { seat -> if (seat == base.yourSeat) 25 else 9 }, scored, (base.yourSeat + 1) % 4)
        return base.copy(
            seats = base.seats.map { it.copy(name = names[(it.seat - base.yourSeat + 4) % 4], isBot = false) },
            phase = Phase.MATCH_OVER,
            losingTeam = 1 - us,
            scores = if (us == 0) listOf(88, 152) else listOf(152, 88),
            lastGame = result,
            history = listOf(result),
            legalMoves = emptyList(),
            actingSeat = null,
        )
    }

    @Test
    fun sizes() {
        val dir = out ?: return
        val view = wonMatch()
        // Width x height in dp: Realme (Ali's), Fold folded and open, small to big iPhones and
        // Androids, an iPad, a tablet on its side, Windows and a big screen.
        val sizes = listOf(
            "realme-356x776" to (356 to 776), "fold-folded-345x883" to (345 to 883), "fold-open-673x841" to (673 to 841),
            "phone-320x568" to (320 to 568), "phone-360x740" to (360 to 740), "iphone-375x667" to (375 to 667),
            "iphone-390x844" to (390 to 844), "android-412x915" to (412 to 915), "iphone-430x932" to (430 to 932),
            "ipad-768x1024" to (768 to 1024), "tablet-1024x768" to (1024 to 768), "windows-1366x768" to (1366 to 768),
            "screen-1920x1080" to (1920 to 1080),
        )
        for ((name, size) in sizes) {
            for (taken in listOf(false, true)) {
                if (taken && size.first !in setOf(320, 356, 390, 1366)) continue
                val scale = if (size.first > 800) 1f else 2f
                runDesktopComposeUiTest((size.first * scale).toInt(), (size.second * scale).toInt()) {
                    DoubleWinNow.dinars = 30
                    DoubleWinNow.said = ""
                    setContent {
                        CompositionLocalProvider(LocalDensity provides Density(scale)) {
                            TeeraTheme(dark = true) {
                                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().testTag("screen")) {
                                    com.teera.app.ui.TableScreen(
                                        view = view, onMove = {}, onNextGame = {}, onLeave = {},
                                        talk = com.teera.app.ui.Talk(),
                                        chat = emptyList(), onChat = {}, myId = "me",
                                        onReport = { _, _, _, _, _ -> },
                                    )
                                }
                            }
                        }
                    }
                    // The table has endless little animations, so the test's own clock is moved
                    // on by hand: waiting for it to go idle would wait seconds every frame.
                    mainClock.autoAdvance = false
                    repeat(30) { mainClock.advanceTimeBy(100) }
                    assertTrue(onAllNodesWithTag("double-win").fetchSemanticsNodes().isNotEmpty(), "the card shows at $name")
                    if (taken) { DoubleWinNow.said = "تضاعف ربحك: +30 دينار 🪙"; repeat(5) { mainClock.advanceTimeBy(100) } }
                    ImageIO.write(captureToImage().toAwtImage(), "png", File(dir, name + (if (taken) "-taken" else "") + ".png"))
                }
            }
        }
        DoubleWinNow.dinars = 0
    }
}
