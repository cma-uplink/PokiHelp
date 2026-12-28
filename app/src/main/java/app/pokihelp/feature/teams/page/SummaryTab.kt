package app.pokihelp.feature.teams.page

import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.text.font.FontWeight
import app.pokihelp.feature.teams.brainui.ScoreDetailsCard
import androidx.compose.runtime.produceState
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.GamePlan
import app.pokihelp.core.domain.brain.Invite
import app.pokihelp.core.domain.brain.Invites
import app.pokihelp.core.domain.brain.gamePlan
import app.pokihelp.core.domain.brain.invites
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import app.pokihelp.feature.teams.teamLabel
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import app.pokihelp.core.designsystem.components.PixelProgressBar
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.feature.ranked.OneLineText
import androidx.compose.foundation.layout.Box
import app.pokihelp.core.designsystem.components.PixelButtonSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.data.meta.sourceLabel
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.CheckKind
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.statusIcon
import app.pokihelp.feature.teams.brainui.ExpandHeader
import app.pokihelp.feature.teams.brainui.StatusGlyph
import app.pokihelp.feature.teams.brainui.toneInk
import androidx.compose.ui.text.style.TextOverflow
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.feature.teams.brainui.BrainMessage
import app.pokihelp.feature.teams.brainui.ReasonLine
import app.pokihelp.feature.teams.megaInfo
import app.pokihelp.feature.teams.brainui.EDITOR_BRAIN_READY
import app.pokihelp.feature.teams.brainui.Fixes
import app.pokihelp.feature.teams.brainui.GradeCard
import app.pokihelp.feature.teams.brainui.SuggestPokemonButton
import app.pokihelp.feature.teams.brainui.rememberEditorBrain
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.rememberFeedback

/**
 * The grade, what the other tabs found, what the team brings and what is left to do. A headline opens its tab ([onTab]); a line
 * left to do opens its slot ([onEdit]) at that field, or the picker when the slot is empty. The grade and the checks are cards;
 * the rest are page sections with a divider between them, the slot editor's look. Where the numbers come from is said once, in
 * the footer ([summarySources]).
 */
@Composable
internal fun SummaryTab(
    analysis: TeamAnalysis, data: GameData?, state: TeamEditorUiState, actions: TeamEditorActions, nav: TeamPageNav,
    onEdit: (slot: Int, SheetField?) -> Unit, onTab: (TeamTab) -> Unit, choices: FoeChoices = FoeChoices(),
) {
    val part = analysis.summary ?: return
    UpdatingText(analysis.pending.any { it != TeamTab.SPEED && it != TeamTab.DAMAGE }) // the headlines repeat three other tabs
    if (EDITOR_BRAIN_READY) {
        val teams = data?.let { d -> analysis.input.brain?.context?.metaTeams.orEmpty().map { teamLabel(it.name) to teamNames(d, it.slots) } }.orEmpty()
        GradeCard(
            part.score, part.todo.size, part.brainPending, bigWeakness(analysis.defense),
            settled = TeamTab.SUMMARY !in analysis.pending && TeamTab.DEFENSE !in analysis.pending && analysis.defense != null,
            threats = part.threats, teams = teams,
        )
        // Coach item 6: the score's move since the last live data day, its cause and one fix (nothing until a second day).
        MetaShiftCard(analysis.input.brain as? DefaultTeamBrain, state.team.id, state.team.slots) { fixed -> actions.onReplaceTeam(state.team.copy(slots = fixed)) }
        // From three members, "Check gaps": where it is weak and the one change that fixes each, in its own sheet (one Undo step per
        // Apply). The check starts here, ahead of the tap, so the sheet opens on what is ready; leaving the tab stops it.
        val brain = analysis.input.brain
        var gaps by rememberSaveable { mutableStateOf(false) }
        val runner = rememberGapsRunner()
        val slots = state.team.slots
        val anchor = remember(data, state.team.name, slots) { data?.let { anchorFromName(it, state.team.name, slots) } }
        val request = if (brain != null && data != null) GapRequest(brain, slots, anchor) else null
        LaunchedEffect(request) { runner.update(request, now = gaps) }
        val fitAll = rememberWholeFitRun()
        val feedback = rememberFeedback()
        val latest by rememberUpdatedState(slots)
        val showGaps = brain != null && data != null && checkGapsShown(slots)
        val showFit = brain != null && data != null && fitAllShown(slots)
        // Optimize vs meta (owner 2026-12-27): spreads, natures and items per member and role, previewed before anything changes.
        val optimize = rememberTeamOptimizeRun()
        val showOptimize = data != null && slots.any { it.speciesId != null }
        // B19: Check gaps is the screen's gold action only while a check says Watch or Problem; with all Good nothing is gold.
        val gapsGold = gapsPrimary(headlines(analysis))
        // Side by side where both labels fit (scaled by the font size), else Fit whole team goes under Check gaps.
        if (showGaps || showFit) BoxWithConstraints(Modifier.fillMaxWidth()) {
            val side = maxWidth >= SUMMARY_PAIR_MIN * LocalDensity.current.fontScale
            val gapsButton: @Composable (Modifier) -> Unit = { m ->
                PixelButton(GAPS_BUTTON, { gaps = true }, m, style = if (gapsGold) PixelButtonStyle.Primary else PixelButtonStyle.Secondary, icon = PixelIcons.search, spokenText = "Check gaps and fixes")
            }
            // Always secondary: Check gaps is the one gold action when there is one. While it runs, the same place stops it.
            val fitButton: @Composable (Modifier) -> Unit = { m ->
                if (fitAll.running) PixelButton(FIT_ALL_CANCEL, fitAll::stop, m, style = PixelButtonStyle.Secondary, icon = PixelIcons.close, spokenText = "Stop fitting")
                else PixelButton(
                    FIT_ALL, { fitAll.start(brain!!, slots) { latest } },
                    m, style = PixelButtonStyle.Secondary, icon = PixelIcons.star, spokenText = FIT_ALL_SPOKEN,
                )
            }
            if (side) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                if (showGaps) gapsButton(Modifier.weight(1f))
                if (showFit) fitButton(Modifier.weight(1f))
            } else Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (showGaps) gapsButton(Modifier.fillMaxWidth())
                if (showFit) fitButton(Modifier.fillMaxWidth())
            }
        }
        // A quiet compact third action under the pair: never gold (Check gaps keeps that), one short row.
        if (showOptimize) {
            if (optimize.running) PixelButton("Stop optimizing", optimize::stop, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, icon = PixelIcons.close, maxLines = 1)
            else PixelButton(OPTIMIZE_TEAM, { optimize.setup = true }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, icon = PixelIcons.sparkle, maxLines = 1, spokenText = "Optimize spreads against the top foes")
        }
        optimize.progress?.let { (who, f) ->
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                OneLineText("Optimizing $who", Modifier.fillMaxWidth(), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                PixelProgressBar(f)
            }
        }
        optimize.message?.let { Box(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) { ReasonLine(Reason("optimize", it), oneLine = true) } }
        if (optimize.setup && data != null) {
            val container = app.pokihelp.ui.LocalAppContainer.current
            val doubles = analysis.input.doubles
            OptimizeSetupDialog(data, slots, choices.count, choices.onCount, { optimize.setup = false }) { chosen, keep ->
                val threats = optimizeThreats(container, doubles, data, choices.count)
                if (threats.isEmpty()) { optimize.setup = false; optimize.message = "No usage data yet: the top foes are needed" }
                else optimize.start(data, slots, chosen, threats, doubles, keep, brain)
            }
        }
        optimize.preview?.let { p ->
            OptimizePreviewSheet(p, data ?: return@let, { chosen ->
                val next = p.team(chosen)
                optimize.preview = null
                if (latest == p.original) { actions.onReplaceTeam(state.team.copy(slots = next)); feedback(Feedback.Success) }
                else optimize.message = "The team changed meanwhile: run it again"
            }, { optimize.preview = null }, scoreOf = brain?.let { b -> { t -> b.score(t).total } })
        }
        fitAll.progress?.let { (n, of) ->
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                OneLineText(fitAllProgress(n.coerceAtLeast(1), of), Modifier.fillMaxWidth(), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                PixelProgressBar(if (of > 0) (n - 1).coerceAtLeast(0) / of.toFloat() else null)
            }
        }
        fitAll.message?.let { Box(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) { ReasonLine(Reason("fitall", it), oneLine = true) } }
        // Nothing changes until the preview's Apply changes: the ticked members' new sets, as one Undo step.
        fitAll.preview?.let { p ->
            FitPreviewSheet(p, data ?: return@let, FIT_ALL, brain, { chosen ->
                fitAll.accept(chosen, { latest }) { fitted -> actions.onReplaceTeam(state.team.copy(slots = fitted)); feedback(Feedback.Success) }
            }, fitAll::cancel)
        }
        if (gaps && brain != null && data != null) {
            val ui by runner.state.collectAsStateWithLifecycle()
            GapsSheet(ui, brain, data, slots, runner::again, { next -> actions.onReplaceTeam(state.team.copy(slots = next)) }) { gaps = false }
        }
    }
    PixelCard(contentPadding = PaddingValues(horizontal = 12.dp)) {
        // Switch-ins (pivot spec 4): one row under the Defense check (the cases per threat behind its arrow); last with no Defense row.
        val switchIns = part.switchIns
        val lines = headlines(analysis)
        val after = lines.indexOfFirst { it.tab == TeamTab.DEFENSE }.takeIf { it >= 0 } ?: lines.lastIndex
        lines.forEachIndexed { i, h ->
            if (i > 0) PixelDivider()
            HeadlineRow(h) { onTab(h.tab) }
            if (i == after && switchIns != null && data != null) {
                PixelDivider()
                SwitchInsRow(switchIns, data)
            }
        }
        if (lines.isEmpty() && switchIns != null && data != null) SwitchInsRow(switchIns, data)
    }
    // Its own plain note under the checks, never in Left to do: two Megas are legal and cost no grade.
    data?.let { megaInfo(it, state.team.slots) }?.let { ReasonLine(Reason("mega:info", it, 0.0, Tone.INFO)) }
    if (part.jobs.isNotEmpty()) JobsSection(part.jobs, analysis, data, state, actions, nav)
    part.pilot?.let { pilot -> // none for an empty team
        val coach = analysis.input.brain as? DefaultTeamBrain
        val slots = state.team.slots
        val plan by produceState<GamePlan?>(null, coach, slots) {
            value = null
            value = coach?.let { b -> withContext(Dispatchers.Default) { runCatching { gamePlan(b, slots) { ensureActive() } }.getOrNull() } }
        }
        val working = coach != null && plan == null && slots.count { it.speciesId != null } >= 4
        // Its own pass, so the plan never waits for it.
        val invited by produceState<Invites?>(null, coach, slots) {
            value = null
            value = coach?.let { b -> withContext(Dispatchers.Default) { runCatching { invites(b, slots) { ensureActive() } }.getOrNull() } }
        }
        var fixing by rememberSaveable { mutableStateOf<String?>(null) }
        WinPlansSection(part.plans, pilot, plan, working, invited, { fixing = it.foe.form.id }, plan?.let { gamePlanSource(it, part.threats) })
        val foe = fixing
        if (foe != null && coach != null && data != null) {
            val anchor = remember(data, state.team.name, slots) { anchorFromName(data, state.team.name, slots) }
            MatchupFixSheet(coach, slots, anchor, foe, displayName(data, foe), { next -> actions.onReplaceTeam(state.team.copy(slots = next)); fixing = null }) { fixing = null }
        }
    }
    TodoSection(part.todo, data, state, actions, nav, onEdit)
    part.score?.let { ScoreDetailsCard(it, part.threats) }
    // The one footer: the checks' foes and the grade's live data, as at the end of the slot editor.
    summarySources(analysis.threats?.foes, part.threats).forEach { SourceLine(it.label, it.source, it.url) }
}

/**
 * The Summary's footer, said once: the checks' foes ([foesSource]: the live credit with its link, Smogon's file or the Sample tag;
 * none for one team), then the grade's live Battle Data credit ([BrainThreats.liveUpdated]) when the foes don't already give it.
 * So the credit stays on the tab whenever the tab shows live data.
 */
internal fun summarySources(foes: Foes?, threats: BrainThreats?): List<SourceParts> {
    val against = foes?.let(::foesSource)
    val graded = threats?.liveUpdated?.takeIf { against?.url != BATTLE_DATA_SITE }
        ?.let { SourceParts(BATTLE_DATA_NAME, sourceLabel(live = true, updated = dateText(it)), BATTLE_DATA_SITE) }
    return listOfNotNull(against, graded)
}

/** Check gaps is gold while any check says Watch or Problem (B19). */
internal fun gapsPrimary(headlines: List<Headline>): Boolean = headlines.any { it.tone == StatusTone.WARN || it.tone == StatusTone.BAD }

/**
 * One check: its name and sentence, then the badge (the status system's glyph and fixed word) and the chevron. No icon in front: the
 * name says which check. The whole row is the one 48dp+ target; badge and chevron are part of it, never targets of their own.
 */
@Composable
private fun HeadlineRow(h: Headline, onOpen: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {}
        .pixelClickable(role = Role.Button, onClickLabel = "Open ${h.tab.label}", onClick = onOpen).padding(vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        Text(h.tab.label, style = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.SemiBold))
        OneLineText(h.text, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) // wave 3 item 8: one line
    }
    StatusBadge(h.word, h.tone)
    PixelIcon(PixelIcons.chevronRight, null)
}

/**
 * The jobs as the section shows them (A4): what is missing or partial first, the most serious first (a missing job that matters, then
 * partly done, not yet, and a missing job that doesn't matter here), then the covered ones, which fold into "N roles covered".
 */
internal fun jobsShown(jobs: List<Job>): Pair<List<Job>, List<Job>> {
    val (covered, open) = jobs.partition { it.status == JobStatus.DONE }
    return open.sortedBy { job -> when (jobTone(job)) { StatusTone.BAD -> 0; StatusTone.WARN -> 1; else -> if (job.status == JobStatus.NOT_YET) 2 else 3 } } to covered
}

/** The folded row's words: "4 roles covered", "1 role covered". */
internal fun coveredWords(n: Int): String = if (n == 1) "1 role covered" else "$n roles covered"

/**
 * "What your team brings": a page section, not a card. What is still missing leads; the covered roles fold into one row that opens
 * them ("4 roles covered"). The job rows have a divider between them.
 */
@Composable
private fun JobsSection(jobs: List<Job>, analysis: TeamAnalysis, data: GameData?, state: TeamEditorUiState, actions: TeamEditorActions, nav: TeamPageNav) {
    var fixing by rememberSaveable { mutableStateOf<CheckKind?>(null) }
    var showCovered by rememberSaveable { mutableStateOf(false) }
    val brain = analysis.input.brain
    val (open, covered) = jobsShown(jobs)
    PixelDivider()
    Column(verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
        SectionLabel("What your team brings")
        Column {
            if (brain != null && data != null) Fixes(fixing, brain, data, state, actions, nav) { fixing = null }
            open.forEachIndexed { i, job ->
                if (i > 0) PixelDivider()
                JobRow(job, job.kind.check?.takeIf { brain != null && data != null }?.let { { fixing = it } })
            }
            if (covered.isNotEmpty()) {
                if (open.isNotEmpty()) PixelDivider()
                ExpandHeader(coveredWords(covered.size), null, showCovered, inline = true) { showCovered = !showCovered }
                if (showCovered) covered.forEach { job ->
                    PixelDivider()
                    JobRow(job, null)
                }
            }
        }
    }
}

/**
 * "Game plan" (coach item 1; it took the place of "How it wins"): one row each for the style, the win condition, the two leads and the
 * back pair, the why behind each ▾. The label ends in the Easy / Medium / Hard badge, which opens its reasons, and the section's one "?".
 * [plan] is null until it is worked out ([working]); the style row reads the team's own plans meanwhile. [source] says where the leads
 * and the duel counts come from.
 */
@Composable
private fun WinPlansSection(plans: List<WinPlan>, pilot: PilotLevel, plan: GamePlan?, working: Boolean, invited: Invites?, onFix: (Invite) -> Unit, source: String?) {
    var why by rememberSaveable { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    PixelDivider()
    Column(verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
        SectionLabel(GAME_PLAN) {
            if (plans.isNotEmpty() || plan != null) PilotBadge(pilot) { why = true } // "Easy" beside "No clear plan yet" read as a contradiction
            HelpButton(PILOT_HELP, boxed = false)
        }
        Column {
            GamePlanRows(plan, plans, working)
            if (plan != null) InviteRows(invited, onFix = onFix)
        }
        source?.let { OneLineText(it, Modifier.fillMaxWidth(), style = MaterialTheme.pokiType.caption, color = muted) }
    }
    if (why) PixelBottomSheet(onDismissRequest = { why = false }, title = "${pilot.level.label} to play") {
        // The sheet's content has no side padding of its own: the screen's, as Improve team does.
        Column(Modifier.padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                pilot.reasons.forEach { ReasonLine(Reason("pilot:$it", it), oneLine = true) }
            }
            OneLineText(PILOT_GUIDE, style = MaterialTheme.pokiType.body, color = muted)
        }
    }
}

/** Check gaps and Fit whole team sit side by side from this width (times the font scale); narrower, one under the other. */
private val SUMMARY_PAIR_MIN = 300.dp

/** Members but no plan the section can name yet. */
internal const val NO_PLAN_YET = "No clear plan yet."

/** The badge, with a 48dp target, read as "Medium to play". */
@Composable
private fun PilotBadge(pilot: PilotLevel, onOpen: () -> Unit) = Box(
    Modifier.heightIn(min = 48.dp)
        .pixelClickable(role = Role.Button, onClickLabel = "Show why", onClick = onOpen)
        .semantics(mergeDescendants = true) { contentDescription = "${pilot.level.label} to play" },
    contentAlignment = Alignment.Center,
) { StatusBadge(pilot.level.label, pilot.level.tone) }

/** A job's word beside its glyph: "Covered" for a done job (A5), else the status's own word. */
internal fun jobWord(status: JobStatus): String = if (status == JobStatus.DONE) "Covered" else status.label

/** The word a job row shows (wave 3 item 7): a missing job that doesn't matter here is a quiet "None", never a second "Missing". */
internal fun jobWord(job: Job): String = if (job.status == JobStatus.MISSING && job.note == null) JOB_NONE else jobWord(job.status)

internal const val JOB_NONE = "None"

/** A missing job that doesn't matter for this team stays grey: the word says it, without an alarm. */
private fun jobTone(job: Job): StatusTone = when (job.status) {
    JobStatus.DONE -> StatusTone.GOOD
    JobStatus.PARTLY -> StatusTone.WARN
    JobStatus.NOT_YET -> StatusTone.NEUTRAL
    JobStatus.MISSING -> if (job.note != null) StatusTone.BAD else StatusTone.NEUTRAL
}

@Composable
private fun JobRow(job: Job, onFix: (() -> Unit)?) = Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val tone = jobTone(job)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val ink = toneInk(tone)
    // Not a target (Find fixes is), so no minimum height: a one-line "Priority ... None" row is one line tall (owner rule, 2026-12-26).
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(job.kind.label, style = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.SemiBold))
            job.who.forEach { line ->
                // "Fake Out: Incineroar" under "Fake Out" would say it twice. Wave 3 item 8: one line, shrinking, then an ellipsis.
                OneLineText(
                    buildAnnotatedString {
                        if (line.how != job.kind.label) withStyle(SpanStyle(color = muted)) { append("${line.how}: ") }
                        append(nameList(line.names))
                    },
                    style = MaterialTheme.pokiType.body,
                )
            }
            // "Nobody" only fits a job the team lacks and that matters: a Done job never says it, and "None" already does for the rest.
            val note = job.note ?: "Nobody on your team does this.".takeIf { job.who.isEmpty() && job.status != JobStatus.DONE && tone != StatusTone.NEUTRAL }
            note?.let { Text(it, style = MaterialTheme.pokiType.body, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
        // Level with the title's line, so a one-line row ("Priority ... None") keeps its word beside its title.
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            // Wave 3 item 7: the status system's glyph (check, "!", triangle); a job that doesn't matter here has none.
            StatusGlyph(tone)
            // A5: a done job is a green check and a muted "Covered", never green words that read like a button.
            Text(jobWord(job), style = MaterialTheme.pokiType.body, color = if (job.status == JobStatus.DONE || tone == StatusTone.NEUTRAL) muted else ink)
        }
    }
    if (onFix != null) PixelButton("Find fixes", onFix, style = PixelButtonStyle.Secondary, icon = PixelIcons.sparkle, spokenText = fixWords(job.kind))
}

/** Left to do's badge once every choice is made: "Ready" read as a verdict on the team beside the jobs it still lacks. */
internal const val ALL_CHOSEN = "All chosen"

/** "Left to do": a page section, not a card, with the count (or Ready) at the end of its label. Each Pokémon's lines sit under a divider. */
@Composable
private fun TodoSection(todo: List<Todo>, data: GameData?, state: TeamEditorUiState, actions: TeamEditorActions, nav: TeamPageNav, onEdit: (Int, SheetField?) -> Unit) {
    PixelDivider()
    Column(verticalArrangement = Arrangement.spacedBy(Rhythm.header)) {
        SectionLabel("Left to do") {
            if (todo.isEmpty()) StatusBadge(ALL_CHOSEN, PixelIcons.check, StatusTone.GOOD) else Text("${todo.size}", style = MaterialTheme.pokiType.numberDense)
        }
        if (EDITOR_BRAIN_READY && data != null) { // what "Suggest a Pokémon" below just did; it stays when that button goes
            val vm = rememberEditorBrain(data, state)
            val message by vm.message.collectAsStateWithLifecycle()
            BrainMessage(vm, message)
        }
        if (todo.isEmpty()) Text("Six legal Pokémon, every choice made.", style = MaterialTheme.pokiType.body)
        val broken = todo.filter { it.broken }
        broken.forEach { t ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Open slot ${t.slot + 1}") { onEdit(t.slot, t.field) },
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
            ) {
                NoteRow(t.label, Modifier.weight(1f))
                PixelIcon(PixelIcons.chevronRight, null)
            }
        }
        // One block, no gaps: the 48dp rows and the dividers already space the slots (the section's 8dp gap doubled each divider).
        Column {
            todo.filter { !it.broken }.groupBy { it.slot }.entries.forEachIndexed { i, (slot, rows) ->
                if (i > 0 || broken.isNotEmpty()) PixelDivider() // none straight under the label
                val species = state.slots.getOrNull(slot)?.species
                if (species != null) Row(Modifier.padding(top = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    val look = slotLook(state.slots[slot])
                    SpriteSlot(look?.spriteId ?: species.spriteId, (look?.types ?: species.types).first(), Sprites.inline, shiny = look?.shiny == true, contentDescription = null)
                    Text(breakAfterHyphen(displayName(species)), Modifier.weight(1f).realName(displayName(species)), style = MaterialTheme.pokiType.cardTitle)
                }
                rows.forEach { t -> TodoRow(t, species?.let(::displayName)) { onEdit(slot, t.field) } }
            }
        }
        val empty = state.slots.indexOfFirst { it.species == null }
        if (EDITOR_BRAIN_READY && data != null && empty >= 0) SuggestPokemonButton(data, state, empty, actions, nav.onOpenCollection)
    }
}

/** "Item ... Not chosen": the field at the left, what is missing in the one column at the right. */
@Composable
private fun TodoRow(t: Todo, name: String?, onOpen: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .pixelClickable(role = Role.Button, onClickLabel = if (name == null) "Pick a Pokémon" else "Choose for $name", onClick = onOpen)
        .padding(start = if (name == null) 0.dp else 32.dp + Spacing.sm), // under the Pokémon's name
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
) {
    Text(t.label, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
    Text(t.value.orEmpty(), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
    PixelIcon(PixelIcons.chevronRight, null)
}

/** What a job's button opens: "Ways to add speed control". */
internal fun fixWords(kind: JobKind): String = "Ways to add " + when (kind) {
    JobKind.FAKE_OUT, JobKind.INTIMIDATE, JobKind.PROTECT -> kind.label
    else -> kind.label.replaceFirstChar(Char::lowercase)
}
