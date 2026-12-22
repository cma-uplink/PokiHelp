package app.pokihelp.feature.regulation

import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.pokiType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import app.pokihelp.core.data.Rules
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.components.AppIcon

@Composable
fun RegulationScreen(regulation: String, rules: Rules, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(screenPadding()), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
        Row(Modifier.semantics(mergeDescendants = true) { heading() }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            AppIcon(IconMeaning.Regulation, null, size = AppIconSize.header)
            Text(regulation, style = MaterialTheme.pokiType.title)
        }
        SectionCard("Schedule") {
            EmptyState(BittoPose.Sleeping, "End date not announced yet", "We will show it here once it is published.")
        }
        SectionCard("Rules") {
            Text("Level ${rules.level}", style = MaterialTheme.typography.bodyLarge)
            Text("${rules.maxSpPerStat} SP per stat", style = MaterialTheme.typography.bodyLarge)
            Text("${rules.maxSpTotal} SP total", style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Preview(showBackground = true) @Composable private fun RegLight() =
    PokiHelpTheme(darkTheme = false) { Surface { RegulationScreen("Reg M-D", Rules(50, 32, 66)) } }
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun RegDark() =
    PokiHelpTheme(darkTheme = true) { Surface { RegulationScreen("Reg M-D", Rules(50, 32, 66)) } }
