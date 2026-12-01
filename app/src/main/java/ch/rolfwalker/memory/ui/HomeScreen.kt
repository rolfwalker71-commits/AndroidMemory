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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WifiTethering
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
import ch.rolfwalker.memory.data.PhotoStore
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
            T("Finde alle Paare – allein, zu zweit oder mit der ganzen Familie.", 15.sp, color = C.dim, align = TextAlign.Center)
            Gap(10.dp)
            Column(
                Modifier.fillMaxWidth().graphicsLayer { alpha = appear.value; translationY = (1 - appear.value) * 40f },
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PrimaryButton("Spielen", { AppModel.ensureLocalPlayers(); AppModel.go(Screen.LocalSetup) }, Modifier.fillMaxWidth(), Icons.Filled.PlayArrow)
                SecondaryButton("Spiel in der Nähe", { AppModel.go(Screen.NetHub) }, Modifier.fillMaxWidth(), Icons.Filled.WifiTethering)
                Hint("«Spielen»: an diesem Gerät, gegen den Computer oder abwechselnd mit anderen. «Spiel in der Nähe»: mehrere Handys und Tablets über WLAN und Bluetooth verbinden.", Modifier.padding(horizontal = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SecondaryButton("Meine Fotos", { AppModel.openPhotos() }, Modifier.weight(1f), Icons.Filled.PhotoLibrary)
                    Box(Modifier.weight(1f)) {
                        SecondaryButton("Einstellungen", { AppModel.go(Screen.Settings) }, Modifier.fillMaxWidth(), Icons.Filled.Settings)
                        if (Updater.available != null) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(12.dp).clip(CircleShape).background(C.coral))
                    }
                }
            }
            Gap(6.dp)
            T("${PhotoStore.ids.size} eigene Fotos · 11 Kartensets", 12.sp, color = C.faint)
        }
    }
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
