package app.pokihelp.feature.calc

import app.pokihelp.core.designsystem.Spacing

import app.pokihelp.core.designsystem.art.VoxelIcons

import app.pokihelp.core.designsystem.components.VoxelIcon

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import app.pokihelp.core.designsystem.pokiExpandEnter
import app.pokihelp.core.designsystem.pokiExpandExit
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.art.PixelIcons

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FieldPanel(
    field: Field, tailwind: Boolean, onField: (Field) -> Unit, onTailwind: (Boolean) -> Unit, modifier: Modifier = Modifier,
    initiallyOpen: Boolean = false,
) {
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    SectionCard(title = null, modifier) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = if (open) "Collapse field" else "Expand field") { open = !open }
                .semantics { stateDescription = if (open) "Expanded" else "Collapsed" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            VoxelIcon(VoxelIcons.types, null)
            Column(Modifier.weight(1f)) {
                Text("Field", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                Text(fieldSummary(field, tailwind), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null)
        }
        AnimatedVisibility(open, enter = pokiExpandEnter(), exit = pokiExpandExit()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ChoiceChips("Weather", Weather.entries, field.weather) { onField(field.copy(weather = it)) }
                ChoiceChips("Terrain", Terrain.entries, field.terrain) { onField(field.copy(terrain = it)) }
                Text("Screens", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToggleChip("Reflect", field.reflect) { onField(field.copy(reflect = it)) }
                    ToggleChip("Light Screen", field.lightScreen) { onField(field.copy(lightScreen = it)) }
                    ToggleChip("Aurora Veil", field.auroraVeil) { onField(field.copy(auroraVeil = it)) }
                }
                if (field.doubles) {
                    SwitchRow("Helping Hand", "Ally raises this move's power by 50%", field.helpingHand) { onField(field.copy(helpingHand = it)) }
                    SwitchRow("Friend Guard", "Defender's ally cuts the damage by 25%", field.friendGuard) { onField(field.copy(friendGuard = it)) }
                }
                SwitchRow("Critical hit", null, field.crit) { onField(field.copy(crit = it)) }
                SwitchRow("Tailwind", "Speed only; doesn't change damage", tailwind, onTailwind)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T : Enum<T>> ChoiceChips(title: String, options: List<T>, selected: T, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { o -> ToggleChip(enumLabel(o), o == selected) { onSelect(o) } }
        }
    }
}

@Composable
private fun ToggleChip(text: String, selected: Boolean, onToggle: (Boolean) -> Unit) {
    FilterChip(
        selected = selected, onClick = { onToggle(!selected) }, label = { Text(text) },
        leadingIcon = if (selected) ({ PixelIcon(PixelIcons.check, null) }) else null,
    )
}
