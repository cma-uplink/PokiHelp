package app.pokihelp.feature.dex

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
            Row(Modifier.fillMaxWidth().clearAndSetSemantics { text = AnnotatedString(facts.spoken) }.padding(vertical = 8.dp)) {
                facts.columns.forEach { (value, label) ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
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

/** Rows of Pokémon with how much of each one's sets run something ([text] of the share), as they stand in [rows]; no number where the usage has none. */
internal fun LazyListScope.shareRows(rows: List<ShareRow>, onOpen: ((String) -> Unit)?, shinyIds: Set<String> = emptySet(), text: (Double) -> String = ::shareText) =
    itemsIndexed(rows, key = { _, r -> r.species.id }) { i, (s, share) ->
        DexRow(
            displayName(s), s.types, s.spriteId, value = share?.let(text), spokenValue = share?.let { "used in ${shareText(it)} of its sets" }, share = true,
            shiny = s.id in shinyIds, onClick = onOpen?.let { open -> { open(s.id) } }, divider = i < rows.lastIndex,
        )
    }

/** The credit under a list with shares; nothing where none is shown. */
internal fun LazyListScope.shareSource(rows: List<ShareRow>, best: BestUsage?, regulation: String? = null) {
    if (best != null && rows.any { it.share != null }) item(key = "source") { BestSourceLine(best, Modifier.padding(top = Rhythm.block), selectedRegulation = regulation) }
}

/** One soft line where a list would be. */
@Composable
internal fun QuietLine(text: String) = Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
    Text(text, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private val previewEq get() = previewDetailData.movesById.getValue("earthquake")
private val previewChomp get() = previewDetailData.speciesById.getValue("garchomp")

@Preview(showBackground = true, heightDp = 800) @Composable private fun MoveSheetLight() = PokiHelpTheme(darkTheme = false) {
    Surface { MoveSheetContent(previewEq, listOf(ShareRow(previewChomp, 0.9)), {}, notes = listOfNotNull(spreadNote("allAdjacent"))) }
}
@Preview(showBackground = true, heightDp = 800, backgroundColor = 0xFF1B1B1F) @Composable private fun MoveSheetDark() = PokiHelpTheme(darkTheme = true) {
    Surface { MoveSheetContent(previewEq, listOf(ShareRow(previewChomp, null)), null, notes = listOfNotNull(spreadNote("allAdjacent")), showName = true) }
}
