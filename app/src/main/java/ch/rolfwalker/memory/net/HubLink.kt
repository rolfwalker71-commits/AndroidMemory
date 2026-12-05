package ch.rolfwalker.memory.net

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

/**
 * Online games over a GameHub server (github.com/rolfwalker71-commits/gameserver, protocol in its
 * docs/PROTOCOL.md). The server only relays; the host device still runs the game. A dropped connection
 * is re-established and the seat resumed with the token from the server.
 */
class HubLink(private val url: String, private val appKey: String, displayName: String) : GameLink() {
    companion object {
        private const val GAME = "memory"
        private const val HUB_PROTOCOL = 1
        private const val HOST = "p0"
        private const val MAX_PEERS = 6
        private val client by lazy {
            OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS).connectTimeout(10, TimeUnit.SECONDS).build()
        }
    }

    override val myName = displayName.take(20).ifBlank { "Spieler" }
    override val connected = mutableStateListOf<String>()
    override val statusState = mutableStateOf("")

    /** Code others enter to join; null until the server has answered. */
    var roomCode by mutableStateOf<String?>(null)
        private set
    /** A join or create request is running. */
    var busy by mutableStateOf(false)
        private set

    private val main = Handler(Looper.getMainLooper())
    private val names = HashMap<String, String>()
    private var socket: WebSocket? = null
    private var firstMessage: JsonObject? = null
    private var token: String? = null
    private var hosting = false
    private var retries = 0
    private var closed = false
    private var lastMeta: Pair<String, String>? = null
    private var locked = false

    override fun nameOf(endpoint: String) = names[endpoint] ?: "Mitspieler"

    /** Host: opens the room, or lets new players in again after a game. */
    override fun startHosting() {
        hosting = true
        locked = false
        if (token != null) {
            sendMeta()
            return
        }
        open(hello("create") { put("maxPeers", MAX_PEERS) })
    }

    override fun stopHosting() {
        locked = true
        sendMeta()
    }

    /** Client: joins the room with [code]. */
    fun join(code: String) {
        if (busy || token != null) return
        open(hello("join") { put("code", code.trim().uppercase()) })
    }

    private fun hello(type: String, extra: JsonObjectBuilder.() -> Unit) = buildJsonObject {
        put("t", type)
        put("protocol", HUB_PROTOCOL)
        put("game", GAME)
        put("gameVersion", PROTOCOL.toString())
        put("name", myName)
        if (appKey.isNotEmpty()) put("key", appKey)
        extra()
    }

    private fun open(first: JsonObject) {
        firstMessage = first
        busy = true
        status = "Verbinde mit dem Spielserver …"
        connect()
    }

    private fun connect() {
        if (closed) return
        socket?.cancel()
        val request = try {
            Request.Builder().url(url).build()
        } catch (_: IllegalArgumentException) {
            fail("Die Adresse des Spielservers ist ungültig.")
            return
        }
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) = onMain(webSocket) {
                val resume = token?.let { t -> buildJsonObject { put("t", "resume"); put("code", roomCode.orEmpty()); put("token", t) } }
                (resume ?: firstMessage)?.let { webSocket.send(it.toString()) }
            }

            override fun onMessage(webSocket: WebSocket, text: String) = onMain(webSocket) {
                try {
                    receive(Json.parseToJsonElement(text).jsonObject)
                } catch (_: IllegalArgumentException) {
                    // not part of the protocol: ignore
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
                onMain(webSocket) { lost() }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = onMain(webSocket) { lost() }
        })
    }

    /** Runs [block] on the main thread unless the socket has been replaced or the link closed. */
    private fun onMain(from: WebSocket, block: () -> Unit) {
        main.post { if (!closed && from === socket) block() }
    }

    private fun lost() {
        socket?.cancel()
        socket = null
        if (token == null) {
            fail("Der Spielserver ist nicht erreichbar. Bitte prüfe deine Internetverbindung.")
            return
        }
        if (retries == 0) onSelfPresence?.invoke(false)
        status = "Verbindung unterbrochen, verbinde neu …"
        val delay = minOf(1000L shl minOf(retries, 3), 8000L)
        retries++
        main.postDelayed({ if (!closed && socket == null) connect() }, delay)
    }

    private fun fail(reason: String) {
        busy = false
        status = reason
        val ended = onEnded
        shutdown()
        ended?.invoke(reason)
    }

    private fun receive(m: JsonObject) {
        when (m.text("t")) {
            "created", "joined", "resumed" -> welcome(m)
            "peer" -> peer(m)
            "msg" -> {
                val from = "p${m.getValue("from").jsonPrimitive.int}"
                val msg = NetCodec.decode(m.getValue("d").toString().toByteArray()) ?: return
                onMessage?.invoke(from, msg)
            }
            "closed" -> fail(
                when (m.text("reason")) {
                    "admin" -> "Das Spiel wurde vom Betreiber des Servers beendet."
                    "idle", "expired" -> "Das Spiel wurde wegen Inaktivität beendet."
                    "kicked" -> "Der Gastgeber hat dich entfernt."
                    "timeout" -> "Du warst zu lange ohne Verbindung."
                    else -> "Der Gastgeber hat das Spiel beendet."
                },
            )
            "error" -> {
                // errors while entering a room end the attempt; later ones do not concern the game
                val code = m.text("code")
                if (token == null || code == "no-room" || code == "bad-token") {
                    fail(if (code == "no-room" && token != null) "Das Spiel gibt es nicht mehr." else m.text("message").ifEmpty { "Fehler des Spielservers." })
                }
            }
        }
    }

    private fun welcome(m: JsonObject) {
        val resumed = m.text("t") == "resumed"
        val me = m.getValue("peer").jsonPrimitive.int
        token = m.text("token")
        roomCode = m.text("code")
        hosting = me == 0
        busy = false
        retries = 0
        status = if (hosting) "Raum offen. Warte auf Mitspieler …" else "Verbunden."

        val present = (m["peers"] as? JsonArray)?.jsonArray.orEmpty().map { it.jsonObject }
            .filter { it.getValue("id").jsonPrimitive.int != me }
        present.forEach { names["p${it.getValue("id").jsonPrimitive.int}"] = it.text("name") }
        val ids = present.map { "p${it.getValue("id").jsonPrimitive.int}" }

        if (!resumed) {
            // a client only talks to the host
            if (!hosting) add(HOST)
            sendMeta()
            return
        }
        onSelfPresence?.invoke(true)
        sendMeta()
        val relevant = if (hosting) ids else listOf(HOST)
        connected.toList().filter { it !in ids }.forEach { remove(it) }
        relevant.filter { it in ids }.forEach { endpoint ->
            if (endpoint !in connected) add(endpoint)
            val online = present.first { "p${it.getValue("id").jsonPrimitive.int}" == endpoint }["connected"]?.jsonPrimitive?.boolean ?: true
            if (online) onPresence?.invoke(endpoint, true)
        }
    }

    private fun peer(m: JsonObject) {
        val endpoint = "p${m.getValue("peer").jsonPrimitive.int}"
        if (!hosting && endpoint != HOST) return
        names[endpoint] = m.text("name")
        when (m.text("event")) {
            "join" -> if (acceptIncoming()) add(endpoint) else sendRaw(buildJsonObject { put("t", "kick"); put("peer", id(endpoint)) })
            "away" -> onPresence?.invoke(endpoint, false)
            "back" -> {
                if (endpoint !in connected) add(endpoint)
                onPresence?.invoke(endpoint, true)
            }
            "left" -> remove(endpoint)
        }
    }

    private fun add(endpoint: String) {
        if (endpoint in connected) return
        connected.add(endpoint)
        onPeer?.invoke(endpoint, true)
    }

    private fun remove(endpoint: String) {
        if (connected.remove(endpoint)) onPeer?.invoke(endpoint, false)
    }

    private fun id(endpoint: String) = endpoint.removePrefix("p").toInt()

    private fun JsonObject.text(key: String) = (this[key] as? JsonPrimitive)?.content.orEmpty()

    private fun sendRaw(m: JsonElement) {
        if (token != null) socket?.send(m.toString())
    }

    override fun send(msg: NetMessage, targets: List<String>) {
        val to = targets.filter { it in connected }
        if (to.isEmpty()) return
        val payload = Json.parseToJsonElement(NetCodec.encode(msg).decodeToString())
        sendRaw(
            buildJsonObject {
                put("t", "send")
                put("to", JsonArray(to.map { JsonPrimitive(id(it)) }))
                put("d", payload)
            },
        )
    }

    override fun publish(status: String, info: String) {
        if (lastMeta == status to info) return
        lastMeta = status to info
        sendMeta()
    }

    private fun sendMeta() {
        if (!hosting) return
        sendRaw(
            buildJsonObject {
                put("t", "meta")
                put("locked", locked)
                lastMeta?.let { put("status", it.first); put("info", it.second) }
            },
        )
    }

    override fun disconnect(endpoint: String) {
        sendRaw(buildJsonObject { put("t", "kick"); put("peer", id(endpoint)) })
        connected.remove(endpoint)
    }

    override fun shutdown() {
        super.shutdown()
        // leaving frees the seat at once; for the host it closes the room
        sendRaw(buildJsonObject { put("t", "leave") })
        closed = true
        main.removeCallbacksAndMessages(null)
        socket?.close(1000, null)
        socket = null
        token = null
        busy = false
        connected.clear()
    }
}
