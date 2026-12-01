package ch.rolfwalker.memory.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ch.rolfwalker.memory.data.PhotoStore
import ch.rolfwalker.memory.game.Decks
import kotlinx.coroutines.launch

@Composable
fun PhotosScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var confirmAll by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(60)) { uris ->
        if (uris.isNotEmpty()) {
            importing = true
            scope.launch {
                val n = PhotoStore.import(ctx, uris)
                importing = false
                message = if (n == uris.size) null else "${uris.size - n} Bilder konnten nicht gelesen werden."
            }
        }
    }
    val pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    Column(Modifier.fillMaxSize()) {
        TopBar("Meine Fotos", { AppModel.closePhotos() }) {
            if (PhotoStore.ids.isNotEmpty()) {
                TextButton({ editing = !editing }) { Text(if (editing) "Fertig" else "Bearbeiten", color = C.accent) }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            if (PhotoStore.ids.isEmpty()) {
                Column(Modifier.padding(32.dp).width(420.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Gap(40.dp)
                    T("🖼️", 64.sp)
                    T("Deine eigenen Memory-Karten", 20.sp, FontWeight.Bold, align = TextAlign.Center)
                    T(
                        "Wähle Fotos aus deiner Mediathek – Familie, Ferien, Haustiere. Jedes Foto wird zu einem Kartenpaar. " +
                            "Du brauchst mindestens ${Decks.MIN_PAIRS} Fotos, für das grösste Spielfeld 24.",
                        15.sp, color = C.dim, align = TextAlign.Center,
                    )
                }
            } else {
                LazyVerticalGrid(
                    GridCells.Adaptive(104.dp),
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(PhotoStore.ids, key = { it }) { id -> PhotoTile(id, editing) { PhotoStore.delete(id) } }
                }
            }
            if (importing) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = C.accent)
                        Gap(12.dp)
                        T("Fotos werden vorbereitet …", 15.sp)
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            message?.let { T(it, 13.sp, color = C.coral) }
            if (editing && PhotoStore.ids.isNotEmpty()) {
                SecondaryButton("Alle Fotos löschen", { confirmAll = true }, Modifier.width(360.dp), Icons.Filled.Close)
            } else {
                PrimaryButton("Fotos hinzufügen", pick, Modifier.width(360.dp), Icons.Filled.AddPhotoAlternate, enabled = !importing)
            }
            Hint("${PhotoStore.ids.size} Fotos · werden quadratisch zugeschnitten und nur in dieser App gespeichert", Modifier.padding(top = 2.dp))
        }
    }

    if (confirmAll) {
        AlertDialog(
            onDismissRequest = { confirmAll = false },
            title = { Text("Alle Fotos löschen?") },
            text = { Text("Die ${PhotoStore.ids.size} Fotokarten werden aus der App entfernt. Die Originale in deiner Mediathek bleiben erhalten.") },
            confirmButton = { TextButton({ PhotoStore.deleteAll(); confirmAll = false; editing = false }) { Text("Löschen", color = C.coral) } },
            dismissButton = { TextButton({ confirmAll = false }) { Text("Abbrechen") } },
        )
    }
}

@Composable
private fun PhotoTile(id: String, editing: Boolean, onDelete: () -> Unit) {
    val img by produceState(PhotoStore.cached(id), id) { value = PhotoStore.load(id) }
    Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
        val b = img
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)).background(C.panel)) {
            if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        if (editing) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(4.dp).size(30.dp).clip(CircleShape).background(C.coral).pressable(onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Close, "Löschen", tint = Color.White, modifier = Modifier.size(18.dp)) }
        }
    }
}
