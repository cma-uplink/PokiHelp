package app.pokihelp.feature.meta

import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.ChromeMaxFontScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.data.meta.ordinal
import app.pokihelp.core.data.meta.safeLink
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.teams.ItemTile
import app.pokihelp.feature.teams.copyText
import app.pokihelp.feature.teams.formatShowdownTeam
import app.pokihelp.feature.teams.megaTypesByItem
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import androidx.compose.material3.SnackbarDuration
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.sizeIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.Team
import java.util.UUID

/** Copies from the tournament screen: one write in flight (see [TeamWriter]), kept alive across Back so a copy finishes and reports. */
class TournamentViewModel(data: GameData, save: suspend ((List<Team>) -> List<Team>) -> Boolean, newId: () -> String) : ViewModel() {
    private val _messages = MutableSharedFlow<MetaMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<MetaMessage> = _messages
    private val writer = TeamWriter(viewModelScope, data, save, newId) { _messages.tryEmit(it) }
    val writing: StateFlow<Boolean> = writer.writing
    fun onCopy(t: Tournament, team: TourTeam) = writer.copy(t, team)
}

/** P2, route TOURNAMENT (spec 8.3): header, then each top team with its sets, copy to My teams and Showdown text. Flag: [META_READY]. */
@Composable
fun TournamentScreen(data: GameData, id: String, onOpenTeam: (String) -> Unit, onOpenPokemon: (String) -> Unit) {
    val container = LocalAppContainer.current
    val vm: TournamentViewModel = viewModel(
        key = "tournament-$id-${data.dataVersion}",
        factory = viewModelFactory { initializer { TournamentViewModel(data, container.teams::update) { UUID.randomUUID().toString() } } },
    )
    val file by container.meta.tournaments.collectAsStateWithLifecycle()
    val writing by vm.writing.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm) {
        vm.messages.collect { m ->
            val r = snackbar.showResult(m.text, m.kind, actionLabel = if (m.openTeamId != null) "Open" else null, duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) m.openTeamId?.let(onOpenTeam)
        }
    }
    var sheet by rememberSaveable { mutableStateOf<Int?>(null) } // index in teams of the team whose Showdown text is open (placings can tie)
    val f = file
    val t = f?.tournaments?.firstOrNull { it.id == id }
    if (f == null || t == null) {
        EmptyState(BittoPose.NoResults, "Tournament not found", "It isn't in the latest tournament data.", Modifier.fillMaxSize())
        return
    }
    val megaTypes = remember(data) { megaTypesByItem(data.species) }
    val perRow = if (LocalWidthClass.current == WidthClass.Expanded) 2 else 1
    val teams = remember(t, data) { shownTeams(t, data) } // only teams that copy whole (usableMetaTeam)
    Box(Modifier.fillMaxSize()) {
        MetaList(rememberLazyListState()) {
            // The Stat Points note is said once at the top when it holds for every team, else on the teams it is about.
            val allGuessed = teams.all { it.spGuessed }
            item(key = "header") { TournamentTop(t, f.label, f.source, allGuessed, hiddenTeamsNote(t.teams.size - teams.size), Capped) }
            items(teamRows(teams, perRow), key = { row -> row.key }) { row ->
                Row(Capped, horizontalArrangement = Arrangement.spacedBy(Rhythm.block)) {
                    row.teams.forEach { (i, team) ->
                        TeamCard(t, team, data, megaTypes, team.spGuessed && !allGuessed, !writing, { vm.onCopy(t, team) }, { sheet = i }, onOpenPokemon, Modifier.weight(1f))
                    }
                    if (row.teams.size < perRow) Spacer(Modifier.weight(1f))
                }
            }
        }
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
    sheet?.let { i -> teams.getOrNull(i)?.let { ShowdownSheet(t, it, data) { sheet = null } } }
}

@Composable
private fun TournamentTop(t: Tournament, label: String, source: String, spNote: Boolean, hiddenNote: String?, modifier: Modifier) {
    val uri = LocalUriHandler.current
    val link = safeLink(t.url)
    Column(modifier) {
        PixelCard {
            Text(t.name, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
            Body("${tournamentLine(t)} · ${t.regulation}")
            if (spNote) Body(SP_NOTE)
            hiddenNote?.let { Body(it) }
            if (link != null) PixelButton("Open Limitless", { runCatching { uri.openUri(link) } }, style = PixelButtonStyle.Secondary, spokenText = "Open ${t.name} on Limitless")
        }
        // Never inside the card: the source sits right under it.
        SourceLine(label, "$source · ${t.teams.size} top teams", null)
    }
}

/** Spec 8.3 team card: placing and record, six sprites with item art, the sets on request, copy and Showdown text. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeamCard(
    t: Tournament, team: TourTeam, data: GameData, megaTypes: Map<String, List<String>>, spNote: Boolean, copyEnabled: Boolean, onCopy: () -> Unit, onText: () -> Unit,
    onOpenPokemon: (String) -> Unit, modifier: Modifier,
) {
    var sets by rememberSaveable(t.id, team.placing) { mutableStateOf(false) }
    val mons = teamSpecies(team, data)
    PixelCard(modifier) {
        Row(Modifier.clearAndSetSemantics { contentDescription = teamSpoken(team, data) }, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(ordinal(team.placing), style = MaterialTheme.pokiType.cardTitle)
            Text(recordText(team), style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val perRow = if (maxWidth >= 48.dp * mons.size) mons.size else (mons.size + 1) / 2 // one row of 48dp targets, else two even rows
            Column(verticalArrangement = Arrangement.spacedBy(Rhythm.item)) {
                if (mons.isNotEmpty()) mons.chunked(perRow).forEach { row ->
                    Row(Modifier.widthIn(max = 72.dp * perRow)) {
                        row.forEach { (sp, item) -> Box(Modifier.weight(1f)) { SpriteWithItem(sp, item, megaTypes) { onOpenPokemon(sp.id) } } }
                        repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        // A full-width toggle row rather than a third button.
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button) { sets = !sets }
                .semantics(mergeDescendants = true) { stateDescription = if (sets) "Shown" else "Hidden" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(if (sets) "Hide sets" else "Show sets", Modifier.weight(1f), style = MaterialTheme.pokiType.body, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            PixelIcon(if (sets) PixelIcons.chevronUp else PixelIcons.chevronDown, null, tint = MaterialTheme.colorScheme.primary)
        }
        if (sets) team.slots.forEach { s ->
            val sp = s.speciesId?.let(data.speciesById::get) ?: return@forEach
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(breakAfterHyphen(displayName(sp)), style = MaterialTheme.pokiType.body, fontWeight = FontWeight.SemiBold)
                Body(listOfNotNull(s.item?.let { data.itemsById[it]?.name }, s.ability?.let { data.abilitiesById[it]?.name }, s.nature.displayName).joinToString(" · "))
                Text(s.moves.filterNotNull().joinToString(" · ") { data.movesById[it]?.name ?: it }, style = MaterialTheme.pokiType.body)
            }
        }
        if (spNote) Body(SP_NOTE)
        // "Text" alone only where "Showdown text" would push the copy button down to "Copy".
        BoxWithConstraints(Modifier.fillMaxWidth()) { val roomy = maxWidth >= 340.dp * minOf(LocalDensity.current.fontScale, ChromeMaxFontScale); Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PixelButton("Copy team", onCopy, Modifier.weight(1f), icon = PixelIcons.copy, enabled = copyEnabled, shorter = listOf("Copy"), spokenText = copySpoken(t, team))
            PixelButton(if (roomy) "Showdown text" else "Text", onText, style = PixelButtonStyle.Secondary, spokenText = "Showdown text for the ${ordinal(team.placing)} place team")
        } }
    }
}

/** A 40dp sprite with its item's art at the corner; one 48dp button that opens the Pokémon page. */
@Composable
private fun SpriteWithItem(sp: Species, item: String?, megaTypes: Map<String, List<String>>, onClick: () -> Unit) {
    Box(Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Open ${displayName(sp)}", onClick = onClick).padding(end = 8.dp, bottom = 6.dp)
        .semantics(mergeDescendants = true) { contentDescription = displayName(sp) }) {
        SpriteSlot(sp.spriteId, sp.types.first(), Sprites.row, contentDescription = null)
        if (item != null) ItemTile(item, megaTypes[item], Modifier.align(Alignment.BottomEnd).offset(6.dp, 6.dp), size = 20.dp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShowdownSheet(t: Tournament, team: TourTeam, data: GameData, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val copy = remember(t, team) { copiedTeam(t, team, data, "preview") } ?: return@PixelBottomSheet // only shown teams get here
    val text = remember(copy) { formatShowdownTeam(copy, data) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text("${ordinal(team.placing)} · ${t.name}", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
        Body(SP_NOTE)
        SelectionContainer { Text(text, style = MaterialTheme.pokiType.body) }
        PixelButton("Copy", { scope.launch { copyText(clipboard, copy.name, text); onDismiss() } }, Modifier.fillMaxWidth(), icon = PixelIcons.copy, spokenText = "Copy the Showdown text")
    }
}

