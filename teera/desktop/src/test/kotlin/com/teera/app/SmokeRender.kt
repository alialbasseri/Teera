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
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.teera.app.ui.CafeSmoke
import com.teera.app.ui.SoundSettings
import com.teera.app.ui.TableScreen
import com.teera.app.ui.Talk
import com.teera.app.ui.theme.Looks
import com.teera.app.ui.theme.Skin
import com.teera.app.ui.theme.TeeraTheme
import com.teera.core.Phase
import com.teera.core.PlayerView
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * The hookah smoke over the café table: one breath held still at points along its way, at
 * every size (Ali's Realme first), in the classic and winter looks, and the table with the
 * café's sounds off (no smoke). Only when asked:
 * gradlew :desktop:test --tests '*SmokeRender*' -Pteera.screens=<dir>
 */
@OptIn(ExperimentalTestApi::class)
class SmokeRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private fun DesktopComposeUiTest.pass(millis: Long) {
        var left = millis
        while (left > 0) { Thread.sleep(minOf(left, 50)); left -= 50; waitForIdle() }
    }

    /** A real table's view in the middle of a round against the bots. */
    private fun midRound(): PlayerView {
        val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-smoke").toFile()))
        var view: PlayerView? = null
        runDesktopComposeUiTest(390 * 2, 852 * 2) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f)) {
                    TeeraTheme(dark = true) { TeeraApp(sound = null, viewModel = model) }
                }
            }
            pass(600)
            onNodeWithTag("playBots").performClick(); pass(200)
            onNodeWithTag("level-NORMAL").performClick()
            repeat(120) {
                val v = model.state.value.view
                if (v != null && v.phase == Phase.IN_PLAY && v.board.size >= 6) { view = v; return@repeat }
                pass(250)
            }
            view = view ?: model.state.value.view
        }
        model.close()
        val base = view ?: error("no table")
        val names = listOf("علي البصري", "عبدالرحمن الكبيسي", "مصطفى", "أبو حيدر")
        return base.copy(seats = base.seats.map { it.copy(name = names[(it.seat - base.yourSeat + 4) % 4], isBot = false) })
    }

    private fun shoot(dir: File, name: String, view: PlayerView, w: Int, h: Int, still: Float?, cafe: Boolean = true) {
        val scale = if (w > 800) 1f else 2f
        runDesktopComposeUiTest((w * scale).toInt(), (h * scale).toInt()) {
            CafeSmoke.still = still
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(scale)) {
                    TeeraTheme(dark = true) {
                        Box(Modifier.fillMaxSize().testTag("screen")) {
                            TableScreen(
                                view = view, onMove = {}, onNextGame = {}, onLeave = {},
                                talk = Talk(), chat = emptyList(), onChat = {}, myId = "me",
                                onReport = { _, _, _, _, _ -> },
                                sound = SoundSettings(cafeOn = cafe),
                            )
                        }
                    }
                }
            }
            // The table never rests, so its clock is moved on by hand.
            mainClock.autoAdvance = false
            repeat(30) { mainClock.advanceTimeBy(100) }
            ImageIO.write(captureToImage().toAwtImage(), "png", File(dir, "$name.png"))
        }
    }

    @Test
    fun sizes() {
        val dir = out ?: return
        val view = midRound()
        val sizes = listOf(
            "1-realme-356x776" to (356 to 776), "fold-folded-345x883" to (345 to 883), "fold-open-673x841" to (673 to 841),
            "phone-320x568" to (320 to 568), "samsung-360x780" to (360 to 780), "iphone-se-375x667" to (375 to 667),
            "iphone-15-393x852" to (393 to 852), "xiaomi-412x915" to (412 to 915), "iphone-max-430x932" to (430 to 932),
            "ipad-820x1180" to (820 to 1180), "tablet-1024x768" to (1024 to 768), "windows-1366x768" to (1366 to 768),
            "web-1280x800" to (1280 to 800), "screen-1920x1080" to (1920 to 1080),
        )
        try {
            // How one breath goes, on Ali's Realme.
            for (p in listOf(0.08f, 0.2f, 0.35f, 0.5f, 0.65f, 0.8f, 0.92f)) {
                shoot(dir, "0-realme-breath-%02d".format((p * 100).toInt()), view, 356, 776, p)
            }
            // The breath at its fullest on every size.
            for ((name, size) in sizes) shoot(dir, name, view, size.first, size.second, 0.42f)
            // The café's sounds off: the felt as it was, no smoke.
            shoot(dir, "2-realme-cafe-off", view, 356, 776, 0.42f, cafe = false)
            // The winter table.
            Looks.skin = Skin.WINTER
            shoot(dir, "3-realme-winter", view, 356, 776, 0.42f)
            shoot(dir, "3-windows-winter", view, 1366, 768, 0.42f)
        } finally {
            Looks.skin = Skin.CLASSIC
            CafeSmoke.still = null
        }
    }
}
