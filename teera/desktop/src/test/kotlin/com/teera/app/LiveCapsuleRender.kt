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
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.teera.app.ui.LiveWords
import com.teera.app.ui.theme.TeeraTheme
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Item 22: the profile's line for the table in the status bar, and its card, as each kind of
 * phone shows them. Only when asked:
 * gradlew :desktop:test --tests '*LiveCapsuleRender*' -Pteera.screens=<dir>
 */
@OptIn(ExperimentalTestApi::class)
class LiveCapsuleRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private val sizes = listOf(
        Triple("ali-realme", 356 to 690, Density(2f, 1f)),
        Triple("realme-1080x2400", 360 to 800, Density(2f)), Triple("samsung-s24", 360 to 780, Density(2f)),
        Triple("xiaomi-redmi", 393 to 873, Density(2f)), Triple("fold-folded", 373 to 840, Density(2f)),
        Triple("fold-unfolded", 841 to 720, Density(2f)), Triple("iphone-se", 375 to 667, Density(2f)),
        Triple("iphone-15", 393 to 852, Density(2f)), Triple("iphone-pro-max", 430 to 932, Density(2f)),
        Triple("ipad", 820 to 1180, Density(2f)), Triple("small-320x568", 320 to 568, Density(2f)),
    )

    /** The phones: Ali's Realme on Android 16 and on 15, a Samsung, a Pixel with it switched off, an iPhone. */
    private val phones = listOf(
        "realme-a16" to LiveCapsule.Preview("ready", LiveWords.where("realme", 36), LiveWords.steps("realme", 36, false)),
        "realme-a15" to LiveCapsule.Preview("notify", LiveWords.where("realme", 35), LiveWords.steps("realme", 35, false)),
        "samsung-a16" to LiveCapsule.Preview("ready", LiveWords.where("samsung", 36), LiveWords.steps("samsung", 36, false)),
        "pixel-off" to LiveCapsule.Preview("live-off", LiveWords.where("Google", 36), LiveWords.steps("Google", 36, false)),
        "notifications-off" to LiveCapsule.Preview("notify-off", LiveWords.where("realme", 36), LiveWords.steps("realme", 36, true)),
        "iphone" to LiveCapsule.Preview(
            "ready", "تطلع على شاشة القفل وبالـ Dynamic Island",
            listOf("تطلع لوحدها من تطلع من اللعبة وانت بطاولة", "على آيفون بلا Dynamic Island تطلع على شاشة القفل"), canTry = false,
        ),
    )

    private fun DesktopComposeUiTest.pass(millis: Long) {
        var left = millis
        while (left > 0) { Thread.sleep(minOf(left, 50)); left -= 50; waitForIdle() }
    }

    private fun DesktopComposeUiTest.has(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.shown(tag: String) =
        runCatching { onAllNodesWithTag(tag).onFirst().assertIsDisplayed() }.isSuccess

    private fun check(what: String, ok: Boolean) {
        File(out!!, "checks-LiveCapsuleRender.txt").appendText("${if (ok) "OK  " else "FAIL"} $what\n")
    }

    /** The screen and the card over it: each layer of the window, the card's included. */
    private fun DesktopComposeUiTest.shotLayers(name: String) {
        val roots = onAllNodes(isRoot())
        val count = roots.fetchSemanticsNodes().size
        for (i in 0 until count) {
            runCatching {
                ImageIO.write(roots[i].captureToImage().toAwtImage(), "png", File(out!!, if (i == 0) "$name.png" else "$name-card.png"))
            }
        }
    }

    private fun profile(phone: String, preview: LiveCapsule.Preview, only: List<String>?) {
        LiveCapsule.preview = preview
        for ((name, size, density) in sizes) {
            if (only != null && name !in only) continue
            runDesktopComposeUiTest(size.first * 2, size.second * 2) {
                setContent {
                    CompositionLocalProvider(LocalDensity provides density) {
                        TeeraTheme(dark = true) {
                            Box(Modifier.fillMaxSize().testTag("screen")) {
                                com.teera.app.ui.ProfileScreen("علي البصري", "p:1", null, {}, {}, {}, {})
                            }
                        }
                    }
                }
                pass(800)
                for (turn in 0 until 8) {
                    if (shown("live-capsule-row") || !has("page-next")) break
                    onAllNodesWithTag("page-next").onFirst().performClick(); pass(900)
                }
                runCatching { onNodeWithTag("live-capsule-row").performScrollTo() }; pass(300)
                check("$phone: the line is on the profile at $name", shown("live-capsule-row"))
                check("$phone: the line says ${preview.status} at $name", has("live-capsule-${preview.status}"))
                ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(out!!, "live-$phone-$name-1-line.png"))
                runCatching { onNodeWithTag("live-capsule-row").performClick() }; pass(700)
                check("$phone: the card opens at $name", has("liveCapsuleCard"))
                shotLayers("live-$phone-$name-2")
            }
        }
        LiveCapsule.preview = null
    }

    @Test
    fun everyPhone() {
        if (out == null) return
        // Ali's Realme first, on every size; the other phones on the main sizes.
        profile("realme-a16", phones.first().second, null)
        phones.drop(1).forEach { (phone, preview) -> profile(phone, preview, listOf("ali-realme", "iphone-15", "small-320x568")) }
    }
}
