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
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.teera.app.ui.ChangelogDialog
import com.teera.app.ui.UpdateTourScreen
import com.teera.app.ui.theme.TeeraTheme
import com.teera.core.UpdateTour
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Item 7: pictures of the update tour (every page) and of «شنو الجديد», at the sizes Ali
 * checks (DESIGN-RULES.md section 10), only when asked:
 * gradlew :desktop:test --tests '*TourRender*' -Pteera.screens=DIR
 */
@OptIn(ExperimentalTestApi::class)
class TourRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    /** name, width and height in dp, pixels per dp, text size. */
    private data class Size(val name: String, val w: Int, val h: Int, val density: Float, val font: Float = 1f)

    private val sizes = listOf(
        Size("realme-1080x2400", 393, 873, 2.75f),
        Size("fold-folded", 344, 882, 2.6f),
        Size("fold-open", 690, 838, 2.6f),
        Size("samsung-s24", 360, 780, 3f),
        Size("samsung-a", 412, 915, 2.6f),
        Size("xiaomi", 393, 873, 2.75f),
        Size("huawei", 360, 780, 3f),
        Size("oppo", 360, 800, 3f),
        Size("small-360x640", 360, 640, 2f),
        Size("older-short-360x592", 360, 592, 2f),
        Size("very-small-320x568", 320, 568, 2f),
        Size("large-430x932", 430, 932, 3f),
        Size("big-text-360x740", 360, 740, 3f, 1.3f),
        Size("iphone-se", 375, 667, 2f),
        Size("iphone-15", 393, 852, 3f),
        Size("iphone-pro-max", 430, 932, 3f),
        Size("ipad", 820, 1180, 2f),
        Size("windows-1366x768-100", 1366, 768, 1f),
        Size("windows-1920x1080-150", 1280, 720, 1.5f),
        Size("windows-2560x1440-200", 1280, 720, 2f),
        Size("web-narrow-412", 412, 860, 2f),
        Size("web-wide-1280", 1280, 800, 1f),
    )

    /** Moves the test's own clock (a real wait made every page take minutes on Ali-ROG). */
    private fun DesktopComposeUiTest.pass(millis: Long) {
        mainClock.autoAdvance = false
        var left = millis
        while (left > 0) { mainClock.advanceTimeBy(minOf(left, 100L)); left -= 100 }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.shot(dir: File, name: String) {
        ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(dir, "$name.png"))
    }

    private fun render(size: Size, pages: Boolean) {
        val dir = File(out!!, size.name).apply { mkdirs() }
        val tour = UpdateTour()
        runDesktopComposeUiTest((size.w * size.density).toInt(), (size.h * size.density).toInt()) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(size.density, size.font)) {
                    TeeraTheme(dark = true) {
                        Box(Modifier.fillMaxSize().testTag("screen")) {
                            if (pages) UpdateTourScreen(tour, onDone = {})
                            else ChangelogDialog(onClose = {}, onTour = {})
                        }
                    }
                }
            }
            if (!pages) {
                pass(900)
                // The list is a dialog, drawn in a layer of its own: every layer, the dialog's last.
                onAllNodes(isRoot()).fetchSemanticsNodes().indices.forEach { i ->
                    ImageIO.write(onAllNodes(isRoot())[i].captureToImage().toAwtImage(), "png", File(dir, "whats-new-$i.png"))
                }
                return@runDesktopComposeUiTest
            }
            // Each page once its picture and words have come in (about a second).
            for (i in tour.pages.indices) {
                pass(1_400)
                shot(dir, "tour-${i + 1}")
                val next = onAllNodesWithTag("tour-next")
                if (next.fetchSemanticsNodes().isNotEmpty()) next[0].performClick()
            }
            onAllNodesWithTag("tour-done").fetchSemanticsNodes().let { assertTrue(it.isNotEmpty(), "the last page ends the tour") }
        }
    }

    @Test
    fun pictures() {
        if (out == null) return
        val only = System.getProperty("teera.size")?.takeIf { it.isNotBlank() }
        sizes.filter { only == null || it.name.startsWith(only) }.forEach { size ->
            render(size, pages = true)
            render(size, pages = false)
        }
    }

    /**
     * The five extras Ali picked on 26 Dec: the tour's first page (it keeps a phone's width on a
     * wide screen), the widget's page, and «شنو الجديد» with its «جديد» dot, at every size.
     * gradlew :desktop:test --tests '*TourRender.extras*' -Pteera.screens=DIR
     */
    @Test
    fun extras() {
        if (out == null) return
        val only = System.getProperty("teera.size")?.takeIf { it.isNotBlank() }
        val widget = com.teera.core.TourPage(
            "ويدجت طيرة",
            listOf("حط طيرة على شاشة تليفونك الرئيسية.", "تشوف سلسلتك ومن فاتح من جماعتك بلمحة، بدون ما تفتح اللعبة."),
            com.teera.core.TourPicture.WIDGET,
        )
        sizes.filter { only == null || it.name.startsWith(only) }.forEach { size ->
            val dir = out!! // flat: the CI keeps only top-level pictures
            for ((name, tour) in listOf("extra-tour-1" to UpdateTour(), "extra-widget" to UpdateTour(pages = listOf(widget)))) {
                runDesktopComposeUiTest((size.w * size.density).toInt(), (size.h * size.density).toInt()) {
                    setContent {
                        CompositionLocalProvider(LocalDensity provides Density(size.density, size.font)) {
                            TeeraTheme(dark = true) { Box(Modifier.fillMaxSize().testTag("screen")) { UpdateTourScreen(tour, onDone = {}) } }
                        }
                    }
                    pass(1_400)
                    shot(dir, "$name-${size.name}")
                }
            }
            com.teera.app.ui.NewsDot.on = true
            runDesktopComposeUiTest((size.w * size.density).toInt(), (120 * size.density).toInt()) {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(size.density, size.font)) {
                        TeeraTheme(dark = true) {
                            com.teera.app.ui.WalnutRoom(Modifier.testTag("screen")) {
                                Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                    com.teera.app.ui.HomeFooter(
                                        listOf("القوانين" to {}, "شنو الجديد" to {}, "بلّغ أو اقترح" to {}),
                                        compact = size.h < 700,
                                        dotOn = "شنو الجديد",
                                    )
                                }
                            }
                        }
                    }
                }
                pass(300)
                shot(dir, "extra-news-dot-${size.name}")
            }
        }
    }
}
