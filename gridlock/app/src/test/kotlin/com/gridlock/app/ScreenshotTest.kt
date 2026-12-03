package com.gridlock.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.gridlock.app.ui.DraftOverlay
import com.gridlock.app.ui.GameActions
import com.gridlock.app.ui.GameScreen
import com.gridlock.app.ui.GridlockTheme
import com.gridlock.app.ui.HomeScreen
import com.gridlock.app.ui.PALETTES
import com.gridlock.app.ui.ResultOverlay
import com.gridlock.app.ui.SettingsScreen
import com.gridlock.app.ui.TutorialScreen
import com.gridlock.domain.DraftOption
import com.gridlock.domain.GameEngine
import com.gridlock.domain.GameState
import com.gridlock.domain.Modifier
import com.gridlock.domain.Phase
import com.gridlock.domain.Pos
import com.gridlock.domain.Profile
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders each screen to build/outputs/roborazzi/ (run `./gradlew :app:recordRoborazziDebug`). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {

    @get:Rule val compose = createComposeRule()

    private val noActions = GameActions({}, {}, {}, {}, { _, _ -> }, { _, _ -> }, {}, {}, {}, {}, {})

    /** A mid-run board: plays greedy moves until stage 3 with a few modifiers. */
    private fun midRun(): GameState {
        var s = GameEngine.newRun(seed = 2026, modifiers = listOf(Modifier.ODDITY, Modifier.MONO_SUIT, Modifier.PRISM_ECHO))
        repeat(40) {
            if (s.stage >= 3 && s.board.occupiedCount >= 7) return s
            s = when (s.phase) {
                Phase.DRAFT -> GameEngine.skipDraft(s)
                Phase.PLAYING -> {
                    val (h, p) = s.hand.indices.flatMap { h -> s.placeableCells().map { h to it } }
                        .maxBy { (h, p) -> GameEngine.preview(s, h, p)!!.score }
                    GameEngine.place(s, h, p).state
                }
                else -> return s
            }
        }
        return s
    }

    private fun shot(name: String, palette: Int = 0, content: @Composable () -> Unit) {
        compose.setContent { GridlockTheme(PALETTES[palette]) { content() } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private fun ui(game: GameState?, profile: Profile = Profile(tutorialSeen = true)) =
        UiState(loaded = true, screen = Screen.GAME, game = game, profile = profile)

    @Test fun home() = shot("01_home") {
        HomeScreen(ui(midRun(), Profile(unlockedAscension = 2, bestScore = listOf(4210, 1880, 0, 0, 0), tutorialSeen = true)), {}, { _, _ -> }, {}, {}, {})
    }

    @Test fun game() = shot("02_game") { GameScreen(ui(midRun()), noActions, false) {} }

    @Test fun gamePreview() {
        val g = midRun()
        val cell = g.placeableCells().maxBy { GameEngine.preview(g, 0, it)!!.score }
        shot("03_game_preview") {
            GameScreen(ui(g).copy(hover = cell, preview = GameEngine.preview(g, 0, cell)), noActions, false) {}
        }
    }

    @Test fun gameMidnight() = shot("04_game_midnight", palette = 1) { GameScreen(ui(midRun()), noActions, false) {} }

    @Test fun gameTerminal() = shot("05_game_terminal", palette = 3) { GameScreen(ui(midRun()), noActions, false) {} }

    @Test fun draft() {
        val g = midRun().copy(
            phase = Phase.DRAFT, stage = 2,
            draftOptions = listOf(
                DraftOption.AddModifier(Modifier.FIBONACCI), DraftOption.AddModifier(Modifier.CORNERSTONE),
                DraftOption.AddModifier(Modifier.SINGULARITY), DraftOption.UpgradeTiles(listOf(0, 5)),
            ),
        )
        shot("06_draft") { DraftOverlay(g, { _, _ -> }, {}) }
    }

    @Test fun result() {
        val g = midRun().copy(phase = Phase.LOST, lossReason = com.gridlock.domain.LossReason.OUT_OF_MOVES)
        shot("07_result") { ResultOverlay(ui(g).copy(result = RunResult(newBest = true, best = 812, unlocked = null)), g, {}, {}) }
    }

    @Test fun tutorial() = shot("08_tutorial") { TutorialScreen {} }

    @Test fun settings() = shot("09_settings") { SettingsScreen(Profile(), {}, {}, {}) }

    @Test fun bossStage() {
        val g = midRun().copy(stage = 5, board = midRun().board.with(Pos.CENTER, null))
        shot("10_boss", palette = 2) { GameScreen(ui(g), noActions, false) {} }
    }
}
