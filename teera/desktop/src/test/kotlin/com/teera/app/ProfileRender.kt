package com.teera.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.teera.app.ui.ProfileNow
import com.teera.app.ui.Shelf
import com.teera.app.ui.theme.Felt
import com.teera.app.ui.theme.TeeraTheme
import com.teera.core.MatchSummary
import com.teera.core.PlayerRecord
import com.teera.core.PublicProfile
import com.teera.core.StoreRules
import com.teera.core.Training
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Pictures of the public profile (review item 12) on every size, and with the phone's large
 * text on four, only when asked:
 * gradlew :desktop:test --tests '*ProfileRender*' -Pteera.screens=<dir>
 * Somebody else's full profile, one's own under the store's locks (frames to buy), a newcomer's,
 * a profile that did not come, and the profile page's card that opens one's own.
 */
@OptIn(ExperimentalTestApi::class)
class ProfileRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private val sizes = listOf(
        "ali-realme" to (356 to 690), "realme-1080x2400" to (360 to 800), "samsung-s24" to (360 to 780), "xiaomi-redmi" to (393 to 873),
        "fold-folded" to (373 to 840), "fold-unfolded" to (841 to 720), "iphone-se" to (375 to 667),
        "iphone-15" to (393 to 852), "iphone-pro-max" to (430 to 932), "ipad" to (820 to 1180),
        "windows-1366x768" to (1366 to 768), "small-320x568" to (320 to 568),
    )
    private val few = listOf("ali-realme", "small-320x568", "iphone-se", "ipad")

    private fun DesktopComposeUiTest.shot(name: String) {
        ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
    }

    private val day = 86_400_000L
    private val now = 1_798_300_000_000L

    private fun recent(): List<MatchSummary> = listOf(true, true, false, true, false).mapIndexed { i, won ->
        MatchSummary(now - (i + 1) * day / 3, "R$i", won, "علي", listOf("عمر", "زين"), if (won) 3 else 1, if (won) 1 else 3, 4)
    }

    private fun sara() = PublicProfile(
        playerId = "sara", name = "سارة الموصلية", avatar = "p:5", code = "K7P2", frame = "gold",
        record = PlayerRecord(
            matches = 86, wins = 51, losses = 35, games = 412, finishes = 97, teeras = 14,
            firstSeenEpochMs = now - 70 * day, recent = recent(), rating = 1468, rank = 7,
            badges = listOf("أول فوز", "10 فوزات", "50 فوز", "أول طيرة", "5 طيرات", "50 گيم", "200 گيم", "3 فوزات ورا بعض"),
            titles = listOf("ملك الطيرة"),
        ),
        cups = 4, streak = 12, bestStreak = 31,
        training = Training.of(mapOf("EASY" to 23, "NORMAL" to 14, "HARD" to 6)),
        leagueTier = 2, likes = 38, gifts = 650, stars = 320,
        pins = listOf("t:ملك الطيرة", "c:days", "b:50 فوز"),
        vsYou = com.teera.core.HeadToHead(won = 3, lost = 2, together = 4, togetherWon = 3),
        partner = com.teera.core.Partner("omar", "عمر البغدادي", 12, 8),
    )

    private fun mine() = PublicProfile(
        playerId = "me", name = "علي البصري", avatar = "p:9", code = "A1B2", frame = "copper",
        record = PlayerRecord(matches = 12, wins = 7, losses = 5, games = 55, finishes = 11, teeras = 2, firstSeenEpochMs = now - 3 * day, recent = recent().take(3), rating = 1210, rank = 41, badges = listOf("أول فوز", "أول طيرة")),
        cups = 0, streak = 3, bestStreak = 3,
        training = Training.of(mapOf("EASY" to 4)), leagueTier = 0, likes = 2, stars = 60,
        frames = listOf("wood", "brass", "copper"), mine = true,
    )

    private fun newcomer() = PublicProfile(playerId = "zain", name = "زين", avatar = "p:2", code = "Z9Q4")

    /** The profile [case] open over the table, as the app shows it. */
    private fun dress(case: String) {
        Shelf.rules = StoreRules(lockSince = 1_798_000_000_000L)
        Shelf.opened = emptySet()
        Shelf.myFrames = setOf("wood", "brass", "copper")
        Shelf.offer = null
        ProfileNow.myId = "me"
        ProfileNow.dinars = 1250
        ProfileNow.note = ""
        val p = when (case) { "1-other", "7-other-badges" -> sara(); "2-mine", "3-mine-buy", "6-mine-pins" -> mine(); "4-newcomer" -> newcomer(); else -> sara() }
        ProfileNow.open = ProfileNow.Opened(p.playerId, p.name, p.avatar)
        ProfileNow.profile = if (case == "5-failed") null else p
        ProfileNow.failed = if (case == "5-failed") "late" else ""
    }

    private fun DesktopComposeUiTest.case(name: String, case: String) {
        mainClock.advanceTimeBy(900)
        if (case == "6-mine-pins") { onNodeWithTag("pins-edit").performSemanticsAction(SemanticsActions.OnClick); mainClock.advanceTimeBy(300); onNodeWithTag("pin-b:أول فوز").performSemanticsAction(SemanticsActions.OnClick); mainClock.advanceTimeBy(300) }
        if (case == "7-other-badges") { onNodeWithTag("badges-all").performSemanticsAction(SemanticsActions.OnClick); mainClock.advanceTimeBy(300) }
        // Semantics actions only: the moving frames never let the test wait for a quiet screen.
        if (case == "3-mine-buy") {
            onNodeWithTag("frame-ivory").performSemanticsAction(SemanticsActions.OnClick)
            mainClock.advanceTimeBy(500)
        }
        shot("$name-$case-a")
        if (case == "5-failed") return
        // The card slides on a small phone: its middle and its end too.
        slide { it.maxValue / 2 }
        mainClock.advanceTimeBy(400)
        shot("$name-$case-b")
        slide { it.maxValue }
        mainClock.advanceTimeBy(400)
        shot("$name-$case-c")
    }

    /** Slides the card to where [to] says, straight on its scroll state. */
    private fun slide(to: (androidx.compose.foundation.ScrollState) -> Int) {
        val scroll = ProfileNow.scroller ?: return
        javax.swing.SwingUtilities.invokeAndWait { kotlinx.coroutines.runBlocking { scroll.scrollTo(to(scroll)) } }
    }

    private fun sweep(prefix: String, list: List<Pair<String, Pair<Int, Int>>>, fontScale: Float) {
        val cases = listOf("1-other", "2-mine", "3-mine-buy", "4-newcomer", "5-failed", "6-mine-pins", "7-other-badges")
        for ((name, size) in list) for (case in cases) {
            runDesktopComposeUiTest(size.first * 2, size.second * 2) {
                mainClock.autoAdvance = false
                javax.swing.SwingUtilities.invokeAndWait { dress(case) }
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(2f, fontScale)) {
                        TeeraTheme(dark = true) {
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Felt.Table, Felt.Deep))).testTag("screen")) {
                                com.teera.app.ui.ProfileLayer()
                            }
                        }
                    }
                }
                case("$prefix-$name", case)
            }
        }
        javax.swing.SwingUtilities.invokeAndWait { ProfileNow.close() }
    }

    @Test
    fun profiles() {
        if (out == null) return
        sweep("profile", sizes, 1f)
        // The phone's large text (accessibility), on four sizes.
        sweep("profilebig", sizes.filter { it.first in few }, 1.3f)
    }

    /** The profile page with its card «بروفايلك العام», on every size. */
    @Test
    fun card() {
        if (out == null) return
        for ((name, size) in sizes) {
            val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-profile").toFile()))
            javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري"); model.choosePreset(9) }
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
                mainClock.advanceTimeBy(900)
                val card = onAllNodesWithTag("open-public-profile").fetchSemanticsNodes().isNotEmpty()
                if (card) runCatching { onNodeWithTag("open-public-profile").performScrollTo() }
                mainClock.advanceTimeBy(400)
                shot("profilepage-$name-card")
            }
            model.close()
        }
    }
}
