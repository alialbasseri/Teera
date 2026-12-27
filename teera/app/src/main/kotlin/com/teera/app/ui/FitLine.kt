package com.teera.app.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.isSpecified

/**
 * One line of words that gets a little smaller (down to [minScale]) rather than run past the
 * width it is given or be cut, as with a long name or a long translation at the phone's big text
 * (alignment round, Dec 27). At its usual size, where it fits, nothing changes. Only a line still
 * too long at the smallest size ends in «…».
 */
@Composable
internal fun FitLine(
    text: String,
    color: Color,
    style: TextStyle,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Center,
    minScale: Float = 0.7f,
    /** Shown instead where [text] does not fit even at [minScale], as a first name alone for a long name. */
    short: String? = null,
) {
    BoxWithConstraints(modifier) {
        val measurer = rememberTextMeasurer()
        val max = constraints.maxWidth
        // Measured as shown: in the player's language (the game's Text translates the same way).
        val shown = tr(text)
        val shortShown = short?.let { tr(it) }
        val (words, fitted) = remember(shown, shortShown, style, max, measurer, minScale) {
            fun sized(k: Float) = style.copy(
                fontSize = if (style.fontSize.isSpecified) style.fontSize * k else style.fontSize,
                lineHeight = if (style.lineHeight.isSpecified) style.lineHeight * k else style.lineHeight,
            )
            fun wide(t: String, k: Float) = measurer.measure(t, sized(k), maxLines = 1, softWrap = false).size.width > max
            fun fit(t: String): Float {
                var k = 1f
                if (constraints.hasBoundedWidth) while (k > minScale + 0.001f && wide(t, k)) k -= 0.05f
                return k
            }
            val k = fit(shown)
            if (shortShown != null && constraints.hasBoundedWidth && wide(shown, k)) short!! to sized(fit(shortShown))
            else text to sized(k)
        }
        Text(words, color = color, style = fitted, textAlign = textAlign, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * A size for words inside a box of fixed size (a button, a badge): it follows the phone's text
 * size only up to [max] (1.1x), so the words stay inside the box (as item 18 did for the room's
 * rule buttons). At the usual text size nothing changes.
 */
@Composable
internal fun androidx.compose.ui.unit.TextUnit.capped(max: Float = 1.1f): androidx.compose.ui.unit.TextUnit {
    val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    return if (scale <= max || !this.isSpecified) this else this * (max / scale)
}
