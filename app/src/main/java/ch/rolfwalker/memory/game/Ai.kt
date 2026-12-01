package ch.rolfwalker.memory.game

import kotlin.random.Random

/**
 * Computer opponent with an imperfect memory: every revealed card is remembered with a probability
 * and memories fade a little each turn, depending on the [difficulty].
 */
class AiBrain(private val difficulty: Difficulty, private val random: Random = Random.Default) {
    private val memory = HashMap<Int, String>()

    fun observe(index: Int, face: String) {
        if (random.nextDouble() < difficulty.remember) memory[index] = face
    }

    fun startTurn() {
        if (difficulty.forget > 0) memory.keys.removeAll { random.nextDouble() < difficulty.forget }
    }

    fun reset() = memory.clear()

    private fun known(s: GameState) = memory.filterKeys { s.matchedBy[it] < 0 && it !in s.open }

    private fun unknown(s: GameState) = s.cards.indices.filter { s.matchedBy[it] < 0 && it !in s.open && it !in memory }

    private fun anyFree(s: GameState) = s.cards.indices.filter { Engine.canFlip(s, it) }

    fun firstPick(s: GameState): Int {
        known(s).entries.groupBy({ it.value }, { it.key }).values.firstOrNull { it.size >= 2 }?.let { return it.first() }
        return unknown(s).randomOrNull(random) ?: anyFree(s).random(random)
    }

    fun secondPick(s: GameState): Int {
        val first = s.open.first()
        val face = s.cards[first].face
        known(s).entries.firstOrNull { it.value == face && it.key != first }?.let { return it.key }
        return unknown(s).randomOrNull(random) ?: anyFree(s).random(random)
    }
}
