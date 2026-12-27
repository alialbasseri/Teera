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
import com.teera.app.ui.theme.TeeraTheme
import java.io.File
import kotlin.test.Test

/**
 * The alignment check's own sweep (Dec 26): the game's main screens on every size of the review,
 * in each language, at normal text and at big text (130%), so the check (teera/ci/align) can
 * measure each word and button. Pictures only when asked:
 * gradlew :desktop:test --tests '*AlignSweep*' -Pteera.screens=<dir> -Pteera.audit=1 [-Pteera.lang=en] [-Pteera.fontScale=1.3] [-Pteera.sizes=iphone-se,ipad]
 */
@OptIn(ExperimentalTestApi::class)
class AlignSweep {
    private val out = System.getProperty("teera.screens")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private val allSizes = listOf(
        "realme-1080x2400" to (360 to 800), "ali-realme" to (356 to 690), "samsung-s24" to (360 to 780),
        "xiaomi-redmi" to (393 to 873), "fold-folded" to (373 to 840), "fold-unfolded" to (841 to 720),
        "iphone-se" to (375 to 667), "iphone-15" to (393 to 852), "iphone-pro-max" to (430 to 932),
        "ipad" to (820 to 1180), "windows-1366x768" to (1366 to 768), "small-320x568" to (320 to 568),
    )

    private fun DesktopComposeUiTest.shot(name: String) {
        runCatching { auditWrite(onNodeWithTag("screen").captureToImage().toAwtImage(), "png", File(out!!, "$name.png")) }
            .onFailure { File(out!!, "$name.error.txt").writeText(it.stackTraceToString()) }
    }

    private fun DesktopComposeUiTest.lift() =
        runCatching { onNodeWithTag("screen").performMouseInput { moveTo(androidx.compose.ui.geometry.Offset(1f, 1f)) } }

    @Test
    fun sweep() {
        if (out == null) return
        val onlyLang = System.getProperty("teera.lang")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        val languages = Language.entries.filter { onlyLang.isEmpty() || it.code in onlyLang }
        val scales = System.getProperty("teera.fontScale")?.split(',')?.mapNotNull { it.trim().toFloatOrNull() }?.takeIf { it.isNotEmpty() } ?: listOf(1f, 1.3f)
        val onlySizes = System.getProperty("teera.sizes")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        val sizes = allSizes.filter { onlySizes.isEmpty() || it.first in onlySizes }
        val progress = com.teera.core.ProgressView(
            missions = listOf(
                com.teera.core.MissionView("m1", "العب 3 جيمات", 3, 3, 50, false),
                com.teera.core.MissionView("m2", "اربح جيم ويا ناس", 0, 1, 80, false),
                com.teera.core.MissionView("m3", "سوّي طيرة", 1, 2, 100, false),
            ),
            weekDone = 5, chestDinars = 300, freezes = 1, adsLeft = 4, adDinars = 100, stars = 18,
        )
        for (language in languages) for (scale in scales) for ((name, size) in sizes) {
            Lang.set(language)
            val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-align").toFile()))
            Lang.set(language)
            javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري") }
            val field = GameViewModel::class.java.getDeclaredField("_state").apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val flow = field.get(model) as kotlinx.coroutines.flow.MutableStateFlow<UiState>
            fun set(f: (UiState) -> UiState) = javax.swing.SwingUtilities.invokeAndWait { flow.value = f(flow.value) }
            set { it.copy(dinars = 1250, progress = progress, myId = "me") }
            val tag = "${language.code}-fs${(scale * 100).toInt()}-$name"
            runCatching {
                runDesktopComposeUiTest(size.first * 2, size.second * 2) {
                    mainClock.autoAdvance = false
                    setContent {
                        CompositionLocalProvider(LocalDensity provides Density(2f, scale)) {
                            TeeraTheme(dark = true) {
                                androidx.compose.foundation.layout.Box(
                                    androidx.compose.ui.Modifier.fillMaxSize().testTag("screen"),
                                ) { TeeraApp(sound = null, viewModel = model) }
                            }
                        }
                    }
                    mainClock.advanceTimeBy(1500)
                    shot("$tag-01-home")
                    for ((tab, n) in listOf("QUESTS" to "02", "LEAGUE" to "03", "SHOP" to "04")) {
                        runCatching { onNodeWithTag("tab:$tab").performClick() }
                        lift()
                        mainClock.advanceTimeBy(900)
                        set { it.copy(dinars = 1250, progress = progress) }
                        mainClock.advanceTimeBy(600)
                        shot("$tag-$n-${tab.lowercase()}")
                    }
                    runCatching { onNodeWithTag("tab:HOME").performClick() }
                    lift()
                    mainClock.advanceTimeBy(600)
                    javax.swing.SwingUtilities.invokeAndWait { model.showProfile() }
                    mainClock.advanceTimeBy(1200)
                    shot("$tag-05-profile")
                    set { it.copy(screen = Screen.Friends) }
                    mainClock.advanceTimeBy(1200)
                    shot("$tag-06-friends")
                    set { it.copy(screen = Screen.Ranking) }
                    mainClock.advanceTimeBy(1200)
                    shot("$tag-07-ranking")
                    javax.swing.SwingUtilities.invokeAndWait { model.showRules() }
                    mainClock.advanceTimeBy(1200)
                    shot("$tag-08-rules")
                    javax.swing.SwingUtilities.invokeAndWait { model.showTutorial() }
                    mainClock.advanceTimeBy(1200)
                    shot("$tag-09-tutorial")
                    // The friends' room before the deal, as in Ali's iPhone picture: you alone, three chairs free.
                    val rules = com.teera.core.Rules()
                    set {
                        it.copy(
                            screen = Screen.Lobby, offline = false,
                            room = com.teera.core.RoomInfo(
                                code = "YJW4", hostId = "me", rules = rules, name = "طاولة علي",
                                seats = listOf(
                                    com.teera.core.Seat(0, "me", "علي البصري"), com.teera.core.Seat(1, "", ""),
                                    com.teera.core.Seat(2, "", ""), com.teera.core.Seat(3, "", ""),
                                ),
                            ),
                        )
                    }
                    mainClock.advanceTimeBy(1200)
                    shot("$tag-10-room-alone")
                    // The same room full, with long names and a bot.
                    set {
                        it.copy(
                            room = it.room?.copy(
                                seats = listOf(
                                    com.teera.core.Seat(0, "me", "علي البصري"),
                                    com.teera.core.Seat(1, "p1", "عبدالرحمن الموسوي"),
                                    com.teera.core.Seat(2, "p2", "مصطفى عبد الحسين"),
                                    com.teera.core.Seat(3, "", "بوت", isBot = true),
                                ),
                            ),
                        )
                    }
                    mainClock.advanceTimeBy(1200)
                    shot("$tag-11-room-full")
                    set { it.copy(screen = Screen.Menu, room = null) }
                    mainClock.advanceTimeBy(600)
                    javax.swing.SwingUtilities.invokeAndWait { model.playOffline() }
                    mainClock.advanceTimeBy(4000)
                    shot("$tag-12-table")
                }
            }.onFailure { File(out, "$tag.error.txt").writeText(it.stackTraceToString()) }
            model.close()
        }
        Lang.set(Language.AR)
    }

    /**
     * The friends' room only (alignment round 1, Dec 27): alone, full with long names and a bot,
     * a Wi-Fi table, and a table the server is filling, on every size, language and text size.
     * gradlew :desktop:test --tests '*AlignSweep.room*' -Pteera.screens=<dir> -Pteera.audit=1 [-Pteera.lang=ar]
     */
    @Test
    fun room() {
        if (out == null) return
        val onlyLang = System.getProperty("teera.lang")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        val languages = Language.entries.filter { onlyLang.isEmpty() || it.code in onlyLang }
        val scales = System.getProperty("teera.fontScale")?.split(',')?.mapNotNull { it.trim().toFloatOrNull() }?.takeIf { it.isNotEmpty() } ?: listOf(1f, 1.3f)
        val onlySizes = System.getProperty("teera.sizes")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        val sizes = allSizes.filter { onlySizes.isEmpty() || it.first in onlySizes }
        val rules = com.teera.core.Rules()
        val alone = listOf(
            com.teera.core.Seat(0, "me", "علي البصري"), com.teera.core.Seat(1, "", ""),
            com.teera.core.Seat(2, "", ""), com.teera.core.Seat(3, "", ""),
        )
        val full = listOf(
            com.teera.core.Seat(0, "me", "علي البصري"),
            com.teera.core.Seat(1, "p1", "عبدالرحمن الموسوي"),
            com.teera.core.Seat(2, "p2", "مصطفى عبد الحسين"),
            com.teera.core.Seat(3, "", "بوت", isBot = true),
        )
        for (language in languages) for (scale in scales) for ((name, size) in sizes) {
            Lang.set(language)
            val model = GameViewModel(DesktopApp(kotlin.io.path.createTempDirectory("teera-room").toFile()))
            Lang.set(language)
            javax.swing.SwingUtilities.invokeAndWait { model.setName("علي البصري") }
            val field = GameViewModel::class.java.getDeclaredField("_state").apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val flow = field.get(model) as kotlinx.coroutines.flow.MutableStateFlow<UiState>
            fun set(f: (UiState) -> UiState) = javax.swing.SwingUtilities.invokeAndWait { flow.value = f(flow.value) }
            val room = com.teera.core.RoomInfo(code = "YJW4", hostId = "me", rules = rules, name = "طاولة علي", seats = alone)
            set { it.copy(myId = "me", screen = Screen.Lobby, offline = false, room = room) }
            val tag = "${language.code}-fs${(scale * 100).toInt()}-$name"
            runCatching {
                runDesktopComposeUiTest(size.first * 2, size.second * 2) {
                    mainClock.autoAdvance = false
                    setContent {
                        CompositionLocalProvider(LocalDensity provides Density(2f, scale)) {
                            TeeraTheme(dark = true) {
                                androidx.compose.foundation.layout.Box(
                                    androidx.compose.ui.Modifier.fillMaxSize().testTag("screen"),
                                ) { TeeraApp(sound = null, viewModel = model) }
                            }
                        }
                    }
                    mainClock.advanceTimeBy(1500)
                    shot("$tag-10-room-alone")
                    set { it.copy(room = room.copy(seats = full)) }
                    mainClock.advanceTimeBy(1200)
                    shot("$tag-11-room-full")
                    set { it.copy(offline = true, wifiAddress = "192.168.1.5", room = room.copy(seats = full)) }
                    mainClock.advanceTimeBy(1200)
                    shot("$tag-13-room-wifi")
                    set { it.copy(offline = false, wifiAddress = null, room = room.copy(matchmade = true, hostId = "", seats = alone.take(2) + listOf(com.teera.core.Seat(2, "", ""), com.teera.core.Seat(3, "", "")))) }
                    mainClock.advanceTimeBy(1200)
                    shot("$tag-14-room-matchmade")
                }
            }.onFailure { File(out, "$tag.error.txt").writeText(it.stackTraceToString()) }
            model.close()
        }
        Lang.set(Language.AR)
    }
}
