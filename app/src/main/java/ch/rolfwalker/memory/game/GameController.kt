package ch.rolfwalker.memory.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

/** Timings in milliseconds. */
data class Pace(val match: Long, val miss: Long, val think: Long, val between: Long) {
    companion object {
        val SLOW = Pace(match = 1000, miss = 2200, think = 1100, between = 1000)
        val NORMAL = Pace(match = 700, miss = 1500, think = 750, between = 700)
        val FAST = Pace(match = 400, miss = 850, think = 400, between = 400)
        fun of(name: String) = when (name) { "slow" -> SLOW; "fast" -> FAST; else -> NORMAL }
    }
}

/**
 * Runs a game on the device that owns it (local game or network host): applies moves, resolves
 * reveals after a pause and plays the computer opponents. [onChange] sees every new state.
 */
class GameController(
    private val scope: CoroutineScope,
    initial: GameState,
    private val pace: Pace,
    private val random: Random = Random.Default,
    private val onChange: (GameState) -> Unit = {},
) {
    var state by mutableStateOf(initial)
        private set

    private val brains = HashMap<Int, AiBrain>()
    private var timer: Job? = null
    private var aiJob: Job? = null

    init {
        syncBrains()
        // a continued game may start with face-up cards
        initial.open.forEach { i -> brains.values.forEach { it.observe(i, initial.cards[i].face) } }
        onChange(initial)
        schedule()
    }

    private fun syncBrains() {
        state.players.filter { it.kind == PlayerKind.COMPUTER }.forEach { p ->
            brains.getOrPut(p.id) { AiBrain(p.difficulty, random) }
        }
    }

    /** A move by a human; [playerId] must be the player whose turn it is. */
    fun humanFlip(playerId: Int, index: Int): Boolean {
        val s = state
        if (s.currentPlayer.id != playerId || s.currentPlayer.kind == PlayerKind.COMPUTER) return false
        if (!Engine.canFlip(s, index)) return false
        apply(Engine.flip(s, index))
        return true
    }

    /** Ends the current reveal early (tap on the board in a local game). */
    fun skipReveal() {
        if (state.phase == Phase.SHOW_MATCH || state.phase == Phase.SHOW_MISS) {
            timer?.cancel()
            apply(Engine.advance(state))
        }
    }

    fun replaceWithComputer(playerId: Int) {
        apply(Engine.replaceWithComputer(state, playerId))
    }

    fun restart(newState: GameState) {
        timer?.cancel(); aiJob?.cancel()
        brains.values.forEach { it.reset() }
        brains.clear()
        state = newState
        syncBrains()
        onChange(newState)
        schedule()
    }

    fun dispose() {
        timer?.cancel(); aiJob?.cancel()
    }

    private fun apply(next: GameState) {
        val prev = state
        if (next === prev) return
        state = next
        syncBrains()
        (next.open - prev.open.toSet()).forEach { i -> brains.values.forEach { it.observe(i, next.cards[i].face) } }
        onChange(next)
        schedule()
    }

    private fun schedule() {
        val s = state
        when (s.phase) {
            Phase.SHOW_MATCH, Phase.SHOW_MISS -> {
                timer?.cancel()
                timer = scope.launch {
                    delay(if (s.phase == Phase.SHOW_MATCH) pace.match else pace.miss)
                    if (state === s) apply(Engine.advance(s))
                }
            }
            Phase.PLAYING -> {
                val p = s.currentPlayer
                if (p.kind == PlayerKind.COMPUTER && s.open.size < 2 && aiJob?.isActive != true) {
                    aiJob = scope.launch { playComputerTurn(p.id) }
                }
            }
            Phase.FINISHED -> Unit
        }
    }

    private suspend fun playComputerTurn(playerId: Int) {
        val brain = brains[playerId] ?: return
        brain.startTurn()
        delay(pace.think + random.nextLong(pace.think / 2 + 1))
        var s = state
        if (s.phase != Phase.PLAYING || s.currentPlayer.id != playerId) return
        if (s.open.isEmpty()) {
            apply(Engine.flip(s, brain.firstPick(s)))
            delay(pace.between + random.nextLong(pace.between / 2 + 1))
        }
        s = state
        if (s.phase != Phase.PLAYING || s.currentPlayer.id != playerId || s.open.size != 1) return
        aiJob = null // let schedule() start the next turn after this reveal
        apply(Engine.flip(s, brain.secondPick(s)))
    }
}
