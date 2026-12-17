package app.pokihelp.feature.teams

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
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
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Preferences
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.sprites.Missing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelSnackbar
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.battle.savedTeams
import app.pokihelp.feature.teams.page.DamageActions
import app.pokihelp.core.data.meta.ThreatSettings
import app.pokihelp.core.data.meta.ThreatSource
import app.pokihelp.feature.teams.page.FoeChoices
import app.pokihelp.feature.teams.page.FoeImport
import app.pokihelp.feature.teams.page.Foes
import app.pokihelp.feature.teams.page.MostUsed
import app.pokihelp.feature.teams.page.PickerSources
import app.pokihelp.feature.teams.page.TeamBar
import app.pokihelp.feature.teams.page.TeamPage
import app.pokihelp.feature.teams.page.TeamPageMenu
import app.pokihelp.feature.teams.page.TeamPageNav
import app.pokihelp.feature.teams.page.TeamTab
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.teams.page.mostUsed
import app.pokihelp.feature.teams.share.TeamEditorWithShare
import app.pokihelp.feature.teams.share.startTeamScan
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

/** The team page with its view model, sharing and undo snackbars. The page draws its own bar, so the shell shows none here. */
@Composable
fun TeamEditorScreen(
    data: GameData, teamId: String, onMessage: (String) -> Unit, nav: TeamPageNav, modifier: Modifier = Modifier,
    onDeleted: (RemovedTeam) -> Boolean = { false }, // after the delete is saved: offer Undo, and true when the page closes
) {
    val container = LocalAppContainer.current
    val vm: TeamEditorViewModel = viewModel(
        key = "team-$teamId-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                val meta = container.meta
                TeamEditorViewModel(
                    data, container.teams, container.teamSaver, teamId, container.preferences.format, container.teamHistory, container.teamEdits.edits,
                    // The chosen list (ladder, tournament teams or the sample order); a broken sample file only leaves it empty.
                    topFoes = { doubles, settings ->
                        val t = meta.threatList(settings, doubles, data, container.samples)
                        val usage = meta.usage.value
                        Foes.Top(t.ids, realUsageLabel(usage, doubles), if (doubles) usage?.doubles else usage?.singles, sets = t.sets, guessed = t.guessed, header = t.header)
                    },
                    foesRefresh = merge(meta.usage, meta.teamLists, meta.tournaments), threatSettings = container.preferences.threatSettings,
                    threatStore = object : ThreatSettingsStore {
                        override suspend fun setCount(n: Int) { container.preferences.setThreatCount(n) }
                        override suspend fun setSource(s: ThreatSource) { container.preferences.setThreatSource(s) }
                    }, brains = container.brainHub.brains(data), tabs = SavedTabs(container.preferences), appScope = container.appScope,
                )
            }
        },
    )
    val screen by vm.state.collectAsStateWithLifecycle()
    val saveFailed by vm.saveFailed.collectAsStateWithLifecycle()
    val analysis by vm.analysis.collectAsStateWithLifecycle() // WhileSubscribed: nothing is worked out unless collected here
    val tab by vm.tab.collectAsStateWithLifecycle()
    val pair by vm.pair.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val canUndo by vm.canUndo.collectAsStateWithLifecycle()
    val canRedo by vm.canRedo.collectAsStateWithLifecycle()
    val owned by remember(container) { container.collection.state.map { it.ids } }.collectAsStateWithLifecycle(emptySet())
    val usage by container.meta.usage.collectAsStateWithLifecycle()
    val threats by container.preferences.threatSettings.collectAsStateWithLifecycle(ThreatSettings())
    val format by container.preferences.format.collectAsStateWithLifecycle(BattleFormat.DOUBLES)
    val mostUsed = remember(usage, format, data) { { slot: TeamSlot -> mostUsedFor(slot, usage, format == BattleFormat.DOUBLES, data) } }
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
                EmptyState(BittoPose.Error, "Teams couldn't be read", "Your saved teams are kept and were not changed. Close and reopen Bitto, or update it, then try again.")
            }
            is TeamEditorScreenState.Ready -> TeamEditorWithShare(s.ui.team, data, onMessage) { onShareImage, onShowQr ->
                TeamPage(
                    s.ui, vm, analysis, tab, vm::onTab, data = data, canUndo = canUndo, canRedo = canRedo, saveFailed = saveFailed, owned = owned,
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
                        threats = threats, onThreatCount = vm::onThreatCount, onThreatSource = vm::onThreatSource,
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
        SnackbarHost(undoBar, Modifier.align(Alignment.BottomCenter)) { PixelSnackbar(it) }
    }
}

internal const val TEAM_FULL = "Your team is full now, so it was not put back. Remove a Pokémon first, or use Undo at the top."

/** The usage file's name when it has real numbers for the format; null for the sample file, which the threat list then doesn't use. */
internal fun realUsageLabel(usage: UsageFile?, doubles: Boolean): String? =
    usage?.takeIf { it.label != SAMPLE_LABEL && (if (doubles) it.doubles else it.singles) != null }?.label

/** What players run on [slot]'s Pokémon (its Mega's own numbers when it holds the stone) and where that comes from, or null. Sample numbers keep their label. */
internal fun mostUsedFor(slot: TeamSlot, usage: UsageFile?, doubles: Boolean, data: GameData): Pair<MostUsed, String>? {
    val species = slot.speciesId?.let(data.speciesById::get) ?: return null
    val format = usage?.let { if (doubles) it.doubles else it.singles } ?: return null
    val mon = battleSpecies(data, slot)?.let { usageMon(format, it.id) } ?: usageMon(format, species.id) ?: return null
    return mostUsed(mon, data, species) to if (usage.label == SAMPLE_LABEL) SAMPLE_LABEL else "${usage.label}, ${monthText(format.month)}"
}

private class SavedTabs(private val preferences: Preferences) : TeamTabMemory {
    override suspend fun load(teamId: String): TeamTab? = preferences.teamTab(teamId)?.let { name -> TeamTab.entries.firstOrNull { it.name == name } }
    override suspend fun save(teamId: String, tab: TeamTab) { preferences.setTeamTab(teamId, tab.name) }
}
