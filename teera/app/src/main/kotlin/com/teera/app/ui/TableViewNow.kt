package com.teera.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.teera.core.TableViews

/**
 * Which of the four table views this player sees (TableViews): their own pick from the
 * table's ⋮ menu, kept on the phone, or else the one the admin page set for a phone, or for a
 * tablet or a computer. The view model keeps
 * [adminDefault] in step with the server and saves a pick with [onPick].
 */
object TableViewNow {
    var adminDefault by mutableStateOf(TableViews.ROW)
    /** The admin page's view for tablets and computers; empty: the same as [adminDefault]. */
    var adminDefaultBig by mutableStateOf("")
    /** The old table bends its rows past this many bones across (0: never), from the admin page. */
    var oldBendUnits by mutableStateOf(TableViews.OLD_BEND_UNITS)
    var chosen by mutableStateOf<String?>(null)
    var onPick: (String) -> Unit = {}
    /** Whether this screen is a tablet's or a computer's (600 dp or more on its short side); the table sets it. */
    var bigScreen by mutableStateOf(false)

    val current: String get() = currentFor(bigScreen)

    /** The view on a screen that is [big] (a tablet or a computer) or not. */
    fun currentFor(big: Boolean): String = TableViews.valid(
        chosen ?: adminDefaultBig.takeIf { big && it in TableViews.ALL } ?: adminDefault,
    )

    /** A tablet or a computer: 600 dp or more on the screen's short side. */
    const val BIG_SCREEN_DP = 600

    fun pick(view: String) {
        chosen = TableViews.valid(view)
        onPick(chosen!!)
    }
}
