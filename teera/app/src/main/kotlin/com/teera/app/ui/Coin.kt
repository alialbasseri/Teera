package com.teera.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em

/** The dinar's mark in the game's words. */
internal const val COIN = "🪙"

/**
 * Words in which each «🪙» is the game's own gold coin, drawn, so the dinar shows the same on
 * every screen: Windows 10 and the desktop's fonts have no coin, and showed an empty box.
 */
@Composable
internal fun CoinText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    style: TextStyle = LocalTextStyle.current,
) {
    if (!text.contains(COIN)) {
        Text(text, modifier, color = color, fontSize = fontSize, fontWeight = fontWeight, textAlign = textAlign, maxLines = maxLines, overflow = overflow, style = style)
        return
    }
    // In the player's language first, then the coins put in (item 24).
    val parts = tr(text).split(COIN)
    val words = buildAnnotatedString {
        parts.forEachIndexed { i, part ->
            append(part)
            if (i < parts.lastIndex) appendInlineContent("coin", COIN)
        }
    }
    val coin = mapOf(
        "coin" to InlineTextContent(Placeholder(1.1.em, 1.1.em, PlaceholderVerticalAlign.TextCenter)) { DinarCoin(Modifier.fillMaxSize()) },
    )
    Text(
        words, modifier, color = color, fontSize = fontSize, fontWeight = fontWeight, textAlign = textAlign,
        maxLines = maxLines, overflow = overflow, inlineContent = coin, style = style,
    )
}

/** A gold coin: a warm face, a darker rim and a ring pressed into it. */
@Composable
internal fun DinarCoin(modifier: Modifier = Modifier) {
    Canvas(modifier.padding(1.dp)) { drawDinarCoin() }
}

/** The coin filling this canvas's square (the widget's lines draw it in place of 🪙). */
internal fun DrawScope.drawDinarCoin(c: Offset = center, r: Float = size.minDimension / 2) {
    drawCircle(
        Brush.radialGradient(
            listOf(Color(0xFFFFEDB0), Color(0xFFF2C14E), Color(0xFFB8861E)),
            center = c + Offset(-r * 0.35f, -r * 0.35f), radius = r * 1.5f,
        ),
        r, c,
    )
    drawCircle(Color(0xFF8A5A12), r - r * 0.06f, c, style = Stroke(r * 0.12f))
    drawCircle(Color(0xFFA97418).copy(alpha = 0.85f), r * 0.62f, c, style = Stroke(r * 0.1f))
}
