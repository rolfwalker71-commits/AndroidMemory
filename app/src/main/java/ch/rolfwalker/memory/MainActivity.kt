package ch.rolfwalker.memory

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ch.rolfwalker.memory.data.PhotoStore
import ch.rolfwalker.memory.data.Prefs
import ch.rolfwalker.memory.data.PuzzleStore
import ch.rolfwalker.memory.data.SavedGames
import ch.rolfwalker.memory.ui.AppModel
import ch.rolfwalker.memory.ui.MemoryRoot

class MemoryApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        PhotoStore.init(this)
        PuzzleStore.init(this)
        SavedGames.init()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        // every fresh start of the app begins with the game selection
        if (savedInstanceState == null) AppModel.showStart()
        setContent { MemoryRoot() }
    }
}
