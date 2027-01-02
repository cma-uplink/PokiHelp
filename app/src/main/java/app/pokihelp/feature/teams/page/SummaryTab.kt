package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.data.meta.sourceLabel
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.TourSpot
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelVerticalDivider
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.domain.brain.Combo
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.builder.BuilderProblem
import app.pokihelp.core.domain.builder.BuilderTask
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
import app.pokihelp.feature.teams.brainui.Fixes
import app.pokihelp.feature.teams.megaInfo
import app.pokihelp.feature.teams.teamLabel
import kotlinx.coroutines.CancellationException
import app.pokihelp.core.domain.builder.OwnTech
import app.pokihelp.core.domain.builder.ownTech
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * The Summary (T3): the grade, the next step with the builder's button, what Defense, Offense and Threats found, the meta shift, the set
 * check, the game plan, the switch-ins, the jobs that are missing, how it wins, what is left to do and learning from your games. Plain rows with a divider between
 * the blocks. A status row opens its tab ([onTab]); a thing left opens its slot ([onEdit]) at that field, or the picker for an empty
 * slot. [wide]: two panes, each with its own scroll; the plan starts open there. [against]: the "vs Top 20" button, short with large
 * text. [onSlot] changes one slot as it is now, with a message that offers Undo.
 */
@Composable
internal fun SummaryTab(
    analysis: TeamAnalysis, data: GameData?, state: TeamEditorUiState, actions: TeamEditorActions, nav: TeamPageNav,
    onEdit: (slot: Int, SheetField?) -> Unit, onTab: (TeamTab) -> Unit, choices: FoeChoices = FoeChoices(), wide: Boolean = false,
    build: TeamBuilderHost? = null, onSlot: SlotChange = { _, _, _ -> }, onSlots: SlotsApply = { _, _, _ -> false }, onDetails: () -> Unit = {},
    learn: (@Composable () -> Unit)? = { LearnRow(help = false) }, startOpen: Boolean = false,
    cheer: Boolean = false, onCheered: () -> Unit = {}, // the grade just went up
    against: @Composable (short: Boolean) -> Unit = {},
) {
    val part = analysis.summary ?: return
    val slots = state.team.slots
    val brain = analysis.input.brain
    val coach = brain as? DefaultTeamBrain
    val filled = slots.count { it.speciesId != null }
    val full = filled == TEAM_SIZE
    var plays by rememberSaveable { mutableStateOf(false) }
    var job by rememberSaveable { mutableStateOf<JobKind?>(null) }

    val shift = rememberMetaShift(coach, state.team.id, slots)
    // What the brain works out besides the score. Each keeps its last answer for this team only, and runs apart, so none waits.
    val checks by rememberFound(emptyList<TeamCheck>(), coach, slots) { b -> teamChecks(b, slots) { ensureActive() } }
    val plan by rememberFound<GamePlan?>(null, coach, slots) { b -> gamePlan(b, slots) { ensureActive() } }
    val invited by rememberFound<Invites?>(null, coach, slots) { b -> invites(b, slots) { ensureActive() } }
    val combos by rememberFound(emptyList<Combo>(), coach, slots) { b -> combosOf(b, b.membersOf(slots)).take(PLAN_COMBO_LINES) }

    // Last of all, and only once the grade stands: it tries the team with every tech it has one half of.
    val graded = coach?.takeIf { part.score != null && !part.brainPending }
    val tech by rememberFound<OwnTech?>(null, graded, slots) { b -> ownTech(b, slots, state.team.main) { ensureActive() } }

    val lines = headlines(analysis).flatMap { h -> if (h.tab == TeamTab.OFFENSE && h.word != CHECKING) listOfNotNull(h, part.mix?.let(::mixHeadline)) else listOf(h) }
    val pending = part.score == null && part.brainPending
    val statusRows: @Composable (List<Headline>) -> Unit = { list -> list.forEachIndexed { i, h -> if (i > 0) PixelDivider(); StatusRow(h) { onTab(h.tab) } } }
    val buttons: @Composable () -> Unit = {
        val empty = slots.indexOfFirst { it.speciesId == null }
        BuilderButtons(build?.let { b -> { b.open() } }, build?.takeIf { empty >= 0 }?.let { b -> { b.fill(empty) } }, empties = TEAM_SIZE - filled, Modifier.tourSpot(TourSpot.TeamImprove))
    }
    val step = remember(analysis) { nextStep(analysis, analysis.input.data.typeChart) { i -> state.slots.getOrNull(i)?.species?.let(::displayName) } }
    val next: @Composable () -> Unit = {
        Column {
            NextStepRow(step) { go ->
                when (go) {
                    is StepGo.Edit -> onEdit(go.slot, go.field)
                    is StepGo.Fill -> build?.fill(go.slot) ?: onEdit(go.slot, null)
                    is StepGo.Improve -> if (build == null) onTab(go.tab) else if (go.problem == null) build.open() else build.open(BuilderTask.FIX, go.problem)
                }
            }
            buttons()
        }
    }
    val plays2 = part.pilot
    val blocks = buildList<Block> {
        add(Block(0) {
            Box(Modifier.tourSpot(TourSpot.TeamGrade)) { GradeRow(part.score, pending, onDetails, cheer, onCheered) { against(isLargeText()) } }
        })
        val score = part.score != null || pending
        if (filled > 0 && score) add(Block(0, next))
        if (full && score) {
            add(Block(0) { Column(Modifier.tourSpot(TourSpot.TeamChecks)) { statusRows(lines) } })
        } else {
            add(Block(0) { Column { statusRows(lines.filter { it.tab != TeamTab.THREATS }) } })
            if (score) add(Block(0) { statusRows(lines.filter { it.tab == TeamTab.THREATS }) }) // what the app says besides about a team that is not complete
        }
        if (shift != null) add(Block(0) {
            Column {
                MetaShiftBlock(shift, "Live ranks: ${coach?.context?.threatSource()?.line.orEmpty()}", startOpen,
                    onFix = build?.let { b -> { b.open(BuilderTask.FIX, shift.threatId.takeIf { it.isNotEmpty() }?.let { BuilderProblem.Foe(it) }) } })
            }
        })
        if (checks.isNotEmpty() && data != null) add(Block(0) {
            Column { ChecksBlock(checks, slots, data, wide || startOpen) { f -> onSlot(f.slot, "Applied: ${f.fixText}") { f.fix ?: it } } }
        })
        if (part.pilot != null && coach != null) add(Block(1) {
            GamePlanBlock(
                plan, part.plans, working = plan == null && filled >= 4, extras = PlanExtras(combos, invited, analysis.speed?.orders.orEmpty()), source = plan?.let { gamePlanSource(it, part.threats) },
                startOpen = wide || startOpen, onFix = build?.let { b -> { i -> b.open(BuilderTask.FIX, BuilderProblem.Foe(i.foe.form.id)) } }, onOrder = { f -> onSlot(f.slot, "Applied: ${f.line}") { s -> if (s.speciesId == f.next.speciesId) s.copy(sp = f.next.sp) else s } },
            )
        })
        tech?.let { t -> add(Block(1) { OwnTechBlock(t, startOpen) { onSlots(t.line, slots, t.to) } }) }
        if (part.switchIns != null && data != null) add(Block(1) { Column { SwitchInsBlock(part.switchIns, data, startOpen) } })
        if (part.jobs.isNotEmpty()) add(Block(1) {
            Column {
                if (brain != null && data != null) Fixes(job?.check, brain, data, state, actions, nav, part.jobs.firstOrNull { it.kind == job }?.let(::jobLines).orEmpty()) { job = null }
                JobsBlock(part.jobs, filled, startOpen) { job = it.kind }
            }
        })
        if (plays2 != null) add(Block(1) { HowItWinsRow(plays2) { plays = true } })
        if (part.todo.isNotEmpty()) add(Block(1) {
            Column {
                TodoBlock(part.todo, { i -> state.slots.getOrNull(i)?.species?.let(::displayName) }) { onEdit(it.slot, it.field) }
            }
        })
        if (learn != null && score && !pending) add(Block(1) { learn() })
        add(Block(1) {
            Column {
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

    if (plays && plays2 != null) HowItWinsSheet(part.plans, plays2) { plays = false }
    // A job without fixes of its own: who does it, or why it is missing.
    part.jobs.firstOrNull { it.kind == job && (it.kind.check == null || brain == null || data == null) }?.let { j ->
        PixelBottomSheet({ job = null }, title = j.kind.label) {
            Column(Modifier.padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { jobLines(j).forEach { Text(it, style = MaterialTheme.pokiType.body) } }
        }
    }
}

/** Changes slot [Int] as it is now by the function, and says so in a message that offers Undo. */
internal typealias SlotChange = (Int, String, (TeamSlot) -> TeamSlot) -> Unit

/** Makes the changes between two teams on the team as it is now and says so in a message that offers Undo; false when they no longer fit it. */
internal typealias SlotsApply = (message: String, from: List<TeamSlot>, to: List<TeamSlot>) -> Boolean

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
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(horizontal = WIDE_PAGE_PAD).padding(top = Spacing.sm, bottom = Spacing.lg)) { content() } // bounded: the page gives both panes its height
    }
    pane(left)
    PixelVerticalDivider()
    pane(right)
}

/** The teams the grade was judged by, each with its Pokémon in words. */
internal fun metaTeamNames(analysis: TeamAnalysis, data: GameData?): List<Pair<String, String>> =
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
