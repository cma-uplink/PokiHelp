package app.pokihelp.feature.dex

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Abilities
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.components.MoveListHeader
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PokemonListRow
import app.pokihelp.core.designsystem.components.RowSize
import app.pokihelp.core.designsystem.components.rememberDexNumberCellWidth
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName

/** Which list the column heads sit over. */
enum class DexHead { POKEMON, MOVES }

/** The value column's head: the picked column's short name (the rows print only the number; TalkBack still reads the label, see [dexColumnSpoken]). */
internal fun dexValueHead(column: DexColumn): String = column.head

/** True once the heads' own list item has left the top (or is scrolled under it), so the overlay copy shows. */
internal fun dexHeadsPinned(firstVisibleIndex: Int, firstVisibleOffsetPx: Int, headsIndex: Int): Boolean =
    firstVisibleIndex > headsIndex || (firstVisibleIndex == headsIndex && firstVisibleOffsetPx > 0)


/** Column heads over the Dex lists. Opaque so they can pin over rows; the rows speak their own values. */
@Composable
internal fun DexColumnHeads(kind: DexHead, valueHead: String, modifier: Modifier = Modifier) {
    val t = MaterialTheme.pokiType.caption.copy(fontWeight = FontWeight.Normal)
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val numberEnd = Sprites.row + 8.dp + rememberDexNumberCellWidth() // sprite, gap and number cell: where the name starts
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).clearAndSetSemantics {}) {
        when (kind) {
            DexHead.POKEMON -> Row(Modifier.fillMaxWidth().heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("No.", Modifier.width(numberEnd), style = t, color = ink, textAlign = TextAlign.End)
                Text("Name", Modifier.weight(1f).padding(start = 8.dp), style = t, color = ink)
                Text(valueHead, style = t, color = ink, textAlign = TextAlign.End)
            }
            DexHead.MOVES -> MoveListHeader(Modifier.heightIn(min = 24.dp))
        }
        PixelDivider(color = MaterialTheme.colorScheme.outline) // stronger on purpose: the rule under the column heads
    }
}

/** One Dex Pokémon row: number column, 40 dp sprite, name and symbols, value, then a hairline. [forms] is the B5 tag ("+2 forms"). */
@Composable
internal fun DexPokemonRow(
    s: Species, valueText: String?, valueSpoken: String?, owned: Boolean, onClick: (() -> Unit)?,
    modifier: Modifier = Modifier, spriteModifier: Modifier = Modifier, shiny: Boolean = false, note: (@Composable () -> Unit)? = null,
    forms: String? = null,
) {
    Column(modifier) {
        PokemonListRow(
            s.num, displayName(s), s.types, s.spriteId, trailingValue = valueText, trailingSpoken = valueSpoken, onClick = onClick,
            spriteModifier = spriteModifier, owned = owned, size = RowSize.Dex, shiny = shiny, numberColumn = true,
            note = note ?: forms?.let { tag -> { FormsTag(tag) } },
        )
        PixelDivider()
    }
}

/** B5's "+2 forms" under the base row's name: a small muted tag, spoken with the row. */
@Composable
private fun FormsTag(text: String) = Text(
    text, Modifier.background(MaterialTheme.colorScheme.surfaceVariant, PixelShapes.c2).padding(horizontal = 6.dp, vertical = 1.dp),
    style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
)

@Composable
private fun DexRowSamples(column: DexColumn) = Column(Modifier.padding(16.dp)) {
    DexColumnHeads(DexHead.POKEMON, dexValueHead(column))
    val sample = listOf(445 to "Garchomp", 727 to "Incineroar", 980 to "Tatsugiri-Stretchy-Mega")
    sample.forEachIndexed { i, (num, name) ->
        val sp = Species(
            name.lowercase(), num, name, listOf("Dragon", "Ground"), Stats(108, 130, 95, 80, 85, 102), Abilities("sandveil"), name.lowercase(),
            status = "legal", learnset = emptyList(), spriteId = name.lowercase(),
        )
        DexPokemonRow(sp, "600", "BST 600", i == 1, {}, forms = if (i == 0) formsTag(1) else null)
    }
}

@Preview(showBackground = true) @Composable private fun DexRowsLight() = PokiHelpTheme(darkTheme = false) { Surface { DexRowSamples(DexColumn.BST) } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun DexRowsDark() = PokiHelpTheme(darkTheme = true) { Surface { DexRowSamples(DexColumn.SPE) } }
