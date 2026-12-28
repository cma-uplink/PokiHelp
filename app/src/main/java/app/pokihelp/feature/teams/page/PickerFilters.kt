package app.pokihelp.feature.teams.page

import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.calc.SwitchRow
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone

/** The head of the picker's value column: what the number at the end of each row is, per order. [rankOnly]: live ranks, no shares. */
internal fun pickerValueHead(order: PickSort, rankOnly: Boolean = false): String = when (order) {
    PickSort.FITS -> "Points it adds"
    PickSort.USED -> if (rankOnly) "Rank" else "Share"
    PickSort.WITH_THESE -> "Teams"
    PickSort.WIN_RATE -> "Win rate"
}

/** Best fit shows only while a newer order waits and the list is scrolled (today's four conditions). */
internal fun bestFitShown(fitsOrder: Boolean, ready: Boolean, shownIsReady: Boolean, scrolled: Boolean): Boolean = fitsOrder && ready && !shownIsReady && scrolled

/** How many filters are on: My Pokémon, the types, and the filters typed into the search. */
internal fun pickerFilterCount(mine: Boolean, types: Int, queryFilters: Int): Int = (if (mine) 1 else 0) + types + queryFilters

/** A row's notes as shown: the first [good] that are not warnings, then the first warning (WARN or BAD tone), if any. */
internal fun pickerNotes(notes: List<Reason>, good: Int): List<Reason> {
    val (warn, rest) = notes.partition { it.tone == Tone.WARN || it.tone == Tone.BAD }
    return rest.take(good) + warn.take(1)
}

/** "+1 form", "+2 forms". */
internal fun formsLabel(count: Int): String = "+$count form${if (count == 1) "" else "s"}"

/** The first line of a row's "Why +7.4" sheet. */
internal fun whyIntro(name: String): String = "What $name changes in your team's score, part by part."

/** The order, My Pokémon and the type, move and ability filters in one sheet. [onClear] is null while no filter is on. [rankOnly]: live ranks. */
@Composable
internal fun PickerFiltersSheet(
    order: PickSort, onOrder: (PickSort) -> Unit, mine: Boolean, onMine: (Boolean) -> Unit, typesLabel: String, onTypes: () -> Unit,
    moveLabel: String, onMove: () -> Unit, abilityLabel: String, onAbility: () -> Unit, onClear: (() -> Unit)?, onDismiss: () -> Unit,
    rankOnly: Boolean = false,
) = PixelBottomSheet(onDismiss, title = "Filters") {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = Spacing.sm, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Column {
            SectionLabel("Order")
            PickSort.entries.forEachIndexed { i, o ->
                if (i > 0) PixelDivider()
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics { selected = o == order }.pixelClickable(role = Role.RadioButton) { onOrder(o) }.padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (o == order) PixelIcon(PixelIcons.check, null, tint = c.onSurface) else PixelIcon(if (o == PickSort.FITS) PixelIcons.sparkle else PixelIcons.meta, null, tint = c.onSurfaceVariant)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(o.label, style = MaterialTheme.pokiType.cardTitle)
                        Text(o.detailFor(rankOnly), style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
                    }
                }
            }
        }
        SwitchRow("My Pokémon", null, mine, onChange = onMine)
        SelectRow("Type", typesLabel, onTypes)
        SelectRow("Move", moveLabel, onMove)
        SelectRow("Ability", abilityLabel, onAbility)
        onClear?.let { PixelButton("Clear all", it, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, spokenText = "Clear all filters") }
    }
}
