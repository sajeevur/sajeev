package com.gridlock.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gridlock.app.GameViewModel
import com.gridlock.app.RunMode
import com.gridlock.app.UiState
import com.gridlock.domain.GameRules
import com.gridlock.domain.Suit

@Composable
fun HomeScreen(
    ui: UiState,
    onContinue: () -> Unit,
    onStart: (Int, RunMode) -> Unit,
    onTutorial: () -> Unit,
    onCodex: () -> Unit,
    onSettings: () -> Unit,
) {
    val p = LocalPalette.current
    val profile = ui.profile
    var asc by rememberSaveable { mutableStateOf(profile.unlockedAscension) }
    var confirm by remember { mutableStateOf<Pair<Int, RunMode>?>(null) }
    fun start(a: Int, mode: RunMode) {
        if (ui.runInProgress) confirm = a to mode else onStart(a, mode)
    }

    Box(Modifier.fillMaxSize().background(p.background), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 520.dp).fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(24.dp))
            Logo()
            Spacer(Modifier.height(16.dp))
            Text("GRIDLOCK", style = MaterialTheme.typography.displaySmall, color = p.text)
            Text("Chain same shapes or same numbers.\nBeat ${GameRules.STAGES} stages.", style = MaterialTheme.typography.bodyLarge,
                color = p.subtle, textAlign = TextAlign.Center)
            Spacer(Modifier.height(32.dp))

            val g = ui.game
            if (ui.runInProgress && g != null) {
                BigButton("Continue · Stage ${g.stage} · " + if (ui.mode == RunMode.DAILY) "Daily" else "Asc ${g.ascension}", onContinue)
                Spacer(Modifier.height(20.dp))
            }

            // Ascension picker: locked tiers are shown, with how to unlock them.
            Text("DIFFICULTY", style = MaterialTheme.typography.labelMedium, color = p.subtle, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                for (a in 0..GameRules.MAX_ASCENSION) {
                    val locked = a > profile.unlockedAscension
                    val sel = a == asc
                    Box(
                        Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (sel) p.accent else p.surface)
                            .border(1.5.dp, if (sel) p.accent else p.line, RoundedCornerShape(12.dp))
                            .clickable(enabled = !locked, role = Role.RadioButton) { asc = a }
                            .semantics {
                                contentDescription = "Ascension $a"
                                stateDescription = when { locked -> "locked"; sel -> "selected"; else -> "not selected" }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(if (locked) "🔒" else "$a", style = MaterialTheme.typography.titleMedium,
                            color = if (sel) p.onAccent else if (locked) p.line else p.text)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (profile.unlockedAscension < GameRules.MAX_ASCENSION) "Win on Ascension ${profile.unlockedAscension} to unlock the next."
                else "All difficulties unlocked.",
                style = MaterialTheme.typography.bodyMedium, color = p.subtle, modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            BigButton("New run · Ascension $asc", { start(asc, RunMode.NORMAL) })
            Text("Best: ${fmt(profile.bestScore[asc])} · Wins: ${profile.wins[asc]}", style = MaterialTheme.typography.bodyMedium,
                color = p.subtle, modifier = Modifier.padding(top = 6.dp))

            Spacer(Modifier.height(20.dp))
            val todayBest = if (profile.dailyDate == GameViewModel.today()) profile.dailyBest else 0L
            SecondaryButton(
                "Daily challenge" + if (todayBest > 0) " · today's best ${fmt(todayBest)}" else " · same board for everyone",
                { start(0, RunMode.DAILY) }, Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SecondaryButton("How to play", onTutorial, Modifier.weight(1f))
                SecondaryButton("Modifiers", onCodex, Modifier.weight(1f))
                SecondaryButton("Settings", onSettings, Modifier.weight(1f))
            }
            Spacer(Modifier.height(28.dp))
            Text("Offline · No ads · No tracking · No permissions", style = MaterialTheme.typography.labelMedium, color = p.subtle)
        }
    }

    confirm?.let { (a, mode) ->
        ConfirmDialog(
            title = "Start a new run?",
            text = "You have a run in progress. Starting a new one ends it.",
            confirm = "Start new", onConfirm = { confirm = null; onStart(a, mode) }, onDismiss = { confirm = null },
        )
    }
}

/** The four shapes, gently bobbing. */
@Composable
private fun Logo() {
    val p = LocalPalette.current
    val measurer = rememberTextMeasurer()
    val t = rememberInfiniteTransition(label = "logo")
    val bob by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "bob")
    Canvas(Modifier.size(132.dp).semantics { contentDescription = "Gridlock logo" }) {
        val cell = size.width / 2
        Suit.entries.forEachIndexed { i, s ->
            val dy = (if (i % 2 == 0) bob else 1f - bob) * cell * 0.06f
            drawTile(s, i + 1, Offset((i % 2) * cell, (i / 2) * cell - dy), cell, p, measurer)
        }
    }
}
