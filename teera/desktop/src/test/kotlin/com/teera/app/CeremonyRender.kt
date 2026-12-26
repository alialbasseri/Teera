package com.teera.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.teera.app.ui.CEREMONY_SECONDS
import com.teera.app.ui.CelebrationNow
import com.teera.app.ui.CeremonyLook
import com.teera.app.ui.CeremonyPage
import com.teera.app.ui.CupCeremony
import com.teera.app.ui.CupKinds
import com.teera.app.ui.CupSamples
import com.teera.app.ui.CupShelf
import com.teera.app.ui.Cups
import com.teera.app.ui.MatchTally
import com.teera.app.ui.cupMotionGif
import com.teera.app.ui.cupPicture
import com.teera.app.ui.cupStoryPicture
import com.teera.app.ui.theme.TeeraTheme
import com.teera.core.Celebration
import com.teera.core.CupPhase
import com.teera.core.CupView
import com.teera.core.ServerMessage
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Item 29: the cup ceremony after a match. The queue's rules are checked on every run; the
 * pictures (every page on every sweep size, the real app over the home, the moving frames,
 * the shelf, the share pictures and the moving share) only when asked:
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

    private val sizes = linkedMapOf(
        "ali-realme" to (356 to 690), "realme-1080x2400" to (360 to 800), "samsung-s24" to (360 to 780), "xiaomi-redmi" to (393 to 873),
        "fold-folded" to (373 to 840), "fold-unfolded" to (841 to 720), "iphone-se" to (375 to 667),
        "iphone-15" to (393 to 852), "iphone-pro-max" to (430 to 932), "ipad" to (820 to 1180),
        "windows-1366x768" to (1366 to 768), "small-320x568" to (320 to 568),
    )

    private val tally = MatchTally(dinars = 150, stars = 3, starsHave = 47, nextAt = 50, nextPrize = "إطار نحاسي", missions = listOf("اربح مباراة ويا ناس", "طيّر مرة وحدة"))
    private val pages = listOf(
        CeremonyPage.Summary(tally),
        CeremonyPage.Cup(CupSamples.trainingGold),
        CeremonyPage.Cup(Cups.weekly(1, "حمزة", 500)),
        CeremonyPage.Cup(CupSamples.firstTeera),
    )

    private fun reset(config: Celebration = Celebration()) {
        val now = CelebrationNow
        now.config = config
        now.history = emptyList(); now.seen = emptyMap(); now.pending = emptyList(); now.showing = null; now.tally = { null }
    }

    @Test
    fun `cups wait for the match's end and follow the admin page`() {
        val now = CelebrationNow
        reset()
        var went = 0
        // Nothing won, nothing tallied: the result closes at once.
        now.matchClosed { went++ }
        assertEquals(1, went); assertNull(now.showing)
        // Two cups and a tally: the tally first, then the cups; the action waits for the end.
        now.award(CupSamples.trainingGold); now.award(CupSamples.days)
        now.tally = { tally }
        now.matchClosed { went++ }
        assertEquals(1, went)
        val shown = now.showing!!
        assertTrue(shown.first() is CeremonyPage.Summary)
        assertEquals(listOf(CupSamples.trainingGold.kind, CupKinds.DAYS), shown.drop(1).map { (it as CeremonyPage.Cup).award.kind })
        now.done()
        assertEquals(2, went); assertNull(now.showing); assertEquals(2, now.history.size)
        // Switched off on the admin page: the kind is not kept at all.
        now.config = Celebration(days = false)
        now.award(CupSamples.days)
        assertTrue(now.pending.isEmpty())
        // Seen often enough: the short ceremony.
        now.config = Celebration(fullTimes = 1)
        now.award(CupSamples.trainingBronze)
        now.matchClosed {}
        assertTrue((now.showing!!.single() as CeremonyPage.Cup).short)
        now.done()
        // The whole thing off: straight on.
        now.config = Celebration(on = false)
        now.award(CupSamples.trainingGold)
        now.matchClosed { went++ }
        assertEquals(3, went); assertNull(now.showing)
        // The shelf's history survives the round trip through the phone's keeping.
        assertEquals(now.history, now.decodeHistory(now.encodeHistory()))
        reset()
    }

    @Test
    fun sweep() {
        if (out == null) return
        for ((device, wh) in sizes) {
            val (w, h) = wh
            var page by mutableStateOf(0)
            var turn by mutableStateOf<Float?>(null)
            runDesktopComposeUiTest(w * 2, h * 2) {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f)) {
                        TeeraTheme(dark = true) {
                            Box(Modifier.fillMaxSize().testTag("screen")) {
                                CupCeremony(pages, CeremonyLook.CAFE, "علي البصري", onShare = {}, onDone = {}, page = page, at = CEREMONY_SECONDS, turnAt = turn)
                            }
                        }
                    }
                }
                val names = listOf("1-summary", "2-training-cup", "3-weekly-cup", "4-first-teera")
                for (i in pages.indices) { page = i; turn = null; pass(250); shot("ceremony-$device-${names[i]}") }
                // The weekly cup turned round by a tap: the names engraved on its back.
                page = 2; turn = 180f; pass(250); shot("ceremony-$device-5-weekly-back")
            }
        }
        // The phone's large letters (1.3), on the Realme and the smallest.
        for (device in listOf("ali-realme", "small-320x568")) {
            val (w, h) = sizes.getValue(device)
            var page by mutableStateOf(0)
            runDesktopComposeUiTest(w * 2, h * 2) {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f, fontScale = 1.3f)) {
                        TeeraTheme(dark = true) {
                            Box(Modifier.fillMaxSize().testTag("screen")) {
                                CupCeremony(pages, CeremonyLook.CAFE, "علي البصري", onShare = {}, onDone = {}, page = page, at = CEREMONY_SECONDS)
                            }
                        }
                    }
                }
                for (i in 0..2) { page = i; pass(250); shot("bigtext-$device-${i + 1}") }
            }
        }
    }

    /** The real app: a place in the weekly cup's final heard on the home page plays its cup over it. */
    @Test
    fun overTheHome() {
        if (out == null) return
        for (device in listOf("ali-realme", "iphone-15", "fold-unfolded", "windows-1366x768")) {
            val (w, h) = sizes.getValue(device)
            val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-cel").toFile()))
            val done = CupView("W20261225", "بطولة الأسبوع 25/12", CupPhase.DONE, 0L, pairs = 8, teams = 8, winnerDinars = 500, mine = true, partner = "حمزة", champion = "علي و حمزة")
            reset()
            javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري"); model.hearForTest(ServerMessage.Wallet(730)) }
            runDesktopComposeUiTest(w * 2, h * 2) {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f)) {
                        TeeraTheme(dark = true) {
                            Box(Modifier.fillMaxSize().testTag("screen")) { TeeraApp(sound = null, viewModel = model) }
                        }
                    }
                }
                pass(600)
                javax.swing.SwingUtilities.invokeAndWait { model.hearForTest(ServerMessage.Cup(done, "فزتوا!", place = 1, dinars = 500)) }
                pass(900)
                shot("home-$device-1-cup-rising")
                pass(3200)
                shot("home-$device-2-cup-landed")
                // The share's choice, as «شارك الكاس» opens it (a click here can land before the page settles).
                if (runCatching { onNodeWithTag("cup-share").performClick() }.isFailure || CelebrationNow.sharing == null) {
                    CelebrationNow.sharing = Cups.weekly(1, "حمزة", 500)
                }
                pass(400)
                shot("home-$device-3-share-choice")
            }
            reset()
            model.close()
        }
    }

    /** Every tenth of a second of the tally and the first cup, for a moving preview (Realme size). */
    @Test
    fun motion() {
        if (out == null) return
        val (w, h) = 392 to 870
        var page by mutableStateOf(0)
        var at by mutableStateOf(0f)
        runDesktopComposeUiTest(w, h) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    TeeraTheme(dark = true) {
                        Box(Modifier.fillMaxSize().testTag("screen")) {
                            CupCeremony(pages.take(2), CeremonyLook.CAFE, "علي البصري", onShare = {}, onDone = {}, page = page, at = at)
                        }
                    }
                }
            }
            val dir = File(out, "motion").apply { mkdirs() }
            for (p in 0..1) {
                page = p
                for (i in 0..32) {
                    at = i / 10f; pass(60)
                    ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(dir, "page$p-%03d.png".format(i)))
                }
            }
        }
    }

    /** «رف الكؤوس» on the profile's card: new cups with their days, older ones counted by the server. */
    @Test
    fun shelf() {
        if (out == null) return
        reset()
        CelebrationNow.history = listOf(Cups.firstWin(1766500000000), Cups.weekly(1, "حمزة", 500, 1766700000000), Cups.streak(5, 1766750000000))
        CelebrationNow.serverCounts = mapOf("training-HARD" to 2, "training-EASY" to 1, CupKinds.DAYS to 3)
        for (device in listOf("ali-realme", "small-320x568", "iphone-pro-max", "ipad")) {
            val (w, _) = sizes.getValue(device)
            runDesktopComposeUiTest(w * 2, 200 * 2) {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f)) {
                        TeeraTheme(dark = true) {
                            Box(Modifier.fillMaxSize().background(Color(0xFF1E1309)).padding(16.dp).testTag("screen")) { CupShelf() }
                        }
                    }
                }
                pass(300)
                shot("shelf-$device")
            }
        }
        reset()
        CelebrationNow.serverCounts = emptyMap()
    }

    @Test
    fun sharePictures() {
        if (out == null) return
        runDesktopComposeUiTest(400, 400) {
            setContent {
                TeeraTheme(dark = true) {
                    val measurer = rememberTextMeasurer()
                    listOf(CupSamples.trainingGold to "gold", Cups.weekly(1, "حمزة", 500) to "weekly", CupSamples.streak to "streak").forEach { (award, name) ->
                        cupPicture(award, "علي البصري", measurer)?.let { ImageIO.write(it.toAwtImage(), "png", File(out, "share-upright-$name.png")) }
                        cupStoryPicture(award, "علي البصري", measurer)?.let { ImageIO.write(it.toAwtImage(), "png", File(out, "share-story-$name.png")) }
                    }
                    val started = System.currentTimeMillis()
                    cupMotionGif(Cups.weekly(1, "حمزة", 500), "علي البصري", measurer)?.let {
                        File(out, "share-moving-weekly.gif").writeBytes(it)
                        File(out, "share-moving-weekly.txt").writeText("${it.size} bytes in ${System.currentTimeMillis() - started} ms\n")
                    }
                }
            }
            pass(200)
        }
    }
}
