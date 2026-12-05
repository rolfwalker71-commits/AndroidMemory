package ch.rolfwalker.memory.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ch.rolfwalker.memory.BuildConfig
import ch.rolfwalker.memory.data.Prefs
import ch.rolfwalker.memory.data.PuzzleStore
import ch.rolfwalker.memory.data.SavedGames
import ch.rolfwalker.memory.game.ClientSession
import ch.rolfwalker.memory.game.Decks
import ch.rolfwalker.memory.game.Difficulty
import ch.rolfwalker.memory.game.HostSession
import ch.rolfwalker.memory.game.LocalSession
import ch.rolfwalker.memory.game.PlaySession
import ch.rolfwalker.memory.game.PlayerDraft
import ch.rolfwalker.memory.game.PlayerKind
import ch.rolfwalker.memory.game.maxPairsFor
import ch.rolfwalker.memory.net.HubLink
import ch.rolfwalker.memory.net.NearbyLink
import ch.rolfwalker.memory.update.Updater
import kotlinx.coroutines.MainScope

enum class Screen { Home, MemoryMenu, OnlineHub, LocalSetup, LocalGame, Photos, Settings, NetHub, Host, Join, PuzzleSetup, Puzzle }

/** App-wide navigation and the running session (lives as long as the process). */
object AppModel {
    val scope = MainScope()
    var screen by mutableStateOf(Screen.Home)
    var session by mutableStateOf<PlaySession?>(null)
        private set

    /** Players of the local setup screen, kept between games. */
    val localPlayers = mutableStateListOf<PlayerDraft>()

    fun ensureLocalPlayers() {
        if (localPlayers.isEmpty()) {
            localPlayers.add(PlayerDraft(Prefs.displayName, PlayerKind.HUMAN))
            localPlayers.add(PlayerDraft("Robo", PlayerKind.COMPUTER, Difficulty.MEDIUM))
        }
    }

    fun go(s: Screen) { screen = s }

    /** The running (or just finished) sliding puzzle. */
    var puzzle by mutableStateOf<PuzzleGame?>(null)
        private set

    fun resumeMemory() {
        val saved = SavedGames.memory ?: return
        session?.close()
        session = LocalSession(scope, saved)
        screen = Screen.LocalGame
    }

    fun resumePuzzle() {
        val saved = SavedGames.puzzle ?: return
        puzzle = PuzzleGame(saved.size, saved.image, saved)
        screen = Screen.Puzzle
    }

    /** Back to the game selection; a local game stays saved. A network session is left running. */
    fun showStart() {
        if (session is HostSession || session is ClientSession) return
        session?.close()
        session = null
        puzzle = null
        screen = Screen.Home
    }

    fun startPuzzle() {
        val image = if (Prefs.puzzlePicture) Prefs.puzzleImage else ""
        if (Prefs.puzzlePicture && image !in PuzzleStore.ids) return
        puzzle = PuzzleGame(Prefs.puzzleSize, image.ifEmpty { null })
        screen = Screen.Puzzle
    }

    /** Where "Meine Fotos" returns to (it can be opened from the home screen, the setup and the host lobby). */
    private var photosBack = Screen.Home

    fun openPhotos() { photosBack = screen; screen = Screen.Photos }
    fun closePhotos() { screen = photosBack }

    fun startLocal() {
        val deck = Prefs.deckId
        if (maxPairsFor(deck) < Decks.MIN_PAIRS) return
        session?.close()
        session = LocalSession(scope, deck, Prefs.pairs, localPlayers.toList())
        screen = Screen.LocalGame
    }

    fun host(ctx: Context) {
        session?.close()
        session = HostSession(scope, NearbyLink(ctx, Prefs.displayName))
        screen = Screen.Host
    }

    fun join(ctx: Context) {
        session?.close()
        session = ClientSession(scope, NearbyLink(ctx, Prefs.displayName))
        screen = Screen.Join
    }

    private fun hubLink() = HubLink(BuildConfig.HUB_URL, BuildConfig.HUB_KEY, Prefs.displayName)

    fun hostOnline() {
        session?.close()
        session = HostSession(scope, hubLink())
        screen = Screen.Host
    }

    fun joinOnline(code: String) {
        session?.close()
        val link = hubLink()
        session = ClientSession(scope, link)
        link.join(code)
        screen = Screen.Join
    }

    /** The menu a network game was started from. */
    val netMenu: Screen
        get() {
            val link = (session as? HostSession)?.link ?: (session as? ClientSession)?.link
            return if (link is HubLink) Screen.OnlineHub else Screen.NetHub
        }

    fun endSession(to: Screen = Screen.Home) {
        session?.close()
        session = null
        screen = to
    }
}

@Composable
fun MemoryRoot() {
    MemoryTheme {
        LaunchedEffect(Unit) { Updater.check() }
        AppBackground {
            AnimatedContent(
                AppModel.screen,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                label = "screen",
            ) { s ->
                when (s) {
                    Screen.Home -> HomeScreen()
                    Screen.MemoryMenu -> MemoryMenuScreen()
                    Screen.LocalSetup -> LocalSetupScreen()
                    Screen.LocalGame -> (AppModel.session as? LocalSession)?.let { session ->
                        // no confirmation: a local game is saved and can be continued
                        GameScreen(session, exitQuestion = null, onExit = { AppModel.endSession(Screen.MemoryMenu) })
                    } ?: MemoryMenuScreen()
                    Screen.Photos -> PhotosScreen()
                    Screen.Settings -> SettingsScreen()
                    Screen.NetHub -> NetHubScreen()
                    Screen.OnlineHub -> OnlineHubScreen()
                    Screen.Host -> (AppModel.session as? HostSession)?.let { HostScreen(it) } ?: NetHubScreen()
                    Screen.Join -> (AppModel.session as? ClientSession)?.let { JoinScreen(it) } ?: NetHubScreen()
                    Screen.PuzzleSetup -> PuzzleSetupScreen()
                    Screen.Puzzle -> AppModel.puzzle?.let { PuzzleScreen(it) } ?: PuzzleSetupScreen()
                }
            }
        }
        when (AppModel.screen) {
            Screen.Settings, Screen.MemoryMenu, Screen.PuzzleSetup -> BackHandler { AppModel.go(Screen.Home) }
            Screen.LocalSetup, Screen.NetHub, Screen.OnlineHub -> BackHandler { AppModel.go(Screen.MemoryMenu) }
            else -> Unit
        }
        if (AppModel.screen == Screen.Photos) BackHandler { AppModel.closePhotos() }
    }
}
