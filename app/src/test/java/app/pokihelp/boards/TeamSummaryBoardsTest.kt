package app.pokihelp.boards

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.Invite
import app.pokihelp.core.domain.brain.Invites
import app.pokihelp.core.domain.brain.OrderFix
import app.pokihelp.core.domain.brain.OwnOrder
import app.pokihelp.core.domain.brain.SetFlag
import app.pokihelp.core.domain.brain.SetFlagKind
import app.pokihelp.core.domain.brain.ShiftNote
import app.pokihelp.core.domain.brain.combosOf
import app.pokihelp.core.domain.brain.gamePlan
import app.pokihelp.core.domain.brain.invites
import app.pokihelp.core.domain.brain.ownOrder
import app.pokihelp.feature.teams.page.AnalysisCache
import app.pokihelp.feature.teams.page.ChecksBlock
import app.pokihelp.feature.teams.page.GamePlanBlock
import app.pokihelp.feature.teams.page.GradeRow
import app.pokihelp.feature.teams.page.LearnRowBody
import app.pokihelp.feature.teams.page.LearnState
import app.pokihelp.feature.teams.page.MetaShiftBlock
import app.pokihelp.feature.teams.page.PlanExtras
import app.pokihelp.feature.teams.page.SheetField
import app.pokihelp.feature.teams.page.ShiftShown
import app.pokihelp.feature.teams.page.StatusRow
import app.pokihelp.feature.teams.page.SummarySkeleton
import app.pokihelp.feature.teams.page.SwitchInsBlock
import app.pokihelp.feature.teams.page.TeamAnalysis
import app.pokihelp.feature.teams.page.TeamCheck
import app.pokihelp.feature.teams.page.TeamTab
import app.pokihelp.feature.teams.page.Todo
import app.pokihelp.feature.teams.page.TodoBlock
import app.pokihelp.feature.teams.page.analysisPart
import app.pokihelp.feature.teams.page.headlines
import app.pokihelp.feature.teams.page.winPlans
import org.junit.Test

/** The team page's Summary tab (T3), worked out by the app's own engines for the fixture teams; samples only where live data or a match log is needed. */
class TeamSummaryBoardsTest(look: String) : BoardTest(look) {
    private val f = TeamFixtures
    private val games = f.games

    /** Waits for what the tab works out besides the score. */
    private fun ready(vararg texts: String) = texts.forEach { t -> compose.waitUntil(120_000) { compose.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty() } }

    private fun page() = show { TeamPageBoard() }

    @Test @Board("T3-summary") fun summary() { page(); ready("Lead"); save() }
    @Test @Board("T3-summary-font-1.3") fun largeText() { page(); ready("Lead"); save() }
    @Test @Board("T3-summary-tablet") fun tablet() {
        show { WithRail { TeamPageBoard(bars = false) } }
        ready("Back")
        save()
    }

    /**
     * The same state on the real page, for the boards that draw one block alone: the row with [row] is brought under the header, and
     * opened when [open].
     */
    private fun onPage(row: String, open: Boolean = true, slots: List<TeamSlot> = f.rain, analysis: TeamAnalysis? = null, learn: LearnState = games) {
        val worked = analysis ?: if (slots === f.rain) f.full else f.analysis(slots)
        show { TeamPageBoard(slots = slots, analysis = worked, learn = learn, bars = false) }
        ready(row)
        compose.waitForIdle()
        val node = compose.onAllNodesWithText(row, substring = true).onFirst()
        node.performScrollTo()
        if (open) node.performClick()
        compose.waitForIdle()
        val y = node.fetchSemanticsNode().positionInRoot.y
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy) and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).onFirst().performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, y - 400) }
        save()
    }
    private fun nobodyLeft() = f.rain.mapIndexed { i, s -> when (i) { 0 -> s.copy(item = null); 1 -> s.copy(item = "lifeorb"); 5 -> s.copy(moves = listOf("fakeout", null, null, null)); else -> s } }

    @Test @Board("T3a-summary-game-plan", extra = "page", height = 800) fun gamePlanOnThePage() = onPage("GAME PLAN")
    @Test @Board("T3a-summary-game-plan", extra = "scrolled") fun gamePlanEnd() = plan(f.rain, atEnd = true)
    @Test @Board("T3c-summary-calculating", extra = "page", height = 640) fun calculatingOnThePage() = board { CompositionLocalProvider(LocalInspectionMode provides true) { TeamPageBoard(analysis = null, bars = false) } }
    @Test @Board("T3d-summary-unavailable", extra = "page", height = 640) fun unavailableOnThePage() =
        onPage("Defense", open = false, analysis = f.full.input.copy(brain = null).let { input -> TeamTab.entries.fold(TeamAnalysis(input, pending = emptySet())) { a, t -> a.with(t, analysisPart(t, input, AnalysisCache()) {}) } })
    @Test @Board("T3e-summary-game-plan-warning", extra = "page", height = 800) fun warningOnThePage() = onPage("GAME PLAN", slots = slowTeam)
    @Test @Board("T3f-summary-learn-states", extra = "page", height = 640) fun learnOnThePage() = onPage("Learn from my games", open = false, learn = LearnState(true, 3))
    @Test @Board("T3g-summary-checks-open", extra = "page", height = 640) fun checksOnThePage() = onPage("to check")
    @Test @Board("T3h-summary-switch-ins-open", extra = "page", height = 800) fun switchInsOnThePage() = onPage("Switch-ins")
    @Test @Board("T3i-summary-left-to-do", extra = "page", height = 640) fun leftToDoOnThePage() = onPage("LEFT TO DO", open = false, slots = nobodyLeft())

    @Composable private fun Part(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.lg), content = content)

    private val slowTeam = listOf(
        TeamSlot("farigiraf", "armortail", "sitrusberry", Nature.QUIET, Stats(32, 0, 2, 32, 0, 0), listOf("trickroom", "beatup", "psychic", "protect")),
        TeamSlot("terrakion", "justified", "lifeorb", Nature.BRAVE, Stats(32, 32, 2, 0, 0, 0), listOf("earthquake", "rockslide", "closecombat", "protect")),
    ) + f.rain.take(4)

    private fun plan(slots: List<TeamSlot>, extras: PlanExtras = PlanExtras(), atEnd: Boolean = false) {
        show {
            Part {
                GamePlanBlock(gamePlan(f.brain, slots), winPlans(f.data, slots, true), false, PlanExtras(combosOf(f.brain, f.brain.membersOf(slots)).take(1), extras.invites ?: invites(f.brain, slots), extras.orders), null, startOpen = true)
                PixelDivider()
            }
        }
        // The app's plan is longer than the sample one: the picture shows its last rows, with the foes it draws in and the tie.
        if (atEnd) compose.onNode(hasScrollAction()).performTouchInput { repeat(6) { swipeUp() } }
        save()
    }
    @Test @Board("T3a-summary-game-plan") fun gamePlanOpen() = plan(f.rain)
    @Test @Board("T3e-summary-game-plan-warning") fun gamePlanWarning() = plan(
        slowTeam, PlanExtras(orders = ownOrder(f.brain, slowTeam).ifEmpty { listOf(OwnOrder(0, 1, "Farigiraf and Terrakion tie at 73", "", OrderFix(0, slowTeam[0], "1 Speed point less on Farigiraf makes it move first under Trick Room", null))) }), atEnd = true,
    )
    /** The top foe as one the team draws in and does not beat: the row the board shows with "Fix". */
    @Test @Board("T3e-summary-game-plan-warning", extra = "fix") fun drawsInUnbeaten() =
        plan(slowTeam, PlanExtras(invites = Invites(listOf(Invite(f.brain.threats.first(), 18, 20, 0.4, beaten = false, top = true)), emptyList(), 20)), atEnd = true)
    @Test @Board("T3-summary", extra = "320", width = 320, height = 1300) fun narrow() { page(); ready("Lead"); save() }
    @Test @Board("T3-summary", extra = "sideways", width = 800, height = 360) fun sideways() { page(); ready("Defense"); save() }
    @Test @Board("T3b-summary-not-complete") fun notComplete() = board { TeamPageBoard(slots = f.four, analysis = f.analysis(f.four), name = "Sand Rush", bars = false) }
    @Test @Board("T3c-summary-calculating") fun calculating() = board { CompositionLocalProvider(LocalInspectionMode provides true) { Part { SummarySkeleton(still = true) } } }
    @Test @Board("T3d-summary-unavailable") fun unavailable() = board {
        Part {
            GradeRow(null, false, {}) {}
            headlines(f.full).filter { it.tab != TeamTab.THREATS }.forEach { PixelDivider(); StatusRow(it) {} }
            PixelDivider()
        }
    }
    @Test @Board("T3f-summary-learn-states") fun learnStates() = board {
        Part {
            listOf(games to true, LearnState(true, 3) to false, LearnState(true, 14) to false, LearnState(false, 14) to false).forEach { (s, open) -> LearnRowBody(s, help = false, startOpen = open) {}; PixelDivider() }
        }
    }
    @Test @Board("T3g-summary-checks-open") fun checksOpen() = board {
        val shift = ShiftShown(ShiftNote(-1.8, "2026-12-20", "Mega Floette is used more now", "floettemega", "Mega Floette"), Change(1, ChangeKind.SET, "Archaludon", "Protect", "Flash Cannon", "beats Mega Floette", 1.1) { it }, false)
        fun check(slot: Int, text: String, from: String, to: String, gain: Double) = TeamCheck(SetFlag(slot, SetFlagKind.RARE_MOVE, text, f.rain[slot], "$from → $to", null, emptyList()), from, to, gain)
        Part {
            MetaShiftBlock(shift, "", startOpen = true) {}
            PixelDivider()
            ChecksBlock(listOf(check(1, "nothing hits Fairy", "Protect", "Flash Cannon", 1.1), check(3, "two Ground moves", "Stomping Tantrum", "Poison Jab", 0.6)), f.rain, f.data, startOpen = true) {}
            PixelDivider()
        }
    }
    @Test @Board("T3h-summary-switch-ins-open") fun switchInsOpen() = board { Part { SwitchInsBlock(f.full.summary!!.switchIns!!, f.data, startOpen = true) } }
    @Test @Board("T3i-summary-left-to-do") fun leftToDo() = board {
        val names = f.rain.map { f.data.speciesById.getValue(it.speciesId!!).name }
        Part {
            TodoBlock(
                listOf(Todo(1, SheetField.ITEM, "Item Clause: more than one Pokémon holds Life Orb.", broken = true), Todo(5, SheetField.MOVES, "Moves", "1 of 4"), Todo(0, SheetField.ITEM, "Item", "Not chosen")), names::get,
            ) {}
            PixelDivider()
            Spacer(Modifier.height(Spacing.xl))
            TodoBlock(emptyList(), names::get) {}
        }
    }
}
