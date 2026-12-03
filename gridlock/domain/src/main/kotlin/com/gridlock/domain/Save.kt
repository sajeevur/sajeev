package com.gridlock.domain

/**
 * Plain-text save format for a run and for the player profile.
 *
 * Safety rules (a save file is untrusted input: it can be truncated by a crash, corrupted, or
 * edited by hand):
 *  - No reflection or class names in the file; only numbers, enum codes and fixed keys.
 *  - Every field is required and range-checked; size limits on every list and on the file.
 *  - Any problem makes [decode] return null, and the app falls back to a fresh state. It never throws.
 */
object SaveCodec {
    private const val VERSION = 1
    const val MAX_BYTES = 64 * 1024
    private const val MAX_DECK = 200
    private const val MAX_MOVES = 99

    private val SUIT_CODE = mapOf(Suit.CIRCLE to "C", Suit.TRIANGLE to "T", Suit.SQUARE to "S", Suit.DIAMOND to "D")
    private val CODE_SUIT = SUIT_CODE.entries.associate { (k, v) -> v to k }
    private val MOD_BY_CODE = Modifier.entries.associateBy { it.code }
    private val PHASES = Phase.entries.associateBy { it.name }
    private val LOSSES = LossReason.entries.associateBy { it.name }

    /** [extras]: small app-level fields (e.g. run mode). Keys and values must be plain tokens. */
    fun encode(s: GameState, extras: Map<String, String> = emptyMap()): String = buildString {
        fun put(k: String, v: Any) = append(k).append('=').append(v).append('\n')
        put("v", VERSION)
        put("asc", s.ascension)
        put("stage", s.stage)
        put("phase", s.phase.name)
        put("moves", s.movesLeft)
        put("made", s.movesMade)
        put("sscore", s.stageScore)
        put("tscore", s.totalScore)
        put("hsize", s.handSize)
        put("pmult", s.permanentMult)
        put("cleared", if (s.clearedThisStage) 1 else 0)
        put("loss", s.lossReason?.name ?: "-")
        put("nid", s.nextTileId)
        put("rng", s.rngState)
        put("hand", s.hand.joinToString(",") { tile(it) })
        put("deck", s.deck.joinToString(",") { spec(it) })
        put("pile", s.drawPile.joinToString(",") { spec(it) })
        put("mods", s.modifiers.joinToString(",") { it.code })
        put("draft", s.draftOptions.joinToString("|") { option(it) })
        put("board", Pos.ALL.joinToString(",") { p -> s.board[p]?.let(::tile) ?: "-" })
        for ((k, v) in extras) {
            require(TOKEN.matches(k) && TOKEN.matches(v) && k !in RESERVED) { "bad extra $k" }
            put("x.$k", v)
        }
    }

    data class Decoded(val state: GameState, val extras: Map<String, String>)

    fun decode(text: String): Decoded? = try {
        if (text.length > MAX_BYTES) null else decodeOrThrow(text)
    } catch (e: Exception) {
        null // NumberFormatException, IllegalArgumentException, IndexOutOfBounds, ...
    }

    private fun decodeOrThrow(text: String): Decoded {
        val map = parseLines(text)
        fun str(k: String) = requireNotNull(map[k]) { "missing $k" }
        fun int(k: String, range: IntRange) = str(k).toInt().also { require(it in range) { "$k out of range" } }
        require(int("v", VERSION..VERSION) == VERSION)

        val hand = list(str("hand")).map(::parseTile)
        val deck = list(str("deck")).map(::parseSpec)
        val pile = list(str("pile")).map(::parseSpec)
        val mods = list(str("mods")).map { requireNotNull(MOD_BY_CODE[it]) }
        val draft = if (str("draft").isEmpty()) emptyList() else str("draft").split('|').map { parseOption(it, deck.size) }
        val cells = str("board").split(',')
        require(cells.size == Board.SIZE * Board.SIZE)
        val board = Board.empty().withAll(Pos.ALL.zip(cells).associate { (p, c) -> p to if (c == "-") null else parseTile(c) })
        val handSize = int("hsize", 1..GameRules.MAX_HAND_SIZE)
        val phase = requireNotNull(PHASES[str("phase")])
        val loss = str("loss").let { if (it == "-") null else requireNotNull(LOSSES[it]) }

        require(deck.isNotEmpty() && deck.size <= MAX_DECK && pile.size <= MAX_DECK)
        require(hand.size <= handSize)
        require(mods.size <= GameRules.MAX_MODIFIERS && mods.distinct().size == mods.size)
        require((phase == Phase.LOST) == (loss != null))
        require((phase == Phase.DRAFT) == draft.isNotEmpty())
        val ids = hand.map { it.id } + board.tiles().values.map { it.id }
        require(ids.distinct().size == ids.size)
        val nextId = int("nid", 1..Int.MAX_VALUE)
        require(ids.all { it < nextId })

        val state = GameState(
            ascension = int("asc", 0..GameRules.MAX_ASCENSION),
            stage = int("stage", 1..GameRules.STAGES),
            phase = phase,
            board = board,
            movesLeft = int("moves", 0..MAX_MOVES),
            movesMade = int("made", 0..MAX_MOVES),
            stageScore = int("sscore", 0..Int.MAX_VALUE),
            totalScore = str("tscore").toLong().also { require(it >= 0) },
            hand = hand,
            handSize = handSize,
            deck = deck,
            drawPile = pile,
            modifiers = mods,
            permanentMult = int("pmult", 0..100_000),
            clearedThisStage = int("cleared", 0..1) == 1,
            draftOptions = draft,
            lossReason = loss,
            nextTileId = nextId,
            rngState = str("rng").toLong(),
        )
        val extras = map.filterKeys { it.startsWith("x.") }.mapKeys { it.key.removePrefix("x.") }
        require(extras.all { TOKEN.matches(it.key) && TOKEN.matches(it.value) })
        return Decoded(state, extras)
    }

    // --- helpers -------------------------------------------------------------------------

    private val TOKEN = Regex("[A-Za-z0-9_.-]{1,40}")
    private val RESERVED = setOf("v")

    internal fun parseLines(text: String): Map<String, String> {
        val map = HashMap<String, String>()
        for (line in text.lineSequence()) {
            if (line.isBlank()) continue
            val i = line.indexOf('=')
            require(i > 0) { "bad line" }
            val k = line.substring(0, i)
            require(map.put(k, line.substring(i + 1)) == null) { "duplicate $k" }
            require(map.size <= 200)
        }
        return map
    }

    private fun list(s: String) = if (s.isEmpty()) emptyList() else s.split(',')

    private fun tile(t: Tile) = "${t.id}:${SUIT_CODE[t.suit]}:${t.value}"
    private fun spec(t: TileSpec) = "${SUIT_CODE[t.suit]}:${t.value}"

    private fun parseTile(s: String): Tile {
        val p = s.split(':')
        require(p.size == 3)
        val id = p[0].toInt()
        require(id > 0)
        return Tile(id, requireNotNull(CODE_SUIT[p[1]]), value(p[2]))
    }

    private fun parseSpec(s: String): TileSpec {
        val p = s.split(':')
        require(p.size == 2)
        return TileSpec(requireNotNull(CODE_SUIT[p[0]]), value(p[1]))
    }

    private fun value(s: String) = s.toInt().also { require(it in 1..GameRules.MAX_TILE_VALUE) }

    private fun option(o: DraftOption) = when (o) {
        is DraftOption.AddModifier -> "M:${o.modifier.code}"
        is DraftOption.UpgradeTiles -> "U:${o.deckIndices.joinToString(";")}"
        is DraftOption.RemoveTiles -> "R:${o.deckIndices.joinToString(";")}"
        is DraftOption.DuplicateTile -> "D:${o.deckIndex}"
    }

    private fun parseOption(s: String, deckSize: Int): DraftOption {
        val kind = s.substringBefore(':')
        val body = s.substringAfter(':', "")
        fun indices() = body.split(';').map { it.toInt().also { i -> require(i in 0 until deckSize) } }
            .also { require(it.isNotEmpty() && it.distinct().size == it.size) }
        return when (kind) {
            "M" -> DraftOption.AddModifier(requireNotNull(MOD_BY_CODE[body]))
            "U" -> DraftOption.UpgradeTiles(indices())
            "R" -> DraftOption.RemoveTiles(indices())
            "D" -> DraftOption.DuplicateTile(body.toInt().also { require(it in 0 until deckSize) })
            else -> throw IllegalArgumentException("bad option")
        }
    }
}

/** Player profile: progress, records and settings. */
data class Profile(
    val unlockedAscension: Int = 0,
    val bestScore: List<Long> = List(GameRules.MAX_ASCENSION + 1) { 0L },
    val wins: List<Int> = List(GameRules.MAX_ASCENSION + 1) { 0 },
    val runs: Int = 0,
    val tutorialSeen: Boolean = false,
    val palette: Int = 0,
    val haptics: Boolean = true,
    val reduceMotion: Boolean = false,
    val confirmMoves: Boolean = false,
    /** Daily challenge: yyyymmdd of the day [dailyBest] belongs to. */
    val dailyDate: Int = 0,
    val dailyBest: Long = 0,
) {
    companion object {
        const val PALETTES = 4

        fun encode(p: Profile): String = buildString {
            fun put(k: String, v: Any) = append(k).append('=').append(v).append('\n')
            put("v", 1)
            put("unlocked", p.unlockedAscension)
            put("best", p.bestScore.joinToString(","))
            put("wins", p.wins.joinToString(","))
            put("runs", p.runs)
            put("tutorial", if (p.tutorialSeen) 1 else 0)
            put("palette", p.palette)
            put("haptics", if (p.haptics) 1 else 0)
            put("reduceMotion", if (p.reduceMotion) 1 else 0)
            put("confirmMoves", if (p.confirmMoves) 1 else 0)
            put("dailyDate", p.dailyDate)
            put("dailyBest", p.dailyBest)
        }

        /** Lenient on purpose: a bad or missing field falls back to its default, so progress survives. */
        fun decode(text: String): Profile {
            if (text.length > SaveCodec.MAX_BYTES) return Profile()
            val m = try { SaveCodec.parseLines(text) } catch (e: Exception) { return Profile() }
            val d = Profile()
            fun int(k: String, range: IntRange, def: Int) = m[k]?.toIntOrNull()?.takeIf { it in range } ?: def
            fun bool(k: String, def: Boolean) = when (m[k]) { "1" -> true; "0" -> false; else -> def }
            val n = GameRules.MAX_ASCENSION + 1
            fun longs(k: String, def: List<Long>) = m[k]?.split(',')?.mapNotNull { it.toLongOrNull()?.takeIf { v -> v >= 0 } }
                ?.takeIf { it.size == n } ?: def
            fun ints(k: String, def: List<Int>) = m[k]?.split(',')?.mapNotNull { it.toIntOrNull()?.takeIf { v -> v >= 0 } }
                ?.takeIf { it.size == n } ?: def
            return Profile(
                unlockedAscension = int("unlocked", 0..GameRules.MAX_ASCENSION, d.unlockedAscension),
                bestScore = longs("best", d.bestScore),
                wins = ints("wins", d.wins),
                runs = int("runs", 0..Int.MAX_VALUE, 0),
                tutorialSeen = bool("tutorial", false),
                palette = int("palette", 0 until PALETTES, 0),
                haptics = bool("haptics", true),
                reduceMotion = bool("reduceMotion", false),
                confirmMoves = bool("confirmMoves", false),
                dailyDate = int("dailyDate", 0..99_991_231, 0),
                dailyBest = m["dailyBest"]?.toLongOrNull()?.takeIf { it >= 0 } ?: 0,
            )
        }
    }
}
