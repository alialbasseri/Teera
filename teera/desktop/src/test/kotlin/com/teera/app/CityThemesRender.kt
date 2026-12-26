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
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.teera.app.ui.Lang
import com.teera.app.ui.Language
import com.teera.app.ui.theme.TeeraTheme
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Item 31: the «ثيمات المدن · قريباً» card on both themes pages, the theme picker (as it opens,
 * and slid to its last card) and the store's themes, in every language on every size:
 * gradlew :desktop:test --tests '*CityThemesRender*' -Pteera.screens=<dir> [-Pteera.lang=en,ckb]
 */
@OptIn(ExperimentalTestApi::class)
class CityThemesRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private val sizes = listOf(
        "ali-realme" to (356 to 690), "realme-1080x2400" to (360 to 800), "samsung-s24" to (360 to 780),
        "xiaomi-redmi" to (393 to 873), "fold-folded" to (373 to 840), "fold-unfolded" to (841 to 720),
        "iphone-se" to (375 to 667), "iphone-15" to (393 to 852), "iphone-pro-max" to (430 to 932),
        "ipad" to (820 to 1180), "windows-1366x768" to (1366 to 768), "small-320x568" to (320 to 568),
    )

    private fun DesktopComposeUiTest.shot(name: String) {
        ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
    }

    private fun DesktopComposeUiTest.lift() =
        onNodeWithTag("screen").performMouseInput { moveTo(androidx.compose.ui.geometry.Offset(1f, 1f)) }

    private fun languages(): List<Language> {
        val only = System.getProperty("teera.lang")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        return Language.entries.filter { only.isEmpty() || it.code in only }
    }

    /**
     * The theme picker on its own (as it opens, and slid to its last card), over the walnut, on
     * every size and in every language; Ali's Realme again with the phone's text at 130 %.
     */
    @Test
    fun picker() {
        if (out == null) return
        val cases = sizes.map { it to 1f } + listOf(("ali-realme-text130" to (356 to 690)) to 1.3f)
        for ((sized, fontScale) in cases) for (language in languages()) {
            if (fontScale != 1f && language != Language.AR && language != Language.EN) continue
            val (name, size) = sized
            Lang.set(language)
            runDesktopComposeUiTest(size.first * 2, size.second * 2) {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f, fontScale)) {
                        TeeraTheme(dark = true) {
                            Box(Modifier.fillMaxSize().testTag("screen")) {
                                com.teera.app.ui.WalnutSurface(Modifier.fillMaxSize())
                                com.teera.app.ui.ThemePicker(onPick = {}, onClose = {}, config = com.teera.core.AppConfig(), dinars = 1250, onEarn = {})
                            }
                        }
                    }
                }
                waitForIdle()
                val tag = "${language.code}-$name"
                shot("$tag-1-picker")
                onNodeWithTag("themes").performScrollToNode(hasTestTag("theme-cities-soon"))
                onNodeWithTag("themes").performScrollToIndex(com.teera.app.ui.theme.Skin.entries.count { it.ready })
                waitForIdle()
                shot("$tag-2-picker-end")
            }
        }
        Lang.set(Language.AR)
    }

    /** The store's themes, as StoreRender opens the store: one app a size, the language switched inside it. */
    @Test
    fun store() {
        if (out == null) return
        for ((name, size) in sizes) {
            Lang.set(Language.AR)
            val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-cities").toFile()))
            javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري") }
            val field = GameViewModel::class.java.getDeclaredField("_state").apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val flow = field.get(model) as kotlinx.coroutines.flow.MutableStateFlow<UiState>
            javax.swing.SwingUtilities.invokeAndWait { flow.value = flow.value.copy(dinars = 1250) }
            runDesktopComposeUiTest(size.first * 2, size.second * 2) {
                mainClock.autoAdvance = false
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                        TeeraTheme(dark = true) {
                            Box(Modifier.fillMaxSize().testTag("screen")) { TeeraApp(sound = null, viewModel = model) }
                        }
                    }
                }
                mainClock.advanceTimeBy(1500)
                onNodeWithTag("tab:SHOP").performClick()
                lift()
                mainClock.advanceTimeBy(700)
                onNodeWithTag("store-section-${com.teera.core.StoreSection.THEMES}").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
                mainClock.advanceTimeBy(900)
                for (language in languages()) {
                    Lang.set(language)
                    mainClock.advanceTimeBy(900)
                    shot("${language.code}-$name-3-store-themes")
                }
            }
            model.close()
        }
        Lang.set(Language.AR)
    }
}
