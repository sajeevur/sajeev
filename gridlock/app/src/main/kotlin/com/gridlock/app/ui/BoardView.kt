package com.gridlock.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import com.gridlock.app.TurnEvent
import com.gridlock.domain.Board
import com.gridlock.domain.GameEngine
import com.gridlock.domain.GameState
import com.gridlock.domain.Pos
import com.gridlock.domain.TurnBreakdown
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

private const val N = Board.SIZE

/**
 * The 5x5 board. Everything is drawn on one Canvas, and animation values are read only inside
 * the draw lambda, so animations redraw without recomposing (smooth on low-end phones).
 *
 * Touch: press to preview the chain and score, slide to move the preview, lift to place,
 * lift off the board to cancel. Screen readers get one node per cell with a "place" action.
 */
@Composable
fun BoardView(
    game: GameState,
    selectedHand: Int,
    hover: Pos?,
    preview: TurnBreakdown?,
    armed: Pos?,
    event: TurnEvent?,
    reduceMotion: Boolean,
    enabled: Boolean,
    onHover: (Pos?) -> Unit,
    onRelease: (Pos?) -> Unit,
    onAccessiblePlace: (Pos) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPalette.current
    val measurer = rememberTextMeasurer(cacheSize = 48)
    val hoverCb by rememberUpdatedState(onHover)
    val releaseCb by rememberUpdatedState(onRelease)

    val anim = remember { Animatable(1f) }
    LaunchedEffect(event?.id) {
        if (event == null) { anim.snapTo(1f); return@LaunchedEffect }
        anim.snapTo(0f)
        anim.animateTo(1f, tween(durationMillis = if (reduceMotion) 1 else 900, easing = LinearEasing))
    }

    Box(
        modifier
            .aspectRatio(1f)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                fun cellAt(o: Offset): Pos? {
                    val c = (o.x / (size.width / N.toFloat())).toInt()
                    val r = (o.y / (size.height / N.toFloat())).toInt()
                    return if (o.x < 0 || o.y < 0 || r !in 0 until N || c !in 0 until N) null else Pos(r, c)
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var cell = cellAt(down.position)
                    var released = false
                    hoverCb(cell)
                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) {
                                released = true
                                releaseCb(cellAt(ch.position))
                                break
                            }
                            val now = cellAt(ch.position)
                            if (now != cell) { cell = now; hoverCb(now) }
                            ch.consume()
                        }
                    } finally {
                        if (!released) releaseCb(null) // gesture cancelled: never place by accident
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cell = size.width / N
            val gap = cell * 0.06f
            val p = anim.value

            // Cells.
            for (pos in Pos.ALL) {
                val tl = Offset(pos.c * cell + gap / 2, pos.r * cell + gap / 2)
                drawRoundRect(palette.cell, tl, Size(cell - gap, cell - gap), CornerRadius(cell * 0.16f))
                if (game.isLocked(pos)) drawLock(tl, cell - gap, palette.subtle)
            }

            // Preview highlight under the tiles.
            val previewColor = if (preview?.clears == true) palette.good else palette.accent
            if (preview != null) {
                for (pos in preview.chain) {
                    val tl = Offset(pos.c * cell + gap / 2, pos.r * cell + gap / 2)
                    drawRoundRect(previewColor.copy(alpha = 0.22f), tl, Size(cell - gap, cell - gap), CornerRadius(cell * 0.16f))
                }
            }

            // Tiles on the board, with the newest move animating in.
            val e = event
            for ((pos, tile) in game.board.tiles()) {
                val tl = Offset(pos.c * cell, pos.r * cell)
                var scale = 1f
                if (e != null && pos == e.turn.placed && p < 1f) {
                    scale = if (e.turn.clears) easeOutBack(((p - 0.30f) / 0.35f).coerceIn(0f, 1f))
                    else easeOutBack((p / 0.30f).coerceIn(0f, 1f))
                }
                drawTile(tile.suit, tile.value, tl, cell, palette, measurer, scale = scale)
            }
            // Cleared tiles shrink away.
            if (e != null && e.cleared.isNotEmpty() && p < 0.4f) {
                val t = (p / 0.4f).coerceIn(0f, 1f)
                for ((pos, tile) in e.cleared) {
                    drawTile(tile.suit, tile.value, Offset(pos.c * cell, pos.r * cell), cell, palette, measurer,
                        scale = 1f + 0.15f * t - 1.15f * t * t, alpha = 1f - t)
                }
            }

            // Preview: chain outline, ghost tile, score pill.
            if (preview != null && hover != null) {
                for (pos in preview.chain) {
                    val tl = Offset(pos.c * cell + gap / 2, pos.r * cell + gap / 2)
                    drawRoundRect(previewColor, tl, Size(cell - gap, cell - gap), CornerRadius(cell * 0.16f), style = Stroke(cell * 0.06f))
                }
                val tile = game.hand.getOrNull(selectedHand)
                if (tile != null) drawTile(tile.suit, tile.value, Offset(hover.c * cell, hover.r * cell), cell, palette, measurer, alpha = 0.6f)
                val label = (if (preview.clears) "CLEAR +" else "+") + preview.score
                drawPill(label, Offset(hover.c * cell + cell / 2, hover.r * cell - cell * 0.05f), cell, previewColor, palette.onAccent, measurer, size)
                if (armed == hover) {
                    drawPill("TAP AGAIN", Offset(hover.c * cell + cell / 2, (hover.r + 1) * cell + cell * 0.28f), cell * 0.8f,
                        palette.text, palette.background, measurer, size)
                }
            } else if (hover != null && GameEngine.preview(game, selectedHand, hover) == null) {
                // Pointing at a cell you can't use.
                val tl = Offset(hover.c * cell + gap / 2, hover.r * cell + gap / 2)
                drawRoundRect(palette.bad, tl, Size(cell - gap, cell - gap), CornerRadius(cell * 0.16f), style = Stroke(cell * 0.05f))
            }

            // Floating score after a move.
            if (e != null && p < 1f) {
                val rise = cell * 0.9f * (1f - (1f - p).pow(2))
                val alpha = if (p < 0.7f) 1f else 1f - (p - 0.7f) / 0.3f
                val color = if (e.turn.clears) palette.good else palette.accent
                drawPill("+${e.turn.score}", Offset(e.turn.placed.c * cell + cell / 2, e.turn.placed.r * cell + cell * 0.2f - rise),
                    cell * (if (e.turn.clears) 1.25f else 1f), color, palette.onAccent, measurer, size, alpha)
            }
        }

        AccessibilityLayer(game, selectedHand, enabled, onAccessiblePlace)
    }
}

/** One screen-reader node per cell, no touch handling (the board Box owns touch). Skips recomposition while hovering. */
@Composable
private fun AccessibilityLayer(game: GameState, selectedHand: Int, enabled: Boolean, onPlace: (Pos) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        for (r in 0 until N) Row(Modifier.fillMaxWidth().weight(1f)) {
            for (c in 0 until N) {
                val pos = Pos(r, c)
                val tile = game.board[pos]
                val pv = if (enabled) GameEngine.preview(game, selectedHand, pos) else null
                Box(
                    Modifier.weight(1f).fillMaxSize().semantics {
                        contentDescription = "Row ${r + 1}, column ${c + 1}: " + when {
                            tile != null -> "${tile.suit.label()} ${tile.value}"
                            game.isLocked(pos) -> "locked"
                            else -> "empty"
                        }
                        if (pv != null) {
                            onClick(label = "Place here for ${pv.score} points") { onPlace(pos); true }
                        }
                    },
                )
            }
        }
    }
}

private fun easeOutBack(t: Float): Float {
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val x = t - 1f
    return 1f + c3 * x * x * x + c1 * x * x
}

private fun DrawScope.drawLock(topLeft: Offset, side: Float, color: Color) {
    val inset = side * 0.3f
    val stroke = side * 0.06f
    drawLine(color, Offset(topLeft.x + inset, topLeft.y + inset), Offset(topLeft.x + side - inset, topLeft.y + side - inset), stroke)
    drawLine(color, Offset(topLeft.x + side - inset, topLeft.y + inset), Offset(topLeft.x + inset, topLeft.y + side - inset), stroke)
}

/** A rounded label centred horizontally at [anchor] (bottom edge at anchor.y), kept inside the canvas. */
private fun DrawScope.drawPill(
    text: String,
    anchor: Offset,
    cell: Float,
    bg: Color,
    fg: Color,
    measurer: TextMeasurer,
    canvas: Size,
    alpha: Float = 1f,
) {
    if (alpha <= 0.01f) return
    val layout = measurer.measure(text, TextStyle(color = fg, fontSize = (cell * 0.24f).toSp(), fontWeight = FontWeight.Black))
    val padX = cell * 0.12f
    val padY = cell * 0.05f
    val w = layout.size.width + 2 * padX
    val h = layout.size.height + 2 * padY
    val x = min(max(anchor.x - w / 2, 0f), canvas.width - w)
    val y = min(max(anchor.y - h, 0f), canvas.height - h)
    drawRoundRect(bg, Offset(x, y), Size(w, h), CornerRadius(h / 2), alpha = alpha)
    drawText(layout, topLeft = Offset(x + padX, y + padY), alpha = alpha)
}
