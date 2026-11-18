package io.github.daanishsuhood.morphplayertv

import android.app.Application
import io.github.daanishsuhood.morphplayertv.data.AppState
import io.github.daanishsuhood.morphplayertv.net.LinkServer
import io.github.daanishsuhood.morphplayertv.player.PlayerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Holds what lives as long as the app: the saved state, the player and the link page. */
class MorphApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    lateinit var state: AppState
        private set
    val player: PlayerController by lazy { PlayerController(this, state, scope) }
    val links: LinkServer by lazy {
        LinkServer(scope, accent = { state.accent }, onAccent = { hex ->
            state.accent = hex
            state.save()
        })
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        state = AppState.load(this)
    }

    companion object {
        lateinit var instance: MorphApp
            private set
    }
}
