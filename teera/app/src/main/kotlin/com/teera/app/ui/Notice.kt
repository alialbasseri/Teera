package com.teera.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.teera.app.ui.theme.Felt

/**
 * A word from the game (a player left and a bot sits in for them, a link copied): a dark
 * plaque with a gold edge, like the table's own panels, at the top of the screen.
 */
@Composable
fun TeeraNotice(message: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .padding(horizontal = 16.dp)
            .widthIn(max = 520.dp)
            .shadow(10.dp, shape)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xF52A1B0E), Color(0xF5150D06))))
            .border(1.dp, Felt.Brass.copy(alpha = 0.75f), shape)
            .padding(horizontal = 16.dp, vertical = 9.dp)
            .testTag("notice"),
        contentAlignment = Alignment.Center,
    ) {
        Text(message, color = Felt.Parchment, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, maxLines = 2)
    }
}

/**
 * Where the game's words show, in its own look rather than the plain grey bar. While a player
 * sits at a table they show in the turn line's place at the foot of the felt ([TableNotice]),
 * where they cover no bone, no score and no ask; anywhere else, at the top of the screen.
 */
@Composable
fun TeeraSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(state, modifier) { data ->
        val text = data.visuals.message
        if (NoticeSpot.onTable) {
            DisposableEffect(text) {
                NoticeSpot.message = text
                onDispose { if (NoticeSpot.message == text) NoticeSpot.message = null }
            }
        } else {
            TeeraNotice(text)
        }
    }
}

/** Whether a player's table is showing, and the word from the game it shows now. */
object NoticeSpot {
    var onTable by mutableStateOf(false)
    var message by mutableStateOf<String?>(null)
}

/** A word from the game in the turn line's slot: the same plaque, sized like the turn line. */
@Composable
fun TableNotice(message: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .shadow(6.dp, shape)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xF52A1B0E), Color(0xF5150D06))))
            .border(1.dp, Felt.Brass.copy(alpha = 0.75f), shape)
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag("notice"),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            message,
            color = Felt.Parchment,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
