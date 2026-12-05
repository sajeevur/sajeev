package com.sajeev.chess.ui.screens

import android.content.Intent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.sajeev.chess.AppViewModel
import com.sajeev.chess.Screen
import com.sajeev.chess.data.Mode
import com.sajeev.chess.engine.BISHOP
import com.sajeev.chess.engine.BLACK
import com.sajeev.chess.engine.EndReason
import com.sajeev.chess.engine.KNIGHT
import com.sajeev.chess.engine.QUEEN
import com.sajeev.chess.engine.ROOK
import com.sajeev.chess.engine.WHITE
import com.sajeev.chess.engine.mateIn
import com.sajeev.chess.engine.pieceOf
import com.sajeev.chess.game.GameSession
import com.sajeev.chess.ui.Avatar
import com.sajeev.chess.ui.Panel
import com.sajeev.chess.ui.PieceImage
import com.sajeev.chess.ui.PrimaryButton
import com.sajeev.chess.ui.RoundIcon
import com.sajeev.chess.ui.TText
import com.sajeev.chess.ui.TopBar
import com.sajeev.chess.ui.board.ChessBoard
import com.sajeev.chess.ui.theme
import com.sajeev.chess.ui.theme.ChessTheme
import com.sajeev.chess.ui.theme.ThemeId
import com.sajeev.chess.ui.themed
import kotlin.math.tanh

@Composable
fun GameScreen(vm: AppViewModel) {
    val s = vm.session
    if (s == null) {
        LaunchedEffect(Unit) { vm.home() }
        return
    }
    val t = theme()
    var confirmResign by remember { mutableStateOf(false) }

    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        val landscape = maxWidth > maxHeight * 1.05f && maxWidth >= 480.dp
        if (landscape) {
            Row(Modifier.fillMaxSize()) {
                BoxWithConstraints(Modifier.fillMaxHeight().weight(1.1f), contentAlignment = Alignment.Center) {
                    val size = minOf(maxHeight - 12.dp, maxWidth - 12.dp)
                    Board(vm, s, size)
                }
                Column(Modifier.weight(1f).fillMaxHeight().padding(end = 8.dp)) {
                    GameTopBar(vm, s) { confirmResign = true }
                    Strip(vm, s, top = true, Modifier.fillMaxWidth())
                    if (vm.settings.showEval) EvalBar(s, Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp))
                    MoveColumn(s, Modifier.weight(1f).fillMaxWidth().padding(8.dp))
                    if (t.id == ThemeId.PIXEL) RetroMessage(s, Modifier.fillMaxWidth().padding(horizontal = 8.dp))
                    Strip(vm, s, top = false, Modifier.fillMaxWidth())
                    Controls(vm, s, Modifier.fillMaxWidth().padding(8.dp))
                }
            }
        } else {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                GameTopBar(vm, s) { confirmResign = true }
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val stripH = if (maxHeight < 560.dp) 52.dp else 64.dp
                    val evalH = if (vm.settings.showEval) 24.dp else 0.dp
                    val movesH = if (t.id == ThemeId.PIXEL) 100.dp else 48.dp
                    val size = minOf(maxWidth - 12.dp, maxHeight - stripH * 2 - evalH - movesH, 760.dp).coerceAtLeast(160.dp)
                    val movesW = maxOf(size, minOf(maxWidth, 760.dp))
                    // Board, players and moves stay together as one centred group on any height.
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Strip(vm, s, top = true, Modifier.width(size).height(stripH))
                        Board(vm, s, size)
                        if (vm.settings.showEval) EvalBar(s, Modifier.width(size).heightIn(min = evalH).padding(horizontal = 6.dp, vertical = 2.dp))
                        Strip(vm, s, top = false, Modifier.width(size).height(stripH))
                        Column(Modifier.width(movesW).heightIn(min = movesH), verticalArrangement = Arrangement.Center) {
                            MoveRow(s, Modifier.fillMaxWidth().padding(horizontal = 10.dp))
                            if (t.id == ThemeId.PIXEL) RetroMessage(s, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp))
                        }
                    }
                }
                Column(Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
                    Controls(vm, s, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp))
                }
            }
        }
    }

    s.pendingPromotion?.let { PromotionDialog(s) }
    if (s.showResult && s.outcome != null) ResultDialog(vm, s)
    if (confirmResign) ConfirmDialog(
        title = if (s.mode == Mode.COMPUTER) "Resign this game?" else "${if (s.sideToMove == WHITE) "White" else "Black"} resigns?",
        confirm = "Resign", onConfirm = { confirmResign = false; s.resign() }, onDismiss = { confirmResign = false },
    )
}

@Composable
private fun Board(vm: AppViewModel, s: GameSession, size: Dp) {
    val t = theme()
    ChessBoard(
        state = s.board,
        theme = t,
        modifier = Modifier.size(size),
        motionScale = vm.settings.animSpeed.scale,
        interactive = true,
        onTap = s::onTap,
        canDrag = s::canDrag,
        onDragStart = s::onDragStart,
        onDrop = s::onDrop,
    )
}

@Composable
private fun GameTopBar(vm: AppViewModel, s: GameSession, onResign: () -> Unit) {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val title = if (s.mode == Mode.COMPUTER) s.level.label else "Two Players"
    TopBar(title, onBack = { vm.back() }) {
        Box {
            RoundIcon(Icons.Filled.MoreVert, "Menu", { menu = true })
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ TText("New game") }, { menu = false; vm.go(Screen.NewGame(s.mode)) })
                DropdownMenuItem({ TText("Rematch") }, { menu = false; vm.rematch() })
                if (!s.isOver) {
                    DropdownMenuItem({ TText("Resign") }, { menu = false; onResign() })
                    if (s.mode == Mode.TWO_PLAYER) DropdownMenuItem({ TText("Agree a draw") }, { menu = false; s.agreeDraw() })
                }
                DropdownMenuItem({ TText("Share game (PGN)") }, {
                    menu = false
                    vm.currentRecordForReview()?.let { r -> sharePgn(ctx, vm.pgn(r)) }
                })
                DropdownMenuItem({ TText("Themes") }, { menu = false; vm.go(Screen.Themes) })
                DropdownMenuItem({ TText("Settings") }, { menu = false; vm.go(Screen.Settings) })
            }
        }
    }
}

fun sharePgn(ctx: android.content.Context, pgn: String) {
    val i = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Chess game")
        putExtra(Intent.EXTRA_TEXT, pgn)
    }
    ctx.startActivity(Intent.createChooser(i, "Share game"))
}

// ---------------------------------------------------------------------- player strips

@Composable
private fun Strip(vm: AppViewModel, s: GameSession, top: Boolean, modifier: Modifier) {
    val t = theme()
    val color = if (top) (if (s.flipped) WHITE else BLACK) else (if (s.flipped) BLACK else WHITE)
    val isComputer = s.mode == Mode.COMPUTER && color != s.humanColor
    val name = when {
        s.mode == Mode.COMPUTER -> if (isComputer) "Computer" else "You"
        else -> if (color == WHITE) "White" else "Black"
    }
    val toMove = s.sideToMove == color && !s.isOver
    val sub = when {
        isComputer && s.thinking -> "Thinking"
        isComputer -> s.level.label
        toMove && s.mode == Mode.COMPUTER -> "Your move"
        toMove -> "To move"
        else -> if (color == WHITE) t.whiteName else t.blackName
    }
    val captured = if (color == WHITE) s.capturedByWhite else s.capturedByBlack
    val adv = if (color == WHITE) s.material else -s.material
    val faceRotate = s.mode == Mode.TWO_PLAYER && vm.settings.faceToFace && top
    val ms = if (color == WHITE) s.whiteMs else s.blackMs

    Row(
        modifier.then(if (faceRotate) Modifier.rotate(180f) else Modifier).padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(if (isComputer) "C" else name.first().toString(), color, glowing = (isComputer && s.thinking) || (toMove && t.id != ThemeId.AURORA && !isComputer && s.mode == Mode.TWO_PLAYER), size = 38.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TText(name, size = 15.sp, weight = FontWeight.Bold, heading = true, maxLines = 1)
                Spacer(Modifier.width(8.dp))
                if (isComputer && s.thinking) ThinkingDots() else TText(sub, size = 11.sp, color = t.textMuted, maxLines = 1)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (t.id == ThemeId.PIXEL) {
                    HealthBar(39 + adv.coerceIn(-39, 39) / 2, Modifier.padding(top = 3.dp, end = 6.dp))
                }
                for (p in captured.take(15)) PieceImage(p, 15.dp, Modifier.offset(x = 0.dp))
                if (adv > 0) TText(" +$adv", size = 11.sp, color = t.textMuted, weight = FontWeight.Bold)
            }
        }
        if (s.clock.enabled) Clock(ms, s.clockRunningFor == color)
    }
}

@Composable
private fun ThinkingDots() {
    val t = theme()
    val tr = rememberInfiniteTransition(label = "dots")
    val phase by tr.animateFloat(0f, 3f, infiniteRepeatable(tween(900)), label = "phase")
    val n = phase.toInt() + 1
    TText("Thinking" + ".".repeat(n), size = 11.sp, color = t.accent, maxLines = 1)
}

@Composable
private fun HealthBar(points: Int, modifier: Modifier) {
    val t = theme()
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        val filled = (points * 8 / 39).coerceIn(0, 8)
        for (i in 0 until 8) Box(Modifier.size(width = 7.dp, height = 6.dp).background(if (i < filled) t.accent else t.panelStrong))
    }
}

@Composable
private fun Clock(ms: Long, active: Boolean) {
    val t = theme()
    val sec = (ms + 999) / 1000
    val text = if (ms < 20_000) String.format("%d.%d", ms / 1000, (ms % 1000) / 100) else String.format("%d:%02d", sec / 60, sec % 60)
    val low = ms < 20_000
    val shape = RoundedCornerShape(if (t.corner > 12.dp) 12.dp else t.corner)
    val bg = when {
        active && t.id == ThemeId.AURORA -> Brush.linearGradient(listOf(t.accent, t.accentAlt))
        active -> Brush.linearGradient(listOf(t.accent, t.accent))
        else -> Brush.linearGradient(listOf(t.panel, t.panel))
    }
    Box(
        Modifier.clip(shape).background(bg)
            .then(if (t.borderWidth > 0.dp && t.panelBorder.alpha > 0f) Modifier.border(t.borderWidth.coerceAtMost(2.dp), if (active) t.accent else t.panelBorder, shape) else Modifier)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        TText(text, size = 18.sp, weight = FontWeight.Bold, mono = true, color = when { active -> t.onAccent; low -> t.danger; else -> t.text })
    }
}

// ---------------------------------------------------------------------- eval bar

@Composable
private fun EvalBar(s: GameSession, modifier: Modifier) {
    val t = theme()
    val bottomWhite = !s.flipped
    val e = s.evalWhite ?: 0
    val whiteFrac = (0.5 + 0.5 * tanh(e / 450.0)).toFloat()
    val target = if (bottomWhite) whiteFrac else 1f - whiteFrac
    val frac by animateFloatAsState(target, tween(500), label = "eval")
    val bottomColors = if (bottomWhite) t.whiteFill else t.blackFill
    val topColors = if (bottomWhite) t.blackFill else t.whiteFill
    val mate = s.evalWhite?.let { mateIn(if (it > 0) it else -it) }
    val leader = when {
        s.evalWhite == null -> ""
        mate != null -> "M${kotlin.math.abs(mate)}"
        else -> String.format("%+.1f", kotlin.math.abs(e) / 100.0).replace("+", "+")
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.weight(1f).height(10.dp)) {
            val h = size.height
            val r = CornerRadius(h / 2)
            drawRoundRect(Brush.horizontalGradient(topColors.ifEmpty { listOf(Color.Gray) }.let { if (it.size == 1) it + it else it }), Offset.Zero, size, r)
            drawRoundRect(Brush.horizontalGradient(bottomColors.ifEmpty { listOf(Color.White) }.let { if (it.size == 1) it + it else it }), Offset.Zero, Size(size.width * frac, h), r)
            drawRoundRect(t.text.copy(alpha = 0.15f), Offset.Zero, size, r, style = androidx.compose.ui.graphics.drawscope.Stroke(1f))
        }
        Spacer(Modifier.width(8.dp))
        TText(if (e == 0 && s.evalWhite != null) "0.0" else leader, size = 11.sp, color = t.textMuted, mono = true)
    }
}

// ---------------------------------------------------------------------- moves

@Composable
private fun MoveRow(s: GameSession, modifier: Modifier) {
    val t = theme()
    val pairs = s.sans.chunked(2)
    val state = rememberLazyListState()
    LaunchedEffect(pairs.size) { if (pairs.isNotEmpty()) state.animateScrollToItem(pairs.size - 1) }
    LazyRow(modifier.height(36.dp), state = state, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (pairs.isEmpty()) item { TText("Your moves appear here", size = 12.sp, color = t.textMuted) }
        itemsIndexed(pairs) { i, p ->
            val last = i == pairs.size - 1
            Box(
                Modifier.clip(RoundedCornerShape(8.dp)).background(if (last) t.panelStrong else Color.Transparent).padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                TText("${i + 1}. ${p.joinToString(" ")}", size = 13.sp, color = if (last) t.text else t.textMuted, weight = if (last) FontWeight.Bold else FontWeight.Normal, mono = t.uppercase)
            }
        }
    }
}

@Composable
private fun MoveColumn(s: GameSession, modifier: Modifier) {
    val t = theme()
    val pairs = s.sans.chunked(2)
    val state = rememberLazyListState()
    LaunchedEffect(pairs.size) { if (pairs.isNotEmpty()) state.animateScrollToItem(pairs.size - 1) }
    Panel(modifier, padding = 8.dp) {
        LazyColumn(Modifier.fillMaxSize(), state = state) {
            if (pairs.isEmpty()) item { TText("Your moves appear here", size = 12.sp, color = t.textMuted) }
            itemsIndexed(pairs) { i, p ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    TText("${i + 1}.", Modifier.width(36.dp), size = 13.sp, color = t.textMuted, mono = true)
                    TText(p.getOrElse(0) { "" }, Modifier.weight(1f), size = 14.sp, mono = t.uppercase)
                    TText(p.getOrElse(1) { "" }, Modifier.weight(1f), size = 14.sp, mono = t.uppercase)
                }
            }
        }
    }
}

@Composable
private fun RetroMessage(s: GameSession, modifier: Modifier) {
    val t = theme()
    Box(modifier.background(Color.Black).border(3.dp, t.panelBorder).padding(10.dp)) {
        val prompt = when {
            s.isOver -> "> PRESS MENU FOR A NEW GAME"
            s.thinking -> "> CPU IS THINKING..."
            s.isHumanTurn -> "> YOUR TURN ▮"
            else -> ""
        }
        Column {
            TText(s.message, size = 12.sp, mono = true, maxLines = 1, color = t.text)
            TText(prompt, size = 12.sp, mono = true, maxLines = 1, color = t.accentAlt)
        }
    }
}

// ---------------------------------------------------------------------- controls

@Composable
private fun Controls(vm: AppViewModel, s: GameSession, modifier: Modifier) {
    val t = theme()
    val items = buildList {
        add(Ctl(Icons.AutoMirrored.Filled.Undo, "Undo", s.canUndo, false, false) { s.undo() })
        if (s.mode == Mode.COMPUTER) add(Ctl(Icons.Filled.Lightbulb, "Hint", s.canHint, true, s.hinting) { s.requestHint() })
        add(Ctl(Icons.Filled.SwapVert, "Flip", true, false, false) { s.flip() })
        if (s.isOver) add(Ctl(Icons.Filled.EmojiEvents, "Result", true, false, false) { s.showResult = true })
        else add(Ctl(Icons.Filled.Flag, "Resign", true, false, false, null))
    }
    var confirm by remember { mutableStateOf(false) }
    val content: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            for (c in items) {
                ControlButton(c) { if (c.onClick == null) confirm = true else c.onClick.invoke() }
            }
        }
    }
    if (t.id == ThemeId.AURORA || t.id == ThemeId.MATERIAL) Panel(modifier, padding = 8.dp) { content() } else Box(modifier) { content() }
    if (confirm) ConfirmDialog(
        title = if (s.mode == Mode.COMPUTER) "Resign this game?" else "${if (s.sideToMove == WHITE) "White" else "Black"} resigns?",
        confirm = "Resign", onConfirm = { confirm = false; s.resign() }, onDismiss = { confirm = false },
    )
}

private data class Ctl(val icon: ImageVector, val label: String, val enabled: Boolean, val highlight: Boolean, val busy: Boolean, val onClick: (() -> Unit)?)

@Composable
private fun ControlButton(c: Ctl, onClick: () -> Unit) {
    val t = theme()
    val alpha = if (c.enabled) 1f else 0.35f
    if (t.uppercase) {
        // Neon / Retro: bordered text buttons
        val col = if (c.highlight) t.accentAlt.takeIf { t.id == ThemeId.NEON } ?: t.accent else t.text
        val shape = RoundedCornerShape(t.corner)
        Box(
            Modifier.clip(shape)
                .background(if (t.id == ThemeId.PIXEL) (if (c.highlight) t.accent else t.panelStrong) else Color.Transparent)
                .border(if (t.id == ThemeId.PIXEL) 3.dp else 1.dp, if (t.id == ThemeId.PIXEL) t.panelBorder else col.copy(alpha = 0.6f * alpha), shape)
                .clickable(enabled = c.enabled, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (c.busy) CircularProgressIndicator(Modifier.size(16.dp), color = col, strokeWidth = 2.dp)
            else TText(c.label, size = 12.sp, mono = true, weight = FontWeight.Bold,
                color = (if (t.id == ThemeId.PIXEL && c.highlight) t.onAccent else col).copy(alpha = alpha))
        }
        return
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(enabled = c.enabled, onClick = onClick).padding(4.dp)) {
        val shape = RoundedCornerShape(if (t.corner >= 28.dp) 26.dp else (t.corner * 0.75f))
        val bg = when {
            c.highlight && t.id == ThemeId.AURORA -> Brush.linearGradient(listOf(t.accent, t.accentAlt))
            c.highlight && t.id == ThemeId.MARBLE -> Brush.linearGradient(listOf(Color(0xFFFFF1B8), Color(0xFFD4A73C), Color(0xFF8A6414)))
            c.highlight -> Brush.linearGradient(listOf(t.accent, t.accent))
            else -> Brush.linearGradient(listOf(t.panelStrong, t.panelStrong))
        }
        val w = if (t.id == ThemeId.MARBLE) 52.dp else 56.dp
        Box(
            Modifier.size(width = w, height = if (t.id == ThemeId.MARBLE) 52.dp else 44.dp).clip(shape).background(bg, alpha = if (c.enabled) 1f else 0.5f)
                .then(if (t.id == ThemeId.MARBLE && !c.highlight) Modifier.border(1.dp, t.panelBorder, shape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (c.busy) CircularProgressIndicator(Modifier.size(20.dp), color = if (c.highlight) t.onAccent else t.accent, strokeWidth = 2.dp)
            else Icon(c.icon, c.label, tint = (if (c.highlight) t.onAccent else if (t.id == ThemeId.MARBLE) t.accent else t.text).copy(alpha = alpha), modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(4.dp))
        TText(c.label, size = 11.sp, color = t.textMuted.copy(alpha = alpha))
    }
}

// ---------------------------------------------------------------------- dialogs

@Composable
fun ThemedDialog(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        val t = theme()
        Panel(Modifier.widthIn(max = 380.dp), color = t.surfaceSolid, corner = if (t.corner > 8.dp) 28.dp else t.corner, padding = 24.dp) { content() }
    }
}

@Composable
fun ConfirmDialog(title: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val t = theme()
    ThemedDialog(onDismiss) {
        TText(title, size = 20.sp, weight = FontWeight.Bold, heading = true)
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Panel(Modifier.weight(1f), strong = true, padding = 14.dp, onClick = onDismiss) {
                TText("Cancel", Modifier.align(Alignment.CenterHorizontally), weight = FontWeight.Bold)
            }
            Panel(Modifier.weight(1f), color = t.accent, padding = 14.dp, onClick = onConfirm) {
                TText(confirm, Modifier.align(Alignment.CenterHorizontally), weight = FontWeight.Bold, color = t.onAccent)
            }
        }
    }
}

@Composable
private fun PromotionDialog(s: GameSession) {
    val t = theme()
    val color = s.sideToMove
    ThemedDialog({ s.cancelPromotion() }) {
        TText("Promote to", size = 20.sp, weight = FontWeight.Bold, heading = true)
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            for (type in intArrayOf(QUEEN, ROOK, BISHOP, KNIGHT)) {
                Panel(strong = true, padding = 6.dp, fill = false, onClick = { s.choosePromotion(type) }) {
                    PieceImage(pieceOf(color, type), 56.dp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        TText("Tap outside to cancel", size = 12.sp, color = t.textMuted)
    }
}

@Composable
private fun ResultDialog(vm: AppViewModel, s: GameSession) {
    val t = theme()
    val o = s.outcome ?: return
    val won = s.mode == Mode.COMPUTER && o.winner == s.humanColor
    val title = when {
        o.winner == null -> "Draw"
        s.mode == Mode.TWO_PLAYER -> if (o.winner == WHITE) "White wins!" else "Black wins!"
        won -> if (o.reason == EndReason.CHECKMATE) "Checkmate!" else "You won!"
        else -> if (o.reason == EndReason.CHECKMATE) "Checkmated" else "Computer wins"
    }
    val moves = (s.game.ply + 1) / 2
    val why = when (o.reason) {
        EndReason.CHECKMATE -> if (won) "You won in $moves moves" else "Checkmate after $moves moves"
        EndReason.STALEMATE -> "Stalemate: no legal moves, but no check"
        EndReason.REPETITION -> "The same position appeared three times"
        EndReason.FIFTY_MOVES -> "50 moves without a capture or pawn move"
        EndReason.INSUFFICIENT -> "Not enough pieces left to checkmate"
        EndReason.TIMEOUT -> "Time ran out"
        EndReason.RESIGN -> "By resignation"
        EndReason.AGREED -> "Agreed by both players"
    }
    val icon = when {
        o.winner == null -> Icons.Filled.Handshake
        won || s.mode == Mode.TWO_PLAYER -> Icons.Filled.EmojiEvents
        else -> Icons.Filled.Flag
    }
    ThemedDialog({ s.showResult = false }) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            val pulse = rememberInfiniteTransition(label = "trophy").animateFloat(0.9f, 1.05f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "s").value
            Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(84.dp)) { drawCircle(Brush.radialGradient(listOf(t.accent.copy(alpha = 0.45f), Color.Transparent)), size.minDimension / 2 * pulse) }
                Icon(icon, null, tint = if (won || s.mode == Mode.TWO_PLAYER && o.winner != null) t.accentAlt else t.accent, modifier = Modifier.size((50 * pulse).dp))
            }
            Spacer(Modifier.height(8.dp))
            TText(title, size = 26.sp, weight = FontWeight.Bold, heading = true)
            Spacer(Modifier.height(4.dp))
            TText(why, size = 14.sp, color = t.textMuted)
            if (s.assisted && s.mode == Mode.COMPUTER) TText("Assisted game (hints or undo used)", size = 12.sp, color = t.textMuted)
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Panel(Modifier.weight(1f), strong = true, padding = 14.dp, onClick = {
                    s.showResult = false
                    vm.lastRecord?.let { vm.go(Screen.Review(it)) }
                }) { TText("Review", Modifier.align(Alignment.CenterHorizontally), weight = FontWeight.Bold) }
                Panel(Modifier.weight(1f), color = t.accent, padding = 14.dp, onClick = { vm.rematch() }) {
                    TText("Play again", Modifier.align(Alignment.CenterHorizontally), weight = FontWeight.Bold, color = t.onAccent)
                }
            }
            val next = s.level.next
            if (won && next != null && !s.assisted) {
                Spacer(Modifier.height(14.dp))
                TText("Try the next level: ${next.label} →", Modifier.clickable { vm.rematch(nextLevel = true) }.padding(6.dp), size = 14.sp, color = t.accent, weight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            TText("View board", Modifier.clickable { s.showResult = false }.padding(6.dp), size = 13.sp, color = t.textMuted)
        }
    }
}
