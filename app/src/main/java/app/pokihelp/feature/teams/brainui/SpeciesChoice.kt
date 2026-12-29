package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.RankedPokemonRow
import app.pokihelp.core.designsystem.components.TypePickerSheet
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.data.ownedKey
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.filterRoster
import app.pokihelp.feature.meta.bestShortSource
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.feature.meta.usageRows
import app.pokihelp.feature.pro.percentText
import app.pokihelp.ui.LocalAppContainer

/** One Pokémon to choose: its place and share in the usage list, both null when no source ranks it; [share] is null for live ranks too. */
internal data class ChoiceRow(val species: Species, val name: String, val rank: Int?, val share: Double?)

/** Every Pokémon the calc knows, the used ones first in their usage order, then the rest as the other pickers list them. Live data only ranks. */
internal fun choiceRows(data: GameData, usage: BestUsage?): List<ChoiceRow> {
    val roster = calcRoster(data)
    val legal = roster.mapTo(HashSet()) { it.id }
    val used = usage?.format?.let { usageRows(it, data) }.orEmpty().filter { it.id in legal }.distinctBy { it.id }
        .map { ChoiceRow(it.species, it.name, it.mon.rank, if (it.rankOnly || usage?.live == true) null else it.mon.usage) }
    val seen = used.mapTo(HashSet()) { it.species.id }
    return used + roster.filter { it.id !in seen }.map { ChoiceRow(it, displayName(it), null, null) }
}

/** [rows] that match [query] by the shared search and have every one of [types]; the order stays. */
internal fun filterChoices(rows: List<ChoiceRow>, query: String, types: Set<String>): List<ChoiceRow> {
    val typed = if (types.isEmpty()) rows else rows.filter { it.species.types.containsAll(types) }
    if (query.isBlank()) return typed
    val byId = typed.associateBy { it.species.id }
    return filterRoster(typed.map { it.species }, query).mapNotNull { byId[it.id] }
}

/** The mark of a Pokémon on the Don't suggest list in a list to choose from, the same words as in the team's picker. */
internal const val ON_DONT_SUGGEST = "On your Don't suggest list"

/** The Pokémon on the Don't suggest list that [brain] works with. */
internal fun blockedPokemon(brain: TeamBrain?): Set<String> = (brain as? DefaultTeamBrain)?.bans?.pokemon.orEmpty()

/** A Mega is on the list with the Pokémon that holds its stone. */
internal fun isBlocked(species: Species, blocked: Set<String>): Boolean = species.id in blocked || ownedKey(species) in blocked

/** The usage the app itself ranks by, for the format in Settings. */
@Composable
internal fun appUsage(data: GameData): BestUsage? {
    val format by LocalAppContainer.current.preferences.format.collectAsStateWithLifecycle(null)
    return rememberBestUsage(data, format?.let { it == BattleFormat.DOUBLES })
}

/** Choose one Pokémon: search, a type filter and the usage ranking. [side] is the room beside it; [top] scrolls with the list. A Pokémon in [blocked] can be chosen, and its row says it is on the Don't suggest list. */
@Composable
internal fun SpeciesChoice(data: GameData, usage: BestUsage?, onPick: (String) -> Unit, modifier: Modifier = Modifier, side: Dp = 16.dp, blocked: Set<String> = emptySet(), top: (@Composable () -> Unit)? = null) {
    var query by rememberSaveable { mutableStateOf("") }
    var typeNames by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var typing by rememberSaveable { mutableStateOf(false) }
    val rows = remember(data, usage) { choiceRows(data, usage) }
    val shown = remember(rows, query, typeNames) { filterChoices(rows, query, typeNames.toSet()) }
    LazyColumn(modifier.fillMaxWidth().hideKeyboardOnDrag(), contentPadding = PaddingValues(start = side, end = side, bottom = Spacing.md)) {
        item(key = "search") {
            top?.invoke()
            Row(Modifier.tourSpot(TourSpot.BuilderSearch).fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                PixelSearchBar(query, { query = it }, "Search Pokémon", Modifier.weight(1f))
                PixelButton(
                    if (typeNames.isEmpty()) "Filters" else "Filters ${typeNames.size}", { typing = true }, Modifier.heightIn(min = 48.dp), style = PixelButtonStyle.Secondary,
                    size = PixelButtonSize.Compact, opensList = true, pad = 10.dp, maxLines = 1,
                    spokenText = if (typeNames.isEmpty()) "Filter by type" else "Filter by type, ${typeNames.joinToString(" and ")}",
                )
            }
            // A share stands only beside the name of its source.
            if (usage != null && !usage.live) bestShortSource(usage)?.let {
                Text("Usage: $it", Modifier.padding(vertical = 4.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(shown, key = { it.species.id }) { r ->
            val note = ON_DONT_SUGGEST.takeIf { isBlocked(r.species, blocked) }
            RankedPokemonRow(
                r.rank, r.name, r.species.types, r.species.spriteId, listOfNotNull(r.rank?.let { "Rank $it" }, r.name, r.share?.let { percentText(it) }, note).joinToString(", "),
                { onPick(r.species.id) }, caption = note, arrow = false, clickLabel = "Choose ${r.name}",
                value = r.share?.let { { Text(percentText(it), style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.pokiColors.value, maxLines = 1, softWrap = false) } },
            )
            PixelDivider()
        }
        if (shown.isEmpty()) item(key = "none") {
            Text("No Pokémon matches.", Modifier.padding(vertical = Spacing.lg), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (typing) TypePickerSheet(typeNames.toSet(), 2) { typeNames = it.toList(); typing = false }
}
