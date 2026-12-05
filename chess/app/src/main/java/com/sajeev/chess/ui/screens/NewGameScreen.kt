package com.sajeev.chess.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sajeev.chess.AppViewModel
import com.sajeev.chess.data.ClockConfig
import com.sajeev.chess.data.Mode
import com.sajeev.chess.data.SideChoice
import com.sajeev.chess.engine.Level
import com.sajeev.chess.ui.Chip
import com.sajeev.chess.ui.ChipGroup
import com.sajeev.chess.ui.Panel
import com.sajeev.chess.ui.PrimaryButton
import com.sajeev.chess.ui.SectionLabel
import com.sajeev.chess.ui.TText
import com.sajeev.chess.ui.ToggleRow
import com.sajeev.chess.ui.TopBar
import com.sajeev.chess.ui.theme

@Composable
fun NewGameScreen(vm: AppViewModel, mode: Mode) {
    val t = theme()
    val s = vm.settings
    var level by remember { mutableStateOf(s.lastLevel) }
    var side by remember { mutableStateOf(s.lastSide) }
    var clock by remember { mutableStateOf(if (mode == Mode.COMPUTER) s.lastClock else s.lastClock2p) }

    ScreenColumn {
        TopBar(if (mode == Mode.COMPUTER) "vs Computer" else "Two Players", onBack = { vm.back() })

        if (mode == Mode.COMPUTER) {
            Panel(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                SectionLabel("Level")
                Spacer(Modifier.height(10.dp))
                ChipGroup { Level.entries.forEach { l -> Chip(l.label, l == level, { level = l }) } }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (i in 1..5) {
                        Box(
                            Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp))
                                .background(if (i <= level.strength) Brush.horizontalGradient(listOf(t.accent, t.accentAlt)) else Brush.horizontalGradient(listOf(t.panelStrong, t.panelStrong)))
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                TText(level.blurb, size = 13.sp, color = t.textMuted)
                val st = vm.stats(level)
                if (st.played > 0) {
                    Spacer(Modifier.height(6.dp))
                    TText("Your record: ${st.won} won · ${st.drawn} drawn · ${st.lost} lost", size = 12.sp, color = t.textMuted)
                }
            }
            Panel(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                SectionLabel("Play as")
                Spacer(Modifier.height(10.dp))
                ChipGroup { SideChoice.entries.forEach { c -> Chip(c.label, c == side, { side = c }) } }
            }
        }

        Panel(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            SectionLabel("Clock")
            Spacer(Modifier.height(10.dp))
            ChipGroup { ClockConfig.OPTIONS.forEach { c -> Chip(c.label, c == clock, { clock = c }) } }
            if (clock.increment > 0) {
                Spacer(Modifier.height(8.dp))
                TText("${clock.minutes} minutes each, plus ${clock.increment} seconds per move", size = 12.sp, color = t.textMuted)
            }
        }

        if (mode == Mode.TWO_PLAYER) {
            Panel(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                ToggleRow("Face-to-face", s.faceToFace, { v -> vm.updateSettings { it.copy(faceToFace = v) } },
                    "Phone flat on the table: the top player's pieces and clock face them")
                ToggleRow("Auto-flip board", s.autoFlip, { v -> vm.updateSettings { it.copy(autoFlip = v) } },
                    "Turn the board towards whoever is to move")
            }
        } else {
            Panel(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), color = Color.Transparent) {
                TText("Hints and undo are always available. Games where you use them count as assisted in your stats.", size = 12.sp, color = t.textMuted)
            }
        }

        Spacer(Modifier.height(10.dp))
        PrimaryButton("Start game", {
            if (mode == Mode.COMPUTER) vm.startComputerGame(level, side, clock) else vm.startTwoPlayerGame(clock)
        }, Modifier.padding(horizontal = 16.dp))
    }
}
