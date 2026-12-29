package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.art.CategoryBadge
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.TYPE_ICON_32
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.MOVE_CATEGORY_SYMBOL
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.listRowHeight
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.SlotView
import app.pokihelp.feature.teams.abilityIds

/** "Which Mega?" (T10c), for a Pokémon with two Mega Stones: each Mega with its types, its stone and its ability. */
@Composable
internal fun WhichMegaDialog(data: GameData, view: SlotView, onPick: (stone: String) -> Unit, onDismiss: () -> Unit) = PickerDialog("Which Mega?", onDismiss) { WhichMegaBody(data, view) { onDismiss(); onPick(it) } }

@Composable
internal fun ColumnScope.WhichMegaBody(data: GameData, view: SlotView, onPick: (stone: String) -> Unit) {
    val t = MaterialTheme.pokiType
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        megaToggle(view)?.stones.orEmpty().forEachIndexed { i, stone ->
            val mega = data.species.firstOrNull { it.megaItem == stone } ?: return@forEachIndexed
            if (i > 0) PixelDivider()
            Row(
                Modifier.fillMaxWidth().heightIn(min = listRowHeight()).pixelClickable(role = Role.Button) { onPick(stone) }.padding(vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                SpriteSlot(mega.spriteId, mega.types.first(), Dense.listSprite, contentDescription = null)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(displayName(mega), Modifier.weight(1f, fill = false), style = t.cardTitle)
                        mega.types.forEach { TypeIcon(it, nameOnLongPress = false) }
                    }
                    val ability = abilityIds(mega).firstOrNull()?.let { data.abilitiesById[it]?.name ?: it }
                    Text(listOfNotNull(data.itemsById[stone]?.name ?: stone, ability).joinToString(" · "), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * "Replace which move?" (T10e): a tip's move has no free place. A locked move is dimmed and can't be chosen. With [onUnlock] the move comes
 * from another page ("Where does Protect go?"): the free places are listed too, and a tap on a locked move unlocks it first.
 */
@Composable
internal fun ReplaceMoveDialog(data: GameData, slot: TeamSlot, moveId: String, onPick: (Int) -> Unit, onUnlock: ((Int) -> Unit)? = null, onDismiss: () -> Unit) =
    PickerDialog(if (onUnlock == null) "Replace which move?" else "Where does ${data.movesById[moveId]?.name ?: moveId} go?", onDismiss) { ReplaceMoveBody(data, slot, moveId, onPick, onUnlock) }

@Composable
internal fun ColumnScope.ReplaceMoveBody(data: GameData, slot: TeamSlot, moveId: String, onPick: (Int) -> Unit, onUnlock: ((Int) -> Unit)? = null) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        if (onUnlock == null) Text("${data.movesById[moveId]?.name ?: moveId} goes in its place", Modifier.padding(bottom = 4.dp), style = t.body, color = soft)
        slot.moves.withIndex().filter { it.value != null }.forEachIndexed { n, (i, id) ->
            val m = data.movesById[id] ?: return@forEachIndexed
            val locked = i in slot.keep
            if (n > 0) PixelDivider()
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).alpha(if (locked && onUnlock == null) LOCKED_ALPHA else 1f)
                    .then(
                        when {
                            !locked -> Modifier.pixelClickable(role = Role.Button) { onPick(i) }
                            onUnlock != null -> Modifier.pixelClickable(role = Role.Button, onClickLabel = "Unlock it first") { onUnlock(i) }.semantics { stateDescription = "Locked" }
                            else -> Modifier.semantics(mergeDescendants = true) { disabled(); stateDescription = "Locked" }
                        },
                    )
                    .padding(top = 6.dp, bottom = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                TypeIcon(m.type, size = TYPE_ICON_32, nameOnLongPress = false)
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(m.name, Modifier.weight(1f, fill = false), style = t.cardTitle)
                    CategoryBadge(m.category, size = MOVE_CATEGORY_SYMBOL)
                }
                if (locked) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    PixelGlyph(Glyphs.lock)
                    Text(if (onUnlock == null) "Locked" else "Tap to unlock", style = t.caption)
                } else if (m.power > 0) Text("${m.power} BP", style = t.numberDense, color = soft, maxLines = 1, softWrap = false)
            }
        }
        if (onUnlock != null) slot.moves.indices.filter { slot.moves[it] == null }.forEach { i ->
            PixelDivider()
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button) { onPick(i) }, verticalAlignment = Alignment.CenterVertically) {
                Text("Move ${i + 1}", Modifier.weight(1f), style = t.cardTitle)
                Text("Empty", style = t.caption, color = soft)
            }
        }
    }
}
/** How much of a locked move is drawn. */
private const val LOCKED_ALPHA = 0.45f
