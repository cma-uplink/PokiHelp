package app.pokihelp.feature.speed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.FilterSwitchRow
import app.pokihelp.core.designsystem.components.FilterValueRow
import app.pokihelp.core.designsystem.components.FoldRow
import app.pokihelp.core.designsystem.components.OptionsDialog
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PixelStepper
import app.pokihelp.core.designsystem.components.RankedDexRow
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SelectValue
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.filterRoster
import app.pokihelp.feature.dex.realUsage
import app.pokihelp.feature.meta.BestSourceLine
import app.pokihelp.feature.meta.usageValueText
import app.pokihelp.feature.teams.NatureSheet
import app.pokihelp.feature.teams.page.NatureChange
import app.pokihelp.feature.teams.teamLabel

internal val StatKind.spoken get() = when (this) {
    StatKind.HP -> "HP"; StatKind.ATK -> "Attack"; StatKind.DEF -> "Defense"; StatKind.SPA -> "Special Attack"
    StatKind.SPD -> "Special Defense"; StatKind.SPE -> "Speed"; StatKind.BST -> "Base stat total"
}

/** The stat of the table, and under it what else turns or narrows the table: the order and the types. */
@Composable
internal fun StatDialog(i: SpeedInputs, actions: SpeedActions, onTypes: () -> Unit, onDismiss: () -> Unit) = OptionsDialog(
    "Rank by", StatKind.entries.map { k -> FilterOption(k.spoken, i.kind == k, { actions.onKind(k); onDismiss() }) }, single = true, onDismiss,
    below = {
        Column {
            // Trick Room sets the order itself.
            if (!(i.kind == StatKind.SPE && i.trickRoom)) FilterSwitchRow("Lowest first", i.lowestFirst, actions::onLowestFirst)
            if (!i.teamMode) FilterValueRow("Types", i.types.joinToString().ifEmpty { null }, onTypes, types = i.types.toList())
        }
    },
)

/** Everything that changes the whole table. */
@Composable
internal fun ModifiersSheet(state: SpeedUiState, actions: SpeedActions, onDismiss: () -> Unit) = PixelBottomSheet(
    onDismiss, title = "Modifiers",
    titleAction = if (modifierSummary(state.inputs) == "None") null else ({ TextLink("Clear", actions::onClearModifiers, spoken = "Clear the modifiers", pad = 8.dp) }),
) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl)) { ModifierControls(state.inputs, actions) }
}

/** The field, Choice Scarf, paralysis and the Speed stage for every row; Trick Room and one side's Tailwind behind "More". */
@Composable
internal fun ColumnScope.ModifierControls(i: SpeedInputs, actions: SpeedActions) {
    var field by rememberSaveable { mutableStateOf(false) }
    var more by rememberSaveable { mutableStateOf(false) }
    val on = fieldOptions(i, actions)
    SelectRow("Field", fieldText(i), { field = true })
    Spacer(Modifier.height(Spacing.xs))
    OwnModifierRows(i.everyone, actions::onEveryone)
    PixelDivider()
    FoldRow("More", more) { more = !more }
    if (more) {
        FilterSwitchRow("Trick Room", i.trickRoom, actions::onTrickRoom)
        if (i.teamMode) {
            FilterSwitchRow("My Tailwind", i.myTailwind, actions::onMyTailwind)
            FilterSwitchRow("Their Tailwind", i.tailwind, actions::onTailwind)
        }
    }
    if (field) OptionsDialog("Field", on, single = false, { field = false })
}

/** Tailwind, one weather and Electric Terrain; Tailwind counts for both sides here. */
internal fun fieldOptions(i: SpeedInputs, actions: SpeedActions): List<FilterOption> {
    val tail = i.tailwind && (!i.teamMode || i.myTailwind)
    return listOf(FilterOption("Tailwind", tail, { actions.onTailwind(!tail); if (i.teamMode) actions.onMyTailwind(!tail) })) +
        listOf(Weather.RAIN, Weather.SUN, Weather.SAND, Weather.SNOW).map { w -> FilterOption(weatherLabel(w), i.weather == w, { actions.onWeather(if (i.weather == w) Weather.NONE else w) }) } +
        FilterOption("Electric Terrain", i.electric, { actions.onElectric(!i.electric) })
}

/** What the Field row says: the options that are on, and one side's Tailwind by its side. */
internal fun fieldText(i: SpeedInputs): String {
    val sides = if (!i.teamMode || i.myTailwind == i.tailwind) emptyList() else listOf(if (i.myTailwind) "My Tailwind" else "Their Tailwind")
    return (sides + fieldOptions(i, object : SpeedActions {}).filter { it.selected }.map { it.label }).joinToString().ifEmpty { "None" }
}

/** Choice Scarf, paralysis and a stage, for everyone or for the pinned Pokémon alone. */
@Composable
private fun OwnModifierRows(m: SpeedMods, onChange: (SpeedMods) -> Unit) = Column {
    FilterSwitchRow("Choice Scarf", m.scarf, { onChange(m.copy(scarf = it)) })
    PixelDivider()
    FilterSwitchRow("Paralysis", m.paralyzed, { onChange(m.copy(paralyzed = it)) })
    PixelDivider()
    PixelStepper("Speed stage", m.stage, { onChange(m.copy(stage = (m.stage + it).coerceIn(-6, 6))) })
}

/** The pinned Pokémon's nature and Stat Points, with its value counting along. */
@Composable
internal fun AdjustSheet(state: SpeedUiState, actions: SpeedActions, onDismiss: () -> Unit) {
    val pin = state.pinned ?: return
    PixelBottomSheet(onDismiss, title = "Adjust ${displayName(pin)}") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl)) {
            AdjustControls(state, actions)
            PixelButton("Done", onDismiss, Modifier.fillMaxWidth().padding(top = Spacing.md))
        }
    }
}

/** Nature, Stat Points and the value; its own modifiers and how it does against the top 50 behind "Only this Pokémon". */
@Composable
internal fun ColumnScope.AdjustControls(state: SpeedUiState, actions: SpeedActions) {
    val i = state.inputs
    val pin = i.pin ?: return
    val species = state.pinned ?: return
    val t = MaterialTheme.pokiType
    var natures by rememberSaveable { mutableStateOf(false) }
    var own by rememberSaveable { mutableStateOf(false) }
    val nature = shownNature(pin, species, i.kind)
    if (i.kind.hasNature) SelectRow("Nature", { natures = true }) { colour ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SelectValue(nature.displayName, colour, Modifier.weight(1f, fill = false))
            NatureChange(nature, t.body)
        }
    }
    if (i.kind != StatKind.BST) SpSlider(i.kind.label, pin.spFor(i.kind), actions::onPinSp)
    PixelDivider()
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
        Text(i.kind.spoken, Modifier.weight(1f), style = t.body)
        Text("${state.pinnedValue}", style = t.numberMid)
    }
    if (i.kind == StatKind.SPE) {
        PixelDivider()
        FoldRow("Only ${displayName(species)}", own) { own = !own }
        if (own) {
            OwnModifierRows(pin.mods, actions::onPinMods)
            val meta = state.meta
            val usage = state.usage
            if (meta != null && usage != null && tierCreditShown(meta, usage)) {
                Text(metaSpeedText(meta, i.trickRoom), Modifier.padding(top = Spacing.sm), style = t.body)
                BestSourceLine(usage)
            }
        }
    }
    if (natures) NatureSheet(nature, { actions.onPinNature(it); natures = false }, { natures = false })
}

/** How many team members the chooser shows before "Show more". */
private const val TEAM_PICKS = 3

/**
 * Who to compare: the members of the player's teams with their own spreads, then every Pokémon, the most used first. [foe]: the player's
 * team is measured, so the list also has the row that changes the foe's spread.
 */
@Composable
internal fun ChoosePokemon(state: SpeedUiState, megaTypes: Map<String, List<String>>, data: GameData, actions: SpeedActions, onSpread: (() -> Unit)?, onDismiss: () -> Unit) {
    val i = state.inputs
    var query by rememberSaveable { mutableStateOf("") }
    var all by rememberSaveable { mutableStateOf(false) }
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val picks = remember(data, state.teams, i.kind) { teamPicks(data, state.teams, i.kind) }
    val usage = remember(state.usage) { realUsage(state.usage) }
    val ranked = remember(state.roster, usage) { byUsage(state.roster, usage) }
    val shown = remember(ranked, state.roster, query) { if (query.isBlank()) ranked else filterRoster(state.roster, query).map { s -> s to ranked.firstOrNull { it.first.id == s.id }?.second } }
    PickerDialog("Choose Pokémon", onDismiss) {
        PixelSearchBar(query, { query = it }, "Search ${state.roster.size} Pokémon", Modifier.padding(horizontal = Spacing.lg))
        LazyColumn(Modifier.fillMaxWidth().hideKeyboardOnDrag(), contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.sm)) {
            if (query.isBlank()) {
                if (onSpread != null && state.pinned != null) item(key = "spread") {
                    SelectRow("Spread", pinConfigParts(i.kind, i.pin ?: PinConfig(state.pinned.id)).joinToString(" · "), onSpread, Modifier.padding(top = Spacing.sm))
                }
                if (picks.isNotEmpty()) {
                    item(key = "teams") { SectionLabel("From your teams", Modifier.padding(top = Spacing.md)) }
                    val some = if (all) picks else picks.take(TEAM_PICKS)
                    items(some, key = { "team:${it.species.id}:${it.value}" }) { p ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp).pixelClickable(role = Role.Button) { actions.onPinAs(p.pin); onDismiss() }.rowLine(MaterialTheme.colorScheme.outlineVariant)
                                .semantics(mergeDescendants = true) {}.padding(top = 7.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SpriteSlot(p.species.spriteId, p.species.types.first(), Dense.listSprite, contentDescription = null, shiny = p.slot.shiny, itemId = p.slot.item, itemMegaTypes = p.slot.item?.let(megaTypes::get))
                            Column(Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(displayName(p.species), Modifier.weight(1f), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(teamLabel(p.team), Modifier.widthIn(max = 140.dp), style = t.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text("${p.value} ${i.kind.spoken}", style = t.caption, color = soft)
                            }
                        }
                    }
                    if (picks.size > TEAM_PICKS) item(key = "more") { FoldRow(if (all) "Show less" else "Show more", all) { all = !all } }
                }
            }
            // The numbers beside the names come from this source, also while searching.
            item(key = "all") {
                SectionLabel("All Pokémon", Modifier.padding(top = Spacing.md)) { usageTag(state.usage)?.takeIf { usage != null }?.let { Text(it, style = t.caption, color = soft) } }
            }
            items(shown, key = { it.first.id }) { (s, mon) ->
                // The live ladder gives places only, and the place already stands before the name.
                val share = mon?.takeIf { usage?.rankOnly == false }?.let { usageValueText(it, rankOnly = false) }
                RankedDexRow(mon?.rank, displayName(s), s.types, s.spriteId, share, share = true) { actions.onPin(s.id); onDismiss() }
            }
            state.usage?.takeIf { usage != null && query.isBlank() }?.let { item(key = "source") { BestSourceLine(it, Modifier.padding(top = Spacing.sm)) } }
        }
    }
}

/** [roster] with its place in [usage]: the most used first, then the rest as they stand. */
internal fun byUsage(roster: List<Species>, usage: UsageFormat?): List<Pair<Species, UsageMon?>> {
    val byId = usage?.pokemon.orEmpty().associateBy { it.id }
    val (used, rest) = roster.map { it to byId[it.id] }.partition { it.second != null }
    return used.sortedBy { it.second!!.rank } + rest
}
