package com.teera.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.teera.app.ui.theme.TeeraTheme
import com.teera.core.LeagueRow
import com.teera.core.LeagueView
import com.teera.core.MissionView
import com.teera.core.ProgressView
import com.teera.core.ServerMessage
import com.teera.core.StepView
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Pictures of the missions, league and store pages, at the Realme's size and a small phone's,
 * only when asked: gradlew :desktop:test --tests '*QuestsRender*' -Dteera.screens=DIR
 */
@OptIn(ExperimentalTestApi::class)
class QuestsRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private fun DesktopComposeUiTest.pass(millis: Long) {
        var left = millis
        while (left > 0) { Thread.sleep(minOf(left, 50)); left -= 50; waitForIdle() }
    }

    private fun DesktopComposeUiTest.shot(name: String) {
        ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
    }

    private val view = ProgressView(
        missions = listOf(
            MissionView("g3", "العب 3 جيمات ويا ناس", 3, 3, 40, false),
            MissionView("w1", "اربح مباراة ويا ناس", 0, 1, 60, false),
            MissionView("b3", "العب 3 جيمات ويا البوتات", 3, 3, 30, true),
        ),
        weekDone = 7, chestNeeds = 12, chestDinars = 400, freezes = 1, freezeMax = 2, freezePrice = 200,
        adsLeft = 6, adDinars = 100, stars = 64,
        road = com.teera.core.DEFAULT_ROAD.map { StepView(it.at, it.text, it.at <= 20) },
        season = "شتاء 2026", seasonEnds = nowMillis() + 30L * 86_400_000, seasonXp = 180,
        pass = com.teera.core.DEFAULT_PASS.map { StepView(it.at, it.text, it.at <= 50) },
        league = LeagueView(
            tier = 1, xp = 240, rank = 4, up = 5, down = 5, endsAt = nowMillis() + 2L * 86_400_000 + 5 * 3_600_000,
            rows = (1..30).map { LeagueRow(if (it == 4) "me" else "p$it", if (it == 4) "علي البصري" else "لاعب $it", "", 600 - it * 18) },
        ),
    )

    private fun render(tag: String, w: Int, h: Int) {
        val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-quests").toFile()))
        javax.swing.SwingUtilities.invokeAndWait {
            model.setName("علي البصري")
            model.hearForTest(ServerMessage.Wallet(730))
            model.hearForTest(ServerMessage.Progress(view))
        }
        runDesktopComposeUiTest(w * 2, h * 2) {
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
            for (tab in listOf("QUESTS", "LEAGUE", "SHOP")) {
                onNodeWithTag("tab:$tab").performClick(); pass(300)
                shot("$tag-$tab")
                if (tab == "QUESTS") {
                    val next = onAllNodesWithTag("page-next"); if (next.fetchSemanticsNodes().isNotEmpty()) { next[0].performClick(); pass(500); shot("$tag-QUESTS-2") }
                }
            }
            onNodeWithTag("tab:HOME").performClick(); pass(300)
            shot("$tag-HOME")
        }
        model.close()
    }

    @Test
    fun pages() {
        if (out == null) return
        when (System.getProperty("teera.size")) {
            "small" -> render("small", 360, 640)
            "big" -> render("big", 430, 932)
            else -> render("realme", 392, 870)
        }
    }
}
