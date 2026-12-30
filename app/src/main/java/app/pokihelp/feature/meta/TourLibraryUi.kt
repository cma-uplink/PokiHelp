package app.pokihelp.feature.meta

import androidx.compose.foundation.lazy.itemsIndexed
import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.data.meta.ordinal
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.AppIcon
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.EventLine
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.SpeciesPickerSheet

/** Keeps the Teams tab's filters across a visit to another tab, rotation and process death. */
internal val TourFilterSaver = listSaver<TourFilter, ArrayList<String>>(
    save = { listOf(ArrayList(it.with), ArrayList(it.without)) },
    restore = { TourFilter(it[0], it[1]) },
)

/**
 * The tournament library (M4): the Has and Excludes filters, then the teams under one sticky line per event, and the source last. A
 * team's row opens it on the tournament's page; its menu copies it, plans against it or opens the tournament. No player names: the
 * data has none.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TeamsTab(
    s: MetaState, data: GameData, list: LazyListState, checking: Boolean, onCheck: () -> Unit,
    onCopy: (Tournament, TourTeam) -> Unit, onOpen: (tournament: String, team: Int?) -> Unit, onPlan: (String) -> Unit,
    filter: TourFilter, onFilter: (TourFilter) -> Unit, onDoubles: () -> Unit, online: Boolean = true,
) {
    val file = s.tournaments
    val events = s.events
    val library = remember(events, data) { libraryTeams(events, data) }
    val shown = remember(library, filter, data) { filterLibrary(library, filter, data) }
    val choices = remember(library, data) { libraryChoices(library, data) }
    var open by rememberSaveable { mutableStateOf(false) } // the two filter rows, which open and close together
    var picking by rememberSaveable { mutableStateOf<Boolean?>(null) } // true: Has, false: Excludes
    var chosen by rememberSaveable { mutableStateOf<String?>(null) } // the [foeKey] of the row whose menu is open
    var about by rememberSaveable { mutableStateOf(false) }
    MetaList(list, gap = 0.dp) {
        // Tournaments are Doubles only: Singles says so and offers 2v2 instead of listing Doubles teams under 1v1.
        if (!s.doubles) {
            item(key = "doubles") { EmptyState(BittoPose.Sleeping, DOUBLES_ONLY, SINGLES_TEAMS_BODY, Capped) { PixelButton("Show Doubles", onDoubles) } }
            return@MetaList
        }
        if (file == null || events.isEmpty()) {
            item { MetaLoadProblem(checking, onCheck, online = online) }
            return@MetaList
        }
        item(key = "filters") {
            Row(Capped.tourSpot(TourSpot.MetaTeams).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FilterChipOf(WITH_CHIP, filter.with.size, open) { open = !open }
                FilterChipOf(WITHOUT_CHIP, filter.without.size, open) { open = !open }
                Spacer(Modifier.weight(1f))
                if (!filter.isEmpty) TextLink("Clear", { onFilter(TourFilter()) }, spoken = CLEAR_FILTERS)
                MetaHelp { about = true }
            }
        }
        if (open) item(key = "picks") {
            Column(Capped) {
                FilterPicks(WITH_CHIP, filter.with, data, { onFilter(filter.removed(it)) }) { picking = true }
                PixelDivider()
                FilterPicks(WITHOUT_CHIP, filter.without, data, { onFilter(filter.removed(it)) }) { picking = false }
                PixelDivider()
            }
        }
        if (shown.isEmpty()) item(key = "none") {
            EmptyState(BittoPose.NoResults, NO_TEAMS_MATCH, chosenText(filter.with.size + filter.without.size), Capped) {
                PixelButton(CLEAR_FILTERS, { onFilter(TourFilter()); open = false }, style = PixelButtonStyle.Secondary)
            }
        }
        if (open && !filter.isEmpty && shown.isNotEmpty()) item(key = "count") { Body(teamsText(shown.size), Capped.heightIn(min = 32.dp).padding(top = Spacing.sm)) }
        libraryGroups(shown).forEachIndexed { g, group ->
            stickyHeader(key = "event-${group.tournament.id}") { EventHeader(group.tournament, first = g == 0 || open) { onOpen(group.tournament.id, null) } }
            // Every place of the event, while no filter leaves teams out.
            val missing = if (filter.isEmpty) missingPlaces(group.tournament, group.teams.map { it.team }) else emptyList()
            itemsIndexed(group.teams, key = { _, t -> foeKey(t) }) { i, t ->
                missing.filter { it < t.team.placing && it > (group.teams.getOrNull(i - 1)?.team?.placing ?: 0) }.forEach { MissingPlace(it, Capped) }
                TeamLine(t.team, data, remember(t, data) { librarySpoken(t, data) }, { onOpen(t.tournament.id, t.index) }, { chosen = foeKey(t) }, Capped, event = t.tournament.name)
            }
            items(missing.filter { it > group.teams.last().team.placing }, key = { "missing-${group.tournament.id}-$it" }) { MissingPlace(it, Capped) }
        }
        if (shown.isNotEmpty()) item(key = "credit") {
            fileWords(file.label, file.generatedAt).let { MetaSourceLine(it.text, { about = true }, Capped.padding(top = 12.dp)) }
        }
    }
    picking?.let { with ->
        SpeciesPickerSheet(choices, { id -> onFilter(if (with) filter.with(id, data) else filter.without(id, data)); picking = null }, { picking = null })
    }
    chosen?.let { key ->
        // A newer file may no longer have it: then no sheet, and the key goes.
        val t = library.firstOrNull { foeKey(it) == key }
        if (t == null) LaunchedEffect(key) { chosen = null }
        else TeamActions(libraryMenuTitle(t), { onCopy(t.tournament, t.team) }, { onPlan(key) }, { onOpen(t.tournament.id, null) }) { chosen = null }
    }
    if (about && file != null) SourceInfoSheet(tournamentInfo(file, events.size, hiddenTeamsNote(hiddenLibraryTeams(events, library))), checking, onCheck) { about = false }
}

/** "Has ▾", or "Has 2" in ink while it holds Pokémon; both chips open and close the same two rows. */
@Composable
private fun FilterChipOf(word: String, chosen: Int, open: Boolean, onClick: () -> Unit) = PixelFilterChip(
    filterLabel(word, chosen), chosen > 0, onClick, Modifier.semantics { stateDescription = if (open) "Open" else "Closed" }, opensList = true, listOpen = open, role = Role.Button, maxLines = 1,
)

/** One filter's Pokémon: a tap on a sprite takes it off, "+" adds one from the picker. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterPicks(word: String, ids: List<String>, data: GameData, onRemove: (String) -> Unit, onAdd: () -> Unit) =
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(word, Modifier.width(84.dp), style = MaterialTheme.pokiType.cardTitle)
        FlowRow(Modifier.weight(1f)) {
            ids.forEach { id ->
                val sp = data.speciesById[id] ?: return@forEach
                PickBox("Remove ${displayName(sp)} from $word", { onRemove(id) }) {
                    SpriteSlot(sp.spriteId, sp.types.first(), Dense.listSprite, contentDescription = null, peekable = false)
                    RemoveMark(Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp))
                }
            }
            PickBox("Add to $word", onAdd) {
                PixelSurface(Modifier.size(40.dp), PixelShapes.c2, MaterialTheme.pokiColors.raisedFill, shadow = 2.dp) {
                    AppIcon(IconMeaning.Add, null, Modifier.align(Alignment.Center), size = Dense.glyph)
                }
            }
        }
    }

/** A 40dp picture in a 48dp target. */
@Composable
private fun PickBox(spoken: String, onClick: () -> Unit, content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) =
    Box(Modifier.size(48.dp).pixelClickable(role = Role.Button, onClick = onClick).semantics { contentDescription = spoken }, contentAlignment = Alignment.CenterStart) {
        Box(Modifier.size(40.dp), content = content)
    }

/** The cross on a chosen Pokémon's corner. */
@Composable
private fun RemoveMark(modifier: Modifier) = Box(
    modifier.size(16.dp).pixelSurface(PixelShapes.c2, fill = MaterialTheme.colorScheme.surfaceContainerLow, borderColor = MaterialTheme.colorScheme.outline), contentAlignment = Alignment.Center,
) { PixelGlyph(Glyphs.clear, height = 8.dp) }

/** One event's sticky line: its name over "21 Dec · 157 players", opening its page; opaque, as rows pass under it. */
@Composable
private fun EventHeader(t: Tournament, first: Boolean, onOpen: () -> Unit) = Column(Capped.background(MaterialTheme.colorScheme.background).padding(top = if (first) 0.dp else Spacing.sm)) {
    EventLine(t.name, eventLine(t), onClick = onOpen, onClickLabel = "Open tournament") { PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
}

/** One tournament team on a 48dp line: its place over its result, its six, and its menu. [open] is spoken where the row opens its sets in place; null where it opens a page.
 * [event] is spoken with the menu where teams of several events are listed. */
@Composable
internal fun TeamLine(
    team: TourTeam, data: GameData, spoken: String, onClick: () -> Unit, onMore: () -> Unit, modifier: Modifier = Modifier, open: Boolean? = null, divider: Boolean = true, event: String? = null,
) = Column(modifier) {
    val t = MaterialTheme.pokiType
    val mons = remember(team, data) { teamSpecies(team, data) }
    val large = LocalDensity.current.fontScale
    Row(Modifier.fillMaxWidth().heightIn(min = 47.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).heightIn(min = 47.dp).pixelClickable(role = Role.Button, onClickLabel = if (open == true) "Close" else "Open the team", onClick = onClick)
                .clearAndSetSemantics { contentDescription = spoken; if (open != null) stateDescription = if (open) "Open" else "Closed" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Column(Modifier.width((52 * large).dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(ordinal(team.placing), style = t.cardTitle, maxLines = 1, softWrap = false)
                Text(recordLine(team), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            }
            BoxWithConstraints(Modifier.weight(1f)) {
                // Six in one line on every phone: a narrow one draws them smaller.
                val side = teamSpriteSide(maxWidth.value).dp
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { mons.forEach { (sp, _) -> SpriteSlot(sp.spriteId, sp.types.first(), side, Modifier.testTag(TEAM_SPRITE_TAG), contentDescription = null) } }
            }
        }
        PixelIconButton(PixelIcons.more, "More for the ${ordinal(team.placing)} place team" + event?.let { " of $it" }.orEmpty(), onMore, Modifier.drawnHeight(47.dp).pastEdge(), boxed = false)
    }
    if (divider) PixelDivider()
}

/** The side of a team row's six sprites in [roomDp]: 32dp as drawn, less where six with 4dp between them do not fit. */
internal fun teamSpriteSide(roomDp: Float): Int = minOf(32f, (roomDp - 5 * 4) / 6).toInt()

internal const val TEAM_SPRITE_TAG = "team-sprite"

/** A team's menu (M4c); its flag is the picture season goals have too. [onTournament] null leaves out "Open tournament": its page is already open. */
@Composable
internal fun TeamActions(title: String, onCopy: () -> Unit, onPlan: () -> Unit, onTournament: (() -> Unit)?, onDismiss: () -> Unit) = ActionSheet(
    title,
    listOfNotNull(
        SheetAction(COPY_TO_MY_TEAMS, Glyphs.copy.icon, null, onClick = onCopy),
        SheetAction(PLAN_AGAINST, IconMeaning.Seasons, null, onClick = onPlan),
        onTournament?.let { SheetAction("Open tournament", IconMeaning.BestSix, null, onClick = it) },
    ),
    onDismiss,
)
