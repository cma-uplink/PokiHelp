package app.pokihelp.boards

import app.pokihelp.core.designsystem.LocalProMode
import app.pokihelp.ui.Routes
import app.pokihelp.feature.promode.ProSwitchBar
import androidx.compose.runtime.CompositionLocalProvider
import app.pokihelp.feature.tracker.SavedBar
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Before
import app.pokihelp.boards.TrackerSample.ideas
import app.pokihelp.boards.TrackerSample.live
import app.pokihelp.boards.TrackerSample.read
import app.pokihelp.boards.TrackerSample.usage
import app.pokihelp.boards.TrackerSample.second
import app.pokihelp.boards.TrackerSample.battle
import app.pokihelp.boards.TrackerSample.setup
import app.pokihelp.boards.TrackerSample.FOES
import app.pokihelp.boards.TrackerSample.TEAM
import app.pokihelp.boards.TrackerSample.NOW
import app.pokihelp.boards.TrackerSample.data
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.domain.brain.BringPlan
import app.pokihelp.feature.tracker.BattlePage
import app.pokihelp.feature.tracker.EndGameSheet
import app.pokihelp.feature.tracker.EndState
import app.pokihelp.feature.tracker.GameLog
import app.pokihelp.feature.tracker.IdeasState
import app.pokihelp.feature.tracker.PasteSheet
import app.pokihelp.feature.tracker.PlanState
import app.pokihelp.feature.tracker.PreviewCalls
import app.pokihelp.feature.tracker.PreviewPage
import app.pokihelp.feature.tracker.ResumeDialog
import app.pokihelp.feature.tracker.SetEndSheet
import app.pokihelp.feature.tracker.SetSheet
import app.pokihelp.feature.tracker.SetupPage
import app.pokihelp.feature.tracker.TrackerCalls
import app.pokihelp.feature.tracker.TrackerSession
import app.pokihelp.feature.tracker.TrackerStage
import app.pokihelp.feature.tracker.TrackerState
import org.junit.Test

/** Batch 11, the battle tracker: K1 to K5c. The battle is a real log, replayed and read by the real engine. */
class TrackerBoardsTest(look: String) : BoardTest(look) {
    private fun tap(text: String, last: Boolean = false) { compose.onAllNodesWithText(text).let { if (last) it.onLast() else it.onFirst() }.performClick(); fade() }
    /** Lets the mark of the tap fade before the picture. */
    private fun fade() { compose.waitForIdle(); compose.mainClock.advanceTimeBy(1_000); Thread.sleep(400); compose.waitForIdle() }
    private fun tapTile(name: String) { compose.onAllNodesWithContentDescription(name).onFirst().performClick(); compose.waitForIdle() }
    /** As on a phone: a tapped control does not stay focused. */
    @Before fun touch() = InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
    /** Waits for numbers worked out off the main thread. */
    private fun settle() { repeat(12) { Thread.sleep(250); compose.waitForIdle() } }

    @Composable
    private fun Setup(s: TrackerSession = setup) = Column { SetupPage(data, s, listOf(TEAM), true, {}, {}, { _, _ -> }, {}, {}, {}, {}, {}) }
    @Test @Board("K1-tracker-set-up") fun setUp() = board { Setup() }
    @Test @Board("K1a-tracker-in-progress") fun inProgress() = board { Battle(); ResumeDialog(data, battle.session, NOW, {}, {}) }

    private val preview get() = read(battle.session.copy(stage = TrackerStage.PREVIEW, games = listOf(GameLog(myBrought = listOf(0, 3, 4), myLeads = listOf(0, 4), oppLeads = listOf(0, 2)))))
    private val plan = PlanState(BringPlan(listOf(0, 4, 3, 1), listOf(0, 4), listOf(3, 1), 0.6, emptyList(), emptyList(), emptyList()), null)
    @Composable
    private fun Preview() = Column { PreviewPage(data, preview, plan, usage, 2, PreviewCalls()) }
    @Test @Board("K2-tracker-team-preview") fun teamPreview() = board { Preview() }
    @Test @Board("K2a-tracker-guess") fun guess() { show { Preview() }; tap("Whimsicott"); save() }

    @Composable
    private fun Battle(st: TrackerState = battle, ideas: IdeasState = IdeasState.Closed, saved: Boolean = false, over: @Composable () -> Unit = {}) {
        var open by remember { mutableStateOf(false) }
        val calls = remember { object : TrackerCalls { override fun ideas(open_: Boolean) { open = open_ } } }
        BattlePage(data, st, live, ideas, usage, calls, {}, ideasOpen = open, savedBar = if (saved) ({ SavedBar(st.session, {}, {}) {} }) else null)
        over()
    }
    @Test @Board("K3-tracker-battle") fun battlePage() = board { Battle() }
    /** Not a board of its own: the same page under the tool switch that Pro mode adds. */
    @Test @Board("K3-tracker-battle") fun battleInProMode() {
        show { CompositionLocalProvider(LocalProMode provides true) { Column { ProSwitchBar(Routes.TRACKER) {}; Battle() } } }
        save("K3-tracker-battle-pro")
    }
    @Test @Board("K3-tracker-battle-font-1.3") fun battleLarge() = board { Battle() }
    @Test @Board("K3-tracker-battle-tablet") fun battleTablet() = board { Battle(ideas = ideas) }
    @Test @Board("K3a-tracker-live-calcs") fun liveCalcs() { show { Battle() }; tap("Live calcs"); save() }
    @Test @Board("K3b-tracker-turn-ideas") fun turnIdeas() { show { Battle(ideas = ideas) }; tap("Turn ideas"); save() }
    @Test @Board("K3c-tracker-earlier-games") fun earlierGames() { show { Battle(second) }; tap("Seen in game 1"); save() }

    @Test @Board("K4a-log-move-who") fun moveWho() { show { Battle() }; tap("Move"); save() }
    @Test @Board("K4b-log-move-which") fun moveWhich() { show { Battle() }; tap("Move"); tap("Sneasler", last = true); save() }
    @Test @Board("K4c-log-move-target") fun moveTarget() { show { Battle() }; tap("Move"); tap("Sneasler", last = true); tap("Close Combat", last = true); save() }
    @Test @Board("K4d-log-move-hp") fun moveHp() { show { Battle() }; tap("Move"); tap("Sneasler", last = true); tap("Close Combat", last = true); tap("Garchomp", last = true); settle(); save() }
    @Test @Board("K4e-log-item") fun item() { show { Battle() }; tap("Item"); save() }
    @Test @Board("K4f-log-ability") fun ability() { show { Battle() }; tap("Ability"); compose.onAllNodesWithContentDescription("Kingambit").onLast().performClick(); save() }
    @Test @Board("K4g-log-switch") fun switch() { show { Battle() }; tap("Switch"); tap("Pelipper", last = true); save() }
    @Test @Board("K4h-log-fainted") fun fainted() { show { Battle() }; tap("Fainted"); save() }
    @Test @Board("K4i-log-field") fun field() { show { Battle() }; tap("More"); tap("Field", last = true); save() }
    @Test @Board("K4j-log-more") fun more() { show { Battle() }; tap("More"); save() }
    @Test @Board("K4k-log-pokemon") fun pokemon() { show { Battle() }; tap("Kingambit"); save() }
    @Test @Board("K4l-log-matchup") fun matchup() {
        show { Battle() }
        tap("Live calcs")
        compose.onAllNodes(hasContentDescription("Garchomp, ", substring = true) and hasContentDescription(" on Kingambit", substring = true)).onFirst().performClick()
        compose.waitUntil(30_000) { compose.onAllNodesWithText("moves first", substring = true).fetchSemanticsNodes().isNotEmpty() } // worked out beside the page
        settle(); save()
    }
    @Test @Board("K4m-log-paste-team") fun paste() = board {
        Battle { PasteSheet(data, {}, start = "Whimsicott @ Focus Sash\nAbility: Prankster\n- Tailwind\n- Moonblast\n\n" + FOES.filter { it != "whimsicott" }.joinToString("\n\n") { data.speciesById.getValue(it).name + " @ Life Orb" }) {} }
    }

    @Test @Board("K5-end-game") fun end() { show { Battle { EndGameSheet(data, battle, EndState.Idle, 1612, { _, _, _, _ -> }, {}) {} } }; tap("Win"); save() }
    private fun won(vararg r: MatchResult) = battle.session.copy(setName = "Winter set", games = r.map { battle.session.game.copy(result = it) })
    @Test @Board("K5a-end-game-saved") fun saved() = board { Battle(read(won(MatchResult.WIN)), saved = true) { SetSheet(won(MatchResult.WIN), {}, {}) {} } }
    @Test @Board("K5b-end-set-saved") fun setSaved() = board { Battle(read(won(MatchResult.WIN, MatchResult.LOSS, MatchResult.WIN)), saved = true) { SetEndSheet(won(MatchResult.WIN, MatchResult.LOSS, MatchResult.WIN), {}, {}) {} } }
    @Test @Board("K5c-end-log-full") fun full() = board { Battle { EndGameSheet(data, battle, EndState.ConfirmDrop, 1612, { _, _, _, _ -> }, {}) {} } }
}
