package app.pokihelp.feature.dex

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.DashedDivider
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.QueryFilter
import app.pokihelp.core.domain.SearchStat
import app.pokihelp.core.domain.label
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.rankByName
import app.pokihelp.feature.calc.Stepper
import app.pokihelp.ui.LocalAppContainer
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import java.io.IOException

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

/** One-line syntax hint, shown with recent searches and in the filter sheet. */
const val SEARCH_HINT = "Try: type:fire speed>100 move:protect ability:intimidate"

/** Filters found in the query as chips; tapping one removes its text. Unknown values get a warning icon and word. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchFilterChips(filters: List<QueryFilter>, onRemove: (QueryFilter) -> Unit, modifier: Modifier = Modifier) {
    if (filters.isEmpty()) return
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        filters.forEach { f ->
            val unknown = f is QueryFilter.Unknown
            PixelFilterChip(
                f.label, false, { onRemove(f) }, Modifier.asButton("Remove filter: ${f.label}") { onRemove(f) },
                leading = { PixelIcon(if (unknown) PixelIcons.warn else PixelIcons.cross, null) },
            )
        }
    }
}

/** A chip that acts (removes or opens) reads as a button, not a checkbox. */
fun Modifier.asButton(label: String, onClick: () -> Unit): Modifier = clearAndSetSemantics {
    contentDescription = label; role = Role.Button; onClick { onClick(); true }
}

/** Shown while the search field is focused and empty: the hint, then recent searches with Clear all. */
@Composable
fun RecentSearches(recents: List<String>, onPick: (String) -> Unit, onClearAll: () -> Unit, modifier: Modifier = Modifier) {
    val t = MaterialTheme.pokiType
    Column(modifier.fillMaxWidth()) {
        Text(SEARCH_HINT, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (recents.isEmpty()) return@Column
        Row(Modifier.fillMaxWidth().padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text("Recent searches", Modifier.weight(1f).semantics { heading() }, style = t.cardTitle)
            PixelButton("Clear all", onClearAll, style = PixelButtonStyle.Secondary)
        }
        recents.forEach { q ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = Dense.rowMin).clickable(role = Role.Button, onClickLabel = "Search again") { onPick(q) },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                PixelIcon(PixelIcons.clock, null)
                Text(q, Modifier.weight(1f), style = t.bodyLarge)
            }
            DashedDivider()
        }
    }
}

/** Builds filter tokens for people who do not know the syntax; [onAdd] gets the token text. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchFilterSheet(data: GameData, onAdd: (String) -> Unit, onDismiss: () -> Unit) {
    PixelBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text("Add a filter", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
            Text("You can also type filters in the search box. $SEARCH_HINT", style = MaterialTheme.pokiType.body)
            StatFilter(onAdd)
            val moves = remember(data) { data.moves.map { it.id to it.name } }
            val abilities = remember(data) { data.abilities.map { it.id to it.name } }
            NamePicker("Learns a move", "Move name", moves, onAdd, "move")
            NamePicker("Has an ability", "Ability name", abilities, onAdd, "ability")
        }
    }
}

@Composable
private fun SectionTitle(text: String) =
    Text(text, Modifier.padding(top = Spacing.md).semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)

private val STATS = SearchStat.entries

@Composable
private fun StatFilter(onAdd: (String) -> Unit) {
    var stat by rememberSaveable { mutableStateOf(SearchStat.SPE) }
    var atLeast by rememberSaveable { mutableStateOf(true) }
    var value by rememberSaveable { mutableIntStateOf(100) }
    val bst = stat == SearchStat.BST
    SectionTitle("Stat")
    SegmentedControl(STATS.map { it.label }, STATS.indexOf(stat), { i ->
        // BST lives on a different scale, so switching to or from it resets the value.
        if ((STATS[i] == SearchStat.BST) != bst) value = if (STATS[i] == SearchStat.BST) 500 else 100
        stat = STATS[i]
    })
    SegmentedControl(listOf("At least", "At most"), if (atLeast) 0 else 1, { atLeast = it == 0 })
    val step = if (bst) 10 else 5
    val range = if (bst) 0..800 else 0..255
    Stepper(stat.label, value, { value = (value + it * step).coerceIn(range) }, range, signed = false)
    // Common cut-offs in one tap; the stepper fine-tunes.
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        (if (bst) listOf(500, 550, 600) else listOf(80, 100, 120)).forEach { v ->
            PixelFilterChip(v.toString(), value == v, { value = v }, Modifier.semantics { contentDescription = "Set ${stat.label} to $v" })
        }
    }
    PixelButton(
        "Add ${stat.label} ${if (atLeast) "≥" else "≤"} $value",
        { onAdd("${stat.token}${if (atLeast) ">=" else "<="}$value") }, Modifier.fillMaxWidth(),
    )
}

/** A small search over [options] (id to name); the best 4 matches are rows that add "[key]:id". */
@Composable
private fun NamePicker(title: String, placeholder: String, options: List<Pair<String, String>>, onAdd: (String) -> Unit, key: String) {
    var query by rememberSaveable { mutableStateOf("") }
    SectionTitle(title)
    PixelSearchBar(query, { query = it }, placeholder, onClear = { query = "" })
    val q = normalizeForSearch(query)
    val matches = remember(q, options) { if (q.isEmpty()) emptyList() else rankByName(options, q, 4) { it.second } }
    matches.forEach { (id, name) ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = Dense.rowMin).clickable(role = Role.Button, onClickLabel = "Add filter") { onAdd("$key:$id") },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            PixelIcon(PixelIcons.plus, null)
            Text(name, Modifier.weight(1f), style = MaterialTheme.pokiType.bodyLarge)
        }
        DashedDivider()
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
