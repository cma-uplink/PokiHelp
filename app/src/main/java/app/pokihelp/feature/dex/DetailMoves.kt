package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import androidx.compose.runtime.saveable.rememberSaveable
import app.pokihelp.core.designsystem.components.VoxelIcon
import app.pokihelp.core.designsystem.art.VoxelIcons

import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.PixelShapes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.MoveCategoryColors
import app.pokihelp.core.designsystem.NumberStyle
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.SpriteDisc
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.components.nameWords
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp

internal fun categoryIcon(category: String): ImageVector = when (category) {
    "Physical" -> PixelIcons.physical
    "Special" -> PixelIcons.special
    else -> PixelIcons.status
}

internal fun categoryColor(category: String): Color = when (category) {
    "Physical" -> MoveCategoryColors.Physical
    "Special" -> MoveCategoryColors.Special
    else -> MoveCategoryColors.Status
}

/** Moves tab rows inside the detail LazyColumn. Empty learnsets (Mega Zygarde, Mega Zeraora) get an empty state. */
internal fun LazyListScope.movesTab(state: DetailUiState, actions: DetailActions, cols: MoveCols, onOpen: (String) -> Unit) {
    if (state.moves.isEmpty()) {
        item {
            val upcoming = state.species.isUpcoming
            SideInsets { EmptyState(
                BittoPose.Sleeping,
                if (upcoming) "Moves not announced yet" else "No moves in the data",
                if (upcoming) "${state.name}'s moves haven't been announced. They'll appear here after a data update."
                else "The game data lists no moves for ${state.name}.",
            ) }
        }
        return
    }
    item { SideInsets { MoveFilters(state, actions) } }
    item { SideInsets { if (!cols.twoLine) MoveHeader(cols) } }
    if (state.shownMoves.isEmpty()) item { SideInsets { EmptyState(BittoPose.NoResults, "No moves match", "Clear a filter to see more moves.") } }
    items(state.shownMoves, key = { it.id }) { m -> SideInsets { MoveListRow(m, cols) { onOpen(m.id) } } }
}

@Composable
private fun MoveFilters(state: DetailUiState, actions: DetailActions) = BoxWithConstraints {
    if (dexHeaderIsTight(maxWidth.value, LocalDensity.current.fontScale)) MoveFilterButtons(state, actions) else MoveFilterChips(state, actions)
}

/** The same filters as two buttons that fit a small screen; each opens its choices. */
@Composable
private fun MoveFilterButtons(state: DetailUiState, actions: DetailActions) {
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    val type = state.inputs.moveType
    val cats = MOVE_CATEGORIES.filter { it in state.inputs.categories }
    ButtonPair(Modifier.padding(horizontal = screenPadding(), vertical = Spacing.xs)) { m ->
        PixelButton(type ?: "All types", { sheet = "type" }, m, if (type == null) PixelButtonStyle.Secondary else PixelButtonStyle.Primary, spokenText = "Filter by type, ${type ?: "all"}")
        PixelButton(categoryLabel(cats), { sheet = "category" }, m, if (cats.isEmpty()) PixelButtonStyle.Secondary else PixelButtonStyle.Primary, spokenText = "Filter by category, ${cats.joinToString().ifEmpty { "all" }}")
    }
    when (sheet) {
        "type" -> PickSheet("Move type", listOf(null to "All types") + state.moveTypes.map { it to it }, { it == type }, { sheet = null }, single = true) { actions.onMoveType(it); sheet = null }
        "category" -> PickSheet("Move category", MOVE_CATEGORIES.map { it to it }, { it in cats }, { sheet = null }, onPick = actions::onMoveCategory)
    }
}

@Composable
private fun MoveFilterChips(state: DetailUiState, actions: DetailActions) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        VoxelIcon(VoxelIcons.types, null) // section identity, as on the other tabs
        Box {
            FilterChip(
                selected = state.inputs.moveType != null, onClick = { open = true },
                label = { Text(state.inputs.moveType ?: "All types") },
                trailingIcon = { PixelIcon(PixelIcons.chevronDown, null) },
            )
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                DropdownMenuItem(text = { Text("All types") }, onClick = { actions.onMoveType(null); open = false })
                state.moveTypes.forEach { t ->
                    DropdownMenuItem(text = { Text(t) }, onClick = { actions.onMoveType(t); open = false })
                }
            }
        }
        MOVE_CATEGORIES.forEach { c ->
            FilterChip(
                selected = c in state.inputs.categories, onClick = { actions.onMoveCategory(c) },
                label = { Text(c) },
                leadingIcon = { PixelIcon(categoryIcon(c), null, tint = MaterialTheme.colorScheme.onSurface) },
            )
        }
    }
}

/** Shared by the header and every row so they always agree: numeric column width, and whether rows use the two-line layout. */
internal class MoveCols(val numWidth: Dp, val twoLine: Boolean)

private val PREVIEW_COLS = MoveCols(36.dp, false)
private val MOVE_ROW_SIDE = 16.dp
private val MOVE_DISC = 32.dp
private val MOVE_GAP = 12.dp
private val MOVE_COL_SLACK = 6.dp

/** Two-line rows when what is left for the name beside the three numeric columns is narrower than the widest word of any shown move name. */
internal fun moveRowsTwoLine(availablePx: Int, fixedPx: Int, numColPx: Int, longNamePx: Int): Boolean =
    availablePx - fixedPx - 3 * numColPx < longNamePx

/** Longest candidates by length (cheap); [rememberMoveCols] measures them. */
internal fun moveLongWords(state: DetailUiState): List<String> =
    state.shownMoves.flatMap { nameWords(it.name) }.distinct().sortedByDescending { it.length }.take(3)

/** One layout decision for the whole Moves tab, made at the list level from the width a row gets ([contentWidth]). */
@Composable
internal fun rememberMoveCols(contentWidth: Dp, longWords: List<String>): MoveCols {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val headStyle = MaterialTheme.typography.labelMedium
    val nameStyle = moveNameStyle()
    val numStyle = NumberStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    return remember(contentWidth, headStyle, nameStyle, numStyle, longWords, density, measurer) {
        fun w(t: String, st: androidx.compose.ui.text.TextStyle) = measurer.measure(t, st, softWrap = false, maxLines = 1).size.width
        val colPx = maxOf(listOf("PWR", "ACC", "PP").maxOf { w(it, headStyle) }, listOf("100", "\u2014").maxOf { w(it, numStyle) }) + with(density) { MOVE_COL_SLACK.roundToPx() }
        val fixedPx = with(density) { (MOVE_ROW_SIDE * 2 + MOVE_DISC + MOVE_GAP * 2).roundToPx() }
        val two = moveRowsTwoLine(with(density) { contentWidth.roundToPx() }, fixedPx, colPx, (longWords.maxOfOrNull { w(it, nameStyle) } ?: 0))
        MoveCols(with(density) { colPx.toDp() }, two)
    }
}

/** Move names in a list: 15sp medium (density pass; was the 600 card title), measured and drawn the same. */
@Composable
private fun moveNameStyle() = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)

@Composable
private fun MoveHeader(cols: MoveCols) {
    val style = MaterialTheme.typography.labelMedium
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    // Starts after the side margin, category disc and gap, so MOVE lines up with the names.
    Row(Modifier.fillMaxWidth().padding(start = MOVE_ROW_SIDE + MOVE_DISC + MOVE_GAP, end = MOVE_ROW_SIDE, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("MOVE", Modifier.weight(1f), style = style, color = color)
        listOf("PWR", "ACC", "PP").forEach { Text(it, Modifier.width(cols.numWidth), style = style, color = color, textAlign = TextAlign.End, softWrap = false, maxLines = 1) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoveListRow(move: Move, cols: MoveCols, onClick: () -> Unit) {
    val power = powerText(move)
    val acc = accuracyText(move)
    val powerSpoken = if (move.power > 0) "power ${move.power}" else "no set power"
    val accSpoken = move.accuracy?.let { "accuracy $it" } ?: "no accuracy check"
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Open move details", onClick = onClick)
            .heightIn(min = Dense.rowMin).padding(horizontal = MOVE_ROW_SIDE, vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MOVE_GAP),
    ) {
        CategoryDisc(move.category)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // Wraps at spaces and after hyphens; never ellipsized.
            Text(breakAfterHyphen(move.name), Modifier.realName(move.name), style = moveNameStyle())
            if (cols.twoLine) FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                TypeChip(move.type, size = ChipSize.Sm)
                InlineStat("PWR", power, powerSpoken, bold = true)
                InlineStat("ACC", acc, accSpoken)
                InlineStat("PP", "${move.pp}", "${move.pp} PP")
            } else TypeChip(move.type, size = ChipSize.Sm)
        }
        if (!cols.twoLine) Row {
            NumCell(power, cols.numWidth, powerSpoken, bold = true)
            NumCell(acc, cols.numWidth, accSpoken)
            NumCell("${move.pp}", cols.numWidth, "${move.pp} PP")
        }
    }
}

@Composable
private fun InlineStat(label: String, value: String, spoken: String, bold: Boolean = false) {
    Row(Modifier.semantics(mergeDescendants = true) { contentDescription = spoken }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, softWrap = false)
        Text(value, style = NumberStyle.copy(fontSize = 14.sp, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal), softWrap = false)
    }
}

@Composable
private fun NumCell(text: String, width: Dp, spoken: String, bold: Boolean = false) = Text(
    text, Modifier.width(width).semantics { contentDescription = spoken },
    style = NumberStyle.copy(fontSize = 14.sp, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal),
    textAlign = TextAlign.End, softWrap = false, maxLines = 1,
)

@Composable
private fun CategoryDisc(category: String) {
    Box(Modifier.size(MOVE_DISC).background(categoryColor(category), PixelShapes.c4), contentAlignment = Alignment.Center) {
        PixelIcon(categoryIcon(category), category, tint = MoveCategoryColors.OnTile)
    }
}

@Composable
private fun CategoryChip(category: String) {
    Surface(shape = MaterialTheme.shapes.extraSmall, color = categoryColor(category), contentColor = MoveCategoryColors.OnTile) {
        Row(
            Modifier.heightIn(min = 28.dp).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PixelIcon(categoryIcon(category), null, tint = MoveCategoryColors.OnTile)
            Text(category, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun HiddenChip(text: String) {
    Surface(
        shape = MaterialTheme.shapes.extraSmall, color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Row(
            Modifier.heightIn(min = 24.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PixelIcon(PixelIcons.eyeOff, null)
            Text(text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Abilities tab: each ability opens its sheet; the hidden one is marked with icon + word. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AbilitiesTab(rows: List<AbilityRow>, megaNotes: List<String>, onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(screenPadding()), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
        rows.forEach { r ->
            Surface(
                onClick = { onOpen(r.id) }, modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Row(Modifier.heightIn(min = Dense.rowMin).padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FlowRow(itemVerticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(r.name, style = MaterialTheme.typography.titleMedium)
                            if (r.slot == AbilitySlot.HIDDEN) HiddenChip("Hidden")
                        }
                        if (r.desc.isNotBlank()) Text(r.desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    PixelIcon(PixelIcons.chevronRight, null)
                }
            }
        }
        megaNotes.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
internal fun InfoCallout(text: String) {
    Surface(
        Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PixelIcon(PixelIcons.info, null)
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun SheetKicker(text: String) =
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun Description(desc: String) {
    // Descriptions come from the bundled data; a blank one gets the fallback, never hand-written text.
    if (desc.isNotBlank()) Text(desc, style = MaterialTheme.typography.bodyLarge)
    else Text("No description in the game data yet.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Fact(label: String, value: String, modifier: Modifier, isNumber: Boolean = false) {
    Surface(modifier, shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(12.dp).semantics(mergeDescendants = true) {}) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = if (isNumber) MaterialTheme.typography.titleMedium.merge(NumberStyle) else MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun CountHeading(label: String, count: Int) {
    Row(
        Modifier.padding(top = 8.dp).semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        Text("$count", style = MaterialTheme.typography.titleMedium.merge(NumberStyle))
    }
}

@Composable
private fun SpeciesLine(species: Species, trailing: String?) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SpriteDisc(species.spriteId, species.types.first(), 40.dp, contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(displayName(species), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { species.types.forEach { TypeChip(it, size = ChipSize.Sm) } }
        }
        if (trailing != null) Text(trailing, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MoveSheet(move: Move, data: GameData, species: Species, onDismiss: () -> Unit) {
    val learners = remember(move.id, data) { moveLearners(data, move.id) }
    val notes = remember(move.id, species.id, data) { listOfNotNull(spreadNote(move.target), calcSupportNote(data, species, move)) }
    PixelBottomSheet(onDismiss) { MoveSheetBody(move, notes, learners) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MoveSheetBody(move: Move, notes: List<String>, learners: List<Species>) {
    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { SheetKicker("MOVE") }
        item { Text(move.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall) }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { TypeChip(move.type); CategoryChip(move.category) } }
        item {
            FlowRow(
                Modifier.fillMaxWidth(), maxItemsInEachRow = 3,
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "Power" to powerText(move), "Accuracy" to accuracyText(move), "PP" to "${move.pp}",
                    "Priority" to priorityText(move.priority),
                ).forEach { (k, v) -> Fact(k, v, Modifier.weight(1f), isNumber = true) }
                Fact("Target", targetLabel(move.target), Modifier.weight(1f))
            }
        }
        item { Description(move.desc) }
        items(notes) { InfoCallout(it) }
        item { CountHeading("Learned by ·", learners.size) }
        items(learners, key = { it.id }) { SpeciesLine(it, null) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AbilitySheet(abilityId: String, data: GameData, species: Species, onDismiss: () -> Unit) {
    val ability = data.abilitiesById[abilityId]
    val holders = remember(abilityId, data) { abilityHolders(data, abilityId).sortedByDescending { it.first.id == species.id } } // stable: the opening species first
    val hiddenFor = if (abilitySlot(species, abilityId) == AbilitySlot.HIDDEN) displayName(species) else null
    PixelBottomSheet(onDismiss) {
        AbilitySheetBody(ability?.name ?: abilityId, ability?.desc.orEmpty(), hiddenFor, holders, notInChampions = ability?.champions == false)
    }
}

@Composable
internal fun AbilitySheetBody(name: String, desc: String, hiddenFor: String?, holders: List<Pair<Species, AbilitySlot>>, notInChampions: Boolean = false) {
    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { SheetKicker("ABILITY") }
        item { Text(name, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall) }
        if (hiddenFor != null) item { HiddenChip("Hidden for $hiddenFor") }
        if (notInChampions) item { NotInChampionsTag() }
        item { Description(desc) }
        item { CountHeading("Pokémon with this ability ·", holders.size) }
        items(holders, key = { it.first.id }) { (s, slot) -> SpeciesLine(s, slot.label) }
    }
}

private val previewActions = object : DetailActions {}

@Preview(showBackground = true, heightDp = 900) @Composable private fun MovesLight() =
    PokiHelpTheme(darkTheme = false) { Surface { LazyColumn { movesTab(previewDetailState(DetailTab.MOVES), previewActions, PREVIEW_COLS) {} } } }
@Preview(showBackground = true, heightDp = 900, backgroundColor = 0xFF1B1B1F) @Composable private fun MovesDark() =
    PokiHelpTheme(darkTheme = true) { Surface { LazyColumn { movesTab(previewDetailState(DetailTab.MOVES), previewActions, PREVIEW_COLS) {} } } }
@Preview(showBackground = true) @Composable private fun MovesUpcomingLight() =
    PokiHelpTheme(darkTheme = false) { Surface { LazyColumn { movesTab(previewDetailState(DetailTab.MOVES, "zeraoramega"), previewActions, PREVIEW_COLS) {} } } }
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun MovesUpcomingDark() =
    PokiHelpTheme(darkTheme = true) { Surface { LazyColumn { movesTab(previewDetailState(DetailTab.MOVES, "zeraoramega"), previewActions, PREVIEW_COLS) {} } } }
@Preview(showBackground = true) @Composable private fun AbilitiesLight() = PokiHelpTheme(darkTheme = false) {
    Surface { previewDetailState(DetailTab.ABILITIES).let { AbilitiesTab(it.abilities, it.megaNotes) {} } }
}
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun AbilitiesDark() = PokiHelpTheme(darkTheme = true) {
    Surface { previewDetailState(DetailTab.ABILITIES).let { AbilitiesTab(it.abilities, it.megaNotes) {} } }
}

private val previewEq get() = previewDetailData.movesById.getValue("earthquake")
private val previewRoughSkin get() = previewDetailData.abilitiesById.getValue("roughskin").desc
private val previewChomp get() = previewDetailData.speciesById.getValue("garchomp")

@Preview(showBackground = true, heightDp = 800) @Composable private fun MoveSheetLight() =
    PokiHelpTheme(darkTheme = false) { Surface { MoveSheetBody(previewEq, listOfNotNull(spreadNote("allAdjacent")), listOf(previewChomp)) } }
@Preview(showBackground = true, heightDp = 800, backgroundColor = 0xFF1B1B1F) @Composable private fun MoveSheetDark() =
    PokiHelpTheme(darkTheme = true) { Surface { MoveSheetBody(previewEq, listOfNotNull(spreadNote("allAdjacent")), listOf(previewChomp)) } }
@Preview(showBackground = true, heightDp = 600) @Composable private fun AbilitySheetLight() =
    PokiHelpTheme(darkTheme = false) { Surface { AbilitySheetBody("Rough Skin", previewRoughSkin, "Garchomp", listOf(previewChomp to AbilitySlot.HIDDEN)) } }
@Preview(showBackground = true, heightDp = 600, backgroundColor = 0xFF1B1B1F) @Composable private fun AbilitySheetDark() =
    PokiHelpTheme(darkTheme = true) { Surface { AbilitySheetBody("Rough Skin", previewRoughSkin, "Garchomp", listOf(previewChomp to AbilitySlot.HIDDEN)) } }
