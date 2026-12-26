package com.teera.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.teera.app.ui.LobbyScreen
import com.teera.app.ui.Talk
import com.teera.app.ui.theme.TeeraTheme
import com.teera.core.RoomInfo
import com.teera.core.Rules
import com.teera.core.Seat
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Item 18: the friends room (lobby) on every size, as Ali saw it on his iPhone: the host
 * alone with three empty chairs, the link and mic row, the lock line. Also a full room
 * with a tournament line, and big text, where the chairs have the least height.
 * gradlew :desktop:test --tests '*LobbyRender*' -Pteera.screens=<dir>
 * The iPhone heights are the screen less the safe area (status bar and home bar).
 */
@OptIn(ExperimentalTestApi::class)
class LobbyRender {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private val sizes = listOf(
        "iphone-se" to (375 to 647), "iphone-mini-xs" to (375 to 734), "iphone-15" to (393 to 759),
        "iphone-pro-max" to (430 to 839), "ipad" to (820 to 1136),
        "realme-1080x2400" to (360 to 800), "ali-realme" to (356 to 690), "samsung-s24" to (360 to 780),
        "fold-folded" to (373 to 840), "fold-unfolded" to (841 to 720), "small-320x568" to (320 to 568),
        "windows-1366x768" to (1366 to 768), "web-narrow" to (414 to 736),
    )

    private val me = Seat(0, "me", "علي البصري")

    private val cases = listOf(
        // Ali's screenshot: host, alone, three empty chairs.
        "host-alone" to RoomInfo(
            code = "YJW4", hostId = "me", rules = Rules.DEFAULT, name = "طاولة Ali test",
            seats = listOf(me, Seat(1, "", ""), Seat(2, "", ""), Seat(3, "", "")),
        ),
        // Full: a friend, a bot, somebody across, and two watching.
        "full" to RoomInfo(
            code = "KHAN", hostId = "me", rules = Rules.DEFAULT, name = "گعدة الجمعة",
            seats = listOf(me, Seat(1, "p1", "عبدالرحمن الكبيسي"), Seat(2, "bot-2", "Bot", isBot = true), Seat(3, "p3", "زهراء")),
            spectators = listOf(Seat(4, "p4", "مصطفى")),
        ),
        "tournament" to RoomInfo(
            code = "CUP1", hostId = "me", rules = Rules.DEFAULT,
            seats = listOf(me, Seat(1, "", ""), Seat(2, "p2", "سارة"), Seat(3, "", "")),
            teamNames = listOf("الأسود", "النسور"), tournament = "بطولة الجمعة · نص النهائي",
        ),
    )

    private fun shot(name: String, room: RoomInfo, w: Int, h: Int, font: Float, rules: Boolean = false) {
        runDesktopComposeUiTest(w * 2, h * 2) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f, font)) {
                    TeeraTheme(dark = true) {
                        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().testTag("screen")) {
                            LobbyScreen(
                                room = room, myId = "me", isHost = true, offline = false,
                                onTakeSeat = {}, onToggleBot = { _, _ -> }, onSetRules = {}, onStart = {}, onLeave = {},
                                onShare = {}, talk = Talk(),
                                onKick = {}, onLock = {}, onSwap = { _, _ -> }, onRename = {},
                            )
                        }
                    }
                }
            }
            waitForIdle()
            ImageIO.write(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(out!!, "$name.png"))
            // On a short phone the rules are one line that opens a window (item 20): picture it open too.
            if (rules && onAllNodesWithTag("rules-line").fetchSemanticsNodes().isNotEmpty()) {
                onNodeWithTag("rules-line").performClick()
                waitForIdle()
                runCatching {
                    ImageIO.write(onNode(isDialog()).captureToImage().toAwtImage(), "png", File(out, "$name-rules-window.png"))
                }.onFailure { println("no rules window picture for $name: $it") }
            }
        }
    }

    @Test
    fun everySize() {
        if (out == null) return
        for ((case, room) in cases) for ((name, size) in sizes) {
            shot("lobby-$case-$name", room, size.first, size.second, 1f, rules = case == "host-alone")
        }
        // Big text on the phones where it is tightest.
        for ((name, size) in sizes.filter { it.first in setOf("iphone-se", "iphone-mini-xs", "ali-realme", "small-320x568") }) {
            shot("lobby-host-alone-bigtext-$name", cases[0].second, size.first, size.second, 1.3f, rules = true)
        }
    }
}
