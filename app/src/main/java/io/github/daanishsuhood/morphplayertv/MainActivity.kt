package io.github.daanishsuhood.morphplayertv

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import io.github.daanishsuhood.morphplayertv.net.Updates
import io.github.daanishsuhood.morphplayertv.ui.BrowserScreen
import io.github.daanishsuhood.morphplayertv.ui.HomeScreen
import io.github.daanishsuhood.morphplayertv.ui.LicencesScreen
import io.github.daanishsuhood.morphplayertv.ui.MorphTheme
import io.github.daanishsuhood.morphplayertv.ui.PlayerScreen
import io.github.daanishsuhood.morphplayertv.ui.SettingsScreen
import io.github.daanishsuhood.morphplayertv.ui.StreamsScreen
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File

class MainActivity : ComponentActivity() {
    /** A file or address another app asked us to open. */
    private val viewRequest = MutableStateFlow<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) viewRequest.value = intent.takeIf(::isViewRequest)
        val app = MorphApp.instance
        Updates.checkIfDue(app.scope, app.state)
        setContent {
            MorphTheme {
                AppRoot(viewRequest)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (isViewRequest(intent)) viewRequest.value = intent
    }

    override fun onStart() {
        super.onStart()
        MorphApp.instance.links.start()
        MorphApp.instance.player.onForeground()
    }

    override fun onStop() {
        MorphApp.instance.player.onBackground()
        MorphApp.instance.links.stop()
        super.onStop()
    }

    /** Esc on a keyboard (or the emulator) works as Back, as it does in most TV apps. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_ESCAPE) {
            if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun isViewRequest(intent: Intent?) = intent?.action == Intent.ACTION_VIEW && intent.data != null
}

sealed interface Screen {
    val key: String

    data object Home : Screen { override val key = "home" }
    data class Browser(val path: String, val title: String) : Screen { override val key = "browser:$path" }
    data object Streams : Screen { override val key = "streams" }
    data object Settings : Screen { override val key = "settings" }
    data object Licences : Screen { override val key = "licences" }
    data object Player : Screen { override val key = "player" }
}

/** A stack of screens: Back goes to the one below. */
class Navigator(private val saved: SaveableStateHolder) {
    val stack = mutableStateListOf<Screen>(Screen.Home)

    fun push(screen: Screen) {
        stack += screen
    }

    fun pop() {
        if (stack.size <= 1) return
        val gone = stack.removeAt(stack.lastIndex)
        // A screen still lower in the stack keeps its scroll position and focus; one that's gone forgets them.
        if (stack.none { it.key == gone.key }) saved.removeState(gone.key)
    }

    /** Shows the player, once: a new link while it's open just plays there. */
    fun openPlayer() {
        if (stack.last() != Screen.Player) push(Screen.Player)
    }
}

@Composable
private fun AppRoot(viewRequest: MutableStateFlow<Intent?>) {
    val saved = rememberSaveableStateHolder()
    val nav = remember { Navigator(saved) }
    val app = MorphApp.instance

    // Links sent from the phone page.
    LaunchedEffect(Unit) {
        app.links.links.collect { url ->
            app.player.playLocation(url, rememberStream = true)
            nav.openPlayer()
        }
    }

    // "Open with" from another app.
    val request by viewRequest.collectAsState()
    LaunchedEffect(request) {
        val intent = request ?: return@LaunchedEffect
        viewRequest.value = null
        val uri = intent.data ?: return@LaunchedEffect
        when (uri.scheme) {
            "file" -> uri.path?.let { app.player.playFiles(listOf(File(it)), 0) }
            "content" -> app.player.playContent(uri)
            else -> app.player.playLocation(uri.toString(), rememberStream = true)
        }
        nav.openPlayer()
    }

    BackHandler(enabled = nav.stack.size > 1) { nav.pop() }

    val screen = nav.stack.last()
    saved.SaveableStateProvider(screen.key) {
        when (screen) {
            Screen.Home -> HomeScreen(nav)
            is Screen.Browser -> BrowserScreen(File(screen.path), screen.title, nav)
            Screen.Streams -> StreamsScreen(nav)
            Screen.Settings -> SettingsScreen(nav)
            Screen.Licences -> LicencesScreen()
            Screen.Player -> PlayerScreen(onExit = { nav.pop() })
        }
    }
}
