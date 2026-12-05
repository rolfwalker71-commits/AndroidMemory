package ch.rolfwalker.memory.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ch.rolfwalker.memory.data.SavedGames
import ch.rolfwalker.memory.game.deckIcon
import ch.rolfwalker.memory.game.deckTitle
import ch.rolfwalker.memory.update.Updater

@Composable
fun HomeScreen() {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow)) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 460.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Logo(Modifier.graphicsLayer { alpha = appear.value; scaleX = 0.7f + 0.3f * appear.value; scaleY = scaleX })
            T("MEMORY", 46.sp, FontWeight.Black, letterSpacing = 6f, modifier = Modifier.graphicsLayer { alpha = appear.value })
            T("Was möchtest du spielen?", 16.sp, color = C.dim, align = TextAlign.Center)
            Gap(6.dp)
            Row(
                Modifier.fillMaxWidth().graphicsLayer { alpha = appear.value; translationY = (1 - appear.value) * 40f },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GameTile("🃏", "Memory", "Paare finden", SavedGames.memory != null, Modifier.weight(1f)) { AppModel.go(Screen.MemoryMenu) }
                GameTile("🧩", "Schiebepuzzle", "Zahlen oder Bild", SavedGames.puzzle != null, Modifier.weight(1f)) { AppModel.go(Screen.PuzzleSetup) }
            }
            Gap(6.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SecondaryButton("Meine Fotos", { AppModel.openPhotos() }, Modifier.weight(1f), Icons.Filled.PhotoLibrary)
                Box(Modifier.weight(1f)) {
                    SecondaryButton("Einstellungen", { AppModel.go(Screen.Settings) }, Modifier.fillMaxWidth(), Icons.Filled.Settings)
                    if (Updater.available != null) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(12.dp).clip(CircleShape).background(C.coral))
                }
            }
        }
    }
}

@Composable
private fun GameTile(icon: String, title: String, sub: String, started: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.height(172.dp).panel(24.dp, C.panelStrong).pressable(onClick = onClick).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        T(icon, 48.sp)
        Gap(8.dp)
        T(title, 17.sp, FontWeight.Bold, maxLines = 1)
        T(sub, 13.sp, color = C.dim, maxLines = 1)
        Gap(8.dp)
        // keeps its height so both tiles line up
        T(if (started) "● angefangen" else " ", 12.sp, FontWeight.Bold, C.accent, maxLines = 1)
    }
}

@Composable
fun MemoryMenuScreen() {
    val saved = SavedGames.memory
    Column(Modifier.fillMaxSize()) {
        TopBar("Memory", { AppModel.go(Screen.Home) })
        Page(Modifier.weight(1f), maxWidth = 460.dp) {
            if (saved != null) {
                ResumeCard(
                    deckIcon(saved.deckId),
                    "${deckTitle(saved.deckId)} · ${saved.pairsFound} von ${saved.pairsTotal} Paaren",
                    saved.players.joinToString(" · ") { "${it.name} ${it.score}" },
                ) { AppModel.resumeMemory() }
            }
            val newGame = { AppModel.ensureLocalPlayers(); AppModel.go(Screen.LocalSetup) }
            if (saved == null) PrimaryButton("Neues Spiel", newGame, Modifier.fillMaxWidth(), Icons.Filled.PlayArrow)
            else SecondaryButton("Neues Spiel", newGame, Modifier.fillMaxWidth(), Icons.Filled.Add)
            SecondaryButton("Spiel in der Nähe", { AppModel.go(Screen.NetHub) }, Modifier.fillMaxWidth(), Icons.Filled.WifiTethering)
            SecondaryButton("Online spielen", { AppModel.go(Screen.OnlineHub) }, Modifier.fillMaxWidth(), Icons.Filled.Public)
            Hint("«Neues Spiel»: an diesem Gerät, gegen den Computer oder abwechselnd mit anderen. «Spiel in der Nähe»: mehrere Handys und Tablets über WLAN und Bluetooth verbinden. «Online spielen»: von überall über das Internet.", Modifier.padding(horizontal = 8.dp))
        }
    }
}

/** An unfinished game with the button to continue it. */
@Composable
fun ResumeCard(icon: String, title: String, details: String, onResume: () -> Unit) {
    Section("Angefangenes Spiel") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            T(icon, 32.sp)
            Column(Modifier.weight(1f)) {
                T(title, 16.sp, FontWeight.SemiBold, maxLines = 2)
                T(details, 13.sp, color = C.dim, maxLines = 2)
            }
        }
        PrimaryButton("Weiterspielen", onResume, Modifier.fillMaxWidth(), Icons.Filled.PlayArrow)
    }
}

/** Confirms an action that throws away a started game. */
@Composable
fun ReplaceDialog(title: String, text: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton({ onDismiss(); onConfirm() }) { Text("Neu beginnen", color = C.coral) } },
        dismissButton = { TextButton(onDismiss) { Text("Abbrechen") } },
    )
}

/** Two overlapping cards, the front one showing a star. */
@Composable
fun Logo(modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "logo")
    val tilt by t.animateFloat(-4f, 4f, infiniteRepeatable(tween(2400), RepeatMode.Reverse), label = "tilt")
    Box(modifier.size(130.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.graphicsLayer { rotationZ = -14f + tilt; translationX = -24.dp.toPx() }) { CardBack(Modifier.size(70.dp, 92.dp)) }
        Box(Modifier.graphicsLayer { rotationZ = 10f - tilt; translationX = 22.dp.toPx() }) {
            CardFace(Modifier.size(70.dp, 92.dp), "e:⭐", 0xFFFFF4D6, glyphScale = 0.5f)
        }
    }
}

@Composable
private fun T(text: String, size: androidx.compose.ui.unit.TextUnit, weight: FontWeight, letterSpacing: Float, modifier: Modifier) =
    androidx.compose.material3.Text(text, modifier, color = C.text, fontSize = size, fontWeight = weight, letterSpacing = letterSpacing.sp)
