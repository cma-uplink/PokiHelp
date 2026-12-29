package app.pokihelp.boards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.percentOffset
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import app.pokihelp.RealData
import app.pokihelp.core.designsystem.LocalOnline
import app.pokihelp.core.designsystem.components.LocalDataDate
import app.pokihelp.core.designsystem.components.OfflineLine
import app.pokihelp.core.designsystem.components.PageTabs
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PullToRefresh
import app.pokihelp.core.designsystem.components.SkeletonTeamCard
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.dex.AbilityContent
import app.pokihelp.feature.dex.DetailActions
import app.pokihelp.feature.dex.DetailContent
import app.pokihelp.feature.dex.DetailInputs
import app.pokihelp.feature.dex.DetailMeta
import app.pokihelp.feature.dex.DetailTab
import app.pokihelp.feature.dex.LocalPokemonMenu
import app.pokihelp.feature.dex.buildDetail
import app.pokihelp.feature.dex.pokemonMenu
import app.pokihelp.feature.meta.META_TABS
import app.pokihelp.feature.meta.MetaLoadProblem
import app.pokihelp.feature.meta.MoversTab
import app.pokihelp.feature.meta.UsageTab
import app.pokihelp.feature.teams.page.CORES_TITLE
import app.pokihelp.feature.teams.page.ProvenCoresBody
import app.pokihelp.screenshots.ScreenFixtures
import app.pokihelp.ui.BarTab
import app.pokihelp.ui.Routes
import org.junit.Assert.assertEquals
import org.junit.Test

/** The shared states of the Z boards on the real pages that use them, in the board's look and in the sizes no board shows. */
class StatePageBoardsTest(look: String) : BoardTest(look) {
    private val data get() = RealData.data
    private val live get() = MetaBoardsTest.live

    /** The phone has no network, and its saved list is of [day]. */
    private fun offline(day: String? = "26 Dec 2026", content: @Composable () -> Unit) {
        board { CompositionLocalProvider(LocalOnline provides false, LocalInspectionMode provides true, LocalDataDate provides day, content = content) }
    }

    @Composable private fun Meta(tab: Int = 0, rail: Boolean = false, content: @Composable () -> Unit) = TabPage(BarTab.Meta, rail = rail) {
        Column(Modifier.fillMaxSize()) { PageTabs(META_TABS, tab, {}); content() }
    }
    @Composable private fun Usage() = CompositionLocalProvider(LocalInspectionMode provides true) { UsageTab(live, data, rememberLazyListState(), false, {}, {}, "", {}, 0, {}, {}, online = true) }
    @Composable private fun Pokemon(tab: DetailTab, meta: DetailMeta) =
        DexSubPage(bar = false) { DetailContent(buildDetail(DetailInputs("garchomp", tab = tab), data, meta, emptySet(), emptySet()), data, object : DetailActions {}, {}, {}, {}, onBuildAround = {}) }

    // Z2: the line over a page with live data
    private fun offlineMovers() = offline { Meta(1) { OfflineLine("26 Dec 2026", Modifier.padding(horizontal = screenPadding())); MoversTab(ScreenFixtures.metaState, rememberLazyListState(), false, {}, {}) } }
    @Test @Board("Z2-offline", 640, "movers") fun movers() = offlineMovers()
    @Test @Board("Z2-offline", 640, "movers-small", 320, 1.3f) fun moversSmall() = offlineMovers()
    private fun offlineAbility() = offline { DexSubPage(route = Routes.ABILITY) { AbilityContent(data, "intimidate", null, {}) } }
    @Test @Board("Z2-offline", 640, "ability") fun ability() = offlineAbility()
    @Test @Board("Z2-offline", 640, "ability-small", 320, 1.3f) fun abilitySmall() = offlineAbility()
    @Test @Board("Z2-offline", 800, "pokemon") fun pokemonOffline() = offline { Pokemon(DetailTab.USAGE, DetailMeta(usage = ScreenFixtures.metaState.file)) }
    private fun offlineTeam() = offline { TeamPageBoard() }
    @Test @Board("Z2-offline", 800, "team") fun teamOffline() = offlineTeam()
    @Test @Board("Z2-offline", 640, "team-small", 320, 1.3f) fun teamOfflineSmall() = offlineTeam()

    // Z3
    private fun problem() = board { CompositionLocalProvider(LocalInspectionMode provides true) { Meta { app.pokihelp.feature.meta.MetaList(rememberLazyListState()) { item { MetaLoadProblem(false, {}, online = true) } } } } }
    @Test @Board("Z3-could-not-read", 640, "meta") fun metaProblem() = problem()
    @Test @Board("Z3-could-not-read", 640, "meta-small", 320, 1.3f) fun metaProblemSmall() = problem()
    @Test @Board("Z3-could-not-read", 800, "pokemon") fun pokemonProblem() = board { CompositionLocalProvider(LocalInspectionMode provides true) { Pokemon(DetailTab.USAGE, DetailMeta()) } }

    // Z4
    private fun lost(rail: Boolean = false) = board { DexSubPage("Ability", rail) { AbilityContent(data, "nosuchability", null, {}) } }
    @Test @Board("Z4-not-found", 374, "ability") fun lostPage() = lost()
    @Test @Board("Z4-not-found", 480, "ability-small", 320, 1.3f) fun lostSmall() = lost()
    @Test @Board("Z4-not-found", 360, "ability-land", 800) fun lostLand() = lost(rail = true)

    // Z8
    private fun held(row: String, rail: Boolean = false) {
        show {
            CompositionLocalProvider(LocalPokemonMenu provides { _, open -> pokemonMenu(open, {}, {}, {}, {}) }) { Meta(rail = rail) { Usage() } }
        }
        compose.onAllNodes(hasContentDescription(row, substring = true) and SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick)).onFirst().performTouchInput { longClick(percentOffset(0.85f, 0.5f)) } // beside the type icons, whose long press shows a type's name
        compose.mainClock.advanceTimeBy(1_000)
        save()
    }
    private fun nameAt(place: Int) = app.pokihelp.core.domain.displayName(data, live.live!!.rows[place - 1].id)
    @Test @Board("Z8-long-press-menu", 640, "usage") fun menuFirst() = held(nameAt(1))
    @Test @Board("Z8-long-press-menu", 640, "usage-low") fun menuLow() = held(nameAt(5))
    @Test @Board("Z8-long-press-menu", 640, "usage-small", 320, 1.3f) fun menuSmall() = held(nameAt(1))
    @Test @Board("Z8-long-press-menu", 800, "usage-tablet", 1280) fun menuTablet() = held(nameAt(2), rail = true)
    @Test @Board("Z8-long-press-menu", 360, "usage-land", 800) fun menuLand() = held(nameAt(2), rail = true)

    // Z9
    private fun refreshing() = board { CompositionLocalProvider(LocalInspectionMode provides true) { Meta { PullToRefresh(true, {}) { Usage() } } } }
    @Test @Board("Z9-pull-to-refresh", 640, "usage") fun refresh() = refreshing()
    @Test @Board("Z9-pull-to-refresh", 640, "usage-small", 320, 1.3f) fun refreshSmall() = refreshing()
    @Test @Board("Z9-pull-to-refresh", 640, "pulled") fun pull() {
        var asked = 0
        var busy by mutableStateOf(false)
        show { CompositionLocalProvider(LocalInspectionMode provides true) { Meta { PullToRefresh(busy, { asked++; busy = true }) { Usage() } } } }
        // A short pull asks for nothing; a long one asks once.
        compose.onRoot().performTouchInput { swipeDown(startY = 400f, endY = 460f) }
        compose.runOnIdle { assertEquals(0, asked) }
        compose.onRoot().performTouchInput { swipeDown(startY = 400f, endY = 1200f) }
        compose.runOnIdle { assertEquals(1, asked) }
        save()
    }

    // Z12
    private fun low() = board { Meta(rail = true) { Usage() } }
    @Test @Board("Z12-landscape-phone", extra = "usage") fun landscape() = low()
    @Test @Board("Z12-landscape-phone", 360, "usage-640", 640) fun landscapeNarrow() = low()
    @Test @Board("Z12-landscape-phone", 360, "usage-large", 800, 1.3f) fun landscapeLarge() = low()
    @Test @Board("Z12-landscape-phone", 360, "teams", 800) fun landscapeTeams() = board { TabPage(BarTab.Teams, rail = true) { Loading() } }

    // Z1
    @Composable private fun Loading() = CompositionLocalProvider(LocalInspectionMode provides true) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = screenPadding(), vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { repeat(3) { SkeletonTeamCard() } }
    }
    @Test @Board("Z1b-loading-card", 640, "teams") fun teamsLoading() = board { TabPage(BarTab.Teams) { Loading() } }
    @Test @Board("Z1b-loading-card", 640, "teams-small", 320, 1.3f) fun teamsLoadingSmall() = board { TabPage(BarTab.Teams) { Loading() } }
    private fun coresLoading() = board {
        CompositionLocalProvider(LocalInspectionMode provides true) { Box(Modifier.fillMaxSize()) { TeamPageBoard() }; PickerDialog(CORES_TITLE, {}) { ProvenCoresBody(null, null, data) {} } }
    }
    @Test @Board("Z1c-loading-pop-up", 640, "cores") fun cores() = coresLoading()
    @Test @Board("Z1c-loading-pop-up", 640, "cores-small", 320, 1.3f) fun coresSmall() = coresLoading()
}
