package com.gridlock.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gridlock.app.GameViewModel
import com.gridlock.app.Screen

@Composable
fun GridlockApp(vm: GameViewModel) {
    val ui by vm.state.collectAsStateWithLifecycle()
    val palette = PALETTES[ui.profile.palette.coerceIn(0, PALETTES.lastIndex)]
    var paused by remember { mutableStateOf(false) }

    GridlockTheme(palette) {
        Box(Modifier.fillMaxSize().background(palette.background)) {
            if (!ui.loaded) return@Box // a single frame of plain background while the save loads

            // System back: never leaves the game by accident. In a run it opens the pause menu.
            BackHandler(enabled = ui.screen != Screen.HOME) {
                if (ui.screen == Screen.GAME && ui.runInProgress) paused = true else vm.back()
            }

            val actions = remember(vm) {
                GameActions(
                    selectHand = vm::selectHand, hover = vm::hover, release = vm::release, placeNow = vm::placeNow,
                    moveModifier = vm::moveModifier, chooseDraft = vm::chooseDraft, skipDraft = vm::skipDraft,
                    playAgain = { vm.state.value.game?.let { g -> vm.startRun(g.ascension, vm.state.value.mode) } },
                    home = { vm.open(Screen.HOME) }, abandon = vm::abandonRun, howToPlay = { vm.open(Screen.TUTORIAL) },
                )
            }

            AnimatedContent(
                targetState = ui.screen,
                transitionSpec = { fadeIn(tween(if (ui.profile.reduceMotion) 0 else 220)) togetherWith fadeOut(tween(if (ui.profile.reduceMotion) 0 else 160)) },
                label = "screen",
            ) { screen ->
                when (screen) {
                    Screen.HOME -> HomeScreen(
                        ui, onContinue = { vm.open(Screen.GAME) }, onStart = vm::startRun,
                        onTutorial = { vm.open(Screen.TUTORIAL) }, onCodex = { vm.open(Screen.CODEX) }, onSettings = { vm.open(Screen.SETTINGS) },
                    )
                    Screen.GAME -> GameScreen(ui, actions, showPause = paused, onPauseChange = { paused = it })
                    Screen.TUTORIAL -> TutorialScreen(onDone = vm::tutorialDone)
                    Screen.SETTINGS -> SettingsScreen(ui.profile, onChange = vm::updateProfile, onReset = vm::resetProgress, onBack = vm::back)
                    Screen.CODEX -> CodexScreen(onBack = vm::back)
                }
            }
        }
    }
}
