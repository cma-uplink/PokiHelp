package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import androidx.compose.runtime.saveable.rememberSaveable

import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.Spacing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.Rhythm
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
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.MoveListHeader
import app.pokihelp.core.designsystem.components.MoveRow
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.SheetAction
import androidx.compose.ui.semantics.Role
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.components.SpriteDisc
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow

/** The filters that are on: the type (0 or 1) and each picked category. */
internal fun moveFilterCount(state: DetailUiState): Int = (if (state.inputs.moveType != null) 1 else 0) + state.inputs.categories.size + state.inputs.kinds.size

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
    item(contentType = "moveHeads") { SideInsets(tabItem) { MoveListHeader(Modifier.padding(horizontal = 16.dp).heightIn(min = 24.dp)) } }
    if (state.shownMoves.isEmpty()) item(contentType = "empty") { SideInsets(tabItem) { EmptyState(BittoPose.NoResults, "No moves match", "Clear a filter to see more moves.") } }
    items(state.shownMoves, key = { it.id }, contentType = { "move" }) { m ->
        SideInsets(tabItem) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                MoveRow(m.name, m.type, m.category, m.power, m.accuracy, m.pp, onClick = { onOpen(m.id) })
                PixelDivider()
            }
        }
    }
}

/** The Filters button (one sheet for Type, Category and Kind) and what is on as removable chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoveFilters(state: DetailUiState, actions: DetailActions) {
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    val type = state.inputs.moveType
    val cats = MOVE_CATEGORIES.filter { it in state.inputs.categories }
    val kinds = MoveKind.entries.filter { it in state.inputs.kinds }
    val n = moveFilterCount(state)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelButton(
            if (n == 0) "Filters" else "Filters: $n", { sheet = "all" }, style = if (n == 0) PixelButtonStyle.Secondary else PixelButtonStyle.Primary,
            icon = PixelIcons.plus, spokenText = if (n == 0) "Add a filter" else "Filters, $n on",
        )
        if (n > 0) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (type != null) MoveFilterChip(type) { actions.onMoveType(null) }
            cats.forEach { c -> MoveFilterChip(c) { actions.onMoveCategory(c) } }
            kinds.forEach { k -> MoveFilterChip(k.label) { actions.onMoveKind(k) } }
        }
    }
    when (sheet) {
        "all" -> ActionSheet("Filter moves", listOf(
            SheetAction("Type", PixelIcons.plus, type) { sheet = "type" },
            SheetAction("Category", PixelIcons.plus, categoryLabel(cats).takeIf { cats.isNotEmpty() }) { sheet = "category" },
            SheetAction("Kind", PixelIcons.plus, kindLabel(state.inputs.kinds)) { sheet = "kind" },
        )) { if (sheet == "all") sheet = null }
        "type" -> PickSheet("Move type", listOf(null to "All types") + state.moveTypes.map { it to it }, { it == type }, { sheet = null }, single = true) { actions.onMoveType(it); sheet = null }
        "category" -> PickSheet("Move category", MOVE_CATEGORIES.map { it to it }, { it in cats }, { sheet = null }, onPick = actions::onMoveCategory)
        "kind" -> PickSheet("Move kind", state.kindChips.map { (k, n) -> k to "${k.label} $n" }, { it in state.inputs.kinds }, { sheet = null }, onPick = actions::onMoveKind)
    }
}

@Composable
private fun MoveFilterChip(label: String, onRemove: () -> Unit) =
    PixelFilterChip(label, true, onRemove, Modifier.asButton("$label filter. Remove", onRemove), leading = { PixelIcon(PixelIcons.cross, null) })

/**
 * The Ability section (D9, in Stats), the team slot editor's look: a divider, the label, each Mega's fixed ability as one line
 * ([megaAbilityLines]: shrinks to caption size, then "…"), then the abilities as rows with dividers between them. Each row
 * opens its sheet; all are equal choices, none is marked.
 */
@Composable
internal fun AbilitiesTab(rows: List<AbilityRow>, megaNotes: List<MegaNote>, onOpen: (String) -> Unit) {
    val t = MaterialTheme.pokiType
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    // No abilities in the data and no Mega: no empty section.
    if (rows.isEmpty() && megaNotes.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
        PixelDivider()
        Column(verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
            SectionLabel("Ability")
            megaAbilityLines(megaNotes).forEach { (line, lead) ->
                Text(
                    buildAnnotatedString { append(line); addStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold), lead, line.length) },
                    style = t.body, color = ink, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = t.caption.fontSize, maxFontSize = t.body.fontSize, stepSize = 0.5.sp),
                )
            }
            Column { // the rows sit tight: each is a 48 dp target with its own air
                rows.forEachIndexed { i, r ->
                    if (i > 0) PixelDivider()
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .pixelClickable(role = Role.Button, onClickLabel = "Open ability") { onOpen(r.id) }
                            .semantics(mergeDescendants = true) { contentDescription = "${r.name}. Open" }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(r.name, style = t.body.copy(fontWeight = FontWeight.SemiBold))
                            if (r.desc.isNotBlank()) Text(r.desc, style = t.body, color = ink)
                        }
                        PixelIcon(PixelIcons.chevronRight, null, tint = ink)
                    }
                }
            }
        }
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
            Text(text, style = MaterialTheme.pokiType.body)
        }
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
internal fun MoveSheet(move: Move, data: GameData, species: Species, onDismiss: () -> Unit) {
    val learners = remember(move.id, data) { moveLearners(data, move.id) }
    val notes = remember(move.id, species.id, data) { listOfNotNull(spreadNote(move.target), calcSupportNote(data, species, move)) }
    PixelBottomSheet(onDismiss) { MoveSheetContent(move, learners, onOpen = null, notes = notes, onClose = onDismiss) }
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
    Surface { previewDetailState(DetailTab.STATS).let { AbilitiesTab(it.abilities, it.megaNotes) {} } }
}
@Preview(showBackground = true, backgroundColor = 0xFF1B1B1F) @Composable private fun AbilitiesDark() = PokiHelpTheme(darkTheme = true) {
    Surface { previewDetailState(DetailTab.STATS).let { AbilitiesTab(it.abilities, it.megaNotes) {} } }
}

private val previewRoughSkin get() = previewDetailData.abilitiesById.getValue("roughskin").desc
private val previewChomp get() = previewDetailData.speciesById.getValue("garchomp")

@Preview(showBackground = true, heightDp = 600) @Composable private fun AbilitySheetLight() =
    PokiHelpTheme(darkTheme = false) { Surface { AbilitySheetBody("Rough Skin", previewRoughSkin, listOf(previewChomp)) } }
@Preview(showBackground = true, heightDp = 600, backgroundColor = 0xFF1B1B1F) @Composable private fun AbilitySheetDark() =
    PokiHelpTheme(darkTheme = true) { Surface { AbilitySheetBody("Rough Skin", previewRoughSkin, listOf(previewChomp)) } }
