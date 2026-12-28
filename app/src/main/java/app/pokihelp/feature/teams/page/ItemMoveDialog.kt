package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.ItemTile
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDialog
import app.pokihelp.core.designsystem.components.PixelDialogSurface
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.FitText
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.feature.meta.liveHeaderText
import app.pokihelp.feature.teams.PickRow
import app.pokihelp.feature.teams.brainui.megaStoneUsers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val MOVE_ITEM = "Move item"
internal const val OTHER_ITEM = "Other item"
internal const val NO_ITEM = "No item"
internal const val FINDING_REPLACEMENT = "Finding an item…"

/** "Move Life Orb?" */
internal fun moveItemTitle(item: String) = "Move $item?"

/** The dialog's explanation, ending where the replacement row starts. */
internal fun moveItemBody(holder: String, item: String) =
    "$holder holds $item. Only one Pokémon can hold each item (Item Clause). Moving it leaves $holder with:"

/**
 * The confirm step of an Item Clause move ([ItemMove]): the replacement for the previous holder is worked out here, on the team
 * as it would be after the move. [brain]'s item advice first, then [mostUsedOf] the previous holder; "Move item" hands the chosen
 * replacement (null: no item) to [onMove]. Cancel, Back or a tap outside changes nothing.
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
        value = replacementPicks(trial, move, data, advice, used?.first, stones, blocked = (brain as? app.pokihelp.core.domain.brain.DefaultTeamBrain)?.bans?.items.orEmpty())
    }
    PixelDialog(onDismiss) {
        ItemMoveBody(
            data.itemsById[move.itemId]?.name ?: move.itemId, displayName(data, previous.speciesId!!), trial[move.to].speciesId?.let { displayName(data, it) },
            picks, megaTypes, used?.let { it.first.live to it.second }, onMove, onDismiss,
        )
    }
}

/**
 * The dialog's content. [picks] is null while the replacement is worked out; its first is the suggestion, and "Other item" lists
 * them all with "No item". [source]: the usage numbers' credit (live, label), shown when the chosen pick's why reads them.
 */
@Composable
internal fun ItemMoveBody(
    item: String, holder: String, receiver: String?, picks: List<ReplacementPick>?, megaTypes: Map<String, List<String>>,
    source: Pair<Boolean, String>?, onMove: (String?) -> Unit, onCancel: () -> Unit, startOpen: Boolean = false,
) {
    val t = MaterialTheme.pokiType
    var choice by remember(picks) { mutableStateOf(picks?.firstOrNull()) }
    var open by remember(picks) { mutableStateOf(startOpen) }
    FitText(moveItemTitle(item), t.title, Modifier.semantics { heading() })
    // A sentence: it wraps at word breaks.
    Text(moveItemBody(holder, item), style = t.body)
    when {
        picks == null -> ReplacementRow(null, FINDING_REPLACEMENT, null, megaTypes)
        open -> Column {
            (picks.map { it as ReplacementPick? } + null).forEach { p ->
                PickRow(p == choice, { choice = p; open = false }, role = Role.RadioButton, leading = { if (p != null) ItemTile(p.itemId, megaTypes[p.itemId]) else Spacer(Modifier.size(40.dp)) }) { m ->
                    FitText(p?.name ?: NO_ITEM, t.body, fontWeight = FontWeight.SemiBold)
                    FitText(p?.reason ?: noItemReason(holder), t.body, color = m)
                }
            }
        }
        else -> {
            val c = choice
            ReplacementRow(c?.name ?: NO_ITEM, c?.reason ?: if (picks.isEmpty()) noFreeItemReason(holder) else noItemReason(holder), c?.itemId, megaTypes)
        }
    }
    if (picks != null && !open && picks.isNotEmpty()) {
        TextLink(OTHER_ITEM, { open = true }, spoken = "Choose another item for $holder")
    }
    if (choice?.fromUsage == true && source != null) UsageSourceLine(source.first, source.second)
    LabelGroup(listOf("Cancel", MOVE_ITEM)) {
        Row(Modifier.padding(top = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PixelButton("Cancel", onCancel, Modifier.weight(1f), style = PixelButtonStyle.Secondary, spokenText = "Cancel, keep $item on $holder")
            PixelButton(
                MOVE_ITEM, { onMove(choice?.itemId) }, Modifier.weight(1f), enabled = picks != null,
                // While it loads, the replacement row above already says "Finding an item…": no second caption under the button.
                spokenText = "Move $item" + (receiver?.let { " to $it" } ?: "") + ", $holder gets ${choice?.name ?: "no item"}",
            )
        }
    }
}

internal fun noItemReason(holder: String) = "Leaves $holder without an item"
internal fun noFreeItemReason(holder: String) = "No free item suits $holder"

/** The suggestion: the item's art, its name and the one-line why; [itemId] null for "No item" (and while it loads). */
@Composable
private fun ReplacementRow(name: String?, reason: String, itemId: String?, megaTypes: Map<String, List<String>>) {
    val t = MaterialTheme.pokiType
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        // "No item" and the loading line keep the tile's place, so the words line up with the list "Other item" opens.
        if (itemId != null) ItemTile(itemId, megaTypes[itemId]) else Spacer(Modifier.size(40.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (name != null) FitText(name, t.body, fontWeight = FontWeight.SemiBold)
            FitText(reason, t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The dialog as the Item Clause move shows it: Life Orb from Clawitzer to Garchomp, Choice Specs suggested from live numbers. */
@Composable
internal fun ItemMovePreview(dark: Boolean, open: Boolean = false) = PokiHelpTheme(darkTheme = dark) {
    Surface {
        PixelDialogSurface {
            ItemMoveBody(
                "Life Orb", "Clawitzer", "Garchomp",
                listOf(
                    ReplacementPick("choicespecs", "Choice Specs", "Most used on Clawitzer after Life Orb", true),
                    ReplacementPick("focussash", "Focus Sash", "On 12% of Clawitzer's sets", true),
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
