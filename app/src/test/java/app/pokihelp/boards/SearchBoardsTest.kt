package app.pokihelp.boards

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.SearchResults
import app.pokihelp.feature.search.FoundTeam
import app.pokihelp.feature.search.SearchContent
import app.pokihelp.feature.search.SearchUiState
import app.pokihelp.feature.search.matchTools
import app.pokihelp.feature.search.searchEverything
import app.pokihelp.feature.search.searchTools
import app.pokihelp.feature.teams.brainui.GradeView
import app.pokihelp.ui.BarTab
import org.junit.Test

/** Batch 1: the search page, empty, with results and with none. */
class SearchBoardsTest(look: String) : BoardTest(look) {
    private val f = HomeFixtures

    @Composable
    private fun Page(state: SearchUiState, recent: List<String> = emptyList(), bar: Boolean = false) = Column(Modifier.fillMaxSize()) {
        SearchContent(f.data, state, {}, {}, {}, {}, Modifier.weight(1f), recentSearches = recent)
        if (bar) BottomBar(BarTab.Home)
    }

    @Test @Board("H4-search") fun start() = board { Page(SearchUiState(), listOf("garchomp", "trick room", "life orb")) }
    @Test @Board("H4a-search-results") fun results() = board {
        val ranks = mapOf("charizardmegay" to 4, "garchomp" to 7, "archaludon" to 9)
        val grades = mapOf("a" to f.glance().grade!!, "b" to GradeView("B", "Grade B · 71 of 100", "Grade B, 71 of 100", StatusTone.WARN))
        val teams = f.teams.mapIndexed { i, t -> FoundTeam(t.item, listOf("Garchomp", "Mega Charizard Y")[i]) }
        Page(SearchUiState("ch", searchEverything("ch", f.data, ranks), matchTools("ch", searchTools()), teams, ranks = ranks, grades = grades), bar = true)
    }
    @Test @Board("H4b-search-nothing") fun nothing() = board { Page(SearchUiState("garchmop", SearchResults(emptyList(), emptyList(), emptyList(), emptyList()))) }
}
