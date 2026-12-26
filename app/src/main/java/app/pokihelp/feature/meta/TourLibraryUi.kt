package app.pokihelp.feature.meta

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.MoreChip
import app.pokihelp.core.designsystem.components.OneRowChips
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.calc.FitText

/** Keeps the Teams tab's filters across a visit to another tab, rotation and process death. */
internal val TourFilterSaver = listSaver<TourFilter, ArrayList<String>>(
    save = { listOf(ArrayList(it.with), ArrayList(it.without)) },
    restore = { TourFilter(it[0], it[1]) },
)

/**
 * The filter line (compact look): "Has ▾" and "Excludes ▾" open the Pokémon picker, then one chip per chosen Pokémon with its
 * mini sprite (a tap takes it off), all on one row; when they don't fit, the "+N" arrow opens them wrapped.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LibraryFilters(filter: TourFilter, data: GameData, onPick: (with: Boolean) -> Unit, onRemove: (String) -> Unit, modifier: Modifier = Modifier) {
    val chips = remember(filter, data) { filterChips(filter, data) }
    var open by rememberSaveable { mutableStateOf(false) }
    val content: @Composable () -> Unit = {
        PixelFilterChip(WITH_CHIP, false, { onPick(true) }, opensList = true, role = Role.Button)
        PixelFilterChip(WITHOUT_CHIP, false, { onPick(false) }, opensList = true, role = Role.Button)
        chips.forEach { c ->
            val sp = data.speciesById[c.id]
            PixelFilterChip(c.label, true, { onRemove(c.id) }, leading = {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    PixelIcon(PixelIcons.cross, null)
                    if (sp != null) SpriteSlot(sp.spriteId, sp.types.first(), 20.dp, contentDescription = null, peekable = false)
                }
            })
        }
    }
    if (open && chips.isNotEmpty()) {
        FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            content()
            MoreChip(null, up = true, spoken = "Show fewer filters") { open = false }
        }
    } else OneRowChips(2 + chips.size, { hidden -> "Show $hidden more filters" }, { open = true }, modifier, chips = content)
}

/**
 * One library team under its event's header: "1st · 5–1", then the six sprites, the ⋯ at the top right on the placing line. The
 * whole row is one 48dp tap that opens the team's actions; no gold here, the screen keeps one gold action.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LibraryRow(t: LibraryTeam, data: GameData, sprites: TourSprites, onClick: () -> Unit) {
    val tt = MaterialTheme.pokiType
    val mons = remember(t, data) { teamSpecies(t.team, data) }
    val spoken = remember(t, data) { librarySpoken(t, data) }
    val gap = sprites.gap.dp
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(onClickLabel = "Options", role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = spoken }.padding(vertical = Rhythm.item),
        verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FitText(libraryRowTitle(t), tt.body, fontWeight = FontWeight.SemiBold)
            val art: @Composable () -> Unit = {
                mons.forEach { (sp, _) -> SpriteSlot(sp.spriteId, sp.types.first(), sprites.size.dp, contentDescription = null) }
            }
            if (sprites.wrap) FlowRow(horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap)) { art() }
            else Row(horizontalArrangement = Arrangement.spacedBy(gap)) { art() }
        }
        PixelIcon(PixelIcons.more, null)
    }
}
