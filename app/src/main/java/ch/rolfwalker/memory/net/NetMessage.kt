package ch.rolfwalker.memory.net

import ch.rolfwalker.memory.game.GameState
import ch.rolfwalker.memory.game.PlayerKind
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

const val PROTOCOL = 1

@Serializable
data class LobbyEntry(val name: String, val kind: PlayerKind, val difficulty: String? = null)

/** Messages between host and clients. The host owns the game; clients only send [Hello] and [Flip]. */
@Serializable
sealed interface NetMessage {
    /** client → host, right after connecting. */
    @Serializable @SerialName("hello")
    data class Hello(val name: String, val protocol: Int = PROTOCOL) : NetMessage

    /** host → client: the player id assigned to this device. */
    @Serializable @SerialName("welcome")
    data class Welcome(val playerId: Int) : NetMessage

    /** host → clients: lobby contents (also sent to return from a finished game to the lobby). */
    @Serializable @SerialName("lobby")
    data class Lobby(val players: List<LobbyEntry>, val deckTitle: String, val deckIcon: String, val pairs: Int) : NetMessage

    /** host → client: one chunk of a photo card (JPEG), [data] Base64. */
    @Serializable @SerialName("photo")
    data class Photo(val id: String, val part: Int, val parts: Int, val data: String) : NetMessage

    /** host → clients: complete game state after every change. */
    @Serializable @SerialName("state")
    data class State(val state: GameState) : NetMessage

    /** client → host: the client's player turns card [index]. */
    @Serializable @SerialName("flip")
    data class Flip(val index: Int) : NetMessage

    /** host → clients: the host closed the game. */
    @Serializable @SerialName("closed")
    data class Closed(val reason: String) : NetMessage

    /** host → client: connection refused (e.g. game already running or full). */
    @Serializable @SerialName("rejected")
    data class Rejected(val reason: String) : NetMessage
}

object NetCodec {
    private val json = Json { classDiscriminator = "t"; ignoreUnknownKeys = true; encodeDefaults = true }

    fun encode(msg: NetMessage): ByteArray = json.encodeToString(NetMessage.serializer(), msg).toByteArray()

    fun decode(bytes: ByteArray): NetMessage? =
        try { json.decodeFromString(NetMessage.serializer(), bytes.decodeToString()) } catch (_: Exception) { null }
}
