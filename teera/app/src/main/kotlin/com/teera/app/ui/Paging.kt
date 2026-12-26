@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.teera.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.teera.app.ui.theme.Felt
import kotlinx.coroutines.launch

/*
 * Nothing in Teera scrolls up and down: what does not fit goes on to the next page,
 * swiped sideways, with an arrow to press and a dot for each page so it is plain that
 * there is more.
 */

/** The arrow and the dots under paged content; nothing when there is only one page. */
@Composable
fun PageDots(state: PagerState, modifier: Modifier = Modifier) {
    if (state.pageCount <= 1) return
    val scope = rememberCoroutineScope()
    Row(
        modifier.fillMaxWidth().height(PAGE_FOOT).testTag("pages"),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PageArrow(back = true, enabled = state.currentPage > 0) {
            scope.launch { state.animateScrollToPage(state.currentPage - 1) }
        }
        repeat(state.pageCount.coerceAtMost(12)) { page ->
            val on = page == state.currentPage
            Box(
                Modifier
                    .size(if (on) 9.dp else 7.dp)
                    .clip(CircleShape)
                    .background(if (on) Home3.GoldMid else Felt.Muted.copy(alpha = 0.5f)),
            )
        }
        PageArrow(back = false, enabled = state.currentPage < state.pageCount - 1) {
            scope.launch { state.animateScrollToPage(state.currentPage + 1) }
        }
    }
}

@Composable
private fun PageArrow(back: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(30.dp)
            .clip(CircleShape)
            .border(1.dp, Home3.Edge.copy(alpha = if (enabled) 1f else 0.3f), CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(if (back) "page-back" else "page-next"),
        contentAlignment = Alignment.Center,
    ) {
        // The icons turn round by themselves in right to left: "back" points right (to the
        // page before, which sits on the right) and "next" points left. Choosing the
        // other-handed icon as well, as before, turned them round twice, so both pointed in.
        Icon(
            if (back) Icons.AutoMirrored.Rounded.KeyboardArrowLeft else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = if (back) "الصفحة اللي قبل" else "الصفحة الجاية",
            tint = Home3.GoldMid.copy(alpha = if (enabled) 1f else 0.3f),
        )
    }
}

/** The room the arrow and dots take. */
private val PAGE_FOOT = 40.dp

/**
 * A list in pages: as many rows of [rowHeight] as fit the room on each, the next ones a
 * swipe away. [startAtEnd] opens on the last page (a chat, newest last).
 */
@Composable
fun <T> PagedList(
    items: List<T>,
    rowHeight: Dp,
    modifier: Modifier = Modifier,
    gap: Dp = 8.dp,
    startAtEnd: Boolean = false,
    row: @Composable (T) -> Unit,
) {
    BoxWithConstraints(modifier) {
        val room = if (maxHeight == Dp.Infinity) rowHeight * 6 else maxHeight
        val all = ((room + gap) / (rowHeight + gap)).toInt().coerceAtLeast(1)
        val perPage = if (items.size <= all) all else (((room - PAGE_FOOT) + gap) / (rowHeight + gap)).toInt().coerceAtLeast(1)
        val pages = items.chunked(perPage).ifEmpty { listOf(emptyList()) }
        val state = rememberPagerState(initialPage = if (startAtEnd) pages.lastIndex else 0) { pages.size }
        if (startAtEnd) LaunchedEffect(pages.size) { state.scrollToPage(pages.lastIndex) }
        Column(Modifier.fillMaxWidth()) {
            HorizontalPager(state, Modifier.fillMaxWidth().weight(1f, fill = false), verticalAlignment = Alignment.Top) { page ->
                Column(verticalArrangement = Arrangement.spacedBy(gap), modifier = Modifier.fillMaxWidth()) {
                    pages.getOrElse(page) { emptyList() }.forEach { row(it) }
                }
            }
            PageDots(state)
        }
    }
}

/**
 * Blocks of any height in pages: each block is measured, and as many as fit go on a page.
 * For pages of mixed content (the rules, a profile) that once scrolled.
 */
@Composable
fun PagedColumn(
    modifier: Modifier = Modifier,
    blocks: List<@Composable () -> Unit>,
    gap: Dp = 10.dp,
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    startAtEnd: Boolean = false,
) {
    SubcomposeLayout(modifier) { constraints ->
        val width = constraints.maxWidth
        val room = if (constraints.hasBoundedHeight) constraints.maxHeight else Int.MAX_VALUE
        val gapPx = gap.roundToPx()
        val foot = PAGE_FOOT.roundToPx()
        val loose = Constraints(maxWidth = width)
        val heights = blocks.mapIndexed { i, block ->
            // Measured only, never shown: kept out of what screen readers (and tests) see.
            subcompose("measure-$i") { Block(gap, horizontalAlignment, Modifier.clearAndSetSemantics {}, block) }.maxOfOrNull { it.measure(loose).height } ?: 0
        }
        fun split(limit: Int): List<IntRange> {
            val out = mutableListOf<IntRange>()
            var start = 0
            var used = 0
            heights.forEachIndexed { i, h ->
                val add = if (i == start) h else used + gapPx + h
                if (i > start && add > limit) {
                    out += start until i
                    start = i
                    used = h
                } else {
                    used = add
                }
            }
            if (blocks.isNotEmpty()) out += start until blocks.size
            return out.ifEmpty { listOf(IntRange.EMPTY) }
        }
        val whole = split(room)
        val pages = if (whole.size <= 1) whole else split(room - foot)
        val placeables = subcompose("pages") {
            val state = rememberPagerState(initialPage = if (startAtEnd) pages.lastIndex else 0) { pages.size }
            if (startAtEnd) LaunchedEffect(pages.size) { state.scrollToPage(pages.lastIndex) }
            Column(Modifier.fillMaxSize()) {
                HorizontalPager(state, Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.Top) { page ->
                    Column(
                        Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(gap),
                        horizontalAlignment = horizontalAlignment,
                    ) { pages.getOrElse(page) { IntRange.EMPTY }.forEach { Block(gap, horizontalAlignment, Modifier, blocks[it]) } }
                }
                PageDots(state)
            }
        }.map {
            // One page takes only the room its blocks need; more pages take it all.
            val content = heights.sum() + gapPx * (blocks.size - 1).coerceAtLeast(0)
            val tall = if (pages.size > 1 && constraints.hasBoundedHeight) room else minOf(content, room)
            it.measure(Constraints.fixed(width, maxOf(tall, constraints.minHeight)))
        }
        layout(width, placeables.maxOfOrNull { it.height } ?: 0) { placeables.forEach { it.place(0, 0) } }
    }
}

/** One block, measured and shown the same way: a block may hold more than one thing. */
@Composable
private fun Block(gap: Dp, align: Alignment.Horizontal, modifier: Modifier, block: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap), horizontalAlignment = align) { block() }
}

/** What goes into a [PagedLazy], said the way a list that scrolled said it. */
class PagedScope {
    internal val blocks = mutableListOf<@Composable () -> Unit>()
    fun item(key: Any? = null, content: @Composable () -> Unit) { blocks += content }
    fun items(count: Int, key: ((Int) -> Any)? = null, content: @Composable (Int) -> Unit) {
        repeat(count) { i -> blocks += { content(i) } }
    }
    fun <T> items(list: List<T>, key: ((T) -> Any)? = null, content: @Composable (T) -> Unit) {
        list.forEach { x -> blocks += { content(x) } }
    }
    fun <T> itemsIndexed(list: List<T>, key: ((Int, T) -> Any)? = null, content: @Composable (Int, T) -> Unit) {
        list.forEachIndexed { i, x -> blocks += { content(i, x) } }
    }
}

/** A list that once scrolled, now in pages: same building words as before. */
@Composable
fun PagedLazy(
    modifier: Modifier = Modifier,
    state: Any? = null,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(8.dp),
    startAtEnd: Boolean = false,
    content: PagedScope.() -> Unit,
) {
    val blocks = PagedScope().apply(content).blocks
    PagedColumn(modifier, blocks, gap = verticalArrangement.spacing, horizontalAlignment = Alignment.Start, startAtEnd = startAtEnd)
}

/** Space under paged content so the last row is never hidden behind something floating. */
fun Modifier.pagePadding(): Modifier = this.padding(bottom = 4.dp)
