@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.teera.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teera.app.ui.Home3
import com.teera.app.ui.PageDots
import com.teera.app.ui.theme.Felt
import com.teera.app.ui.theme.TeeraTheme
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Item 13: the page switcher (arrows and dots) the right way round in right to left, on every
 * size: the profile, the profile turned to its next page, the rules and the winter road.
 * Only when asked: gradlew :desktop:test --tests '*SwitcherRender*' -Pteera.screens=<dir>
 */
@OptIn(ExperimentalTestApi::class)
class SwitcherRender {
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

    private fun DesktopComposeUiTest.shot(name: String) {
        ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
    }

    // Screens with endless motion (snow, steam) never go idle, so the clock is driven by hand.
    // Screens that do rest (profile, rules) keep the real clock, so a press turns the page.
    private fun one(name: String, size: Pair<Int, Int>, density: Density, content: @Composable () -> Unit, still: Boolean = false, steps: DesktopComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(size.first * 2, size.second * 2) {
            mainClock.autoAdvance = still
            setContent {
                CompositionLocalProvider(LocalDensity provides density) {
                    TeeraTheme(dark = true) {
                        Box(Modifier.fillMaxSize().testTag("screen")) { content() }
                    }
                }
            }
            if (still) pass(800) else mainClock.advanceTimeBy(1500)
            steps()
        }

    private fun DesktopComposeUiTest.pass(millis: Long) {
        var left = millis
        while (left > 0) { Thread.sleep(minOf(left, 50)); left -= 50; waitForIdle() }
    }

    private fun DesktopComposeUiTest.next() {
        if (onAllNodesWithTag("page-next").fetchSemanticsNodes().isEmpty()) return
        onAllNodesWithTag("page-next").onFirst().performClick(); pass(900)
    }


    @Test
    fun everySize() {
        if (out == null) return
        for ((name, size, density) in sizes) {
            one(name, size, density, { com.teera.app.ui.ProfileScreen("علي البصري", "p:1", null, {}, {}, {}, {}) }, still = true) {
                shot("switch-$name-1-profile")
                next()
                shot("switch-$name-2-profile-next")
            }
            one(name, size, density, { com.teera.app.ui.RulesScreen(onClose = {}) }, still = true) {
                shot("switch-$name-3-rules")
                next()
                shot("switch-$name-5-rules-next")
            }
            one(name, size, density, { com.teera.app.ui.WinterEventPage(com.teera.app.SeasonProgress(played = 1), onBack = {}, onPlay = {}) }) {
                shot("switch-$name-4-winter")
            }
        }
    }

    /** The arrows as they were (both pointing in) over the arrows now, big, for Ali to compare. */
    @Test
    fun beforeAfter() {
        if (out == null) return
        runDesktopComposeUiTest(420 * 3, 230 * 3) {
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(3f)) {
                    TeeraTheme(dark = true) {
                        Column(
                            Modifier.fillMaxSize().background(Felt.Rail).padding(16.dp).testTag("screen"),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text("قبل (الصفحة 2 من 4)", color = Home3.Cream, fontSize = 14.sp)
                            OldDots()
                            Text("هسه (الصفحة 2 من 4)", color = Home3.Cream, fontSize = 14.sp)
                            val state = rememberPagerState(initialPage = 1) { 4 }
                            PageDots(state)
                        }
                    }
                }
            }
            mainClock.advanceTimeBy(800)
            shot("arrows-before-after")
        }
    }

    /** A copy of the old arrow row (the icons it used), only to draw the "before". */
    @Composable
    private fun OldDots() {
        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            OldArrow(Icons.AutoMirrored.Rounded.KeyboardArrowRight)
            repeat(4) { page ->
                val on = page == 1
                Box(Modifier.size(if (on) 9.dp else 7.dp).clip(CircleShape).background(if (on) Home3.GoldMid else Felt.Muted.copy(alpha = 0.5f)))
            }
            OldArrow(Icons.AutoMirrored.Rounded.KeyboardArrowLeft)
        }
    }

    @Composable
    private fun OldArrow(icon: androidx.compose.ui.graphics.vector.ImageVector) {
        Box(Modifier.size(30.dp).clip(CircleShape).border(1.dp, Home3.Edge, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = Home3.GoldMid)
        }
    }
}
