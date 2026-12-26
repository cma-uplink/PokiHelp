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
import app.pokihelp.core.designsystem.components.CHOSEN_EYEBROW
import app.pokihelp.core.designsystem.components.PinnedChoice
import app.pokihelp.core.designsystem.components.longPressAction
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.pixelBorder
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/**
 * The team editor's item picker (wave 4): the search, the current item pinned in its own block with a × to take it off
 * ([ChosenItem]; one undo step, as any change), then [FOR_THIS_SLOT] (every item players run on this Pokémon, by share), the
 * category groups (Choice, Berries, Boosts, Stones, Defensive, Utility) and what Champions lacks. Each row is the item's art, its
 * name and one line: its effect, or "Held by X · Move" when a teammate holds it (Item Clause: the caller confirms the move first,
 * [ItemMove]). A long press shows the whole effect. The share column says whose numbers they are under [FOR_THIS_SLOT]'s header
 * ("Share of its sets · live", A10); the source's credit ends the list, once (A4/A8). Search reads names, then descriptions.
 * [items] is the slot's own list, so only its own Mega Stones show.
 */
@Composable
internal fun SetItemSheet(
    items: List<Item>, current: String?, megaTypes: Map<String, List<String>>, usage: SlotUsage?, held: (String) -> String?,
    notInChampions: Set<String>, stones: Set<String>, onPick: (String?) -> Unit, onDismiss: () -> Unit, suggested: @Composable ColumnScope.() -> Unit = {},
) {
    var query by rememberSaveable { mutableStateOf("") }
    var open by rememberSaveable { mutableStateOf<String?>(null) } // the row a long press opened to its whole effect
    val sections = remember(items, query, usage, stones, notInChampions, current) {
        if (query.isBlank()) itemSectionsFor(items, usage?.items.orEmpty(), stones, notInChampions, current).map { it.first as String? to it.second }
        else listOf<Pair<String?, List<Item>>>(null to itemSearch(items, query, current))
    }
    val share = remember(usage) { usage?.items.orEmpty().associate { it.first.id to it.second } }
    val chosen = remember(items, current) { current?.let { id -> items.firstOrNull { it.id == id } ?: Item(id, id, "") } }
    SetPickerSheet(
        "Choose item", PickerControls(query, { query = it }, "Search ${items.size} items"), sections, { it.id }, noMatchText("item", false), onDismiss,
        top = suggested,
        note = { header ->
            if (usage != null && header == FOR_THIS_SLOT && sections.firstOrNull { it.first == header }?.second.orEmpty().any { it.id in share }) {
                ShareCaption(shareLabel(usage.live, usage.source), Modifier.padding(bottom = 4.dp))
            }
        },
        pinned = { chosen?.let { ChosenItem(it, megaTypes[it.id], share[it.id], { onPick(null) }, Modifier.padding(top = 4.dp, bottom = 8.dp)) } },
        footer = { if (usage != null && share.isNotEmpty()) UsageSourceLine(usage.live, usage.source, Modifier.padding(top = 16.dp)) },
    ) { item ->
        val available = item.id !in notInChampions
        val s = share[item.id]?.takeIf { available }
        ItemRow(item, megaTypes[item.id], s, available, held(item.id), item.id == open, { onPick(item.id) }, { open = if (open == item.id) null else item.id })
    }
}

/**
 * One item row: the art, the name, and one line under it: "Not in Champions yet", the teammate that holds it ([HeldByLine], with the
 * tag that says a tap moves it), or the effect, which shrinks to the floor and then ends in "…". [open] (a long press) shows the whole
 * effect, wrapped. [share] sits at the end. TalkBack reads the row as one sentence ([itemRowSpoken]).
 */
@Composable
internal fun ItemRow(
    item: Item, megaTypes: List<String>?, share: Double?, available: Boolean, mate: String?, open: Boolean, onPick: () -> Unit, onOpen: () -> Unit,
) {
    val t = MaterialTheme.pokiType
    PickRow(
        false, onPick, enabled = available, minHeight = 56.dp,
        modifier = if (item.desc.isNotEmpty()) Modifier.longPressAction(if (open) HIDE_EFFECT else SHOW_EFFECT, onOpen) else Modifier,
        spoken = itemRowSpoken(item, share, available, mate),
        leading = { ItemTile(item.id, megaTypes, Modifier.alpha(if (available) 1f else 0.4f)) },
        trailing = share?.let { s -> { Text("${sharePercent(s)}%", style = t.numberMid, color = valueInk(onSelection = false), maxLines = 1, softWrap = false) } },
    ) { muted ->
        FitText(item.name, t.body, color = if (available) Color.Unspecified else muted, fontWeight = FontWeight.SemiBold)
        when {
            !available -> NotInChampionsNote(muted)
            mate != null -> HeldByLine(mate, muted)
            !open && item.desc.isNotEmpty() -> FitText(item.desc, t.body, color = muted)
        }
        if (open && available && item.desc.isNotEmpty()) Text(item.desc, style = t.body, color = muted)
    }
}

/** The long press on an item or nature row: what TalkBack offers. */
internal const val SHOW_EFFECT = "Show the whole effect"
internal const val HIDE_EFFECT = "Hide the whole effect"

/** An item row read aloud, one sentence: "Life Orb, 63% of its sets, held by Incineroar, choosing it moves it to this Pokémon (Item Clause): <effect>". */
internal fun itemRowSpoken(item: Item, share: Double?, available: Boolean, mate: String?): String = buildString {
    append(item.name)
    if (!available) append(", not in Champions yet")
    share?.let { append(", ${sharePercent(it)}% of its sets") }
    if (mate != null) append(", held by $mate, choosing it moves it to this Pokémon (Item Clause)")
    if (item.desc.isNotEmpty()) append(": ").append(item.desc)
}

/**
 * The item a slot holds, pinned over the list: the [CHOSEN_EYEBROW] block with its art, name, share and one line of effect, and a ×
 * that takes it off (no item).
 */
@Composable
internal fun ChosenItem(item: Item, megaTypes: List<String>?, share: Double?, onClear: () -> Unit, modifier: Modifier = Modifier) {
    val t = MaterialTheme.pokiType
    PinnedChoice(
        "Chosen: " + itemRowSpoken(item, share, true, null), modifier, onClear, clearSpoken = "Remove ${item.name}",
        leading = { ItemTile(item.id, megaTypes) },
    ) { muted ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FitText(item.name, t.body, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            share?.let { Text("${sharePercent(it)}%", style = t.numberMid, color = valueInk(onSelection = true), maxLines = 1, softWrap = false) }
        }
        if (item.desc.isNotEmpty()) FitText(item.desc, t.body, color = muted)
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
        val all = previewTeamData.items + listOf(
            Item("choicescarf", "Choice Scarf", "Holder's Speed is 1.5×, but it can only select the first move it executes."),
            Item("focussash", "Focus Sash", "If holder's HP is full, will survive an attack that would KO it with 1 HP. Single use."),
            Item("assaultvest", "Assault Vest", "Holder's Sp. Def is 1.5×, but it can only select damaging moves."),
            Item("leftovers", "Leftovers", "At the end of every turn, holder restores 1/16 of its max HP."),
            Item("rockyhelmet", "Rocky Helmet", "If holder is hit by a contact move, the attacker loses 1/6 of its max HP."),
            Item("lumberry", "Lum Berry", "Holder cures itself if it has a non-volatile status or is confused. Single use."),
        )
        val byId = all.associateBy { it.id }
        val share = mapOf("sitrusberry" to 0.41, "choicescarf" to 0.12)
        val sections = itemSectionsFor(all, share.mapNotNull { (id, s) -> byId[id]?.let { it to s } }, emptySet(), emptySet(), "lifeorb")
            .map { it.first as String? to it.second }
        Column(Modifier.height(640.dp)) {
            PickerSheetBody(
                PickerControls("", {}, "Search ${all.size} items"), sections, { it.id }, "No item matches",
                note = { h -> if (h == FOR_THIS_SLOT) ShareCaption(shareLabel(true, ""), Modifier.padding(bottom = 4.dp)) },
                pinned = { byId["lifeorb"]?.let { ChosenItem(it, null, 0.63, {}, Modifier.padding(top = 4.dp, bottom = 8.dp)) } },
            ) { item ->
                ItemRow(item, null, share[item.id], true, if (item.id == "sitrusberry") "Incineroar" else null, false, {}, {})
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f) @Composable private fun ItemPickerSmall() = ItemPickerPreview(false)
@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f, backgroundColor = 0xFF121430) @Composable private fun ItemPickerSmallDark() = ItemPickerPreview(true)
