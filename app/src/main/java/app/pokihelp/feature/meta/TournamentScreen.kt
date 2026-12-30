package app.pokihelp.feature.meta

import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.data.meta.ordinal
import app.pokihelp.core.data.meta.safeLink
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.NotFoundPage
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TitleInTopBar
import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.copyText
import app.pokihelp.feature.teams.formatShowdownTeam
import app.pokihelp.feature.teams.megaTypesByItem
import app.pokihelp.ui.LocalAppContainer
import java.util.UUID
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Copies from the tournament screen: one write in flight (see [TeamWriter]), kept alive across Back so a copy finishes and reports. */
class TournamentViewModel(data: GameData, save: suspend ((List<Team>) -> List<Team>) -> Boolean, newId: () -> String) : ViewModel() {
    private val _messages = MutableSharedFlow<MetaMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<MetaMessage> = _messages
    private val writer = TeamWriter(viewModelScope, data, save, newId) { _messages.tryEmit(it) }
    val writing: StateFlow<Boolean> = writer.writing
    fun onCopy(t: Tournament, team: TourTeam) = writer.copy(t, team)
}

/** One tournament (M5). [team]: the place in its list of the team to open first ([LibraryTeam.index]); null opens the first one. */
@Composable
fun TournamentScreen(data: GameData, id: String, team: Int?, onOpenTeam: (String) -> Unit, onOpenPokemon: (String) -> Unit, onPlanAgainst: (foe: String) -> Unit) {
    val container = LocalAppContainer.current
    val vm: TournamentViewModel = viewModel(
        key = "tournament-$id-${data.dataVersion}",
        factory = viewModelFactory { initializer { TournamentViewModel(data, container.teams::update) { UUID.randomUUID().toString() } } },
    )
    val file by container.meta.tournaments.collectAsStateWithLifecycle()
    val writing by vm.writing.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(vm) {
        vm.messages.collect { m ->
            val r = snackbar.showResult(m.text, m.kind, actionLabel = if (m.openTeamId != null) "Open" else null, duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) m.openTeamId?.let(onOpenTeam)
        }
    }
    val t = file?.tournaments?.firstOrNull { it.id == id }
    if (t == null) {
        NotFoundPage()
        return
    }
    Box(Modifier.fillMaxSize()) {
        TournamentContent(t, data, team, !writing, { vm.onCopy(t, it) }, onOpenPokemon, onPlanAgainst) { scope.launch { snackbar.showResult(TEXT_COPIED, ResultKind.Success) } }
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

const val TEXT_COPIED = "Copied"
const val SHOWDOWN_TITLE = "Showdown text"

/** What the "?" of a tournament's page says: how to read it, how many games a round has, and what is left out. */
internal fun tournamentHelp(t: Tournament, hidden: Int): HelpTopic = HelpTopic(
    "About these teams", listOfNotNull("Tap a team to see its sets.", "Rounds are best of ${t.bestOf}.", SP_NOTE, hiddenTeamsNote(hidden)),
)

/** "21 Dec · Doubles · M-D · 157 players": the event's facts in one line. */
fun tournamentFacts(t: Tournament): String = listOf(shortDate(t.date), "Doubles", t.regulation.removePrefix("Reg "), "${t.players} players").joinToString(" · ")

/** The event's facts, then its teams on one line each; one team at a time stands open with its six sets. Only teams that copy whole are listed. */
@Composable
internal fun TournamentContent(
    t: Tournament, data: GameData, team: Int?, copyEnabled: Boolean, onCopy: (TourTeam) -> Unit, onOpenPokemon: (String) -> Unit, onPlanAgainst: (String) -> Unit, onTextCopied: () -> Unit,
) {
    val teams = remember(t, data) { libraryTeams(listOf(t), data) }
    val missing = remember(t, teams) { missingPlaces(t, teams.map { it.team }) }
    val megaTypes = remember(data) { megaTypesByItem(data.species) }
    // The key of the open team; "" once the user closed it.
    var open by rememberSaveable(t.id) { mutableStateOf((teams.firstOrNull { it.index == team } ?: teams.firstOrNull())?.let(::foeKey).orEmpty()) }
    var menu by rememberSaveable { mutableStateOf<String?>(null) }
    var text by rememberSaveable { mutableStateOf<String?>(null) }
    TitleInTopBar(t.name)
    HelpInTopBar(remember(t, teams) { tournamentHelp(t, t.teams.size - teams.size) })
    // A team from further down the list opens in view; the facts are the list's first item.
    val list = rememberLazyListState(initialFirstVisibleItemIndex = teams.indexOfFirst { it.index == team }.let { if (it <= 0) 0 else it + 1 })
    val pad = screenPadding()
    MetaList(list, gap = 0.dp, side = 0.dp) {
        item(key = "facts") { TournamentFacts(t, Capped.padding(horizontal = pad)) }
        itemsIndexed(teams, key = { _, l -> foeKey(l) }) { i, l ->
            val key = foeKey(l)
            val shown = open == key
            missing.filter { it < l.team.placing && it > (teams.getOrNull(i - 1)?.team?.placing ?: 0) }.forEach { MissingPlace(it, Capped.padding(horizontal = pad)) }
            Column(Capped.then(if (shown) Modifier.background(MaterialTheme.colorScheme.surfaceContainer) else Modifier)) {
                Column(Modifier.padding(horizontal = pad)) {
                    TeamLine(l.team, data, teamSpoken(l.team, data), { open = if (shown) "" else key }, { menu = key }, open = shown, divider = !shown)
                    if (shown) OpenTeam(t, l.team, data, megaTypes, copyEnabled, { onCopy(l.team) }, { text = key }, onOpenPokemon)
                }
                if (shown) PixelDivider()
            }
        }
        items(missing.filter { it > (teams.lastOrNull()?.team?.placing ?: 0) }, key = { "missing-$it" }) { MissingPlace(it, Capped.padding(horizontal = pad)) }
    }
    teams.firstOrNull { foeKey(it) == menu }?.let { l -> TeamActions(libraryMenuTitle(l), { onCopy(l.team) }, { onPlanAgainst(foeKey(l)) }, null) { menu = null } }
    teams.firstOrNull { foeKey(it) == text }?.let { l -> ShowdownSheet(l.team, data, onTextCopied) { text = null } }
}

/** A place whose team no one can read, in line with the teams. */
@Composable
internal fun MissingPlace(place: Int, modifier: Modifier) = Column(modifier) {
    val t = MaterialTheme.pokiType
    Row(Modifier.fillMaxWidth().heightIn(min = 47.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(ordinal(place), Modifier.width((52 * LocalDensity.current.fontScale).dp), style = t.cardTitle, maxLines = 1, softWrap = false)
        Text(MISSING_TEAM, Modifier.weight(1f), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    PixelDivider()
}

@Composable
private fun TournamentFacts(t: Tournament, modifier: Modifier) = Column(modifier) {
    val uri = LocalUriHandler.current
    val link = safeLink(t.url)
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(tournamentFacts(t), Modifier.weight(1f), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (link != null) PixelButton(
            "Open Limitless", { runCatching { uri.openUri(link) } }, style = PixelButtonStyle.Secondary, icon = Glyphs.external.icon, size = PixelButtonSize.Compact,
            spokenText = "Open ${t.name} on Limitless", tight = true,
        )
    }
    PixelDivider()
}

/** An open team: its six sets in two columns (three on a wide screen), then Copy and Text. */
@Composable
private fun OpenTeam(
    t: Tournament, team: TourTeam, data: GameData, megaTypes: Map<String, List<String>>, copyEnabled: Boolean, onCopy: () -> Unit, onText: () -> Unit, onOpenPokemon: (String) -> Unit,
) = Column(Modifier.padding(bottom = 12.dp)) {
    val perRow = if (LocalWidthClass.current == WidthClass.Expanded) 3 else 2
    val sets = team.slots.filter { it.speciesId in data.speciesById }
    Column(Modifier.padding(top = 4.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        sets.chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                row.forEach { SetCell(it, data, megaTypes, onOpenPokemon, Modifier.weight(1f)) }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        PixelButton("Copy", onCopy, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = Glyphs.copy.icon, enabled = copyEnabled, spokenText = copySpoken(t, team))
        PixelButton("Text", onText, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = Glyphs.note.icon, spokenText = "$SHOWDOWN_TITLE for the ${ordinal(team.placing)} place team")
    }
}

/** One Pokémon of an open team: the sprite with its item, both names, the ability and the four moves. A tap opens the Pokémon. */
@Composable
private fun SetCell(s: TeamSlot, data: GameData, megaTypes: Map<String, List<String>>, onOpenPokemon: (String) -> Unit, modifier: Modifier) {
    val sp = data.speciesById.getValue(s.speciesId!!)
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier.pixelClickable(role = Role.Button, onClickLabel = "Open ${displayName(sp)}") { onOpenPokemon(sp.id) }.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SpriteSlot(sp.spriteId, sp.types.first(), 32.dp, contentDescription = null, itemId = s.item, itemMegaTypes = s.item?.let { megaTypes[it] })
            Column(Modifier.weight(1f)) {
                Text(displayName(sp), style = t.label.copy(lineHeight = 16.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                s.item?.let { Text(data.itemsById[it]?.name ?: it, style = t.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
        s.ability?.let { Text(data.abilitiesById[it]?.name ?: it, style = t.caption, color = soft) }
        Text(s.moves.filterNotNull().joinToString("\n") { data.movesById[it]?.name ?: it }, style = t.caption.copy(lineHeight = 16.sp))
    }
}

/**
 * A tournament team as Showdown text. The event's list names no Stat Points or natures: where the app filled in a common spread, the
 * text leaves both out, so it only says what the player registered.
 */
internal fun tourText(team: TourTeam, data: GameData): String =
    formatShowdownTeam(Team("", "", team.slots), data).let { text -> if (!team.spGuessed) text else text.lines().filterNot { it.startsWith("EVs: ") || it.endsWith(" Nature") }.joinToString("\n") }

/** The Showdown text (M5a) in a box of its own that scrolls, and the one gold button that copies it, closes the sheet and says so. */
@Composable
private fun ShowdownSheet(team: TourTeam, data: GameData, onCopied: () -> Unit, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = SHOWDOWN_TITLE) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val text = remember(team, data) { tourText(team, data) }
    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.fillMaxWidth().weight(1f, fill = false).height(440.dp)
                .pixelSurface(PixelShapes.c4, fill = MaterialTheme.pokiColors.raisedFill, borderColor = MaterialTheme.colorScheme.outlineVariant).padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            SelectionContainer(Modifier.verticalScroll(rememberScrollState())) {
                Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.pokiType.caption.copy(fontFamily = FontFamily.Monospace, lineHeight = 17.sp))
            }
        }
        PixelButton("Copy text", { scope.launch { copyText(clipboard, SHOWDOWN_TITLE, text); onDismiss(); onCopied() } }, Modifier.fillMaxWidth())
    }
}
