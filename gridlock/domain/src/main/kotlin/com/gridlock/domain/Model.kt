package com.gridlock.domain

enum class Suit { CIRCLE, TRIANGLE, SQUARE, DIAMOND }

/** A tile in the run's deck (its "recipe"); placed copies become [Tile]s with a unique id. */
data class TileSpec(val suit: Suit, val value: Int)

/** A concrete tile in hand or on the board. [id] is stable so the UI can animate it. */
data class Tile(val id: Int, val suit: Suit, val value: Int) {
    val spec get() = TileSpec(suit, value)
}

data class Pos(val r: Int, val c: Int) {
    init {
        require(r in 0 until Board.SIZE && c in 0 until Board.SIZE) { "Pos out of range: ($r, $c)" }
    }

    val isCorner get() = (r == 0 || r == LAST) && (c == 0 || c == LAST)
    val isBorder get() = r == 0 || r == LAST || c == 0 || c == LAST
    val isCenter get() = r == MID && c == MID

    /** Orthogonal neighbours (N, S, W, E) that are on the board. */
    fun neighbors(): List<Pos> = buildList(4) {
        if (r > 0) add(Pos(r - 1, c))
        if (r < LAST) add(Pos(r + 1, c))
        if (c > 0) add(Pos(r, c - 1))
        if (c < LAST) add(Pos(r, c + 1))
    }

    override fun toString() = "($r,$c)"

    companion object {
        private const val LAST = Board.SIZE - 1
        private const val MID = Board.SIZE / 2
        val ALL: List<Pos> = (0 until Board.SIZE).flatMap { r -> (0 until Board.SIZE).map { c -> Pos(r, c) } }
        val CENTER = Pos(MID, MID)
    }
}

/** Immutable 5x5 board. Every change returns a new board. */
class Board private constructor(private val cells: Array<Tile?>) {

    operator fun get(p: Pos): Tile? = cells[p.r * SIZE + p.c]

    fun with(p: Pos, t: Tile?): Board = Board(cells.copyOf().also { it[p.r * SIZE + p.c] = t })

    fun withAll(changes: Map<Pos, Tile?>): Board {
        val a = cells.copyOf()
        for ((p, t) in changes) a[p.r * SIZE + p.c] = t
        return Board(a)
    }

    val occupiedCount: Int get() = cells.count { it != null }

    fun isEmpty(p: Pos) = get(p) == null

    fun emptyCells(): List<Pos> = Pos.ALL.filter { isEmpty(it) }

    fun tiles(): Map<Pos, Tile> = Pos.ALL.mapNotNull { p -> get(p)?.let { p to it } }.toMap()

    override fun equals(other: Any?) = other is Board && cells.contentEquals(other.cells)
    override fun hashCode() = cells.contentHashCode()

    /** Debug grid, e.g. "C2 . T5 ..." where C/T/S/D = suit initial. */
    override fun toString() = (0 until SIZE).joinToString("\n") { r ->
        (0 until SIZE).joinToString(" ") { c ->
            get(Pos(r, c))?.let { "${it.suit.name[0]}${it.value}" } ?: " ."
        }
    }

    companion object {
        const val SIZE = 5
        fun empty() = Board(arrayOfNulls(SIZE * SIZE))
        fun of(vararg tiles: Pair<Pos, Tile>) = empty().withAll(tiles.toMap())
    }
}

enum class Rarity { COMMON, RARE, LEGENDARY }

enum class Phase { PLAYING, DRAFT, WON, LOST }

enum class LossReason { OUT_OF_MOVES, BOARD_FULL }
