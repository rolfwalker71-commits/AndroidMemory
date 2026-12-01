package ch.rolfwalker.memory.net

import android.Manifest
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy

data class FoundHost(val id: String, val name: String)

/** Runtime permissions Nearby Connections needs on this Android version. */
fun nearbyPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 33 -> arrayOf(
        Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_ADVERTISE,
        Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.NEARBY_WIFI_DEVICES,
    )
    Build.VERSION.SDK_INT >= 31 -> arrayOf(
        Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_ADVERTISE,
        Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.ACCESS_FINE_LOCATION,
    )
    else -> arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
}

/**
 * Google Nearby Connections (Bluetooth + WLAN, no server, star topology: one host, up to 5 clients).
 * All callbacks are delivered on the main thread.
 */
class NearbyLink(context: Context, displayName: String) {
    companion object {
        const val SERVICE_ID = "ch.rolfwalker.memory.game"
        const val MAX_CLIENTS = 5
        private val STRATEGY = Strategy.P2P_STAR
    }

    private val client = Nearby.getConnectionsClient(context.applicationContext)
    private val main = Handler(Looper.getMainLooper())
    val myName: String = displayName.take(20).ifBlank { Build.MODEL }

    val connected = mutableStateListOf<String>()
    val foundHosts = mutableStateListOf<FoundHost>()
    var joining by mutableStateOf<String?>(null)
    var status by mutableStateOf("")
    private val names = mutableMapOf<String, String>()

    var onMessage: ((String, NetMessage) -> Unit)? = null
    /** (endpointId, connected) */
    var onPeer: ((String, Boolean) -> Unit)? = null
    /** Host: may this endpoint connect? */
    var acceptIncoming: () -> Boolean = { true }

    fun nameOf(endpoint: String) = names[endpoint] ?: "Mitspieler"

    private val payloads = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            val bytes = payload.asBytes() ?: return
            val msg = NetCodec.decode(bytes) ?: return
            main.post { onMessage?.invoke(endpointId, msg) }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) = Unit
    }

    private val lifecycle = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            if (info.isIncomingConnection && (connected.size >= MAX_CLIENTS || !acceptIncoming())) {
                client.rejectConnection(endpointId)
                return
            }
            names[endpointId] = info.endpointName
            client.acceptConnection(endpointId, payloads)
        }

        override fun onConnectionResult(endpointId: String, resolution: ConnectionResolution) {
            main.post {
                joining = null
                if (resolution.status.isSuccess) {
                    if (endpointId !in connected) connected.add(endpointId)
                    onPeer?.invoke(endpointId, true)
                } else {
                    status = "Verbindung fehlgeschlagen. Bitte nochmals versuchen."
                }
            }
        }

        override fun onDisconnected(endpointId: String) {
            main.post {
                connected.remove(endpointId)
                onPeer?.invoke(endpointId, false)
            }
        }
    }

    fun startHosting() {
        client.startAdvertising(myName, SERVICE_ID, lifecycle, AdvertisingOptions.Builder().setStrategy(STRATEGY).build())
            .addOnSuccessListener { status = "Sichtbar als «$myName». Warte auf Mitspieler …" }
            .addOnFailureListener { status = "Gastgeben nicht möglich: ${it.localizedMessage}" }
    }

    fun stopHosting() = client.stopAdvertising()

    fun startBrowsing() {
        foundHosts.clear()
        client.startDiscovery(SERVICE_ID, object : EndpointDiscoveryCallback() {
            override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
                main.post { if (foundHosts.none { it.id == endpointId }) foundHosts.add(FoundHost(endpointId, info.endpointName)) }
            }

            override fun onEndpointLost(endpointId: String) {
                main.post { foundHosts.removeAll { it.id == endpointId } }
            }
        }, DiscoveryOptions.Builder().setStrategy(STRATEGY).build())
            .addOnSuccessListener { status = "Suche Spiele in der Nähe …" }
            .addOnFailureListener { status = "Suche nicht möglich: ${it.localizedMessage}" }
    }

    fun stopBrowsing() = client.stopDiscovery()

    fun join(host: FoundHost) {
        joining = host.id
        status = "Verbinde mit ${host.name} …"
        names[host.id] = host.name
        client.requestConnection(myName, host.id, lifecycle)
            .addOnFailureListener {
                joining = null
                status = "Verbindung fehlgeschlagen: ${it.localizedMessage}"
            }
    }

    fun disconnect(endpoint: String) {
        client.disconnectFromEndpoint(endpoint)
        connected.remove(endpoint)
    }

    fun shutdown() {
        client.stopAdvertising()
        client.stopDiscovery()
        client.stopAllEndpoints()
        connected.clear()
        foundHosts.clear()
        joining = null
        onMessage = null
        onPeer = null
    }

    fun send(msg: NetMessage, targets: List<String>) {
        val t = targets.filter { it in connected }
        if (t.isEmpty()) return
        client.sendPayload(t, Payload.fromBytes(NetCodec.encode(msg)))
    }

    fun broadcast(msg: NetMessage) = send(msg, connected.toList())
}
