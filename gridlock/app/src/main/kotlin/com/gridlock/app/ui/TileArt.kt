package com.gridlock.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import com.gridlock.domain.Suit
import com.gridlock.domain.TileSpec

/** Shape names for screen readers and text. */
fun Suit.label() = when (this) {
    Suit.CIRCLE -> "circle"
    Suit.TRIANGLE -> "triangle"
    Suit.SQUARE -> "square"
    Suit.DIAMOND -> "diamond"
}

/** Short glyph used inside text. */
fun Suit.glyph() = when (this) {
    Suit.CIRCLE -> "●"
    Suit.TRIANGLE -> "▲"
    Suit.SQUARE -> "■"
    Suit.DIAMOND -> "◆"
}

fun TileSpec.label() = "${suit.label()} $value"

/**
 * Draws one tile: a card with a big coloured shape and a bold number on top.
 * [topLeft]/[size] give the cell square; [scale] and [alpha] are for animations.
 */
fun DrawScope.drawTile(
    suit: Suit,
    value: Int,
    topLeft: Offset,
    size: Float,
    palette: Palette,
    measurer: TextMeasurer,
    scale: Float = 1f,
    alpha: Float = 1f,
    card: Boolean = true,
) {
    if (scale <= 0.01f || alpha <= 0.01f) return
    val center = Offset(topLeft.x + size / 2f, topLeft.y + size / 2f)
    scale(scale, pivot = center) {
        if (card) {
            val inset = size * 0.04f
            drawRoundRect(
                color = palette.surface,
                topLeft = Offset(topLeft.x + inset, topLeft.y + inset),
                size = Size(size - 2 * inset, size - 2 * inset),
                cornerRadius = CornerRadius(size * 0.16f),
                alpha = alpha,
            )
            drawRoundRect(
                color = palette.line,
                topLeft = Offset(topLeft.x + inset, topLeft.y + inset),
                size = Size(size - 2 * inset, size - 2 * inset),
                cornerRadius = CornerRadius(size * 0.16f),
                style = Stroke(width = size * 0.025f),
                alpha = alpha,
            )
        }
        val color = palette.suit(suit)
        val r = size * 0.34f
        var textCenter = center
        when (suit) {
            Suit.CIRCLE -> drawCircle(color, radius = r, center = center, alpha = alpha)
            Suit.SQUARE -> drawRoundRect(
                color = color,
                topLeft = Offset(center.x - r * 0.9f, center.y - r * 0.9f),
                size = Size(r * 1.8f, r * 1.8f),
                cornerRadius = CornerRadius(r * 0.22f),
                alpha = alpha,
            )
            Suit.TRIANGLE -> {
                val path = Path().apply {
                    moveTo(center.x, center.y - r * 1.08f)
                    lineTo(center.x + r * 1.12f, center.y + r * 0.86f)
                    lineTo(center.x - r * 1.12f, center.y + r * 0.86f)
                    close()
                }
                drawPath(path, color, alpha = alpha)
                textCenter = Offset(center.x, center.y + r * 0.26f)
            }
            Suit.DIAMOND -> {
                val path = Path().apply {
                    moveTo(center.x, center.y - r * 1.16f)
                    lineTo(center.x + r * 1.16f, center.y)
                    lineTo(center.x, center.y + r * 1.16f)
                    lineTo(center.x - r * 1.16f, center.y)
                    close()
                }
                drawPath(path, color, alpha = alpha)
            }
        }
        val fontPx = if (suit == Suit.TRIANGLE) size * 0.30f else size * 0.36f
        val layout = measurer.measure(
            text = value.toString(),
            style = TextStyle(color = palette.onSuit, fontSize = fontPx.toSp(), fontWeight = FontWeight.Black),
        )
        drawText(
            layout,
            topLeft = Offset(textCenter.x - layout.size.width / 2f, textCenter.y - layout.size.height / 2f),
            alpha = alpha,
        )
    }
}

/** A standalone tile (hand tray, draft cards, tutorial). */
@Composable
fun TileView(spec: TileSpec, size: Dp, modifier: Modifier = Modifier, palette: Palette = LocalPalette.current) {
    val measurer = rememberTextMeasurer(cacheSize = 16)
    Canvas(modifier.size(size).semantics { contentDescription = spec.label() }) {
        drawTile(spec.suit, spec.value, Offset.Zero, this.size.minDimension, palette, measurer)
    }
}
