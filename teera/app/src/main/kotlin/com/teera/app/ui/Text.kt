package com.teera.app.ui

import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit

/**
 * The game's Text: Material's own, with the words in the player's language ([tr]).
 * Every screen imports this one in place of androidx.compose.material3.Text.
 */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) = androidx.compose.material3.Text(
    tr(text), modifier, color, fontSize, fontStyle, fontWeight, fontFamily, letterSpacing, textDecoration,
    textAlign, lineHeight, overflow, softWrap, maxLines, minLines, onTextLayout, style,
)

@Composable
fun Text(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    inlineContent: Map<String, InlineTextContent> = mapOf(),
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current,
) = androidx.compose.material3.Text(
    trAnnotated(text), modifier, color, fontSize, fontStyle, fontWeight, fontFamily, letterSpacing, textDecoration,
    textAlign, lineHeight, overflow, softWrap, maxLines, minLines, inlineContent, onTextLayout, style,
)

/**
 * A styled line in the player's language: each styled run is looked up on its own, so a
 * bold word keeps its style. Inline pictures (emoji placeholders) pass through untouched.
 */
fun trAnnotated(text: AnnotatedString): AnnotatedString {
    if (Lang.current == Language.AR) return text
    val plain = tr(text.text)
    val marks = text.getStringAnnotations(0, text.length)
    if (text.spanStyles.isEmpty() && text.paragraphStyles.isEmpty() && marks.isEmpty()) {
        return if (plain == text.text) text else AnnotatedString(plain)
    }
    // Cut the line where its styles start and end, translate each cut, keep its styles.
    // A cut with an inline picture or link on it stays as it is.
    val cuts = mutableSetOf(0, text.length)
    text.spanStyles.forEach { cuts += it.start; cuts += it.end }
    marks.forEach { cuts += it.start; cuts += it.end }
    val points = cuts.filter { it in 0..text.length }.sorted()
    return androidx.compose.ui.text.buildAnnotatedString {
        for (i in 0 until points.size - 1) {
            val a = points[i]; val b = points[i + 1]
            if (a >= b) continue
            val piece = text.subSequence(a, b)
            val marked = marks.any { it.start < b && it.end > a }
            val words = if (marked) piece.text else tr(piece.text)
            if (words == piece.text) append(piece) else {
                val start = length
                append(words)
                piece.spanStyles.forEach { addStyle(it.item, start, length) }
            }
        }
    }
}
