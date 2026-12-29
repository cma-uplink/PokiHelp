package app.pokihelp.boards

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.BlockKind
import app.pokihelp.core.data.BlocksState
import app.pokihelp.core.data.BlocksStore
import app.pokihelp.core.designsystem.components.BottomBarRoom
import app.pokihelp.core.designsystem.components.LocalBottomBarRoom
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.bottomBarRoom
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.feature.settings.BlockTarget
import app.pokihelp.feature.settings.DontSuggest
import app.pokihelp.feature.settings.DontSuggestHost
import app.pokihelp.feature.settings.LocalDontSuggest
import app.pokihelp.feature.settings.SuggestionsForTeam
import app.pokihelp.feature.settings.THIS_TEAM
import app.pokihelp.feature.teams.page.CORES_TITLE
import app.pokihelp.feature.teams.page.ProvenCoresBody
import app.pokihelp.feature.teams.page.coresSource
import app.pokihelp.feature.teams.page.styleCores
import app.pokihelp.ui.BarTab
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Test

/** What stands around the builder on a team: the score details, proven cores and Don't suggest. The answers are the app's own engines' on the fixture team. */
class TeamEnginesBoardsTest(look: String) : BoardTest(look) {
    private val f = TeamFixtures
    private val e = EngineFixtures

    /** [sheet] over the team page, which keeps still. */
    private fun over(sheet: @Composable () -> Unit) = show { CompositionLocalProvider(LocalInspectionMode provides true) { TeamPageBoard(); sheet() } }
    private fun spoken(text: String) = compose.waitUntil(240_000) { compose.onAllNodesWithContentDescription(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun ready(text: String) = compose.waitUntil(240_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Test @Board("B13-score-details") fun scoreDetails() {
        show { TeamPageBoard() }
        compose.onAllNodesWithContentDescription("Weakest:", substring = true).onFirst().performClick()
        ready("Score details")
        save()
    }

    @Test @Board("B15-proven-cores") fun provenCores() {
        over { PickerDialog(CORES_TITLE, {}) { ProvenCoresBody(e.cores, coresSource(MetaBrainFixture.tournaments, f.data), f.data) {} } }
        compose.onAllNodesWithText("Counted in", substring = true).onFirst().performClick()
        save()
    }

    // Sizes no board shows: a small phone with large text, and a phone on its side.
    @Test @Board("B13-score-details", height = 1400, extra = "small", width = 320, font = 1.3f) fun detailsSmall() = scoreDetails()

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val dont = DontSuggest(BlocksStore(MemoryPrefsStore(), io = Dispatchers.Unconfined), scope)
    private val incineroar = BlockTarget(BlockKind.POKEMON, "incineroar", "Incineroar")
    @After fun stop() = scope.cancel()

    @Composable private fun Here(content: @Composable () -> Unit) = CompositionLocalProvider(LocalDontSuggest provides dont) { SuggestionsForTeam("rain"); content() }
    @Test @Board("B16-dont-suggest") fun dontSuggest() { over { Here { DontSuggestHost(dont, BlocksState(emptyList())) } }; compose.runOnIdle { dont.ask(listOf(incineroar)) }; save() }
    @Test @Board("B16a-dont-suggest-done") fun dontSuggestDone() {
        show {
            CompositionLocalProvider(LocalBottomBarRoom provides remember { BottomBarRoom() }) { Here {
                Column(Modifier.fillMaxSize()) {
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.bottomBarRoom()) { BottomBar(BarTab.Teams) }
                }
                DontSuggestHost(dont, BlocksState(emptyList()))
            } }
        }
        compose.runOnIdle { dont.choose(incineroar, THIS_TEAM, "rain") }
        save()
    }
}

/** What the engines find for the fixture team, worked out once a run. */
internal object EngineFixtures {
    private val f = TeamFixtures
    val cores by lazy { styleCores(MetaBrainFixture.tournaments, f.data) }
}
