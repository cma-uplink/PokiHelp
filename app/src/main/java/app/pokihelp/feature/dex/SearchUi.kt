package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.pixelClickable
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.QueryFilter
import app.pokihelp.core.domain.SearchStat
import app.pokihelp.core.domain.label
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.rankByName
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.rankWeight
import app.pokihelp.feature.meta.rememberBestUsage
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import java.io.IOException
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelIconButton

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
        "Sort changes the order: number, name, base stat total or Speed.",
        "Filters adds a type, a stat, a move or an ability, or shows only your Pokémon or favourites. What is on shows as chips under the search box; tap a chip to remove it.",
        "You can type filters too, like spe>100 or move:trick room.",
    ),
    "Speed at least 100, then Ability Intimidate: fast Pokémon that can have Intimidate. Typed: spe>=100 ability:intimidate",
)

/** A small sheet with a heading: the frame of each chip-bar picker. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheet(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) =
    // Fully open: the move and ability pickers raise the keyboard.
    PixelBottomSheet(onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
            content()
        }
    }

private val STATS = SearchStat.entries

/**
 * What this sheet's kind has on now, each with Remove, and Remove all for more than one: the way back to nothing set.
 * Removing keeps the sheet open, so another can still be added.
 */
@Composable
private fun OnNow(on: List<QueryFilter>, onRemove: (QueryFilter) -> Unit, onClear: () -> Unit) {
    if (on.isEmpty()) return
    Text("On now", style = MaterialTheme.pokiType.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
    on.forEach { f ->
        Row(Modifier.fillMaxWidth().heightIn(min = Dense.rowMin), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(f.label, Modifier.weight(1f), style = MaterialTheme.pokiType.bodyLarge)
            PixelIconButton(PixelIcons.cross, "Remove filter: ${f.label}", { onRemove(f) })
        }
        PixelDivider()
    }
    if (on.size > 1) PixelButton("Remove all", onClear, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.close)
}

/**
 * Stat filter: a slim stat row, at least / at most, and a number box with − and +. [onAdd] gets the token ("spe>=100").
 * [on]: the stat filters set now, listed first with Remove ([onRemove], [onClear] for all).
 */
@Composable
fun StatFilterSheet(
    onAdd: (String) -> Unit, onDismiss: () -> Unit,
    on: List<QueryFilter> = emptyList(), onRemove: (QueryFilter) -> Unit = {}, onClear: () -> Unit = {},
) = FilterSheet("Stat filter", onDismiss) {
    OnNow(on, onRemove, onClear)
    var stat by rememberSaveable { mutableStateOf(SearchStat.SPE) }
    var atLeast by rememberSaveable { mutableStateOf(true) }
    var text by rememberSaveable { mutableStateOf("100") }
    val bst = stat == SearchStat.BST
    val range = if (bst) 0..800 else 0..255
    val value = text.toIntOrNull()?.coerceIn(range)
    SegmentedControl(STATS.map { it.label }, STATS.indexOf(stat), { i ->
        // BST lives on a different scale, so switching to or from it resets the value.
        if ((STATS[i] == SearchStat.BST) != bst) text = if (STATS[i] == SearchStat.BST) "500" else "100"
        stat = STATS[i]
    })
    SegmentedControl(listOf("At least", "At most"), if (atLeast) 0 else 1, { atLeast = it == 0 })
    val step = if (bst) 10 else 5
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        PixelIconButton(PixelIcons.minus, "Lower ${stat.label}", { text = ((value ?: 0) - step).coerceIn(range).toString() }, enabled = (value ?: 0) > range.first)
        NumberBox(text, { t -> text = t.filter(Char::isDigit).take(3) }, "${stat.label} value", Modifier.width(88.dp)) {
            value?.let { onAdd(statToken(stat, atLeast, it)) }
        }
        PixelIconButton(PixelIcons.plus, "Raise ${stat.label}", { text = ((value ?: 0) + step).coerceIn(range).toString() }, enabled = (value ?: 0) < range.last)
    }
    PixelButton(
        if (value == null) "Type a number" else "Add filter",
        { value?.let { onAdd(statToken(stat, atLeast, it)) } }, Modifier.fillMaxWidth(), enabled = value != null, icon = PixelIcons.plus,
        spokenText = if (value == null) "Type a number" else "Add ${stat.label} ${if (atLeast) "at least" else "at most"} $value",
    )
}

/** "spe>=100": the token the search box understands. */
fun statToken(stat: SearchStat, atLeast: Boolean, value: Int): String = "${stat.token}${if (atLeast) ">=" else "<="}$value"

/** The app's stepped box, digits only, with the number keyboard. */
@Composable
private fun NumberBox(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, onDone: () -> Unit) {
    val c = MaterialTheme.colorScheme
    BasicTextField(
        value, onValueChange,
        modifier.heightIn(min = Dense.searchHeight).semantics { contentDescription = label }
            .pixelSurface(shape = PixelShapes.c4, fill = MaterialTheme.pokiColors.raisedFill),
        textStyle = MaterialTheme.pokiType.numberDense.copy(color = c.onSurface, textAlign = TextAlign.Center), singleLine = true,
        cursorBrush = SolidColor(c.onSurface), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        decorationBox = { inner -> Box(Modifier.padding(horizontal = 8.dp, vertical = 12.dp), contentAlignment = Alignment.Center) { inner() } },
    )
}

/** How many names the move and ability sheets list before anything is typed. */
private const val START_COUNT = 8

/** Ability (or move) ids most used across [f], most first; empty without real usage. */
fun popularIds(f: UsageFormat?, abilities: Boolean): List<String> {
    f ?: return emptyList()
    if (!f.rankOnly) return (if (abilities) f.abilityUsage else f.moveUsage).map { it.id }
    // Live data has no format-wide counts: each Pokémon's own shares, weighed by its rank.
    return f.pokemon.flatMap { m -> (if (abilities) m.abilities else m.moves).map { it.id to it.p * rankWeight(m.rank) } }
        .groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }.entries.sortedWith(compareBy({ -it.value }, { it.key })).map { it.key }
}

/**
 * What a name sheet lists before anything is typed: the [popular] ids that are in [options], else the first names A to Z.
 * Ids in [skip] (filters on already) are left out.
 */
internal fun nameFilterStart(options: List<Pair<String, String>>, popular: List<String>, skip: Set<String>, n: Int = START_COUNT): List<Pair<String, String>> {
    val byId = options.toMap()
    val used = popular.mapNotNull { id -> byId[id]?.let { id to it } }
    return (used.ifEmpty { options.sortedBy { it.second } }).filter { it.first !in skip }.take(n)
}

/** The current format's most used abilities or moves (see [popularIds]); empty until read and without real usage. */
@Composable
fun rememberPopularIds(data: GameData, abilities: Boolean): List<String> {
    val container = LocalAppContainer.current
    val format by container.preferences.format.collectAsStateWithLifecycle(null)
    // A passive list: live sets only when already cached, never a request.
    val best = rememberBestUsage(data, format?.let { it == BattleFormat.DOUBLES }, fetch = false)
    return remember(best, abilities) { popularIds(realUsage(best), abilities) }
}

/**
 * A move or ability filter: a search box (focused on open) and the best 6 matches; a tap adds "[key]:id". [options] are id to name.
 * Before anything is typed it lists the [popular] ones (most used first), or the first few A to Z without usage.
 * [on]: the filters of this kind set now, listed first with Remove ([onRemove], [onClear] for all).
 */
@Composable
fun NameFilterSheet(
    title: String, placeholder: String, options: List<Pair<String, String>>, key: String, onAdd: (String) -> Unit, onDismiss: () -> Unit,
    on: List<QueryFilter> = emptyList(), onRemove: (QueryFilter) -> Unit = {}, onClear: () -> Unit = {}, popular: List<String> = emptyList(),
) =
    FilterSheet(title, onDismiss) {
        OnNow(on, onRemove, onClear)
        var query by rememberSaveable { mutableStateOf("") }
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        PixelSearchBar(query, { query = it }, placeholder, onClear = { query = "" }, focusRequester = focus)
        val q = normalizeForSearch(query)
        val skip = remember(on) { on.mapNotNullTo(HashSet()) { (it as? QueryFilter.Learns)?.move?.id ?: (it as? QueryFilter.HasAbility)?.ability?.id } }
        val matches = remember(query, options, popular, skip) { if (q.isEmpty()) nameFilterStart(options, popular, skip) else rankByName(options, query, 6) { it.second } }
        if (q.isEmpty() && matches.isNotEmpty()) {
            Text(if (popular.any { id -> options.any { it.first == id } }) "Most used" else "A to Z", style = MaterialTheme.pokiType.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (q.isNotEmpty() && matches.isEmpty()) Text("No match. Check the spelling.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        matches.forEach { (id, name) ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = Dense.rowMin).pixelClickable(role = Role.Button, onClickLabel = "Add filter") { onAdd("$key:$id") },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                PixelIcon(PixelIcons.plus, null)
                Text(name, Modifier.weight(1f), style = MaterialTheme.pokiType.bodyLarge)
            }
            PixelDivider()
        }
    }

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
