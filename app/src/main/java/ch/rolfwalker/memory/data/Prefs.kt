package ch.rolfwalker.memory.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** App settings (SharedPreferences), observable from Compose. */
object Prefs {
    private lateinit var sp: SharedPreferences

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences("memory", Context.MODE_PRIVATE)
        playerName = sp.getString("name", null).orEmpty()
        pace = sp.getString("pace", "normal") ?: "normal"
        haptics = sp.getBoolean("haptics", true)
        deckId = sp.getString("deck", "animals") ?: "animals"
        pairs = sp.getInt("pairs", 8)
        puzzleSize = sp.getInt("puzzleSize", 4)
        puzzlePicture = sp.getBoolean("puzzlePicture", false)
        puzzleImage = sp.getString("puzzleImage", null).orEmpty()
        puzzleNumbers = sp.getBoolean("puzzleNumbers", true)
    }

    var playerName by mutableStateOf("")
        private set
    var pace by mutableStateOf("normal")
        private set
    var haptics by mutableStateOf(true)
        private set
    var deckId by mutableStateOf("animals")
        private set
    var pairs by mutableStateOf(8)
        private set

    var puzzleSize by mutableStateOf(4)
        private set
    /** Sliding puzzle shows a picture instead of numbers. */
    var puzzlePicture by mutableStateOf(false)
        private set
    var puzzleImage by mutableStateOf("")
        private set
    /** Small numbers on picture tiles as a help. */
    var puzzleNumbers by mutableStateOf(true)
        private set

    fun savePuzzleSize(v: Int) { puzzleSize = v; sp.edit { putInt("puzzleSize", v) } }
    fun savePuzzlePicture(v: Boolean) { puzzlePicture = v; sp.edit { putBoolean("puzzlePicture", v) } }
    fun savePuzzleImage(v: String) { puzzleImage = v; sp.edit { putString("puzzleImage", v) } }
    fun savePuzzleNumbers(v: Boolean) { puzzleNumbers = v; sp.edit { putBoolean("puzzleNumbers", v) } }

    /** Best moves and best time of a puzzle kind ("4n" numbers, "4p" picture), null if never solved. */
    fun puzzleBest(key: String): Pair<Int, Long>? =
        if (sp.contains("bestMoves$key")) sp.getInt("bestMoves$key", 0) to sp.getLong("bestMs$key", 0) else null

    fun savePuzzleResult(key: String, moves: Int, ms: Long) {
        val old = puzzleBest(key)
        sp.edit {
            putInt("bestMoves$key", minOf(moves, old?.first ?: moves))
            putLong("bestMs$key", minOf(ms, old?.second ?: ms))
        }
    }

    fun saveName(v: String) { playerName = v.take(20); sp.edit { putString("name", playerName) } }
    fun savePace(v: String) { pace = v; sp.edit { putString("pace", v) } }
    fun saveHaptics(v: Boolean) { haptics = v; sp.edit { putBoolean("haptics", v) } }
    fun saveDeck(v: String) { deckId = v; sp.edit { putString("deck", v) } }
    fun savePairs(v: Int) { pairs = v; sp.edit { putInt("pairs", v) } }

    fun getString(key: String): String? = sp.getString(key, null)
    fun putString(key: String, value: String) = sp.edit { putString(key, value) }

    /** Name shown to others; falls back to "Spieler". */
    val displayName get() = playerName.trim().ifBlank { "Spieler" }
}
