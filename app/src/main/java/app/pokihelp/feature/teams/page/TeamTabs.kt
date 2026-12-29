package app.pokihelp.feature.teams.page

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.components.PixelTabRow

/** The six tabs' words, in tab order. */
internal fun teamTabLabels(): List<String> = TeamTab.entries.map { it.label }

/** The six tabs in one row: the design system's tab row, which always shows them all; only large text puts the last ones behind "+N ▾". On a [wide] page they start at the left. */
@Composable
internal fun TeamTabs(open: TeamTab, onOpen: (TeamTab) -> Unit, wide: Boolean = false, modifier: Modifier = Modifier) =
    PixelTabRow(teamTabLabels(), open.ordinal, { onOpen(TeamTab.entries[it]) }, modifier, gap = if (wide) 32.dp else null)
