package com.sajeev.chess.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sajeev.chess.AppViewModel
import com.sajeev.chess.Screen
import com.sajeev.chess.data.Mode
import com.sajeev.chess.engine.BLACK
import com.sajeev.chess.engine.Game
import com.sajeev.chess.engine.KING
import com.sajeev.chess.engine.WHITE
import com.sajeev.chess.engine.moveTo
import com.sajeev.chess.engine.parseSquare
import com.sajeev.chess.engine.pieceOf
import com.sajeev.chess.ui.PieceImage
import com.sajeev.chess.ui.PrimaryButton
import com.sajeev.chess.ui.TText
import com.sajeev.chess.ui.board.BoardState
import com.sajeev.chess.ui.board.ChessBoard
import com.sajeev.chess.ui.theme
import kotlinx.coroutines.launch

private class Lesson(val title: String, val text: String, val fen: String? = null, val square: String? = null, val arrow: Pair<String, String>? = null)

private val LESSONS = listOf(
    Lesson("Welcome to Aurora Chess", "Two players take turns moving one piece at a time. White moves first.\n\nThe goal is to trap the other side's king so it cannot escape. That is called checkmate, and it wins the game."),
    Lesson("The King", "Moves one square in any direction. It is the most important piece: never leave it where it can be captured.", "k7/8/8/8/4K3/8/8/8 w - - 0 1", "e4"),
    Lesson("The Queen", "The strongest piece. Moves any number of squares in a straight line or diagonally.", "k7/8/8/8/3Q4/8/8/7K w - - 0 1", "d4"),
    Lesson("The Rook", "Moves any number of squares along a row or column.", "k7/8/8/8/3R4/8/8/7K w - - 0 1", "d4"),
    Lesson("The Bishop", "Moves any number of squares diagonally, so it always stays on squares of one colour.", "k7/8/8/8/3B4/8/8/7K w - - 0 1", "d4"),
    Lesson("The Knight", "Moves in an L-shape: two squares one way, then one square sideways. It is the only piece that can jump over others.", "k7/8/8/2ppp3/2pNp3/2ppp3/8/7K w - - 0 1", "d4"),
    Lesson("The Pawn", "Moves forward one square, or two on its first move. It captures one square diagonally forward.\n\nA pawn that reaches the far side is promoted to a queen, rook, bishop or knight. (Special rule: en passant lets a pawn capture an enemy pawn that just jumped two squares past it.)", "k7/8/8/8/8/3p4/4P3/7K w - - 0 1", "e2"),
    Lesson("Castling", "Once per game the king can move two squares towards a rook, and the rook jumps over to the other side. Allowed only if neither piece has moved, the squares between are empty, and the king is not in check or passing through an attacked square.", "r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1", "e1"),
    Lesson("Check and checkmate", "A king under attack is in check: you must get it out of check. If there is no way out, it's checkmate and the game is over.\n\nHere the rook moves to d8: checkmate, because the black king is trapped by its own pawns.", "6k1/5ppp/8/8/8/8/8/3R2K1 w - - 0 1", null, "d1" to "d8"),
    Lesson("Draws", "A game is drawn by stalemate (the player to move has no legal move but is not in check), by the same position appearing three times, by 50 moves without a capture or pawn move, or when neither side has enough pieces left to checkmate."),
)

@Composable
fun TutorialScreen(vm: AppViewModel) {
    val t = theme()
    val pager = rememberPagerState { LESSONS.size + 1 }
    val scope = rememberCoroutineScope()
    fun finish(play: Boolean) {
        vm.markTutorialSeen()
        if (play) { vm.home(); vm.go(Screen.NewGame(Mode.COMPUTER)) } else vm.back()
    }
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        TText("How to play", Modifier.padding(horizontal = 20.dp, vertical = 12.dp), size = 20.sp, weight = FontWeight.Bold, heading = true)
        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            if (page < LESSONS.size) LessonPage(LESSONS[page]) else ReadyPage { finish(true) }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(LESSONS.size + 1) { i ->
                    Box(Modifier.size(if (i == pager.currentPage) 10.dp else 7.dp).clip(CircleShape).background(if (i == pager.currentPage) t.accent else t.panelStrong))
                }
            }
            if (pager.currentPage < LESSONS.size) {
                com.sajeev.chess.ui.Panel(color = t.panelStrong, padding = 12.dp, fill = false, onClick = { finish(false) }) { TText("Skip", weight = FontWeight.Bold) }
                Spacer(Modifier.width(8.dp))
                com.sajeev.chess.ui.Panel(color = t.accent, padding = 12.dp, fill = false, onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }) {
                    TText("Next", weight = FontWeight.Bold, color = t.onAccent)
                }
            }
        }
    }
}

@Composable
private fun LessonPage(l: Lesson) {
    val t = theme()
    val state = remember(l) {
        l.fen?.let { fen ->
            val g = Game(fen)
            val sq = l.square?.let { parseSquare(it) } ?: -1
            val targets = if (sq >= 0) g.legalMovesFrom(sq).map { moveTo(it) }.toSet() else emptySet()
            BoardState(
                pieces = g.position.board.copyOf(), selected = sq, targets = targets,
                hintFrom = l.arrow?.first?.let { parseSquare(it) } ?: -1, hintTo = l.arrow?.second?.let { parseSquare(it) } ?: -1,
            )
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        val boardSize = if (landscape) minOf(maxHeight - 24.dp, maxWidth * 0.5f) else minOf(maxWidth - 32.dp, maxHeight * 0.55f, 520.dp)
        val text: @Composable () -> Unit = {
            Column(Modifier.padding(horizontal = 20.dp).verticalScroll(rememberScrollState())) {
                TText(l.title, size = 24.sp, weight = FontWeight.Bold, heading = true)
                Spacer(Modifier.height(10.dp))
                TText(l.text, size = 15.sp, color = t.text)
            }
        }
        val visual: @Composable () -> Unit = {
            if (state != null) ChessBoard(state, t, Modifier.size(boardSize))
            else Row(Modifier.size(boardSize), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                PieceImage(pieceOf(WHITE, KING), boardSize * 0.4f)
                PieceImage(pieceOf(BLACK, KING), boardSize * 0.4f)
            }
        }
        if (landscape) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.padding(12.dp)) { visual() }
                Box(Modifier.weight(1f)) { text() }
            }
        } else {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(8.dp))
                visual()
                Spacer(Modifier.height(16.dp))
                Box(Modifier.fillMaxWidth()) { text() }
            }
        }
    }
}

@Composable
private fun ReadyPage(onPlay: () -> Unit) {
    val t = theme()
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        PieceImage(pieceOf(WHITE, com.sajeev.chess.engine.KNIGHT), 120.dp)
        Spacer(Modifier.height(16.dp))
        TText("You're ready!", size = 26.sp, weight = FontWeight.Bold, heading = true)
        Spacer(Modifier.height(8.dp))
        TText("Start on Easy. Your pieces that can be captured are marked with a red corner, and the Hint button suggests a good move.", size = 15.sp, color = t.textMuted)
        Spacer(Modifier.height(24.dp))
        PrimaryButton("Play vs Computer", onPlay)
    }
}
