package com.teera.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.teera.app.ui.theme.Felt
import com.teera.core.Arm
import com.teera.core.Board
import com.teera.core.Domino
import com.teera.core.TableViews

/**
 * The ⋮ menu's choice of how the table looks: each of the four views drawn small with the same
 * bones on it, so a player sees what a view does before picking it (item 23). The little tables
 * are the game's own felt and bones (FeltBed, BoardView), the players their gold rings and dark
 * cards, nothing drawn from outside the game.
 */
@Composable
internal fun TableViewPicker(current: String, onPick: (String) -> Unit) {
    val board = remember { sampleBoard() }
    Plaque {
        Text("طريقة عرض الطاولة", color = Felt.Brass, style = MaterialTheme.typography.headlineSmall)
        Text(
            "نفس الأحجار بكل عرض؛ اللي يتغير مكان اللاعبين وحجمهم وحجم الأحجار.",
            color = Felt.Muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        // Two by two: the order of TableViews.ALL, start to end, so B (the game's own) comes first.
        Column(Modifier.widthIn(max = 380.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TableViews.ALL.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { v ->
                        ViewChoice(v, on = v == current, board = board, onPick = onPick, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewChoice(view: String, on: Boolean, board: Board, onPick: (String) -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .clip(shape)
            .background(if (on) Felt.Brass.copy(alpha = 0.16f) else Color.Transparent)
            .border(if (on) 2.dp else 1.dp, if (on) Felt.Brass else Felt.Muted.copy(alpha = 0.6f), shape)
            .clickable { onPick(view) }
            .semantics { role = Role.RadioButton; selected = on }
            .padding(6.dp)
            .testTag("table-view-$view"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MiniTable(view, board, Modifier.fillMaxWidth().aspectRatio(0.78f))
        Spacer(Modifier.height(5.dp))
        Text(
            letterOf(view) + "  " + TableViews.nameOf(view),
            color = if (on) Felt.Brass else Felt.Parchment,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The letter the admin page and the review give each view. */
private fun letterOf(view: String) = when (view) {
    TableViews.EDGES -> "A"
    TableViews.CAMERA -> "C"
    TableViews.OLD -> "D"
    else -> "B"
}

/** One view drawn small: the felt, where the three others sit, and the same bones laid as that view lays them. */
@Composable
private fun MiniTable(view: String, board: Board, modifier: Modifier) {
    val rowView = view == TableViews.ROW
    val old = view == TableViews.OLD
    val sideFace = if (old) 13.dp else 9.dp
    val sideColumn = if (old) 18.dp else 13.dp
    Box(modifier.clip(RoundedCornerShape(10.dp)).border(1.dp, Felt.Brass.copy(alpha = 0.5f), RoundedCornerShape(10.dp))) {
        FeltBed(Modifier.fillMaxSize())
        BoardView(
            board = board,
            bare = true,
            modifier = Modifier.fillMaxSize().padding(
                top = if (rowView) 26.dp else 22.dp,
                bottom = 8.dp,
                start = if (rowView) 4.dp else sideColumn + 5.dp,
                end = if (rowView) 4.dp else sideColumn + 5.dp,
            ),
            unitsAcross = if (rowView) SNAKE_UNITS_ACROSS else 10.5f,
            focusEnds = view == TableViews.CAMERA,
            straight = old,
            bendBelowUnits = TableViewNow.oldBendUnits.toFloat(),
        )
        if (rowView) {
            Row(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal = 5.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) { repeat(3) { MiniSeat(Modifier.weight(1f).height(17.dp), face = 8.dp, across = true) } }
        } else {
            MiniSeat(Modifier.align(Alignment.TopCenter).padding(top = 5.dp).width(46.dp).height(13.dp), face = if (old) 11.dp else 8.dp, across = true)
            MiniSeat(Modifier.align(Alignment.CenterStart).padding(start = 4.dp).width(sideColumn).height(46.dp), face = sideFace, across = false)
            MiniSeat(Modifier.align(Alignment.CenterEnd).padding(end = 4.dp).width(sideColumn).height(46.dp), face = sideFace, across = false)
        }
    }
}

/** A seat drawn small: the dark card with the gold ring of the picture on it. */
@Composable
private fun MiniSeat(modifier: Modifier, face: Dp, across: Boolean) {
    val card = RoundedCornerShape(4.dp)
    Box(
        modifier.clip(card).background(Color(0xF0150D06)).border(0.5.dp, Felt.Brass.copy(alpha = 0.5f), card),
        contentAlignment = if (across) Alignment.CenterStart else Alignment.TopCenter,
    ) {
        Box(
            Modifier.padding(if (across) 2.dp else 0.dp).padding(top = if (across) 0.dp else 3.dp)
                .size(face).clip(CircleShape).background(Felt.Lapis).border(1.dp, Felt.Brass, CircleShape),
        )
    }
}

/**
 * The bones every little table shows: a game played on with the same rules as the table, far
 * enough for the rows of B, A and C to turn and for two doubles to lie across the line.
 */
internal fun sampleBoard(): Board {
    val random = kotlin.random.Random(37)
    val pool = (0..6).flatMap { a -> (a..6).map { b -> Domino.of(a, b) } }.toMutableList()
    pool.remove(Domino.of(6, 6))
    var board = Board().open(Domino.of(6, 6))
    while (board.size < 16) {
        val arm = Arm.ALL[random.nextInt(4)]
        val fits = pool.filter { board.accepts(it, arm) }
        if (fits.isEmpty()) { if (Arm.ALL.none { a -> pool.any { board.accepts(it, a) } }) break else continue }
        val pick = fits[random.nextInt(fits.size)]
        board = board.place(pick, arm)
        pool.remove(pick)
    }
    return board
}
