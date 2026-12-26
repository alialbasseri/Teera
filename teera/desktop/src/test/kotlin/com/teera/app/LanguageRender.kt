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
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.teera.app.ui.Lang
import com.teera.app.ui.Language
import com.teera.app.ui.Words
import com.teera.app.ui.theme.TeeraTheme
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Item 24: the main screens in Arabic, Kurdish Sorani, Kurdish Badini and English on every size,
 * and the language picker; also writes misses-<lang>.txt, every line still in Arabic.
 * gradlew :desktop:test --tests '*LanguageRender*' -Pteera.screens=<dir> [-Pteera.lang=en,ckb]
 */
@OptIn(ExperimentalTestApi::class)
class LanguageRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private fun DesktopComposeUiTest.shot(name: String) {
        ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
    }

    private fun DesktopComposeUiTest.lift() =
        onNodeWithTag("screen").performMouseInput { moveTo(androidx.compose.ui.geometry.Offset(1f, 1f)) }

    @Test
    fun screens() {
        if (out == null) return
        val only = System.getProperty("teera.lang")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        val languages = Language.entries.filter { only.isEmpty() || it.code in only }
        val sizes = listOf(
            "ali-realme" to (356 to 690), "small-320x568" to (320 to 568), "iphone-se" to (375 to 667),
            "iphone-pro-max" to (430 to 932), "fold-unfolded" to (841 to 720), "ipad" to (820 to 1180),
            "windows-1366x768" to (1366 to 768),
        )
        val progress = com.teera.core.ProgressView(
            missions = listOf(
                com.teera.core.MissionView("m1", "العب 3 جيمات", 3, 3, 50, false),
                com.teera.core.MissionView("m2", "اربح جيم ويا ناس", 0, 1, 80, false),
                com.teera.core.MissionView("m3", "سوّي طيرة", 1, 2, 100, false),
            ),
            weekDone = 5, chestDinars = 300, freezes = 1, adsLeft = 4, adDinars = 100, stars = 18,
        )
        for (language in languages) {
            val missed = sortedSetOf<String>()
            Words.missed = missed
            for ((name, size) in sizes) {
                Lang.set(language)
                val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-lang").toFile()))
                Lang.set(language)
                javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري") }
                val field = GameViewModel::class.java.getDeclaredField("_state").apply { isAccessible = true }
                @Suppress("UNCHECKED_CAST")
                val flow = field.get(model) as kotlinx.coroutines.flow.MutableStateFlow<UiState>
                javax.swing.SwingUtilities.invokeAndWait { flow.value = flow.value.copy(dinars = 1250, progress = progress) }
                val tag = "${language.code}-$name"
                runDesktopComposeUiTest(size.first * 2, size.second * 2) {
                    mainClock.autoAdvance = false
                    setContent {
                        CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                            TeeraTheme(dark = true) {
                                androidx.compose.foundation.layout.Box(
                                    androidx.compose.ui.Modifier.fillMaxSize().testTag("screen"),
                                ) { TeeraApp(sound = null, viewModel = model) }
                            }
                        }
                    }
                    mainClock.advanceTimeBy(1500)
                    Lang.picking = true
                    mainClock.advanceTimeBy(600)
                    shot("$tag-0-picker")
                    Lang.picking = false
                    mainClock.advanceTimeBy(600)
                    shot("$tag-1-home")
                    for ((tab, n) in listOf("QUESTS" to 2, "LEAGUE" to 3, "SHOP" to 4)) {
                        runCatching { onNodeWithTag("tab:$tab").performClick() }
                        lift()
                        mainClock.advanceTimeBy(900)
                        javax.swing.SwingUtilities.invokeAndWait { flow.value = flow.value.copy(dinars = 1250, progress = progress) }
                        mainClock.advanceTimeBy(600)
                        shot("$tag-$n-${tab.lowercase()}")
                    }
                    runCatching { onNodeWithTag("tab:HOME").performClick() }
                    mainClock.advanceTimeBy(600)
                    javax.swing.SwingUtilities.invokeAndWait { model.showProfile() }
                    mainClock.advanceTimeBy(1200)
                    shot("$tag-5-profile")
                    javax.swing.SwingUtilities.invokeAndWait { model.showRules() }
                    mainClock.advanceTimeBy(1200)
                    shot("$tag-6-rules")
                    javax.swing.SwingUtilities.invokeAndWait { model.showTutorial() }
                    mainClock.advanceTimeBy(1200)
                    shot("$tag-7-tutorial")
                    javax.swing.SwingUtilities.invokeAndWait { model.playOffline() }
                    mainClock.advanceTimeBy(4000)
                    shot("$tag-8-table")
                }
                model.close()
            }
            if (language != Language.AR) File(out, "misses-${language.code}.txt").writeText(missed.joinToString("\n") { it.replace("\n", "\\n") } + "\n")
        }
        Words.missed = null
        Lang.set(Language.AR)
    }
}
