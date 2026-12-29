package app.pokihelp.feature.builder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.BottomActionBar
import app.pokihelp.core.designsystem.components.GradeSize
import app.pokihelp.core.designsystem.components.GradeTile
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.RadioMark
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.brain.improveClash
import app.pokihelp.core.domain.builder.BuilderRequest
import app.pokihelp.core.domain.builder.FinishedTeam
import app.pokihelp.feature.teams.brainui.EngineApply
import app.pokihelp.feature.teams.brainui.EngineChangeRow
import app.pokihelp.feature.teams.brainui.EngineFailed
import app.pokihelp.feature.teams.brainui.EngineLinkRow
import app.pokihelp.feature.teams.brainui.EngineProgress
import app.pokihelp.feature.teams.brainui.EngineTimeout
import app.pokihelp.feature.teams.brainui.EngineWayOn
import app.pokihelp.feature.teams.brainui.MarkedLine
import app.pokihelp.feature.teams.brainui.ScoreHeadline
import app.pokihelp.feature.teams.brainui.SixStrip
import app.pokihelp.feature.teams.brainui.gradeView
import app.pokihelp.feature.teams.brainui.scorePair
import app.pokihelp.feature.teams.brainui.shownReasons
import app.pokihelp.feature.teams.page.TEAM_CHANGED
import app.pokihelp.feature.teams.page.changeLine
import app.pokihelp.feature.teams.page.changeReasons
import app.pokihelp.feature.teams.page.shortReason

internal const val NOW_BEATS = "Now beats"
internal const val GIVES_UP = "Gives up"
internal const val CHANGES = "Changes"
internal const val MORE_TO_DO = "More you could do"
internal const val ALL_TICKED = "With all ticked"
internal const val NOTHING_BETTER = "Nothing scored higher than your team."
internal const val EVERYTHING_LOCKED = "Everything is locked, so nothing can change."
internal const val BUILDER_FAILED = "The search can't run right now. Your team is not changed."
internal const val SCORE_FAILED = "The score of these changes can't be worked out right now."
internal const val KEEP_LOOKING = "Keep looking"
internal const val NO_TEAM = "No team fits these limits. Allow more and try again."
internal const val APPLY_CHANGES = "Apply"
internal const val USE_TEAM = "Use this team"

/** What the result page can ask for. [onApply] gets the team to put in, once; [onStart] a changed request. */
class BuilderActions(
    val onTick: (Int) -> Unit = {}, val onApply: (List<TeamSlot>) -> Unit = {}, val onCancel: () -> Unit = {}, val onKeepLooking: () -> Unit = {},
    val onNotForMe: (String, NotForMe) -> Unit = { _, _ -> }, val onOwn: (String) -> Unit = {}, val onCloseOwn: (better: Boolean) -> Unit = {},
    val onPickTeam: (Int) -> Unit = {}, val onSettle: (BuilderRequest) -> Unit = {}, val onStart: (BuilderRequest) -> Unit = {}, /** The same question for the team as it is now. */ val onAgain: () -> Unit = {},
)

/**
 * The builder's answer as a page: the search at work, the old and new grade with what it wins and what it costs, the changes to tick, the
 * choice for a place, or whole teams. [BuilderUi.Ask] draws nothing: the caller shows [BuilderSheet] then.
 */
@Composable
fun BuilderResultPage(ui: BuilderUi, data: GameData, act: BuilderActions, modifier: Modifier = Modifier, usage: @Composable () -> BestUsage? = { AppUsage(data) }) =
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        when (ui) {
            is BuilderUi.Ask -> {}
            is BuilderUi.Settle -> SettleSheet(ui, data, act.onSettle, act.onStart, act.onCancel)
            is BuilderUi.AllLocked -> Page { AllLockedBody(ui, data, act) }
            is BuilderUi.Working -> Page {
                EngineProgress(ui.progress.trying ?: "Looking at your team", null, ui.progress.share, act.onCancel, stop = "Cancel", stopSpoken = "Cancel the search. Your team is not changed")
            }
            is BuilderUi.Failed -> Page { EngineFailed(BUILDER_FAILED, act.onKeepLooking) }
            is BuilderUi.Done -> DonePage(ui, data, act, usage)
            is BuilderUi.Teams -> TeamsPage(ui, data, act)
        }
    }

/** The page's column, never wider than reads well, over its [bar]. */
@Composable
private fun Page(bar: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize().widthIn(max = MaxContentWidth)) {
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(top = Spacing.sm, bottom = Spacing.md), content = content)
    bar?.invoke()
}

@Composable
private fun AllLockedBody(ui: BuilderUi.AllLocked, data: GameData, act: BuilderActions) {
    var locks by rememberSaveable { mutableStateOf(false) }
    MarkedLine(EVERYTHING_LOCKED, StatusTone.WARN, Modifier.padding(bottom = 12.dp))
    EngineWayOn(CHANGE_LOCKS, { locks = true })
    if (locks) LocksEditor(ui.request, data, act.onStart) { locks = false }
}

@Composable
private fun DonePage(ui: BuilderUi.Done, data: GameData, act: BuilderActions, usage: @Composable () -> BestUsage?) {
    val r = ui.result
    val next = remember(ui.request, ui.rows, ui.ticked) { applyChanges(ui.request.slots, ui.chosen) }
    val clash = remember(next) { improveClash(data, next, ui.request.slots) }
    var picking by rememberSaveable { mutableStateOf(false) }
    Page(bar = if (ui.ticked.isEmpty()) null else ({ BottomActionBar { EngineApply({ act.onApply(next) }, Modifier.weight(1f), label = APPLY_CHANGES, blocked = clash) } })) {
        if (ui.teamChanged) TeamChanged(act.onAgain)
        if (ui.place == null && r.changes.isEmpty()) r.verdict.let { MarkedLine(it ?: NOTHING_BETTER, StatusTone.GOOD, Modifier.padding(bottom = Spacing.xs)) }
        if (ui.place == null) GradeChange(r.before, ui.score, ui.scoreFailed)
        r.beaten?.let { (won, of) -> MarkedLine("Beats $won of your $of", if (won == of) StatusTone.GOOD else StatusTone.WARN) }
        r.lockCost?.let { MarkedLine(it, StatusTone.WARN) }
        // These lines are about all the changes together, so they step back when some are off.
        val note = ALL_TICKED.takeIf { !ui.asFound }
        Lines(NOW_BEATS, r.gains, StatusTone.GOOD, note)
        Lines(GIVES_UP, r.costs, StatusTone.BAD, note)
        if (r.changes.isNotEmpty()) Rows(CHANGES, r.changes, 0, ui.ticked, act.onTick)
        if (r.changes.isNotEmpty()) r.verdict?.let { MarkedLine(it, StatusTone.NEUTRAL, Modifier.padding(top = Spacing.sm)) }
        if (r.timedOut) EngineTimeout(KEEP_LOOKING, act.onKeepLooking, spoken = "Keep looking for more")
        ui.choice?.let { c ->
            Column(Modifier.padding(top = if (ui.place == null) Spacing.lg else 0.dp)) {
                ChoiceCards(c, data, { act.onApply(it.slots) }, { p, why -> act.onNotForMe(p.speciesId, why) }, { picking = true })
            }
        }
        if (ui.choosing) EngineProgress("Looking for the next one", null, null, null)
        if (r.more.isNotEmpty()) Rows(MORE_TO_DO, r.more, r.changes.size, ui.ticked, act.onTick)
    }
    if (picking) PickSpeciesDialog(OWN_CHOICE, data, usage, act.onOwn) { picking = false }
    ui.own?.let { own -> OwnChoiceSheet(own, ui.request.slots, data, { v -> v.slots?.let(act.onApply) }, { act.onCloseOwn(true) }, { act.onOwn(own.speciesId) }, { act.onCloseOwn(false) }) }
}

/** The team was edited since: nothing was applied, and one tap asks again. */
@Composable
private fun TeamChanged(onAgain: () -> Unit) = EngineTimeout("Run again", onAgain, words = TEAM_CHANGED.substringBefore(". ") + ". Nothing was applied.")

/** The old grade, the new one, and the score of exactly what is ticked: "…" while it is worked out, never the old number. */
@Composable
internal fun GradeChange(before: TeamScore, after: TeamScore?, failed: Boolean) {
    val old = gradeView(before)
    val new = after?.let(::gradeView)
    val t = MaterialTheme.pokiType
    val same = after != null && scorePair(before.total, after.total).let { (a, b) -> a == b }
    val spoken = when {
        failed -> SCORE_FAILED
        new == null -> "${old.spoken}. Working out the new score"
        same -> old.spoken
        else -> "${old.spoken}, to ${new.spoken}"
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = Spacing.xs).clearAndSetSemantics { heading(); liveRegion = LiveRegionMode.Polite; contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        GradeTile(old.square, old.tone, GradeSize.Small)
        if (!same) {
            PixelGlyph(Glyphs.arrowRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            GradeTile(new?.square ?: if (failed) "–" else "…", new?.tone ?: StatusTone.NEUTRAL, GradeSize.Small)
        }
        Column(Modifier.weight(1f).padding(start = Spacing.xs)) {
            if (after != null) ScoreHeadline(before.total, after.total, gain = true)
            else Text(if (failed) SCORE_FAILED else "Team score …", style = if (failed) t.body else t.title)
        }
    }
}

/** What it wins or what it costs, three lines at first. */
@Composable
private fun Lines(title: String, lines: List<String>, tone: StatusTone, note: String?) {
    if (lines.isEmpty()) return
    var all by rememberSaveable(title) { mutableStateOf(false) }
    SectionLabel(title, Modifier.padding(top = 12.dp), caption = note)
    val rest = lines.size - LINES
    (if (all || rest == 1) lines else lines.take(LINES)).forEach { MarkedLine(it, tone, Modifier.padding(bottom = 2.dp)) }
    if (rest > 1) EngineLinkRow(if (all) "Show fewer" else "Show $rest more", null, { all = !all }, open = all)
}

private const val LINES = 3

@Composable
private fun Rows(title: String, rows: List<Change>, from: Int, ticked: Set<Int>, onTick: (Int) -> Unit) {
    SectionLabel(title, Modifier.padding(top = 16.dp))
    rows.forEachIndexed { i, c -> ChangeLine(c, from + i in ticked) { onTick(from + i) } }
}

/** One change: closed, up to two wins and the first cost; open, every reason in full. */
@Composable
private fun ChangeLine(c: Change, checked: Boolean, onToggle: () -> Unit) {
    var open by rememberSaveable(changeLine(c)) { mutableStateOf(false) }
    val all = remember(c) { changeReasons(c) }
    EngineChangeRow(
        c.who, c.from, c.to, c.gain, checked, { onToggle() }, reasons = if (open) all else shownReasons(all, gains = 2).map(::shortReason),
        caption = if (open) c.source else c.source?.substringBefore(" · "), open = open, onOpen = { open = !open },
    )
    PixelDivider()
}

@Composable
private fun TeamsPage(ui: BuilderUi.Teams, data: GameData, act: BuilderActions) {
    val teams = ui.result.teams
    Page(bar = if (teams.isEmpty()) null else ({ BottomActionBar { EngineApply({ act.onApply(teams[ui.picked].slots) }, Modifier.weight(1f), label = USE_TEAM) } })) {
        if (ui.teamChanged) TeamChanged(act.onAgain)
        if (teams.isEmpty()) MarkedLine(ui.result.fewer ?: NO_TEAM, StatusTone.WARN)
        Column(Modifier.selectableGroup()) {
            teams.forEachIndexed { i, team -> FinishedRow(team, data, i == ui.picked, teams.size > 1) { act.onPickTeam(i) }; PixelDivider() }
        }
        if (teams.isNotEmpty()) ui.result.fewer?.let { Text(it, Modifier.padding(vertical = Spacing.sm), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (ui.result.timedOut) EngineTimeout(KEEP_LOOKING, act.onKeepLooking, spoken = "Keep looking for more teams")
        if (teams.isEmpty() && !ui.result.timedOut) EngineWayOn("Change the limits", act.onCancel, modifier = Modifier.padding(top = 12.dp))
    }
}

/** One finished team: grade, how it plays, the six; the picked one also says what it beats and its risks. */
@Composable
private fun FinishedRow(team: FinishedTeam, data: GameData, picked: Boolean, radio: Boolean, onPick: () -> Unit) = Column(Modifier.fillMaxWidth().padding(vertical = Spacing.sm)) {
    val view = gradeView(team.score)
    val t = MaterialTheme.pokiType
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).then(if (radio) Modifier.selectable(picked, role = Role.RadioButton, onClick = onPick) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (radio) RadioMark(picked)
        GradeTile(view.square, view.tone, GradeSize.Small)
        Column(Modifier.weight(1f)) {
            Text(team.plays, style = t.cardTitle)
            Text(view.headline, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    SixStrip(team.slots, data, Modifier.padding(top = Spacing.xs, bottom = 12.dp)) // the items stand 8dp out of the pictures
    team.differs?.let { Text(it, style = t.body) }
    if (picked) {
        team.beats.forEach { MarkedLine(it, StatusTone.GOOD) }
        team.risks.forEach { MarkedLine(it, StatusTone.BAD) }
    }
}
