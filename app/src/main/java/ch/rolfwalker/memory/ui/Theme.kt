package ch.rolfwalker.memory.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object C {
    val bgTop = Color(0xFF2B1D72)
    val bgBottom = Color(0xFF110C30)
    val panel = Color.White.copy(alpha = 0.08f)
    val panelStrong = Color.White.copy(alpha = 0.14f)
    val line = Color.White.copy(alpha = 0.14f)
    val text = Color.White
    val dim = Color.White.copy(alpha = 0.68f)
    val faint = Color.White.copy(alpha = 0.42f)
    val accent = Color(0xFFFFC53D)
    val onAccent = Color(0xFF2A1A00)
    val coral = Color(0xFFFF6B6B)
    val mint = Color(0xFF2ED3A0)
    val backA = Color(0xFF6C4BFF)
    val backB = Color(0xFFB04FE0)

    val players = listOf(
        Color(0xFFFF6B6B), Color(0xFF4CC9F0), Color(0xFFFFC53D),
        Color(0xFF2ED3A0), Color(0xFFB79CFF), Color(0xFFFF8FCB),
    )

    fun player(i: Int) = players[((i % players.size) + players.size) % players.size]
}

@Composable
fun MemoryTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = C.accent, onPrimary = C.onAccent,
            secondary = C.mint, background = C.bgBottom, surface = Color(0xFF221A55),
            surfaceContainerHigh = Color(0xFF2A2163), onSurface = Color.White, onSurfaceVariant = C.dim,
        ),
        content = content,
    )
}

/** Deep indigo gradient with a few soft color spots. */
@Composable
fun AppBackground(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(C.bgTop, C.bgBottom)))) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension
            drawCircle(Brush.radialGradient(listOf(C.backB.copy(alpha = 0.35f), Color.Transparent), Offset(size.width * 0.1f, size.height * 0.08f), r * 0.6f), r * 0.6f, Offset(size.width * 0.1f, size.height * 0.08f))
            drawCircle(Brush.radialGradient(listOf(Color(0xFF4CC9F0).copy(alpha = 0.18f), Color.Transparent), Offset(size.width * 0.95f, size.height * 0.55f), r * 0.7f), r * 0.7f, Offset(size.width * 0.95f, size.height * 0.55f))
            drawCircle(Brush.radialGradient(listOf(C.coral.copy(alpha = 0.16f), Color.Transparent), Offset(size.width * 0.2f, size.height * 0.98f), r * 0.6f), r * 0.6f, Offset(size.width * 0.2f, size.height * 0.98f))
        }
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), content = content)
    }
}

@Composable
fun T(
    text: String,
    size: TextUnit = 16.sp,
    weight: FontWeight = FontWeight.Normal,
    color: Color = C.text,
    modifier: Modifier = Modifier,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) = Text(text, modifier, color = color, fontSize = size, fontWeight = weight, textAlign = align, maxLines = maxLines, overflow = TextOverflow.Ellipsis)

fun Modifier.panel(radius: Dp = 20.dp, color: Color = C.panel) =
    clip(RoundedCornerShape(radius)).background(color).border(BorderStroke(1.dp, C.line), RoundedCornerShape(radius))

/** Pressable with a small scale-down while pressed. */
@Composable
fun Modifier.pressable(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.96f else 1f, label = "press")
    return scale(s).clickable(source, null, enabled = enabled, onClick = onClick)
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    Row(
        modifier
            .height(56.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(if (enabled) C.accent else C.panelStrong)
            .pressable(enabled, onClick)
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (enabled) C.onAccent else C.faint, modifier = Modifier.size(22.dp))
            Spacer(Modifier.size(10.dp))
        }
        T(text, 18.sp, FontWeight.Bold, if (enabled) C.onAccent else C.faint, maxLines = 1)
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    Row(
        modifier
            .height(52.dp)
            .panel(26.dp, C.panelStrong)
            .pressable(enabled, onClick)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (enabled) C.text else C.faint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.size(8.dp))
        }
        T(text, 16.sp, FontWeight.SemiBold, if (enabled) C.text else C.faint, maxLines = 1)
    }
}

@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück", tint = C.text) }
        } else {
            Spacer(Modifier.size(12.dp))
        }
        T(title, 22.sp, FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 4.dp), maxLines = 1)
        actions()
    }
}

/** Scrollable page column, centered and limited in width (tablets). */
@Composable
fun Page(modifier: Modifier = Modifier, maxWidth: Dp = 720.dp, content: @Composable ColumnScope.() -> Unit) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = maxWidth).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}

/** Two scrollable columns side by side on wide screens (tablets, landscape), one column otherwise. */
@Composable
fun TwoPane(modifier: Modifier = Modifier, left: @Composable ColumnScope.() -> Unit, right: @Composable ColumnScope.() -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxWidth()) {
        if (maxWidth >= 840.dp) {
            Row(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                Page(Modifier.weight(1f), maxWidth = 600.dp, content = left)
                Page(Modifier.weight(1f), maxWidth = 600.dp, content = right)
            }
        } else {
            Page {
                left()
                right()
            }
        }
    }
}

@Composable
fun Section(title: String, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().panel().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T(title.uppercase(), 13.sp, FontWeight.Bold, C.dim, Modifier.weight(1f))
            trailing()
        }
        content()
    }
}

/** Pill-shaped option of a segmented choice. */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.22f)).padding(3.dp)) {
        options.forEachIndexed { i, o ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (on) C.accent else Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(vertical = 9.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) { T(o, 14.sp, FontWeight.SemiBold, if (on) C.onAccent else C.dim, maxLines = 1) }
        }
    }
}

@Composable
fun Avatar(label: String, color: Color, size: Dp = 36.dp, emoji: String? = null) {
    Box(Modifier.size(size).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        T(emoji ?: label.take(1).uppercase(), (size.value * 0.46f).sp, FontWeight.Black, Color(0xFF1A1240))
    }
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) = T(text, 13.sp, color = C.faint, modifier = modifier)

@Composable
fun Gap(h: Dp) = Spacer(Modifier.height(h))
