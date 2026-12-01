package ch.rolfwalker.memory.game

import ch.rolfwalker.memory.net.NetCodec
import ch.rolfwalker.memory.net.NetMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class EngineTest {
    private val players = listOf(Player(0, "Anna", PlayerKind.HUMAN), Player(1, "Robo", PlayerKind.COMPUTER, Difficulty.HARD))

    private fun game(pairs: Int = 8, seed: Int = 1) =
        Engine.newGame("animals", Decks.byId("animals")!!.faces, pairs, players, Random(seed))

    @Test
    fun decksHaveEnoughUniqueMotifs() {
        for (d in Decks.all) {
            assertTrue("${d.id} has ${d.motifs.size}", d.motifs.size >= Decks.pairOptions.last())
            assertEquals("${d.id} has duplicates", d.motifs.size, d.motifs.toSet().size)
            assertTrue(d.motifs.none { it.isBlank() })
        }
    }

    @Test
    fun newGameHasEveryMotifTwice() {
        val s = game(12)
        assertEquals(24, s.cards.size)
        s.cards.groupBy { it.face }.values.forEach { assertEquals(2, it.size) }
        assertEquals(Phase.PLAYING, s.phase)
    }

    @Test
    fun matchScoresAndKeepsTurn() {
        val s = game()
        val a = 0
        val b = s.cards.indexOfFirst { it.face == s.cards[a].face && it.id != a }
        var t = Engine.flip(Engine.flip(s, a), b)
        assertEquals(Phase.SHOW_MATCH, t.phase)
        assertEquals(1, t.players[0].score)
        assertEquals(0, t.matchedBy[a])
        t = Engine.advance(t)
        assertEquals(0, t.current)
        assertEquals(Phase.PLAYING, t.phase)
        // matched cards cannot be flipped again
        assertEquals(t, Engine.flip(t, a))
    }

    @Test
    fun missPassesTurn() {
        val s = game()
        val a = 0
        val b = s.cards.indexOfFirst { it.face != s.cards[a].face }
        var t = Engine.flip(Engine.flip(s, a), b)
        assertEquals(Phase.SHOW_MISS, t.phase)
        assertEquals(0, t.players[0].score)
        assertEquals(1, t.players[0].turns)
        // no third card while revealing
        assertEquals(t, Engine.flip(t, s.cards.indices.first { it != a && it != b }))
        t = Engine.advance(t)
        assertEquals(1, t.current)
        assertTrue(t.open.isEmpty())
    }

    @Test
    fun computersFinishAGame() {
        repeat(20) { seed ->
            val rnd = Random(seed)
            val ps = listOf(
                Player(0, "A", PlayerKind.COMPUTER, Difficulty.EASY),
                Player(1, "B", PlayerKind.COMPUTER, Difficulty.HARD),
            )
            var s = Engine.newGame("animals", Decks.byId("animals")!!.faces, 12, ps, rnd)
            val brains = ps.associate { it.id to AiBrain(it.difficulty, rnd) }
            var steps = 0
            while (s.phase != Phase.FINISHED && steps < 5000) {
                val brain = brains.getValue(s.currentPlayer.id)
                brain.startTurn()
                val first = brain.firstPick(s)
                s = Engine.flip(s, first)
                brains.values.forEach { it.observe(first, s.cards[first].face) }
                val second = brain.secondPick(s)
                assertNotEquals(first, second)
                s = Engine.flip(s, second)
                brains.values.forEach { it.observe(second, s.cards[second].face) }
                s = Engine.advance(s)
                steps++
            }
            assertEquals(Phase.FINISHED, s.phase)
            assertEquals(12, s.players.sumOf { it.score })
        }
    }

    @Test
    fun perfectMemoryNeverMissesAKnownPair() {
        val s0 = game(6)
        val brain = AiBrain(Difficulty.HARD, Random(3))
        s0.cards.forEachIndexed { i, c -> brain.observe(i, c.face) }
        val first = brain.firstPick(s0)
        val s1 = Engine.flip(s0, first)
        val second = brain.secondPick(s1)
        assertEquals(s0.cards[first].face, s0.cards[second].face)
    }

    @Test
    fun rankingSharesPlacesOnTies() {
        val s = game().copy(players = listOf(players[0].copy(score = 4), players[1].copy(score = 4)))
        assertEquals(listOf(1, 1), s.ranking().map { it.first })
        assertEquals(2, s.winners.size)
    }

    @Test
    fun stateRoundTripsThroughNetCodec() {
        val s = game(24)
        val back = NetCodec.decode(NetCodec.encode(NetMessage.State(s)))
        assertEquals(NetMessage.State(s), back)
        assertTrue("state payload too big", NetCodec.encode(NetMessage.State(s)).size < 30_000)
        assertEquals(NetMessage.Flip(3), NetCodec.decode(NetCodec.encode(NetMessage.Flip(3))))
    }
}
