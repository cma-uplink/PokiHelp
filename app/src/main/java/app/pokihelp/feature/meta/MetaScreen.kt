package app.pokihelp.feature.meta

import app.pokihelp.ui.openBesideMark
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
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
import app.pokihelp.feature.datastatus.DataStatusLink
import java.util.UUID
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.feature.datastatus.liveRetry
import app.pokihelp.feature.ranked.OneLineText
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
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
    val fallbackRetry by vm.fallbackRetry.collectAsStateWithLifecycle()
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
    // UI wave B32: the Tiers view's "Names" switch (names under the sprites, 5 columns), kept for the same reason.
    var tierNames by rememberSaveable { mutableStateOf(false) }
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
                    MetaBody.USAGE -> UsageTab(
                        s!!, data, lists[0], usageFit, checking, vm::onCheck, openUsage, usageQuery, { usageQuery = it }, usageView, { usageView = it }, say,
                        tierNames, { tierNames = it },
                        fallback = fallbackRetry, onFallbackRetry = { vm.onFallbackRetry(s.doubles) }, onFallbackShown = { vm.readFallbackGate(s.doubles) },
                    )
                    MetaBody.MOVERS -> MoversTab(s!!, lists[1], moverContent, fontScale, checking, vm::onCheck, openUsage, data.regulation)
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
    second: String? = s.file?.let { "Updated ${dateText(it.generatedAt)}" }, notes: List<String> = emptyList(), help: Boolean = true,
) {
    val f = s.format ?: return
    val file = s.file ?: return
    FileMetaHeader(file.label, usageSourceShorts(file.label, f), second, usageInfo(s, notes) ?: return, checking, onCheck, Capped, help = help)
}

/** The live credit header for a tab built on live ranks built on [updated] (Usage, live Movers, a live Watchlist). */
@Composable
internal fun LiveRanksHeader(updated: String, doubles: Boolean, checking: Boolean, onCheck: () -> Unit, notes: List<String> = emptyList(), help: Boolean = true) =
    LiveMetaHeader(liveHeaderLines(updated, doubles), liveInfo(notes), checking, onCheck, Capped, help = help)

/** UI wave A4/A8: a Meta tab's source credit, once, as a quiet footer at the end of the tab ([content]: the credit without its "?"). */
internal fun LazyListScope.creditFooter(content: @Composable () -> Unit) = item(key = "credit") {
    Box(Capped.padding(top = Rhythm.section)) { content() }
}

/** What a usage tab's "?" opens: the live rank note while live ranks show, else the Smogon or sample source; null without either. */
internal fun usageTabInfo(s: MetaState, notes: List<String>): SourceInfo? = if (s.live != null) liveInfo(notes) else usageInfo(s, notes)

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

/** Shown under the Usage header while Smogon's monthly list stands in for the live ranks, with Retry beside it (wave 3 item 11). */
const val LIVE_FALLBACK_NOTE = "Smogon list · live ranks not loaded"
const val RETRY = "Retry"

/**
 * Wave 3 item 11: one line while Smogon's list stands in for the live ranks, with an inline Retry (a text button, never gold: the
 * tab's gold is Share tiers). Retry keeps Data status's limits; when they hold it back, the line under it says when it may.
 */
@Composable
internal fun LiveFallbackNotice(retry: FallbackRetry, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OneLineText(LIVE_FALLBACK_NOTE, Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = muted)
            InlineTextButton(if (retry.running) "Fetching…" else RETRY, onRetry, enabled = retry.allowed, spoken = "Try live ranks again")
        }
        retry.note?.let { OneLineText(it, Modifier.padding(bottom = Spacing.xs), style = MaterialTheme.pokiType.caption, color = muted) }
    }
}

/** A quiet text action: the label only (semibold ink), a 48 dp target, no tile. Disabled reads muted. */
@Composable
internal fun InlineTextButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, spoken: String = label) {
    val c = MaterialTheme.colorScheme
    Box(
        modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).pixelClickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = spoken; role = Role.Button; if (!enabled) disabled() }
            .padding(horizontal = Spacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.SemiBold), color = if (enabled) c.onSurface else c.onSurfaceVariant.copy(alpha = 0.6f), maxLines = 1, softWrap = false)
    }
}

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
            DataStatusLink() // wave 2 item 5: what is live, saved and how old
        }
    }
}

/**
 * Frame 50: the live top 20's sets are asked for here only (Q89); header, the List · Tiers switch, then search and the rows
 * touching with a line between, or the tiers (Wisp idea 9) with "Share tiers", that view's one gold action.
 */
@Composable
internal fun UsageTab(
    s: MetaState, data: GameData, list: LazyListState, fit: UsageRowFit, checking: Boolean, onCheck: () -> Unit, onOpen: (String) -> Unit,
    query: String, onQuery: (String) -> Unit, view: Int, onView: (Int) -> Unit, onMessage: (String) -> Unit,
    names: Boolean = false, onNames: (Boolean) -> Unit = {},
    fallback: FallbackRetry = FallbackRetry(), onFallbackRetry: () -> Unit = {}, onFallbackShown: () -> Unit = {},
) {
    AskForTopSets(data, s.doubles)
    val rows = s.live?.rows ?: s.rows
    val shown = remember(rows, query) { filterRows(rows, query) }
    val tiers = remember(rows) { tiersByRank(rows) }
    val megaTypes = remember(data) { megaTypesByItem(data.species) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    // The arrows' base goes in the "?" sheet, so the rows stay one line.
    val notes = listOfNotNull(arrowSince(s)?.let(::arrowNote))
    val info = usageTabInfo(s, notes)
    MetaList(list, gap = 0.dp) { // the rows touch, with a divider between them
        // UI wave A4: the List · Tiers switch first, the "?" beside it; the source credit moves to the foot of the tab.
        item(key = "view") {
            Row(Capped, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SegmentedControl(USAGE_VIEWS, view, onView, Modifier.weight(1f))
                info?.let { MetaHelp(it, checking, onCheck) }
            }
        }
        // Live ranks are the main source: say so whenever the Smogon fallback is on screen.
        if (showsLiveFallbackNote(s)) item(key = "fallback") {
            LaunchedEffect(s.doubles) { onFallbackShown() } // the gate, read from files when the notice shows
            LiveFallbackNotice(fallback, onFallbackRetry, Capped.padding(top = Spacing.xs))
        }
        // The live credit their API rules ask for, in full, linked to their site; else the Smogon or Sample lines in the same spot.
        val footer: LazyListScope.() -> Unit = {
            creditFooter {
                s.live?.let { LiveRanksHeader(it.updated, s.doubles, checking, onCheck, notes, help = false) }
                    ?: UsageHeader(s, checking, onCheck, second = usageSecondLine(s), notes = notes, help = false)
            }
        }
        if (view == TIERS_VIEW) {
            item(key = "tiers-head") {
                SectionLabel(TIERS_HEADING, Capped.padding(top = Rhythm.block, bottom = Rhythm.header)) {
                    PixelFilterChip(TIER_NAMES_CHIP, names, { onNames(!names) })
                }
            }
            items(tiers, key = { "tier-${it.name}" }) { t -> TierRow(t, data, megaTypes, onOpen, Capped.padding(bottom = Spacing.sm), names = names) }
            if (tiers.isNotEmpty()) item(key = "tiers-share") {
                PixelButton(SHARE_TIERS, { sharing = true }, Capped.padding(top = Rhythm.block), icon = ShareIcons.image)
            }
            footer()
            return@MetaList
        }
        item(key = "search") {
            PixelSearchBar(query, onQuery, "Search ${rows.size} Pokémon", Capped.padding(top = Rhythm.block, bottom = Rhythm.header))
        }
        if (shown.isEmpty()) item(key = "none") { Body("No Pokémon match \"${query.trim()}\".", Capped) }
        itemsIndexed(shown, key = { _, r -> r.id }) { i, r ->
            Column(Capped.openBesideMark(r.id)) { // marked while its page is open beside (wave 3 item 3)
                if (i > 0) PixelDivider()
                MetaUsageRow(r, usageSetLine(r.mon, data), fit, { onOpen(r.id) })
            }
        }
        footer()
    }
    if (sharing) TierShareSheet(s, tiers, onMessage) { sharing = false }
}

/**
 * Frame 51 over Smogon's months: the top riser as the hero (never repeated below), then Rising, Falling and New. UI wave A4/B33:
 * the page opens on what it compares with, Share as an icon and the "?" (the explainers live there); an amber notice when the
 * months shown are an older regulation than the app's [appRegulation]; the source credit last.
 */
@Composable
internal fun MoversTab(
    s: MetaState, list: LazyListState, contentDp: Float, fontScale: Float, checking: Boolean, onCheck: () -> Unit, onOpen: (String) -> Unit,
    appRegulation: String = "",
) {
    // Wisp idea 15: "Share this week" draws what this tab shows as a picture card; nothing moved, nothing to share.
    val week = remember(s.liveMovers, s.movers, s.file, s.format, s.doubles) { metaWeekOf(s) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    if (sharing && week != null) MetaWeekSheet(week) { sharing = false }
    val onShare = if (week != null) ({ sharing = true }) else null
    s.liveMovers?.let { return LiveMoversTab(it, s.doubles, list, contentDp, fontScale, checking, onCheck, onOpen, onShare, week?.shareLabel ?: SHARE_THIS_WEEK) }
    val f = s.format!!
    val m = s.movers
    val hero = remember(m) { heroOf(m) }
    val rest = hero?.rest ?: m
    // The explainers go behind the "?": the cross-regulation note, and why Smogon's months stand in for live movers.
    val notes = listOfNotNull(compareNote(f), SMOGON_MOVERS_NOTE.takeIf { s.live != null })
    val older = olderMoversNotice(f.regulation, appRegulation, live = s.live != null)
    MetaList(list) {
        older?.let { text -> item(key = "older") { AmberNotice(text, Capped) } }
        item(key = "top") {
            MoversTopRow(compareMonth(f) ?: "Only one month of numbers so far.", week?.shareLabel, onShare, usageInfo(s, notes), checking, onCheck)
        }
        if (m.isEmpty) item(key = "flat") { Body("No big changes since last month.", Capped) }
        else {
            hero?.let { h -> item(key = "hero") { TopRiserHero(h.row, live = false, { onOpen(h.row.id) }, Capped, months = f.months) } }
            // Rising and Falling go by the change, so a usage rank beside them read as an unsorted list; New goes by rank and keeps it.
            moverSection("rising", "Rising", rest.rising, false, showRank = false, none = if (hero != null) null else "None this month.", contentDp, fontScale, onOpen, f.months)
            moverSection("falling", "Falling", rest.falling, false, showRank = false, none = "None this month.", contentDp, fontScale, onOpen, f.months)
            moverSection("new", "New", rest.new, false, showRank = true, none = null, contentDp, fontScale, onOpen, f.months) // empty: no card (wave 3)
        }
        creditFooter { UsageHeader(s, checking, onCheck, notes = notes, help = false) }
    }
}

/** Movers' first row: what the numbers compare with, then Share as an icon (Wisp idea 15) and the "?" ([info] null: none). */
@Composable
private fun MoversTopRow(compare: String, shareLabel: String?, onShare: (() -> Unit)?, info: SourceInfo?, checking: Boolean, onCheck: () -> Unit) =
    Row(Capped.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(compare, Modifier.weight(1f), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Secondary: the tab keeps no gold button of its own.
        if (onShare != null && shareLabel != null) PixelIconButton(ShareIcons.image, "$shareLabel as a picture", onShare, boxed = false)
        info?.let { MetaHelp(it, checking, onCheck) }
    }

/** UI wave B33: an amber line when what a tab shows is not what the format pill says. Icon and words, never colour alone. */
@Composable
internal fun AmberNotice(text: String, modifier: Modifier = Modifier) {
    val x = MaterialTheme.pokiColors
    Row(
        modifier.pixelSurface(shape = PixelShapes.c4, fill = x.warningContainer).padding(horizontal = Spacing.sm, vertical = Spacing.xs),
        verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        PixelIcon(app.pokihelp.core.designsystem.components.StatusGlyphs.watch, null, Modifier.padding(top = 2.dp), size = Dense.glyph, tint = x.onWarningContainer) // wave 3 item 7: amber is "!"
        Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = x.onWarningContainer)
    }
}

/** Movers from live ranks alone: places moved on the ladder since a snapshot at least 7 days old, never Smogon's months. */
@Composable
private fun LiveMoversTab(
    m: LiveMoverState, doubles: Boolean, list: LazyListState, contentDp: Float, fontScale: Float, checking: Boolean, onCheck: () -> Unit, onOpen: (String) -> Unit,
    onShare: (() -> Unit)?, shareLabel: String = SHARE_THIS_WEEK,
) {
    val sections = m.sections
    val hero = remember(sections) { heroOf(sections) }
    val rest = hero?.rest ?: sections
    MetaList(list) {
        item(key = "top") { MoversTopRow(liveCompareText(m.since), shareLabel, onShare, liveInfo(), checking, onCheck) }
        if (sections.isEmpty) item(key = "flat") { Body("No big changes on the ladder since then.", Capped) }
        else {
            hero?.let { h -> item(key = "hero") { TopRiserHero(h.row, live = true, { onOpen(h.row.id) }, Capped) } }
            // Rising and Falling go by places moved; New goes by rank and keeps it, as with Smogon's movers.
            moverSection("rising", "Rising", rest.rising, true, showRank = false, none = if (hero != null) null else LIVE_NONE, contentDp, fontScale, onOpen)
            moverSection("falling", "Falling", rest.falling, true, showRank = false, none = LIVE_NONE, contentDp, fontScale, onOpen)
            moverSection("new", "New", rest.new, true, showRank = true, none = null, contentDp, fontScale, onOpen)
        }
        creditFooter { LiveRanksHeader(m.updated, doubles, checking, onCheck, help = false) }
    }
}

private const val LIVE_NONE = "None since then."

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
 * Wisp idea 12, the tournament library: the Has/Excludes filter line, then the teams grouped under one sticky header per event
 * (UI wave A8: name, date, players; each row "1st · 11–1" and six sprites) touching with a line between, and the source last.
 * A tap on a row offers "Copy to my teams", "Plan against this team" and the tournament page. No player names: the data has none.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TeamsTab(
    s: MetaState, data: GameData, list: LazyListState, checking: Boolean, onCheck: () -> Unit,
    onCopy: (Tournament, TourTeam) -> Unit, onOpen: (String) -> Unit, onPlan: (String) -> Unit,
    filter: TourFilter, onFilter: (TourFilter) -> Unit, contentDp: Float, onDoubles: () -> Unit,
) {
    val file = s.tournaments
    val events = s.events
    val library = remember(events, data) { libraryTeams(events, data) }
    val shown = remember(library, filter, data) { filterLibrary(library, filter, data) }
    val choices = remember(library, data) { libraryChoices(library, data) }
    var picking by rememberSaveable { mutableStateOf<Boolean?>(null) } // true: Has, false: Excludes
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
        item(key = "filters") {
            Row(Capped.padding(bottom = Rhythm.header), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                LibraryFilters(filter, data, { picking = it }, { onFilter(filter.removed(it)) }, Modifier.weight(1f))
                MetaHelp(tournamentInfo(file, events.size).let { it.copy(notes = it.notes + LIBRARY_HELP) }, checking, onCheck)
            }
        }
        if (shown.isEmpty()) item(key = "none") {
            EmptyState(BittoPose.Thinking, NO_TEAMS_MATCH, null, Capped) {
                PixelButton(CLEAR_FILTERS, { onFilter(TourFilter()) }, style = PixelButtonStyle.Secondary)
            }
        }
        libraryGroups(shown).forEachIndexed { g, group ->
            stickyHeader(key = "event-${group.tournament.id}") { EventHeader(group.tournament, Capped, first = g == 0) }
            itemsIndexed(group.teams, key = { _, t -> foeKey(t) }) { i, t ->
                Column(Capped) {
                    if (i > 0) PixelDivider()
                    LibraryRow(t, data, sprites) { chosen = foeKey(t) }
                }
            }
        }
        hiddenTeamsNote(hiddenLibraryTeams(events, library))?.let { note -> item(key = "hidden") { Body(note, Capped.padding(top = Rhythm.block)) } }
        creditFooter {
            Column {
                TournamentHeader(file, events.size, checking, onCheck, help = false)
                SourceLine(file.label, file.source, file.sourceUrl, Modifier.fillMaxWidth())
            }
        }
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
private fun TournamentHeader(file: TournamentFile, events: Int, checking: Boolean, onCheck: () -> Unit, help: Boolean = true) = FileMetaHeader(
    file.label, listOf("${file.label} · ${file.regulation.removePrefix("Reg ")} · $events events", "${file.label} · $events events"),
    "Updated ${dateText(file.generatedAt)}", tournamentInfo(file, events).let { it.copy(notes = it.notes + LIBRARY_HELP) }, checking, onCheck, Capped, help = help,
)

/** UI wave A8: one event's sticky header in the library, its name (two lines at most) over "21 Dec · 101 players"; opaque, as rows pass under it. */
@Composable
private fun EventHeader(t: Tournament, modifier: Modifier, first: Boolean) {
    val tt = MaterialTheme.pokiType
    Column(
        modifier.background(MaterialTheme.colorScheme.background).padding(top = if (first) 0.dp else Spacing.lg, bottom = Spacing.xs) // owner rule: 16 dp, it was 24
            .semantics(mergeDescendants = true) { heading() },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        OneLineText(t.name, style = tt.cardTitle) // wave 3 item 8: one line, then "…"; the full name is in the row's sheet
        Text(eventLine(t), style = tt.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        PixelDivider(Modifier.padding(top = Spacing.xs))
    }
}

@Composable
internal fun Body(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
