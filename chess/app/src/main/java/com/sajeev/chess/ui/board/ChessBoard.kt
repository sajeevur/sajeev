package com.sajeev.chess.ui.board

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.sajeev.chess.engine.BLACK
import com.sajeev.chess.engine.EMPTY
import com.sajeev.chess.engine.colorOf
import com.sajeev.chess.ui.theme.ChessTheme
import com.sajeev.chess.ui.theme.MarkerShape
import com.sajeev.chess.ui.theme.Motion
import com.sajeev.chess.ui.theme.PieceArt
import com.sajeev.chess.ui.theme.PieceStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** A piece moving on the board. Captured piece fades out; castling also slides the rook. */
@Immutable
data class MoveAnim(
    val id: Long,
    val from: Int,
    val to: Int,
    val captured: Int = EMPTY,
    val capturedSq: Int = -1,
    val rookFrom: Int = -1,
    val rookTo: Int = -1,
    val instant: Boolean = false,
)

@Immutable
data class BoardState(
    val pieces: IntArray,
    val flipped: Boolean = false,
    val lastFrom: Int = -1,
    val lastTo: Int = -1,
    val checkSq: Int = -1,
    val selected: Int = -1,
    val targets: Set<Int> = emptySet(),
    val hintFrom: Int = -1,
    val hintTo: Int = -1,
    val threats: Set<Int> = emptySet(),
    val anim: MoveAnim? = null,
    val rotateBlack: Boolean = false,
)

@Composable
fun ChessBoard(
    state: BoardState,
    theme: ChessTheme,
    modifier: Modifier = Modifier,
    motionScale: Float = 1f,
    interactive: Boolean = false,
    coordinates: Boolean = true,
    onTap: (Int) -> Unit = {},
    canDrag: (Int) -> Boolean = { false },
    onDragStart: (Int) -> Unit = {},
    /** Returns true if the drop made a move. */
    onDrop: (from: Int, to: Int) -> Boolean = { _, _ -> false },
) {
    BoxWithConstraints(modifier.aspectRatio(1f)) {
        val sizePx = minOf(constraints.maxWidth, constraints.maxHeight).coerceAtLeast(16)
        val geom = remember(theme, sizePx, state.flipped) { BoardGeom.of(theme, sizePx.toFloat(), state.flipped) }
        val boardImg = remember(theme, sizePx, state.flipped, coordinates) { BoardRenderer.render(theme, sizePx, state.flipped, coordinates) }
        val spritePx = geom.sq.roundToInt()
        val sprites = remember(theme, spritePx) { PieceArt.sprites(theme, spritePx) }

        val tapCb by rememberUpdatedState(onTap)
        val canDragCb by rememberUpdatedState(canDrag)
        val dragStartCb by rememberUpdatedState(onDragStart)
        val dropCb by rememberUpdatedState(onDrop)

        // Move animation
        val anim = state.anim
        val progress = remember { Animatable(1f) }
        LaunchedEffect(anim?.id) {
            if (anim == null || anim.instant || motionScale <= 0f) {
                progress.snapTo(1f)
            } else {
                progress.snapTo(0f)
                val steps = max(1, chebyshev(anim.from, anim.to))
                val (ms, easing) = when (theme.motion) {
                    Motion.GLIDE -> 280 to FastOutSlowInEasing
                    Motion.DROP -> 320 to FastOutSlowInEasing
                    Motion.SNAP -> 170 to LinearOutSlowInEasing
                    Motion.SMOOTH -> 300 to CubicBezierEasing(0.2f, 0f, 0f, 1f)
                    Motion.PLAIN -> 160 to LinearOutSlowInEasing
                    Motion.SETTLE -> 360 to CubicBezierEasing(0.45f, 0f, 0.2f, 1f)
                    Motion.HOP -> (110 * steps).coerceIn(220, 560) to LinearEasing
                }
                progress.animateTo(1f, tween((ms * motionScale).roundToInt().coerceAtLeast(60), easing = easing))
            }
        }

        // Dragging
        var dragFrom by remember { mutableIntStateOf(-1) }
        var dragPos by remember { mutableStateOf(Offset.Zero) }
        var returnSq by remember { mutableIntStateOf(-1) }
        var returnStart by remember { mutableStateOf(Offset.Zero) }
        val returnAnim = remember { Animatable(1f) }
        LaunchedEffect(returnSq, returnStart) {
            if (returnSq >= 0) {
                returnAnim.snapTo(0f)
                returnAnim.animateTo(1f, tween(160, easing = FastOutSlowInEasing))
                returnSq = -1
            }
        }

        val pulse = if (state.hintFrom >= 0) {
            val t = rememberInfiniteTransition(label = "hint")
            t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "hintPulse").value
        } else 1f

        val pointer = if (interactive) Modifier.pointerInput(geom) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val sq = geom.squareAt(down.position.x, down.position.y)
                if (sq < 0) return@awaitEachGesture
                val draggable = canDragCb(sq)
                var dragging = false
                val slop = viewConfiguration.touchSlop
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!ch.pressed) {
                        if (dragging) {
                            val to = geom.squareAt(ch.position.x, ch.position.y)
                            val start = dragPos
                            dragFrom = -1
                            val moved = to >= 0 && to != sq && dropCb(sq, to)
                            if (!moved) { returnStart = start; returnSq = sq }
                        } else {
                            tapCb(sq)
                        }
                        ch.consume()
                        break
                    }
                    if (!dragging && draggable && (ch.position - down.position).getDistance() > slop) {
                        dragging = true
                        dragFrom = sq
                        dragStartCb(sq)
                    }
                    if (dragging) {
                        dragPos = ch.position
                        ch.consume()
                    }
                }
                if (dragging && dragFrom != -1) { returnStart = dragPos; returnSq = dragFrom; dragFrom = -1 }
            }
        } else Modifier

        Canvas(Modifier.fillMaxSize().then(pointer)) {
            drawImage(boardImg)
            val sq = geom.sq
            val gap = sq * theme.tileGap
            val radius = sq * theme.tileRadius
            fun tileTopLeft(s: Int) = Offset(geom.left(s) + gap / 2, geom.top(s) + gap / 2)
            val tileSize = Size(sq - gap, sq - gap)
            fun center(s: Int) = Offset(geom.centerX(s), geom.centerY(s))
            fun isLight(s: Int) = ((s and 7) + (s shr 3)) % 2 == 1

            // Last move
            for (s in intArrayOf(state.lastFrom, state.lastTo)) {
                if (s < 0) continue
                if (theme.lastOutline) {
                    val w = sq * 0.045f
                    drawRoundRect(theme.lastLight.copy(alpha = 0.3f), tileTopLeft(s) + Offset(w / 2, w / 2), Size(tileSize.width - w, tileSize.height - w), CornerRadius(radius), style = Stroke(w * 2.4f))
                    drawRoundRect(theme.lastLight, tileTopLeft(s) + Offset(w / 2, w / 2), Size(tileSize.width - w, tileSize.height - w), CornerRadius(radius), style = Stroke(w))
                } else {
                    drawRoundRect(if (isLight(s)) theme.lastLight else theme.lastDark, tileTopLeft(s), tileSize, CornerRadius(radius))
                }
            }
            // Selected square
            if (state.selected >= 0) {
                drawRoundRect(theme.selected, tileTopLeft(state.selected), tileSize, CornerRadius(radius))
            }
            // Hint
            if (state.hintFrom >= 0 && state.hintTo >= 0) {
                for (s in intArrayOf(state.hintFrom, state.hintTo)) {
                    drawRoundRect(theme.accentAlt.copy(alpha = 0.45f * pulse), tileTopLeft(s), tileSize, CornerRadius(radius))
                }
                drawLine(theme.accentAlt.copy(alpha = 0.85f * pulse), center(state.hintFrom), center(state.hintTo), sq * 0.09f, StrokeCap.Round)
                drawCircle(theme.accentAlt.copy(alpha = 0.9f * pulse), sq * 0.12f, center(state.hintTo))
            }
            // Check glow
            if (state.checkSq >= 0) {
                val c = center(state.checkSq)
                drawCircle(Brush.radialGradient(listOf(theme.check.copy(alpha = 0.95f), theme.check.copy(alpha = 0.5f), Color.Transparent), c, sq * 0.62f), sq * 0.62f, c)
            }
            // Threatened pieces (beginner helper)
            for (s in state.threats) {
                val tl = tileTopLeft(s)
                val p = Path().apply {
                    moveTo(tl.x + tileSize.width, tl.y)
                    lineTo(tl.x + tileSize.width - sq * 0.3f, tl.y)
                    lineTo(tl.x + tileSize.width, tl.y + sq * 0.3f)
                    close()
                }
                drawPath(p, theme.danger.copy(alpha = 0.9f))
            }

            val t = progress.value
            val animating = anim != null && t < 1f
            val returning = returnSq >= 0 && returnAnim.value < 1f

            // Static pieces
            for (s in 0..63) {
                val p = state.pieces[s]
                if (p == EMPTY) continue
                if (s == dragFrom || (returning && s == returnSq)) continue
                if (animating && (s == anim!!.to || s == anim.rookTo)) continue
                drawSprite(sprites[p], center(s), spritePx, 1f, 1f, state.rotateBlack && colorOf(p) == BLACK, theme)
            }

            // Legal-move markers
            for (s in state.targets) {
                val c = center(s)
                val occupied = state.pieces[s] != EMPTY
                drawMarker(theme, c, sq, occupied)
            }

            // Animation
            if (animating) {
                val a = anim!!
                if (a.captured != EMPTY && a.capturedSq >= 0) {
                    drawSprite(sprites[a.captured], center(a.capturedSq), spritePx, (1f - t).coerceIn(0f, 1f), 1f - 0.3f * t, false, theme)
                }
                if (a.rookTo >= 0 && a.rookFrom >= 0) {
                    val rook = state.pieces[a.rookTo]
                    drawSprite(sprites[rook], lerp(center(a.rookFrom), center(a.rookTo), t), spritePx, 1f, 1f, state.rotateBlack && colorOf(rook) == BLACK, theme)
                }
                val piece = state.pieces[a.to]
                val img = sprites[piece]
                val start = center(a.from)
                val end = center(a.to)
                val rot = state.rotateBlack && colorOf(piece) == BLACK
                when (theme.motion) {
                    Motion.GLIDE -> {
                        for ((k, alpha) in listOf(0.18f to 0.14f, 0.09f to 0.28f)) {
                            val tt = t - k
                            if (tt > 0f) drawSprite(img, lerp(start, end, tt), spritePx, alpha, 1f, rot, theme)
                        }
                        drawSprite(img, lerp(start, end, t), spritePx, 1f, 1f, rot, theme)
                    }
                    Motion.DROP -> {
                        val lift = sin(PI * t).toFloat()
                        drawSprite(img, lerp(start, end, t) + Offset(0f, -sq * 0.12f * lift), spritePx, 1f, 1f + 0.16f * lift, rot, theme)
                    }
                    Motion.SNAP -> {
                        val cur = lerp(start, end, t)
                        drawLine(theme.accent.copy(alpha = 0.6f * (1f - t)), start, cur, sq * 0.05f, StrokeCap.Round)
                        drawSprite(img, cur, spritePx, 1f, 1f, rot, theme)
                    }
                    Motion.SETTLE -> {
                        val lift = sin(PI * t).toFloat()
                        drawSprite(img, lerp(start, end, t), spritePx, 1f, 1f + 0.08f * lift, rot, theme)
                    }
                    Motion.HOP -> {
                        val steps = max(1, chebyshev(a.from, a.to))
                        val k = t * steps
                        val i = floor(k).coerceAtMost(steps - 1f)
                        val f = k - i
                        val tt = (i + f) / steps
                        val hop = sin(PI * f).toFloat()
                        drawSprite(img, lerp(start, end, tt) + Offset(0f, -sq * 0.22f * hop), spritePx, 1f, 1f, rot, theme)
                    }
                    else -> drawSprite(img, lerp(start, end, t), spritePx, 1f, 1f, rot, theme)
                }
            }

            // Piece snapping back after an illegal drop
            if (returning) {
                val p = state.pieces[returnSq]
                if (p != EMPTY) drawSprite(sprites[p], lerp(returnStart, center(returnSq), returnAnim.value), spritePx, 1f, 1f, false, theme)
            }

            // Dragged piece
            if (dragFrom >= 0) {
                val p = state.pieces[dragFrom]
                if (p != EMPTY) {
                    val hover = geom.squareAt(dragPos.x, dragPos.y)
                    if (hover >= 0) {
                        drawRoundRect(theme.accent.copy(alpha = 0.35f), tileTopLeft(hover), tileSize, CornerRadius(radius), style = Stroke(sq * 0.06f))
                    }
                    val pos = dragPos + Offset(0f, -sq * 0.35f)
                    drawCircle(Color.Black.copy(alpha = 0.18f), sq * 0.36f, dragPos + Offset(0f, sq * 0.05f))
                    drawSprite(sprites[p], pos, spritePx, 1f, 1.2f, false, theme)
                }
            }
        }
    }
}

private fun lerp(a: Offset, b: Offset, t: Float) = Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

private fun chebyshev(a: Int, b: Int) = max(abs((a and 7) - (b and 7)), abs((a shr 3) - (b shr 3)))

private fun DrawScope.drawSprite(img: ImageBitmap?, center: Offset, size: Int, alpha: Float, scale: Float, rotate180: Boolean, theme: ChessTheme) {
    img ?: return
    val s = (size * scale).roundToInt()
    val tl = IntOffset((center.x - s / 2f).roundToInt(), (center.y - s / 2f).roundToInt())
    val fq = if (theme.pieceStyle == PieceStyle.PIXEL) FilterQuality.None else FilterQuality.Low
    if (rotate180) {
        rotate(180f, center) { drawImage(img, IntOffset.Zero, IntSize(img.width, img.height), tl, IntSize(s, s), alpha = alpha, filterQuality = fq) }
    } else {
        drawImage(img, IntOffset.Zero, IntSize(img.width, img.height), tl, IntSize(s, s), alpha = alpha, filterQuality = fq)
    }
}

private fun DrawScope.drawMarker(theme: ChessTheme, c: Offset, sq: Float, occupied: Boolean) {
    val col = theme.marker
    if (occupied) {
        when (theme.markerShape) {
            MarkerShape.GLOW_DOT -> {
                drawCircle(col.copy(alpha = 0.3f), sq * 0.42f, c, style = Stroke(sq * 0.12f))
                drawCircle(col, sq * 0.42f, c, style = Stroke(sq * 0.04f))
            }
            MarkerShape.DOT -> drawCircle(col, sq * 0.44f, c, style = Stroke(sq * 0.08f))
            MarkerShape.DIAMOND, MarkerShape.SQUARE -> {
                val h = sq * 0.46f
                val k = sq * 0.18f
                val w = sq * 0.05f
                for ((dx, dy) in listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f)) {
                    val corner = Offset(c.x + dx * h, c.y + dy * h)
                    drawLine(col, corner, Offset(corner.x - dx * k, corner.y), w, StrokeCap.Square)
                    drawLine(col, corner, Offset(corner.x, corner.y - dy * k), w, StrokeCap.Square)
                }
            }
        }
        return
    }
    when (theme.markerShape) {
        MarkerShape.GLOW_DOT -> {
            drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.55f), Color.Transparent), c, sq * 0.3f), sq * 0.3f, c)
            drawCircle(Brush.radialGradient(listOf(Color.White, col), c, sq * 0.13f), sq * 0.13f, c)
        }
        MarkerShape.DOT -> drawCircle(col, sq * 0.16f, c)
        MarkerShape.DIAMOND -> {
            val h = sq * 0.14f
            val p = Path().apply { moveTo(c.x, c.y - h); lineTo(c.x + h, c.y); lineTo(c.x, c.y + h); lineTo(c.x - h, c.y); close() }
            if (theme.pieceStyle == PieceStyle.NEON) {
                drawPath(p, col.copy(alpha = 0.35f), style = Stroke(sq * 0.08f))
                drawPath(p, col, style = Stroke(sq * 0.03f))
            } else drawPath(p, col)
        }
        MarkerShape.SQUARE -> {
            val h = sq * 0.12f
            drawRect(col, Offset(c.x - h, c.y - h), Size(2 * h, 2 * h))
        }
    }
}
