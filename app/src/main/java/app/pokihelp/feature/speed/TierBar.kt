package app.pokihelp.feature.speed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.domain.MetaSpeedShare
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.meta.BestSourceLine

/** The filter controls under the search bar, in the design's order. Types is All Pokémon only; Modifiers is Speed only. */
internal enum class TierFilter { TYPES, MODIFIERS, MY_TEAM }

internal fun tierFilters(kind: StatKind, teamMode: Boolean): List<TierFilter> = buildList {
    if (!teamMode) add(TierFilter.TYPES)
    if (kind == StatKind.SPE) add(TierFilter.MODIFIERS)
    add(TierFilter.MY_TEAM)
}

/** The bottom bar's buttons by their words. My team with no team has none (its empty state has the New team button). */
internal fun tierBarActions(teamMode: Boolean, pinned: Boolean, hasTeam: Boolean): List<String> = when {
    teamMode && !hasTeam -> emptyList()
    pinned -> listOf("Change", "Adjust", "Unpin")
    teamMode -> listOf("Pick opponent")
    else -> listOf("Compare Pokémon")
}

/** The pinned row's "Outspeeds X% · Ladder" line comes from live or Smogon sets, so the bar then names the source. */
internal fun tierCreditShown(meta: MetaSpeedShare?, usage: BestUsage?): Boolean = meta != null && usage?.format != null

/** "or hold a row" is All Pokémon only: team rows have no long-press. */
internal fun tierHintShown(teamMode: Boolean): Boolean = !teamMode

/** True when the stat tabs can share the row equally at 48dp each; otherwise they scroll. */
internal fun statCellsFit(viewportDp: Float, count: Int): Boolean = viewportDp / count >= 48f

/**
 * Compare / Pick opponent, or Change / Adjust / Unpin while a Pokémon is pinned. Height is a minimum (64dp) and nothing in it
 * fills the height of a parent that only has a minimum, so it never takes over the screen.
 */
@Composable
internal fun TiersBottomBar(state: SpeedUiState, onPick: () -> Unit, onAdjust: () -> Unit, onUnpin: () -> Unit, modifier: Modifier = Modifier) {
    val pinnedSp = state.pinned.takeIf { state.inputs.pin != null }
    val actions = tierBarActions(state.inputs.teamMode, pinnedSp != null, state.teams.isNotEmpty())
    if (actions.isEmpty()) return
    val c = MaterialTheme.colorScheme
    val line = c.outline
    Column(
        modifier.fillMaxWidth().imePadding().background(c.surfaceContainerLow)
            .drawBehind { drawRect(line, size = Size(size.width, 1.dp.toPx())) }
            .heightIn(min = 64.dp).padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp), // the 48dp buttons and 8dp air: no thick bar
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        if (pinnedSp == null) {
            val team = state.inputs.teamMode
            val pick: @Composable () -> Unit = {
                PixelButton(actions.single(), onPick, style = PixelButtonStyle.Secondary, icon = PixelIcons.plus, spokenText = if (team) "Pick the opponent" else "Compare a Pokémon")
            }
            if (tierHintShown(team)) WithHint(
                pick, { Text("or hold a row", style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant, maxLines = 1, softWrap = false) },
                modifier = Modifier.fillMaxWidth(),
            ) else pick()
        } else {
            val name = displayName(pinnedSp)
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val each = Modifier.weight(1f).fillMaxHeight()
                PixelButton(actions[0], onPick, each, style = PixelButtonStyle.Secondary, spokenText = "Change the compared Pokémon")
                PixelButton(actions[1], onAdjust, each, style = PixelButtonStyle.Secondary, spokenText = "Adjust $name")
                PixelButton(actions[2], onUnpin, each, style = PixelButtonStyle.Secondary, spokenText = "Unpin $name")
            }
            val usage = state.usage
            if (usage != null && tierCreditShown(state.meta, usage)) BestSourceLine(usage)
        }
    }
}

/** A 1dp line along the bottom edge of a row (the table's separator; rows have no stripes). */
internal fun Modifier.rowLine(color: androidx.compose.ui.graphics.Color): Modifier = drawBehind {
    drawRect(color, topLeft = Offset(0f, size.height - 1.dp.toPx()), size = Size(size.width, 1.dp.toPx()))
}
