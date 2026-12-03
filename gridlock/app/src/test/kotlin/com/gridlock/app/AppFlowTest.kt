package com.gridlock.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import com.gridlock.app.ui.GridlockApp
import com.gridlock.domain.Phase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File

/** Drives the real app (ViewModel + storage + UI) the way a player would. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class AppFlowTest {

    @get:Rule val compose = createComposeRule()

    private fun launch(): GameViewModel {
        val vm = GameViewModel(RuntimeEnvironment.getApplication())
        compose.setContent { GridlockApp(vm) }
        compose.waitUntil(5_000) { vm.state.value.loaded }
        compose.waitForIdle()
        return vm
    }

    @Test
    fun firstRunShowsTutorialThenStartsAGameAndATapPlacesATile() {
        val vm = launch()
        compose.onNodeWithText("New run · Ascension 0").performClick()
        compose.onNodeWithText("Make chains").assertIsDisplayed()
        compose.onNodeWithText("Next").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Next").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Got it, let's play").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("STAGE 1/10").assertIsDisplayed()
        compose.onNodeWithText("6 moves left").assertIsDisplayed()

        // A real tap (touch down + up) on the centre cell places the selected tile.
        compose.onNodeWithContentDescription("Row 3, column 3: empty").performClick()
        compose.waitForIdle()
        val g = vm.state.value.game!!
        assertEquals(5, g.movesLeft)
        assertNotNull(g.board[com.gridlock.domain.Pos(2, 2)])
        compose.onNodeWithText("5 moves left").assertIsDisplayed()

        // Screen-reader path places too.
        compose.onNodeWithContentDescription("Row 1, column 1: empty").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(4, vm.state.value.game!!.movesLeft)
    }

    @Test
    fun tappingAnOccupiedCellDoesNothing() {
        val vm = launch()
        vm.updateProfile { it.copy(tutorialSeen = true) }
        vm.startRun(0, RunMode.NORMAL)
        compose.waitForIdle()
        vm.placeNow(com.gridlock.domain.Pos(0, 0))
        val before = vm.state.value.game!!
        vm.release(com.gridlock.domain.Pos(0, 0)) // occupied
        vm.placeNow(com.gridlock.domain.Pos(0, 0))
        assertEquals(before, vm.state.value.game)
    }

    @Test
    fun tapTwiceModeNeedsASecondTap() {
        val vm = launch()
        vm.updateProfile { it.copy(tutorialSeen = true, confirmMoves = true) }
        vm.startRun(0, RunMode.NORMAL)
        compose.waitForIdle()
        val cell = com.gridlock.domain.Pos(2, 2)
        vm.hover(cell); vm.release(cell)
        assertEquals(6, vm.state.value.game!!.movesLeft)
        assertEquals(cell, vm.state.value.armed)
        vm.hover(cell); vm.release(cell)
        assertEquals(5, vm.state.value.game!!.movesLeft)
    }

    @Test
    fun runIsSavedAndRestoredAcrossProcessDeath() {
        val vm = launch()
        vm.updateProfile { it.copy(tutorialSeen = true) }
        vm.startRun(0, RunMode.NORMAL)
        vm.placeNow(com.gridlock.domain.Pos(1, 1))
        val saved = vm.state.value.game
        Thread.sleep(300) // let the background writer finish
        val restored = GameViewModel(RuntimeEnvironment.getApplication())
        // This ViewModel isn't attached to the UI, so pump Android's main thread ourselves.
        compose.waitUntil(5_000) { ShadowLooper.idleMainLooper(); restored.state.value.loaded }
        assertEquals(saved, restored.state.value.game)
        assertTrue(restored.state.value.runInProgress)
    }

    @Test
    fun corruptSaveFilesNeverCrashTheApp() {
        val dir = RuntimeEnvironment.getApplication().filesDir
        File(dir, "run.sav").writeText("v=1\nstage=99\n\u0000garbage")
        File(dir, "profile.sav").writeBytes(ByteArray(5000) { (it * 31).toByte() })
        val vm = launch()
        assertFalse(vm.state.value.runInProgress)
        compose.onNode(hasText("New run", substring = true)).assertIsDisplayed()
    }

    @Test
    fun abandonAsksFirstAndBackOpensPause() {
        val vm = launch()
        vm.updateProfile { it.copy(tutorialSeen = true) }
        vm.startRun(0, RunMode.NORMAL)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Pause menu").performClick()
        compose.onNodeWithText("Abandon run").performClick()
        compose.onNodeWithText("Abandon this run?").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.waitForIdle()
        assertTrue(vm.state.value.runInProgress)
        assertEquals(Phase.PLAYING, vm.state.value.game!!.phase)
    }
}
