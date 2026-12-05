package ch.rolfwalker.memory.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ch.rolfwalker.memory.data.Prefs
import ch.rolfwalker.memory.net.HubLink

private const val CODE_LENGTH = 6

@Composable
fun OnlineHubScreen() {
    var code by rememberSaveable { mutableStateOf("") }
    val nameOk = Prefs.playerName.isNotBlank()
    Column(Modifier.fillMaxSize()) {
        TopBar("Online spielen", { AppModel.go(Screen.MemoryMenu) })
        Page(maxWidth = 520.dp) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                T("📱 🌍 📱", 40.sp)
                Gap(6.dp)
                T("Spielt gemeinsam von überall: Eine Person eröffnet einen Raum und schickt den anderen den Code.", 15.sp, color = C.dim, align = TextAlign.Center)
            }
            Section("Dein Name") {
                NameField()
                if (!nameOk) Hint("Bitte gib zuerst deinen Namen ein.")
            }
            PrimaryButton("Raum eröffnen", { AppModel.hostOnline() }, Modifier.fillMaxWidth(), Icons.Filled.Public, enabled = nameOk)
            Section("Mit Code beitreten") {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.25f)).padding(14.dp), contentAlignment = Alignment.Center) {
                    BasicTextField(
                        code,
                        { new -> code = new.uppercase().filter { it.isLetterOrDigit() }.take(CODE_LENGTH) },
                        singleLine = true,
                        textStyle = TextStyle(color = C.text, fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 6.sp, textAlign = TextAlign.Center),
                        cursorBrush = SolidColor(C.accent),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                SecondaryButton("Spiel beitreten", { AppModel.joinOnline(code) }, Modifier.fillMaxWidth(), Icons.Filled.PersonAdd, enabled = nameOk && code.length == CODE_LENGTH)
            }
            Hint("Dafür braucht jedes Gerät Internet. Name, Spielzüge und bei Fotokarten die Fotos laufen über den Spielserver.")
        }
    }
}

/** The host's room code with a button to send it to others. */
@Composable
fun RoomCodeCard(link: HubLink) {
    val ctx = LocalContext.current
    val code = link.roomCode
    Section("Raumcode") {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            T(code ?: "…", 40.sp, FontWeight.Black, C.accent)
            SecondaryButton(
                "Code teilen",
                {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, "Spiel mit mir Memory! Öffne die App, wähle «Memory» → «Online spielen» und gib diesen Code ein: $code")
                    ctx.startActivity(Intent.createChooser(send, "Code teilen"))
                },
                Modifier.fillMaxWidth(), Icons.Filled.Share, enabled = code != null,
            )
        }
    }
}
