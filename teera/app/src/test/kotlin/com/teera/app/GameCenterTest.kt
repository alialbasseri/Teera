package com.teera.app

import android.content.ComponentName
import android.content.pm.PackageManager
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import com.teera.core.Board
import com.teera.core.Phase
import com.teera.core.PlayerView
import com.teera.core.Rules
import com.teera.core.Seat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Item 21: Teera opened from a game center (Realme's Game Space, Samsung's Game Launcher)
 * keeps the screen lit while a game is on, and its icon entries are always one and only one.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GameCenterTest {
    private fun view(spectating: Boolean = false) = PlayerView(
        roomCode = "T", rules = Rules.DEFAULT,
        seats = (0..3).map { Seat(it, "p$it", "P$it") },
        yourSeat = 0, hand = emptyList(), handCounts = listOf(7, 7, 7, 7),
        board = Board(), turn = 0, actingSeat = 0, phase = Phase.IN_PLAY,
        scores = listOf(0, 0), alerts = listOf(0, 0), gameNumber = 1, spectating = spectating,
    )

    @Test
    fun whatKeepsTheScreenLit() {
        assertEquals(GameAwake.Kind.NONE, GameAwake.kindOf(UiState(screen = Screen.Menu)))
        assertEquals(GameAwake.Kind.NONE, GameAwake.kindOf(UiState(screen = Screen.Profile)))
        assertEquals(GameAwake.Kind.WAITING, GameAwake.kindOf(UiState(screen = Screen.Lobby)))
        assertEquals(GameAwake.Kind.PLAYING_ONLINE, GameAwake.kindOf(UiState(screen = Screen.Table, view = view())))
        assertEquals(GameAwake.Kind.PLAYING_OFFLINE, GameAwake.kindOf(UiState(screen = Screen.Table, view = view(), offline = true)))
        assertEquals(GameAwake.Kind.WATCHING, GameAwake.kindOf(UiState(screen = Screen.Table, view = view(spectating = true))))
        assertEquals(GameAwake.Kind.AD, GameAwake.kindOf(UiState(screen = Screen.Table, view = view(), adShowing = true)))
    }

    @Test
    fun theWindowItselfStaysLitWhileAGameIsOn() {
        val activity = Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        val lit = { activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0 }
        assertFalse(lit())
        GameAwake.apply(activity, GameAwake.Kind.PLAYING_ONLINE)
        assertTrue(lit())
        // Applied again (back from a game center's panel): still lit, nothing else touched.
        GameAwake.apply(activity, GameAwake.Kind.PLAYING_ONLINE)
        assertTrue(lit())
        GameAwake.apply(activity, GameAwake.Kind.WAITING)
        assertTrue(lit())
        GameAwake.apply(activity, GameAwake.Kind.AD)
        assertTrue(lit())
        GameAwake.apply(activity, GameAwake.Kind.NONE)
        assertFalse(lit())
    }

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val pm = context.packageManager
    private val default = ComponentName(context.packageName, "com.teera.app.DefaultIcon")
    private val winter = ComponentName(context.packageName, "com.teera.app.WinterIcon")
    private fun on(c: ComponentName) = pm.getComponentEnabledSetting(c).let {
        it == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
            (it == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && c == default)
    }
    private fun set(c: ComponentName, enabled: Boolean) = pm.setComponentEnabledSetting(
        c,
        if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        PackageManager.DONT_KILL_APP,
    )

    @Test
    fun theSeasonIconSwitchesAndBack() {
        SeasonIcon.apply(context, winter = true)
        assertTrue(on(winter)); assertFalse(on(default))
        SeasonIcon.apply(context, winter = false)
        assertTrue(on(default)); assertFalse(on(winter))
    }

    @Test
    fun noIconOrTwoIconsIsPutRight() {
        set(default, false); set(winter, false)
        SeasonIcon.repair(context)
        assertTrue(on(default)); assertFalse(on(winter))

        set(default, true); set(winter, true)
        SeasonIcon.repair(context)
        assertTrue(on(default)); assertFalse(on(winter))

        // One entry on is left alone, the winter one included.
        set(default, false); set(winter, true)
        SeasonIcon.repair(context)
        assertTrue(on(winter)); assertFalse(on(default))
    }

    @Test
    fun whichGameCenterOpenedTeera() {
        assertEquals("realme", GameCenters.brandOf("com.oplus.games", "realme"))
        assertEquals("oppo", GameCenters.brandOf("com.coloros.gamespaceui", "OPPO"))
        assertEquals("oneplus", GameCenters.brandOf("com.oplus.games", "OnePlus"))
        assertEquals("samsung", GameCenters.brandOf("com.samsung.android.game.gamehome", "samsung"))
        assertEquals("xiaomi", GameCenters.brandOf("com.miui.securitycenter", "Xiaomi"))
        assertEquals("huawei", GameCenters.brandOf("com.huawei.gameassistant", "HUAWEI"))
        assertEquals("other", GameCenters.brandOf("com.example.gamebooster", "Nokia"))
        // The home screen, a link or Teera itself is not a game center.
        assertEquals(null, GameCenters.brandOf("com.google.android.apps.nexuslauncher", "Google"))
        assertEquals(null, GameCenters.brandOf("com.sec.android.app.launcher", "samsung"))
        assertEquals(null, GameCenters.brandOf("com.teera.app.debug", "realme"))
        assertEquals(null, GameCenters.brandOf(null, "realme"))
        // What the page accepts as a tap's name: letters, then a short word.
        listOf("realme", "transsion", "redmagic", "other").forEach { assertTrue(Regex("[a-z]{2,12}(:[A-Za-z0-9_-]{1,24})?").matches("gamecenter:$it")) }
    }
}
