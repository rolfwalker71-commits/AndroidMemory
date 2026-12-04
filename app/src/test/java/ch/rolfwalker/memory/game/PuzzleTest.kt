package ch.rolfwalker.memory.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PuzzleTest {
    private fun solvedBoard(size: Int) = (0 until size * size).toList()

    @Test
    fun shuffledBoardsAreSolvableAndMixed() {
        for (size in Puzzle.sizes) repeat(200) { seed ->
            val s = Puzzle.shuffled(size, Random(seed))
            assertEquals(solvedBoard(size), s.tiles.sorted())
            assertTrue(Puzzle.solvable(size, s.tiles))
            assertFalse(s.solved)
            assertEquals(0, s.moves)
        }
    }

    @Test
    fun everyReachablePositionCountsAsSolvable() {
        for (size in Puzzle.sizes) {
            val random = Random(size)
            // start one move away from the solution, as a solved board accepts no moves
            var tiles = solvedBoard(size).toMutableList().also { it[size * size - 1] = size * size - 2; it[size * size - 2] = size * size - 1 }.toList()
            repeat(500) {
                var s = PuzzleState(size, tiles)
                if (s.solved) s = s.copy(tiles = tiles)
                val options = tiles.indices.filter { s.canMove(it) }
                if (options.isNotEmpty()) tiles = s.move(options.random(random)).tiles
                assertTrue(Puzzle.solvable(size, tiles))
                if (PuzzleState(size, tiles).solved) return@repeat
            }
        }
    }

    @Test
    fun swappingTwoTilesMakesItUnsolvable() {
        for (size in Puzzle.sizes) {
            val tiles = solvedBoard(size).toMutableList().also { it[0] = 1; it[1] = 0 }
            assertFalse(Puzzle.solvable(size, tiles))
        }
    }

    @Test
    fun slidesWholeLineTowardsTheGap() {
        // gap in the bottom right corner after one swap in the first row
        val s = PuzzleState(3, listOf(1, 0, 2, 3, 4, 5, 6, 7, 8))
        val row = s.move(6)
        assertEquals(listOf(1, 0, 2, 3, 4, 5, 8, 6, 7), row.tiles)
        assertEquals(2, row.moves)
        val column = s.move(2)
        assertEquals(listOf(1, 0, 8, 3, 4, 2, 6, 7, 5), column.tiles)
        assertEquals(2, column.moves)
        assertEquals(s, s.move(0))
        assertEquals(s, s.move(8))
    }

    @Test
    fun lastMoveSolvesAndLocksTheBoard() {
        val s = PuzzleState(3, listOf(0, 1, 2, 3, 4, 5, 6, 8, 7))
        val done = s.move(8)
        assertTrue(done.solved)
        assertEquals(1, done.moves)
        assertFalse(done.canMove(7))
    }

    @Test
    fun formatsDurations() {
        assertEquals("0:07", Puzzle.formatDuration(7_400))
        assertEquals("12:05", Puzzle.formatDuration(725_000))
        assertEquals("1:02:03", Puzzle.formatDuration(3_723_000))
    }
}
