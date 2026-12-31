package app.pokihelp.boards

import app.pokihelp.core.domain.inDex
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.platform.LocalInspectionMode
import app.pokihelp.feature.dex.addRows
import app.pokihelp.feature.dex.metaRowHits
import app.pokihelp.feature.dex.movesTab
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.core.data.meta.parseTournamentFile
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.dex.AddToTeamBody
import app.pokihelp.feature.dex.CollapsedHeader
import app.pokihelp.feature.dex.DEX_HELP
import app.pokihelp.feature.dex.DetailActions
import app.pokihelp.feature.dex.DetailContent
import app.pokihelp.feature.dex.DetailInputs
import app.pokihelp.feature.dex.DetailMeta
import app.pokihelp.feature.dex.DetailTab
import app.pokihelp.feature.dex.DetailTabRow
import app.pokihelp.feature.dex.DetailUiState
import app.pokihelp.feature.dex.DexContent
import app.pokihelp.feature.dex.DexFilters
import app.pokihelp.feature.dex.HeroTaps
import app.pokihelp.feature.dex.MatchupDetailSheet
import app.pokihelp.feature.dex.MatchupSheetHost
import app.pokihelp.feature.dex.MatchupsTab
import app.pokihelp.feature.dex.MetaView
import app.pokihelp.feature.dex.PokemonPeekSheet
import app.pokihelp.feature.dex.StatsTab
import app.pokihelp.feature.dex.buildDetail
import app.pokihelp.feature.dex.peekCard
import app.pokihelp.feature.dex.UsageTab
import app.pokihelp.ui.BarTab
import app.pokihelp.ui.LIST_PANE_MAX_WIDTH
import app.pokihelp.ui.ListDetailPanes
import app.pokihelp.ui.LocalOpenBeside
import app.pokihelp.ui.LocalPageBeside
import app.pokihelp.ui.PaneLayout
import java.io.File
import kotlinx.coroutines.Dispatchers
import org.junit.Test

/** The Pokémon page's header and tabs with the real game data and one month of Smogon usage. */
class DetailBoardsTest(look: String) : BoardTest(look) {
    private val data = RealData.data
    private val none = object : DetailActions {}

    private fun state(id: String, tab: DetailTab = DetailTab.STATS, sp: Stats = Stats.ZERO, nature: Nature? = null, meta: DetailMeta = DetailMeta()): DetailUiState =
        buildDetail(DetailInputs(id, tab = tab, sp = sp, plus = nature?.plus, minus = nature?.minus, picked = nature), data, meta, emptySet(), setOf("garchomp", "raichu", "zeraoramega"))

    @Composable
    // Inspection: the "Have it" tile needs no app container then.
    private fun Page(s: DetailUiState) = CompositionLocalProvider(LocalInspectionMode provides true) { DetailContent(s, data, none, {}, {}, {}, onBuildAround = {}) }

    private fun page(id: String) = board { Page(state(id)) }

    @Test @Board("P1-pokemon-header") fun header() = page("garchomp")
    @Test @Board("P1a-pokemon-header-small") fun headerSmall() = board { Column { CollapsedHeader(state("garchomp"), none, HeroTaps()); DetailTabRow(DetailTab.STATS) {} } }
    @Test @Board("P1b-pokemon-header-forms") fun headerForms() = page("raichu")
    @Test @Board("P1c-pokemon-header-upcoming") fun headerUpcoming() = page("zeraoramega")

    private fun stats() = board { DexSubPage(bar = false) { Page(state("garchomp")) } }
    @Test @Board("P2-pokemon-stats") fun statsTab() = stats()
    @Test @Board("P2-pokemon-stats-font-1.3") fun statsLargeText() = stats()
    private val jolly = Stats(2, 32, 0, 0, 0, 32)
    @Test @Board("P2-pokemon-stats-tablet") fun statsTablet() {
        show {
            TabPage(BarTab.Dex, DEX_HELP, rail = true) {
                ListDetailPanes(PaneLayout(true, LIST_PANE_MAX_WIDTH), androidx.compose.ui.unit.Dp(1200f), {
                    CompositionLocalProvider(LocalOpenBeside provides "garchomp") {
                        DexContent(data, DexFilters(), {}, {}, {}, {}, {}, {}, {})
                    }
                }) { CompositionLocalProvider(LocalPageBeside provides true) { Page(state("garchomp", sp = jolly, nature = Nature.JOLLY)) } }
            }
        }
        compose.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasText("Garchomp"))
        openSpread()
    }
    /** Opens the spread and lets the tap's ripple end. */
    private fun openSpread() { compose.onNodeWithText("Try a spread").performClick(); compose.waitForIdle(); compose.mainClock.advanceTimeBy(1000); save() }
    private val usage by lazy { parseUsageFile(File("src/test/resources/meta/real_usage_2026-12-21.json").readText()) }
    private val cups by lazy { parseTournamentFile(File("src/test/resources/meta/real_tournaments_2026-12-21.json").readText()) }
    private val smogon by lazy { DetailMeta(usage = usage, tournaments = cups, shown = ShownUsage(usage.doubles, live = false, updated = null)) }
    private val live by lazy { smogon.copy(shown = ShownUsage(usage.doubles!!.copy(rankOnly = true), live = true, updated = "2026-12-26")) }
    private fun tab(s: DetailUiState) = Unit.also { show { Tab(s) } }

    /** The boards that draw a tab without the header above it. */
    @Composable
    private fun Tab(s: DetailUiState) = Column(Modifier.verticalScroll(rememberScrollState())) {
        DetailTabRow(s.inputs.tab) {}
        when (s.inputs.tab) {
            DetailTab.USAGE -> UsageTab(s.usage, s.name, speciesId = s.species.id)
            DetailTab.MATCHUPS -> MatchupsTab(s.matchups, s.name, {}, s.attackers, s.targets, host(s))
            else -> LazyColumn(Modifier.heightIn(max = 900.dp)) { movesTab(s, none) {} }
        }
    }
    private fun host(s: DetailUiState) = MatchupSheetHost(data, s.species, s.matchupSets, {}, work = Dispatchers.Unconfined)

    @Test @Board("P3-pokemon-usage") fun usageTab() = board { DexSubPage(bar = false) { Page(state("garchomp", DetailTab.USAGE, meta = smogon)) } }
    @Test @Board("P3a-pokemon-usage-none") fun usageNone() { tab(state("beedrill", DetailTab.USAGE, meta = smogon.copy(shown = ShownUsage(usage.doubles!!.let { f -> f.copy(pokemon = f.pokemon.filter { it.id != "beedrill" }) }, false, null), tournaments = null, usage = usage.copy(doubles = usage.doubles!!.let { f -> f.copy(pokemon = f.pokemon.filter { it.id != "beedrill" }) })))); save() }
    @Test @Board("P3b-pokemon-usage-tournament") fun usageTournament() { tab(state("garchomp", DetailTab.USAGE, meta = smogon)); compose.onNodeWithText("Tournament").performClick(); save() }
    @Test @Board("P3c-pokemon-usage-rank-only") fun usageRankOnly() { tab(state("garchomp", DetailTab.USAGE, meta = live)); save() }
    @Test @Board("P4-pokemon-matchups") fun matchups() = board { DexSubPage(bar = false) { Page(state("garchomp", DetailTab.MATCHUPS, meta = smogon)) } }
    @Test @Board("P4a-pokemon-matchups-threatened") fun threatened() {
        val s = state("garchomp", DetailTab.MATCHUPS, meta = smogon)
        // Scrolled past the damage it takes, as the board is.
        show { Column { DetailTabRow(DetailTab.MATCHUPS) {}; Column(Modifier.verticalScroll(remember { ScrollState(460) })) { MatchupsTab(s.matchups, s.name, {}, s.attackers, s.targets, host(s)) } } }
        compose.onNodeWithText("Threatened by").performClick(); save()
    }
    @Test @Board("P5-matchup-detail") fun matchupDetail() {
        val s = state("garchomp", DetailTab.MATCHUPS, meta = smogon)
        board { DexSubPage(bar = false) { Page(s) }; MatchupDetailSheet(host(s), data.speciesById.getValue("incineroar"), MetaView.STRONG_AGAINST, metaRowHits(MetaView.STRONG_AGAINST, "incineroar", s.targets, s.attackers)) {} }
    }
    @Test @Board("P6-pokemon-moves") fun moves() = board { DexSubPage(bar = false) { Page(state("garchomp", DetailTab.MOVES, meta = smogon)) } }

    private fun physicalCommon(query: String = "") =
        buildDetail(DetailInputs("garchomp", tab = DetailTab.MOVES, categories = setOf("Physical"), commonOnly = true, moveQuery = query), data, smogon, emptySet(), emptySet())
    @Test @Board("P6a-pokemon-moves-filtered") fun movesFiltered() { tab(physicalCommon()); save() }
    @Test @Board("P6b-pokemon-moves-none") fun movesNone() { tab(physicalCommon("surf")); save() }
    @Test @Board("P7-peek") fun peek() = board {
        TabPage(BarTab.Dex, DEX_HELP) { DexContent(data, DexFilters(), {}, {}, {}, {}, {}, {}, {}) }
        PokemonPeekSheet(data, peekCard(data.speciesById.getValue("garchomp"), data, smogon.shown, usage.label, true), {}, {}, {}, {}, onDontSuggest = {})
    }

    private val ownChomp = TeamSlot("garchomp", ability = "roughskin", item = "choicescarf", moves = listOf("dragonclaw", "earthquake", "rockslide", "stompingtantrum"))
    private fun peekAlone(own: TeamSlot? = null, id: String = "garchomp") = board { PokemonPeekSheet(data, peekCard(data.speciesById.getValue(id), data, smogon.shown, usage.label, true, own), {}, {}, {}, {}, onDontSuggest = {}) }
    @Test @Board("P7-peek", extra = "own") fun peekOwn() = peekAlone(ownChomp)
    @Test @Board("P7-peek", extra = "font-1.3", font = 1.3f) fun peekLargeText() = peekAlone()
    @Test @Board("P7-peek", extra = "320", width = 320) fun peekNarrow() = peekAlone()
    @Test @Board("P7-peek", extra = "seven-weak") fun peekManyWeak() = peekAlone(id = data.species.filter { it.inDex }.maxBy { s -> app.pokihelp.feature.dex.matchupGroups(data.typeChart, s).filter { it.first > 1 }.sumOf { it.second.size } }.id)
    @Test @Board("D1-dex-pokemon", extra = "hold-hint") fun holdHint() = board { TabPage(BarTab.Dex, DEX_HELP) { DexContent(data, DexFilters(), {}, {}, {}, {}, {}, {}, {}, onCloseHoldHint = {}) } }

    private fun team(id: String, name: String, vararg ids: String) = Team(id, name, List(6) { i -> TeamSlot(ids.getOrNull(i)) })
    @Test @Board("P8-add-to-team") fun addToTeam() {
        val teams = listOf(
            team("s", "Sun Offense", "charizard", "venusaur", "farigiraf", "incineroar", "archaludon", "whimsicott"), team("d", "Sand Rush", "tyranitar", "garchomp", "excadrill"),
            team("t", "Trick Room", "farigiraf", "torkoal", "incineroar"), team("r", "Rain Balance", "pelipper", "archaludon", "rillaboom", "basculegion"),
        )
        board {
            DexSubPage(bar = false) { Page(state("garchomp", DetailTab.MATCHUPS, meta = smogon)) }
            PixelBottomSheet({}, title = "Add Garchomp to") { AddToTeamBody(data, addRows(data, teams, "garchomp", listOf("r", "t")), "Garchomp", {}) {} }
        }
    }
    @Test @Board("P8a-add-to-team-done") fun added() = board {
        val bar = remember { SnackbarHostState() }
        LaunchedEffect(Unit) { bar.showSnackbar("Added Garchomp to Rain Balance", "Open", duration = SnackbarDuration.Long) }
        DexSubPage(bar = false) { Box(Modifier.fillMaxSize()) { Page(state("garchomp")); PixelSnackbarHost(bar, Modifier.align(Alignment.BottomCenter)) } }
    }

    @Test @Board("P2a-pokemon-stats-spread") fun spread() {
        show { Column(Modifier.verticalScroll(rememberScrollState())) { StatsTab(state("garchomp", sp = jolly, nature = Nature.JOLLY), none) {} } }
        openSpread()
    }
}
