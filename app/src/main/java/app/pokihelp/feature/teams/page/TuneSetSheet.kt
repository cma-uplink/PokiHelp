package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.SheetAction

internal const val TUNE_FOR_TEAM = "Tune it for your team"
internal const val FILL_EMPTY_PARTS = "Fill the empty parts"
internal const val BACK_TO_MOST_USED = "Back to the most used set"
internal const val EXACT_GOALS = "Set exact goals"

/** The ways to tune one set; a null one can't be done now. [onTeam]: the builder on this Pokémon alone. */
internal class TuneWays(val onTeam: (() -> Unit)? = null, val onFill: (() -> Unit)? = null, val onMostUsed: (() -> Unit)? = null, val onGoals: (() -> Unit)? = null) {
    val any: Boolean get() = onTeam != null || onFill != null || onMostUsed != null || onGoals != null
}

/** The rows of "Tune this set". A set nobody has started can only be filled; the builder has nothing to tune in it yet. */
internal fun tuneRows(ways: TuneWays): List<SheetAction> {
    val fill = ways.onFill?.let { SheetAction(FILL_EMPTY_PARTS, PixelIcons.plus, "From the most used set, at once", onClick = it) }
    val team = ways.onTeam?.let { SheetAction(TUNE_FOR_TEAM, PixelIcons.starFilled, "New points, item and moves that raise the team score", onClick = it) }
    return listOfNotNull(
        team, fill,
        ways.onMostUsed?.let { SheetAction(BACK_TO_MOST_USED, Glyphs.undo.icon, "Moves, item, ability and nature", onClick = it) },
        ways.onGoals?.let { SheetAction(EXACT_GOALS, PixelIcons.calc, "Outspeed, survive or knock out the Pokémon you pick", onClick = it) },
    )
}

/** "Tune this set" in the slot editor: every way to change this one set, a row each. */
@Composable
internal fun TuneSetSheet(ways: TuneWays, onDismiss: () -> Unit) = ActionSheet(TUNE_SET, tuneRows(ways), onDismiss)

/** The exact goals on a sheet of their own: [content] is the goal rows with their one Apply. */
@Composable
internal fun GoalsSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) = PixelBottomSheet(onDismiss, title = EXACT_GOALS) {
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) { content() }
}
