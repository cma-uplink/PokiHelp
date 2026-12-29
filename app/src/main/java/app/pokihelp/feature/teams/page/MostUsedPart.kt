package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.MoreChip
import app.pokihelp.core.designsystem.components.OneRowChips
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Nature

/** How many of each kind the lists hold; the line shows as many as fit. */
private const val MOST_USED_ITEMS = 6
private const val MOST_USED_MOVES = 12

/**
 * What players run on this Pokémon as one-tap chips: items, natures and moves, each on one line with "+N" for the rest. It stands in the tips
 * under "All options and sources". [onMove] gets a move of the set too: a tap on that takes it out.
 */
@Composable
internal fun MostUsedPart(used: MostUsed, source: String, slot: TeamSlot, onItem: (String) -> Unit, onNature: (Nature) -> Unit, onMove: (String) -> Unit) = Column(Modifier.fillMaxWidth()) {
    Text("Most used", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)
    val share = shareLabel(used.live, source)
    MostUsedChips("items", share, used.items.take(MOST_USED_ITEMS).map { (item, p) -> MostUsedOption(item.name, p, slot.item == item.id) { onItem(item.id) } })
    // Live shares are the ladder's own; Smogon's are summed from the top spreads, so at least that much: the caption says so.
    MostUsedChips("natures", shareLabel(used.live, source, atLeast = !used.live), used.natures.take(MOST_USED_ITEMS).map { (n, p) -> MostUsedOption(n.displayName, p, slot.nature == n) { onNature(n) } })
    MostUsedChips("moves", share, used.moves.take(MOST_USED_MOVES).map { (m, p) -> MostUsedOption(m.name, p, m.id in slot.moves) { onMove(m.id) } }, Role.Checkbox)
}

/** One kind's chips under its caption, only [shownOptions]. One line until its arrow opens the rest; open or shut survives a rotation. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MostUsedChips(what: String, caption: String, options: List<MostUsedOption>, role: Role = Role.RadioButton) {
    val shown = remember(options) { shownOptions(options) }
    if (shown.isEmpty()) return
    var open by rememberSaveable(what) { mutableStateOf(false) }
    val chips: @Composable () -> Unit = { shown.forEach { o -> PixelFilterChip("${o.name} ${sharePercent(o.share)}%", o.on, o.onPick, role = role) } }
    ShareCaption("${what.replaceFirstChar(Char::uppercase)} · $caption", spoken = "Most used $what. $caption")
    LabelGroup(pixel = false) {
        if (open) FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            chips()
            MoreChip(null, true, "Show fewer $what") { open = false }
        } else OneRowChips(shown.size, { hidden -> "Show $hidden more $what" }, { open = true }, chips = chips)
    }
}
