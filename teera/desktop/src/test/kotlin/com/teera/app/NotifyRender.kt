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
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.teera.app.ui.theme.TeeraTheme
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Item 5: the profile's notifications line and its window («طول اليوم», «بس بالمسا», «جرّب
 * إشعار» as on Android) on every size, only when asked:
 * gradlew :desktop:test --tests '*NotifyRender*' -Pteera.screens=<dir>
 */
@OptIn(ExperimentalTestApi::class)
class NotifyRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private fun DesktopComposeUiTest.pass(millis: Long) {
        var left = millis
        while (left > 0) { Thread.sleep(minOf(left, 50)); left -= 50; waitForIdle() }
    }

    private fun DesktopComposeUiTest.shot(tag: String, name: String) {
        ImageIO.write(onNodeWithTag(tag).captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
    }

    @Test
    fun everySize() {
        if (out == null) return
        val sizes = listOf(
            "realme-1080x2400" to (360 to 800), "samsung-s24" to (360 to 780), "xiaomi-redmi" to (393 to 873),
            "fold-folded" to (373 to 840), "fold-unfolded" to (841 to 720), "iphone-se" to (375 to 667),
            "iphone-15" to (393 to 852), "iphone-pro-max" to (430 to 932), "ipad" to (820 to 1180),
            "windows-1366x768" to (1366 to 768), "small-320x568" to (320 to 568),
        )
        for ((name, size) in sizes) runDesktopComposeUiTest(size.first * 2, size.second * 2) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f)) {
                    TeeraTheme(dark = true) {
                        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().testTag("screen")) {
                            com.teera.app.ui.ProfileScreen(
                                "علي البصري", "p:1", null, {}, {}, {}, {},
                                notify = com.teera.core.NotifyPrefs(), onTestPush = {},
                            )
                        }
                    }
                }
            }
            pass(600)
            // The profile comes in pages (PagedColumn): turn them until the notifications line shows.
            fun shown(): Int {
                val all = onAllNodesWithTag("reminders", useUnmergedTree = true)
                return (0 until all.fetchSemanticsNodes().size).firstOrNull { all[it].isDisplayed() } ?: -1
            }
            repeat(5) {
                if (shown() >= 0) return@repeat
                onAllNodesWithTag("page-next").onFirst().performClick(); pass(800)
            }
            shot("screen", "notify-$name-1-profile")
            onAllNodesWithTag("reminders", useUnmergedTree = true)[shown()].performClick(); pass(600)
            // The pointer off every chip, so none is drawn as hovered.
            fun away() = onNodeWithTag("notifyDialog").performMouseInput { moveTo(androidx.compose.ui.geometry.Offset(1f, 1f)) }
            away(); pass(300)
            shot("notifyDialog", "notify-$name-2-all-day")
            onNodeWithTag("hours-evening", useUnmergedTree = true).performClick(); away(); pass(400)
            shot("notifyDialog", "notify-$name-3-evening")
            // A short screen scrolls the window to its buttons.
            onNodeWithTag("notifySave", useUnmergedTree = true).performScrollTo(); away(); pass(400)
            shot("notifyDialog", "notify-$name-4-buttons")
        }
    }
}
