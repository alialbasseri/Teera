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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.teera.app.ui.InsightNow
import com.teera.app.ui.theme.TeeraTheme
import com.teera.core.InsightAnswer
import com.teera.core.InsightReport
import com.teera.core.MonthCard
import com.teera.core.OpeningRow
import com.teera.core.PartnerRow
import com.teera.core.Skill
import com.teera.core.SkillScore
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Item 2: «تحليل لعبك» (open and locked), «شهرك بطيرة», and the profile's line to them, on
 * every size, only when asked:
 * gradlew :desktop:test --tests '*InsightRender*' -Pteera.screens=<dir>
 */
@OptIn(ExperimentalTestApi::class)
class InsightRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private fun DesktopComposeUiTest.pass(millis: Long) {
        var left = millis
        while (left > 0) { Thread.sleep(minOf(left, 50)); left -= 50; waitForIdle() }
    }

    private fun DesktopComposeUiTest.shot(tag: String, name: String) {
        ImageIO.write(onNodeWithTag(tag).captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
    }

    private val report = InsightReport(
        games = 186, winRate = 57, matches = 21, matchWinRate = 62,
        skills = listOf(
            SkillScore("BLOCK", "السد", 78, 9.1, 50), SkillScore("SHED", "التخفيف", 64, 0.5, 50),
            SkillScore("FINISH", "الإنهاء", 41, 0.2, 50), SkillScore("HAND", "إدارة الأحجار", 55, -12.0, 50),
            SkillScore("CLEAN", "الانضباط", 88, -0.02, 50), SkillScore("STEADY", "الثبات", 35, -30.0, 50),
        ),
        style = "السدّاد", tips = listOf(Skill.STEADY.tip, Skill.FINISH.tip, Skill.HAND.tip),
        bestOpening = OpeningRow("5|5", 14, 71), worstOpening = OpeningRow("2|2", 9, 33),
        dayParts = listOf(listOf(12, 50), listOf(40, 55), listOf(98, 61), listOf(36, 47)),
        vsPeople = listOf(120, 54), vsBots = listOf(66, 63),
        partners = listOf(PartnerRow("p2", "عبود نفط", 44, 64), PartnerRow("p3", "حسن", 30, 50), PartnerRow("p4", "مصطفى الكبير", 12, 42)),
        givesShare = 38, xs = 39, teeras = 12, favouriteEmote = "FEEMA_BAAD",
    )
    private val month = MonthCard("2026-12", games = 64, winRate = 58, matches = 7, xs = 13, teeras = 5, favouriteEmote = "GHASHANA", topPartner = "عبود نفط")

    private fun DesktopComposeUiTest.layer(w: Int, h: Int, answer: InsightAnswer, name: String) {
        InsightNow.open = true
        InsightNow.answer = answer
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                TeeraTheme(dark = true) {
                    Box(Modifier.fillMaxSize().testTag("screen")) { com.teera.app.ui.InsightLayer() }
                }
            }
        }
        pass(700)
        shot("screen", name)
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
        val open = InsightAnswer(opened = true, price = 3500, dinars = 1200, month = month, report = report)
        val locked = InsightAnswer(opened = false, price = 3500, dinars = 4200, month = month)
        for ((name, size) in sizes) {
            runDesktopComposeUiTest(size.first * 2, size.second * 2) { layer(size.first, size.second, open, "insight-$name-1-open") }
            runDesktopComposeUiTest(size.first * 2, size.second * 2) { layer(size.first, size.second, locked, "insight-$name-2-locked") }
        }
        // The whole sheet on a tall window, to read every line, and the narrowest phone too.
        for ((label, width) in listOf("360" to 360, "320" to 320)) {
            runDesktopComposeUiTest(width * 2, 2900 * 2) { layer(width, 2900, open, "insight-whole-$label-1-open") }
            runDesktopComposeUiTest(width * 2, 1700 * 2) { layer(width, 1700, locked, "insight-whole-$label-2-locked") }
            runDesktopComposeUiTest(width * 2, 1700 * 2) { layer(width, 1700, locked.copy(dinars = 900), "insight-whole-$label-3-short") }
            runDesktopComposeUiTest(width * 2, 1200 * 2) { layer(width, 1200, InsightAnswer(opened = false, price = 3500, dinars = 0, month = MonthCard("2026-12", 0, 0, 0, 0, 0)), "insight-whole-$label-4-new-player") }
        }
        InsightNow.close()
        // The profile's line that opens it.
        for ((name, size) in sizes.filter { it.first in setOf("realme-1080x2400", "small-320x568", "ipad") }) runDesktopComposeUiTest(size.first * 2, size.second * 2) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f)) {
                    TeeraTheme(dark = true) {
                        Box(Modifier.fillMaxSize().testTag("screen")) {
                            com.teera.app.ui.ProfileScreen("علي البصري", "p:1", null, {}, {}, {}, {}, myCode = "A1B2")
                        }
                    }
                }
            }
            pass(600)
            onAllNodesWithTag("open-insight", useUnmergedTree = true)[0].performScrollTo(); pass(400)
            shot("screen", "insight-$name-0-profile-line")
        }
    }
}
