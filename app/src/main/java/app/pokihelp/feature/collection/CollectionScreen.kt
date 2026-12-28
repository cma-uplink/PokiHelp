package app.pokihelp.feature.collection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.ItemTile
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.PixelTabRow
import app.pokihelp.core.designsystem.components.PokemonListRow
import app.pokihelp.core.designsystem.components.RowSize
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SkeletonCard
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.components.rememberTabMotion
import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.components.swipeTabs
import app.pokihelp.core.designsystem.components.tabContent
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberItemMotion
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.Suggestion
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.StartFreshButton
import app.pokihelp.feature.teams.brainui.ActionRow
import app.pokihelp.feature.teams.brainui.ReasonList
import app.pokihelp.feature.teams.brainui.WIDE_ACTION_ROW
import app.pokihelp.feature.teams.filterByName
import app.pokihelp.feature.teams.megaTypesByItem
import app.pokihelp.feature.teams.share.ShareIcons
import app.pokihelp.ui.LocalAppContainer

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
            initializer { CollectionViewModel(data, container.collection, container.teams, container.teamSaver, container.brainHub.brains(data)) }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val picks by vm.strongPicks.collectAsStateWithLifecycle()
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
            else -> CollectionContent(data, s.entries, progress, picks, vm, onOpenPokemon, onAdd, onOpenBuild)
        }
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun CollectionContent(
    data: GameData, entries: List<OwnedEntry>, progress: CollectionProgress?, picks: List<Suggestion>?, vm: CollectionViewModel,
    onOpenPokemon: (String) -> Unit, onAdd: () -> Unit, onOpenBuild: (String, String?) -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val pad = screenPadding()
    val t = MaterialTheme.pokiType
    // Ids this data doesn't have stay on disk and out of the list (spec 6.8).
    val shown = remember(entries, data) { sortedEntries(entries).mapNotNull { e -> data.speciesById[e.speciesId]?.let { it to e } } }
    val rows = remember(shown, query) { filterByName(shown, query) { it.first.name } }
    Column(Modifier.fillMaxSize()) {
        PixelTabRow(TABS, tab, { tab = it })
        val tabMotion = rememberTabMotion(tab)
        val itemMotion = rememberItemMotion() // item 13: a removed or restored Pokémon steps out of or into the list
        LazyColumn(Modifier.fillMaxWidth().weight(1f).swipeTabs(TABS.size, tab, { tab = it }, motion = tabMotion).tabContent(tabMotion).hideKeyboardOnDrag(), contentPadding = PaddingValues(start = pad, end = pad, top = Spacing.sm, bottom = Spacing.xl)) {
            if (tab == 0) {
                item(key = "head") {
                    Column(Modifier.padding(bottom = Rhythm.header), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            PixelButton("Add Pokémon", onAdd, Modifier.weight(1f), icon = PixelIcons.plus, shorter = listOf("Add"))
                            PixelButton("Add from my teams", vm::addFromTeams, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.teams, shorter = listOf("From my teams", "From teams"))
                        }
                        if (shown.isNotEmpty()) PixelSearchBar(query, { query = it }, "Search ${shown.size} Pokémon")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(pokemonCount(shown.size), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(buildsCount(entries.sumOf { it.builds.size }), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (shown.isEmpty()) item(key = "empty") {
                    EmptyState(BittoPose.Searching, "No Pokémon yet", "Mark the Pokémon you have. Team suggestions use them first.")
                } else if (rows.isEmpty()) item(key = "none") {
                    EmptyState(BittoPose.NoResults, "Nothing found", "Check the spelling.")
                }
                items(rows, key = { it.second.speciesId }) { (s, e) -> Column(Modifier.animateItem(itemMotion.fadeIn, itemMotion.placement, itemMotion.fadeOut)) {
                    // Everything in this list is owned, so the owned tick is left off.
                    PokemonListRow(
                        s.num, displayName(s), s.types, s.spriteId, onClick = { open = s.id }, owned = false,
                        trailingValue = buildsTrailing(e.builds.size), trailingLabel = null,
                        size = RowSize.Dex, numberColumn = true, shiny = e.shiny,
                    )
                    PixelDivider()
                } }
            } else progressItems(data, progress, picks, vm, onOpenPokemon)
        }
    }
    val entry = entries.firstOrNull { it.speciesId == open }
    val species = open?.let(data.speciesById::get)
    if (entry != null && species != null) EntrySheet(
        data, species, entry, onDismiss = { open = null },
        onEdit = { b -> open = null; onOpenBuild(species.id, b) },
        onDelete = { b -> open = null; vm.deleteBuild(species.id, b) }, // closed, so the Undo snackbar is in reach
        onOpenPage = { open = null; onOpenPokemon(species.id) },
        onRemove = { open = null; vm.remove(species.id) },
        onShiny = { vm.setShiny(species.id, it) },
    )
}

private fun pokemonCount(n: Int) = "$n Pokémon"
private fun buildsCount(n: Int) = if (n == 1) "1 build" else "$n builds"

/** A row's right-hand text: "No build", "1 build" or "N builds". */
internal fun buildsTrailing(n: Int): String = if (n == 0) "No build" else buildsCount(n)

/** One Pokémon's builds and actions (spec 6.4). Remove asks first when it has builds. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EntrySheet(
    data: GameData, species: Species, entry: OwnedEntry, onDismiss: () -> Unit, onEdit: (String?) -> Unit,
    onDelete: (OwnedBuild) -> Unit, onOpenPage: () -> Unit, onRemove: () -> Unit, onShiny: (Boolean) -> Unit,
) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    PixelBottomSheet(onDismiss) {
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            item(key = "title") {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    SpriteSlot(species.spriteId, species.types.first(), Sprites.hero, shiny = entry.shiny, contentDescription = null)
                    Text(breakAfterHyphen(displayName(species)), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.title)
                    PixelIconButton(appIconVector(IconMeaning.Shiny, onSelection = entry.shiny), "Shiny", { onShiny(!entry.shiny) }, selected = entry.shiny)
                }
                if (entry.builds.isEmpty()) Text("No build yet. A build is a saved set: moves, item, nature and Stat Points.", Modifier.padding(top = Spacing.sm), style = MaterialTheme.pokiType.body)
            }
            entry.builds.forEachIndexed { i, b ->
                item(key = b.id) {
                    Column(Modifier.padding(vertical = Spacing.sm), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        BuildSummary(data, b, i)
                        FlowRow(Modifier.padding(top = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            PixelButton("Edit", { onEdit(b.id) }, style = PixelButtonStyle.Secondary, icon = ShareIcons.rename, spokenText = "Edit ${buildName(b, i)}")
                            PixelButton("Delete", { onDelete(b) }, style = PixelButtonStyle.Secondary, icon = PixelIcons.cross, spokenText = "Delete ${buildName(b, i)}")
                        }
                    }
                    PixelDivider()
                }
            }
            item(key = "actions") {
                Column(Modifier.padding(top = Rhythm.block)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        PixelButton("New build", { onEdit(null) }, Modifier.weight(1f), icon = PixelIcons.plus)
                        PixelButton("Open page", onOpenPage, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.chevronRight)
                    }
                    PixelButton(
                        "Remove", { if (entry.builds.isEmpty()) onRemove() else confirm = true }, Modifier.fillMaxWidth(), spokenText = "Remove from My Pokémon",
                        style = PixelButtonStyle.Secondary, icon = PixelIcons.cross,
                    )
                }
            }
        }
    }
    if (confirm) RemoveSheet(displayName(species), entry.builds.size, onRemove) { confirm = false }
}

/** A build as text: name, item, ability and nature, then its moves on wrapped lines. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.BuildSummary(data: GameData, b: OwnedBuild, index: Int) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val megaTypes = remember(data) { megaTypesByItem(data.species) }
    val s = b.slot
    Text(buildName(b, index), style = t.cardTitle)
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        s.item?.let { ItemTile(it, megaTypes[it], size = Sprites.inline) }
        Text(s.item?.let { data.itemsById[it]?.name ?: it } ?: "No item", style = t.body)
    }
    Text(listOfNotNull(s.ability?.let { data.abilitiesById[it]?.name ?: it }, s.nature.displayName).joinToString(" · "), style = t.body, color = muted)
    val moves = s.moves.filterNotNull().map { data.movesById[it]?.name ?: it }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        if (moves.isEmpty()) Text("No moves", style = t.body, color = muted) else moves.forEach { Text(it, style = t.body) }
    }
}

/** The Progress tab's cards, top to bottom (spec 6.4). */
@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.progressItems(data: GameData, p: CollectionProgress?, picks: List<Suggestion>?, vm: CollectionViewModel, onOpenPokemon: (String) -> Unit) {
    if (p == null) { item(key = "loading") { SkeletonCard(lines = 3) }; return }
    val gap = Modifier.padding(bottom = Rhythm.block)
    item(key = "collection") {
        SectionCard("Collection", gap) {
            val spoken = "${p.owned} of ${p.total}"
            Text("${p.owned} of ${p.total} Pokémon", style = MaterialTheme.pokiType.cardTitle)
            PixelProgressBar(if (p.total == 0) 0f else p.owned.toFloat() / p.total, Modifier.semantics { contentDescription = spoken })
            Text("${buildsCount(p.builds)} saved", style = MaterialTheme.pokiType.body)
            if (p.notInData > 0) InfoLine(if (p.notInData == 1) "1 Pokémon is not in this game data" else "${p.notInData} Pokémon are not in this game data")
        }
    }
    item(key = "megas") {
        SectionCard("Usable Megas", gap) {
            if (p.megas.isEmpty()) Text("None yet. Pokémon with a Mega Evolution show here once you add them.", style = MaterialTheme.pokiType.body)
            p.megas.forEach { m ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    SpriteSlot(m.mega.spriteId, m.mega.types.first(), Sprites.row, shiny = m.shiny, contentDescription = null)
                    Text(m.text, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
                }
            }
        }
    }
    item(key = "picks") {
        SectionCard("Missing picks", gap) {
            Text("Chosen for what they bring to a team, not for how often people use them.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            when {
                picks == null -> SkeletonBlock(Modifier.fillMaxWidth().height(56.dp))
                picks.isEmpty() -> Text("No picks right now.", style = MaterialTheme.pokiType.body)
                else -> picks.forEachIndexed { i, s -> if (i > 0) PixelDivider(); PickRow(data, s, vm, onOpenPokemon) }
            }
        }
    }
    item(key = "notmarked") {
        SectionCard("Unmarked", gap) {
            if (p.notMarked.isEmpty()) InfoLine("Every Pokémon in your teams is marked.", PixelIcons.check)
            else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    p.notMarked.forEach { Text(it.name, style = MaterialTheme.pokiType.body) }
                }
                PixelButton("Mark all", { vm.markAll(p.notMarked.map { it.id }) }, icon = PixelIcons.check, spokenText = "Mark all as owned")
            }
        }
    }
    item(key = "bytype") { ByTypeCard(p.byType) }
}

/**
 * Sprite and name (tapping opens the page) with "I have it" on the same row, then two reasons. No Not owned tag: the card's
 * title already says these are ones you don't have (density pass).
 */
@Composable
private fun PickRow(data: GameData, pick: Suggestion, vm: CollectionViewModel, onOpenPokemon: (String) -> Unit) {
    val s = data.speciesById[pick.candidate.speciesId] ?: return
    ActionRow("I have it", { vm.add(s.id) }, Modifier.padding(vertical = Spacing.xs), spokenButton = "I have ${displayName(s)}: add to My Pokémon", stackUnder = WIDE_ACTION_ROW, below = {
        ReasonList(pick.reasons, max = 2)
    }) {
        PokemonListRow(s.num, displayName(s), s.types, s.spriteId, onClick = { onOpenPokemon(s.id) })
    }
}

@Composable
private fun InfoLine(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector = PixelIcons.info) =
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        PixelIcon(icon, null)
        Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
    }

/** "By type", collapsed by default: 18 rows "Fire 5 of 21". */
@Composable
private fun ByTypeCard(rows: List<TypeCount>) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    SectionCard("By type") {
        PixelButton(
            if (expanded) "Hide" else "Show types", { expanded = !expanded }, style = PixelButtonStyle.Secondary,
            icon = if (expanded) PixelIcons.chevronUp else PixelIcons.chevronDown, spokenText = if (expanded) "Hide all types" else "Show all 18 types",
        )
        if (expanded) rows.forEach { r ->
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                TypeChip(r.type, size = ChipSize.Full)
                Text("${r.owned} of ${r.total}", style = MaterialTheme.pokiType.numberDense)
            }
        }
    }
}
