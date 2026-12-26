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
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.teera.app.ui.SocialNow
import com.teera.app.ui.theme.TeeraTheme
import com.teera.core.Social
import com.teera.core.SocialLink
import com.teera.core.SocialPlatforms
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Item 30: «تابع طيرة» on the profile page, on every size, with 2, 6 and all 11 pages on, only
 * when asked: gradlew :desktop:test --tests '*SocialRender*' -Pteera.screens=<dir>
 * Each picture is the profile's page the card lands on; "card-" pictures are the card alone.
 */
@OptIn(ExperimentalTestApi::class)
class SocialRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private fun DesktopComposeUiTest.shot(tag: String, name: String) {
        ImageIO.write(onNodeWithTag(tag).captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
    }

    private fun social(vararg ids: String) = Social(
        links = SocialPlatforms.ALL.map { id ->
            val url = when (id) {
                SocialPlatforms.TELEGRAM -> "https://t.me/teeragame"
                SocialPlatforms.WHATSAPP -> "https://whatsapp.com/channel/teera"
                SocialPlatforms.DISCORD -> "https://discord.gg/teera"
                SocialPlatforms.X -> "https://x.com/teeragame"
                SocialPlatforms.SNAPCHAT -> "https://www.snapchat.com/add/teera.game"
                SocialPlatforms.TWITCH -> "https://www.twitch.tv/teeragame"
                else -> "https://www.$id.com/teera.game"
            }
            SocialLink(id, url, on = id in ids)
        },
    )

    private val six = arrayOf("instagram", "tiktok", "facebook", "youtube", "snapchat", "telegram")

    private fun profile(name: String, w: Int, h: Int, s: Social, fontScale: Float = 1f) {
        SocialNow.social = s
        val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-social").toFile()))
        javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري") }
        runDesktopComposeUiTest(w * 2, h * 2) {
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f, fontScale)) {
                    TeeraTheme(dark = true) {
                        Box(Modifier.fillMaxSize().testTag("screen")) { TeeraApp(sound = null, viewModel = model) }
                    }
                }
            }
            mainClock.advanceTimeBy(1500)
            // Set again here: a config from the test server would otherwise put the shipped (hidden) card back.
            javax.swing.SwingUtilities.invokeAndWait { SocialNow.social = s; model.showProfile() }
            mainClock.advanceTimeBy(900)
            // The profile is paged sideways; the pager also lays out the next page off screen, so go
            // on until the card is inside the screen itself, letting each page come to rest first.
            val screenW = onNodeWithTag("screen").fetchSemanticsNode().boundsInRoot.width
            fun cardOnScreen() = onAllNodesWithTag("social").fetchSemanticsNodes().any {
                it.boundsInRoot.left >= -1f && it.boundsInRoot.right <= screenW + 1f
            }
            var page = 1
            while (!cardOnScreen() && page < 10) {
                if (onAllNodesWithTag("page-next").fetchSemanticsNodes().isEmpty()) break
                SocialNow.social = s
                onNodeWithTag("page-next").performClick()
                repeat(4) { SocialNow.social = s; mainClock.advanceTimeBy(500) }
                page++
            }
            repeat(2) { SocialNow.social = s; mainClock.advanceTimeBy(500) }
            if (cardOnScreen()) {
                shot("screen", "social-$name")
                shot("social", "card-$name")
            } else {
                shot("screen", "social-$name-NOT-FOUND")
            }
        }
        model.close()
        SocialNow.social = Social()
    }

    @Test
    fun everySize() {
        if (out == null) return
        val sizes = listOf(
            "realme-1080x2400" to (360 to 800), "samsung-s24" to (360 to 780), "galaxy-a-412" to (412 to 915),
            "xiaomi-redmi" to (393 to 873), "fold-folded" to (373 to 840), "fold-unfolded" to (841 to 720),
            "iphone-se" to (375 to 667), "iphone-15" to (393 to 852), "iphone-pro-max" to (430 to 932),
            "ipad" to (820 to 1180), "windows-1366x768" to (1366 to 768), "small-320x568" to (320 to 568),
        )
        for ((name, size) in sizes) profile("$name-6", size.first, size.second, social(*six))
        profile("realme-1080x2400-large-text", 360, 800, social(*six), fontScale = 1.3f)
        profile("realme-1080x2400-2", 360, 800, social("instagram", "tiktok"))
        profile("realme-1080x2400-all", 360, 800, social(*SocialPlatforms.ALL.toTypedArray()))
        profile("small-320x568-all", 320, 568, social(*SocialPlatforms.ALL.toTypedArray()))
        profile("windows-1366x768-all", 1366, 768, social(*SocialPlatforms.ALL.toTypedArray()))
    }

    /** With nothing on (the game as it ships), the profile has no card at all. */
    @Test
    fun hiddenUntilOn() {
        SocialNow.social = Social()
        kotlin.test.assertTrue(SocialNow.social.shown().isEmpty())
    }
}
