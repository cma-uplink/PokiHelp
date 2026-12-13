package app.pokihelp.feature.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData

/** Stub; Task 7 builds the real Home. */
@Composable
fun HomeScreen(data: GameData, format: BattleFormat, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Text("Active regulation ${data.regulation.removePrefix("Reg ")}", style = MaterialTheme.typography.titleMedium)
        Text("Format: ${format.name.lowercase().replaceFirstChar { it.uppercase() }}", style = MaterialTheme.typography.bodyMedium)
    }
}
