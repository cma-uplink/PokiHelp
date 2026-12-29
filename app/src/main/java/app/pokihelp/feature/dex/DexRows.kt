package app.pokihelp.feature.dex

import app.pokihelp.ui.LocalOpenBeside
import app.pokihelp.core.designsystem.components.MoveRowHeads
import app.pokihelp.core.designsystem.components.DexRowHeads
import app.pokihelp.core.designsystem.components.DexRow
import app.pokihelp.core.designsystem.components.ColumnHead
import app.pokihelp.core.designsystem.LocalProMode
import app.pokihelp.core.designsystem.Dense
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Abilities
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.domain.displayName

/** Which list the column heads sit over. */
enum class DexHead { POKEMON, MOVES, ABILITIES, ITEMS }

/** The value column's head: the picked column's short name (the rows print only the number; TalkBack still reads the label, see [dexColumnSpoken]). */
internal fun dexValueHead(column: DexColumn): String = column.head

/** True once the heads' own list item has left the top (or is scrolled under it), so the overlay copy shows. */
internal fun dexHeadsPinned(firstVisibleIndex: Int, firstVisibleOffsetPx: Int, headsIndex: Int): Boolean =
    firstVisibleIndex > headsIndex || (firstVisibleIndex == headsIndex && firstVisibleOffsetPx > 0)

/** Column heads over the Dex lists. Opaque so they can pin over rows; the rows speak their own values. [stats]: the Pro row's six stats. */
@Composable
internal fun DexColumnHeads(kind: DexHead, valueHead: String, modifier: Modifier = Modifier, stats: Boolean = false) =
    Box(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).clearAndSetSemantics {}) {
        when (kind) {
            DexHead.POKEMON -> DexRowHeads(valueHead, stats = if (stats) PRO_STATS.map { it.head } else null)
            DexHead.MOVES -> MoveRowHeads(DEX_TYPE_ICON)
            DexHead.ABILITIES -> ColumnHead {
                Text("Name", Modifier.weight(1f))
                Text("Holders", Modifier.padding(end = 18.dp)) // over the numbers, before the arrow
            }
            DexHead.ITEMS -> ColumnHead {
                Box(Modifier.width(Dense.listSprite))
                Text("Name", Modifier.weight(1f))
                Text(valueHead)
            }
        }
    }

/** The six stats of the Pro row, in game order. */
internal val PRO_STATS = listOf(DexColumn.HP, DexColumn.ATK, DexColumn.DEF, DexColumn.SPA, DexColumn.SPD, DexColumn.SPE)

/** The type symbol at the start of a Dex move row. */
internal val DEX_TYPE_ICON = 28.dp

/** One row of the Pokémon tab: [hidden] is how many forms it folds in (B5), [column] what stands at its end. In Pro mode the six stats stand under the name. */
@Composable
internal fun DexPokemonRow(
    s: Species, column: DexColumn, ranks: Map<String, Int>, owned: Boolean, onClick: (() -> Unit)?, modifier: Modifier = Modifier,
    shiny: Boolean = false, hidden: Int = 0, pro: Boolean = LocalProMode.current, last: Boolean = false,
) {
    val value = dexColumnValue(s, column, ranks)
    DexRow(
        displayName(s), s.types, s.spriteId, modifier, number = s.num, tag = if (hidden == 0) null else if (pro) formsTagShort(hidden) else formsTag(hidden), shortTag = formsTagShort(hidden),
        value = value, spokenValue = dexColumnSpoken(column, value), stats = if (pro) PRO_STATS.map { dexColumnValue(s, it, ranks).toInt() } else null,
        owned = owned, shiny = shiny, chosen = LocalOpenBeside.current == s.id, onClick = onClick, divider = !last,
    )
}

/** The Pro list's last column: the six stats are in the row already, so a stat order keeps the total there. */
internal fun dexShownColumn(column: DexColumn, pro: Boolean): DexColumn = if (pro && column in PRO_STATS) DexColumn.BST else column

@Composable
private fun DexRowSamples(column: DexColumn, pro: Boolean = false) = Column(Modifier.padding(16.dp)) {
    DexColumnHeads(DexHead.POKEMON, dexValueHead(column), stats = pro)
    val sample = listOf(445 to "Garchomp", 727 to "Incineroar", 980 to "Tatsugiri-Stretchy-Mega")
    sample.forEachIndexed { i, (num, name) ->
        val sp = Species(
            name.lowercase(), num, name, listOf("Dragon", "Ground"), Stats(108, 130, 95, 80, 85, 102), Abilities("sandveil"), name.lowercase(),
            status = "legal", learnset = emptyList(), spriteId = name.lowercase(),
        )
        DexPokemonRow(sp, column, emptyMap(), i == 1, {}, hidden = if (i == 0) 1 else 0, pro = pro)
    }
}

@Preview(showBackground = true) @Composable private fun DexRowsLight() = PokiHelpTheme(darkTheme = false) { Surface { DexRowSamples(DexColumn.BST) } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun DexRowsDark() = PokiHelpTheme(darkTheme = true) { Surface { DexRowSamples(DexColumn.SPE, pro = true) } }
