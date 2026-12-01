package ch.rolfwalker.memory.game

import kotlinx.serialization.Serializable

@Serializable
enum class PlayerKind {
    /** Plays on this device (hot-seat or the host's own player). */
    HUMAN,
    /** Computer opponent, driven by the device that runs the game. */
    COMPUTER,
    /** Human on another device (network game). */
    REMOTE,
}

@Serializable
enum class Difficulty(val label: String, val remember: Double, val forget: Double) {
    EASY("Leicht", remember = 0.4, forget = 0.12),
    MEDIUM("Mittel", remember = 0.75, forget = 0.04),
    HARD("Schwer", remember = 1.0, forget = 0.0),
}

@Serializable
data class Player(
    val id: Int,
    val name: String,
    val kind: PlayerKind,
    val difficulty: Difficulty = Difficulty.MEDIUM,
    val colorIndex: Int = id,
    val score: Int = 0,
    val turns: Int = 0,
)

/** [face] identifies the motif: "e:<emoji>" for theme cards, "p:<photoId>" for photos. */
@Serializable
data class Card(val id: Int, val face: String)

@Serializable
enum class Phase { PLAYING, SHOW_MATCH, SHOW_MISS, FINISHED }

@Serializable
data class GameState(
    val gameId: Long,
    val deckId: String,
    val cards: List<Card>,
    /** Player id that found the pair, -1 while still in play (same order as [cards]). */
    val matchedBy: List<Int>,
    /** Indices of the face-up cards of the current turn (0–2). */
    val open: List<Int>,
    val players: List<Player>,
    /** Index into [players]. */
    val current: Int,
    val phase: Phase,
    /** Increments on every change, lets clients drop stale updates. */
    val seq: Int = 0,
) {
    val currentPlayer: Player get() = players[current]
    val pairsTotal: Int get() = cards.size / 2
    val pairsFound: Int get() = matchedBy.count { it >= 0 } / 2

    fun isFaceUp(index: Int) = matchedBy[index] >= 0 || index in open

    /** Players ordered by score; equal scores share a rank (1-based). */
    fun ranking(): List<Pair<Int, Player>> {
        val sorted = players.sortedWith(compareByDescending<Player> { it.score }.thenBy { it.turns })
        return sorted.map { p -> (sorted.indexOfFirst { it.score == p.score } + 1) to p }
    }

    val winners: List<Player>
        get() {
            val best = players.maxOf { it.score }
            return players.filter { it.score == best }
        }
}
