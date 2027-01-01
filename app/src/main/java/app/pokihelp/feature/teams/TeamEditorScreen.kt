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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.LiveRankings
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.sprites.Missing
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.NotFoundPage
import app.pokihelp.core.designsystem.components.PixelSnackbarWindow
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.battle.savedTeams
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.feature.settings.SuggestionsForTeam
import app.pokihelp.feature.teams.page.AnalysisRunner
import app.pokihelp.feature.teams.page.DamageActions
import app.pokihelp.feature.teams.page.FoeChoices
import app.pokihelp.feature.teams.page.FoeImport
import app.pokihelp.feature.teams.page.MostUsed
import app.pokihelp.feature.teams.page.PickerSources
import app.pokihelp.core.data.Block
import app.pokihelp.core.data.BlockKind
import app.pokihelp.core.data.pro.versionKey
import app.pokihelp.core.data.withBlock
import app.pokihelp.core.domain.builder.BuilderStyle
import app.pokihelp.feature.builder.BuilderViewModel
import androidx.lifecycle.createSavedStateHandle
import app.pokihelp.feature.teams.page.TeamBar
import app.pokihelp.feature.teams.page.TeamBuilderSource
import app.pokihelp.feature.teams.page.TeamPage
import app.pokihelp.feature.teams.page.TeamPageMenu
import app.pokihelp.feature.teams.page.TeamPageNav
import app.pokihelp.feature.teams.page.TeamTab
import app.pokihelp.feature.teams.page.asFoes
import app.pokihelp.feature.teams.page.coresOffered
import app.pokihelp.feature.teams.page.mostUsed
import app.pokihelp.feature.teams.share.COPIED
import app.pokihelp.feature.teams.share.TeamEditorWithShare
import app.pokihelp.feature.teams.share.startTeamScan
import app.pokihelp.feature.teams.share.teamCodeToCopy
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The team page with its view model, sharing and undo snackbars. The page draws its own bar, so the shell shows none here.
 * [newestData] only starts the view model: the page then keeps that data (see the key below).
 */
@Composable
fun TeamEditorScreen(
    newestData: GameData, teamId: String, onMessage: (String) -> Unit, nav: TeamPageNav, modifier: Modifier = Modifier,
    onDeleted: (RemovedTeam) -> Boolean = { false }, // after the delete is saved: offer Undo, and true when the page closes
    openOn: TeamTab? = null, // the tab a link asked for (Home's "Weak to …"); null: the team's own last one
) {
    val container = LocalAppContainer.current
    val vm: TeamEditorViewModel = viewModel(
        // Not keyed by the data version: new game data arriving while the page is open would make a new view model and drop its
        // undo history. The page keeps the data it opened with until it is left.
        key = "team-$teamId",
        factory = viewModelFactory {
            initializer {
                val meta = container.meta
                val scores = container.savedResults.scores
                TeamEditorViewModel(
                    newestData, container.teams, container.teamSaver, teamId, container.preferences.format, container.teamHistory, container.teamEdits.edits,
                    // Live ladder ranks once all their sets are in, else Smogon's ranks, else the sample order; a broken sample file only leaves the list empty.
                    // The top n is the player's chosen size (Top 20 by default), for Threats, Speed and Damage alike.
                    topFoes = { doubles, n -> meta.topThreats(doubles, newestData, container.samples, n).asFoes() },
                    // Only a change to either top list, or live ranks arriving, re-reads it: a set merged for another species does not.
                    foesRefresh = threatsRefresh(meta, newestData, container.samples, container.preferences.teamFoeCount),
                    loadThreats = { doubles, n -> meta.loadLiveSets(doubles, newestData, n) },
                    foesCount = container.preferences.teamFoeCount, saveFoesCount = { container.preferences.setTeamFoeCount(it) },
                    brains = container.brainHub.brains(newestData, teamId),
                    runner = AnalysisRunner(savedScore = { scores.get(teamId, it.slots, it.doubles) }, keepScore = { i, s -> scores.put(teamId, i.slots, i.doubles, s) }),
                    tabs = SavedTabs(container.preferences), appScope = container.appScope,
                )
            }
        },
    )
    val builder: BuilderViewModel = viewModel(
        key = "builder-$teamId",
        factory = viewModelFactory {
            initializer {
                BuilderViewModel(container.builderHub.builders(vm.data, teamId), createSavedStateHandle(), prepare = { r -> r.top?.let { container.meta.loadLiveSets(container.preferences.format.first() == BattleFormat.DOUBLES, vm.data, it) } }) { id ->
                    container.appScope.launch { container.blocks.update { withBlock(it, Block(BlockKind.POKEMON, id, teamId)) } }
                }
            }
        },
    )
    var openedOn by rememberSaveable { mutableStateOf(false) } // once: a rotation or coming back keeps the tab picked since
    LaunchedEffect(vm) { if (openOn != null && !openedOn) { openedOn = true; vm.onTab(openOn) } }
    SuggestionsForTeam(teamId)
    val data = vm.data
    val screen by vm.state.collectAsStateWithLifecycle()
    val saveFailed by vm.saveFailed.collectAsStateWithLifecycle()
    val analysis by vm.analysis.collectAsStateWithLifecycle() // WhileSubscribed: nothing is worked out unless collected here
    val tab by vm.tab.collectAsStateWithLifecycle()
    val jumpedFrom by vm.jumpedFrom.collectAsStateWithLifecycle()
    val pair by vm.pair.collectAsStateWithLifecycle()
    val foeCount by vm.foeCount.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val canUndo by vm.canUndo.collectAsStateWithLifecycle()
    val canRedo by vm.canRedo.collectAsStateWithLifecycle()
    val owned by remember(container) { container.collection.state.map { it.ids } }.collectAsStateWithLifecycle(emptySet())
    val usage by container.meta.usage.collectAsStateWithLifecycle()
    val format by container.preferences.format.collectAsStateWithLifecycle(BattleFormat.DOUBLES)
    // Cached live sets only: the page's own threat load (loadThreats) is what asks for them.
    rememberBestUsage(data, format == BattleFormat.DOUBLES, fetch = false) // loads cached sets into liveNow; fetches nothing
    val live by remember(container, format) { container.meta.liveChanges.map { container.meta.liveNow(format == BattleFormat.DOUBLES) } }.collectAsStateWithLifecycle(null)
    val mostUsed = remember(live, usage, format, data) { { slot: TeamSlot -> mostUsedFor(slot, live, usage, format == BattleFormat.DOUBLES, data) } }
    val teamLists by container.meta.teamLists.collectAsStateWithLifecycle()
    val results by container.meta.tournaments.collectAsStateWithLifecycle()
    val cores by produceState(false, results, data) { value = withContext(Dispatchers.Default) { coresOffered(results, data) } }
    val saved by remember(container) { savedTeams(container.teams.teams, container.teamSaver.pending) }.collectAsStateWithLifecycle(emptyList())
    val importer: IncomingTeamViewModel = viewModel(key = "foes", factory = viewModelFactory { initializer { IncomingTeamViewModel(container.teams) { fetchPaste(container.http, it) } } })
    val activity = LocalActivity.current
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mainId = (screen as? TeamEditorScreenState.Ready)?.ui?.team?.main
    val styles by remember(container, data, mainId) { container.builderHub.styles(data, teamId, mainId) }.collectAsStateWithLifecycle(BuilderStyle.entries)
    // A change made for a lost match: the match keeps the key of the version it led to.
    val onFixedMatch: (String, List<TeamSlot>) -> Unit = { match, slots ->
        container.appScope.launch { container.matches.update { l -> l.map { if (it.id == match) it.copy(fixedVersion = versionKey(slots)) else it } } }
    }
    val undoBar = remember { SnackbarHostState() } // the shell's onMessage has no action, and Remove needs an Undo
    Box(modifier.fillMaxSize()) {
        when (val s = screen) {
            TeamEditorScreenState.Loading -> Column {
                TeamBar("Team", nav.onBack)
                SkeletonBlock(Modifier.fillMaxWidth().padding(screenPadding()).aspectRatio(1f))
            }
            TeamEditorScreenState.Missing -> Column {
                TeamBar(AppIdentity.APP_NAME, nav.onBack)
                NotFoundPage()
            }
            TeamEditorScreenState.Unreadable -> Column {
                TeamBar("Team", nav.onBack)
                EmptyState(BittoPose.Error, "Teams couldn't be read", "Your saved teams are kept and were not changed. Close and reopen ${AppIdentity.APP_NAME}, or update it, then try again.")
            }
            is TeamEditorScreenState.Ready -> TeamEditorWithShare(s.ui.team, data, onMessage) { onShareImage, onShowQr ->
                TeamPage(
                    s.ui, vm, analysis, tab, vm::onTab, onJump = vm::onJump, jumpedFrom = jumpedFrom, onJumpBack = { vm.onJumpBack() }, data = data, cores = cores, canUndo = canUndo, canRedo = canRedo, saveFailed = saveFailed, onRetrySave = vm::onRetrySave, owned = owned,
                    mostUsed = mostUsed, picker = PickerSources(format == BattleFormat.DOUBLES, usage, teamLists, live), nav = nav,
                    menu = TeamPageMenu(
                        shareActions = shareActions(
                            onCopy = {
                                scope.launch {
                                    copyText(clipboard, s.ui.team.name, formatShowdownTeam(s.ui.team, data))
                                    onMessage(COPIED)
                                }
                            },
                            onCopyCode = {
                                scope.launch {
                                    val code = teamCodeToCopy(s.ui.team, data) ?: return@launch onMessage("Add a Pokémon to share this team")
                                    copyText(clipboard, s.ui.team.name, code)
                                    onMessage(COPIED)
                                }
                            },
                            onShareText = { shareShowdownText(context, s.ui.team, data, onMessage) }, onShareImage = onShareImage, onShowQr = onShowQr,
                        ),
                        folders = folders,
                        onMoveToFolder = { folder ->
                            val failed = { onMessage(SAVE_FAILED_MESSAGE) }
                            vm.onMoveToFolder(folder, { from, to ->
                                scope.launch {
                                    undoBar.currentSnackbarData?.dismiss()
                                    val words = movedWords(s.ui.team.name.ifBlank { "the team" }, from, to)
                                    if (undoBar.showResult(words, ResultKind.Neutral, actionLabel = "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) vm.onUndoMove(from, to, failed)
                                }
                            }, failed)
                        },
                        onDelete = { vm.onDelete(onDeleted) { onMessage(SAVE_FAILED_MESSAGE) } },
                    ),
                    builder = TeamBuilderSource(builder, styles, foeCount, onApplied = onFixedMatch),
                    pair = pair, damage = remember(vm) { DamageActions(vm::onMine, vm::onFoe, vm::onConditions, vm::onFoeSet) },
                    choices = FoeChoices(
                        saved = saved.filter { it.id != teamId && it.slots.any { s -> s.speciesId != null } }, onFoes = vm::onFoes,
                        count = foeCount, onCount = vm::onFoesCount,
                        onPaste = { scope.launch { importer.handle(clipboardText(clipboard, context), data) } },
                        onScan = { activity?.let { startTeamScan(it, importer.scanned, onMessage) } },
                    ),
                    onRemoved = { message, undo ->
                        scope.launch {
                            undoBar.currentSnackbarData?.dismiss()
                            if (undoBar.showResult(message, ResultKind.Neutral, actionLabel = "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) undo()?.let { undoBar.showSnackbar(it) }
                        }
                    },
                )
            }
        }
        FoeImport(importer, data, vm::onFoes)
        PixelSnackbarWindow(undoBar) // over an open sheet too, so Undo stays in reach
    }
}

internal const val TEAM_FULL = "Your team is full now, so it was not put back. Remove a Pokémon first, or use Undo at the top."

/** What players run on [slot]'s Pokémon (its Mega's own numbers when it holds the stone) and where that comes from, or null. Sample numbers keep their label. */
internal fun mostUsedFor(slot: TeamSlot, usage: UsageFile?, doubles: Boolean, data: GameData): Pair<MostUsed, String>? = mostUsedFor(slot, best = null, usage = usage, doubles = doubles, data = data)

/**
 * [mostUsedFor] from [best] (MetaRepository.bestUsage) when it is live, else from the Smogon [usage]: see the [LiveRankings] overload,
 * which reads each Pokémon's own row.
 */
internal fun mostUsedFor(slot: TeamSlot, best: BestUsage?, usage: UsageFile?, doubles: Boolean, data: GameData): Pair<MostUsed, String>? =
    mostUsedFor(slot, best?.takeIf { it.live }?.let { LiveRankings(it.format!!, it.updated!!, 0L) }, usage, doubles, data)

private class SavedTabs(private val preferences: Preferences) : TeamTabMemory {
    override suspend fun load(teamId: String): TeamTab? = preferences.teamTab(teamId)?.let { name -> TeamTab.entries.firstOrNull { it.name == name } }
    override suspend fun save(teamId: String, tab: TeamTab) { preferences.setTeamTab(teamId, tab.name) }
}
