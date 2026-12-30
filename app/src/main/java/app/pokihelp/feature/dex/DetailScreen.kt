package app.pokihelp.feature.dex

import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import app.pokihelp.core.designsystem.LocalTourCover
import app.pokihelp.core.designsystem.TourCover
import app.pokihelp.core.designsystem.RevealTourSpots
import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import androidx.compose.foundation.layout.padding
import app.pokihelp.AppIdentity
import app.pokihelp.core.designsystem.components.NotFoundPage
import app.pokihelp.core.designsystem.components.PageBar
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.pokihelp.core.designsystem.Motion
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.PixelShapes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.union
import app.pokihelp.core.designsystem.MaxContentWidth
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import app.pokihelp.core.designsystem.components.PixelTabRow
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.ui.platform.LocalDensity
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.designsystem.components.SavedDataLine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.components.rememberTabMotion
import app.pokihelp.core.designsystem.components.swipeTabs
import app.pokihelp.core.designsystem.components.tabContent
import app.pokihelp.core.domain.Stat
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.ui.LocalPageBeside
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.core.designsystem.rememberReducedMotion

/** Builds the view model for [speciesId]. An unknown id (for example after a data update) shows a not-found state. */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun DetailScreen(
    data: GameData,
    speciesId: String,
    onBack: () -> Unit,
    onOpenInCalc: (String) -> Unit,
    onMessage: (String) -> Unit,
    onCompare: (String, String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenCounters: (String) -> Unit = {},
    onOpenAbility: ((String) -> Unit)? = null, // J5: the ability page; null keeps the sheet
    onBuildAround: ((String) -> Unit)? = null, // the builder around this species; null hides the Stats tab's row
    onOpenMatchup: ((CalcInputs) -> Unit)? = null, // a Matchups meta row's "Open in Calc"; null hides the button
    onAdded: (AddedToTeam) -> Unit = { onMessage(it.message) }, // "Added … to …" with its Open
) {
    if (speciesId !in data.speciesById) {
        DetailTabRequest.take(speciesId) // a request for an unknown page must not linger
        NotFound(modifier)
        return
    }
    val container = LocalAppContainer.current
    val vm: DetailViewModel = viewModel(
        key = "detail-$speciesId-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                // The Usage tab follows the top bar's format, live ladder data when usable, and the newest meta files.
                val doubles = container.preferences.format.catch { emit(BattleFormat.DOUBLES) }.map { it == BattleFormat.DOUBLES }.distinctUntilChanged()
                val meta = doubles.flatMapLatest { d ->
                    // The Smogon file stays for its sets while live ones load or after they fail.
                    combine(container.meta.shownUsage(d), container.meta.usage, container.meta.tournaments, container.meta.regulations) { s, u, t, r -> DetailMeta(d, u, t, r, s) }
                }
                DetailViewModel(
                    data, speciesId, meta, container.preferences.favoriteSpecies, container.preferences::setFavorite,
                    container.preferences::addRecent, initialTab = DetailTabRequest.take(speciesId),
                    liveDetails = container.meta::liveDetails,
                    shinySpecies = container.preferences.shinySpecies, setShiny = container.preferences::setShinySpecies,
                    // Opens on Stats unless a tab was asked for (owner 2026-12-26: the remembered last tab felt strange); item 34: the open
                    // tab survives process death.
                    saved = createSavedStateHandle(),
                )
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(vm) { vm.messages.collect { onMessage(it) } }
    var comparePicker by rememberSaveable { mutableStateOf(false) }
    val shownId = state.species.id
    var goalsOpen by rememberSaveable(shownId) { mutableStateOf(false) }
    var addingSet by rememberSaveable(shownId) { mutableStateOf(false) }
    var made by rememberSaveable(shownId, stateSaver = madeSetSaver) { mutableStateOf<TeamSlot?>(null) } // the set "Style and goals" made for this form
    // The page's points and nature are the set's, also when they were changed by hand since.
    val madeNow = made?.copy(sp = state.inputs.sp, nature = state.inputs.picked ?: state.nature ?: Nature.SERIOUS)
    val canHold = remember(data, shownId) { newMemberSlot(data, shownId) != null }
    DetailContent(
        state, data, vm, onBack,
        onOpenInCalc = {
            if (state.canOpenInCalc) onOpenInCalc(state.calcId)
            else onMessage("${state.name} can't be used in the Damage Calc yet.")
        },
        onCompare = { comparePicker = true },
        modifier = modifier,
        onMessage = onMessage,
        onOpenCounters = { onOpenCounters(state.species.id) },
        onOpenAbility = onOpenAbility,
        // Only a Pokémon a team can hold (legal, not a battle-only forme); a Mega passes its own id and the brain maps it.
        onBuildAround = onBuildAround?.takeIf { canBuildAround(state.species) }?.let { open -> { open(state.species.id) } },
        onOpenMatchup = onOpenMatchup, onAdded = onAdded,
        goals = if (canHold) SpreadGoals({ goalsOpen = true }, madeNow?.let { setWords(data, it) }) { addingSet = true } else null,
    )
    if (goalsOpen) DexGoalsSheet(data, shownId, madeNow, state.inputs.sp, state.inputs.picked ?: state.nature ?: Nature.SERIOUS, { set ->
        goalsOpen = false
        made = set
        vm.onSpread(set.sp, set.nature)
    }) { goalsOpen = false }
    if (addingSet && madeNow != null) AddToTeamSheet(data, shownId, onMessage, onAdded, set = madeNow) { addingSet = false }
    if (comparePicker) {
        val roster = remember(data, state.species.id) { compareRoster(data, exclude = state.species.id) }
        SpeciesPickerSheet(roster, { comparePicker = false; onCompare(state.species.id, it) }, { comparePicker = false })
    }
}

@Composable
internal fun NotFound(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).windowInsetsPadding(detailSideInsets().union(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)))) {
        PageBar(AppIdentity.APP_NAME, beside = LocalPageBeside.current)
        NotFoundPage()
    }
}

@Composable
fun DetailContent(
    state: DetailUiState,
    data: GameData,
    actions: DetailActions,
    onBack: () -> Unit,
    onOpenInCalc: () -> Unit,
    onCompare: () -> Unit,
    modifier: Modifier = Modifier,
    onMessage: (String) -> Unit = {},
    onOpenCounters: () -> Unit = {},
    onOpenAbility: ((String) -> Unit)? = null,
    onBuildAround: (() -> Unit)? = null,
    onOpenMatchup: ((CalcInputs) -> Unit)? = null,
    onAdded: (AddedToTeam) -> Unit = { onMessage(it.message) },
    startSpread: Boolean = false, // "Try a spread" stands open (the guide)
    goals: SpreadGoals? = null, // "Style and goals" under "Try a spread"; null hides it
) {
    var moveSheet by rememberSaveable { mutableStateOf<String?>(null) }
    var abilitySheet by rememberSaveable { mutableStateOf<String?>(null) }
    var viewer by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) } // B8/A3: the team list for "Add to team"
    val canAdd = remember(data, state.species.id) { newMemberSlot(data, state.species.id) != null }
    val onAddToTeam = { if (canAdd) adding = true else onMessage("${state.name} can't go on a team yet.") }
    val taps = HeroTaps(onBack, onOpenInCalc, onCompare, onMessage, onAddToTeam) { viewer = true }
    val listState = rememberLazyListState()
    RevealTourSpots(listState, TourSpot.PokemonTabs, TourSpot.PokemonStats, TourSpot.PokemonSpread, TourSpot.PokemonAbility, TourSpot.PokemonUsage, TourSpot.PokemonMatchups)
    var heroPx by remember { mutableIntStateOf(0) }
    var barPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    // Until the one-row header has been drawn once, its height is the status bar plus its 56 dp row. Beside a list the app's top
    // bar already sits over the status bar, so it is the row alone.
    val beside = LocalPageBeside.current
    val barEstimate = (if (beside) 0 else WindowInsets.safeDrawing.getTop(density)) + with(density) { 56.dp.roundToPx() }
    val collapsed by remember(barEstimate) {
        derivedStateOf {
            heroPx > 0 && headerCollapsed(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, heroPx, if (barPx > 0) barPx else barEstimate)
        }
    }
    // The guide lights a part of the list only below the pinned header and tabs.
    val cover = remember { TourCover() }
    SideEffect { cover.height = (if (barPx > 0) barPx else barEstimate) + with(density) { 56.dp.toPx() } }
    val reduced = rememberReducedMotion()
    // Item 27: a tab changed (tap or swipe) while the header is collapsed opens at its own top, just under the pinned tabs,
    // not wherever the last tab was scrolled to. Judged when the tab is picked; the scroll waits for the new tab to compose.
    var jumpToTabTop by remember { mutableStateOf(false) }
    val selectTab: (DetailTab) -> Unit = { t ->
        if (t != state.inputs.tab && collapsed) jumpToTabTop = true
        actions.onTab(t)
    }
    LaunchedEffect(state.inputs.tab) {
        if (jumpToTabTop) {
            jumpToTabTop = false
            listState.scrollToItem(0, tabTopScroll(heroPx, if (barPx > 0) barPx else barEstimate))
        }
    }
    // Item 11: the tab's content is items of the one list, so each of them takes the tab-content wrapper; the hero and the tabs
    // above stay still while the swipe nudge and the step-in move only the tab (layout untouched, so the Moves list stays lazy).
    val tabMotion = rememberTabMotion(state.inputs.tab.ordinal)
    val tabItem = Modifier.tabContent(tabMotion)
    // A Matchups meta row's sheet: this page's Pokémon, the sets the Usage tab reads, and the Calc handoff.
    val matchupHost = remember(data, state.species, state.matchupSets, onOpenMatchup, actions) {
        MatchupSheetHost(data, state.species, state.matchupSets, onOpenMatchup, actions::onMatchupOpen)
    }
    // Opaque, so Home doesn't show through during the push and the predictive-back preview.
    // The shell gives this route zero insets, so each item pads the sides itself (backgrounds still bleed) and the end spacer pads the bottom.
    BoxWithConstraints(modifier.fillMaxSize()) {
    CompositionLocalProvider(LocalWideDetail provides (beside && maxWidth >= WIDE_HERO_FROM), LocalTourCover provides cover) {
    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)
            .swipeTabs(DetailTab.entries.size, state.inputs.tab.ordinal, { selectTab(DetailTab.entries[it]) }, motion = tabMotion),
        state = listState,
    ) {
        item(contentType = "hero") {
            HeroHeader(state, actions, taps, Modifier.onSizeChanged { heroPx = it.height }, canAdd)
        }
        // While the overlay's tabs show, these sit under them: TalkBack must find one tab row, not two.
        item(contentType = "tabs") { Box(if (collapsed) Modifier.clearAndSetSemantics {} else Modifier.tourSpot(TourSpot.PokemonTabs)) { SideInsets { DetailTabRow(state.inputs.tab, selectTab) } } }
        // The two tabs that read the live list say how old it is while there is no network.
        if (state.inputs.tab == DetailTab.USAGE || state.inputs.tab == DetailTab.MATCHUPS) item(contentType = "offline") { SideInsets(tabItem) { SavedDataLine(Modifier.padding(horizontal = detailPad())) } }
        when (state.inputs.tab) {
            DetailTab.STATS -> item(contentType = "stats") { SideInsets(tabItem) { StatsTab(state, actions, onBuildAround, startSpread, goals) { id -> onOpenAbility?.invoke(id) ?: run { abilitySheet = id } } } }
            DetailTab.USAGE -> item(contentType = "usage") { SideInsets(tabItem.tourSpot(TourSpot.PokemonUsage)) { UsageTab(state.usage, state.name, state.usageLoading, speciesId = state.species.id) } }
            DetailTab.MATCHUPS -> item(contentType = "matchups") { SideInsets(tabItem.tourSpot(TourSpot.PokemonMatchups)) { MatchupsTab(state.matchups, state.name, onOpenCounters, state.attackers, state.targets, matchupHost) } }
            DetailTab.MOVES -> movesTab(state, actions, tabItem) { moveSheet = it }
        }
        item(contentType = "end") { Spacer(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).height(24.dp)) }
    }
    // D12: once the hero has left the top, one header row and the tabs fade in over the list (they snap under reduced motion).
    val fade: FiniteAnimationSpec<Float> = if (reduced) snap() else tween(Motion.glideMs)
    AnimatedVisibility(collapsed, enter = fadeIn(fade), exit = fadeOut(fade)) {
        DisposableEffect(cover) { onDispose { cover.bottom = 0f } }
        Column(Modifier.fillMaxWidth().onGloballyPositioned { cover.bottom = it.boundsInRoot().bottom }) {
            CollapsedHeader(state, actions, taps, Modifier.onSizeChanged { barPx = it.height })
            Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) { SideInsets { DetailTabRow(state.inputs.tab, selectTab) } }
        }
    }
    // Solid status-bar scrim in the hero tint: scrolled content never draws under the clock, and at the top it matches the hero.
    val heroTint = headerTint(state)
    Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.safeDrawing).background(heroTint))
    }
    }
    moveSheet?.let { id -> data.movesById[id]?.let { MoveSheet(it, data, state.species) { moveSheet = null } } }
    abilitySheet?.let { id -> AbilitySheet(id, data, state.species) { abilitySheet = null } }
    if (viewer) SpriteViewer(data, state.species, state.inputs.shiny) { viewer = false }
    if (adding) AddToTeamSheet(data, state.species.id, onMessage, onAdded) { adding = false }
}

/** Left/right safe-area padding plus the MaxContentWidth cap, centred; the item's own background is not padded or capped. */
@Composable
internal fun SideInsets(modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Box(modifier.fillMaxWidth().windowInsetsPadding(detailSideInsets()), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()) { content() }
    }

/** Side safe-area insets (bars and cutouts); the shell gives the detail route none, so these apply once. */
@Composable
internal fun detailSideInsets(): WindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)

// PixelTabRow, not the stock row: its indicator is square and its scroll honours reduced motion.
@Composable
internal fun DetailTabRow(selected: DetailTab, onSelect: (DetailTab) -> Unit) =
    PixelTabRow(DetailTab.entries.map { it.label }, selected.ordinal, { onSelect(DetailTab.entries[it]) })

@Composable
private fun PreviewDetail(dark: Boolean, state: DetailUiState) = PokiHelpTheme(darkTheme = dark) {
    Surface { DetailContent(state, previewDetailData, object : DetailActions {}, {}, {}, {}) }
}

private val atk32 = Stats(0, 32, 0, 0, 0, 0)

@Preview(showBackground = true, heightDp = 1300) @Composable private fun StatsLight() =
    PreviewDetail(false, previewDetailState(DetailTab.STATS, sp = atk32, plus = Stat.ATK))
@Preview(showBackground = true, heightDp = 1300, backgroundColor = 0xFF1B1B1F) @Composable private fun StatsDark() =
    PreviewDetail(true, previewDetailState(DetailTab.STATS, sp = atk32, plus = Stat.ATK))
@Preview(showBackground = true, heightDp = 1600) @Composable private fun UsageLight() = PreviewDetail(false, previewDetailState(DetailTab.USAGE))
@Preview(showBackground = true, heightDp = 1600, backgroundColor = 0xFF1B1B1F) @Composable private fun UsageDark() = PreviewDetail(true, previewDetailState(DetailTab.USAGE))
@Preview(showBackground = true, heightDp = 1400) @Composable private fun MatchupsLight() = PreviewDetail(false, previewDetailState(DetailTab.MATCHUPS))
@Preview(showBackground = true, heightDp = 1400, backgroundColor = 0xFF1B1B1F) @Composable private fun MatchupsDark() = PreviewDetail(true, previewDetailState(DetailTab.MATCHUPS))
@Preview(showBackground = true, heightDp = 1300) @Composable private fun MegaShinyLight() =
    PreviewDetail(false, previewDetailState(DetailTab.STATS, "garchompmega", shiny = true, sp = atk32, plus = Stat.ATK))
@Preview(showBackground = true, heightDp = 1300, backgroundColor = 0xFF1B1B1F) @Composable private fun MegaShinyDark() =
    PreviewDetail(true, previewDetailState(DetailTab.STATS, "garchompmega", shiny = true, sp = atk32, plus = Stat.ATK))

@Preview(showBackground = true, heightDp = 400) @Composable private fun NotFoundLight() =
    PokiHelpTheme(darkTheme = false) { Surface { NotFound() } }
@Preview(showBackground = true, heightDp = 400, backgroundColor = 0xFF1B1B1F) @Composable private fun NotFoundDark() =
    PokiHelpTheme(darkTheme = true) { Surface { NotFound() } }
