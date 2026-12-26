package com.teera.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.teera.app.ui.theme.Felt
import com.teera.app.ui.theme.TeeraTheme
import com.teera.core.Phase
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Item 17: full screen from every screen. Only when asked:
 * gradlew :desktop:test --tests '*FullScreenRender*' -Pteera.screens=<dir>
 *  - the profile's new line, off and on, on every size;
 *  - the pill at the top edge (mouse there) over the home, the profile, the rules and the table
 *    on computer sizes, and gone again once the mouse leaves;
 *  - the table's menu with the line, off and on;
 *  - the Windows title bar with its new full screen button.
 */
@OptIn(ExperimentalTestApi::class)
class FullScreenRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private val sizes = listOf(
        Triple("ali-realme", 356 to 690, Density(2f, 1f)),
        Triple("realme-1080x2400", 360 to 800, Density(2f)), Triple("samsung-s24", 360 to 780, Density(2f)),
        Triple("xiaomi-redmi", 393 to 873, Density(2f)), Triple("fold-folded", 373 to 840, Density(2f)),
        Triple("fold-unfolded", 841 to 720, Density(2f)), Triple("iphone-se", 375 to 667, Density(2f)),
        Triple("iphone-15", 393 to 852, Density(2f)), Triple("iphone-pro-max", 430 to 932, Density(2f)),
        Triple("ipad", 820 to 1180, Density(2f)), Triple("windows-1366x768", 1366 to 768, Density(2f)),
        Triple("web-1280x800", 1280 to 800, Density(2f)), Triple("small-320x568", 320 to 568, Density(2f)),
    )

    private fun DesktopComposeUiTest.pass(millis: Long) {
        var left = millis
        while (left > 0) { Thread.sleep(minOf(left, 50)); left -= 50; waitForIdle() }
    }

    /**
     * The home never rests (its cups steam), so screens with it are driven by the test's clock;
     * the bots think in real time, so their game is waited for with the real one.
     */
    private fun DesktopComposeUiTest.tick(millis: Long) = mainClock.advanceTimeBy(millis)

    private fun DesktopComposeUiTest.botsUntilPlayed(model: GameViewModel) {
        repeat(120) {
            val view = model.state.value.view
            if (view != null && view.phase == Phase.IN_PLAY && view.board.size >= 3) return
            Thread.sleep(250); tick(250)
        }
    }

    private fun DesktopComposeUiTest.shot(name: String) {
        ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
    }

    /** The whole window, menus included (they are drawn over the screen, not in it). */
    private fun DesktopComposeUiTest.shotAll(name: String) {
        ImageIO.write(captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
    }

    /**
     * Checks are written to checks.txt beside the pictures (OK or FAIL each), so a failed one
     * never stops the run: the pictures are always kept to look at, and FAIL lines are read with them.
     */
    private val checks = mutableListOf<String>()

    private fun check(what: String, ok: Boolean) {
        synchronized(checks) {
            checks += "${if (ok) "OK  " else "FAIL"} $what"
            File(out!!, "checks-${this::class.simpleName}.txt").appendText("${if (ok) "OK  " else "FAIL"} $what\n")
        }
    }

    private fun DesktopComposeUiTest.has(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    /** A menu is a layer of its own over the window: each layer's picture, the menu's included. */
    private fun DesktopComposeUiTest.shotLayers(name: String) {
        val roots = onAllNodes(androidx.compose.ui.test.isRoot())
        val count = roots.fetchSemanticsNodes().size
        for (i in 0 until count) {
            runCatching {
                ImageIO.write(roots[i].captureToImage().toAwtImage(), "png", File(out!!, if (i == 0) "$name.png" else "$name-layer$i.png"))
            }
        }
    }

    /** On the screen, not only laid out on a page or a menu part that is not shown. */
    private fun DesktopComposeUiTest.shown(tag: String) =
        runCatching { onAllNodesWithTag(tag).onFirst().assertIsDisplayed() }.isSuccess

    /** A menu's line far down: scrolled to first, then pressed. */
    private fun DesktopComposeUiTest.pressText(text: String) {
        val node = onAllNodesWithText(text).onFirst()
        runCatching { node.performScrollTo() }
        tick(300)
        node.performClick()
    }

    @Test
    fun profileLine() {
        if (out == null) return
        FullScreen.set(false)
        for ((name, size, density) in sizes) {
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
                // Turn the profile's pages until the line is there (it sits under the notifications).
                for (turn in 0 until 8) {
                    if (shown("fullscreen-row") || !has("page-next")) break
                    onAllNodesWithTag("page-next").onFirst().performClick(); pass(900)
                }
                runCatching { onNodeWithTag("fullscreen-row").performScrollTo() }; pass(300)
                check("the line is on the profile at $name", shown("fullscreen-row"))
                shot("profile-$name-1-off")
                val bounds = runCatching { onNodeWithTag("fullscreen-row").fetchSemanticsNode().boundsInRoot }.getOrNull()
                runCatching { onNodeWithTag("fullscreen-row").performClick() }; pass(500)
                check("a press on the line turns it on at $name (line at $bounds)", FullScreen.on && has("fullscreen-on"))
                if (!FullScreen.on) {
                    shot("profile-$name-2-press-missed")
                    runCatching { onNodeWithTag("fullscreen-row").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) }; pass(500)
                    check("the line's own action turns it on at $name", FullScreen.on)
                }
                shot("profile-$name-2-on")
                runCatching { onNodeWithTag("fullscreen-row").performClick() }; pass(500)
                if (FullScreen.on) FullScreen.set(false)
            }
        }
    }

    /** The mouse at the top edge, on four screens, on three computer sizes. */
    @Test
    fun edge() {
        if (out == null) return
        val computer = listOf(
            "windows-1366x768" to (1366 to 768), "web-1280x800" to (1280 to 800),
            "windows-1920x1080" to (1920 to 1080), "small-window-900x640" to (900 to 640),
        )
        for ((name, size) in computer) {
            FullScreen.set(false)
            val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-full").toFile()))
            javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري") }
            runDesktopComposeUiTest(size.first * 2, size.second * 2) {
                mainClock.autoAdvance = false
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f)) {
                        TeeraTheme(dark = true) {
                            Box(Modifier.fillMaxSize().testTag("screen")) {
                                com.teera.app.ui.FullScreenEdge(enabled = true) { TeeraApp(sound = null, viewModel = model) }
                            }
                        }
                    }
                }
                tick(1500)
                fun top(screen: String) {
                    // In from below, as a hand moves it, then the top edge.
                    onNodeWithTag("screen").performMouseInput { moveTo(Offset(size.first.toFloat(), 200f)); moveTo(Offset(size.first.toFloat(), 3f)) }
                    tick(300); tick(300); tick(600)
                    check("the pill shows at the top of $screen ($name)", has("fullscreen-pill"))
                    shot("edge-$name-$screen")
                    onNodeWithTag("screen").performMouseInput { moveTo(Offset(size.first.toFloat(), size.second.toFloat())) }
                    tick(1600)
                }
                top("1-home")
                // Gone again once the mouse is back on the game.
                shot("edge-$name-1b-home-mouse-away")
                onNodeWithTag("tab:PROFILE").performClick(); tick(900)
                top("2-profile")
                onAllNodesWithContentDescription("رجوع").onFirst().performClick(); tick(900)
                onAllNodesWithText("القوانين").onFirst().performClick(); tick(900)
                top("3-rules")
                onAllNodesWithContentDescription("رجوع").onFirst().performClick(); tick(900)
                onNodeWithTag("playBots").performClick(); tick(600)
                onNodeWithTag("level-NORMAL").performClick()
                botsUntilPlayed(model)
                tick(1200)
                top("4-table")
                // In full screen the pill is the way out.
                FullScreen.set(true); tick(400)
                top("5-table-in-full-screen")
                // The pill itself turns it off.
                onNodeWithTag("screen").performMouseInput { moveTo(Offset(size.first.toFloat(), 3f)) }
                tick(700)
                runCatching { onNodeWithTag("fullscreen-pill").performClick() }; tick(400)
                check("the pill leaves full screen ($name)", !FullScreen.on)
            }
            model.close()
        }
        FullScreen.set(false)
    }

    /** The table's ⋮ menu: the line reads as it should, off and on. */
    @Test
    fun tableMenu() {
        if (out == null) return
        for ((name, size) in listOf("windows-1366x768" to (1366 to 768), "ali-realme" to (356 to 690))) {
            FullScreen.set(false)
            val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-menu").toFile()))
            javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري") }
            runDesktopComposeUiTest(size.first * 2, size.second * 2) {
                mainClock.autoAdvance = false
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f)) {
                        TeeraTheme(dark = true) {
                            Box(Modifier.fillMaxSize().testTag("screen")) { TeeraApp(sound = null, viewModel = model) }
                        }
                    }
                }
                tick(1500)
                onNodeWithTag("playBots").performClick(); tick(600)
                onNodeWithTag("level-NORMAL").performClick()
                botsUntilPlayed(model)
                tick(1200)
                onNodeWithTag("table-menu").performClick(); tick(800)
                runCatching { onAllNodesWithText("ملء الشاشة").onFirst().performScrollTo() }; tick(400)
                shotLayers("menu-$name-1-off")
                pressText("ملء الشاشة"); tick(800)
                check("the menu turns full screen on ($name)", FullScreen.on)
                onNodeWithTag("table-menu").performClick(); tick(800)
                runCatching { onAllNodesWithText("اطلع من ملء الشاشة").onFirst().performScrollTo() }; tick(400)
                shotLayers("menu-$name-2-on")
                check("menu line reads «اطلع من ملء الشاشة» when on ($name)", onAllNodesWithText("اطلع من ملء الشاشة", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
                runCatching { pressText("اطلع من ملء الشاشة") }; tick(800)
                check("the menu turns full screen off ($name)", !FullScreen.on)
                FullScreen.set(false)
            }
            model.close()
        }
    }

    /** The Windows bar as Main.kt draws it, with the new button first (right to left: last). */
    @Test
    fun titleBar() {
        if (out == null) return
        for (maximized in listOf(true, false)) {
            runDesktopComposeUiTest(1366 * 2, 160 * 2) {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f)) {
                        TeeraTheme(dark = true) {
                            // The bar over the top of the game, as the window shows it.
                            Column(Modifier.fillMaxSize().background(Felt.Rail).testTag("screen")) {
                                Bar(maximized)
                            }
                        }
                    }
                }
                pass(400)
                shot("titlebar-${if (maximized) "maximized" else "window"}")
            }
        }
    }

    /** The bar's look (Main.kt TitleBar) without a real window to drag. */
    @Composable
    private fun Bar(maximized: Boolean) {
        Row(
            Modifier.fillMaxWidth().height(34.dp).background(Brush.verticalGradient(listOf(Felt.RailTop, Felt.Rail))),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource("icon.png"), null, Modifier.size(20.dp))
                Text("طيرة", color = Felt.Parchment, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 8.dp))
            }
            TitleButtons(maximized, {}, {}, {}, {})
        }
    }
}
