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
import ch.rolfwalker.memory.data.Prefs
import ch.rolfwalker.memory.game.ClientSession
import ch.rolfwalker.memory.game.Decks
import ch.rolfwalker.memory.game.Difficulty
import ch.rolfwalker.memory.game.HostSession
import ch.rolfwalker.memory.game.LocalSession
import ch.rolfwalker.memory.game.PlaySession
import ch.rolfwalker.memory.game.PlayerDraft
import ch.rolfwalker.memory.game.PlayerKind
import ch.rolfwalker.memory.game.maxPairsFor
import ch.rolfwalker.memory.net.NearbyLink
import ch.rolfwalker.memory.update.Updater
import kotlinx.coroutines.MainScope

enum class Screen { Home, LocalSetup, LocalGame, Photos, Settings, NetHub, Host, Join }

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
                    Screen.LocalSetup -> LocalSetupScreen()
                    Screen.LocalGame -> (AppModel.session as? LocalSession)?.let { session ->
                        GameScreen(session, exitQuestion = "Spiel beenden?", onExit = { AppModel.endSession(Screen.LocalSetup) })
                    } ?: HomeScreen()
                    Screen.Photos -> PhotosScreen()
                    Screen.Settings -> SettingsScreen()
                    Screen.NetHub -> NetHubScreen()
                    Screen.Host -> (AppModel.session as? HostSession)?.let { HostScreen(it) } ?: NetHubScreen()
                    Screen.Join -> (AppModel.session as? ClientSession)?.let { JoinScreen(it) } ?: NetHubScreen()
                }
            }
        }
        if (AppModel.screen == Screen.Settings || AppModel.screen == Screen.LocalSetup || AppModel.screen == Screen.NetHub) {
            BackHandler { AppModel.go(Screen.Home) }
        }
        if (AppModel.screen == Screen.Photos) BackHandler { AppModel.closePhotos() }
    }
}
