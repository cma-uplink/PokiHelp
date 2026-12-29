package app.pokihelp.feature.battle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.LocalMetaSource
import app.pokihelp.core.data.meta.metaCheckIntro
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.DataSourceLine
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.components.toneColors
import app.pokihelp.core.designsystem.components.verdictGlyph
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.MatchVerdict
import app.pokihelp.core.domain.brain.MetaMatchup
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.feature.meta.fileWords
import app.pokihelp.feature.teams.TeamPickerRow
import app.pokihelp.feature.teams.brainui.ReasonLine
import app.pokihelp.feature.teams.brainui.ReasonList
import app.pokihelp.feature.teams.brainui.SampleTag
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest

/**
 * H13, route META_CHECK: the team against the top 20 tournament teams (wave 2). [onPlan] opens a sample team by index,
 * [onPlanFoe] a tournament team by its library key.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun MetaCheckScreen(
    data: GameData, teamId: String, onPlan: (teamId: String, metaIndex: Int) -> Unit,
    onPlanFoe: (teamId: String, foe: String) -> Unit = { _, _ -> },
) {
    val container = LocalAppContainer.current
    val vm: MetaCheckViewModel = viewModel(
        key = "metacheck-$teamId", // no data version: an update must not drop the chosen team
        factory = viewModelFactory {
            initializer {
                val game = MutableStateFlow(data)
                MetaCheckViewModel(
                    savedTeams(container.teams.teams, container.teamSaver.pending), game.flatMapLatest { container.brainHub.brains(it, teamId) }, teamId, container.meta.tournaments,
                    saved = createSavedStateHandle(), game = game,
                )
            }
        },
    )
    LaunchedEffect(vm, data) { vm.onData(data) }
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state
    if (s == null) SkeletonPage(Modifier.padding(screenPadding()))
    else MetaCheckContent(data, s, onTeam = vm::onTeam) { i -> (s.team?.id ?: teamId).let { id -> s.foeKeys[i]?.let { onPlanFoe(id, it) } ?: onPlan(id, i) } }
}

@Composable
fun MetaCheckContent(data: GameData, state: MetaCheckUiState, modifier: Modifier = Modifier, onTeam: (String) -> Unit = {}, onPlan: (metaIndex: Int) -> Unit) {
    // Expanded width: two teams a row (spec 11).
    val perRow = if (LocalWidthClass.current == WidthClass.Expanded) 2 else 1
    val source = LocalMetaSource.current
    val sample = !state.tournament && source.isSample
    val intro = if (state.tournament) topIntro(state.matchups.size, state.matchups.firstOrNull()?.plan?.bring?.size ?: 4) else metaCheckIntro(source)
    HelpInTopBar(remember(intro) { metaCheckHelp(intro) })
    var opened by rememberSaveable { mutableStateOf<Int?>(null) }
    var answers by rememberSaveable { mutableStateOf(false) }
    val mine = sixSlots(state.team?.slots.orEmpty())
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), top = Spacing.xs, bottom = Spacing.lg)) {
        item(key = "head") {
            Column {
                TeamPickerRow(state.teams, state.team?.id, onTeam)
                if (state.checking) SkeletonRows(Modifier.padding(top = Spacing.lg), count = 4)
                else if (state.message != null) ReasonLine(Reason("meta:message", state.message), Modifier.padding(top = Spacing.lg))
                else {
                    Column(Modifier.padding(top = Spacing.xs).heightIn(min = 48.dp).semantics(mergeDescendants = true) { heading() }, verticalArrangement = Arrangement.Center) {
                        Text(state.summary, style = MaterialTheme.pokiType.title)
                        Text(if (sample) "vs ${state.matchups.size} sample teams" else "vs the top ${state.matchups.size} tournament teams", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    MatchupStrip(state.matchups, Modifier.padding(top = Spacing.xs, bottom = Spacing.sm))
                    PixelDivider()
                    state.sure.firstOrNull()?.let { a ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Show all") { answers = true }.semantics(mergeDescendants = true) {},
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StatusMark(if (a.only == null) StatusTone.BAD else StatusTone.WARN, tight = true)
                            Text(sureAnswerLine(a), Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
                            PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        PixelDivider()
                    }
                }
            }
        }
        items(state.matchups.chunked(perRow), key = { row -> row.first().index }) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
                row.forEach { m -> MatchupRow(data, m, mine, Modifier.weight(1f), { opened = m.index }) { onPlan(m.index) } }
                repeat(perRow - row.size) { Box(Modifier.weight(1f)) }
            }
        }
        if (state.message == null && !state.checking) item(key = "credit") {
            Box(Modifier.padding(top = Spacing.md)) {
                if (sample) SampleTag()
                else state.credit?.let { DataSourceLine(fileWords(it.label, it.generatedAt).text, null, null, url = it.url, label = it.label) }
            }
        }
    }
    opened?.let { i -> state.matchups.firstOrNull { it.index == i } }?.let { m -> MatchupSheet(data, m, mine) { opened = null } }
    if (answers) PixelBottomSheet({ answers = false }, title = "Few answers") {
        LazyColumn(contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl)) {
            items(state.sure, key = { it.name }) { a ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Mon(data, a.foe, Sprites.inline)
                    Column(Modifier.weight(1f)) {
                        Text(a.name, Modifier.realName(a.name), style = MaterialTheme.pokiType.cardTitle)
                        val only = a.only?.let { nameOf(data, mine[it]) }
                        val teams = "on ${a.teams} ${if (a.teams == 1) "team" else "teams"}"
                        Text(if (only == null) "None of yours beats it, $teams" else "Only $only beats it, $teams", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusMark(if (a.only == null) StatusTone.BAD else StatusTone.WARN)
                }
                PixelDivider()
            }
        }
    }
}

@Composable
private fun Mon(data: GameData, slot: TeamSlot, size: Dp) {
    val sp = slot.speciesId?.let(data.speciesById::get) ?: return
    SpriteSlot(sp.spriteId, sp.types.first(), size, shiny = slot.shiny, contentDescription = nameOf(data, slot), tapRetries = false)
}

/** One team: its event and place over its six, the four to bring, the verdict and "Plan". A tap on the left side opens the reasons. */
@Composable
private fun MatchupRow(data: GameData, m: MetaMatchup, mine: List<TeamSlot>, modifier: Modifier, onOpen: () -> Unit, onPlan: () -> Unit) = Column(modifier) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val (event, place) = eventAndPlace(m.team.name)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(
            Modifier.weight(1f).pixelClickable(role = Role.Button, onClickLabel = "Show the reasons", onClick = onOpen).semantics(mergeDescendants = true) {}.padding(top = 8.dp, bottom = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text(event, Modifier.weight(1f, fill = false).realName(event), style = MaterialTheme.pokiType.cardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (place != null) Text(place, style = MaterialTheme.pokiType.caption, color = soft, maxLines = 1)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) { m.team.slots.forEach { Mon(data, it, Sprites.inline) } }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                Text("Bring", Modifier.widthIn(min = 32.dp), style = MaterialTheme.pokiType.caption, color = soft, softWrap = false)
                m.plan.bring.map(mine::get).forEach { Mon(data, it, 24.dp) }
            }
        }
        Column(Modifier.padding(top = 8.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            StatusBadge(m.verdict.label, verdictTone(m.verdict))
            PixelButton("Plan", onPlan, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = "Plan against ${m.team.name}")
        }
    }
    PixelDivider()
}

/** What the row leaves out: who leads and why, the back, who stays home, and every reason for the verdict. */
@Composable
private fun MatchupSheet(data: GameData, m: MetaMatchup, mine: List<TeamSlot>, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = eventAndPlace(m.team.name).first) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        StatusBadge(m.verdict.label, verdictTone(m.verdict))
        if (m.plan.bring.isNotEmpty()) {
            val (lead, back) = leadBackLines(data, m.plan, mine)
            val t = MaterialTheme.pokiType
            val soft = MaterialTheme.colorScheme.onSurfaceVariant
            Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(lead, style = t.cardTitle)
                leadWhyLine(m.plan)?.let { Text(it, style = t.body, color = soft) }
                back?.let { Text(it, style = t.body) }
                homeLine(data, m.plan, mine)?.let { Text(it, style = t.body) }
            }
        }
        ReasonList(m.reasons)
    }
}

/** A matchup's tone in the status system: Good, Watch for even, Problem for bad. */
internal fun verdictTone(v: MatchVerdict): StatusTone = when (v) {
    MatchVerdict.GOOD -> StatusTone.GOOD
    MatchVerdict.EVEN -> StatusTone.WARN
    MatchVerdict.BAD -> StatusTone.BAD
}

/** The Meta check's "?" in the top bar: what it compares with and how to read a row. */
internal fun metaCheckHelp(intro: String): HelpTopic = HelpTopic(
    "Meta check",
    listOf(intro, "Tap a team for who leads and why. Plan opens the battle plan against it.", "\"Only one sure answer\" means one of yours beats that Pokémon on every team that brings it."),
)

/** One small square per matchup in the rows' order (bad, even, good); the summary above speaks, so the strip is silent. */
@Composable
private fun MatchupStrip(matchups: List<MetaMatchup>, modifier: Modifier = Modifier) =
    Row(modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        matchups.forEach { m ->
            val tone = verdictTone(m.verdict)
            val k = toneColors(tone)
            Box(Modifier.weight(1f).height(20.dp).pixelSurface(PixelShapes.c2, k.fill, k.edge), contentAlignment = Alignment.Center) {
                PixelGlyph(verdictGlyph(tone), if (tone == StatusTone.WARN) 5.dp else 8.dp, tint = k.ink)
            }
        }
    }
