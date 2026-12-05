package ch.rolfwalker.memory.net

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.snapshots.SnapshotStateList

data class FoundHost(val id: String, val name: String)

/**
 * Connection between the host and the other devices of a game: Nearby ([NearbyLink]) or the internet
 * ([HubLink]). An "endpoint" names one other device. All callbacks are delivered on the main thread.
 */
abstract class GameLink {
    abstract val myName: String

    /** Endpoints that belong to the game (online: also those briefly without a connection). */
    abstract val connected: SnapshotStateList<String>
    protected abstract val statusState: MutableState<String>
    var status: String
        get() = statusState.value
        set(v) { statusState.value = v }

    var onMessage: ((String, NetMessage) -> Unit)? = null
    /** (endpoint, joined or gone for good) */
    var onPeer: ((String, Boolean) -> Unit)? = null
    /** Online only: an endpoint lost (false) or regained (true) its connection; its seat is kept. */
    var onPresence: ((String, Boolean) -> Unit)? = null
    /** Online only: this device lost (false) or regained (true) its connection. */
    var onSelfPresence: ((Boolean) -> Unit)? = null
    /** Online only: the game is over for this device, with the reason. */
    var onEnded: ((String) -> Unit)? = null
    /** Host: may this endpoint connect? */
    var acceptIncoming: () -> Boolean = { true }

    abstract fun nameOf(endpoint: String): String
    abstract fun startHosting()
    abstract fun stopHosting()
    abstract fun disconnect(endpoint: String)
    abstract fun send(msg: NetMessage, targets: List<String>)
    fun broadcast(msg: NetMessage) = send(msg, connected.toList())

    /** Host: tells the server what is going on (shown in its administration). */
    open fun publish(status: String, info: String) = Unit

    open fun shutdown() {
        onMessage = null
        onPeer = null
        onPresence = null
        onSelfPresence = null
        onEnded = null
    }
}
