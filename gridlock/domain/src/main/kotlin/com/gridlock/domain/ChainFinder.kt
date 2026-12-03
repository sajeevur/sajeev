package com.gridlock.domain

object ChainFinder {

    /** Two adjacent tiles link if they share a suit or a value (Alchemist: a Diamond links to anything). */
    fun matches(a: Tile, b: Tile, alchemist: Boolean): Boolean =
        a.suit == b.suit || a.value == b.value ||
            (alchemist && (a.suit == Suit.DIAMOND || b.suit == Suit.DIAMOND))

    /**
     * Breadth-first flood fill from [start] over orthogonal neighbours. Linking is pairwise and
     * transitive: C2 next to T2 (same value) next to T5 (same suit) is a 3-tile chain.
     * Returns the chain in BFS order with [start] first; empty if [start] is empty.
     */
    fun find(board: Board, start: Pos, alchemist: Boolean = false): List<Pos> {
        if (board.isEmpty(start)) return emptyList()
        val seen = HashSet<Pos>().apply { add(start) }
        val order = ArrayList<Pos>().apply { add(start) }
        var i = 0
        while (i < order.size) {
            val p = order[i++]
            val tile = board[p]!!
            for (n in p.neighbors()) {
                val other = board[n] ?: continue
                if (n !in seen && matches(tile, other, alchemist)) {
                    seen += n
                    order += n
                }
            }
        }
        return order
    }
}
