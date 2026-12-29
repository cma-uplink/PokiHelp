package app.pokihelp.feature.collection

import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.drawnHeight
import androidx.compose.foundation.layout.wrapContentWidth
import app.pokihelp.feature.teams.shareText
import app.pokihelp.core.designsystem.components.ActionRow
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.ConfirmDialog
import app.pokihelp.core.designsystem.components.DexRow
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.EndOfTopBar
import app.pokihelp.core.designsystem.components.LeadRow
import app.pokihelp.core.designsystem.components.NothingSelected
import app.pokihelp.core.designsystem.components.PickLine
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.PixelTabRow
import app.pokihelp.core.designsystem.components.RankedPokemonRow
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatBar
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.components.rememberTabMotion
import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.components.swipeTabs
import app.pokihelp.core.designsystem.components.tabContent
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberItemMotion
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.Suggestion
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.dex.ButtonPair
import app.pokihelp.feature.teams.RankedThreat
import app.pokihelp.feature.teams.StartFreshButton
import app.pokihelp.feature.teams.brainui.ActionRow
import app.pokihelp.feature.teams.brainui.ReasonList
import app.pokihelp.feature.teams.brainui.WIDE_ACTION_ROW
import app.pokihelp.feature.teams.filterByName
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.flow.combine

/** Gates every My Pokémon entry point (H1-H5). */
const val COLLECTION_READY = true

private val TABS = listOf("Pokémon", "Progress")

/** H1, route COLLECTION (spec 6.4): the owned Pokémon with their builds, and the Progress tab. */
@Composable
fun CollectionScreen(data: GameData, onOpenPokemon: (String) -> Unit, onAdd: () -> Unit, onOpenBuild: (species: String, build: String?) -> Unit) {
    val container = LocalAppContainer.current
    val vm: CollectionViewModel = viewModel(
        key = "collection-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                val usage = combine(container.meta.bestUsageFlow(data), container.preferences.format) { u, f -> u?.of(f == BattleFormat.DOUBLES) }
                CollectionViewModel(data, container.collection, container.teams, container.teamSaver, container.brainHub.brains(data), usage = usage)
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val picks by vm.strongPicks.collectAsStateWithLifecycle()
    val missing by vm.missing.collectAsStateWithLifecycle()
    // This route gets no snackbar from the shell, and delete needs an Undo: its own host, over the content.
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm) {
        vm.messages.collect { m ->
            val r = snackbar.showResult(m.text, m.kind, actionLabel = if (m.undo != null) "Undo" else null, duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) m.undo?.invoke()
        }
    }
    Box(Modifier.fillMaxSize()) {
        val s = state
        when {
            s == null -> SkeletonRows(Modifier.padding(screenPadding()))
            s.error -> EmptyState(BittoPose.Error, "My Pokémon couldn't be read", "Nothing was changed. Close and reopen ${AppIdentity.APP_NAME}, then try again.") { StartFreshButton("My Pokémon", "My Pokémon and their saved builds", container.collection::startFresh) }
            else -> CollectionContent(data, s.entries, progress, missing, picks, vm.actions(onOpenPokemon, onAdd, onOpenBuild))
        }
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

/** What the My Pokémon page can do; the board and screenshot tests pass their own. */
internal interface CollectionActions {
    fun onOpenPokemon(id: String) {}
    fun onAdd() {}
    fun onOpenBuild(species: String, build: String?) {}
    fun onAddFromTeams() {}
    fun onDeleteBuild(species: String, build: OwnedBuild) {}
    fun onRemove(species: String) {}
    fun onShiny(species: String, on: Boolean) {}
    fun onHaveIt(species: String) {}
    fun onMarkAll(species: List<String>) {}
}

private fun CollectionViewModel.actions(openPokemon: (String) -> Unit, add: () -> Unit, openBuild: (String, String?) -> Unit): CollectionActions = object : CollectionActions {
    override fun onOpenPokemon(id: String) = openPokemon(id)
    override fun onAdd() = add()
    override fun onOpenBuild(species: String, build: String?) = openBuild(species, build)
    override fun onAddFromTeams() = addFromTeams()
    override fun onDeleteBuild(species: String, build: OwnedBuild) = deleteBuild(species, build)
    override fun onRemove(species: String) = remove(species)
    override fun onShiny(species: String, on: Boolean) = setShiny(species, on)
    override fun onHaveIt(species: String) = add(species)
    override fun onMarkAll(species: List<String>) = markAll(species)
}

/** The list's own width on a wide window, where a Pokémon's builds stand beside it. */
private val LIST_PANE = 440.dp

@Composable
internal fun CollectionContent(
    data: GameData, entries: List<OwnedEntry>, progress: CollectionProgress?, missing: List<RankedThreat>?, picks: List<Suggestion>?, actions: CollectionActions,
    startTab: Int = 0, startOpen: String? = null,
) {
    var tab by rememberSaveable { mutableIntStateOf(startTab) }
    var open by rememberSaveable { mutableStateOf(startOpen) }
    var removing by rememberSaveable { mutableStateOf<String?>(null) }
    val wide = LocalWidthClass.current == WidthClass.Expanded
    // Ids this data doesn't have stay on disk and out of the list (spec 6.8).
    val shown = remember(entries, data) { sortedEntries(entries).mapNotNull { e -> data.speciesById[e.speciesId]?.let { it to e } } }
    val chosen = shown.firstOrNull { it.second.speciesId == open }
    if (tab == 0 && shown.isNotEmpty()) EndOfTopBar { AddButton(actions::onAdd, Modifier.padding(end = 12.dp), PixelButtonSize.Compact) }
    Row(Modifier.fillMaxSize()) {
        Column(if (wide) Modifier.width(LIST_PANE) else Modifier.weight(1f)) {
            PixelTabRow(TABS, tab, { tab = it })
            val tabMotion = rememberTabMotion(tab)
            Box(Modifier.fillMaxWidth().weight(1f).swipeTabs(TABS.size, tab, { tab = it }, motion = tabMotion).tabContent(tabMotion)) {
                if (tab == 0) OwnedList(shown, entries.sumOf { it.builds.size }, open.takeIf { wide }, { open = it }, actions) else ProgressPage(data, progress, missing, picks, actions)
            }
        }
        if (wide) {
            Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
            if (chosen == null) NothingSelected(if (shown.isEmpty()) "Your Pokémon open here." else "Pick a Pokémon. Its builds open here.", Modifier.weight(1f))
            else Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.xl, vertical = Rhythm.block)) {
                EntryHead(chosen.first, chosen.second) { actions.onShiny(chosen.first.id, it) }
                PixelDivider()
                EntryBody(data, chosen.first, chosen.second, actions, onLeave = {}) { removing = chosen.first.id }
            }
        }
    }
    if (!wide && chosen != null) PixelBottomSheet({ open = null }, title = displayName(chosen.first), titleAction = { ShinyToggle(chosen.second.shiny) { actions.onShiny(chosen.first.id, it) } }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            EntryBody(data, chosen.first, chosen.second, actions, onLeave = { open = null }) { removing = chosen.first.id }
        }
    }
    val gone = removing?.let { id -> shown.firstOrNull { it.first.id == id } }
    if (gone != null) RemoveDialog(displayName(gone.first), gone.second.builds.size, { removing = null; open = null; actions.onRemove(gone.first.id) }) { removing = null }
}

@Composable
private fun AddButton(onAdd: () -> Unit, modifier: Modifier, size: PixelButtonSize) = PixelButton("Add", onAdd, modifier, icon = PixelIcons.plus, size = size, spokenText = "Add Pokémon")

/** The owned Pokémon: a search, then a row each. Adding from teams and the order stand under the list. */
@Composable
private fun OwnedList(shown: List<Pair<Species, OwnedEntry>>, builds: Int, chosen: String?, onOpen: (String) -> Unit, actions: CollectionActions) {
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(OwnedSort.NAME) }
    var sorting by rememberSaveable { mutableStateOf(false) }
    val rows = remember(shown, query, sort) { filterByName(sortOwned(shown, sort), query) { it.first.name } }
    val pad = screenPadding()
    val motion = rememberItemMotion() // item 13: a removed or restored Pokémon steps out of or into the list
    if (shown.isEmpty()) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = pad, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        EmptyState(BittoPose.Idle, null, "Mark the Pokémon you have. Team suggestions use them first.") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AddButton(actions::onAdd, Modifier, PixelButtonSize.Regular)
                TextLink("Add from my teams", actions::onAddFromTeams)
            }
        }
    } else LazyColumn(Modifier.fillMaxSize().hideKeyboardOnDrag(), contentPadding = PaddingValues(start = pad, end = pad, top = Spacing.sm, bottom = Spacing.lg)) {
        item(key = "search") { PixelSearchBar(query, { query = it }, "Search my Pokémon", Modifier.padding(bottom = 4.dp)) }
        if (rows.isEmpty()) item(key = "none") { EmptyState(BittoPose.NoResults, "Nothing found", "Check the spelling.") }
        items(rows, key = { it.second.speciesId }) { (s, e) ->
            DexRow(
                displayName(s), s.types, s.spriteId, Modifier.animateItem(motion.fadeIn, motion.placement, motion.fadeOut), shiny = e.shiny, chosen = s.id == chosen, onClick = { onOpen(s.id) },
                end = {
                    val soft = if (s.id == chosen) LocalContentColor.current else MaterialTheme.colorScheme.onSurfaceVariant
                    Text(buildsTrailing(e.builds.size), style = MaterialTheme.pokiType.caption, color = if (e.builds.isEmpty()) soft else LocalContentColor.current, maxLines = 1, softWrap = false)
                    PixelGlyph(Glyphs.chevronRight, tint = soft)
                },
            )
        }
        item(key = "more") {
            Column(Modifier.padding(top = Rhythm.block)) {
                LeadRow("Sort", { sorting = true }, value = sort.label)
                PixelDivider()
                LeadRow("Add from my teams", actions::onAddFromTeams)
                PixelDivider()
                Text("${shown.size} Pokémon · ${buildsCount(builds)}", Modifier.padding(top = Spacing.sm), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (sorting) PickerDialog("Sort", { sorting = false }) {
        Column(Modifier.selectableGroup().padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
            OwnedSort.entries.forEach { o -> PickLine(o.label, o == sort, { sort = o; sorting = false }, Modifier.fillMaxWidth()) }
        }
    }
}

private fun buildsCount(n: Int) = if (n == 1) "1 build" else "$n builds"

/** A row's right-hand text: "No build", "1 build" or "N builds". */
internal fun buildsTrailing(n: Int): String = if (n == 0) "No build" else buildsCount(n)

@Composable
private fun ShinyToggle(on: Boolean, onChange: (Boolean) -> Unit) =
    PixelIconButton(appIconVector(IconMeaning.Shiny, onSelection = on), "Shiny", { onChange(!on) }, selected = on, boxed = false)

/** On a wide window the entry names its Pokémon itself; the sheet has its title for that. */
@Composable
private fun EntryHead(s: Species, e: OwnedEntry, onShiny: (Boolean) -> Unit) =
    Row(Modifier.padding(bottom = Rhythm.block), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        SpriteSlot(s.spriteId, s.types.first(), Sprites.hero, shiny = e.shiny, contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(breakAfterHyphen(displayName(s)), Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
            TypeChipFlow { s.types.forEach { TypeChip(it, size = ChipSize.Full) } }
        }
        ShinyToggle(e.shiny, onShiny)
    }

/** One Pokémon's builds and what can be done with it (spec 6.4). [onLeave] closes the sheet before something that needs the page. */
@Composable
internal fun EntryBody(data: GameData, species: Species, entry: OwnedEntry, actions: CollectionActions, onLeave: () -> Unit, onRemove: () -> Unit) = Column(Modifier.fillMaxWidth()) {
    if (entry.builds.isEmpty()) Text("No build yet. A build is a saved set: moves, item, nature and Stat Points.", Modifier.padding(vertical = Spacing.sm), style = MaterialTheme.pokiType.body)
    entry.builds.forEachIndexed { i, b ->
        Column(Modifier.padding(vertical = Spacing.sm), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // 40dp in the layout, as the buttons are drawn; their 48dp targets reach past it.
            Row(if (isLargeText()) Modifier else Modifier.drawnHeight(40.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text(buildName(data, b, i), Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                PixelButton("Edit", { onLeave(); actions.onOpenBuild(species.id, b.id) }, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = "Edit ${buildName(data, b, i)}")
                // Closed first, so the message with Undo is in reach.
                PixelButton("Delete", { onLeave(); actions.onDeleteBuild(species.id, b) }, style = PixelButtonStyle.Delete, icon = null, size = PixelButtonSize.Compact, spokenText = "Delete ${buildName(data, b, i)}")
            }
            BuildLines(data, b)
        }
        PixelDivider()
    }
    ButtonPair(Modifier.padding(top = Rhythm.block, bottom = 4.dp)) { m ->
        PixelButton("New build", { onLeave(); actions.onOpenBuild(species.id, null) }, m, style = PixelButtonStyle.Secondary, icon = PixelIcons.plus)
        PixelButton("Open page", { onLeave(); actions.onOpenPokemon(species.id) }, m, style = PixelButtonStyle.Secondary, icon = PixelIcons.dex)
    }
    ActionRow(SheetAction("Remove from My Pokémon", Glyphs.trash.icon, null, null, destructive = true) {}, onClick = onRemove)
}

/** A build's set and its moves, a line each. */
@Composable
internal fun BuildLines(data: GameData, b: OwnedBuild) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    listOf(buildSetLine(data, b.slot), buildMovesLine(data, b.slot)).forEach { Text(it, style = MaterialTheme.pokiType.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

/** Asks before a Pokémon and its [builds] go. */
@Composable
internal fun RemoveDialog(name: String, builds: Int, onRemove: () -> Unit, onDismiss: () -> Unit) =
    ConfirmDialog("Remove $name?", "Remove", onRemove, onDismiss, text = if (builds == 0) null else if (builds == 1) "Its build is deleted too." else "Its builds are deleted too.", delete = true)

/** The Progress tab, top to bottom (spec 6.4): how much of the roster is there, the Megas, what is missing, each type. */
@Composable
private fun ProgressPage(data: GameData, p: CollectionProgress?, missing: List<RankedThreat>?, picks: List<Suggestion>?, actions: CollectionActions) {
    if (p == null) { SkeletonRows(Modifier.padding(screenPadding()), sprite = false); return }
    var megas by rememberSaveable { mutableStateOf(false) }
    var unmarked by rememberSaveable { mutableStateOf(false) }
    var strong by rememberSaveable { mutableStateOf(false) }
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding(), vertical = Spacing.lg)) {
        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text("${p.owned}", Modifier.alignByBaseline(), style = t.numberHero)
            Text("of ${p.total} Pokémon", Modifier.weight(1f).alignByBaseline(), style = t.body, color = soft)
            Text("${ownedPercent(p)}%", Modifier.alignByBaseline(), style = t.numberDense)
        }
        StatBar(p.owned, Modifier.padding(top = Spacing.sm, bottom = Rhythm.block), max = p.total.coerceAtLeast(1))
        if (p.notInData > 0) Text(if (p.notInData == 1) "1 Pokémon is not in this game data" else "${p.notInData} Pokémon are not in this game data", Modifier.padding(bottom = Spacing.sm), style = t.caption, color = soft)
        PixelDivider()
        LeadRow("Usable Megas", { megas = !megas }, value = "${p.megas.size} of ${p.megaTotal}", open = megas, strongValue = true)
        if (megas) {
            if (p.megas.isEmpty()) Text("None yet. Pokémon with a Mega Evolution show here once you add them.", Modifier.padding(bottom = Spacing.sm), style = t.body)
            p.megas.forEach { m ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Rhythm.block), verticalAlignment = Alignment.CenterVertically) {
                    SpriteSlot(m.mega.spriteId, m.mega.types.first(), Dense.listSprite, shiny = m.shiny, contentDescription = null)
                    Text(m.text, Modifier.weight(1f), style = t.body)
                }
            }
        }
        PixelDivider()
        if (p.notMarked.isNotEmpty()) {
            LeadRow("In your teams, not marked", { unmarked = !unmarked }, value = "${p.notMarked.size}", open = unmarked)
            if (unmarked) {
                Text(p.notMarked.joinToString(", ") { displayName(it) }, style = t.body)
                TextLink("Mark all", { actions.onMarkAll(p.notMarked.map { it.id }) }, spoken = "Mark all as owned", atEnd = false)
            }
            PixelDivider()
        }
        if (missing == null || missing.isNotEmpty()) {
            SectionLabel("Missing picks", Modifier.padding(top = Rhythm.block), trailing = { Text("Most used first", style = t.caption, color = soft, maxLines = 1) })
            if (missing == null) SkeletonRows(count = 3)
            missing.orEmpty().forEachIndexed { i, r ->
                val name = displayName(r.species)
                RankedPokemonRow(
                    r.rank, name, r.species.types, r.species.spriteId, "$name, rank ${r.rank}" + r.share?.let { ", ${shareText(it)}" }.orEmpty(), { actions.onOpenPokemon(r.species.id) }, arrow = false,
                    value = r.share?.let { v -> { Text(shareText(v), style = t.numberDense, fontWeight = FontWeight.SemiBold, color = MaterialTheme.pokiColors.value, maxLines = 1, softWrap = false) } },
                )
                if (i < missing.orEmpty().lastIndex || picks == null || picks.isNotEmpty()) PixelDivider()
            }
        }
        if (picks == null || picks.isNotEmpty()) {
            LeadRow("Strong picks for teams", { strong = !strong }, open = strong)
            if (strong) {
                Text("Chosen for what they bring to a team, not for how often people use them.", style = t.body, color = soft)
                if (picks == null) SkeletonRows(count = 3)
                picks.orEmpty().forEach { PickRow(data, it, actions) }
            }
            PixelDivider()
        }
        SectionLabel("By type", Modifier.padding(top = Rhythm.block))
        p.byType.forEach { r ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 28.dp).clearAndSetSemantics { contentDescription = "${r.type}, ${r.owned} of ${r.total}" },
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(if (isLargeText()) 128.dp else 104.dp)) {
                    TypeChip(r.type, Modifier.wrapContentWidth(Alignment.Start, unbounded = true), size = ChipSize.Full) // the longest name fits with its picture, to the pixel
                }
                StatBar(r.owned, Modifier.weight(1f), max = r.total.coerceAtLeast(1))
                Text("${r.owned}/${r.total}", Modifier.widthIn(min = 48.dp), style = t.numberDense, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** Sprite and name (tapping opens the page) with "I have it" on the same row, then two reasons. */
@Composable
private fun PickRow(data: GameData, pick: Suggestion, actions: CollectionActions) {
    val s = data.speciesById[pick.candidate.speciesId] ?: return
    ActionRow("I have it", { actions.onHaveIt(s.id) }, Modifier.padding(vertical = Spacing.xs), spokenButton = "I have ${displayName(s)}: add to My Pokémon", stackUnder = WIDE_ACTION_ROW, below = {
        ReasonList(pick.reasons, max = 2)
    }) {
        DexRow(displayName(s), s.types, s.spriteId, onClick = { actions.onOpenPokemon(s.id) }, divider = false)
    }
}
