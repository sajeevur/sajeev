package com.sajeev.chess.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sajeev.chess.AppViewModel
import com.sajeev.chess.Screen
import com.sajeev.chess.data.Mode
import com.sajeev.chess.engine.Level
import com.sajeev.chess.ui.Panel
import com.sajeev.chess.ui.RoundIcon
import com.sajeev.chess.ui.SectionLabel
import com.sajeev.chess.ui.TText
import com.sajeev.chess.ui.TopBar
import com.sajeev.chess.ui.theme
import java.text.DateFormat
import java.util.Date

@Composable
fun HistoryScreen(vm: AppViewModel) {
    val t = theme()
    val ctx = LocalContext.current
    ScreenColumn {
        TopBar("Recent games", onBack = { vm.back() })

        Panel(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            SectionLabel("Stats per level")
            Spacer(Modifier.size(8.dp))
            for (l in Level.entries) {
                val st = vm.stats(l)
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TText(l.label, Modifier.width(90.dp), size = 14.sp, weight = FontWeight.Bold)
                    TText(if (st.played == 0) "Not played yet" else "${st.won} W · ${st.drawn} D · ${st.lost} L" + if (st.assisted > 0) " · ${st.assisted} assisted" else "",
                        size = 13.sp, color = t.textMuted)
                }
            }
            val two = vm.stats(null)
            if (two.played > 0) TText("Two-player games: ${two.played}", Modifier.padding(top = 4.dp), size = 13.sp, color = t.textMuted)
        }

        if (vm.history.isEmpty()) {
            TText("Finished games will appear here. You can replay and review each one.", Modifier.padding(20.dp), size = 14.sp, color = t.textMuted)
        }
        val fmt = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        for (r in vm.history) {
            Panel(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), padding = 12.dp, onClick = { vm.go(Screen.Review(r)) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val (label, color) = when (r.personalResult) {
                        "WIN" -> (if (r.mode == Mode.TWO_PLAYER) "1-0" else "Won") to t.accentAlt
                        "LOSS" -> (if (r.mode == Mode.TWO_PLAYER) "0-1" else "Lost") to t.danger
                        else -> "Draw" to t.textMuted
                    }
                    TText(label, Modifier.width(56.dp), size = 15.sp, weight = FontWeight.Bold, color = color)
                    Column(Modifier.weight(1f)) {
                        TText(if (r.mode == Mode.COMPUTER) "vs Computer · ${r.level.label}" else "Two players", size = 14.sp, weight = FontWeight.Bold)
                        TText("${(r.moves.size + 1) / 2} moves · ${fmt.format(Date(r.endedAt))}" + if (r.assisted) " · assisted" else "", size = 12.sp, color = t.textMuted)
                    }
                    RoundIcon(Icons.Filled.Share, "Share", { sharePgn(ctx, vm.pgn(r)) }, size = 38.dp)
                }
            }
        }
    }
}
