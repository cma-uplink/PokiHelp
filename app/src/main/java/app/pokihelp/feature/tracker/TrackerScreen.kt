package app.pokihelp.feature.tracker

import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.BestUsagePair
import app.pokihelp.core.data.meta.TOP_THREATS
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.core.designsystem.components.PageBar
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.battle.savedTeams
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.meta.loadWhenRanked
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.promode.ProSwitchBar
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.ui.Routes
import kotlinx.coroutines.flow.flowOf

/** Gates the battle tracker (P6) and its entry points. PT4 sets it to true in its last commit. */
const val TRACKER_READY = true

/**
 * P6, route TRACKER (spec 8.4, 8.5): set up, team preview, then the battle log with live numbers and turn ideas. [newestData] only
 * starts the view model: the screen then keeps that data (see the key below).
 */
@Composable
fun TrackerScreen(
    newestData: GameData, teamId: String?, onOpenPokemon: (String) -> Unit, onOpenMatch: (String) -> Unit, onSwitchTool: (String) -> Unit, onOpenCalc: (CalcInputs) -> Unit = {}, onOpenMatchLog: () -> Unit = {},
) {
    val container = LocalAppContainer.current
    val appContext = LocalContext.current.applicationContext
    val vm: TrackerViewModel = viewModel(
        // Not keyed by the data version: new game data arriving mid-battle would make a new view model and drop an HP being typed.
        // The battle keeps the data it opened with until the screen is left.
        key = "tracker",
        factory = viewModelFactory {
            initializer {
                TrackerViewModel(
                    newestData, savedTeams(container.teams.teams, container.teamSaver.pending), container.brainHub.brains(newestData), flowOf(null), // the guesses read best below, never the Smogon file alone
                    container.preferences.format, TrackerStore(appContext.trackerDataStore), container.matches, container.appScope, teamId,
                    best = container.meta.bestUsageFlow(newestData),
                )
            }
        },
    )
    val data = vm.data
    val load by vm.load.collectAsStateWithLifecycle()
    val current by vm.current.collectAsStateWithLifecycle()
    val beliefs by vm.beliefs.collectAsStateWithLifecycle()
    val usage by vm.bestUsage.collectAsStateWithLifecycle(null)
    // The session and its replay are always the latest; only the guesses may lag a moment.
    val st = remember(current, beliefs) { vm.stateOf(current, beliefs) }
    val teams by remember(vm) { vm.teams }.collectAsStateWithLifecycle(emptyList())
    val resume by vm.resumePrompt.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val saved by vm.lastResult.collectAsStateWithLifecycle()
    val s = st?.session
    // The tracker was opened: live sets for the top list and for the Pokémon they brought.
    val brought = s?.oppPreview?.filterNotNull().orEmpty()
    if (s != null) LaunchedEffect(container, data, s.doubles, brought) { loadWhenRanked(container.meta, container.appScope, data, s.doubles, TOP_THREATS, brought) }
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) { message?.let { vm.onMessageShown(); snackbar.showResult(it, if (it == SAVE_FAILED) ResultKind.Failure else null) } }
    // A number still in an HP field is logged before Android may stop the app (and before rotation redraws the field).
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.commitTyped() }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            when {
                load != null && current != null && current?.read == null -> {
                    PageBar("Battle tracker")
                    Column(Modifier.padding(horizontal = screenPadding()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        HonestyNote(BROKEN_LOG)
                        PixelButton("End battle", vm::onDiscard, Modifier.fillMaxWidth(), spokenText = "End this battle without saving")
                    }
                }
                load == null || st == null || s == null -> { PageBar("Battle tracker"); SkeletonPage(Modifier.padding(horizontal = screenPadding())) }
                else -> {
                    if (s.stage == TrackerStage.BATTLE) ProSwitchBar(Routes.TRACKER, onSwitchTool)
                    Stage(data, st, vm, teams, usage, load?.let(::loadNote), onOpenPokemon, onOpenCalc, onOpenMatchLog) { back?.onBackPressed() }
                }
            }
        }
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
    saved?.let { r ->
        SavedSheet(r, { vm.onResultShown(); onOpenMatch(r.matchId) }, { vm.onResultShown(); back?.onBackPressed() }) { vm.onResultShown() }
    }
    if (resume && s != null && saved == null) {
        val now = remember { System.currentTimeMillis() }
        ResumeDialog(data, s, now, vm::onResume) { vm.onEndFromResume() }
    }
}

/** What set up says when the stored battle could not be read. */
private fun loadNote(l: TrackerLoad): String? = when {
    l.error -> "Couldn't read the saved battle. This battle won't be saved until it can be read."
    l.unreadable -> "A saved battle couldn't be read. Starting a new one replaces it."
    else -> null
}

@Composable
private fun Stage(
    data: GameData, st: TrackerState, vm: TrackerViewModel, teams: List<Team>, usage: BestUsagePair?, note: String?, onOpenPokemon: (String) -> Unit, onOpenCalc: (CalcInputs) -> Unit, onOpenMatchLog: () -> Unit, onLeave: () -> Unit,
) {
    val s = st.session
    val ending by vm.ending.collectAsStateWithLifecycle()
    when (s.stage) {
        TrackerStage.SETUP -> SetupPage(
            data, s, teams, vm.canStart(s), vm::onTeam, vm::onFormat, vm::onOpponent, vm::onClearOpponents, vm::onPaste, vm::onBestOf3, vm::onSetName, vm::onStart, note,
        )
        TrackerStage.PREVIEW -> {
            val plan by vm.plan.collectAsStateWithLifecycle()
            // The first game's preview is a step of set up: back goes there, not out of the tracker.
            BackHandler(enabled = s.gameNumber == 1) { vm.onBackToSetup() }
            PreviewPage(data, st, plan, usage, vm.theirLeadCount(s), PreviewCalls(vm::onTheirLead, vm::onToggleBring, vm::onToggleLead, vm::onUsePlan, vm::onBattle, onOpenPokemon))
        }
        TrackerStage.BATTLE -> {
            val live by vm.live.collectAsStateWithLifecycle()
            val ideas by vm.ideas.collectAsStateWithLifecycle()
            val end by vm.endState.collectAsStateWithLifecycle()
            val rating by vm.lastRating.collectAsStateWithLifecycle(null)
            val calls = remember(vm) { vm.calls(onOpenCalc) }
            val over = s.game.result != null
            var shown by rememberSaveable(s.id, s.gameNumber, over) { mutableStateOf(true) } // the sheet over a saved game
            var ended by rememberSaveable(s.id) { mutableStateOf(false) } // "End set" was tapped
            val ideasOpen by vm.ideasOpen.collectAsStateWithLifecycle()
            BattlePage(
                data, st, live, ideas, usage, calls, { if (!over) vm.onEnding(true) else shown = true }, ideasOpen = ideasOpen,
                savedBar = if (over) ({ SavedBar(s, { ended = true; shown = true }, vm::onNextGame) { shown = true } }) else null,
            )
            if (ending && !over) EndGameSheet(data, st, end, rating, vm::onEndGame, onOpenMatchLog) { vm.onEnding(false) }
            if (over && shown) {
                if (setOver(s) || ended) SetEndSheet(s, { vm.onEndSet(); onOpenMatchLog() }, { vm.onEndSet(); onLeave() }) { shown = false }
                else SetSheet(s, { ended = true }, vm::onNextGame) { shown = false }
            }
        }
    }
}
