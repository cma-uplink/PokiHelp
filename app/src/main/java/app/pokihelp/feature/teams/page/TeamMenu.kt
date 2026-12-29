package app.pokihelp.feature.teams.page

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyph
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionRows
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.feature.battle.BATTLE_READY
import app.pokihelp.feature.export.SHEET_READY
import app.pokihelp.feature.prep.PREP_READY
import app.pokihelp.feature.ranked.RANKED_READY
import app.pokihelp.feature.settings.DONT_SUGGEST
import app.pokihelp.feature.teams.history.HISTORY_READY
import app.pokihelp.feature.tracker.TRACKER_READY
import app.pokihelp.ui.Routes

enum class TeamMenuPick { REDO, IMPROVE, RENAME, SHARE, NOTES, HISTORY, TOOLS, FOLDER, PRINT, DELETE }

/** The bar's one menu. Undo has its own button beside it. [build]: the builder's words for this team, null while it is not there. */
internal fun teamMenu(canRedo: Boolean, build: String? = null, onPick: (TeamMenuPick) -> Unit): List<SheetAction> {
    fun row(label: String, glyph: Glyph, pick: TeamMenuPick, destructive: Boolean = false) =
        SheetAction(label, glyph.icon, null, null, destructive = destructive) { onPick(pick) }
    return listOfNotNull(
        if (canRedo) row("Redo", Glyphs.redo, TeamMenuPick.REDO) else null,
        build?.let { SheetAction(it, PixelIcons.starFilled) { onPick(TeamMenuPick.IMPROVE) } },
        row("Rename", Glyphs.pencil, TeamMenuPick.RENAME),
        row("Share", Glyphs.external, TeamMenuPick.SHARE),
        row("Notes", Glyphs.note, TeamMenuPick.NOTES),
        if (HISTORY_READY) row("History", Glyphs.clock, TeamMenuPick.HISTORY) else null,
        SheetAction("Tools", IconMeaning.AllTools, null, opensList = true) { onPick(TeamMenuPick.TOOLS) },
        row("Move to folder", Glyphs.folder, TeamMenuPick.FOLDER),
        if (SHEET_READY) row("Print", Glyphs.printer, TeamMenuPick.PRINT) else null,
        row("Delete", Glyphs.trash, TeamMenuPick.DELETE, destructive = true),
    )
}

/**
 * The three battle tools (wave 2): their six to your best 4 and leads, this team against the top 20 tournament teams, and this team
 * beside another. The team page's Tools ([opens]: with a chevron) and the Teams list's menu share them.
 */
internal fun battleActions(teamId: String, onPlan: () -> Unit, onMetaCheck: () -> Unit, onOpen: (String) -> Unit, opens: Boolean = false): List<SheetAction> = if (!BATTLE_READY) emptyList() else listOf(
    SheetAction("Battle plan", PixelIcons.teams, null, null, opensList = opens, onClick = onPlan),
    SheetAction("Meta check", IconMeaning.Meta, null, opensList = opens, onClick = onMetaCheck),
    SheetAction("Compare teams", PixelIcons.compare, null, null, opensList = opens) { onOpen(Routes.teamCompare(teamId)) },
)

/** What "Tools" opens: every row is a page of its own. */
internal fun toolsMenu(teamId: String, onPlan: () -> Unit, onMetaCheck: () -> Unit, onOpen: (String) -> Unit): List<SheetAction> {
    fun page(label: String, meaning: IconMeaning, route: String) = SheetAction(label, meaning, null, opensList = true) { onOpen(route) }
    return battleActions(teamId, onPlan, onMetaCheck, onOpen, opens = true) + listOfNotNull(
        if (SHEET_READY) page("Team sheet", IconMeaning.TeamSheet, Routes.teamSheet(teamId)) else null,
        if (TRACKER_READY) page("Track a battle", IconMeaning.Tracker, Routes.tracker(teamId)) else null,
        if (RANKED_READY) page("Match stats", IconMeaning.MatchStats, Routes.matchStats(teamId)) else null,
    )
}

/** The page's menu, with Tools as a second list in the same sheet: its Back arrow (and system Back) returns to the menu. */
@Composable
internal fun TeamMenuSheet(title: String, menu: (onTools: () -> Unit) -> List<SheetAction>, tools: List<SheetAction>, onDismiss: () -> Unit) {
    var inTools by rememberSaveable { mutableStateOf(false) }
    PixelBottomSheet(onDismiss, title = if (inTools) "Tools" else title, onTitleBack = if (inTools) ({ inTools = false }) else null) {
        BackHandler(enabled = inTools) { inTools = false }
        // The rows close the sheet themselves, all but Tools.
        ActionRows(if (inTools) tools else menu { inTools = true }, {}, Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg))
    }
}

/** A row that closes the sheet before it does its work, for rows drawn without the sheet's own closing. */
internal fun List<SheetAction>.closing(close: () -> Unit): List<SheetAction> = map { a -> a.withClick { close(); a.onClick() } }

internal const val MAIN_ON = "Make it the main Pokémon"
internal const val MAIN_OFF = "Not the main Pokémon"
internal const val MAIN_HELP = "The builder keeps it and builds around it"

/**
 * The slot editor's menu (T10d): its builds ([builds]), Optimize SP, Vs the meta, Don't suggest, then Remove under a line of its own.
 * [first] heads it (Mega and Shiny while the header is small). [main]: this is the team's main Pokémon, the one the builder never takes
 * out; [onMain] marks or unmarks it, null where there is no saved team.
 */
internal fun slotMenu(
    teamId: String, slot: Int, onOpen: (String) -> Unit, onRemove: () -> Unit, builds: List<SheetAction> = emptyList(), dontSuggest: (() -> Unit)? = null,
    first: List<SheetAction> = emptyList(), main: Boolean = false, onMain: (() -> Unit)? = null,
): List<SheetAction> = first + builds + listOfNotNull(
    onMain?.let { SheetAction(if (main) MAIN_OFF else MAIN_ON, PixelIcons.starFilled, if (main) null else MAIN_HELP, onClick = it) },
    if (PREP_READY) SheetAction("Optimize SP", PixelIcons.starFilled) { onOpen(Routes.optimizer(teamId, slot)) } else null,
    if (PREP_READY) SheetAction("Vs the meta", IconMeaning.VsMeta) { onOpen(Routes.massCalc(teamId, slot)) } else null,
    dontSuggest?.let { SheetAction(DONT_SUGGEST, Glyphs.ban.icon, onClick = it) },
    SheetAction("Remove", Glyphs.trash.icon, null, null, destructive = true, onClick = onRemove),
)
