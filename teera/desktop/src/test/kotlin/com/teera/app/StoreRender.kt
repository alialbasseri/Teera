package com.teera.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.teera.app.ui.Shelf
import com.teera.app.ui.theme.Felt
import com.teera.app.ui.theme.TeeraTheme
import com.teera.core.Store
import com.teera.core.StoreRules
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Pictures of the store (item 10) on every size, only when asked:
 * gradlew :desktop:test --tests '*StoreRender*' -Pteera.screens=<dir>
 * The player here is a newcomer under the locks, with a few things bought and 1,250 dinars,
 * so every state shows: in use, owned, to buy, too dear, won by playing, the day's deal.
 */
@OptIn(ExperimentalTestApi::class)
class StoreRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private val sizes = listOf(
        "ali-realme" to (356 to 690), "realme-1080x2400" to (360 to 800), "samsung-s24" to (360 to 780), "xiaomi-redmi" to (393 to 873),
        "fold-folded" to (373 to 840), "fold-unfolded" to (841 to 720), "iphone-se" to (375 to 667),
        "iphone-15" to (393 to 852), "iphone-pro-max" to (430 to 932), "ipad" to (820 to 1180),
        "windows-1366x768" to (1366 to 768), "small-320x568" to (320 to 568),
    )
    private val few = listOf("ali-realme", "small-320x568", "ipad", "windows-1366x768")

    private fun DesktopComposeUiTest.shot(name: String) {
        ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
    }

    /** A newcomer under the locks: the starter things, two bought, the felt and a picture of the new ones. */
    private fun dress() {
        Shelf.rules = StoreRules(lockSince = 1_798_000_000_000L)
        Shelf.opened = setOf("voice:maqamat", "felt:lapis", "avatar:9", "sticker:crown", "avatar:8", "avatar:11")
        Shelf.friends = listOf("sara" to "سارة", "omar" to "عمر البغدادي", "zain" to "زين")
        Shelf.giftFor = null
        Shelf.myFrames = setOf("wood", "brass", "ivory", "lapis", "olive", "copper")
        Shelf.myAvatar = "p:9"
        Shelf.myName = "علي البصري"
        com.teera.app.ui.ProfileNow.myFrame = "copper"
        com.teera.app.ui.ProfileNow.dinars = 1250
        // Nothing left over from another picture's card.
        Shelf.offer = null
        com.teera.app.ui.QuickPlayNow.asked = null
    }

    private fun model(): Pair<GameViewModel, kotlinx.coroutines.flow.MutableStateFlow<UiState>> {
        val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-store").toFile()))
        javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري"); model.choosePreset(9); model.chooseFelt(com.teera.app.ui.theme.FeltStyle.LAPIS) }
        val field = GameViewModel::class.java.getDeclaredField("_state").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val flow = field.get(model) as kotlinx.coroutines.flow.MutableStateFlow<UiState>
        val progress = com.teera.core.ProgressView(freezes = 1, adsLeft = 4, adDinars = 100)
        javax.swing.SwingUtilities.invokeAndWait { flow.value = flow.value.copy(dinars = 1250, progress = progress); dress() }
        return model to flow
    }

    /** Every page of what shows now, by its arrow, up to six. */
    private fun DesktopComposeUiTest.pages(name: String, step: () -> Unit) {
        for (page in 1..6) {
            step()
            shot("$name-p$page")
            val next = onAllNodesWithTag("page-next").fetchSemanticsNodes().firstOrNull() ?: return
            if (next.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Disabled)) return
            onAllNodesWithTag("page-next")[0].performClick()
        }
    }

    /** The store's featured page and every section, every page, on every size. */
    @Test
    fun shop() {
        if (out == null) return
        val only = System.getProperty("teera.size").orEmpty().split(",").filter { it.isNotBlank() }
        for ((name, size) in sizes.filter { only.isEmpty() || it.first in only }) {
            val (model, flow) = model()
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
                onNodeWithTag("screen").performMouseInput { moveTo(androidx.compose.ui.geometry.Offset(1f, 1f)) }
                val settle = { mainClock.advanceTimeBy(700); javax.swing.SwingUtilities.invokeAndWait { flow.value = flow.value.copy(dinars = 1250); dress() }; mainClock.advanceTimeBy(500) }
                pages("store-$name-0-featured", settle)
                onNodeWithTag("store-section-sets").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
                pages("store-$name-0s-sets", settle)
                // "-Pteera.options=front" takes the featured and sets pages only.
                if (System.getProperty("teera.options").orEmpty() != "front") com.teera.core.StoreSection.ALL.forEachIndexed { i, section ->
                    onNodeWithTag("store-section-$section").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
                    pages("store-$name-${i + 1}-$section", settle)
                }
            }
            model.close()
        }
    }

    /** The buy card in each of its states, on four sizes. */
    @Test
    fun offers() {
        if (out == null) return
        val cases = listOf(
            "voice-buy" to "voice:feema_baad", "avatar-short" to "avatar:15", "frame-won" to "frame:streak30",
            "felt-use" to "felt:lapis", "bones-buy" to "bone:brass", "sticker-won" to "sticker:snowman",
            "frame-buy" to "frame:phoenix", "theme" to "WINTER", "gift-picker" to "avatar:12",
        )
        for ((name, size) in sizes.filter { it.first in few }) {
            for ((case, id) in cases) {
                runDesktopComposeUiTest(size.first * 2, size.second * 2) {
                    mainClock.autoAdvance = false
                    javax.swing.SwingUtilities.invokeAndWait { dress(); if (case == "avatar-short") com.teera.app.ui.ProfileNow.dinars = 120; if (case == "gift-picker") Shelf.giftFor = Store.item(id) else Shelf.offer = Store.item(id) }
                    setContent {
                        CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                            TeeraTheme(dark = true) {
                                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Felt.Table, Felt.Deep))).testTag("screen")) {
                                    com.teera.app.ui.StoreOffer()
                                    com.teera.app.ui.GiftPicker()
                                }
                            }
                        }
                    }
                    mainClock.advanceTimeBy(800)
                    shot("offer-$name-$case")
                }
            }
        }
    }

    /** Where the locks show: the sound tray, the stickers, «العب ويا ناس», and the profile's pickers. */
    @Test
    fun locks() {
        if (out == null) return
        for ((name, size) in sizes.filter { it.first in few }) {
            runDesktopComposeUiTest(size.first * 2, size.second * 2) {
                mainClock.autoAdvance = false
                javax.swing.SwingUtilities.invokeAndWait { dress() }
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                        TeeraTheme(dark = true) {
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Felt.Table, Felt.Deep))).testTag("screen")) {
                                Column {
                                    com.teera.app.ui.SoundTray {}
                                    com.teera.app.ui.CafeStickerRow {}
                                    com.teera.app.ui.StickerRow {}
                                }
                            }
                        }
                    }
                }
                mainClock.advanceTimeBy(800)
                shot("locks-$name-1-trays")
            }
            runDesktopComposeUiTest(size.first * 2, size.second * 2) {
                mainClock.autoAdvance = false
                javax.swing.SwingUtilities.invokeAndWait {
                    dress()
                    com.teera.app.ui.QuickPlayNow.asked = com.teera.core.ServerMessage.MatchPrice(price = 100, dinars = 1250, adsLeft = 3, freePerDay = 1, ticketPrice = 300)
                }
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                        TeeraTheme(dark = true) {
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Felt.Table, Felt.Deep))).testTag("screen")) {
                                com.teera.app.ui.QuickPlayChoice()
                            }
                        }
                    }
                }
                mainClock.advanceTimeBy(800)
                shot("locks-$name-2-quickplay")
            }
            val (model, _) = model()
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
                onNodeWithTag("tab:PROFILE").performClick()
                onNodeWithTag("screen").performMouseInput { moveTo(androidx.compose.ui.geometry.Offset(1f, 1f)) }
                pages("locks-$name-3-profile") { mainClock.advanceTimeBy(700); javax.swing.SwingUtilities.invokeAndWait { dress() }; mainClock.advanceTimeBy(400) }
            }
            model.close()
        }
    }
}
