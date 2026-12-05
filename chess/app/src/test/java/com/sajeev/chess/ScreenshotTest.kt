package com.sajeev.chess

import android.app.Application
import android.os.Looper
import java.time.Duration
import org.robolectric.Shadows.shadowOf
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.sajeev.chess.data.ClockConfig
import com.sajeev.chess.data.Mode
import com.sajeev.chess.data.SavedGame
import com.sajeev.chess.data.Settings
import com.sajeev.chess.data.Storage
import com.sajeev.chess.engine.Level
import com.sajeev.chess.engine.START_FEN
import com.sajeev.chess.engine.WHITE
import com.sajeev.chess.engine.parseSquare
import com.sajeev.chess.ui.theme.ThemeId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the real screens to PNGs (app/build/screens) for visual checks.
 * Run with: gradle :app:testDebugUnitTest -Pscreenshots
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val italian = "e2e4 e7e5 g1f3 b8c6 f1c4 g8f6".split(' ')

    private fun vm(
        theme: ThemeId = ThemeId.AURORA,
        moves: List<String> = italian,
        mode: Mode = Mode.COMPUTER,
        clock: ClockConfig = ClockConfig(5, 3),
        tutorialSeen: Boolean = true,
    ): AppViewModel {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        ctx.getSharedPreferences("chess", 0).edit().clear().commit()
        val st = Storage(ctx)
        st.saveSettings(Settings(theme = theme, tutorialSeen = tutorialSeen))
        if (moves.isNotEmpty()) {
            st.saveCurrent(SavedGame(mode, Level.HARD, WHITE, START_FEN, moves, clock, longArrayOf(252_000, 238_000), false, false, 0))
        }
        return AppViewModel(ctx)
    }

    private fun show(vm: AppViewModel) {
        rule.mainClock.autoAdvance = false
        rule.setContent { ChessApp(vm, rule.activity) }
        settle()
    }

    private fun settle(ms: Long = 1500) {
        var left = ms
        while (left > 0) {
            val step = minOf(left, 100L)
            rule.mainClock.advanceTimeBy(step)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(step))
            left -= step
        }
        rule.waitForIdle()
    }

    private fun shot(name: String, dialog: Boolean = false) {
        settle(600)
        ui { rule.activity.window.decorView.invalidate() }
        settle(100)
        if (dialog) captureScreenRoboImage("build/screens/$name.png")
        else rule.onRoot().captureRoboImage("build/screens/$name.png")
    }

    private fun ui(block: () -> Unit) = rule.runOnUiThread(block)

    private fun openGame(vm: AppViewModel) {
        ui { vm.continueGame() }
        settle()
        ui { vm.session!!.onTap(parseSquare("f3")) }
    }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneAllThemes() {
        val vm = vm()
        show(vm)
        shot("phone_home")
        openGame(vm)
        for (id in ThemeId.entries) {
            ui { vm.updateSettings { it.copy(theme = id) } }
            shot("phone_game_${id.name.lowercase()}")
        }
    }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneScreens() {
        val vm = vm()
        show(vm)
        ui { vm.go(Screen.NewGame(Mode.COMPUTER)) }
        shot("phone_newgame")
        ui { vm.home(); vm.go(Screen.Themes) }
        shot("phone_themes")
        ui { vm.home(); vm.go(Screen.Settings) }
        shot("phone_settings")
        ui { vm.home(); vm.go(Screen.Tutorial) }
        shot("phone_tutorial")
    }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun phoneGameOverAndReview() {
        // Scholar's mate: White mates on move 4.
        val vm = vm(moves = "e2e4 e7e5 f1c4 b8c6 d1h5 g8f6".split(' '), clock = ClockConfig.NONE)
        show(vm)
        ui { vm.continueGame() }
        settle()
        ui { vm.session!!.onTap(parseSquare("h5")); vm.session!!.onTap(parseSquare("f7")) }
        settle(2500)
        shot("phone_result", dialog = true)
        ui { vm.session!!.showResult = false; vm.lastRecord?.let { vm.go(Screen.Review(it)) } }
        repeat(40) { Thread.sleep(500); settle(200) }
        shot("phone_review")
    }

    @Test @Config(qualifiers = "w360dp-h640dp-hdpi")
    fun smallPhone() {
        val vm = vm(theme = ThemeId.STONE)
        show(vm); openGame(vm)
        shot("small_game_stone")
    }

    @Test @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun landscape() {
        val vm = vm(theme = ThemeId.NEON)
        show(vm); openGame(vm)
        shot("landscape_game_neon")
        ui { vm.updateSettings { it.copy(theme = ThemeId.AURORA) } }
        shot("landscape_game_aurora")
    }

    @Test @Config(qualifiers = "w673dp-h841dp-xhdpi")
    fun foldableUnfolded() {
        val vm = vm(theme = ThemeId.MARBLE)
        show(vm); openGame(vm)
        shot("fold_game_marble")
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun tabletLandscape() {
        val vm = vm(theme = ThemeId.PIXEL)
        show(vm); openGame(vm)
        shot("tablet_game_pixel")
    }

    @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun tabletPortrait() {
        val vm = vm(theme = ThemeId.MATERIAL, mode = Mode.TWO_PLAYER)
        show(vm)
        shot("tablet_home_material")
        openGame(vm)
        shot("tablet_game_material")
    }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun largeFontAfterComputerReply() {
        org.robolectric.RuntimeEnvironment.setFontScale(1.3f)
        val vm = vm(theme = ThemeId.MATERIAL, moves = emptyList())
        show(vm)
        ui { vm.startComputerGame(Level.EXTREME, com.sajeev.chess.data.SideChoice.WHITE, ClockConfig.NONE) }
        settle()
        ui { vm.session!!.onTap(parseSquare("b1")); vm.session!!.onTap(parseSquare("c3")) }
        repeat(10) { Thread.sleep(400); settle(300) }
        org.junit.Assert.assertTrue("Hint must be available after the computer replies", vm.session!!.canHint)
        shot("large_font_after_reply")
        ui { vm.home() }
        shot("large_font_home")
        ui { vm.go(Screen.NewGame(Mode.COMPUTER)) }
        shot("large_font_newgame")
        ui { vm.home(); vm.go(Screen.Settings) }
        shot("large_font_settings")
    }
}
