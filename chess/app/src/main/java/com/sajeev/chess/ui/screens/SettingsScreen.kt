package com.sajeev.chess.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sajeev.chess.AppViewModel
import com.sajeev.chess.Screen
import com.sajeev.chess.data.AnimSpeed
import com.sajeev.chess.data.Appearance
import com.sajeev.chess.engine.Position
import com.sajeev.chess.ui.Chip
import com.sajeev.chess.ui.ChipGroup
import com.sajeev.chess.ui.Panel
import com.sajeev.chess.ui.ProvideChessTheme
import com.sajeev.chess.ui.SectionLabel
import com.sajeev.chess.ui.TText
import com.sajeev.chess.ui.ToggleRow
import com.sajeev.chess.ui.TopBar
import com.sajeev.chess.ui.board.BoardState
import com.sajeev.chess.ui.board.ChessBoard
import com.sajeev.chess.ui.theme
import com.sajeev.chess.ui.theme.ThemeId
import com.sajeev.chess.ui.theme.Themes

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val t = theme()
    val s = vm.settings
    val ctx = LocalContext.current
    ScreenColumn {
        TopBar("Settings", onBack = { vm.back() })

        Panel(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), onClick = { vm.go(Screen.Themes) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SectionLabel("Theme")
                    Spacer(Modifier.height(4.dp))
                    TText(t.name, size = 17.sp, weight = FontWeight.Bold, heading = true)
                    TText("${t.description} ${t.soundLabel}.", size = 12.sp, color = t.textMuted)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = t.textMuted)
            }
        }

        Panel(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            SectionLabel("Sound & feel")
            ToggleRow("Sounds", s.sound, { v -> vm.updateSettings { it.copy(sound = v) } })
            ToggleRow("Vibration", s.vibration, { v -> vm.updateSettings { it.copy(vibration = v) } })
            Spacer(Modifier.height(6.dp))
            TText("Animation speed", size = 15.sp)
            Spacer(Modifier.height(8.dp))
            ChipGroup { AnimSpeed.entries.forEach { a -> Chip(a.label, a == s.animSpeed, { vm.updateSettings { it.copy(animSpeed = a) } }) } }
        }

        Panel(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            SectionLabel("Board")
            ToggleRow("Show legal moves", s.showLegal, { v -> vm.updateSettings { it.copy(showLegal = v) } })
            ToggleRow("Show advantage bar", s.showEval, { v -> vm.updateSettings { it.copy(showEval = v) } }, "Who is ahead, according to the engine")
            ToggleRow("Show threats on Easy", s.showThreats, { v -> vm.updateSettings { it.copy(showThreats = v) } }, "Marks your pieces that can be captured for free")
        }

        Panel(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            SectionLabel("Two players")
            ToggleRow("Face-to-face", s.faceToFace, { v -> vm.updateSettings { it.copy(faceToFace = v) } }, "Top player's pieces and clock face them")
            ToggleRow("Auto-flip board", s.autoFlip, { v -> vm.updateSettings { it.copy(autoFlip = v) } }, "Turn the board to whoever is to move")
        }

        Panel(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            SectionLabel("Appearance")
            TText("Light / dark applies to Material You and Simple", size = 12.sp, color = t.textMuted)
            Spacer(Modifier.height(8.dp))
            ChipGroup { Appearance.entries.forEach { a -> Chip(a.label, a == s.appearance, { vm.updateSettings { it.copy(appearance = a) } }) } }
        }

        Panel(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), onClick = { vm.go(Screen.Tutorial) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    TText("How the pieces move", size = 15.sp, weight = FontWeight.Bold)
                    TText("Short tutorial for beginners", size = 12.sp, color = t.textMuted)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = t.textMuted)
            }
        }

        val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
        Spacer(Modifier.height(10.dp))
        TText("Aurora Chess $version · No ads · No internet permission", Modifier.align(Alignment.CenterHorizontally), size = 12.sp, color = t.textMuted)
    }
}

@Composable
fun ThemesScreen(vm: AppViewModel) {
    val current = theme()
    val ctx = LocalContext.current
    val sysDark = isSystemInDarkTheme()
    val dark = when (vm.settings.appearance) { Appearance.SYSTEM -> sysDark; Appearance.LIGHT -> false; Appearance.DARK -> true }
    val dynamic = remember(dark) { if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx) }
    val preview = remember { BoardState(Position.fromFen("r1bqkb1r/pppp1ppp/2n2n2/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w").board.copyOf(), lastFrom = 62, lastTo = 45) }
    ScreenColumn {
        TopBar("Themes", onBack = { vm.back() })
        TText("Each theme changes the board, pieces, colours, sounds and animations together.", Modifier.padding(horizontal = 20.dp, vertical = 4.dp), size = 13.sp, color = current.textMuted)
        for (id in Themes.ids) {
            val th = remember(id, dark, dynamic) { Themes.build(id, dark, dynamic) }
            val selected = id == vm.settings.theme
            val shape = RoundedCornerShape(current.corner)
            Box(
                Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    .then(if (selected) Modifier.border(2.dp, current.accent, shape) else Modifier)
            ) {
                Panel(padding = 10.dp, onClick = { vm.previewTheme(id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(84.dp).clip(RoundedCornerShape(14.dp)).background(th.bg), contentAlignment = Alignment.Center) {
                            ProvideChessTheme(th, dynamic) {
                                ChessBoard(preview, th, Modifier.size(80.dp), coordinates = false)
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TText(th.name, size = 16.sp, weight = FontWeight.Bold, heading = true)
                                if (id == ThemeId.AURORA) {
                                    Spacer(Modifier.width(6.dp))
                                    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(current.accent.copy(alpha = 0.2f)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                                        TText("Default", size = 10.sp, color = current.accent, weight = FontWeight.Bold)
                                    }
                                }
                            }
                            TText(th.description, size = 12.sp, color = current.textMuted)
                            TText(th.soundLabel, size = 12.sp, color = current.textMuted, weight = FontWeight.Bold)
                        }
                        if (selected) {
                            Box(Modifier.size(26.dp).clip(CircleShape).background(Brush.linearGradient(listOf(current.accent, current.accentAlt))), contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Check, null, tint = current.onAccent, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
