package ch.rolfwalker.memory.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ch.rolfwalker.memory.data.Prefs
import ch.rolfwalker.memory.update.Updater
import kotlinx.coroutines.launch

@Composable
fun NameField(modifier: Modifier = Modifier) {
    BasicTextField(
        Prefs.playerName, { Prefs.saveName(it) },
        singleLine = true,
        textStyle = TextStyle(color = C.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
        cursorBrush = SolidColor(C.accent),
        decorationBox = { inner ->
            if (Prefs.playerName.isEmpty()) T("Dein Name", 17.sp, color = C.faint)
            inner()
        },
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.panel).padding(horizontal = 14.dp, vertical = 13.dp),
    )
}

@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        TopBar("Einstellungen", { AppModel.go(Screen.Home) })
        Page {
            Section("Dein Name") {
                NameField()
                Hint("Wird im Spiel und bei Spielen in der Nähe angezeigt.")
            }
            Section("Tempo") {
                val keys = listOf("slow", "normal", "fast")
                Segmented(listOf("Gemütlich", "Normal", "Schnell"), keys.indexOf(Prefs.pace).coerceAtLeast(0), { Prefs.savePace(keys[it]) })
                Hint("Wie lange aufgedeckte Karten sichtbar bleiben und wie schnell der Computer spielt.")
            }
            Section("Vibration") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    T("Bei Paaren und Fehlversuchen vibrieren", 15.sp, modifier = Modifier.weight(1f))
                    Switch(Prefs.haptics, { Prefs.saveHaptics(it) }, colors = SwitchDefaults.colors(checkedTrackColor = C.accent, checkedThumbColor = C.onAccent))
                }
            }
            Section("App-Update", trailing = { T(Updater.currentVersion, 13.sp, color = C.faint) }) {
                when (val st = Updater.state) {
                    Updater.State.Idle, Updater.State.UpToDate -> {
                        T(if (st == Updater.State.UpToDate) "Memory ist auf dem neuesten Stand." else "Neue Versionen werden von GitHub geladen.", 15.sp, color = C.dim)
                        SecondaryButton("Nach Updates suchen", { scope.launch { Updater.check(force = true) } }, Modifier.fillMaxWidth(), Icons.Filled.Refresh)
                    }
                    Updater.State.Checking -> {
                        T("Suche nach Updates …", 15.sp, color = C.dim)
                        LinearProgressIndicator(Modifier.fillMaxWidth(), color = C.accent)
                    }
                    is Updater.State.Available -> {
                        T("${st.release.name} ist verfügbar.", 15.sp, FontWeight.SemiBold)
                        if (st.release.notes.isNotBlank()) T(st.release.notes.take(400), 13.sp, color = C.dim)
                        if (Updater.canInstall(ctx)) {
                            PrimaryButton("Herunterladen und installieren", { scope.launch { Updater.downloadAndInstall(ctx, st.release) } }, Modifier.fillMaxWidth(), Icons.Filled.SystemUpdate)
                        } else {
                            Hint("Erlaube Memory einmalig, Apps zu installieren, und tippe danach nochmals hier.")
                            SecondaryButton("Installieren erlauben", { Updater.openInstallPermission(ctx) }, Modifier.fillMaxWidth())
                            SecondaryButton("Erneut prüfen", { scope.launch { Updater.check(force = true) } }, Modifier.fillMaxWidth(), Icons.Filled.Refresh)
                        }
                    }
                    is Updater.State.Downloading -> {
                        T("Lade ${st.release.name} … ${(st.progress * 100).toInt()} %", 15.sp, color = C.dim)
                        LinearProgressIndicator({ st.progress }, Modifier.fillMaxWidth(), color = C.accent)
                    }
                    is Updater.State.Installing -> T("Installation läuft – bitte bestätigen.", 15.sp, color = C.dim)
                    is Updater.State.Failed -> {
                        T(st.message, 14.sp, color = C.coral)
                        SecondaryButton("Erneut versuchen", { scope.launch { Updater.check(force = true) } }, Modifier.fillMaxWidth(), Icons.Filled.Refresh)
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                T("Memory ${Updater.currentVersion}", 13.sp, color = C.faint)
                T("Kartenmotive: Emoji · Spiele in der Nähe: Google Nearby", 12.sp, color = C.faint)
            }
        }
    }
}
