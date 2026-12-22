package app.pokihelp.feature.dex

import androidx.compose.runtime.LaunchedEffect
import app.pokihelp.feature.teams.NotInChampionsNote
import app.pokihelp.core.designsystem.titleSteps
import app.pokihelp.core.designsystem.TitleSp
import app.pokihelp.core.designsystem.scaledBy
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.AppIcon
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.ui.sharedPokemon
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import app.pokihelp.core.designsystem.components.NamePlacement
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.nameWords
import app.pokihelp.core.designsystem.components.pickNamePlacement
import app.pokihelp.core.designsystem.components.realName
import androidx.compose.foundation.layout.union
import app.pokihelp.core.designsystem.MaxContentWidth
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import app.pokihelp.core.designsystem.components.PixelTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import app.pokihelp.core.designsystem.heroBandColors
import app.pokihelp.core.designsystem.heroBands
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.BattleFormat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.TypeColor
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SpriteDisc
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import app.pokihelp.core.designsystem.components.SpriteStyle
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.domain.Stat
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.core.designsystem.rememberBobUp
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.ui.navEntrySettled
import app.pokihelp.core.designsystem.toggleFeedback
import app.pokihelp.feature.collection.COLLECTION_READY
import app.pokihelp.feature.collection.OwnedToggleButton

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
) {
    if (speciesId !in data.speciesById) {
        DetailTabRequest.take(speciesId) // a request for an unknown page must not linger
        NotFound(onBack, modifier)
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
                    container.preferences::addRecent, initialTab = DetailTabRequest.take(speciesId) ?: DetailTab.STATS,
                    liveDetails = container.meta::liveDetails,
                    shinySpecies = container.preferences.shinySpecies, setShiny = container.preferences::setShinySpecies,
                )
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(vm) { vm.messages.collect { onMessage(it) } }
    var comparePicker by rememberSaveable { mutableStateOf(false) }
    DetailContent(
        state, data, vm, onBack,
        onOpenInCalc = {
            if (state.canOpenInCalc) onOpenInCalc(state.species.id)
            else onMessage("${state.name} can't be used in the Damage Calc yet.")
        },
        onCompare = { comparePicker = true },
        modifier = modifier,
        onMessage = onMessage,
        onOpenCounters = { onOpenCounters(state.species.id) },
        onOpenAbility = onOpenAbility,
    )
    if (comparePicker) {
        val roster = remember(data, state.species.id) { compareRoster(data, exclude = state.species.id) }
        SpeciesPickerSheet(roster, { comparePicker = false; onCompare(state.species.id, it) }, { comparePicker = false })
    }
}

@Composable
internal fun NotFound(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).windowInsetsPadding(detailSideInsets().union(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)))) {
        IconButton(onBack, shape = PixelShapes.c4) { PixelIcon(PixelIcons.back, "Back", size = Dense.glyphButton) }
        EmptyState(BittoPose.NoResults, "Pokémon not found", "It isn't in the current game data.")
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
) {
    var moveSheet by rememberSaveable { mutableStateOf<String?>(null) }
    var abilitySheet by rememberSaveable { mutableStateOf<String?>(null) }
    var viewer by rememberSaveable { mutableStateOf(false) }
    // Opaque, so Home doesn't show through during the push and the predictive-back preview.
    // The shell gives this route zero insets, so each item pads the sides itself (backgrounds still bleed) and the end spacer pads the bottom.
    // Measured once here (not per row): the width a row gets is the screen less side insets, capped at MaxContentWidth.
    BoxWithConstraints(modifier.fillMaxSize()) {
    val density = LocalDensity.current
    val dir = LocalLayoutDirection.current
    val insets = detailSideInsets()
    val rowWidth = minOf(maxWidth - with(density) { (insets.getLeft(density, dir) + insets.getRight(density, dir)).toDp() }, MaxContentWidth)
    val moveCols = if (state.inputs.tab == DetailTab.MOVES) rememberMoveCols(rowWidth, moveLongWords(state)) else null
    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        item { Hero(state, actions, onBack, onOpenInCalc, onCompare, onMessage) { viewer = true } }
        item { SideInsets { DetailTabRow(state.inputs.tab, actions::onTab) } }
        when (state.inputs.tab) {
            DetailTab.STATS -> item { SideInsets { StatsTab(state, actions) } }
            DetailTab.USAGE -> item { SideInsets { UsageTab(state.usage, state.name, state.usageLoading) } }
            DetailTab.COUNTERS -> item { SideInsets { CountersTab(state.name, onOpenCounters) { actions.onTab(DetailTab.MATCHUPS) } } }
            DetailTab.MATCHUPS -> item { SideInsets { MatchupsTab(state.matchups, state.name) } }
            DetailTab.MOVES -> movesTab(state, actions, moveCols!!) { moveSheet = it }
            DetailTab.ABILITIES -> item { SideInsets { AbilitiesTab(state.abilities, state.megaNotes) { id -> onOpenAbility?.invoke(id) ?: run { abilitySheet = id } } } }
        }
        item { Spacer(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).height(24.dp)) }
    }
    // Solid status-bar scrim in the hero tint: scrolled content never draws under the clock, and at the top it matches the hero.
    val heroTint = LocalPokiTypeColors.current[state.species.types.first()].tint
    Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.safeDrawing).background(heroTint))
    }
    moveSheet?.let { id -> data.movesById[id]?.let { MoveSheet(it, data, state.species) { moveSheet = null } } }
    abilitySheet?.let { id -> AbilitySheet(id, data, state.species) { abilitySheet = null } }
    if (viewer) SpriteViewer(data, state.species, state.inputs.shiny) { viewer = false }
}

/** Left/right safe-area padding plus the MaxContentWidth cap, centred; the item's own background is not padded or capped. */
@Composable
internal fun SideInsets(content: @Composable () -> Unit) =
    Box(Modifier.fillMaxWidth().windowInsetsPadding(detailSideInsets()), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()) { content() }
    }

/** Side safe-area insets (bars and cutouts); the shell gives the detail route none, so these apply once. */
@Composable
internal fun detailSideInsets(): WindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)

// PixelTabRow, not the stock row: its indicator is square and its scroll honours reduced motion.
@Composable
private fun DetailTabRow(selected: DetailTab, onSelect: (DetailTab) -> Unit) =
    PixelTabRow(DetailTab.entries.map { it.label }, selected.ordinal, { onSelect(DetailTab.entries[it]) }, scrollable = true)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Hero(state: DetailUiState, actions: DetailActions, onBack: () -> Unit, onOpenInCalc: () -> Unit, onCompare: () -> Unit, onMessage: (String) -> Unit, onViewSprite: () -> Unit) {
    val s = state.species
    val fire = rememberFeedback()
    // Spec §5: the hero breathes only after the shared-element flight, and never under reduced motion.
    val reduced = rememberReducedMotion()
    val settled = navEntrySettled()
    val bob = rememberBobUp(!reduced && settled)
    val typeColors = LocalPokiTypeColors.current
    val c = typeColors[s.types.first()]
    val second = s.types.getOrNull(1)?.let { typeColors[it] }
    val bands = remember(c, second) { heroBandColors(c, second) }
    Column(
        Modifier.fillMaxWidth()
            .heroBands(bands, PixelShapes.c8Bottom)
            .windowInsetsPadding(detailSideInsets().union(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)))
            .padding(bottom = Spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { Column(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack, shape = PixelShapes.c4) { PixelIcon(PixelIcons.back, "Back", size = Dense.glyphButton, tint = c.onTint) }
            Spacer(Modifier.weight(1f))
            if (COLLECTION_READY) OwnedToggleButton(s, c.onTint, onMessage) // H4
            IconButton({ fire(toggleFeedback(!state.favorite)); actions.onFavorite() }, shape = PixelShapes.c4) {
                PixelIcon(
                    if (state.favorite) PixelIcons.starFilled else PixelIcons.star,
                    if (state.favorite) "Remove from favorites" else "Add to favorites", size = Dense.glyphButton, tint = c.onTint,
                )
            }
            IconButton(onCompare, shape = PixelShapes.c4) { PixelIcon(PixelIcons.compare, "Compare", size = Dense.glyphButton, tint = c.onTint) }
            // Stays tappable when the calc can't take this Pokémon, so the snackbar can say why.
            IconButton(onOpenInCalc, shape = PixelShapes.c4) {
                PixelIcon(
                    PixelIcons.calc,
                    if (state.canOpenInCalc) "Open in Damage Calc" else "Open in Damage Calc, unavailable",
                    size = Dense.glyphButton, tint = c.onTint.copy(alpha = if (state.canOpenInCalc) 1f else 0.38f),
                )
            }
        }
        val measurer = rememberTextMeasurer()
        // Hero name (Inter 600): 19, then 16, then 14sp for the longest names.
        val styles = MaterialTheme.pokiType.let { it.titleSteps + it.title.scaledBy(14f / TitleSp) }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val widest = styles.map { st -> nameWords(state.name).maxOf { measurer.measure(it, st, softWrap = false, maxLines = 1).size.width } }
            val sidePx = with(LocalDensity.current) { (screenPadding() * 2 + HERO_SPRITE + Spacing.md).toPx() } // padding, sprite, gap
            val placement = pickNamePlacement(widest, constraints.maxWidth - sidePx.toInt(), constraints.maxWidth - with(LocalDensity.current) { 32.dp.toPx() }.toInt())
            val below = placement.below
            val style = styles[placement.styleIndex]
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(Modifier.padding(horizontal = screenPadding()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Box(Modifier.clickable(role = Role.Button, onClick = onViewSprite)) {
                    SpriteDisc(
                        s.spriteId, s.types.first(), HERO_SPRITE, Modifier.sharedPokemon("sprite-${state.inputs.openedId}"),
                        shiny = state.inputs.shiny, style = SpriteStyle.Smooth,
                        containerColor = c.accent.copy(alpha = 0.25f).compositeOver(c.tint), // a darker step than the hero tint
                        contentDescription = "View larger: ${state.name}" + if (state.inputs.shiny) ", shiny" else "",
                        bobUp = { bob.value },
                    )
                    if (state.inputs.shiny) AppIcon(IconMeaning.Shiny, null, Modifier.align(Alignment.TopEnd), size = Dense.glyphButton)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(dexNumber(s.num), style = MaterialTheme.pokiType.numberDense, color = c.onTint.copy(alpha = 0.8f))
                    if (!below) {
                        HeroName(state.name, style, Modifier.sharedPokemon("name-${state.inputs.openedId}", text = true), c.onTint)
                        HeroTags(state, actions, c)
                    }
                }
            }
                if (below) Column(Modifier.padding(horizontal = screenPadding())) {
                    HeroName(state.name, style, Modifier.sharedPokemon("name-${state.inputs.openedId}", text = true), c.onTint)
                    HeroTags(state, actions, c)
                }
            }
        }
        // Only when there are forms to pick; a compact bar, capped so it does not stretch across a tablet.
        if (state.group.size >= 2) FormControl(state, actions, Modifier.padding(horizontal = screenPadding()).widthIn(max = 480.dp).fillMaxWidth())
    } }
}

/** Hero sprite (density pass; was 96dp). */
private val HERO_SPRITE = 80.dp

/** One small row under the name: type chips, the legal badge and the Shiny toggle; pieces wrap whole, never ellipsize. */
@Composable
private fun HeroTags(state: DetailUiState, actions: DetailActions, c: TypeColor) =
    TypeChipFlow(lineGap = 0.dp) {
        state.species.types.forEach { TypeChip(it, size = ChipSize.Full) }
        StatusBadge(state.species.isUpcoming)
        if (state.species.isUpcoming) NotInChampionsNote()
        ShinyToggle(state, actions, c)
    }

@Composable
private fun HeroName(name: String, style: TextStyle, modifier: Modifier, color: Color) =
    Text(breakAfterHyphen(name), modifier.realName(name), style = style, color = color, textAlign = TextAlign.Start)

/** A small "Shiny" chip (icon and word) in place of the full-width Normal/Shiny bar; its fill and 2dp edge show when it is on. */
@Composable
private fun ShinyToggle(state: DetailUiState, actions: DetailActions, c: TypeColor) = PixelFilterChip(
    "Shiny", state.inputs.shiny, { actions.onShiny(!state.inputs.shiny) },
    leading = if (state.inputs.shiny) null else ({ AppIcon(IconMeaning.Shiny, null, size = Dense.glyph) }),
)

// The standard selection (gold fill and ink edge), not the type colour: type colours never mean "selected" (F2).
@Composable
private fun FormControl(state: DetailUiState, actions: DetailActions, modifier: Modifier) = SegmentedControl(
    state.group.map(::formLabel), state.group.indexOf(state.species), { actions.onForm(state.group[it].id) }, modifier,
)

@Composable
private fun StatusBadge(upcoming: Boolean) {
    Surface(shape = PixelShapes.c4, color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface) {
        Row(
            Modifier.heightIn(min = 20.dp).padding(horizontal = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PixelIcon(if (upcoming) PixelIcons.clock else PixelIcons.check, null)
            // Body size (14sp): the accessibility floor for text; the badge stays a slim 20dp row.
            Text(if (upcoming) "Upcoming" else "Champions legal", style = MaterialTheme.pokiType.body)
        }
    }
}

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
@Preview(showBackground = true, heightDp = 900) @Composable private fun CountersLight() = PreviewDetail(false, previewDetailState(DetailTab.COUNTERS))
@Preview(showBackground = true, heightDp = 900, backgroundColor = 0xFF1B1B1F) @Composable private fun CountersDark() = PreviewDetail(true, previewDetailState(DetailTab.COUNTERS))
@Preview(showBackground = true, heightDp = 1200) @Composable private fun MatchupsLight() = PreviewDetail(false, previewDetailState(DetailTab.MATCHUPS))
@Preview(showBackground = true, heightDp = 1200, backgroundColor = 0xFF1B1B1F) @Composable private fun MatchupsDark() = PreviewDetail(true, previewDetailState(DetailTab.MATCHUPS))
@Preview(showBackground = true, heightDp = 1300) @Composable private fun MegaShinyLight() =
    PreviewDetail(false, previewDetailState(DetailTab.STATS, "garchompmega", shiny = true, sp = atk32, plus = Stat.ATK))
@Preview(showBackground = true, heightDp = 1300, backgroundColor = 0xFF1B1B1F) @Composable private fun MegaShinyDark() =
    PreviewDetail(true, previewDetailState(DetailTab.STATS, "garchompmega", shiny = true, sp = atk32, plus = Stat.ATK))

@Preview(showBackground = true, heightDp = 400) @Composable private fun NotFoundLight() =
    PokiHelpTheme(darkTheme = false) { Surface { NotFound({}) } }
@Preview(showBackground = true, heightDp = 400, backgroundColor = 0xFF1B1B1F) @Composable private fun NotFoundDark() =
    PokiHelpTheme(darkTheme = true) { Surface { NotFound({}) } }
