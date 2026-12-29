package app.pokihelp.feature.teams.page

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.data.meta.LocalMetaSource
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.GradeSize
import app.pokihelp.core.designsystem.components.GradeTile
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.PixelTopAppBar
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.statusGlyph
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.core.domain.brain.PartScore
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.teams.brainui.EngineLinkRow
import app.pokihelp.feature.teams.brainui.ReasonList
import app.pokihelp.feature.teams.brainui.TeamsRow
import app.pokihelp.feature.teams.brainui.gainText
import app.pokihelp.feature.teams.brainui.gradeView
import app.pokihelp.feature.teams.brainui.gradedAgainst
import app.pokihelp.feature.teams.brainui.pointsText
import app.pokihelp.feature.teams.brainui.teamsRowShows
import app.pokihelp.feature.teams.brainui.usesSampleThreats

/** One part of the grade as its row shows it: its points in words, the share won (null: a part that only takes points away) and one reason. */
internal class PartRow(val part: PartScore, val points: String, val share: Float?, val tone: StatusTone, val reason: String?)

/** The parts that lost points, most first, then those at full points. A part that only takes points away shows while it does. */
internal fun partRows(score: TeamScore): Pair<List<PartRow>, List<PartRow>> {
    fun full(p: PartScore) = pointsText(p.points) == pointsText(p.max)
    val (whole, lost) = score.parts.filter { it.max > 0 || it.points < 0 }.partition(::full)
    return lost.sortedByDescending { it.max - it.points }.map { row(it, false) } to whole.map { row(it, true) }
}

private fun row(p: PartScore, full: Boolean): PartRow {
    val share = if (p.max > 0) (p.points / p.max).toFloat().coerceIn(0f, 1f) else null
    val tone = when { full -> StatusTone.GOOD; share == null || share < 0.5f -> StatusTone.BAD; else -> StatusTone.WARN }
    val reason = if (full) p.reasons.firstOrNull { it.tone == Tone.GOOD } else p.reasons.filter { it.points < 0 || it.tone == Tone.BAD || it.tone == Tone.WARN }.minByOrNull { it.points }
    return PartRow(p, if (p.max > 0) "${pointsText(p.points)}/${pointsText(p.max)}" else gainText(p.points), share, tone, (reason ?: p.reasons.firstOrNull())?.text)
}

/** The tab where [part] can be put right; the Summary for what no other tab is about. */
internal fun tabOf(part: Part): TeamTab = when (part) {
    Part.TYPE_BALANCE -> TeamTab.DEFENSE
    Part.COVERAGE, Part.POWER, Part.SPREAD -> TeamTab.OFFENSE
    Part.THREATS, Part.META_TEAMS -> TeamTab.THREATS
    Part.SPEED_CONTROL -> TeamTab.SPEED
    else -> TeamTab.SUMMARY
}

private val SCORE_HELP = HelpTopic(
    "Score details",
    listOf(
        "The grade adds up what the team does against the foes it is graded against, part by part.",
        "Points lost come first, the biggest loss at the top.",
        "Tap a part to open the tab where it can be fixed.",
        "The score compares teams. It is not a chance to win.",
    ),
)

/**
 * What the grade is made of (B13), a page in the team page's place: the score, the parts that lost points, the parts at full points, every
 * reason, and what it was judged by. A tap on a part opens its tab ([onTab]). [left]: choices still open, so the grade isn't final.
 * [onFit]: Fit whole team, null when it can't run. [against]: the "vs Top 20" button. [sources]: the credits under it all.
 */
@Composable
internal fun ScoreDetailsPage(
    score: TeamScore, threats: BrainThreats?, left: Int, teams: List<Pair<String, String>>, onFit: (() -> Unit)?, onTab: (TeamTab) -> Unit, onBack: () -> Unit,
    sources: List<SourceParts> = emptyList(), against: @Composable () -> Unit = {},
) {
    BackHandler(onBack = onBack)
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val rows = remember(score) { partRows(score) }
    val sample = threats?.isSample ?: LocalMetaSource.current.isSample
    var all by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        PixelTopAppBar("Score details", navigationIcon = { PixelIconButton(PixelIcons.back, "Back", onBack, Modifier.padding(start = screenPadding() - 12.dp), boxed = false) }, help = SCORE_HELP)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(bottom = Spacing.lg)) {
            val view = gradeView(score)
            val large = isLargeText()
            Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(bottom = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                GradeTile(score.grade?.name ?: "${score.filled}/$TEAM_SIZE", if (score.grade != null) view.tone else StatusTone.NEUTRAL, GradeSize.Large)
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(view.headline.substringAfter(" · "), style = t.title)
                    Text((threats?.let(::gradedAgainst) ?: LocalMetaSource.current.let { gradedAgainst(it.isSample, it.teams) }).removeSuffix("."), style = t.body, color = soft)
                    if (left > 0 && score.grade != null) Text("Not final: $left ${if (left == 1) "thing is" else "things are"} left to do.", style = t.caption, color = soft)
                }
                if (!large) against()
            }
            if (large) Box(Modifier.fillMaxWidth().padding(bottom = Spacing.sm), contentAlignment = Alignment.CenterEnd) { against() }
            PixelDivider()
            PartSection("Points lost", rows.first, onTab, Spacing.sm)
            PartSection("Full points", rows.second, onTab, 12.dp)
            PixelDivider()
            EngineLinkRow("Every reason", null, { all = !all }, open = all)
            if (all) score.parts.filter { it.reasons.isNotEmpty() }.forEach { p ->
                Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(p.part.label, style = t.cardTitle)
                    ReasonList(p.reasons)
                }
            }
            if (usesSampleThreats(score) && teamsRowShows(threats, teams.size, sample)) { PixelDivider(); TeamsRow(threats, teams) }
            if (onFit != null) PixelButton(FIT_ALL, onFit, Modifier.fillMaxWidth().padding(top = Spacing.sm), PixelButtonStyle.Secondary, spokenText = FIT_ALL_SPOKEN)
            sources.forEach { SourceLine(it.label, it.source, it.url, Modifier.padding(top = Spacing.sm)) }
        }
    }
}

@Composable
private fun PartSection(title: String, rows: List<PartRow>, onTab: (TeamTab) -> Unit, above: Dp) {
    if (rows.isEmpty()) return
    SectionLabel(title, Modifier.padding(top = above))
    rows.forEachIndexed { i, r -> if (i > 0) PixelDivider(); PartLine(r) { onTab(tabOf(r.part.part)) } }
}

/** One part: its name and one reason, the bar, and its mark with "20/26". */
@Composable
private fun PartLine(r: PartRow, onClick: () -> Unit) {
    val t = MaterialTheme.pokiType
    val won = if (r.share == null) r.points else "${pointsText(r.part.points)} of ${pointsText(r.part.max)}"
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) { contentDescription = listOfNotNull(r.part.part.label, won, r.reason).joinToString(", ") }
            .pixelClickable(role = Role.Button, onClickLabel = "Open ${tabOf(r.part.part).label}", onClick = onClick).padding(top = 5.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(r.part.part.label, style = t.cardTitle)
            r.reason?.let { Text(it, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        r.share?.let { PixelProgressBar(it, Modifier.width(72.dp).clearAndSetSemantics {}) }
        Row(Modifier.widthIn(min = 58.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
            statusGlyph(r.tone)?.let { PixelGlyph(it, height = 9.dp, tint = statusInk(r.tone)) }
            Text(r.points, style = t.numberDense, maxLines = 1, softWrap = false)
        }
    }
}
