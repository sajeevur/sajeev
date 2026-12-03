package com.gridlock.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gridlock.domain.DraftOption
import com.gridlock.domain.GameEngine
import com.gridlock.domain.GameRules
import com.gridlock.domain.GameState
import com.gridlock.domain.Phase
import com.gridlock.domain.Pos
import com.gridlock.domain.Profile
import com.gridlock.domain.SaveCodec
import com.gridlock.domain.SeededRng
import com.gridlock.domain.Tile
import com.gridlock.domain.TurnBreakdown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.random.Random

enum class Screen { HOME, GAME, TUTORIAL, SETTINGS, CODEX }

enum class RunMode { NORMAL, DAILY }

/** One placement, kept so the board can animate it. */
data class TurnEvent(
    val id: Long,
    val turn: TurnBreakdown,
    val tile: Tile,
    /** Tiles removed by a clear (including the placed one), with where they were. */
    val cleared: Map<Pos, Tile>,
    val stageCleared: Boolean,
)

data class RunResult(val newBest: Boolean, val best: Long, val unlocked: Int?)

data class UiState(
    val loaded: Boolean = false,
    val screen: Screen = Screen.HOME,
    val game: GameState? = null,
    val mode: RunMode = RunMode.NORMAL,
    val dailyDate: Int = 0,
    val selectedHand: Int = 0,
    val hover: Pos? = null,
    val preview: TurnBreakdown? = null,
    /** Confirm-moves mode: the cell waiting for a second tap. */
    val armed: Pos? = null,
    val event: TurnEvent? = null,
    val result: RunResult? = null,
    val profile: Profile = Profile(),
) {
    val runInProgress get() = game != null && (game.phase == Phase.PLAYING || game.phase == Phase.DRAFT)
}

class GameViewModel(app: Application) : AndroidViewModel(app) {

    private val storage = Storage(app.filesDir)
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private class RunSave(val text: String?)
    private val runSaves = Channel<RunSave>(Channel.CONFLATED)
    private val profileSaves = Channel<Profile>(Channel.CONFLATED)
    private var eventId = 0L
    private var pendingStart: Pair<Int, RunMode>? = null
    private var tutorialReturn = Screen.HOME

    init {
        viewModelScope.launch {
            val (profile, run) = withContext(Dispatchers.IO) { storage.readProfile() to storage.readRun() }
            val game = run?.state?.takeIf { it.phase == Phase.PLAYING || it.phase == Phase.DRAFT }
            _state.update {
                it.copy(
                    loaded = true,
                    profile = profile,
                    game = game,
                    mode = if (run?.extras?.get(MODE) == DAILY) RunMode.DAILY else RunMode.NORMAL,
                    dailyDate = run?.extras?.get(DATE)?.toIntOrNull() ?: 0,
                )
            }
        }
        // Single writer per file; CONFLATED keeps only the newest pending save.
        viewModelScope.launch(Dispatchers.IO) { for (s in runSaves) storage.writeRun(s.text) }
        viewModelScope.launch(Dispatchers.IO) { for (p in profileSaves) storage.writeProfile(p) }
    }

    // --- navigation -----------------------------------------------------------------------

    fun open(screen: Screen) {
        if (screen == Screen.TUTORIAL) tutorialReturn = _state.value.screen.takeIf { it != Screen.TUTORIAL } ?: Screen.HOME
        if (screen == Screen.GAME && !_state.value.runInProgress && _state.value.result == null) return
        _state.update { it.copy(screen = screen, hover = null, preview = null, armed = null) }
    }

    fun back() {
        val s = _state.value
        when (s.screen) {
            Screen.TUTORIAL -> { pendingStart = null; open(tutorialReturn) }
            Screen.HOME -> Unit
            else -> open(Screen.HOME)
        }
    }

    fun startRun(ascension: Int, mode: RunMode) {
        val s = _state.value
        val asc = if (mode == RunMode.DAILY) 0 else ascension.coerceIn(0, s.profile.unlockedAscension)
        if (!s.profile.tutorialSeen) {
            pendingStart = asc to mode
            tutorialReturn = Screen.HOME
            _state.update { it.copy(screen = Screen.TUTORIAL) }
            return
        }
        val today = today()
        val seed = if (mode == RunMode.DAILY) dailySeed() else Random.nextLong()
        val game = GameEngine.newRun(seed, asc)
        val profile = s.profile.copy(runs = s.profile.runs + 1)
        _state.update {
            it.copy(
                screen = Screen.GAME, game = game, mode = mode, dailyDate = if (mode == RunMode.DAILY) today else 0,
                selectedHand = 0, hover = null, preview = null, armed = null, event = null, result = null, profile = profile,
            )
        }
        saveProfile(profile)
        saveRun()
    }

    fun tutorialDone() {
        val profile = _state.value.profile.copy(tutorialSeen = true)
        _state.update { it.copy(profile = profile) }
        saveProfile(profile)
        val start = pendingStart
        pendingStart = null
        if (start != null) startRun(start.first, start.second) else open(tutorialReturn)
    }

    fun abandonRun() {
        runSaves.trySend(RunSave(null))
        _state.update { it.copy(game = null, screen = Screen.HOME, event = null, result = null, hover = null, preview = null, armed = null) }
    }

    // --- playing --------------------------------------------------------------------------

    fun selectHand(index: Int) {
        val s = _state.value
        val g = s.game ?: return
        if (index !in g.hand.indices) return
        _state.update { it.copy(selectedHand = index, armed = null, preview = it.hover?.let { p -> GameEngine.preview(g, index, p) }) }
    }

    /** Finger is over [pos] (null = off the board). Shows the live preview. */
    fun hover(pos: Pos?) {
        val s = _state.value
        val g = s.game ?: return
        if (g.phase != Phase.PLAYING) return
        if (pos == s.hover && s.armed == null) return
        val preview = pos?.let { GameEngine.preview(g, s.selectedHand, it) }
        _state.update { it.copy(hover = pos, preview = preview, armed = if (it.armed == pos) it.armed else null) }
    }

    /** Finger lifted over [pos] (null = lifted off the board, which cancels). */
    fun release(pos: Pos?) {
        val s = _state.value
        val g = s.game
        if (g == null || g.phase != Phase.PLAYING || pos == null || GameEngine.preview(g, s.selectedHand, pos) == null) {
            _state.update { it.copy(hover = null, preview = null, armed = null) }
            return
        }
        if (s.profile.confirmMoves && s.armed != pos) {
            // First tap only arms the cell; keep the preview visible until the second tap.
            _state.update { it.copy(armed = pos, hover = pos, preview = GameEngine.preview(g, s.selectedHand, pos)) }
            return
        }
        place(pos)
    }

    /** Screen-reader path: place the selected tile directly. */
    fun placeNow(pos: Pos) {
        val g = _state.value.game ?: return
        if (g.phase == Phase.PLAYING && GameEngine.preview(g, _state.value.selectedHand, pos) != null) place(pos)
    }

    private fun place(pos: Pos) {
        val s = _state.value
        val g = s.game ?: return
        val tile = g.hand.getOrNull(s.selectedHand) ?: return
        val r = runCatching { GameEngine.place(g, s.selectedHand, pos) }.getOrNull() ?: return
        val placedBoard = g.board.with(pos, tile)
        val cleared = if (r.turn.clears) r.turn.chain.associateWith { placedBoard[it]!! } else emptyMap()
        val next = r.state
        val event = TurnEvent(++eventId, r.turn, tile, cleared, stageCleared = next.phase == Phase.DRAFT || next.phase == Phase.WON)
        _state.update {
            it.copy(
                game = next, event = event, hover = null, preview = null, armed = null,
                selectedHand = s.selectedHand.coerceAtMost((next.hand.size - 1).coerceAtLeast(0)),
            )
        }
        if (next.phase == Phase.WON || next.phase == Phase.LOST) finishRun(next) else saveRun()
    }

    fun chooseDraft(index: Int, replaceSlot: Int? = null) {
        val g = _state.value.game ?: return
        if (g.phase != Phase.DRAFT) return
        val option = g.draftOptions.getOrNull(index) ?: return
        val needsSlot = option is DraftOption.AddModifier && g.modifiers.size >= GameRules.MAX_MODIFIERS
        if (needsSlot && (replaceSlot == null || replaceSlot !in g.modifiers.indices)) return
        val next = runCatching { GameEngine.chooseDraft(g, index, if (needsSlot) replaceSlot else null) }.getOrNull() ?: return
        afterDraft(next)
    }

    fun skipDraft() {
        val g = _state.value.game ?: return
        if (g.phase != Phase.DRAFT) return
        afterDraft(GameEngine.skipDraft(g))
    }

    private fun afterDraft(next: GameState) {
        _state.update { it.copy(game = next, selectedHand = 0, event = null, hover = null, preview = null, armed = null) }
        if (next.phase == Phase.LOST) finishRun(next) else saveRun()
    }

    fun moveModifier(from: Int, to: Int) {
        val g = _state.value.game ?: return
        if (from !in g.modifiers.indices || to !in g.modifiers.indices || from == to) return
        _state.update { it.copy(game = GameEngine.moveModifier(g, from, to), preview = null, hover = null, armed = null) }
        saveRun()
    }

    private fun finishRun(end: GameState) {
        val s = _state.value
        val p = s.profile
        val asc = end.ascension
        val total = end.totalScore
        val newBest = total > p.bestScore[asc]
        var profile = p.copy(
            bestScore = p.bestScore.toMutableList().also { it[asc] = maxOf(it[asc], total) },
            wins = if (end.phase == Phase.WON) p.wins.toMutableList().also { it[asc]++ } else p.wins,
        )
        var unlocked: Int? = null
        if (end.phase == Phase.WON && s.mode == RunMode.NORMAL && asc == p.unlockedAscension && asc < GameRules.MAX_ASCENSION) {
            unlocked = asc + 1
            profile = profile.copy(unlockedAscension = asc + 1)
        }
        if (s.mode == RunMode.DAILY && s.dailyDate == today()) {
            val prev = if (p.dailyDate == s.dailyDate) p.dailyBest else 0
            profile = profile.copy(dailyDate = s.dailyDate, dailyBest = maxOf(prev, total))
        }
        _state.update { it.copy(profile = profile, result = RunResult(newBest, profile.bestScore[asc], unlocked)) }
        saveProfile(profile)
        runSaves.trySend(RunSave(null))
    }

    // --- settings -------------------------------------------------------------------------

    fun updateProfile(change: (Profile) -> Profile) {
        val profile = change(_state.value.profile).let { it.copy(palette = it.palette.coerceIn(0, Profile.PALETTES - 1)) }
        _state.update { it.copy(profile = profile) }
        saveProfile(profile)
    }

    fun resetProgress() {
        val old = _state.value.profile
        val fresh = Profile(
            tutorialSeen = true, palette = old.palette, haptics = old.haptics,
            reduceMotion = old.reduceMotion, confirmMoves = old.confirmMoves,
        )
        runSaves.trySend(RunSave(null))
        _state.update { it.copy(profile = fresh, game = null, event = null, result = null) }
        saveProfile(fresh)
    }

    // --- persistence ----------------------------------------------------------------------

    private fun saveRun() {
        val s = _state.value
        val g = s.game ?: return
        val extras = mapOf(MODE to if (s.mode == RunMode.DAILY) DAILY else NORMAL, DATE to s.dailyDate.toString())
        runSaves.trySend(RunSave(SaveCodec.encode(g, extras)))
    }

    private fun saveProfile(p: Profile) {
        profileSaves.trySend(p)
    }

    companion object {
        private const val MODE = "mode"
        private const val DATE = "date"
        private const val DAILY = "daily"
        private const val NORMAL = "normal"

        fun today(): Int = LocalDate.now().let { it.year * 10_000 + it.monthValue * 100 + it.dayOfMonth }

        private fun dailySeed(): Long = LocalDate.now().let { SeededRng.dailySeed(it.year, it.monthValue, it.dayOfMonth) }
    }
}
