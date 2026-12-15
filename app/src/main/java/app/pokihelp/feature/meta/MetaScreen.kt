package app.pokihelp.feature.meta

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.data.meta.TournamentFile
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
import app.pokihelp.core.designsystem.components.PixelSnackbar
import app.pokihelp.core.designsystem.components.PixelTabRow
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.dex.DetailTab
import app.pokihelp.feature.dex.DetailTabRequest
import app.pokihelp.feature.pro.usageSourceText
import app.pokihelp.ui.LocalAppContainer
import java.util.UUID

/** Gates the Meta tab and the tournament screen (P1, P2). PT5 sets it to true in its last commit. */
const val META_READY = false

val META_TABS = listOf("Usage", "Movers", "Teams", "Watchlist")
const val LADDER_NOTE = "From Pokémon Showdown ladder battles, not in-game ranked."
const val DOUBLES_ONLY = "Tournament teams are Doubles only."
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
                )
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val checking by vm.checking.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm) {
        vm.messages.collect { m ->
            val r = snackbar.showSnackbar(m.text, actionLabel = if (m.openTeamId != null) "Open" else null)
            if (r == SnackbarResult.ActionPerformed) m.openTeamId?.let(onOpenTeam)
        }
    }
    // Opens the Pokémon page on its Usage tab.
    val openUsage = { id: String -> DetailTabRequest.request(id, DetailTab.USAGE); onOpenPokemon(id) }
    var tab by rememberSaveable { mutableStateOf(0) }
    val lists = List(META_TABS.size) { rememberLazyListState() }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            PixelTabRow(META_TABS, tab, { tab = it }, scrollable = true)
            val s = state
            when {
                s == null -> SkeletonBlock(Modifier.fillMaxWidth().padding(screenPadding()).height(240.dp))
                tab == 2 -> TeamsTab(s, data, lists[2], checking, vm::onCheck, vm::onCopy, onOpenTournament)
                s.format == null -> LoadProblem(lists[tab], checking, vm::onCheck)
                tab == 0 -> UsageTab(s, lists[0], checking, vm::onCheck, openUsage)
                tab == 1 -> MoversTab(s, lists[1], checking, vm::onCheck, openUsage)
                else -> WatchlistTab(vm, s, data, lists[3], checking, openUsage, onOpenTeam, onOpenCounters)
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter)) { PixelSnackbar(it) }
    }
}

/** A lazy list whose items are capped at [MaxContentWidth] and centred, with the screen padding (spec 8.0). */
@Composable
internal fun MetaList(state: LazyListState, content: LazyListScope.() -> Unit) = LazyColumn(
    Modifier.fillMaxSize(), state = state, horizontalAlignment = Alignment.CenterHorizontally,
    contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), top = Spacing.md, bottom = Spacing.xl * 3), // room for a snackbar
    verticalArrangement = Arrangement.spacedBy(Spacing.sm), content = content,
)

internal val Capped = Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()

/** The usage header (Usage, Movers, Watchlist). */
@Composable
internal fun UsageHeader(s: MetaState, checking: Boolean, onCheck: () -> Unit) {
    val f = s.format ?: return
    val file = s.file ?: return
    MetaHeader(
        file.label, usageSourceText(file.label, f), file.sourceUrl, dateText(file.generatedAt), listOfNotNull(LADDER_NOTE, s.regulationNote),
        checking, onCheck, Capped,
    )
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
private fun UsageTab(s: MetaState, list: LazyListState, checking: Boolean, onCheck: () -> Unit, onOpen: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(s.rows, query) { filterRows(s.rows, query) }
    val top = s.rows.firstOrNull()?.mon?.usage ?: 0.0
    MetaList(list) {
        item(key = "header") { UsageHeader(s, checking, onCheck) }
        item(key = "search") { PixelSearchBar(query, { query = it }, "Search ${s.rows.size} Pokémon", Capped, onClear = { query = "" }) }
        if (shown.isEmpty()) item(key = "none") { Body("No Pokémon match \"${query.trim()}\".", Capped) }
        items(shown, key = { it.id }) { r -> UsageRowItem(r, top, { onOpen(r.id) }, Capped) }
    }
}

@Composable
private fun MoversTab(s: MetaState, list: LazyListState, checking: Boolean, onCheck: () -> Unit, onOpen: (String) -> Unit) {
    val f = s.format!!
    val top = s.rows.firstOrNull()?.mon?.usage ?: 0.0
    val m = s.movers
    MetaList(list) {
        item(key = "header") { UsageHeader(s, checking, onCheck) }
        item(key = "compare") { Body(listOfNotNull(compareMonth(f)?.let { "$it." }, compareNote(f)).joinToString(" ").ifEmpty { "Only one month of numbers so far." }, Capped) }
        if (m.isEmpty) item(key = "flat") { Body("No big changes since last month.", Capped) }
        else {
            moverCard("rising", "Rising", m.rising, top, onOpen)
            moverCard("falling", "Falling", m.falling, top, onOpen)
            moverCard("new", "New this month", m.new, top, onOpen)
        }
    }
}

private fun LazyListScope.moverCard(key: String, title: String, rows: List<UsageRow>, top: Double, onOpen: (String) -> Unit) = item(key = key) {
    SectionCard(title, Capped) {
        if (rows.isEmpty()) Body("None this month.")
        rows.forEach { r -> UsageRowItem(r, top, { onOpen(r.id) }) }
    }
}

@Composable
private fun TeamsTab(
    s: MetaState, data: GameData, list: LazyListState, checking: Boolean, onCheck: () -> Unit,
    onCopy: (Tournament, app.pokihelp.core.data.meta.TourTeam) -> Unit, onOpen: (String) -> Unit,
) {
    val file = s.tournaments
    val events = file?.tournaments.orEmpty()
    val perRow = if (LocalWidthClass.current == WidthClass.Expanded) 2 else 1
    MetaList(list) {
        if (file == null || events.isEmpty()) {
            item { EmptyState(BittoPose.Error, LOAD_TITLE, LOAD_BODY, Capped) { PixelButton(if (checking) "Checking" else "Check now", onCheck, enabled = !checking) } }
            return@MetaList
        }
        item(key = "header") { TournamentHeader(file, events.size, s.doubles, checking, onCheck) }
        items(events.chunked(perRow), key = { row -> row.first().id }) { row ->
            Row(Capped, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                row.forEach { t -> EventCard(t, data, { team -> onCopy(t, team) }, { onOpen(t.id) }, Modifier.weight(1f)) }
                if (row.size < perRow) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** "Limitless · Reg M-D · 18 tournaments", the Doubles-only note in Singles, and the Stat Points warning. */
@Composable
private fun TournamentHeader(file: TournamentFile, events: Int, doubles: Boolean, checking: Boolean, onCheck: () -> Unit) = MetaHeader(
    file.label, "${file.label} · ${file.regulation} · $events tournaments · top 8 teams", file.sourceUrl, dateText(file.generatedAt),
    listOfNotNull(DOUBLES_ONLY.takeUnless { doubles }, SP_NOTE), checking, onCheck, Capped,
)

private const val TOP_ROWS = 4

/** Spec 8.2 tournament card: name, date line, the top 4 (or all) teams with copy, "Show all 8" and "Open". */
@Composable
private fun EventCard(t: Tournament, data: GameData, onCopy: (app.pokihelp.core.data.meta.TourTeam) -> Unit, onOpen: () -> Unit, modifier: Modifier) {
    var all by rememberSaveable(t.id) { mutableStateOf(false) }
    PixelCard(modifier) {
        Text(t.name, style = MaterialTheme.pokiType.cardTitle)
        Body(tournamentLine(t))
        val teams = t.teams.sortedBy { it.placing }
        (if (all) teams else teams.take(TOP_ROWS)).forEach { team -> TourTeamRow(team, data, { onCopy(team) }) }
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
