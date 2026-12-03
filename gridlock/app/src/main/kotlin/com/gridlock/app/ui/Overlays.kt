package com.gridlock.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gridlock.app.RunMode
import com.gridlock.app.UiState
import com.gridlock.domain.DraftOption
import com.gridlock.domain.GameRules
import com.gridlock.domain.GameState
import com.gridlock.domain.LossReason
import com.gridlock.domain.Phase
import com.gridlock.domain.TileSpec

/** Post-stage reward screen. Tap a card to select it, then confirm; nothing happens on a single stray tap. */
@Composable
fun DraftOverlay(game: GameState, onChoose: (Int, Int?) -> Unit, onSkip: () -> Unit) {
    val p = LocalPalette.current
    var selected by remember(game.stage) { mutableStateOf<Int?>(null) }
    var replacing by remember(game.stage) { mutableStateOf(false) }
    val full = game.modifiers.size >= GameRules.MAX_MODIFIERS

    OverlayScaffold {
        if (replacing && selected != null) {
            val incoming = (game.draftOptions[selected!!] as DraftOption.AddModifier).modifier
            Text("Slots full", style = MaterialTheme.typography.headlineSmall, color = p.text)
            Text("Which modifier should ${incoming.title} replace?", style = MaterialTheme.typography.bodyLarge, color = p.subtle)
            Spacer(Modifier.height(16.dp))
            game.modifiers.forEachIndexed { i, m ->
                OptionCard(
                    title = "Replace ${m.title}", subtitle = m.text, accent = p.rarity(m.rarity),
                    selected = false, onClick = { onChoose(selected!!, i) },
                )
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(8.dp))
            SecondaryButton("Back", { replacing = false }, Modifier.fillMaxWidth())
            return@OverlayScaffold
        }

        Text("Stage ${game.stage} cleared!", style = MaterialTheme.typography.headlineSmall, color = p.good)
        Text("Pick one reward. Your board carries over to stage ${game.stage + 1}.", style = MaterialTheme.typography.bodyLarge, color = p.subtle)
        if (game.stage == GameRules.HAND_SIZE_BONUS_AFTER_STAGE) {
            Spacer(Modifier.height(8.dp))
            Chip("BONUS: hand size is now ${game.handSize}", p.good)
        }
        Spacer(Modifier.height(16.dp))
        game.draftOptions.forEachIndexed { i, o ->
            when (o) {
                is DraftOption.AddModifier -> OptionCard(
                    title = o.modifier.title,
                    tag = o.modifier.rarity.name.lowercase().replaceFirstChar { it.uppercase() } + if (full) " · replaces a slot" else "",
                    subtitle = o.modifier.text, accent = p.rarity(o.modifier.rarity),
                    selected = selected == i, onClick = { selected = i },
                )
                is DraftOption.UpgradeTiles -> OptionCard(
                    title = "Upgrade ${o.deckIndices.size} tiles", subtitle = "+1 value to these deck tiles:",
                    accent = p.accent, selected = selected == i, onClick = { selected = i },
                    tiles = o.deckIndices.map { game.deck[it] },
                    tilesAfter = o.deckIndices.map { game.deck[it].let { t -> t.copy(value = minOf(GameRules.MAX_TILE_VALUE, t.value + 1)) } },
                )
                is DraftOption.RemoveTiles -> OptionCard(
                    title = "Remove ${o.deckIndices.size} tiles", subtitle = "Thin your deck. These leave it for the rest of the run:",
                    accent = p.accent, selected = selected == i, onClick = { selected = i },
                    tiles = o.deckIndices.map { game.deck[it] },
                )
                is DraftOption.DuplicateTile -> OptionCard(
                    title = "Duplicate a tile", subtitle = "Add another copy of this tile to your deck:",
                    accent = p.accent, selected = selected == i, onClick = { selected = i },
                    tiles = listOf(game.deck[o.deckIndex]),
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(8.dp))
        val sel = selected
        BigButton(
            text = if (sel == null) "Tap a reward to select it" else "Take reward",
            enabled = sel != null,
            onClick = {
                if (sel == null) return@BigButton
                val o = game.draftOptions[sel]
                if (o is DraftOption.AddModifier && full) replacing = true else onChoose(sel, null)
            },
        )
        Spacer(Modifier.height(8.dp))
        SecondaryButton("Skip reward", onSkip, Modifier.fillMaxWidth())
    }
}

@Composable
private fun OptionCard(
    title: String,
    subtitle: String,
    accent: androidx.compose.ui.graphics.Color,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String? = null,
    tiles: List<TileSpec> = emptyList(),
    tilesAfter: List<TileSpec> = emptyList(),
) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).clip(shape)
            .background(if (selected) accent.copy(alpha = 0.12f) else p.surface)
            .border(if (selected) 3.dp else 1.5.dp, if (selected) accent else p.line, shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics(mergeDescendants = true) { this.selected = selected }
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(6.dp).height(22.dp).clip(RoundedCornerShape(3.dp)).background(accent))
            Spacer(Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = p.text, modifier = Modifier.weight(1f))
            if (tag != null) Text(tag, style = MaterialTheme.typography.labelMedium, color = accent)
        }
        Spacer(Modifier.height(4.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = p.subtle)
        if (tiles.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                tiles.forEachIndexed { i, t ->
                    TileView(t, SmallTile)
                    tilesAfter.getOrNull(i)?.let {
                        Text("→", color = p.subtle, fontSize = 18.sp)
                        TileView(it, SmallTile)
                        Spacer(Modifier.width(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun ResultOverlay(ui: UiState, game: GameState, onPlayAgain: () -> Unit, onHome: () -> Unit) {
    val p = LocalPalette.current
    val won = game.phase == Phase.WON
    val result = ui.result
    OverlayScaffold(center = true) {
        Text(if (won) "You beat all ${GameRules.STAGES} stages!" else "Run over", style = MaterialTheme.typography.headlineSmall,
            color = if (won) p.good else p.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                won -> "Ascension ${game.ascension} complete."
                game.lossReason == LossReason.BOARD_FULL -> "The board filled up on stage ${game.stage}."
                else -> "Out of moves on stage ${game.stage}: ${fmt(game.stageScore)} of ${fmt(game.target)}."
            },
            style = MaterialTheme.typography.bodyLarge, color = p.subtle, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Text("TOTAL SCORE", style = MaterialTheme.typography.labelMedium, color = p.subtle)
        Text(fmt(game.totalScore), fontSize = 44.sp, fontWeight = FontWeight.Black, color = p.text)
        if (result != null) {
            Text(if (result.newBest) "New best!" else "Best: ${fmt(result.best)}", style = MaterialTheme.typography.titleMedium,
                color = if (result.newBest) p.good else p.subtle)
            result.unlocked?.let {
                Spacer(Modifier.height(12.dp))
                Chip("UNLOCKED: Ascension $it", p.legendary)
            }
        }
        if (ui.mode == RunMode.DAILY) {
            Spacer(Modifier.height(8.dp))
            Text("Daily challenge · come back tomorrow for a new board", style = MaterialTheme.typography.bodyMedium, color = p.subtle,
                textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(28.dp))
        BigButton(if (ui.mode == RunMode.DAILY) "Try today's daily again" else "Play again", onPlayAgain)
        Spacer(Modifier.height(8.dp))
        SecondaryButton("Home", onHome, Modifier.fillMaxWidth())
    }
}

/** Full-screen sheet over the board; scrolls on small phones. */
@Composable
private fun OverlayScaffold(center: Boolean = false, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    // Swallow taps so nothing underneath (dock, hand, board) can be pressed through the overlay.
    val blocker = remember { MutableInteractionSource() }
    Box(
        Modifier.fillMaxSize().background(p.background.copy(alpha = 0.97f)).clickable(interactionSource = blocker, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 520.dp).fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start,
            content = content,
        )
    }
}
