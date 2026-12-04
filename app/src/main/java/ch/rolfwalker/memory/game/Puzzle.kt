package ch.rolfwalker.memory.game

import kotlin.random.Random

/**
 * Sliding puzzle on a size × size board. `tiles[position]` is the tile lying there; tile n belongs to
 * position n and the highest number is the gap. All functions are pure.
 */
data class PuzzleState(val size: Int, val tiles: List<Int>, val moves: Int = 0) {
    val gapTile get() = size * size - 1
    val gap get() = tiles.indexOf(gapTile)
    val solved get() = tiles.indices.all { tiles[it] == it }

    /** Tiles already lying in their place (the gap does not count). */
    val placed get() = tiles.indices.count { tiles[it] == it && it != gapTile }

    /** A tile can slide if it shares the row or column with the gap. */
    fun canMove(position: Int): Boolean {
        if (solved || position !in tiles.indices || position == gap) return false
        return position / size == gap / size || position % size == gap % size
    }

    /** Slides the tile at [position] and all tiles between it and the gap by one field. */
    fun move(position: Int): PuzzleState {
        if (!canMove(position)) return this
        val from = gap
        val step = if (position / size == from / size) {
            if (position > from) 1 else -1
        } else {
            if (position > from) size else -size
        }
        val next = tiles.toMutableList()
        var i = from
        var moved = 0
        while (i != position) {
            next[i] = next[i + step]
            i += step
            moved++
        }
        next[position] = gapTile
        return copy(tiles = next, moves = moves + moved)
    }
}

object Puzzle {
    val sizes = listOf(3, 4, 5, 6)

    /** Whether the arrangement can be brought into order by sliding. */
    fun solvable(size: Int, tiles: List<Int>): Boolean {
        val gapTile = size * size - 1
        val order = tiles.filter { it != gapTile }
        var inversions = 0
        for (i in order.indices) for (j in i + 1 until order.size) if (order[i] > order[j]) inversions++
        if (size % 2 == 1) return inversions % 2 == 0
        val gapRowFromBottom = size - tiles.indexOf(gapTile) / size // 1 = bottom row
        return (inversions + gapRowFromBottom) % 2 == 1
    }

    /** A random, solvable and well mixed start position. */
    fun shuffled(size: Int, random: Random = Random.Default): PuzzleState {
        val gapTile = size * size - 1
        while (true) {
            val tiles = (0..gapTile).shuffled(random).toMutableList()
            if (!solvable(size, tiles)) {
                // swapping two tiles (not the gap) flips the parity
                val (a, b) = tiles.indices.filter { tiles[it] != gapTile }.take(2)
                tiles[a] = tiles[b].also { tiles[b] = tiles[a] }
            }
            val state = PuzzleState(size, tiles)
            if (state.placed <= size) return state
        }
    }

    /** Duration as m:ss, from one hour on as h:mm:ss. */
    fun formatDuration(ms: Long): String {
        val s = ms / 1000
        val tail = "${(s / 60 % 60).toString().padStart(if (s >= 3600) 2 else 1, '0')}:${(s % 60).toString().padStart(2, '0')}"
        return if (s >= 3600) "${s / 3600}:$tail" else tail
    }
}
