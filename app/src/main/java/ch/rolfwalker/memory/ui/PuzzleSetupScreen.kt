package ch.rolfwalker.memory.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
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
import ch.rolfwalker.memory.data.Prefs
import ch.rolfwalker.memory.data.PuzzleStore
import ch.rolfwalker.memory.data.SavedGames
import ch.rolfwalker.memory.game.Puzzle
import ch.rolfwalker.memory.game.PuzzleState
import kotlinx.coroutines.launch

fun puzzleKey(size: Int, picture: Boolean) = "$size${if (picture) "p" else "n"}"

@Composable
fun PuzzleSetupScreen() {
    val size = Prefs.puzzleSize
    val picture = Prefs.puzzlePicture
    val image = Prefs.puzzleImage.takeIf { it in PuzzleStore.ids }
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, image, picture) {
        value = if (picture && image != null) PuzzleStore.load(image) else null
    }

    var replace by remember { mutableStateOf(false) }
    if (replace) {
        ReplaceDialog("Neues Puzzle beginnen?", "Das angefangene Puzzle geht verloren.", { replace = false }) { AppModel.startPuzzle() }
    }
    val saved = SavedGames.puzzle

    Column(Modifier.fillMaxSize()) {
        TopBar("Schiebepuzzle", { AppModel.go(Screen.Home) })
        TwoPane(Modifier.weight(1f), left = {
            if (saved != null) {
                ResumeCard(
                    if (saved.image == null) "🔢" else "🖼️",
                    "${saved.size} × ${saved.size} · ${if (saved.image == null) "Zahlen" else "Bild"}",
                    "${saved.moves} ${if (saved.moves == 1) "Zug" else "Züge"} · ${Puzzle.formatDuration(saved.elapsed)} Min.",
                ) { AppModel.resumePuzzle() }
            }
            SizeSection(size, picture)
            MotifSection(picture, image)
        }, right = {
            Section("Vorschau", trailing = { T("$size × $size = ${size * size - 1} Teile", 13.sp, FontWeight.SemiBold, C.accent) }) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    PuzzleBoard(
                        // solved arrangement: shows how the picture is cut
                        PuzzleState(size, List(size * size) { it }),
                        image = bitmap,
                        numbers = !picture || Prefs.puzzleNumbers,
                        modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1f),
                        showGap = true,
                    )
                }
                Hint("Teile antippen oder zur Lücke wischen. Auch ganze Reihen lassen sich auf einmal schieben.")
            }
            Gap(4.dp)
        })
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
            PrimaryButton(
                if (saved == null) "Los geht's" else "Neues Puzzle",
                { if (saved != null) replace = true else AppModel.startPuzzle() },
                Modifier.width(360.dp), Icons.Filled.PlayArrow, enabled = !picture || image != null,
            )
        }
    }
}

@Composable
private fun SizeSection(size: Int, picture: Boolean) {
    Section("Brettgrösse") {
        Segmented(Puzzle.sizes.map { "$it × $it" }, Puzzle.sizes.indexOf(size).coerceAtLeast(0), { Prefs.savePuzzleSize(Puzzle.sizes[it]) })
        val best = Prefs.puzzleBest(puzzleKey(size, picture))
        Hint(
            if (best == null) "Noch nicht gelöst."
            else "Bestwerte: ${best.first} Züge · ${Puzzle.formatDuration(best.second)} Min.",
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MotifSection(picture: Boolean, image: String?) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            importing = true
            failed = false
            scope.launch {
                val id = PuzzleStore.import(ctx, uri)
                importing = false
                if (id != null) Prefs.savePuzzleImage(id) else failed = true
            }
        }
    }

    Section("Motiv") {
        Segmented(listOf("Zahlen", "Eigenes Bild"), if (picture) 1 else 0, { Prefs.savePuzzlePicture(it == 1) })
        if (!picture) return@Section
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.size(88.dp).panel(14.dp, C.panelStrong).pressable(!importing) { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (importing) {
                    CircularProgressIndicator(Modifier.size(28.dp), color = C.accent)
                } else {
                    Icon(Icons.Filled.AddPhotoAlternate, null, tint = C.accent, modifier = Modifier.size(30.dp))
                    T("Bild wählen", 12.sp, FontWeight.SemiBold, align = TextAlign.Center)
                }
            }
            PuzzleStore.ids.forEach { id -> PictureTile(id, id == image) }
        }
        if (failed) T("Das Bild konnte nicht gelesen werden.", 14.sp, color = C.coral)
        if (image == null) Hint("Wähle ein Foto oder Bild aus deiner Mediathek. Es wird quadratisch zugeschnitten.")
        Row(verticalAlignment = Alignment.CenterVertically) {
            T("Zahlen als Hilfe anzeigen", 15.sp, modifier = Modifier.weight(1f))
            Switch(Prefs.puzzleNumbers, { Prefs.savePuzzleNumbers(it) })
        }
    }
}

@Composable
private fun PictureTile(id: String, selected: Boolean) {
    val img by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, id) { value = PuzzleStore.load(id, sample = 4) }
    Box(Modifier.size(88.dp)) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
                .background(C.panel)
                .pressable { Prefs.savePuzzleImage(id) }
                .border(3.dp, if (selected) C.accent else Color.Transparent, RoundedCornerShape(14.dp)),
        ) {
            img?.let { Image(it, null, Modifier.fillMaxSize().padding(if (selected) 3.dp else 0.dp).clip(RoundedCornerShape(11.dp)), contentScale = ContentScale.Crop) }
        }
        if (selected) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(4.dp).size(26.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)).pressable { PuzzleStore.delete(id) },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Close, "Bild entfernen", tint = Color.White, modifier = Modifier.size(16.dp)) }
        }
    }
}
