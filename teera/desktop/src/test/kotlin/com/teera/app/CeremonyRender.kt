package com.teera.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import com.teera.app.ui.CeremonyLook
import com.teera.app.ui.CupCeremony
import com.teera.app.ui.CupSamples
import com.teera.app.ui.cupPicture
import com.teera.app.ui.theme.TeeraTheme
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Item 29 samples: the cup ceremony in its three looks, frame by frame, at the Realme's size
 * and a small phone's, and the cup's share picture. Only when asked:
 * gradlew :desktop:test --tests '*CeremonyRender*' -Dteera.screens=DIR
 */
@OptIn(ExperimentalTestApi::class)
class CeremonyRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private fun DesktopComposeUiTest.pass(millis: Long) {
        var left = millis
        while (left > 0) { Thread.sleep(minOf(left, 50)); left -= 50; waitForIdle() }
    }

    private fun DesktopComposeUiTest.shot(name: String) {
        ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
    }

    private val sizes = listOf("realme" to (392 to 870), "small" to (360 to 640))
    private val frames = listOf(0.7f, 1.4f, 3.2f)

    @Test
    fun looks() {
        if (out == null) return
        for ((device, wh) in sizes) {
            val (w, h) = wh
            var look by mutableStateOf(CeremonyLook.CAFE)
            var at by mutableStateOf(0f)
            var page by mutableStateOf(0)
            val awards = listOf(CupSamples.trainingGold, CupSamples.weekly, CupSamples.trainingBronze)
            runDesktopComposeUiTest(w * 2, h * 2) {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f)) {
                        TeeraTheme(dark = true) {
                            Box(Modifier.fillMaxSize().testTag("screen")) {
                                CupCeremony(awards, look, "علي البصري", onShare = {}, onDone = {}, page = page, at = at)
                            }
                        }
                    }
                }
                for (l in CeremonyLook.entries) {
                    look = l
                    for ((i, f) in frames.withIndex()) {
                        page = 0; at = f; pass(250)
                        shot("$device-${l.name.lowercase()}-${i + 1}")
                    }
                    // The second cup of three, finished: the dots show where you are.
                    page = 1; at = 3.2f; pass(250)
                    shot("$device-${l.name.lowercase()}-4-second-cup")
                }
                // The spin's back, with the name engraved, half way round.
                look = CeremonyLook.SPIN; page = 0; at = 0.52f; pass(250)
                shot("$device-spin-0-back")
            }
        }
    }

    /** Every tenth of a second of the first cup in each look, for a moving preview (Realme size). */
    @Test
    fun motion() {
        if (out == null) return
        val (w, h) = 392 to 870
        var look by mutableStateOf(CeremonyLook.CAFE)
        var at by mutableStateOf(0f)
        runDesktopComposeUiTest(w, h) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    TeeraTheme(dark = true) {
                        Box(Modifier.fillMaxSize().testTag("screen")) {
                            CupCeremony(listOf(CupSamples.trainingGold), look, "علي البصري", onShare = {}, onDone = {}, page = 0, at = at)
                        }
                    }
                }
            }
            val dir = File(out, "motion").apply { mkdirs() }
            for (l in CeremonyLook.entries) {
                look = l
                for (i in 0..34) {
                    at = i / 10f; pass(60)
                    ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(dir, "${l.name.lowercase()}-%03d.png".format(i)))
                }
            }
        }
    }

    @Test
    fun sharePictures() {
        if (out == null) return
        runDesktopComposeUiTest(400, 400) {
            setContent {
                TeeraTheme(dark = true) {
                    val measurer = rememberTextMeasurer()
                    listOf(CupSamples.trainingGold to "gold", CupSamples.weekly to "weekly", CupSamples.trainingSilver to "silver", CupSamples.trainingBronze to "bronze").forEach { (award, name) ->
                        cupPicture(award, "علي البصري", measurer)?.let {
                            ImageIO.write(it.toAwtImage(), "png", File(out, "share-$name.png"))
                        }
                    }
                }
            }
            pass(200)
        }
    }
}
