package ch.rolfwalker.memory.game

import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ch.rolfwalker.memory.data.PhotoStore
import ch.rolfwalker.memory.data.Prefs
import ch.rolfwalker.memory.data.SavedGames
import ch.rolfwalker.memory.net.GameLink
import ch.rolfwalker.memory.net.LobbyEntry
import ch.rolfwalker.memory.net.NearbyLink
import ch.rolfwalker.memory.net.NetMessage
import ch.rolfwalker.memory.net.PROTOCOL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A player as configured on a setup screen. */
data class PlayerDraft(val name: String, val kind: PlayerKind, val difficulty: Difficulty = Difficulty.MEDIUM)

val computerNames = listOf("Robo", "Pixel", "Chip", "Byte", "Bolt", "Nano")

/** Motif keys for a deck; photos use the player's own photo library. */
fun facesFor(deckId: String): List<String> =
    if (deckId == Decks.PHOTOS) PhotoStore.ids.map { "p:$it" } else Decks.byId(deckId)?.faces.orEmpty()

fun maxPairsFor(deckId: String): Int = facesFor(deckId).size.coerceAtMost(Decks.pairOptions.last())

fun deckTitle(deckId: String) = if (deckId == Decks.PHOTOS) "Eigene Fotos" else Decks.byId(deckId)?.title ?: deckId
fun deckIcon(deckId: String) = if (deckId == Decks.PHOTOS) "📷" else Decks.byId(deckId)?.icon ?: "❓"

/** What the game screen needs, regardless of where the game runs. */
abstract class PlaySession {
    abstract val state: GameState?
    /** The player on this device in a network game (null: everyone plays here). */
    abstract val myPlayerId: Int?
    abstract fun canTap(): Boolean
    abstract fun tap(index: Int)
    open val canSkip: Boolean get() = false
    open fun skip() = Unit
    /** Only the device that runs the game can start a new round. */
    abstract val canRematch: Boolean
    abstract fun rematch()
    abstract fun close()

    var notice by mutableStateOf<String?>(null)

    protected fun tappable(s: GameState?, index: Int? = null): Boolean =
        s != null && s.phase == Phase.PLAYING && s.open.size < 2 && (index == null || Engine.canFlip(s, index))
}

// ---------------------------------------------------------------- local (hot-seat / vs computer)

class LocalSession(
    private val scope: CoroutineScope,
    private val deckId: String,
    private val pairs: Int,
    private val drafts: List<PlayerDraft>,
    resume: GameState? = null,
) : PlaySession() {
    private val controller = GameController(scope, resume ?: newState(), Pace.of(Prefs.pace), onChange = SavedGames::keepMemory)

    /** Continues a saved game. */
    constructor(scope: CoroutineScope, saved: GameState) : this(
        scope, saved.deckId, saved.pairsTotal, saved.players.map { PlayerDraft(it.name, it.kind, it.difficulty) }, saved,
    )

    private fun newState(): GameState {
        val players = drafts.mapIndexed { i, d -> Player(i, d.name, d.kind, d.difficulty, colorIndex = i) }
        return Engine.newGame(deckId, facesFor(deckId), pairs.coerceAtMost(maxPairsFor(deckId)), players)
    }

    override val state get() = controller.state
    override val myPlayerId: Int? = null
    override fun canTap() = tappable(state) && state.currentPlayer.kind == PlayerKind.HUMAN
    override fun tap(index: Int) {
        if (canTap()) controller.humanFlip(state.currentPlayer.id, index)
    }

    override val canSkip get() = state.phase == Phase.SHOW_MISS || state.phase == Phase.SHOW_MATCH
    override fun skip() = controller.skipReveal()
    override val canRematch = true
    override fun rematch() = controller.restart(newState())
    override fun close() = controller.dispose()
}

// ---------------------------------------------------------------- network host

class HostSession(private val scope: CoroutineScope, val link: GameLink) : PlaySession() {
    data class Member(val endpoint: String, val name: String, val id: Int)

    val members = mutableStateListOf<Member>()
    val computers = mutableStateListOf<PlayerDraft>()
    var deckId by mutableStateOf(Prefs.deckId)
    var pairs by mutableIntStateOf(Prefs.pairs)
    var starting by mutableStateOf(false)
        private set

    private var controller by mutableStateOf<GameController?>(null)
    private var nextId = 1
    private val sentPhotos = HashMap<String, MutableSet<String>>()

    val inGame get() = controller != null
    val playerCount get() = 1 + members.size + computers.size

    init {
        link.acceptIncoming = { controller == null && !starting && playerCount < 6 }
        link.onPeer = { endpoint, connected -> if (!connected) onLeft(endpoint) }
        link.onMessage = { endpoint, msg -> onMessage(endpoint, msg) }
        link.onPresence = { endpoint, online -> onPresence(endpoint, online) }
        link.onSelfPresence = { online -> notice = if (online) null else "Verbindung unterbrochen, verbinde neu …" }
        link.onEnded = { reason -> ended = reason }
        link.startHosting()
        publish()
    }

    /** Set when the server ended the game or cannot be reached. */
    var ended by mutableStateOf<String?>(null)
        private set

    private fun onPresence(endpoint: String, online: Boolean) {
        val m = members.firstOrNull { it.endpoint == endpoint }
        if (!online) {
            if (m != null) notice = "${m.name} hat gerade keine Verbindung. Wir warten kurz …"
            return
        }
        notice = null
        if (m == null) return
        // whatever was sent while the connection was down is lost: send it again
        sentPhotos.remove(endpoint)
        link.send(NetMessage.Welcome(m.id), listOf(endpoint))
        val s = state
        if (s == null) {
            broadcastLobby()
        } else {
            scope.launch {
                sendPhotos(s)
                state?.let { link.send(NetMessage.State(it), listOf(endpoint)) }
            }
        }
    }

    private fun publish() {
        val s = state
        if (s == null) {
            link.publish("lobby", "${deckTitle(deckId)} · $playerCount Spieler")
        } else {
            link.publish(if (s.phase == Phase.FINISHED) "finished" else "playing", "${deckTitle(s.deckId)} · ${s.pairsFound} von ${s.pairsTotal} Paaren")
        }
    }

    private fun onState(s: GameState) {
        link.broadcast(NetMessage.State(s))
        link.publish(if (s.phase == Phase.FINISHED) "finished" else "playing", "${deckTitle(s.deckId)} · ${s.pairsFound} von ${s.pairsTotal} Paaren")
    }

    private fun onMessage(endpoint: String, msg: NetMessage) {
        when (msg) {
            is NetMessage.Hello -> {
                if (msg.protocol != PROTOCOL) {
                    link.send(NetMessage.Rejected("Andere App-Version. Bitte beide Geräte aktualisieren."), listOf(endpoint))
                    return
                }
                // a player we already know may repeat the greeting after a lost connection
                if (members.none { it.endpoint == endpoint } && (controller != null || playerCount >= 6)) {
                    link.send(NetMessage.Rejected("Das Spiel läuft bereits oder ist voll."), listOf(endpoint))
                    return
                }
                val m = members.firstOrNull { it.endpoint == endpoint } ?: Member(endpoint, msg.name.take(20).ifBlank { link.nameOf(endpoint) }, nextId++).also { members.add(it) }
                link.send(NetMessage.Welcome(m.id), listOf(endpoint))
                if (controller == null) broadcastLobby()
            }
            is NetMessage.Flip -> {
                val m = members.firstOrNull { it.endpoint == endpoint } ?: return
                controller?.humanFlip(m.id, msg.index)
            }
            else -> Unit
        }
    }

    private fun onLeft(endpoint: String) {
        val m = members.firstOrNull { it.endpoint == endpoint } ?: return
        members.remove(m)
        sentPhotos.remove(endpoint)
        val c = controller
        if (c != null && c.state.players.any { it.id == m.id && it.kind == PlayerKind.REMOTE }) {
            c.replaceWithComputer(m.id)
            notice = "${m.name} hat das Spiel verlassen. Der Computer spielt weiter."
        } else {
            broadcastLobby()
        }
    }

    fun lobbyEntries(): List<LobbyEntry> =
        listOf(LobbyEntry(link.myName, PlayerKind.HUMAN)) +
            members.map { LobbyEntry(it.name, PlayerKind.REMOTE) } +
            computers.map { LobbyEntry(it.name, PlayerKind.COMPUTER, it.difficulty.label) }

    fun broadcastLobby() {
        link.broadcast(NetMessage.Lobby(lobbyEntries(), deckTitle(deckId), deckIcon(deckId), pairs.coerceAtMost(maxPairsFor(deckId))))
        if (controller == null) publish()
    }

    fun addComputer() {
        if (playerCount >= 6) return
        computers.add(PlayerDraft(computerNames.first { n -> computers.none { it.name == n } }, PlayerKind.COMPUTER))
        broadcastLobby()
    }

    fun setComputer(i: Int, d: PlayerDraft) { computers[i] = d; broadcastLobby() }
    fun removeComputer(i: Int) { computers.removeAt(i); broadcastLobby() }
    fun kick(m: Member) { link.send(NetMessage.Rejected("Der Gastgeber hat dich entfernt."), listOf(m.endpoint)); scope.launch { delay(300); link.disconnect(m.endpoint); onLeft(m.endpoint) } }

    fun updateDeck(id: String) { deckId = id; Prefs.saveDeck(id); pairs = pairs.coerceAtMost(maxPairsFor(id)); broadcastLobby() }
    fun updatePairs(n: Int) { pairs = n; Prefs.savePairs(n); broadcastLobby() }

    val canStart get() = playerCount >= 2 && maxPairsFor(deckId) >= Decks.MIN_PAIRS && !starting

    private fun newState(previous: GameState? = null): GameState {
        val players = previous?.players?.map { it.copy(score = 0, turns = 0) } ?: buildList {
            add(Player(0, link.myName, PlayerKind.HUMAN, colorIndex = 0))
            members.forEach { add(Player(it.id, it.name, PlayerKind.REMOTE, colorIndex = size)) }
            computers.forEachIndexed { i, d -> add(Player(100 + i, d.name, PlayerKind.COMPUTER, d.difficulty, colorIndex = size)) }
        }
        return Engine.newGame(deckId, facesFor(deckId), pairs.coerceAtMost(maxPairsFor(deckId)), players)
    }

    fun start() {
        if (!canStart) return
        starting = true
        link.stopHosting()
        scope.launch {
            val s = newState()
            sendPhotos(s)
            controller = GameController(scope, s, Pace.of(Prefs.pace), onChange = ::onState)
            starting = false
        }
    }

    override fun rematch() {
        val c = controller ?: return
        scope.launch {
            val s = newState(c.state)
            sendPhotos(s)
            c.restart(s)
        }
    }

    fun backToLobby() {
        controller?.dispose()
        controller = null
        notice = null
        link.startHosting()
        broadcastLobby()
    }

    /** Sends the photo cards of [s] to every client that does not have them yet (before the game state). */
    private suspend fun sendPhotos(s: GameState) {
        val ids = s.cards.map { it.face }.filter { it.startsWith("p:") }.map { it.removePrefix("p:") }.distinct()
        if (ids.isEmpty()) return
        for (endpoint in link.connected.toList()) {
            val sent = sentPhotos.getOrPut(endpoint) { HashSet() }
            for (id in ids) {
                if (id in sent) continue
                val chunks = withContext(Dispatchers.IO) {
                    val bytes = PhotoStore.bytes(id) ?: return@withContext emptyList()
                    (bytes.indices step CHUNK).map { Base64.encodeToString(bytes.copyOfRange(it, minOf(it + CHUNK, bytes.size)), Base64.NO_WRAP) }
                }
                chunks.forEachIndexed { i, data -> link.send(NetMessage.Photo(id, i, chunks.size, data), listOf(endpoint)) }
                sent += id
            }
        }
    }

    override val state get() = controller?.state
    override val myPlayerId = 0
    override fun canTap() = tappable(state) && state?.currentPlayer?.id == 0
    override fun tap(index: Int) {
        if (canTap()) controller?.humanFlip(0, index)
    }

    override val canRematch = true

    override fun close() {
        controller?.dispose()
        link.broadcast(NetMessage.Closed("Der Gastgeber hat das Spiel beendet."))
        scope.launch { delay(400); link.shutdown() }
    }

    companion object {
        /** Raw bytes per photo chunk; Base64 + JSON stays well below Nearby's 32 KB byte payload limit. */
        const val CHUNK = 16 * 1024
    }
}

// ---------------------------------------------------------------- network client

class ClientSession(private val scope: CoroutineScope, val link: GameLink) : PlaySession() {
    var lobby by mutableStateOf<NetMessage.Lobby?>(null)
        private set
    var hostName by mutableStateOf<String?>(null)
        private set
    /** Set when the connection ended; the screen shows it and returns to the menu. */
    var ended by mutableStateOf<String?>(null)
        private set
    private var myId by mutableStateOf<Int?>(null)
    private var game by mutableStateOf<GameState?>(null)
    private var hostEndpoint: String? = null
    private val parts = HashMap<String, Array<String?>>()
    private var closing = false

    val connected get() = hostEndpoint != null

    init {
        PhotoStore.clearReceived()
        link.onPeer = { endpoint, ok ->
            if (ok) {
                hostEndpoint = endpoint
                hostName = link.nameOf(endpoint)
                link.send(NetMessage.Hello(link.myName), listOf(endpoint))
            } else if (endpoint == hostEndpoint && !closing) {
                hostEndpoint = null
                if (ended == null) ended = "Die Verbindung zum Gastgeber wurde getrennt."
            }
        }
        link.onMessage = { _, msg -> onMessage(msg) }
        link.onPresence = { _, online ->
            notice = if (online) null else "Der Gastgeber hat gerade keine Verbindung. Wir warten kurz …"
            // the greeting got lost if the host was away when we joined
            if (online && myId == null) hostEndpoint?.let { link.send(NetMessage.Hello(link.myName), listOf(it)) }
        }
        link.onSelfPresence = { online -> notice = if (online) null else "Verbindung unterbrochen, verbinde neu …" }
        link.onEnded = { reason -> if (ended == null) ended = reason }
        (link as? NearbyLink)?.startBrowsing()
    }

    private fun onMessage(msg: NetMessage) {
        when (msg) {
            is NetMessage.Welcome -> { myId = msg.playerId; (link as? NearbyLink)?.stopBrowsing() }
            is NetMessage.Lobby -> { lobby = msg; game = null; notice = null }
            is NetMessage.State -> {
                val cur = game
                if (cur == null || cur.gameId != msg.state.gameId || msg.state.seq > cur.seq) game = msg.state
            }
            is NetMessage.Photo -> {
                val arr = parts.getOrPut(msg.id) { arrayOfNulls(msg.parts) }
                if (msg.part !in arr.indices) return
                arr[msg.part] = msg.data
                if (arr.all { it != null }) {
                    parts.remove(msg.id)
                    val bytes = arr.map { Base64.decode(it, Base64.NO_WRAP) }.reduce { a, b -> a + b }
                    scope.launch { PhotoStore.storeReceived(msg.id, bytes) }
                }
            }
            is NetMessage.Closed -> { closing = true; ended = msg.reason }
            is NetMessage.Rejected -> { closing = true; ended = msg.reason; link.shutdown() }
            else -> Unit
        }
    }

    override val state get() = game
    override val myPlayerId get() = myId
    override fun canTap() = tappable(game) && game?.currentPlayer?.id == myId
    override fun tap(index: Int) {
        val s = game ?: return
        if (canTap() && Engine.canFlip(s, index)) link.send(NetMessage.Flip(index), listOfNotNull(hostEndpoint))
    }

    override val canRematch = false
    override fun rematch() = Unit

    override fun close() {
        closing = true
        link.shutdown()
    }
}
