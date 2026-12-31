package app.pokihelp.feature.teams.page

import android.app.Application
import app.pokihelp.TestApp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import app.pokihelp.boards.SlotFixtures
import app.pokihelp.boards.TeamFixtures
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.teams.TeamEditorActions
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The slot editor used with real taps: what opens, what a locked move says, what Undo puts back. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h1600dp-mdpi", application = TestApp::class)
class SlotEditorFlowTest {
    @get:Rule val compose = createComposeRule()
    private val f = SlotFixtures
    private var slots by mutableStateOf(f.team(f.garchomp))

    @OptIn(DelicateCoilApi::class)
    @Before fun offlinePictures() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context).coroutineContext(Dispatchers.Unconfined)
                .components { add(Interceptor { chain -> ErrorResult(null, chain.request, IOException("offline in tests")) }) }.build(),
        )
    }

    private fun set(slot: Int, to: TeamSlot) { slots = slots.toMutableList().also { it[slot] = to } }
    private val actions = object : TeamEditorActions {
        override fun onApplySlot(slot: Int, value: TeamSlot) = set(slot, value)
        override fun onReplaceTeam(team: Team) { slots = team.slots }
        override fun onNature(slot: Int, nature: Nature) = set(slot, slots[slot].copy(nature = nature))
        override fun onKeep(slot: Int, place: Int, on: Boolean) = set(slot, slots[slot].copy(keep = if (on) slots[slot].keep + place else slots[slot].keep - place))
    }

    private fun show(field: SheetField? = null, start: SlotStart = SlotStart()) = compose.setContent {
        CompositionLocalProvider(LocalInspectionMode provides true) {
            PokiHelpTheme(darkTheme = false) {
                Surface(Modifier.fillMaxSize()) {
                    SlotEditorPage(TeamFixtures.state(slots), 3, actions, f.data, f.used(slots[3]), TeamPageNav(), {}, {}, {}, field, canUndo = true, brain = TeamFixtures.brain, mostUsedOf = f::used, sources = SlotFixtures.Sources, start = start)
                }
            }
        }
    }
    private fun count(m: SemanticsMatcher) = compose.onAllNodes(m).fetchSemanticsNodes().size
    private fun wait(m: SemanticsMatcher) = compose.waitUntil(120_000) { Snapshot.sendApplyNotifications(); count(m) > 0 }

    @Test fun movesOpenAtAnUnlockedPlace() {
        show(SheetField.MOVES) // Earthquake, the first, is locked
        wait(hasText("Choose move"))
        assertEquals(0, count(hasText("is locked", substring = true)))
    }

    @Test fun withEveryMoveLockedItSaysSoAndUnlockOpensNothingElse() {
        slots = f.team(f.garchomp.copy(keep = setOf(0, 1, 2, 3)))
        show(SheetField.MOVES)
        wait(hasText("Earthquake is locked", substring = true))
        assertEquals(0, count(hasText("Choose move")))
        compose.onNode(hasText("Unlock") and hasClickAction()).performClick()
        compose.waitUntil(5_000) { slots[3].keep == setOf(1, 2, 3) }
    }

    @Test fun undoPutsBackThisPokemonAlone() {
        val was = f.garchomp.copy(ability = "sandveil", moves = listOf("aerialace", "dragonclaw", "rockslide", "stompingtantrum"), keep = emptySet())
        slots = f.team(was)
        show()
        compose.onNode(hasText(TUNE_SET) and hasClickAction()).performScrollTo().performClick()
        compose.onNode(hasText(BACK_TO_MOST_USED) and hasClickAction()).performClick()
        assertNotEquals(was, slots[3])
        wait(hasText("Undo") and hasClickAction())
        val others = slots.toMutableList().also { it[0] = it[0].copy(nature = Nature.HARDY) } // a teammate changes meanwhile
        slots = others
        compose.waitForIdle()
        compose.onNode(hasText("Undo") and hasClickAction()).performClick()
        compose.waitUntil(5_000) { slots[3] == was }
        assertEquals(Nature.HARDY, slots[0].nature)
    }

    @Test @Config(qualifiers = "w280dp-h1600dp-mdpi") fun aTapOnTheAbilityOpensItsList() {
        slots = f.team(TeamSlot("farigiraf", "armortail")) // three names don't fit as chips on a narrow window, so the ability is a field
        show()
        compose.onNode(hasContentDescription("Choose ability", substring = true) and hasClickAction()).performScrollTo().performClick()
        wait(hasText("Choose ability"))
    }

    @Test fun aTapOnAGoalRowOpensItsListAndPicks() {
        show(start = SlotStart(goals = true))
        compose.onNode(hasContentDescription("Survive", substring = true) and hasClickAction()).performScrollTo().performClick()
        wait(hasText("0 of ", substring = true) and hasText(" picked", substring = true))
        wait(hasContentDescription("already met", substring = true) and hasClickAction())
        compose.onAllNodes(hasContentDescription("already met", substring = true) and hasClickAction()).onFirst().performClick()
        wait(hasText("1 of ", substring = true) and hasText(" picked", substring = true))
        compose.onNodeWithContentDescription("Select all").performClick()
        wait(hasContentDescription("Clear all"))
        compose.onNodeWithText("Done").performClick()
        wait(hasText("goals met", substring = true))
    }

    @Test fun theMostUsedChipsStandUnderAllOptions() {
        slots = f.team(f.garchomp.copy(nature = Nature.ADAMANT))
        show(start = SlotStart(tips = true))
        compose.onNodeWithText("All options and sources").performScrollTo().performClick()
        val jolly = hasText("Jolly ", substring = true) and hasText("%", substring = true) and hasClickAction()
        wait(jolly)
        compose.onNode(jolly).performScrollTo().performClick()
        compose.waitUntil(5_000) { slots[3].nature == Nature.JOLLY }
    }
}
