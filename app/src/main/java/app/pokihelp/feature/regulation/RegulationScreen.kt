package app.pokihelp.feature.regulation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.R
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.SectionCard

@Composable
fun RegulationScreen(data: GameData, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(data.regulation, style = MaterialTheme.typography.headlineSmall)
        SectionCard("Schedule") {
            EmptyState(R.drawable.ic_info, "End date not announced yet", "We will show it here once it is published.")
        }
        SectionCard("Rules") {
            Text("Level ${data.rules.level}", style = MaterialTheme.typography.bodyLarge)
            Text("${data.rules.maxSpPerStat} per stat", style = MaterialTheme.typography.bodyLarge)
            Text("${data.rules.maxSpTotal} total", style = MaterialTheme.typography.bodyLarge)
        }
    }
}
