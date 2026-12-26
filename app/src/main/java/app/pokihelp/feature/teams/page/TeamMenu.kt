package app.pokihelp.feature.teams.page

import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.feature.battle.BATTLE_READY
import app.pokihelp.feature.export.SHEET_READY
import app.pokihelp.feature.prep.PREP_READY
import app.pokihelp.feature.ranked.RANKED_READY
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.feature.teams.history.HISTORY_READY
import app.pokihelp.feature.teams.share.ShareIcons
import app.pokihelp.feature.tracker.TRACKER_READY
import app.pokihelp.ui.Routes

enum class TeamMenuPick { REDO, IMPROVE, RENAME, SHARE, NOTES, HISTORY, TOOLS, FOLDER, PRINT, DELETE }

/** The bar's one menu. Undo has its own button beside it. [canImprove]: the team brain is ready and the team has a Pokémon. */
internal fun teamMenu(canRedo: Boolean, note: String, folder: String?, canImprove: Boolean = false, onPick: (TeamMenuPick) -> Unit): List<SheetAction> {
    fun row(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, detail: String?, pick: TeamMenuPick, opensList: Boolean = false, destructive: Boolean = false) =
        SheetAction(label, icon, detail, null, opensList, destructive) { onPick(pick) }
    fun drawn(label: String, meaning: IconMeaning, detail: String?, pick: TeamMenuPick, opensList: Boolean = false) =
        SheetAction(label, meaning, detail, opensList) { onPick(pick) }
    return listOfNotNull(
        if (canRedo) row("Redo", PixelIcons.refresh, "Bring back what you undid", TeamMenuPick.REDO) else null,
        if (canImprove) row(IMPROVE_TITLE, PixelIcons.arrowUp, "Swaps, sets and items that raise the team score", TeamMenuPick.IMPROVE) else null,
        row("Rename", ShareIcons.rename, null, TeamMenuPick.RENAME),
        row("Share", ShareIcons.share, "Text, picture or QR code", TeamMenuPick.SHARE),
        row("Notes", PixelIcons.news, note.lineSequence().firstOrNull { it.isNotBlank() }?.take(60) ?: "Game plan, leads, what to bring", TeamMenuPick.NOTES),
        if (HISTORY_READY) row("History", PixelIcons.clock, "Earlier versions of this team", TeamMenuPick.HISTORY) else null,
        drawn("Tools", IconMeaning.AllTools, "Battle plan, Meta check, Compare teams, Team sheet, Track a battle", TeamMenuPick.TOOLS, opensList = true),
        row("Move to folder", ShareIcons.folder, folder ?: "No folder", TeamMenuPick.FOLDER, opensList = true),
        if (SHEET_READY) drawn("Print", IconMeaning.TeamSheet, "The team sheet or a cheat sheet", TeamMenuPick.PRINT) else null,
        row("Delete", PixelIcons.cross, "You can undo it right after.", TeamMenuPick.DELETE, destructive = true),
    )
}

/**
 * The three battle tools (wave 2): their six to your best 4 and leads, this team against the top 20 tournament teams, and this team
 * beside another. The team page's Tools and the Teams list's long press share them.
 */
internal fun battleActions(teamId: String, onPlan: () -> Unit, onMetaCheck: () -> Unit, onOpen: (String) -> Unit): List<SheetAction> = listOfNotNull(
    if (BATTLE_READY) SheetAction("Battle plan", PixelIcons.teams, "Their 6: your best 4 and who leads", onPlan) else null,
    if (BATTLE_READY) SheetAction("Meta check", IconMeaning.Meta, "Vs the top 20 tournament teams", onMetaCheck) else null,
    if (BATTLE_READY) SheetAction("Compare teams", PixelIcons.compare, "This team beside another one") { onOpen(Routes.teamCompare(teamId)) } else null,
)

internal fun toolsMenu(teamId: String, onPlan: () -> Unit, onMetaCheck: () -> Unit, onOpen: (String) -> Unit): List<SheetAction> =
    battleActions(teamId, onPlan, onMetaCheck, onOpen) + listOfNotNull(
        if (SHEET_READY) SheetAction("Team sheet", IconMeaning.TeamSheet, "Print this team or a cheat sheet") { onOpen(Routes.teamSheet(teamId)) } else null,
        if (TRACKER_READY) SheetAction("Track a battle", IconMeaning.Tracker, "Log a live battle with this team") { onOpen(Routes.tracker(teamId)) } else null,
        if (RANKED_READY) SheetAction("Match stats", IconMeaning.MatchStats, "Win rates for this team") { onOpen(Routes.matchStats(teamId)) } else null,
    )

/** The Pokémon sheet's own menu, after its builds in My Pokémon. */
internal fun slotMenu(teamId: String, slot: Int, onOpen: (String) -> Unit, onRemove: () -> Unit): List<SheetAction> = listOfNotNull(
    if (PREP_READY) SheetAction("Optimize SP", IconMeaning.Optimizer, "Stat Points that meet your goals") { onOpen(Routes.optimizer(teamId, slot)) } else null,
    if (PREP_READY) SheetAction("Vs the meta", IconMeaning.VsMeta, "This Pokémon against the top threats") { onOpen(Routes.massCalc(teamId, slot)) } else null,
    SheetAction("Remove", PixelIcons.cross, "You can undo it right after.", null, destructive = true, onClick = onRemove),
)
