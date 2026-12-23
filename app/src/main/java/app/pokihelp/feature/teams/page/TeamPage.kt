package app.pokihelp.feature.teams.page

import app.pokihelp.AppIdentity
import app.pokihelp.core.domain.displayName
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelTopAppBar
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.CheckKind
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.feature.teams.MoveToFolderSheet
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.RenameSheet
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.TeamFolderState
import app.pokihelp.feature.teams.TeamNoteCard
import app.pokihelp.feature.teams.brainui.Fixes
import app.pokihelp.feature.teams.history.UndoButton
import app.pokihelp.feature.teams.previewEditorState
import app.pokihelp.feature.teams.previewTeam
import app.pokihelp.feature.teams.previewTeamData
import app.pokihelp.feature.teams.share.ShareIcons
import app.pokihelp.ui.Routes
import kotlinx.coroutines.delay

/** Where the page leads. Every default does nothing, for previews. */
class TeamPageNav(
    val onBack: () -> Unit = {},
    val onOpenInCalc: (TeamSlot) -> Unit = {},
    val onOpenMatchup: (CalcInputs) -> Unit = {}, // the calc with both sides filled in
    val onOpenCounters: (threat: String?) -> Unit = {},
    val onOpenWeakness: (type: String) -> Unit = {},
    val onOpenPlanner: () -> Unit = {},
    val onOpenMetaCheck: () -> Unit = {},
    val onOpenHistory: () -> Unit = {},
    val onOpenCollection: () -> Unit = {},
    val onOpenTool: (route: String) -> Unit = {},
)

/** The bar menu's actions that need more than the team: sharing, folders and delete. */
class TeamPageMenu(
    val shareActions: List<SheetAction> = emptyList(),
    val folders: TeamFolderState = TeamFolderState(null, emptyList()),
    val onMoveToFolder: (String) -> Unit = {},
    val onDelete: () -> Unit = {},
)

private enum class PageSheet { POKEMON, PICK, MENU, TOOLS, SHARE, NOTES, RENAME, FOLDER }

/**
 * The team page (spec 1): bar, the six, the tabs and the open tab. [analysis] is null until its first part is ready. Each tab,
 * the Pokémon sheet and the picker is its own file with plain inputs; this file only places them and opens sheets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamPage(
    state: TeamEditorUiState, actions: TeamEditorActions, analysis: TeamAnalysis?, tab: TeamTab, onTab: (TeamTab) -> Unit,
    modifier: Modifier = Modifier,
    data: GameData? = null, // null in previews: what needs the app container is left out
    canUndo: Boolean = false, canRedo: Boolean = false, saveFailed: Boolean = false,
    owned: Set<String> = emptySet(), // My Pokémon species ids, badged in the picker
    mostUsed: (TeamSlot) -> Pair<MostUsed, String>? = { null },
    picker: PickerSources = PickerSources(), // what others play, for the picker's orders
    nav: TeamPageNav = TeamPageNav(), menu: TeamPageMenu = TeamPageMenu(),
    pair: DamagePair = DamagePair(), // what Damage was asked to show; the view model owns it
    damage: DamageActions = DamageActions(), choices: FoeChoices = FoeChoices(),
    onRemoved: (message: String, undo: () -> String?) -> Unit = { _, _ -> }, // undo gives what to say when it can't put it back
    onJump: (TeamTab) -> Unit = onTab, // a link on a tab (a Threats row, a Summary headline) opens another tab
    jumpedFrom: TeamTab? = null, // the tab that link came from: system Back returns there before it leaves the page
    onJumpBack: () -> Unit = {},
) {
    BackHandler(enabled = jumpedFrom != null, onBack = onJumpBack)
    var sheet by rememberSaveable { mutableStateOf<PageSheet?>(null) }
    var slot by rememberSaveable { mutableIntStateOf(0) }
    val scroll = rememberScrollState()
    val cardsEnd = remember { mutableIntStateOf(Int.MAX_VALUE) }
    val tabsHeight = remember { mutableIntStateOf(0) }
    val shrunk by remember { derivedStateOf { cardsEnd.intValue != Int.MAX_VALUE && stripShown(scroll.value, cardsEnd.intValue, tabsHeight.intValue) } }
    // Another tab starts at its top, with the tabs in view; a page that isn't scrolled that far stays put.
    LaunchedEffect(tab) { if (scroll.value > cardsEnd.intValue) scroll.scrollTo(cardsEnd.intValue) }
    var field by rememberSaveable { mutableStateOf<SheetField?>(null) }
    val edit: (Int, SheetField?) -> Unit = { i, part -> slot = i; field = part; sheet = if (state.slots[i].species == null) PageSheet.PICK else PageSheet.POKEMON }

    Column(modifier.fillMaxSize()) {
        TeamBar(state.team.name, nav.onBack) {
            UndoButton(canUndo, actions::onUndo)
            PixelIconButton(ShareIcons.more, "Team menu", { sheet = PageSheet.MENU }, Modifier.padding(end = screenPadding() - 10.dp))
        }
        // Icon + words until a save succeeds; the edits stay on screen and keep retrying.
        if (saveFailed) NoteRow("Couldn't save. Retrying… Keep ${AppIdentity.APP_NAME} open, or your latest changes may be lost.", Modifier.padding(horizontal = screenPadding(), vertical = Spacing.sm))
        Box(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = Spacing.xl)) {
                TeamCards(
                    state.slots, state.rules, state.megaTypes, { edit(it, null) }, actions::onSwap,
                    Modifier.onSizeChanged { cardsEnd.intValue = it.height }.padding(start = screenPadding(), end = screenPadding(), top = Spacing.sm, bottom = Rhythm.block),
                )
                TeamTabs(tab, onTab, Modifier.onSizeChanged { tabsHeight.intValue = it.height })
                Column(Modifier.padding(horizontal = screenPadding()).padding(top = Rhythm.block), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
                    OpenTab(tab, analysis, pair, state, actions, data, nav, edit, onJump, damage, choices, mostUsed)
                }
            }
            if (shrunk) TeamStrip(state.slots, state.rules, { edit(it, null) })
        }
    }

    val close = { sheet = null }
    when (sheet) {
        // An empty slot has no sheet. Right after a pick the new team can arrive a frame later; after an Undo it stays empty, so it closes.
        PageSheet.POKEMON -> if (state.slots[slot].species == null) LaunchedEffect(Unit) { delay(500); close() }
        else PokemonSheet(
            state, slot, actions, data, remember(state.slots[slot].slot.speciesId, state.slots[slot].slot.item, mostUsed) { mostUsed(state.slots[slot].slot) }, nav,
            onChange = { sheet = PageSheet.PICK },
            onRemove = {
                val at = slot
                val removed = state.slots[at]
                close()
                actions.onClearSlot(at)
                onRemoved("Removed ${removed.species?.let(::displayName)}") { actions.onPutBack(at, removed.slot) }
            },
            onDismiss = close, field = field, canUndo = canUndo,
        )
        // Picking goes on to the new Pokémon's own sheet, where its build starts.
        PageSheet.PICK -> if (data != null) PokemonPicker(
            state.roster, owned, data, state.team.slots, slot, analysis?.input?.brain, picker, { actions.onSpecies(slot, it); field = null; sheet = PageSheet.POKEMON }, close,
        )
        PageSheet.MENU -> ActionSheet(
            teamTitle(state.team.name),
            teamMenu(canRedo, state.team.note, menu.folders.current) { pick ->
                when (pick) {
                    TeamMenuPick.REDO -> actions.onRedo()
                    TeamMenuPick.RENAME -> sheet = PageSheet.RENAME
                    TeamMenuPick.SHARE -> sheet = PageSheet.SHARE
                    TeamMenuPick.NOTES -> sheet = PageSheet.NOTES
                    TeamMenuPick.HISTORY -> nav.onOpenHistory()
                    TeamMenuPick.TOOLS -> sheet = PageSheet.TOOLS
                    TeamMenuPick.FOLDER -> sheet = PageSheet.FOLDER
                    TeamMenuPick.PRINT -> nav.onOpenTool(Routes.teamSheet(state.team.id))
                    TeamMenuPick.DELETE -> menu.onDelete()
                }
            },
            close,
        )
        PageSheet.TOOLS -> ActionSheet("Tools", toolsMenu(state.team.id, nav.onOpenPlanner, nav.onOpenMetaCheck, nav.onOpenTool), close)
        PageSheet.SHARE -> ActionSheet("Share team", menu.shareActions, close)
        PageSheet.NOTES -> PixelBottomSheet(close) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl)) { TeamNoteCard(state.team.note, actions::onNote) }
        }
        PageSheet.RENAME -> RenameSheet(state.team.name, { actions.onRename(it); close() }, close)
        PageSheet.FOLDER -> MoveToFolderSheet(teamTitle(state.team.name), menu.folders.current, menu.folders.all, { menu.onMoveToFolder(it); close() }, close)
        null -> {}
    }
}

private fun teamTitle(name: String) = name.trim().ifEmpty { "Untitled team" }

/** Back, the team's name and [actions]; also the bar of the page's loading and error states. */
@Composable
internal fun TeamBar(name: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) = PixelTopAppBar(
    teamTitle(name), navigationIcon = { PixelIconButton(PixelIcons.back, "Back", onBack, Modifier.padding(start = screenPadding() - 10.dp)) }, actions = actions,
)

/**
 * The open tab's part, its skeleton while the first answer is on its way, or a sentence when it failed. A part that waits for a newer
 * answer stays, with "updating"; only Damage for another [pair] than it was worked out for gives way to the skeleton.
 */
@Composable
private fun OpenTab(
    tab: TeamTab, analysis: TeamAnalysis?, pair: DamagePair, state: TeamEditorUiState, actions: TeamEditorActions, data: GameData?, nav: TeamPageNav,
    onEdit: (slot: Int, SheetField?) -> Unit, onTab: (TeamTab) -> Unit, damage: DamageActions, choices: FoeChoices, mostUsed: (TeamSlot) -> Pair<MostUsed, String>?,
) {
    var speedSwitches by rememberSaveable { mutableStateOf(SpeedSwitches()) } // here, so another tab's visit keeps them
    val updating = analysis != null && tab in analysis.pending
    // The foes the rows are about: each tab places this control where it belongs.
    val against: @Composable () -> Unit = {
        if (analysis != null && data != null) when (tab) {
            TeamTab.THREATS -> analysis.threats?.foes
            TeamTab.SPEED -> analysis.speed?.foes
            TeamTab.DAMAGE -> analysis.damage?.foes
            else -> null
        }?.let { FoesControl(data, it, analysis.input.brain?.context?.metaTeams.orEmpty(), choices) }
    }
    when {
        analysis != null && tab in analysis.failed -> PixelCard { NoteRow("${tab.label} can't be worked out for this team right now. Your team is saved and not affected.") }
        analysis == null || !analysis.has(tab) || (tab == TeamTab.DAMAGE && analysis.damage?.pair?.copy(conditions = pair.conditions) != pair) ->
            repeat(2) { SkeletonBlock(Modifier.fillMaxWidth().height(120.dp)) }
        else -> CompositionLocalProvider(LocalSlotShiny provides { i -> i != null && state.team.slots.getOrNull(i)?.shiny == true }) { when (tab) {
            TeamTab.SUMMARY -> SummaryTab(analysis, data, state, actions, nav, onEdit, onTab)
            TeamTab.DEFENSE -> DefenseTab(analysis.defense!!, updating, nav.onOpenWeakness)
            TeamTab.OFFENSE -> {
                val brain = analysis.input.brain
                OffenseTab(
                    analysis.offense!!, updating,
                    if (brain == null || data == null) null else { open, onClose -> Fixes(CheckKind.COVERAGE.takeIf { open }, brain, data, state, actions, nav, onClose) },
                )
            }
            TeamTab.THREATS -> ThreatsTab(analysis.threats!!, updating, against) { damage.onConditions(Conditions()); damage.onMine(it.best.slot); damage.onFoe(it.foe); onTab(TeamTab.DAMAGE) } // the row's verdict, not older conditions
            TeamTab.SPEED -> SpeedTab(analysis.speed!!, updating, state.rules.level, state.rules.maxSpTotal, speedSwitches, { speedSwitches = it }, against) { onEdit(it, null) }
            TeamTab.DAMAGE -> DamageTab(analysis.damage!!, updating, state, data, mostUsed, nav, damage, against)
        } }
    }
}

/** "Updating…" beside a tab's title, only when the newer answer takes longer than a blink, so quick edits don't make it flicker. */
@Composable
internal fun UpdatingText(updating: Boolean) {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(updating) { slow = false; if (updating) { delay(300); slow = true } }
    if (updating && slow) Text("Updating…", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun PagePreview(dark: Boolean, tab: TeamTab) = PokiHelpTheme(darkTheme = dark) {
    val input = AnalysisInput(previewTeamData, setOf("garchomp", "incineroar"), previewTeam.slots, true, null, Foes.Top(listOf("garchomp", "incineroar")))
    val analysis = TeamTab.entries.fold(TeamAnalysis(input)) { a, t -> a.with(t, analysisPart(t, input, AnalysisCache()) {}) }
    Surface { TeamPage(previewEditorState, object : TeamEditorActions {}, analysis, tab, {}, canUndo = true, saveFailed = dark) }
}

@Preview(showBackground = true, widthDp = 411, heightDp = 900) @Composable private fun PageSummary() = PagePreview(false, TeamTab.SUMMARY)
@Preview(showBackground = true, widthDp = 411, heightDp = 900, backgroundColor = 0xFF121430) @Composable private fun PageDefenseDark() = PagePreview(true, TeamTab.DEFENSE)
@Preview(showBackground = true, widthDp = 360, heightDp = 900) @Composable private fun PageThreatsMedium() = PagePreview(false, TeamTab.THREATS)
@Preview(showBackground = true, widthDp = 320, heightDp = 900, fontScale = 1.3f) @Composable private fun PageSpeedSmall() = PagePreview(false, TeamTab.SPEED)
@Preview(showBackground = true, widthDp = 320, heightDp = 900, fontScale = 1.3f, backgroundColor = 0xFF121430) @Composable private fun PageDamageSmallDark() = PagePreview(true, TeamTab.DAMAGE)
@Preview(showBackground = true, widthDp = 320, heightDp = 1900, fontScale = 1.3f) @Composable private fun SheetSmall() = PokiHelpTheme(darkTheme = false) {
    Surface {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
            PokemonSheetContent(previewEditorState, 0, object : TeamEditorActions {}, null, null, TeamPageNav(), {}, {}, {})
        }
    }
}
