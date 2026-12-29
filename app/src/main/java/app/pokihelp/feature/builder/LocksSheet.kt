package app.pokihelp.feature.builder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.filterLabelWidth
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.feature.teams.brainui.EngineSheetBody
import app.pokihelp.feature.teams.brainui.EngineWayOn
import app.pokihelp.feature.teams.page.FixSprite

internal const val LOCKS_TITLE = "What must stay?"
internal const val LOCKS_HELP = "The builder never changes what is locked. A lock on any part also keeps the Pokémon."

/** The locks of the whole team, one row a Pokémon: the padlock keeps its whole set, a tap on the row opens its parts, each with its own lock. */
@Composable
internal fun LocksSheet(slots: List<TeamSlot>, data: GameData, onSlots: (List<TeamSlot>) -> Unit, onDismiss: () -> Unit, startOpen: Int? = null) {
    var open by rememberSaveable { mutableStateOf(startOpen) }
    PixelBottomSheet(onDismiss, title = LOCKS_TITLE) {
        EngineSheetBody(bottom = { EngineWayOn("Done", onDismiss) }) {
            Text(LOCKS_HELP, Modifier.padding(bottom = Spacing.xs), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            slots.forEachIndexed { i, slot ->
                if (slot.speciesId != null) {
                    LockRow(slot, data, open == i, { open = if (open == i) null else i }) { new -> onSlots(slots.toMutableList().also { it[i] = new }) }
                    PixelDivider()
                }
            }
        }
    }
}

@Composable
private fun LockRow(slot: TeamSlot, data: GameData, open: Boolean, onOpen: () -> Unit, onSlot: (TeamSlot) -> Unit) = Column {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val name = slotName(data, slot)
    val whole = wholeLocked(slot)
    val fire = rememberFeedback()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).heightIn(min = 56.dp).semantics(mergeDescendants = true) { stateDescription = if (open) "Expanded" else "Collapsed" }
                .pixelClickable(role = Role.Button, onClickLabel = if (open) "Close its parts" else "Lock single parts", onClick = onOpen).padding(vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            FixSprite(data, slot, size = Sprites.row)
            Column(Modifier.weight(1f)) {
                Text(name, Modifier.realName(name), style = t.cardTitle)
                Text(lockWords(slot), style = t.caption, color = soft)
            }
            PixelGlyph(if (open) Glyphs.chevronUp else Glyphs.chevronDown, tint = soft)
        }
        Box(
            Modifier.size(48.dp).toggleable(whole, role = Role.Checkbox) { fire(Feedback.Tap); onSlot(lockWhole(slot, it)) }.semantics { contentDescription = "Lock the whole set of $name" },
            contentAlignment = Alignment.Center,
        ) { PixelGlyph(if (whole) Glyphs.lock else Glyphs.unlock, tint = if (whole) MaterialTheme.colorScheme.onSurface else soft) }
    }
    if (open) {
        val on = lockedParts(slot)
        fun option(part: LockPart, value: String?) = value?.let { v ->
            FilterOption(v, part in on, { onSlot(withLock(slot, part, part !in on)) }, spoken = "Lock $v")
        }
        val set = listOfNotNull(
            option(LockPart.POKEMON, LockPart.POKEMON.label), option(LockPart.ITEM, slot.item?.let { data.itemsById[it]?.name ?: it }), option(LockPart.ABILITY, slot.ability?.let { id -> data.abilitiesById[id]?.name ?: id }),
            option(LockPart.NATURE, slot.nature.displayName), option(LockPart.POINTS, LockPart.POINTS.label),
        )
        val moves = slot.moves.mapIndexedNotNull { i, m -> option(LockPart.entries[LockPart.MOVE1.ordinal + i], m?.let { data.movesById[it]?.name ?: it }) }
        val width = filterLabelWidth(listOf("Set", "Moves"))
        CompactFilterRow("Set", set, labelWidth = width, title = "Keep on $name", pickedFirst = false)
        if (moves.isNotEmpty()) CompactFilterRow("Moves", moves, Modifier.padding(bottom = Spacing.xs), labelWidth = width, title = "Moves to keep on $name")
    }
}
