package app.pokihelp.feature.battle

import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.feature.teams.teamLabel
import androidx.compose.ui.text.style.TextOverflow
import app.pokihelp.core.data.meta.metaCheckIntro
import app.pokihelp.core.data.meta.LocalMetaSource
import androidx.compose.foundation.background
import app.pokihelp.feature.ranked.OneLineText
import androidx.compose.runtime.remember
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.components.CardKind
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.pokiColors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.MatchVerdict
import app.pokihelp.core.domain.brain.MetaMatchup
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.statusIcon
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.feature.teams.brainui.ActionRow
import app.pokihelp.feature.teams.brainui.ReasonLine
import app.pokihelp.feature.teams.brainui.ReasonList
import app.pokihelp.feature.teams.brainui.SampleTag
import app.pokihelp.ui.LocalAppContainer

/**
 * H13, route META_CHECK: the team against the top 20 tournament teams (wave 2). [onPlan] opens a sample team by index,
 * [onPlanFoe] a tournament team by its library key.
 */
@Composable
fun MetaCheckScreen(
    data: GameData, teamId: String, onPlan: (teamId: String, metaIndex: Int) -> Unit,
    onPlanFoe: (teamId: String, foe: String) -> Unit = { _, _ -> },
) {
    val container = LocalAppContainer.current
    val vm: MetaCheckViewModel = viewModel(
        key = "metacheck-$teamId-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                MetaCheckViewModel(savedTeams(container.teams.teams, container.teamSaver.pending), container.brainHub.brains(data, teamId), teamId, container.meta.tournaments)
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state
    if (s == null) SkeletonPage(Modifier.padding(screenPadding()))
    else MetaCheckContent(data, s, onPlan = { i -> s.foeKeys[i]?.let { onPlanFoe(teamId, it) } ?: onPlan(teamId, i) })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MetaCheckContent(data: GameData, state: MetaCheckUiState, modifier: Modifier = Modifier, onPlan: (metaIndex: Int) -> Unit) {
    // Expanded width: two cards a row (spec 11).
    val perRow = if (LocalWidthClass.current == WidthClass.Expanded) 2 else 1
    // Wave 3 item 6: the intro is behind the top bar's "?" (outside the list, so it stays while the hero scrolls away); the chip in
    // the hero still names where the teams come from.
    val intro = if (state.tournament) topIntro(state.matchups.size, state.matchups.firstOrNull()?.plan?.bring?.size ?: 4) else metaCheckIntro(LocalMetaSource.current)
    HelpInTopBar(remember(intro) { metaCheckHelp(intro) })
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), top = Rhythm.block, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        item {
            val x = MaterialTheme.pokiColors
            val c = MaterialTheme.colorScheme
            val good = state.matchups.count { it.verdict == MatchVerdict.GOOD }
            val bad = state.matchups.count { it.verdict == MatchVerdict.BAD }
            val band = when (metaCheckTone(good, bad)) { StatusTone.BAD -> c.errorContainer; StatusTone.GOOD -> x.successContainer; else -> c.outlineVariant }
            PixelCard(
                Modifier.fillMaxWidth(), kind = CardKind.Hero, band = band, contentPadding = PaddingValues(start = 18.dp, top = 10.dp, end = 12.dp, bottom = 12.dp), contentGap = 6.dp,
            ) {
                state.team?.let { OneLineText(teamLabel(it.name), style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant) }
                if (state.message == null) {
                    Text(state.summary, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.headline)
                    MatchupStrip(state.matchups)
                }
                // Always shown, as before: the chip names where the matchups come from.
                SampleTag()
                if (state.message != null) ReasonLine(Reason("meta:message", state.message))
            }
        }
        items(state.matchups.chunked(perRow), key = { row -> row.first().index }) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                row.forEach { MatchupCard(data, it, state.team?.slots.orEmpty(), state.tournament, Modifier.weight(1f), onPlan) }
                repeat(perRow - row.size) { Row(Modifier.weight(1f)) {} }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MatchupCard(data: GameData, m: MetaMatchup, mine: List<app.pokihelp.core.data.TeamSlot>, tournament: Boolean, modifier: Modifier, onPlan: (Int) -> Unit) {
    val tone = verdictTone(m.verdict)
    val icon = statusIcon(tone) // wave 3 item 7: the status system's glyphs, no grey minus
    PixelCard(modifier, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusBadge(m.verdict.label, icon, tone)
                OneLineText(m.team.name, Modifier.realName(m.team.name), style = MaterialTheme.pokiType.cardTitle) // wave 3 item 8: one line
            }
            val from = if (tournament) "tournament team" else LocalMetaSource.current.label.lowercase()
            PixelButton("Plan", { onPlan(m.index) }, style = PixelButtonStyle.Secondary, spokenText = "Plan this battle against ${m.team.name}, $from")
        }
        // The card's own 8dp gap spaces the sprites; no extra band above and below them (owner rule, 2026-12-26).
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            m.team.slots.forEach { s ->
                val sp = s.speciesId?.let(data.speciesById::get) ?: return@forEach
                SpriteSlot(sp.spriteId, sp.types.first(), 36.dp, contentDescription = displayName(sp))
            }
        }
        // Real teams are named at the top of the screen; sample ones say so on every card.
        if (!tournament && LocalMetaSource.current.isSample) SampleTag()
        BringLines(data, m, sixSlots(mine))
        ReasonList(m.reasons, max = 3)
    }
}

/** A matchup's tone in the status system: Good, Watch for even, Problem for bad. */
internal fun verdictTone(v: MatchVerdict): StatusTone = when (v) {
    MatchVerdict.GOOD -> StatusTone.GOOD
    MatchVerdict.EVEN -> StatusTone.WARN
    MatchVerdict.BAD -> StatusTone.BAD
}

/** The Meta check's "?" in the top bar: the intro that was a paragraph in the hero card, and how to read a card. */
internal fun metaCheckHelp(intro: String): HelpTopic = HelpTopic(
    "Meta check",
    listOf(intro, "Each card says Good, Even or Bad, which of yours to bring and who leads.", "Plan opens the battle plan against that team."),
)

/** Which 4 to bring: "Bring 4" over the lead pair and the back pair, in the body font (wave 2). */
@Composable
private fun BringLines(data: GameData, m: MetaMatchup, mine: List<app.pokihelp.core.data.TeamSlot>) {
    if (m.plan.bring.isEmpty()) return
    val (lead, back) = leadBackLines(data, m.plan, mine)
    val c = MaterialTheme.colorScheme
    Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("Bring ${m.plan.bring.size}", style = MaterialTheme.pokiType.cardTitle)
        Text(lead, style = MaterialTheme.pokiType.body)
        // Coach item 2: why this lead, in battle terms, and who stays home.
        leadWhyLine(m.plan)?.let { Text(it, style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        back?.let { Text(it, style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant) }
        homeLine(data, m.plan, mine)?.let { Text(it, style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant) }
    }
}

/** One mark per matchup in card order (Bad, Even, Good): fill, glyph and outline; the summary above speaks, so the strip is silent. */
@Composable
private fun MatchupStrip(matchups: List<MetaMatchup>) {
    val c = MaterialTheme.colorScheme
    val x = MaterialTheme.pokiColors
    Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        matchups.forEach { m ->
            val (fill, ink) = when (m.verdict) {
                MatchVerdict.GOOD -> x.successContainer to x.onSuccessContainer
                MatchVerdict.EVEN -> x.warningContainer to x.onWarningContainer
                MatchVerdict.BAD -> c.errorContainer to c.onErrorContainer
            }
            val icon = statusIcon(verdictTone(m.verdict))
            Box(Modifier.weight(1f).heightIn(min = 20.dp).background(fill).border(1.dp, c.outline), contentAlignment = Alignment.Center) {
                PixelImage(icon, 12.dp, null, tint = ink)
            }
        }
    }
}
