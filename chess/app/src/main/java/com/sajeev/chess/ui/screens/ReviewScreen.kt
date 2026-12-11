package com.sajeev.chess.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.automirrored.filled.LastPage
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sajeev.chess.AppViewModel
import com.sajeev.chess.data.GameRecord
import com.sajeev.chess.data.Mode
import com.sajeev.chess.engine.Analyzer
import com.sajeev.chess.engine.BLACK
import com.sajeev.chess.engine.Game
import com.sajeev.chess.engine.MoveAnalysis
import com.sajeev.chess.engine.MoveQuality
import com.sajeev.chess.engine.WHITE
import com.sajeev.chess.engine.moveFrom
import com.sajeev.chess.engine.moveTo
import com.sajeev.chess.ui.Panel
import com.sajeev.chess.ui.RoundIcon
import com.sajeev.chess.ui.SectionLabel
import com.sajeev.chess.ui.TText
import com.sajeev.chess.ui.TopBar
import com.sajeev.chess.ui.board.BoardState
import com.sajeev.chess.ui.board.ChessBoard
import com.sajeev.chess.ui.board.MoveAnim
import com.sajeev.chess.ui.theme
import com.sajeev.chess.ui.theme.ChessTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun qualityColor(t: ChessTheme, q: MoveQuality): Color = when (q) {
    MoveQuality.BOOK -> t.textMuted
    MoveQuality.BEST -> Color(0xFF4CC38A)
    MoveQuality.GOOD -> t.accentAlt
    MoveQuality.INACCURACY -> Color(0xFFF2C94C)
    MoveQuality.MISTAKE -> Color(0xFFF2994A)
    MoveQuality.BLUNDER -> Color(0xFFEB5757)
}

@Composable
fun ReviewScreen(vm: AppViewModel, record: GameRecord) {
    val t = theme()
    val ctx = LocalContext.current
    val game = remember(record) { Game(record.startFen).also { g -> for (u in record.moves) g.play(g.findUci(u) ?: break) } }
    val total = game.ply
    var ply by remember(record) { mutableIntStateOf(total) }
    var analysis by remember(record) { mutableStateOf<List<MoveAnalysis>?>(null) }
    var progress by remember(record) { mutableFloatStateOf(0f) }
    var animId by remember { mutableIntStateOf(0) }
    val analyzer = remember { Analyzer(19) }

    LaunchedEffect(record) {
        val ms = (18_000L / (total + 1)).coerceIn(60, 250)
        analysis = withContext(Dispatchers.Default) {
            analyzer.analyze(record.startFen, record.moves, ms) { d, n -> progress = d.toFloat() / n }
        }
    }
    DisposableEffect(Unit) { onDispose { analyzer.cancel() } }

    val flipped = record.mode == Mode.COMPUTER && record.humanColor == BLACK
    val board = remember(ply, flipped, animId) {
        val pos = game.positionAt(ply)
        val last = if (ply > 0) game.moves[ply - 1] else null
        BoardState(
            pieces = pos.board.copyOf(), flipped = flipped,
            lastFrom = last?.let { moveFrom(it.move) } ?: -1, lastTo = last?.let { moveTo(it.move) } ?: -1,
            checkSq = if (pos.inCheck()) pos.kingSq[pos.side] else -1,
            anim = last?.let { MoveAnim(animId.toLong(), moveFrom(it.move), moveTo(it.move)) },
        )
    }
    fun goTo(p: Int) { val n = p.coerceIn(0, total); if (n != ply) { ply = n; animId++ } }

    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        val landscape = maxWidth > maxHeight * 1.05f && maxWidth >= 480.dp
        val outerW = maxWidth
        val outerH = maxHeight
        val header: @Composable () -> Unit = {
            TopBar("Review", onBack = { vm.back() }) {
                RoundIcon(Icons.Filled.Share, "Share", { sharePgn(ctx, vm.pgn(record)) })
            }
        }
        val details: @Composable (Modifier) -> Unit = { m ->
            Column(m.verticalScroll(rememberScrollState())) {
                Nav(ply, total, ::goTo)
                CurrentMove(game, analysis, ply)
                val a = analysis
                if (a == null) {
                    Panel(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        TText("Analysing your game…", size = 14.sp, weight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator({ progress }, Modifier.fillMaxWidth(), color = t.accent, trackColor = t.panelStrong)
                    }
                } else {
                    EvalGraph(a, ply, Modifier.padding(horizontal = 12.dp, vertical = 6.dp).fillMaxWidth().height(90.dp), ::goTo)
                    Summary(record, a)
                }
                MoveGrid(game, analysis, ply, ::goTo)
            }
        }
        if (landscape) {
            Row(Modifier.fillMaxSize()) {
                BoxWithConstraints(Modifier.fillMaxHeight().weight(1f), contentAlignment = Alignment.Center) {
                    ChessBoard(board, t, Modifier.size(minOf(maxWidth, maxHeight) - 12.dp), motionScale = vm.settings.animSpeed.scale)
                }
                Column(Modifier.weight(1f).fillMaxHeight()) { header(); details(Modifier.weight(1f)) }
            }
        } else {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                header()
                val size: Dp = minOf(outerW - 12.dp, outerH * 0.52f, 640.dp)
                ChessBoard(board, t, Modifier.size(size), motionScale = vm.settings.animSpeed.scale)
                details(Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Nav(ply: Int, total: Int, goTo: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        RoundIcon(Icons.Filled.FirstPage, "Start", { goTo(0) }, enabled = ply > 0)
        RoundIcon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous", { goTo(ply - 1) }, enabled = ply > 0, size = 52.dp)
        TText("$ply / $total", size = 13.sp, mono = true)
        RoundIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next", { goTo(ply + 1) }, enabled = ply < total, highlighted = true, size = 52.dp)
        RoundIcon(Icons.AutoMirrored.Filled.LastPage, "End", { goTo(total) }, enabled = ply < total)
    }
}

@Composable
private fun CurrentMove(game: Game, analysis: List<MoveAnalysis>?, ply: Int) {
    val t = theme()
    Panel(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), padding = 12.dp) {
        if (ply == 0) {
            TText("Starting position", size = 15.sp, weight = FontWeight.Bold)
            return@Panel
        }
        val m = game.moves[ply - 1]
        val num = (ply + 1) / 2
        val label = if (m.color == WHITE) "$num. ${m.san}" else "$num... ${m.san}"
        val a = analysis?.getOrNull(ply - 1)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TText(label, size = 17.sp, weight = FontWeight.Bold, mono = true)
            if (a != null) {
                Spacer(Modifier.width(10.dp))
                Box(Modifier.clip(RoundedCornerShape(8.dp)).background(qualityColor(t, a.quality).copy(alpha = 0.2f)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                    TText(a.quality.label, size = 12.sp, weight = FontWeight.Bold, color = qualityColor(t, a.quality))
                }
                Spacer(Modifier.weight(1f))
                TText(formatEval(a.evalAfterWhite), size = 13.sp, color = t.textMuted, mono = true)
            }
        }
        if (a?.bestSan != null && a.quality >= MoveQuality.INACCURACY) {
            Spacer(Modifier.height(4.dp))
            TText("Better was ${a.bestSan}", size = 13.sp, color = t.textMuted)
        }
    }
}

private fun formatEval(cp: Int): String = when {
    cp >= 1900 -> "Mate"
    cp <= -1900 -> "-Mate"
    else -> String.format("%+.1f", cp / 100.0)
}

@Composable
private fun EvalGraph(a: List<MoveAnalysis>, ply: Int, modifier: Modifier, goTo: (Int) -> Unit) {
    val t = theme()
    Panel(modifier, padding = 8.dp) {
        Canvas(
            Modifier.fillMaxSize().pointerInput(a.size) {
                detectTapGestures { p -> goTo(((p.x / size.width) * a.size).toInt() + 1) }
            }
        ) {
            if (a.isEmpty()) return@Canvas
            val w = size.width
            val h = size.height
            fun y(cp: Int) = h / 2 - (cp.coerceIn(-800, 800) / 800f) * (h / 2)
            val step = w / a.size
            val path = Path().apply {
                moveTo(0f, h / 2)
                lineTo(0f, y(a[0].evalBeforeWhite))
                a.forEachIndexed { i, m -> lineTo((i + 1) * step, y(m.evalAfterWhite)) }
                lineTo(w, h / 2)
                close()
            }
            drawRect(t.blackFill.last().copy(alpha = 0.25f))
            drawPath(path, t.whiteFill.first().copy(alpha = 0.85f))
            drawLine(t.textMuted.copy(alpha = 0.4f), Offset(0f, h / 2), Offset(w, h / 2), 1f)
            a.forEachIndexed { i, m ->
                if (m.quality >= MoveQuality.MISTAKE) drawCircle(qualityColor(t, m.quality), 4.dp.toPx(), Offset((i + 1) * step, y(m.evalAfterWhite)))
            }
            if (ply > 0) drawLine(t.accent, Offset(ply * step, 0f), Offset(ply * step, h), 2.dp.toPx())
            drawRect(t.text.copy(alpha = 0.1f), style = Stroke(1f))
        }
    }
}

@Composable
private fun Summary(record: GameRecord, a: List<MoveAnalysis>) {
    val t = theme()
    Panel(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), padding = 12.dp) {
        SectionLabel("Summary")
        Spacer(Modifier.height(8.dp))
        val names = if (record.mode == Mode.COMPUTER) {
            if (record.humanColor == WHITE) "You" to "Computer" else "Computer" to "You"
        } else "White" to "Black"
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1.6f))
            TText(names.first, Modifier.weight(1f), size = 13.sp, weight = FontWeight.Bold)
            TText(names.second, Modifier.weight(1f), size = 13.sp, weight = FontWeight.Bold)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
            TText("Accuracy", Modifier.weight(1.6f), size = 13.sp)
            TText("${Analyzer.accuracy(a, WHITE)}%", Modifier.weight(1f), size = 13.sp, mono = true, weight = FontWeight.Bold)
            TText("${Analyzer.accuracy(a, BLACK)}%", Modifier.weight(1f), size = 13.sp, mono = true, weight = FontWeight.Bold)
        }
        for (q in MoveQuality.entries.filter { it != MoveQuality.BOOK }) {
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1.6f), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(qualityColor(t, q)))
                    Spacer(Modifier.width(8.dp))
                    TText(q.label, size = 13.sp)
                }
                TText("${a.count { it.color == WHITE && it.quality == q }}", Modifier.weight(1f), size = 13.sp, mono = true)
                TText("${a.count { it.color == BLACK && it.quality == q }}", Modifier.weight(1f), size = 13.sp, mono = true)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoveGrid(game: Game, analysis: List<MoveAnalysis>?, ply: Int, goTo: (Int) -> Unit) {
    val t = theme()
    Panel(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), padding = 10.dp) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            game.moves.forEachIndexed { i, m ->
                val a = analysis?.getOrNull(i)
                val current = i == ply - 1
                Row(
                    Modifier.clip(RoundedCornerShape(8.dp)).background(if (current) t.accent.copy(alpha = 0.25f) else Color.Transparent)
                        .clickable { goTo(i + 1) }.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (m.color == WHITE) TText("${i / 2 + 1}.", size = 12.sp, color = t.textMuted, mono = true)
                    TText(m.san, size = 13.sp, weight = if (current) FontWeight.Bold else FontWeight.Normal, mono = true)
                    if (a != null && a.quality != MoveQuality.BOOK && a.quality != MoveQuality.BEST && a.quality != MoveQuality.GOOD) {
                        Spacer(Modifier.width(3.dp))
                        Box(Modifier.size(7.dp).clip(CircleShape).background(qualityColor(t, a.quality)))
                    }
                }
            }
        }
    }
}
