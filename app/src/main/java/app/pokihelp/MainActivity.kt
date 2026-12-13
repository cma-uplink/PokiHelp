package app.pokihelp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.update.UpdateState

/** Temporary status screen proving the data layer on device; replaced by the real UI in Part 2. */
class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        // A confirm prompt that arrived while backgrounded could not open; open it now.
        val updates = (application as PokiHelpApp).container.updates
        if (updates.state.value is UpdateState.AwaitingConfirmation) updates.confirmInstall()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = (application as PokiHelpApp).container.repository
        repo.load()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    val data by repo.data.collectAsStateWithLifecycle()
                    var update by remember { mutableStateOf("checking…") }
                    LaunchedEffect(Unit) { update = repo.checkForUpdate(force = true).name }
                    Column(Modifier.safeDrawingPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("PokiHelp", style = MaterialTheme.typography.headlineMedium)
                        data?.let { d ->
                            Text("${d.species.count { !it.isUpcoming }} legal Pokémon, ${d.species.count { it.isUpcoming }} upcoming")
                            Text("${d.moves.size} moves · ${d.abilities.size} abilities · ${d.items.size} items")
                            Text("Data version ${d.dataVersion} · ${d.regulation}")
                        }
                        Text("Update check: $update")
                        Text(
                            "Not affiliated with Nintendo, Game Freak, Creatures Inc., or The Pokémon Company.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}
