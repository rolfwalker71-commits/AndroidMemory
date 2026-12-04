package ch.rolfwalker.memory.ui

import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import ch.rolfwalker.memory.data.Prefs
import ch.rolfwalker.memory.data.PuzzleStore
import ch.rolfwalker.memory.data.SavedGames
import ch.rolfwalker.memory.data.SavedPuzzle
import ch.rolfwalker.memory.game.Puzzle
import ch.rolfwalker.memory.game.PuzzleState
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/** One sliding puzzle: board, playing time and picture (null = numbers). */
class PuzzleGame(val size: Int, val image: String?, resume: SavedPuzzle? = null) {
    var state by mutableStateOf(resume?.state ?: Puzzle.shuffled(size))
        private set
    /** Playing time in milliseconds; counts from the first move while the game is visible. */
    var elapsed by mutableLongStateOf(resume?.elapsed ?: 0L)
        private set
    private var lastTick = SystemClock.elapsedRealtime()
    private val key get() = puzzleKey(size, image != null)

    /** Records from before this round, to tell whether it set a new one. */
    var previousBest by mutableStateOf(Prefs.puzzleBest(key))
        private set

    val running get() = state.moves > 0 && !state.solved

    init { save() } // a new puzzle replaces the saved one

    fun save() = SavedGames.keepPuzzle(SavedPuzzle(size, image, state.tiles, state.moves, elapsed))

    fun move(position: Int): Boolean {
        if (!state.canMove(position)) return false
        if (state.moves == 0) lastTick = SystemClock.elapsedRealtime()
        tick()
        state = state.move(position)
        if (state.solved) Prefs.savePuzzleResult(key, state.moves, elapsed)
        save()
        return true
    }

    fun tick() {
        val now = SystemClock.elapsedRealtime()
        if (running) elapsed += now - lastTick
        lastTick = now
    }

    /** Call when the game becomes visible again, so the pause is not counted. */
    fun resume() { lastTick = SystemClock.elapsedRealtime() }

    fun restart() {
        state = Puzzle.shuffled(size)
        elapsed = 0
        previousBest = Prefs.puzzleBest(key)
        save()
    }
}

@Composable
fun PuzzleScreen(game: PuzzleGame) {
    val s = game.state
    var confirm by remember { mutableStateOf(false) }
    var peek by remember { mutableStateOf(false) }
    // leaving needs no confirmation: the puzzle is saved and can be continued
    val leave = { AppModel.go(Screen.PuzzleSetup) }
    BackHandler { if (peek) peek = false else leave() }

    val bitmap by produceState<ImageBitmap?>(null, game.image) { value = game.image?.let { PuzzleStore.load(it) } }

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(game, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            game.resume()
            try {
                while (true) {
                    delay(250)
                    game.tick()
                }
            } finally {
                game.tick()
                if (AppModel.puzzle === game) game.save() // keep the playing time
            }
        }
    }

    val tap = { position: Int ->
        if (game.move(position) && Prefs.haptics) {
            val kind = if (game.state.solved && Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CLOCK_TICK
            view.performHapticFeedback(kind)
        }
    }

    val header = @Composable {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ leave() }) { Icon(Icons.Filled.Close, "Puzzle beenden", tint = C.dim) }
            Column(Modifier.weight(1f)) {
                T(if (s.solved) "Gelöst!" else "Schiebepuzzle ${game.size} × ${game.size}", 17.sp, FontWeight.Bold, maxLines = 1)
                T("${s.placed} von ${game.size * game.size - 1} am Platz", 13.sp, color = C.dim, maxLines = 1)
            }
        }
    }
    val stats = @Composable { modifier: Modifier ->
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("Züge", "${s.moves}", Modifier.weight(1f))
            Stat("Zeit", Puzzle.formatDuration(game.elapsed), Modifier.weight(1f))
        }
    }
    val controls = @Composable {
        if (s.solved) {
            Result(game)
            PrimaryButton("Nochmal spielen", { game.restart() }, Modifier.fillMaxWidth(), Icons.Filled.Refresh)
            SecondaryButton("Grösse oder Motiv ändern", leave, Modifier.fillMaxWidth(), Icons.Filled.Tune)
        } else {
            if (game.image != null) SecondaryButton("Vorlage ansehen", { peek = true }, Modifier.fillMaxWidth(), Icons.Filled.Image)
            SecondaryButton("Neu mischen", { if (game.running) confirm = true else game.restart() }, Modifier.fillMaxWidth(), Icons.Filled.Refresh)
        }
    }
    val board = @Composable { modifier: Modifier ->
        BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth, maxHeight)
            // wait for the picture instead of showing number tiles for a moment
            if (game.image == null || bitmap != null) {
                PuzzleBoard(s, bitmap, numbers = game.image == null || Prefs.puzzleNumbers, modifier = Modifier.size(side), onTap = tap)
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight * 1.15f
        val sideW = if (maxWidth > 900.dp) 300.dp else 240.dp
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.width(sideW).fillMaxHeight().padding(start = 8.dp, top = 4.dp)) {
                    header()
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        stats(Modifier.fillMaxWidth())
                        controls()
                    }
                }
                board(Modifier.weight(1f).fillMaxHeight().padding(12.dp))
            }
        } else {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                header()
                stats(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp))
                board(Modifier.weight(1f).fillMaxWidth().padding(12.dp))
                Column(
                    Modifier.widthIn(max = 460.dp).fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) { controls() }
            }
        }

        val picture = bitmap
        if (peek && picture != null) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.85f)).clickable(remember { MutableInteractionSource() }, null) { peek = false },
                contentAlignment = Alignment.Center,
            ) {
                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Image(picture, "Vorlage", Modifier.weight(1f, fill = false).clip(RoundedCornerShape(16.dp)))
                    T("Tippen zum Weiterspielen", 14.sp, color = C.dim)
                }
            }
        }
    }

    if (confirm) {
        ReplaceDialog("Neu mischen?", "Der aktuelle Spielstand geht verloren.", { confirm = false }) { game.restart() }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Column(modifier.panel(16.dp).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        T(label.uppercase(), 11.sp, FontWeight.Bold, C.dim)
        T(value, 22.sp, FontWeight.Black, maxLines = 1)
    }
}

@Composable
private fun Result(game: PuzzleGame) {
    val best = game.previousBest
    val records = listOfNotNull(
        "Züge".takeIf { best != null && game.state.moves < best.first },
        "Zeit".takeIf { best != null && game.elapsed < best.second },
    )
    val text = when {
        best == null -> "Zum ersten Mal in dieser Grösse gelöst!"
        records.isNotEmpty() -> "Neuer Bestwert: ${records.joinToString(" und ")}!"
        else -> "Bestwerte: ${best.first} Züge · ${Puzzle.formatDuration(best.second)} Min."
    }
    T("🎉 $text", 15.sp, FontWeight.SemiBold, C.accent, Modifier.fillMaxWidth(), align = TextAlign.Center)
}

/**
 * The square board. A tile moves when tapped or swiped towards the gap. With [showGap] false the missing
 * piece fades in once solved.
 */
@Composable
fun PuzzleBoard(
    state: PuzzleState,
    image: ImageBitmap?,
    numbers: Boolean,
    modifier: Modifier,
    showGap: Boolean = false,
    onTap: ((Int) -> Unit)? = null,
) {
    val n = state.size
    val current by rememberUpdatedState(state)
    val tapped by rememberUpdatedState(onTap)
    val input = if (onTap == null) Modifier else Modifier.pointerInput(n) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val cell = size.width / n.toFloat()
            val col = (down.position.x / cell).toInt().coerceIn(0, n - 1)
            val row = (down.position.y / cell).toInt().coerceIn(0, n - 1)
            val position = row * n + col
            var end = down.position
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                end = change.position
                change.consume()
                if (!change.pressed) break
            }
            val d: Offset = end - down.position
            val gapCol = current.gap % n
            val gapRow = current.gap / n
            // a swipe only counts when it points from the tile towards the gap
            val towardsGap = if (abs(d.x) > abs(d.y)) row == gapRow && (gapCol - col) * d.x > 0 else col == gapCol && (gapRow - row) * d.y > 0
            if (d.getDistance() <= viewConfiguration.touchSlop || towardsGap) tapped?.invoke(position)
        }
    }

    BoxWithConstraints(modifier.panel(18.dp, Color.Black.copy(alpha = 0.28f)).padding(6.dp)) {
        BoxWithConstraints(Modifier.fillMaxSize().then(input)) {
            val density = LocalDensity.current
            val cell = constraints.maxWidth / n.toFloat()
            val cellDp = with(density) { cell.toDp() }
            val solved = state.solved
            val spacing by animateFloatAsState(if (solved && !showGap && image != null) 0f else 1f, tween(600), label = "spacing")
            for (tile in 0 until state.gapTile) {
                key(n, tile) {
                    val position = state.tiles.indexOf(tile)
                    val target = IntOffset((position % n * cell).roundToInt(), (position / n * cell).roundToInt())
                    val offset by animateIntOffsetAsState(target, tween(130), label = "slide")
                    PuzzleTile(tile, n, image, numbers && !(solved && !showGap), spacing, Modifier.offset { offset }.size(cellDp))
                }
            }
            if (!showGap && image != null) {
                AnimatedVisibility(
                    solved,
                    enter = fadeIn(tween(600, delayMillis = 200)),
                    modifier = Modifier.offset { IntOffset(((n - 1) * cell).roundToInt(), ((n - 1) * cell).roundToInt()) },
                ) {
                    PuzzleTile(state.gapTile, n, image, false, 0f, Modifier.size(cellDp))
                }
            }
        }
    }
}

/** One piece: its part of the picture, or its number on a colored tile. */
@Composable
private fun PuzzleTile(tile: Int, n: Int, image: ImageBitmap?, number: Boolean, spacing: Float, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val w = maxWidth
        val shape = RoundedCornerShape(w * 0.12f * spacing)
        Box(
            Modifier.fillMaxSize().padding((w * 0.025f).coerceAtMost(3.dp) * spacing).clip(shape),
            contentAlignment = Alignment.Center,
        ) {
            if (image != null) {
                Canvas(Modifier.fillMaxSize()) {
                    val part = image.width / n
                    drawImage(
                        image,
                        srcOffset = IntOffset(tile % n * part, tile / n * part),
                        srcSize = IntSize(part, part),
                        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    )
                }
                if (number) {
                    Box(
                        Modifier.align(Alignment.TopStart).padding(w * 0.05f).clip(RoundedCornerShape(w * 0.08f))
                            .background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = w * 0.06f),
                    ) {
                        Text("${tile + 1}", color = Color.White, fontSize = with(LocalDensity.current) { (w * 0.17f).toSp() }, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(C.backA, C.backB))), contentAlignment = Alignment.Center) {
                    Text("${tile + 1}", color = Color.White, fontSize = with(LocalDensity.current) { (w * 0.4f).toSp() }, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}
