package com.gridlock.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gridlock.app.RunMode
import com.gridlock.app.UiState
import com.gridlock.domain.ChainKind
import com.gridlock.domain.GameRules
import com.gridlock.domain.GameState
import com.gridlock.domain.Modifier as Mod
import com.gridlock.domain.Phase
import com.gridlock.domain.Scoring
import com.gridlock.domain.Suit
import com.gridlock.domain.TurnBreakdown
import kotlinx.coroutines.delay

/** Everything the game screen can ask the ViewModel to do. */
class GameActions(
    val selectHand: (Int) -> Unit,
    val hover: (com.gridlock.domain.Pos?) -> Unit,
    val release: (com.gridlock.domain.Pos?) -> Unit,
    val placeNow: (com.gridlock.domain.Pos) -> Unit,
    val moveModifier: (Int, Int) -> Unit,
    val chooseDraft: (Int, Int?) -> Unit,
    val skipDraft: () -> Unit,
    val playAgain: () -> Unit,
    val home: () -> Unit,
    val abandon: () -> Unit,
    val howToPlay: () -> Unit,
)

@Composable
fun GameScreen(ui: UiState, actions: GameActions, showPause: Boolean, onPauseChange: (Boolean) -> Unit) {
    val game = ui.game ?: return
    val p = LocalPalette.current
    val haptic = LocalHapticFeedback.current
    var infoSlot by remember { mutableStateOf<Int?>(null) }
    var showDeck by remember { mutableStateOf(false) }

    // Haptics: a light tick when the preview moves to a usable cell, a heavier one on a clear.
    LaunchedEffect(ui.hover, ui.preview != null) {
        if (ui.profile.haptics && ui.hover != null && ui.preview != null) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    LaunchedEffect(ui.event?.id) {
        val e = ui.event ?: return@LaunchedEffect
        if (ui.profile.haptics && (e.turn.clears || e.stageCleared)) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    // Let the last move's animation play before the draft / result covers the board.
    var overlayReady by remember { mutableStateOf(game.phase == Phase.PLAYING) }
    LaunchedEffect(game.phase, ui.event?.id) {
        if (game.phase == Phase.PLAYING) { overlayReady = false; return@LaunchedEffect }
        if (ui.event?.stageCleared == true || game.phase == Phase.LOST) delay(if (ui.profile.reduceMotion) 150 else 950)
        overlayReady = true
    }

    Box(Modifier.fillMaxSize().background(p.background)) {
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TopBar(ui, game, onPause = { onPauseChange(true) })
            if (game.stage == GameRules.MID_BOSS_STAGE && game.phase == Phase.PLAYING) {
                Text(
                    "BOSS STAGE · the center cell is locked",
                    style = MaterialTheme.typography.labelLarge, color = p.onAccent, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(p.bad).padding(vertical = 6.dp),
                )
            }
            ScoreBar(game)
            ModifierDock(game, onTap = { infoSlot = it })
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                val side = if (maxWidth < maxHeight) maxWidth else maxHeight
                BoardView(
                    game = game, selectedHand = ui.selectedHand, hover = ui.hover, preview = ui.preview, armed = ui.armed,
                    event = ui.event, reduceMotion = ui.profile.reduceMotion, enabled = game.phase == Phase.PLAYING,
                    onHover = actions.hover, onRelease = actions.release, onAccessiblePlace = actions.placeNow,
                    modifier = Modifier.size(side),
                )
            }
            HintStrip(ui, game)
            HandTray(game, ui.selectedHand, actions.selectHand, onDeck = { showDeck = true })
        }

        AnimatedVisibility(
            visible = game.phase == Phase.DRAFT && overlayReady,
            enter = fadeIn(tween(220)) + slideInVertically(tween(320)) { it / 6 },
            exit = fadeOut(tween(160)),
        ) { DraftOverlay(game, actions.chooseDraft, actions.skipDraft) }

        AnimatedVisibility(
            visible = (game.phase == Phase.WON || game.phase == Phase.LOST) && overlayReady,
            enter = fadeIn(tween(260)) + slideInVertically(tween(360)) { it / 6 },
            exit = fadeOut(tween(160)),
        ) { ResultOverlay(ui, game, actions.playAgain, actions.home) }
    }

    infoSlot?.let { slot ->
        val mod = game.modifiers.getOrNull(slot)
        if (mod == null) {
            InfoDialog("Empty slot", onDismiss = { infoSlot = null }) {
                Text("Clear a stage to pick a modifier. You can hold up to ${GameRules.MAX_MODIFIERS}.", style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            ModifierInfoDialog(mod, slot, game.modifiers.size, onMove = { to -> actions.moveModifier(slot, to); infoSlot = to }, onDismiss = { infoSlot = null })
        }
    }
    if (showDeck) DeckDialog(game, onDismiss = { showDeck = false })
    if (showPause) PauseDialog(
        onResume = { onPauseChange(false) },
        onHowTo = { onPauseChange(false); actions.howToPlay() },
        onHome = { onPauseChange(false); actions.home() },
        onAbandon = { onPauseChange(false); actions.abandon() },
    )
}

@Composable
private fun TopBar(ui: UiState, game: GameState, onPause: () -> Unit) {
    val p = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = onPause, modifier = Modifier.size(48.dp).semantics { contentDescription = "Pause menu" }) {
            Canvas(Modifier.size(18.dp)) {
                val w = size.width * 0.3f
                drawRoundRect(p.text, Offset.Zero, Size(w, size.height), CornerRadius(w / 3))
                drawRoundRect(p.text, Offset(size.width - w, 0f), Size(w, size.height), CornerRadius(w / 3))
            }
        }
        Spacer(Modifier.width(4.dp))
        Text("STAGE ${game.stage}/${GameRules.STAGES}", style = MaterialTheme.typography.titleLarge, color = p.text)
        Spacer(Modifier.weight(1f))
        Chip(if (ui.mode == RunMode.DAILY) "DAILY" else "ASC ${game.ascension}", p.accent)
    }
}

@Composable
fun Chip(text: String, color: androidx.compose.ui.graphics.Color) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.border(1.5.dp, color, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun ScoreBar(game: GameState) {
    val p = LocalPalette.current
    val shown by animateIntAsState(game.stageScore, tween(450), label = "score")
    val fraction by animateFloatAsState((game.stageScore.toFloat() / game.target).coerceIn(0f, 1f), spring(stiffness = 300f), label = "bar")
    val done = game.stageScore >= game.target
    Column(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = "Score ${game.stageScore} of ${game.target}. ${game.movesLeft} moves left."
        },
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(fmt(shown), fontSize = 30.sp, fontWeight = FontWeight.Black, color = if (done) p.good else p.text)
            Text(" / ${fmt(game.target)}", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = p.subtle, modifier = Modifier.padding(bottom = 3.dp))
            Spacer(Modifier.weight(1f))
            MovesPips(game.movesLeft)
        }
        Spacer(Modifier.height(6.dp))
        Canvas(Modifier.fillMaxWidth().height(12.dp)) {
            val r = CornerRadius(size.height / 2)
            drawRoundRect(p.cell, cornerRadius = r)
            if (fraction > 0f) drawRoundRect(if (done) p.good else p.accent, size = Size(size.width * fraction, size.height), cornerRadius = r)
        }
    }
}

@Composable
private fun MovesPips(moves: Int) {
    val p = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        val pips = moves.coerceAtMost(8)
        for (i in 0 until pips) {
            Box(Modifier.padding(horizontal = 2.dp).size(10.dp).clip(CircleShape).background(if (moves <= 1) p.bad else p.accent))
        }
        Spacer(Modifier.width(6.dp))
        Text(
            if (moves == 1) "1 move left" else "$moves moves left",
            style = MaterialTheme.typography.labelLarge, color = if (moves <= 1) p.bad else p.text,
        )
    }
}

@Composable
private fun ModifierDock(game: GameState, onTap: (Int) -> Unit) {
    val p = LocalPalette.current
    Column {
        Text("MODIFIERS · apply left to right · tap for details", style = MaterialTheme.typography.labelMedium, color = p.subtle)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            for (i in 0 until GameRules.MAX_MODIFIERS) {
                val m = game.modifiers.getOrNull(i)
                val color = m?.let { p.rarity(it.rarity) } ?: p.line
                Box(
                    Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (m == null) p.background else p.surface)
                        .border(if (m == null) 1.dp else 2.dp, color, RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button) { onTap(i) }
                        .semantics { contentDescription = m?.let { "Slot ${i + 1}: ${it.title}. ${it.text}" } ?: "Slot ${i + 1}: empty" }
                        .padding(4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        // Non-breaking hyphen so "Mono-Suit" never splits mid-word.
                        m?.title?.replace('-', '\u2011') ?: "+",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, letterSpacing = 0.sp),
                        color = if (m == null) p.line else p.text,
                        textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun HintStrip(ui: UiState, game: GameState) {
    val p = LocalPalette.current
    val (line1, line2) = when {
        game.phase != Phase.PLAYING -> "" to ""
        ui.preview != null -> describe(ui.preview, game.hand.getOrNull(ui.selectedHand)?.suit) to equation(ui.preview)
        ui.hover != null -> "You can't place there" to "Pick an empty cell"
        ui.event != null -> ("Last move: " + describe(ui.event.turn, ui.event.tile.suit, past = true)) to equation(ui.event.turn)
        else -> "Press a cell to preview · lift to place" to "Slide off the board to cancel"
    }
    Column(Modifier.fillMaxWidth().heightIn(min = 44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(line1, style = MaterialTheme.typography.titleMedium, color = p.text, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(line2, style = MaterialTheme.typography.bodyMedium, color = p.subtle, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun describe(t: TurnBreakdown, suit: Suit?, past: Boolean = false): String {
    val n = t.chain.size
    val what = when (t.kind) {
        ChainKind.SINGLE -> "Single tile"
        ChainKind.SUIT -> "Shape chain of $n"
        ChainKind.VALUE -> "Number chain of $n"
    }
    if (!t.clears) return what
    return "$what · ${if (past) "cleared" else "clears"} → ${suit?.glyph() ?: ""}${t.spawnValue}"
}

private fun equation(t: TurnBreakdown): String {
    val ff = if (t.finalFactor > 1) " × ${t.finalFactor}" else ""
    return "${t.base} pts × ${Scoring.fmtMult(t.mult)}$ff = ${t.score}"
}

@Composable
private fun HandTray(game: GameState, selected: Int, onSelect: (Int) -> Unit, onDeck: () -> Unit) {
    val p = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text("HAND", style = MaterialTheme.typography.labelMedium, color = p.subtle, modifier = Modifier.width(44.dp))
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center) {
            game.hand.forEachIndexed { i, tile ->
                val isSel = i == selected
                val lift by animateDpAsState(if (isSel) (-8).dp else 0.dp, spring(dampingRatio = 0.6f, stiffness = 500f), label = "lift")
                Box(
                    Modifier.padding(horizontal = 5.dp).offset(y = lift).size(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(if (isSel) 3.dp else 0.dp, if (isSel) p.accent else p.background, RoundedCornerShape(14.dp))
                        .clickable(role = Role.RadioButton) { onSelect(i) }
                        .semantics {
                            contentDescription = "${tile.suit.label()} ${tile.value}"
                            stateDescription = if (isSel) "selected" else "not selected"
                        },
                    contentAlignment = Alignment.Center,
                ) { TileView(tile.spec, 66.dp) }
            }
        }
        Surface(
            onClick = onDeck,
            shape = RoundedCornerShape(10.dp),
            color = p.surface,
            border = BorderStroke(1.dp, p.line),
            modifier = Modifier.width(52.dp).heightIn(min = 52.dp).semantics { contentDescription = "Deck: ${game.drawPile.size} tiles left. Tap for details." },
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.padding(4.dp)) {
                Text("${game.drawPile.size}", style = MaterialTheme.typography.titleMedium, color = p.text)
                Text("DECK", style = MaterialTheme.typography.labelMedium, color = p.subtle, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun ModifierInfoDialog(mod: Mod, slot: Int, count: Int, onMove: (Int) -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    InfoDialog(mod.title, onDismiss) {
        Chip("${mod.code} · ${mod.rarity.name.lowercase().replaceFirstChar { it.uppercase() }}", p.rarity(mod.rarity))
        Spacer(Modifier.height(12.dp))
        Text(mod.text, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(12.dp))
        Text("Slot ${slot + 1} of $count. Modifiers apply from left to right; order matters for Prism Echo.",
            style = MaterialTheme.typography.bodyMedium, color = p.subtle)
        if (count > 1) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("◀ Move left", onClick = { onMove(slot - 1) }, enabled = slot > 0, modifier = Modifier.weight(1f))
                SecondaryButton("Move right ▶", onClick = { onMove(slot + 1) }, enabled = slot < count - 1, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DeckDialog(game: GameState, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    val counts = game.drawPile.groupingBy { it }.eachCount()
    val values = (game.deck.map { it.value } + game.drawPile.map { it.value }).distinct().sorted()
    InfoDialog("Next draws", onDismiss) {
        Text("${game.drawPile.size} tiles left before the deck reshuffles (${game.deck.size} in your deck).",
            style = MaterialTheme.typography.bodyMedium, color = p.subtle)
        Spacer(Modifier.height(12.dp))
        for (s in Suit.entries) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                Text(s.glyph(), color = p.suit(s), fontSize = 22.sp, modifier = Modifier.width(32.dp))
                for (v in values) {
                    val c = counts[com.gridlock.domain.TileSpec(s, v)] ?: 0
                    Text(
                        if (c == 0) "·" else "$v×$c",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (c == 0) p.line else p.text,
                        modifier = Modifier.width(44.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PauseDialog(onResume: () -> Unit, onHowTo: () -> Unit, onHome: () -> Unit, onAbandon: () -> Unit) {
    var confirmAbandon by remember { mutableStateOf(false) }
    if (confirmAbandon) {
        ConfirmDialog(
            "Abandon this run?", "Your progress in this run will be lost. Records and unlocks are kept.",
            confirm = "Abandon", onConfirm = onAbandon, onDismiss = { confirmAbandon = false },
        )
        return
    }
    InfoDialog("Paused", onDismiss = onResume) {
        Text("Your run is saved automatically.", style = MaterialTheme.typography.bodyMedium, color = LocalPalette.current.subtle)
        Spacer(Modifier.height(16.dp))
        BigButton("Resume", onResume)
        Spacer(Modifier.height(8.dp))
        SecondaryButton("How to play", onHowTo, Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        SecondaryButton("Save & go home", onHome, Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        SecondaryButton("Abandon run", { confirmAbandon = true }, Modifier.fillMaxWidth())
    }
}

/** Shared size helper for overlay tiles. */
internal val SmallTile: Dp = 40.dp
