package app.pokihelp.feature.teams.page

import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.LiveRankings
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.TeamListFile
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.ownedKey
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.ChangeNumber
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.LeadRow
import app.pokihelp.core.designsystem.components.LiveSourceBlock
import app.pokihelp.core.designsystem.components.LoadingDots
import app.pokihelp.core.designsystem.components.MiniTag
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TypePickerSheet
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.components.peekOnRow
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.TEAM_LIST_SOURCE_NOTE
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.WhyNot
import app.pokihelp.core.domain.brain.fewPicksLine
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.parseQuery
import app.pokihelp.core.domain.removeToken
import app.pokihelp.feature.dex.FilterGroup
import app.pokihelp.feature.dex.MAX_POKEMON_TYPES
import app.pokihelp.feature.dex.NameFilterSheet
import app.pokihelp.feature.dex.addFilter
import app.pokihelp.feature.dex.filterChipLabel
import app.pokihelp.feature.dex.rememberShownUsage
import app.pokihelp.feature.meta.regulationNote
import app.pokihelp.feature.builder.speciesName
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.feature.teams.brainui.Load
import app.pokihelp.feature.teams.brainui.ON_DONT_SUGGEST
import app.pokihelp.feature.teams.brainui.SampleTag
import app.pokihelp.feature.teams.brainui.UNAVAILABLE
import app.pokihelp.feature.teams.brainui.WhyNotRow
import kotlinx.coroutines.CancellationException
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

private enum class PickerSheet { ORDER, FILTERS, MINE, TYPE, MOVE, ABILITY, WHY }

/** What stands open or filled in when the picker opens, for the boards. */
internal data class PickerStart(
    val typed: String = "", val filters: Boolean = false, val order: Boolean = false, val why: String? = null, val types: List<String> = emptyList(), val all: Boolean = false,
    /** Only Pokémon that take this attacking type well, by type or ability. */
    val stops: String? = null,
)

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
 * The picker for slot [index] (T12): the search and Filters, how many there are and the order, then the best picks for this team, each with
 * its one reason and the points it adds. A tap on the points says why, the rest of the row picks. [owned]: My Pokémon, so the others are
 * marked "Not owned". [brain]: null until it is ready. A Pokémon on the team can't be picked again (Species Clause). [onWhyNot] puts in the
 * answer to "Why not this one?".
 */
@Composable
internal fun PokemonPicker(
    roster: List<Species>, owned: Set<String>, data: GameData, slots: List<TeamSlot>, index: Int, brain: TeamBrain?, sources: PickerSources,
    onPick: (String) -> Unit, onDismiss: () -> Unit, onWhyNot: ((WhyNot) -> Unit)? = null, onOpenSettings: () -> Unit, start: PickerStart = PickerStart(),
) {
    var chosenOrder by rememberSaveable { mutableStateOf<PickSort?>(null) }
    val order = chosenOrder ?: firstOrder(slots, index, sources)
    var typed by rememberSaveable { mutableStateOf(start.typed) } // what stands in the search; it may hold filters too, as in the Dex ("move:fakeout")
    var filterText by rememberSaveable { mutableStateOf("") } // the move and ability filters from the Filters pop-up, in the same words
    var typeNames by rememberSaveable { mutableStateOf(start.types) }
    var mine by rememberSaveable { mutableStateOf(MineFilter.ANY) }
    var all by rememberSaveable { mutableStateOf(start.all) } // past "Show more"
    var unrated by rememberSaveable { mutableStateOf(false) } // Win rate: also show the ones with too few teams
    var sheet by rememberSaveable { mutableStateOf(if (start.filters) PickerSheet.FILTERS else if (start.order) PickerSheet.ORDER else if (start.why != null) PickerSheet.WHY else null) }
    var fromFilters by rememberSaveable { mutableStateOf(false) } // a list opened from the Filters pop-up goes back to it
    var whyFor by rememberSaveable { mutableStateOf(start.why) }
    val types = typeNames.toSet()
    val query = "$filterText $typed".trim()
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    LaunchedEffect(sheet) { if (sheet != null) focus.clearFocus() }
    val pool = remember(roster, slots, start.stops) { pickable(roster, slots).filter { s -> start.stops == null || stops(data, s, start.stops) } }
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
    val ranks = remember(sources) { rankNumbers(sources.usageFormat) }
    val names = remember(roster) { nameNumbers(roster) }
    val rankOnly = sources.usageFormat?.rankOnly == true // live ranks: no shares, so "Most used" says rank
    val teams = sources.teams?.takeIf { sources.doubles && it.regulation == data.regulation }
    val beside = remember(slots, index) { slots.filterIndexed { i, _ -> i != index }.mapNotNull { it.speciesId } }
    val withThese = worked(teams, beside, work = teams?.let { t -> { withTheseOrder(t, data.regulation, beside) } })
    val rates = worked(teams, work = teams?.let { t -> { winRateOrder(t) } })
    val tournament = when (order) { PickSort.WITH_THESE -> withThese; PickSort.WIN_RATE -> rates; else -> null }
    val counted = (tournament as? Load.Ready)?.value
    val fitNumbers = fitsShown.orEmpty()
    val numbers = when (order) { PickSort.FITS -> if (fitsShown == null) used else fitNumbers; PickSort.USED -> used; PickSort.RANK -> ranks; PickSort.NAME -> names; else -> counted?.numbers.orEmpty() }
    val parsed = remember(query, data) { parseQuery(query, data) }
    val filters = remember(filterText, data) { parseQuery(filterText, data).filters }
    val found = remember(pool, numbers, parsed, typeNames, mine, owned) {
        pickRows(pool, numbers, parsed, types, owned.takeIf { mine == MineFilter.ONLY }, owned.takeIf { mine == MineFilter.NOT })
    }
    // Those on the team already, only for a search: they stand last, dimmed, with the reason.
    val taken = remember(roster, pool, parsed, typed) { if (parsed.text.isBlank()) emptyList() else pickRows(roster - pool.toSet(), emptyMap(), parsed, types, null) }
    val hidden = if (order == PickSort.WIN_RATE && counted != null && !unrated) found.count { it.id !in numbers } else 0
    val rated = if (hidden > 0) found.filter { it.id in numbers } else found
    val filterCount = pickerFilterCount(mine != MineFilter.ANY, typeNames.size, filters.size)
    val narrowed = typed.isNotBlank() || filterCount > 0
    val rows = firstPicks(rated, all, narrowed)
    // After the rows are in their new order (not before: a scroll asked for earlier lands on the old first row again).
    LaunchedEffect(rows.firstOrNull()?.id) { if (!touched) list.scrollToItem(0) }
    val clearFilters = { filterText = ""; typeNames = emptyList(); mine = MineFilter.ANY }
    // The first pass is still running: the list stands there by use meanwhile (owner 2026-12-29: what the phone holds shows at once).
    val working = order == PickSort.FITS && fitsShown == null && fits !is Load.Failed
    val few = remember(brain) { brain?.let(::fewPicksLine)?.let { "$it $LIFT_BLOCKS" } }
    val blocked = remember(brain) { (brain as? DefaultTeamBrain)?.bans?.pokemon.orEmpty() }
    val isBlocked = { s: Species -> s.id in blocked || ownedKey(s) in blocked } // a Mega is blocked with the Pokémon that holds its stone
    val reasons = remember(rows, fitsShown, fitsReady) { rowReasons(rows.map { it.id to fitNumberFor(it.id, fitsShown, fitsReady)?.notes.orEmpty() }) }
    // Forms fold into one row as the scores come in, so the whole list counts every form: its number stays the same meanwhile.
    val total = if (narrowed) found.size + taken.size else pool.size
    val large = isLargeText()
    fun open(s: PickerSheet) { fromFilters = sheet == PickerSheet.FILTERS; sheet = s }
    fun closeList() { sheet = if (fromFilters) PickerSheet.FILTERS else null; fromFilters = false }
    // The owner (2026-12-25): it opens on the list, with no keyboard over it; tap the search to type.
    PickerDialog("Choose Pokémon", onDismiss) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PixelSearchBar(typed, { typed = it }, if (large) "Search" else "Search Pokémon", Modifier.weight(1f))
                if (typed.isBlank() || filterCount > 0) FiltersButton(filterCount, false) { sheet = PickerSheet.FILTERS }
            }
            if (working && typed.isBlank()) Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                LoadingDots()
                Text(WORKING_FITS, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    pokemonCount(total), Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                )
                PixelButton(order.label, { open(PickerSheet.ORDER) }, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, pad = 10.dp, opensList = true, maxLines = 1, spokenText = "Order by ${order.label}")
            }
            if (start.stops != null) Text(
                "These take ${start.stops} attacks well." + (slots.getOrNull(index)?.speciesId?.let { " Your pick replaces ${speciesName(data, it)}." } ?: ""),
                Modifier.padding(bottom = 8.dp), style = MaterialTheme.pokiType.body,
            )
            if (few != null) {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelGlyph(Glyphs.watch, Modifier.padding(top = 3.dp), tint = MaterialTheme.pokiColors.warning)
                    Text(few, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
                }
                PixelButton("Open Settings", onOpenSettings, Modifier.fillMaxWidth().padding(bottom = 4.dp), style = PixelButtonStyle.Secondary)
            }
        }
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f, fill = false).hideKeyboardOnDrag(), list, PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        ) {
            items(rows, key = { it.id }) { s ->
                val fit = fitNumberFor(s.id, fitsShown, fitsReady)
                PickerRow(
                    s, reasonFor(if (working) PickSort.USED else order, fit, numbers[s.id], sources, s.id, missing = counted != null && numbers[s.id] == null, blocked = isBlocked(s), why = reasons[s.id]?.text), fit,
                    // The orders by fit and by name show the reason, so what the Pokémon costs gets its mark there.
                    warning = reasons[s.id]?.warning?.takeIf { (order == PickSort.FITS || order == PickSort.NAME) && !isBlocked(s) },
                    partner = fit?.partner?.line?.takeIf { order == PickSort.FITS && !working },
                    notOwned = owned.isNotEmpty() && s.id !in owned, scoring = fitsScoring && fit == null && !isBlocked(s), large = large,
                    onWhy = { whyFor = s.id; sheet = PickerSheet.WHY },
                ) { onPick(s.id) }
            }
            items(taken, key = { "taken:${it.id}" }) { s -> TakenRow(s, takenLine(displayName(s), slots.any { it.speciesId == s.id }), last = s == taken.last()) }
            if (found.isEmpty() && taken.isEmpty()) item(key = "empty") {
                EmptyState(
                    BittoPose.NoResults, "No Pokémon here",
                    if (mine == MineFilter.ONLY && owned.isEmpty()) "You haven't marked any Pokémon in My Pokémon yet." else "Check the spelling, or clear the filters.",
                )
            }
            if (rows.size < rated.size) item(key = "more") { LeadRow("Show more", { all = true }, open = false) }
            else {
                if (hidden > 0) item(key = "unrated") {
                    LeadRow("Show all", { unrated = true }, open = false, spoken = "Show all, also without a win rate")
                    Text("$hidden more ${if (hidden == 1) "has" else "have"} too few teams or matches for a win rate.", Modifier.padding(bottom = 8.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (onWhyNot != null && !narrowed) item(key = "whynot") { WhyNotRow(brain, data, slots, index, emptySet(), strong = true, onUse = onWhyNot) }
            }
            // A4/A8: where the order's numbers come from ends the list, once.
            item(key = "source") {
                Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { OrderSource(slots.getOrNull(index)?.speciesId?.let { speciesName(data, it) }, order, fits, sources, tournament, teams, data.regulation) }
            }
        }
    }
    val add: (String) -> Unit = { filterText = addFilter(filterText, it, data); closeList() }
    val moveOn = filters.filter(FilterGroup.MOVE::has)
    val abilityOn = filters.filter(FilterGroup.ABILITY::has)
    when (sheet) {
        PickerSheet.ORDER -> PickerDialog("Order", ::closeList) {
            ChoiceListBody(PickSort.entries, order, { it.label }) { o -> chosenOrder = o; touched = false; closeList(); scope.launch { list.scrollToItem(0) } }
        }
        PickerSheet.MINE -> PickerDialog("My Pokémon", ::closeList) { ChoiceListBody(MineFilter.entries, mine, { it.label }) { mine = it; closeList() } }
        PickerSheet.FILTERS -> PickerDialog("Filters", { sheet = null }) {
            PickerFiltersBody(
                order, { open(PickerSheet.ORDER) }, mine, { open(PickerSheet.MINE) }, typeNames, { open(PickerSheet.TYPE) },
                moveOn.takeIf { it.isNotEmpty() }?.let { filterChipLabel(FilterGroup.MOVE, filters) } ?: "Any", { open(PickerSheet.MOVE) },
                abilityOn.takeIf { it.isNotEmpty() }?.let { filterChipLabel(FilterGroup.ABILITY, filters) } ?: "Any", { open(PickerSheet.ABILITY) },
                if (narrowed) found.size else total, clearFilters.takeIf { filterCount > 0 },
            ) { sheet = null }
        }
        PickerSheet.WHY -> {
            val s = whyFor?.let(data.speciesById::get)
            val n = whyFor?.let { fitNumberFor(it, fitsShown, fitsReady) }
            if (s != null && n != null) PickerDialog("Why ${n.value}", { sheet = null }) {
                val forms = n.forms.mapNotNull(data.speciesById::get)
                PickWhyBody(
                    s, reasons[s.id]?.text, usageCaption(sources.usageFormat, s.id), owned.isNotEmpty() && s.id !in owned, n, forms.map { displayName(it) to fitNumberFor(it.id, fitsShown, fitsReady)?.value },
                    { onPick(forms[it].id) },
                ) { onPick(s.id) }
            }
        }
        PickerSheet.TYPE -> TypePickerSheet(types, MAX_POKEMON_TYPES) { typeNames = it.toList(); closeList() }
        PickerSheet.MOVE -> NameFilterSheet(FilterGroup.MOVE, data, rememberShownUsage(data), add, ::closeList, moveOn, { filterText = removeToken(filterText, it) })
        PickerSheet.ABILITY -> NameFilterSheet(FilterGroup.ABILITY, data, rememberShownUsage(data), add, ::closeList, abilityOn, { filterText = removeToken(filterText, it) })
        null -> {}
    }
}

internal const val WORKING_FITS = "Working out who fits your team."

/** The order the picker opens in: by use for a team's first Pokémon, where there is nothing to fit yet, else by fit. */
internal fun firstOrder(slots: List<TeamSlot>, index: Int, sources: PickerSources): PickSort =
    if (sources.usageFormat != null && slots.withIndex().none { (i, s) -> i != index && s.speciesId != null }) PickSort.USED else PickSort.FITS

/** "1 Pokémon", "370 Pokémon": the word is the same for one. */
private fun pokemonCount(n: Int) = "$n Pokémon"

/** Rows without a number still wait for Fits my team: until both passes are done and the final numbers are the ones shown. */
internal fun fitsStillScoring(fits: Load<*>, done: Boolean): Boolean = fits !is Load.Failed && !done

/** Whether a finished "Fits my team" pass ([ready]) should replace the order on screen ([shown]): always, once it is new. */
internal fun takesFitsOrder(shown: Map<String, PickNumber>?, ready: Map<String, PickNumber>?): Boolean = ready != null && shown !== ready

/** A row's fit number: the one in the order shown, else the newest worked out. */
internal fun fitNumberFor(id: String, shown: Map<String, PickNumber>?, latest: Map<String, PickNumber>?): PickNumber? = shown?.get(id) ?: latest?.get(id)

/**
 * A row's one line: what the order counts ("Rank 4 \u00b7 31.3% \u00b7 Smogon", "12 of 40 teams"), else why it fits the team. A Pokémon on the "Don't
 * suggest" list says that: it is marked, never hidden (owner, 2026-12-28).
 */
internal fun reasonFor(order: PickSort, fit: PickNumber?, number: PickNumber?, sources: PickerSources, id: String, missing: Boolean, blocked: Boolean, why: String? = fit?.let { rowReason(it.notes)?.text }): String? = when {
    blocked -> ON_DONT_SUGGEST
    missing -> if (order == PickSort.WIN_RATE) "Too few teams for a win rate" else "On none of these teams"
    order == PickSort.USED || order == PickSort.RANK -> usageCaption(sources.usageFormat, id)
    (order == PickSort.WITH_THESE || order == PickSort.WIN_RATE) && number != null -> (listOf(number.value) + number.notes.map { it.text }).joinToString(" \u00b7 ")
    else -> null
} ?: why

/**
 * One Pokémon to pick, 56dp: sprite, name with its types, one [reason] (two lines at most) with "Not owned" beside it, and the
 * points it adds in a target of their own that says why. While [scoring] a grey bar keeps the points' place. [warning]: what the Pokémon
 * costs the team, on a line of its own with "!". [partner]: who goes best with it while another place is free.
 */
@Composable
private fun PickerRow(s: Species, reason: String?, fit: PickNumber?, warning: String?, partner: String?, notOwned: Boolean, scoring: Boolean, large: Boolean, onWhy: () -> Unit, onClick: () -> Unit) {
    val t = MaterialTheme.pokiType
    Row(Modifier.fillMaxWidth().heightIn(min = 55.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).heightIn(min = 55.dp).pixelClickable(role = Role.Button, onClickLabel = "Pick", onClick = onClick).peekOnRow(s.spriteId).semantics(mergeDescendants = true) {}
                .padding(vertical = if (large || warning != null || partner != null) 6.dp else 0.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            SpriteSlot(s.spriteId, s.types.firstOrNull() ?: "normal", Sprites.row, contentDescription = null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                PickName(s)
                if (reason != null || notOwned) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (warning != null && warning == reason) PixelGlyph(Glyphs.watch, tint = MaterialTheme.pokiColors.warning, contentDescription = "Warning")
                    Text(reason.orEmpty(), Modifier.weight(1f), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (notOwned && !large) MiniTag("Not owned", dense = true)
                }
                if (warning != null && warning != reason) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    PixelGlyph(Glyphs.watch, tint = MaterialTheme.pokiColors.warning, contentDescription = "Warning")
                    Text(warning, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (partner != null) Text(partner, style = t.caption, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (notOwned && large) MiniTag("Not owned", dense = true) // under the reason, which needs the whole line
            }
        }
        if (fit != null) Box(
            Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).then(if (fit.parts.isEmpty()) Modifier else Modifier.pixelClickable(role = Role.Button, onClickLabel = "See why", onClick = onWhy))
                .semantics(mergeDescendants = true) { contentDescription = "${fit.value} points" }.padding(start = 8.dp),
            contentAlignment = Alignment.CenterEnd,
        ) { ChangeNumber(fit.value, pointsUp(fit.value), Modifier.clearAndSetSemantics {}, t.label) }
        else if (scoring) SkeletonBlock(Modifier.padding(start = 8.dp).size(36.dp, 12.dp))
    }
    PixelDivider()
}

@Composable
private fun PickName(s: Species) = Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
    OneLineText(displayName(s), Modifier.weight(1f, fill = false).realName(displayName(s)), MaterialTheme.pokiType.cardTitle)
    s.types.forEach { TypeIcon(it, size = 16.dp, nameOnLongPress = false) }
}

/** A Pokémon the team has already: dimmed and not a button, with the rule under it in full strength (T12d). */
@Composable
private fun TakenRow(s: Species, line: String, last: Boolean) = Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { disabled() }) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).alpha(DIMMED), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        SpriteSlot(s.spriteId, s.types.firstOrNull() ?: "normal", Sprites.row, contentDescription = null)
        PickName(s)
    }
    Text(line, Modifier.padding(start = 50.dp, bottom = 4.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (!last) PixelDivider()
}

@Composable
private fun InfoText(text: String) = Text(text, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** What the order's numbers rest on, and where they come from. */
@Composable
private fun OrderSource(replacing: String?, order: PickSort, fits: Load<*>, sources: PickerSources, tournament: Load<TournamentOrder?>?, teams: TeamListFile?, regulation: String) = when (order) {
    // What the points mean is behind a "?"; only a failure says so in the list.
    PickSort.FITS -> if (fits is Load.Failed) InfoText("$UNAVAILABLE Sorted by number.") else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("How the points work", Modifier.weight(1f), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        HelpButton(HelpTopic("Fits my team", if (replacing == null) FITS_HELP else listOf("Points your team gains with it in the place of $replacing: what $replacing brings is taken off.") + FITS_HELP.drop(1)), boxed = false)
    }
    PickSort.NAME -> {}
    PickSort.USED, PickSort.RANK -> {
        UsedInfo(sources, regulation)
        (pickerUsedNote(sources) as? UsedNote.Live)?.let { LiveSourceBlock(it.lines) }
        Unit
    }
    else -> TournamentInfo(order, tournament!!, sources.doubles, teams, regulation)
}

/** One line on where the numbers come from; a tap opens the [note] under it. */
@Composable
private fun SourceNote(source: String, note: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = if (open) "Hide source details" else "Show source details") { open = !open },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(source, Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = muted)
        PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null, tint = muted)
    }
    if (open) InfoText(note)
}

private val FITS_HELP = listOf(
    "Points it adds to your team, with a typical set or your own from My Pokémon.",
    "Tap the points to see where they come from.",
    "Sorted by points. On a tie, well-played Pokémon and other ways to fill a need come first.",
    "\"Takes\": your team is weak to it and nobody else could switch in. \"Hits\": nobody else is super effective on it.",
    "\"!\" is what the Pokémon costs your team. A weakness nobody takes costs the most.",
)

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
            if (o.few) StatusBadge("Few teams", StatusTone.WARN)
            SourceNote(tournamentSource(teams), TEAM_LIST_SOURCE_NOTE)
        }
        load == Load.Failed -> InfoText("${order.label} can't be worked out right now. Sorted by number.")
        else -> InfoText("Counting tournament teams.")
    }
}

/** What to do about a list that is too short, after [fewPicksLine]; the button under it opens that page. */
private const val LIFT_BLOCKS = "Lift some blocks in Settings › Suggestions."
