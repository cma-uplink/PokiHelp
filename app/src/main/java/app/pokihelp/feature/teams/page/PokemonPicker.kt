package app.pokihelp.feature.teams.page

import app.pokihelp.core.designsystem.components.peekOnRow
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.components.HelpQuestion
import app.pokihelp.core.designsystem.components.BottomActionBar
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.feature.ranked.OneLineText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.interaction.DragInteraction
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.LiveRankings
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.TeamListFile
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.LiveSourceBlock
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.TypePickerSheet
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.QueryFilter
import app.pokihelp.core.domain.TEAM_LIST_SOURCE_NOTE
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.parseQuery
import app.pokihelp.core.domain.removeToken
import app.pokihelp.feature.dex.MAX_POKEMON_TYPES
import app.pokihelp.feature.dex.NameFilterSheet
import app.pokihelp.feature.dex.rememberPopularIds
import app.pokihelp.feature.dex.SearchFilterChips
import app.pokihelp.feature.dex.FilterGroup
import app.pokihelp.feature.dex.addFilter
import app.pokihelp.feature.dex.clearFilterGroup
import app.pokihelp.feature.dex.filterChipLabel
import app.pokihelp.feature.dex.asButton
import app.pokihelp.feature.meta.regulationNote
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.feature.teams.brainui.gainText
import androidx.compose.foundation.layout.widthIn
import app.pokihelp.feature.teams.PickerField
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.brainui.Load
import app.pokihelp.feature.teams.brainui.ReasonLine
import app.pokihelp.feature.teams.brainui.SampleTag
import app.pokihelp.feature.teams.brainui.UNAVAILABLE
import app.pokihelp.core.designsystem.components.choiceAction
import kotlinx.coroutines.CancellationException
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What other players bring: the ladder's [usage] file, the tournaments' [teams], and [live] ladder ranks for this format while
 * they are fit to show (MetaRepository.liveNow): those drive the "Used" order and its source note. Any may be missing.
 */
data class PickerSources(val doubles: Boolean = true, val usage: UsageFile? = null, val teams: TeamListFile? = null, val live: LiveRankings? = null)

/** The usage the picker's orders read: live ranks when shown, else the file's format. */
internal val PickerSources.usageFormat: UsageFormat? get() = live?.format ?: if (doubles) usage?.doubles else usage?.singles

private enum class PickerSheet { ORDER, FILTERS, INFO, TYPE, MOVE, ABILITY, WHY, FORMS }

/** [work]'s answer, worked out off the main thread; a newer key cancels it. Null [work]: still waiting for what it needs. */
@Composable
private fun <T> worked(vararg keys: Any?, work: (CoroutineScope.() -> T)?): Load<T> = produceState<Load<T>>(Load.Loading, *keys) {
    value = Load.Loading
    if (work == null) return@produceState
    value = load(work)
}.value

private suspend fun <T> load(work: CoroutineScope.() -> T): Load<T> =
    try { Load.Ready(withContext(Dispatchers.Default) { work() }) } catch (e: CancellationException) { throw e } catch (e: Exception) { Load.Failed }

/** How many of My Pokémon, and of the others, are ranked before the rest. */
private const val QUICK_FITS = 20

/**
 * The picker for slot [index] (team page spec 5): the whole list at once, sorted by what fits the team as soon as that is worked
 * out. [owned]: My Pokémon species ids, badged. [brain]: null until it is ready. Pokémon on the team are left out (Species Clause).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun PokemonPicker(
    roster: List<Species>, owned: Set<String>, data: GameData, slots: List<TeamSlot>, index: Int, brain: TeamBrain?, sources: PickerSources,
    onPick: (String) -> Unit, onDismiss: () -> Unit,
) {
    var order by rememberSaveable { mutableStateOf(PickSort.FITS) }
    var query by rememberSaveable { mutableStateOf("") } // filters are part of it, as in the Dex ("move:fakeout")
    var typeNames by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var mine by rememberSaveable { mutableStateOf(false) }
    var unrated by rememberSaveable { mutableStateOf(false) } // Win rate: also show the ones with too few teams
    var sheet by rememberSaveable { mutableStateOf<PickerSheet?>(null) }
    var sheetFor by rememberSaveable { mutableStateOf<String?>(null) } // the row a Why or forms sheet is about
    val types = typeNames.toSet()
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    LaunchedEffect(sheet) { if (sheet != null) focus.clearFocus() }

    val pool = remember(roster, slots) { pickable(roster, slots) }
    // The likely best ones first, which is quick, then everyone.
    // Sample numbers never weigh in: only real use counts.
    // Live ranks weigh in by rank; a change to live sets alone leaves the shares, and so the worked-out order, as they are.
    val shares = remember(sources) { if (sources.live == null && sources.usage?.label == SAMPLE_LABEL) emptyMap() else usageShares(sources.usageFormat) }
    // Smogon teammates of the current format; live data has none, so the reason only shows with the file.
    val mates = remember(sources) { if (sources.usage?.label == SAMPLE_LABEL) emptyMap() else usageTeammates(if (sources.doubles) sources.usage?.doubles else sources.usage?.singles) }
    // Finished scores are kept per brain (PickerScores): reopening the picker for an unchanged team shows them at once.
    val scoreKey = remember(brain, slots, index, shares, mates) { brain?.let { pickerScoreKey(slots, index, it.context.doubles, shares, mates) } }
    val cached = remember(brain, scoreKey) { if (brain == null || scoreKey == null) null else PickerScores.cacheFor(brain).get(scoreKey) }
    // Both passes finished: after the quick pass the state is Ready already, but most rows have no number yet.
    var fitsDone by remember { mutableStateOf(cached != null) }
    val fits by produceState<Load<Map<String, PickNumber>>>(cached?.let { Load.Ready(it) } ?: Load.Loading, brain, slots, index, shares, mates) {
        val hit = if (brain == null || scoreKey == null) null else PickerScores.cacheFor(brain).get(scoreKey)
        if (hit != null) { value = Load.Ready(hit); fitsDone = true; return@produceState }
        value = Load.Loading
        fitsDone = false
        if (brain != null) for (limit in intArrayOf(QUICK_FITS, Int.MAX_VALUE)) value = load { fitNumbers(brain, slots, index, limit, shares, mates) { ensureActive() } }
        if (brain != null && scoreKey != null) (value as? Load.Ready)?.let { PickerScores.cacheFor(brain).put(scoreKey, it.value) }
        fitsDone = brain != null
    }
    // Each pass that finishes takes over the order, scrolled or not (see below).
    var fitsShown by remember { mutableStateOf(cached) }
    val fitsReady = (fits as? Load.Ready)?.value
    // Only a finger on the list counts as scrolled: when the order changes, the list keeps its top row in place, which would
    // otherwise carry the view halfway down (the row that was first is now below the best picks).
    var touched by remember { mutableStateOf(false) }
    LaunchedEffect(list) { list.interactionSource.interactions.collect { if (it is DragInteraction.Start) touched = true } }
    // The owner (2026-12-25): "Fits my team" always reads highest points first, so a finished pass takes over the order at once,
    // even when the list was scrolled during the quick pass; the list then goes back to its top, where the best rows now are.
    LaunchedEffect(fitsReady) {
        if (takesFitsOrder(fitsShown, fitsReady)) {
            val wasScrolled = touched
            fitsShown = fitsReady
            if (wasScrolled) { touched = false; list.scrollToItem(0) }
        }
    }
    val fitsScoring = fitsStillScoring(fits, fitsDone)

    val used = remember(sources) { usedNumbers(sources.usageFormat) }
    val rankOnly = sources.usageFormat?.rankOnly == true // live ranks: no shares, so "Most used" says rank
    val teams = sources.teams?.takeIf { sources.doubles && it.regulation == data.regulation }
    val beside = remember(slots, index) { slots.filterIndexed { i, _ -> i != index }.mapNotNull { it.speciesId } }
    val withThese = worked(teams, beside, work = teams?.let { t -> { withTheseOrder(t, data.regulation, beside) } })
    val rates = worked(teams, work = teams?.let { t -> { winRateOrder(t) } })

    val tournament = when (order) { PickSort.WITH_THESE -> withThese; PickSort.WIN_RATE -> rates; else -> null }
    val counted = (tournament as? Load.Ready)?.value
    val numbers = when (order) { PickSort.FITS -> fitsShown.orEmpty(); PickSort.USED -> used; else -> counted?.numbers.orEmpty() }
    val parsed = remember(query, data) { parseQuery(query, data) }
    val found = remember(pool, numbers, parsed, typeNames, mine, owned) { pickRows(pool, numbers, parsed, types, if (mine) owned else null) }
    val hidden = if (order == PickSort.WIN_RATE && counted != null && !unrated) found.count { it.id !in numbers } else 0
    val rows = if (hidden > 0) found.filter { it.id in numbers } else found
    // After the rows are in their new order (not before: a scroll asked for earlier lands on the old first row again).
    LaunchedEffect(rows.firstOrNull()?.id) { if (!touched) list.scrollToItem(0) }

    val goodShown = if (LocalNarrowWindow.current) 1 else 2 // plus a warning: a row stays short on a small phone
    val moveOn = parsed.filters.filter(FilterGroup.MOVE::has)
    val abilityOn = parsed.filters.filter(FilterGroup.ABILITY::has)
    val filterCount = pickerFilterCount(mine, typeNames.size, parsed.filters.size)
    val clearFilters = { query = ""; typeNames = emptyList(); mine = false }
    val bestFit = bestFitShown(order == PickSort.FITS, fitsReady != null, fitsShown === fitsReady, touched && list.canScrollBackward)
    val density = LocalDensity.current
    var barPx by remember { mutableIntStateOf(0) }
    // The owner (2026-12-25): it opens on the list, with no keyboard over it; tap the search to type.
    PixelBottomSheet(onDismiss) {
        Column(Modifier.padding(horizontal = screenPadding()), verticalArrangement = Arrangement.spacedBy(Rhythm.item)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Choose Pokémon", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.title)
                HelpQuestion("How points work", { sheet = PickerSheet.INFO })
                PixelIconButton(PixelIcons.cross, "Close", onDismiss, boxed = false)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.Top) {
                PixelSearchBar(query, { query = it }, "Search ${pool.size} Pokémon", Modifier.weight(1f), onClear = { query = "" })
                PixelButton(
                    "Filters", { sheet = PickerSheet.FILTERS }, style = PixelButtonStyle.Secondary, icon = PixelIcons.settings,
                    spokenText = if (filterCount == 0) "Filters" else "Filters, $filterCount on",
                )
            }
            if (filterCount > 0) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    if (mine) RemovableChip("My Pokémon") { mine = false }
                    typeNames.forEach { t -> RemovableChip(t.replaceFirstChar(Char::uppercase)) { typeNames = typeNames - t } }
                }
                SearchFilterChips(parsed.filters, { query = removeToken(query, it) })
                if (found.size < pool.size) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    Text("${found.size} of ${pool.size} Pokémon", Modifier.weight(1f), style = MaterialTheme.pokiType.body)
                    PixelButton("Show all", clearFilters, style = PixelButtonStyle.Secondary, spokenText = "Show all Pokémon, clear the filters")
                }
            }
            // Only the Order row goes while the list is scrolled; the source line stays, so the numbers always name where they come from.
            if (!list.canScrollBackward) OrderRow(order, rankOnly) { sheet = PickerSheet.ORDER }
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                when (order) {
                    PickSort.FITS -> FitsStatus(fits)
                    PickSort.USED -> UsedInfo(sources, data.regulation)
                    else -> TournamentInfo(order, tournament!!, sources.doubles, teams, data.regulation)
                }
            }
        }
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize().hideKeyboardOnDrag(), list,
                PaddingValues(start = screenPadding(), end = screenPadding(), top = Rhythm.block, bottom = Spacing.xl + if (bestFit) with(density) { barPx.toDp() } else 0.dp),
            ) {
                // B29: in the Fits order, the best three for this slot get their own group at the top; the rest follow under one header.
                val split = pinnedPickCount(order == PickSort.FITS, fitsShown != null, filterCount + if (query.isBlank()) 0 else 1, rows.size)
                val row: @Composable (Species) -> Unit = { s ->
                    // A quick-pass order shown while scrolled still shows each row's own number as soon as it is worked out.
                    val n = if (order == PickSort.FITS) fitNumberFor(s.id, fitsShown, fitsReady) else numbers[s.id]
                    PickerRow(
                        s, n, s.id in owned, if (counted != null && n == null) missingNote(order) else null, goodShown,
                        scoring = order == PickSort.FITS && fitsScoring && n == null,
                        onWhy = { sheetFor = s.id; sheet = PickerSheet.WHY }, onForms = { sheetFor = s.id; sheet = PickerSheet.FORMS },
                    ) { onPick(s.id) }
                }
                if (split > 0) {
                    item(key = "header:pinned") { SectionHeader(FOR_THIS_SLOT) }
                    items(rows.take(split), key = { it.id }) { row(it) }
                    item(key = "header:rest") { SectionHeader(EVERYONE_ELSE, Modifier.padding(top = Rhythm.block)) }
                    items(rows.drop(split), key = { it.id }) { row(it) }
                } else items(rows, key = { it.id }) { row(it) }
                if (found.isEmpty()) item(key = "empty") {
                    val onTeam = remember(roster, pool, parsed) { if (parsed.text.isBlank()) null else pickRows(roster - pool.toSet(), emptyMap(), parsed, emptySet(), null).firstOrNull() }
                    EmptyState(
                        BittoPose.NoResults, "No Pokémon here",
                        when {
                            onTeam != null && slots.any { it.speciesId == onTeam.id } -> "${displayName(onTeam)} is already on your team (Species Clause)."
                            onTeam != null -> "Your team already has a form of ${displayName(onTeam)} (Species Clause)."
                            mine && owned.isEmpty() -> "You haven't marked any Pokémon in My Pokémon yet."
                            else -> "Check the spelling, or show all to clear the filters."
                        },
                    )
                }
                // A4/A8: the live ladder's credit ends the list, once, under the numbers it is for.
                if (order == PickSort.USED) (pickerUsedNote(sources) as? UsedNote.Live)?.let { note ->
                    item(key = "credit") { Column(Modifier.padding(top = Rhythm.block)) { LiveSourceBlock(note.lines) } }
                }
                if (hidden > 0) item(key = "unrated") {
                    Column(Modifier.padding(top = Rhythm.block), verticalArrangement = Arrangement.spacedBy(Rhythm.item)) {
                        Text("$hidden more ${if (hidden == 1) "has" else "have"} too few teams or matches for a win rate.", style = MaterialTheme.pokiType.body)
                        PixelButton("Show all", { unrated = true }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, spokenText = "Show all, also without a win rate")
                    }
                }
            }
            // The one gold action: it waits at the bottom while the order it would apply is not the one shown.
            if (bestFit) BottomActionBar(Modifier.align(Alignment.BottomCenter).onSizeChanged { barPx = it.height }) {
                PixelButton("Best fit", { fitsShown = fitsReady; touched = false; scope.launch { list.scrollToItem(0) } }, Modifier.weight(1f), icon = PixelIcons.sparkle, spokenText = "Sort by best fit")
            }
        }
    }

    val add: (String) -> Unit = { query = addFilter(query, it, data); sheet = null }
    when (sheet) {
        PickerSheet.ORDER -> ActionSheet("Order", PickSort.entries.map { o ->
            choiceAction(o.label, o == order, if (o == PickSort.FITS) PixelIcons.sparkle else PixelIcons.meta, o.detailFor(rankOnly)) { order = o; scope.launch { list.scrollToItem(0) } }
        }) { if (sheet == PickerSheet.ORDER) sheet = null }
        PickerSheet.FILTERS -> PickerFiltersSheet(
            order, { order = it; scope.launch { list.scrollToItem(0) } }, mine, { mine = it },
            typeNames.joinToString(", ") { it.replaceFirstChar(Char::uppercase) }.ifEmpty { "Any" }, { sheet = PickerSheet.TYPE },
            moveOn.takeIf { it.isNotEmpty() }?.let { filterChipLabel(FilterGroup.MOVE, parsed.filters) } ?: "Any", { sheet = PickerSheet.MOVE },
            abilityOn.takeIf { it.isNotEmpty() }?.let { filterChipLabel(FilterGroup.ABILITY, parsed.filters) } ?: "Any", { sheet = PickerSheet.ABILITY },
            clearFilters.takeIf { filterCount > 0 }, { sheet = null }, rankOnly = rankOnly,
        )
        PickerSheet.INFO -> PixelBottomSheet({ sheet = null }, title = "How points work") {
            Column(Modifier.padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl)) { FitsInfo(fits) }
        }
        PickerSheet.WHY -> numbers[sheetFor]?.let { n ->
            PixelBottomSheet({ sheet = null }, title = "Why ${n.value}") {
                Column(Modifier.padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl)) {
                    WhyParts(data.speciesById[sheetFor]?.let(::displayName).orEmpty(), n.parts)
                }
            }
        }
        PickerSheet.FORMS -> numbers[sheetFor]?.let { n ->
            ActionSheet("Choose a form", (listOfNotNull(sheetFor) + n.forms).mapNotNull { id ->
                data.speciesById[id]?.let { f -> SheetAction(displayName(f), PixelIcons.teams, numbers[id]?.value) { onPick(id) } }
            }) { if (sheet == PickerSheet.FORMS) sheet = null }
        }
        PickerSheet.TYPE -> TypePickerSheet(types, MAX_POKEMON_TYPES) { typeNames = it.toList(); sheet = null }
        PickerSheet.MOVE -> NameFilterSheet(
            "Learns a move", "Move name", remember(data) { data.moves.map { it.id to it.name } }, "move", add, { sheet = null },
            parsed.filters.filter(FilterGroup.MOVE::has), { query = removeToken(query, it) }, { query = clearFilterGroup(query, FilterGroup.MOVE, data) },
            rememberPopularIds(data, abilities = false),
        )
        PickerSheet.ABILITY -> NameFilterSheet(
            "Has an ability", "Ability name", remember(data) { data.abilities.map { it.id to it.name } }, "ability", add, { sheet = null },
            parsed.filters.filter(FilterGroup.ABILITY::has), { query = removeToken(query, it) }, { query = clearFilterGroup(query, FilterGroup.ABILITY, data) },
            rememberPopularIds(data, abilities = true),
        )
        null -> {}
    }
}

/** The header over the rest of the list when the best three have their own group. */
internal const val EVERYONE_ELSE = "Everyone else"

/**
 * How many rows the Pokémon picker's "For this slot" group holds (B29): the best three in the Fits order once its points are
 * shown, with no search or filter on and more rows than that; else 0 (one plain list).
 */
internal fun pinnedPickCount(fitsOrder: Boolean, scored: Boolean, filters: Int, rows: Int): Int =
    if (fitsOrder && scored && filters == 0 && rows > PINNED_TOP) PINNED_TOP else 0

/** Rows without a number still wait for Fits my team: until both passes are done and the final numbers are the ones shown. */
internal fun fitsStillScoring(fits: Load<*>, done: Boolean): Boolean = fits !is Load.Failed && !done

/** A row's fit number: the one in the order shown, else the newest worked out (the order itself only changes at the top or on "Best fit"). */
/** Whether a finished "Fits my team" pass ([ready]) should replace the order on screen ([shown]): always, once it is new. */
internal fun takesFitsOrder(shown: Map<String, PickNumber>?, ready: Map<String, PickNumber>?): Boolean = ready != null && shown !== ready

internal fun fitNumberFor(id: String, shown: Map<String, PickNumber>?, latest: Map<String, PickNumber>?): PickNumber? = shown?.get(id) ?: latest?.get(id)

private fun missingNote(order: PickSort) = if (order == PickSort.WIN_RATE) "Too few teams for a win rate" else "On none of these teams"

/** An active filter, removed by a tap: a cross and its name. */
@Composable
private fun RemovableChip(label: String, onRemove: () -> Unit) =
    PixelFilterChip(label, false, onRemove, Modifier.asButton("Remove filter: $label", onRemove), leading = { PixelIcon(PixelIcons.close, null) })

/** "Order", the current order as a 48 dp button that opens the list of orders, and what the number at the end of each row is. */
@Composable
private fun OrderRow(order: PickSort, rankOnly: Boolean, onOpen: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column {
        Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text("Order", style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
            Row(
                Modifier.weight(1f).heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Change the order", onClick = onOpen).semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically,
            ) {
                OneLineText(order.label, Modifier.weight(1f, fill = false), MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.SemiBold))
                PixelIcon(PixelIcons.chevronDown, null)
            }
            OneLineText(pickerValueHead(order, rankOnly), style = MaterialTheme.pokiType.caption.copy(fontWeight = FontWeight.Normal), color = c.onSurfaceVariant)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.outline))
    }
}

/**
 * One picker row: sprite (with a check when owned), name and number, up to [goodShown] reasons and a warning ([pickerNotes]) or
 * [missing], a "+2 forms" button when other forms fold into it ([onForms]), and the value at the end: a tap on it opens what it
 * is made of ([onWhy]) when it has parts.
 */
@Composable
private fun PickerRow(s: Species, n: PickNumber?, owned: Boolean, missing: String?, goodShown: Int, scoring: Boolean, onWhy: () -> Unit, onForms: () -> Unit, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 76.dp).pixelClickable(role = Role.Button, onClick = onClick).peekOnRow(s.spriteId).semantics(mergeDescendants = true) {}.padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top,
        ) {
            Box {
                SpriteSlot(s.spriteId, s.types.firstOrNull() ?: "normal", Sprites.row, contentDescription = null)
                if (owned) Box(
                    Modifier.align(Alignment.BottomEnd).size(14.dp).background(MaterialTheme.pokiColors.success, PixelShapes.c2).pixelBorder(width = 1.dp, color = c.outline, shape = PixelShapes.c2),
                    contentAlignment = Alignment.Center,
                ) { PixelIcon(PixelIcons.check, null, size = 10.dp, tint = MaterialTheme.pokiColors.onSuccess) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    OneLineText(displayName(s), Modifier.weight(1f, fill = false).realName(displayName(s)), t.body.copy(fontWeight = FontWeight.SemiBold))
                    Text(s.num.toString(), style = t.numberDense.copy(fontWeight = FontWeight.Normal), color = c.onSurfaceVariant, maxLines = 1, softWrap = false)
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) { s.types.forEach { TypeChip(it, size = ChipSize.Symbol) } }
                }
                val reasons = n?.notes.orEmpty()
                if (reasons.isNotEmpty()) pickerNotes(reasons, goodShown).forEach { ReasonLine(it, Modifier.padding(top = Spacing.xs), oneLine = true) }
                else if (missing != null) Text(missing, style = t.body, color = c.onSurfaceVariant)
                // Still scoring: a grey bar where the reasons will go, so the row's height isn't an empty gap.
                else if (scoring) SkeletonBlock(Modifier.padding(top = Spacing.xs).fillMaxWidth(0.7f).height(14.dp))
                if (n != null && n.forms.isNotEmpty()) FormsButton(n.forms.size, onForms)
            }
            if (n?.value != null) {
                val why = if (n.parts.isNotEmpty()) Modifier.pixelClickable(role = Role.Button, onClickLabel = "See why", onClick = onWhy) else Modifier
                Box(Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).then(why), contentAlignment = Alignment.TopEnd) {
                    Text(n.value, style = t.numberMid, color = MaterialTheme.pokiColors.value, maxLines = 1, softWrap = false)
                }
            }
        }
        // Last in the merged row, so TalkBack reads "..., owned".
        if (owned) Box(Modifier.matchParentSize().semantics { text = AnnotatedString("owned") })
    }
    PixelDivider()
}

/** "+2 forms": opens the forms folded into the row, to pick one. */
@Composable
private fun FormsButton(count: Int, onClick: () -> Unit) = Row(
    Modifier.heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Choose a form", onClick = onClick),
    horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically,
) {
    OneLineText(formsLabel(count), Modifier.weight(1f, fill = false), MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.SemiBold))
    PixelIcon(PixelIcons.chevronDown, null)
}

/** The "Why +7.4" sheet's body: whose points they are, then each part of the score it changes and by how much. */
@Composable
private fun WhyParts(name: String, parts: List<PartDelta>) {
    val t = MaterialTheme.pokiType
    InfoText(whyIntro(name))
    parts.filter { abs(it.points) >= 0.05 }.forEachIndexed { i, p -> // what would read "+0" is left out
        if (i > 0) PixelDivider()
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            OneLineText(p.part.label, Modifier.weight(1f), t.body)
            Text(gainText(p.points), style = t.body.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.pokiColors.value, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun InfoText(text: String) = Text(text, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** One line on where the numbers come from; a tap opens the [note] under it. */
@Composable
private fun SourceNote(source: String, note: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = if (open) "Hide source details" else "Show source details") { open = !open },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelIcon(PixelIcons.info, null, tint = muted)
        Text(source, Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = muted)
        PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null, tint = muted)
    }
    if (open) InfoText(note)
}

@Composable
private fun FitsInfo(fits: Load<*>) = InfoText(
    when (fits) {
        is Load.Ready -> "Points it adds to your team, with a typical set or your own from My Pokémon. Tap the points to see where they come from. Sorted by points. On a tie, well-played Pokémon and other ways to fill a need come first."
        Load.Failed -> "$UNAVAILABLE Sorted by number."
        else -> "Working out who fits your team. Sorted by number until then."
    },
)

/** Under the order row only the waiting and failed lines: the ready explanation sits behind "How points work". */
@Composable
private fun FitsStatus(fits: Load<*>) { if (fits !is Load.Ready) FitsInfo(fits) }

@Composable
private fun UsedInfo(sources: PickerSources, regulation: String) {
    when (val note = pickerUsedNote(sources)) {
        // Live ranks: the exact credit, linked to their site, and no regulation beside it (Q16).
        is UsedNote.Live -> InfoText(note.text) // its credit ends the list (see the list's "credit" item)
        is UsedNote.File -> { InfoText(note.text); regulationNote(note.format, regulation)?.let { InfoText(it) } }
        UsedNote.Sample -> SampleTag(label = SAMPLE_LABEL)
        is UsedNote.None -> InfoText(note.text)
    }
}

@Composable
private fun TournamentInfo(order: PickSort, load: Load<TournamentOrder?>, doubles: Boolean, teams: TeamListFile?, regulation: String) {
    when {
        !doubles -> InfoText("There are no tournament team lists for Singles, so there is nothing to count. Sorted by number.")
        teams == null -> InfoText("There are no tournament teams for $regulation yet. Sorted by number.")
        load is Load.Ready -> {
            val o = load.value
            if (o == null) { InfoText("Add a Pokémon to your team first. Then this shows who plays beside it."); return }
            InfoText(o.basis)
            if (o.few) StatusBadge("Few teams", PixelIcons.warn, StatusTone.WARN)
            SourceNote(tournamentSource(teams), TEAM_LIST_SOURCE_NOTE)
        }
        load == Load.Failed -> InfoText("${order.label} can't be worked out right now. Sorted by number.")
        else -> InfoText("Counting tournament teams.")
    }
}
