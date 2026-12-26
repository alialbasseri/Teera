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
import com.teera.app.ui.SocialNow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import com.teera.core.Social

/**
 * Item 30 extra: «بطولة الأسبوع» with its live stream set from the admin page: the details
 * before the draw, and the card while it plays for one who is not in it (the «البث» button), on
 * several sizes. gradlew :desktop:test --tests '*SocialCupRender*' -Pteera.screens=<dir>
 */
@OptIn(ExperimentalTestApi::class)
class SocialCupRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private fun DesktopComposeUiTest.pass(millis: Long) {
        var left = millis
        while (left > 0) { Thread.sleep(minOf(left, 50)); left -= 50; waitForIdle() }
    }

    private fun DesktopComposeUiTest.shot(name: String) {
        ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
    }

    private val friday = java.time.ZonedDateTime.of(2026, 12, 25, 21, 0, 0, 0, java.time.ZoneId.of("Asia/Baghdad")).toInstant().toEpochMilli()
    private val stream = Social(live = "https://www.youtube.com/@playteera/live")

    private fun DesktopComposeUiTest.shotLast(name: String) {
        // A dialog is a root of its own: the newest root is the open dialog.
        ImageIO.write(onAllNodes(androidx.compose.ui.test.isRoot()).onLast().captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
    }

    /**
     * The cup's card as the home draws it (the home itself puts other cards first on this branch),
     * on a strip of the café walnut the width of each phone, and its details dialog.
     */
    @Test
    fun liveCup() {
        if (out == null) return
        val open = CupView("W20261225", "بطولة الأسبوع 25/12", CupPhase.OPEN, friday, pairs = 3, waiting = 1, teams = 8, winnerDinars = 500, runnerUpDinars = 200)
        val running = open.copy(phase = CupPhase.RUNNING, tournamentId = "W20261225", pairs = 8, waiting = 0)
        val sizes = listOf("realme-1080x2400" to 360, "small-320x568" to 320, "iphone-15" to 393, "windows-1366x768" to 600)
        for ((name, width) in sizes) {
            var view by androidx.compose.runtime.mutableStateOf(open)
            SocialNow.social = stream
            runDesktopComposeUiTest(width * 2, 760 * 2) {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f)) {
                        TeeraTheme(dark = true) {
                            com.teera.app.ui.CafeTable {
                                androidx.compose.foundation.layout.Box(
                                    androidx.compose.ui.Modifier.fillMaxSize().testTag("screen").padding(horizontal = 16.dp, vertical = 24.dp),
                                ) { com.teera.app.ui.WeeklyCupBanner(com.teera.app.ui.CupCard(view)) }
                            }
                        }
                    }
                }
                pass(400)
                onNodeWithTag("weekly-cup").performClick(); pass(400)
                shotLast("cup-live-$name-1-details")
                // Not in the cup, while it plays: «🔴 مباشر» and the gold button «البث».
                onNodeWithText("سكّر").performClick(); pass(300)
                view = running
                pass(400)
                shot("cup-live-$name-2-running")
            }
        }
        SocialNow.social = Social()
    }
}
