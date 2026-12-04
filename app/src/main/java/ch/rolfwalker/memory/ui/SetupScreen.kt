package ch.rolfwalker.memory.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ch.rolfwalker.memory.data.PhotoStore
import ch.rolfwalker.memory.data.Prefs
import ch.rolfwalker.memory.data.SavedGames
import ch.rolfwalker.memory.game.Decks
import ch.rolfwalker.memory.game.Difficulty
import ch.rolfwalker.memory.game.PlayerDraft
import ch.rolfwalker.memory.game.PlayerKind
import ch.rolfwalker.memory.game.computerNames
import ch.rolfwalker.memory.game.maxPairsFor

const val MAX_PLAYERS = 6

@Composable
fun LocalSetupScreen() {
    val players = AppModel.localPlayers
    val deck = Prefs.deckId
    val maxPairs = maxPairsFor(deck)
    val playable = maxPairs >= Decks.MIN_PAIRS && players.isNotEmpty()

    var replace by remember { mutableStateOf(false) }
    if (replace) {
        ReplaceDialog("Neues Spiel beginnen?", "Das angefangene Memory geht verloren.", { replace = false }) { AppModel.startLocal() }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("Neues Spiel", { AppModel.go(Screen.MemoryMenu) })
        TwoPane(Modifier.weight(1f), left = {
            Section("Spieler", trailing = { T("${players.size}/$MAX_PLAYERS", 13.sp, color = C.faint) }) {
                players.forEachIndexed { i, p ->
                    PlayerRow(
                        index = i, draft = p,
                        onChange = { d ->
                            players[i] = if (d.kind == PlayerKind.COMPUTER && p.kind != PlayerKind.COMPUTER) d.copy(name = nextComputerName(players.filterIndexed { j, _ -> j != i })) else d
                        },
                        onRemove = if (players.size > 1) ({ players.removeAt(i) }) else null,
                        editableKind = true,
                    )
                }
                if (players.size < MAX_PLAYERS) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryButton("Mensch", { players.add(PlayerDraft("Spieler ${players.size + 1}", PlayerKind.HUMAN)) }, Modifier.weight(1f), Icons.Filled.Add)
                        SecondaryButton("Computer", { players.add(PlayerDraft(nextComputerName(players), PlayerKind.COMPUTER)) }, Modifier.weight(1f), Icons.Filled.Add)
                    }
                }
                Hint(
                    when {
                        players.size == 1 && players[0].kind == PlayerKind.HUMAN -> "Solo: Finde alle Paare mit möglichst wenigen Zügen."
                        players.any { it.kind == PlayerKind.HUMAN } && players.count { it.kind == PlayerKind.HUMAN } > 1 -> "Ihr spielt abwechselnd am selben Gerät."
                        else -> "Wer ein Paar findet, ist nochmals am Zug."
                    },
                )
            }
        }, right = {
            PairsSection(deck, Prefs.pairs) { Prefs.savePairs(it) }
            DeckSection(deck) { Prefs.saveDeck(it) }
            Gap(4.dp)
        })
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
            PrimaryButton("Los geht's", { if (SavedGames.memory != null) replace = true else AppModel.startLocal() }, Modifier.width(360.dp), Icons.Filled.PlayArrow, enabled = playable)
        }
    }
}

fun nextComputerName(players: List<PlayerDraft>) = computerNames.firstOrNull { n -> players.none { it.name == n } } ?: "Computer"

@Composable
fun PlayerRow(index: Int, draft: PlayerDraft, onChange: (PlayerDraft) -> Unit, onRemove: (() -> Unit)?, editableKind: Boolean, badge: String? = null) {
    Column(Modifier.fillMaxWidth().panel(16.dp, Color.Black.copy(alpha = 0.18f)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Avatar(draft.name.ifBlank { "?" }, C.player(index), emoji = if (draft.kind == PlayerKind.COMPUTER) "🤖" else null)
            if (draft.kind == PlayerKind.HUMAN && editableKind) {
                BasicTextField(
                    draft.name, { onChange(draft.copy(name = it.take(20))) },
                    singleLine = true,
                    textStyle = TextStyle(color = C.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                    cursorBrush = SolidColor(C.accent),
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(C.panel).padding(horizontal = 12.dp, vertical = 10.dp),
                )
            } else {
                T(draft.name, 17.sp, FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
            }
            if (badge != null) T(badge, 12.sp, FontWeight.Bold, C.accent)
            if (onRemove != null) IconButton(onRemove, Modifier.size(36.dp)) { Icon(Icons.Filled.Close, "Entfernen", tint = C.dim) }
        }
        if (editableKind) {
            Segmented(listOf("Mensch", "Computer"), if (draft.kind == PlayerKind.COMPUTER) 1 else 0, {
                onChange(if (it == 1) draft.copy(kind = PlayerKind.COMPUTER, name = if (draft.kind == PlayerKind.COMPUTER) draft.name else "Robo") else draft.copy(kind = PlayerKind.HUMAN, name = if (draft.kind == PlayerKind.HUMAN) draft.name else "Spieler ${index + 1}"))
            })
        }
        if (draft.kind == PlayerKind.COMPUTER) {
            Segmented(Difficulty.entries.map { it.label }, draft.difficulty.ordinal, { onChange(draft.copy(difficulty = Difficulty.entries[it])) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeckSection(selected: String, onSelect: (String) -> Unit) {
    Section("Karten") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            DeckTile("📷", "Eigene Fotos", "${PhotoStore.ids.size} Fotos", selected == Decks.PHOTOS, 0xFFFFFFFF) { onSelect(Decks.PHOTOS) }
            Decks.all.forEach { d -> DeckTile(d.icon, d.title, null, selected == d.id, d.tint) { onSelect(d.id) } }
        }
        if (selected == Decks.PHOTOS && PhotoStore.ids.size < Decks.MIN_PAIRS) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                T("Für Fotokarten braucht es mindestens ${Decks.MIN_PAIRS} Fotos.", 14.sp, color = C.coral, modifier = Modifier.weight(1f))
                SecondaryButton("Fotos", { AppModel.openPhotos() }, icon = Icons.Filled.Add)
            }
        }
    }
}

@Composable
private fun DeckTile(icon: String, title: String, sub: String?, selected: Boolean, tint: Long, onClick: () -> Unit) {
    Column(
        Modifier
            .width(104.dp)
            .height(124.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) C.accent.copy(alpha = 0.18f) else C.panel)
            .border(2.dp, if (selected) C.accent else Color.Transparent, RoundedCornerShape(16.dp))
            .pressable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(Color(tint)), contentAlignment = Alignment.Center) { T(icon, 28.sp) }
        Gap(6.dp)
        T(title, 13.sp, FontWeight.SemiBold, if (selected) C.text else C.dim, align = TextAlign.Center, maxLines = 2)
        if (sub != null) T(sub, 11.sp, color = C.faint, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PairsSection(deckId: String, pairs: Int, onSelect: (Int) -> Unit) {
    val max = maxPairsFor(deckId)
    val options = (Decks.pairOptions.filter { it <= max } + listOfNotNull(max.takeIf { it >= Decks.MIN_PAIRS && it !in Decks.pairOptions })).sorted()
    val current = pairs.coerceAtMost(max)
    Section("Anzahl Karten", trailing = { T("$current Paare = ${current * 2} Karten", 13.sp, FontWeight.SemiBold, C.accent) }) {
        if (options.isEmpty()) {
            Hint("Wähle ein Kartenset.")
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { n ->
                    val on = n == current || (current !in options && n == options.last())
                    Box(
                        Modifier
                            .size(52.dp, 44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (on) C.accent else C.panel)
                            .pressable { onSelect(n) },
                        contentAlignment = Alignment.Center,
                    ) { T("$n", 17.sp, FontWeight.Bold, if (on) C.onAccent else C.text) }
                }
            }
        }
    }
}

@Composable
fun KindIcon(kind: PlayerKind) = Icon(if (kind == PlayerKind.COMPUTER) Icons.Filled.SmartToy else Icons.Filled.Person, null, tint = C.dim)
