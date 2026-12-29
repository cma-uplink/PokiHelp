package app.pokihelp.feature.teams.page

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.Dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.feature.teams.battleSpecies

/** A row's small sprite (the battle form: a Mega shows as one), or nothing for an empty slot. Decorative: the line names it. [greyed]: the one a swap takes out. */
@Composable
internal fun FixSprite(data: GameData, slot: TeamSlot?, greyed: Boolean = false, size: Dp = Sprites.inline) {
    val form = slot?.let { battleSpecies(data, it) } ?: return
    SpriteSlot(form.spriteId, form.types.first(), size, Modifier.alpha(if (greyed) 0.45f else 1f), shiny = slot.shiny, contentDescription = null)
}
