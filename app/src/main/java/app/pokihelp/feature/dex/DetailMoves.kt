package app.pokihelp.feature.dex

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
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.feature.ranked.OneLineText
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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.components.MoveCategoryTile
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.feature.pro.SourceLine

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
    item(contentType = "moveHeads") { SideInsets(tabItem) { MoveHeads(Modifier.padding(horizontal = 16.dp)) } }
    if (state.shownMoves.isEmpty()) item(contentType = "empty") {
        SideInsets(tabItem) { EmptyState(BittoPose.NoResults, "No moves match", if (state.inputs.moveQuery.isNotBlank()) "Check the spelling or clear the search." else "Clear a filter to see more moves.") }
    }
    items(state.shownMoves, key = { it.id }, contentType = { "move" }) { m ->
        SideInsets(tabItem) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                // B13: a move its usage sets carry most gets a "Common" tag under its name, inside the row's 48 dp (owner rule: no extra line).
                MoveRow(
                    m.name, m.type, m.category, m.power, m.accuracy, m.pp, onClick = { onOpen(m.id) },
                    under = if (m.id in state.commonMoves) ({ CommonTag() }) else null,
                )
                PixelDivider()
            }
        }
    }
    // A4: the "Common" tags come from usage numbers: their source, once, at the bottom of the tab.
    val usage = state.usage
    if (state.commonMoves.isNotEmpty() && usage != null) item(contentType = "movesSource") {
        SideInsets(tabItem) { SourceLine(usage.label, usage.source, usage.url, Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) }
    }
}

/** B13's tag under a common move's name: "Common", small and muted. */
@Composable
private fun CommonTag() = Text(
    "Common", Modifier.semantics { contentDescription = "Common in its sets" }
        .background(MaterialTheme.colorScheme.surfaceVariant, PixelShapes.c2).padding(horizontal = 6.dp),
    style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
)

/**
 * A3: the Moves list's column heads: "Key" at the start opens the legend of the small category badges after each name (one badge
 * set in both themes: sword Physical, wizard hat Special, scroll Status); BP / Acc / PP over the numbers. The column under it
 * holds the moves' type symbols now, so it no longer says "Cat" (owner, 0.39: type big on the left, category small).
 */
@Composable
internal fun MoveHeads(modifier: Modifier = Modifier) {
    var legend by rememberSaveable { mutableStateOf(false) }
    val t = MaterialTheme.pokiType.caption
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Show the category key") { legend = true }
                .semantics(mergeDescendants = true) { contentDescription = "Category key" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("Key", style = t, color = ink)
            PixelIcon(SmallQuestion, null, size = 14.dp, tint = ink) // wave 3 item 7: the pixel "?", not the blue info circle
        }
        MoveListHeader(Modifier.weight(1f))
    }
    if (legend) PixelBottomSheet({ legend = false }, title = "Move categories") {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CATEGORY_KEY.forEach { (cat, what) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MoveCategoryTile(cat)
                    Column(Modifier.weight(1f)) {
                        Text(cat, style = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.SemiBold))
                        Text(what, style = MaterialTheme.pokiType.body, color = ink)
                    }
                }
            }
        }
    }
}

/** Wave 3 item 7: a small pixel "?" on the 16 grid for the "Key" head (the help "?" is drawn for 48 dp buttons). */
private val SmallQuestion: androidx.compose.ui.graphics.vector.ImageVector by lazy {
    app.pokihelp.core.designsystem.art.PixelArt.icon(
        "small-question", listOf(".####.", "##..##", "....##", "...##.", "..##..", "..##..", "......", "..##..", "..##.."),
    )
}

/** The category key's lines, in badge order. */
internal val CATEGORY_KEY = listOf(
    "Physical" to "Sword. Hits with Attack against Defense.",
    "Special" to "Wizard's hat. Hits with Sp. Atk against Sp. Def.",
    "Status" to "Scroll. No damage: boosts, field effects and the like.",
)

/** B13: "Filters ▾" (with its count), "Sort: Power ▾" and the search, on one row when they fit. */
internal fun moveFiltersText(n: Int): String = if (n == 0) "Filters" else "Filters: $n"

internal fun moveSortText(sort: MoveSort): String = "Sort: ${sort.label}"

/** The search needs 120 dp beside the two buttons; else it takes its own row above them. */
internal fun moveControlsFit(availableDp: Float, filtersDp: Float, sortDp: Float, minSearchDp: Float = 120f, gapDp: Float = 8f): Boolean =
    filtersDp + gapDp + sortDp + gapDp + minSearchDp <= availableDp

/** B13: one row of Filters ▾ (one sheet for Type, Category and Kind), Sort ▾ and Search, then what is on as removable chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoveFilters(state: DetailUiState, actions: DetailActions) {
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    val type = state.inputs.moveType
    val cats = MOVE_CATEGORIES.filter { it in state.inputs.categories }
    val kinds = MoveKind.entries.filter { it in state.inputs.kinds }
    val n = moveFilterCount(state)
    val filtersDp = rememberDropButtonDp(listOf(moveFiltersText(9)))
    val sortDp = rememberDropButtonDp(MoveSort.entries.map(::moveSortText))
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val filters: @Composable (Modifier) -> Unit = { m ->
            DropButton(moveFiltersText(n), { sheet = "all" }, m, spoken = if (n == 0) "Filters. Add a filter" else "Filters, $n on", on = n > 0, icon = SlidersIcon, chevron = false) // as on the Dex list
        }
        val sort: @Composable (Modifier) -> Unit = { m -> DropButton(moveSortText(state.inputs.moveSort), { sheet = "sort" }, m, spoken = "Sort by ${state.inputs.moveSort.spoken}. Change") }
        val search: @Composable (Modifier) -> Unit = { m -> PixelSearchBar(state.inputs.moveQuery, actions::onMoveQuery, "Search moves", m) }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (moveControlsFit(maxWidth.value, filtersDp, sortDp)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                filters(Modifier)
                sort(Modifier)
                search(Modifier.weight(1f))
            } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                search(Modifier)
                ButtonPair(Modifier) { m -> filters(m); sort(m) }
            }
        }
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
        "sort" -> PickSheet("Sort moves", MoveSort.entries.map { it to it.label }, { it == state.inputs.moveSort }, { sheet = null }, single = true) { actions.onMoveSort(it); sheet = null }
    }
}

@Composable
private fun MoveFilterChip(label: String, onRemove: () -> Unit) =
    PixelFilterChip(label, true, onRemove, Modifier.asButton("$label filter. Remove", onRemove), leading = { PixelIcon(PixelIcons.close, null) })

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
                            // Wave 3 item 8: one line, shrinking to the floor, then "…"; the row's sheet has the whole text.
                            if (r.desc.isNotBlank()) OneLineText(r.desc, style = t.body, color = ink)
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
