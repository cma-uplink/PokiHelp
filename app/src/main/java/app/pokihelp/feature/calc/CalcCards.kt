package app.pokihelp.feature.calc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import app.pokihelp.core.designsystem.pokiExpandEnter
import app.pokihelp.core.designsystem.pokiExpandExit
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.R
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.NumberStyle
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.SpriteDisc
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat

@Composable
internal fun AttackerCard(
    state: CalcUiState, actions: CalcActions, onPickSpecies: () -> Unit, onPickMove: () -> Unit, modifier: Modifier = Modifier,
) {
    val side = state.inputs.attacker
    val physical = state.move.category == "Physical"
    val stat = if (physical) Stat.ATK else Stat.SPA
    SectionCard(title = null, modifier) {
        CardLabel("ATTACKER") {
            // Placeholder: no live meta data yet, so there are no sets to fill in.
            PixelButton(
                "Auto-fill meta set", {}, Modifier.semantics { stateDescription = "Arrives with live meta data" },
                style = PixelButtonStyle.Secondary, icon = PixelIcons.sparkle, enabled = false, maxLines = 2,
            )
        }
        SpeciesRow(state.attacker, side, "${stat.short} ${state.attacker.stats[stat]}", onPickSpecies)
        MoveRow(state.move, onPickMove)
        Stepper(if (physical) "Attack boost" else "Sp. Atk boost", side.boost, actions::onBoost)
        MenuField("Nature", side.nature.label, Nature.entries.map { it.label }) { actions.onNature(CalcSide.ATTACKER, Nature.entries[it]) }
        SpSlider("${stat.short} SP", side.sp[stat], { actions.onSp(CalcSide.ATTACKER, stat, it) })
        AllSpSection(side.sp, state.maxSpTotal) { stat, v -> actions.onSp(CalcSide.ATTACKER, stat, v) }
        MenuField("Item", state.attacker.itemName, state.items.map { it.name }, enabled = !state.attacker.species.isMega) {
            actions.onItem(CalcSide.ATTACKER, state.items[it].id)
        }
        if (physical) BurnChip(side.burned) { actions.onBurned(CalcSide.ATTACKER, it) }
    }
}

@Composable
internal fun DefenderCard(state: CalcUiState, actions: CalcActions, onPickSpecies: () -> Unit, modifier: Modifier = Modifier) {
    val side = state.inputs.defender
    val stat = if (state.move.category == "Physical") Stat.DEF else Stat.SPD
    val stats = state.defender.stats
    SectionCard(title = null, modifier) {
        CardLabel("DEFENDER")
        SpeciesRow(state.defender, side, "HP ${stats.hp} · ${stat.short} ${stats[stat]}", onPickSpecies)
        MenuField("Nature", side.nature.label, Nature.entries.map { it.label }) { actions.onNature(CalcSide.DEFENDER, Nature.entries[it]) }
        SpSlider("HP SP", side.sp.hp, { actions.onSp(CalcSide.DEFENDER, Stat.HP, it) })
        SpSlider("${stat.short} SP", side.sp[stat], { actions.onSp(CalcSide.DEFENDER, stat, it) })
        AllSpSection(side.sp, state.maxSpTotal) { stat, v -> actions.onSp(CalcSide.DEFENDER, stat, v) }
        MenuField("Item", state.defender.itemName, state.items.map { it.name }, enabled = !state.defender.species.isMega) {
            actions.onItem(CalcSide.DEFENDER, state.items[it].id)
        }
        SwitchRow("Intimidate", "Lowers the attacker's Attack by 1 stage", side.intimidate, actions::onIntimidate)
    }
}

@Composable
internal fun SwapButton(enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        FilledTonalIconButton(
            onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp), shape = PixelShapes.c4,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            ),
        ) { Icon(painterResource(R.drawable.ic_swap_vert), "Swap attacker and defender") }
    }
}

@Composable
internal fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardLabel(text: String, action: (@Composable () -> Unit)? = null) {
    // FlowRow: the action drops below the title when there is no room, so the title never breaks mid-word.
    FlowRow(
        Modifier.fillMaxWidth().heightIn(min = if (action != null) 40.dp else 0.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text, Modifier.semantics { heading() },
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, softWrap = false,
        )
        action?.invoke()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpeciesRow(view: SideView, side: Side, statLine: String, onClick: () -> Unit) {
    // FlowRow: the stat column drops below when narrow, so the name never squeezes to a sliver.
    FlowRow(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClickLabel = "Change Pokémon", onClick = onClick).heightIn(min = 56.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SpriteDisc(view.species.spriteId, view.species.types.first(), 48.dp, contentDescription = null)
            Column {
                Text(view.species.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${view.itemName} · ${side.nature.displayName}",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // weight(1f): on one line the stats sit at the row end; when wrapped they fill the line and stay end-aligned.
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text(spSummary(side.sp), Modifier.semantics { contentDescription = spSpoken(side.sp) }, style = NumberStyle.copy(fontSize = 14.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(statLine, style = NumberStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoveRow(move: Move, onClick: () -> Unit) {
    Surface(
        onClick = onClick, modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // The name gets the whole row width (no mid-word break); type chip and BP line flow below it.
            Column(Modifier.weight(1f).padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(move.name, style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    TypeChip(move.type, size = ChipSize.Sm)
                    Text(moveLine(move), style = NumberStyle.copy(fontSize = 14.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Icon(painterResource(R.drawable.ic_expand_more), "Change move")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Stepper(label: String, value: Int, onDelta: (Int) -> Unit) {
    val shown = if (value > 0) "+$value" else "$value"
    // FlowRow: the controls drop below the label when narrow instead of touching it; weight(1f) keeps them end-aligned.
    FlowRow(
        Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        // Label and value read as one: "Attack boost, +1".
        Text(
            label, Modifier.semantics(mergeDescendants = true) { stateDescription = shown },
            style = MaterialTheme.typography.bodyLarge,
        )
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            OutlinedIconButton(onClick = { onDelta(-1) }, Modifier.size(48.dp), enabled = value > -6, shape = PixelShapes.c4) { Icon(painterResource(R.drawable.ic_remove), "Lower $label") }
            Text(
                shown, Modifier.widthIn(min = 40.dp).clearAndSetSemantics {},
                textAlign = TextAlign.Center, style = NumberStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            )
            OutlinedIconButton(onClick = { onDelta(1) }, Modifier.size(48.dp), enabled = value < 6, shape = PixelShapes.c4) { Icon(painterResource(R.drawable.ic_add), "Raise $label") }
        }
    }
}

@Composable
private fun MenuField(label: String, value: String, options: List<String>, enabled: Boolean = true, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column {
    Box {
        Surface(
            onClick = { open = true }, enabled = enabled, modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(label, Modifier.widthIn(min = 72.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    value, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                )
                if (enabled) Icon(painterResource(R.drawable.ic_expand_more), null)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEachIndexed { i, o -> DropdownMenuItem(text = { Text(o) }, onClick = { open = false; onSelect(i) }) }
        }
    }
    if (!enabled) Text("Megas hold their stone", Modifier.padding(start = 12.dp, top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AllSpSection(sp: Stats, maxTotal: Int, onSp: (Stat, Int) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClickLabel = if (open) "Collapse all SP" else "Expand all SP") { open = !open }
                .semantics { stateDescription = if (open) "Expanded" else "Collapsed" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("All SP", style = MaterialTheme.typography.bodyLarge)
                Text("${maxTotal - sp.total} SP left", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(painterResource(if (open) R.drawable.ic_expand_less else R.drawable.ic_expand_more), null)
        }
        AnimatedVisibility(open, enter = pokiExpandEnter(), exit = pokiExpandExit()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Stat.entries.forEach { stat -> SpSlider("${stat.short} SP", sp[stat], { onSp(stat, it) }) }
            }
        }
    }
}

@Composable
private fun BurnChip(burned: Boolean, onChange: (Boolean) -> Unit) {
    FilterChip(
        selected = burned, onClick = { onChange(!burned) }, label = { Text("Burned") },
        leadingIcon = if (burned) ({ Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp)) }) else null,
    )
}
