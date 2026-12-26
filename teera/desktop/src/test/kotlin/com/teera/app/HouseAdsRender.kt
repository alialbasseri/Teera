package com.teera.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.teera.app.ui.AdOverlay
import com.teera.app.ui.AfterMatchAdCard
import com.teera.app.ui.HomeAdCard
import com.teera.app.ui.HouseAdsNow
import com.teera.app.ui.WalnutRoom
import com.teera.app.ui.theme.TeeraTheme
import com.teera.core.DEFAULT_HOUSE_ADS
import com.teera.core.HouseAd
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Item 26: the game's own designs for Messenger Silencer and the TechVision store, on every size:
 * the posters between games (as they open and once they may be skipped), the TechVision poster
 * as the video that pays dinars, an uploaded video, and the cards on the home and under a result.
 * gradlew :desktop:test --tests '*HouseAdsRender*' -Pteera.screens=<dir>
 */
@OptIn(ExperimentalTestApi::class)
class HouseAdsRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private val only = System.getProperty("teera.size")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()

    private val allSizes = listOf(
        "ali-realme" to Triple(356, 690, 1f), "realme-1080x2400" to Triple(360, 800, 1f), "samsung-s24" to Triple(360, 780, 1f),
        "xiaomi-redmi" to Triple(393, 873, 1f), "fold-folded" to Triple(373, 840, 1f), "fold-unfolded" to Triple(841, 720, 1f),
        "iphone-se" to Triple(375, 667, 1f), "iphone-15" to Triple(393, 852, 1f), "iphone-pro-max" to Triple(430, 932, 1f),
        "ipad" to Triple(820, 1180, 1f), "windows-1366x768" to Triple(1366, 768, 1f), "small-320x568" to Triple(320, 568, 1f),
        "realme-big-text" to Triple(356, 690, 1.3f), "phone-landscape" to Triple(800, 360, 1f),
    )
    private val sizes get() = allSizes.filter { only.isEmpty() || it.first in only }

    private fun ad(id: String): HouseAd = DEFAULT_HOUSE_ADS.first { it.id == id }

    private fun DesktopComposeUiTest.shot(name: String) {
        ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
    }

    private fun render(name: String, w: Int, h: Int, font: Float, content: @androidx.compose.runtime.Composable () -> Unit, steps: List<Pair<Long, String>>) {
        if (File(out!!, "$name-${steps.last().second}.png").exists()) return
        runDesktopComposeUiTest(w * 2, h * 2) {
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f, font)) {
                    TeeraTheme(dark = true) {
                        Box(Modifier.fillMaxSize().testTag("screen")) { content() }
                    }
                }
            }
            for ((ms, step) in steps) { mainClock.advanceTimeBy(ms); shot("$name-$step") }
        }
    }

    /** A video uploaded from the page, played from its frames: here the first second of the Silencer one stands in. */
    private fun samplePack(): ByteArray {
        val all = HouseAdsRender::class.java.getResourceAsStream("/ad/ad_frames.bin")!!.readBytes()
        fun u16(at: Int) = ((all[at].toInt() and 0xFF) shl 8) or (all[at + 1].toInt() and 0xFF)
        fun u32(at: Int) = (u16(at) shl 16) or u16(at + 2)
        var at = 10
        val frames = mutableListOf<ByteArray>()
        repeat(12) { val n = u32(at); at += 4; frames += all.copyOfRange(at, at + n); at += n }
        val buf = java.io.ByteArrayOutputStream()
        buf.write("TEAD".toByteArray()); buf.write(byteArrayOf(0, 8, 0, frames.size.toByte(), 0, 0))
        frames.forEach { f -> buf.write(byteArrayOf((f.size ushr 24).toByte(), (f.size ushr 16).toByte(), (f.size ushr 8).toByte(), f.size.toByte())); buf.write(f) }
        return buf.toByteArray()
    }

    /** The same with a second of quiet sound after it, so the sound button shows. */
    private fun samplePackWithSound(): ByteArray {
        val samples = 16000
        val wav = java.io.ByteArrayOutputStream()
        fun le32(v: Int) = byteArrayOf(v.toByte(), (v ushr 8).toByte(), (v ushr 16).toByte(), (v ushr 24).toByte())
        fun le16(v: Int) = byteArrayOf(v.toByte(), (v ushr 8).toByte())
        wav.write("RIFF".toByteArray()); wav.write(le32(36 + samples * 2)); wav.write("WAVEfmt ".toByteArray())
        wav.write(le32(16)); wav.write(le16(1)); wav.write(le16(1)); wav.write(le32(16000)); wav.write(le32(32000)); wav.write(le16(2)); wav.write(le16(16))
        wav.write("data".toByteArray()); wav.write(le32(samples * 2)); wav.write(ByteArray(samples * 2))
        val w = wav.toByteArray()
        return samplePack() + "AUD1".toByteArray() + byteArrayOf((w.size ushr 24).toByte(), (w.size ushr 16).toByte(), (w.size ushr 8).toByte(), w.size.toByte()) + w
    }

    @Test
    fun designs() {
        if (out == null) return
        for ((name, size) in sizes) {
            val (w, h, font) = size
            // Between games: the two posters, as they open and once they may be skipped.
            for (id in listOf("silencer-poster", "tv-poster")) {
                HouseAdsNow.between = ad(id)
                render("$name-1-$id", w, h, font, {
                    AdOverlay(onDone = {}, audio = {})
                }, listOf(600L to "a-open", 4_600L to "b-skip"))
            }
            // The TechVision poster as the video for dinars on an iPhone or a computer (no Silencer there).
            HouseAdsNow.reward = { ad("tv-poster") }
            render("$name-2-reward", w, h, font, {
                AdOverlay(onDone = {}, audio = {}, onSkip = {})
            }, listOf(600L to "a-wait", 8_600L to "b-take"))
            // An uploaded 9:16 video (frames from the page).
            val video = ad("tv-video").copy(media = 1)
            HouseAdsNow.pictures = mapOf(video.id to samplePackWithSound())
            HouseAdsNow.between = video
            render("$name-3-video", w, h, font, {
                AdOverlay(onDone = {}, audio = {})
            }, listOf(700L to "a-play"))
            // The cards: on a walnut page like the home, and under a result.
            render("$name-4-cards", w, h, font, {
                WalnutRoom {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("بالرئيسية", color = com.teera.app.ui.theme.Felt.Muted, style = MaterialTheme.typography.labelSmall)
                        HomeAdCard(shown = ad("silencer-card"))
                        HomeAdCard(shown = ad("tv-card"))
                        Text("تحت نتيجة المباراة", color = com.teera.app.ui.theme.Felt.Muted, style = MaterialTheme.typography.labelSmall)
                        AfterMatchAdCard(shown = ad("silencer-card"))
                        AfterMatchAdCard(shown = ad("tv-card"))
                    }
                }
            }, listOf(600L to "a"))
            // «عن طيرة» from the profile.
            render("$name-5-about", w, h, font, {
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xCC000000)).padding(24.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    com.teera.app.ui.AboutPlaque(onClose = {})
                }
            }, listOf(600L to "a"))
        }
        assertTrue(out!!.listFiles()!!.isNotEmpty())
    }
}
