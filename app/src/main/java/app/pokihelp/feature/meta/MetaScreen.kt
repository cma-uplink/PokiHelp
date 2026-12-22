package app.pokihelp.feature.meta

import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.components.DashedDivider
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import app.pokihelp.core.data.meta.BATTLE_DATA_LINK_LABEL
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.TOP_THREATS
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.PixelTabRow
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.dex.DetailTab
import app.pokihelp.feature.dex.DetailTabRequest
import app.pokihelp.feature.pro.sourceNote
import app.pokihelp.feature.pro.usageSourceText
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
const val LOAD_BODY = "Check your connection, then tap Check now."

/** P1, the Meta tab (spec 8.2): Usage | Movers | Teams | Watchlist, following the top bar's format. */
@Composable
fun MetaScreen(
    data: GameData, onOpenPokemon: (String) -> Unit, onOpenTournament: (String) -> Unit, onOpenTeam: (String) -> Unit,
    onOpenCounters: (threat: String, team: String) -> Unit,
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
                    refreshLive = container.meta::refreshLive,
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
            val r = snackbar.showSnackbar(m.text, actionLabel = if (m.openTeamId != null) "Open" else null, duration = SnackbarDuration.Short)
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
    val lists = List(META_TABS.size) { rememberLazyListState() }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            PixelTabRow(META_TABS, tab, { tab = it }, scrollable = true)
            val s = state
            // One width read for every row, so a list's columns line up.
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val content = minOf(maxWidth, MaxContentWidth) - screenPadding() * 2
                val fontScale = LocalDensity.current.fontScale
                val listRows = usageRowPlan(content.value, fontScale)
                val cardRows = usageRowPlan((content - narrowPad(Dense.cardPad, Dense.cardPadNarrow) * 2).value, fontScale)
                when (metaBody(s, tab)) {
                    MetaBody.LOADING -> SkeletonBlock(Modifier.fillMaxWidth().padding(screenPadding()).height(240.dp))
                    MetaBody.TEAMS -> TeamsTab(s!!, data, lists[2], checking, vm::onCheck, writing, vm::onCopy, onOpenTournament) {
                        scope.launch { container.preferences.setFormat(BattleFormat.DOUBLES) }
                    }
                    MetaBody.LOAD_PROBLEM -> LoadProblem(lists[tab], checking, vm::onCheck)
                    MetaBody.NO_MONTHLY -> NoMonthly(lists[tab])
                    MetaBody.USAGE -> UsageTab(s!!, lists[0], listRows, checking, vm::onCheck, openUsage)
                    MetaBody.MOVERS -> MoversTab(s!!, lists[1], cardRows, checking, vm::onCheck, openUsage)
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
    Modifier.fillMaxSize(), state = state, horizontalAlignment = Alignment.CenterHorizontally,
    contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), top = Spacing.xs, bottom = Spacing.xl * 3), // room for a snackbar
    verticalArrangement = Arrangement.spacedBy(gap), content = content,
)

internal val Capped = Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()

/** The usage header (Usage, Movers, Watchlist). */
@Composable
internal fun UsageHeader(s: MetaState, checking: Boolean, onCheck: () -> Unit) {
    val f = s.format ?: return
    val file = s.file ?: return
    MetaHeader(
        file.label, usageSourceShorts(file.label, f), usageSourceText(file.label, f), file.sourceUrl, dateText(file.generatedAt),
        listOfNotNull(sourceNote(usageSourceText(file.label, f)), LADDER_NOTE, s.regulationNote), checking, onCheck, Capped,
    )
}

/** The Usage tab's header over live ladder ranks: the credit their API rules ask for, in full, linked to their site. */
@Composable
private fun LiveHeader(live: LiveUsage, checking: Boolean, onCheck: () -> Unit) = LiveRanksHeader(live.updated, checking, onCheck)

/** The live credit header for a tab built on live ranks built on [updated] (Usage, live Movers, a live Watchlist). */
@Composable
internal fun LiveRanksHeader(updated: String, checking: Boolean, onCheck: () -> Unit) =
    LiveSourceHeader(liveHeaderText(updated), BATTLE_DATA_SITE, BATTLE_DATA_LINK_LABEL, listOf(RANK_ONLY_NOTE), checking, onCheck, Capped)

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

const val NO_MONTHLY_TITLE = "No monthly numbers for this format"
const val NO_MONTHLY_BODY = "Movers and the Watchlist use Smogon's monthly numbers, which this format doesn't have yet. The Usage tab shows the live ranks."

@Composable
private fun NoMonthly(list: LazyListState) = MetaList(list) {
    item { EmptyState(BittoPose.Sleeping, NO_MONTHLY_TITLE, NO_MONTHLY_BODY, Capped) }
}

@Composable
private fun LoadProblem(list: LazyListState, checking: Boolean, onCheck: () -> Unit) = MetaList(list) {
    item {
        EmptyState(BittoPose.Error, LOAD_TITLE, LOAD_BODY, Capped) {
            PixelButton(if (checking) "Checking" else "Check now", onCheck, enabled = !checking)
        }
    }
}

@Composable
private fun UsageTab(s: MetaState, list: LazyListState, rowPlan: UsageRowPlan, checking: Boolean, onCheck: () -> Unit, onOpen: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val rows = s.live?.rows ?: s.rows
    val shown = remember(rows, query) { filterRows(rows, query) }
    val top = rows.firstOrNull()?.mon?.usage ?: 0.0
    MetaList(list, gap = 0.dp) { // the rows touch, with a divider between them
        item(key = "header") { s.live?.let { LiveHeader(it, checking, onCheck) } ?: UsageHeader(s, checking, onCheck) }
        item(key = "search") {
            PixelSearchBar(query, { query = it }, "Search ${rows.size} Pokémon", Capped.padding(top = Rhythm.block, bottom = Rhythm.header), onClear = { query = "" })
        }
        if (shown.isEmpty()) item(key = "none") { Body("No Pokémon match \"${query.trim()}\".", Capped) }
        itemsIndexed(shown, key = { _, r -> r.id }) { i, r ->
            Column(Capped) {
                if (i > 0) DashedDivider()
                UsageRowItem(r, top, rowPlan, { onOpen(r.id) })
            }
        }
    }
}

@Composable
private fun MoversTab(s: MetaState, list: LazyListState, rowPlan: UsageRowPlan, checking: Boolean, onCheck: () -> Unit, onOpen: (String) -> Unit) {
    s.liveMovers?.let { return LiveMoversTab(it, list, rowPlan, checking, onCheck, onOpen) }
    val f = s.format!!
    val top = s.rows.firstOrNull()?.mon?.usage ?: 0.0
    val m = s.movers
    MetaList(list) {
        item(key = "header") { UsageHeader(s, checking, onCheck) }
        item(key = "compare") { Body(listOfNotNull(compareMonth(f)?.let { "$it." }, compareNote(f)).joinToString(" ").ifEmpty { "Only one month of numbers so far." }, Capped) }
        if (m.isEmpty) item(key = "flat") { Body("No big changes since last month.", Capped) }
        else {
            // Rising and Falling go by the change, so a usage rank beside them read as an unsorted list; New goes by rank and keeps it.
            moverCard("rising", "Rising", m.rising, top, rowPlan, onOpen, showRank = false)
            moverCard("falling", "Falling", m.falling, top, rowPlan, onOpen, showRank = false)
            moverCard("new", "New", m.new, top, rowPlan, onOpen, showRank = true)
        }
    }
}

/** Movers from live ranks alone: places moved on the ladder since a snapshot at least 7 days old, never Smogon's months. */
@Composable
private fun LiveMoversTab(m: LiveMoverState, list: LazyListState, rowPlan: UsageRowPlan, checking: Boolean, onCheck: () -> Unit, onOpen: (String) -> Unit) {
    val sections = m.sections
    MetaList(list) {
        item(key = "header") { LiveRanksHeader(m.updated, checking, onCheck) }
        item(key = "compare") { Body(liveCompareText(m.since), Capped) }
        if (sections.isEmpty) item(key = "flat") { Body("No big changes on the ladder since then.", Capped) }
        else {
            // Rising and Falling go by places moved; New goes by rank and keeps it, as with Smogon's movers.
            moverCard("rising", "Rising", sections.rising, 0.0, rowPlan, onOpen, showRank = false, none = LIVE_NONE)
            moverCard("falling", "Falling", sections.falling, 0.0, rowPlan, onOpen, showRank = false, none = LIVE_NONE)
            moverCard("new", "New", sections.new, 0.0, rowPlan, onOpen, showRank = true, none = LIVE_NONE)
        }
    }
}

private const val LIVE_NONE = "None since then."

private fun LazyListScope.moverCard(
    key: String, title: String, rows: List<UsageRow>, top: Double, rowPlan: UsageRowPlan, onOpen: (String) -> Unit, showRank: Boolean,
    none: String = "None this month.",
) = item(key = key) {
    SectionCard(title, Capped) {
        if (rows.isEmpty()) Body(none)
        rows.forEach { r -> UsageRowItem(r, top, rowPlan, { onOpen(r.id) }, showRank = showRank) }
    }
}

@Composable
private fun TeamsTab(
    s: MetaState, data: GameData, list: LazyListState, checking: Boolean, onCheck: () -> Unit, writing: Boolean,
    onCopy: (Tournament, app.pokihelp.core.data.meta.TourTeam) -> Unit, onOpen: (String) -> Unit, onDoubles: () -> Unit,
) {
    val file = s.tournaments
    val events = s.events
    val perRow = if (LocalWidthClass.current == WidthClass.Expanded) 2 else 1
    MetaList(list) {
        // Tournaments are Doubles only: Singles says so and offers 2v2 instead of listing Doubles teams under 1v1.
        if (!s.doubles) {
            item(key = "doubles") { EmptyState(BittoPose.Sleeping, DOUBLES_ONLY, SINGLES_TEAMS_BODY, Capped) { PixelButton("Show Doubles", onDoubles) } }
            return@MetaList
        }
        if (file == null || events.isEmpty()) {
            item { EmptyState(BittoPose.Error, LOAD_TITLE, LOAD_BODY, Capped) { PixelButton(if (checking) "Checking" else "Check now", onCheck, enabled = !checking) } }
            return@MetaList
        }
        item(key = "header") { TournamentHeader(file, events.size, checking, onCheck) }
        items(events.chunked(perRow), key = { row -> row.first().id }) { row ->
            Row(Capped, horizontalArrangement = Arrangement.spacedBy(Rhythm.block)) {
                row.forEach { t -> EventCard(t, data, writing, { team -> onCopy(t, team) }, { onOpen(t.id) }, Modifier.weight(1f)) }
                if (row.size < perRow) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Short: "Limitless · M-D · 18 events"; the details add the Stat Points warning. */
@Composable
private fun TournamentHeader(file: TournamentFile, events: Int, checking: Boolean, onCheck: () -> Unit) = MetaHeader(
    file.label, listOf("${file.label} · ${file.regulation.removePrefix("Reg ")} · $events events", "${file.label} · $events events"),
    "${file.source} · ${file.regulation} · $events tournaments · top 8 teams", file.sourceUrl, dateText(file.generatedAt),
    listOf(SP_NOTE), checking, onCheck, Capped,
)

private const val TOP_ROWS = 4

/** Spec 8.2 tournament card: name, date line, the top 4 (or all) teams with copy, "Show all 8" and "Open". */
@Composable
private fun EventCard(t: Tournament, data: GameData, writing: Boolean, onCopy: (app.pokihelp.core.data.meta.TourTeam) -> Unit, onOpen: () -> Unit, modifier: Modifier) {
    var all by rememberSaveable(t.id) { mutableStateOf(false) }
    PixelCard(modifier) {
        Text(t.name, Modifier.realName(t.name), style = MaterialTheme.pokiType.cardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Body(tournamentLine(t))
        val teams = remember(t, data) { shownTeams(t, data) } // only teams that copy whole (usableMetaTeam)
        (if (all) teams else teams.take(TOP_ROWS)).forEach { team -> TourTeamRow(t, team, data, { onCopy(team) }, copyEnabled = !writing) }
        hiddenTeamsNote(t.teams.size - teams.size)?.let { Body(it) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.End)) {
            if (teams.size > TOP_ROWS) {
                PixelButton(if (all) "Show top 4" else "Show all ${teams.size}", { all = !all }, style = PixelButtonStyle.Secondary, shorter = listOf(if (all) "Top 4" else "All ${teams.size}"))
            }
            PixelButton("Open", onOpen, spokenText = "Open ${t.name}")
        }
    }
}

@Composable
internal fun Body(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
