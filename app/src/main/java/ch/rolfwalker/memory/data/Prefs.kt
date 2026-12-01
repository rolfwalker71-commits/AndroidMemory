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
