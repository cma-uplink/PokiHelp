package app.pokihelp.feature.battle

import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.feature.teams.teamLabel
import androidx.compose.ui.text.style.TextOverflow
import app.pokihelp.core.data.meta.metaCheckIntro
import app.pokihelp.core.data.meta.LocalMetaSource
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
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.MatchVerdict
import app.pokihelp.core.domain.brain.MetaMatchup
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.brainui.ActionRow
import app.pokihelp.feature.teams.brainui.ReasonLine
import app.pokihelp.feature.teams.brainui.ReasonList
import app.pokihelp.feature.teams.brainui.SampleTag
import app.pokihelp.ui.LocalAppContainer

/** H13, route META_CHECK. */
@Composable
fun MetaCheckScreen(data: GameData, teamId: String, onPlan: (teamId: String, metaIndex: Int) -> Unit) {
    val container = LocalAppContainer.current
    val vm: MetaCheckViewModel = viewModel(
        key = "metacheck-$teamId-${data.dataVersion}",
        factory = viewModelFactory {
            initializer { MetaCheckViewModel(savedTeams(container.teams.teams, container.teamSaver.pending), container.brainHub.brains(data), teamId) }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state
    if (s == null) SkeletonBlock(Modifier.fillMaxWidth().padding(screenPadding()).height(240.dp))
    else MetaCheckContent(data, s, onPlan = { onPlan(teamId, it) })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MetaCheckContent(data: GameData, state: MetaCheckUiState, modifier: Modifier = Modifier, onPlan: (metaIndex: Int) -> Unit) {
    // Expanded width: two cards a row (spec 11).
    val perRow = if (LocalWidthClass.current == WidthClass.Expanded) 2 else 1
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), top = Rhythm.block, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        item {
            SectionCard("Your team", trailing = { SampleTag() }) {
                state.team?.let { Text(teamLabel(it.name), style = MaterialTheme.pokiType.cardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                Text(metaCheckIntro(LocalMetaSource.current), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (state.message != null) ReasonLine(Reason("meta:message", state.message))
                else Text(state.summary, style = MaterialTheme.pokiType.cardTitle)
            }
        }
        items(state.matchups.chunked(perRow), key = { row -> row.first().index }) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                row.forEach { MatchupCard(data, it, Modifier.weight(1f), onPlan) }
                repeat(perRow - row.size) { Row(Modifier.weight(1f)) {} }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MatchupCard(data: GameData, m: MetaMatchup, modifier: Modifier, onPlan: (Int) -> Unit) {
    val (icon, tone) = when (m.verdict) {
        MatchVerdict.GOOD -> PixelIcons.check to StatusTone.GOOD
        MatchVerdict.EVEN -> PixelIcons.minus to StatusTone.WARN
        MatchVerdict.BAD -> PixelIcons.warn to StatusTone.BAD
    }
    SectionCard(null, modifier) {
        // The action sits on the name row as a compact button (density pass: six big primary buttons were heavy).
        ActionRow("Plan", { onPlan(m.index) }, spokenButton = "Plan this battle against ${m.team.name}, ${LocalMetaSource.current.label.lowercase()}", below = {
            Column(Modifier.padding(top = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Rhythm.item)) {
                // Real teams are named at the top of the screen; sample ones say so on every card.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), itemVerticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(m.verdict.label, icon, tone)
                    if (LocalMetaSource.current.isSample) SampleTag()
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    m.team.slots.forEach { s ->
                        val sp = s.speciesId?.let(data.speciesById::get) ?: return@forEach
                        SpriteSlot(sp.spriteId, sp.types.first(), Sprites.inline, contentDescription = displayName(sp))
                    }
                }
                ReasonList(m.reasons, max = 2)
            }
        }) {
            Text(m.team.name, Modifier.realName(m.team.name), style = MaterialTheme.pokiType.cardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
