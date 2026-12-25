package app.pokihelp.feature.meta

import app.pokihelp.core.designsystem.components.showResult
import androidx.compose.foundation.layout.width
import app.pokihelp.core.designsystem.rememberOnline
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.loadProblemPose
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.feature.teams.megaTypesByItem
import app.pokihelp.feature.teams.share.ShareIcons
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import app.pokihelp.core.designsystem.components.ScrollToTopOn
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.TOP_THREATS
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.PixelTabRow
import app.pokihelp.core.designsystem.components.rememberTabMotion
import app.pokihelp.core.designsystem.components.swipeTabs
import app.pokihelp.core.designsystem.components.tabContent
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.dex.DetailTab
import app.pokihelp.feature.dex.DetailTabRequest
import app.pokihelp.feature.teams.share.CardShareSheet
import app.pokihelp.ui.LocalAppContainer
import java.util.UUID
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.map

/** Gates the Meta tab and the tournament screen (P1, P2). PT5 sets it to true in its last commit. */
const val META_READY = true

val META_TABS = listOf("Usage", "Movers", "Teams", "Watchlist")
const val LADDER_NOTE = "From Pokémon Showdown ladder battles, not in-game ranked."
const val RANK_ONLY_NOTE = "This source ranks Pokémon by how often they are used, without percentages."
const val DOUBLES_ONLY = "Tournament teams are Doubles only."
const val SINGLES_TEAMS_BODY = "The tournaments listed here are all Doubles, so there are no Singles teams to show."
const val LOAD_TITLE = "Meta data couldn't load"
const val LOAD_BODY = "The numbers didn't come through. Try again in a moment."
const val OFFLINE_TITLE = "You're offline"
const val OFFLINE_BODY = "Meta data needs a connection. Reconnect, then tap Try again."
const val CHECKING_TITLE = "Checking for meta data…"
const val CHECKING_BODY = "This can take a few seconds."
const val TRY_AGAIN = "Try again"
/** Item 35: one word per action. Asking for new data is "Check data" (as in Settings); after a failure it is [TRY_AGAIN]. */
const val CHECK_DATA = "Check data"

/** P1, the Meta tab (spec 8.2): Usage | Movers | Teams | Watchlist, following the top bar's format. */
@Composable
fun MetaScreen(
    data: GameData, onOpenPokemon: (String) -> Unit, onOpenTournament: (String) -> Unit, onOpenTeam: (String) -> Unit,
    onOpenCounters: (threat: String, team: String) -> Unit,
    onPlanAgainst: (foe: String) -> Unit = {}, // Teams: "Plan against this team", a [foeKey] for the battle planner
    scrollToTop: Flow<Unit> = emptyFlow(), // item 24: the Meta tab tapped again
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
                    container.teamSaver.pending, container.brainHub.brains(data), container.meta::checkForUpdate, container.teams::update,
                    container.teamEdits::apply, store::seen, store::markSeen, { UUID.randomUUID().toString() },
                    shown = container.meta::shownUsage, // the Usage tab; the file above stays for Movers and the Watchlist's duels
                    refreshLive = { d -> container.meta.refreshLive(d, force = true) }, // Check now skips the back-off
                    liveMovers = container.meta::liveMovers,
                    watchUsage = { d -> container.meta.bestUsageFlow(data, TOP_THREATS).map { it.of(d) } },
                )
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val checking by vm.checking.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm) {
        vm.messages.collect { m ->
            // Short even with an action, so later messages (Check now) never wait behind it.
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
    // Item 33: kept here, next to the tab, so the Usage search survives a visit to another tab.
    var usageQuery by rememberSaveable { mutableStateOf("") }
    // Wisp idea 9: List or Tiers, kept here for the same reason.
    var usageView by rememberSaveable { mutableStateOf(0) }
    val say = { text: String -> scope.launch { snackbar.showResult(text, ResultKind.Failure) }; Unit }
    // Wisp idea 12: the Teams tab's With/Without filters, kept here for the same reason.
    var tourFilter by rememberSaveable(stateSaver = TourFilterSaver) { mutableStateOf(TourFilter()) }
    val lists = List(META_TABS.size) { rememberLazyListState() }
    ScrollToTopOn(scrollToTop, lists[tab])
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            PixelTabRow(META_TABS, tab, { tab = it }) // fixed (M5): it squeezes before it would scroll
            val s = state
            // One width read for every row, so a list's columns line up.
            val tabMotion = rememberTabMotion(tab)
            BoxWithConstraints(Modifier.fillMaxSize().swipeTabs(META_TABS.size, tab, { tab = it }, motion = tabMotion).tabContent(tabMotion)) {
                val content = minOf(maxWidth, MaxContentWidth) - screenPadding() * 2
                val fontScale = LocalDensity.current.fontScale
                val usageFit = usageRowFit(content.value, fontScale)
                val moverContent = (content - Dense.cardPad * 2).value // inside a Movers card (MetaBox)
                when (metaBody(s, tab)) {
                    MetaBody.LOADING -> SkeletonPage(Modifier.padding(screenPadding()), rows = 6)
                    MetaBody.TEAMS -> TeamsTab(
                        s!!, data, lists[2], checking, vm::onCheck, vm::onCopy, onOpenTournament, onPlanAgainst, tourFilter, { tourFilter = it }, content.value,
                    ) { scope.launch { container.preferences.setFormat(BattleFormat.DOUBLES) } }
                    MetaBody.LOAD_PROBLEM -> LoadProblem(lists[tab], checking, vm::onCheck)
                    MetaBody.NO_MONTHLY -> NoMonthly(lists[tab])
                    MetaBody.USAGE -> UsageTab(s!!, data, lists[0], usageFit, checking, vm::onCheck, openUsage, usageQuery, { usageQuery = it }, usageView, { usageView = it }, say)
                    MetaBody.MOVERS -> MoversTab(s!!, lists[1], moverContent, fontScale, checking, vm::onCheck, openUsage)
                    MetaBody.WATCHLIST -> WatchlistTab(vm, s!!, data, lists[3], checking, writing, openUsage, onOpenTeam, onOpenCounters)
                }
            }
        }
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

/** A lazy list whose items are capped at [MaxContentWidth] and centred, with the screen padding (spec 8.0); blocks sit [gap] apart. */
@Composable
internal fun MetaList(state: LazyListState, gap: Dp = Rhythm.block, content: LazyListScope.() -> Unit) = LazyColumn(
    Modifier.fillMaxSize().hideKeyboardOnDrag(), state = state, horizontalAlignment = Alignment.CenterHorizontally,
    contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), top = Spacing.xs, bottom = Spacing.xl * 3), // room for a snackbar
    verticalArrangement = Arrangement.spacedBy(gap), content = content,
)

internal val Capped = Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()

/** The usage header (Usage, Movers, Watchlist): two caption lines, the second [second]; [notes] join the About sheet. */
@Composable
internal fun UsageHeader(
    s: MetaState, checking: Boolean, onCheck: () -> Unit,
    second: String? = s.file?.let { "Updated ${dateText(it.generatedAt)}" }, notes: List<String> = emptyList(),
) {
    val f = s.format ?: return
    val file = s.file ?: return
    FileMetaHeader(file.label, usageSourceShorts(file.label, f), second, usageInfo(s, notes) ?: return, checking, onCheck, Capped)
}

/** The live credit header for a tab built on live ranks built on [updated] (Usage, live Movers, a live Watchlist). */
@Composable
internal fun LiveRanksHeader(updated: String, doubles: Boolean, checking: Boolean, onCheck: () -> Unit, notes: List<String> = emptyList()) =
    LiveMetaHeader(liveHeaderLines(updated, doubles), liveInfo(notes), checking, onCheck, Capped)

/** What a Meta tab shows for [s]; [tab] is the index in [META_TABS]. */
enum class MetaBody { LOADING, TEAMS, LOAD_PROBLEM, NO_MONTHLY, USAGE, MOVERS, WATCHLIST }

fun metaBody(s: MetaState?, tab: Int): MetaBody = when {
    s == null -> MetaBody.LOADING
    tab == 2 -> MetaBody.TEAMS
    s.format == null && s.live == null -> MetaBody.LOAD_PROBLEM
    tab == 0 -> MetaBody.USAGE
    tab == 1 && s.liveMovers != null -> MetaBody.MOVERS // the phone's own 7 days of live ranks need no monthly file
    // Live ranks but no monthly file for this format: Movers and the Watchlist need its shares and sets, not a connection.
    s.format == null -> MetaBody.NO_MONTHLY
    tab == 1 -> MetaBody.MOVERS
    else -> MetaBody.WATCHLIST
}

/** Shown under the Usage header while Smogon's monthly list stands in for the live ranks. */
const val LIVE_FALLBACK_NOTE = "Live ranks haven't loaded, so this is Smogon's monthly list. Tap ? then Check data to try again."

/** True when the Usage tab shows Smogon's list in place of the live ranks (not for the bundled sample). */
fun showsLiveFallbackNote(s: MetaState): Boolean = s.live == null && s.file != null && s.file.label != app.pokihelp.core.data.meta.SAMPLE_LABEL

/** Why Movers shows Smogon's months while the Usage tab is live: live movers need the phone's own week of ranks. */
const val SMOGON_MOVERS_NOTE = "Live movers start once the app has 7 days of live ranks. Until then these are Smogon's monthly changes."

const val NO_MONTHLY_TITLE = "No monthly numbers for this format"
const val NO_MONTHLY_BODY = "Movers and the Watchlist use Smogon's monthly numbers, which this format doesn't have yet. The Usage tab shows the live ranks."

@Composable
private fun NoMonthly(list: LazyListState) = MetaList(list) {
    item { EmptyState(BittoPose.Sleeping, NO_MONTHLY_TITLE, NO_MONTHLY_BODY, Capped) }
}

@Composable
private fun LoadProblem(list: LazyListState, checking: Boolean, onCheck: () -> Unit) = MetaList(list) {
    item { MetaLoadProblem(checking, onCheck) }
}

/** What the load-problem block says: Bitto's pose, title and body for the network state and whether a retry is running. */
data class LoadProblemView(val pose: BittoPose, val title: String, val body: String)

fun loadProblemView(online: Boolean, checking: Boolean): LoadProblemView {
    val pose = loadProblemPose(online, checking)
    return when {
        checking -> LoadProblemView(pose, CHECKING_TITLE, CHECKING_BODY)
        !online -> LoadProblemView(pose, OFFLINE_TITLE, OFFLINE_BODY)
        else -> LoadProblemView(pose, LOAD_TITLE, LOAD_BODY)
    }
}

/**
 * Meta data couldn't load (spec item 21): Offline when there is no network, Error otherwise; while the retry runs, Searching
 * with the indeterminate pixel bar above the button, which keeps its "Try again" wording.
 */
@Composable
internal fun MetaLoadProblem(checking: Boolean, onCheck: () -> Unit, modifier: Modifier = Modifier) {
    val v = loadProblemView(rememberOnline(), checking)
    EmptyState(v.pose, v.title, v.body, Capped.then(modifier)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (checking) PixelProgressBar(null, Modifier.width(160.dp))
            PixelButton(TRY_AGAIN, onCheck, enabled = !checking)
        }
    }
}

/**
 * Frame 50: the live top 20's sets are asked for here only (Q89); header, the List · Tiers switch, then search and the rows
 * touching with a line between, or the tiers (Wisp idea 9) with "Share tiers", that view's one gold action.
 */
@Composable
private fun UsageTab(
    s: MetaState, data: GameData, list: LazyListState, fit: UsageRowFit, checking: Boolean, onCheck: () -> Unit, onOpen: (String) -> Unit,
    query: String, onQuery: (String) -> Unit, view: Int, onView: (Int) -> Unit, onMessage: (String) -> Unit,
) {
    AskForTopSets(data, s.doubles)
    val rows = s.live?.rows ?: s.rows
    val shown = remember(rows, query) { filterRows(rows, query) }
    val tiers = remember(rows) { tiersByRank(rows) }
    val megaTypes = remember(data) { megaTypesByItem(data.species) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    // The arrows' base goes in the "?" sheet, so the rows stay one line.
    val notes = listOfNotNull(arrowSince(s)?.let(::arrowNote))
    MetaList(list, gap = 0.dp) { // the rows touch, with a divider between them
        // The live credit their API rules ask for, in full, linked to their site; else the Smogon or Sample lines in the same spot.
        item(key = "header") {
            s.live?.let { LiveRanksHeader(it.updated, s.doubles, checking, onCheck, notes) } ?: UsageHeader(s, checking, onCheck, second = usageSecondLine(s), notes = notes)
        }
        // Live ranks are the main source: say so whenever the Smogon fallback is on screen.
        if (showsLiveFallbackNote(s)) item(key = "fallback") { Body(LIVE_FALLBACK_NOTE, Capped.padding(top = Spacing.xs)) }
        item(key = "view") { SegmentedControl(USAGE_VIEWS, view, onView, Capped.padding(top = Rhythm.block)) }
        if (view == TIERS_VIEW) {
            item(key = "tiers-head") { SectionLabel(TIERS_HEADING, Capped.padding(top = Rhythm.block, bottom = Rhythm.header)) }
            items(tiers, key = { "tier-${it.name}" }) { t -> TierRow(t, data, megaTypes, onOpen, Capped.padding(bottom = Spacing.sm)) }
            if (tiers.isNotEmpty()) item(key = "tiers-share") {
                PixelButton(SHARE_TIERS, { sharing = true }, Capped.padding(top = Rhythm.block), icon = ShareIcons.image)
            }
            return@MetaList
        }
        item(key = "search") {
            PixelSearchBar(query, onQuery, "Search ${rows.size} Pokémon", Capped.padding(top = Rhythm.block, bottom = Rhythm.header))
        }
        if (shown.isEmpty()) item(key = "none") { Body("No Pokémon match \"${query.trim()}\".", Capped) }
        itemsIndexed(shown, key = { _, r -> r.id }) { i, r ->
            Column(Capped) {
                if (i > 0) PixelDivider()
                MetaUsageRow(r, usageSetLine(r.mon, data), fit, { onOpen(r.id) })
            }
        }
    }
    if (sharing) TierShareSheet(s, tiers, onMessage) { sharing = false }
}

/** Frame 51 over Smogon's months: the top riser as the hero (never repeated below), then Rising, Falling and New. */
@Composable
private fun MoversTab(s: MetaState, list: LazyListState, contentDp: Float, fontScale: Float, checking: Boolean, onCheck: () -> Unit, onOpen: (String) -> Unit) {
    // Wisp idea 15: "Share this week" draws what this tab shows as a picture card; nothing moved, nothing to share.
    val week = remember(s.liveMovers, s.movers, s.file, s.format, s.doubles) { metaWeekOf(s) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    if (sharing && week != null) MetaWeekSheet(week) { sharing = false }
    val onShare = if (week != null) ({ sharing = true }) else null
    s.liveMovers?.let { return LiveMoversTab(it, s.doubles, list, contentDp, fontScale, checking, onCheck, onOpen, onShare) }
    val f = s.format!!
    val m = s.movers
    val hero = remember(m) { heroOf(m) }
    val rest = hero?.rest ?: m
    MetaList(list) {
        item(key = "header") { UsageHeader(s, checking, onCheck, second = compareMonth(f) ?: "Only one month of numbers so far.") }
        compareNote(f)?.let { note -> item(key = "compare") { Body(note, Capped) } }
        if (s.live != null) item(key = "why-smogon") { Body(SMOGON_MOVERS_NOTE, Capped) }
        onShare?.let { item(key = "share") { ShareWeekButton(week!!.shareLabel, it) } }
        if (m.isEmpty) item(key = "flat") { Body("No big changes since last month.", Capped) }
        else {
            hero?.let { h -> item(key = "hero") { TopRiserHero(h.row, live = false, { onOpen(h.row.id) }, Capped) } }
            // Rising and Falling go by the change, so a usage rank beside them read as an unsorted list; New goes by rank and keeps it.
            moverSection("rising", "Rising", rest.rising, false, showRank = false, none = if (hero != null) null else "None this month.", contentDp, fontScale, onOpen)
            moverSection("falling", "Falling", rest.falling, false, showRank = false, none = "None this month.", contentDp, fontScale, onOpen)
            moverSection("new", "New", rest.new, false, showRank = true, none = "None this month.", contentDp, fontScale, onOpen)
        }
    }
}

/** Movers from live ranks alone: places moved on the ladder since a snapshot at least 7 days old, never Smogon's months. */
@Composable
private fun LiveMoversTab(
    m: LiveMoverState, doubles: Boolean, list: LazyListState, contentDp: Float, fontScale: Float, checking: Boolean, onCheck: () -> Unit, onOpen: (String) -> Unit,
    onShare: (() -> Unit)?,
) {
    val sections = m.sections
    val hero = remember(sections) { heroOf(sections) }
    val rest = hero?.rest ?: sections
    MetaList(list) {
        item(key = "header") { LiveRanksHeader(m.updated, doubles, checking, onCheck) }
        item(key = "compare") { Body(liveCompareText(m.since), Capped) }
        onShare?.let { item(key = "share") { ShareWeekButton(SHARE_THIS_WEEK, it) } }
        if (sections.isEmpty) item(key = "flat") { Body("No big changes on the ladder since then.", Capped) }
        else {
            hero?.let { h -> item(key = "hero") { TopRiserHero(h.row, live = true, { onOpen(h.row.id) }, Capped) } }
            // Rising and Falling go by places moved; New goes by rank and keeps it, as with Smogon's movers.
            moverSection("rising", "Rising", rest.rising, true, showRank = false, none = if (hero != null) null else LIVE_NONE, contentDp, fontScale, onOpen)
            moverSection("falling", "Falling", rest.falling, true, showRank = false, none = LIVE_NONE, contentDp, fontScale, onOpen)
            moverSection("new", "New", rest.new, true, showRank = true, none = LIVE_NONE, contentDp, fontScale, onOpen)
        }
    }
}

private const val LIVE_NONE = "None since then."

/** Movers' one share action: secondary, so the tab keeps no gold button of its own. */
@Composable
private fun ShareWeekButton(label: String, onClick: () -> Unit) = Box(Capped) {
    PixelButton(label, onClick, style = PixelButtonStyle.Secondary, icon = ShareIcons.image, spokenText = "$label as a picture")
}

/** The Meta this week card in the share sheet, drawn in the app's theme. */
@Composable
private fun MetaWeekSheet(week: MetaWeek, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val spoken = remember(week) { week.title + ": " + week.sections.joinToString("; ") { sec -> sec.title + " " + sec.entries.joinToString(", ") { it.name } } }
    CardShareSheet(
        week.shareLabel, spoken, week, { dark -> renderMetaWeekCard(context, week, dark) }, week.title, "Share meta picture", "meta-week-card.png",
        // The tab's snackbar sits under the sheet: a failed share shows as a note in the sheet.
        onMessage = null, onDismiss = onDismiss, aspect = 0.72f,
    )
}

/**
 * Wisp idea 12, the tournament library: the source header, the With/Without filter line, then one row per team (event, placing,
 * record, date, six sprites) touching with a line between, and the source line last. A tap on a row offers "Copy to my teams",
 * "Plan against this team" and the tournament page. No player names: the data has none.
 */
@Composable
private fun TeamsTab(
    s: MetaState, data: GameData, list: LazyListState, checking: Boolean, onCheck: () -> Unit,
    onCopy: (Tournament, TourTeam) -> Unit, onOpen: (String) -> Unit, onPlan: (String) -> Unit,
    filter: TourFilter, onFilter: (TourFilter) -> Unit, contentDp: Float, onDoubles: () -> Unit,
) {
    val file = s.tournaments
    val events = s.events
    val library = remember(events, data) { libraryTeams(events, data) }
    val shown = remember(library, filter, data) { filterLibrary(library, filter, data) }
    val choices = remember(library, data) { libraryChoices(library, data) }
    var picking by rememberSaveable { mutableStateOf<Boolean?>(null) } // true: With…, false: Without…
    var chosen by rememberSaveable { mutableStateOf<String?>(null) } // the [foeKey] of the row whose actions are open
    val sprites = tourSprites(tourSpriteRoom(contentDp))
    MetaList(list, gap = 0.dp) { // the rows touch, with a divider between them
        // Tournaments are Doubles only: Singles says so and offers 2v2 instead of listing Doubles teams under 1v1.
        if (!s.doubles) {
            item(key = "doubles") { EmptyState(BittoPose.Sleeping, DOUBLES_ONLY, SINGLES_TEAMS_BODY, Capped) { PixelButton("Show Doubles", onDoubles) } }
            return@MetaList
        }
        if (file == null || events.isEmpty()) {
            item { MetaLoadProblem(checking, onCheck) }
            return@MetaList
        }
        item(key = "header") { TournamentHeader(file, events.size, checking, onCheck) }
        item(key = "filters") {
            LibraryFilters(filter, data, { picking = it }, { onFilter(filter.removed(it)) }, Capped.padding(top = Rhythm.block, bottom = Rhythm.header))
        }
        if (shown.isEmpty()) item(key = "none") {
            EmptyState(BittoPose.Thinking, NO_TEAMS_MATCH, null, Capped) {
                PixelButton(CLEAR_FILTERS, { onFilter(TourFilter()) }, style = PixelButtonStyle.Secondary)
            }
        }
        itemsIndexed(shown, key = { _, t -> foeKey(t) }) { i, t ->
            Column(Capped) {
                if (i > 0) PixelDivider()
                LibraryRow(t, data, sprites) { chosen = foeKey(t) }
            }
        }
        hiddenTeamsNote(hiddenLibraryTeams(events, library))?.let { note -> item(key = "hidden") { Body(note, Capped.padding(top = Rhythm.block)) } }
        item(key = "source") { SourceLine(file.label, file.source, file.sourceUrl, Capped.padding(top = Rhythm.block)) }
    }
    picking?.let { with ->
        SpeciesPickerSheet(choices, { id -> onFilter(if (with) filter.with(id, data) else filter.without(id, data)); picking = null }, { picking = null })
    }
    chosen?.let { key ->
        // A newer file may no longer have it: then no sheet, and the key goes.
        val t = library.firstOrNull { foeKey(it) == key }
        if (t == null) LaunchedEffect(key) { chosen = null }
        else ActionSheet(libraryTitle(t), listOf(
            SheetAction(COPY_TO_MY_TEAMS, PixelIcons.copy, "Into the Tournament teams folder") { onCopy(t.tournament, t.team) },
            SheetAction(PLAN_AGAINST, PixelIcons.teams, "Pick your 4 against it in Battle plan") { onPlan(key) },
            SheetAction("Open tournament", PixelIcons.chevronRight, t.tournament.name) { onOpen(t.tournament.id) },
        )) { chosen = null }
    }
}

/** Short: "Limitless · M-D · 18 events"; the sheet adds the Stat Points warning and how the library works. */
@Composable
private fun TournamentHeader(file: TournamentFile, events: Int, checking: Boolean, onCheck: () -> Unit) = FileMetaHeader(
    file.label, listOf("${file.label} · ${file.regulation.removePrefix("Reg ")} · $events events", "${file.label} · $events events"),
    "Updated ${dateText(file.generatedAt)}", tournamentInfo(file, events).let { it.copy(notes = it.notes + LIBRARY_HELP) }, checking, onCheck, Capped,
)

@Composable
internal fun Body(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
