package com.teera.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.teera.core.TableViews

/**
 * Which of the three table views this player sees (TableViews): their own pick from the
 * table's ⋮ menu, kept on the phone, or else the one the admin page set. The view model keeps
 * [adminDefault] in step with the server and saves a pick with [onPick].
 */
object TableViewNow {
    var adminDefault by mutableStateOf(TableViews.ROW)
    var chosen by mutableStateOf<String?>(null)
    var onPick: (String) -> Unit = {}

    val current: String get() = TableViews.valid(chosen ?: adminDefault)

    fun pick(view: String) {
        chosen = TableViews.valid(view)
        onPick(chosen!!)
    }
}
