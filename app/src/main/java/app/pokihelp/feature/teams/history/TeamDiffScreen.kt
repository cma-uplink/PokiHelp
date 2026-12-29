package app.pokihelp.feature.teams.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.ChangeNumber
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.GradeSize
import app.pokihelp.core.designsystem.components.GradeTile
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.feature.teams.brainui.ReasonList
import app.pokihelp.feature.teams.brainui.gradeView
import app.pokihelp.feature.teams.page.FoldRow
import app.pokihelp.ui.LocalAppContainer
import kotlin.math.roundToInt

/** H15, route TEAM_DIFF (THa); [b] is a version's id or "now". Against now it can be restored. */
@Composable
fun TeamDiffScreen(data: GameData, teamId: String, a: String, b: String) {
    val container = LocalAppContainer.current
    val vm: TeamDiffViewModel = viewModel(
        key = "teamdiff-$teamId-$a-$b-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                TeamDiffViewModel(
                    data, teamId, a, b, container.teams.teams, container.teamSaver.pending, container.teamHistory, container.brainHub.brains(data, teamId),
                )
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val score by vm.score.collectAsStateWithLifecycle()
    val scoreFailed by vm.scoreFailed.collectAsStateWithLifecycle()
    val history = historyViewModel(data, teamId)
    val versions by history.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    HistoryMessages(history, snackbar)
    val label = rememberTimeLabel()
    val version = versions?.versions?.firstOrNull { it.id == a }
    Box(Modifier.fillMaxSize()) {
        when (val s = state) {
            null -> SkeletonPage(Modifier.padding(screenPadding()))
            DiffUi.TeamsUnreadable -> EmptyState(BittoPose.Error, "Teams couldn't be read", "Your saved teams are kept and were not changed. Close and reopen ${AppIdentity.APP_NAME}, then try again.")
            DiffUi.TeamMissing -> EmptyState(BittoPose.Error, "Team not found", "It may have been deleted.")
            DiffUi.VersionMissing -> EmptyState(BittoPose.NoResults, "Version not found", "It may be older than the 40 versions kept. Name a version to keep it.")
            is DiffUi.Ready -> TeamDiffContent(s, score, data, label, onRestore = if (b == "now" && version != null && !s.diff.isEmpty) ({ history.restore(version, label(version.at)) }) else null, scoreFailed = scoreFailed)
        }
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

/** Before and after with grade and score, then one block for the team's own changes and one for each changed Pokémon, and "Restore this version" ([onRestore], null hides it). [scoreFailed]: there will be no score, so none is waited for. */
@Composable
fun TeamDiffContent(state: DiffUi.Ready, score: ScoreChange?, data: GameData?, label: (Long) -> String = rememberTimeLabel(), onRestore: (() -> Unit)? = null, scoreFailed: Boolean = false) {
    var why by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(top = Spacing.xs, bottom = Spacing.lg)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 72.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            Side(label(state.fromAt), score?.before, scoreFailed, Modifier.weight(1f)) {}
            PixelGlyph(Glyphs.arrowRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Side(state.toAt?.let(label) ?: "Now", score?.after, scoreFailed, Modifier.weight(1f)) {
                val gain = score?.let { it.after.total.roundToInt() - it.before.total.roundToInt() }
                if (gain != null) ChangeNumber(if (gain > 0) "+$gain" else if (gain < 0) "−${-gain}" else "±0", if (gain == 0) null else gain > 0, style = MaterialTheme.pokiType.label)
            }
        }
        noGradeWords(score, scoreFailed, label(state.fromAt), state.toAt?.let(label) ?: "Now").forEach {
            Text(it, Modifier.padding(bottom = Spacing.xs), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PixelDivider()
        if (state.diff.isEmpty) Text("No changes", Modifier.padding(vertical = Spacing.md), style = MaterialTheme.pokiType.body)
        else {
            SectionLabel("Changes", Modifier.padding(top = Spacing.sm))
            if (state.diff.team.isNotEmpty()) DiffBlock("Team", null, diffLines(state.diff.team))
            state.diff.slots.forEach { s ->
                DiffBlock(s.name, data?.speciesById?.get(s.speciesId)?.let { sp -> { SpriteSlot(sp.spriteId, sp.types.first(), Sprites.row, shiny = s.shiny, contentDescription = null) } }, diffLines(s.changes))
            }
            unchangedWords(state.diff.unchanged)?.let { Text(it, Modifier.padding(vertical = Spacing.sm), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (score != null && score.reasons.isNotEmpty()) {
            FoldRow("Why the score changed", why, { why = !why }, strong = false)
            if (why) ReasonList(score.reasons, 3)
        }
        if (onRestore != null) PixelButton("Restore this version", onRestore, Modifier.fillMaxWidth().padding(top = Spacing.md), PixelButtonStyle.Secondary)
    }
}

/** Why a side of the comparison has no grade: too few Pokémon, or a score that can't be worked out ([failed]). */
internal fun noGradeWords(score: ScoreChange?, failed: Boolean, from: String, to: String): List<String> = when {
    score != null -> listOf(from to score.before, to to score.after).filter { it.second.grade == null }.map { (name, s) -> "$name: no grade with ${s.filled} of $TEAM_SIZE Pokémon" }
    failed -> listOf("The score can't be worked out right now.")
    else -> emptyList()
}

/** "4 Pokémon unchanged"; null for none. */
internal fun unchangedWords(n: Int): String? = if (n > 0) "$n Pokémon unchanged" else null

/** One side of the head: when, its grade and score ("–" when there is none to come), and what stands after the score ([end]). A team under six has its count in the tile. */
@Composable
private fun Side(name: String, score: TeamScore?, failed: Boolean, modifier: Modifier, end: @Composable RowScope.() -> Unit) = Column(modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
    Text(name, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Row(Modifier.heightIn(min = 40.dp).semantics { if (score != null) contentDescription = gradeView(score).spoken }, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        if (score == null && failed) GradeTile("–", StatusTone.NEUTRAL, GradeSize.Small)
        else if (score == null) SkeletonBlock(Modifier.size(40.dp), PixelShapes.c2)
        else {
            GradeTile(score.grade?.name ?: "${score.filled}/$TEAM_SIZE", if (score.grade == null) StatusTone.NEUTRAL else gradeView(score).tone, GradeSize.Small)
            Text("${score.total.roundToInt()}", style = MaterialTheme.pokiType.numberMid)
        }
        end()
    }
}

/** One Pokémon's changes (or the team's own, without a sprite): the old value soft, the new one in ink. TalkBack: the name, then each line. */
@Composable
private fun DiffBlock(name: String, sprite: (@Composable () -> Unit)?, lines: List<DiffLine>) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        sprite?.invoke()
        Column(Modifier.weight(1f).padding(top = 1.dp), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(name, style = t.cardTitle)
            lines.forEach { l ->
                val alone = l.what == "Pokémon" && (l.from == null || l.to == null) // the block's name says which
                val from = if (alone) null else l.from ?: if (l.to != null && l.what in FIELDS_ALONE) null else l.what?.let { "No $it" }
                val to = if (alone) (if (l.from == null) "Added" else "Removed") else l.to ?: l.what?.let { "No $it" }.orEmpty()
                Row(Modifier.clearAndSetSemantics { contentDescription = if (from == null) to else "$from to $to" }, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    if (from != null) { Text(from, Modifier.weight(1f, fill = false), style = t.body, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis); PixelGlyph(Glyphs.arrowRight, tint = soft) }
                    Text(if (from == null && l.what == "note") "Notes $to" else to, Modifier.weight(1f, fill = false), style = t.body, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    PixelDivider()
}

/** Parts whose new value stands alone: there is no "No note" before it. */
private val FIELDS_ALONE = setOf("note")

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
