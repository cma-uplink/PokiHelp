package app.pokihelp.feature.teams.page

import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.FieldIcon
import app.pokihelp.core.designsystem.art.FieldIcons
import app.pokihelp.core.designsystem.art.ItemIcons
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.teams.StatChangeLine
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.brainui.ExpandHeader

/**
 * The turn order of the six and the foes under [switches], then each member's stat block. One of yours opens that Pokémon.
 * [switches] live in the page, so they survive a look at another tab. [updating]: newer numbers are on their way.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SpeedTab(
    part: SpeedPart, updating: Boolean, level: Int, maxSp: Int, switches: SpeedSwitches, onSwitches: (SpeedSwitches) -> Unit,
    against: @Composable () -> Unit, onEdit: (slot: Int) -> Unit,
) {
    against()
    if (part.members.isEmpty()) {
        PixelCard { Text("Add Pokémon to see who moves first.", style = MaterialTheme.pokiType.body) }
        return
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val rows = remember(part, switches) { speedOrder(part.lines, switches, part.turnOne) }
    PixelCard { Conditions(switches, part.turnOne, onSwitches) }
    PixelCard {
        // A long source tag drops under the title instead of squeezing it to one letter a line.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically) {
            PixelText("Speed order", maxLines = Int.MAX_VALUE)
            UpdatingText(updating)
            StatusBadge(foesLabel(part.foes), PixelIcons.info, StatusTone.NEUTRAL)
        }
        val order = (if (switches.trickRoom) "Trick Room: the slowest moves first." else "The fastest moves first.") +
            if (switches.terrainIn(part.turnOne) == Terrain.PSYCHIC) " Psychic Terrain: priority moves don't hit grounded foes." else ""
        Text(order + part.foesNote, style = MaterialTheme.pokiType.body, color = muted)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { rows.forEach { SpeedRowView(it, onEdit) } }
    }
    SectionHeader("Level $level", Modifier.padding(top = Rhythm.section - Rhythm.block))
    part.members.forEach { m ->
        PixelCard(onClick = { onEdit(m.slot) }) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                SpriteSlot(m.species.spriteId, m.species.types.first(), Dense.listSprite, shiny = LocalSlotShiny.current(m.slot), contentDescription = null)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(breakAfterHyphen(displayName(m.species)), Modifier.realName(displayName(m.species)), style = MaterialTheme.pokiType.cardTitle)
                    Text("${m.sp.total} of $maxSp Stat Points", style = MaterialTheme.pokiType.body, color = muted)
                }
            }
            StatGrid(m.stats, m.build.nature, m.sp)
            NatureLine(m)
            movesBeforeText(rows, m.slot, switches.trickRoom)?.let { Text(it, style = MaterialTheme.pokiType.body) }
        }
    }
}

/** "Jolly" and what it raises and lowers, with arrows and words. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NatureLine(m: SpeedMember) = FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
    val nature = m.build.nature
    Text(nature.displayName + if (nature.plus == null) ", no stat change" else "", style = MaterialTheme.pokiType.body)
    StatChangeLine(nature, null)
}

/** One line that says what is on; the switches open under it, so the list stays in view. Open at first where there is room. */
@Composable
private fun Conditions(s: SpeedSwitches, turn: TurnOne, onChange: (SpeedSwitches) -> Unit) {
    val narrow = LocalNarrowWindow.current
    var open by rememberSaveable { mutableStateOf(!narrow) }
    ExpandHeader("Conditions", s.summary(turn) ?: "None on", open) { open = !open }
    turn.line?.let { Text(it, style = MaterialTheme.pokiType.body) }
    turn.notes.forEach { Text(it, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    if (!open) return
    // No gaps: every switch already has a 48dp target.
    Column { Switches(s, turn, onChange) }
    if (s.myScarf || s.foeScarf) Text("Scarf on: each one as if it held a Choice Scarf. Megas keep their stone.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Switches(s: SpeedSwitches, turn: TurnOne, onChange: (SpeedSwitches) -> Unit) {
    val weather = s.weatherIn(turn)
    val terrain = s.terrainIn(turn)
    SwitchRow("Yours") {
        PixelFilterChip("Tailwind", s.myTailwind, { onChange(s.copy(myTailwind = !s.myTailwind)) }, Modifier.spoken("Your Tailwind"), leading = { FieldIcon(FieldIcons.tailwind) })
        PixelFilterChip("Choice Scarf", s.myScarf, { onChange(s.copy(myScarf = !s.myScarf)) }, Modifier.spoken("Yours as if each held a Choice Scarf"), leading = { FieldIcon(ItemIcons.forItem("choicescarf")) })
    }
    SwitchRow("Foes") {
        PixelFilterChip("Tailwind", s.foeTailwind, { onChange(s.copy(foeTailwind = !s.foeTailwind)) }, Modifier.spoken("Foe Tailwind"), leading = { FieldIcon(FieldIcons.tailwind) })
        PixelFilterChip("Choice Scarf", s.foeScarf, { onChange(s.copy(foeScarf = !s.foeScarf)) }, Modifier.spoken("Foes as if each held a Choice Scarf"), leading = { FieldIcon(ItemIcons.forItem("choicescarf")) })
    }
    SwitchRow("Field") {
        PixelFilterChip("Trick Room", s.trickRoom, { onChange(s.copy(trickRoom = !s.trickRoom)) }, leading = { FieldIcon(FieldIcons.trickRoom) })
    }
    SwitchRow("Weather") {
        Weather.entries.drop(1).forEach { w ->
            PixelFilterChip(weatherWord(w), weather == w, { onChange(s.copy(weather = if (weather == w) Weather.NONE else w)) }, leading = { FieldIcons.of(w)?.let { FieldIcon(it) } })
        }
    }
    SwitchRow("Terrain") {
        Terrain.entries.drop(1).forEach { t ->
            PixelFilterChip(terrainWord(t).removeSuffix(" Terrain"), terrain == t, { onChange(s.copy(terrain = if (terrain == t) Terrain.NONE else t)) }, Modifier.spoken(terrainWord(t)), leading = { FieldIcons.of(t)?.let { FieldIcon(it) } })
        }
    }
}

private fun Modifier.spoken(words: String) = semantics { contentDescription = words }

/** A muted label column, then the chips; every label is as wide, so the chips line up. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SwitchRow(label: String, chips: @Composable () -> Unit) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.widthIn(min = 54.dp * LocalDensity.current.fontScale), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) { chips() }
}

/** Sprite, name and what the Speed rests on, then the Speed with "Tie" under it. Yours: a raised fill, an icon and the word. */
@Composable
private fun SpeedRowView(r: SpeedRow, onEdit: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    val slot = r.line.slot
    val species = r.line.species
    val fg = c.onSurface
    val muted = c.onSurfaceVariant
    val words = speedRowSpoken(r)
    Row(
        Modifier.fillMaxWidth().background(if (slot != null) c.surfaceContainerHigh else Color.Transparent, PixelShapes.c2)
            .then(if (slot != null) Modifier.clickable { onEdit(slot) } else Modifier)
            .clearAndSetSemantics {
                contentDescription = words
                if (slot != null) { role = Role.Button; onClick("Edit ${displayName(species)}") { onEdit(slot); true } }
            }
            .heightIn(min = Dense.spriteRowMin).padding(horizontal = Spacing.xs, vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteSlot(species.spriteId, species.types.first(), Dense.listSprite, shiny = LocalSlotShiny.current(slot), contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(breakAfterHyphen(displayName(species)), style = t.cardTitle, color = fg)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (slot != null) PixelIcon(PixelIcons.user, null, Modifier.padding(top = 2.dp), tint = fg)
                Text((listOfNotNull("Yours".takeIf { slot != null }) + r.details).joinToString(", ") { it.replace(" SP", "\u00A0SP") }, style = t.body, color = muted)
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(r.speed.toString(), style = t.numberDense, color = fg, maxLines = 1, softWrap = false)
            if (r.tiedWith.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(PixelIcons.compare, null, tint = fg)
                Text("Tie", style = t.body, color = fg, maxLines = 1, softWrap = false)
            }
        }
    }
}
