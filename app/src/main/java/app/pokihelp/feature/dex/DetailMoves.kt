package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.components.PickLine
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.MiniTag
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.Glyphs
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import androidx.compose.runtime.saveable.rememberSaveable

import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.Spacing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.pokihelp.core.designsystem.components.SectionLabel
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.NumberStyle
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.MoveListHeader
import app.pokihelp.core.designsystem.components.MoveRow
import app.pokihelp.core.designsystem.components.NameCaptionRow
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import androidx.compose.ui.semantics.Role
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.components.SpriteDisc
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.components.MoveCategoryTile
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.feature.pro.SourceLine

/** The filters that are on: each picked type, category and kind, and Common. */
internal fun moveFilterCount(state: DetailUiState): Int = state.inputs.run { moveTypes.size + categories.size + kinds.size + if (commonOnly) 1 else 0 }

/** Moves tab rows inside the detail LazyColumn: the Dex moves list (Q77), in full. Empty learnsets (Mega Zygarde, Mega Zeraora) get an empty state. */
internal fun LazyListScope.movesTab(state: DetailUiState, actions: DetailActions, tabItem: Modifier = Modifier, onOpen: (String) -> Unit) {
    if (state.moves.isEmpty()) {
        item {
            val upcoming = state.species.isUpcoming
            SideInsets(tabItem) { EmptyState(
                BittoPose.Sleeping,
                if (upcoming) "Moves not announced yet" else "No moves in the data",
                if (upcoming) "${state.name}'s moves haven't been announced. They'll appear here after a data update."
                else "The game data lists no moves for ${state.name}.",
            ) }
        }
        return
    }
    item(contentType = "moveFilters") { SideInsets(tabItem) { MoveFilters(state, actions) } }
    if (state.shownMoves.isEmpty()) item(contentType = "empty") { SideInsets(tabItem) { NoMovesMatch(state, actions) } }
    else item(contentType = "moveHeads") { SideInsets(tabItem) { MoveHeads(Modifier.padding(horizontal = detailPad())) } }
    items(state.shownMoves, key = { it.id }, contentType = { "move" }) { m ->
        SideInsets(tabItem) {
            Column(Modifier.padding(horizontal = detailPad())) {
                // B13: a move its usage sets carry most gets a "Common" tag under its name, inside the row (owner rule: no extra line).
                MoveRow(
                    m.name, m.type, m.category, m.power, m.accuracy, m.pp, Modifier.heightIn(min = 51.dp), onClick = { onOpen(m.id) }, typeSize = 32.dp,
                    under = if (m.id in state.commonMoves) ({ MiniTag("Common", Modifier.semantics { contentDescription = "Common in its sets" }, dense = true) }) else null,
                )
                PixelDivider()
            }
        }
    }
    // A4: the "Common" tags come from usage numbers: their source, once, at the bottom of the tab.
    val usage = state.usage
    if (state.commonMoves.isNotEmpty() && usage != null) item(contentType = "movesSource") {
        SideInsets(tabItem) { SourceLine(usage.label, usage.source, usage.url, Modifier.padding(start = detailPad(), end = detailPad(), top = 12.dp)) }
    }
}

/** No move is left: what hides them, and "Clear filters", which keeps the search text. */
@Composable
private fun NoMovesMatch(state: DetailUiState, actions: DetailActions) {
    val n = moveFilterCount(state)
    EmptyState(BittoPose.NoResults, "No moves match", filtersOnText(n) ?: "Check the spelling or clear the search.") {
        if (n > 0) PixelButton("Clear filters", actions::onClearMoveFilters, style = PixelButtonStyle.Secondary)
    }
}

/** A3: the Moves list's column heads: "Key ?" at the start opens what the badges, the tag and the columns mean; BP / Acc / PP over the numbers. */
@Composable
internal fun MoveHeads(modifier: Modifier = Modifier) {
    var legend by rememberSaveable { mutableStateOf(false) }
    val t = MaterialTheme.pokiType.caption
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Row(modifier.fillMaxWidth().zIndex(1f).drawnHeight(24.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Show the key") { legend = true }.clearAndSetSemantics { contentDescription = "Key"; role = Role.Button },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("Key", style = t, color = ink)
            PixelGlyph(Glyphs.help, 11.dp, tint = ink)
        }
        MoveListHeader(Modifier.width(IntrinsicSize.Max))
    }
    if (legend) PixelBottomSheet({ legend = false }, title = "Key") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CATEGORY_KEY.forEach { (cat, what) -> KeyLine(cat, what) { MoveCategoryTile(cat) } }
            MOVE_KEY.forEach { (name, what) -> KeyLine(name, what, null) }
        }
    }
}

@Composable
private fun KeyLine(name: String, what: String, picture: (@Composable () -> Unit)?) = Row(
    Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    Box(Modifier.widthIn(min = 32.dp)) { if (picture != null) picture() }
    Column(Modifier.weight(1f)) {
        Text(name, style = MaterialTheme.pokiType.cardTitle)
        Text(what, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The category key's lines, in badge order. */
internal val CATEGORY_KEY = listOf(
    "Physical" to "Sword. Hits with Attack against Defense.",
    "Special" to "Wizard's hat. Hits with Sp. Atk against Sp. Def.",
    "Status" to "Scroll. No damage: boosts, field effects and the like.",
)

/** The rest of the key: the tag and the columns. */
internal val MOVE_KEY = listOf(
    "Common" to "One of the $COMMON_MOVES moves its sets carry most.",
    "BP" to "Base power. A dash: no fixed damage.",
    "Acc" to "Accuracy in percent. A dash: never misses.",
    "PP" to "How often it can be used.",
)

internal fun moveSortText(sort: MoveSort): String = "Sort: ${sort.label}"

/** The chips under the controls, one for each filter that is on. */
internal fun moveChips(i: DetailInputs, actions: DetailActions): List<ActiveChip> =
    i.moveTypes.map { t -> ActiveChip(t, "$t filter. Remove", type = t) { actions.onMoveTypes(i.moveTypes - t) } } +
        listOf("Physical", "Special", "Status").filter { it in i.categories }.map { c -> ActiveChip(c, "$c filter. Remove", category = c) { actions.onMoveCategory(c) } } +
        MoveKind.entries.filter { it in i.kinds }.map { k -> ActiveChip(k.label, "${k.label} filter. Remove") { actions.onMoveKind(k) } } +
        listOfNotNull(if (i.commonOnly) ActiveChip("Common", "Common filter. Remove", remove = actions::onCommonOnly) else null)

/** The search, then Filters and Sort side by side, then what is on as one line of removable chips; the Dex's filter sheet and its Sort pop-up. */
@Composable
private fun MoveFilters(state: DetailUiState, actions: DetailActions) {
    var filtering by rememberSaveable { mutableStateOf(false) }
    var sorting by rememberSaveable { mutableStateOf(false) }
    val i = state.inputs
    val n = moveFilterCount(state)
    Column(Modifier.fillMaxWidth().padding(start = detailPad(), end = detailPad(), top = 12.dp)) {
        PixelSearchBar(i.moveQuery, actions::onMoveQuery, "Search moves", Modifier.fillMaxWidth())
        ButtonPair(Modifier) { m ->
            PixelFilterChip(
                dexFiltersText(n), n > 0, { filtering = true }, m, role = Role.Button, maxLines = 1, spoken = if (n == 0) "Filters. Add a filter" else "Filters, $n on",
                leading = { PixelGlyph(Glyphs.sliders) },
            )
            PixelFilterChip(moveSortText(i.moveSort), false, { sorting = true }, m, opensList = true, role = Role.Button, maxLines = 1, spoken = "Sort by ${i.moveSort.spoken}. Change")
        }
        DexActiveChips(moveChips(i, actions), { filtering = true })
    }
    if (filtering) MoveFilterSheet(
        DexFilters(DexTab.MOVES, moveTypes = i.moveTypes, categories = i.categories, kinds = i.kinds), null, state.kindChips.map { it.first }, state.shownMoves.size,
        actions::onMoveTypes, actions::onMoveCategory, actions::onMoveKind, actions::onClearMoveFilters,
        common = if (state.commonMoves.isEmpty()) null else i.commonOnly, onCommon = actions::onCommonOnly,
    ) { filtering = false }
    if (sorting) PickerDialog("Sort", { sorting = false }) {
        Column(Modifier.selectableGroup().padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
            MoveSort.entries.forEach { o -> PickLine(o.label, o == i.moveSort, { actions.onMoveSort(o); sorting = false }, Modifier.fillMaxWidth()) }
        }
    }
}

/**
 * The Ability section of the Stats tab: each Mega's own ability first with its tag, then the abilities the Pokémon can have (equal choices,
 * so none is marked). One line says what it does; the row opens its page. Nothing when the data has none.
 */
@Composable
internal fun AbilityRows(rows: List<AbilityRow>, megaNotes: List<MegaNote>, onOpen: (String) -> Unit) {
    if (rows.isEmpty() && megaNotes.isEmpty()) return
    SectionLabel("Ability", Modifier.padding(top = Spacing.lg))
    megaNotes.forEach { n -> AbilityLine(n.ability.id, n.ability.name, n.ability.desc, n.tag, onOpen) }
    rows.forEach { AbilityLine(it.id, it.name, it.desc, null, onOpen) }
}

@Composable
private fun AbilityLine(id: String, name: String, desc: String, tag: String?, onOpen: (String) -> Unit) = NameCaptionRow(name, desc, { onOpen(id) }, arrow = true, tag = tag)

@Composable
internal fun InfoCallout(text: String) {
    Surface(
        Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        // Wave 3 item 7: a note is neutral, so no glyph (the blue info circle is not in the status set).
        Text(text, Modifier.padding(12.dp), style = MaterialTheme.pokiType.body)
    }
}

@Composable
private fun SheetKicker(text: String) =
    Text(text, style = MaterialTheme.pokiType.label, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun Description(desc: String) {
    // Descriptions come from the bundled data; a blank one gets the fallback, never hand-written text.
    if (desc.isNotBlank()) Text(desc, style = MaterialTheme.pokiType.bodyLarge)
    else Text("No description in the game data yet.", style = MaterialTheme.pokiType.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun CountHeading(label: String, count: Int) {
    Row(
        Modifier.padding(top = 8.dp).semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(label, style = MaterialTheme.pokiType.cardTitle)
        Text("$count", style = MaterialTheme.pokiType.cardTitle.merge(NumberStyle))
    }
}

@Composable
private fun SpeciesLine(species: Species) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SpriteDisc(species.spriteId, species.types.first(), Sprites.row, contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(displayName(species), style = MaterialTheme.pokiType.cardTitle)
            TypeChipFlow(gap = 4.dp) { species.types.forEach { TypeChip(it, size = ChipSize.Full) } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MoveSheet(move: Move, data: GameData, species: Species, action: (@Composable () -> Unit)? = null, onDismiss: () -> Unit) {
    val learners = remember(move.id, data) { moveLearners(data, move.id) }
    val container = LocalAppContainer.current
    val format by container.preferences.format.collectAsStateWithLifecycle(null)
    val shown = rememberBestUsage(data, format?.let { it == BattleFormat.DOUBLES }, fetch = false) // passive: what is already there
    val notes = remember(move.id, species.id, data) { listOfNotNull(spreadNote(move.target), calcSupportNote(data, species, move)) }
    val rows = remember(learners, shown) { byShare(learners, move.id, realUsage(shown)) { it.moves } }
    PixelBottomSheet(onDismiss, title = move.name, half = true) { MoveSheetContent(move, rows, onOpen = null, notes = notes, action = action, best = shown) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AbilitySheet(abilityId: String, data: GameData, species: Species, onDismiss: () -> Unit) {
    val ability = data.abilitiesById[abilityId]
    val holders = remember(abilityId, data) { abilityHolders(data, abilityId).map { it.first }.sortedByDescending { it.id == species.id } } // stable: the opening species first
    PixelBottomSheet(onDismiss) {
        AbilitySheetBody(ability?.name ?: abilityId, ability?.desc.orEmpty(), holders, notInChampions = ability?.champions == false)
    }
}

@Composable
internal fun AbilitySheetBody(name: String, desc: String, holders: List<Species>, notInChampions: Boolean = false) {
    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { SheetKicker("ABILITY") }
        item { Text(name, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title) }
        if (notInChampions) item { NotInChampionsTag() }
        item { Description(desc) }
        item { CountHeading("Pokémon with this ability ·", holders.size) }
        items(holders, key = { it.id }) { SpeciesLine(it) }
    }
}

private val previewActions = object : DetailActions {}

@Preview(showBackground = true, heightDp = 900) @Composable private fun MovesLight() =
    PokiHelpTheme(darkTheme = false) { Surface { LazyColumn { movesTab(previewDetailState(DetailTab.MOVES), previewActions) {} } } }
@Preview(showBackground = true, heightDp = 900, backgroundColor = 0xFF1B1B1F) @Composable private fun MovesDark() =
    PokiHelpTheme(darkTheme = true) { Surface { LazyColumn { movesTab(previewDetailState(DetailTab.MOVES), previewActions) {} } } }
@Preview(showBackground = true) @Composable private fun MovesUpcomingLight() =
    PokiHelpTheme(darkTheme = false) { Surface { LazyColumn { movesTab(previewDetailState(DetailTab.MOVES, "zeraoramega"), previewActions) {} } } }
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun MovesUpcomingDark() =
    PokiHelpTheme(darkTheme = true) { Surface { LazyColumn { movesTab(previewDetailState(DetailTab.MOVES, "zeraoramega"), previewActions) {} } } }
@Preview(showBackground = true) @Composable private fun AbilitiesLight() = PokiHelpTheme(darkTheme = false) {
    Surface { previewDetailState(DetailTab.STATS).let { Column { AbilityRows(it.abilities, it.megaNotes) {} } } }
}
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun AbilitiesDark() = PokiHelpTheme(darkTheme = true) {
    Surface { previewDetailState(DetailTab.STATS).let { Column { AbilityRows(it.abilities, it.megaNotes) {} } } }
}

private val previewRoughSkin get() = previewDetailData.abilitiesById.getValue("roughskin").desc
private val previewChomp get() = previewDetailData.speciesById.getValue("garchomp")

@Preview(showBackground = true, heightDp = 600) @Composable private fun AbilitySheetLight() =
    PokiHelpTheme(darkTheme = false) { Surface { AbilitySheetBody("Rough Skin", previewRoughSkin, listOf(previewChomp)) } }
@Preview(showBackground = true, heightDp = 600, backgroundColor = 0xFF1B1B1F) @Composable private fun AbilitySheetDark() =
    PokiHelpTheme(darkTheme = true) { Surface { AbilitySheetBody("Rough Skin", previewRoughSkin, listOf(previewChomp)) } }
