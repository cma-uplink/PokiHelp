package app.pokihelp.boards

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.hasText
import app.pokihelp.core.data.TEAM_FOE_COUNT_DEFAULT
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.domain.brain.GoalState
import app.pokihelp.core.domain.brain.makeSpread
import app.pokihelp.core.domain.brain.spreadGoals
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.page.ADD_AS_GOAL
import app.pokihelp.feature.teams.page.GoalListBody
import app.pokihelp.feature.teams.page.GoalRow
import app.pokihelp.feature.teams.page.MAKE_SPREAD
import app.pokihelp.feature.teams.page.PICK_A_GOAL
import app.pokihelp.feature.teams.page.SlotEditorPage
import app.pokihelp.feature.teams.page.SlotStart
import app.pokihelp.feature.teams.page.SpreadAsk
import app.pokihelp.feature.teams.page.SpreadChoices
import app.pokihelp.feature.teams.page.SpreadStart
import app.pokihelp.feature.teams.page.TeamPageNav
import app.pokihelp.feature.teams.page.goalRow
import app.pokihelp.feature.teams.page.hitBackAnswer
import app.pokihelp.feature.teams.page.nearestMiss
import app.pokihelp.feature.teams.page.spreadFoes
import org.junit.Test

/** T19 to T19e: "Make spread" as it stands open in the slot editor, counted by the real spread maker. */
class MakeSpreadBoardsTest(look: String) : BoardTest(look) {
    private val f = SlotFixtures
    private val slots = f.team(f.garchomp.copy(item = "lifeorb"))
    private val b = TeamFixtures.brain
    private val options by lazy { spreadGoals(b, slots, 3, TEAM_FOE_COUNT_DEFAULT) }
    private fun goals(row: GoalRow) = options.filter { goalRow(it.goal) == row }
    private val rillaboom by lazy { hitBackAnswer(b, slots, 3, spreadFoes(b, options, TEAM_FOE_COUNT_DEFAULT).first { it.id == "rillaboom" }, "earthquake")!!.goal }
    private val three by lazy { listOf(goals(GoalRow.SURVIVE).first { it.state != GoalState.NO }.goal, goals(GoalRow.MOVE_BEFORE).first().goal, rillaboom) }
    /** A place of the team and its goals, one of them missed by little, so the near miss shows. */
    private val missed by lazy {
        slots.indices.asSequence().flatMap { i ->
            val all = spreadGoals(b, slots, i, TEAM_FOE_COUNT_DEFAULT)
            val met = all.filter { it.state == GoalState.MET }.distinctBy { goalRow(it.goal) }.take(2).map { it.goal }
            all.asSequence().filter { it.state != GoalState.MET }.map { i to met + it.goal }
        }.first { (i, g) -> makeSpread(b, slots, i, g)?.let(::nearestMiss) != null }
    }

    /** The open part in its page. */
    private fun part(start: SpreadStart, ready: String, at: Int = 3) {
        show {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                SlotEditorPage(
                    TeamFixtures.state(slots), at, object : TeamEditorActions {}, f.data, f.used(slots[at]), TeamPageNav(), {}, {}, {}, canUndo = true, brain = b, sources = SlotFixtures.Sources,
                    start = SlotStart(spread = true, make = start),
                )
            }
        }
        compose.waitUntil(120_000) { compose.onAllNodes(hasText(ready, substring = true)).fetchSemanticsNodes().isNotEmpty() }
        bringUp(if (start.ask == null) MAKE_SPREAD else if (start.ask == SpreadAsk.HIT_BACK) "Live it, then OHKO back" else "Live two hits in one turn")
    }

    @Test @Board("T19-make-spread") fun goals() { part(SpreadStart(three), "goals met"); save() }
    @Test @Board("T19a-make-spread-goals") fun survive() {
        val choices = SpreadChoices(options, spreadFoes(b, options, TEAM_FOE_COUNT_DEFAULT))
        val picked = choices.options.filter { goalRow(it.goal) == GoalRow.SURVIVE && it.state != GoalState.NO }.take(3).map { it.goal }
        board {
            SlotEditorPage(TeamFixtures.state(slots), 3, object : TeamEditorActions {}, f.data, f.used(slots[3]), TeamPageNav(), {}, {}, {}, canUndo = true, brain = b, sources = SlotFixtures.Sources)
            PickerDialog(GoalRow.SURVIVE.label, {}) { GoalListBody(GoalRow.SURVIVE, choices, picked, {}, {}, {}) }
        }
    }
    private fun foe(id: String) = spreadFoes(b, options, TEAM_FOE_COUNT_DEFAULT).indexOfFirst { it.id == id }.coerceAtLeast(0)
    @Test @Board("T19b-make-spread-hit-back", height = 600) fun hitBack() { part(SpreadStart(ask = SpreadAsk.HIT_BACK, foe = foe("sneasler")), ADD_AS_GOAL); save() }
    @Test @Board("T19c-make-spread-two-hits", height = 600) fun twoHits() { part(SpreadStart(ask = SpreadAsk.TWO_HITS, foe = foe("kingambit"), second = foe("charizardmegay")), ADD_AS_GOAL); save() }
    @Test @Board("T19d-make-spread-near-miss", height = 480) fun nearMiss() { missed.let { (at, goals) -> part(SpreadStart(goals), "goals met", at) }; save() }
    @Test @Board("T19e-make-spread-no-goal") fun noGoal() { part(SpreadStart(), PICK_A_GOAL); save() }
}
