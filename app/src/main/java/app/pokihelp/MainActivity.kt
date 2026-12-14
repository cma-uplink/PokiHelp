package app.pokihelp

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.ui.PokiHelpAppUi
import app.pokihelp.ui.Shortcut
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    // Launcher shortcuts; conflated so one that arrives before the UI collects still runs once.
    private val shortcuts = Channel<Shortcut>(Channel.CONFLATED)

    override fun onResume() {
        super.onResume()
        // A confirm prompt that arrived while backgrounded could not open; open it now.
        val updates = (application as PokiHelpApp).container.updates
        if (updates.state.value is UpdateState.AwaitingConfirmation) updates.confirmInstall()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as PokiHelpApp).container
        // Static shortcuts always arrive here (the system adds NEW_TASK and CLEAR_TASK). Only a fresh start: a recreated activity
        // keeps its intent, and rotating must not jump tabs again.
        if (savedInstanceState == null) intent?.let { Shortcut.fromLaunch(it.action, it.flags) }?.let(shortcuts::trySend)
        val shortcutFlow = shortcuts.receiveAsFlow()
        setContent { PokiHelpAppUi(container, shortcutFlow) }
        // Offline pictures download only while the app is on screen; stopping cancels the pass and the next start resumes it.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { container.sprites.runWhileStarted(container.repository.data) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        Shortcut.fromLaunch(intent.action, intent.flags)?.let(shortcuts::trySend) // fallback: static shortcuts start fresh
    }
}
