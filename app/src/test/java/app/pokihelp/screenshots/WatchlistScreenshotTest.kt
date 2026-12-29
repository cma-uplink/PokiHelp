package app.pokihelp.screenshots

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.data.UpdateResult
import app.pokihelp.core.data.meta.parseTournamentFile
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.feature.meta.MetaViewModel
import app.pokihelp.feature.meta.WatchUi
import app.pokihelp.feature.meta.WatchlistTab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Test
import java.io.File

/**
 * The Meta Watchlist for a saved team, on the bundled Smogon usage file and tournament list (no live ranks), with the real
 * team brain. The tab reads its view model, so the test builds one with in-memory teams and no store; the duels run inline.
 */
class WatchlistScreenshotTest(look: Look) : ScreenshotTest(look) {
    private val vm = MetaViewModel(
        RealData.data,
        usage = flowOf(parseUsageFile(File("src/main/assets/meta/usage.json").readText())),
        tournaments = flowOf(parseTournamentFile(File("src/test/resources/meta/tournaments-2026-12-21.json").readText())),
        format = flowOf(BattleFormat.DOUBLES),
        teams = MutableStateFlow(TeamsState(listOf(Team("a", "Rain Balance", BrainFixtures.meta[1].slots)))),
        pending = flowOf(emptyMap()),
        brains = { flowOf(BrainFixtures.usageBrain()) },
        check = { UpdateResult.UP_TO_DATE },
        save = { false },
        applyEdit = {},
        seen = { null },
        markSeen = { _, _ -> },
        newId = { "new" },
        loadGraceMs = 0,
        work = Dispatchers.Unconfined,
    )

    @After fun closeViewModel() = vm.viewModelScope.cancel()

    @Test fun watchlist() {
        show {
            val s by vm.state.collectAsStateWithLifecycle()
            s?.let { WatchlistTab(vm, it, RealData.data, rememberLazyListState(), checking = false, writing = false, {}, {}, {}, { _, _ -> }) }
        }
        compose.waitUntil(WAIT_MS) { vm.watch.value is WatchUi.Ready }
        snapNow("meta_watchlist")
    }

    private companion object { const val WAIT_MS = 60_000L }
}
