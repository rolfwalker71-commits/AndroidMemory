package ch.rolfwalker.memory.game

import kotlin.random.Random

/** Pure game rules. Every function returns a new [GameState]. */
object Engine {

    /** Shuffles [pairs] motifs from [faces] into a new board. */
    fun newGame(deckId: String, faces: List<String>, pairs: Int, players: List<Player>, random: Random = Random.Default): GameState {
        require(players.isNotEmpty()) { "at least one player" }
        val chosen = faces.distinct().shuffled(random).take(pairs)
        require(chosen.size == pairs) { "deck has only ${chosen.size} motifs, $pairs needed" }
        val cards = (chosen + chosen).shuffled(random).mapIndexed { i, f -> Card(i, f) }
        return GameState(
            gameId = random.nextLong(Long.MAX_VALUE),
            deckId = deckId,
            cards = cards,
            matchedBy = List(cards.size) { -1 },
            open = emptyList(),
            players = players.map { it.copy(score = 0, turns = 0) },
            current = 0,
            phase = Phase.PLAYING,
        )
    }

    fun canFlip(s: GameState, index: Int): Boolean =
        s.phase == Phase.PLAYING && index in s.cards.indices && s.matchedBy[index] < 0 && index !in s.open && s.open.size < 2

    /** Turns a card face up. With the second card the turn resolves into SHOW_MATCH or SHOW_MISS. */
    fun flip(s: GameState, index: Int): GameState {
        if (!canFlip(s, index)) return s
        val open = s.open + index
        if (open.size < 2) return s.copy(open = open, seq = s.seq + 1)

        val (a, b) = open
        val player = s.currentPlayer
        val match = s.cards[a].face == s.cards[b].face
        val players = s.players.toMutableList()
        players[s.current] = player.copy(turns = player.turns + 1, score = player.score + if (match) 1 else 0)
        return if (match) {
            val matched = s.matchedBy.toMutableList().apply { this[a] = player.id; this[b] = player.id }
            s.copy(open = open, matchedBy = matched, players = players, phase = Phase.SHOW_MATCH, seq = s.seq + 1)
        } else {
            s.copy(open = open, players = players, phase = Phase.SHOW_MISS, seq = s.seq + 1)
        }
    }

    /** Ends the reveal: a match keeps the turn, a miss passes it on. */
    fun advance(s: GameState): GameState = when (s.phase) {
        Phase.SHOW_MATCH ->
            if (s.matchedBy.all { it >= 0 }) s.copy(open = emptyList(), phase = Phase.FINISHED, seq = s.seq + 1)
            else s.copy(open = emptyList(), phase = Phase.PLAYING, seq = s.seq + 1)
        Phase.SHOW_MISS ->
            s.copy(open = emptyList(), phase = Phase.PLAYING, current = (s.current + 1) % s.players.size, seq = s.seq + 1)
        else -> s
    }

    /** Replaces a player (e.g. one who left a network game) by a computer opponent. */
    fun replaceWithComputer(s: GameState, playerId: Int): GameState =
        s.copy(players = s.players.map { if (it.id == playerId) it.copy(kind = PlayerKind.COMPUTER, difficulty = Difficulty.MEDIUM) else it }, seq = s.seq + 1)
}
