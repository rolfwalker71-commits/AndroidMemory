package ch.rolfwalker.memory.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ch.rolfwalker.memory.data.PhotoStore
import ch.rolfwalker.memory.data.Prefs
import ch.rolfwalker.memory.game.Decks
import ch.rolfwalker.memory.game.GameState
import ch.rolfwalker.memory.game.Phase
import ch.rolfwalker.memory.game.PlaySession
import ch.rolfwalker.memory.game.Player
import ch.rolfwalker.memory.game.PlayerKind
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.random.Random

private const val CARD_ASPECT = 0.78f // width / height

@Composable
fun GameScreen(
    session: PlaySession,
    /** Asked before leaving; null leaves at once. */
    exitQuestion: String?,
    onExit: () -> Unit,
    onLobby: (() -> Unit)? = null,
) {
    val s = session.state ?: return
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    val close = { if (exitQuestion == null) onExit() else confirmExit = true }
    BackHandler { if (s.phase == Phase.FINISHED) onExit() else close() }

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    // Haptic feedback for matches and misses
    LaunchedEffect(s.phase, s.seq) {
        if (!Prefs.haptics) return@LaunchedEffect
        when (s.phase) {
            Phase.SHOW_MATCH -> view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS)
            Phase.SHOW_MISS -> if (Build.VERSION.SDK_INT >= 30) view.performHapticFeedback(HapticFeedbackConstants.REJECT)
            else -> Unit
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight * 1.15f
        val sideW = if (maxWidth > 900.dp) 260.dp else 210.dp
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.width(sideW).fillMaxHeight().padding(start = 8.dp, top = 4.dp)) {
                    GameHeader(s, session, onClose = close)
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        s.players.forEachIndexed { i, p -> PlayerChip(p, i == s.current && s.phase != Phase.FINISHED, p.id == session.myPlayerId, Modifier.fillMaxWidth()) }
                    }
                }
                Board(s, session, Modifier.weight(1f).fillMaxHeight().padding(10.dp))
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                GameHeader(s, session, onClose = close)
                if (s.players.size <= 3) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        s.players.forEachIndexed { i, p -> PlayerChip(p, i == s.current && s.phase != Phase.FINISHED, p.id == session.myPlayerId, Modifier.weight(1f), compact = s.players.size >= 3) }
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        s.players.forEachIndexed { i, p -> PlayerChip(p, i == s.current && s.phase != Phase.FINISHED, p.id == session.myPlayerId, Modifier.width(150.dp)) }
                    }
                }
                Board(s, session, Modifier.weight(1f).fillMaxWidth().padding(10.dp))
            }
        }

        session.notice?.let { n ->
            Box(Modifier.align(Alignment.BottomCenter).padding(16.dp).panel(14.dp, Color(0xEE2A2163)).clickable { session.notice = null }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                T(n, 14.sp, FontWeight.SemiBold)
            }
        }

        AnimatedVisibility(s.phase == Phase.FINISHED, enter = fadeIn(tween(400)), exit = fadeOut()) {
            Results(s, session, onExit, onLobby)
        }
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text(exitQuestion.orEmpty()) },
            text = { Text("Der aktuelle Spielstand geht verloren.") },
            confirmButton = { TextButton({ confirmExit = false; onExit() }) { Text("Beenden", color = C.coral) } },
            dismissButton = { TextButton({ confirmExit = false }) { Text("Weiterspielen") } },
        )
    }
}

@Composable
private fun GameHeader(s: GameState, session: PlaySession, onClose: () -> Unit) {
    val p = s.currentPlayer
    val mine = session.myPlayerId != null && p.id == session.myPlayerId
    val status = when (s.phase) {
        Phase.FINISHED -> "Spiel beendet"
        Phase.SHOW_MATCH -> "${p.name} hat ein Paar gefunden!"
        Phase.SHOW_MISS -> if (session.canSkip) "Kein Paar – tippen zum Weitermachen" else "Kein Paar"
        Phase.PLAYING -> when {
            p.kind == PlayerKind.COMPUTER -> "${p.name} überlegt …"
            mine -> "Du bist am Zug!"
            session.myPlayerId != null -> "${p.name} ist am Zug"
            s.players.size == 1 -> "Finde alle Paare"
            else -> "${p.name} ist am Zug"
        }
    }
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClose) { Icon(Icons.Filled.Close, "Spiel beenden", tint = C.dim) }
        Column(Modifier.weight(1f)) {
            T(status, 17.sp, FontWeight.Bold, if (mine && s.phase == Phase.PLAYING) C.accent else C.text, maxLines = 1)
            T("Paare ${s.pairsFound} von ${s.pairsTotal}", 13.sp, color = C.dim, maxLines = 1)
        }
    }
}

@Composable
private fun PlayerChip(p: Player, active: Boolean, me: Boolean, modifier: Modifier = Modifier, compact: Boolean = false) {
    val color = C.player(p.colorIndex)
    val scale by animateFloatAsState(if (active) 1f else 0.95f, spring(dampingRatio = 0.6f), label = "chip")
    val turns = if (p.turns == 1) "1 Zug" else "${p.turns} Züge"
    if (compact) {
        // narrow chip (3+ players in portrait): name on top, turns and score below
        Column(
            modifier
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .clip(RoundedCornerShape(16.dp))
                .background(if (active) color.copy(alpha = 0.22f) else C.panel)
                .border(2.dp, if (active) color else Color.Transparent, RoundedCornerShape(16.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Avatar(p.name, color, 22.dp, emoji = if (p.kind == PlayerKind.COMPUTER) "🤖" else null)
                T(p.name + if (me) " (du)" else "", 13.sp, FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(turns, 11.sp, color = C.faint, modifier = Modifier.weight(1f), maxLines = 1)
                T("${p.score}", 20.sp, FontWeight.Black, if (active) color else C.text)
            }
        }
        return
    }
    Row(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) color.copy(alpha = 0.22f) else C.panel)
            .border(2.dp, if (active) color else Color.Transparent, RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Avatar(p.name, color, 32.dp, emoji = if (p.kind == PlayerKind.COMPUTER) "🤖" else null)
        Column(Modifier.weight(1f)) {
            T(p.name + if (me) " (du)" else "", 14.sp, FontWeight.SemiBold, maxLines = 1)
            T(turns, 11.sp, color = C.faint, maxLines = 1)
        }
        T("${p.score}", 22.sp, FontWeight.Black, if (active) color else C.text)
    }
}

/**
 * Finds the grid (columns × rows, card width) with the largest cards that fits [w] × [h].
 * Grids without a partial last row are preferred while their cards are at most 18 % smaller.
 */
fun bestGrid(n: Int, w: Float, h: Float, gap: Float): Triple<Int, Int, Float> {
    val all = (1..n).map { cols ->
        val rows = ceil(n / cols.toFloat()).toInt()
        val cw = (w - gap * (cols - 1)) / cols
        val ch = (h - gap * (rows - 1)) / rows
        Triple(cols, rows, minOf(cw, ch * CARD_ASPECT))
    }
    val best = all.maxBy { it.third }
    val even = all.filter { n % it.first == 0 }.maxByOrNull { it.third }
    return if (even != null && even.third >= best.third * 0.82f) even else best
}

@Composable
private fun Board(s: GameState, session: PlaySession, modifier: Modifier) {
    val deckTint = Decks.byId(s.deckId)?.tint ?: 0xFFFFFFFF
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val boardW = maxWidth
        val gapDp = if (maxWidth < 500.dp) 6.dp else 10.dp
        val (cols, rows, cardWpx) = with(density) { bestGrid(s.cards.size, maxWidth.toPx(), maxHeight.toPx(), gapDp.toPx()) }
        val cardW = with(density) { cardWpx.toDp() }
        val cardH = cardW / CARD_ASPECT
        val gridH = cardH * rows + gapDp * (rows - 1)
        Box(
            Modifier.size(boardW, gridH).clickable(remember { MutableInteractionSource() }, null, enabled = session.canSkip) { session.skip() },
        ) {
            s.cards.forEachIndexed { i, card ->
                val row = i / cols
                val col = i % cols
                val inRow = if (row == rows - 1) s.cards.size - row * cols else cols
                val rowW = cardW * inRow + gapDp * (inRow - 1)
                val x = (boardW - rowW) / 2 + (cardW + gapDp) * col
                val y = (cardH + gapDp) * row
                val matchedBy = s.matchedBy[i]
                val owner = s.players.firstOrNull { it.id == matchedBy }
                val inOpen = i in s.open
                MemoryCard(
                    face = card.face,
                    faceUp = s.isFaceUp(i),
                    tint = deckTint,
                    highlight = when {
                        inOpen && s.phase == Phase.SHOW_MATCH -> C.player(s.currentPlayer.colorIndex)
                        inOpen && s.phase == Phase.SHOW_MISS -> C.coral
                        inOpen -> C.accent
                        else -> null
                    },
                    shake = inOpen && s.phase == Phase.SHOW_MISS,
                    done = owner != null && !inOpen,
                    ownerColor = owner?.let { C.player(it.colorIndex) },
                    onClick = { if (session.canSkip) session.skip() else session.tap(i) },
                    modifier = Modifier.offset(x, y).size(cardW, cardH),
                )
            }
        }
    }
}

@Composable
private fun MemoryCard(
    face: String,
    faceUp: Boolean,
    tint: Long,
    highlight: Color?,
    shake: Boolean,
    done: Boolean,
    ownerColor: Color?,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val rot by animateFloatAsState(if (faceUp) 180f else 0f, tween(380, easing = FastOutSlowInEasing), label = "flip")
    val doneAlpha by animateFloatAsState(if (done) 0.55f else 1f, tween(500), label = "done")
    val doneScale by animateFloatAsState(if (done) 0.9f else 1f, tween(500), label = "doneScale")
    val shakeX = remember { Animatable(0f) }
    LaunchedEffect(shake) {
        if (shake) {
            kotlinx.coroutines.delay(380)
            for (x in listOf(-9f, 9f, -6f, 6f, -3f, 0f)) shakeX.animateTo(x, tween(45))
        } else {
            shakeX.snapTo(0f) // a cancelled shake must not leave the card displaced
        }
    }
    val density = LocalDensity.current.density
    Box(
        modifier
            .offset { IntOffset((shakeX.value * density).roundToInt(), 0) }
            .graphicsLayer {
                rotationY = rot
                cameraDistance = 14f * density
                alpha = doneAlpha
                scaleX = doneScale; scaleY = doneScale
            }
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClick),
    ) {
        if (rot <= 90f) {
            CardBack(Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }) {
                CardFace(Modifier.fillMaxSize(), face, tint, border = highlight ?: ownerColor)
            }
        }
    }
}

@Composable
fun CardBack(modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val w = maxWidth
        val r = w * 0.14f
        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(r))
                .background(Brush.linearGradient(listOf(C.backA, C.backB)))
                .border(1.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(r)),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val step = size.minDimension / 5f
                var y = step / 2
                var odd = false
                while (y < size.height) {
                    var x = if (odd) step else step / 2
                    while (x < size.width) {
                        drawCircle(Color.White.copy(alpha = 0.10f), step * 0.12f, Offset(x, y))
                        x += step
                    }
                    y += step * 0.9f
                    odd = !odd
                }
                val inset = size.minDimension * 0.1f
                drawRoundRect(
                    Color.White.copy(alpha = 0.18f), Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset),
                    androidx.compose.ui.geometry.CornerRadius(inset), style = androidx.compose.ui.graphics.drawscope.Stroke(width = size.minDimension * 0.025f),
                )
            }
            val fs = with(LocalDensity.current) { (w * 0.42f).toSp() }
            Text("?", color = Color.White.copy(alpha = 0.85f), fontSize = fs, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
fun CardFace(modifier: Modifier, face: String, tint: Long, border: Color? = null, glyphScale: Float = 0.56f) {
    BoxWithConstraints(modifier) {
        val w = maxWidth
        val r = w * 0.14f
        val shape = RoundedCornerShape(r)
        Box(
            Modifier
                .fillMaxSize()
                .clip(shape)
                .background(Color(tint))
                .border(if (border != null) w * 0.05f else 1.dp, border ?: Color.Black.copy(alpha = 0.08f), shape),
            contentAlignment = Alignment.Center,
        ) {
            if (face.startsWith("p:")) {
                val id = face.removePrefix("p:")
                val version = PhotoStore.version
                val img by produceState(PhotoStore.cached(id), id, version) { value = PhotoStore.load(id) }
                val b = img
                if (b != null) {
                    Image(b, null, Modifier.fillMaxSize().padding(if (border != null) w * 0.05f else 0.dp).clip(RoundedCornerShape(r * 0.8f)), contentScale = ContentScale.Crop)
                } else {
                    T("⏳", with(LocalDensity.current) { (w * 0.35f).toSp() })
                }
            } else {
                val fs = with(LocalDensity.current) { (w * glyphScale).toSp() }
                Text(face.removePrefix("e:"), fontSize = fs, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun Results(s: GameState, session: PlaySession, onExit: () -> Unit, onLobby: (() -> Unit)?) {
    val solo = s.players.size == 1
    val winners = s.winners
    val title = when {
        solo -> "Geschafft!"
        winners.size > 1 -> "Unentschieden!"
        winners.first().id == session.myPlayerId -> "Du gewinnst!"
        else -> "${winners.first().name} gewinnt!"
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable(remember { MutableInteractionSource() }, null) {}, contentAlignment = Alignment.Center) {
        Confetti()
        val pop = remember { Animatable(0.6f) }
        LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 300f)) }
        Column(
            Modifier
                .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                .padding(20.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .panel(28.dp, Color(0xF2251C5E))
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            T(if (solo) "🎉" else "🏆", 56.sp)
            T(title, 28.sp, FontWeight.Black, align = TextAlign.Center)
            if (solo) {
                val p = s.players.first()
                T("${s.pairsTotal} Paare in ${p.turns} Zügen", 17.sp, color = C.dim)
                val perfect = p.turns == s.pairsTotal
                T(if (perfect) "Perfekt – ohne einen Fehlversuch!" else "Bestmöglich wären ${s.pairsTotal} Züge.", 14.sp, color = C.faint, align = TextAlign.Center)
            } else {
                s.ranking().forEach { (rank, p) ->
                    Row(Modifier.fillMaxWidth().panel(14.dp).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        T("$rank.", 16.sp, FontWeight.Bold, C.dim, Modifier.width(26.dp))
                        Avatar(p.name, C.player(p.colorIndex), 30.dp, emoji = if (p.kind == PlayerKind.COMPUTER) "🤖" else null)
                        T(p.name + if (p.id == session.myPlayerId) " (du)" else "", 16.sp, FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                        T("${p.score}", 20.sp, FontWeight.Black, C.player(p.colorIndex))
                    }
                }
            }
            Gap(6.dp)
            if (session.canRematch) PrimaryButton("Nochmal spielen", { session.rematch() }, Modifier.fillMaxWidth(), Icons.Filled.Refresh)
            else Hint("Der Gastgeber kann eine neue Runde starten.", Modifier.padding(bottom = 4.dp))
            if (onLobby != null) SecondaryButton("Zurück zur Lobby", onLobby, Modifier.fillMaxWidth(), Icons.Filled.Groups)
            SecondaryButton(if (session.myPlayerId != null) "Spiel verlassen" else "Zum Menü", onExit, Modifier.fillMaxWidth(), Icons.Filled.Home)
        }
    }
}

@Composable
private fun Confetti() {
    val pieces = remember { List(70) { Triple(Random.nextFloat(), Random.nextFloat() * 0.6f + 0.4f, Random.nextInt(C.players.size)) } }
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(3200, easing = androidx.compose.animation.core.LinearEasing)) }
    Canvas(Modifier.fillMaxSize()) {
        pieces.forEachIndexed { i, (x, speed, color) ->
            val y = -40f + (size.height + 80f) * (t.value * speed * 1.6f).coerceAtMost(1.2f)
            val sway = kotlin.math.sin((t.value * 8 + i) * 1.3f) * 18f
            drawRect(C.player(color).copy(alpha = (1.2f - t.value).coerceIn(0f, 1f)), Offset(x * size.width + sway, y), Size(10f, 16f))
        }
    }
}
