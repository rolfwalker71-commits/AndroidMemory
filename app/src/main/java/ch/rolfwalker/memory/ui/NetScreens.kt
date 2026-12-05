package ch.rolfwalker.memory.ui

import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import ch.rolfwalker.memory.data.Prefs
import ch.rolfwalker.memory.game.ClientSession
import ch.rolfwalker.memory.game.Decks
import ch.rolfwalker.memory.game.HostSession
import ch.rolfwalker.memory.game.PlayerKind
import ch.rolfwalker.memory.net.HubLink
import ch.rolfwalker.memory.net.NearbyLink
import ch.rolfwalker.memory.net.nearbyPermissions

/** Requests the Nearby permissions, then runs [onGranted]. */
@Composable
fun NearbyPermissionGate(onGranted: () -> Unit, onDenied: () -> Unit) {
    val ctx = LocalContext.current
    val perms = remember { nearbyPermissions() }
    var denied by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) onGranted() else denied = true
    }
    LaunchedEffect(Unit) {
        if (perms.all { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }) onGranted()
        else launcher.launch(perms)
    }
    if (denied) {
        AlertDialog(
            onDismissRequest = onDenied,
            title = { Text("Berechtigung nötig") },
            text = { Text("Für Spiele in der Nähe braucht Memory Zugriff auf «Geräte in der Nähe» (Bluetooth und WLAN). Du kannst die Berechtigung in den Android-Einstellungen der App erteilen.") },
            confirmButton = { TextButton(onDenied) { Text("OK") } },
        )
    }
}

@Composable
fun NetHubScreen() {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val nameOk = Prefs.playerName.isNotBlank()
    Column(Modifier.fillMaxSize()) {
        TopBar("Spiel in der Nähe", { AppModel.go(Screen.MemoryMenu) })
        Page(maxWidth = 520.dp) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                T("📱 ↔ 📱", 40.sp)
                Gap(6.dp)
                T(
                    "Mehrere Geräte spielen gemeinsam ein Spiel – jeder auf seinem eigenen Handy oder Tablet. " +
                        "Die Verbindung läuft direkt über Bluetooth und WLAN, Internet braucht es keines.",
                    15.sp, color = C.dim, align = TextAlign.Center,
                )
            }
            Section("Dein Name") {
                NameField()
                if (!nameOk) Hint("Bitte gib zuerst deinen Namen ein.")
            }
            PrimaryButton("Spiel eröffnen", { pending = { AppModel.host(ctx) } }, Modifier.fillMaxWidth(), Icons.Filled.WifiTethering, enabled = nameOk)
            Hint("Du bist Gastgeber: Du wählst die Karten und startest das Spiel. Bis zu 5 Geräte können beitreten, Computergegner sind möglich.")
            SecondaryButton("Spiel beitreten", { pending = { AppModel.join(ctx) } }, Modifier.fillMaxWidth(), Icons.Filled.PersonAdd, enabled = nameOk)
            Hint("Sucht nach Spielen in der Nähe, die jemand eröffnet hat. Alle Geräte brauchen diese App.")
        }
    }
    pending?.let { action -> NearbyPermissionGate(onGranted = { pending = null; action() }, onDenied = { pending = null }) }
}

@Composable
private fun LeaveDialog(text: String, onLeave: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Verlassen?") },
        text = { Text(text) },
        confirmButton = { TextButton(onLeave) { Text("Verlassen", color = C.coral) } },
        dismissButton = { TextButton(onDismiss) { Text("Bleiben") } },
    )
}

// ---------------------------------------------------------------- host

@Composable
fun HostScreen(host: HostSession) {
    val online = host.link as? HubLink
    host.ended?.let { EndedDialog(it) }
    if (host.inGame) {
        GameScreen(
            host,
            exitQuestion = "Spiel für alle beenden?",
            onExit = { AppModel.endSession(AppModel.netMenu) },
            onLobby = { host.backToLobby() },
        )
        return
    }
    var leave by rememberSaveable { mutableStateOf(false) }
    BackHandler { leave = true }
    // photo count may have changed in "Meine Fotos": refresh the clients' lobby
    LaunchedEffect(ch.rolfwalker.memory.data.PhotoStore.ids.size) { host.broadcastLobby() }
    val deckOk = Decks.MIN_PAIRS <= ch.rolfwalker.memory.game.maxPairsFor(host.deckId)

    Column(Modifier.fillMaxSize()) {
        TopBar("Lobby", { leave = true })
        TwoPane(Modifier.weight(1f), left = {
            if (online != null) RoomCodeCard(online)
            Row(Modifier.fillMaxWidth().panel(16.dp, C.mint.copy(alpha = 0.12f)).padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(22.dp), color = C.mint, strokeWidth = 2.5.dp)
                T(host.link.status.ifBlank { "Starte …" }, 14.sp, color = C.text, modifier = Modifier.weight(1f))
            }
            Section("Spieler", trailing = { T("${host.playerCount}/$MAX_PLAYERS", 13.sp, color = C.faint) }) {
                LobbyRow(0, host.link.myName, PlayerKind.HUMAN, "Gastgeber · du")
                host.members.forEachIndexed { i, m ->
                    LobbyRow(1 + i, m.name, PlayerKind.REMOTE, "verbunden", onRemove = { host.kick(m) })
                }
                host.computers.forEachIndexed { i, d ->
                    PlayerRow(1 + host.members.size + i, d, { host.setComputer(i, it) }, { host.removeComputer(i) }, editableKind = false)
                }
                if (host.playerCount < MAX_PLAYERS) SecondaryButton("Computer hinzufügen", { host.addComputer() }, Modifier.fillMaxWidth(), Icons.Filled.Add)
                if (host.members.isEmpty()) {
                    Hint(if (online != null) "Auf den anderen Geräten «Online spielen» wählen und den Code eingeben." else "Auf den anderen Geräten «Spiel in der Nähe» → «Spiel beitreten» wählen.")
                }
            }
        }, right = {
            PairsSection(host.deckId, host.pairs) { host.updatePairs(it) }
            DeckSection(host.deckId) { host.updateDeck(it) }
            if (host.deckId == Decks.PHOTOS) {
                Hint(
                    if (online != null) "Die Fotos werden beim Start über den Spielserver an die Mitspieler übertragen. Er speichert sie nicht."
                    else "Die Fotos werden beim Start an die Mitspieler übertragen.",
                )
            }
        })
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
            PrimaryButton(if (host.starting) "Starte …" else "Spiel starten", { host.start() }, Modifier.width(360.dp), Icons.Filled.PlayArrow, enabled = host.canStart && deckOk)
        }
    }
    if (leave) LeaveDialog("Die Lobby wird geschlossen und alle Mitspieler werden getrennt.", { leave = false; AppModel.endSession(AppModel.netMenu) }, { leave = false })
}

@Composable
private fun LobbyRow(index: Int, name: String, kind: PlayerKind, sub: String?, onRemove: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().panel(16.dp, Color.Black.copy(alpha = 0.18f)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Avatar(name, C.player(index), emoji = if (kind == PlayerKind.COMPUTER) "🤖" else null)
        Column(Modifier.weight(1f)) {
            T(name, 17.sp, FontWeight.SemiBold, maxLines = 1)
            if (sub != null) T(sub, 12.sp, color = C.faint, maxLines = 1)
        }
        if (onRemove != null) IconButton(onRemove, Modifier.size(36.dp)) { Icon(Icons.Filled.Close, "Entfernen", tint = C.dim) }
    }
}

// ---------------------------------------------------------------- client

@Composable
fun JoinScreen(client: ClientSession) {
    var leave by rememberSaveable { mutableStateOf(false) }
    val ended = client.ended
    val nearby = client.link as? NearbyLink

    if (client.state != null && ended == null) {
        GameScreen(client, exitQuestion = "Spiel verlassen?", onExit = { AppModel.endSession(AppModel.netMenu) })
    } else {
        BackHandler { if (client.connected) leave = true else AppModel.endSession(AppModel.netMenu) }
        Column(Modifier.fillMaxSize()) {
            TopBar(if (client.connected) "Lobby" else if (nearby != null) "Spiel beitreten" else "Online beitreten", { if (client.connected) leave = true else AppModel.endSession(AppModel.netMenu) })
            Page(maxWidth = 560.dp) {
                val lobby = client.lobby
                if (!client.connected) {
                    Row(Modifier.fillMaxWidth().panel(16.dp).padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(Modifier.size(22.dp), color = C.accent, strokeWidth = 2.5.dp)
                        T(client.link.status.ifBlank { if (nearby != null) "Suche Spiele in der Nähe …" else "Verbinde …" }, 14.sp, modifier = Modifier.weight(1f))
                    }
                    if (nearby != null && nearby.foundHosts.isEmpty()) {
                        Hint("Noch kein Spiel gefunden. Auf einem anderen Gerät «Spiel eröffnen» wählen – Bluetooth und WLAN müssen eingeschaltet sein.")
                    }
                    nearby?.foundHosts?.forEach { h ->
                        val busy = nearby.joining == h.id
                        Row(
                            Modifier.fillMaxWidth().panel(18.dp, C.panelStrong).pressable(enabled = nearby.joining == null) { nearby.join(h) }.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Avatar(h.name, C.accent)
                            Column(Modifier.weight(1f)) {
                                T(h.name, 17.sp, FontWeight.SemiBold, maxLines = 1)
                                T(if (busy) "Verbinde …" else "Tippen zum Beitreten", 12.sp, color = C.faint)
                            }
                            if (busy) CircularProgressIndicator(Modifier.size(22.dp), color = C.accent, strokeWidth = 2.5.dp)
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth().panel(16.dp, C.mint.copy(alpha = 0.12f)).padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(Modifier.size(22.dp), color = C.mint, strokeWidth = 2.5.dp)
                        T("Verbunden mit ${client.hostName ?: "Gastgeber"}. Warte, bis das Spiel startet …", 14.sp, modifier = Modifier.weight(1f))
                    }
                    if (lobby != null) {
                        Section("Spieler", trailing = { T("${lobby.players.size}/$MAX_PLAYERS", 13.sp, color = C.faint) }) {
                            lobby.players.forEachIndexed { i, p ->
                                val sub = when {
                                    i == 0 -> "Gastgeber"
                                    p.kind == PlayerKind.COMPUTER -> "Computer · ${p.difficulty ?: ""}"
                                    p.name == client.link.myName -> "du"
                                    else -> null
                                }
                                LobbyRow(i, p.name, p.kind, sub)
                            }
                        }
                        Section("Karten") {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(C.panelStrong), contentAlignment = Alignment.Center) { T(lobby.deckIcon, 28.sp) }
                                Column {
                                    T(lobby.deckTitle, 17.sp, FontWeight.SemiBold)
                                    T("${lobby.pairs} Paare · ${lobby.pairs * 2} Karten", 13.sp, color = C.dim)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (leave) LeaveDialog("Du verlässt die Lobby.", { leave = false; AppModel.endSession(AppModel.netMenu) }, { leave = false })
    }

    if (ended != null) EndedDialog(ended)
}

@Composable
private fun EndedDialog(text: String) {
    AlertDialog(
        onDismissRequest = { AppModel.endSession(AppModel.netMenu) },
        title = { Text("Spiel beendet") },
        text = { Text(text) },
        confirmButton = { TextButton({ AppModel.endSession(AppModel.netMenu) }) { Text("OK") } },
    )
}
