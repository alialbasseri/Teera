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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.graphics.graphicsLayer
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
            textAlign = TextAlign.Center, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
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

/**
 * One view drawn small: the felt, where the three others sit, and the same bones laid as that
 * view lays them. Laid out at a phone's table size and then shrunk as a whole, so the gold frame,
 * the cards and the bones keep the proportions they have at the table and nothing overlaps.
 */
@Composable
private fun MiniTable(view: String, board: Board, modifier: Modifier) {
    val rowView = view == TableViews.ROW
    val old = view == TableViews.OLD
    val sideColumn = if (old) 64.dp else 48.dp
    val sideFace = if (old) 40.dp else 28.dp
    val clear = 14.dp
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier.clip(RoundedCornerShape(10.dp)).border(1.dp, Felt.Brass.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        val shrink = minOf(maxWidth / MINI_W, maxHeight / MINI_H)
        Box(
            Modifier
                .requiredSize(MINI_W, MINI_H)
                .graphicsLayer { scaleX = shrink; scaleY = shrink },
        ) {
            FeltBed(Modifier.fillMaxSize())
            BoardView(
                board = board,
                bare = true,
                modifier = Modifier.fillMaxSize().padding(
                    top = if (rowView) 94.dp else 68.dp,
                    bottom = 24.dp,
                    start = if (rowView) clear else clear + sideColumn + 4.dp,
                    end = if (rowView) clear else clear + sideColumn + 4.dp,
                ),
                unitsAcross = if (rowView) SNAKE_UNITS_ACROSS else 10.5f,
                focusEnds = view == TableViews.CAMERA,
                straight = old,
                bendBelowUnits = TableViewNow.oldBendUnits.toFloat(),
            )
            if (rowView) {
                Row(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(start = clear, end = clear, top = clear + 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) { repeat(3) { MiniSeat(Modifier.weight(1f).height(72.dp), face = 26.dp, across = false) } }
            } else {
                MiniSeat(Modifier.align(Alignment.TopCenter).padding(top = clear).width(150.dp).height(48.dp), face = if (old) 40.dp else 28.dp, across = true)
                MiniSeat(Modifier.align(Alignment.CenterStart).padding(start = clear).width(sideColumn).height(if (old) 150.dp else 136.dp), face = sideFace, across = false)
                MiniSeat(Modifier.align(Alignment.CenterEnd).padding(end = clear).width(sideColumn).height(if (old) 150.dp else 136.dp), face = sideFace, across = false)
            }
        }
    }
}

/** The size the little tables are laid out at before they are shrunk: a phone's felt. */
private val MINI_W = 320.dp
private val MINI_H = 410.dp

/** A seat drawn small: the dark card with the gold ring of the picture set in it, as at the table. */
@Composable
private fun MiniSeat(modifier: Modifier, face: Dp, across: Boolean) {
    val card = RoundedCornerShape(12.dp)
    val look = Modifier.clip(card).background(Color(0xF0150D06)).border(1.dp, Felt.Brass.copy(alpha = 0.45f), card)
    if (across) {
        Box(modifier.then(look).padding(horizontal = 5.dp), contentAlignment = Alignment.CenterStart) {
            Box(Modifier.size(face).clip(CircleShape).background(Felt.Lapis).border(2.dp, Felt.Brass, CircleShape))
        }
    } else {
        // The picture set into the card's top edge, as the side and row cards have it.
        Box(modifier, contentAlignment = Alignment.TopCenter) {
            Box(Modifier.padding(top = face / 2).fillMaxSize().then(look))
            Box(Modifier.size(face).clip(CircleShape).background(Felt.Lapis).border(2.dp, Felt.Brass, CircleShape))
        }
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
