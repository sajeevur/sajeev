package com.sajeev.chess.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sajeev.chess.AppViewModel
import com.sajeev.chess.Screen
import com.sajeev.chess.data.Mode
import com.sajeev.chess.engine.BLACK
import com.sajeev.chess.engine.KING
import com.sajeev.chess.engine.KNIGHT
import com.sajeev.chess.engine.WHITE
import com.sajeev.chess.engine.pieceOf
import com.sajeev.chess.ui.Panel
import com.sajeev.chess.ui.PieceImage
import com.sajeev.chess.ui.RoundIcon
import com.sajeev.chess.ui.SectionLabel
import com.sajeev.chess.ui.TText
import com.sajeev.chess.ui.board.ChessBoard
import com.sajeev.chess.ui.theme
import com.sajeev.chess.ui.theme.ThemeId

/** Centered, scrollable column that respects system bars and stays readable on tablets. */
@Composable
fun ScreenColumn(scroll: Boolean = true, maxWidth: Int = 640, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = maxWidth.dp).fillMaxWidth()
                .then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(bottom = 16.dp),
            content = content,
        )
    }
}

@Composable
fun HomeScreen(vm: AppViewModel) {
    val t = theme()
    @Suppress("UNUSED_VARIABLE") val v = vm.statsVersion
    ScreenColumn {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 14.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                TText("Aurora Chess", size = 28.sp, weight = FontWeight.Bold, heading = true)
                TText(t.name, size = 13.sp, color = t.textMuted)
            }
            RoundIcon(Icons.Filled.Settings, "Settings", { vm.go(Screen.Settings) })
        }

        val s = vm.session
        if (s != null && !s.isOver) {
            Panel(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), color = t.accent, onClick = { vm.continueGame() }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ChessBoard(s.board.copy(selected = -1, targets = emptySet(), hintFrom = -1, hintTo = -1, threats = emptySet(), anim = null), t, Modifier.size(76.dp), coordinates = false)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        TText("Continue game", size = 18.sp, weight = FontWeight.Bold, color = t.onAccent, heading = true)
                        val who = if (s.mode == Mode.COMPUTER) "vs Computer · ${s.level.label}" else "Two players"
                        TText("$who · Move ${s.game.ply / 2 + 1}", size = 13.sp, color = t.onAccent.copy(alpha = 0.85f))
                    }
                }
            }
        }

        BigCard(pieceOf(BLACK, KING), "Play vs Computer", "5 levels · Easy to Extreme") { vm.go(Screen.NewGame(Mode.COMPUTER)) }
        BigCard(pieceOf(WHITE, KNIGHT), "Two Players", "Pass & play on one phone") { vm.go(Screen.NewGame(Mode.TWO_PLAYER)) }

        val st = vm.totalStats()
        Panel(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            SectionLabel("Your stats")
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                Stat("${st.played}", "Played", t.text)
                Stat("${st.won}", "Won", t.accentAlt.takeIf { t.id != ThemeId.SIMPLE } ?: t.text)
                Stat("${st.drawn}", "Draws", t.text)
                Stat("${st.lost}", "Lost", t.danger)
            }
            if (st.assisted > 0) {
                Spacer(Modifier.height(8.dp))
                TText("${st.assisted} with hints or undo (assisted)", size = 12.sp, color = t.textMuted)
            }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SmallCard(Icons.Filled.History, "History", Modifier.weight(1f)) { vm.go(Screen.History) }
            SmallCard(Icons.Filled.Palette, "Themes", Modifier.weight(1f)) { vm.go(Screen.Themes) }
            SmallCard(Icons.Filled.School, "Learn", Modifier.weight(1f)) { vm.go(Screen.Tutorial) }
        }

        Spacer(Modifier.height(18.dp))
        TText("No ads · Works offline", Modifier.align(Alignment.CenterHorizontally), size = 12.sp, color = t.textMuted)
    }
}

@Composable
private fun BigCard(piece: Int, title: String, sub: String, onClick: () -> Unit) {
    val t = theme()
    Panel(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Panel(strong = true, padding = 6.dp, corner = (t.corner * 0.8f), fill = false) { PieceImage(piece, 46.dp) }
            Spacer(Modifier.width(16.dp))
            Column {
                TText(title, size = 18.sp, weight = FontWeight.Bold, heading = true)
                TText(sub, size = 13.sp, color = t.textMuted)
            }
        }
    }
}

@Composable
private fun SmallCard(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    val t = theme()
    Panel(modifier, padding = 14.dp, onClick = onClick) {
        Icon(icon, null, tint = t.accent, modifier = Modifier.size(24.dp).align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(6.dp))
        TText(label, Modifier.align(Alignment.CenterHorizontally), size = 13.sp, weight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun Stat(value: String, label: String, color: androidx.compose.ui.graphics.Color) {
    val t = theme()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        TText(value, size = 24.sp, weight = FontWeight.Bold, color = color, mono = t.id == ThemeId.NEON || t.id == ThemeId.PIXEL)
        TText(label, size = 12.sp, color = t.textMuted)
    }
}
