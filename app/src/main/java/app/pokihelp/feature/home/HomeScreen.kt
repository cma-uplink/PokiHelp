package app.pokihelp.feature.home

import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.core.designsystem.components.SkeletonCard
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import app.pokihelp.core.designsystem.components.ScrollToTopOn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.feature.meta.UsageRow
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.mascot.MascotCue
import app.pokihelp.core.designsystem.mascot.MascotScreen
import app.pokihelp.core.designsystem.mascot.homeCue
import app.pokihelp.core.designsystem.mascot.rememberMascotState
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.TeamMember
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.dex.DetailTab
import app.pokihelp.feature.dex.DetailTabRequest
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.dex.previewDetailData
import app.pokihelp.feature.ranked.GoalProgress
import app.pokihelp.feature.ranked.WinLoss
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.TeamListItem
import app.pokihelp.feature.teams.brainui.GradeView
import app.pokihelp.feature.tracker.TrackerStore
import app.pokihelp.feature.tracker.trackerDataStore
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.ui.Routes
import java.time.LocalTime
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Collects the view model. [onOpen] takes a route, a tab's included; [onOpenUpdate] opens the app's update dialog. */
@Composable
fun HomeScreen(
    data: GameData, snackbar: SnackbarHostState, onOpen: (String) -> Unit, onOpenUpdate: () -> Unit, modifier: Modifier = Modifier,
    scrollToTop: Flow<Unit> = emptyFlow(), // item 24: the Home tab tapped again
) {
    val container = LocalAppContainer.current
    val appContext = LocalContext.current.applicationContext
    val vm: HomeViewModel = viewModel(
        key = "home-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                HomeViewModel(
                    data, container.updates,
                    HomeSources(
                        container.teams.teams, container.teamSaver.pending, container.teamHistory.editedAt, container.preferences.recentSpecies,
                        container.preferences.lastCalc, TrackerStore(appContext.trackerDataStore).session, container.preferences.format,
                        container.brainHub.brains(data), { doubles -> container.meta.threatIds(doubles, data, container.samples) },
                        container.meta.usage, container.meta.tournaments, container.matches.state, container.seasons.state, container.teams::update,
                        shown = container.meta::shownUsage,
                        // Sets a threat surface already cached only: Home never asks for them at app start.
                        liveThreats = { doubles -> container.meta.cachedLiveThreats(doubles, data) },
                        liveMovers = container.meta::liveMovers,
                    ),
                )
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val page by vm.page.collectAsStateWithLifecycle()
    // Start-up measure: the app counts as fully drawn once Home's first page replaces its skeleton (Android's TTFD).
    ReportDrawnWhen { page != null }
    val writing by vm.writing.collectAsStateWithLifecycle()
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    LifecycleResumeEffect(vm) { vm.onResume(); onPauseOrDispose { } }
    val mascot = rememberHomeMascot()
    LaunchedEffect(vm) {
        vm.messages.collect { m ->
            val r = snackbar.showResult(m.text, m.kind, actionLabel = if (m.openTeamId != null) "Open" else null, duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) m.openTeamId?.let { onOpen(Routes.team(it)) }
        }
    }
    val list = rememberLazyListState()
    ScrollToTopOn(scrollToTop, list)
    HomeContent(
        data, state, page, onOpen, modifier, list = list,
        writing = writing, onDismissUpdate = vm::onDismissUpdate, onOpenUpdate = onOpenUpdate,
        onNewTeam = { vm.onNewTeam { onOpen(Routes.team(it)) } },
        // The app-wide preview for a shared team takes it from here.
        onPaste = {
            scope.launch {
                val text = clipboard.getClipEntry()?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(appContext)?.toString()
                if (text.isNullOrBlank()) snackbar.showResult("Copy a Showdown team first, then tap Paste", ResultKind.Failure) else container.incoming.value = text
            }
        },
        onCopy = vm::onCopy,
        mascot = mascot,
        onMascotShown = { if (homeGreetedBy(it, spotShown = true)) homeGreeted = true },
    )
}

/**
 * Home's mascot: new meta data since the last visit, else a greeting by the hour once per app start, else Idle. Idle until the
 * usage file's stamp is read, so it doesn't greet and then switch to the surprise; and as a spot's first cue never speaks, that
 * Idle opening is what lets the greeting speak.
 */
@Composable
private fun rememberHomeMascot(): MascotCue {
    val container = LocalAppContainer.current
    val prefs = container.preferences
    val greeted = remember { homeGreeted } // read once per visit: rotating or coming back doesn't greet again
    val hour = remember { LocalTime.now().hour }
    var newData by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) {
        combine(container.meta.usageStamp, container.meta.loaded) { stamp, loaded -> stamp to loaded }.distinctUntilChanged()
            .collect { (stamp, loaded) ->
                val seen = prefs.lastSeenMetaStamp.first()
                val fresh = homeNewData(loaded, stamp, seen) ?: return@collect
                newData = newData == true || fresh
                // Seen now, so the surprise plays once; a first launch stores its baseline.
                if (stamp != null && stamp != seen) prefs.setLastSeenMetaStamp(stamp)
            }
    }
    return newData?.let { homeCue(hour, it, greeted) } ?: MascotCue(BittoPose.Idle, null)
}

@Composable
fun HomeContent(
    data: GameData, state: HomeUiState, page: HomePage?, onOpen: (String) -> Unit, modifier: Modifier = Modifier,
    writing: Boolean = false,
    onDismissUpdate: () -> Unit = {},
    onOpenUpdate: () -> Unit,
    onNewTeam: () -> Unit = {}, onPaste: () -> Unit = {}, onCopy: (Tournament, TourTeam) -> Unit = { _, _ -> },
    mascot: MascotCue? = null, // the docked mascot's cue; null leaves it out (previews)
    onMascotShown: (MascotCue) -> Unit = {}, // each cue the spot really showed
    list: LazyListState = rememberLazyListState(),
) {
    val pad = screenPadding()
    val h = Modifier.padding(horizontal = pad)
    // Kept here, not in the card, so scrolling back never replays a reaction.
    val mascotState = rememberMascotState(MascotScreen.HOME)
    // A8: the mascot has no row of its own; it docks in the first team card's corner (empty states keep their own).
    val docked = mascot?.let { HomeMascot(it, mascotState, onMascotShown) }
    LazyColumn(
        modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(top = Spacing.xs, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        if (state.update.shownRelease() != null) item(key = "update") { UpdateCard(state.update, onDismissUpdate, onOpenUpdate, h) }
        if (page == null) item(key = "loading") { SkeletonCard(h, lines = 6) } else home(page, data, h, pad, onOpen, writing, onNewTeam, onPaste, onCopy, docked)
    }
}

/** Home itself, top to bottom: your team, pick up, tools, meta now, my season, then one credit footer for the page's data. */
private fun LazyListScope.home(
    page: HomePage, data: GameData, h: Modifier, pad: Dp, onOpen: (String) -> Unit, writing: Boolean,
    onNewTeam: () -> Unit, onPaste: () -> Unit, onCopy: (Tournament, TourTeam) -> Unit, mascot: HomeMascot?,
) {
    item(key = "team") {
        when (val t = page.teams) {
            HomeTeams.Error -> EmptyState(BittoPose.Error, "Couldn't load teams", "Your saved teams are kept. Open Teams or restart ${AppIdentity.APP_NAME} to try again.", h)
            is HomeTeams.Loaded ->
                if (t.teams.isEmpty()) FirstTeamCard(onNewTeam, onPaste, { onOpen(Routes.bestSix()) }, enabled = !writing, modifier = h)
                else TeamPager(t.teams, page.glances, onOpen, pad, mascot)
        }
    }
    page.pickUp?.let { item(key = "pickup") { PickUpRow(it, onOpen, h) } }
    item(key = "tools") { HomeTools(onOpen, h) }
    page.meta?.let { m ->
        item(key = "meta") {
            Column(h) {
                // Movers are named in the header, so the rows don't read as the most used; the live top ranks say "#1" themselves.
                LinkHeader("Meta now", IconMeaning.Meta, "Open Meta", { onOpen(Routes.META) }, caption = m.moversTitle?.takeIf { m.movers.isNotEmpty() }?.let(::moversCaption))
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    // A mover's page opens on its Usage tab, as from the Meta tab. The sources are in the footer.
                    LadderRows(m, { id -> DetailTabRequest.request(id, DetailTab.USAGE); onOpen(Routes.pokemon(id)) })
                    m.winner?.let { (t, team) -> WinnerCard(t, team, data, writing, { onOpen(Routes.tournament(it)) }, onCopy) }
                }
            }
        }
    }
    page.season?.let { s ->
        item(key = "season") {
            Column(h) {
                LinkHeader("My season", IconMeaning.Seasons, "Open Season goals", { onOpen(Routes.SEASONS) })
                SeasonCard(s, { onOpen(Routes.SEASONS) })
            }
        }
    }
    // The credit stays on the page whenever live data shows; Home is short, so the footer is a short scroll.
    val glances = (page.teams as? HomeTeams.Loaded)?.teams.orEmpty().take(MAX_HOME_TEAMS).mapNotNull { page.glances[it] }
    val credits = homeCredits(glances, page.meta)
    if (credits.isNotEmpty()) item(key = "credit") { HomeCreditFooter(credits, data.regulation, h) }
}

// Previews use hand-made values; nothing here ships in a production path.
private fun previewTeam(id: String, name: String) = HomeTeam(
    TeamListItem(id, name, listOf("garchomp" to "Dragon", "incineroar" to "Fire", "rillaboom" to "Grass", "sneasler" to "Fighting", "pelipper" to "Water").map { (s, t) -> TeamMember(s, t, s) } + TeamMember(null, "normal", "Empty slot")),
    emptyList(),
)

private val previewTeams = listOf(previewTeam("a", "Rain Balance"), previewTeam("b", "A team with a rather long name"))
private val previewPage = HomePage(
    HomeTeams.Loaded(previewTeams), PickUp(PickUpKind.CALC, listOf("Garchomp, Earthquake vs Incineroar", "Garchomp vs Incineroar"), Routes.CALC),
    previewTeams.associateWith { TeamGlance(GradeView("B", "Grade B · 68 of 100", "Grade B, 68 of 100", StatusTone.WARN), listOf(Attention("Weak to Rock: 3 of 6", ""), Attention("No answer to Garchomp", "")), source = "Updated 20 Dec 2026", top = 6, liveDate = "20 Dec 2026") },
    season = SeasonNow("Season Dec 2026", WinLoss(12, 8), GoalProgress("Wins 12 of 30", 0.4f, false, "18 wins to go")),
)
// Meta now: three ladder rows and a winner, and a winner alone (the ladder has no rows), so both cards draw in previews.
private fun previewRow(id: String, rank: Int, usage: Double, rising: Double? = null): UsageRow {
    val mon = UsageMon(id, rank, usage, abilities = emptyList(), items = emptyList(), moves = emptyList(), spreads = emptyList(), teammates = emptyList())
    val species = previewDetailData.speciesById.getValue(id)
    return UsageRow(mon, species, displayName(species), rising?.let { MoverRow(mon, Mover.RISING, it) })
}
private val previewWinner = Tournament(
    "cup", "Champions Cup", "2026-12-20", 64, "https://play.limitlesstcg.com/tournament/cup/standings", "Reg M-D", 3,
    emptyList(),
) to TourTeam(1, 7, 1, 0, listOf("garchomp", "garchompmega", "zeraoramega").map { TeamSlot(speciesId = it) }, spGuessed = false)
private val previewMeta = MetaNow(
    emptyList(), "Reg M-D", "Updated 20 Dec 2026", null, previewWinner, "Limitless", top = listOf(
        previewRow("garchomp", 1, 0.41), previewRow("garchompmega", 2, 0.33, rising = 0.058),
        previewRow("zeraoramega", 3, 0.12),
    ), winnerSource = "Limitless TCG", winnerUrl = "https://play.limitlesstcg.com/",
)
private val previewMetaWinnerOnly = MetaNow(emptyList(), "Limitless", "Limitless TCG", "https://play.limitlesstcg.com/", previewWinner, "Limitless", winnerSource = "Limitless TCG", winnerUrl = "https://play.limitlesstcg.com/")
private val previewRelease = AppRelease("0.2.0", 200, "Home screen and many fixes.\nSecond line.\nThird line.\nFourth line.", "https://github.com/cma-uplink/PokiHelp/releases/tag/v0.2.0")

@Composable
private fun PreviewHome(dark: Boolean, page: HomePage?, narrow: Boolean = false, update: UpdateState = UpdateState.Idle) = PokiHelpTheme(darkTheme = dark) {
    CompositionLocalProvider(LocalNarrowWindow provides narrow) { Surface { HomeContent(previewDetailData, HomeUiState(update = update), page, {}, onOpenUpdate = {}) } }
}

@Preview(showBackground = true, heightDp = 1100, widthDp = 411) @Composable private fun Home411() = PreviewHome(false, previewPage)
@Preview(showBackground = true, heightDp = 1100, widthDp = 411, backgroundColor = 0xFF121430) @Composable private fun Home411Dark() =
    PreviewHome(true, previewPage, update = UpdateState.Available(previewRelease))
@Preview(showBackground = true, heightDp = 1100, widthDp = 360) @Composable private fun Home360() = PreviewHome(false, previewPage)
@Preview(showBackground = true, heightDp = 1100, widthDp = 320, fontScale = 1.3f) @Composable private fun Home320() = PreviewHome(false, previewPage, narrow = true)
@Preview(showBackground = true, heightDp = 1500, widthDp = 411) @Composable private fun HomeMeta411() = PreviewHome(false, previewPage.copy(meta = previewMeta))
@Preview(showBackground = true, heightDp = 1500, widthDp = 411, backgroundColor = 0xFF121430) @Composable private fun HomeMeta411Dark() = PreviewHome(true, previewPage.copy(meta = previewMeta))
@Preview(showBackground = true, heightDp = 1400, widthDp = 411) @Composable private fun HomeWinnerOnly411() = PreviewHome(false, previewPage.copy(meta = previewMetaWinnerOnly))
@Preview(showBackground = true, heightDp = 700, widthDp = 320, fontScale = 1.3f) @Composable private fun HomeNoTeam320() =
    PreviewHome(false, HomePage(HomeTeams.Loaded(emptyList())), narrow = true)
