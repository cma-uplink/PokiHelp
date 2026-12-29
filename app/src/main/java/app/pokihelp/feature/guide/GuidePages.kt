package app.pokihelp.feature.guide

import app.pokihelp.feature.meta.MetaShown
import app.pokihelp.feature.meta.META_TABS
import app.pokihelp.feature.teams.page.natureEffect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.TourSpot
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.PickerDialogLayout
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.TitleInTopBar
import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.builder.BUILD_AROUND
import app.pokihelp.feature.builder.BUILD_TITLE
import app.pokihelp.feature.builder.BuildContent
import app.pokihelp.feature.builder.BuildHelp
import app.pokihelp.feature.builder.OwnVerdictView
import app.pokihelp.feature.dex.DetailActions
import app.pokihelp.feature.dex.DetailContent
import app.pokihelp.feature.dex.DetailInputs
import app.pokihelp.feature.dex.DetailMeta
import app.pokihelp.feature.dex.DetailTab
import app.pokihelp.feature.dex.buildDetail
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.brainui.SlotTipsState
import app.pokihelp.feature.teams.brainui.SuggestedItemsState
import app.pokihelp.feature.teams.brainui.appUsage
import app.pokihelp.feature.teams.buildEditorState
import app.pokihelp.feature.teams.page.SetNatureBody
import app.pokihelp.feature.teams.page.SlotCheck
import app.pokihelp.feature.teams.page.SlotEditorPage
import app.pokihelp.feature.teams.page.SlotHints
import app.pokihelp.feature.teams.page.SlotSources
import app.pokihelp.feature.teams.page.TeamAnalysis
import app.pokihelp.feature.teams.page.TeamPage
import app.pokihelp.feature.teams.page.TeamPageNav
import app.pokihelp.feature.typechart.ChartView
import app.pokihelp.feature.typechart.TypeChartContent
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/*
 * The app's real pages with [GuideExample] in them, for the lessons. None of them has a view model or an action, so nothing they show can be saved.
 */

/** What the Meta tab shows for a lesson's card; null leaves it to the page. */
internal fun metaShown(page: GuidePage?): MetaShown? = when (page) {
    GuidePage.META -> MetaShown(META_TABS[0])
    GuidePage.META_TIERS -> MetaShown(META_TABS[0], tiers = true)
    GuidePage.META_TEAMS -> MetaShown("Teams")
    else -> null
}

/** What [route] shows for the runner's card; while another page takes over it keeps what it had. A card gone back to starts its page afresh. */
@Composable
internal fun GuideExamplePage(route: String, runner: GuideRunner, data: GameData) {
    val held = remember { arrayOfNulls<GuidePage>(1) }
    val page = runner.card?.page?.takeIf { it.route == route }?.also { held[0] = it } ?: held[0] ?: return
    key(page, runner.fresh) {
        when {
            page == GuidePage.TYPES -> TypesPage(data)
            GuideExample.build(page) != null -> BuilderPage(page, data)
            route == GuideRoutes.POKEMON -> PokemonPage(page, data)
            GuideExample.slotOf(page) != null -> SlotPage(page, data)
            else -> ExampleTeamPage(page, data)
        }
    }
}

/** Bug and Flying: Mega Pinsir's types, with a ×4, some ×2, some halves and a ×0. */
@Composable
private fun TypesPage(data: GameData) =
    TypeChartContent(data.typeChart, ChartView.DEFENDING, listOf("Bug", "Flying"), -1, -1, onView = {}, onPick = {}, onClear = {}, onTrace = { _, _ -> }, onType = {})

@Composable
private fun BuilderPage(page: GuidePage, data: GameData) {
    val ui = GuideExample.build(page) ?: return
    TitleInTopBar(if (ui.main == null) BUILD_TITLE else BUILD_AROUND)
    HelpInTopBar(BuildHelp)
    BuildContent(ui, data, usage = { appUsage(data) })
    if (page == GuidePage.BUILD_OWN) GuideExample.verdict.let { v ->
        PickerDialogLayout(data.speciesById[v.speciesId]?.let(::displayName).orEmpty(), {}) {
            Box(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.lg)) {
                OwnVerdictView(v, GuideExample.verdictTeam, data, Modifier.tourSpot(TourSpot.BuilderVerdict))
            }
        }
    }
}

@Composable
private fun PokemonPage(page: GuidePage, data: GameData) {
    val container = LocalAppContainer.current
    val doubles = container.preferences.format.collectAsStateWithLifecycle(BattleFormat.DOUBLES).value == BattleFormat.DOUBLES
    val shown by remember(container, doubles) { container.meta.shownUsage(doubles) }.collectAsStateWithLifecycle(null)
    val usage by container.meta.usage.collectAsStateWithLifecycle()
    val tournaments by container.meta.tournaments.collectAsStateWithLifecycle()
    val state = remember(data, page, shown, usage, tournaments, doubles) {
        val inputs = when (page) {
            GuidePage.POKEMON_USAGE -> DetailInputs("incineroar", tab = DetailTab.USAGE)
            GuidePage.POKEMON_MATCHUPS -> DetailInputs(GuideExample.MAIN, tab = DetailTab.MATCHUPS)
            GuidePage.POKEMON_SPREAD -> DetailInputs(GuideExample.MAIN, sp = GuideExample.pinsir.sp, plus = Nature.ADAMANT.plus, minus = Nature.ADAMANT.minus, picked = Nature.ADAMANT)
            else -> DetailInputs(GuideExample.MAIN)
        }
        buildDetail(inputs, data, DetailMeta(doubles, usage, tournaments, null, shown), emptySet(), emptySet())
    }
    DetailContent(state, data, object : DetailActions {}, onBack = {}, onOpenInCalc = {}, onCompare = {}, onBuildAround = {}, startSpread = page == GuidePage.POKEMON_SPREAD)
}

@Composable
private fun rememberExample(data: GameData, empty: Boolean = false): TeamEditorUiState =
    remember(data, empty) { buildEditorState(if (empty) GuideExample.emptyTeam else GuideExample.team, data) }

/** The example's analysis, kept while the lessons run. */
private val worked = object { @Volatile var last: Pair<GameData, TeamAnalysis>? = null }

@Composable
private fun ExampleTeamPage(page: GuidePage, data: GameData) {
    val state = rememberExample(data, page == GuidePage.TEAM_EMPTY)
    val analysis by produceState(worked.last?.takeIf { it.first === data }?.second, data) {
        if (value == null) value = withContext(Dispatchers.Default) { GuideExample.analysis(data, state.roster.mapTo(HashSet()) { it.id }) { ensureActive() } }.also { worked.last = data to it }
    }
    TeamPage(state, object : TeamEditorActions {}, analysis, GuideExample.tabOf(page), onTab = {}, data = data, example = true)
}

@Composable
private fun SlotPage(page: GuidePage, data: GameData) {
    val mega = data.speciesById.getValue(GuideExample.MAIN).baseStats
    SlotEditorPage(
        rememberExample(data), GuideExample.slotOf(page) ?: 0, object : TeamEditorActions {}, data, null, TeamPageNav(),
        onChange = {}, onRemove = {}, onDismiss = {}, onTune = {}, sources = NothingWorkedOut,
    )
    if (page == GuidePage.NATURES) PickerDialogLayout("Choose nature", {}) {
        SetNatureBody(Nature.ADAMANT, null, { natureEffect(mega, GuideExample.pinsir.sp, it, data.rules.maxSpPerStat) }, {})
    }
}

/** The slot editor without the network and the engines. */
private object NothingWorkedOut : SlotSources {
    @Composable override fun LoadSets(slot: TeamSlot, data: GameData) {}
    @Composable override fun hints(data: GameData, slots: List<TeamSlot>, index: Int, doubles: Boolean) = SlotHints()
    @Composable override fun check(brain: TeamBrain?, slots: List<TeamSlot>, index: Int) = SlotCheck.NONE
    @Composable override fun tips(data: GameData, state: TeamEditorUiState, index: Int, open: Boolean): SlotTipsState? = null
    @Composable override fun items(data: GameData, state: TeamEditorUiState, index: Int): SuggestedItemsState? = null
    @Composable override fun builds(slot: TeamSlot, data: GameData, onApply: (TeamSlot) -> Unit, onMessage: (String) -> Unit): List<SheetAction> = emptyList()
}
