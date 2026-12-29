package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.BeforeAfterLine
import app.pokihelp.core.designsystem.components.ItemTile
import app.pokihelp.core.designsystem.components.LeadRow
import app.pokihelp.core.designsystem.components.LoadingDots
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDialog
import app.pokihelp.core.designsystem.components.PixelDialogSurface
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SelectedRow
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.meta.liveHeaderText
import app.pokihelp.feature.teams.PickRow
import app.pokihelp.feature.teams.brainui.megaStoneUsers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val NO_ITEM = "No item"
internal const val FINDING_REPLACEMENT = "Finding an item…"
internal const val ITEM_CLAUSE_LINE = "Only one Pokémon can hold each item (Item Clause)."
internal const val LEAVES_EMPTY = "Leaves the slot empty"

/** "Move Life Orb?" */
internal fun moveItemTitle(item: String) = "Move $item?"

/** One of the two Pokémon in the question: its name and picture, and the item it holds now (null: none). */
internal data class ItemHolder(val name: String, val spriteId: String?, val type: String, val item: String?, val shiny: Boolean = false)

/**
 * The confirm step of an Item Clause move ([ItemMove], T15): what the two Pokémon hold before and after. The replacement for the previous
 * holder is worked out here, on the team as it would be after the move: [brain]'s item advice first, then what [mostUsedOf] it holds.
 * "Move" hands the chosen replacement (null: no item) to [onMove]. Cancel, Back or a tap outside changes nothing.
 */
@Composable
internal fun ItemMoveDialog(
    move: ItemMove, slots: List<TeamSlot>, data: GameData, brain: TeamBrain?, megaTypes: Map<String, List<String>>,
    mostUsedOf: (TeamSlot) -> Pair<MostUsed, String>?, onMove: (String?) -> Unit, onDismiss: () -> Unit,
) {
    val trial = remember(move, slots) { itemMoveTrial(slots, move) }
    val previous = trial[move.from]
    val used = remember(previous, mostUsedOf) { mostUsedOf(previous) }
    val stones = remember(data) { megaStoneUsers(data) }
    val picks by produceState<List<ReplacementPick>?>(null, trial, brain, used) {
        val advice = brain?.let { b ->
            withContext(Dispatchers.Default) {
                try { b.itemsFor(trial, move.from, 12) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
            }
        }
        value = replacementPicks(trial, move, data, advice, used?.first, stones, blocked = (brain as? DefaultTeamBrain)?.bans?.items.orEmpty())
    }
    fun holder(i: Int, from: List<TeamSlot>): ItemHolder {
        val s = from[i]
        val sp = s.speciesId?.let(data.speciesById::get)
        return ItemHolder(sp?.let { displayName(it) }.orEmpty(), sp?.spriteId, sp?.types?.firstOrNull() ?: "normal", s.item?.let { data.itemsById[it]?.name ?: it }, s.shiny)
    }
    PixelDialog(onDismiss) {
        ItemMoveBody(
            data.itemsById[move.itemId]?.name ?: move.itemId, holder(move.from, slots), holder(move.to, slots),
            picks, megaTypes, used?.let { it.first.live to it.second }, onMove, onDismiss,
        )
    }
}

/**
 * The dialog's content. [to] gets [item], [from] gives it up for the first of [picks] (null while it is worked out) or the one chosen from
 * the list that opens in place, where "No item" stands last. [source]: the usage numbers' credit (live, label), at the end of that list.
 */
@Composable
internal fun ItemMoveBody(
    item: String, from: ItemHolder, to: ItemHolder, picks: List<ReplacementPick>?, megaTypes: Map<String, List<String>>,
    source: Pair<Boolean, String>?, onMove: (String?) -> Unit, onCancel: () -> Unit, startOpen: Boolean = false,
) {
    val t = MaterialTheme.pokiType
    // The item picked by hand ("" is no item), kept over a rotation; null: the first pick.
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val choice = when (picked) { null -> picks?.firstOrNull(); "" -> null; else -> picks?.firstOrNull { it.itemId == picked } ?: picks?.firstOrNull() }
    var open by rememberSaveable { mutableStateOf(startOpen) }
    Column {
        Text(moveItemTitle(item), Modifier.semantics { heading() }, style = t.title)
        Text(ITEM_CLAUSE_LINE, Modifier.padding(top = 4.dp), style = t.body)
        Column(Modifier.padding(vertical = 8.dp)) {
            HolderRow(to, item)
            PixelDivider()
            HolderRow(from, if (picks == null) FINDING_REPLACEMENT else choice?.name ?: NO_ITEM)
        }
        PixelDivider()
        if (picks != null && picks.isEmpty()) Text("No free item suits ${from.name}", Modifier.padding(vertical = 12.dp), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else {
            LeadRow("Choose another item for ${from.name}", { open = !open }, open = open, strong = false)
            if (open && picks != null) {
                val rows = picks.map { it as ReplacementPick? } + null
                rows.forEachIndexed { i, p ->
                    ReplacementRow(p, p == choice, megaTypes) { picked = p?.itemId.orEmpty() }
                    if (i < rows.lastIndex && p != choice && rows[i + 1] != choice) PixelDivider()
                }
                if (source != null && picks.any { it.fromUsage }) UsageSourceLine(source.first, source.second, Modifier.padding(top = 4.dp))
            } else {
                if (open) Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    LoadingDots()
                    Text(FINDING_REPLACEMENT, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                PixelDivider()
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelButton("Cancel", onCancel, Modifier.weight(1f), style = PixelButtonStyle.Secondary, pad = 8.dp, spokenText = "Cancel, keep $item on ${from.name}")
            PixelButton(
                "Move $item", { onMove(choice?.itemId) }, Modifier.weight(1.5f), enabled = picks != null, pad = 8.dp,
                spokenText = "Move $item to ${to.name}, ${from.name} gets ${choice?.name ?: "no item"}",
            )
        }
    }
}

/** One Pokémon of the move: "Garchomp  Choice Scarf → Life Orb". The items stand under the name with large text, and when one line would cut a name. */
@Composable
private fun HolderRow(h: ItemHolder, after: String) {
    val t = MaterialTheme.pokiType
    val before = h.item ?: NO_ITEM
    val change = @Composable {
        Text(before, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PixelGlyph(Glyphs.arrowRight)
        Text(after, style = t.cardTitle)
    }
    val measurer = rememberTextMeasurer()
    val words = measurer.measure(h.name, t.cardTitle).size.width + measurer.measure(before, t.body).size.width + measurer.measure(after, t.cardTitle).size.width
    val room = with(LocalDensity.current) { words.toDp() } + Sprites.inline + Glyphs.arrowRight.width.dp + 8.dp * 4
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stacked = isLargeText() || room > maxWidth
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clearAndSetSemantics { contentDescription = "${h.name}: ${h.item ?: "no item"}, then $after" },
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            SpriteSlot(h.spriteId, h.type, Sprites.inline, shiny = h.shiny, contentDescription = null)
            if (stacked) Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                Text(h.name, style = t.cardTitle)
                BeforeAfterLine(content = change)
            } else {
                Text(h.name, Modifier.weight(1f), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                change()
            }
        }
    }
}

/** One item the previous holder could take ([p] null: none), the chosen one in ink with a check. */
@Composable
private fun ReplacementRow(p: ReplacementPick?, chosen: Boolean, megaTypes: Map<String, List<String>>, onPick: () -> Unit) {
    val t = MaterialTheme.pokiType
    val name = p?.name ?: NO_ITEM
    val why = p?.reason ?: LEAVES_EMPTY
    val art = @Composable { if (p != null) ItemTile(p.itemId, megaTypes[p.itemId]) else Spacer(Modifier.size(40.dp)) }
    if (chosen) SelectedRow(
        "$name, $why", onClick = onPick, padding = PaddingValues(start = 8.dp, top = 6.dp, end = 12.dp, bottom = 6.dp), lineGap = 0.dp, leading = { art() }, trailing = { PixelGlyph(Glyphs.check) },
    ) {
        Text(name, style = t.cardTitle)
        Text(why, style = t.caption)
    }
    else PickRow(false, onPick, role = Role.RadioButton, minHeight = 55.dp, leading = { art() }) { soft ->
        Text(name, style = t.cardTitle)
        Text(why, style = t.caption, color = soft)
    }
}

/** The dialog as the Item Clause move shows it: Life Orb from Clawitzer to Garchomp, Choice Specs suggested from live numbers. */
@Composable
internal fun ItemMovePreview(dark: Boolean, open: Boolean = false) = PokiHelpTheme(darkTheme = dark) {
    Surface {
        PixelDialogSurface {
            ItemMoveBody(
                "Life Orb", ItemHolder("Clawitzer", null, "Water", "Life Orb"), ItemHolder("Garchomp", null, "Dragon", "Choice Scarf"),
                listOf(
                    ReplacementPick("choicespecs", "Choice Specs", "On 21% of its sets", true),
                    ReplacementPick("focussash", "Focus Sash", "On 12% of its sets", true),
                    ReplacementPick("expertbelt", "Expert Belt", "+20% on super-effective hits: 9 threats (Live)", false),
                    ReplacementPick("sitrusberry", "Sitrus Berry", "Heals a quarter of its HP once", false),
                ),
                emptyMap(), true to liveHeaderText("2026-12-26"), {}, {}, startOpen = open,
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f) @Composable private fun ItemMoveSmall() = ItemMovePreview(false)
@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f) @Composable private fun ItemMoveOther() = ItemMovePreview(false, open = true)
