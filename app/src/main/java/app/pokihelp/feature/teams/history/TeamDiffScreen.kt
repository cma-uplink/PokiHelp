package app.pokihelp.feature.teams.history

import app.pokihelp.AppIdentity
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.brainui.ReasonList
import app.pokihelp.ui.LocalAppContainer
import kotlin.math.roundToInt

/** H15, route TEAM_DIFF (spec 10.5); [b] may be "now". */
@Composable
fun TeamDiffScreen(data: GameData, teamId: String, a: String, b: String) {
    val container = LocalAppContainer.current
    val vm: TeamDiffViewModel = viewModel(
        key = "teamdiff-$teamId-$a-$b-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                TeamDiffViewModel(
                    data, teamId, a, b, container.teams.teams, container.teamSaver.pending, container.teamHistory, container.brainHub.brains(data),
                )
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val score by vm.score.collectAsStateWithLifecycle()
    when (val s = state) {
        null -> SkeletonBlock(Modifier.fillMaxWidth().padding(screenPadding()).heightIn(min = 240.dp))
        DiffUi.TeamsUnreadable -> EmptyState(BittoPose.Error, "Teams couldn't be read", "Your saved teams are kept and were not changed. Close and reopen ${AppIdentity.APP_NAME}, then try again.")
        DiffUi.TeamMissing -> EmptyState(BittoPose.Error, "Team not found", "It may have been deleted.")
        DiffUi.VersionMissing -> EmptyState(BittoPose.NoResults, "Version not found", "It may be older than the 40 versions kept. Name a version to keep it.")
        is DiffUi.Ready -> TeamDiffContent(s, score, data)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeamDiffContent(state: DiffUi.Ready, score: ScoreChange?, data: GameData?, label: (Long) -> String = rememberTimeLabel()) {
    val c = MaterialTheme.colorScheme
    val body = MaterialTheme.pokiType.body
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(top = Rhythm.block, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        val header = "Version from ${label(state.fromAt)} → ${state.toAt?.let(label) ?: "Now"}"
        Text(header, Modifier.semantics { heading(); contentDescription = spokenArrows(header) }, style = MaterialTheme.pokiType.title)
        if (score != null) SectionCard("Team grade") {
            fun points(x: Double) = x.roundToInt()
            val line = "Score ${points(score.before.total)} → ${points(score.after.total)}"
            Text(line, Modifier.clearAndSetSemantics { contentDescription = spokenArrows(line) }, style = MaterialTheme.pokiType.numberDense)
            if (score.before.grade != null || score.after.grade != null) {
                val (was, now) = score.before.grade?.label to score.after.grade?.label
                // A grade needs six Pokémon, so one side can have none.
                val g = when {
                    was == null -> "Grade $now (none before: fewer than 6 Pokémon)"
                    now == null -> "No grade now: fewer than 6 Pokémon (was $was)"
                    else -> "Grade $was → $now"
                }
                Text(g, Modifier.clearAndSetSemantics { contentDescription = spokenArrows(g) }, style = body)
            }
            ReasonList(score.reasons, 3)
        }
        if (state.diff.isEmpty) Text("No changes", style = body)
        if (state.diff.team.isNotEmpty()) SectionCard("Team") { state.diff.team.forEach { ChangeLine(it) } }
        state.diff.slots.forEach { slot ->
            PixelCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    data?.speciesById?.get(slot.speciesId)?.let { SpriteSlot(it.spriteId, it.types.first(), Sprites.row, shiny = slot.shiny, contentDescription = null) }
                    Text(breakAfterHyphen(slot.name), Modifier.weight(1f).realName(slot.name), style = MaterialTheme.pokiType.cardTitle)
                }
                slot.changes.forEach { ChangeLine(it) }
            }
        }
        if (state.diff.unchanged > 0) Text(
            "${state.diff.unchanged} Pokémon unchanged", style = body, color = c.onSurfaceVariant,
        )
    }
}

/** Tag word + "Item: Life Orb → Choice Scarf"; read as one line with "to" for the arrow. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChangeLine(change: Change) {
    val icon = when (change.kind) {
        ChangeKind.ADDED -> PixelIcons.plus
        ChangeKind.REMOVED -> PixelIcons.minus
        ChangeKind.CHANGED -> PixelIcons.swap
    }
    val text = if (change.field == "Pokémon") change.text else "${change.field.replaceFirstChar(Char::uppercase)}: ${change.text}"
    FlowRow(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "${change.kind.word}, ${spokenArrows(text)}" },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        StatusBadge(change.kind.word, icon, StatusTone.NEUTRAL)
        Text(text, style = MaterialTheme.pokiType.body)
    }
}

@Composable
private fun DiffSamples() {
    val t = Team("t", "Rain")
    val diff = TeamDiff(
        listOf(Change(ChangeKind.CHANGED, "name", "Rain → Rain v2")),
        listOf(SlotDiff(0, "garchomp", "Garchomp", listOf(Change(ChangeKind.CHANGED, "item", "Life Orb → Choice Scarf"), Change(ChangeKind.ADDED, "move", "Rock Slide")))),
        4,
    )
    TeamDiffContent(DiffUi.Ready(1, null, t, t, diff), null, null, label = { "Today 14:32" })
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun DiffLight() = PokiHelpTheme(darkTheme = false) { Surface { DiffSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun DiffDark() = PokiHelpTheme(darkTheme = true) { Surface { DiffSamples() } }
