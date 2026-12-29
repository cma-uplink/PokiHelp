package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.data.meta.sourceLabel
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.TourSpot
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.PixelVerticalDivider
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.domain.brain.Combo
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.GamePlan
import app.pokihelp.core.domain.brain.Invites
import app.pokihelp.core.domain.brain.PLAN_COMBO_LINES
import app.pokihelp.core.domain.brain.combosOf
import app.pokihelp.core.domain.brain.gamePlan
import app.pokihelp.core.domain.brain.invites
import app.pokihelp.core.domain.brain.threatSource
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.brainui.EDITOR_BRAIN_READY
import app.pokihelp.feature.teams.brainui.Fixes
import app.pokihelp.feature.teams.brainui.OutcomeLine
import app.pokihelp.feature.teams.brainui.ScoreDetailsSheet
import app.pokihelp.feature.teams.brainui.SuggestPokemonButton
import app.pokihelp.feature.teams.megaInfo
import app.pokihelp.feature.teams.teamLabel
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * The Summary (T3): the grade, learning from your games, the three actions, what Defense, Offense and Threats found, the meta shift, the
 * set check, the game plan, the switch-ins, what the team brings, how it wins and what is left to do. Plain rows with a divider between
 * the blocks. A status row opens its tab ([onTab]); a thing left opens its slot ([onEdit]) at that field, or the picker for an empty
 * slot. [wide]: two panes, each with its own scroll; the plan starts open there. [against]: the "vs Top 20" button, short with large
 * text. [onSlot] changes one slot as it is now, with a message that offers Undo.
 */
@Composable
internal fun SummaryTab(
    analysis: TeamAnalysis, data: GameData?, state: TeamEditorUiState, actions: TeamEditorActions, nav: TeamPageNav,
    onEdit: (slot: Int, SheetField?) -> Unit, onTab: (TeamTab) -> Unit, choices: FoeChoices = FoeChoices(), wide: Boolean = false,
    onImprove: () -> Unit = {}, onSlot: SlotChange = { _, _, _ -> }, learn: (@Composable () -> Unit)? = { LearnRow(help = false) }, startOpen: Boolean = false,
    against: @Composable (short: Boolean) -> Unit = {},
) {
    val part = analysis.summary ?: return
    val slots = state.team.slots
    val brain = analysis.input.brain
    val coach = brain as? DefaultTeamBrain
    val filled = slots.count { it.speciesId != null }
    val full = filled == TEAM_SIZE
    var suggested by rememberSaveable { mutableStateOf<String?>(null) }
    var details by rememberSaveable { mutableStateOf(false) }
    var gaps by rememberSaveable { mutableStateOf(false) }
    var plays by rememberSaveable { mutableStateOf(false) }
    var job by rememberSaveable { mutableStateOf<JobKind?>(null) }
    var fixing by rememberSaveable { mutableStateOf<String?>(null) }

    // Check gaps starts here, ahead of the tap, so its sheet opens on what is ready; leaving the tab stops it.
    val runner = rememberGapsRunner()
    val anchor = remember(data, state.team.name, slots) { data?.let { anchorFromName(it, state.team.name, slots) } }
    val request = if (brain != null && data != null) GapRequest(brain, slots, anchor) else null
    LaunchedEffect(request) { runner.update(request, now = gaps) }
    val found by runner.state.collectAsStateWithLifecycle()
    val fitAll = rememberWholeFitRun()
    val optimize = rememberTeamOptimizeRun()
    val shift = rememberMetaShift(coach, state.team.id, slots)
    // What the brain works out besides the score. Each keeps its last answer for this team only, and runs apart, so none waits.
    val checks by rememberFound(emptyList<TeamCheck>(), coach, slots) { b -> teamChecks(b, slots) { ensureActive() } }
    val plan by rememberFound<GamePlan?>(null, coach, slots) { b -> gamePlan(b, slots) { ensureActive() } }
    val invited by rememberFound<Invites?>(null, coach, slots) { b -> invites(b, slots) { ensureActive() } }
    val combos by rememberFound(emptyList<Combo>(), coach, slots) { b -> combosOf(b, b.membersOf(slots)).take(PLAN_COMBO_LINES) }

    val lines = headlines(analysis)
    val pending = part.score == null && part.brainPending
    val statusRows: @Composable (List<Headline>) -> Unit = { list -> list.forEachIndexed { i, h -> if (i > 0) PixelDivider(); StatusRow(h) { onTab(h.tab) } } }
    val buttons: @Composable () -> Unit = {
        Column {
            ActionButtons(
                onGaps = ({ gaps = true }).takeIf { brain != null && data != null && checkGapsShown(slots) },
                onImprove = onImprove.takeIf { brain != null && data != null },
                onOptimize = ({ optimize.setup = true }).takeIf { data != null },
                // One gold button: Improve team, and only while something found raises the score.
                gold = full && scoreCanRise(found, checks), gaps = Modifier.tourSpot(TourSpot.CheckGaps),
            )
            Runs(optimize, fitAll)
        }
    }
    val plays2 = part.pilot
    val blocks = buildList<Block> {
        add(Block(0) {
            Column {
                GradeRow(part.score, pending, { details = true }) { against(isLargeText()) }
                OutcomeLine(suggested) { suggested = null } // it stays when the button below goes
                val empty = slots.indexOfFirst { it.speciesId == null }
                if (EDITOR_BRAIN_READY && data != null && empty >= 0 && !pending) Box(Modifier.padding(vertical = Spacing.sm)) { SuggestPokemonButton(data, state, empty, actions, nav.onOpenCollection) { suggested = it } }
            }
        })
        val score = part.score != null || pending
        if (full && score) {
            if (learn != null && !pending) add(Block(0) { learn() })
            add(Block(0, buttons))
            add(Block(0) { Column { statusRows(lines) } })
        } else {
            add(Block(0) { Column { statusRows(lines.filter { it.tab != TeamTab.THREATS }) } })
            if (score) { // what the app says besides about a team that is not complete
                add(Block(0) { statusRows(lines.filter { it.tab == TeamTab.THREATS }) })
                add(Block(0, buttons))
                if (learn != null && !pending) add(Block(0) { learn() })
            }
        }
        if (shift != null) add(Block(0) {
            Column {
                MetaShiftBlock(shift, "Live ranks: ${coach?.context?.threatSource()?.line.orEmpty()}", startOpen) { c -> onSlot(c.slot, "Applied: ${changeLine(c)}", c.apply) }
            }
        })
        if (checks.isNotEmpty() && data != null) add(Block(0) {
            Column { ChecksBlock(checks, slots, data, wide || startOpen) { f -> onSlot(f.slot, "Applied: ${f.fixText}") { f.fix ?: it } } }
        })
        if (part.pilot != null && coach != null) add(Block(1) {
            GamePlanBlock(
                plan, part.plans, working = plan == null && filled >= 4, extras = PlanExtras(combos, invited, analysis.speed?.orders.orEmpty()), source = plan?.let { gamePlanSource(it, part.threats) },
                startOpen = wide || startOpen, onFix = { fixing = it.foe.form.id }, onOrder = { f -> onSlot(f.slot, "Applied: ${f.line}") { s -> if (s.speciesId == f.next.speciesId) s.copy(sp = f.next.sp) else s } },
            )
        })
        if (part.switchIns != null && data != null) add(Block(1) { Column { SwitchInsBlock(part.switchIns, data, startOpen) } })
        if (part.jobs.isNotEmpty()) add(Block(1) {
            Column {
                if (brain != null && data != null) Fixes(job?.check, brain, data, state, actions, nav, part.jobs.firstOrNull { it.kind == job }?.let(::jobLines).orEmpty()) { job = null }
                JobsBlock(part.jobs, filled) { job = it.kind }
            }
        })
        if (plays2 != null) add(Block(1) { HowItWinsRow(plays2) { plays = true } })
        add(Block(1) {
            Column {
                TodoBlock(part.todo.filter { full || it.field != null || it.broken }, { i -> state.slots.getOrNull(i)?.species?.let(::displayName) }) { onEdit(it.slot, it.field) }
                // A plain note, never something left to do: two Megas are legal and cost no grade.
                data?.let { megaInfo(it, slots) }?.let { Text(it, Modifier.padding(vertical = Spacing.xs), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                // The one footer: the checks' foes and the grade's live data.
                summarySources(analysis.threats?.foes, part.threats).forEach { SourceLine(it.label, it.source, it.url, Modifier.padding(top = Spacing.sm)) }
            }
        })
    }
    val stack: @Composable (List<Block>) -> Unit = { list -> list.forEachIndexed { i, b -> if (i > 0) PixelDivider(); b.content() } }
    UpdatingText(analysis.pending.any { it != TeamTab.SPEED && it != TeamTab.DAMAGE } && !pending) // the status rows repeat three other tabs
    if (wide) TwoPanes({ stack(blocks.filter { it.pane == 0 }) }) { stack(blocks.filter { it.pane == 1 }) }
    else Column(Modifier.padding(top = Spacing.sm)) { stack(blocks) }

    if (details && part.score != null) ScoreDetailsSheet(part.score, part.threats, part.todo.size, metaTeamNames(analysis, data), fitAll.takeIf { brain != null && data != null && fitAllShown(slots) }?.let { run -> { details = false; run.start(brain!!, slots) { slots } } }) { details = false }
    if (plays && plays2 != null) HowItWinsSheet(part.plans, plays2) { plays = false }
    // A job without fixes of its own: who does it, or why it is missing.
    part.jobs.firstOrNull { it.kind == job && (it.kind.check == null || brain == null || data == null) }?.let { j ->
        PixelBottomSheet({ job = null }, title = j.kind.label) {
            Column(Modifier.padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { jobLines(j).forEach { Text(it, style = MaterialTheme.pokiType.body) } }
        }
    }
    val foe = fixing
    if (foe != null && coach != null && data != null) MatchupFixSheet(coach, slots, anchor, foe, displayName(data, foe), { c -> onSlot(c.slot, fixTitle(c), c.apply); fixing = null }, { fixing = null; onImprove() }) { fixing = null }
    RunSheets(optimize, fitAll, analysis, data, state, actions, choices)
    if (gaps && brain != null && data != null) GapsSheet(found, brain, data, slots, runner::again, { next -> actions.onReplaceTeam(state.team.copy(slots = next)) }) { gaps = false }
}

/** Changes slot [Int] as it is now by the function, and says so in a message that offers Undo. */
internal typealias SlotChange = (Int, String, (TeamSlot) -> TeamSlot) -> Unit

private class Block(val pane: Int, val content: @Composable () -> Unit)

/** [work] for the brain and the team, off the main thread; [none] until it is there, when there is no brain, or when it fails. */
@Composable
private fun <T> rememberFound(none: T, brain: DefaultTeamBrain?, slots: List<TeamSlot>, work: CoroutineScope.(DefaultTeamBrain) -> T): State<T> = produceState(none, brain, slots) {
    value = none
    if (brain != null) value = withContext(Dispatchers.Default) {
        try { work(brain) } catch (e: CancellationException) { throw e } catch (e: Exception) { none }
    }
}

/** Two panes side by side, each with its own scroll, and a line between them. */
@Composable
internal fun TwoPanes(left: @Composable () -> Unit, right: @Composable () -> Unit) = Row(Modifier.fillMaxSize()) {
    val pane: @Composable RowScope.(@Composable () -> Unit) -> Unit = { content ->
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(top = Spacing.sm, bottom = Spacing.lg)) { content() }
    }
    pane(left)
    PixelVerticalDivider()
    pane(right)
}

/** What Optimize and Fit whole team are doing, with Stop, and what they said last. */
@Composable
private fun Runs(optimize: TeamOptimizeRun, fitAll: WholeFitRun) {
    optimize.progress?.let { (who, f) -> RunLine("Optimizing $who", f, "Stop optimizing", optimize::stop) }
    fitAll.progress?.let { (n, of) -> RunLine(fitAllProgress(n.coerceAtLeast(1), of), if (of > 0) (n - 1).coerceAtLeast(0) / of.toFloat() else null, "Stop fitting", fitAll::stop) }
    listOfNotNull(optimize.message, fitAll.message).forEach {
        Text(it, Modifier.padding(bottom = Spacing.sm).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RunLine(words: String, done: Float?, stop: String, onStop: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(bottom = Spacing.sm).semantics { liveRegion = LiveRegionMode.Polite },
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(words, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        PixelProgressBar(done)
    }
    PixelButton(FIT_ALL_CANCEL, onStop, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = stop)
}

/** Optimize's choices and its preview, and Fit whole team's preview: nothing changes before their Apply, and each is one Undo step. */
@Composable
private fun RunSheets(optimize: TeamOptimizeRun, fitAll: WholeFitRun, analysis: TeamAnalysis, data: GameData?, state: TeamEditorUiState, actions: TeamEditorActions, choices: FoeChoices) {
    if (data == null) return
    val slots = state.team.slots
    val brain = analysis.input.brain
    val feedback = rememberFeedback()
    val latest by rememberUpdatedState(slots)
    if (optimize.setup) {
        val container = app.pokihelp.ui.LocalAppContainer.current
        val doubles = analysis.input.doubles
        OptimizeSetupDialog(data, slots, choices.count, choices.onCount, { optimize.setup = false }) { chosen, keep ->
            val threats = optimizeThreats(container, doubles, data, choices.count)
            if (threats.isEmpty()) { optimize.setup = false; optimize.message = "No usage data yet: the top foes are needed" }
            else optimize.start(data, slots, chosen, threats, doubles, keep, brain)
        }
    }
    optimize.preview?.let { p ->
        OptimizePreviewSheet(p, data, { chosen ->
            val next = p.team(chosen)
            optimize.preview = null
            if (latest == p.original) { actions.onReplaceTeam(state.team.copy(slots = next)); feedback(Feedback.Success) }
            else optimize.message = "The team changed meanwhile: run it again"
        }, { optimize.preview = null }, scoreOf = brain?.let { b -> { t -> b.score(t).total } })
    }
    fitAll.preview?.let { p ->
        FitPreviewSheet(p, data, FIT_ALL, brain, { chosen ->
            fitAll.accept(chosen, { latest }) { fitted -> actions.onReplaceTeam(state.team.copy(slots = fitted)); feedback(Feedback.Success) }
        }, fitAll::cancel)
    }
}

/** The teams the grade was judged by, each with its Pokémon in words. */
private fun metaTeamNames(analysis: TeamAnalysis, data: GameData?): List<Pair<String, String>> =
    data?.let { d -> analysis.input.brain?.context?.metaTeams.orEmpty().map { teamLabel(it.name) to teamNames(d, it.slots) } }.orEmpty()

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

/** What a job's button opens: "Ways to add speed control". */
internal fun fixWords(kind: JobKind): String = "Ways to add " + when (kind) {
    JobKind.FAKE_OUT, JobKind.INTIMIDATE, JobKind.PROTECT -> kind.label
    else -> kind.label.replaceFirstChar(Char::lowercase)
}
