package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Surface
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.feature.teams.previewTeamData
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Item
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.feature.teams.ItemTile
import app.pokihelp.feature.teams.NotInChampionsNote
import app.pokihelp.feature.teams.PickRow
import app.pokihelp.feature.teams.valueInk
import app.pokihelp.feature.calc.FitText
import app.pokihelp.feature.calc.ToneGlyph
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.pixelBorder
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/**
 * The team editor's item picker (spec 29, B29): [FOR_THIS_SLOT] first (the held item, then this Pokémon's top three by share),
 * [ALSO_USED], then groups (Choice, Berries, Boosts, Stones, Defensive, Utility), then what Champions lacks. The shares say whose
 * they are under each used group's header ("Share of its sets · live", A10); the source's credit ends the list, once (A4/A8). Search reads names, then descriptions. [held] names the teammate
 * that already holds an item (Item Clause): its row says a tap moves it, and the caller confirms the move first ([ItemMove]).
 * [items] is the slot's own list, so only its own Mega Stones show.
 */
@Composable
internal fun SetItemSheet(
    items: List<Item>, current: String?, megaTypes: Map<String, List<String>>, usage: SlotUsage?, held: (String) -> String?,
    notInChampions: Set<String>, stones: Set<String>, onPick: (String?) -> Unit, onDismiss: () -> Unit, suggested: @Composable ColumnScope.() -> Unit = {},
) {
    var query by rememberSaveable { mutableStateOf("") }
    val sections = remember(items, query, usage, stones, notInChampions, current) {
        if (query.isBlank()) itemSectionsFor(items, usage?.items.orEmpty(), stones, notInChampions, current).map { it.first as String? to it.second }
        else listOf<Pair<String?, List<Item>>>(null to searchItems(items, query))
    }
    val share = remember(usage) { usage?.items.orEmpty().associate { it.first.id to it.second } }
    SetPickerSheet(
        "Choose item", PickerControls(query, { query = it }, "Search ${items.size} items"), sections, { it.id }, noMatchText("item", false), onDismiss,
        clear = if (current != null) "No item" to { onPick(null) } else null,
        top = suggested,
        note = { header ->
            if (usage != null && (header == FOR_THIS_SLOT || header == ALSO_USED) && sections.firstOrNull { it.first == header }?.second.orEmpty().any { it.id in share }) {
                ShareCaption(shareLabel(usage.live, usage.source), Modifier.padding(bottom = 4.dp))
            }
        },
        footer = { if (usage != null && share.isNotEmpty()) UsageSourceLine(usage.live, usage.source, Modifier.padding(top = 16.dp)) },
    ) { item ->
        val available = item.id !in notInChampions
        val mate = held(item.id)
        val t = MaterialTheme.pokiType
        PickRow(
            item.id == current, { onPick(item.id) }, enabled = available, minHeight = 72.dp,
            leading = { ItemTile(item.id, megaTypes[item.id], Modifier.alpha(if (available) 1f else 0.4f)) },
            trailing = share[item.id]?.takeIf { available }?.let { s -> { Text("${Math.round(s * 100)}%", style = t.numberMid, color = valueInk(onSelection = item.id == current)) } },
        ) { muted ->
            Text(item.name, style = t.body, fontWeight = FontWeight.SemiBold, color = if (available) Color.Unspecified else muted)
            if (!available) NotInChampionsNote(muted)
            // The whole description wraps: it is how the player tells items apart.
            if (item.desc.isNotEmpty()) Text(item.desc, style = t.body, color = muted)
            // Wave 3, items 7 and 8: the amber "!" and one line that shrinks, then ends in "…". A tap moves the item here after a
            // confirm that explains the Item Clause (owner, 2026-12-26), so the line says what the tap does.
            if (mate != null) HeldByLine(mate, muted)
        }
    }
}

/**
 * The amber "!", [heldByLine] and the small [MOVE_TAG] on one line: the name part shrinks to the floor, then ends in "…", so the
 * tag that says what a tap does always shows. Read as [heldBySpoken].
 */
@Composable
internal fun HeldByLine(mate: String, muted: Color = MaterialTheme.colorScheme.onSurfaceVariant) = Row(
    Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = heldBySpoken(mate) },
    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val t = MaterialTheme.pokiType
    ToneGlyph(StatusTone.WARN)
    FitText(heldByLine(mate), t.body, Modifier.weight(1f, fill = false))
    Text(
        MOVE_TAG, Modifier.pixelBorder(width = 1.dp, color = muted, shape = PixelShapes.c2).padding(horizontal = 4.dp, vertical = 1.dp),
        style = t.caption, color = muted, maxLines = 1, softWrap = false,
    )
}

/** The line on a row whose item a teammate holds (Item Clause allows one of each). */
internal fun heldByLine(mate: String) = "Held by $mate"

/** The tag after [heldByLine]: a tap moves the item here, after a confirm. */
internal const val MOVE_TAG = "Move"

/** [heldByLine] for TalkBack, with the rule named (no "tap": TalkBack names the action itself). */
internal fun heldBySpoken(mate: String) = "Held by $mate. Item Clause: choosing it moves it to this Pokémon"

@Composable
internal fun ItemPickerPreview(dark: Boolean) = PokiHelpTheme(darkTheme = dark) {
    Surface {
        val items = previewTeamData.items
        val sections = listOf<Pair<String?, List<Item>>>(FOR_THIS_SLOT to items)
        Column(Modifier.height(520.dp)) {
            PickerSheetBody(PickerControls("", {}, "Search ${items.size} items"), sections, { it.id }, "No item matches") { item ->
                PickRow(item.id == "lifeorb", {}, minHeight = 72.dp, leading = { ItemTile(item.id, null) }, trailing = { Text("63%", style = MaterialTheme.pokiType.numberMid, color = valueInk(item.id == "lifeorb")) }) { muted ->
                    Text(item.name, style = MaterialTheme.pokiType.body, fontWeight = FontWeight.SemiBold)
                    HeldByLine("Incineroar", muted)
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f) @Composable private fun ItemPickerSmall() = ItemPickerPreview(false)
@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f, backgroundColor = 0xFF121430) @Composable private fun ItemPickerSmallDark() = ItemPickerPreview(true)
