package com.sajeev.chess.game

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sajeev.chess.audio.Sfx
import com.sajeev.chess.data.ClockConfig
import com.sajeev.chess.data.Mode
import com.sajeev.chess.engine.Ai
import com.sajeev.chess.engine.BLACK
import com.sajeev.chess.engine.EMPTY
import com.sajeev.chess.engine.EndReason
import com.sajeev.chess.engine.FLAG_CASTLE
import com.sajeev.chess.engine.FLAG_EP
import com.sajeev.chess.engine.Game
import com.sajeev.chess.engine.KING
import com.sajeev.chess.engine.Level
import com.sajeev.chess.engine.Outcome
import com.sajeev.chess.engine.PAWN
import com.sajeev.chess.engine.PIECE_VALUE
import com.sajeev.chess.engine.PlayedMove
import com.sajeev.chess.engine.QUEEN
import com.sajeev.chess.engine.WHITE
import com.sajeev.chess.engine.colorOf
import com.sajeev.chess.engine.moveFlag
import com.sajeev.chess.engine.moveFrom
import com.sajeev.chess.engine.movePromo
import com.sajeev.chess.engine.moveTo
import com.sajeev.chess.engine.rankOf
import com.sajeev.chess.engine.squareName
import com.sajeev.chess.engine.typeOf
import com.sajeev.chess.ui.board.BoardState
import com.sajeev.chess.ui.board.MoveAnim
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.random.Random

enum class Haptic { TICK, CAPTURE, CHECK, END, REJECT }

/** What a session needs from the app. */
interface SessionHost {
    val showLegal: Boolean
    val showThreats: Boolean
    val showEval: Boolean
    val autoFlip: Boolean
    val faceToFace: Boolean
    fun sound(s: Sfx)
    fun haptic(h: Haptic)
    fun save(session: GameSession)
    fun finished(session: GameSession, outcome: Outcome)
}

/** Shared engines; one lock each so a cancelled search finishes before the next starts. */
class Engines {
    val player = Ai(20)
    val helper = Ai(18)
    val playerLock = Mutex()
    val helperLock = Mutex()
}

/** One game in progress, with everything the game screen shows. All methods run on the main thread. */
class GameSession(
    val mode: Mode,
    val level: Level,
    val humanColor: Int,
    val clock: ClockConfig,
    startFen: String,
    initialMoves: List<String>,
    initialClockMs: LongArray?,
    assisted: Boolean,
    flipped: Boolean,
    val startedAt: Long,
    private val scope: CoroutineScope,
    private val engines: Engines,
    private val host: SessionHost,
) {
    val game = Game(startFen)
    private val random = Random(System.nanoTime())

    var board by mutableStateOf(BoardState(IntArray(64)))
        private set
    var sans by mutableStateOf(emptyList<String>())
        private set
    var capturedByWhite by mutableStateOf(emptyList<Int>())
        private set
    var capturedByBlack by mutableStateOf(emptyList<Int>())
        private set
    /** Material balance in pawns, White's point of view. */
    var material by mutableIntStateOf(0)
        private set
    var sideToMove by mutableIntStateOf(WHITE)
        private set
    var thinking by mutableStateOf(false)
        private set
    var hinting by mutableStateOf(false)
        private set
    /** Engine evaluation, White's point of view, in centipawns (null = unknown). */
    var evalWhite by mutableStateOf<Int?>(null)
        private set
    var outcome by mutableStateOf<Outcome?>(null)
        private set
    var showResult by mutableStateOf(false)
    var pendingPromotion by mutableStateOf<Pair<Int, Int>?>(null)
        private set
    var whiteMs by mutableStateOf(0L)
        private set
    var blackMs by mutableStateOf(0L)
        private set
    var assisted by mutableStateOf(assisted)
        private set
    var flipped by mutableStateOf(flipped)
        private set
    /** Short commentary line (shown by the Retro theme). */
    var message by mutableStateOf("")
        private set

    private var selected = -1
    private var targets: Set<Int> = emptySet()
    private var hint: Pair<Int, Int>? = null
    private var anim: MoveAnim? = null
    private var animId = 0L

    private var clockStarted = false
    private var lastTick = 0L
    private var paused = false
    private var thinkJob: Job? = null
    private var helperJob: Job? = null
    private var tickJob: Job? = null

    init {
        for (u in initialMoves) { val m = game.findUci(u) ?: break; game.play(m) }
        val base = clock.minutes * 60_000L
        whiteMs = initialClockMs?.getOrNull(0)?.takeIf { it > 0 } ?: base
        blackMs = initialClockMs?.getOrNull(1)?.takeIf { it > 0 } ?: base
        clockStarted = clock.enabled && game.ply > 0
        message = if (game.ply == 0) "GAME START!" else "WELCOME BACK!"
        refresh()
    }

    val isOver: Boolean get() = outcome != null
    // Read from Compose state (not the engine's Game) so the controls update as soon as a move lands.
    val isHumanTurn: Boolean get() = mode == Mode.TWO_PLAYER || sideToMove == humanColor
    val canUndo: Boolean get() = !isOver && sans.isNotEmpty() && (mode == Mode.TWO_PLAYER || game.moves.any { it.color == humanColor })
    val canHint: Boolean get() = mode == Mode.COMPUTER && !isOver && isHumanTurn && !thinking && !hinting

    /** Starts the clock ticker and lets the computer move if it is its turn. */
    fun start(newGame: Boolean) {
        if (newGame) host.sound(Sfx.START)
        startTicker()
        val o = game.outcome()
        if (o != null) finish(o) else { maybeComputer(); updateEval() }
    }

    fun dispose() {
        thinkJob?.cancel(); helperJob?.cancel(); tickJob?.cancel()
        engines.player.stop(); engines.helper.stop()
    }

    fun pause() {
        chargeClock()
        paused = true
    }

    fun resume() {
        lastTick = SystemClock.elapsedRealtime()
        paused = false
    }

    // ------------------------------------------------------------------ input

    fun canDrag(sq: Int): Boolean {
        if (!acceptsInput()) return false
        val p = game.position.board[sq]
        return p != EMPTY && colorOf(p) == game.sideToMove
    }

    fun onTap(sq: Int) {
        if (!acceptsInput()) return
        val p = game.position.board[sq]
        if (selected >= 0 && sq in targets) { tryMove(selected, sq, animate = true); return }
        if (p != EMPTY && colorOf(p) == game.sideToMove) {
            if (selected == sq) clearSelection() else select(sq)
            host.sound(Sfx.SELECT)
        } else {
            if (selected >= 0) host.haptic(Haptic.REJECT)
            clearSelection()
        }
        refresh()
    }

    fun onDragStart(sq: Int) {
        if (!acceptsInput()) return
        select(sq)
        refresh()
    }

    fun onDrop(from: Int, to: Int): Boolean {
        if (!acceptsInput()) return false
        if (from != selected) select(from)
        if (to !in targets) {
            host.haptic(Haptic.REJECT)
            refresh()
            return false
        }
        tryMove(from, to, animate = false)
        return true
    }

    fun choosePromotion(type: Int) {
        val (from, to) = pendingPromotion ?: return
        pendingPromotion = null
        val m = game.findMove(from, to, type) ?: return
        applyMove(m, animate = true)
    }

    fun cancelPromotion() {
        pendingPromotion = null
        clearSelection()
        refresh()
    }

    private fun acceptsInput(): Boolean = !isOver && isHumanTurn && !thinking && pendingPromotion == null

    private fun select(sq: Int) {
        selected = sq
        targets = game.legalMovesFrom(sq).map { moveTo(it) }.toSet()
    }

    private fun clearSelection() {
        selected = -1
        targets = emptySet()
    }

    private fun tryMove(from: Int, to: Int, animate: Boolean) {
        val p = game.position.board[from]
        val lastRank = if (game.sideToMove == WHITE) 7 else 0
        if (typeOf(p) == PAWN && rankOf(to) == lastRank) {
            pendingPromotion = from to to
            clearSelection()
            refresh()
            return
        }
        val m = game.findMove(from, to) ?: return
        applyMove(m, animate)
    }

    // ------------------------------------------------------------------ moves

    private fun applyMove(m: Int, animate: Boolean) {
        chargeClock()
        val pos = game.position
        val from = moveFrom(m)
        val to = moveTo(m)
        val flag = moveFlag(m)
        val mover = pos.side
        val capSq = if (flag == FLAG_EP) (if (mover == WHITE) to - 8 else to + 8) else to
        val captured = pos.board[capSq]
        var rookFrom = -1
        var rookTo = -1
        if (flag == FLAG_CASTLE) {
            when (to) { 6 -> { rookFrom = 7; rookTo = 5 }; 2 -> { rookFrom = 0; rookTo = 3 }; 62 -> { rookFrom = 63; rookTo = 61 }; 58 -> { rookFrom = 56; rookTo = 59 } }
        }
        val rec = game.play(m)
        anim = MoveAnim(++animId, from, to, captured, if (captured != EMPTY) capSq else -1, rookFrom, rookTo, instant = !animate)
        clearSelection()
        hint = null

        if (clock.enabled) {
            if (clockStarted) {
                if (mover == WHITE) whiteMs += clock.increment * 1000L else blackMs += clock.increment * 1000L
            } else clockStarted = true
            lastTick = SystemClock.elapsedRealtime()
        }

        val o = game.outcome()
        val check = game.inCheck()
        if (o == null) {
            when {
                check -> { host.sound(Sfx.CHECK); host.haptic(Haptic.CHECK) }
                movePromo(m) != 0 -> { host.sound(Sfx.PROMOTE); host.haptic(Haptic.CAPTURE) }
                flag == FLAG_CASTLE -> { host.sound(Sfx.CASTLE); host.haptic(Haptic.TICK) }
                captured != EMPTY -> { host.sound(Sfx.CAPTURE); host.haptic(Haptic.CAPTURE) }
                else -> { host.sound(Sfx.MOVE); host.haptic(Haptic.TICK) }
            }
        } else if (captured != EMPTY) host.sound(Sfx.CAPTURE) else host.sound(Sfx.MOVE)
        message = describe(rec, mover, check)

        if (mode == Mode.TWO_PLAYER && host.autoFlip && !host.faceToFace) flipped = game.sideToMove == BLACK
        refresh()
        host.save(this)
        if (o != null) finish(o) else { maybeComputer(); updateEval() }
    }

    private fun describe(rec: PlayedMove, mover: Int, check: Boolean): String {
        val who = when {
            mode == Mode.TWO_PLAYER -> if (mover == WHITE) "WHITE" else "BLACK"
            mover == humanColor -> "YOU"
            else -> "CPU"
        }
        val names = arrayOf("", "PAWN", "KNIGHT", "BISHOP", "ROOK", "QUEEN", "KING")
        val base = when {
            rec.san.startsWith("O-O") -> "$who CASTLED"
            rec.captured != EMPTY -> "$who TOOK A ${names[typeOf(rec.captured)]}"
            else -> "$who PLAYED ${names[typeOf(rec.piece)]} TO ${squareName(moveTo(rec.move)).uppercase()}"
        }
        return if (check) "$base! CHECK!" else "$base!"
    }

    private fun maybeComputer() {
        if (mode != Mode.COMPUTER || isOver || game.sideToMove == humanColor) return
        thinking = true
        val snap = game.copy()
        val side = snap.sideToMove
        val budget = if (clock.enabled) {
            val left = if (side == WHITE) whiteMs else blackMs
            (left / 30 + clock.increment * 600L).coerceIn(80, level.thinkMs.coerceAtLeast(80))
        } else null
        thinkJob = scope.launch {
            val t0 = SystemClock.elapsedRealtime()
            val mv = engines.playerLock.withLock {
                withContext(Dispatchers.Default) { engines.player.choose(snap, level, random, budget) }
            }
            val minWait = if (mv.fromBook) 550L else 380L
            val wait = minWait - (SystemClock.elapsedRealtime() - t0)
            if (wait > 0) delay(wait)
            if (!isActive || isOver || game.ply != snap.ply) return@launch
            thinking = false
            if (!mv.fromBook && level.strength >= 3) {
                evalWhite = if (side == WHITE) mv.score else -mv.score
            }
            applyMove(mv.move, animate = true)
        }
    }

    private fun cancelThinking() {
        thinkJob?.cancel()
        engines.player.stop()
        thinking = false
    }

    private fun updateEval() {
        if (!host.showEval || isOver) return
        if (mode == Mode.COMPUTER && game.sideToMove != humanColor) return
        helperJob?.cancel()
        val snap = game.copy()
        helperJob = scope.launch {
            delay(150)
            val e = engines.helperLock.withLock {
                withContext(Dispatchers.Default) { engines.helper.evaluateWhite(snap, 300) }
            }
            if (isActive && game.ply == snap.ply) evalWhite = e
        }
    }

    // ------------------------------------------------------------------ actions

    fun undo() {
        if (!canUndo) return
        cancelThinking()
        helperJob?.cancel()
        pendingPromotion = null
        var last: PlayedMove?
        if (mode == Mode.COMPUTER) {
            do { last = game.undo() } while (game.ply > 0 && game.sideToMove != humanColor)
            assisted = true
        } else {
            last = game.undo()
        }
        last?.let { rec ->
            val m = rec.move
            var rookFrom = -1
            var rookTo = -1
            if (moveFlag(m) == FLAG_CASTLE) {
                when (moveTo(m)) { 6 -> { rookFrom = 5; rookTo = 7 }; 2 -> { rookFrom = 3; rookTo = 0 }; 62 -> { rookFrom = 61; rookTo = 63 }; 58 -> { rookFrom = 59; rookTo = 56 } }
            }
            anim = MoveAnim(++animId, moveTo(m), moveFrom(m), rookFrom = rookFrom, rookTo = rookTo)
        }
        clearSelection()
        hint = null
        if (mode == Mode.TWO_PLAYER && host.autoFlip && !host.faceToFace) flipped = game.sideToMove == BLACK
        message = "MOVE TAKEN BACK."
        host.sound(Sfx.MOVE)
        refresh()
        host.save(this)
        maybeComputer()
        updateEval()
    }

    fun requestHint() {
        if (!canHint) return
        hinting = true
        helperJob?.cancel()
        val snap = game.copy()
        helperJob = scope.launch {
            val r = engines.helperLock.withLock {
                withContext(Dispatchers.Default) { engines.helper.hint(snap, 1000) }
            }
            hinting = false
            if (!isActive || game.ply != snap.ply) return@launch
            hint = moveFrom(r.move) to moveTo(r.move)
            evalWhite = if (snap.sideToMove == WHITE) r.score else -r.score
            assisted = true
            message = "TRY ${squareName(moveFrom(r.move)).uppercase()} TO ${squareName(moveTo(r.move)).uppercase()}!"
            refresh()
            host.save(this@GameSession)
        }
    }

    fun flip() {
        flipped = !flipped
        refresh()
        host.save(this)
    }

    fun resign() {
        if (isOver) return
        val loser = if (mode == Mode.COMPUTER) humanColor else game.sideToMove
        game.forcedOutcome = Outcome(EndReason.RESIGN, 1 - loser)
        finish(game.forcedOutcome!!)
    }

    fun agreeDraw() {
        if (isOver) return
        game.forcedOutcome = Outcome(EndReason.AGREED, null)
        finish(game.forcedOutcome!!)
    }

    private fun finish(o: Outcome) {
        if (outcome != null) return
        cancelThinking()
        helperJob?.cancel()
        outcome = o
        clearSelection()
        hint = null
        val sfx = when {
            o.winner == null -> Sfx.DRAW
            mode == Mode.TWO_PLAYER || o.winner == humanColor -> Sfx.WIN
            else -> Sfx.LOSE
        }
        host.sound(sfx)
        host.haptic(Haptic.END)
        message = when {
            o.winner == null -> "IT'S A DRAW!"
            mode == Mode.TWO_PLAYER -> if (o.winner == WHITE) "WHITE WINS!" else "BLACK WINS!"
            o.winner == humanColor -> "YOU WIN!"
            else -> "GAME OVER!"
        }
        refresh()
        host.finished(this, o)
        scope.launch { delay(800); showResult = true }
    }

    // ------------------------------------------------------------------ clocks

    private fun startTicker() {
        if (!clock.enabled) return
        lastTick = SystemClock.elapsedRealtime()
        tickJob = scope.launch {
            while (isActive) {
                delay(100)
                chargeClock()
            }
        }
    }

    private fun chargeClock() {
        if (!clock.enabled) return
        val now = SystemClock.elapsedRealtime()
        if (!clockStarted || isOver || paused) { lastTick = now; return }
        val dt = now - lastTick
        lastTick = now
        if (game.sideToMove == WHITE) whiteMs = (whiteMs - dt).coerceAtLeast(0) else blackMs = (blackMs - dt).coerceAtLeast(0)
        val flagged = when { whiteMs <= 0 -> WHITE; blackMs <= 0 -> BLACK; else -> -1 }
        if (flagged >= 0) {
            val other = 1 - flagged
            game.forcedOutcome = Outcome(EndReason.TIMEOUT, if (game.position.canMate(other)) other else null)
            finish(game.forcedOutcome!!)
        }
    }

    val clockRunningFor: Int get() = if (clock.enabled && clockStarted && !isOver) game.sideToMove else -1

    // ------------------------------------------------------------------ view state

    private fun threats(): Set<Int> {
        if (!(mode == Mode.COMPUTER && level == Level.EASY && host.showThreats && isHumanTurn && !isOver)) return emptySet()
        val pos = game.position
        val me = humanColor
        val out = HashSet<Int>()
        for (sq in 0..63) {
            val p = pos.board[sq]
            if (p == EMPTY || colorOf(p) != me || typeOf(p) == KING) continue
            val att = pos.leastAttacker(sq, 1 - me)
            if (att == EMPTY) continue
            val defended = pos.leastAttacker(sq, me) != EMPTY
            if (!defended || PIECE_VALUE[att] < PIECE_VALUE[typeOf(p)]) out += sq
        }
        return out
    }

    private fun refresh() {
        val pos = game.position
        sideToMove = pos.side
        val last = game.moves.lastOrNull()
        board = BoardState(
            pieces = pos.board.copyOf(),
            flipped = flipped,
            lastFrom = last?.let { moveFrom(it.move) } ?: -1,
            lastTo = last?.let { moveTo(it.move) } ?: -1,
            checkSq = if (pos.inCheck()) pos.kingSq[pos.side] else -1,
            selected = selected,
            targets = if (host.showLegal) targets else emptySet(),
            hintFrom = hint?.first ?: -1,
            hintTo = hint?.second ?: -1,
            threats = threats(),
            anim = anim,
            rotateBlack = mode == Mode.TWO_PLAYER && host.faceToFace && !flipped,
        )
        sans = game.moves.map { it.san }
        capturedByWhite = game.moves.filter { it.color == WHITE && it.captured != EMPTY }.map { it.captured }.sortedByDescending { PIECE_VALUE[typeOf(it)] }
        capturedByBlack = game.moves.filter { it.color == BLACK && it.captured != EMPTY }.map { it.captured }.sortedByDescending { PIECE_VALUE[typeOf(it)] }
        material = game.materialBalance()
    }

    /** Re-reads display settings (legal-move dots, threats…). */
    fun settingsChanged() = refresh()

    fun uciMoves(): List<String> = game.uciMoves()

    fun clockArray(): LongArray = longArrayOf(whiteMs, blackMs)

    companion object {
        const val PROMO_DEFAULT = QUEEN
    }
}
