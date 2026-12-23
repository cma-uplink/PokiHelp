package app.pokihelp.feature.regulation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import app.pokihelp.core.data.meta.RegulationFile
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.feature.ranked.OneLineText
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
fun RegulationScreen(regulation: String, rules: Rules, file: RegulationFile?, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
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
        if (file != null) {
            Text("All regulations", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
            regulationRows(file).forEach { RegulationLine(it) { onOpen(it.id) } }
            Text("Source: ${file.source} · updated ${file.generatedAt.take(10)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RegulationLine(r: RegRow, onClick: () -> Unit) {
    val changes = if (r.added != null && r.removed != null) "+${r.added} added · \u2212${r.removed} removed" else null
    val spoken = listOfNotNull("${r.name}, ${if (r.current) "current" else "ended"}", "${r.dates}, ${r.legalCount} legal", changes).joinToString(". ")
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dense.rowMin).clickable(role = Role.Button, onClickLabel = "Open regulation", onClick = onClick)
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OneLineText(r.name, Modifier.weight(1f, fill = false), MaterialTheme.pokiType.cardTitle)
                OneLineText(if (r.current) "Current" else "Ended", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OneLineText("${r.dates} · ${r.legalCount} legal", style = MaterialTheme.typography.bodyMedium)
            if (changes != null) OneLineText(changes, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PixelIcon(PixelIcons.chevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Preview(showBackground = true) @Composable private fun RegLight() =
    PokiHelpTheme(darkTheme = false) { Surface { RegulationScreen("Reg M-D", Rules(50, 32, 66), null, {}) } }
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun RegDark() =
    PokiHelpTheme(darkTheme = true) { Surface { RegulationScreen("Reg M-D", Rules(50, 32, 66), null, {}) } }
