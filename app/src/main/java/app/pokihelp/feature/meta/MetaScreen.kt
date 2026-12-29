package app.pokihelp.feature.meta

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.builder.BuilderProblem
import app.pokihelp.core.data.meta.TOP_THREATS
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.LoadProblem
import app.pokihelp.core.designsystem.components.LoadProblemState
import app.pokihelp.core.designsystem.components.OfflineLine
import app.pokihelp.core.designsystem.components.PageTabs
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.PullToRefresh
import app.pokihelp.core.designsystem.components.ScrollToTopOn
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.components.loadProblemPose
import app.pokihelp.core.designsystem.components.rememberTabMotion
import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.components.swipeTabs
import app.pokihelp.core.designsystem.components.tabContent
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberOnline
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.datastatus.liveRetry
import app.pokihelp.feature.dex.DetailTab
import app.pokihelp.feature.dex.DetailTabRequest
import app.pokihelp.feature.teams.page.TeamTab
import app.pokihelp.ui.LocalAppContainer
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Gates the Meta tab and the tournament screen (P1, P2). PT5 sets it to true in its last commit. */
const val META_READY = true

val META_TABS = listOf("Usage", "Movers", "Teams", "Watchlist")
const val LADDER_NOTE = "From Pokémon Showdown ladder battles, not in-game ranked."
const val RANK_ONLY_NOTE = "This source ranks Pokémon by how often they are used, without percentages."
const val DOUBLES_ONLY = "Tournament teams are Doubles only."
const val SINGLES_TEAMS_BODY = "The tournaments listed here are all Doubles, so there are no Singles teams to show."
const val OFFLINE_TITLE = "No battle data yet"
const val OFFLINE_BODY = "Connect to load data"
const val TRY_AGAIN = "Try again"

/** One of [META_TABS], and on Usage the list or the [tiers]. */
data class MetaShown(val tab: String, val tiers: Boolean = false)

/** P1, the Meta tab (spec 8.2): Usage | Movers | Teams | Watchlist, following the top bar's format. */
@Composable
fun MetaScreen(
    data: GameData, onOpenPokemon: (String) -> Unit, onOpenTournament: (tournament: String, team: Int?) -> Unit, onOpenTeam: (String) -> Unit,
    onFix: (teamId: String, problem: BuilderProblem) -> Unit, // "Fix" at a threat: the builder of that team, with the question filled in
    onPlanAgainst: (foe: String) -> Unit = {}, // Teams: "Plan against this team", a [foeKey] for the battle planner
    scrollToTop: Flow<Unit> = emptyFlow(), // item 24: the Meta tab tapped again
    moversAsked: MutableState<Boolean>? = null, // the widget and the watchlist alerts open Movers; read once
    show: MetaShown? = null, // the guide's copy of the page: what a card is about
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val vm: MetaViewModel = viewModel(
        key = "meta-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                val store = WatchlistStore(context.applicationContext.watchlistDataStore)
                MetaViewModel(
                    data, container.meta.usage, container.meta.tournaments, container.preferences.format, container.teams.teams,
                    container.teamSaver.pending, container.meta::checkForUpdate, container.teams::update,
                    store::seen, store::markSeen, { UUID.randomUUID().toString() },
                    shown = container.meta::shownUsage, // the Usage tab; the file above stays for Movers and the Watchlist's duels
                    refreshLive = { d -> container.meta.refreshLive(d, force = true) }, // Check now skips the back-off
                    liveMovers = container.meta::liveMovers,
                    watchUsage = { d -> container.meta.bestUsageFlow(data, TOP_THREATS).map { it.of(d) } },
                    // Wave 3 item 11: the notice's Retry keeps Data status's limits (once a day, the back-off), never forced.
                    liveGate = { d -> liveRetry(container.meta.liveCacheInfo(d)?.rankingsFetchedAt, container.meta.liveBackoffUntil(), System.currentTimeMillis()) },
                    retryLive = { d -> container.meta.refreshLive(d) },
                    fetchedJustNow = { d -> container.meta.liveCacheInfo(d)?.rankingsFetchedAt?.let { System.currentTimeMillis() - it in 0 until 60_000L } == true },
                )
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val checking by vm.checking.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val fallbackRetry by vm.fallbackRetry.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm) {
        // A newer message takes the place of the one on screen, so it never waits behind it. The bar itself gives one with an action 8 seconds.
        vm.messages.collectLatest { m ->
            val r = snackbar.showResult(m.text, m.kind, actionLabel = if (m.openTeamId != null) "Open" else null, duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) m.openTeamId?.let(onOpenTeam)
        }
    }
    // Opens the Pokémon page on its Usage tab. Same RESUMED guard as the shell's open(), so a dropped tap leaves no request.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val openUsage = { id: String ->
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) { DetailTabRequest.request(id, DetailTab.USAGE); onOpenPokemon(id) }
    }
    val writing by vm.writing.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(0) }
    if (moversAsked?.value == true) LaunchedEffect(Unit) { tab = META_TABS.indexOf("Movers"); moversAsked.value = false }
    // Item 33: kept here, next to the tab, so the Usage search survives a visit to another tab.
    var usageQuery by rememberSaveable { mutableStateOf("") }
    var usageSearching by rememberSaveable { mutableStateOf(false) } // the search field stands in the header's place
    // Wisp idea 9: List or Tiers, kept here for the same reason.
    var usageView by rememberSaveable { mutableStateOf(0) }
    if (show != null) LaunchedEffect(show) { tab = META_TABS.indexOf(show.tab); usageView = if (show.tiers) TIERS_VIEW else 0 }
    // UI wave B32: the Tiers view's "Names" switch (names under the sprites), kept for the same reason.
    var tierNames by rememberSaveable { mutableStateOf(false) }
    val say = { text: String -> scope.launch { snackbar.showResult(text, ResultKind.Failure) }; Unit }
    // Wisp idea 12: the Teams tab's With/Without filters, kept here for the same reason.
    var tourFilter by rememberSaveable(stateSaver = TourFilterSaver) { mutableStateOf(TourFilter()) }
    val lists = List(META_TABS.size) { rememberLazyListState() }
    ScrollToTopOn(scrollToTop, lists[tab])
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            PageTabs(META_TABS, tab, { tab = it }) // fixed (M5): it squeezes before it would scroll
            val s = state
            val tabMotion = rememberTabMotion(tab)
            val online = rememberOnline()
            offlineDay(s, tab)?.takeIf { !online }?.let { OfflineLine(dateText(it), Modifier.padding(horizontal = screenPadding())) }
            PullToRefresh(refreshing, vm::onRefresh, Modifier.fillMaxSize(), enabled = s != null && !checking) { Box(Modifier.fillMaxSize().swipeTabs(META_TABS.size, tab, { tab = it }, motion = tabMotion).tabContent(tabMotion)) {
                when (metaBody(s, tab)) {
                    MetaBody.LOADING ->
                        if (tab == 0) UsageLoading(lists[0], usageView, { usageView = it }, usageQuery, { usageQuery = it }, usageSearching, { usageSearching = it }, checking, vm::onCheck)
                        else SkeletonRows(Modifier.padding(horizontal = screenPadding()), count = 10)
                    MetaBody.TEAMS -> TeamsTab(
                        s!!, data, lists[2], checking, vm::onCheck, vm::onCopy, onOpenTournament, onPlanAgainst, tourFilter, { tourFilter = it },
                        { scope.launch { container.preferences.setFormat(BattleFormat.DOUBLES) } }, online,
                    )
                    MetaBody.LOAD_PROBLEM -> LoadProblem(lists[tab], checking, vm::onCheck, online)
                    MetaBody.NO_MONTHLY -> NoMonthly(lists[tab])
                    MetaBody.USAGE -> UsageTab(
                        s!!, data, lists[0], checking, vm::onCheck, openUsage, usageQuery, { usageQuery = it }, usageView, { usageView = it }, say,
                        tierNames, { tierNames = it }, usageSearching, { usageSearching = it }, online,
                        fallback = fallbackRetry, onFallbackRetry = { vm.onFallbackRetry(s.doubles) }, onFallbackShown = { vm.readFallbackGate(s.doubles) },
                    )
                    MetaBody.MOVERS -> MoversTab(s!!, lists[1], checking, vm::onCheck, openUsage, data.regulation)
                    MetaBody.WATCHLIST -> WatchlistTab(
                        vm, s!!, data, lists[3], checking, writing, openUsage, onOpenTeam,
                        // The team page opens on the tab it last had, so the row sets that first.
                        onOpenThreats = { id -> scope.launch { container.preferences.setTeamTab(id, TeamTab.THREATS.name); onOpenTeam(id) } }, onFix = onFix,
                    )
                }
            } }
        }
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

/** A lazy list whose items are capped at [MaxContentWidth] and centred, [side] in from the edges; blocks sit [gap] apart. */
@Composable
internal fun MetaList(state: LazyListState, gap: Dp = Rhythm.block, side: Dp = screenPadding(), content: LazyListScope.() -> Unit) = LazyColumn(
    Modifier.fillMaxSize().hideKeyboardOnDrag(), state = state, horizontalAlignment = Alignment.CenterHorizontally,
    contentPadding = PaddingValues(start = side, end = side, top = Spacing.xs, bottom = Spacing.xl * 3), // room for a snackbar
    verticalArrangement = Arrangement.spacedBy(gap), content = content,
)

internal val Capped = Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()

/** What a Meta tab shows for [s]; [tab] is the index in [META_TABS]. */
enum class MetaBody { LOADING, TEAMS, LOAD_PROBLEM, NO_MONTHLY, USAGE, MOVERS, WATCHLIST }

fun metaBody(s: MetaState?, tab: Int): MetaBody = when {
    s == null -> MetaBody.LOADING
    tab == 2 -> MetaBody.TEAMS
    s.format == null && s.live == null -> MetaBody.LOAD_PROBLEM
    tab == 0 -> MetaBody.USAGE
    tab == 1 -> MetaBody.MOVERS // with live ranks alone it says that there are not enough days yet
    // Live ranks but no monthly file for this format: the Watchlist needs its shares and sets, not a connection.
    s.format == null -> MetaBody.NO_MONTHLY
    else -> MetaBody.WATCHLIST
}

/** The day of the data under the offline line of [tab] ([META_TABS]); null where there is none to show, and on Usage, whose own line under its header says it. */
fun offlineDay(s: MetaState?, tab: Int): String? = when (metaBody(s, tab)) {
    MetaBody.TEAMS -> s?.tournaments?.generatedAt?.takeIf { s.events.isNotEmpty() }
    MetaBody.MOVERS, MetaBody.WATCHLIST -> s?.day
    else -> null
}

/** Under the Usage header while Smogon's monthly list stands in for the live ranks, with Retry beside it. */
const val LIVE_FALLBACK_NOTE = "Smogon list · live ranks not loaded"
const val RETRY = "Retry"

/** True when the Usage tab shows Smogon's list in place of the live ranks (not for the bundled sample). */
fun showsLiveFallbackNote(s: MetaState): Boolean = s.live == null && s.file != null && s.file.label != app.pokihelp.core.data.meta.SAMPLE_LABEL

/** Why Movers shows Smogon's months while the Usage tab is live: live movers need the phone's own week of ranks. */
const val SMOGON_MOVERS_NOTE = "Live movers start once the app has 7 days of live ranks. Until then these are Smogon's monthly changes."

const val NO_MONTHLY_TITLE = "No monthly numbers for this format"
const val NO_MONTHLY_BODY = "The Watchlist uses Smogon's monthly numbers, which this format doesn't have yet. The Usage tab shows the live ranks."

@Composable
private fun NoMonthly(list: LazyListState) = MetaList(list) {
    item { EmptyState(BittoPose.Sleeping, NO_MONTHLY_TITLE, NO_MONTHLY_BODY, Capped) }
}

@Composable
private fun LoadProblem(list: LazyListState, checking: Boolean, onCheck: () -> Unit, online: Boolean) = MetaList(list) {
    item { MetaLoadProblem(checking, onCheck, online = online) }
}

/** Meta data couldn't load: "No battle data yet" when there is no network (M1d2), else it could not be read (Z3); "Try again" shows dots while it runs. */
@Composable
internal fun MetaLoadProblem(checking: Boolean, onCheck: () -> Unit, modifier: Modifier = Modifier, online: Boolean = rememberOnline()) {
    if (online) LoadProblemState(LoadProblem.Unreadable, onCheck, Capped.then(modifier), busy = checking)
    else EmptyState(loadProblemPose(online, checking), OFFLINE_TITLE, OFFLINE_BODY, Capped.then(modifier)) { PixelButton(TRY_AGAIN, onCheck, style = PixelButtonStyle.Secondary, loading = checking) }
}

@Composable
internal fun Body(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
