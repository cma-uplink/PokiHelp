package app.pokihelp.feature.dex

import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.Layout
import app.pokihelp.feature.meta.BestSourceLine
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.DexRow
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.data.meta.BestUsage
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Move
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.components.MoveCategorySymbol
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName

/** The five facts of a move in their columns, value and label, and all of them as TalkBack reads them. */
internal data class MoveFacts(val columns: List<Pair<String, String>>, val spoken: String)

internal fun moveFacts(m: Move): MoveFacts = MoveFacts(
    listOf(
        (if (m.power > 0) "${m.power}" else "–") to "Power", (m.accuracy?.let { "$it%" } ?: "–") to "Accuracy", "${m.pp}" to "PP",
        priorityText(m.priority) to "Priority", targetShort(m.target) to "Target",
    ),
    "Power ${if (m.power > 0) m.power else "none"}, accuracy ${m.accuracy?.let { "$it percent" } ?: "never misses"}, ${m.pp} PP, priority ${priorityText(m.priority)}, target: ${targetLabel(m.target)}",
)

/**
 * What a move is, on its own page and in every sheet that explains it: type, category, the facts, what it does, [notes] and an [action],
 * then who learns it, with the share of its sets that use it, the highest first. [onOpen] null: the learners are not tappable. The name
 * stands in the bar or the sheet's title; [showName] draws it here for a sheet without one. [best]: the usage the shares are from, named
 * under the list.
 */
@Composable
internal fun MoveSheetContent(
    m: Move, learners: List<ShareRow>, onOpen: ((String) -> Unit)?, modifier: Modifier = Modifier, notes: List<String> = emptyList(),
    shinyIds: Set<String> = emptySet(), action: (@Composable () -> Unit)? = null, showName: Boolean = false, best: BestUsage? = null,
) {
    val t = MaterialTheme.pokiType
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val facts = moveFacts(m)
    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl)) {
        if (showName) item(key = "title") {
            Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) { Text(m.name, Modifier.semantics { heading() }, style = t.title) }
        }
        item(key = "type") {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                TypeIcon(m.type, Modifier.clearAndSetSemantics {}, size = DEX_TYPE_ICON)
                TypeChip(m.type)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    MoveCategorySymbol(m.category)
                    Text(m.category, style = t.body)
                }
            }
            PixelDivider()
        }
        item(key = "facts") {
            EvenCells(Modifier.fillMaxWidth().clearAndSetSemantics { text = AnnotatedString(facts.spoken) }.padding(vertical = 8.dp)) {
                facts.columns.forEach { (value, label) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(value, style = t.cardTitle, textAlign = TextAlign.Center, maxLines = 2)
                        Text(label, style = t.caption, color = ink, maxLines = 1, softWrap = false)
                    }
                }
            }
            PixelDivider()
        }
        item(key = "desc") {
            // Descriptions come from the bundled data; a blank one gets the fallback, never hand-written text.
            Text(m.desc.ifBlank { "No description in the game data yet." }, Modifier.padding(vertical = 12.dp), style = t.body, color = if (m.desc.isBlank()) ink else Color.Unspecified)
        }
        items(notes) { Box(Modifier.padding(bottom = 12.dp)) { InfoCallout(it) } }
        if (action != null) item(key = "action") { Box(Modifier.padding(bottom = 12.dp)) { action() } }
        item(key = "learned") {
            SectionLabel("Learned by ${learners.size} Pokémon", Modifier.padding(top = Spacing.sm))
            if (learners.isEmpty()) QuietLine("No legal Pokémon.")
        }
        shareRows(learners, onOpen, shinyIds)
        shareSource(learners, best)
    }
}

/**
 * A move over another page, as a half sheet: what it does and the Champions Pokémon that learn it, as on its own page. [onOpen] null: the
 * learners are not tappable. [notes] and [action] stand under the description. [best]: the usage for the shares; by default what is there already.
 */
@Composable
internal fun MoveHalfSheet(
    move: Move, data: GameData, onOpen: ((String) -> Unit)? = null, notes: List<String> = emptyList(), action: (@Composable () -> Unit)? = null,
    shinyIds: Set<String> = emptySet(), best: BestUsage? = rememberUsageAtHand(data), onDismiss: () -> Unit,
) {
    val rows = remember(move.id, data, best) { byShare(legalLearners(data, move.id), move.id, realUsage(best)) { it.moves } }
    PixelBottomSheet(onDismiss, title = move.name, half = true) {
        MoveSheetContent(move, rows, onOpen, notes = listOfNotNull(spreadNote(move)) + notes, shinyIds = shinyIds, action = action, best = best)
    }
}

/** The usage of the player's format as far as it is there; never a request. */
@Composable
internal fun rememberUsageAtHand(data: GameData): BestUsage? {
    val format by LocalAppContainer.current.preferences.format.collectAsStateWithLifecycle(null)
    return rememberBestUsage(data, format?.let { it == BattleFormat.DOUBLES }, fetch = false)
}

/** Rows of Pokémon with how much of each one's sets run something ([text] of the share), as they stand in [rows]; no number where the usage has none. */
internal fun LazyListScope.shareRows(rows: List<ShareRow>, onOpen: ((String) -> Unit)?, shinyIds: Set<String> = emptySet(), text: (Double) -> String = ::shareText) =
    itemsIndexed(rows, key = { _, r -> r.species.id }) { i, (s, share) ->
        DexRow(
            displayName(s), s.types, s.spriteId, value = share?.let(text), shortValue = share?.let(::shareText), spokenValue = share?.let { "used in ${shareText(it)} of its sets" }, share = true,
            shiny = s.id in shinyIds, onClick = onOpen?.let { open -> { open(s.id) } }, divider = i < rows.lastIndex,
        )
    }

/** The credit under a list with shares; nothing where none is shown. */
internal fun LazyListScope.shareSource(rows: List<ShareRow>, best: BestUsage?, regulation: String? = null) {
    if (best != null && rows.any { it.share != null }) item(key = "source") { BestSourceLine(best, Modifier.padding(top = Rhythm.block), selectedRegulation = regulation) }
}

/** Equal cells across the row; when a cell's words need more than that (large text on a small phone), each gets its own width and an equal part of the rest. */
@Composable
internal fun EvenCells(modifier: Modifier, cells: @Composable () -> Unit) = Layout(cells, modifier) { ms, k ->
    val w = k.maxWidth
    val own = ms.map { it.maxIntrinsicWidth(k.maxHeight) }
    val even = own.all { it * ms.size <= w }
    val spare = (w - own.sum()) / ms.size
    val widths = own.map { if (even || spare < 0) w / ms.size else it + spare }
    val placed = ms.mapIndexed { i, m -> m.measure(Constraints.fixedWidth(widths[i])) }
    layout(w, placed.maxOf { it.height }) { var x = 0; placed.forEach { it.placeRelative(x, 0); x += it.width } }
}

/** One soft line where a list would be. */
@Composable
internal fun QuietLine(text: String) = Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
    Text(text, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private val previewEq get() = previewDetailData.movesById.getValue("earthquake")
private val previewChomp get() = previewDetailData.speciesById.getValue("garchomp")

@Preview(showBackground = true, heightDp = 800) @Composable private fun MoveSheetLight() = PokiHelpTheme(darkTheme = false) {
    Surface { MoveSheetContent(previewEq, listOf(ShareRow(previewChomp, 0.9)), {}, notes = listOfNotNull(spreadNote(previewEq))) }
}
@Preview(showBackground = true, heightDp = 800, backgroundColor = 0xFF1B1B1F) @Composable private fun MoveSheetDark() = PokiHelpTheme(darkTheme = true) {
    Surface { MoveSheetContent(previewEq, listOf(ShareRow(previewChomp, null)), null, notes = listOfNotNull(spreadNote(previewEq)), showName = true) }
}
