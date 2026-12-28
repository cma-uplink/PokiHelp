package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Item
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.CHOSEN_EYEBROW
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.ItemTile
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.PickerDialogPreview
import app.pokihelp.core.designsystem.components.PinnedChoice
import app.pokihelp.core.designsystem.components.listRowHeight
import app.pokihelp.core.designsystem.components.longPressAction
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.feature.calc.FitText
import app.pokihelp.feature.teams.MEGA_INFO
import app.pokihelp.feature.teams.NotInChampionsNote
import app.pokihelp.feature.teams.PickRow
import app.pokihelp.feature.teams.previewTeamData
import app.pokihelp.feature.teams.valueInk

/**
 * The team editor's item picker (wave 4): the search, one compact row of category chips ([ItemFilterRow]; nothing picked = every
 * item), the current item pinned in its own block with a × to take it off ([ChosenItem]; one undo step, as any change), then the
 * Pokémon's own Mega Stones, [FOR_THIS_SLOT] (every item players run on this Pokémon, by share; "Popular" by rank where there are only
 * [popular] ids), the category sections ([itemSectionsFor]) and what Champions lacks. Search and the chip combine. Each row is the
 * item's art, its name and one line: its effect, "Held by X · Move" when a teammate holds it (Item Clause: the caller confirms the
 * move first, [ItemMove]), or, on a Mega Stone while [megaMate] is already a Mega, that line ([megaTakenLine]). A long press shows
 * the whole effect. The share column says whose numbers they are under [FOR_THIS_SLOT]'s header ("Share of its sets · live", A10);
 * the source's credit ends the list, once (A4/A8). Search reads names, then descriptions. [items] is the slot's own list, so only
 * its own Mega Stones show.
 */
@Composable
internal fun SetItemSheet(
    items: List<Item>, current: String?, megaTypes: Map<String, List<String>>, usage: SlotUsage?, held: (String) -> String?,
    notInChampions: Set<String>, stones: Set<String>, onPick: (String?) -> Unit, onDismiss: () -> Unit, suggested: @Composable ColumnScope.() -> Unit = {},
    popular: List<String> = emptyList(), megaMate: String? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var open by rememberSaveable { mutableStateOf<String?>(null) } // the row a long press opened to its whole effect
    var filter by rememberSaveable { mutableStateOf<ItemCategory?>(null) }
    val ranked = usage?.items.orEmpty().isEmpty()
    // Usage with shares, else the top items by rank (the calc): rank n weighs -n, so the order holds and no share is shown.
    val top = remember(items, usage, popular) {
        usage?.items?.takeIf { it.isNotEmpty() } ?: items.associateBy { it.id }.let { byId -> popular.mapNotNull(byId::get).mapIndexed { i, it -> it to -i.toDouble() } }
    }
    val popularIds = remember(top) { top.mapTo(HashSet()) { it.first.id } }
    val chips = remember(items, stones, popularIds, notInChampions) { itemFilterChips(items.filter { it.id !in notInChampions }, stones, popularIds) }
    val sections = remember(items, query, top, stones, notInChampions, current, filter) {
        if (query.isBlank()) itemSectionsFor(items, top, stones, notInChampions, current, filter, if (ranked) POPULAR_SECTION else FOR_THIS_SLOT)
            .map { it.first as String? to it.second }
        else listOf<Pair<String?, List<Item>>>(null to itemSearch(items, query, current).filter { inItemCategory(it, filter, stones, popularIds) })
    }
    val share = remember(usage) { usage?.items.orEmpty().associate { it.first.id to it.second } }
    val chosen = remember(items, current) { current?.let { id -> items.firstOrNull { it.id == id } ?: Item(id, id, "") } }
    SetPickerSheet(
        "Choose item", PickerControls(query, { query = it }, "Search ${items.size} items"), sections, { it.id }, noMatchText("item", filter != null), onDismiss,
        onClearFilters = if (filter != null) { { filter = null } } else null,
        filters = { if (chips.size > 1) ItemFilterRow(chips, filter) { filter = it } },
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
        val mega = megaMate?.takeIf { item.id in stones }
        ItemRow(item, megaTypes[item.id], s, available, held(item.id), item.id == open, { onPick(item.id) }, { open = if (open == item.id) null else item.id }, mega)
    }
}

/** Row label for the category chips; TalkBack and the "+N ▾" pop-up use it as the title. */
internal const val ITEM_FILTER_TITLE = "Item type"

/**
 * The item picker's one filter line (owner rule: no wasted space): the [chips] that fit, then "+N ▾" for the centred pop-up with all
 * of them. One choice: a tap picks a category, a tap on the picked one clears it (no "All" chip: nothing picked is every item).
 */
@Composable
internal fun ItemFilterRow(chips: List<ItemCategory>, picked: ItemCategory?, onPick: (ItemCategory?) -> Unit) = LabelGroup(pixel = false) {
    CompactFilterRow(
        null, chips.map { c -> FilterOption(c.label, c == picked, { onPick(if (c == picked) null else c) }) },
        single = true, title = ITEM_FILTER_TITLE,
    )
}

/**
 * One item row: the art, the name, and one line under it: "Not in Champions yet", the teammate that holds it ([HeldByLine], with the
 * tag that says a tap moves it), or the effect, which shrinks to the floor and then ends in "…". [open] (a long press) shows the whole
 * effect, wrapped. [share] sits at the end. TalkBack reads the row as one sentence ([itemRowSpoken]).
 */
@Composable
internal fun ItemRow(
    item: Item, megaTypes: List<String>?, share: Double?, available: Boolean, mate: String?, open: Boolean, onPick: () -> Unit, onOpen: () -> Unit,
    megaMate: String? = null,
) {
    val t = MaterialTheme.pokiType
    PickRow(
        false, onPick, enabled = available, minHeight = listRowHeight(),
        modifier = if (item.desc.isNotEmpty()) Modifier.longPressAction(if (open) HIDE_EFFECT else SHOW_EFFECT, onOpen) else Modifier,
        spoken = itemRowSpoken(item, share, available, mate, megaMate),
        leading = { ItemTile(item.id, megaTypes, Modifier.alpha(if (available) 1f else 0.4f)) },
        trailing = share?.let { s -> { Text("${sharePercent(s)}%", style = t.numberDense, color = valueInk(onSelection = false), maxLines = 1, softWrap = false) } },
    ) { muted ->
        FitText(item.name, t.cardTitle, color = if (available) Color.Unspecified else muted)
        when {
            !available -> NotInChampionsNote(muted)
            mate != null -> HeldByLine(mate, muted)
            megaMate != null -> MegaTakenLine(megaMate)
            !open && item.desc.isNotEmpty() -> Text(item.desc, style = t.caption, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (open && available && item.desc.isNotEmpty()) Text(item.desc, style = t.caption, color = muted)
    }
}

/** The long press on an item or nature row: what TalkBack offers. */
internal const val SHOW_EFFECT = "Show the whole effect"
internal const val HIDE_EFFECT = "Hide the whole effect"

/**
 * An item row read aloud, one sentence: "Life Orb, 63% of its sets, held by Incineroar, choosing it moves it to this Pokémon (Item
 * Clause): <effect>". A Mega Stone while [megaMate] is a Mega says so, and that only one can Mega Evolve per battle.
 */
internal fun itemRowSpoken(item: Item, share: Double?, available: Boolean, mate: String?, megaMate: String? = null): String = buildString {
    append(item.name)
    if (!available) append(", not in Champions yet")
    share?.let { append(", ${sharePercent(it)}% of its sets") }
    if (mate != null) append(", held by $mate, choosing it moves it to this Pokémon (Item Clause)")
    else if (megaMate != null) append(", the team already has a Mega: $megaMate. $MEGA_INFO")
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
        if (item.desc.isNotEmpty()) Text(item.desc, style = t.caption, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * The amber "!", [heldByLine] and the small [MOVE_TAG] on one line: the name part shrinks to the floor, then ends in "…", so the
 * tag that says what a tap does always shows. Read as [heldBySpoken].
 */
@Composable
internal fun HeldByLine(mate: String, muted: Color = MaterialTheme.colorScheme.onSurfaceVariant) = Row(
    Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = heldBySpoken(mate) },
    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val t = MaterialTheme.pokiType
    val watch = MaterialTheme.pokiColors.warning
    PixelGlyph(Glyphs.watch, tint = watch)
    Text(heldByLine(mate), Modifier.weight(1f, fill = false), style = t.caption, color = watch, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(
        MOVE_TAG, Modifier.pixelBorder(width = 1.dp, color = muted, shape = PixelShapes.c2).padding(horizontal = 4.dp, vertical = 1.dp),
        style = t.caption, color = muted, maxLines = 1, softWrap = false,
    )
}

/**
 * The amber "!" and [megaTakenLine] on a Mega Stone's row while a teammate is already a Mega: legal, but only one can Mega Evolve per
 * battle ([MEGA_INFO], said with it).
 */
@Composable
internal fun MegaTakenLine(mate: String) = Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
    val watch = MaterialTheme.pokiColors.warning
    PixelGlyph(Glyphs.watch, tint = watch)
    Text(megaTakenLine(mate), Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.caption, color = watch, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** The line on a Mega Stone's row while [mate] is already the team's Mega. */
internal fun megaTakenLine(mate: String) = "Team already has a Mega: $mate"

/** The line on a row whose item a teammate holds (Item Clause allows one of each). */
internal fun heldByLine(mate: String) = "Held by $mate"

/** The tag after [heldByLine]: a tap moves the item here, after a confirm. */
internal const val MOVE_TAG = "Move"

/** [heldByLine] for TalkBack, with the rule named (no "tap": TalkBack names the action itself). */
internal fun heldBySpoken(mate: String) = "Held by $mate. Item Clause: choosing it moves it to this Pokémon"

@Composable
internal fun ItemPickerPreview(dark: Boolean) = PickerDialogPreview("Choose item", dark) {
    run {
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
        PickerSheetBody(
            PickerControls("", {}, "Search ${all.size} items"), sections, { it.id }, "No item matches",
            note = { h -> if (h == FOR_THIS_SLOT) ShareCaption(shareLabel(true, ""), Modifier.padding(bottom = 4.dp)) },
            pinned = { byId["lifeorb"]?.let { ChosenItem(it, null, 0.63, {}, Modifier.padding(top = 4.dp, bottom = 8.dp)) } },
            filters = { ItemFilterRow(itemFilterChips(all, emptySet(), share.keys), null) {} },
        ) { item ->
            ItemRow(item, null, share[item.id], true, if (item.id == "sitrusberry") "Incineroar" else null, false, {}, {})
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 740, fontScale = 1.3f) @Composable private fun ItemPickerSmall() = ItemPickerPreview(false)
@Preview(showBackground = true, widthDp = 360, heightDp = 740, fontScale = 1.3f, backgroundColor = 0xFF121430) @Composable private fun ItemPickerSmallDark() = ItemPickerPreview(true)
