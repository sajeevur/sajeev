package com.sajeev.chess

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sajeev.chess.audio.Sfx
import com.sajeev.chess.audio.SoundPlayer
import com.sajeev.chess.data.ClockConfig
import com.sajeev.chess.data.GameRecord
import com.sajeev.chess.data.LevelStats
import com.sajeev.chess.data.Mode
import com.sajeev.chess.data.SavedGame
import com.sajeev.chess.data.Settings
import com.sajeev.chess.data.SideChoice
import com.sajeev.chess.data.Storage
import com.sajeev.chess.engine.BLACK
import com.sajeev.chess.engine.Game
import com.sajeev.chess.engine.Level
import com.sajeev.chess.engine.Outcome
import com.sajeev.chess.engine.START_FEN
import com.sajeev.chess.engine.WHITE
import com.sajeev.chess.game.Engines
import com.sajeev.chess.game.GameSession
import com.sajeev.chess.game.Haptic
import com.sajeev.chess.game.SessionHost
import com.sajeev.chess.ui.theme.SoundSet
import com.sajeev.chess.ui.theme.ThemeId
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

sealed interface Screen {
    data object Home : Screen
    data class NewGame(val mode: Mode) : Screen
    data object Play : Screen
    data object Settings : Screen
    data object Themes : Screen
    data object History : Screen
    data class Review(val record: GameRecord) : Screen
    data object Tutorial : Screen
}

class AppViewModel(app: Application) : AndroidViewModel(app), SessionHost {
    private val storage = Storage(app)
    val sounds = SoundPlayer(app)
    val engines = Engines()

    var settings by mutableStateOf(storage.loadSettings())
        private set
    var stack by mutableStateOf(listOf<Screen>(Screen.Home))
        private set
    var session by mutableStateOf<GameSession?>(null)
        private set
    var history by mutableStateOf(storage.history())
        private set
    /** Record of the last finished game (for "Review" in the result dialog). */
    var lastRecord by mutableStateOf<GameRecord?>(null)
        private set
    var statsVersion by mutableIntStateOf(0)
        private set

    private val _haptics = MutableSharedFlow<Haptic>(extraBufferCapacity = 8)
    val haptics: SharedFlow<Haptic> = _haptics
    private var sessionStarted = false

    val screen: Screen get() = stack.last()

    init {
        sounds.enabled = settings.sound
        sounds.use(soundFor(settings.theme))
        storage.loadCurrent()?.let { restore(it) }
        if (!settings.tutorialSeen) stack = listOf(Screen.Home, Screen.Tutorial)
    }

    // ------------------------------------------------------------------ navigation

    fun go(s: Screen) { stack = stack + s }

    /** Returns false when already on the home screen. */
    fun back(): Boolean {
        if (stack.size <= 1) return false
        stack = stack.dropLast(1)
        return true
    }

    fun home() { stack = listOf(Screen.Home) }

    // ------------------------------------------------------------------ settings

    fun updateSettings(f: (Settings) -> Settings) {
        val old = settings
        val s = f(old)
        settings = s
        storage.saveSettings(s)
        sounds.enabled = s.sound
        if (s.theme != old.theme) sounds.use(soundFor(s.theme))
        session?.settingsChanged()
    }

    fun previewTheme(id: ThemeId) {
        updateSettings { it.copy(theme = id) }
        sounds.preview(soundFor(id), Sfx.MOVE)
    }

    fun soundFor(id: ThemeId): SoundSet = when (id) {
        ThemeId.AURORA -> SoundSet.CRYSTAL
        ThemeId.MATERIAL -> SoundSet.SOFT
        ThemeId.SIMPLE -> SoundSet.CLICK
        ThemeId.STONE -> SoundSet.STONE
        ThemeId.NEON -> SoundSet.SYNTH
        ThemeId.MARBLE -> SoundSet.MARBLE
        ThemeId.PIXEL -> SoundSet.CHIP
    }

    // ------------------------------------------------------------------ games

    fun startComputerGame(level: Level, side: SideChoice, clock: ClockConfig) {
        updateSettings { it.copy(lastLevel = level, lastSide = side, lastClock = clock) }
        val human = when (side) { SideChoice.WHITE -> WHITE; SideChoice.BLACK -> BLACK; SideChoice.RANDOM -> Random.nextInt(2) }
        begin(Mode.COMPUTER, level, human, clock)
    }

    fun startTwoPlayerGame(clock: ClockConfig) {
        updateSettings { it.copy(lastClock2p = clock) }
        begin(Mode.TWO_PLAYER, Level.MEDIUM, WHITE, clock)
    }

    /** Same opponent and settings as the current/last game. */
    fun rematch(nextLevel: Boolean = false) {
        val s = session ?: return
        val level = if (nextLevel) s.level.next ?: s.level else s.level
        val human = if (s.mode == Mode.COMPUTER && settings.lastSide == SideChoice.RANDOM) Random.nextInt(2) else s.humanColor
        begin(s.mode, level, human, s.clock)
    }

    private fun begin(mode: Mode, level: Level, human: Int, clock: ClockConfig) {
        session?.dispose()
        engines.player.newGame()
        val s = GameSession(
            mode, level, human, clock, START_FEN, emptyList(), null, assisted = false,
            flipped = mode == Mode.COMPUTER && human == BLACK, startedAt = System.currentTimeMillis(),
            scope = viewModelScope, engines = engines, host = this,
        )
        session = s
        lastRecord = null
        save(s)
        s.start(newGame = true)
        sessionStarted = true
        stack = listOf(Screen.Home, Screen.Play)
    }

    private fun restore(g: SavedGame) {
        session = GameSession(
            g.mode, g.level, g.humanColor, g.clock, g.startFen, g.moves, g.clockMs, g.assisted, g.flipped, g.startedAt,
            viewModelScope, engines, this,
        )
        sessionStarted = false
    }

    fun continueGame() {
        val s = session ?: return
        if (!sessionStarted) { s.start(newGame = false); sessionStarted = true }
        go(Screen.Play)
    }

    val hasOngoingGame: Boolean get() = session?.isOver == false

    fun onAppBackground() { session?.pause() }
    fun onAppForeground() { session?.resume() }

    // ------------------------------------------------------------------ SessionHost

    override val showLegal: Boolean get() = settings.showLegal
    override val showThreats: Boolean get() = settings.showThreats
    override val showEval: Boolean get() = settings.showEval
    override val autoFlip: Boolean get() = settings.autoFlip
    override val faceToFace: Boolean get() = settings.faceToFace

    override fun sound(s: Sfx) = sounds.play(s)

    override fun haptic(h: Haptic) { if (settings.vibration) _haptics.tryEmit(h) }

    override fun save(session: GameSession) {
        if (session.isOver) return
        storage.saveCurrent(
            SavedGame(
                session.mode, session.level, session.humanColor, session.game.startFen, session.uciMoves(),
                session.clock, session.clockArray(), session.assisted, session.flipped, session.startedAt,
            )
        )
    }

    override fun finished(session: GameSession, outcome: Outcome) {
        val rec = GameRecord(
            id = System.currentTimeMillis(), mode = session.mode, level = session.level, humanColor = session.humanColor,
            startFen = session.game.startFen, moves = session.uciMoves(), result = outcome.pgnResult,
            reason = outcome.reason.name, winner = outcome.winner, assisted = session.assisted, endedAt = System.currentTimeMillis(),
        )
        storage.addToHistory(rec)
        storage.saveCurrent(null)
        history = storage.history()
        lastRecord = rec
        statsVersion++
    }

    fun stats(level: Level?): LevelStats = storage.stats(level)

    fun totalStats(): LevelStats = Level.entries.map { storage.stats(it) }.fold(LevelStats()) { a, b ->
        LevelStats(a.won + b.won, a.drawn + b.drawn, a.lost + b.lost, a.assisted + b.assisted)
    }

    // ------------------------------------------------------------------ PGN

    fun names(r: GameRecord): Pair<String, String> = when (r.mode) {
        Mode.TWO_PLAYER -> "White" to "Black"
        Mode.COMPUTER -> if (r.humanColor == WHITE) "You" to "Computer (${r.level.label})" else "Computer (${r.level.label})" to "You"
    }

    fun pgn(r: GameRecord): String {
        val g = Game(r.startFen)
        for (u in r.moves) g.play(g.findUci(u) ?: break)
        val (w, b) = names(r)
        if (g.outcome() == null && r.result != "*") {
            val reason = runCatching { com.sajeev.chess.engine.EndReason.valueOf(r.reason) }.getOrNull()
            if (reason != null) g.forcedOutcome = Outcome(reason, r.winner)
        }
        val date = SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date(r.endedAt))
        return g.pgn(mapOf("Date" to date, "White" to w, "Black" to b))
    }

    fun currentRecordForReview(): GameRecord? {
        lastRecord?.let { return it }
        val s = session ?: return null
        return GameRecord(
            id = s.startedAt, mode = s.mode, level = s.level, humanColor = s.humanColor, startFen = s.game.startFen,
            moves = s.uciMoves(), result = "*", reason = "", winner = null, assisted = s.assisted, endedAt = System.currentTimeMillis(),
        )
    }

    fun markTutorialSeen() = updateSettings { it.copy(tutorialSeen = true) }

    override fun onCleared() {
        session?.dispose()
        sounds.release()
    }
}
