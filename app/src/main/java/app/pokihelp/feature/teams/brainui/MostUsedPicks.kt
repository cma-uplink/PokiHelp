package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.domain.displayName
import androidx.compose.material3.MaterialTheme

/** How many of the most used Pokémon stand ready for one tap. */
internal const val QUICK_PICKS = 6

/** The most used Pokémon as one-tap picks, for a screen with nothing picked yet; nothing without a ranking. */
@Composable
internal fun MostUsedPicks(picks: List<Species>, modifier: Modifier = Modifier, onPick: (Species) -> Unit) {
    if (picks.isEmpty()) return
    Column(modifier.fillMaxWidth()) {
        SectionLabel("Most used right now")
        Row(Modifier.fillMaxWidth().padding(top = Spacing.xs).height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            picks.take(QUICK_PICKS).forEach { s ->
                val name = displayName(s)
                Box(
                    Modifier.weight(1f).height(48.dp).pixelClickable(role = Role.Button) { onPick(s) }
                        .clearAndSetSemantics { contentDescription = name; role = Role.Button; onClick("Pick it") { onPick(s); true } },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(44.dp).pixelSurface(PixelShapes.c2, MaterialTheme.pokiColors.raisedFill, MaterialTheme.colorScheme.outline), contentAlignment = Alignment.Center) {
                        SpriteSlot(s.spriteId, s.types.first(), 40.dp, contentDescription = null, peekable = false)
                    }
                }
            }
        }
    }
}
