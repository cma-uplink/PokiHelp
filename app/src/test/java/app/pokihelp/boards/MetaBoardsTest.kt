package app.pokihelp.boards

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.LiveMovers
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.components.PixelTabRow
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.dex.DetailActions
import app.pokihelp.feature.dex.DetailContent
import app.pokihelp.feature.dex.DetailTab
import app.pokihelp.feature.dex.previewDetailData
import app.pokihelp.feature.dex.previewDetailState
import app.pokihelp.feature.meta.FixOption
import app.pokihelp.feature.meta.FixesSheet
import app.pokihelp.feature.meta.FixesUi
import app.pokihelp.feature.meta.META_TABS
import app.pokihelp.feature.meta.MetaLoadProblem
import app.pokihelp.feature.meta.MetaState
import app.pokihelp.feature.meta.MoverSections
import app.pokihelp.feature.meta.MoversTab
import app.pokihelp.feature.meta.TeamsTab
import app.pokihelp.feature.meta.TourFilter
import app.pokihelp.feature.meta.TournamentContent
import app.pokihelp.feature.meta.UsageLoading
import app.pokihelp.feature.meta.UsageTab
import app.pokihelp.feature.meta.WatchRow
import app.pokihelp.feature.meta.WatchUi
import app.pokihelp.feature.meta.WatchlistContent
import app.pokihelp.feature.meta.buildMetaState
import app.pokihelp.feature.meta.tournamentHelp
import app.pokihelp.feature.meta.watchlistFor
import app.pokihelp.screenshots.ScreenFixtures
import app.pokihelp.ui.BarTab
import app.pokihelp.ui.ListDetailPanes
import app.pokihelp.ui.LocalOpenBeside
import app.pokihelp.ui.LocalPageBeside
import app.pokihelp.ui.Routes
import app.pokihelp.ui.SubTopBar
import app.pokihelp.ui.paneLayoutFor
import app.pokihelp.ui.titleIconFor
import org.junit.Test

/** The 25 boards of the Meta tab, on the bundled Smogon file, the bundled tournaments and a live list made from the file's ranks. */
class MetaBoardsTest(look: String) : BoardTest(look) {
    private val data get() = RealData.data
    private val smogon get() = ScreenFixtures.metaState

    @Composable
    private fun Usage(s: MetaState, view: Int = 0, names: Boolean = false, query: String = "", searching: Boolean = false, online: Boolean = true) =
        // No app container here, so nothing is loaded.
        CompositionLocalProvider(LocalInspectionMode provides true) { UsageTab(s, data, rememberLazyListState(), false, {}, {}, query, {}, view, {}, {}, names = names, searching = searching, online = online) }

    /** The Meta tab as the shell draws it, on [tab]. */
    @Composable
    private fun Meta(tab: Int, content: @Composable () -> Unit) = TabPage(BarTab.Meta) {
        Column(Modifier.fillMaxSize()) { PixelTabRow(META_TABS, tab, {}); Box(Modifier.weight(1f)) { content() } }
    }

    @Test @Board("M1-usage") fun usage() = board { Meta(0) { Usage(live) } }
    @Test @Board("M1-usage-font-1.3") fun usageLarge() = board { Meta(0) { Usage(live) } }
    @Test @Board("M1-usage-tablet") fun usageTablet() = board {
        TabPage(BarTab.Meta, rail = true) {
            val layout = paneLayoutFor(WidthClass.Expanded, 1200.dp)
            ListDetailPanes(
                layout, 1200.dp,
                { CompositionLocalProvider(LocalOpenBeside provides "garchomp") { Column(Modifier.fillMaxSize()) { PixelTabRow(META_TABS, 0, {}); Usage(live) } } },
            ) {
                CompositionLocalProvider(LocalPageBeside provides true, LocalInspectionMode provides true) {
                    DetailContent(previewDetailState(DetailTab.USAGE), previewDetailData, object : DetailActions {}, {}, {}, {})
                }
            }
        }
    }
    @Test @Board("M1a-usage-search") fun search() = board { Usage(live, query = "garch", searching = true) }
    @Test @Board("M1b-usage-smogon") fun smogonList() = board { Usage(smogon) }
    @Test @Board("M1c-usage-ranks-only") fun ranksOnly() = board { Usage(firstDay) }
    @Test @Board("M1d-usage-offline") fun offline() = board { Usage(live, online = false) }
    @Test @Board("M1d2-usage-offline-empty") fun offlineEmpty() = board { Meta(0) { app.pokihelp.feature.meta.MetaList(rememberLazyListState()) { item { MetaLoadProblem(false, {}, online = false) } } } }
    @Test @Board("M1e-usage-loading") fun loading() = board {
        CompositionLocalProvider(LocalInspectionMode provides true) { UsageLoading(rememberLazyListState(), 0, {}, "", {}, false, {}) } // the grey at once, not after its wait
    }
    @Test @Board("M2-tiers") fun tiers() = board { Meta(0) { Usage(live, view = 1) } }
    @Test @Board("M2a-tiers-names") fun tierNames() = board { Usage(live, view = 1, names = true) }

    @Test @Board("M3-movers") fun movers() = board { Meta(1) { MoversTab(smogon, rememberLazyListState(), false, {}, {}) } }
    @Test @Board("M3a-movers-too-early") fun moversTooEarly() = board {
        Meta(1) { MoversTab(oneMonth, rememberLazyListState(), false, {}, {}) }
    }
    @Test @Board("M3b-movers-none") fun moversNone() = board {
        Meta(1) { MoversTab(smogon.copy(movers = MoverSections(emptyList(), emptyList(), emptyList())), rememberLazyListState(), false, {}, {}) }
    }

    @Composable
    private fun Teams(start: TourFilter = TourFilter()) {
        var filter by remember { mutableStateOf(start) }
        TeamsTab(smogon, data, rememberLazyListState(), false, {}, { _, _ -> }, { _, _ -> }, {}, filter, { filter = it }, {})
    }
    @Test @Board("M4-teams") fun teams() = board { Meta(2) { Teams() } }
    @Test @Board("M4a-teams-filters") fun teamFilters() {
        show { Teams(TourFilter(listOf("incineroar", "rillaboom"), listOf("sinistcha"))) }
        compose.onNodeWithText("Has 2").performClick()
        save()
    }
    @Test @Board("M4b-teams-none") fun teamsNone() {
        show { Meta(2) { Teams(TourFilter(listOf("incineroar", "bulbasaur"), listOf("rillaboom"))) } }
        save()
    }
    @Test @Board("M4c-teams-row-menu") fun teamMenu() {
        show { Meta(2) { Teams() } }
        compose.onAllNodesWithContentDescription("More", substring = true).onFirst().performClick()
        save()
    }

    private val event get() = smogon.events.first()

    @Composable
    private fun Tournament() = Column(Modifier.fillMaxSize()) {
        SubTopBar(event.name, titleIconFor(Routes.TOURNAMENT), tournamentHelp(event, 0)) {}
        Box(Modifier.weight(1f)) { TournamentContent(event, data, null, true, {}, {}, {}, {}) }
    }
    @Test @Board("M5-tournament") fun tournament() = board { Tournament() }
    @Test @Board("M5a-tournament-text") fun tournamentText() {
        show { Tournament() }
        compose.onNodeWithText("Text").performClick()
        save()
    }

    @Composable
    private fun Watch(rows: List<WatchRow> = watched) = Meta(3) {
        WatchlistContent(WatchUi.Ready(team, rows, emptySet()), smogon, data, listOf(team), rememberLazyListState(), false, false, {}, {}, { _, _ -> }, {}, {}, {}, {})
    }
    @Test @Board("M6-watchlist") fun watchlist() = board { Watch() }
    @Test @Board("M6a-watchlist-none") fun watchlistNone() = board { Watch(emptyList()) }
    @Test @Board("M6b-watchlist-fixes") fun watchlistFixes() = board {
        Watch()
        val foe = watched.firstOrNull { it.candidate.id == "salamencemega" } ?: watched.first()
        fun fix(id: String, before: String?, after: String, gain: Double, cost: String, button: String) =
            FixOption(id, displayName(data, id), before, after, gain, cost, button, "$button $after") { null }
        FixesSheet(
            FixesUi(
                foe, team.id,
                listOf(
                    fix("pelipper", "Protect", "Ice Beam", 0.9, "You lose Protect", "Add"),
                    fix("froslassmega", "Rillaboom", "Mega Froslass", 0.6, "You lose Grassy Terrain", "Swap in"),
                    fix("garchomp", "Choice Scarf", "Focus Sash", 0.3, "Slower than Sneasler", "Give"),
                ),
            ),
            data, {}, {}, {},
        )
    }
    @Test @Board("M6c-watchlist-no-team") fun watchlistNoTeam() = board {
        Meta(3) { WatchlistContent(WatchUi.NoTeams, smogon, data, emptyList(), rememberLazyListState(), false, false, {}, {}, { _, _ -> }, {}, {}, {}, {}) }
    }

    @Test @Board("M7-about-data") fun aboutData() {
        show { Meta(0) { Usage(live) } }
        compose.onNodeWithContentDescription("About this data").performClick()
        save()
    }

    private companion object {
        val file by lazy { ScreenFixtures.metaState.file!! }
        val ranks: UsageFormat by lazy { file.doubles!!.let { f -> f.copy(rankOnly = true, pokemon = f.pokemon.map { it.copy(usage = 0.0, prevUsage = null) }) } }
        val shownLive by lazy { ShownUsage(ranks, live = true, updated = "2026-12-26") }

        /** Live ranks with a week of history: last month's places stand in for last week's. */
        val live: MetaState by lazy {
            val base = file.doubles!!.pokemon.mapNotNull { m -> m.prevRank?.let { m.id to it } }.toMap()
            val rows = ranks.pokemon.mapNotNull { m -> base[m.id]?.let { it - m.rank }?.takeIf { it >= 2 || it <= -2 }?.let { MoverRow(m, if (it > 0) Mover.RISING else Mover.FALLING, it.toDouble(), places = true) } }
            buildMetaState(RealData.data, file, ScreenFixtures.metaState.tournaments, true, shownLive, LiveMovers("2026-12-19", "2026-12-26", rows, base))
        }
        /** The first day of live ranks: no changes yet. */
        val firstDay: MetaState by lazy { buildMetaState(RealData.data, file, null, true, shownLive) }
        val oneMonth: MetaState by lazy { buildMetaState(RealData.data, null, null, true, shownLive) }
        val team: Team by lazy { Team("a", "Rain Balance", BrainFixtures.meta[1].slots) }
        val watched: List<WatchRow> by lazy { watchlistFor(file.doubles!!, RealData.data, team.slots, doubles = true) }
    }
}
