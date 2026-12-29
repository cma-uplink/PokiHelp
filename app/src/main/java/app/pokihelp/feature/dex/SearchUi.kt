package app.pokihelp.feature.dex

import androidx.compose.foundation.layout.offset
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.NameCaptionRow
import app.pokihelp.core.designsystem.components.MoveRow
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.DigitsBox
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StepButton
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.QueryFilter
import app.pokihelp.core.domain.SearchStat
import app.pokihelp.core.domain.label
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.rankByName
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.ui.LocalAppContainer
import java.io.IOException
import kotlinx.coroutines.launch

/** Recent searches from Preferences; [add] and [clear] run on the composition's scope, and a failed write is dropped. */
class RecentSearchesState(val list: List<String>, val add: (String) -> Unit, val clear: () -> Unit)

@Composable
fun rememberRecentSearches(): RecentSearchesState {
    val prefs = LocalAppContainer.current.preferences
    val list by prefs.recentSearches.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    return RecentSearchesState(
        list,
        { q -> scope.launch { try { prefs.addRecentSearch(q) } catch (e: IOException) { } } },
        { scope.launch { try { prefs.clearRecentSearches() } catch (e: IOException) { } } },
    )
}

/** The example searches, each a known filter: the search page shows them as buttons and [SEARCH_HINT] as one line. */
val SEARCH_TIPS = listOf("type:fire", "speed>100", "move:protect", "ability:intimidate")

/** One-line syntax hint, shown with recent searches and in the filter sheet. */
val SEARCH_HINT = "Try: " + SEARCH_TIPS.joinToString(" ")

/** The tips as buttons: a tap searches for it. Each is a raised tile at least [LocalDenseTokens]' chip height, 48dp to hit. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchTipChips(onPick: (String) -> Unit, modifier: Modifier = Modifier) {
    val t = MaterialTheme.pokiType
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SEARCH_TIPS.forEach { tip ->
            PixelSurface(
                Modifier.asButton("Search for $tip") { onPick(tip) }, shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill,
                contentColor = MaterialTheme.colorScheme.onSurface, shadow = 2.dp, onClick = { onPick(tip) }, tileHeight = LocalDenseTokens.current.chipTile,
            ) {
                Text(tip, Modifier.align(Alignment.Center).padding(horizontal = 10.dp, vertical = 4.dp), style = t.numberDense)
            }
        }
    }
}

/** Filters found in the query as chips; tapping one removes its text. Unknown values get a warning icon and word. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchFilterChips(filters: List<QueryFilter>, onRemove: (QueryFilter) -> Unit, modifier: Modifier = Modifier) {
    if (filters.isEmpty()) return
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        LabelGroup(filters.map { it.label }) {
            filters.forEach { f ->
                val unknown = f is QueryFilter.Unknown
                PixelFilterChip(
                    f.label, false, { onRemove(f) }, Modifier.asButton("Remove filter: ${f.label}") { onRemove(f) },
                    leading = { if (unknown) StatusMark(app.pokihelp.core.designsystem.components.StatusTone.WARN) else PixelIcon(PixelIcons.close, null) }, // wave 3 item 7
                )
            }
        }
    }
}

/** A chip that acts (removes or opens) reads as a button, not a checkbox. */
fun Modifier.asButton(label: String, onClick: () -> Unit): Modifier = clearAndSetSemantics {
    contentDescription = label; role = Role.Button; onClick { onClick(); true }
}

/** Shown while the search field is focused and empty: the hint, then recent searches with Clear (one list, so not "Clear all"). */
@Composable
fun RecentSearches(recents: List<String>, onPick: (String) -> Unit, onClearAll: () -> Unit, modifier: Modifier = Modifier, showHint: Boolean = true) {
    val t = MaterialTheme.pokiType
    if (!showHint && recents.isEmpty()) return
    Column(modifier.fillMaxWidth()) {
        if (showHint) Text(SEARCH_HINT, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (recents.isEmpty()) return@Column
        Row(Modifier.fillMaxWidth().padding(top = if (showHint) Spacing.sm else 0.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Recent searches", Modifier.weight(1f).semantics { heading() }, style = t.cardTitle)
            PixelButton("Clear", onClearAll, style = PixelButtonStyle.Secondary, spokenText = "Clear recent searches")
        }
        recents.forEach { q ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = Dense.rowMin).pixelClickable(role = Role.Button, onClickLabel = "Search again") { onPick(q) },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                PixelIcon(PixelIcons.clock, null)
                Text(q, Modifier.weight(1f), style = t.bodyLarge)
            }
            PixelDivider()
        }
    }
}

/** The Dex's "?" sheet: how Sort, Filters and the typed filters work. */
val DEX_HELP = HelpTopic(
    "Dex filters",
    listOf(
        "Sort changes the order: number, name, a base stat, the total or usage. The column at the end of the rows shows the last value you sorted by; Shown value in the Sort pop-up picks another.",
        "Filters adds a type, a stat, a move or an ability, or shows only your Pokémon or favourites. With two types, a Pokémon has both. What is on shows as chips under the search box; tap a chip to remove it.",
        "Forms gives every Mega and other form its own row.",
        "You can type filters too, like spe>100 or move:trick room.",
    ),
    "Speed at least 100, then Ability Intimidate: fast Pokémon that can have Intimidate. Typed: spe>=100 ability:intimidate",
)

private val MOVES_HELP = HelpTopic(
    "Moves",
    listOf(
        "BP is the move's power, Acc its accuracy in percent and PP how often it can be used. A dash means it has none.",
        "Category, Type and Kind each open the filters. Picks of one part widen the list, picks of another part narrow it.",
        "Kind sorts moves by what they do, such as Priority, Spread or Speed control. A kind in grey has no move with the other filters on.",
        "Tap a move for its description and who learns it.",
    ),
    "Type Fire and Water, Kind Spread: every Fire or Water move that hits more than one Pokémon.",
)

private val ABILITIES_HELP = HelpTopic(
    "Abilities",
    listOf(
        "Holders is how many Pokémon in Champions can have the ability. Megas count on their own.",
        "Abilities that are not in Champions yet stand last and say so.",
        "Tap an ability for its description and its holders.",
    ),
)

private val ITEMS_HELP = HelpTopic(
    "Items",
    listOf(
        "Popular shows the $POPULAR_ITEMS most held items, the most held first. The other chips show one kind of item each; tap the chosen one again for every item.",
        "While you type a name, Popular does not count: the search looks through all items.",
        "Usage is the share of all sets that hold the item. Rank is its place, which is what live data gives. The source is named under the list.",
        "Tap an item for its description and the Pokémon that hold it most.",
    ),
)

/** What the "?" explains on each tab. */
internal fun dexHelp(tab: DexTab): HelpTopic = when (tab) {
    DexTab.POKEMON -> DEX_HELP
    DexTab.MOVES -> MOVES_HELP
    DexTab.ABILITIES -> ABILITIES_HELP
    DexTab.ITEMS -> ITEMS_HELP
}

/** The filters of one kind that are on, as chips a tap removes, over the pop-up that adds another. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnNow(on: List<QueryFilter>, onRemove: (QueryFilter) -> Unit) {
    if (on.isNotEmpty()) FlowRow(Modifier.fillMaxWidth().padding(bottom = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        on.forEach { f -> PixelFilterChip(shortFilterLabel(f), true, {}, maxLines = 1, spoken = "Remove filter: ${f.label}", onRemove = { onRemove(f) }) }
    }
}

/** The six stats in the game's order, as the stat pop-up shows them, three to a row. */
private val SIX_STATS = listOf(SearchStat.HP, SearchStat.ATK, SearchStat.DEF, SearchStat.SPA, SearchStat.SPD, SearchStat.SPE)
private val STAT_CHIPS = listOf("HP", "Atk", "Def", "SpA", "SpD", "Spe")

/** "Base Speed", "Base stat total": what the number is. */
internal fun statRowLabel(stat: SearchStat): String = if (stat == SearchStat.BST) "Base stat total" else "Base ${stat.label}"

/**
 * Stat filter: one of the six stats, at least or at most, and a number with − and + (hold to repeat). "Total" in the header filters by the
 * base stat total instead. [onAdd] gets the token ("spe>=100"). [on]: the stat filters set now, each removable ([onRemove]).
 */
@Composable
fun StatFilterSheet(onAdd: (String) -> Unit, onDismiss: () -> Unit, on: List<QueryFilter> = emptyList(), onRemove: (QueryFilter) -> Unit = {}) {
    var stat by rememberSaveable { mutableStateOf(SearchStat.SPE) }
    var atLeast by rememberSaveable { mutableStateOf(true) }
    var text by rememberSaveable { mutableStateOf("100") }
    val bst = stat == SearchStat.BST
    val range = if (bst) 0..800 else 1..255
    val value = text.toIntOrNull()?.coerceIn(range)
    // The total lives on a different scale, so switching to or from it resets the value.
    val total = { if (bst) { stat = SearchStat.SPE; text = "100" } else { stat = SearchStat.BST; text = "500" } }
    PickerDialog("Filter by stat", onDismiss, actions = { TextLink(if (bst) "One stat" else "Total", total, Modifier.padding(horizontal = 12.dp), spoken = if (bst) "Filter by one stat" else "Filter by base stat total") }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg)) {
            OnNow(on, onRemove)
            if (!bst) SegmentedControl(
                STAT_CHIPS, SIX_STATS.indexOf(stat), { stat = SIX_STATS[it] }, Modifier.padding(bottom = Spacing.sm), contentDescriptions = SIX_STATS.map { it.label }, rows = 2,
            )
            SegmentedControl(listOf("At least", "At most"), if (atLeast) 0 else 1, { atLeast = it == 0 })
            val step = if (bst) 10 else 5
            Row(
                Modifier.fillMaxWidth().padding(top = Spacing.sm, bottom = Rhythm.block), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Text(statRowLabel(stat), Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // The tiles are 40 in 48 targets: moved by the 4 between them, so the gaps read 12 and the last tile meets the row's end.
                StepButton(false, "Lower ${stat.label}", { text = ((value ?: 0) - step).coerceIn(range).toString() }, Modifier.offset(x = 4.dp), enabled = (value ?: 0) > range.first)
                DigitsBox(text, { text = it }, "${stat.label} value", Modifier.offset(x = 4.dp), onDone = { value?.let { onAdd(statToken(stat, atLeast, it)) } })
                StepButton(true, "Raise ${stat.label}", { text = ((value ?: 0) + step).coerceIn(range).toString() }, Modifier.offset(x = 4.dp), enabled = (value ?: 0) < range.last)
            }
            PixelButton(
                "Add filter", { value?.let { onAdd(statToken(stat, atLeast, it)) } }, Modifier.fillMaxWidth(), enabled = value != null,
                spokenText = if (value == null) "Add filter. Type a number" else "Add ${stat.label} ${if (atLeast) "at least" else "at most"} $value",
            )
        }
    }
}

/** "spe>=100": the token the search box understands. */
fun statToken(stat: SearchStat, atLeast: Boolean, value: Int): String = "${stat.token}${if (atLeast) ">=" else "<="}$value"

/** How many names the move and ability pop-ups list before anything is typed, and at most for a typed name. */
private const val START_COUNT = 20

/** Ability (or move) ids most used across [f], most first; empty without real usage. */
fun popularIds(f: UsageFormat?, abilities: Boolean): List<String> = when {
    f == null -> emptyList()
    !f.rankOnly -> (if (abilities) f.abilityUsage else f.moveUsage).map { it.id }
    else -> liveOrder(f) { if (abilities) it.abilities else it.moves }
}

/** One move or ability a filter pop-up can add: a move has its [type] and [category], an ability its [caption]; [share]: how much of all Pokémon run it (Smogon only); [place]: its place from 0 (live data only). */
data class NameOption(val id: String, val name: String, val type: String? = null, val category: String? = null, val caption: String? = null, val share: Double? = null, val place: Int? = null) {
    /** "31%" from Smogon, "#4" from live data, which has places only; null for one nobody runs. */
    val usageText: String? get() = share?.let(::shareText) ?: place?.let(::placeText)
}

/** Every move or ability of [data], with its share in [f], or with live data its place in [popular] ([popularIds]). */
fun nameOptions(data: GameData, group: FilterGroup, f: UsageFormat?, popular: List<String> = popularIds(f, group == FilterGroup.ABILITY)): List<NameOption> {
    val place = if (f?.rankOnly == true) popular.withIndex().associate { it.value to it.index } else emptyMap()
    val share = (if (group == FilterGroup.MOVE) f?.moveUsage else f?.abilityUsage).orEmpty().takeIf { place.isEmpty() }.orEmpty().associate { it.id to it.pct }
    return if (group == FilterGroup.MOVE) data.moves.map { NameOption(it.id, it.name, it.type, it.category, share = share[it.id], place = place[it.id]) }
    else data.abilities.map { NameOption(it.id, it.name, caption = shortDesc(it.desc), share = share[it.id], place = place[it.id]) }
}

/**
 * What a name pop-up lists before anything is typed: the [popular] ids that are in [options], else the first names A to Z.
 * Ids in [skip] (filters on already) are left out.
 */
internal fun nameFilterStart(options: List<NameOption>, popular: List<String>, skip: Set<String>, n: Int = START_COUNT): List<NameOption> {
    val byId = options.associateBy { it.id }
    val used = popular.mapNotNull { byId[it] }
    return (used.ifEmpty { options.sortedBy { it.name } }).filter { it.id !in skip }.take(n)
}

/** The usage the app shows for the current format, for shares and "Most used"; null until read and without real usage. */
@Composable
fun rememberShownUsage(data: GameData): UsageFormat? {
    val container = LocalAppContainer.current
    val format by container.preferences.format.collectAsStateWithLifecycle(null)
    // A passive list: live sets only when already cached, never a request.
    return realUsage(rememberBestUsage(data, format?.let { it == BattleFormat.DOUBLES }, fetch = false))
}

/**
 * A move or ability filter ([group]): a search field over the most used ones (A to Z without usage), which the best name matches replace.
 * A tap adds "move:id" and closes. [on]: the filters of this kind set now, each removable ([onRemove]). [usage] gives the order and, from
 * Smogon, the shares; live data gives places. [mostUsed]: [popularIds] when the caller has them already.
 */
@Composable
fun NameFilterSheet(
    group: FilterGroup, data: GameData, usage: UsageFormat?, onAdd: (String) -> Unit, onDismiss: () -> Unit, on: List<QueryFilter> = emptyList(), onRemove: (QueryFilter) -> Unit = {},
    mostUsed: List<String>? = null,
) = PickerDialog(if (group == FilterGroup.MOVE) "Filter by move" else "Filter by ability", onDismiss) {
    val popular = mostUsed ?: remember(usage, group) { popularIds(usage, abilities = group == FilterGroup.ABILITY) }
    val options = remember(data, group, usage, popular) { nameOptions(data, group, usage, popular) }
    var query by rememberSaveable { mutableStateOf("") }
    val typed = normalizeForSearch(query).isNotEmpty()
    val skip = remember(on) { on.mapNotNullTo(HashSet()) { (it as? QueryFilter.Learns)?.move?.id ?: (it as? QueryFilter.HasAbility)?.ability?.id } }
    val matches = remember(query, options, popular, skip) { if (!typed) nameFilterStart(options, popular, skip) else rankByName(options, query, START_COUNT) { it.name } }
    Column(Modifier.padding(horizontal = Spacing.lg)) {
        OnNow(on, onRemove)
        PixelSearchBar(query, { query = it }, if (group == FilterGroup.MOVE) "Search moves" else "Search abilities")
        if (!typed) SectionLabel(if (popular.isNotEmpty()) "Most used" else "A to Z", Modifier.padding(top = Rhythm.block))
    }
    LazyColumn(Modifier.weight(1f, fill = false), contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = if (typed) Spacing.sm else 0.dp, bottom = Spacing.lg)) {
        if (matches.isEmpty()) item(key = "none") {
            Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                Text("No results for “${query.trim()}”", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        itemsIndexed(matches, key = { _, o -> o.id }) { i, o ->
            val add = { onAdd("${if (group == FilterGroup.MOVE) "move" else "ability"}:${o.id}") }
            val last = i == matches.lastIndex
            if (o.type != null && o.category != null) Column {
                MoveRow(o.name, o.type, o.category, 0, null, 0, onClick = add, columns = 0, used = o.usageText, typeSize = DEX_TYPE_ICON)
                if (!last) PixelDivider()
            } else NameCaptionRow(o.name, o.caption, add, divider = !last, trailing = o.usageText?.let { { ShareText(it) } })
        }
    }
}

/** A share of sets or teams, or a place ("#4"), at the end of a row, in the value colour. */
@Composable
internal fun ShareText(text: String) =
    Text(text, if (text.startsWith("#")) Modifier.semantics { contentDescription = "Usage rank ${text.drop(1)}" } else Modifier, style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.SemiBold, color = MaterialTheme.pokiColors.value, maxLines = 1, softWrap = false)

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f)
@Composable
private fun SearchUiPreview() = PokiHelpTheme(darkTheme = false) {
    Surface {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SearchFilterChips(
                listOf(QueryFilter.StatCompare("spe>100", SearchStat.SPE, ">", 100), QueryFilter.Unknown("move:zzz", "move", "zzz")), {},
            )
            RecentSearches(listOf("garchomp", "type:fire speed>100"), {}, {})
        }
    }
}
