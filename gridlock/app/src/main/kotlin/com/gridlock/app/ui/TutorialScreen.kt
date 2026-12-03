package com.gridlock.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gridlock.domain.Suit
import kotlinx.coroutines.launch

private class Page(val title: String, val body: String, val picture: String, val cells: List<Cell?>, val cols: Int, val highlight: Set<Int>)
private class Cell(val suit: Suit, val value: Int)

private val C = Suit.CIRCLE
private val T = Suit.TRIANGLE
private val S = Suit.SQUARE
private val D = Suit.DIAMOND

private val PAGES = listOf(
    Page(
        "Make chains",
        "Place tiles from your hand on the board. Touching tiles (side by side, not diagonal) form a chain when they share the SAME SHAPE or the SAME NUMBER. Longer chains score much more.",
        "A shape chain of three triangles, and a number chain of two 3s",
        listOf(Cell(T, 2), Cell(T, 4), Cell(T, 1), null, Cell(C, 3), Cell(S, 3)), cols = 3, highlight = setOf(0, 1, 2),
    ),
    Page(
        "4 in a chain = clear",
        "A chain of 4 or more clears off the board for +25 bonus points, and leaves one stronger tile behind: the biggest number in the chain, plus one.",
        "Four squares in a row clear and merge into a square 5",
        listOf(Cell(S, 1), Cell(S, 4), Cell(S, 2), Cell(S, 3)), cols = 4, highlight = setOf(0, 1, 2, 3),
    ),
    Page(
        "Beat the target",
        "Reach each stage's target score before your moves run out. Between stages, pick a modifier: they boost your score in different ways. The board is never wiped, so keep it tidy!",
        "Press a cell to preview your score, lift your finger to place, slide off the board to cancel",
        listOf(Cell(D, 2), null, Cell(C, 1), null, Cell(D, 2), null), cols = 3, highlight = setOf(0, 4),
    ),
)

@Composable
fun TutorialScreen(onDone: () -> Unit) {
    val p = LocalPalette.current
    val pager = rememberPagerState { PAGES.size }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize().background(p.background), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 520.dp).fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("How to play", style = MaterialTheme.typography.labelMedium, color = p.subtle)
            HorizontalPager(pager, modifier = Modifier.weight(1f).fillMaxWidth()) { i ->
                val page = PAGES[i]
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
                    Picture(page)
                    Spacer(Modifier.height(28.dp))
                    Text(page.title, style = MaterialTheme.typography.headlineSmall, color = p.text, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Text(page.body, style = MaterialTheme.typography.bodyLarge, color = p.text, textAlign = TextAlign.Center)
                    if (i == 2) {
                        Spacer(Modifier.height(16.dp))
                        Text(page.picture, style = MaterialTheme.typography.bodyMedium, color = p.subtle, textAlign = TextAlign.Center)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 16.dp)) {
                repeat(PAGES.size) { i ->
                    Box(Modifier.size(10.dp).clip(CircleShape).background(if (i == pager.currentPage) p.accent else p.line))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                if (pager.currentPage > 0) {
                    SecondaryButton("Back", { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }, Modifier.weight(1f))
                }
                val last = pager.currentPage == PAGES.lastIndex
                Box(Modifier.weight(if (pager.currentPage > 0) 1.4f else 1f)) {
                    BigButton(if (last) "Got it, let's play" else "Next", {
                        if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                    })
                }
            }
        }
    }
}

@Composable
private fun Picture(page: Page) {
    val p = LocalPalette.current
    val measurer = rememberTextMeasurer()
    val rows = (page.cells.size + page.cols - 1) / page.cols
    val merge = page.title.startsWith("4")
    Canvas(
        Modifier.fillMaxWidth(if (merge) 0.95f else 0.7f).aspectRatio((page.cols + if (merge) 1.6f else 0f) / rows)
            .semantics { contentDescription = page.picture },
    ) {
        val cell = size.height / rows
        page.cells.forEachIndexed { i, c ->
            val tl = Offset((i % page.cols) * cell, (i / page.cols) * cell)
            drawRoundRect(p.cell, tl + Offset(cell * 0.03f, cell * 0.03f), Size(cell * 0.94f, cell * 0.94f), CornerRadius(cell * 0.16f))
            if (i in page.highlight) {
                drawRoundRect(p.good.copy(alpha = 0.22f), tl + Offset(cell * 0.03f, cell * 0.03f), Size(cell * 0.94f, cell * 0.94f), CornerRadius(cell * 0.16f))
                drawRoundRect(p.good, tl + Offset(cell * 0.03f, cell * 0.03f), Size(cell * 0.94f, cell * 0.94f), CornerRadius(cell * 0.16f), style = Stroke(cell * 0.05f))
            }
            if (c != null) drawTile(c.suit, c.value, tl, cell, p, measurer)
        }
        if (merge) {
            val x = page.cols * cell
            val y = cell / 2
            drawLine(p.subtle, Offset(x + cell * 0.12f, y), Offset(x + cell * 0.48f, y), strokeWidth = cell * 0.06f)
            drawLine(p.subtle, Offset(x + cell * 0.48f, y), Offset(x + cell * 0.34f, y - cell * 0.12f), strokeWidth = cell * 0.06f)
            drawLine(p.subtle, Offset(x + cell * 0.48f, y), Offset(x + cell * 0.34f, y + cell * 0.12f), strokeWidth = cell * 0.06f)
            drawTile(Suit.SQUARE, 5, Offset(x + cell * 0.6f, 0f), cell, p, measurer)
        }
    }
}
