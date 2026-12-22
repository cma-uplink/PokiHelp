package app.pokihelp.feature.teams

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Preferences
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.feature.meta.bestShortSource
import app.pokihelp.feature.meta.liveHeaderText
import app.pokihelp.core.data.meta.asBest
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.sprites.Missing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.battle.savedTeams
import app.pokihelp.feature.teams.page.DamageActions
import app.pokihelp.feature.teams.page.FoeChoices
import app.pokihelp.feature.teams.page.FoeImport
import app.pokihelp.feature.teams.page.asFoes
import app.pokihelp.feature.teams.page.MostUsed
import app.pokihelp.feature.teams.page.PickerSources
import app.pokihelp.feature.teams.page.TeamBar
import app.pokihelp.feature.teams.page.TeamPage
import app.pokihelp.feature.teams.page.TeamPageMenu
import app.pokihelp.feature.teams.page.TeamPageNav
import app.pokihelp.feature.teams.page.TeamTab
import app.pokihelp.feature.teams.page.mostUsed
import app.pokihelp.feature.teams.share.TeamEditorWithShare
import app.pokihelp.feature.teams.share.startTeamScan
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The team page with its view model, sharing and undo snackbars. The page draws its own bar, so the shell shows none here.
 * [newestData] only starts the view model: the page then keeps that data (see the key below).
 */
@Composable
fun TeamEditorScreen(
    newestData: GameData, teamId: String, onMessage: (String) -> Unit, nav: TeamPageNav, modifier: Modifier = Modifier,
    onDeleted: (RemovedTeam) -> Boolean = { false }, // after the delete is saved: offer Undo, and true when the page closes
) {
    val container = LocalAppContainer.current
    val vm: TeamEditorViewModel = viewModel(
        // Not keyed by the data version: new game data arriving while the page is open would make a new view model and drop its
        // undo history. The page keeps the data it opened with until it is left.
        key = "team-$teamId",
        factory = viewModelFactory {
            initializer {
                val meta = container.meta
                TeamEditorViewModel(
                    newestData, container.teams, container.teamSaver, teamId, container.preferences.format, container.teamHistory, container.teamEdits.edits,
                    // Live ladder ranks once all their sets are in, else Smogon's ranks, else the sample order; a broken sample file only leaves the list empty.
                    topFoes = { doubles -> meta.topThreats(doubles, newestData, container.samples).asFoes() },
                    // Only a change to either top list, or live ranks arriving, re-reads it: a set merged for another species does not.
                    foesRefresh = threatsRefresh(meta, newestData, container.samples),
                    loadThreats = { doubles -> meta.loadLiveSets(doubles, newestData) }, brains = container.brainHub.brains(newestData), tabs = SavedTabs(container.preferences), appScope = container.appScope,
                )
            }
        },
    )
    val data = vm.data
    val screen by vm.state.collectAsStateWithLifecycle()
    val saveFailed by vm.saveFailed.collectAsStateWithLifecycle()
    val analysis by vm.analysis.collectAsStateWithLifecycle() // WhileSubscribed: nothing is worked out unless collected here
    val tab by vm.tab.collectAsStateWithLifecycle()
    val jumpedFrom by vm.jumpedFrom.collectAsStateWithLifecycle()
    val pair by vm.pair.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val canUndo by vm.canUndo.collectAsStateWithLifecycle()
    val canRedo by vm.canRedo.collectAsStateWithLifecycle()
    val owned by remember(container) { container.collection.state.map { it.ids } }.collectAsStateWithLifecycle(emptySet())
    val usage by container.meta.usage.collectAsStateWithLifecycle()
    val format by container.preferences.format.collectAsStateWithLifecycle(BattleFormat.DOUBLES)
    // Cached live sets only: the page's own threat load (loadThreats) is what asks for them.
    val best = rememberBestUsage(data, format == BattleFormat.DOUBLES, fetch = false)
    val mostUsed = remember(best, usage, format, data) { { slot: TeamSlot -> mostUsedFor(slot, best, usage, format == BattleFormat.DOUBLES, data) } }
    val teamLists by container.meta.teamLists.collectAsStateWithLifecycle()
    val saved by remember(container) { savedTeams(container.teams.teams, container.teamSaver.pending) }.collectAsStateWithLifecycle(emptyList())
    val importer: IncomingTeamViewModel = viewModel(key = "foes", factory = viewModelFactory { initializer { IncomingTeamViewModel(container.teams) { fetchPaste(container.http, it) } } })
    val activity = LocalActivity.current
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val undoBar = remember { SnackbarHostState() } // the shell's onMessage has no action, and Remove needs an Undo
    Box(modifier.fillMaxSize()) {
        when (val s = screen) {
            TeamEditorScreenState.Loading -> Column {
                TeamBar("Team", nav.onBack)
                SkeletonBlock(Modifier.fillMaxWidth().padding(screenPadding()).aspectRatio(1f))
            }
            TeamEditorScreenState.Missing -> Column {
                TeamBar("Team", nav.onBack)
                EmptyState(BittoPose.Error, "Team not found", "It may have been deleted.")
            }
            TeamEditorScreenState.Unreadable -> Column {
                TeamBar("Team", nav.onBack)
                EmptyState(BittoPose.Error, "Teams couldn't be read", "Your saved teams are kept and were not changed. Close and reopen ${AppIdentity.APP_NAME}, or update it, then try again.")
            }
            is TeamEditorScreenState.Ready -> TeamEditorWithShare(s.ui.team, data, onMessage) { onShareImage, onShowQr ->
                TeamPage(
                    s.ui, vm, analysis, tab, vm::onTab, onJump = vm::onJump, jumpedFrom = jumpedFrom, onJumpBack = { vm.onJumpBack() }, data = data, canUndo = canUndo, canRedo = canRedo, saveFailed = saveFailed, owned = owned,
                    mostUsed = mostUsed, picker = PickerSources(format == BattleFormat.DOUBLES, usage, teamLists), nav = nav,
                    menu = TeamPageMenu(
                        shareActions = shareActions(
                            onCopy = {
                                scope.launch {
                                    copyText(clipboard, s.ui.team.name, formatShowdownTeam(s.ui.team, data))
                                    onMessage("Team copied as Showdown text")
                                }
                            },
                            onShareText = { shareShowdownText(context, s.ui.team, data, onMessage) }, onShareImage = onShareImage, onShowQr = onShowQr,
                        ),
                        folders = folders,
                        onMoveToFolder = { vm.onMoveToFolder(it) { onMessage(SAVE_FAILED_MESSAGE) } },
                        onDelete = { vm.onDelete(onDeleted) { onMessage(SAVE_FAILED_MESSAGE) } },
                    ),
                    pair = pair, damage = remember(vm) { DamageActions(vm::onMine, vm::onFoe, vm::onConditions, vm::onFoeSet) },
                    choices = FoeChoices(
                        saved = saved.filter { it.id != teamId && it.slots.any { s -> s.speciesId != null } }, onFoes = vm::onFoes,
                        onPaste = { scope.launch { importer.handle(clipboardText(clipboard, context), data) } },
                        onScan = { activity?.let { startTeamScan(it, importer.scanned, onMessage) } },
                    ),
                    onRemoved = { message, undo ->
                        scope.launch {
                            undoBar.currentSnackbarData?.dismiss()
                            if (undoBar.showSnackbar(message, actionLabel = "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) undo()?.let { undoBar.showSnackbar(it) }
                        }
                    },
                )
            }
        }
        FoeImport(importer, data, vm::onFoes)
        PixelSnackbarHost(undoBar, Modifier.align(Alignment.BottomCenter))
    }
}

internal const val TEAM_FULL = "Your team is full now, so it was not put back. Remove a Pokémon first, or use Undo at the top."

/** What players run on [slot]'s Pokémon (its Mega's own numbers when it holds the stone) and where that comes from, or null. Sample numbers keep their label. */
internal fun mostUsedFor(slot: TeamSlot, usage: UsageFile?, doubles: Boolean, data: GameData): Pair<MostUsed, String>? = mostUsedFor(slot, null, usage, doubles, data)

/**
 * [mostUsedFor] from [best] (MetaRepository.bestUsage) when it is live and holds this Pokémon's sets, under the live credit in
 * full ([liveHeaderText]; the sheet links it to their site); else from the Smogon [usage] under its own label. Each slot names
 * the source of its own numbers.
 */
internal fun mostUsedFor(slot: TeamSlot, best: BestUsage?, usage: UsageFile?, doubles: Boolean, data: GameData): Pair<MostUsed, String>? {
    val species = slot.speciesId?.let(data.speciesById::get) ?: return null
    fun from(b: BestUsage): Pair<MostUsed, String>? {
        val format = b.format ?: return null
        val mon = battleSpecies(data, slot)?.let { usageMon(format, it.id) } ?: usageMon(format, species.id) ?: return null
        val source = if (b.live) liveHeaderText(b.updated!!) else bestShortSource(b) ?: return null
        return mostUsed(mon, data, species, live = b.live) to source
    }
    return best?.takeIf { it.live }?.let(::from) ?: from(usage.asBest(doubles))
}

private class SavedTabs(private val preferences: Preferences) : TeamTabMemory {
    override suspend fun load(teamId: String): TeamTab? = preferences.teamTab(teamId)?.let { name -> TeamTab.entries.firstOrNull { it.name == name } }
    override suspend fun save(teamId: String, tab: TeamTab) { preferences.setTeamTab(teamId, tab.name) }
}
