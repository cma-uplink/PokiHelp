package app.pokihelp.feature.regulation

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.R
import app.pokihelp.core.data.Rules
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.SectionCard

@Composable
fun RegulationScreen(regulation: String, rules: Rules, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(regulation, style = MaterialTheme.typography.headlineSmall)
        SectionCard("Schedule") {
            EmptyState(R.drawable.ic_info, "End date not announced yet", "We will show it here once it is published.")
        }
        SectionCard("Rules") {
            Text("Level ${rules.level}", style = MaterialTheme.typography.bodyLarge)
            Text("${rules.maxSpPerStat} SP per stat", style = MaterialTheme.typography.bodyLarge)
            Text("${rules.maxSpTotal} SP total", style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Preview(showBackground = true) @Composable private fun RegLight() =
    PokiHelpTheme(darkTheme = false, dynamicColor = false) { Surface { RegulationScreen("Reg M-D", Rules(50, 32, 66)) } }
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun RegDark() =
    PokiHelpTheme(darkTheme = true, dynamicColor = false) { Surface { RegulationScreen("Reg M-D", Rules(50, 32, 66)) } }
