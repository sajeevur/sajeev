package com.gridlock.app.ui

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.gridlock.domain.Modifier as Mod
import com.gridlock.domain.Profile
import com.gridlock.domain.Rarity

@Composable
fun SettingsScreen(profile: Profile, onChange: ((Profile) -> Profile) -> Unit, onReset: () -> Unit, onBack: () -> Unit) {
    val p = LocalPalette.current
    var confirmReset by remember { mutableStateOf(false) }
    ScreenFrame("Settings", onBack) {
        Text("COLOUR THEME", style = MaterialTheme.typography.labelMedium, color = p.subtle)
        Spacer(Modifier.height(8.dp))
        PALETTES.forEachIndexed { i, pal ->
            val sel = profile.palette == i
            Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(14.dp)).background(pal.background)
                    .border(if (sel) 3.dp else 1.dp, if (sel) p.accent else p.line, RoundedCornerShape(14.dp))
                    .clickable(role = Role.RadioButton) { onChange { it.copy(palette = i) } }
                    .semantics { stateDescription = if (sel) "selected" else "not selected" }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(pal.name, style = MaterialTheme.typography.titleMedium, color = pal.text, modifier = Modifier.weight(1f))
                pal.suits.forEach { c -> Box(Modifier.padding(start = 6.dp).size(18.dp).clip(CircleShape).background(c)) }
            }
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(12.dp))
        Toggle("Vibration", "A light tick when you aim, a bump on a clear.", profile.haptics) { v -> onChange { it.copy(haptics = v) } }
        Toggle("Reduce motion", "Skip animations.", profile.reduceMotion) { v -> onChange { it.copy(reduceMotion = v) } }
        Toggle("Tap twice to place", "First tap previews, second tap on the same cell places. Prevents accidental moves.",
            profile.confirmMoves) { v -> onChange { it.copy(confirmMoves = v) } }
        Spacer(Modifier.height(20.dp))
        SecondaryButton("Reset progress", { confirmReset = true }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(24.dp))
        Text(
            "Gridlock works fully offline. It has no ads, no accounts, no tracking and asks for no permissions. " +
                "Your progress is stored only on this phone.",
            style = MaterialTheme.typography.bodyMedium, color = p.subtle,
        )
    }
    if (confirmReset) {
        ConfirmDialog(
            "Reset all progress?", "Best scores, wins, unlocked difficulties and any run in progress will be deleted. Settings are kept.",
            confirm = "Reset", onConfirm = { confirmReset = false; onReset() }, onDismiss = { confirmReset = false },
        )
    }
}

@Composable
private fun Toggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = p.text)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = p.subtle)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** All 24 modifiers, so players can learn them outside a run. */
@Composable
fun CodexScreen(onBack: () -> Unit) {
    val p = LocalPalette.current
    Box(Modifier.fillMaxSize().background(p.background), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 560.dp).fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Header("Modifiers", onBack) }
            for (r in Rarity.entries) {
                item {
                    Text(r.name, style = MaterialTheme.typography.labelMedium, color = p.rarity(r), modifier = Modifier.padding(top = 12.dp))
                }
                items(Mod.byRarity(r), key = { it.code }) { m ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.surface)
                            .border(1.dp, p.line, RoundedCornerShape(12.dp)).padding(12.dp).semantics(mergeDescendants = true) {},
                    ) {
                        Text(m.title, style = MaterialTheme.typography.titleMedium, color = p.text)
                        Text(m.text, style = MaterialTheme.typography.bodyMedium, color = p.subtle)
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ScreenFrame(title: String, onBack: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    Box(Modifier.fillMaxSize().background(p.background), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        ) {
            Header(title, onBack)
            content()
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Header(title: String, onBack: () -> Unit) {
    val p = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onBack).semantics { contentDescription = "Back" },
            contentAlignment = Alignment.Center,
        ) { Text("←", style = MaterialTheme.typography.headlineSmall, color = p.text) }
        Text(title, style = MaterialTheme.typography.headlineSmall, color = p.text)
    }
}
