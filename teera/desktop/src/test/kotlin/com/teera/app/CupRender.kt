package com.teera.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.teera.app.ui.theme.TeeraTheme
import com.teera.core.CupPhase
import com.teera.core.CupView
import com.teera.core.ServerMessage
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The home page with «بطولة الأسبوع»'s card, signing up and drawn, at the Realme's size, only
 * when asked: gradlew :desktop:test --tests '*CupRender*' -Dteera.screens=DIR
 */
@OptIn(ExperimentalTestApi::class)
class CupRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private fun DesktopComposeUiTest.pass(millis: Long) {
        var left = millis
        while (left > 0) { Thread.sleep(minOf(left, 50)); left -= 50; waitForIdle() }
    }

    private fun DesktopComposeUiTest.shot(name: String) {
        ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
    }

    // Friday 25 December 2026 at 21:00 in Baghdad.
    private val friday = java.time.ZonedDateTime.of(2026, 12, 25, 21, 0, 0, 0, java.time.ZoneId.of("Asia/Baghdad")).toInstant().toEpochMilli()

    @Test
    fun `the start is said in Baghdad's time`() {
        assertEquals("الجمعة 9 بالليل", com.teera.app.ui.cupStartWords(friday))
        assertEquals("السبت 12 بالليل", com.teera.app.ui.cupStartWords(friday + 3 * 3_600_000L))
        assertEquals("الخميس 6 المسا", com.teera.app.ui.cupStartWords(friday - 27 * 3_600_000L))
    }

    @Test
    fun home() {
        if (out == null) return
        val (w, h) = 392 to 870
        val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-cup").toFile()))
        val open = CupView("W20261225", "بطولة الأسبوع 25/12", CupPhase.OPEN, friday, pairs = 3, waiting = 1, teams = 8, winnerDinars = 500, runnerUpDinars = 200)
        javax.swing.SwingUtilities.invokeAndWait {
            model.setName("علي البصري")
            model.hearForTest(ServerMessage.Wallet(730))
            model.hearForTest(ServerMessage.Cup(open))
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
            shot("cup-open")
            onNodeWithTag("weekly-cup").performClick(); pass(300)
            shot("cup-details")
            javax.swing.SwingUtilities.invokeAndWait { model.hearForTest(ServerMessage.Cup(open.copy(mine = true, partner = "حمزة", pairs = 4))) }
            pass(300)
            shot("cup-mine")
            javax.swing.SwingUtilities.invokeAndWait { model.hearForTest(ServerMessage.Cup(open.copy(phase = CupPhase.RUNNING, mine = true, tournamentId = "W20261225", pairs = 4))) }
            pass(300)
            shot("cup-running")
        }
        model.close()
    }
}
