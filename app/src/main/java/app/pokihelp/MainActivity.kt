package app.pokihelp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.ui.PokiHelpAppUi
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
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
        setContent { PokiHelpAppUi(container) }
        // Offline pictures download only while the app is on screen; stopping cancels the pass and the next start resumes it.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { container.sprites.runWhileStarted(container.repository.data) }
        }
    }
}
