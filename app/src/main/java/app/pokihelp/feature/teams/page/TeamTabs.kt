package app.pokihelp.feature.teams.page

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.pokihelp.core.designsystem.components.PixelTabRow

/** The six tabs' words, in tab order. */
internal fun teamTabLabels(): List<String> = TeamTab.entries.map { it.label }

/** The six tabs in one row: the design system's tab row, which always shows them all; only large text puts the last ones behind "+N ▾". */
@Composable
internal fun TeamTabs(open: TeamTab, onOpen: (TeamTab) -> Unit, modifier: Modifier = Modifier) =
    PixelTabRow(teamTabLabels(), open.ordinal, { onOpen(TeamTab.entries[it]) }, modifier)
