package com.gridlock.domain

enum class ChainKind { SINGLE, SUIT, VALUE }

data class Chain(val kind: ChainKind, val cells: List<Pos>)

/**
 * Chain rule (easy to read at a glance): a chain is the placed tile plus every tile connected to
 * it orthogonally that has the **same shape**, or every connected tile with the **same number**,
 * whichever chain is bigger (ties: higher total value, then shape). Shapes and numbers never mix
 * inside one chain.
 *
 * With Alchemist, Diamond tiles are wild: they join any shape chain and any number chain.
 */
object ChainFinder {

    fun find(board: Board, start: Pos, alchemist: Boolean = false): List<Pos> = best(board, start, alchemist).cells

    fun best(board: Board, start: Pos, alchemist: Boolean = false): Chain {
        val placed = board[start] ?: return Chain(ChainKind.SINGLE, emptyList())
        fun wild(t: Tile) = alchemist && t.suit == Suit.DIAMOND

        // A wild placed tile can act as any shape / any number; try each one.
        val suits = if (wild(placed)) Suit.entries else listOf(placed.suit)
        val values = if (wild(placed)) {
            (start.neighbors().mapNotNull { board[it]?.value } + placed.value).distinct()
        } else listOf(placed.value)

        var best = Chain(ChainKind.SINGLE, listOf(start))
        var bestSum = placed.value
        fun consider(kind: ChainKind, cells: List<Pos>) {
            val sum = cells.sumOf { board[it]!!.value }
            if (cells.size > best.cells.size || (cells.size == best.cells.size && cells.size > 1 && sum > bestSum)) {
                best = Chain(kind, cells); bestSum = sum
            }
        }
        for (s in suits) consider(ChainKind.SUIT, flood(board, start) { it.suit == s || wild(it) })
        for (v in values) consider(ChainKind.VALUE, flood(board, start) { it.value == v || wild(it) })
        return best
    }

    /** Breadth-first fill from [start] over orthogonal neighbours accepted by [joins]; [start] first. */
    private inline fun flood(board: Board, start: Pos, joins: (Tile) -> Boolean): List<Pos> {
        val seen = HashSet<Pos>().apply { add(start) }
        val order = ArrayList<Pos>().apply { add(start) }
        var i = 0
        while (i < order.size) {
            for (n in order[i++].neighbors()) {
                val t = board[n] ?: continue
                if (n !in seen && joins(t)) { seen += n; order += n }
            }
        }
        return order
    }
}
