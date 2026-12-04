package ch.rolfwalker.memory.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ch.rolfwalker.memory.game.GameState
import ch.rolfwalker.memory.game.Phase
import ch.rolfwalker.memory.game.PuzzleState
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class SavedPuzzle(val size: Int, val image: String?, val tiles: List<Int>, val moves: Int, val elapsed: Long) {
    val state get() = PuzzleState(size, tiles, moves)
}

/**
 * One unfinished local memory game and one unfinished sliding puzzle, so both can be continued later.
 * Network games are not saved: they need the other devices.
 */
object SavedGames {
    private var memoryState by mutableStateOf<GameState?>(null)
    private var puzzleState by mutableStateOf<SavedPuzzle?>(null)

    /** Call after [Prefs.init]. */
    fun init() {
        memoryState = read("savedMemory", GameState.serializer())
        puzzleState = read("savedPuzzle", SavedPuzzle.serializer())
    }

    /** The memory game to continue; null if there is none or its photos have been deleted. */
    val memory: GameState?
        get() = memoryState?.takeIf { s -> s.cards.all { !it.face.startsWith("p:") || it.face.removePrefix("p:") in PhotoStore.ids } }

    /** The puzzle to continue; null if there is none or its picture has been deleted. */
    val puzzle: SavedPuzzle?
        get() = puzzleState?.takeIf { it.image == null || it.image in PuzzleStore.ids }

    /** Keeps a started game; an untouched or finished one removes the saved game. */
    fun keepMemory(s: GameState) {
        val started = s.phase != Phase.FINISHED && (s.open.isNotEmpty() || s.players.any { it.turns > 0 })
        memoryState = s.takeIf { started }
        write("savedMemory", GameState.serializer(), memoryState)
    }

    fun keepPuzzle(p: SavedPuzzle) {
        puzzleState = p.takeIf { it.moves > 0 && !it.state.solved }
        write("savedPuzzle", SavedPuzzle.serializer(), puzzleState)
    }

    private fun <T> read(key: String, serializer: KSerializer<T>): T? = try {
        Prefs.getString(key)?.takeIf { it.isNotEmpty() }?.let { Json.decodeFromString(serializer, it) }
    } catch (_: Exception) {
        null // written by an incompatible version
    }

    private fun <T> write(key: String, serializer: KSerializer<T>, value: T?) =
        Prefs.putString(key, value?.let { Json.encodeToString(serializer, it) }.orEmpty())
}
