package app.pokihelp.feature.dex

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.MoveCategorySymbol
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PokemonListRow
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.eyebrowNow
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName

/** The three big numbers of a move sheet, as shown ("—" for none) and as spoken. */
internal data class MoveFacts(val power: String, val accuracy: String, val pp: String, val spoken: String)

internal fun moveFacts(m: Move): MoveFacts = MoveFacts(
    power = powerText(m), accuracy = accuracyText(m), pp = m.pp.toString(),
    spoken = "Power ${if (m.power > 0) m.power else "none"}, accuracy ${m.accuracy ?: "never misses"}, ${m.pp} PP",
)

/** Priority and target are small lines under the numbers (Q78). */
internal fun moveSmallLines(m: Move): List<String> = listOf("Priority ${priorityText(m.priority)}", "Target: ${targetLabel(m.target)}")

/**
 * The one move sheet (frame 105), drawn by both the Dex and the Pokémon page. [onOpen] null: the learner rows are not tappable.
 * [onClose] non-null: a close button beside the name. [action]: a button under the description.
 */
@Composable
internal fun MoveSheetContent(
    m: Move, learners: List<Species>, onOpen: ((String) -> Unit)?, notes: List<String> = emptyList(),
    onClose: (() -> Unit)? = null, shinyIds: Set<String> = emptySet(),
    action: (@Composable () -> Unit)? = null,
) {
    val t = MaterialTheme.pokiType
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val facts = moveFacts(m)
    LazyColumn(
        Modifier.fillMaxWidth().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 34.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "title") {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(m.name, Modifier.weight(1f).semantics { heading() }, style = t.title)
                if (onClose != null) PixelIconButton(PixelIcons.cross, "Close", onClose)
            }
        }
        item(key = "type") {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                TypeChip(m.type, size = ChipSize.Full)
                MoveCategorySymbol(m.category) // small after the type, as in the move rows
                Text(m.category, style = t.body)
            }
        }
        item(key = "facts") {
            Row(
                Modifier.padding(vertical = 10.dp).semantics(mergeDescendants = true) { contentDescription = facts.spoken },
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                listOf("Power" to facts.power, "Accuracy" to facts.accuracy, "PP" to facts.pp).forEach { (label, value) ->
                    Column {
                        Text(label, style = t.caption, color = ink)
                        Text(value, style = t.numberMid)
                    }
                }
            }
        }
        item(key = "small") {
            Column { moveSmallLines(m).forEach { Text(it, style = t.caption, color = ink) } }
        }
        item(key = "desc") {
            // Descriptions come from the bundled data; a blank one gets the fallback, never hand-written text.
            if (m.desc.isNotBlank()) Text(m.desc, style = t.bodyLarge)
            else Text("No description in the game data yet.", style = t.bodyLarge, color = ink)
        }
        items(notes) { InfoCallout(it) }
        if (action != null) item(key = "action") { action() }
        item(key = "learned") {
            Column(Modifier.padding(top = 8.dp)) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 36.dp).semantics(mergeDescendants = true) {
                        heading(); contentDescription = "Learned by ${learners.size} Pokémon"
                    },
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Learned by", style = t.eyebrowNow)
                    Text("${learners.size}", style = t.numberDense, color = ink)
                }
                PixelDivider(color = MaterialTheme.colorScheme.outline) // stronger on purpose: it heads the learner list
                if (learners.isEmpty()) Text("No legal Pokémon.", Modifier.padding(top = 8.dp), style = t.body)
            }
        }
        items(learners, key = { it.id }) { s ->
            DexPokemonRow(s, valueText = null, valueSpoken = null, owned = false, onClick = onOpen?.let { open -> { open(s.id) } }, shiny = s.id in shinyIds)
        }
    }
}

private val previewEq get() = previewDetailData.movesById.getValue("earthquake")
private val previewChomp get() = previewDetailData.speciesById.getValue("garchomp")

@Preview(showBackground = true, heightDp = 800) @Composable private fun MoveSheetLight() = PokiHelpTheme(darkTheme = false) {
    Surface { MoveSheetContent(previewEq, listOf(previewChomp), {}, notes = listOfNotNull(spreadNote("allAdjacent"))) }
}
@Preview(showBackground = true, heightDp = 800, backgroundColor = 0xFF1B1B1F) @Composable private fun MoveSheetDark() = PokiHelpTheme(darkTheme = true) {
    Surface { MoveSheetContent(previewEq, listOf(previewChomp), null, notes = listOfNotNull(spreadNote("allAdjacent")), onClose = {}) }
}
